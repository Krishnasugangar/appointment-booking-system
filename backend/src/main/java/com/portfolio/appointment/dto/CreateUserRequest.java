package com.portfolio.appointment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(name = "CreateUserRequest", description = "Registers a user, or returns the existing one with the same email")
public record CreateUserRequest(

        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        @Schema(example = "Priya Sharma", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        @Size(max = 180, message = "email must be at most 180 characters")
        @Schema(example = "priya.sharma@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        String email,

        @Pattern(
                regexp = "^$|^[+0-9][0-9 \\-()]{5,29}$",
                message = "phone must contain 6-30 digits and may start with '+'"
        )
        @Schema(example = "+91-98000-12345")
        String phone
) {
}
