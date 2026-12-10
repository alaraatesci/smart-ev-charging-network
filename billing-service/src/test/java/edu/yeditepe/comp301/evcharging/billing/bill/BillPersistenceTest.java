package edu.yeditepe.comp301.evcharging.billing.bill;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BillPersistenceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:31:00Z");

    @Autowired
    private BillRepository billRepository;

    @BeforeEach
    void startWithEmptyTable() {
        // The in-memory database is shared by all test classes; this test's changes are rolled back.
        billRepository.deleteAllInBatch();
    }

    private static Bill bill(long sessionId) {
        return Bill.create(sessionId, UUID.randomUUID(), "demo-user-1", new BigDecimal("12.000"),
                new BigDecimal("8.0000"), "TRY", NOW, NOW);
    }

    @Test
    void storesBillWithExactDecimalValues() {
        billRepository.saveAndFlush(bill(15));

        Bill loaded = billRepository.findBySessionId(15L).orElseThrow();
        assertThat(loaded.getAmount()).isEqualTo(new BigDecimal("96.00"));
        assertThat(loaded.getEnergyKwh()).isEqualTo(new BigDecimal("12.000"));
    }

    @Test
    void databaseAllowsOnlyOneBillPerSession() {
        billRepository.saveAndFlush(bill(15));

        assertThatThrownBy(() -> billRepository.saveAndFlush(bill(15)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
