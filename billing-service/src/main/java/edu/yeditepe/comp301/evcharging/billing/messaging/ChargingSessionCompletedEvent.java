package edu.yeditepe.comp301.evcharging.billing.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Billing's copy of the event contract published by Charging Service (each service owns its code;
 * the contract is shared through documentation: docs/charging-billing/rabbitmq-events.md).
 */
public record ChargingSessionCompletedEvent(
        UUID eventId,
        Long sessionId,
        String userId,
        Instant completedAt,
        BigDecimal energyKwh,
        BigDecimal pricePerKwh,
        String currency) {
}
