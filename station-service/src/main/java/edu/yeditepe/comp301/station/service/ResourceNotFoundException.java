package edu.yeditepe.comp301.station.service;

/** Thrown when a requested station or charging point does not exist. Mapped to HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Long id) {
        super(resource + " with id " + id + " was not found.");
    }
}
