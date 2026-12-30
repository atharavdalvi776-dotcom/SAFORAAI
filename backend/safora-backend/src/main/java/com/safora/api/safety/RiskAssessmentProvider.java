package com.safora.api.safety;

import com.safora.api.model.RoadSegment;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;

/**
 * Hook for crime-risk / ML inference providers (integrated in Phase 6).
 * Missing predictions must return an unavailable result rather than assuming low risk.
 */
public interface RiskAssessmentProvider {

	RiskAssessment assessRoute(
			String cityCode,
			RawRouteCandidate route,
			List<RoadSegment> intersectingRoads,
			int nearbyStreetlightsCount);

	record RiskAssessment(
			boolean available,
			Integer safetyContributionScore,
			String modelVersion,
			String note) {

		public static RiskAssessment unavailable(String note) {
			return new RiskAssessment(false, null, null, note);
		}
	}
}
