package edu.yeditepe.comp301.evcharging.billing.messaging;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;

import org.springframework.stereotype.Component;

/** Validates an incoming event before any bill is created. */
@Component
public class ChargingSessionCompletedEventValidator {

    public void validate(ChargingSessionCompletedEvent event) {
        if (event == null) {
            throw new InvalidChargingEventException("Event body is empty");
        }
        List<String> problems = new ArrayList<>();
        if (event.eventId() == null) {
            problems.add("eventId is missing");
        }
        if (event.sessionId() == null || event.sessionId() <= 0) {
            problems.add("sessionId must be a positive number");
        }
        if (event.userId() == null || event.userId().isBlank()) {
            problems.add("userId is missing");
        }
        if (event.completedAt() == null) {
            problems.add("completedAt is missing");
        }
        if (event.energyKwh() == null || event.energyKwh().signum() < 0) {
            problems.add("energyKwh must be zero or positive");
        }
        if (event.pricePerKwh() == null || event.pricePerKwh().signum() <= 0) {
            problems.add("pricePerKwh must be positive");
        }
        if (!isValidCurrency(event.currency())) {
            problems.add("currency must be an ISO 4217 code");
        }
        if (!problems.isEmpty()) {
            throw new InvalidChargingEventException("Invalid ChargingSessionCompleted event "
                    + event.eventId() + ": " + String.join(", ", problems));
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
