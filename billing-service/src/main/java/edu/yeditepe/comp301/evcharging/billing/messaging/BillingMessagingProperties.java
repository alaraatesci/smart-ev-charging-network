package edu.yeditepe.comp301.evcharging.billing.messaging;

import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param exchange           topic exchange used by Charging Service
 * @param routingKey         routing key of ChargingSessionCompleted
 * @param queue              Billing's durable queue
 * @param deadLetterExchange exchange that receives rejected messages
 * @param deadLetterQueue    queue that keeps permanently failing messages for inspection
 */
@Validated
@ConfigurationProperties(prefix = "billing.messaging")
public record BillingMessagingProperties(
        @DefaultValue("ev.charging.events") @NotBlank String exchange,
        @DefaultValue("charging.session.completed") @NotBlank String routingKey,
        @DefaultValue("billing.charging-session-completed") @NotBlank String queue,
        @DefaultValue("ev.charging.events.dlx") @NotBlank String deadLetterExchange,
        @DefaultValue("billing.charging-session-completed.dlq") @NotBlank String deadLetterQueue) {
}
