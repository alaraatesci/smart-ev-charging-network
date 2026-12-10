package edu.yeditepe.comp301.evcharging.charging.reservation;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Connection settings for Reservation Service (owned by Student 2).
 *
 * @param baseUrl          for example http://localhost:8082 locally or http://reservation-service:8082 in Compose
 * @param connectTimeout   maximum time to open the TCP connection
 * @param readTimeout      maximum time to wait for the response
 * @param maxAttempts      total attempts for transient failures (connection refused, 502, 503, 504)
 * @param retryDelay       delay before the first retry; doubled for each further retry
 * @param approvedStatuses reservation statuses that allow charging to start (provisional: CONFIRMED)
 */
@Validated
@ConfigurationProperties(prefix = "reservation-service")
public record ReservationClientProperties(
        @NotBlank String baseUrl,
        @DefaultValue("2s") Duration connectTimeout,
        @DefaultValue("3s") Duration readTimeout,
        @DefaultValue("3") @Min(1) int maxAttempts,
        @DefaultValue("200ms") Duration retryDelay,
        @DefaultValue("CONFIRMED") @NotEmpty List<String> approvedStatuses) {
}
