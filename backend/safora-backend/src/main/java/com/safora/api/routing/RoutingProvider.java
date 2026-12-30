package com.safora.api.routing;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.model.TravelMode;
import java.util.List;

/**
 * Abstraction over external routing engines (e.g., OSRM) supporting route alternatives
 * and future dynamic rerouting from a live position.
 */
public interface RoutingProvider {

	String providerName();

	List<RawRouteCandidate> calculateRoutes(RouteCalculationRequest request);

	default List<RawRouteCandidate> rerouteFromPosition(
			double currentLatitude,
			double currentLongitude,
			RouteCalculationRequest originalRequest) {
		RouteCalculationRequest rerouteRequest = new RouteCalculationRequest(
				currentLatitude,
				currentLongitude,
				originalRequest.destinationLatitude(),
				originalRequest.destinationLongitude(),
				originalRequest.travelMode(),
				originalRequest.alternatives(),
				originalRequest.cityCode());
		return calculateRoutes(rerouteRequest);
	}

	record RawRouteCandidate(
			int routeIndex,
			TravelMode travelMode,
			double distanceMeters,
			double durationSeconds,
			List<CoordinatePoint> geometry,
			List<String> streetNames) {
	}
}
