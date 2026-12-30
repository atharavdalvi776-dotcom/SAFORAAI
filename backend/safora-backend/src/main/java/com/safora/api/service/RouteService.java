package com.safora.api.service;

import com.safora.api.config.RegionProperties;
import com.safora.api.config.RoutingProperties;
import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.dto.RouteCalculationResponse;
import com.safora.api.dto.RouteCandidateResponse;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import com.safora.api.routing.RoutingProvider;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates route calculation via {@link RoutingProvider} and enriches each candidate
 * with PostGIS corridor context (road segments, streetlights, emergency POIs).
 */
@Service
@Transactional(readOnly = true)
public class RouteService {

	private static final Logger log = LoggerFactory.getLogger(RouteService.class);

	private final RoutingProvider routingProvider;
	private final RoadSegmentRepository roadSegmentRepository;
	private final StreetlightRepository streetlightRepository;
	private final EmergencyPoiRepository emergencyPoiRepository;
	private final RegionProperties regionProperties;
	private final RoutingProperties routingProperties;

	public RouteService(
			RoutingProvider routingProvider,
			RoadSegmentRepository roadSegmentRepository,
			StreetlightRepository streetlightRepository,
			EmergencyPoiRepository emergencyPoiRepository,
			RegionProperties regionProperties,
			RoutingProperties routingProperties) {
		this.routingProvider = routingProvider;
		this.roadSegmentRepository = roadSegmentRepository;
		this.streetlightRepository = streetlightRepository;
		this.emergencyPoiRepository = emergencyPoiRepository;
		this.regionProperties = regionProperties;
		this.routingProperties = routingProperties;
	}

	public RouteCalculationResponse calculateRoutes(RouteCalculationRequest request) {
		String cityCode = resolveCityCode(request.cityCode());
		List<RawRouteCandidate> rawRoutes = routingProvider.calculateRoutes(request);
		double bufferMeters = routingProperties.corridorBufferMeters();

		List<RouteCandidateResponse> enriched = rawRoutes.stream()
				.map(raw -> enrichCandidate(raw, cityCode, bufferMeters))
				.toList();

		log.info("routes_calculated city_code={} mode={} candidates={}",
				cityCode, request.resolvedTravelMode(), enriched.size());

		return new RouteCalculationResponse(
				cityCode,
				request.resolvedTravelMode(),
				routingProvider.providerName(),
				enriched);
	}

	private RouteCandidateResponse enrichCandidate(
			RawRouteCandidate raw,
			String cityCode,
			double bufferMeters) {
		String routeWkt = toLineStringWkt(raw.geometry());
		int roadCount = roadSegmentRepository.findIntersectingRouteCorridor(cityCode, routeWkt, bufferMeters).size();
		int streetlightCount = streetlightRepository.findWithinRouteCorridor(cityCode, routeWkt, bufferMeters).size();
		int poiCount = emergencyPoiRepository.findWithinRouteCorridor(cityCode, routeWkt, bufferMeters).size();

		return new RouteCandidateResponse(
				raw.routeIndex(),
				raw.travelMode(),
				raw.distanceMeters(),
				raw.durationSeconds(),
				raw.geometry(),
				roadCount,
				streetlightCount,
				poiCount,
				raw.streetNames());
	}

	public static String toLineStringWkt(List<CoordinatePoint> points) {
		String coordPairs = points.stream()
				.map(p -> String.format(Locale.ROOT, "%.6f %.6f", p.longitude(), p.latitude()))
				.collect(Collectors.joining(", "));
		return "LINESTRING(" + coordPairs + ")";
	}

	private String resolveCityCode(String cityCode) {
		if (cityCode == null || cityCode.isBlank()) {
			return regionProperties.defaultCityCode();
		}
		return cityCode.trim().toLowerCase(Locale.ROOT);
	}
}
