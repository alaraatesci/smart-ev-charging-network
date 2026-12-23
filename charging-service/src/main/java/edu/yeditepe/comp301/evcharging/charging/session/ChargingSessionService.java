package edu.yeditepe.comp301.evcharging.charging.session;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.charging.error.ConflictException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceNotFoundException;
import edu.yeditepe.comp301.evcharging.charging.messaging.ChargingSessionCompletedEvent;
import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEvent;
import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEventRepository;
import edu.yeditepe.comp301.evcharging.charging.reservation.Reservation;
import edu.yeditepe.comp301.evcharging.charging.reservation.ReservationClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Charging business rules.
 *
 * <p><b>Start</b> is idempotent per reservation: the database allows one session per reservation. A repeated
 * start by the owner returns the active session; a start after completion returns 409. Reservation Service is
 * called only for a new start and outside any database transaction, so nothing is saved if it fails.</p>
 *
 * <p><b>Stop</b> locks the session row, completes it once and writes the ChargingSessionCompleted event to the
 * outbox in the same transaction. Repeated or concurrent stops return the original result.</p>
 */
@Service
public class ChargingSessionService {

    private static final Logger log = LoggerFactory.getLogger(ChargingSessionService.class);

    private final ChargingSessionRepository sessionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ReservationClient reservationClient;
    private final ReservationEligibilityValidator eligibilityValidator;
    private final ChargingSimulationProperties simulationProperties;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public ChargingSessionService(ChargingSessionRepository sessionRepository,
                                  OutboxEventRepository outboxEventRepository,
                                  ReservationClient reservationClient,
                                  ReservationEligibilityValidator eligibilityValidator,
                                  ChargingSimulationProperties simulationProperties,
                                  JsonMapper jsonMapper,
                                  Clock clock) {
        this.sessionRepository = sessionRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.reservationClient = reservationClient;
        this.eligibilityValidator = eligibilityValidator;
        this.simulationProperties = simulationProperties;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    public StartChargingResult start(long reservationId, String userId, String bearerToken) {
        var existing = sessionRepository.findByReservationId(reservationId);
        if (existing.isPresent()) {
            return repeatedStart(existing.get(), userId);
        }

        Reservation reservation = reservationClient.getReservation(reservationId, bearerToken);
        Instant now = clock.instant();
        eligibilityValidator.validate(reservation, userId, now);

        ChargingSession session = ChargingSession.start(reservationId, userId, reservation.chargingPointId(),
                simulationProperties.powerKw(), reservation.pricePerKwh(), reservation.currency(), now);
        try {
            ChargingSession saved = sessionRepository.saveAndFlush(session);
            log.info("Started charging session {} for reservation {} (user {})", saved.getId(), reservationId, userId);
            return new StartChargingResult(saved, true);
        }
        catch (DataIntegrityViolationException ex) {
            // A concurrent request for the same reservation inserted first (unique constraint).
            ChargingSession winner = sessionRepository.findByReservationId(reservationId).orElseThrow(() -> ex);
            return repeatedStart(winner, userId);
        }
    }

    private StartChargingResult repeatedStart(ChargingSession session, String userId) {
        if (!session.isOwnedBy(userId)) {
            throw new ResourceAccessDeniedException("RESERVATION_OWNED_BY_ANOTHER_USER",
                    "Reservation " + session.getReservationId() + " belongs to another user.");
        }
        if (session.isActive()) {
            return new StartChargingResult(session, false);
        }
        throw new ConflictException("SESSION_ALREADY_COMPLETED",
                "The charging session for reservation " + session.getReservationId()
                        + " is already completed. A reservation can be used for only one session.");
    }

    @Transactional
    public ChargingSession stop(long sessionId, String userId) {
        ChargingSession session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> sessionNotFound(sessionId));
        ensureOwner(session, userId);

        if (!session.complete(clock.instant())) {
            return session; // already completed: keep the original end time and energy
        }

        ChargingSessionCompletedEvent event = new ChargingSessionCompletedEvent(UUID.randomUUID(), session.getId(),
                session.getReservationId(), session.getUserId(), session.getEndedAt(), session.getEnergyKwh(), session.getPricePerKwh(),
                session.getCurrency());
        outboxEventRepository.save(OutboxEvent.pending(event.eventId(), ChargingSessionCompletedEvent.EVENT_TYPE,
                session.getId(), jsonMapper.writeValueAsString(event), clock.instant()));
        log.info("Completed charging session {}: {} s, {} kWh; event {} stored in outbox", session.getId(),
                session.getDurationSeconds(), session.getEnergyKwh(), event.eventId());
        return session;
    }

    @Transactional(readOnly = true)
    public ChargingSession getSession(long sessionId, String userId) {
        ChargingSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> sessionNotFound(sessionId));
        ensureOwner(session, userId);
        return session;
    }

    @Transactional(readOnly = true)
    public List<ChargingSession> history(String userId) {
        return sessionRepository.findByUserIdOrderByStartedAtDesc(userId);
    }

    /**
     * Lets Reservation Service ask whether a reservation is being charged before it cancels it.
     * Returns null when no session exists for the reservation.
     */
    @Transactional(readOnly = true)
    public ChargingSession findSessionForReservation(long reservationId, String userId) {
        ChargingSession session = sessionRepository.findByReservationId(reservationId).orElse(null);
        if (session != null) {
            ensureOwner(session, userId);
        }
        return session;
    }

    private static void ensureOwner(ChargingSession session, String userId) {
        if (!session.isOwnedBy(userId)) {
            throw new ResourceAccessDeniedException("SESSION_OWNED_BY_ANOTHER_USER",
                    "Charging session " + session.getId() + " belongs to another user.");
        }
    }

    private static ResourceNotFoundException sessionNotFound(long sessionId) {
        return new ResourceNotFoundException("SESSION_NOT_FOUND", "Charging session " + sessionId + " was not found.");
    }
}
