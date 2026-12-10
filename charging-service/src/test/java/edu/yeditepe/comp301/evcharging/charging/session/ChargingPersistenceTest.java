package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEvent;
import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Database constraints created by the Flyway migration (H2 in PostgreSQL mode). */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ChargingPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:30:00Z");

    @Autowired
    private ChargingSessionRepository sessionRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @BeforeEach
    void startWithEmptyTables() {
        // The in-memory database is shared by all test classes; this test's changes are rolled back.
        outboxEventRepository.deleteAllInBatch();
        sessionRepository.deleteAllInBatch();
    }

    private static ChargingSession session(long reservationId) {
        return ChargingSession.start(reservationId, "demo-user-1", 7L, new BigDecimal("22"), new BigDecimal("8.00"),
                "TRY", NOW);
    }

    @Test
    void storesAndReadsSession() {
        ChargingSession saved = sessionRepository.saveAndFlush(session(42));

        ChargingSession loaded = sessionRepository.findByReservationId(42L).orElseThrow();
        assertThat(loaded.getId()).isEqualTo(saved.getId());
        assertThat(loaded.getPricePerKwh()).isEqualByComparingTo("8.00");
        assertThat(loaded.getStartedAt()).isEqualTo(NOW);
    }

    @Test
    void databaseAllowsOnlyOneSessionPerReservation() {
        sessionRepository.saveAndFlush(session(42));

        assertThatThrownBy(() -> sessionRepository.saveAndFlush(session(42)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseAllowsOnlyOneCompletionEventPerSession() {
        ChargingSession saved = sessionRepository.saveAndFlush(session(42));
        outboxEventRepository.saveAndFlush(OutboxEvent.pending(UUID.randomUUID(), "ChargingSessionCompleted",
                saved.getId(), "{}", NOW));

        assertThatThrownBy(() -> outboxEventRepository.saveAndFlush(OutboxEvent.pending(UUID.randomUUID(),
                "ChargingSessionCompleted", saved.getId(), "{}", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
