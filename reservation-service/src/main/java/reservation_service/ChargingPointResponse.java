package reservation_service;

import java.math.BigDecimal;

public class ChargingPointResponse {

    private Long id;
    private Long stationId;
    private String stationName;
    private String connectorType;
    private BigDecimal powerKw;
    private BigDecimal pricePerKwh;
    private String currency;
    private String status;

    public Long getId() {
        return id;
    }

    public Long getStationId() {
        return stationId;
    }

    public String getStationName() {
        return stationName;
    }

    public String getConnectorType() {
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

    public String getStatus() {
        return status;
    }
}
