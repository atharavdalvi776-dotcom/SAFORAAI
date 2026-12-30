package com.safora.api.dto;

import com.safora.api.model.TravelMode;
import java.util.List;

/**
 * Response payload comparing fastest, safest, and balanced route options.
 */
public record RouteComparisonResponse(
		String cityCode,
		TravelMode travelMode,
		String provider,
		String disclaimer,
		ScoredRouteResponse fastestRoute,
		ScoredRouteResponse safestRoute,
		ScoredRouteResponse balancedRoute,
		List<ScoredRouteResponse> allRoutes) {
}
