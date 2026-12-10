# Charging and Billing (Student 3)

> **Integration note (added by Student 1 on 2026-12-10).** This document was written by Student 3 before the
> integration, against a local Reservation stub. In the integrated repository: the `charging-billing-local/` and `charging-billing-ui/` folders
> were replaced by the root `docker-compose.yml` and the shared `frontend/`; the real Reservation Service is used
> (no stub, no demo tokens) and Charging accepts its status `ACTIVE` (`RESERVATION_APPROVED_STATUSES=ACTIVE`).
> Current setup and test results: [README](../../README.md), [INTEGRATION](../INTEGRATION.md),
> [TEST_REPORT](../TEST_REPORT.md).

Scope: **Charging Service**, **Billing Service**, the **RabbitMQ** event flow between them, and the React
screens for **charging**, **charging history** and **billing history**.

| Document | Content |
|---|---|
| [api-contracts.md](api-contracts.md) | REST endpoints, JSON examples, error format, Reservation API and JWT expectations |
| [rabbitmq-events.md](rabbitmq-events.md) | Exchange, routing key, queues, event example, outbox, retries, dead-letter queue |
| [INTEGRATION.md](../INTEGRATION.md) | What Student 1 (Compose, proxy, CI) and Student 2 (Reservation, JWT, link) need |
| [test-report.md](test-report.md) | Test scope, actual results, what is not verified yet |
| [demo-script.md](demo-script.md) | Short script for the class demonstration |
| [ai-assistance.md](ai-assistance.md) | Disclosure of AI assistance |

## Architecture

```
 Browser (React, Vite :5173)
   |  /api/charging/**  (Vite proxy)          /api/billing/**  (Vite proxy)
   v                                          v
 Charging Service :8083 ---- REST (RestClient, JWT forwarded) ----> Reservation Service :8082
   |  charging_db (PostgreSQL)                                      (Student 2; local stub in the demo)
   |  outbox_events --(publisher confirms)--> RabbitMQ exchange ev.charging.events
   |                                              | routing key charging.session.completed
   |                                              v
   |                                        queue billing.charging-session-completed --> DLQ on failure
   |                                              |
   |                                              v
   +------------------------------------- Billing Service :8084
                                             billing_db (PostgreSQL)
```

* Each service is an independent Spring Boot 4.2 / Java 21 Maven project with its own database
  (`charging_db`, `billing_db`) and its own database user. Neither service can connect to the other database.
* Charging calls Reservation Service synchronously (timeouts + bounded retries). Billing is driven only by the
  asynchronous `ChargingSessionCompleted` event; there is no synchronous call to create a bill.
* All `/api/**` endpoints require an HS256-signed JWT. The user ID comes from the `sub` claim.

## Folder layout

| Path | Content |
|---|---|
| `charging-service/` | Charging Service (Maven project, Dockerfile, tests) |
| `billing-service/` | Billing Service (Maven project, Dockerfile, tests) |
| `charging-billing-ui/` | Standalone Vite + React app with only the three Student 3 screens (to merge into `frontend/`) |
| `charging-billing-local/` | Local Docker Compose (PostgreSQL, RabbitMQ, both services), `.env.example`, DB init script, **demo-only** reservation stub, demo scripts |
| `docs/charging-billing/` | This documentation |

The shared files owned by Student 1 (`frontend/`, root `docker-compose.yml`, root `.env.example`, root
`README.md`) were not changed.

## Prerequisites

| Tool | Version | Needed for |
|---|---|---|
| JDK | 21 or newer (tested with JDK 25) | building and testing the services |
| Maven | none - use the included Maven Wrapper (`mvnw` / `mvnw.cmd`) | |
| Docker Desktop | with Docker Compose v2 | PostgreSQL, RabbitMQ, the full local demo, real-broker tests |
| Node.js | current LTS (20.19+ or 22.12+) | React screens |

## Configuration

All environment-specific values are environment variables; secrets have **no defaults** and are never committed.

| Variable | Service | Default | Notes |
|---|---|---|---|
| `JWT_SECRET` | both (+ stub) | - (required) | HS256 secret, at least 32 bytes, identical to the token issuer |
| `JWT_ISSUER`, `JWT_AUDIENCE` | both | empty | validated only when set |
| `JWT_USER_ID_CLAIM` | both | `sub` | claim that carries the user ID |
| `CHARGING_SERVICE_PORT` / `BILLING_SERVICE_PORT` | | `8083` / `8084` | |
| `CHARGING_DB_URL`, `CHARGING_DB_USERNAME`, `CHARGING_DB_PASSWORD` | Charging | `jdbc:postgresql://localhost:5432/charging_db`, `charging_user`, - | |
| `BILLING_DB_URL`, `BILLING_DB_USERNAME`, `BILLING_DB_PASSWORD` | Billing | `jdbc:postgresql://localhost:5432/billing_db`, `billing_user`, - | |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | both | `localhost`, `5672`, `ev_app`, - | |
| `RESERVATION_SERVICE_URL` | Charging | `http://localhost:8082` | `http://reservation-service:8082` inside the team Compose |
| `RESERVATION_CONNECT_TIMEOUT`, `RESERVATION_READ_TIMEOUT`, `RESERVATION_MAX_ATTEMPTS` | Charging | `2s`, `3s`, `3` | |
| `RESERVATION_APPROVED_STATUSES` | Charging | `CONFIRMED` | comma-separated statuses that allow charging |
| `CHARGING_SIMULATION_POWER_KW` | Charging | `22` | the demo uses `720` (1 minute = 12 kWh) |

Template: the root [`.env.example`](../../.env.example).

## Start and stop (Docker Compose)

```powershell
cd charging-billing-local
if (-not (Test-Path .env)) { Copy-Item .env.example .env }   # then replace every change-me value
docker compose --profile demo up --build -d
docker compose ps
```

| URL | |
|---|---|
| http://localhost:8083/swagger-ui.html | Charging Service Swagger UI |
| http://localhost:8084/swagger-ui.html | Billing Service Swagger UI |
| http://localhost:8083/actuator/health | health (also `/liveness`, `/readiness`) |
| http://localhost:15672 | RabbitMQ management UI (user/password from `.env`) |

Stop: `docker compose --profile demo down` (keeps data) or `docker compose --profile demo down -v` (deletes the
database and broker volumes).

Without `--profile demo` the reservation stub is not started; set `RESERVATION_SERVICE_URL` to the real
Reservation Service instead.

## React screens

```powershell
cd charging-billing-ui
npm install
npm run dev:demo     # demo mode: shows the "Demo sign-in" panel (token from the local stub)
# npm run dev        # normal mode: expects a token from the team login
```

Open http://localhost:5173. Routes: `/charging?reservationId=42`, `/charging/sessions/{id}`,
`/charging/history`, `/billing/history`.

## Tests

```powershell
cd charging-service; .\mvnw.cmd verify
cd ..\billing-service; .\mvnw.cmd verify
cd ..\charging-billing-ui; npm run lint; npm run build
```

The Maven tests use H2 in PostgreSQL mode and a real local HTTP stub; they need no Docker. Tests marked
`*RabbitMqContainerTest` use Testcontainers and run automatically when Docker is available (otherwise skipped).

## Local demo

1. Start the environment (see above) and the React app (`npm run dev:demo`).
2. `.\scripts\demo.ps1` in `charging-billing-local`: token -> start -> 60 s -> stop -> invoice
   (12.000 kWh x 8.00 TRY = 96.00 TRY).
3. `.\scripts\broker-outage-demo.ps1`: RabbitMQ is stopped before the session is stopped; the event waits in
   the outbox and the invoice appears after RabbitMQ is started again.

Demo reservations (local stub only): `42` and `100`-`199` are valid now for `demo-user-1`; `43` expired; `44`
belongs to `demo-user-2`; `45` cancelled; `46` has no locked price; `99` answers too slowly (504).

## Known limitations

* The full station -> reservation -> charging -> billing workflow has **not** been run with the real Station and
  Reservation services yet; the demo uses the local reservation stub.
* The outbox publisher assumes a single Charging Service instance (no row locking between publisher instances).
* Payments are simulated (`SIMULATED_PAID`); amounts are stored with 2 decimals.
* Cancelling a reservation and starting charging at the same moment is not fully coordinated yet
  (see [INTEGRATION.md](../INTEGRATION.md)).
* See [test-report.md](test-report.md) for the checks that are not verified yet.
