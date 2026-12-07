package edu.yeditepe.comp301.station.api;

import edu.yeditepe.comp301.station.api.dto.StationResponse;
import edu.yeditepe.comp301.station.service.StationSearchCriteria;
import edu.yeditepe.comp301.station.service.StationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(path = "/api/stations", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Stations", description = "Browse charging stations. Public read-only endpoints (no JWT required).")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping
    @Operation(summary = "List stations",
            description = """
                    Lists stations with all of their charging points. All filters are optional and combined with AND.
                    When both `connectorType` and `status` are given, a single charging point must satisfy both.
                    Valid filters with no matches return an empty array. `status` is the physical operating state;
                    date-based booking availability is served by Reservation Service.""")
    @ApiResponse(responseCode = "200", description = "Matching stations (possibly empty)",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = StationResponse.class)),
                    examples = @ExampleObject(value = ApiExamples.STATION_LIST)))
    @ApiResponse(responseCode = "400", description = "Invalid filter value",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ApiExamples.BAD_FILTER)))
    public List<StationResponse> listStations(
            @Parameter(description = "Case-insensitive search in the station address (max 100 characters).",
                    example = "kadikoy")
            @RequestParam(required = false) String location,
            @Parameter(description = "Connector type of a matching point.",
                    schema = @Schema(allowableValues = {"TYPE_2", "CCS2", "CHADEMO"}))
            @RequestParam(required = false) String connectorType,
            @Parameter(description = "Physical operating status of a matching point.",
                    schema = @Schema(allowableValues = {"AVAILABLE", "OUT_OF_ORDER"}))
            @RequestParam(required = false) String status) {
        return stationService.findStations(StationSearchCriteria.parse(location, connectorType, status));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a station with its charging points")
    @ApiResponse(responseCode = "200", description = "Station found",
            content = @Content(schema = @Schema(implementation = StationResponse.class),
                    examples = @ExampleObject(value = ApiExamples.STATION)))
    @ApiResponse(responseCode = "400", description = "ID is not a positive integer",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ApiExamples.BAD_ID)))
    @ApiResponse(responseCode = "404", description = "Station does not exist",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(value = ApiExamples.STATION_NOT_FOUND)))
    public StationResponse getStation(
            @Parameter(description = "Station ID", example = "1") @PathVariable @Positive Long id) {
        return stationService.getStation(id);
    }
}
