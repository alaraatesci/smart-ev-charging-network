# Test report: Student 1 scope (Station Service, station screens, routing, Compose, CI)

Date: 2026-12-07 · Machine: macOS (Apple Silicon), JDK 21.0.13, Node 26.14 / npm 11.21, Docker 29.5.2 via Colima,
Docker Compose 5.8.1.

**Local verification only.** No GitHub Actions run has been observed yet (the workflow runs on pull requests and
pushes to `main`). Every result below comes from running the commands on the development machine.

## Summary

| Check | Command | Result |
|---|---|---|
| Station Service unit + integration tests | `./mvnw clean verify` | **38 passed**, 0 failed, 0 skipped |
| Frontend lint | `npm --prefix frontend run lint` | 0 errors, 0 warnings |
| Frontend tests | `npm --prefix frontend test` | **46 passed** (7 files) |
| Frontend production build | `npm --prefix frontend run build` | OK |
| Real Vite proxy routing | `npm --prefix frontend run verify:proxy` | **11/11 checks passed** |
| Compose validation | `docker compose config -q` (+ `--profile reservation-stub`) | OK |
| Containers | `docker compose --profile reservation-stub up -d --build --wait` | postgres, rabbitmq, station-service, frontend, reservation-stub all **healthy** |
| Smoke tests on running containers | `curl` (see below) | all as expected |
| Browser demo against the Compose stack | in-app browser, http://localhost:5173 | list, filters, window, detail, Reserve handoff, error state OK |
| Local `spring-boot:run` against Compose PostgreSQL | README option B | health UP, data served, Swagger UI redirect OK |
| CI workflow syntax | `actionlint .github/workflows/ci.yml` | OK |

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
| `proxyRoutes.test.js` | 12 URL → service cases. Availability goes to Reservation and must be listed before the Station prefix. Environment variables override targets |
| `pages/StationListPage.test.jsx` | Rendering of address, connector, power, price and status. Filters sent to the API, empty state, API error with retry, invalid date range (no Reservation call), available, booked and unknown shown separately, out-of-order points not checked, connector-filtered checks, the "only bookable" option keeps unknown and hides fully booked stations, Reserve link and disabled state |
| `pages/StationDetailPage.test.jsx` | Detail with an out-of-order point, 404 "Station not found", invalid ID (no request), entering a window and getting availability results, Reserve click opening the handoff page with `chargingPointId`, `start`, `end` |

## Routing verification with stubs (`frontend/scripts/verify-proxy.mjs`)

This script starts the **real Vite dev server** with stub backends. Results:

```
PASS  GET /api/charging-points/2 -> Station
PASS  GET /api/stations?... -> Station
PASS  GET /api/stations/1 -> Station
PASS  GET /api/charging-points/2/availability -> Reservation (available)  ({"available":true})
PASS  GET /api/charging-points/3/availability -> Reservation (unavailable)  ({"available":false})
PASS  Station stub never received an availability request
PASS  GET /api/charging-sessions/1 -> Charging
PASS  GET /api/bills -> Billing
PASS  Reservation error is passed through as 503 problem+json  (status 503)
PASS  Point detail still routes to Station while Reservation fails
PASS  Reservation down -> proxy returns an error status (UI shows "Unable to check")  (status 502)
```

## Docker Compose smoke tests (real containers)

| Request | Result |
|---|---|
| `:8081/api/stations` · `?connectorType=CHADEMO&status=AVAILABLE` · `?location=Trabzon` | 200 with 6 stations · 200 with station 4 only · 200 `[]` |
| `:8081/api/stations?connectorType=TESLA` · `:8081/api/stations/999` | 400 / 404 `application/problem+json` |
| `:8081/api/charging-points/2` · `/v3/api-docs` · `/swagger-ui/index.html` | 200 (price 11.90 TRY) · 200 · 200 |
| `:5173/stations/1` (SPA route through nginx) | 200 `index.html` |
| `:5173/api/charging-points/2` | 200 from Station |
| `:5173/api/charging-points/{2,3}/availability?...` | 200 `{"available":true}` / `{"available":false}`, header `X-Stub: reservation-availability` |
| `:5173/api/charging-points/3/availability` with start > end | 400 problem+json from the stub |
| `:5173/api/charging-sessions/1` (Charging service not present) | 502, and nginx keeps running |
| `:5173/api/unknown` | 404 problem+json |
| Database isolation | `station_db`, `reservation_db`, `charging_db` and `billing_db` are each owned by their own role. `station_user` → `reservation_db`: *permission denied* |
| Flyway history in `station_db` | V1 create station schema, V2 insert sample data |
| Stub in error mode (`RESERVATION_STUB_MODE=error`) | The UI shows "Unable to check" and a warning, Reserve stays enabled, and the point is not shown as booked |

## Real vs simulated dependencies

| Dependency | In these tests |
|---|---|
| Station Service, PostgreSQL 17, nginx routing, RabbitMQ container | **Real** |
| Reservation availability API | **Simulated**: `dev-stubs/reservation-availability-stub.mjs` (explicit `reservation-stub` profile or test scripts), and `fetch` stubs in the unit tests |
| Reservation screens, login and JWT | **Not present.** Placeholder route shows the handoff parameters |
| Charging and Billing services, RabbitMQ event flow | **Not present.** Only routing to a missing service (502) was checked |

The full station-to-invoice end-to-end workflow can only be verified once Student 2's and Student 3's services
are integrated.

## Issues found and fixed during verification

1. `currency CHAR(3)` failed Hibernate schema validation, so it was changed to `VARCHAR(3)`.
2. On a JVM with a Turkish default locale, H2 `LOWER('I')` returns `ı`, which broke the case-insensitive search.
   Tests now run with `-Duser.language=en`, the container sets the same option, and the search folds `İ`/`ı` to
   `i`.
3. ProblemDetail responses from the custom handlers had no `instance` field. It is now set from the request URI.
4. Shellcheck warnings (pipefail with `grep -q`) in the CI smoke step were fixed by using here-strings.

## Known limitations

See the [README](../README.md#known-limitations).
