package com.portfolio.appointment.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class DayWindowTest {

    @Test
    @DisplayName("a UTC date spans exactly midnight to midnight")
    void utcDaySpansMidnightToMidnight() {
        DayWindow window = DayWindow.of(LocalDate.of(2026, 9, 1), ZoneOffset.UTC);

        assertThat(window.start()).isEqualTo(Instant.parse("2026-09-01T00:00:00Z"));
        assertThat(window.end()).isEqualTo(Instant.parse("2026-09-02T00:00:00Z"));
    }

    @Test
    @DisplayName("a zoned date is shifted by that zone's offset")
    void zonedDayIsOffsetFromUtc() {
        // IST is UTC+5:30, so 1 Sep in Kolkata begins at 18:30 UTC on 31 Aug.
        DayWindow window = DayWindow.of(LocalDate.of(2026, 9, 1), ZoneId.of("Asia/Kolkata"));

        assertThat(window.start()).isEqualTo(Instant.parse("2026-08-31T18:30:00Z"));
        assertThat(window.end()).isEqualTo(Instant.parse("2026-09-01T18:30:00Z"));
    }

    @Test
    @DisplayName("a spring-forward day is 23 hours long, not 24")
    void handlesDaylightSavingTransition() {
        // US DST starts 08 Mar 2026; New York loses an hour at 02:00 local.
        DayWindow window = DayWindow.of(LocalDate.of(2026, 3, 8), ZoneId.of("America/New_York"));

        assertThat(Duration.between(window.start(), window.end())).isEqualTo(Duration.ofHours(23));
    }

    @Test
    @DisplayName("the window is half-open: start is inside, end is not")
    void windowIsHalfOpen() {
        DayWindow window = DayWindow.of(LocalDate.of(2026, 9, 1), ZoneOffset.UTC);

        assertThat(window.contains(window.start())).isTrue();
        assertThat(window.contains(window.end())).isFalse();
        assertThat(window.contains(window.end().minusMillis(1))).isTrue();
    }
}
