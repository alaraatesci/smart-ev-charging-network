package edu.yeditepe.comp301.evcharging.billing.messaging;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import edu.yeditepe.comp301.evcharging.billing.bill.Bill;
import edu.yeditepe.comp301.evcharging.billing.bill.BillRepository;
import edu.yeditepe.comp301.evcharging.billing.bill.PaymentStatus;
import edu.yeditepe.comp301.evcharging.billing.support.TestEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Listener + service + database (H2) without a broker: the message handling logic in isolation. */
@SpringBootTest
@ActiveProfiles("test")
class ChargingSessionCompletedListenerIntegrationTest {

    @Autowired
    private ChargingSessionCompletedListener listener;

    @Autowired
    private BillRepository billRepository;

    @BeforeEach
    void clean() {
        billRepository.deleteAll();
    }

    @Test
    void eventCreatesBillWithLockedTariff() {
        listener.onChargingSessionCompleted(TestEvents.completed(15, "demo-user-1"));

        Bill bill = billRepository.findBySessionId(15L).orElseThrow();
        assertThat(bill.getAmount()).isEqualByComparingTo("96.00");
        assertThat(bill.getPricePerKwh()).isEqualByComparingTo("8.0000");
        assertThat(bill.getCurrency()).isEqualTo("TRY");
        assertThat(bill.getPaymentStatus()).isEqualTo(PaymentStatus.SIMULATED_PAID);
    }

    @Test
    void duplicateDeliveryCreatesOnlyOneBill() {
        ChargingSessionCompletedEvent event = TestEvents.completed(15, "demo-user-1");

        listener.onChargingSessionCompleted(event);
        listener.onChargingSessionCompleted(event);
        // The same session published twice with different event IDs (outbox retry after a lost confirm)
        listener.onChargingSessionCompleted(TestEvents.completed(15, "demo-user-1"));

        assertThat(billRepository.countBySessionId(15L)).isEqualTo(1);
    }

    @Test
    void concurrentDuplicateDeliveriesCreateOnlyOneBillAndDoNotFail() throws Exception {
        ChargingSessionCompletedEvent event = TestEvents.completed(16, "demo-user-1");
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch startGate = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                futures.add(executor.submit(() -> {
                    startGate.await();
                    listener.onChargingSessionCompleted(event);
                    return null;
                }));
            }
            startGate.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS); // throws if any delivery failed
            }
        }
        finally {
            executor.shutdownNow();
        }

        assertThat(billRepository.countBySessionId(16L)).isEqualTo(1);
    }

    @Test
    void invalidEventIsRejectedForTheDeadLetterQueueAndCreatesNoBill() {
        ChargingSessionCompletedEvent invalid = new ChargingSessionCompletedEvent(UUID.randomUUID(), 17L,
                "demo-user-1", TestEvents.COMPLETED_AT, new BigDecimal("12.000"), null, "TRY");

        assertThatThrownBy(() -> listener.onChargingSessionCompleted(invalid))
                .isInstanceOf(InvalidChargingEventException.class);
        assertThat(billRepository.count()).isZero();
    }
}
