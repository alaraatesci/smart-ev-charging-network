package edu.yeditepe.comp301.evcharging.charging.session;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChargingSessionRepository extends JpaRepository<ChargingSession, Long> {

    Optional<ChargingSession> findByReservationId(Long reservationId);

    List<ChargingSession> findByUserIdOrderByStartedAtDesc(String userId);

    /** Row lock (SELECT ... FOR UPDATE) so concurrent stop requests are processed one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ChargingSession s where s.id = :id")
    Optional<ChargingSession> findByIdForUpdate(@Param("id") Long id);
}
