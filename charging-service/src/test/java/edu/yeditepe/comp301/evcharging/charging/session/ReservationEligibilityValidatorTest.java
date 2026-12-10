package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Instant;

import edu.yeditepe.comp301.evcharging.charging.error.ApiException;
import edu.yeditepe.comp301.evcharging.charging.error.ReservationNotEligibleException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.charging.reservation.Reservation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationEligibilityValidatorTest {

    private static final Instant START = Instant.parse("2026-12-05T12:00:00Z");
    private static final Instant END = Instant.parse("2026-12-05T13:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-05T12:30:00Z");

    private final ReservationEligibilityValidator validator = new ReservationEligibilityValidator();

    private static Reservation reservation(String userId, boolean approved, String price, String currency) {
        return new Reservation(42, userId, 7, approved, approved ? "CONFIRMED" : "CANCELLED", START, END,
                price == null ? null : new BigDecimal(price), currency);
    }

    @Test
    void acceptsConfirmedReservationOfTheUserInsideTheWindow() {
        assertThatCode(() -> validator.validate(reservation("u1", true, "8.00", "TRY"), "u1", NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void windowStartIsInclusive() {
        assertThatCode(() -> validator.validate(reservation("u1", true, "8.00", "TRY"), "u1", START))
                .doesNotThrowAnyException();
    }

    @Test
    void windowEndIsExclusive() {
        assertError(() -> validator.validate(reservation("u1", true, "8.00", "TRY"), "u1", END),
                ReservationNotEligibleException.class, "RESERVATION_EXPIRED");
    }

    @Test
    void rejectsReservationThatHasNotStarted() {
        assertError(() -> validator.validate(reservation("u1", true, "8.00", "TRY"), "u1", START.minusSeconds(1)),
                ReservationNotEligibleException.class, "RESERVATION_NOT_STARTED");
    }

    @Test
    void rejectsReservationOfAnotherUser() {
        assertError(() -> validator.validate(reservation("u2", true, "8.00", "TRY"), "u1", NOW),
                ResourceAccessDeniedException.class, "RESERVATION_OWNED_BY_ANOTHER_USER");
    }

    @Test
    void rejectsReservationThatIsNotConfirmed() {
        assertError(() -> validator.validate(reservation("u1", false, "8.00", "TRY"), "u1", NOW),
                ReservationNotEligibleException.class, "RESERVATION_NOT_CONFIRMED");
    }

    @Test
    void rejectsMissingZeroOrNegativePrice() {
        for (String price : new String[] {null, "0", "-1.00"}) {
            assertError(() -> validator.validate(reservation("u1", true, price, "TRY"), "u1", NOW),
                    ReservationNotEligibleException.class, "RESERVATION_PRICE_INVALID");
        }
    }

    @Test
    void rejectsMissingOrUnknownCurrency() {
        for (String currency : new String[] {null, "TL", "XXQ"}) {
            assertError(() -> validator.validate(reservation("u1", true, "8.00", currency), "u1", NOW),
                    ReservationNotEligibleException.class, "RESERVATION_CURRENCY_INVALID");
        }
    }

    private static void assertError(Runnable action, Class<? extends ApiException> type, String errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(type)
                .extracting(ex -> ((ApiException) ex).getErrorCode())
                .isEqualTo(errorCode);
    }
}
