package edu.yeditepe.comp301.evcharging.charging.messaging;

import java.time.Duration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param exchange       durable topic exchange for charging events
 * @param routingKey     routing key of the ChargingSessionCompleted event
 * @param confirmTimeout how long to wait for the broker's publisher confirm
 * @param batchSize      maximum number of pending events published per run
 */
@Validated
@ConfigurationProperties(prefix = "charging.messaging")
public record ChargingMessagingProperties(
        @DefaultValue("ev.charging.events") @NotBlank String exchange,
        @DefaultValue("charging.session.completed") @NotBlank String routingKey,
        @DefaultValue("5s") Duration confirmTimeout,
        @DefaultValue("50") @Min(1) int batchSize) {
}
