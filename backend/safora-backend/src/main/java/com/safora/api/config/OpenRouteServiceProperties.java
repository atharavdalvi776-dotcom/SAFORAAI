package com.safora.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for hosted OpenRouteService (HeiGIT) Directions API.
 * API key must be supplied exclusively via the OPENROUTESERVICE_API_KEY environment variable.
 */
@Validated
@ConfigurationProperties(prefix = "safora.routing.ors")
public record OpenRouteServiceProperties(
		@NotBlank String baseUrl,
		String apiKey,
		@Positive int connectTimeoutMs,
		@Positive int readTimeoutMs) {
}
