package edu.yeditepe.comp301.evcharging.charging.messaging;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findByStatusOrderByIdAsc(OutboxEventStatus status, Limit limit);

    Optional<OutboxEvent> findBySessionIdAndEventType(Long sessionId, String eventType);

    long countBySessionId(Long sessionId);
}
