package reservation_service;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;

    public ReservationService(ReservationRepository reservationRepository) {
        this.reservationRepository = reservationRepository;
    }

    public Reservation createReservation(Reservation reservation) {

        boolean overlapping = reservationRepository
                .existsByChargingPointIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatus(
                        reservation.getChargingPointId(),
                        reservation.getEndTime(),
                        reservation.getStartTime(),
                        ReservationStatus.ACTIVE
                );

        if (overlapping) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Charging point is already reserved for this time.");
        }

        reservation.setStatus(ReservationStatus.ACTIVE);
        return reservationRepository.save(reservation);
    }

    public List<Reservation> getReservationsByUser(Long userId) {
        return reservationRepository.findByUserId(userId);
    }

    public Reservation cancelReservation(Long id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Reservation not found"));

        reservation.setStatus(ReservationStatus.CANCELLED);
        return reservationRepository.save(reservation);
    }
}
