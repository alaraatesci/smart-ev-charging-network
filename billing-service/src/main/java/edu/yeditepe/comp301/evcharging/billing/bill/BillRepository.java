package edu.yeditepe.comp301.evcharging.billing.bill;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BillRepository extends JpaRepository<Bill, Long> {

    Optional<Bill> findBySessionId(Long sessionId);

    boolean existsBySessionId(Long sessionId);

    long countBySessionId(Long sessionId);

    List<Bill> findByUserIdOrderByCreatedAtDesc(String userId);

    List<Bill> findByUserIdAndSessionId(String userId, Long sessionId);
}
