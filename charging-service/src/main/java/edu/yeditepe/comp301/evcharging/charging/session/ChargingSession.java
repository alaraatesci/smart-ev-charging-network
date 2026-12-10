package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A simulated charging session. The database enforces one session per reservation
 * (unique constraint uk_charging_sessions_reservation, see V1 migration).
 */
@Entity
@Table(name = "charging_sessions")
public class ChargingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false, updatable = false)
    private Long reservationId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 100)
    private String userId;

    @Column(name = "charging_point_id", nullable = false, updatable = false)
    private Long chargingPointId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private ChargingSessionStatus status;

    /** Simulated charging power applied to this session. */
    @Column(name = "power_kw", nullable = false, updatable = false, precision = 8, scale = 2)
    private BigDecimal powerKw;

    /** Price locked by Reservation Service; copied here so later tariff changes do not affect the bill. */
    @Column(name = "price_per_kwh", nullable = false, updatable = false, precision = 10, scale = 4)
    private BigDecimal pricePerKwh;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(name = "energy_kwh", precision = 12, scale = 3)
    private BigDecimal energyKwh;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ChargingSession() {
        // for JPA
    }

    private ChargingSession(Long reservationId, String userId, Long chargingPointId, BigDecimal powerKw,
                            BigDecimal pricePerKwh, String currency, Instant startedAt) {
        this.reservationId = reservationId;
        this.userId = userId;
        this.chargingPointId = chargingPointId;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.currency = currency;
        this.startedAt = startedAt;
        this.status = ChargingSessionStatus.ACTIVE;
    }

    public static ChargingSession start(Long reservationId, String userId, Long chargingPointId, BigDecimal powerKw,
                                        BigDecimal pricePerKwh, String currency, Instant startedAt) {
        return new ChargingSession(reservationId, userId, chargingPointId, powerKw, pricePerKwh, currency, startedAt);
    }

    /**
     * Completes the session once. Calling it again has no effect, so the original end time and energy are kept.
     *
     * @return true if the session was completed by this call
     */
    public boolean complete(Instant endTime) {
        if (status == ChargingSessionStatus.COMPLETED) {
            return false;
        }
        Instant effectiveEnd = endTime.isBefore(startedAt) ? startedAt : endTime;
        this.endedAt = effectiveEnd;
        this.durationSeconds = Duration.between(startedAt, effectiveEnd).getSeconds();
        this.energyKwh = EnergyCalculator.energyKwh(powerKw, durationSeconds);
        this.status = ChargingSessionStatus.COMPLETED;
        return true;
    }

    public boolean isOwnedBy(String candidateUserId) {
        return userId.equals(candidateUserId);
    }

    public boolean isActive() {
        return status == ChargingSessionStatus.ACTIVE;
    }

    public Long getId() {
        return id;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public String getUserId() {
        return userId;
    }

    public Long getChargingPointId() {
        return chargingPointId;
    }

    public ChargingSessionStatus getStatus() {
        return status;
    }

    public BigDecimal getPowerKw() {
        return powerKw;
    }

    public BigDecimal getPricePerKwh() {
        return pricePerKwh;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public Long getDurationSeconds() {
        return durationSeconds;
    }

    public BigDecimal getEnergyKwh() {
        return energyKwh;
    }

    public Long getVersion() {
        return version;
    }
}
