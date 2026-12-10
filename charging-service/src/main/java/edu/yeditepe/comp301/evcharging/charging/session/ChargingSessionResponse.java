package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "A simulated charging session")
public record ChargingSessionResponse(
        @Schema(example = "15") Long id,
        @Schema(example = "42") Long reservationId,
        @Schema(example = "demo-user-1") String userId,
        @Schema(example = "7") Long chargingPointId,
        @Schema(example = "COMPLETED") ChargingSessionStatus status,
        @Schema(example = "2026-12-05T12:30:00Z") Instant startedAt,
        @Schema(example = "2026-12-05T12:31:00Z", nullable = true) Instant endedAt,
        @Schema(example = "60", nullable = true) Long durationSeconds,
        @Schema(example = "12.000", nullable = true) BigDecimal energyKwh,
        @Schema(description = "Simulated charging power", example = "720.00") BigDecimal powerKw,
        @Schema(description = "Price locked at reservation time", example = "8.0000") BigDecimal pricePerKwh,
        @Schema(example = "TRY") String currency) {

    public static ChargingSessionResponse from(ChargingSession session) {
        return new ChargingSessionResponse(session.getId(), session.getReservationId(), session.getUserId(),
                session.getChargingPointId(), session.getStatus(), session.getStartedAt(), session.getEndedAt(),
                session.getDurationSeconds(), session.getEnergyKwh(), session.getPowerKw(),
                session.getPricePerKwh(), session.getCurrency());
    }
}
