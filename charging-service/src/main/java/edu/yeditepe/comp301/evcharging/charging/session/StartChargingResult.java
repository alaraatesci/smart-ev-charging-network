package edu.yeditepe.comp301.evcharging.charging.session;

/**
 * @param created true when this request created the session, false when an active session was returned
 */
public record StartChargingResult(ChargingSession session, boolean created) {
}
