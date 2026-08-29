package com.portfolio.appointment.service;

import com.portfolio.appointment.dto.CreateUserRequest;
import com.portfolio.appointment.dto.UserResponse;

import java.util.List;

public interface UserService {

    List<UserResponse> getAllUsers();

    UserResponse getUserById(Long userId);

    UserResponse getUserByEmail(String email);

    /**
     * Registers a user, or returns the existing record when the email is already
     * known. Idempotent, so the booking form can call it without first checking.
     */
    UserResponse registerOrGet(CreateUserRequest request);
}
