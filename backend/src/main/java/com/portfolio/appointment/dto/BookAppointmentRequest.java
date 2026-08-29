package com.portfolio.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(name = "BookAppointmentRequest", description = "Payload for reserving an available slot")
public record BookAppointmentRequest(

        @NotNull(message = "slotId is required")
        @Positive(message = "slotId must be a positive number")
        @Schema(example = "42", requiredMode = Schema.RequiredMode.REQUIRED)
        Long slotId,

        @NotNull(message = "userId is required")
        @Positive(message = "userId must be a positive number")
        @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        Long userId
) {
}
