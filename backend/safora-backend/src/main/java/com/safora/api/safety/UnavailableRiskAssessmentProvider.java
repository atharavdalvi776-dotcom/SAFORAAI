package com.safora.api.safety;

import com.safora.api.model.RoadSegment;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Default risk provider used when no external ML risk service is configured or available.
 * Explicitly reports crime-risk data as unavailable instead of assuming low crime.
 */
@Component
@ConditionalOnMissingBean(name = "mlRiskAssessmentProvider")
public class UnavailableRiskAssessmentProvider implements RiskAssessmentProvider {

	@Override
	public RiskAssessment assessRoute(
			String cityCode,
			RawRouteCandidate route,
			List<RoadSegment> intersectingRoads,
			int nearbyStreetlightsCount) {
		return RiskAssessment.unavailable("Crime-risk prediction service is not configured or unavailable.");
	}
}
