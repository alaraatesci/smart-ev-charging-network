# API contracts (Charging and Billing)

> **Integration note (added by Student 1 on 2026-12-10).** This document was written by Student 3 before the
> integration, against a local Reservation stub. In the integrated repository: the real Reservation Service returns `status: "ACTIVE"` for a
> bookable reservation and `userId` equal to the JWT `sub` (the user's numeric ID as a string, for example `"5"`).
> Current setup and test results: [README](../../README.md), [INTEGRATION](../INTEGRATION.md),
> [TEST_REPORT](../TEST_REPORT.md).

All endpoints except health and OpenAPI require `Authorization: Bearer <JWT>`.
Live OpenAPI: `http://localhost:8083/v3/api-docs` and `http://localhost:8084/v3/api-docs`
(Swagger UI: `/swagger-ui.html`).

Naming: `id` is a resource's own ID; references use `reservationId`, `chargingPointId`, `sessionId`.
Numeric IDs are `Long`, `userId` is a `String`. Energy and money are decimals (`BigDecimal`). Timestamps are
ISO 8601 UTC (`2026-12-05T12:30:00Z`).

## Charging Service (port 8083)

| Method and path | Purpose | Success |
|---|---|---|
| `POST /api/charging/sessions` | Start charging for a reservation | `201` new session (+ `Location`), `200` active session already exists |
| `POST /api/charging/sessions/{sessionId}/stop` | Stop charging (idempotent) | `200` |
| `GET /api/charging/sessions/{sessionId}` | One of the caller's sessions | `200` |
| `GET /api/charging/sessions` | Caller's charging history, newest first | `200` |
| `GET /api/charging/reservations/{reservationId}/session-status` | Is the reservation being charged? (for Reservation Service) | `200` |

### Start charging

Request (only the reservation ID is accepted from the browser):

```json
{ "reservationId": 42 }
```

Response `201 Created`:

```json
{
  "id": 15,
  "reservationId": 42,
  "userId": "demo-user-1",
  "chargingPointId": 7,
  "status": "ACTIVE",
  "startedAt": "2026-12-05T12:30:00Z",
  "endedAt": null,
  "durationSeconds": null,
  "energyKwh": null,
  "powerKw": 720.00,
  "pricePerKwh": 8.00,
  "currency": "TRY"
}
```

Rules:

1. If a session already exists for the reservation: owner + `ACTIVE` -> `200` with that session;
   owner + `COMPLETED` -> `409`; another user -> `403`. The reservation window is not checked again.
2. Otherwise Charging calls `GET /api/reservations/{id}` (user token forwarded) and checks:
   status is approved (`CONFIRMED`), `userId` equals the JWT `sub`, `startTime <= now < endTime`,
   `pricePerKwh > 0` and `currency` is an ISO 4217 code.
3. The session copies `pricePerKwh` and `currency` from the reservation (locked tariff).
4. The database allows one session per reservation (`uk_charging_sessions_reservation`). A concurrent start that
   loses the insert race returns the winning session.

### Stop charging

Response `200 OK`:

```json
{
  "id": 15, "reservationId": 42, "userId": "demo-user-1", "chargingPointId": 7,
  "status": "COMPLETED",
  "startedAt": "2026-12-05T12:30:00Z",
  "endedAt": "2026-12-05T12:31:00Z",
  "durationSeconds": 60,
  "energyKwh": 12.000,
  "powerKw": 720.00, "pricePerKwh": 8.0000, "currency": "TRY"
}
```

* Energy: `energyKwh = powerKw x durationSeconds / 3600`, duration in whole seconds, energy rounded HALF_UP to
  3 decimals. `powerKw` is the configured simulation power (`CHARGING_SIMULATION_POWER_KW`).
* The session row is locked (`SELECT ... FOR UPDATE`); repeated or concurrent stops return the original
  `endedAt` and `energyKwh` and create exactly one outbox event.

### Session status for a reservation

```json
{ "reservationId": 42, "activeSession": true, "sessionId": 15, "sessionStatus": "ACTIVE" }
```

`{ "reservationId": 77, "activeSession": false, "sessionId": null, "sessionStatus": null }` when there is no
session. `403` if the session belongs to another user.

## Billing Service (port 8084)

| Method and path | Purpose | Success |
|---|---|---|
| `GET /api/billing/bills` | Caller's bills, newest first | `200` |
| `GET /api/billing/bills?sessionId=15` | Caller's bill for one session (`[]` while the invoice is being prepared) | `200` |
| `GET /api/billing/bills/{billId}` | One of the caller's bills | `200` |

```json
{
  "id": 3,
  "sessionId": 15,
  "userId": "demo-user-1",
  "energyKwh": 12.000,
  "pricePerKwh": 8.0000,
  "amount": 96.00,
  "currency": "TRY",
  "paymentStatus": "SIMULATED_PAID",
  "sessionCompletedAt": "2026-12-05T12:31:00Z",
  "createdAt": "2026-12-05T12:31:02Z"
}
```

`amount = energyKwh x pricePerKwh`, rounded HALF_UP to 2 decimals (kurus). Bills are created only from the
RabbitMQ event; there is no endpoint to create or pay a bill.

## Errors (both services)

RFC 9457 Problem Details, `Content-Type: application/problem+json`, with an extra `errorCode`:

```json
{
  "type": "about:blank",
  "title": "Reservation not eligible for charging",
  "status": 422,
  "detail": "Reservation 43 ended at 2026-12-05T11:30:00Z.",
  "instance": "/api/charging/sessions",
  "errorCode": "RESERVATION_EXPIRED"
}
```

| Status | When | `errorCode` examples |
|---|---|---|
| 400 | invalid body, malformed JSON, wrong parameter type | `VALIDATION_FAILED` (with `errors[]`: `field`, `message`), `BAD_REQUEST` |
| 401 | missing, malformed, expired or wrongly signed JWT; missing `sub` (`WWW-Authenticate: Bearer` header) | `AUTHENTICATION_REQUIRED`, `INVALID_TOKEN` |
| 403 | reservation, session or bill of another user | `RESERVATION_OWNED_BY_ANOTHER_USER`, `SESSION_OWNED_BY_ANOTHER_USER`, `BILL_OWNED_BY_ANOTHER_USER`, `RESERVATION_ACCESS_DENIED` |
| 404 | unknown session, bill or reservation | `SESSION_NOT_FOUND`, `BILL_NOT_FOUND`, `RESERVATION_NOT_FOUND` |
| 409 | session for the reservation is already completed | `SESSION_ALREADY_COMPLETED` |
| 422 | reservation not confirmed, outside its window, invalid locked price/currency | `RESERVATION_NOT_CONFIRMED`, `RESERVATION_NOT_STARTED`, `RESERVATION_EXPIRED`, `RESERVATION_PRICE_INVALID`, `RESERVATION_CURRENCY_INVALID` |
| 502 | Reservation Service returned incomplete or unexpected data | `RESERVATION_SERVICE_BAD_RESPONSE` |
| 503 | Reservation Service unreachable or 5xx after bounded retries | `RESERVATION_SERVICE_UNAVAILABLE` |
| 504 | Reservation Service did not answer within the read timeout | `RESERVATION_SERVICE_TIMEOUT` |

## Reservation Service contract expected by Charging (provisional)

`GET /api/reservations/{id}` with the caller's `Authorization: Bearer <JWT>`:

```json
{
  "id": 42,
  "userId": "demo-user-1",
  "chargingPointId": 7,
  "status": "CONFIRMED",
  "startTime": "2026-12-05T12:00:00Z",
  "endTime": "2026-12-05T13:00:00Z",
  "pricePerKwh": 8.00,
  "currency": "TRY"
}
```

* `404` -> Charging returns 404; `403` -> 403; `502/503/504` and connection errors are retried (3 attempts in
  total, 200 ms then 400 ms delay); read timeouts (3 s) are not retried.
* Field and status mapping is isolated in `ReservationDetailsResponse` and `ReservationClient`; approved statuses
  are configurable (`RESERVATION_APPROVED_STATUSES`).

## JWT

| Item | Value |
|---|---|
| Algorithm | HS256 (shared secret `JWT_SECRET`, at least 32 bytes) |
| User ID | `sub` (configurable: `JWT_USER_ID_CLAIM`) |
| Required claims | `sub`, `exp` (validated with 60 s clock skew); `nbf` validated when present |
| Optional checks | `iss` when `JWT_ISSUER` is set, `aud` when `JWT_AUDIENCE` is set |
| Header | `typ: JWT` recommended |
