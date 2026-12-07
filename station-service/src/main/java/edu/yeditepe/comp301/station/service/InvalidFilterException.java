package edu.yeditepe.comp301.station.service;

/** Thrown when a query filter has an invalid value. Mapped to HTTP 400. */
public class InvalidFilterException extends RuntimeException {

    private final String parameter;

    public InvalidFilterException(String parameter, String message) {
        super(message);
        this.parameter = parameter;
    }

    public String getParameter() {
        return parameter;
    }
}
