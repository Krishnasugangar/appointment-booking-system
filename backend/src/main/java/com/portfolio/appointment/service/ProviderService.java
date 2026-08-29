package com.portfolio.appointment.service;

import com.portfolio.appointment.dto.ProviderResponse;

import java.util.List;

public interface ProviderService {

    List<ProviderResponse> getAllProviders();

    ProviderResponse getProviderById(Long providerId);
}
