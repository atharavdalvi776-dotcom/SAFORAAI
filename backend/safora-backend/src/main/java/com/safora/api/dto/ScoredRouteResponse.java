package com.safora.api.dto;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.model.RouteCategory;
import com.safora.api.model.SafetyClassification;
import com.safora.api.model.SafetyConfidence;
import com.safora.api.model.TravelMode;
import java.util.List;

/**
 * Route candidate enriched with an explainable safety assessment.
 */
public record ScoredRouteResponse(
		int routeIndex,
		List<RouteCategory> categories,
		TravelMode travelMode,
		double distanceMeters,
		double durationSeconds,
		List<CoordinatePoint> geometry,
		List<String> streetNames,
		int safetyScore,
		SafetyConfidence confidence,
		SafetyClassification classification,
		SafetyFactors factors,
		List<String> explanation,
		List<String> missingDataNotices) {

	public record SafetyFactors(
			Integer streetlightCoverage,
			Integer roadCharacteristics,
			Integer crimeRisk,
			Integer emergencyAccess) {
	}
}
