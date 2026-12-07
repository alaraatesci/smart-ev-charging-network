# Demo script: station browsing and reservation handoff (about 5 minutes)

## Setup (before the demo)

```bash
cp .env.example .env        # first time only, set local passwords
docker compose --profile reservation-stub up -d --build --wait
docker compose ps           # all services healthy
```

Tell the audience what is real and what is simulated. Station Service, PostgreSQL, nginx routing and RabbitMQ
are real. Date-based availability comes from a **local stub** of Reservation's API until Student 2's service is
integrated.

## Steps

1. **Architecture (30 s).** Show the README diagram. Station owns stations, points, physical status and the
   current tariff. Reservation owns time-window availability and the tariff snapshot.
2. **Browse.** Open http://localhost:5173. Six stations are shown, each with its points: connector, kW,
   TRY/kWh and operating status (Operational or Out of order).
3. **Filter by location.** Type `atasehir` and click Search. Two stations remain. The URL now holds the filters,
   so the page can be shared.
4. **Combined filters (same-point rule).** Clear the filters, choose Connector `CCS2` and Status
   `Operational`, and click Search. Stations 1, 2 and 5 are shown. Point out that Besiktas (station 4) is
   **not** listed: its CCS2 point is out of order, and its operational point is CHAdeMO.
5. **Empty and invalid input.** Search for location `Trabzon` to show the empty state. Set an end time before
   the start time to show "The start time must be before the end time." (no availability call is made).
6. **Time-window availability.** Choose a valid window (for example tomorrow 12:00 to 13:00) and click Search.
   The Booking availability column shows "Free in selected time" or "Booked in selected time". Out-of-order
   points show "Not bookable" and are never sent to Reservation. Read out the note: *availability as of this
   lookup; Reservation checks again on submit*.
7. **Station details.** Open *Kadikoy Moda Charging Hub*. Show the address, coordinates, three points, the
   CHAdeMO point out of order with Reserve disabled, and the window carried over from the list.
8. **Reserve handoff.** Click **Reserve** on a free point. The app opens
   `/reservations/new?chargingPointId=…&start=…&end=…`. Student 2's page will take over here (placeholder for now).
9. **Reservation API failure.** Run
   `RESERVATION_STUB_MODE=error docker compose --profile reservation-stub up -d --wait reservation-stub`
   and reload the detail page. The points show "Unable to check" with a warning. This is not the same as
   booked, and Reserve stays possible. Switch back with
   `docker compose --profile reservation-stub up -d --wait reservation-stub`.
10. **API docs and errors.** Open http://localhost:8081/swagger-ui.html and try `GET /api/charging-points/{id}`
    with `2`, then `999` (404 problem+json). Try `GET /api/stations` with `connectorType=TESLA` (400 with the
    allowed values).
11. **Routing proof (optional).** In a terminal, show that one prefix is served by two different services:
    ```bash
    curl -i "http://localhost:5173/api/charging-points/2/availability?start=2026-12-10T09:00:00Z&end=2026-12-10T10:00:00Z" | grep -iE "x-stub|available"
    curl -s http://localhost:5173/api/charging-points/2
    ```

## Teardown

```bash
docker compose --profile reservation-stub down      # add -v to delete the databases
```
