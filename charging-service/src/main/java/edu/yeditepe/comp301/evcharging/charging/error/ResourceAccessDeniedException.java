package edu.yeditepe.comp301.evcharging.charging.error;

import org.springframework.http.HttpStatus;

/** 403: the resource exists but belongs to another user. */
public class ResourceAccessDeniedException extends ApiException {

    public ResourceAccessDeniedException(String errorCode, String detail) {
        super(HttpStatus.FORBIDDEN, "Access denied", errorCode, detail);
    }
}
