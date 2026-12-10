package edu.yeditepe.comp301.evcharging.billing.messaging;

import edu.yeditepe.comp301.evcharging.billing.bill.BillCreationResult;
import edu.yeditepe.comp301.evcharging.billing.bill.BillingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Consumes ChargingSessionCompleted events.
 *
 * <ul>
 *   <li>Acknowledgement mode AUTO: the message is acknowledged only after this method returns, i.e. after the
 *       billing transaction has committed. If the service crashes before that, RabbitMQ redelivers the message.</li>
 *   <li>Duplicates (redelivery, or the outbox publishing twice) create no second bill and are acknowledged
 *       without retries.</li>
 *   <li>Invalid messages are rejected without requeue and end up in the dead-letter queue.</li>
 * </ul>
 */
@Component
public class ChargingSessionCompletedListener {

    private static final Logger log = LoggerFactory.getLogger(ChargingSessionCompletedListener.class);

    private final BillingService billingService;
    private final ChargingSessionCompletedEventValidator validator;

    public ChargingSessionCompletedListener(BillingService billingService,
                                            ChargingSessionCompletedEventValidator validator) {
        this.billingService = billingService;
        this.validator = validator;
    }

    @RabbitListener(id = "chargingSessionCompletedListener", queues = "${billing.messaging.queue}")
    public void onChargingSessionCompleted(ChargingSessionCompletedEvent event) {
        validator.validate(event);
        log.info("Received ChargingSessionCompleted event {} for session {}", event.eventId(), event.sessionId());
        try {
            BillCreationResult result = billingService.createBill(event);
            if (!result.created()) {
                log.info("Event {} was a duplicate; existing bill {} kept", event.eventId(), result.bill().getId());
            }
        }
        catch (DataIntegrityViolationException ex) {
            // Two deliveries of the same session were processed at the same time; the other one won.
            if (billingService.billExistsForSession(event.sessionId())) {
                log.info("Concurrent duplicate event {} for session {} ignored", event.eventId(), event.sessionId());
                return;
            }
            throw ex;
        }
    }
}
