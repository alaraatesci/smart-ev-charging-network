package reservation_service;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final StationClient stationClient;

    public ReservationService(ReservationRepository reservationRepository, StationClient stationClient) {
        this.reservationRepository = reservationRepository;
        this.stationClient = stationClient;
    }

    public Reservation createReservation(Reservation reservation) {
        if (reservation.getStartTime() == null || reservation.getEndTime() == null || !reservation.getEndTime().isAfter(reservation.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after start time.");
        }
        if (reservation.getStartTime().isBefore(java.time.LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start time cannot be in the past.");
        }
        ChargingPointResponse chargingPoint;

        try {
            chargingPoint = stationClient.getChargingPoint(reservation.getChargingPointId());
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Station Service is currently unavailable."
            );
        }

        if ("OUT_OF_ORDER".equals(chargingPoint.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Charging point is out of order."
            );
        }

        boolean overlapping = reservationRepository
                .existsByChargingPointIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatus(
                        reservation.getChargingPointId(),
                        reservation.getEndTime(),
                        reservation.getStartTime(),
                        ReservationStatus.ACTIVE
                );

        if (overlapping) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Charging point is already reserved for this time."
            );
        }

        reservation.setPricePerKwh(chargingPoint.getPricePerKwh());
        reservation.setCurrency(chargingPoint.getCurrency());
        reservation.setStatus(ReservationStatus.ACTIVE);

        return reservationRepository.save(reservation);
    }

    public List<Reservation> getReservationsByUser(Long userId) {
        return reservationRepository.findByUserId(userId);
    }

    public Reservation cancelReservation(Long id, Long userId) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reservation not found"
                ));

        if (!userId.equals(reservation.getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot cancel this reservation."
            );
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        return reservationRepository.save(reservation);
    }
}
