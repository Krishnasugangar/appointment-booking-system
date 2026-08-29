package com.portfolio.appointment.service.impl;

import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.SlotStatus;
import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.dto.AppointmentSlotResponse;
import com.portfolio.appointment.dto.BookAppointmentRequest;
import com.portfolio.appointment.dto.DayScheduleResponse;
import com.portfolio.appointment.exception.ResourceNotFoundException;
import com.portfolio.appointment.exception.SlotUnavailableException;
import com.portfolio.appointment.mapper.AppointmentMapper;
import com.portfolio.appointment.repository.AppointmentSlotRepository;
import com.portfolio.appointment.repository.ProviderRepository;
import com.portfolio.appointment.repository.UserRepository;
import com.portfolio.appointment.service.AppointmentService;
import com.portfolio.appointment.util.DayWindow;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Booking rules and transaction boundaries.
 *
 * <p>Reads are marked {@code readOnly} so Hibernate can skip dirty checking and the
 * driver can hint the database. The two mutating operations run in their own
 * read-write transactions and are the only places where slot state changes.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentServiceImpl implements AppointmentService {

    private final AppointmentSlotRepository slotRepository;
    private final ProviderRepository providerRepository;
    private final UserRepository userRepository;
    private final AppointmentMapper mapper;
    private final Clock clock;

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    @Override
    public DayScheduleResponse getAvailableSlots(Long providerId, LocalDate date, ZoneId zone) {
        var provider = providerRepository.findById(providerId)
                .orElseThrow(() -> ResourceNotFoundException.of("Provider", providerId));

        DayWindow window = DayWindow.of(date, zone);
        List<AppointmentSlot> slots = slotRepository.findBookableSlots(
                providerId, SlotStatus.AVAILABLE, window.start(), window.end(), Instant.now(clock));

        List<AppointmentSlotResponse> payload = mapper.toSlotResponses(slots);
        return new DayScheduleResponse(
                provider.getId(),
                provider.getName(),
                date,
                zone.getId(),
                payload.size(),
                payload.size(),
                payload
        );
    }

    @Override
    public DayScheduleResponse getDaySchedule(Long providerId, LocalDate date, ZoneId zone) {
        var provider = providerRepository.findById(providerId)
                .orElseThrow(() -> ResourceNotFoundException.of("Provider", providerId));

        DayWindow window = DayWindow.of(date, zone);
        Instant now = Instant.now(clock);

        List<AppointmentSlot> slots = slotRepository.findDaySchedule(providerId, window.start(), window.end());
        List<AppointmentSlotResponse> payload = mapper.toSlotResponses(slots);

        // A slot that is AVAILABLE but already in the past is not actually bookable,
        // so it must not inflate the "available" count the UI displays.
        int available = (int) slots.stream()
                .filter(slot -> slot.getStatus() == SlotStatus.AVAILABLE && !slot.hasStarted(now))
                .count();

        return new DayScheduleResponse(
                provider.getId(),
                provider.getName(),
                date,
                zone.getId(),
                payload.size(),
                available,
                payload
        );
    }

    @Override
    public List<AppointmentSlotResponse> getUserAppointments(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw ResourceNotFoundException.of("User", userId);
        }
        return mapper.toSlotResponses(slotRepository.findByUserAndStatus(userId, SlotStatus.BOOKED));
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    /**
     * Reserves a slot for a user.
     *
     * <p>Correctness under concurrency comes from the {@code @Version} column rather
     * than from the status check. The status check is what produces a friendly error
     * for the ordinary case where the slot was taken seconds ago; the version column
     * is what protects the genuine race, where two transactions both read the row as
     * {@code AVAILABLE} before either commits.
     *
     * <p>{@code saveAndFlush} is deliberate: flushing inside the try block forces the
     * versioned {@code UPDATE} to be issued now, so the conflict surfaces here where
     * it can be translated, instead of at commit time after the method has returned
     * and the exception can no longer be mapped to a meaningful response.
     *
     * <p>{@code REQUIRES_NEW} guarantees the write gets its own transaction even if a
     * caller already has one open, so a conflict rolls back only this booking.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public AppointmentSlotResponse bookSlot(BookAppointmentRequest request) {
        Instant now = Instant.now(clock);

        AppointmentSlot slot = slotRepository.findByIdWithDetails(request.slotId())
                .orElseThrow(() -> ResourceNotFoundException.of("Appointment slot", request.slotId()));

        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> ResourceNotFoundException.of("User", request.userId()));

        // Validates "not in the past" and "still AVAILABLE", raising
        // InvalidBookingException / SlotUnavailableException respectively.
        slot.book(user, now);

        try {
            slotRepository.saveAndFlush(slot);
        } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
            log.warn("Optimistic lock conflict booking slot {} for user {}: another transaction won the race",
                    request.slotId(), request.userId());
            throw new SlotUnavailableException(
                    "This slot was just booked by someone else. Please pick another time.", ex);
        }

        log.info("Slot {} booked by user {} (version now {})", slot.getId(), user.getId(), slot.getVersion());
        return mapper.toSlotResponse(slot);
    }

    /**
     * Cancels a booking. Guarded by the same optimistic lock, so cancelling a slot
     * that is being modified concurrently fails loudly instead of silently
     * overwriting the other change.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public AppointmentSlotResponse cancelBooking(Long slotId) {
        Instant now = Instant.now(clock);

        AppointmentSlot slot = slotRepository.findByIdWithDetails(slotId)
                .orElseThrow(() -> ResourceNotFoundException.of("Appointment slot", slotId));

        // Raises InvalidBookingException when the slot is not currently BOOKED.
        slot.cancel(now);

        try {
            slotRepository.saveAndFlush(slot);
        } catch (OptimisticLockingFailureException | OptimisticLockException ex) {
            log.warn("Optimistic lock conflict cancelling slot {}", slotId);
            throw new SlotUnavailableException(
                    "This appointment was modified by another request. Please refresh and try again.", ex);
        }

        log.info("Slot {} cancelled (version now {})", slot.getId(), slot.getVersion());
        return mapper.toSlotResponse(slot);
    }
}
