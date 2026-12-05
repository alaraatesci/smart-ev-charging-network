package reservation_service;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByUserId(Long userId);

    List<Reservation> findByChargingPointId(Long chargingPointId);

    boolean existsByChargingPointIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatus(
            Long chargingPointId,
            LocalDateTime endTime,
            LocalDateTime startTime,
            ReservationStatus status
    );
}
