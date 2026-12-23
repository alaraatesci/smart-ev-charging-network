# Test report: integrated system (Station, Reservation, Charging, Billing, shared frontend)

Date: 2026-12-10 · Machine: macOS (Apple Silicon), JDK 21.0.13, Node 26.14, Docker 29.10.1 via Colima,
Docker Compose 5.8.1. Branch `integration`. The backend tests were run again on 2026-12-23 (Windows 11, JDK 25).

The results below come from running the commands on the development machine. The same checks then ran in
**GitHub Actions** on pull request #1 (`integration` → `main`): all 6 jobs passed (backend for each of the four
services, frontend, and Docker build + end-to-end test).

## Summary

| Check | Command | Result |
|---|---|---|
| All backend tests (2026-12-23) | `./mvnw -pl <module> verify` for each service | **176 tests, 0 failed**: Station 38, Reservation 29, Charging 74, Billing 35. Without Docker, 169 passed and the 7 container tests were skipped (see below) |
| Frontend lint | `npm --prefix frontend run lint` | 0 errors, 0 warnings |
| Frontend tests | `npm --prefix frontend test` | **58 passed** (8 files) |
| Frontend production build | `npm --prefix frontend run build` | OK |
| Real Vite proxy routing | `npm --prefix frontend run verify:proxy` | **11/11 checks passed** |
| Compose validation | `docker compose config --quiet` | OK |
| Containers | `docker compose up -d --build --wait` | postgres, rabbitmq, station-, reservation-, charging-, billing-service, frontend all **healthy** |
| End-to-end test through nginx | `./scripts/e2e-smoke.sh` | **all checks passed** (see below) |
| Browser walk-through | in-app browser, http://localhost:5173 | Reserve -> sign-in prompt -> register -> login -> reservation (price locked) -> start charging -> stop -> invoice shown |
| CI workflow syntax | `actionlint .github/workflows/ci.yml` | OK |

**Backend tests on 2026-12-23 (Student 3).** On 2026-12-10 there were 161 tests, all passed. 15 Reservation tests were
added with the fixes listed in [INTEGRATION.md](INTEGRATION.md#later-fixes-added-by-student-3-on-2026-12-23), so there
are now 176. Seven of them need Docker and are skipped without it:

| Container tests | Count | Where they ran |
|---|---|---|
| RabbitMQ: Reservation 2, Charging 1, Billing 3 | 6 | Passed in a separate run with Docker on 2026-12-23 |
| PostgreSQL 17: Station | 1 | GitHub Actions, where Docker is available |

The four services were also run together with real RabbitMQ and PostgreSQL 17, without nginx
and Compose: a completed session completes the reservation and frees the point, a cancel during or after charging gets
409, a cancel while Charging is down gets 503, and an event sent while Reservation is down is processed after its
restart. The other rows of the table show the run of 2026-12-10. The output below is also from that run, so it does not
show the steps added to `e2e-smoke.sh` later; [DEPLOYMENT.md](DEPLOYMENT.md#6-verification) describes the run of 2026-12-23.

## End-to-end test (`scripts/e2e-smoke.sh`, real containers)

```
PASS  GET /api/stations
PASS  stations list has AVAILABLE charging points
PASS  register driver-a / login driver-a / register driver-b / login driver-b
PASS  reservations without a token -> 401
PASS  charging without a token -> 401
PASS  billing with an invalid token -> 401
PASS  found a free charging point via the availability endpoint
PASS  create reservation
PASS  reservation snapshots the Station price
PASS  availability is false after booking
PASS  overlapping reservation -> 409
PASS  another user's reservation -> 403
PASS  another user cannot start charging (403)
PASS  start charging
PASS  stop charging
PASS  session is COMPLETED
PASS  bill created asynchronously (Charging -> RabbitMQ -> Billing), payment SIMULATED_PAID
PASS  bill uses the reserved price
PASS  another user sees no bills
PASS  cancel reservation
All end-to-end checks passed.
```

The first run found one problem in the script itself: it compared prices as text (`7.50` vs `7.5000`). Prices
are now compared as numbers.

## Reservation Service tests (added during integration)

| Class | Level | Covers |
|---|---|---|
| `JwtServiceTest` (3) | Unit | HS256 header even for a 48-byte key, `sub` = user ID, tampered token and wrong issuer rejected, short secret rejected |
| `ReservationServiceTest` (11, Mockito) | Unit | Price/currency snapshot and ACTIVE status, overlap 409, out-of-order 409, Station 404 -> 404 and unreachable -> 503, invalid and past windows 400, owner-only read (403/404), cancel rules (409 after charging started or completed, 503 when Charging is unreachable, repeated cancel) |
| `ReservationApiIntegrationTest` (10, MockMvc, H2) | REST/API | register -> login -> reserve -> get by ID -> availability (overlap and end-exclusive) -> 409 -> other user 403 -> cancel; 401 without or with an invalid token; availability 400; duplicate register 409, wrong password 401; an `id` in the body cannot overwrite another reservation; 8 simultaneous requests for one window -> one 200, seven 409; completion event -> `COMPLETED` and point free, duplicate and unknown events; cancel while charging 409 |
| `ChargingClientTest` (2) | Unit | Session status contract, forwarded token, one retry for 5xx, none for 4xx |
| `ReservationRabbitMqContainerTest` (2, Testcontainers RabbitMQ) | Messaging | Event from the broker completes the reservation; invalid event goes to the dead-letter queue |
| `ReservationServiceApplicationTests` (1) | Context | Application starts with the test profile |

## Charging and Billing tests (Student 3)

Charging has 74 and Billing 35 tests: unit, persistence and MockMvc tests. The database is H2 in PostgreSQL mode with the
real Flyway migrations. Only the RabbitMQ tests use Testcontainers. Real PostgreSQL is covered by the Compose run and the
end-to-end test. Details: [charging-billing/test-report.md](charging-billing/test-report.md).

## Station Service tests (JUnit 5, Mockito, Spring Boot Test)

| Class | Level | Covers |
|---|---|---|
| `StationSearchCriteriaTest` (6) | Unit | Case-insensitive and hyphenated enums, blank filters, invalid connector or status with the allowed values, location longer than 100 characters |
| `StationServiceTest` (6, Mockito) | Unit | Entity to DTO mapping with points, tariff fields, 404 for station and point, out-of-order point, empty result, sorted query |
| `StationRepositoryTest` (8, `@DataJpaTest`, H2 + Flyway) | Persistence | Sample data loaded, case-insensitive address search, Turkish `İ`/`ı` folding, LIKE wildcards matched literally, **same-point rule for combined filters**, out-of-order filter, point ordering, persisting BigDecimal values |
| `PostgresIntegrationTest` (1, Testcontainers PostgreSQL 17) | Persistence | Flyway migrations and the combined filter on real PostgreSQL |
| `StationApiIntegrationTest` (17, MockMvc, full context) | REST/API | List, each filter, combined filters, empty `[]`, invalid filters (400 problem+json), detail with an out-of-order point, missing station or point (404), non-numeric, zero and negative IDs (400), point detail with price and currency, availability path **not** served by Station (404), OpenAPI document and Swagger UI load, health UP |

Authorization failures: not applicable. The team decision is that all Station endpoints are public reads and
there are no protected Station operations.

## Frontend tests (Vitest, Testing Library)

| File | Covers |
|---|---|
| `lib/timeWindow.test.js` | Empty, incomplete, start ≥ end (end exclusive), unparsable values, ISO UTC normalisation, datetime-local conversion |
| `lib/mapWithConcurrency.test.js` | Never more than N requests in flight, order preserved |
| `api/client.test.js` | Query building, problem+json → `ApiError`, network error, bearer token from the auth provider |
| `api/availability.test.js` | Exact route and parameters, `true` → available, `false` → unavailable, 503, network error or malformed body → **unknown**, deduplication, bounded parallel requests |
| `proxyRoutes.test.js` | 15 URL → service cases (including `/api/charging/**`, `/api/billing/**`, `/api/auth/register`). Availability goes to Reservation and must be listed before the Station prefix. Environment variables override targets |
| `pages/StationListPage.test.jsx` | Rendering of address, connector, power, price and status. Filters sent to the API, empty state, API error with retry, invalid date range (no Reservation call), available, booked and unknown shown separately, out-of-order points not checked, connector-filtered checks, the "only bookable" option keeps unknown and hides fully booked stations, Reserve link and disabled state |
| `pages/StationDetailPage.test.jsx` | Detail with an out-of-order point, 404 "Station not found", invalid ID (no request), entering a window and getting availability results, Reserve click opening the reservation page with the point and the window |
| `features/teamFlows.test.jsx` | Sign-in prompt with redirect, login (no token sent, session stored, redirect), login error, reservation POST with ISO UTC times and bearer token, 409 message, list/cancel/Start charging link, 401 ends the session, start/stop charging and invoice polling, billing history |

## Routing verification with stubs (`frontend/scripts/verify-proxy.mjs`)

This script starts the **real Vite dev server** with stub backends. Results:

```
PASS  GET /api/charging-points/2 -> Station
PASS  GET /api/stations?... -> Station
PASS  GET /api/stations/1 -> Station
PASS  GET /api/charging-points/2/availability -> Reservation (available)  ({"available":true})
PASS  GET /api/charging-points/3/availability -> Reservation (unavailable)  ({"available":false})
PASS  Station stub never received an availability request
PASS  GET /api/charging/sessions/1 -> Charging
PASS  GET /api/billing/bills -> Billing
PASS  Reservation error is passed through as 503 problem+json  (status 503)
PASS  Point detail still routes to Station while Reservation fails
PASS  Reservation down -> proxy returns an error status (UI shows "Unable to check")  (status 502)
```

## Real vs simulated dependencies

| Dependency | In these tests |
|---|---|
| Station, Reservation, Charging, Billing services, PostgreSQL 17, RabbitMQ 4, nginx routing, JWT | **Real** in the Compose run, the end-to-end test and the browser walk-through |
| Charging energy and payment | **Simulated** by design (fixed power x duration, `SIMULATED_PAID`) |
| Backend unit/API tests | H2 in PostgreSQL mode; one Station test uses real PostgreSQL 17 and six tests use real RabbitMQ (Testcontainers). Station Service mocked in Reservation's API tests |
| Frontend unit tests | `fetch` stubs |
| Availability stub (`dev-stubs/`) | Only in `verify:proxy`, to prove the routing; not used by Compose any more |

Earlier Station-only checks (Compose smoke tests, database isolation between service roles, Flyway history,
"Unable to check" state with a failing Reservation) are in the Git history of this file (2026-12-07).

## Issues found and fixed during verification

1. `currency CHAR(3)` failed Hibernate schema validation, so it was changed to `VARCHAR(3)`.
2. On a JVM with a Turkish default locale, H2 `LOWER('I')` returns `ı`, which broke the case-insensitive search.
   Tests now run with `-Duser.language=en`, the container sets the same option, and the search folds `İ`/`ı` to
   `i`.
3. ProblemDetail responses from the custom handlers had no `instance` field. It is now set from the request URI.
4. Shellcheck warnings (pipefail with `grep -q`) in the CI smoke step were fixed by using here-strings.
5. Integration: Student 2's tokens used HS384 for long secrets and a non-ID subject, so Charging and Billing
   rejected them; zone-less reservation times did not match Charging's UTC checks; Charging needed
   `GET /api/reservations/{id}`. Fixed in Reservation (see [INTEGRATION.md](INTEGRATION.md)).
6. Integration: three of Student 3's React effects failed the shared lint rule `react-hooks/set-state-in-effect`;
   rewritten with the same behaviour.

## Known limitations

See the [README](../README.md#known-limitations) and [INTEGRATION.md](INTEGRATION.md#known-limitations).
