package com.portfolio.appointment.exception;

/**
 * Raised when an identifier in the request does not resolve to a persisted row.
 *
 * <p>Maps to HTTP 404 Not Found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException of(String resource, Object id) {
        return new ResourceNotFoundException("%s with id %s was not found.".formatted(resource, id));
    }
}
