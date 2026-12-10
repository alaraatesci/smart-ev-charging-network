# Test report (Student 3: Charging and Billing)

> **Integration note (added by Student 1 on 2026-12-10).** This document was written by Student 3 before the
> integration, against a local Reservation stub. In the integrated repository: the `charging-billing-local/` and `charging-billing-ui/` folders
> were replaced by the root `docker-compose.yml` and the shared `frontend/`; the real Reservation Service is used
> (no stub, no demo tokens) and Charging accepts its status `ACTIVE` (`RESERVATION_APPROVED_STATUSES=ACTIVE`). The
> results below are Student 3's own runs from 2026-12-05.
> Current setup and test results: [README](../../README.md), [INTEGRATION](../INTEGRATION.md),
> [TEST_REPORT](../TEST_REPORT.md).

Date: 2026-12-05. Machine: Windows 11 (8 GB RAM), JDK 25.0.4 (JetBrains Runtime from IntelliJ IDEA; code compiled
for Java 21), Maven 3.10.0 through the Maven Wrapper, Node.js 26.14.0 with npm 11.21.3, Docker Desktop 4.101.0
(Docker Engine 29.10.1, WSL 2 backend, per-user installation).

## Summary

| Check | Command | Result |
|---|---|---|
| Charging Service build + tests | `cd charging-service; .\mvnw.cmd -B verify` | **BUILD SUCCESS**: 74 run, 0 failures, 0 errors, 0 skipped |
| Billing Service build + tests | `cd billing-service; .\mvnw.cmd -B verify` | **BUILD SUCCESS**: 35 run, 0 failures, 0 errors, 0 skipped |
| React install (CI style) | `cd charging-billing-ui; npm ci` | 154 packages, 0 vulnerabilities (`npm audit`) |
| React lint | `npm run lint` | 0 problems |
| React production build | `npm run build` | success (JS 276 kB, 87 kB gzip) |
| Docker images and Compose stack | `cd charging-billing-local; docker compose --profile demo up --build -d --wait` | both images built; postgres, rabbitmq, charging-service and billing-service **healthy**, reservation stub running |
| Flyway on real PostgreSQL | service logs | `V1` applied on PostgreSQL 17.12 for `charging_db` and `billing_db`; Hibernate `validate` passed |
| RabbitMQ topology | `rabbitmqctl list_queues` / `list_bindings` | queue and DLQ durable, DLX arguments set, binding `charging.session.completed` |
| End-to-end demo | `.\scripts\demo.ps1 -ReservationId 160` | session 60 s -> **12.000 kWh -> bill 96.00 TRY, `SIMULATED_PAID`**, bill visible about 2 s after stop |
| Broker outage demo | `.\scripts\broker-outage-demo.ps1 -ReservationId 171` | stop succeeded with RabbitMQ down; outbox row `PENDING` (`Broker unavailable ...`); after restart `SENT` (6 attempts) and exactly one bill (4.000 kWh -> 32.00 TRY) |
| Error cases on the live stack | REST calls with demo tokens | 43 -> 422 `RESERVATION_EXPIRED`; 44 -> 403 `RESERVATION_OWNED_BY_ANOTHER_USER`; 45 -> 422 `RESERVATION_NOT_CONFIRMED`; 46 -> 422 `RESERVATION_PRICE_INVALID`; 999 -> 404 `RESERVATION_NOT_FOUND`; 99 -> 504 `RESERVATION_SERVICE_TIMEOUT` after 3.1 s; no token -> 401 `AUTHENTICATION_REQUIRED`; forged token -> 401 `INVALID_TOKEN`; repeated start -> 201 then 200; start after completion -> 409; other user's bill -> 403 |
| React screens in a browser | `npm run dev:demo`, built-in browser of the Claude desktop app | demo sign-in, start charging (reservation 190), live timer, stop, "Preparing your invoice..." then bill 33.60 TRY (21 s, 4.200 kWh), charging history, billing history, error message for reservation 43; no JavaScript errors in the console |
| Swagger / OpenAPI | `GET /swagger-ui.html`, `GET /v3/api-docs` | 200 on both services |
| Demo token of the reservation stub | token checked with Spring's `NimbusJwtDecoder` (HS256) | valid, `sub=demo-user-1`; a different secret is **rejected** |
| Secrets | search of all new files | only test-only secrets in `src/test`; `charging-billing-local/.env` (random local values) is ignored by Git |

## What the tests cover

Backend tests run against H2 in PostgreSQL mode (same Flyway migrations) and, for the Reservation API, a real local
HTTP server (JDK `HttpServer`) instead of mocks, so timeouts, retries and HTTP errors are exercised for real. The
`*RabbitMqContainerTest` classes start a real RabbitMQ 4 broker with Testcontainers.

### Charging Service (74)

| Test class | Tests | Covers |
|---|---|---|
| `EnergyCalculatorTest` | 6 | kWh formula, 720 kW x 60 s = 12 kWh, HALF_UP to 3 decimals, zero duration, invalid input, completion only once |
| `ReservationEligibilityValidatorTest` | 8 | confirmed + owner + window, start inclusive / end exclusive, not started, expired, other user, not confirmed, missing price, invalid currency |
| `ChargingSessionServiceTest` (Mockito) | 11 | locked price copied, repeated start without second Reservation call, insert race returns winner, completed -> 409, other user -> 403, stop creates one outbox event, repeated stop, nothing saved when Reservation fails |
| `ReservationClientTest` | 9 | bearer token forwarded, 404/403 without retry, 503 and connection refused retried at most 3 times, 500 not retried, slow response -> timeout without retry, incomplete data -> 502, unapproved status |
| `ChargingSessionCompletedPublisherTest` (Mockito) | 5 | event marked `SENT` only after ack + routed; stays `PENDING` on nack, no confirm, unroutable return, broker down |
| `ChargingPersistenceTest` | 3 | session mapping, one session per reservation, one completion event per session (database constraints) |
| `ChargingSessionApiIntegrationTest` (MockMvc, full context) | 29 | start/stop/read/history/session-status, locked tariff even if the reservation price changes later, 401 for missing / malformed / expired / wrong-signature / no-`sub` tokens, 403, 404, 409, 422 cases, 400 for invalid input, 503 after bounded retries, 504 saves nothing, health and OpenAPI public |
| `ChargingSessionConcurrencyIntegrationTest` | 2 | concurrent starts -> one session; concurrent stops -> one completion and one outbox event |
| `OutboxPublisherRabbitMqContainerTest` (Testcontainers) | 1 | real broker: event stays `PENDING` while unroutable (`NO_ROUTE`), then is delivered exactly once |

### Billing Service (35)

| Test class | Tests | Covers |
|---|---|---|
| `InvoiceCalculatorTest` | 4 | 12 kWh x 8 TRY = 96.00 TRY, HALF_UP to 2 decimals, zero energy, invalid values |
| `BillingServiceTest` (Mockito) | 4 | `SIMULATED_PAID` bill from the event price, duplicate returns existing bill, 404, 403 |
| `ChargingSessionCompletedEventValidatorTest` | 4 | valid event, missing/invalid fields, missing price, empty body |
| `RabbitMqConfigTest` | 3 | invalid event and unreadable JSON are not retried; transient database failure is retried |
| `ChargingSessionCompletedListenerIntegrationTest` | 4 | event -> bill with locked tariff, duplicate delivery -> one bill, concurrent duplicates -> one bill and no failure, invalid event rejected for the DLQ |
| `BillPersistenceTest` | 2 | exact decimals, one bill per session (constraint) |
| `BillingApiIntegrationTest` (MockMvc) | 11 | list newest first, only own bills, filter by session, empty list while pending, 404, 403, 400, 401 (missing / expired / forged token), health and OpenAPI public |
| `BillingRabbitMqContainerTest` (Testcontainers) | 3 | real broker: event -> bill and duplicate ignored; invalid event -> DLQ; unreadable JSON -> DLQ |

## Not verified (and why)

| Check | Blocker | How to run it |
|---|---|---|
| Full workflow with the real Station and Reservation services and Student 2's login | services do not exist yet; the local reservation stub was used | after Student 1 and Student 2 deliver; see [INTEGRATION.md](../INTEGRATION.md) |
| CI pipeline on GitHub | nothing pushed (by decision) | sample workflow in [INTEGRATION.md](../INTEGRATION.md) |

## Problems found and fixed

During development (no Docker or Node.js yet):

* wrong RabbitMQ starter for Spring Boot 4.2 (AMQP 1.0 client instead of RabbitMQ);
* test data leaking between test classes through the shared in-memory H2 database (clean-up before each
  persistence test);
* a deprecated Spring AMQP exception class and an unused variable.

With Docker and Node.js installed (2026-12-05):

* `OutboxPublisherRabbitMqContainerTest` failed against RabbitMQ 4: the test declared a non-durable, non-exclusive
  queue, which RabbitMQ 4 rejects by default (deprecated feature `transient_nonexcl_queues`). Only the test was
  affected (Billing's real queues are durable); the test queue is now durable.
* `demo.ps1` and `broker-outage-demo.ps1` miscounted bills in Windows PowerShell 5.1, which returns a JSON array
  as one object, so the scripts did not wait for the invoice. The arrays are now unrolled.
* `broker-outage-demo.ps1` stopped when its output was redirected, because Windows PowerShell 5.1 treats the
  progress messages that `docker compose` writes to stderr as errors. Docker calls now go through a helper that
  checks the exit code instead.

## Notes

* `npm` warns that ESLint 9 is no longer supported (ESLint 10 is current). Newer major versions also exist for
  Vite (8), React Router (8) and `@vitejs/plugin-react` (6). Lint and build pass with the versions in
  `package-lock.json`; upgrading is left to the team, together with the shared frontend's versions.
* `npm` reports that `esbuild`'s install script was not run (npm's install-script allow list). The build works
  without it because esbuild's Windows binary comes as a separate package.
* Mockito prints a JDK warning about dynamically attaching its agent. It does not affect the results.
