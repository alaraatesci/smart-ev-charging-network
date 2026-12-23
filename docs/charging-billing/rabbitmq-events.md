# RabbitMQ: ChargingSessionCompleted

| Item | Value |
|---|---|
| Publisher | Charging Service (`ChargingSessionCompletedPublisher`, outbox table `outbox_events`) |
| Consumers | Billing Service and Reservation Service (a `ChargingSessionCompletedListener` in each), each with its own queue |
| Exchange | `ev.charging.events` (topic, durable) |
| Routing key | `charging.session.completed` |
| Queues | `billing.charging-session-completed` (declared by Billing), `reservation.charging-session-completed` (declared by Reservation), both durable |
| Dead-letter exchange | `ev.charging.events.dlx` (direct, durable) |
| Dead-letter queues | `<queue name>.dlq`, one per queue (durable) |
| Message properties | `content_type=application/json`, `message_id=<eventId>`, `type=ChargingSessionCompleted`, persistent |

## Message

```json
{
  "eventId": "3f1c9a52-7d0e-4b1e-9d55-0c2b8f6f4a11",
  "sessionId": 15,
  "reservationId": 42,
  "userId": "5",
  "completedAt": "2026-12-05T12:31:00Z",
  "energyKwh": 12.000,
  "pricePerKwh": 8.0000,
  "currency": "TRY"
}
```

* `reservationId` is used by Reservation Service; Billing ignores it.
* `completedAt` equals the session's `endedAt`.
* `pricePerKwh` and `currency` were locked by Reservation Service when the reservation was created; Billing never
  looks up the current tariff.
* No JWTs, credentials or secrets are included.

## Publishing (Charging): transactional outbox

1. `POST /stop` completes the session **and** inserts a `PENDING` row into `outbox_events` in the same database
   transaction. If RabbitMQ is down, stopping still works and the event is not lost.
2. `OutboxPublishScheduler` runs every 2 s (`CHARGING_OUTBOX_PUBLISH_INTERVAL_MS`) and publishes the oldest
   pending events with **publisher confirms** and the **mandatory** flag.
3. The row becomes `SENT` only if the broker acks the message **and** did not return it as unroutable.
   Otherwise `attempts` is increased, `last_error` explains why, and the row stays `PENDING` for the next run.
4. `uk_outbox_events_session_type` guarantees one completion event per session even under concurrent stops.

Delivery is **at least once**: if Charging crashes after the broker ack but before marking `SENT`, the event is
published again. Billing handles that duplicate.

Because Billing declares the queue, a message published before Billing has ever started is returned
(`NO_ROUTE`) and simply stays `PENDING` until the queue exists.

## Consuming (Billing)

1. The JSON body is converted to `ChargingSessionCompletedEvent` and validated (`eventId`, positive `sessionId`,
   `userId`, `completedAt`, `energyKwh >= 0`, `pricePerKwh > 0`, ISO currency).
2. `BillingService.createBill` runs in a transaction: if a bill for `sessionId` exists, nothing happens;
   otherwise `amount = energyKwh x pricePerKwh` (HALF_UP, 2 decimals) is saved with `SIMULATED_PAID`.
3. Acknowledge mode `AUTO`: the message is acked after the listener returns, i.e. **after the transaction
   committed**. A crash before that means RabbitMQ redelivers the message.
4. Duplicates: the existence check plus the unique constraint `uk_bills_session`. A concurrent duplicate that hits
   the constraint is recognised and acknowledged without retry.

## Consuming (Reservation)

1. The status changes from `ACTIVE` to `COMPLETED` in one conditional `UPDATE`, so the charging point is free again.
2. A duplicate finds the reservation already `COMPLETED` and is acknowledged. A `CANCELLED` reservation is not changed.
3. An event without `reservationId` or with an unknown one goes to `reservation.charging-session-completed.dlq`.

## Failure handling

| Failure | Behaviour |
|---|---|
| RabbitMQ down when charging stops | stop succeeds; event stays `PENDING`; published automatically when the broker is back |
| No queue bound (Billing never started) | message returned (`NO_ROUTE`); event stays `PENDING` |
| Reservation Service down | event waits in its queue; the bill is not affected |
| Duplicate or concurrent delivery | one bill; duplicate acknowledged, no retry |
| Invalid event (missing field, negative energy, bad currency) or unreadable JSON | not retried; rejected without requeue -> dead-letter queue |
| Transient consumer failure (e.g. database briefly unavailable) | retried in the listener: 3 attempts in total (1 s, then 2 s delay); still failing -> dead-letter queue |

## Inspecting failures

* Management UI http://localhost:15672 -> Queues -> `billing.charging-session-completed.dlq` -> *Get messages*.
* Outbox state:

```powershell
docker compose exec -T postgres psql -U charging_user -d charging_db -c "SELECT session_id, status, attempts, last_error, sent_at FROM outbox_events ORDER BY id DESC LIMIT 10;"
```

* Logs: `docker compose logs -f charging-service billing-service`.
