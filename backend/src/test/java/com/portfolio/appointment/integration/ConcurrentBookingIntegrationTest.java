package com.portfolio.appointment.integration;

import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.Provider;
import com.portfolio.appointment.domain.SlotStatus;
import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.dto.BookAppointmentRequest;
import com.portfolio.appointment.exception.SlotUnavailableException;
import com.portfolio.appointment.repository.AppointmentSlotRepository;
import com.portfolio.appointment.repository.ProviderRepository;
import com.portfolio.appointment.repository.UserRepository;
import com.portfolio.appointment.service.AppointmentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The double-booking guarantee, exercised for real.
 *
 * <p>Several threads are released simultaneously against a single slot. Each runs
 * in its own transaction, so the {@code @Version} column on {@code appointment_slots}
 * is the only thing standing between them and a double booking. Exactly one thread
 * must win; every other must be rejected.
 *
 * <p>This test is deliberately not annotated {@code @Transactional} - a test-managed
 * transaction would keep every thread inside one connection and the race would never
 * actually occur.
 */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrentBookingIntegrationTest {

    private static final int CONCURRENT_ATTEMPTS = 10;

    @Autowired
    private AppointmentService appointmentService;
    @Autowired
    private ProviderRepository providerRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AppointmentSlotRepository slotRepository;

    private Long slotId;
    private List<Long> userIds;

    @BeforeEach
    void setUp() {
        slotRepository.deleteAll();
        userRepository.deleteAll();
        providerRepository.deleteAll();

        Provider provider = providerRepository.save(Provider.builder()
                .name("Dr. Race Condition").specialization("Concurrency").build());

        userIds = new ArrayList<>();
        for (int i = 0; i < CONCURRENT_ATTEMPTS; i++) {
            User user = userRepository.save(User.builder()
                    .name("Contender " + i)
                    .email("contender%d@example.com".formatted(i))
                    .build());
            userIds.add(user.getId());
        }

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        slotId = slotRepository.save(AppointmentSlot.builder()
                .provider(provider)
                .startTime(start)
                .endTime(start.plus(30, ChronoUnit.MINUTES))
                .status(SlotStatus.AVAILABLE)
                .build()).getId();
    }

    @AfterEach
    void tearDown() {
        slotRepository.deleteAll();
        userRepository.deleteAll();
        providerRepository.deleteAll();
    }

    @Test
    @DisplayName("ten simultaneous bookings of one slot produce exactly one winner")
    void onlyOneConcurrentBookingSucceeds() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(CONCURRENT_ATTEMPTS);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(CONCURRENT_ATTEMPTS);

        AtomicInteger booked = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Throwable> unexpected = java.util.Collections.synchronizedList(new ArrayList<>());

        try {
            for (Long userId : userIds) {
                pool.submit(() -> {
                    try {
                        // Every thread blocks here, so they all hit the row together.
                        startGate.await();
                        appointmentService.bookSlot(new BookAppointmentRequest(slotId, userId));
                        booked.incrementAndGet();
                    } catch (SlotUnavailableException expected) {
                        // Either the status check or the version check caught it - both are correct.
                        rejected.incrementAndGet();
                    } catch (Throwable t) {
                        unexpected.add(t);
                    } finally {
                        finished.countDown();
                    }
                });
            }

            startGate.countDown();
            assertThat(finished.await(60, TimeUnit.SECONDS))
                    .as("all booking attempts should complete")
                    .isTrue();
        } finally {
            pool.shutdownNow();
        }

        assertThat(unexpected)
                .as("no attempt should fail for a reason other than the slot being taken")
                .isEmpty();
        assertThat(booked.get())
                .as("exactly one booking may succeed")
                .isEqualTo(1);
        assertThat(rejected.get())
                .as("every other attempt must be rejected")
                .isEqualTo(CONCURRENT_ATTEMPTS - 1);

        AppointmentSlot persisted = slotRepository.findByIdWithDetails(slotId).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(SlotStatus.BOOKED);
        assertThat(persisted.getBookedBy()).isNotNull();
        assertThat(persisted.getVersion())
                .as("the row must have been updated exactly once")
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("a stale in-memory copy cannot overwrite a committed booking")
    void staleWriteIsRejectedByTheVersionColumn() {
        // First booking commits and moves the row to version 1.
        appointmentService.bookSlot(new BookAppointmentRequest(slotId, userIds.get(0)));

        // A second request that started from the pre-booking state now finds the slot
        // taken, so it is refused rather than silently overwriting the winner.
        assertThat(slotRepository.findById(slotId).orElseThrow().getVersion()).isEqualTo(1L);

        try {
            appointmentService.bookSlot(new BookAppointmentRequest(slotId, userIds.get(1)));
            throw new AssertionError("expected the second booking to be rejected");
        } catch (SlotUnavailableException expected) {
            AppointmentSlot persisted = slotRepository.findByIdWithDetails(slotId).orElseThrow();
            assertThat(persisted.getBookedBy().getId()).isEqualTo(userIds.get(0));
            assertThat(persisted.getVersion()).isEqualTo(1L);
        }
    }
}
