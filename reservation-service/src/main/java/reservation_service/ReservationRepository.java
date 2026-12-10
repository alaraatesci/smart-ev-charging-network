package reservation_service;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByUserId(Long userId);

    List<Reservation> findByChargingPointId(Long chargingPointId);

    boolean existsByChargingPointIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatus(
            Long chargingPointId,
            Instant endTime,
            Instant startTime,
            ReservationStatus status
    );
}
