package edu.yeditepe.comp301.station.api.dto;

import edu.yeditepe.comp301.station.domain.Station;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(name = "Station", description = "A charging station and all of its charging points.")
public record StationResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Kadikoy Moda Charging Hub") String name,
        @Schema(example = "Moda Cd. No:12, Kadikoy, Istanbul") String address,
        @Schema(example = "40.987600") double latitude,
        @Schema(example = "29.025900") double longitude,
        List<ChargingPointResponse> chargingPoints) {

    public static StationResponse from(Station station) {
        return new StationResponse(
                station.getId(),
                station.getName(),
                station.getAddress(),
                station.getLatitude(),
                station.getLongitude(),
                station.getChargingPoints().stream().map(ChargingPointResponse::from).toList());
    }
}
