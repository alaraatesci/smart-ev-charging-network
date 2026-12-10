package edu.yeditepe.comp301.evcharging.billing.bill;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * amount = energyKwh x pricePerKwh, rounded HALF_UP to 2 decimals (kurus for TRY).
 * Example: 12.000 kWh x 8.00 TRY/kWh = 96.00 TRY.
 */
public final class InvoiceCalculator {

    public static final int AMOUNT_SCALE = 2;

    private InvoiceCalculator() {
    }

    public static BigDecimal amount(BigDecimal energyKwh, BigDecimal pricePerKwh) {
        if (energyKwh == null || energyKwh.signum() < 0) {
            throw new IllegalArgumentException("energyKwh must be zero or positive");
        }
        if (pricePerKwh == null || pricePerKwh.signum() <= 0) {
            throw new IllegalArgumentException("pricePerKwh must be positive");
        }
        return energyKwh.multiply(pricePerKwh).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }
}
