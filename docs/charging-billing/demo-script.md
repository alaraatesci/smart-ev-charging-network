# Class demo script (Student 3: Charging and Billing)

> **Integration note (added by Student 1 on 2026-12-10).** This document was written by Student 3 before the
> integration, against a local Reservation stub. In the integrated repository: the `charging-billing-local/` and `charging-billing-ui/` folders
> were replaced by the root `docker-compose.yml` and the shared `frontend/`; the real Reservation Service is used
> (no stub, no demo tokens) and Charging accepts its status `ACTIVE` (`RESERVATION_APPROVED_STATUSES=ACTIVE`). For the
> team demo use [docs/DEMO.md](../DEMO.md); the RabbitMQ-outage part below can still be shown with
> `docker compose stop rabbitmq` / `docker compose start rabbitmq`.
> Current setup and test results: [README](../../README.md), [INTEGRATION](../INTEGRATION.md),
> [TEST_REPORT](../TEST_REPORT.md).

Length: about 8 minutes. Everything runs locally; the Reservation Service is replaced by the **local demo stub**
(`charging-billing-local/reservation-stub`), which also issues signed demo tokens. Say this at the start.

## Before class (once)

```powershell
cd charging-billing-local
if (-not (Test-Path .env)) { Copy-Item .env.example .env }   # then replace every change-me value
docker compose --profile demo down -v   # optional: start with empty databases (deletes earlier demo data)
docker compose --profile demo up --build -d
docker compose ps                  # all services healthy
cd ..\charging-billing-ui
npm install
npm run dev:demo                   # http://localhost:5173
```

`CHARGING_SIMULATION_POWER_KW=720` in `.env` makes one minute of charging equal to 12 kWh, so the bill is
12 kWh x 8.00 TRY = **96.00 TRY**.

Open these tabs: the React app (http://localhost:5173), Swagger UI (http://localhost:8083/swagger-ui.html) and the
RabbitMQ management UI (http://localhost:15672).

Stub reservations: `42` and `100`-`199` valid for `demo-user-1`; `43` expired; `44` belongs to `demo-user-2`;
`45` cancelled; `46` has no locked price; `99` answers after 10 s. A reservation can be charged only once, so use a
new number from `100`-`199` for each run.

## 1. Architecture (1 min)

Show the diagram in [README.md](README.md#architecture): React -> Charging (REST, JWT) -> Reservation (REST);
Charging -> RabbitMQ `ChargingSessionCompleted` -> Billing; one PostgreSQL database per service.

## 2. Happy path in the UI (3 min)

1. In the **LOCAL DEMO ONLY** panel click **Sign in with demo token** (`demo-user-1`).
2. Open `http://localhost:5173/charging?reservationId=150` and click **Start charging**.
   Point out: charging point, locked price 8.00 TRY/kWh, the running timer.
3. Wait about one minute, click **Stop charging**. Show duration and energy (about 12 kWh).
4. The invoice card shows "Preparing your invoice..." and then the bill: 96.00 TRY, `SIMULATED_PAID`.
5. Open **Charging history** and **Billing history**.

Explain: the browser only sent the reservation ID; the price came from the reservation and the bill was created by
Billing from the RabbitMQ event, not by the browser.

## 3. Business rules and errors (2 min)

Use the same page with another reservation ID and click **Start charging**:

| Reservation | Expected message |
|---|---|
| `43` | reservation expired (422) |
| `44` | reservation belongs to another user (403) |
| `45` | reservation not confirmed (422) |
| `46` | no locked price (422) |
| `999` | reservation not found (404) |
| `99` | Reservation Service timeout (504, after about 3 s) |

Then click **Start charging** twice quickly on a new ID: one session only (unique constraint + idempotent start).

## 4. Failure scenario: RabbitMQ down (2 min)

```powershell
cd charging-billing-local
.\scripts\broker-outage-demo.ps1
```

The script stops RabbitMQ, stops a charging session (Charging still answers), shows the outbox row as `PENDING`
with a growing attempt count, starts RabbitMQ again and shows the row as `SENT` and exactly one bill.

Optional: in the management UI show the queue `billing.charging-session-completed` and the empty DLQ
`billing.charging-session-completed.dlq`.

## 5. Tests (30 s)

```powershell
cd charging-service; .\mvnw.cmd -B verify
cd ..\billing-service; .\mvnw.cmd -B verify
```

Mention: unit tests (energy, invoice, eligibility), API tests with JWT, concurrency tests, idempotent consumer,
RabbitMQ Testcontainers tests (DLQ, duplicates). See [test-report.md](test-report.md).

## Backup (no browser)

```powershell
cd charging-billing-local
.\scripts\demo.ps1
```

Runs token -> start -> 60 s charging -> stop -> invoice from the command line.

## Clean up

```powershell
cd charging-billing-local
docker compose --profile demo down       # add -v to delete the demo data
```
