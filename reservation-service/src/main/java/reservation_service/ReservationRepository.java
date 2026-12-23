package reservation_service;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    /** Creates the lock row of a charging point if it does not exist yet. */
    @Modifying
    @Query(value = "INSERT INTO charging_point_locks (charging_point_id) VALUES (:chargingPointId) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    void createLockRowIfMissing(@Param("chargingPointId") Long chargingPointId);

    /** Waits until no other transaction holds the row, then keeps it locked until this transaction ends. */
    @Query(value = "SELECT charging_point_id FROM charging_point_locks WHERE charging_point_id = :chargingPointId FOR UPDATE",
            nativeQuery = true)
    Long lockChargingPointRow(@Param("chargingPointId") Long chargingPointId);
}
