# Smart EV Charging Network (COMP301, Fall 2026)

A microservice system that lets EV drivers browse charging stations, reserve a charging point, run a
simulated charging session and receive a simulated bill.

| Part | Owner | Folder |
|---|---|---|
| Station Service, station screens, shared React shell and routing, Docker Compose, CI | Student 1 | `station-service/`, `frontend/`, root files |
| Reservation Service (users, JWT login, reservations, availability), login and reservation screens | Student 2 | `reservation-service/`, `frontend/src/features/reservations/` |
| Charging and Billing services (RabbitMQ event), charging and billing screens | Student 3 | `charging-service/`, `billing-service/`, `frontend/src/features/charging/`, `billing/` |

How the parts were joined, and the changes made to each, are in [docs/INTEGRATION.md](docs/INTEGRATION.md).

| Document | Contents |
|---|---|
| [docs/SYSTEM_DESIGN.md](docs/SYSTEM_DESIGN.md) | **System Design Document**: requirements, architecture, APIs, database ownership, communication flows, idempotency and failure handling, design decisions |
| [docs/charging-billing/](docs/charging-billing/README.md) | Student 3's documents: Charging/Billing API contracts, RabbitMQ event, test report, AI disclosure |
| [docs/STATION_API.md](docs/STATION_API.md) | Station API, examples, errors, data ownership, availability and pricing handoffs |
| [docs/INTEGRATION.md](docs/INTEGRATION.md) | End-to-end flow, contracts, frontend routes, changes made to each student's code |
| [docs/TEST_REPORT.md](docs/TEST_REPORT.md) | Test scope, the checks that were actually run, and their results |
| [docs/DEMO.md](docs/DEMO.md) | Reproducible demo script |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | Free hosted deployment (Azure Container Apps, Neon, CloudAMQP, GHCR) and the Docker Compose fallback |

## Architecture

```
Browser ──► React app (Vite dev server :5173  |  nginx container :5173 in Compose)
              │  same-origin /api/** calls, routed by path (frontend/proxy-routes.js, nginx template)
              ├─ /api/charging-points/{id}/availability ──► Reservation Service :8082  (Student 2)
              ├─ /api/charging-points/**, /api/stations/** ─► Station Service     :8081  (Student 1)
              ├─ /api/reservations/**, /api/auth/** ───────► Reservation Service :8082  (Student 2)
              ├─ /api/charging/** ─────────────────────────► Charging Service    :8083  (Student 3)
              └─ /api/billing/** ──────────────────────────► Billing Service     :8084  (Student 3)

Reservation ──REST──► Station      GET /api/charging-points/{id} (status + pricePerKwh/currency snapshot)
Charging ───REST + forwarded JWT──► Reservation  GET /api/reservations/{id} (owner, ACTIVE, time window)
Charging ──RabbitMQ ChargingSessionCompleted (transactional outbox)──► Billing (creates the bill)
JWT: issued by Reservation (HS256, sub = userId), validated by Charging and Billing with the shared secret

PostgreSQL 17 (one container): station_db | reservation_db | charging_db | billing_db
                                each with its own login role, so no service can read another's database
```

**Routing choice.** There is no separate API gateway service. In local development the Vite dev proxy routes
`/api/**`. In Docker Compose, nginx in the frontend container serves the built app and applies the same routing
rules. Both read their rules in order, so the exact Reservation availability route comes before the broad
Station `/api/charging-points` prefix. The hosted deployment uses the same nginx rules (see
[Deployment](#deployment)).

## Versions used

| Component | Version |
|---|---|
| Java (compile target and runtime) | 21 (Eclipse Temurin 21 JRE, Alpine image) |
| Spring Boot | 4.2.0 (`spring-boot-starter-webmvc`, `-data-jpa`, `-validation`, `-actuator`, `-flyway`) |
| springdoc-openapi | 3.2.1 (built against Spring Boot 4.2.0; verified by tests and the running service) |
| Maven | 3.9.11 via Maven Wrapper (`./mvnw`, no local Maven install needed) |
| PostgreSQL | 17 (Alpine) · Flyway migrations · H2 (PostgreSQL mode) for fast tests · Testcontainers |
| RabbitMQ | 4 with the management plugin (Alpine). Charging -> Billing event |
| Reservation / Charging / Billing | Spring Boot 4 services from Student 2 and Student 3 (see each `pom.xml`) |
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
`RABBITMQ_HOST_PORT=5672`, `RABBITMQ_UI_HOST_PORT=15672`. Inside the Compose network the services are reached by
service name and their own port: `station-service:8080`, `reservation-service:8082`, `charging-service:8083`,
`billing-service:8084`. The environment variables of every service are listed in
[docs/INTEGRATION.md](docs/INTEGRATION.md#environment-variables-per-service-compose).

## Local startup

### Option A: everything in Docker Compose (recommended for the demo)

```bash
cp .env.example .env                                   # first time only; set real local passwords
docker compose up -d --build --wait                    # PostgreSQL, RabbitMQ, 4 services, frontend
docker compose ps                                      # all services should be "healthy"
./scripts/e2e-smoke.sh                                 # register -> reserve -> charge -> bill, through nginx
docker compose logs -f reservation-service             # follow logs of one service
docker compose down                                    # stop (data is kept)
docker compose down -v                                 # stop and delete databases (re-initialise on next up)
```

Open http://localhost:5173 for the app. API documentation: http://localhost:8081/swagger-ui.html (Station),
http://localhost:8082/swagger-ui.html (Reservation), http://localhost:8083/swagger-ui.html (Charging),
http://localhost:8084/swagger-ui.html (Billing). RabbitMQ management: http://localhost:15672.

**Initialisation.** On the first start of an empty volume, `infra/postgres/init/01-create-service-databases.sh`
creates one database and login role per service. When Station Service starts, Flyway creates its schema
(`V1__create_station_schema.sql`) and loads the static sample dataset (`V2__insert_sample_data.sql`): 6 stations
and 14 charging points with fixed IDs. A fresh database therefore always gets the same data. Reservation creates
its tables with Hibernate; Charging and Billing use their own Flyway migrations. To reset everything, run
`docker compose down -v`.

### Option B: develop locally with hot reload

```bash
docker compose up -d --wait postgres rabbitmq          # infrastructure only
set -a; source .env; set +a                            # export passwords and JWT_SECRET into this shell
./mvnw -pl station-service spring-boot:run             # :8081 (each service in its own terminal)
RESERVATION_DB_URL=jdbc:postgresql://localhost:5432/reservation_db ./mvnw -pl reservation-service spring-boot:run   # :8082
CHARGING_DB_USERNAME=$CHARGING_DB_USER RABBITMQ_USERNAME=$RABBITMQ_USER RESERVATION_APPROVED_STATUSES=ACTIVE \
  ./mvnw -pl charging-service spring-boot:run          # :8083
BILLING_DB_USERNAME=$BILLING_DB_USER RABBITMQ_USERNAME=$RABBITMQ_USER ./mvnw -pl billing-service spring-boot:run   # :8084
npm --prefix frontend ci
npm --prefix frontend run dev                          # React app on http://localhost:5173 (Vite proxy)
```

If the Compose frontend is running, stop it first (`docker compose stop frontend`) because both use port 5173.

## Build and test

```bash
./mvnw verify                             # all four services (unit, H2 and Testcontainers tests)
./mvnw -pl reservation-service verify     # one service
npm --prefix frontend run lint
npm --prefix frontend test
npm --prefix frontend run build
npm --prefix frontend run verify:proxy    # real Vite proxy + stub backends: route checks
docker compose config --quiet             # validate Compose (needs .env)
./scripts/e2e-smoke.sh                    # whole system, after docker compose up (needs curl and jq)
```

On macOS with Colima, Testcontainers needs:
`export DOCKER_HOST=unix://$HOME/.colima/default/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`.
Without Docker, Station's PostgreSQL container test is skipped. Charging and Billing need Docker for their
Testcontainers tests.

## CI

`.github/workflows/ci.yml` runs on pushes to `main`, pull requests and manual dispatch:

| Job | What it does |
|---|---|
| `backend` (matrix) | `./mvnw -pl <module> verify` with JDK 21 and a Maven cache, for all four services |
| `frontend` | `npm ci` (from `package-lock.json`), lint, test, build, `verify:proxy` |
| `docker` | `cp .env.example .env` with a JWT secret generated for the run, `docker compose config`, builds all images, starts the whole stack and runs `scripts/e2e-smoke.sh` |

| `deploy-files` | Compiles `deploy/azure/main.bicep`, runs ShellCheck on the scripts, and checks that `deploy.sh --check` rejects empty settings |

`ci.yml` publishes no images and deploys nothing. After CI passes on `main`,
`.github/workflows/publish-images.yml` pushes the five images to GHCR for the hosted deployment; it deploys
nothing either.
**Status:** all 6 jobs passed on pull request #1 (2026-12-10), which merged the integration into `main`.
Local results: [docs/TEST_REPORT.md](docs/TEST_REPORT.md).

## Deployment

The brief requires deployment on free resources only, or a reproducible local Docker Compose fallback. Both are
prepared; the full guide is [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

- **Hosted (free tiers):** Azure Container Apps (Consumption plan, Azure for Students, every app scales to zero)
  for the frontend and the four services, Neon PostgreSQL (one project per service), CloudAMQP RabbitMQ, and
  images on GitHub Container Registry. The setup is code: [deploy/azure/main.bicep](deploy/azure/main.bicep),
  deployed with `deploy/azure/deploy.sh`. Not deployed yet: it needs the team's own accounts.
- **Fallback (works now):** the full Docker Compose setup above. It runs entirely on the laptop and costs nothing.

## Known limitations

- Integration limitations (Reservation schema via Hibernate, no database lock on reservation conflicts,
  reservations not marked `COMPLETED` after charging, simulated energy and payment) are listed in
  [docs/INTEGRATION.md](docs/INTEGRATION.md#known-limitations).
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

Claude Code (Anthropic, model Claude Opus 5.5) was used in December 2026 to scaffold and implement Student 1's
scope (Station Service code and tests, the React shell and station screens, the proxy and nginx routing,
Dockerfiles, Docker Compose, the GitHub Actions workflow and these documents) and to integrate the three parts:
the compatibility changes to the Reservation Service, moving the teammates' screens into the shared app, and
the end-to-end test. Each student reviews and must be able to explain their own part and the changes made to it
(listed in [docs/INTEGRATION.md](docs/INTEGRATION.md)).
