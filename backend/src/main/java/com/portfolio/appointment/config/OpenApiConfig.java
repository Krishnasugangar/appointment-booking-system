package com.portfolio.appointment.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI appointmentOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Appointment Booking System API")
                        .version("1.0.0")
                        .description("""
                                REST API for booking provider time slots.

                                **Time handling** - every timestamp is an ISO-8601 UTC instant. Endpoints that
                                take a calendar `date` also accept an optional `zoneId` (IANA name, default `UTC`)
                                which is used to convert that date into an absolute UTC window.

                                **Concurrency** - `appointment_slots` carries a JPA `@Version` column. Competing
                                bookings of the same slot are resolved by optimistic locking; the losing request
                                receives `409 Conflict` with code `SLOT_UNAVAILABLE`.
                                """)
                        .contact(new Contact().name("Portfolio Project").url("https://github.com/Krishnasugangar"))
                        .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")))
                .servers(List.of(new Server().url("/").description("Current host")));
    }
}
