package edu.yeditepe.comp301.station.domain;

/**
 * Physical operating state of a charging point, owned by Station Service.
 * This is NOT date-based booking availability; that is owned by Reservation Service.
 */
public enum ChargingPointStatus {
    AVAILABLE,
    OUT_OF_ORDER
}
