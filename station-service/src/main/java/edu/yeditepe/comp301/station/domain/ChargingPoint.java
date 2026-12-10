package edu.yeditepe.comp301.station.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Persistence entity for a single charging point (connector) at a station. */
@Entity
@Table(name = "charging_point")
public class ChargingPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private Station station;

    @Enumerated(EnumType.STRING)
    @Column(name = "connector_type", nullable = false, length = 20)
    private ConnectorType connectorType;

    @Column(name = "power_kw", nullable = false, precision = 6, scale = 1)
    private BigDecimal powerKw;

    @Column(name = "price_per_kwh", nullable = false, precision = 10, scale = 2)
    private BigDecimal pricePerKwh;

    /** ISO 4217 currency code, e.g. TRY. */
    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChargingPointStatus status;

    protected ChargingPoint() {
        // for JPA
    }

    public ChargingPoint(ConnectorType connectorType, BigDecimal powerKw, BigDecimal pricePerKwh,
                         String currency, ChargingPointStatus status) {
        this.connectorType = connectorType;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.currency = currency;
        this.status = status;
    }

    void setStation(Station station) {
        this.station = station;
    }

    public Long getId() {
        return id;
    }

    public Station getStation() {
        return station;
    }

    public ConnectorType getConnectorType() {
        return connectorType;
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

    public ChargingPointStatus getStatus() {
        return status;
    }
}
