package edu.yeditepe.comp301.evcharging.charging.error;

import org.springframework.http.HttpStatus;

/** 422: the reservation exists but cannot be used to start charging (status, time window or price). */
public class ReservationNotEligibleException extends ApiException {

    public ReservationNotEligibleException(String errorCode, String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Reservation not eligible for charging", errorCode, detail);
    }
}
