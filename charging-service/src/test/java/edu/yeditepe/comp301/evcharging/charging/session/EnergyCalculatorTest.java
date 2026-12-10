package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnergyCalculatorTest {

    @Test
    void demoPowerForOneMinuteGivesTwelveKwh() {
        assertThat(EnergyCalculator.energyKwh(new BigDecimal("720"), 60)).isEqualByComparingTo("12.000");
    }

    @Test
    void typicalAcChargerForHalfAnHour() {
        assertThat(EnergyCalculator.energyKwh(new BigDecimal("22"), 1800)).isEqualTo(new BigDecimal("11.000"));
    }

    @Test
    void roundsHalfUpToThreeDecimals() {
        // 7 kW x 1 s = 0.0019444 kWh -> 0.002
        assertThat(EnergyCalculator.energyKwh(new BigDecimal("7"), 1)).isEqualTo(new BigDecimal("0.002"));
        // 1.8 kW x 1 s = 0.0005 kWh -> 0.001 (half up)
        assertThat(EnergyCalculator.energyKwh(new BigDecimal("1.8"), 1)).isEqualTo(new BigDecimal("0.001"));
    }

    @Test
    void zeroDurationGivesZeroEnergy() {
        assertThat(EnergyCalculator.energyKwh(new BigDecimal("22"), 0)).isEqualTo(new BigDecimal("0.000"));
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> EnergyCalculator.energyKwh(BigDecimal.ZERO, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EnergyCalculator.energyKwh(BigDecimal.TEN, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sessionCompletesOnlyOnceAndKeepsOriginalValues() {
        Instant start = Instant.parse("2026-12-05T12:30:00Z");
        ChargingSession session = ChargingSession.start(42L, "demo-user-1", 7L, new BigDecimal("720"),
                new BigDecimal("8.00"), "TRY", start);

        assertThat(session.complete(start.plusSeconds(60))).isTrue();
        assertThat(session.complete(start.plusSeconds(600))).isFalse();

        assertThat(session.getStatus()).isEqualTo(ChargingSessionStatus.COMPLETED);
        assertThat(session.getEndedAt()).isEqualTo(start.plusSeconds(60));
        assertThat(session.getDurationSeconds()).isEqualTo(60);
        assertThat(session.getEnergyKwh()).isEqualByComparingTo("12.000");
    }
}
