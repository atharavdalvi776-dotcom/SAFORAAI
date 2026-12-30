package com.safora.api.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT configuration properties. Production secret must be supplied via JWT_SECRET env var.
 */
@Validated
@ConfigurationProperties(prefix = "safora.security.jwt")
public record JwtProperties(
		@NotBlank @Size(min = 32, message = "JWT secret must be at least 32 characters") String secret,
		@Positive long accessTokenExpirationMs,
		@Positive long refreshTokenExpirationMs) {
}
