package edu.yeditepe.comp301.evcharging.charging.messaging;

public enum OutboxEventStatus {
    /** Saved together with the session completion and waiting to be confirmed by RabbitMQ. */
    PENDING,
    /** RabbitMQ confirmed the message and routed it to at least one queue. */
    SENT
}
