package com.safora.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for the Python FastAPI ML risk microservice.
 */
@Validated
@ConfigurationProperties(prefix = "safora.ml")
public record MlServiceProperties(
		boolean enabled,
		@NotBlank String baseUrl,
		@Positive int connectTimeoutMs,
		@Positive int readTimeoutMs) {
}
