package edu.yeditepe.comp301.station.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI stationServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Station Service API")
                .version("v1")
                .description("""
                        Smart EV Charging Network - Station Service (COMP301).

                        Data ownership:
                        * Station Service owns stations, charging points, their **physical status** \
                        (`AVAILABLE`, `OUT_OF_ORDER`) and the **current tariff** (`pricePerKwh`, `currency`).
                        * Reservation Service owns **date-based booking availability** \
                        (`GET /api/charging-points/{id}/availability`, served by Reservation, not here) \
                        and prevents booking conflicts.
                        * Reservation Service snapshots `pricePerKwh` and `currency` at reservation time; \
                        Charging and Billing use that snapshot.

                        All endpoints in this service are public reads and do not require a JWT.
                        Errors use RFC 9457 `application/problem+json`."""));
    }
}
