package com.portfolio.appointment.dto;

import com.portfolio.appointment.domain.SlotStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Wire representation of a slot. All timestamps are ISO-8601 UTC instants
 * (e.g. {@code 2026-09-01T09:30:00Z}); converting them to the viewer's local zone
 * is the client's job.
 */
@Schema(name = "AppointmentSlotResponse", description = "A time block belonging to a provider")
public record AppointmentSlotResponse(

        @Schema(example = "42")
        Long id,

        @Schema(example = "1")
        Long providerId,

        @Schema(example = "Dr. Anita Rao")
        String providerName,

        @Schema(example = "Cardiology")
        String providerSpecialization,

        @Schema(description = "Slot start, UTC", example = "2026-09-01T09:30:00Z")
        Instant startTime,

        @Schema(description = "Slot end, UTC", example = "2026-09-01T10:00:00Z")
        Instant endTime,

        @Schema(example = "30")
        long durationMinutes,

        @Schema(example = "AVAILABLE")
        SlotStatus status,

        @Schema(description = "Present only while the slot is BOOKED")
        UserResponse bookedBy,

        @Schema(description = "When the reservation was made, UTC")
        Instant bookedAt,

        @Schema(description = "Optimistic-locking version of the row", example = "0")
        Long version
) {
}
