package com.portfolio.appointment.service;

import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.Provider;
import com.portfolio.appointment.domain.SlotStatus;
import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.dto.AppointmentSlotResponse;
import com.portfolio.appointment.dto.BookAppointmentRequest;
import com.portfolio.appointment.dto.DayScheduleResponse;
import com.portfolio.appointment.exception.InvalidBookingException;
import com.portfolio.appointment.exception.ResourceNotFoundException;
import com.portfolio.appointment.exception.SlotUnavailableException;
import com.portfolio.appointment.mapper.AppointmentMapper;
import com.portfolio.appointment.repository.AppointmentSlotRepository;
import com.portfolio.appointment.repository.ProviderRepository;
import com.portfolio.appointment.repository.UserRepository;
import com.portfolio.appointment.service.impl.AppointmentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Booking rules in isolation. A fixed clock makes "in the past" deterministic
 * rather than a function of when the suite happens to run.
 */
@ExtendWith(MockitoExtension.class)
class AppointmentServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-09-01T10:00:00Z");
    private static final Long SLOT_ID = 42L;
    private static final Long USER_ID = 7L;

    @Mock
    private AppointmentSlotRepository slotRepository;
    @Mock
    private ProviderRepository providerRepository;
    @Mock
    private UserRepository userRepository;

    private AppointmentServiceImpl service;

    private Provider provider;
    private User user;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new AppointmentServiceImpl(
                slotRepository, providerRepository, userRepository, new AppointmentMapper(), fixedClock);

        provider = Provider.builder().id(1L).name("Dr. Anita Rao").specialization("Cardiology").build();
        user = User.builder().id(USER_ID).name("Priya Sharma").email("priya@example.com").build();
    }

    private AppointmentSlot slot(SlotStatus status, Instant start) {
        return AppointmentSlot.builder()
                .id(SLOT_ID)
                .provider(provider)
                .startTime(start)
                .endTime(start.plusSeconds(1800))
                .status(status)
                .version(0L)
                .build();
    }

    private BookAppointmentRequest request() {
        return new BookAppointmentRequest(SLOT_ID, USER_ID);
    }

    // ------------------------------------------------------------------
    // Booking
    // ------------------------------------------------------------------

    @Test
    @DisplayName("books an available future slot and returns it as BOOKED")
    void booksAvailableSlot() {
        AppointmentSlot slot = slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600));
        when(slotRepository.findByIdWithDetails(SLOT_ID)).thenReturn(Optional.of(slot));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(slotRepository.saveAndFlush(any(AppointmentSlot.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentSlotResponse response = service.bookSlot(request());

        assertThat(response.status()).isEqualTo(SlotStatus.BOOKED);
        assertThat(response.bookedBy()).isNotNull();
        assertThat(response.bookedBy().email()).isEqualTo("priya@example.com");
        assertThat(response.bookedAt()).isEqualTo(NOW);
        assertThat(response.providerName()).isEqualTo("Dr. Anita Rao");
        verify(slotRepository).saveAndFlush(slot);
    }

    @Test
    @DisplayName("rejects booking a slot that is already BOOKED")
    void rejectsAlreadyBookedSlot() {
        AppointmentSlot slot = slot(SlotStatus.BOOKED, NOW.plusSeconds(3600));
        when(slotRepository.findByIdWithDetails(SLOT_ID)).thenReturn(Optional.of(slot));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatExceptionOfType(SlotUnavailableException.class)
                .isThrownBy(() -> service.bookSlot(request()));

        verify(slotRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("rejects booking a slot in the past")
    void rejectsPastSlot() {
        AppointmentSlot slot = slot(SlotStatus.AVAILABLE, NOW.minusSeconds(3600));
        when(slotRepository.findByIdWithDetails(SLOT_ID)).thenReturn(Optional.of(slot));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatExceptionOfType(InvalidBookingException.class)
                .isThrownBy(() -> service.bookSlot(request()))
                .withMessageContaining("can no longer be booked");

        verify(slotRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("translates an optimistic lock failure into SlotUnavailableException")
    void translatesOptimisticLockFailure() {
        AppointmentSlot slot = slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600));
        when(slotRepository.findByIdWithDetails(SLOT_ID)).thenReturn(Optional.of(slot));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(slotRepository.saveAndFlush(any(AppointmentSlot.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(AppointmentSlot.class, SLOT_ID));

        assertThatExceptionOfType(SlotUnavailableException.class)
                .isThrownBy(() -> service.bookSlot(request()))
                .withMessageContaining("just booked by someone else")
                .withCauseInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("404s when the slot does not exist")
    void rejectsUnknownSlot() {
        when(slotRepository.findByIdWithDetails(SLOT_ID)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResourceNotFoundException.class)
                .isThrownBy(() -> service.bookSlot(request()))
                .withMessageContaining("Appointment slot");
    }

    @Test
    @DisplayName("404s when the user does not exist")
    void rejectsUnknownUser() {
        when(slotRepository.findByIdWithDetails(SLOT_ID))
                .thenReturn(Optional.of(slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600))));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResourceNotFoundException.class)
                .isThrownBy(() -> service.bookSlot(request()))
                .withMessageContaining("User");
    }

    // ------------------------------------------------------------------
    // Cancellation
    // ------------------------------------------------------------------

    @Test
    @DisplayName("cancels a booked slot and detaches the user")
    void cancelsBookedSlot() {
        AppointmentSlot slot = slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600));
        slot.book(user, NOW);
        when(slotRepository.findByIdWithDetails(SLOT_ID)).thenReturn(Optional.of(slot));
        when(slotRepository.saveAndFlush(any(AppointmentSlot.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentSlotResponse response = service.cancelBooking(SLOT_ID);

        assertThat(response.status()).isEqualTo(SlotStatus.CANCELLED);
        assertThat(response.bookedBy()).isNull();
    }

    @Test
    @DisplayName("refuses to cancel a slot that is not booked")
    void rejectsCancellingAvailableSlot() {
        when(slotRepository.findByIdWithDetails(SLOT_ID))
                .thenReturn(Optional.of(slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600))));

        assertThatExceptionOfType(InvalidBookingException.class)
                .isThrownBy(() -> service.cancelBooking(SLOT_ID));
    }

    // ------------------------------------------------------------------
    // Availability queries
    // ------------------------------------------------------------------

    @Test
    @DisplayName("returns bookable slots for the requested provider and date")
    void returnsAvailableSlots() {
        LocalDate date = LocalDate.of(2026, 9, 1);
        when(providerRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(slotRepository.findBookableSlots(anyLong(), any(), any(), any(), any()))
                .thenReturn(List.of(slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600))));

        DayScheduleResponse response = service.getAvailableSlots(1L, date, ZoneOffset.UTC);

        assertThat(response.slots()).hasSize(1);
        assertThat(response.availableSlots()).isEqualTo(1);
        assertThat(response.providerName()).isEqualTo("Dr. Anita Rao");
        assertThat(response.date()).isEqualTo(date);
    }

    @Test
    @DisplayName("does not count past AVAILABLE slots as available in the day schedule")
    void excludesPastSlotsFromAvailableCount() {
        LocalDate date = LocalDate.of(2026, 9, 1);
        when(providerRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(slotRepository.findDaySchedule(anyLong(), any(), any())).thenReturn(List.of(
                slot(SlotStatus.AVAILABLE, NOW.minusSeconds(3600)),
                slot(SlotStatus.AVAILABLE, NOW.plusSeconds(3600)),
                slot(SlotStatus.BOOKED, NOW.plusSeconds(7200))
        ));

        DayScheduleResponse response = service.getDaySchedule(1L, date, ZoneId.of("UTC"));

        assertThat(response.totalSlots()).isEqualTo(3);
        assertThat(response.availableSlots()).isEqualTo(1);
    }

    @Test
    @DisplayName("404s when asking for availability of an unknown provider")
    void rejectsUnknownProvider() {
        when(providerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResourceNotFoundException.class)
                .isThrownBy(() -> service.getAvailableSlots(99L, LocalDate.of(2026, 9, 1), ZoneOffset.UTC))
                .withMessageContaining("Provider");
    }
}
