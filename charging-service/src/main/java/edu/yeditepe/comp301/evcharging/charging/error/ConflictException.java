package edu.yeditepe.comp301.evcharging.charging.error;

import org.springframework.http.HttpStatus;

/** 409: the request conflicts with the current state, for example the session is already completed. */
public class ConflictException extends ApiException {

    public ConflictException(String errorCode, String detail) {
        super(HttpStatus.CONFLICT, "Conflict", errorCode, detail);
    }
}
