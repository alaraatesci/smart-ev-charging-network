package edu.yeditepe.comp301.station.api.dto;

import edu.yeditepe.comp301.station.domain.ChargingPoint;
import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(name = "ChargingPoint", description = "A charging point with its physical status and current tariff.")
public record ChargingPointResponse(
        @Schema(example = "3") Long id,
        @Schema(example = "1") Long stationId,
        @Schema(example = "Kadikoy Moda Charging Hub") String stationName,
        @Schema(example = "CCS2") ConnectorType connectorType,
        @Schema(description = "Maximum charging power in kW.", example = "120.0") BigDecimal powerKw,
        @Schema(description = "Current unit price. Reservation Service snapshots this value at reservation time.",
                example = "11.90") BigDecimal pricePerKwh,
        @Schema(description = "ISO 4217 currency code.", example = "TRY") String currency,
        @Schema(description = "Physical operating state. Not date-based booking availability.", example = "AVAILABLE")
        ChargingPointStatus status) {

    public static ChargingPointResponse from(ChargingPoint point) {
        return new ChargingPointResponse(
                point.getId(),
                point.getStation().getId(),
                point.getStation().getName(),
                point.getConnectorType(),
                point.getPowerKw(),
                point.getPricePerKwh(),
                point.getCurrency(),
                point.getStatus());
    }
}
