# Deployment: Docker Compose

**Decision (2026-12-23):** the project is deployed and demonstrated with **Docker Compose on a local machine**.
There is no hosted deployment and no public URL, and nothing costs money.

The brief makes Azure optional (section 14) and accepts a complete, reproducible Docker Compose deployment when a
free hosted plan is not available or not suitable (section 7.3, milestone M5).

## 1. Why not a hosted deployment

The system needs five containers, four databases and a RabbitMQ broker. We looked at free plans in December 2026,
partly through third-party comparisons. Plans change, so check the provider's own page before relying on them.

| Option | Limitation for this project |
|---|---|
| Azure Container Apps + Neon + CloudAMQP + GHCR | Free only inside a monthly grant (180,000 vCPU-seconds, 360,000 GiB-seconds, 2 million requests per subscription); usage above it is billed. The brief does not accept promotional credit as a free resource. Needs accounts at several providers, and idle apps start slowly. |
| Render | 512 MB RAM per free service, which is tight for a Spring Boot service; free PostgreSQL expires after 30 days |
| Oracle Cloud Always Free | Asks for a payment card at sign-up; the free Arm limits were reduced in 2026 |

**Trade-off:** no public URL, and the demo depends on one laptop. In return the setup is free, has no quota, does
not sleep, and anyone can reproduce it from the repository.

An Azure setup was prepared but **never deployed**. It is kept as an optional next step in
[DEPLOYMENT_AZURE.md](DEPLOYMENT_AZURE.md).

## 2. What runs where

Everything runs in one Compose project, `ev-charging`, defined in [docker-compose.yml](../docker-compose.yml).

| Container | Role | Host port |
|---|---|---|
| `frontend` | nginx: React app and `/api/**` routing | 5173 |
| `station-service` | Station Service | 8081 |
| `reservation-service` | Reservation Service | 8082 |
| `charging-service` | Charging Service | 8083 |
| `billing-service` | Billing Service | 8084 |
| `postgres` | PostgreSQL 17: one database and login role per service | 5432 |
| `rabbitmq` | RabbitMQ: `ChargingSessionCompleted` events | 5672, management UI 15672 |

Database data is kept in the `postgres-data` volume. Container health checks make each service wait for the ones
it depends on.

## 3. Install and run

Needs Git, Docker with Compose v2, and an internet connection for the first build. The end-to-end test also needs
`bash`, `curl` and `jq`. Java and Node.js are not needed; the images build everything.

```bash
git clone https://github.com/alaraatesci/smart-ev-charging-network.git
cd smart-ev-charging-network
cp .env.example .env                  # replace every "change-me" value; JWT_SECRET needs at least 32 characters
docker compose up -d --build --wait   # returns when all containers are healthy
./scripts/e2e-smoke.sh                # optional: checks the whole flow
```

Open <http://localhost:5173>. The first build downloads the base images and dependencies, so do it before the day
of the demo. Stop with `docker compose down` (keeps the data) or `docker compose down -v` (deletes it).

## 4. Before the demo

1. Start the system and run `./scripts/e2e-smoke.sh`.
2. Run `docker compose ps`: all seven containers should be `healthy`.
3. Follow [DEMO.md](DEMO.md).
4. Have the project ready on a second team member's laptop as a backup.

## 5. Problems and solutions

| Problem | Solution |
|---|---|
| `Cannot connect to the Docker daemon` | Start Docker Desktop, or `colima start` |
| `port is already allocated` | Change the matching `*_HOST_PORT` in `.env` |
| `Set ... in .env` | `.env` is missing or a value is empty |
| macOS with Colima: `error while creating mount source path ... operation not permitted` | Colima lost access to the Desktop or Documents folder. Run `colima stop`, then `colima start`, and allow access if macOS asks. Or clone the project outside those folders. |
| A service cannot log in to its database after the passwords in `.env` changed | Passwords are set only when the volume is first created. `docker compose down -v` recreates it and **deletes all data**. |

## 6. Verification

On 2026-12-23, commit `eb42370` was installed from a new clone with an empty database, using the steps above
(macOS, Apple Silicon, Docker through Colima). All seven containers became healthy and every check of
`scripts/e2e-smoke.sh` passed. GitHub Actions does the same on an empty runner for every pull request
(`docker` job in [ci.yml](../.github/workflows/ci.yml)).
