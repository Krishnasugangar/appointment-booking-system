package com.portfolio.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ProviderResponse", description = "A bookable provider")
public record ProviderResponse(

        @Schema(example = "1")
        Long id,

        @Schema(example = "Dr. Anita Rao")
        String name,

        @Schema(example = "Cardiology")
        String specialization,

        @Schema(example = "Interventional cardiologist with 12 years of experience.")
        String bio
) {
}
