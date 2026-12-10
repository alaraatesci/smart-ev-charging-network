package edu.yeditepe.comp301.evcharging.billing.bill;

import java.time.Clock;
import java.util.List;

import edu.yeditepe.comp301.evcharging.billing.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.billing.error.ResourceNotFoundException;
import edu.yeditepe.comp301.evcharging.billing.messaging.ChargingSessionCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final BillRepository billRepository;
    private final Clock clock;

    public BillingService(BillRepository billRepository, Clock clock) {
        this.billRepository = billRepository;
        this.clock = clock;
    }

    /**
     * Creates the bill for a completed session, or returns the existing one if the event was already processed.
     * The price comes from the event (locked at reservation time), never from the current Station tariff.
     * A concurrent duplicate that slips past the existence check fails on the unique constraint (uk_bills_session)
     * and is handled by the caller.
     */
    @Transactional
    public BillCreationResult createBill(ChargingSessionCompletedEvent event) {
        var existing = billRepository.findBySessionId(event.sessionId());
        if (existing.isPresent()) {
            log.info("Duplicate event {} for session {} ignored; bill {} already exists", event.eventId(),
                    event.sessionId(), existing.get().getId());
            return new BillCreationResult(existing.get(), false);
        }
        Bill bill = billRepository.saveAndFlush(Bill.create(event.sessionId(), event.eventId(), event.userId(),
                event.energyKwh(), event.pricePerKwh(), event.currency(), event.completedAt(), clock.instant()));
        log.info("Created bill {} for session {}: {} kWh x {} = {} {}", bill.getId(), bill.getSessionId(),
                bill.getEnergyKwh(), bill.getPricePerKwh(), bill.getAmount(), bill.getCurrency());
        return new BillCreationResult(bill, true);
    }

    @Transactional(readOnly = true)
    public boolean billExistsForSession(long sessionId) {
        return billRepository.existsBySessionId(sessionId);
    }

    @Transactional(readOnly = true)
    public List<Bill> billsForUser(String userId, Long sessionId) {
        if (sessionId != null) {
            return billRepository.findByUserIdAndSessionId(userId, sessionId);
        }
        return billRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public Bill getBill(long billId, String userId) {
        Bill bill = billRepository.findById(billId).orElseThrow(() ->
                new ResourceNotFoundException("BILL_NOT_FOUND", "Bill " + billId + " was not found."));
        if (!bill.isOwnedBy(userId)) {
            throw new ResourceAccessDeniedException("BILL_OWNED_BY_ANOTHER_USER",
                    "Bill " + billId + " belongs to another user.");
        }
        return bill;
    }
}
