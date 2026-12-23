# Integration of the three students' work

This branch (`integration`) joins Student 1's Station Service and shared setup, Student 2's Reservation Service
and Student 3's Charging and Billing services into one runnable system with one React app.

## Repository layout

```
pom.xml                     aggregator: station-, reservation-, charging-, billing-service
mvnw, .mvn/                 Maven Wrapper (Maven 3.9.11)
station-service/            Student 1  - stations, charging points, current tariff (container port 8080)
reservation-service/        Student 2  - users, JWT login, reservations, availability (container port 8082)
charging-service/           Student 3  - simulated charging sessions, outbox -> RabbitMQ (container port 8083)
billing-service/            Student 3  - bills from the RabbitMQ event, simulated payment (container port 8084)
frontend/                   shared React app; nginx routes /api/** to the services in Compose
scripts/e2e-smoke.sh        end-to-end test of the whole flow through nginx
dev-stubs/                  availability stub, used only by `npm run verify:proxy` (routing test)
infra/postgres/init/        creates one database and login role per service
docker-compose.yml          the whole system
.github/workflows/ci.yml    shared CI
```

## End-to-end flow and contracts

```
1  GET  /api/stations, /api/charging-points/{id}                 -> Station      (public)
2  POST /api/auth/register, /api/auth/login                       -> Reservation  (returns HS256 JWT, sub = userId)
3  GET  /api/charging-points/{id}/availability?start&end         -> Reservation  (public, {"available": bool})
4  POST /api/reservations {chargingPointId, startTime, endTime}   -> Reservation  -> Station GET /api/charging-points/{id}
                                                                     (rejects OUT_OF_ORDER, snapshots pricePerKwh/currency)
5  POST /api/charging/sessions {reservationId}                    -> Charging     -> Reservation GET /api/reservations/{id}
                                                                     (same JWT forwarded; owner, ACTIVE, start <= now < end)
6  POST /api/charging/sessions/{id}/stop                          -> Charging     -> outbox -> RabbitMQ
                                                                     exchange ev.charging.events, key charging.session.completed
7  Billing consumes queue billing.charging-session-completed (with DLQ) and creates the bill
   GET  /api/billing/bills[?sessionId=]                           -> Billing      (caller's bills only)
```

| Item | Contract |
|---|---|
| JWT | HS256 with the shared `JWT_SECRET` (at least 32 bytes). `sub` is the user ID as a string; claims `userId`, `email`. Reservation issues, Charging and Billing validate it as OAuth2 resource servers |
| Times | ISO 8601 UTC (`2026-12-10T09:00:00Z`). Reservation intervals are `[start, end)` |
| Errors | `application/problem+json` (RFC 9457) from every service |
| Price | Station's current `pricePerKwh` and `currency` are copied into the reservation when it is created. Charging copies them from the reservation; Billing bills `energyKwh x pricePerKwh` from the event |
| Reservation status | Student 2 uses `ACTIVE`, `CANCELLED`, `COMPLETED`. Charging is configured with `RESERVATION_APPROVED_STATUSES=ACTIVE` |

## Frontend routes

| Route | Screen | Owner |
|---|---|---|
| `/stations`, `/stations/:id` | browse, filter, availability, Reserve | Student 1 |
| `/login`, `/register` | sign in / create account (`?redirect=` returns to the page) | Student 2 |
| `/reservations/new?chargingPointId&start&end` | confirm a reservation (opened by Reserve) | Student 2 |
| `/reservations` | My reservations: active (Cancel, Start charging) and history | Student 2 |
| `/charging?reservationId=` , `/charging/sessions/:id` | start / stop charging, invoice status | Student 3 |
| `/charging/history`, `/billing/history` | charging sessions and bills | Student 3 |

The whole app uses the dark theme of Student 2's reservation UI (colours, Inter font, dark header), defined as
CSS variables at the top of `frontend/src/styles.css`.

All protected API calls send `Authorization: Bearer <token>` from one token store
(`frontend/src/shared/auth/authStore.js`, sessionStorage). A `401` from a protected API ends the session and the
page shows a sign-in link.

## Changes made to Student 2's Reservation Service

Minimal changes, so that Station, Charging, Billing and the shared frontend can use it. All in commit
"Make Reservation Service compatible with Station, Charging and Billing".

| Change | Why |
|---|---|
| JWT `sub` is the user ID; algorithm forced to HS256; optional `JWT_ISSUER`; secret length checked | Charging and Billing read the user from `sub` and accept only HS256. jjwt chose HS384 for long keys |
| `POST /api/auth/login` returns JSON `{accessToken, tokenType, userId, email, expiresAt}` instead of a plain string | The frontend needs the user ID and expiry |
| Register: 409 for a duplicate e-mail, 400 for an invalid e-mail or a password shorter than 6 characters. Login: 401 | Correct status codes instead of 500 |
| `startTime`/`endTime` are `Instant` (UTC) instead of `LocalDateTime` | Charging compares `Instant`s; zone-less times shifted by 3 hours in Istanbul |
| A start time up to 5 minutes in the past is accepted | A reservation chosen "now" in the minute-precision picker can still be started |
| New `GET /api/reservations/{id}` (owner only: 403 for others, 404 if missing) | Charging validates the reservation with it |
| New public `GET /api/charging-points/{id}/availability?start&end` -> `{"available": bool}` | Station screens show booking availability |
| Responses use `ReservationResponse` (`userId` as a string) | Matches the JWT `sub` |
| Station 404 -> reservation 404; Station unreachable/5xx -> 503; 4xx not retried | Clear errors; retries only for transient failures |
| 401 for a missing or invalid token (was 403) | Standard semantics, the frontend ends the session on 401 |
| DB URL/user/password, Station URL and JWT secret read from environment variables | No secrets in Git |
| springdoc 3.2.1, actuator health probes, Dockerfile, 14 tests | Spring Boot 4 compatibility, Compose health checks, CI |

**Security note for Student 2.** The earlier `application.properties` with a database password and a JWT
secret is still in the history of the `reservation-service` branch on GitHub. Those values must be treated as
public: change the local PostgreSQL password and never reuse that JWT secret.

### Later fixes (added by Student 3 on 2026-12-23)

| Change | Why |
|---|---|
| `POST /api/reservations` reads a `CreateReservationRequest` (`chargingPointId`, `startTime`, `endTime`) instead of the `Reservation` entity | An `id` in the body overwrote an existing reservation, also one of another user |
| Creating a reservation locks one row per charging point (new table `charging_point_locks`, created by Hibernate) before the overlap check | Simultaneous requests for the same window could all succeed |
| Reservation consumes `ChargingSessionCompleted` from its own queue and sets the reservation to `COMPLETED`; the event has a new field `reservationId` | Charged reservations stayed `ACTIVE` and kept the point booked |
| `PUT /api/reservations/{id}/cancel` asks Charging first: 409 when a session exists, 503 when Charging cannot be reached | A reservation could be cancelled while it was being charged |

URLs and response fields are unchanged. New status codes: 409 and 503 for a cancel. Reservation Service now also needs
`CHARGING_SERVICE_URL` and the `RABBITMQ_*` variables.

## Changes made to Student 3's services

None in the Java code. Both services were copied as they were and run with their own defaults; Compose sets
`RESERVATION_APPROVED_STATUSES=ACTIVE`. The `charging-billing-local` (own Compose with a `.env` holding secrets,
and a reservation stub) and `charging-billing-ui` folders were **not** copied: the shared Compose and the shared
frontend replace them. The UI screens were moved into `frontend/src/features/charging` and `features/billing`;
three React effects were rewritten so they pass the shared ESLint rule `react-hooks/set-state-in-effect`
(same behaviour).

## Environment variables per service (Compose)

| Service | Variables |
|---|---|
| station-service | `SERVER_PORT=8080`, `STATION_DB_URL`, `STATION_DB_USER`, `STATION_DB_PASSWORD`, optional `APP_CORS_ALLOWED_ORIGINS` |
| reservation-service | `SERVER_PORT=8082`, `RESERVATION_DB_URL`, `RESERVATION_DB_USER`, `RESERVATION_DB_PASSWORD`, `STATION_SERVICE_URL`, `CHARGING_SERVICE_URL`, `RABBITMQ_HOST/USERNAME/PASSWORD`, `JWT_SECRET`, optional `JWT_ISSUER`, `JWT_EXPIRATION` (default `PT24H`), `RESERVATION_DDL_AUTO` (default `update`) |
| charging-service | `CHARGING_SERVICE_PORT=8083`, `CHARGING_DB_URL`, `CHARGING_DB_USERNAME`, `CHARGING_DB_PASSWORD`, `RABBITMQ_HOST/USERNAME/PASSWORD`, `JWT_SECRET`, `RESERVATION_SERVICE_URL`, `RESERVATION_APPROVED_STATUSES`, `CHARGING_SIMULATION_POWER_KW` |
| billing-service | `BILLING_SERVICE_PORT=8084`, `BILLING_DB_URL`, `BILLING_DB_USERNAME`, `BILLING_DB_PASSWORD`, `RABBITMQ_HOST/USERNAME/PASSWORD`, `JWT_SECRET` |
| frontend (nginx) | `STATION_UPSTREAM`, `RESERVATION_UPSTREAM`, `CHARGING_UPSTREAM`, `BILLING_UPSTREAM` |

All values come from `.env` (copy `.env.example`). Each service has its own database and login role.

## Known limitations

- Reservation creates its schema with Hibernate `ddl-auto=update` (Student 2's choice), the other services use
  Flyway migrations.
- If a cancel and a start of charging arrive at the same moment, both can succeed (no shared lock between services).
- The availability shown on the station screens is a snapshot at lookup time; Reservation checks again on submit.
- Charging energy and payment are simulated (fixed power `CHARGING_SIMULATION_POWER_KW` x duration; every bill is
  `SIMULATED_PAID`).
