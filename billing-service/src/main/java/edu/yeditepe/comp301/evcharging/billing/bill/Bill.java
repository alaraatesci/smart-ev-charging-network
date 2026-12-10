package edu.yeditepe.comp301.evcharging.billing.bill;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Invoice for one completed charging session. The database allows only one bill per session
 * (unique constraint uk_bills_session), which makes event processing idempotent.
 */
@Entity
@Table(name = "bills")
public class Bill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private Long sessionId;

    /** ID of the ChargingSessionCompleted event that created this bill (for tracing). */
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 100)
    private String userId;

    @Column(name = "energy_kwh", nullable = false, updatable = false, precision = 12, scale = 3)
    private BigDecimal energyKwh;

    @Column(name = "price_per_kwh", nullable = false, updatable = false, precision = 10, scale = 4)
    private BigDecimal pricePerKwh;

    @Column(name = "amount", nullable = false, updatable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus;

    @Column(name = "session_completed_at", nullable = false, updatable = false)
    private Instant sessionCompletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Bill() {
        // for JPA
    }

    public static Bill create(Long sessionId, UUID eventId, String userId, BigDecimal energyKwh,
                              BigDecimal pricePerKwh, String currency, Instant sessionCompletedAt, Instant now) {
        Bill bill = new Bill();
        bill.sessionId = sessionId;
        bill.eventId = eventId;
        bill.userId = userId;
        bill.energyKwh = energyKwh;
        bill.pricePerKwh = pricePerKwh;
        bill.amount = InvoiceCalculator.amount(energyKwh, pricePerKwh);
        bill.currency = currency;
        bill.paymentStatus = PaymentStatus.SIMULATED_PAID;
        bill.sessionCompletedAt = sessionCompletedAt;
        bill.createdAt = now;
        return bill;
    }

    public boolean isOwnedBy(String candidateUserId) {
        return userId.equals(candidateUserId);
    }

    public Long getId() {
        return id;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getUserId() {
        return userId;
    }

    public BigDecimal getEnergyKwh() {
        return energyKwh;
    }

    public BigDecimal getPricePerKwh() {
        return pricePerKwh;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public Instant getSessionCompletedAt() {
        return sessionCompletedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
