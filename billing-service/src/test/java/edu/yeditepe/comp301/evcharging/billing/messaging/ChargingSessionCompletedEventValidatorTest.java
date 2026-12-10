package edu.yeditepe.comp301.evcharging.billing.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.billing.support.TestEvents;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChargingSessionCompletedEventValidatorTest {

    private final ChargingSessionCompletedEventValidator validator = new ChargingSessionCompletedEventValidator();

    @Test
    void acceptsValidEvent() {
        assertThatCode(() -> validator.validate(TestEvents.completed(15, "demo-user-1"))).doesNotThrowAnyException();
    }

    @Test
    void rejectsEventWithMissingOrInvalidFields() {
        ChargingSessionCompletedEvent invalid = new ChargingSessionCompletedEvent(null, -1L, " ", null,
                new BigDecimal("-1"), BigDecimal.ZERO, "XX");

        assertThatThrownBy(() -> validator.validate(invalid))
                .isInstanceOf(InvalidChargingEventException.class)
                .hasMessageContaining("eventId is missing")
                .hasMessageContaining("sessionId must be a positive number")
                .hasMessageContaining("userId is missing")
                .hasMessageContaining("completedAt is missing")
                .hasMessageContaining("energyKwh must be zero or positive")
                .hasMessageContaining("pricePerKwh must be positive")
                .hasMessageContaining("currency must be an ISO 4217 code");
    }

    @Test
    void rejectsMissingPrice() {
        ChargingSessionCompletedEvent noPrice = new ChargingSessionCompletedEvent(UUID.randomUUID(), 15L, "u1",
                Instant.now(), new BigDecimal("12.000"), null, "TRY");

        assertThatThrownBy(() -> validator.validate(noPrice)).isInstanceOf(InvalidChargingEventException.class);
    }

    @Test
    void rejectsEmptyBody() {
        assertThatThrownBy(() -> validator.validate(null)).isInstanceOf(InvalidChargingEventException.class);
    }
}
