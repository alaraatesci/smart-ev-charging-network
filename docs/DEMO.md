# Demo script: the whole system (about 10 minutes)

## Setup (before the demo)

```bash
cp .env.example .env        # first time only, set local passwords and a JWT secret (openssl rand -base64 48)
docker compose up -d --build --wait
docker compose ps           # all services healthy
./scripts/e2e-smoke.sh      # optional: proves the full flow works before the audience arrives
```

Say what is real and what is simulated. Real: the four Spring Boot services, PostgreSQL (one database per
service), RabbitMQ, JWT authentication and nginx routing. Simulated: the charging energy (fixed power x
duration) and the payment (every bill is `SIMULATED_PAID`).

## Steps

1. **Architecture (1 min).** Show the README diagram: Station owns stations, points and the current tariff;
   Reservation owns users, JWT login and time-window availability; Charging owns sessions; Billing owns bills and
   reacts to the RabbitMQ event.
2. **Browse (Student 1).** Open http://localhost:5173. Six stations with their points: connector, kW, TRY/kWh and
   status. Filter by location `atasehir`, then by Connector `CCS2` + Status `Operational` (Besiktas disappears:
   its CCS2 point is out of order).
3. **Availability.** Choose a window that starts now and ends in an hour, click Search: each operational point
   shows "Free in selected time" (answered by Reservation Service through the same `/api/charging-points` prefix).
4. **Reserve without an account.** Open *Kadikoy Moda Charging Hub*, click **Reserve** on point 2. The app asks
   to sign in and keeps the target page.
5. **Register and sign in (Student 2).** Create an account, sign in. The app returns to the reservation page,
   showing the current price that will be locked.
6. **Confirm the reservation.** My reservations shows it as `ACTIVE` with the locked price. Go back to the
   station and search the same window again: point 2 is now "Booked in selected time".
7. **Conflict.** Open a private window, register a second user and try to reserve the same point and window:
   *Charging point is already reserved for this time.* (409).
8. **Start charging (Student 3).** In My reservations click **Start charging**, then **Start charging** again on
   the charging page. The session is `ACTIVE` and the elapsed time counts up.
9. **Stop charging and invoice.** Wait about 10 seconds and click **Stop charging**. Energy and duration appear;
   *Preparing your invoice…* turns into the invoice a moment later (Charging -> RabbitMQ -> Billing). Optional:
   show the exchange `ev.charging.events` and queue `billing.charging-session-completed` at
   http://localhost:15672.
10. **History.** My reservations now shows the reservation as `COMPLETED`, and the charging point is free again (same
    event, second queue). Open Charging history and Billing history. The second user sees none of these sessions or bills.
11. **Cancel.** Make a reservation for tomorrow and cancel it; it moves to History as `CANCELLED`. While a
    reservation is being charged, Cancel is rejected (409).
12. **APIs.** Swagger UI on ports 8081 to 8084. Show a problem+json error, for example
    `GET http://localhost:8081/api/charging-points/999` (404).

## Teardown

```bash
docker compose down        # add -v to delete the databases
```
