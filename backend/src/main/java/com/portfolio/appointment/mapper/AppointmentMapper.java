package com.portfolio.appointment.mapper;

import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.Provider;
import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.dto.AppointmentSlotResponse;
import com.portfolio.appointment.dto.ProviderResponse;
import com.portfolio.appointment.dto.UserResponse;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Translates entities into wire DTOs.
 *
 * <p>Keeping this out of the entities stops JPA concerns (lazy proxies, the
 * {@code version} column) from leaking into the HTTP layer, and lets the API shape
 * evolve independently of the schema.
 *
 * <p>Callers are responsible for supplying entities whose {@code provider} and
 * {@code bookedBy} associations are already initialised - every repository query
 * used by the services fetch-joins them.
 */
@Component
public class AppointmentMapper {

    public ProviderResponse toProviderResponse(Provider provider) {
        if (provider == null) {
            return null;
        }
        return new ProviderResponse(
                provider.getId(),
                provider.getName(),
                provider.getSpecialization(),
                provider.getBio()
        );
    }

    public List<ProviderResponse> toProviderResponses(List<Provider> providers) {
        return providers.stream().map(this::toProviderResponse).toList();
    }

    public UserResponse toUserResponse(User user) {
        if (user == null) {
            return null;
        }
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone()
        );
    }

    public List<UserResponse> toUserResponses(List<User> users) {
        return users.stream().map(this::toUserResponse).toList();
    }

    public AppointmentSlotResponse toSlotResponse(AppointmentSlot slot) {
        if (slot == null) {
            return null;
        }
        Provider provider = slot.getProvider();
        return new AppointmentSlotResponse(
                slot.getId(),
                provider != null ? provider.getId() : null,
                provider != null ? provider.getName() : null,
                provider != null ? provider.getSpecialization() : null,
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getDurationMinutes(),
                slot.getStatus(),
                toUserResponse(slot.getBookedBy()),
                slot.getBookedAt(),
                slot.getVersion()
        );
    }

    public List<AppointmentSlotResponse> toSlotResponses(List<AppointmentSlot> slots) {
        return slots.stream().map(this::toSlotResponse).toList();
    }
}
