package edu.yeditepe.comp301.evcharging.charging.messaging;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the outbox publisher periodically. Disabled in tests (charging.outbox.publisher-enabled=false),
 * where the publisher is called directly.
 */
@Component
@ConditionalOnProperty(name = "charging.outbox.publisher-enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublishScheduler {

    private final ChargingSessionCompletedPublisher publisher;

    public OutboxPublishScheduler(ChargingSessionCompletedPublisher publisher) {
        this.publisher = publisher;
    }

    @Scheduled(initialDelayString = "${charging.outbox.publish-interval-ms:2000}",
            fixedDelayString = "${charging.outbox.publish-interval-ms:2000}")
    public void publishPendingEvents() {
        publisher.publishPending();
    }
}
