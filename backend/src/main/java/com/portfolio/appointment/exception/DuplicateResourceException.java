package com.portfolio.appointment.exception;

/**
 * Raised when creating a resource would violate a uniqueness rule, e.g. two users
 * sharing an email address.
 *
 * <p>Maps to HTTP 409 Conflict.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
