# Class demo script (Student 3: Charging and Billing)

This is the Charging and Billing part of the team demo, about 6 minutes. The setup and the full walk-through are in
[docs/DEMO.md](../DEMO.md). Simulated by design: the charging energy (fixed power x duration) and the payment
(`SIMULATED_PAID`).

## Before class

1. Set up `.env` and start the system as described in the [README](../../README.md).
2. Optional: set `CHARGING_SIMULATION_POWER_KW=720` in `.env` before starting. One minute of charging is then
   12 kWh, so the bill is easy to read. With the default of 22 a short session gives a very small bill.
3. Sign in at http://localhost:5173 and make two reservations that start now, on two different charging points: one for the
   happy path and one for the failure scenario. A reservation can be charged only once.

## 1. Architecture (1 min)

Show the diagram in [README.md](README.md#architecture): React -> Charging (REST, JWT) -> Reservation (REST);
Charging -> RabbitMQ `ChargingSessionCompleted` -> Billing; one PostgreSQL database per service.

## 2. Happy path (2 min)

1. In **My reservations** click **Start charging**, then **Start charging** again on the charging page. Point out
   the locked price and the running timer.
2. Wait about one minute and click **Stop charging**. Show the duration and the energy.
3. The invoice card shows "Preparing your invoice..." and then the bill with `SIMULATED_PAID`.
4. Open **Charging history** and **Billing**.

Explain: the browser only sent the reservation ID. The price came from the reservation, and Billing created the bill
from the RabbitMQ event.

## 3. Business rules (1 min)

* Start charging again with the same, already charged reservation: 409, the session is already completed.
* Sign in as a second user and enter the first user's reservation ID on the Charging page: 403.
* Enter a reservation ID that does not exist: 404.

## 4. Failure scenario: RabbitMQ down (2 min)

1. Start charging with the second reservation.
2. Stop the broker: `docker compose stop rabbitmq`
3. Click **Stop charging**. The session is completed, but there is no invoice yet. After about 20 seconds the
   page stops checking and shows a **Refresh** button.
4. Start the broker again: `docker compose start rabbitmq`
5. When RabbitMQ is ready, the waiting event is published. Click **Refresh**: exactly one bill appears.

Explain: Charging saves the event in its `outbox_events` table in the same transaction as the completed session, so
the event is not lost. Billing accepts an event only once per session, so a repeated delivery cannot create a second
bill.

## 5. Tests (30 s)

```powershell
.\mvnw.cmd -pl charging-service,billing-service verify
```

Mention: unit tests (energy, invoice, eligibility), API tests with JWT, concurrency tests, the idempotent consumer and
the RabbitMQ Testcontainers tests (DLQ, duplicates). See [test-report.md](test-report.md).
