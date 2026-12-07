# Integration guide for Student 2 and Student 3

The contracts here are **provisional**. They were chosen by Student 1 so that local work could continue, and the
team should confirm them (see the [last section](#provisional-decisions-to-confirm)).

## Repository layout

```
pom.xml                     aggregator: <module>station-service</module> (+ commented pending modules)
mvnw, .mvn/                 Maven Wrapper (Maven 3.9.11)
station-service/            Student 1: Spring Boot 4.2.0, Java 21, own Dockerfile
reservation-service/        Student 2: add here (own spring-boot-starter-parent, own Dockerfile)
charging-service/           Student 3: add here
billing-service/            Student 3: add here
frontend/                   shared React app (Vite, React Router), nginx Dockerfile
dev-stubs/                  LOCAL DEMO / TEST stubs only
infra/postgres/init/        creates one database and role per service
docker-compose.yml          shared local environment
.github/workflows/ci.yml    shared CI
```

## For Student 2 (Reservation)

### Station point detail

`GET http://station-service:8080/api/charging-points/{id}` inside Compose (`http://localhost:8081` on the host).
Use Spring `RestClient` with connect and read timeouts, for example 2 s and 3 s. Retry `GET` only for transient
failures, with a bounded number of attempts.

```json
{"id": 2, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CCS2",
 "powerKw": 120.0, "pricePerKwh": 11.90, "currency": "TRY", "status": "AVAILABLE"}
```

- Reject a reservation if `status` is `OUT_OF_ORDER`. Treat `404` as "point does not exist" and Station
  timeouts or `5xx` as "Station unavailable" (for example, answer `503` with a problem detail).
- **Snapshot** `pricePerKwh` (BigDecimal) and `currency` (ISO 4217) on the reservation. Student 3 bills from the
  snapshot.
- Station needs no JWT for this call.

### Availability endpoint (yours, consumed by the UI)

```
GET /api/charging-points/{id}/availability?start=2026-12-10T09:00:00Z&end=2026-12-10T10:00:00Z
200 {"available": true}
```

- `start` and `end` are ISO 8601 UTC, `start < end`, and the interval is `[start, end)` (end exclusive).
  Answer `400` problem+json for an invalid window.
- The UI treats any non-200 response or a body without a boolean `available` as **unknown** ("Unable to check"),
  which is different from `available: false`.
- Routing: both the Vite proxy and nginx send this exact path to Reservation, and every other
  `/api/charging-points/**` path to Station. This is verified by `npm --prefix frontend run verify:proxy` and by
  the Compose smoke test.
- If you add a batch endpoint, tell Student 1. `frontend/src/api/availability.js` is the only place that needs
  to change.

### Reserve action handoff

The station screens link to:

```
/reservations/new?chargingPointId=<id>[&start=<ISO UTC>&end=<ISO UTC>]
```

`start` and `end` are present only when the user selected a valid window. Replace the placeholder in
`frontend/src/features/reservations/routes.jsx` (`NewReservationPlaceholder`) with your page and read the query
parameters there. If you change the route, update `frontend/src/lib/reservationHandoff.js`.

### Login and JWT

Add your login page at `/login` (placeholder in the same `routes.jsx`). After `POST /api/auth/login`, call
`useAuth().signIn({ token, user })` from `frontend/src/auth/AuthContext.jsx`. The shared client
`frontend/src/api/client.js` then sends `Authorization: Bearer <token>` with every request. `/api/auth/**` and
`/api/reservations/**` are already routed to Reservation (`:8082`).

### Compose and CI checklist

1. Create `reservation-service/` with its own `pom.xml` and `Dockerfile`, with container port 8080 and an actuator
   readiness health check.
2. Read `SERVER_PORT`, `RESERVATION_DB_URL`, `RESERVATION_DB_USER`, `RESERVATION_DB_PASSWORD`,
   `STATION_SERVICE_URL` and `JWT_SECRET` from the environment.
3. In `docker-compose.yml`, uncomment the `reservation-service` block. **Do not** start the `reservation-stub`
   profile together with it, because both use the network name `reservation-service`.
4. Add `<module>reservation-service</module>` to the root `pom.xml` and `reservation-service` to the `backend`
   matrix in `.github/workflows/ci.yml`.

## For Student 3 (Charging and Billing)

- **React:** add your pages in `frontend/src/features/charging/routes.jsx` (`/charging`) and
  `frontend/src/features/billing/routes.jsx` (`/billing`). The navigation links already exist in
  `src/components/Layout.jsx`. Call the backends only through `src/api/client.js` (`apiGet`, or add
  `apiPost`/`apiPut` there with the same error handling), always with relative `/api/...` URLs.
- **Routing (provisional prefixes):** `/api/charging-sessions/**` goes to Charging (`:8083`) and `/api/bills/**`
  goes to Billing (`:8084`). The rules live in `frontend/proxy-routes.js` (Vite) and
  `frontend/nginx/default.conf.template` (Compose). If you change a prefix, change it in both places and in
  `src/proxyRoutes.test.js`.
- **Compose:** uncomment the `charging-service` and `billing-service` blocks. Each service has its own database
  (`charging_db`, `billing_db`, created by the init script when the matching `*_DB_PASSWORD` is set in `.env`).
  RabbitMQ is already running as `rabbitmq:5672` (`SPRING_RABBITMQ_HOST=rabbitmq`, with the user and password from
  `.env`; management UI at http://localhost:15672).
- **Pricing:** calculate the bill from the reservation's tariff snapshot. Do not use Station's current price.
- **CI:** add `charging-service` and `billing-service` to the `backend` matrix and the root `pom.xml`.
  Testcontainers (PostgreSQL or RabbitMQ) works on the GitHub runner.
- **Health:** use actuator readiness on container port 8080, as Station does, so `depends_on: service_healthy`
  works.

## Environment variables per service (Compose)

| Service | Variables |
|---|---|
| station-service | `SERVER_PORT=8080`, `STATION_DB_URL`, `STATION_DB_USER`, `STATION_DB_PASSWORD`, optional `APP_CORS_ALLOWED_ORIGINS` |
| reservation-service | `SERVER_PORT`, `RESERVATION_DB_URL/USER/PASSWORD`, `STATION_SERVICE_URL=http://station-service:8080`, `JWT_SECRET` |
| charging-service | `SERVER_PORT`, `CHARGING_DB_URL/USER/PASSWORD`, `RESERVATION_SERVICE_URL`, `SPRING_RABBITMQ_HOST/USERNAME/PASSWORD`, `JWT_SECRET` |
| billing-service | `SERVER_PORT`, `BILLING_DB_URL/USER/PASSWORD`, `SPRING_RABBITMQ_HOST/USERNAME/PASSWORD`, `JWT_SECRET` |
| frontend (nginx) | `STATION_UPSTREAM`, `RESERVATION_UPSTREAM`, `CHARGING_UPSTREAM`, `BILLING_UPSTREAM` (defaults `http://<service>:8080`) |

## Provisional decisions to confirm

1. Monorepo layout and Maven aggregator. Each service keeps its own Spring Boot parent (4.2.0) and targets Java 21.
2. Enum values `ConnectorType {TYPE_2, CCS2, CHADEMO}` and `ChargingPointStatus {AVAILABLE, OUT_OF_ORDER}`.
3. Station endpoints are public, with no JWT and no write endpoints. Sample data comes only from Flyway migrations.
4. The availability contract `GET /api/charging-points/{id}/availability?start&end` returns `{"available": bool}`
   and is served by Reservation.
5. The Reserve handoff route is `/reservations/new?chargingPointId&start&end`.
6. API prefixes: `/api/auth`, `/api/reservations`, `/api/charging-sessions`, `/api/bills`.
7. Routing uses the Vite proxy for development and nginx in the frontend container for Compose, with no separate
   gateway service.
8. One PostgreSQL 17 container with a separate database and role per service. Every container listens on port
   8080. Host ports are 8081 to 8084 for the services and 5173 for the frontend.
9. Hosted deployment (Azure Container Apps or another free provider) is a later team decision. The Compose fallback
   is ready.
