package com.safora.api.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "safora.external")
public record ExternalApiProperties(
		Nominatim nominatim,
		Overpass overpass,
		Twilio twilio) {

	public record Nominatim(@NotBlank String baseUrl, @NotBlank String userAgent) {
	}

	public record Overpass(@NotBlank String baseUrl, @NotBlank String userAgent) {
	}

	public record Twilio(
			boolean enabled,
			@NotBlank String baseUrl,
			String accountSid,
			String authToken,
			String fromNumber) {
	}
}
