package com.portfolio.appointment.config;

import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.Provider;
import com.portfolio.appointment.domain.SlotStatus;
import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.repository.AppointmentSlotRepository;
import com.portfolio.appointment.repository.ProviderRepository;
import com.portfolio.appointment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with providers, users and a rolling window of slots so
 * the UI has something to show on a fresh checkout.
 *
 * <p>Guarded by a row count, so restarting against an existing MySQL volume never
 * duplicates data.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final ProviderRepository providerRepository;
    private final UserRepository userRepository;
    private final AppointmentSlotRepository slotRepository;
    private final SeedProperties seedProperties;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedProperties.enabled()) {
            log.info("Demo data seeding is disabled (app.seed.enabled=false)");
            return;
        }
        if (providerRepository.count() > 0) {
            log.info("Database already populated - skipping seed");
            return;
        }

        List<Provider> providers = providerRepository.saveAll(buildProviders());
        List<User> users = userRepository.saveAll(buildUsers());

        List<AppointmentSlot> slots = new ArrayList<>();
        for (Provider provider : providers) {
            slots.addAll(buildSlotsFor(provider));
        }
        slotRepository.saveAll(slots);

        markDemoBookings(slots, users);

        log.info("Seeded {} providers, {} users and {} slots ({} days ahead, {}-minute blocks)",
                providers.size(), users.size(), slots.size(),
                seedProperties.daysAhead(), seedProperties.slotDurationMinutes());
    }

    private List<Provider> buildProviders() {
        return List.of(
                Provider.builder()
                        .name("Dr. Anita Rao")
                        .specialization("Cardiology")
                        .bio("Interventional cardiologist focused on preventive heart care.")
                        .build(),
                Provider.builder()
                        .name("Dr. Ben Carter")
                        .specialization("Dermatology")
                        .bio("Treats chronic skin conditions and performs minor surgical procedures.")
                        .build(),
                Provider.builder()
                        .name("Dr. Chandni Iyer")
                        .specialization("General Physician")
                        .bio("Family medicine, routine check-ups and long-term care planning.")
                        .build(),
                Provider.builder()
                        .name("Dr. Daniel Okafor")
                        .specialization("Orthopedics")
                        .bio("Sports injuries, joint replacement and post-operative rehabilitation.")
                        .build()
        );
    }

    private List<User> buildUsers() {
        return List.of(
                User.builder().name("Priya Sharma").email("priya.sharma@example.com").phone("+91-98000-12345").build(),
                User.builder().name("Arjun Mehta").email("arjun.mehta@example.com").phone("+91-98000-22345").build(),
                User.builder().name("Sara Lopez").email("sara.lopez@example.com").phone("+1-415-555-0134").build()
        );
    }

    /**
     * Generates weekday slots between the configured working hours. Times are built
     * directly in UTC, matching how they are stored and served.
     */
    private List<AppointmentSlot> buildSlotsFor(Provider provider) {
        List<AppointmentSlot> slots = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);

        for (int dayOffset = 0; dayOffset < seedProperties.daysAhead(); dayOffset++) {
            LocalDate day = today.plusDays(dayOffset);
            if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            LocalTime cursor = seedProperties.workingDayStart();
            while (!cursor.plusMinutes(seedProperties.slotDurationMinutes())
                    .isAfter(seedProperties.workingDayEnd())) {

                Instant start = day.atTime(cursor).toInstant(ZoneOffset.UTC);
                Instant end = start.plusSeconds(seedProperties.slotDurationMinutes() * 60L);

                slots.add(AppointmentSlot.builder()
                        .provider(provider)
                        .startTime(start)
                        .endTime(end)
                        .status(SlotStatus.AVAILABLE)
                        .build());

                cursor = cursor.plusMinutes(seedProperties.slotDurationMinutes());
            }
        }
        return slots;
    }

    /**
     * Reserves a scattering of future slots so the grid demonstrates the BOOKED and
     * CANCELLED states without anyone having to click first.
     */
    private void markDemoBookings(List<AppointmentSlot> slots, List<User> users) {
        Instant now = Instant.now(clock);
        List<AppointmentSlot> future = slots.stream()
                .filter(slot -> slot.getStartTime().isAfter(now))
                .toList();

        int booked = 0;
        for (int i = 0; i < future.size() && booked < 12; i += 7) {
            AppointmentSlot slot = future.get(i);
            slot.book(users.get(booked % users.size()), now);
            booked++;

            // Cancel every third demo booking so the CANCELLED state is visible too.
            if (booked % 3 == 0) {
                slot.cancel(now);
            }
        }
    }
}
