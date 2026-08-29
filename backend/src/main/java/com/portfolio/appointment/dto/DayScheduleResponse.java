package com.portfolio.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

/**
 * A provider's full day, resolved for one calendar date in one timezone.
 *
 * <p>A calendar date only becomes an absolute time window once a zone is applied,
 * so the zone that was used is echoed back to make the response self-describing.
 */
@Schema(name = "DayScheduleResponse", description = "Every slot of one provider on one calendar day")
public record DayScheduleResponse(

        Long providerId,

        String providerName,

        @Schema(example = "2026-09-01")
        LocalDate date,

        @Schema(description = "Zone used to convert the calendar date into a UTC window", example = "UTC")
        String timeZone,

        int totalSlots,

        int availableSlots,

        List<AppointmentSlotResponse> slots
) {
}
