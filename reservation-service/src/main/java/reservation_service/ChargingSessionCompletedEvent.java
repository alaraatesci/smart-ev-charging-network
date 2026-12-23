package reservation_service;

import java.util.UUID;

/**
 * The fields of Charging Service's ChargingSessionCompleted event that Reservation needs; others are ignored.
 * Full contract: docs/charging-billing/rabbitmq-events.md.
 */
public record ChargingSessionCompletedEvent(UUID eventId, Long sessionId, Long reservationId) {
}
