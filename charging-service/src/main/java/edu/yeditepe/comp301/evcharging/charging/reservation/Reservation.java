package edu.yeditepe.comp301.evcharging.charging.reservation;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Reservation data as the charging business logic needs it. Created by {@link ReservationClient}.
 *
 * @param approved    true when the external status is one of the configured approved statuses
 * @param status      original external status, used only in error messages
 * @param pricePerKwh price locked by Reservation Service when the reservation was created (may be null if missing)
 */
public record Reservation(
        long id,
        String userId,
        long chargingPointId,
        boolean approved,
        String status,
        Instant startTime,
        Instant endTime,
        BigDecimal pricePerKwh,
        String currency) {
}
