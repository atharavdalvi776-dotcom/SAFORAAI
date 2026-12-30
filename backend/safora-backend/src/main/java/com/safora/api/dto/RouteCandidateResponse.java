package com.safora.api.dto;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.model.TravelMode;
import java.util.List;

/**
 * A single candidate route returned by the routing engine with spatial corridor context.
 */
public record RouteCandidateResponse(
		int routeIndex,
		TravelMode travelMode,
		double distanceMeters,
		double durationSeconds,
		List<CoordinatePoint> geometry,
		int intersectingRoadSegmentsCount,
		int nearbyStreetlightsCount,
		int nearbyEmergencyPoisCount,
		List<String> streetNames) {
}
