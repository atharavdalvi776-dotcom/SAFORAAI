package com.safora.api.dto;

import com.safora.api.model.TravelMode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for recalculating safety-scored routes from a user's live position.
 */
public record RerouteRequest(
		@NotNull(message = "Current latitude is required")
		@DecimalMin(value = "-90.0", message = "Current latitude must be >= -90.0")
		@DecimalMax(value = "90.0", message = "Current latitude must be <= 90.0")
		Double currentLatitude,

		@NotNull(message = "Current longitude is required")
		@DecimalMin(value = "-180.0", message = "Current longitude must be >= -180.0")
		@DecimalMax(value = "180.0", message = "Current longitude must be <= 180.0")
		Double currentLongitude,

		@NotNull(message = "Destination latitude is required")
		@DecimalMin(value = "-90.0", message = "Destination latitude must be >= -90.0")
		@DecimalMax(value = "90.0", message = "Destination latitude must be <= 90.0")
		Double destinationLatitude,

		@NotNull(message = "Destination longitude is required")
		@DecimalMin(value = "-180.0", message = "Destination longitude must be >= -180.0")
		@DecimalMax(value = "180.0", message = "Destination longitude must be <= 180.0")
		Double destinationLongitude,

		TravelMode travelMode,
		Boolean alternatives,
		String cityCode) {

	public RouteCalculationRequest toRouteCalculationRequest() {
		return new RouteCalculationRequest(
				currentLatitude,
				currentLongitude,
				destinationLatitude,
				destinationLongitude,
				travelMode,
				alternatives,
				cityCode);
	}
}
