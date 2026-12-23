package reservation_service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Marks a reservation COMPLETED when its charging session has ended. The message is acknowledged after the update is
 * committed. A duplicate changes nothing. An event without a known reservation goes to the dead-letter queue.
 */
@Component
public class ChargingSessionCompletedListener {

    private static final Logger log = LoggerFactory.getLogger(ChargingSessionCompletedListener.class);

    private final ReservationRepository reservationRepository;

    public ChargingSessionCompletedListener(ReservationRepository reservationRepository) {
        this.reservationRepository = reservationRepository;
    }

    @RabbitListener(queues = RabbitMqConfig.QUEUE)
    public void onChargingSessionCompleted(ChargingSessionCompletedEvent event) {
        Long id = event.reservationId();
        if (id == null) {
            throw new AmqpRejectAndDontRequeueException("Event " + event.eventId() + " has no reservationId");
        }
        if (reservationRepository.changeStatus(id, ReservationStatus.ACTIVE, ReservationStatus.COMPLETED) == 1) {
            log.info("Reservation {} completed by charging session {}", id, event.sessionId());
            return;
        }
        ReservationStatus status = reservationRepository.findById(id).map(Reservation::getStatus)
                .orElseThrow(() -> new AmqpRejectAndDontRequeueException("Reservation " + id + " was not found"));
        if (status == ReservationStatus.COMPLETED) {
            log.info("Duplicate event {} for reservation {} ignored", event.eventId(), id);
        } else {
            log.warn("Reservation {} is {}; event {} of session {} ignored", id, status, event.eventId(), event.sessionId());
        }
    }
}
