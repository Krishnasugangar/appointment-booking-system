package com.portfolio.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalTime;

/**
 * Shape of the demo data generated on first start-up.
 */
@ConfigurationProperties(prefix = "app.seed")
public record SeedProperties(
        boolean enabled,
        int daysAhead,
        LocalTime workingDayStart,
        LocalTime workingDayEnd,
        int slotDurationMinutes
) {

    public SeedProperties {
        daysAhead = daysAhead <= 0 ? 14 : daysAhead;
        workingDayStart = workingDayStart == null ? LocalTime.of(9, 0) : workingDayStart;
        workingDayEnd = workingDayEnd == null ? LocalTime.of(17, 0) : workingDayEnd;
        slotDurationMinutes = slotDurationMinutes <= 0 ? 30 : slotDurationMinutes;

        if (!workingDayStart.isBefore(workingDayEnd)) {
            throw new IllegalArgumentException(
                    "app.seed.working-day-start must be earlier than app.seed.working-day-end");
        }
    }
}
