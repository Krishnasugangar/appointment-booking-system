package com.portfolio.appointment.exception;

/**
 * Raised when a slot cannot be reserved because someone else already owns it, or
 * because a concurrent transaction won the optimistic-locking race.
 *
 * <p>Maps to HTTP 409 Conflict.
 */
public class SlotUnavailableException extends RuntimeException {

    public SlotUnavailableException(String message) {
        super(message);
    }

    public SlotUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
