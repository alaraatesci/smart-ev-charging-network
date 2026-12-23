package reservation_service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class ReservationService {

    /** Tolerance for a start time chosen "now" in a minute-precision date picker. */
    static final Duration START_TIME_GRACE = Duration.ofMinutes(5);

    private final ReservationRepository reservationRepository;
    private final StationClient stationClient;

    public ReservationService(ReservationRepository reservationRepository, StationClient stationClient) {
        this.reservationRepository = reservationRepository;
        this.stationClient = stationClient;
    }

    @Transactional
    public Reservation createReservation(Reservation reservation) {
        if (reservation.getChargingPointId() == null || reservation.getChargingPointId() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid chargingPointId is required.");
        }
        if (reservation.getStartTime() == null || reservation.getEndTime() == null || !reservation.getEndTime().isAfter(reservation.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End time must be after start time.");
        }
        if (reservation.getStartTime().isBefore(Instant.now().minus(START_TIME_GRACE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start time cannot be in the past.");
        }

        ChargingPointResponse chargingPoint;
        try {
            chargingPoint = stationClient.getChargingPoint(reservation.getChargingPointId());
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Charging point " + reservation.getChargingPointId() + " was not found.");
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

        // One request at a time per charging point: without the lock, two simultaneous requests could both pass the
        // overlap check below. Taken after the Station call, so the row is not locked while waiting for Station.
        reservationRepository.createLockRowIfMissing(reservation.getChargingPointId());
        reservationRepository.lockChargingPointRow(reservation.getChargingPointId());

        if (isBooked(reservation.getChargingPointId(), reservation.getStartTime(), reservation.getEndTime())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Charging point is already reserved for this time."
            );
        }

        // Snapshot the current tariff; later Station price changes do not affect this reservation.
        reservation.setPricePerKwh(chargingPoint.getPricePerKwh());
        reservation.setCurrency(chargingPoint.getCurrency());
        reservation.setStatus(ReservationStatus.ACTIVE);

        return reservationRepository.save(reservation);
    }

    /** True when an ACTIVE reservation overlaps [start, end). The end time is exclusive. */
    public boolean isBooked(Long chargingPointId, Instant start, Instant end) {
        return reservationRepository
                .existsByChargingPointIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatus(
                        chargingPointId,
                        end,
                        start,
                        ReservationStatus.ACTIVE
                );
    }

    public List<Reservation> getReservationsByUser(Long userId) {
        return reservationRepository.findByUserId(userId);
    }

    public Reservation getReservationForUser(Long id, Long userId) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reservation " + id + " was not found."
                ));
        if (!userId.equals(reservation.getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access this reservation."
            );
        }
        return reservation;
    }

    @Transactional
    public Reservation cancelReservation(Long id, Long userId) {
        Reservation reservation = getReservationForUser(id, userId);
        reservation.setStatus(ReservationStatus.CANCELLED);
        return reservationRepository.save(reservation);
    }
}
