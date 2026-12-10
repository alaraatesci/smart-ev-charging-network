package edu.yeditepe.comp301.evcharging.charging.session;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import edu.yeditepe.comp301.evcharging.charging.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Repeated and concurrent start/stop requests against the real database constraints and row locks. */
class ChargingSessionConcurrencyIntegrationTest extends AbstractIntegrationTest {

    private static final int THREADS = 8;

    @Autowired
    private ChargingSessionService service;

    @Test
    void concurrentStartsCreateExactlyOneSession() throws Exception {
        // The stub answers slowly, so all requests pass the "already exists?" check before any insert happens.
        RESERVATIONS.willReturnReservation(42, USER, "CONFIRMED", WINDOW_START, WINDOW_END, "8.00", "TRY", 300);

        List<StartChargingResult> results = runConcurrently(() -> service.start(42, USER, "token"));

        assertThat(sessionRepository.count()).isEqualTo(1);
        long sessionId = sessionRepository.findByReservationId(42L).orElseThrow().getId();
        assertThat(results).allSatisfy(result -> assertThat(result.session().getId()).isEqualTo(sessionId));
        assertThat(results).filteredOn(StartChargingResult::created).hasSize(1);
    }

    @Test
    void concurrentStopsCompleteOnceAndCreateOneEvent() throws Exception {
        givenValidReservation(42);
        long sessionId = service.start(42, USER, "token").session().getId();
        CLOCK.advance(Duration.ofSeconds(60));

        List<ChargingSession> results = runConcurrently(() -> service.stop(sessionId, USER));

        assertThat(outboxEventRepository.countBySessionId(sessionId)).isEqualTo(1);
        assertThat(results).allSatisfy(session -> {
            assertThat(session.getStatus()).isEqualTo(ChargingSessionStatus.COMPLETED);
            assertThat(session.getEndedAt()).isEqualTo(NOW.plusSeconds(60));
            assertThat(session.getEnergyKwh()).isEqualByComparingTo("12.000");
        });
    }

    private static <T> List<T> runConcurrently(Callable<T> action) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try {
            CountDownLatch startGate = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(executor.submit(() -> {
                    startGate.await();
                    return action.call();
                }));
            }
            startGate.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(20, TimeUnit.SECONDS));
            }
            return results;
        }
        finally {
            executor.shutdownNow();
        }
    }
}
