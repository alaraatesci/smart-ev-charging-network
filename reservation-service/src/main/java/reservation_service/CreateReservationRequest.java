package reservation_service;

import java.time.Instant;

/**
 * Body of POST /api/reservations. Contains only what the caller may choose: the reservation ID, user, status and
 * price are set by the service, so a request cannot overwrite an existing reservation.
 */
public record CreateReservationRequest(Long chargingPointId, Instant startTime, Instant endTime) {

    Reservation toReservation(Long userId) {
        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setChargingPointId(chargingPointId);
        reservation.setStartTime(startTime);
        reservation.setEndTime(endTime);
        return reservation;
    }
}
