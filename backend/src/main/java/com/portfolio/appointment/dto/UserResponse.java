package com.portfolio.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UserResponse", description = "A person who can book appointments")
public record UserResponse(

        @Schema(example = "1")
        Long id,

        @Schema(example = "Priya Sharma")
        String name,

        @Schema(example = "priya.sharma@example.com")
        String email,

        @Schema(example = "+91-98000-12345")
        String phone
) {
}
