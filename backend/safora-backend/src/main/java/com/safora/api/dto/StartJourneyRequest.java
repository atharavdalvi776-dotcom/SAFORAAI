package com.safora.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record StartJourneyRequest(
		@NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double originLatitude,
		@NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double originLongitude,
		@NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double destinationLatitude,
		@NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double destinationLongitude,
		@AssertTrue(message = "Explicit location-sharing consent is required") boolean consentGiven) {
}
