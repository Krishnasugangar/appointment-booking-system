package com.portfolio.appointment.service.impl;

import com.portfolio.appointment.dto.ProviderResponse;
import com.portfolio.appointment.exception.ResourceNotFoundException;
import com.portfolio.appointment.mapper.AppointmentMapper;
import com.portfolio.appointment.repository.ProviderRepository;
import com.portfolio.appointment.service.ProviderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProviderServiceImpl implements ProviderService {

    private final ProviderRepository providerRepository;
    private final AppointmentMapper mapper;

    @Override
    public List<ProviderResponse> getAllProviders() {
        return mapper.toProviderResponses(providerRepository.findAllByOrderByNameAsc());
    }

    @Override
    public ProviderResponse getProviderById(Long providerId) {
        return providerRepository.findById(providerId)
                .map(mapper::toProviderResponse)
                .orElseThrow(() -> ResourceNotFoundException.of("Provider", providerId));
    }
}
