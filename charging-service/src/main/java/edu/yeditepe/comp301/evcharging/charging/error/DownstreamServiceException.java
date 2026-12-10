package edu.yeditepe.comp301.evcharging.charging.error;

import org.springframework.http.HttpStatus;

/**
 * 502/503/504: Reservation Service failed, was unavailable or did not answer in time.
 * No charging session is saved when this exception is thrown.
 */
public class DownstreamServiceException extends ApiException {

    private DownstreamServiceException(HttpStatus status, String title, String errorCode, String detail) {
        super(status, title, errorCode, detail);
    }

    public static DownstreamServiceException unavailable(String detail) {
        return new DownstreamServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                "Reservation Service unavailable", "RESERVATION_SERVICE_UNAVAILABLE", detail);
    }

    public static DownstreamServiceException timeout(String detail) {
        return new DownstreamServiceException(HttpStatus.GATEWAY_TIMEOUT,
                "Reservation Service timeout", "RESERVATION_SERVICE_TIMEOUT", detail);
    }

    public static DownstreamServiceException badResponse(String detail) {
        return new DownstreamServiceException(HttpStatus.BAD_GATEWAY,
                "Invalid response from Reservation Service", "RESERVATION_SERVICE_BAD_RESPONSE", detail);
    }
}
