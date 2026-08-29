package com.portfolio.appointment.domain;

import com.portfolio.appointment.exception.InvalidBookingException;
import com.portfolio.appointment.exception.SlotUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

/**
 * The state machine lives in the entity, so it is tested without Spring or a database.
 */
class AppointmentSlotTest {

    private static final Instant NOW = Instant.parse("2026-09-01T10:00:00Z");

    private final User user = User.builder().id(1L).name("Priya").email("priya@example.com").build();

    private AppointmentSlot futureSlot() {
        return AppointmentSlot.builder()
                .id(100L)
                .provider(Provider.builder().id(1L).name("Dr. Rao").specialization("Cardiology").build())
                .startTime(NOW.plusSeconds(3600))
                .endTime(NOW.plusSeconds(5400))
                .status(SlotStatus.AVAILABLE)
                .version(0L)
                .build();
    }

    @Nested
    @DisplayName("book()")
    class Book {

        @Test
        @DisplayName("moves an available future slot to BOOKED and records the owner")
        void booksAvailableSlot() {
            AppointmentSlot slot = futureSlot();

            slot.book(user, NOW);

            assertThat(slot.getStatus()).isEqualTo(SlotStatus.BOOKED);
            assertThat(slot.getBookedBy()).isEqualTo(user);
            assertThat(slot.getBookedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("rejects a slot that has already started")
        void rejectsPastSlot() {
            AppointmentSlot slot = futureSlot();
            slot.setStartTime(NOW.minusSeconds(60));

            assertThatExceptionOfType(InvalidBookingException.class)
                    .isThrownBy(() -> slot.book(user, NOW))
                    .withMessageContaining("can no longer be booked");
        }

        @Test
        @DisplayName("treats a slot starting exactly now as already started")
        void rejectsSlotStartingExactlyNow() {
            AppointmentSlot slot = futureSlot();
            slot.setStartTime(NOW);

            assertThatExceptionOfType(InvalidBookingException.class)
                    .isThrownBy(() -> slot.book(user, NOW));
        }

        @Test
        @DisplayName("rejects a slot somebody else already booked")
        void rejectsAlreadyBookedSlot() {
            AppointmentSlot slot = futureSlot();
            slot.book(user, NOW);

            User other = User.builder().id(2L).name("Arjun").email("arjun@example.com").build();

            assertThatExceptionOfType(SlotUnavailableException.class)
                    .isThrownBy(() -> slot.book(other, NOW))
                    .withMessageContaining("BOOKED");
        }

        @Test
        @DisplayName("rejects a cancelled slot - cancelled slots are not re-offered")
        void rejectsCancelledSlot() {
            AppointmentSlot slot = futureSlot();
            slot.book(user, NOW);
            slot.cancel(NOW);

            assertThatExceptionOfType(SlotUnavailableException.class)
                    .isThrownBy(() -> slot.book(user, NOW))
                    .withMessageContaining("CANCELLED");
        }
    }

    @Nested
    @DisplayName("cancel()")
    class Cancel {

        @Test
        @DisplayName("releases the user and stamps the cancellation time")
        void cancelsBookedSlot() {
            AppointmentSlot slot = futureSlot();
            slot.book(user, NOW);

            slot.cancel(NOW.plusSeconds(10));

            assertThat(slot.getStatus()).isEqualTo(SlotStatus.CANCELLED);
            assertThat(slot.getBookedBy()).isNull();
            assertThat(slot.getBookedAt()).isNull();
            assertThat(slot.getCancelledAt()).isEqualTo(NOW.plusSeconds(10));
        }

        @Test
        @DisplayName("refuses to cancel a slot that was never booked")
        void rejectsCancellingAvailableSlot() {
            assertThatExceptionOfType(InvalidBookingException.class)
                    .isThrownBy(() -> futureSlot().cancel(NOW))
                    .withMessageContaining("Only a BOOKED slot can be cancelled");
        }
    }

    @Test
    @DisplayName("reports its duration in minutes")
    void computesDuration() {
        assertThat(futureSlot().getDurationMinutes()).isEqualTo(30);
    }

    @Test
    @DisplayName("equality is identity-based and survives being put in a hash set before persistence")
    void equalityUsesIdentity() {
        AppointmentSlot a = futureSlot();
        AppointmentSlot b = futureSlot();
        AppointmentSlot unsaved = AppointmentSlot.builder()
                .startTime(NOW).endTime(NOW.plusSeconds(1800)).build();

        assertThat(a).isEqualTo(b);
        assertThat(unsaved).isNotEqualTo(a);
        assertThatNoException().isThrownBy(() -> java.util.Set.of(a, unsaved));
    }
}
