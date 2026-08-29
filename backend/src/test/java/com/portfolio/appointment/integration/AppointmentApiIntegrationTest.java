package com.portfolio.appointment.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.Provider;
import com.portfolio.appointment.domain.SlotStatus;
import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.dto.BookAppointmentRequest;
import com.portfolio.appointment.dto.CreateUserRequest;
import com.portfolio.appointment.repository.AppointmentSlotRepository;
import com.portfolio.appointment.repository.ProviderRepository;
import com.portfolio.appointment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end HTTP coverage: routing, validation, JSON contract, persistence and
 * the error envelope, against a real (in-memory) database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ProviderRepository providerRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AppointmentSlotRepository slotRepository;

    private Provider provider;
    private User user;
    private AppointmentSlot futureSlot;
    private AppointmentSlot pastSlot;
    private LocalDate futureDate;

    @BeforeEach
    void setUp() {
        slotRepository.deleteAll();
        userRepository.deleteAll();
        providerRepository.deleteAll();

        provider = providerRepository.save(Provider.builder()
                .name("Dr. Anita Rao").specialization("Cardiology").build());
        user = userRepository.save(User.builder()
                .name("Priya Sharma").email("priya.sharma@example.com").phone("+91-98000-12345").build());

        Instant futureStart = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        futureDate = futureStart.atZone(ZoneOffset.UTC).toLocalDate();

        futureSlot = slotRepository.save(AppointmentSlot.builder()
                .provider(provider)
                .startTime(futureStart)
                .endTime(futureStart.plus(30, ChronoUnit.MINUTES))
                .status(SlotStatus.AVAILABLE)
                .build());

        Instant pastStart = Instant.now().minus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        pastSlot = slotRepository.save(AppointmentSlot.builder()
                .provider(provider)
                .startTime(pastStart)
                .endTime(pastStart.plus(30, ChronoUnit.MINUTES))
                .status(SlotStatus.AVAILABLE)
                .build());
    }

    // ------------------------------------------------------------------
    // Providers
    // ------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/providers returns the provider list")
    void listsProviders() throws Exception {
        mockMvc.perform(get("/api/v1/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Dr. Anita Rao"))
                .andExpect(jsonPath("$[0].specialization").value("Cardiology"));
    }

    // ------------------------------------------------------------------
    // Availability
    // ------------------------------------------------------------------

    @Test
    @DisplayName("GET /available returns future available slots as ISO-8601 UTC instants")
    void listsAvailableSlots() throws Exception {
        mockMvc.perform(get("/api/v1/appointments/available")
                        .param("providerId", provider.getId().toString())
                        .param("date", futureDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providerId").value(provider.getId()))
                .andExpect(jsonPath("$.timeZone").value("UTC"))
                .andExpect(jsonPath("$.slots", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.slots[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.slots[0].durationMinutes").value(30))
                .andExpect(jsonPath("$.slots[0].startTime").value(org.hamcrest.Matchers.endsWith("Z")));
    }

    @Test
    @DisplayName("GET /available hides slots that have already started")
    void hidesPastSlots() throws Exception {
        LocalDate pastDate = pastSlot.getStartTime().atZone(ZoneOffset.UTC).toLocalDate();

        mockMvc.perform(get("/api/v1/appointments/available")
                        .param("providerId", provider.getId().toString())
                        .param("date", pastDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slots", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    @DisplayName("GET /schedule returns every slot regardless of status")
    void returnsFullDaySchedule() throws Exception {
        mockMvc.perform(get("/api/v1/appointments/schedule")
                        .param("providerId", provider.getId().toString())
                        .param("date", futureDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSlots").value(1))
                .andExpect(jsonPath("$.availableSlots").value(1));
    }

    @Test
    @DisplayName("an unknown zoneId is rejected with 400 INVALID_DATE_TIME")
    void rejectsUnknownZone() throws Exception {
        mockMvc.perform(get("/api/v1/appointments/available")
                        .param("providerId", provider.getId().toString())
                        .param("date", futureDate.toString())
                        .param("zoneId", "Mars/Olympus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_TIME"));
    }

    @Test
    @DisplayName("a malformed date is rejected with 400 INVALID_PARAMETER")
    void rejectsMalformedDate() throws Exception {
        mockMvc.perform(get("/api/v1/appointments/available")
                        .param("providerId", provider.getId().toString())
                        .param("date", "01-09-2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    @DisplayName("an unknown provider is rejected with 404 RESOURCE_NOT_FOUND")
    void rejectsUnknownProvider() throws Exception {
        mockMvc.perform(get("/api/v1/appointments/available")
                        .param("providerId", "99999")
                        .param("date", futureDate.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/v1/appointments/available"));
    }

    // ------------------------------------------------------------------
    // Booking
    // ------------------------------------------------------------------

    @Test
    @DisplayName("POST /book reserves the slot and bumps the optimistic-locking version")
    void booksSlot() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new BookAppointmentRequest(futureSlot.getId(), user.getId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.bookedBy.email").value("priya.sharma@example.com"))
                .andExpect(jsonPath("$.version").value(1));

        AppointmentSlot reloaded = slotRepository.findByIdWithDetails(futureSlot.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(SlotStatus.BOOKED);
        assertThat(reloaded.getBookedBy().getId()).isEqualTo(user.getId());
        assertThat(reloaded.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("booking an already booked slot returns 409 SLOT_UNAVAILABLE")
    void rejectsDoubleBooking() throws Exception {
        String payload = json(new BookAppointmentRequest(futureSlot.getId(), user.getId()));

        mockMvc.perform(post("/api/v1/appointments/book")
                .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/appointments/book")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_UNAVAILABLE"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("booking a slot in the past returns 400 INVALID_BOOKING")
    void rejectsBookingPastSlot() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new BookAppointmentRequest(pastSlot.getId(), user.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING"));
    }

    @Test
    @DisplayName("a missing slotId returns 400 with a field-level error")
    void rejectsInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("slotId"));
    }

    @Test
    @DisplayName("booking an unknown slot returns 404")
    void rejectsUnknownSlot() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new BookAppointmentRequest(999999L, user.getId()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("a malformed JSON body returns 400 MALFORMED_REQUEST_BODY")
    void rejectsMalformedBody() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST_BODY"));
    }

    // ------------------------------------------------------------------
    // Cancellation
    // ------------------------------------------------------------------

    @Test
    @DisplayName("POST /cancel/{id} releases the booking")
    void cancelsBooking() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(new BookAppointmentRequest(futureSlot.getId(), user.getId()))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/appointments/cancel/" + futureSlot.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.bookedBy").doesNotExist());

        assertThat(slotRepository.findById(futureSlot.getId()).orElseThrow().getStatus())
                .isEqualTo(SlotStatus.CANCELLED);
    }

    @Test
    @DisplayName("cancelling a slot nobody booked returns 400 INVALID_BOOKING")
    void rejectsCancellingAvailableSlot() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/cancel/" + futureSlot.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_BOOKING"));
    }

    @Test
    @DisplayName("cancelling an unknown slot returns 404")
    void rejectsCancellingUnknownSlot() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/cancel/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    // ------------------------------------------------------------------
    // Users
    // ------------------------------------------------------------------

    @Test
    @DisplayName("POST /users is idempotent on email")
    void registeringTwiceReusesTheSameUser() throws Exception {
        String payload = json(new CreateUserRequest("New Person", "new.person@example.com", "+91-98000-99999"));

        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new.person@example.com"));

        mockMvc.perform(post("/api/v1/users").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated());

        assertThat(userRepository.findAll()).hasSize(2);
    }

    @Test
    @DisplayName("registering with an invalid email returns a field-level 400")
    void rejectsInvalidEmail() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CreateUserRequest("No Email", "not-an-email", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"));
    }

    @Test
    @DisplayName("GET /users/{id}/appointments lists what the user currently holds")
    void listsUserAppointments() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/book")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(new BookAppointmentRequest(futureSlot.getId(), user.getId()))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + user.getId() + "/appointments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(futureSlot.getId()));
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
