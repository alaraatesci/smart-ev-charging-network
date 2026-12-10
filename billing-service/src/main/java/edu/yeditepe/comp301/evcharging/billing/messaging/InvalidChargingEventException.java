package edu.yeditepe.comp301.evcharging.billing.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;

/**
 * A message that can never be processed (missing or invalid fields). It is not retried:
 * RabbitMQ moves it to the dead-letter queue for manual inspection.
 */
public class InvalidChargingEventException extends AmqpRejectAndDontRequeueException {

    public InvalidChargingEventException(String message) {
        super(message);
    }
}
