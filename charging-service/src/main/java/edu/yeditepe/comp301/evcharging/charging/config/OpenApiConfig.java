package edu.yeditepe.comp301.evcharging.charging.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. Swagger UI: /swagger-ui.html, OpenAPI JSON: /v3/api-docs.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI chargingServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Charging Service API")
                        .version("v1")
                        .description("Starts and stops simulated EV charging sessions for confirmed reservations. "
                                + "Errors use RFC 9457 Problem Details (application/problem+json)."))
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("HS256-signed JWT; the user ID is read from the 'sub' claim.")));
    }
}
