package com.portfolio.appointment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/**
 * The single error shape returned by every failing endpoint, so the client only
 * ever has to parse one structure.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ApiError", description = "Standardised error payload")
public record ApiError(

        @Schema(example = "2026-09-01T09:30:00Z")
        Instant timestamp,

        @Schema(example = "409")
        int status,

        @Schema(example = "Conflict")
        String error,

        @Schema(description = "Stable machine-readable code for client branching", example = "SLOT_UNAVAILABLE")
        String code,

        @Schema(example = "This slot was just booked by someone else.")
        String message,

        @Schema(example = "/api/v1/appointments/book")
        String path,

        @Schema(description = "Present only for validation failures")
        List<FieldValidationError> fieldErrors
) {

    public static ApiError of(int status, String error, String code, String message, String path) {
        return new ApiError(Instant.now(), status, error, code, message, path, null);
    }

    public static ApiError withFieldErrors(int status,
                                           String error,
                                           String code,
                                           String message,
                                           String path,
                                           List<FieldValidationError> fieldErrors) {
        return new ApiError(Instant.now(), status, error, code, message, path, fieldErrors);
    }

    @Schema(name = "FieldValidationError", description = "A single rejected field")
    public record FieldValidationError(

            @Schema(example = "slotId")
            String field,

            @Schema(example = "slotId is required")
            String message
    ) {
    }
}
