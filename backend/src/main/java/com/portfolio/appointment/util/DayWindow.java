package com.portfolio.appointment.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The half-open UTC interval {@code [start, end)} that a calendar date occupies in
 * a given zone.
 *
 * <p>A date such as {@code 2026-09-01} is not a point in time; it only becomes one
 * once a zone is applied. Doing that conversion in one place keeps the "which day
 * is this slot on?" question from being answered inconsistently across queries,
 * and it handles DST transitions correctly because {@code atStartOfDay(zone)}
 * resolves the real local midnight rather than assuming 24-hour days.
 */
public record DayWindow(Instant start, Instant end) {

    public static DayWindow of(LocalDate date, ZoneId zone) {
        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();
        return new DayWindow(start, end);
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(start) && instant.isBefore(end);
    }
}
