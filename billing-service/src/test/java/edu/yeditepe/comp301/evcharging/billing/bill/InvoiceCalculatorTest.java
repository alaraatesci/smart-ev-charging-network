package edu.yeditepe.comp301.evcharging.billing.bill;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvoiceCalculatorTest {

    @Test
    void twelveKwhAtEightTryIsNinetySixTry() {
        assertThat(InvoiceCalculator.amount(new BigDecimal("12.000"), new BigDecimal("8.00")))
                .isEqualTo(new BigDecimal("96.00"));
    }

    @Test
    void roundsHalfUpToTwoDecimals() {
        // 1.235 x 1.00 = 1.235 -> 1.24
        assertThat(InvoiceCalculator.amount(new BigDecimal("1.235"), new BigDecimal("1.00")))
                .isEqualTo(new BigDecimal("1.24"));
        // 0.333 x 7.5 = 2.4975 -> 2.50
        assertThat(InvoiceCalculator.amount(new BigDecimal("0.333"), new BigDecimal("7.5")))
                .isEqualTo(new BigDecimal("2.50"));
    }

    @Test
    void zeroEnergyGivesZeroAmount() {
        assertThat(InvoiceCalculator.amount(new BigDecimal("0.000"), new BigDecimal("8.00")))
                .isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void rejectsInvalidValues() {
        assertThatThrownBy(() -> InvoiceCalculator.amount(new BigDecimal("-1"), BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> InvoiceCalculator.amount(BigDecimal.ONE, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> InvoiceCalculator.amount(BigDecimal.ONE, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
