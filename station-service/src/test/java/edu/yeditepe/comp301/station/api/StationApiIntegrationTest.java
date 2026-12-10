package edu.yeditepe.comp301.station.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** REST API tests over the full Spring context with the Flyway sample dataset. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StationApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void listsAllStationsWithChargingPoints() throws Exception {
        mvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Kadikoy Moda Charging Hub"))
                .andExpect(jsonPath("$[0].chargingPoints", hasSize(3)))
                .andExpect(jsonPath("$[0].chargingPoints[1].pricePerKwh").value(11.90))
                .andExpect(jsonPath("$[0].chargingPoints[1].currency").value("TRY"));
    }

    @Test
    void filtersByLocationCaseInsensitively() throws Exception {
        mvc.perform(get("/api/stations").param("location", "ISTANBUL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(1, 2, 3, 4)));
    }

    @Test
    void filtersByConnectorType() throws Exception {
        mvc.perform(get("/api/stations").param("connectorType", "CHADEMO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(1, 4, 6)));
    }

    @Test
    void combinedFilterRequiresASinglePointToMatchBoth() throws Exception {
        // Station 1 CHADEMO is OUT_OF_ORDER, station 6 CHADEMO is OUT_OF_ORDER, station 4 CHADEMO is AVAILABLE.
        mvc.perform(get("/api/stations")
                        .param("connectorType", "CHADEMO")
                        .param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(4)));
    }

    @Test
    void combinesLocationAndPointFilters() throws Exception {
        mvc.perform(get("/api/stations")
                        .param("location", "atasehir")
                        .param("connectorType", "TYPE_2")
                        .param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(2, 3)));
    }

    @Test
    void returnsEmptyListForValidFiltersWithoutMatches() throws Exception {
        mvc.perform(get("/api/stations").param("location", "Trabzon"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mvc.perform(get("/api/stations").param("location", "Izmir").param("connectorType", "CCS2"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void rejectsInvalidConnectorTypeWithProblemDetail() throws Exception {
        mvc.perform(get("/api/stations").param("connectorType", "TESLA"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Invalid request parameter"))
                .andExpect(jsonPath("$.detail", containsString("Allowed values: TYPE_2, CCS2, CHADEMO")))
                .andExpect(jsonPath("$.parameter").value("connectorType"))
                .andExpect(jsonPath("$.instance").value("/api/stations"));
    }

    @Test
    void rejectsInvalidStatusAndTooLongLocation() throws Exception {
        mvc.perform(get("/api/stations").param("status", "BUSY"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parameter").value("status"));
        mvc.perform(get("/api/stations").param("location", "a".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parameter").value("location"));
    }

    @Test
    void returnsStationDetailIncludingOutOfOrderPoints() throws Exception {
        mvc.perform(get("/api/stations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.address").value("Moda Cd. No:12, Kadikoy, Istanbul"))
                .andExpect(jsonPath("$.latitude").value(40.9876))
                .andExpect(jsonPath("$.chargingPoints", hasSize(3)))
                .andExpect(jsonPath("$.chargingPoints[*].stationId", everyItem(is(1))))
                .andExpect(jsonPath("$.chargingPoints[2].connectorType").value("CHADEMO"))
                .andExpect(jsonPath("$.chargingPoints[2].status").value("OUT_OF_ORDER"));
    }

    @Test
    void returns404ProblemForMissingStation() throws Exception {
        mvc.perform(get("/api/stations/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.detail").value("Station with id 999 was not found."));
    }

    @Test
    void returns400ForNonNumericAndNonPositiveIds() throws Exception {
        mvc.perform(get("/api/stations/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Parameter 'id' must be a positive integer."));
        mvc.perform(get("/api/stations/0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Parameter 'id' must be a positive integer."));
        mvc.perform(get("/api/charging-points/-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parameter").value("id"));
    }

    @Test
    void returnsChargingPointDetailWithTariff() throws Exception {
        mvc.perform(get("/api/charging-points/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.stationId").value(1))
                .andExpect(jsonPath("$.stationName").value("Kadikoy Moda Charging Hub"))
                .andExpect(jsonPath("$.connectorType").value("CCS2"))
                .andExpect(jsonPath("$.powerKw").value(120.0))
                .andExpect(jsonPath("$.pricePerKwh").value(11.90))
                .andExpect(jsonPath("$.currency").value("TRY"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void returnsOutOfOrderChargingPoint() throws Exception {
        mvc.perform(get("/api/charging-points/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_OF_ORDER"));
    }

    @Test
    void returns404ProblemForMissingChargingPoint() throws Exception {
        mvc.perform(get("/api/charging-points/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Charging point with id 999 was not found."));
    }

    @Test
    void availabilityRouteIsNotServedByStationService() throws Exception {
        // Owned by Reservation Service; the proxy must never send it here.
        mvc.perform(get("/api/charging-points/2/availability")
                        .param("start", "2026-12-10T09:00:00Z").param("end", "2026-12-10T10:00:00Z"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void openApiDocumentAndSwaggerUiAreAvailable() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Station Service API"))
                .andExpect(jsonPath("$.paths['/api/stations'].get.parameters[*].name")
                        .value(org.hamcrest.Matchers.containsInAnyOrder("location", "connectorType", "status")))
                .andExpect(jsonPath("$.paths['/api/stations/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/charging-points/{id}'].get.responses['200']").exists());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
