package edu.yeditepe.comp301.station.api;

import edu.yeditepe.comp301.station.api.dto.ChargingPointResponse;
import edu.yeditepe.comp301.station.service.StationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Charging point detail. Note: {@code GET /api/charging-points/{id}/availability} is NOT served here;
 * it belongs to Reservation Service and is routed there by the frontend proxy / nginx.
 */
@RestController
@RequestMapping(path = "/api/charging-points", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Charging points",
        description = "Physical status and current tariff of a charging point. Used by Reservation Service "
                + "to validate a point and snapshot pricePerKwh/currency when a reservation is created.")
public class ChargingPointController {

    private final StationService stationService;

    public ChargingPointController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a charging point",
            description = """
                    Returns the physical status, connector, power, current unit price and currency.
                    `status` = AVAILABLE means physically operational; it does not mean free for a time window.
                    Reservation Service owns date-based availability and must snapshot `pricePerKwh` and
                    `currency` at reservation time; later tariff changes do not affect existing reservations.""")
    @ApiResponse(responseCode = "200", description = "Charging point found",
            content = @Content(schema = @Schema(implementation = ChargingPointResponse.class),
                    examples = @ExampleObject(value = ApiExamples.CHARGING_POINT)))
    @ApiResponse(responseCode = "400", description = "ID is not a positive integer",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Charging point does not exist",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ApiExamples.POINT_NOT_FOUND)))
    public ChargingPointResponse getChargingPoint(
            @Parameter(description = "Charging point ID", example = "2") @PathVariable @Positive Long id) {
        return stationService.getChargingPoint(id);
    }
}
