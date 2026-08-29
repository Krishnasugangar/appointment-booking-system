package com.portfolio.appointment.service.impl;

import com.portfolio.appointment.domain.User;
import com.portfolio.appointment.dto.CreateUserRequest;
import com.portfolio.appointment.dto.UserResponse;
import com.portfolio.appointment.exception.ResourceNotFoundException;
import com.portfolio.appointment.mapper.AppointmentMapper;
import com.portfolio.appointment.repository.UserRepository;
import com.portfolio.appointment.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final AppointmentMapper mapper;

    @Override
    public List<UserResponse> getAllUsers() {
        return mapper.toUserResponses(userRepository.findAllByOrderByNameAsc());
    }

    @Override
    public UserResponse getUserById(Long userId) {
        return userRepository.findById(userId)
                .map(mapper::toUserResponse)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
    }

    @Override
    public UserResponse getUserByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .map(mapper::toUserResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No user registered with email " + email));
    }

    @Override
    @Transactional
    public UserResponse registerOrGet(CreateUserRequest request) {
        String email = request.email().trim();

        return userRepository.findByEmailIgnoreCase(email)
                .map(existing -> {
                    log.debug("Reusing existing user {} for email {}", existing.getId(), email);
                    return mapper.toUserResponse(existing);
                })
                .orElseGet(() -> mapper.toUserResponse(createUser(request, email)));
    }

    /**
     * The lookup above closes the common case; the unique index on {@code email}
     * closes the remaining race between two simultaneous registrations. The loser's
     * {@link DataIntegrityViolationException} propagates and is rendered as
     * {@code 409 DUPLICATE_RESOURCE}, which the client resolves by retrying the
     * request - the retry then finds the committed row.
     */
    private User createUser(CreateUserRequest request, String email) {
        User user = User.builder()
                .name(request.name().trim())
                .email(email)
                .phone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim())
                .build();

        User saved = userRepository.save(user);
        log.info("Registered user {} ({})", saved.getId(), saved.getEmail());
        return saved;
    }
}
