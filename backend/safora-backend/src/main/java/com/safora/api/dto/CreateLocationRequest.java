package com.safora.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating a geographic location.
 */
public record CreateLocationRequest(
		@NotBlank(message = "Location name is required")
		@Size(max = 150, message = "Location name must not exceed 150 characters")
		String name,

		@NotNull(message = "Latitude is required")
		@DecimalMin(value = "-90.0", message = "Latitude must be >= -90.0")
		@DecimalMax(value = "90.0", message = "Latitude must be <= 90.0")
		Double latitude,

		@NotNull(message = "Longitude is required")
		@DecimalMin(value = "-180.0", message = "Longitude must be >= -180.0")
		@DecimalMax(value = "180.0", message = "Longitude must be <= 180.0")
		Double longitude,

		@Size(max = 50, message = "City code must not exceed 50 characters")
		String cityCode) {
}
