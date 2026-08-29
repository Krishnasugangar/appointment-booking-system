package com.portfolio.appointment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Exposes the system clock as a bean.
 *
 * <p>Services depend on this rather than calling {@code Instant.now()} directly,
 * which makes "you cannot book a slot in the past" testable by substituting a
 * fixed clock instead of relying on wall-clock timing.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
