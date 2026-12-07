# Smart EV Charging Network (COMP301, Fall 2026)

A microservice system that lets EV drivers browse charging stations, reserve a charging point, run a
simulated charging session and receive a simulated bill.

This repository currently contains **Student 1's scope**: Station Service, the station screens, the shared
React shell and API routing, and the shared Docker Compose and GitHub Actions setup. Reservation (Student 2)
and Charging/Billing (Student 3) have documented integration points. See [docs/INTEGRATION.md](docs/INTEGRATION.md).

| Document | Contents |
|---|---|
| [docs/STATION_API.md](docs/STATION_API.md) | Station API, examples, errors, data ownership, availability and pricing handoffs |
| [docs/INTEGRATION.md](docs/INTEGRATION.md) | Contracts and steps for Student 2 and Student 3 (routes, proxy, Compose, CI, React) |
| [docs/TEST_REPORT.md](docs/TEST_REPORT.md) | Test scope, the checks that were actually run, and their results |
| [docs/DEMO.md](docs/DEMO.md) | Reproducible demo script |

## Architecture

```
Browser ──► React app (Vite dev server :5173  |  nginx container :5173 in Compose)
              │  same-origin /api/** calls, routed by path (frontend/proxy-routes.js, nginx template)
              ├─ /api/charging-points/{id}/availability ──► Reservation Service :8082  (Student 2)
              ├─ /api/charging-points/**, /api/stations/** ─► Station Service     :8081  (Student 1)
              ├─ /api/reservations/**, /api/auth/** ───────► Reservation Service :8082  (Student 2)
              ├─ /api/charging-sessions/** ────────────────► Charging Service    :8083  (Student 3)
              └─ /api/bills/** ────────────────────────────► Billing Service     :8084  (Student 3)

Reservation ──REST──► Station   GET /api/charging-points/{id} (status + pricePerKwh/currency snapshot)
Charging ──RabbitMQ ChargingSessionCompleted──► Billing   (Student 3)

PostgreSQL 17 (one container): station_db | reservation_db | charging_db | billing_db
                                each with its own login role, so no service can read another's database
```

**Routing choice.** There is no separate API gateway service. In local development the Vite dev proxy routes
`/api/**`. In Docker Compose, nginx in the frontend container serves the built app and applies the same routing
rules. Both read their rules in order, so the exact Reservation availability route comes before the broad
Station `/api/charging-points` prefix. A hosted demo needs its own routing configuration (see
[Deployment](#deployment)).

## Versions used

| Component | Version |
|---|---|
| Java (compile target and runtime) | 21 (Eclipse Temurin 21 JRE, Alpine image) |
| Spring Boot | 4.2.0 (`spring-boot-starter-webmvc`, `-data-jpa`, `-validation`, `-actuator`, `-flyway`) |
| springdoc-openapi | 3.2.1 (built against Spring Boot 4.2.0; verified by tests and the running service) |
| Maven | 3.9.11 via Maven Wrapper (`./mvnw`, no local Maven install needed) |
| PostgreSQL | 17 (Alpine) · Flyway migrations · H2 (PostgreSQL mode) for fast tests · Testcontainers |
| RabbitMQ | 4 with the management plugin (Alpine). Used by Student 3 |
| Node.js | 24 in Docker and CI (`>=22` locally; developed on Node 26) |
| React / React Router / Vite | 19.3 / 8.5 (declarative mode, `react-router` package) / 8.4, JavaScript (JSX) |
| Tests (frontend) | Vitest 5, Testing Library, jsdom · ESLint 10 |

## Prerequisites

- JDK 21 (`java -version`). The Maven Wrapper downloads Maven itself.
- Node.js 22 or newer and npm.
- Docker with Compose v2: Docker Desktop, or on macOS `brew install colima docker docker-compose && colima start`.

## Configuration

Secrets are never committed. `.env` is git-ignored, and `.env.example` contains only placeholders.

```bash
cp .env.example .env      # then replace every "change-me" value
```

Station Service environment variables (defaults in `station-service/src/main/resources/application.yml`):

| Variable | Default | Purpose |
|---|---|---|
| `SERVER_PORT` | `8081` (container: `8080`) | HTTP port |
| `STATION_DB_URL` | `jdbc:postgresql://localhost:5432/station_db` | JDBC URL of the Station-owned database |
| `STATION_DB_USER` | `station_user` | Database role |
| `STATION_DB_PASSWORD` | *(empty)* | Database password. Set it in `.env`, never in Git |
| `APP_CORS_ALLOWED_ORIGINS` | *(empty = CORS off)* | Comma-separated origins, only for a hosted frontend on another origin |

Frontend dev proxy targets (`frontend/.env.example`): `STATION_API_URL`, `RESERVATION_API_URL`,
`CHARGING_API_URL`, `BILLING_API_URL`, defaulting to `http://localhost:8081` to `:8084`.

Host ports in Compose (all set in `.env`): `STATION_HOST_PORT=8081`, `RESERVATION_HOST_PORT=8082`,
`CHARGING_HOST_PORT=8083`, `BILLING_HOST_PORT=8084`, `FRONTEND_HOST_PORT=5173`, `POSTGRES_HOST_PORT=5432`,
`RABBITMQ_HOST_PORT=5672`, `RABBITMQ_UI_HOST_PORT=15672`. Inside the Compose network, every backend listens on
container port **8080** and is reached by service name, for example `http://station-service:8080`.

## Local startup

### Option A: everything in Docker Compose (recommended for the demo)

```bash
cp .env.example .env                                   # first time only; set real local passwords
docker compose up -d --build --wait                    # PostgreSQL, RabbitMQ, Station Service, frontend
docker compose --profile reservation-stub up -d --build --wait   # same + LOCAL DEMO availability stub
docker compose ps                                      # all services should be "healthy"
docker compose logs -f station-service                 # follow logs
docker compose down                                    # stop (data is kept)
docker compose down -v                                 # stop and delete databases (re-initialise on next up)
```

Open http://localhost:5173 for the app and http://localhost:8081/swagger-ui.html for the Station API.

**Initialisation.** On the first start of an empty volume, `infra/postgres/init/01-create-service-databases.sh`
creates one database and login role per service. When Station Service starts, Flyway creates its schema
(`V1__create_station_schema.sql`) and loads the static sample dataset (`V2__insert_sample_data.sql`): 6 stations
and 14 charging points with fixed IDs. A fresh database therefore always gets the same data. To reset it, run
`docker compose down -v`.

The `reservation-stub` profile is a **local demo stub only** (`dev-stubs/reservation-availability-stub.mjs`). It
answers `GET /api/charging-points/{id}/availability` under the network alias `reservation-service` until Student
2's service exists. Start it with `RESERVATION_STUB_MODE=error` to demonstrate the "Unable to check" state.

### Option B: develop locally with hot reload

```bash
docker compose up -d --wait postgres                   # database only
set -a; source .env; set +a                            # export STATION_DB_PASSWORD etc. into this shell
./mvnw -pl station-service spring-boot:run             # Station Service on http://localhost:8081
npm --prefix frontend ci
npm --prefix frontend run stub:reservation             # optional, separate terminal: stub on :8082
npm --prefix frontend run dev                          # React app on http://localhost:5173
```

If the Compose frontend is running, stop it first (`docker compose stop frontend`) because both use port 5173.

## Build and test

```bash
./mvnw -pl station-service verify         # unit, H2 integration and Testcontainers PostgreSQL tests
./mvnw verify                             # all Maven modules listed in the root pom.xml
npm --prefix frontend run lint
npm --prefix frontend test
npm --prefix frontend run build
npm --prefix frontend run verify:proxy    # real Vite proxy + stub backends: route checks
docker compose config --quiet             # validate Compose (needs .env)
```

On macOS with Colima, Testcontainers needs:
`export DOCKER_HOST=unix://$HOME/.colima/default/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`.
Without Docker, the PostgreSQL container test is skipped and every other test still runs.

## CI

`.github/workflows/ci.yml` runs on pushes to `main`, pull requests and manual dispatch:

| Job | What it does |
|---|---|
| `backend` (matrix) | `./mvnw -pl <module> verify` with JDK 21 and a Maven cache. Currently `station-service` only; Reservation, Charging and Billing are commented out as **pending integration** |
| `frontend` | `npm ci` (from `package-lock.json`), lint, test, build, `verify:proxy` |
| `docker` | `cp .env.example .env`, `docker compose config`, image builds, starts the stack with the stub and runs smoke tests with `curl` |
| `integration-status` | Writes the list of present and pending modules to the job summary |

The workflow publishes no images and deploys nothing. It runs on pull requests and on pushes to `main`.
**Status:** no GitHub Actions run has been observed yet. Only the equivalent commands were run locally; see
[docs/TEST_REPORT.md](docs/TEST_REPORT.md).

## Deployment

The brief requires deployment on free resources only, or a reproducible local Docker Compose fallback.

- **Fallback (works now):** the full Docker Compose setup above. It runs entirely on the laptop and costs nothing.
- **Optional hosted demo (later team decision):** Azure Container Apps (Consumption plan, minimum replicas 0) with
  images on GHCR, as in brief section 14. Before creating anything, check the free grant and the price of every
  supporting resource: PostgreSQL, RabbitMQ and Log Analytics are *not* covered by the grant. A hosted frontend
  cannot use the Vite dev proxy. It needs nginx (this image, with the `*_UPSTREAM` variables pointing at the
  service URLs), a gateway, or direct service URLs with `APP_CORS_ALLOWED_ORIGINS` set.
- No cloud resources, registries or paid services were created in this work.

## Known limitations

- Reservation, Charging and Billing services are not in this repository yet. Their Compose, CI and Maven entries
  are prepared as commented templates.
- The availability shown in the UI is a snapshot at lookup time from the Reservation API. Reservation must check
  again when a reservation is created.
- There is no batch availability endpoint yet. The UI checks only candidate points (operational and matching the
  connector filter), with at most 4 requests in parallel.
- The location filter is a case-insensitive substring search on the address. It folds the Turkish `İ`/`ı` to
  `i`, but not other diacritics (for example `ö` vs `o`). The sample addresses are ASCII.
- All Station endpoints are public reads and there are no Station write endpoints (team decision). Stations and
  points can only be changed through migrations.
- The coordinates are static sample data. There is no map or live GPS.

## AI assistance disclosure

Claude Code (Anthropic, model Claude Opus 5.5) was used in December 2026 to scaffold and implement this scope:
Station Service code and tests, the React shell and station screens, the proxy and nginx routing, Dockerfiles,
Docker Compose, the GitHub Actions workflow and these documents. Student 1 reviewed, ran and verified the result
and must be able to explain every part of it. The provisional decisions listed in
[docs/INTEGRATION.md](docs/INTEGRATION.md#provisional-decisions-to-confirm) still need team confirmation.
