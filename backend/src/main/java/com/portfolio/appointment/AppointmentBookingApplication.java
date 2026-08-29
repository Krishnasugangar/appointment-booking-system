package com.portfolio.appointment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.util.TimeZone;

/**
 * Entry point of the Appointment Booking System.
 *
 * <p>The JVM default timezone is pinned to UTC before the context starts. Every
 * instant that flows through the application - persisted, compared or serialised -
 * is therefore unambiguous, and the service is immune to being deployed onto a
 * host that happens to sit in a different zone.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AppointmentBookingApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(AppointmentBookingApplication.class, args);
    }
}
