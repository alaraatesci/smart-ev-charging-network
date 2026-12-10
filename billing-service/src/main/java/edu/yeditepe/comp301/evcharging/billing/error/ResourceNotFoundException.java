package edu.yeditepe.comp301.evcharging.billing.error;

import org.springframework.http.HttpStatus;

/** 404: the requested invoice does not exist. */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String errorCode, String detail) {
        super(HttpStatus.NOT_FOUND, "Resource not found", errorCode, detail);
    }
}
