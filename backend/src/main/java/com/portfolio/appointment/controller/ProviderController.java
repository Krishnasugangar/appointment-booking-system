package com.portfolio.appointment.controller;

import com.portfolio.appointment.dto.ApiError;
import com.portfolio.appointment.dto.ProviderResponse;
import com.portfolio.appointment.service.ProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
@Tag(name = "Providers", description = "Bookable people or resources")
public class ProviderController {

    private final ProviderService providerService;

    @GetMapping
    @Operation(summary = "List all providers", description = "Returns every provider, sorted by name.")
    @ApiResponse(responseCode = "200", description = "Providers returned")
    public ResponseEntity<List<ProviderResponse>> getAllProviders() {
        return ResponseEntity.ok(providerService.getAllProviders());
    }

    @GetMapping("/{providerId}")
    @Operation(summary = "Fetch a single provider")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Provider found"),
            @ApiResponse(responseCode = "404", description = "No such provider",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    public ResponseEntity<ProviderResponse> getProvider(@PathVariable Long providerId) {
        return ResponseEntity.ok(providerService.getProviderById(providerId));
    }
}
