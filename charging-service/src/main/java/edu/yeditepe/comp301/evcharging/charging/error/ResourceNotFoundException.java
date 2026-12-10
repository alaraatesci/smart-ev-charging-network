package edu.yeditepe.comp301.evcharging.charging.error;

import org.springframework.http.HttpStatus;

/** 404: the requested session or reservation does not exist. */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String errorCode, String detail) {
        super(HttpStatus.NOT_FOUND, "Resource not found", errorCode, detail);
    }
}
