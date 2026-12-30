package com.safora.api.dto;

import com.safora.api.model.TravelMode;
import java.util.List;

/**
 * Response payload containing candidate routes between origin and destination.
 */
public record RouteCalculationResponse(
		String cityCode,
		TravelMode travelMode,
		String provider,
		List<RouteCandidateResponse> routes) {
}
