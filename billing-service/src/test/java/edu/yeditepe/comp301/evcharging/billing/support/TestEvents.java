package edu.yeditepe.comp301.evcharging.billing.support;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.billing.messaging.ChargingSessionCompletedEvent;

public final class TestEvents {

    public static final Instant COMPLETED_AT = Instant.parse("2026-12-05T12:31:00Z");

    private TestEvents() {
    }

    /** 12 kWh at the locked tariff of 8 TRY/kWh -> 96.00 TRY. */
    public static ChargingSessionCompletedEvent completed(long sessionId, String userId) {
        return new ChargingSessionCompletedEvent(UUID.randomUUID(), sessionId, userId, COMPLETED_AT,
                new BigDecimal("12.000"), new BigDecimal("8.0000"), "TRY");
    }
}
