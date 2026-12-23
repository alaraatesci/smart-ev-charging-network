# Deployment: Azure Container Apps on free resources

Brief sections 7.3 and 14 ask for a deployment on free resources only, or a reproducible Docker Compose
fallback. This document describes both. The hosted setup follows the reference setup of brief section 14.2:
Azure Container Apps with images on GitHub Container Registry, and external free services for PostgreSQL and
RabbitMQ.

> **Status:** the deployment files are ready and were checked as far as possible without an Azure account
> (section 8). The hosted deployment itself has **not been run yet**. Fill in the URL table in section 7
> after the first deployment.

## 1. What runs where

| Part | Provider | Free tier used (checked December 2026) | Card needed |
|---|---|---|---|
| frontend (nginx: React app + `/api/**` routing), 4 services | **Azure Container Apps**, Consumption plan, with an **Azure for Students** subscription | Monthly grant per subscription: 180,000 vCPU-seconds, 360,000 GiB-seconds, 2 million requests. Azure for Students: USD 100 credit for 12 months | No (university e-mail) |
| PostgreSQL: one database per service | **Neon** Free plan, **one Neon project per service** | Per project: 1 GB storage, 100 CU-hours a month, compute suspends after 5 idle minutes; up to 100 projects | No |
| RabbitMQ | **CloudAMQP** "Little Lemur" | 1 million messages a month, 20 connections, 100 queues | No |
| Container images | **GitHub Container Registry (GHCR)** | Free for public packages | No |
| Fallback | **Docker Compose** on a laptop | Free | No |

```
Browser --HTTPS--> frontend (external ingress, nginx)
                     |-- http://station-service      --> Neon project "ev-station"
                     |-- http://reservation-service  --> Neon project "ev-reservation" <--AMQPS-- CloudAMQP
                     |-- http://charging-service     --> Neon project "ev-charging"  --AMQPS--> CloudAMQP
                     '-- http://billing-service      --> Neon project "ev-billing"   <--AMQPS-- CloudAMQP
```

- Only the frontend has an external (public) ingress. The four services have internal ingress: they are
  reachable only inside the Container Apps environment, by app name (`http://station-service`). The browser
  still talks to one origin, as in Docker Compose (no CORS).
- The routing rules are the same nginx rules as in Docker Compose (`frontend/proxy-routes.js`,
  `frontend/nginx/default.conf.template`). Only the `*_UPSTREAM` variables change. `NGINX_RESOLVER=auto` makes
  nginx use the environment's DNS server, because Docker's `127.0.0.11` does not exist there
  (`frontend/nginx/15-resolver.envsh`).
- One Neon project per service keeps database-per-service: separate servers, roles and passwords, and each
  service gets its own free compute allowance.

### Why these choices and settings keep it free

| Setting | Why |
|---|---|
| `minReplicas: 0` for all five apps | Nothing runs, and nothing is billed, when nobody uses the app (brief 14.1). |
| `maxReplicas: 1` | Stays inside the grant; Charging's outbox publisher also assumes a single instance. |
| 0.5 vCPU / 1 GiB per Java service, 0.25 vCPU / 0.5 GiB frontend | Small sizes. At 0.5 vCPU the grant covers about 100 hours of one service running each month; with all five running at once, about 20 hours. That is enough for development checks and demos. |
| No Log Analytics workspace | Log Analytics is not part of the grant. Logs are still visible with `az containerapp logs show` (section 6). |
| Billing scales on HTTP **and** on its RabbitMQ queue | Billing wakes from zero when a `ChargingSessionCompleted` event is waiting, so invoices are created even if nobody opens the billing page. |
| Reservation scales the same way, on its own queue | A finished session completes its reservation and frees the charging point, even if Reservation was asleep. |
| Azure for Students, no card | When the credit runs out, the subscription is disabled, not billed. |

**Trade-off:** an app that has scaled to zero needs about 30-60 seconds for the first request (container start
plus Spring Boot start). Run `scripts/warm-up.sh` a few minutes before a demo (section 5). Cancelling a reservation while
Charging is still waking up answers 503 ("try again later") and does not cancel.

## 2. Files

| File | Purpose |
|---|---|
| [.github/workflows/publish-images.yml](../.github/workflows/publish-images.yml) | Builds the five images and pushes them to `ghcr.io/<owner>/ev-<service>` with the commit SHA and `latest`. Runs only after CI passed on `main`, or by hand. |
| [deploy/azure/main.bicep](../deploy/azure/main.bicep) | The whole Azure setup as code: environment and five container apps with ingress, secrets, environment variables and scale rules. |
| [deploy/azure/azure.env.example](../deploy/azure/azure.env.example) | Template for the settings. The filled-in copy `deploy/azure/azure.env` is git-ignored. |
| [deploy/azure/deploy.sh](../deploy/azure/deploy.sh) | Checks the settings, then creates or updates everything. `--check` only checks the settings; `--what-if` shows the changes without making them. |
| [scripts/warm-up.sh](../scripts/warm-up.sh) | Wakes all five apps before a demo. |
| [deploy/azure/teardown.sh](../deploy/azure/teardown.sh) | Deletes the Azure resource group after a typed confirmation. |

Secrets (database passwords, RabbitMQ URL, JWT secret, optional GHCR token) are stored only as Container Apps
secrets. `deploy.sh` passes them to Azure in a temporary parameters file (mode 600, deleted on exit), never on
the command line, and never prints them.

## 3. One-time setup

Each team member creates and signs in to their own accounts; nobody shares passwords. One person (the
"deployer") needs to do steps 3.1-3.5.

### 3.1 Accounts

1. **Azure for Students:** sign up at <https://azure.microsoft.com/free/students> with the university e-mail
   address. No credit card.
2. **Neon:** <https://neon.com>, Free plan.
3. **CloudAMQP:** <https://www.cloudamqp.com>, free plan.
4. **Azure CLI** on the deployer's computer: <https://learn.microsoft.com/cli/azure/install-azure-cli>
   (macOS: `brew install azure-cli`), then `az login`. Also needs `jq`.

Before creating anything, check that the free tiers in section 1 are still the same on each provider's pricing
page; they change often.

### 3.2 Images on GHCR

1. After this branch is merged into `main` and CI passes, the **Publish images** workflow runs by itself. It can
   also be started by hand: GitHub → Actions → Publish images → Run workflow.
2. The images are created under the repository owner's account (`ghcr.io/alaraatesci/ev-...`), as **private**
   packages. Choose one:
   - **Public packages (simplest):** the owner opens each of the five packages (GitHub profile → Packages →
     package → Package settings) and changes the visibility to public. The images contain only the built
     applications; no secrets are built into them (`.env` files are excluded by `.dockerignore`).
   - **Private packages:** create a classic personal access token with only `read:packages`, and put the user
     name and token into `GHCR_USERNAME` and `GHCR_TOKEN` in `azure.env`.

### 3.3 Neon: four projects

Create four projects in a European region (for example Frankfurt), named `ev-station`, `ev-reservation`,
`ev-charging` and `ev-billing`. For each project, open **Connect**, **turn connection pooling off** (Flyway
needs a direct connection), and copy the host, database, role and password into `azure.env`:

```
STATION_DB_URL=jdbc:postgresql://<host>/<database>?sslmode=require
STATION_DB_USER=<role>
STATION_DB_PASSWORD=<password>
```

Note the `jdbc:` prefix and that the user and password are separate settings. The services create their own
tables on first start (Flyway for Station, Charging and Billing; Hibernate for Reservation). Station's Flyway
migration also inserts the sample stations.

### 3.4 CloudAMQP

Create an instance on the free plan in a region close to Azure (for example AWS eu-central-1 or Azure West
Europe). Copy the **AMQPS URL** (`amqps://user:password@host/vhost`) from the instance's details page into
`RABBITMQ_URL`. Charging declares the exchange; Billing and Reservation each declare their own
queue and dead-letter queue on start.

### 3.5 Settings file

```bash
cp deploy/azure/azure.env.example deploy/azure/azure.env
openssl rand -base64 48        # paste the result into JWT_SECRET
deploy/azure/deploy.sh --check # checks that nothing is missing or malformed, calls nothing
```

Keep `azure.env` only on the deployer's computer. It is git-ignored; never commit or share it in chat.

## 4. Deploy

```bash
az login
deploy/azure/deploy.sh --what-if   # optional: shows what will be created
deploy/azure/deploy.sh
```

The first run takes about 5-10 minutes and ends with the public frontend URL, for example
`https://frontend.<random>.westeurope.azurecontainerapps.io`. Running it again updates the apps; for example,
set `IMAGE_TAG` to a commit SHA from `main` and run it to deploy that exact version.

## 5. Check the deployment

```bash
scripts/warm-up.sh https://frontend.<...>.azurecontainerapps.io
scripts/e2e-smoke.sh https://frontend.<...>.azurecontainerapps.io
```

`warm-up.sh` waits until every service answers. `e2e-smoke.sh` is the same end-to-end test as in CI: register,
log in, reserve, start and stop charging, and wait for the invoice from the RabbitMQ event. It creates two test
users with random e-mail addresses on each run.

## 6. Operations

| Task | Command |
|---|---|
| Logs of one app | `az containerapp logs show -g ev-charging-rg -n billing-service --tail 100` |
| Live logs | `az containerapp logs show -g ev-charging-rg -n billing-service --follow` |
| App status and revisions | `az containerapp revision list -g ev-charging-rg -n billing-service -o table` |
| Remaining credit | Azure portal → Subscriptions → Azure for Students → Cost analysis |
| Delete everything in Azure | `deploy/azure/teardown.sh` |

`teardown.sh` deletes only the Azure resource group. Neon projects, the CloudAMQP instance and the GHCR images
stay; delete them in their dashboards if they are no longer needed. CloudAMQP deletes a free instance that has
not had a message for two months, after a warning e-mail.

## 7. Deployed URLs

| What | URL |
|---|---|
| Frontend (public) | *to be filled in after the first deployment* |
| Station Service API | *same origin:* `<frontend URL>/api/stations` |
| Swagger UI | Not exposed: the services have internal ingress only. Use Docker Compose locally (README). |

## 8. What was checked, and what was not

Checked locally on 2026-12-11:

- The frontend image with the new resolver script and upstream `Host` header: Docker Compose stack healthy and
  `scripts/e2e-smoke.sh` passed; a second frontend container with `NGINX_RESOLVER=auto` routed `/api/stations`
  and the availability route correctly.
- Billing connected to RabbitMQ only through `SPRING_RABBITMQ_ADDRESSES` (the way the Bicep template passes the
  CloudAMQP URL), with `RABBITMQ_HOST` deliberately wrong, and consumed from its queue.
- `deploy.sh --check` accepts complete settings and rejects: missing values, a JWT secret under 32 characters,
  a database URL without `jdbc:` or `sslmode=require`, Neon's pooled host, and a non-AMQPS RabbitMQ URL.
- `scripts/warm-up.sh` against the local stack; ShellCheck and actionlint on all scripts and workflows.
- CI (`deploy-files` job) compiles `main.bicep` with `az bicep build`.

Not checked, because it needs the team's accounts: the actual Azure deployment, TLS to CloudAMQP (AMQPS) and to
Neon, the RabbitMQ scale rules waking Billing and Reservation, and the GHCR publishing workflow (it runs only on `main`). These are
covered by section 5 after the first deployment.

## 9. Fallback: Docker Compose

If the hosted deployment is not available, the complete system runs locally with Docker Compose at no cost; see
[README, Local startup](../README.md#local-startup). This is the reproducible fallback allowed by the brief.
