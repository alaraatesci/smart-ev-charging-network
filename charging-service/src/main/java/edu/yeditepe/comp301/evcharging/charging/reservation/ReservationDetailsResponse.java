package edu.yeditepe.comp301.evcharging.charging.reservation;

import java.math.BigDecimal;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * JSON returned by Reservation Service for GET /api/reservations/{id} (provisional team contract).
 * Only this class and {@link ReservationClient} know the external field names and status values.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReservationDetailsResponse(
        Long id,
        String userId,
        Long chargingPointId,
        String status,
        Instant startTime,
        Instant endTime,
        BigDecimal pricePerKwh,
        String currency) {
}
