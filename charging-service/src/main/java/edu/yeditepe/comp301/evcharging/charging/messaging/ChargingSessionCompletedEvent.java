package edu.yeditepe.comp301.evcharging.charging.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Event contract published to RabbitMQ when a charging session completes.
 * It contains no tokens, credentials or secrets. Billing and Reservation Service keep their own
 * copy of this contract.
 *
 * @param eventId     unique ID of this event (UUID), used for tracing; Billing deduplicates by sessionId
 * @param reservationId reservation that was charged; Reservation Service marks it COMPLETED
 * @param completedAt same instant as the session's endedAt
 * @param pricePerKwh price locked at reservation time; Billing must not look up the current tariff
 */
public record ChargingSessionCompletedEvent(
        UUID eventId,
        Long sessionId,
        Long reservationId,
        String userId,
        Instant completedAt,
        BigDecimal energyKwh,
        BigDecimal pricePerKwh,
        String currency) {

    public static final String EVENT_TYPE = "ChargingSessionCompleted";
}
