package com.portfolio.appointment.domain;

import com.portfolio.appointment.exception.InvalidBookingException;
import com.portfolio.appointment.exception.SlotUnavailableException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A single bookable block of a provider's time.
 *
 * <p><strong>Concurrency.</strong> {@link #version} turns every update into a
 * compare-and-swap: Hibernate issues
 * {@code UPDATE ... SET status=?, version=version+1 WHERE id=? AND version=?}.
 * When two requests read the same {@code AVAILABLE} row and both try to book it,
 * the database matches zero rows for the loser and Hibernate raises an optimistic
 * locking failure, which the service translates into HTTP 409. That makes
 * double-booking impossible without holding a pessimistic lock for the duration
 * of the request.
 *
 * <p><strong>Time.</strong> {@code startTime} and {@code endTime} are
 * {@link Instant}s, i.e. absolute UTC points. Rendering them in a user's local
 * zone is strictly a presentation concern handled by the client.
 */
@Entity
@Table(
        name = "appointment_slots",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_slot_provider_start",
                columnNames = {"provider_id", "start_time"}
        ),
        indexes = {
                @Index(name = "idx_slot_provider_window", columnList = "provider_id, start_time"),
                @Index(name = "idx_slot_status", columnList = "status"),
                @Index(name = "idx_slot_booked_by", columnList = "booked_by_user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppointmentSlot extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "provider_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_slot_provider")
    )
    private Provider provider;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private SlotStatus status = SlotStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "booked_by_user_id",
            foreignKey = @ForeignKey(name = "fk_slot_booked_by_user")
    )
    private User bookedBy;

    @Column(name = "booked_at")
    private Instant bookedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    /**
     * Optimistic locking discriminator. Managed entirely by Hibernate - never set
     * it by hand.
     */
    @Version
    @Column(nullable = false)
    private Long version;

    // ------------------------------------------------------------------
    // Domain behaviour - state transitions live with the state they guard.
    // ------------------------------------------------------------------

    /**
     * Reserves this slot for {@code user}.
     *
     * @throws InvalidBookingException  if the slot has already started
     * @throws SlotUnavailableException if the slot is not {@link SlotStatus#AVAILABLE}
     */
    public void book(User user, Instant now) {
        Objects.requireNonNull(user, "user must not be null");

        if (hasStarted(now)) {
            throw new InvalidBookingException(
                    "Slot %d started at %s and can no longer be booked.".formatted(id, startTime));
        }
        if (!status.isBookable()) {
            throw new SlotUnavailableException(
                    "Slot %d is not available for booking (current status: %s).".formatted(id, status));
        }

        this.status = SlotStatus.BOOKED;
        this.bookedBy = user;
        this.bookedAt = now;
        this.cancelledAt = null;
    }

    /**
     * Releases a booking.
     *
     * @throws InvalidBookingException if the slot is not currently booked
     */
    public void cancel(Instant now) {
        if (status != SlotStatus.BOOKED) {
            throw new InvalidBookingException(
                    "Only a BOOKED slot can be cancelled; slot %d is %s.".formatted(id, status));
        }

        this.status = SlotStatus.CANCELLED;
        this.bookedBy = null;
        this.bookedAt = null;
        this.cancelledAt = now;
    }

    public boolean hasStarted(Instant now) {
        return !startTime.isAfter(now);
    }

    public long getDurationMinutes() {
        return Duration.between(startTime, endTime).toMinutes();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof AppointmentSlot slot)) {
            return false;
        }
        return id != null && Objects.equals(id, slot.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "AppointmentSlot{id=%d, start=%s, end=%s, status=%s, version=%d}"
                .formatted(id, startTime, endTime, status, version);
    }
}
