package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Simulation rule: energy (kWh) = power (kW) x elapsed time (hours).
 * Duration is counted in whole seconds; energy is rounded to 3 decimals (1 Wh) with HALF_UP.
 * Example: 720 kW for 60 s = 720 x 60 / 3600 = 12.000 kWh.
 */
public final class EnergyCalculator {

    public static final int ENERGY_SCALE = 3;
    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);

    private EnergyCalculator() {
    }

    public static BigDecimal energyKwh(BigDecimal powerKw, long durationSeconds) {
        if (powerKw == null || powerKw.signum() <= 0) {
            throw new IllegalArgumentException("powerKw must be positive");
        }
        if (durationSeconds < 0) {
            throw new IllegalArgumentException("durationSeconds must not be negative");
        }
        return powerKw.multiply(BigDecimal.valueOf(durationSeconds))
                .divide(SECONDS_PER_HOUR, ENERGY_SCALE, RoundingMode.HALF_UP);
    }
}
