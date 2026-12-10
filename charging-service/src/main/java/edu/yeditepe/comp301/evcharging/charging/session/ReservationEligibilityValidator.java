package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;

import edu.yeditepe.comp301.evcharging.charging.error.ReservationNotEligibleException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.charging.reservation.Reservation;

import org.springframework.stereotype.Component;

/**
 * Rules that a reservation must satisfy before a NEW charging session can start.
 */
@Component
public class ReservationEligibilityValidator {

    public void validate(Reservation reservation, String userId, Instant now) {
        if (!reservation.userId().equals(userId)) {
            throw new ResourceAccessDeniedException("RESERVATION_OWNED_BY_ANOTHER_USER",
                    "Reservation " + reservation.id() + " belongs to another user.");
        }
        if (!reservation.approved()) {
            throw new ReservationNotEligibleException("RESERVATION_NOT_CONFIRMED",
                    "Reservation " + reservation.id() + " is " + reservation.status()
                            + "; only confirmed reservations can be used for charging.");
        }
        // Valid window: startTime <= now < endTime
        if (now.isBefore(reservation.startTime())) {
            throw new ReservationNotEligibleException("RESERVATION_NOT_STARTED",
                    "Reservation " + reservation.id() + " starts at " + reservation.startTime() + ".");
        }
        if (!now.isBefore(reservation.endTime())) {
            throw new ReservationNotEligibleException("RESERVATION_EXPIRED",
                    "Reservation " + reservation.id() + " ended at " + reservation.endTime() + ".");
        }
        BigDecimal price = reservation.pricePerKwh();
        if (price == null || price.signum() <= 0) {
            throw new ReservationNotEligibleException("RESERVATION_PRICE_INVALID",
                    "Reservation " + reservation.id() + " does not have a valid locked price per kWh.");
        }
        if (!isValidCurrency(reservation.currency())) {
            throw new ReservationNotEligibleException("RESERVATION_CURRENCY_INVALID",
                    "Reservation " + reservation.id() + " does not have a valid ISO 4217 currency code.");
        }
    }

    private static boolean isValidCurrency(String code) {
        if (code == null || code.length() != 3) {
            return false;
        }
        try {
            Currency.getInstance(code);
            return true;
        }
        catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
