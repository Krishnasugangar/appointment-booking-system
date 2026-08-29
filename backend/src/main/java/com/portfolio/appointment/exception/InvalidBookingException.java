package com.portfolio.appointment.exception;

/**
 * Raised when a request is well-formed but violates a business rule - booking a
 * slot in the past, or cancelling something that was never booked.
 *
 * <p>Maps to HTTP 400 Bad Request.
 */
public class InvalidBookingException extends RuntimeException {

    public InvalidBookingException(String message) {
        super(message);
    }
}
