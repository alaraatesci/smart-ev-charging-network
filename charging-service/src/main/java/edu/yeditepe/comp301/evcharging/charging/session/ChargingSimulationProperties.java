package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param powerKw simulated charging power. 22 kW is a typical AC charger; the local demo uses 720 kW so that
 *                one minute of charging produces 12 kWh.
 */
@Validated
@ConfigurationProperties(prefix = "charging.simulation")
public record ChargingSimulationProperties(
        @DefaultValue("22") @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal powerKw) {
}
