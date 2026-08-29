package com.portfolio.appointment.domain;

/**
 * Lifecycle of an {@link AppointmentSlot}.
 *
 * <p>Persisted as a string ({@code @Enumerated(EnumType.STRING)}) so that adding or
 * reordering constants can never corrupt existing rows.
 */
public enum SlotStatus {

    /** Published by the provider and open for booking. */
    AVAILABLE,

    /** Reserved by exactly one user. */
    BOOKED,

    /** A previously booked slot that was called off; it is not re-offered. */
    CANCELLED;

    public boolean isBookable() {
        return this == AVAILABLE;
    }
}
