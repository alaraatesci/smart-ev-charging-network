package reservation_service;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * API view of a reservation. Also the contract Charging Service reads from GET /api/reservations/{id}:
 * userId is a string equal to the JWT "sub"; times are ISO 8601 UTC; pricePerKwh/currency are the tariff
 * snapshot taken from Station Service when the reservation was created.
 */
public record ReservationResponse(
        Long id,
        String userId,
        Long chargingPointId,
        String status,
        Instant startTime,
        Instant endTime,
        BigDecimal pricePerKwh,
        String currency) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                String.valueOf(reservation.getUserId()),
                reservation.getChargingPointId(),
                reservation.getStatus() == null ? null : reservation.getStatus().name(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getPricePerKwh(),
                reservation.getCurrency());
    }
}
