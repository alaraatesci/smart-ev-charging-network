package edu.yeditepe.comp301.evcharging.charging.error;

import org.springframework.http.HttpStatus;

/**
 * Base class for business and integration errors that are returned to clients as Problem Details.
 * Each subclass fixes the HTTP status and title; the detail message is written for API users.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String title;
    private final String errorCode;

    protected ApiException(HttpStatus status, String title, String errorCode, String detail) {
        super(detail);
        this.status = status;
        this.title = title;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
