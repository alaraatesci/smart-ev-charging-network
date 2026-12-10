package edu.yeditepe.comp301.evcharging.charging.session;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Whether a reservation currently has an active charging session")
public record ReservationChargingStatusResponse(
        @Schema(example = "42") Long reservationId,
        @Schema(description = "true while charging is in progress", example = "true") boolean activeSession,
        @Schema(description = "Session ID, if any session exists for the reservation", example = "15", nullable = true)
        Long sessionId,
        @Schema(example = "ACTIVE", nullable = true) ChargingSessionStatus sessionStatus) {
}
