package edu.yeditepe.comp301.evcharging.charging.support;

import java.time.Clock;
import java.time.Instant;

import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEventRepository;
import edu.yeditepe.comp301.evcharging.charging.session.ChargingSessionRepository;
import org.junit.jupiter.api.BeforeEach;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Full application context with H2, the real security filter chain, a real HTTP reservation stub
 * and a controllable clock (now = 2026-12-05T12:30:00Z).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final Instant NOW = Instant.parse("2026-12-05T12:30:00Z");
    protected static final Instant WINDOW_START = Instant.parse("2026-12-05T12:00:00Z");
    protected static final Instant WINDOW_END = Instant.parse("2026-12-05T13:00:00Z");
    protected static final String USER = "demo-user-1";
    protected static final String OTHER_USER = "demo-user-2";

    protected static final MutableClock CLOCK = new MutableClock(NOW);
    protected static final ReservationServiceStub RESERVATIONS = ReservationServiceStub.instance();

    @TestBean
    protected Clock clock;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ChargingSessionRepository sessionRepository;

    @Autowired
    protected OutboxEventRepository outboxEventRepository;

    static Clock clock() {
        return CLOCK;
    }

    @DynamicPropertySource
    static void reservationServiceUrl(DynamicPropertyRegistry registry) {
        registry.add("reservation-service.base-url", RESERVATIONS::baseUrl);
    }

    @BeforeEach
    void resetState() {
        outboxEventRepository.deleteAll();
        sessionRepository.deleteAll();
        RESERVATIONS.reset();
        CLOCK.setInstant(NOW);
    }

    /** A confirmed reservation of demo-user-1 that is valid now, with a locked price of 8.00 TRY/kWh. */
    protected static void givenValidReservation(long reservationId) {
        RESERVATIONS.willReturnReservation(reservationId, USER, "CONFIRMED", WINDOW_START, WINDOW_END, "8.00", "TRY");
    }
}
