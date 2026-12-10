package edu.yeditepe.comp301.evcharging.billing.messaging;

import org.junit.jupiter.api.Test;

import org.springframework.amqp.listener.ListenerExecutionFailedException;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.assertj.core.api.Assertions.assertThat;

/** Which listener failures are retried before a message goes to the dead-letter queue. */
class RabbitMqConfigTest {

    @Test
    void transientDatabaseFailureIsRetried() {
        assertThat(RabbitMqConfig.isRetryable(new ListenerExecutionFailedException("Listener threw exception",
                new DataAccessResourceFailureException("Connection refused")))).isTrue();
    }

    @Test
    void invalidEventIsNotRetried() {
        assertThat(RabbitMqConfig.isRetryable(new ListenerExecutionFailedException("Listener threw exception",
                new InvalidChargingEventException("energyKwh must be zero or positive")))).isFalse();
    }

    @Test
    void unreadableJsonIsNotRetried() {
        assertThat(RabbitMqConfig.isRetryable(new ListenerExecutionFailedException("Listener threw exception",
                new MessageConversionException("Failed to convert message")))).isFalse();
    }
}
