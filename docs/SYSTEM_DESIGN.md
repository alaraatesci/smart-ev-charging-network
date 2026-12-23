# System Design Document: Smart EV Charging Network

COMP301, Fall 2026 · Team of three: Student 1 (Station and platform), Student 2 (Reservation), Student 3
(Charging and Billing) · Version of 2026-12-10, describing the code on `main`.

Detailed per-service documents: [STATION_API.md](STATION_API.md) (Station),
[charging-billing/api-contracts.md](charging-billing/api-contracts.md) and
[charging-billing/rabbitmq-events.md](charging-billing/rabbitmq-events.md) (Charging, Billing), live OpenAPI on
each service (`/swagger-ui.html`). How the parts were joined: [INTEGRATION.md](INTEGRATION.md).

## 1. Problem overview

EV drivers need to find a charging point, book it for a time window, charge, and pay. The system covers this
workflow with simulated charging and simulated payment: there is no charger hardware, no live GPS and no
payment gateway. It is built as four independent Spring Boot microservices with a React web interface, so that
each business capability can be developed, tested, deployed and scaled on its own.

## 2. Functional requirements

| # | Requirement (brief section 3.1) | Where it is implemented |
|---|---|---|
| F1 | Browse stations and their charging points | Station `GET /api/stations`, `GET /api/stations/{id}`; `/stations` screens |
| F2 | Show location, connector type, power, availability and price per kWh | Station data; time-window availability from Reservation |
| F3 | Search/filter by location, connector type, availability | Station query parameters; "only free in the selected time" filter in the UI |
| F4 | Create and cancel a reservation for an available point | Reservation `POST /api/reservations`, `PUT /api/reservations/{id}/cancel` |
| F5 | Start a simulated charging session for a valid reservation | Charging `POST /api/charging/sessions` |
| F6 | Stop a session, record energy and duration | Charging `POST /api/charging/sessions/{id}/stop` |
| F7 | Generate a bill from energy and the applicable rate | Billing, from the `ChargingSessionCompleted` event |
| F8 | Reservation, charging and billing history of the authenticated user | `GET /api/reservations/user`, `GET /api/charging/sessions`, `GET /api/billing/bills` |
| F9 | Register and sign in (JWT) | Reservation `POST /api/auth/register`, `POST /api/auth/login` |

## 3. Architecture

```mermaid
flowchart LR
    B["Browser - React app"] -->|"/api/** same origin"| G["nginx in the frontend container (Vite proxy locally)"]
    G -->|"/api/stations/**, /api/charging-points/**"| S["Station Service :8080"]
    G -->|"/api/auth/**, /api/reservations/**, availability"| R["Reservation Service :8082"]
    G -->|"/api/charging/**"| C["Charging Service :8083"]
    G -->|"/api/billing/**"| BI["Billing Service :8084"]
    R -->|"REST: GET charging point"| S
    C -->|"REST: GET reservation, user JWT forwarded"| R
    C -->|"ChargingSessionCompleted (ev.charging.events)"| MQ[("RabbitMQ")]
    MQ -->|"queue billing.charging-session-completed"| BI
    MQ -->|"queue reservation.charging-session-completed"| R
    R -->|"REST: session status before a cancel"| C
    S --- DS[("station_db")]
    R --- DR[("reservation_db")]
    C --- DC[("charging_db")]
    BI --- DB[("billing_db")]
```

All four databases live in one PostgreSQL 17 server for the local setup, but each is a separate database owned
by its own login role; no role can open another service's database (section 6).

### 3.1 Routing instead of a separate gateway service

The brief recommends an API Gateway. We use **path-based routing in nginx**, which runs in the frontend
container, instead of a separate gateway application. In local development the Vite dev proxy does the same.
Both read the same ordered rules (`frontend/proxy-routes.js`, `frontend/nginx/default.conf.template`).

- **Why:** a single entry point for the browser (one origin, so no CORS), no extra service to build, test and
  host, and the routing is checked by automated tests (`proxyRoutes.test.js`, `verify:proxy`, the end-to-end
  test in CI).
- **Trade-off:** nginx does not validate JWTs, rate-limit or aggregate. Every service therefore checks the JWT
  itself, which is also safer than trusting a gateway.
- **One subtle rule:** `/api/charging-points/{id}/availability` belongs to Reservation, while every other
  `/api/charging-points/**` path belongs to Station. The exact availability rule is listed first.

## 4. Service responsibilities

| Service | Owner | Owns (data and decisions) | Does not own |
|---|---|---|---|
| **Station** | Student 1 | Stations, charging points, connector type, power, physical status (`AVAILABLE`/`OUT_OF_ORDER`), **current** tariff | Time-based availability, bookings |
| **Reservation** | Student 2 | Users and passwords, JWT issuance, reservations and their status, time-window availability, the **tariff snapshot** taken at booking | Station data (asks Station), charging sessions |
| **Charging** | Student 3 | Charging sessions: start/end time, duration, energy, status; the outbox of completion events | Reservations (asks Reservation), bills |
| **Billing** | Student 3 | Bills: amount, currency, simulated payment status, session reference | Sessions (learns about them only from events) |
| **Frontend** | Student 1 shell + each student's screens | UI only; stores the JWT in `sessionStorage` | Any business rule that the services do not enforce |

**Price ownership.** Station owns the current price. Reservation copies `pricePerKwh` and `currency` when the
reservation is created. Charging copies them from the reservation, and Billing bills with the values carried by
the event. A later price change in Station therefore never changes a booked or completed session.

## 5. API specifications

All services return JSON. Errors use RFC 9457 `application/problem+json`. Times are ISO 8601 UTC. Every service
publishes OpenAPI at `/v3/api-docs` and Swagger UI at `/swagger-ui.html` (host ports 8081 to 8084).

### Station Service (public, read-only)

| Method and path | Success | Errors |
|---|---|---|
| `GET /api/stations?location&connectorType&status` | 200 list with points | 400 invalid enum or too long location |
| `GET /api/stations/{id}` | 200 | 400 invalid ID, 404 |
| `GET /api/charging-points/{id}` | 200 `{id, stationId, stationName, connectorType, powerKw, pricePerKwh, currency, status}` | 400, 404 |

Details and examples: [STATION_API.md](STATION_API.md).

### Reservation Service

| Method and path | Auth | Success | Errors |
|---|---|---|---|
| `POST /api/auth/register {email, password}` | public | 200 | 400 invalid e-mail or password < 6 chars, 409 e-mail exists |
| `POST /api/auth/login {email, password}` | public | 200 `{accessToken, tokenType, userId, email, expiresAt}` | 401 |
| `GET /api/charging-points/{id}/availability?start&end` | public | 200 `{"available": bool}` | 400 invalid or empty window |
| `POST /api/reservations {chargingPointId, startTime, endTime}` | JWT | 200 reservation (`ACTIVE`, price snapshot) | 400 window/ID, 401, 404 point, 409 out of order or overlap, 503 Station unavailable |
| `GET /api/reservations/user` | JWT | 200 caller's reservations | 401 |
| `GET /api/reservations/{id}` | JWT | 200 | 401, 403 other user, 404 |
| `PUT /api/reservations/{id}/cancel` | JWT | 200 (`CANCELLED`) | 401, 403, 404, 409 charging started or reservation completed, 503 Charging unavailable |

Reservation response: `{id, userId, chargingPointId, status, startTime, endTime, pricePerKwh, currency}`;
`userId` is a string equal to the JWT `sub`. Intervals are `[start, end)`.

### Charging Service (JWT on all endpoints)

| Method and path | Success | Errors |
|---|---|---|
| `POST /api/charging/sessions {reservationId}` | 201 new, 200 if the caller's session is already active | 403, 404, 409 already completed, 422 not eligible (status, window, price), 502/503/504 Reservation problems |
| `POST /api/charging/sessions/{id}/stop` | 200 (idempotent) | 403, 404 |
| `GET /api/charging/sessions`, `GET /api/charging/sessions/{id}` | 200 | 403, 404 |
| `GET /api/charging/reservations/{reservationId}/session-status` | 200 | 403 |

### Billing Service (JWT on all endpoints)

| Method and path | Success | Errors |
|---|---|---|
| `GET /api/billing/bills[?sessionId=]` | 200 caller's bills (`[]` while the invoice is being prepared) | 401 |
| `GET /api/billing/bills/{billId}` | 200 | 403, 404 |

There is no endpoint to create or pay a bill; bills come only from the event. Full examples and error codes:
[charging-billing/api-contracts.md](charging-billing/api-contracts.md).

## 6. Database ownership and schema design

One database and one login role per service, created by `infra/postgres/init/01-create-service-databases.sh`.
`REVOKE ALL ... FROM PUBLIC` is applied, so for example `station_user` gets *permission denied* on
`reservation_db`. Services share data **only** through APIs and events, so IDs that point to another service
(`charging_point_id`, `reservation_id`, `session_id`) are plain columns without foreign keys.

| Database | Tables (main columns) | Schema management |
|---|---|---|
| `station_db` | `station` (id, name, address, latitude, longitude) · `charging_point` (id, station_id FK, connector_type, power_kw, price_per_kwh NUMERIC(10,2), currency, status) with CHECK constraints | Flyway `V1` schema, `V2` sample data (6 stations, 14 points) |
| `reservation_db` | `users` (id, email UNIQUE, password = BCrypt hash) · `reservations` (id, user_id, charging_point_id, start_time, end_time UTC, status `ACTIVE`/`CANCELLED`/`COMPLETED`, price_per_kwh, currency) · `charging_point_locks` (charging_point_id PK; one row per point, locked while a reservation is created) | Hibernate `ddl-auto=update` (Student 2's choice) |
| `charging_db` | `charging_sessions` (id, reservation_id **UNIQUE**, user_id, charging_point_id, status, power_kw, price_per_kwh, currency, started_at, ended_at, duration_seconds, energy_kwh, version) · `outbox_events` (event_id UNIQUE, session_id + event_type **UNIQUE**, payload, status `PENDING`/`SENT`, attempts, last_error) | Flyway `V1` |
| `billing_db` | `bills` (id, session_id **UNIQUE**, event_id, user_id, energy_kwh, price_per_kwh, amount NUMERIC(14,2), currency, payment_status `SIMULATED_PAID`, session_completed_at, created_at) | Flyway `V1` |

Money and energy use `BigDecimal`/`NUMERIC`, never floating point. Rounding: energy HALF_UP to 3 decimals,
amount HALF_UP to 2 decimals.

## 7. Communication flows

### 7.1 Main workflow: station to bill

```mermaid
sequenceDiagram
    actor U as Driver (browser)
    participant S as Station
    participant R as Reservation
    participant C as Charging
    participant MQ as RabbitMQ
    participant B as Billing
    U->>S: GET /api/stations?connectorType=CCS2
    U->>R: GET /api/charging-points/2/availability?start&end
    U->>R: POST /api/auth/login
    R-->>U: JWT (HS256, sub = userId)
    U->>R: POST /api/reservations (JWT)
    R->>S: GET /api/charging-points/2
    S-->>R: status, pricePerKwh, currency
    R-->>U: reservation ACTIVE, price locked
    U->>C: POST /api/charging/sessions {reservationId} (JWT)
    C->>R: GET /api/reservations/{id} (same JWT)
    R-->>C: owner, ACTIVE, window, price
    C-->>U: 201 session ACTIVE
    U->>C: POST /api/charging/sessions/{id}/stop
    C->>C: complete session + outbox row (one transaction)
    C-->>U: 200 COMPLETED, energy, duration
    C->>MQ: ChargingSessionCompleted (outbox publisher, confirms)
    MQ->>B: deliver
    B->>B: create bill once per session
    MQ->>R: deliver (own queue)
    R->>R: reservation COMPLETED, point free again
    U->>B: GET /api/billing/bills?sessionId= (polled by the UI)
```

### 7.2 Synchronous calls

| Caller → callee | Client | Timeouts | Retries |
|---|---|---|---|
| Reservation → Station `GET /api/charging-points/{id}` | Spring `RestClient` | connect 2 s, read 3 s | 2 attempts in total; only for network errors and 5xx. 4xx (for example 404) is not retried |
| Reservation → Charging `GET /api/charging/reservations/{id}/session-status` (before a cancel) | Spring `RestClient` | connect 2 s, read 3 s | 2 attempts in total; only for network errors and 5xx |
| Charging → Reservation `GET /api/reservations/{id}` | Spring `RestClient` | connect 2 s, read 3 s | 3 attempts in total (200 ms, 400 ms backoff) for 502/503/504 and connection errors; 404/403/500 and read timeouts are not retried |

Only `GET` requests are retried, because they are safe to repeat.

### 7.3 Asynchronous event

| Item | Value |
|---|---|
| Event | `ChargingSessionCompleted {eventId, sessionId, reservationId, userId, completedAt, energyKwh, pricePerKwh, currency}` |
| Publisher | Charging Service, via a transactional outbox (`outbox_events`), publisher confirms, mandatory flag |
| Exchange / routing key | `ev.charging.events` (topic) / `charging.session.completed` |
| Consumer 1 | Billing Service, queue `billing.charging-session-completed`, DLQ `billing.charging-session-completed.dlq`: creates the bill |
| Consumer 2 | Reservation Service, queue `reservation.charging-session-completed`, DLQ `reservation.charging-session-completed.dlq`: marks the reservation `COMPLETED` |
| Delivery | at least once to each queue; both consumers are idempotent |

The bill is created **only** from this event; no synchronous call creates bills. Full description:
[charging-billing/rabbitmq-events.md](charging-billing/rabbitmq-events.md).

### 7.4 Authentication

Reservation stores passwords as BCrypt hashes and issues HS256 JWTs signed with the shared `JWT_SECRET` (at
least 32 bytes; `sub` = user ID, 24 h validity). Charging and Billing validate tokens as OAuth2 resource servers
with the same secret. Station's read endpoints are public by team decision. The secret and all passwords come
from environment variables (`.env`, git-ignored); CI generates a random secret for each run.

## 8. Reliability: idempotency and failure handling

| Operation | Duplicate or concurrent request | Mechanism |
|---|---|---|
| Start charging | Returns the existing active session; never two sessions per reservation | `UNIQUE (reservation_id)`; a losing insert returns the winner |
| Stop charging | Returns the same result; exactly one completion event | `SELECT ... FOR UPDATE`, `UNIQUE (session_id, event_type)` in the outbox |
| Billing an event delivered twice | One bill; duplicate acknowledged | Existence check + `UNIQUE (session_id)` |
| Cancel reservation | Repeating returns `CANCELLED` again (same result) | Status changes only from `ACTIVE`, in one conditional `UPDATE` |
| Completing a reservation from an event delivered twice | Stays `COMPLETED`; duplicate acknowledged | Same conditional `UPDATE` |
| Create reservation | **Not idempotent**: a retried POST could create a second reservation for another window; the same window is rejected with 409 | Overlap check while holding a row lock per charging point (`SELECT ... FOR UPDATE` on `charging_point_locks`), so of several simultaneous requests only one succeeds; no idempotency key (known limitation) |

| Failure scenario | Behaviour | How to demonstrate |
|---|---|---|
| RabbitMQ down when charging stops | Stop still succeeds; event stays `PENDING` in the outbox and is published when the broker is back; exactly one bill | `docker compose stop rabbitmq`, stop a session, `docker compose start rabbitmq`, the invoice appears |
| Invalid event or repeated consumer failure | Not retried forever; moved to the dead-letter queue after 3 attempts | RabbitMQ UI, queue `…dlq` |
| Station unavailable during booking | Reservation answers 503 problem+json "Station Service is currently unavailable." | `docker compose stop station-service`, try to reserve |
| Charging unavailable during a cancel | Reservation answers 503 and does not cancel | `docker compose stop charging-service`, try to cancel |
| Reservation down when charging stops | The event waits in its queue; the reservation becomes `COMPLETED` when the service is back | `docker compose stop reservation-service` after starting a session |
| Reservation unavailable | Charging answers 503/504 with a clear message; station screens show "Unable to check" (not "booked") | `docker compose stop reservation-service`, open a station with a time window |
| A service missing behind nginx | nginx answers 502 and keeps serving the other routes | stop any service |
| Expired or forged JWT | 401 from every protected service; the UI ends the session and links to sign-in | edit the token in `sessionStorage` |

## 9. Key design decisions and trade-offs

| Decision | Reason | Trade-off |
|---|---|---|
| Four services with separate databases | Data ownership required by the brief; independent deployment | No cross-service joins; data copied where needed (price snapshot) |
| Price snapshot at reservation time | The price a user agreed to cannot change afterwards | Station price changes affect only new reservations |
| Availability served by Reservation, not Station | Reservation owns bookings; Station owns physical state only | The UI asks two services; the answer is a snapshot and is re-checked on submit |
| Transactional outbox for the event | Stopping a session must not fail or lose the event when RabbitMQ is down | Extra table and a scheduler; at-least-once delivery requires an idempotent consumer |
| nginx routing instead of a gateway service | Simpler, tested, one origin | No central auth or rate limiting (each service validates JWTs) |
| JWT validated by each service with a shared HS256 secret | No call to Reservation on every request | All services must keep the secret; rotating it signs everyone out |
| Hibernate DDL in Reservation, Flyway elsewhere | Student 2's existing choice, kept to change their code minimally | Reservation schema changes are not versioned |
| One PostgreSQL container with four databases (local) | Lower memory use on student laptops | Isolation is by role and database, not by server |

## 10. Deployment and testing

- **Local (reproducible):** `docker compose up -d --build --wait` starts PostgreSQL, RabbitMQ, the four
  services and the frontend; see the [README](../README.md).
- **CI:** GitHub Actions runs every service's tests, the frontend checks, builds all images, starts the stack
  and runs `scripts/e2e-smoke.sh`. After CI passes on `main`, a second workflow publishes the images to GHCR.
- **Hosted deployment (free tiers):** Azure Container Apps (Consumption plan, scale to zero, only the frontend
  public), Neon PostgreSQL with one project per service, CloudAMQP RabbitMQ; defined in
  `deploy/azure/main.bicep`. See [DEPLOYMENT.md](DEPLOYMENT.md). Docker Compose is the fallback.
- **Testing:** [TEST_REPORT.md](TEST_REPORT.md) and
  [charging-billing/test-report.md](charging-billing/test-report.md).

## 11. Known limitations

- Creating a reservation is not idempotent (no idempotency key).
- If a cancel and a start of charging arrive at the same moment, both can succeed: each service checks the other
  before it saves, without a shared lock. The session is then billed and the reservation stays `CANCELLED`.
- Reservation receives completion events only after it has started once, because it declares its own queue. Docker
  Compose guarantees this order. Sessions completed before this version do not change their reservation.
- The outbox publisher assumes a single Charging instance.
- Energy (fixed power × duration) and payment (`SIMULATED_PAID`) are simulated by design.
