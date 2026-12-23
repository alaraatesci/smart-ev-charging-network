# Charging and Billing (Student 3)

Scope: **Charging Service**, **Billing Service**, the **RabbitMQ** event flow between them, and the React
screens for **charging**, **charging history** and **billing history**.

| Document | Content |
|---|---|
| [api-contracts.md](api-contracts.md) | REST endpoints, JSON examples, error format, Reservation API and JWT expectations |
| [rabbitmq-events.md](rabbitmq-events.md) | Exchange, routing key, queues, event example, outbox, retries, dead-letter queue |
| [INTEGRATION.md](../INTEGRATION.md) | How the three parts were joined |
| [test-report.md](test-report.md) | Test scope, actual results, what is not verified yet |
| [demo-script.md](demo-script.md) | Charging and Billing part of the class demo |
| [ai-assistance.md](ai-assistance.md) | Disclosure of AI assistance |

## Architecture

```
 Browser (React, Vite :5173)
   |  /api/charging/**  (nginx or Vite)       /api/billing/**  (nginx or Vite)
   v                                          v
 Charging Service :8083 ---- REST (RestClient, JWT forwarded) ----> Reservation Service :8082
   |  charging_db (PostgreSQL)                                      (Student 2)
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
| `frontend/src/features/charging/`, `frontend/src/features/billing/` | React screens in the shared frontend |
| `docs/charging-billing/` | This documentation |

## Prerequisites

| Tool | Version | Needed for |
|---|---|---|
| JDK | 21 or newer (tested with JDK 25) | building and testing the services |
| Maven | none - use the included Maven Wrapper (`mvnw` / `mvnw.cmd`) | |
| Docker Desktop | with Docker Compose v2 | PostgreSQL, RabbitMQ, the full local demo, real-broker tests |
| Node.js | 22 or newer | React screens |

## Configuration

All environment-specific values are environment variables; secrets have **no defaults** and are never committed.

| Variable | Service | Default | Notes |
|---|---|---|---|
| `JWT_SECRET` | both | - (required) | HS256 secret, at least 32 bytes, identical to the token issuer |
| `JWT_ISSUER`, `JWT_AUDIENCE` | both | empty | validated only when set |
| `JWT_USER_ID_CLAIM` | both | `sub` | claim that carries the user ID |
| `CHARGING_SERVICE_PORT` / `BILLING_SERVICE_PORT` | | `8083` / `8084` | |
| `CHARGING_DB_URL`, `CHARGING_DB_USERNAME`, `CHARGING_DB_PASSWORD` | Charging | `jdbc:postgresql://localhost:5432/charging_db`, `charging_user`, - | |
| `BILLING_DB_URL`, `BILLING_DB_USERNAME`, `BILLING_DB_PASSWORD` | Billing | `jdbc:postgresql://localhost:5432/billing_db`, `billing_user`, - | |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | both | `localhost`, `5672`, `ev_app`, - | |
| `RESERVATION_SERVICE_URL` | Charging | `http://localhost:8082` | `http://reservation-service:8082` inside the team Compose |
| `RESERVATION_CONNECT_TIMEOUT`, `RESERVATION_READ_TIMEOUT`, `RESERVATION_MAX_ATTEMPTS` | Charging | `2s`, `3s`, `3` | |
| `RESERVATION_APPROVED_STATUSES` | Charging | `CONFIRMED` | comma-separated statuses that allow charging; the team Compose sets `ACTIVE` |
| `CHARGING_SIMULATION_POWER_KW` | Charging | `22` | `720` makes 1 minute = 12 kWh, useful for a demo |

Template: the root [`.env.example`](../../.env.example).

## Start and stop

Both services run in the team Docker Compose stack. Setup, start and stop: [README](../../README.md).

| URL | |
|---|---|
| http://localhost:8083/swagger-ui.html | Charging Service Swagger UI |
| http://localhost:8084/swagger-ui.html | Billing Service Swagger UI |
| http://localhost:8083/actuator/health | health (also `/liveness`, `/readiness`) |
| http://localhost:15672 | RabbitMQ management UI (user/password from `.env`) |

React routes (http://localhost:5173): `/charging?reservationId={id}`, `/charging/sessions/{id}`, `/charging/history`,
`/billing/history`.

## Tests

```powershell
.\mvnw.cmd -pl charging-service,billing-service verify
```

The Maven tests use H2 in PostgreSQL mode and a real local HTTP stub; they need no Docker. Tests marked
`*RabbitMqContainerTest` use Testcontainers and run automatically when Docker is available (otherwise skipped).

## Known limitations

* The outbox publisher assumes a single Charging Service instance (no row locking between publisher instances).
* Payments are simulated (`SIMULATED_PAID`); amounts are stored with 2 decimals.
* Cancelling a reservation and starting charging at the same moment is not fully coordinated yet
  (see [INTEGRATION.md](../INTEGRATION.md)).
* See [test-report.md](test-report.md) for the checks that are not verified yet.
