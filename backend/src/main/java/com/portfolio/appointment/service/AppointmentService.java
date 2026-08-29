package com.portfolio.appointment.service;

import com.portfolio.appointment.dto.AppointmentSlotResponse;
import com.portfolio.appointment.dto.BookAppointmentRequest;
import com.portfolio.appointment.dto.DayScheduleResponse;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public interface AppointmentService {

    /** Slots that are still {@code AVAILABLE} and start in the future. */
    DayScheduleResponse getAvailableSlots(Long providerId, LocalDate date, ZoneId zone);

    /** Every slot of the day whatever its status, for rendering the calendar grid. */
    DayScheduleResponse getDaySchedule(Long providerId, LocalDate date, ZoneId zone);

    AppointmentSlotResponse bookSlot(BookAppointmentRequest request);

    AppointmentSlotResponse cancelBooking(Long slotId);

    List<AppointmentSlotResponse> getUserAppointments(Long userId);
}
