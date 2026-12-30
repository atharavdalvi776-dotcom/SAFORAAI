package com.safora.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for the OSRM routing engine integration.
 */
@Validated
@ConfigurationProperties(prefix = "safora.routing.osrm")
public record RoutingProperties(
		@NotBlank String baseUrl,
		@Positive int connectTimeoutMs,
		@Positive int readTimeoutMs,
		@Positive double corridorBufferMeters,
		List<String> supportedModes) {
}
