package com.portfolio.appointment.controller;

import com.portfolio.appointment.dto.ApiError;
import com.portfolio.appointment.dto.AppointmentSlotResponse;
import com.portfolio.appointment.dto.BookAppointmentRequest;
import com.portfolio.appointment.dto.DayScheduleResponse;
import com.portfolio.appointment.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;

@RestController
@RequestMapping("/api/v1/appointments")
@RequiredArgsConstructor
@Tag(name = "Appointments", description = "Availability lookup, booking and cancellation")
public class AppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping("/available")
    @Operation(
            summary = "Available slots for a provider on a date",
            description = """
                    Returns only slots that are still AVAILABLE and start in the future.

                    `date` is a calendar date, which is turned into an absolute UTC window using
                    `zoneId` (IANA name, default `UTC`). Pass the viewer's zone - e.g.
                    `Asia/Kolkata` - to get the slots that fall on that date *for them*.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Availability returned"),
            @ApiResponse(responseCode = "400", description = "Malformed date or unknown zone",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No such provider",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<DayScheduleResponse> getAvailableSlots(
            @Parameter(description = "Provider id", example = "1")
            @RequestParam Long providerId,

            @Parameter(description = "Calendar date, yyyy-MM-dd", example = "2026-09-01")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,

            @Parameter(description = "IANA timezone used to resolve the date", example = "UTC")
            @RequestParam(defaultValue = "UTC") String zoneId) {

        return ResponseEntity.ok(
                appointmentService.getAvailableSlots(providerId, date, ZoneId.of(zoneId)));
    }

    @GetMapping("/schedule")
    @Operation(
            summary = "Full day schedule for a provider",
            description = "Every slot on the date whatever its status, so the calendar grid can "
                    + "distinguish available, booked and cancelled blocks."
    )
    public ResponseEntity<DayScheduleResponse> getDaySchedule(
            @RequestParam Long providerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "UTC") String zoneId) {

        return ResponseEntity.ok(
                appointmentService.getDaySchedule(providerId, date, ZoneId.of(zoneId)));
    }

    @PostMapping("/book")
    @Operation(
            summary = "Book an available slot",
            description = """
                    Reserves the slot for the user inside a single transaction.

                    The slot row carries a JPA `@Version` column, so if two requests race for the
                    same slot exactly one commits; the other receives `409 Conflict` with code
                    `SLOT_UNAVAILABLE`. Booking a slot that has already started returns `400`.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Slot booked"),
            @ApiResponse(responseCode = "400", description = "Validation failure, or the slot is in the past",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Unknown slot or user",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Slot already taken",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<AppointmentSlotResponse> bookSlot(
            @Valid @RequestBody BookAppointmentRequest request) {
        return ResponseEntity.ok(appointmentService.bookSlot(request));
    }

    @PostMapping("/cancel/{slotId}")
    @Operation(
            summary = "Cancel a booked appointment",
            description = "Moves a BOOKED slot to CANCELLED and detaches the user. "
                    + "Cancelling a slot that is not currently booked returns `400`."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Appointment cancelled"),
            @ApiResponse(responseCode = "400", description = "Slot is not currently booked",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No such slot",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<AppointmentSlotResponse> cancelBooking(@PathVariable Long slotId) {
        return ResponseEntity.ok(appointmentService.cancelBooking(slotId));
    }
}
