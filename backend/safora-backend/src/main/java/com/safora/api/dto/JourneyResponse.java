package com.safora.api.dto;

import com.safora.api.model.JourneyStatus;
import java.time.Instant;

public record JourneyResponse(
		Long id,
		String shareCode,
		JourneyStatus status,
		double originLatitude,
		double originLongitude,
		double destinationLatitude,
		double destinationLongitude,
		Double currentLatitude,
		Double currentLongitude,
		Instant lastLocationAt,
		boolean consentGiven,
		Instant startedAt,
		Instant endedAt) {
}
