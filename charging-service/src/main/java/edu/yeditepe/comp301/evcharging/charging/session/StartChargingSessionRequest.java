package edu.yeditepe.comp301.evcharging.charging.session;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Only the reservation ID is accepted from the browser. User, charging point and price come from the verified
 * JWT and from Reservation Service.
 */
public record StartChargingSessionRequest(
        @Schema(description = "ID of a confirmed reservation owned by the caller", example = "42")
        @NotNull(message = "reservationId is required")
        @Positive(message = "reservationId must be a positive number")
        Long reservationId) {
}
