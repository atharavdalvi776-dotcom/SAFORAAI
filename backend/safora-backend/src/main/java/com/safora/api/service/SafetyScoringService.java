package com.safora.api.service;

import com.safora.api.config.RegionProperties;
import com.safora.api.config.RoutingProperties;
import com.safora.api.dto.RerouteRequest;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.dto.RouteComparisonResponse;
import com.safora.api.dto.ScoredRouteResponse;
import com.safora.api.dto.ScoredRouteResponse.SafetyFactors;
import com.safora.api.model.EmergencyPoi;
import com.safora.api.model.LitStatus;
import com.safora.api.model.OperationalStatus;
import com.safora.api.model.RoadSegment;
import com.safora.api.model.RouteCategory;
import com.safora.api.model.SafetyClassification;
import com.safora.api.model.SafetyConfidence;
import com.safora.api.model.Streetlight;
import com.safora.api.model.VerificationStatus;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import com.safora.api.repository.WardStreetlightStatRepository;
import com.safora.api.repository.WardStreetlightStatRepository.WardRouteIntersection;
import com.safora.api.routing.RoutingProvider;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import com.safora.api.safety.RiskAssessmentProvider;
import com.safora.api.safety.RiskAssessmentProvider.RiskAssessment;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes transparent, explainable route safety scores and selects
 * Fastest, Safest, and Balanced route options.
 */
@Service
@Transactional(readOnly = true)
public class SafetyScoringService {

	private static final Logger log = LoggerFactory.getLogger(SafetyScoringService.class);
	private static final String DISCLAIMER =
			"Safety scores are estimates based on available datasets and do not guarantee route safety.";
	private static final Duration STALE_THRESHOLD = Duration.ofDays(180);

	private final RoutingProvider routingProvider;
	private final StreetlightRepository streetlightRepository;
	private final RoadSegmentRepository roadSegmentRepository;
	private final EmergencyPoiRepository emergencyPoiRepository;
	private final RiskAssessmentProvider riskAssessmentProvider;
	private final RiskAssessmentProvider fallbackCrimeRiskProvider;
	private final WardStreetlightStatRepository wardStreetlightStatRepository;
	private final RegionProperties regionProperties;
	private final RoutingProperties routingProperties;

	public SafetyScoringService(
			RoutingProvider routingProvider,
			StreetlightRepository streetlightRepository,
			RoadSegmentRepository roadSegmentRepository,
			EmergencyPoiRepository emergencyPoiRepository,
			RiskAssessmentProvider riskAssessmentProvider,
			RegionProperties regionProperties,
			RoutingProperties routingProperties) {
		this(routingProvider, streetlightRepository, roadSegmentRepository, emergencyPoiRepository,
				riskAssessmentProvider, null, null, regionProperties, routingProperties);
	}

	@Autowired
	public SafetyScoringService(
			RoutingProvider routingProvider,
			StreetlightRepository streetlightRepository,
			RoadSegmentRepository roadSegmentRepository,
			EmergencyPoiRepository emergencyPoiRepository,
			RiskAssessmentProvider riskAssessmentProvider,
			@Autowired(required = false) @Qualifier("postGisCrimeRiskProvider")
			RiskAssessmentProvider fallbackCrimeRiskProvider,
			@Autowired(required = false)
			WardStreetlightStatRepository wardStreetlightStatRepository,
			RegionProperties regionProperties,
			RoutingProperties routingProperties) {
		this.routingProvider = routingProvider;
		this.streetlightRepository = streetlightRepository;
		this.roadSegmentRepository = roadSegmentRepository;
		this.emergencyPoiRepository = emergencyPoiRepository;
		this.riskAssessmentProvider = riskAssessmentProvider;
		this.fallbackCrimeRiskProvider = fallbackCrimeRiskProvider;
		this.wardStreetlightStatRepository = wardStreetlightStatRepository;
		this.regionProperties = regionProperties;
		this.routingProperties = routingProperties;
	}

	public RouteComparisonResponse compareRoutes(RouteCalculationRequest request) {
		String cityCode = resolveCityCode(request.cityCode());
		List<RawRouteCandidate> rawRoutes = routingProvider.calculateRoutes(request);
		return scoreAndBuildComparison(rawRoutes, cityCode, request.resolvedTravelMode());
	}

	public RouteComparisonResponse rerouteAndCompare(RerouteRequest request) {
		String cityCode = resolveCityCode(request.cityCode());
		RouteCalculationRequest baseRequest = request.toRouteCalculationRequest();
		List<RawRouteCandidate> rawRoutes = routingProvider.rerouteFromPosition(
				request.currentLatitude(),
				request.currentLongitude(),
				baseRequest);
		return scoreAndBuildComparison(rawRoutes, cityCode, baseRequest.resolvedTravelMode());
	}

	private RouteComparisonResponse scoreAndBuildComparison(
			List<RawRouteCandidate> rawRoutes,
			String cityCode,
			com.safora.api.model.TravelMode travelMode) {
		double bufferMeters = routingProperties.corridorBufferMeters();

		List<ScoredRouteResponse> scored = rawRoutes.stream()
				.map(raw -> scoreRoute(raw, cityCode, bufferMeters))
				.toList();

		ScoredRouteResponse fastest = scored.stream()
				.min(Comparator.comparingDouble(route -> route.durationSeconds()))
				.orElseThrow();

		ScoredRouteResponse safest = scored.stream()
				.max(Comparator.comparingInt((ScoredRouteResponse route) -> route.safetyScore())
						.thenComparing(Comparator.comparingDouble(
								(ScoredRouteResponse route) -> route.durationSeconds()).reversed()))
				.orElseThrow();

		double minDuration = fastest.durationSeconds();
		ScoredRouteResponse balanced = scored.stream()
				.max(Comparator.comparingDouble(r -> balancedUtility(r, minDuration)))
				.orElseThrow();

		List<ScoredRouteResponse> categorized = scored.stream()
				.map(r -> withCategories(r, fastest.routeIndex(), safest.routeIndex(), balanced.routeIndex()))
				.toList();

		log.info("routes_compared city_code={} candidates={} fastest_idx={} safest_idx={} balanced_idx={}",
				cityCode, categorized.size(), fastest.routeIndex(), safest.routeIndex(), balanced.routeIndex());

		return new RouteComparisonResponse(
				cityCode,
				travelMode,
				routingProvider.providerName(),
				DISCLAIMER,
				findByIndex(categorized, fastest.routeIndex()),
				findByIndex(categorized, safest.routeIndex()),
				findByIndex(categorized, balanced.routeIndex()),
				categorized);
	}

	private ScoredRouteResponse scoreRoute(RawRouteCandidate raw, String cityCode, double bufferMeters) {
		String routeWkt = RouteService.toLineStringWkt(raw.geometry());
		List<Streetlight> streetlights = streetlightRepository.findWithinRouteCorridor(cityCode, routeWkt, bufferMeters);
		List<RoadSegment> roads = roadSegmentRepository.findIntersectingRouteCorridor(cityCode, routeWkt, bufferMeters);
		List<EmergencyPoi> pois = emergencyPoiRepository.findWithinRouteCorridor(cityCode, routeWkt, bufferMeters);

		double distanceKm = Math.max(raw.distanceMeters() / 1000.0, 0.1);
		List<String> explanation = new ArrayList<>();
		List<String> missingNotices = new ArrayList<>();

		// 1. Streetlight Coverage (0-100, distance-weighted ward stats + point streetlights)
		Integer streetlightScore = computeStreetlightScore(
				cityCode, routeWkt, streetlights, distanceKm, explanation, missingNotices);

		// 2. Road Characteristics (0-100, null if zero data)
		Integer roadScore = computeRoadScore(roads, explanation, missingNotices);

		// 3. Emergency Access (0-100, null if zero data)
		Integer emergencyScore = computeEmergencyScore(pois, distanceKm, explanation, missingNotices);

		// 4. Crime / ML Risk (null when unavailable; never assumed safe)
		RiskAssessment risk = riskAssessmentProvider.assessRoute(cityCode, raw, roads, streetlights.size());
		if (!risk.available() && fallbackCrimeRiskProvider != null) {
			RiskAssessment postGisRisk = fallbackCrimeRiskProvider.assessRoute(cityCode, raw, roads, streetlights.size());
			if (postGisRisk.available()) {
				risk = postGisRisk;
			}
		}
		Integer crimeRiskScore = risk.available() ? risk.safetyContributionScore() : null;
		if (risk.available()) {
			explanation.add("Risk assessment (" + risk.modelVersion() + "): " + risk.note());
		} else {
			missingNotices.add(risk.note());
		}

		// 5. Weighted overall score across available factors with uncertainty dampening
		int availableFactorCount = countNonNull(streetlightScore, roadScore, emergencyScore, crimeRiskScore);
		SafetyConfidence confidence = determineConfidence(availableFactorCount, streetlights, roads, pois, missingNotices);

		int overallScore = computeWeightedScore(streetlightScore, roadScore, emergencyScore, crimeRiskScore, confidence);
		SafetyClassification classification = classifyScore(overallScore, confidence);

		return new ScoredRouteResponse(
				raw.routeIndex(),
				List.of(),
				raw.travelMode(),
				raw.distanceMeters(),
				raw.durationSeconds(),
				raw.geometry(),
				raw.streetNames(),
				overallScore,
				confidence,
				classification,
				new SafetyFactors(streetlightScore, roadScore, crimeRiskScore, emergencyScore),
				explanation,
				missingNotices);
	}

	private Integer computeStreetlightScore(
			String cityCode,
			String lineWkt,
			List<Streetlight> streetlights,
			double distanceKm,
			List<String> explanation,
			List<String> missingNotices) {
		Integer pointScore = computePointStreetlightScore(streetlights, distanceKm, explanation, missingNotices);
		Integer wardScore = computeWardStreetlightScore(cityCode, lineWkt, explanation, missingNotices);

		if (pointScore != null && wardScore != null) {
			return clamp((int) Math.round(pointScore * 0.60 + wardScore * 0.40), 10, 100);
		}
		if (pointScore != null) {
			return pointScore;
		}
		if (wardScore != null) {
			return wardScore;
		}
		missingNotices.add("No streetlight point or ward-level evidence found along this route.");
		return null;
	}

	private Integer computeWardStreetlightScore(
			String cityCode,
			String lineWkt,
			List<String> explanation,
			List<String> missingNotices) {
		if (wardStreetlightStatRepository == null || lineWkt == null || lineWkt.isBlank()) {
			return null;
		}
		List<WardRouteIntersection> intersections =
				wardStreetlightStatRepository.findWardIntersectionsForRoute(cityCode, lineWkt);
		if (intersections.isEmpty()) {
			return null;
		}

		double matchedMeters = 0.0;
		double weightedLightsPerKmSum = 0.0;
		List<String> matchedLabels = new ArrayList<>();
		List<String> unmappedWards = new ArrayList<>();

		for (WardRouteIntersection w : intersections) {
			double segMeters = w.getIntersectedMeters() != null ? w.getIntersectedMeters() : 0.0;
			if (segMeters <= 0.0) {
				continue;
			}
			if ("MATCHED".equals(w.getMappingStatus()) && w.getLightsPerKm() != null) {
				matchedMeters += segMeters;
				weightedLightsPerKmSum += w.getLightsPerKm() * segMeters;
				matchedLabels.add(String.format(
						Locale.ROOT, "%s (%.0f/km, %.2f km)",
						w.getWardName(), w.getLightsPerKm(), segMeters / 1000.0));
			} else {
				unmappedWards.add(w.getWardName());
			}
		}

		if (!unmappedWards.isEmpty()) {
			missingNotices.add("Unmapped/ambiguous ward streetlight coverage for: " + String.join(", ", unmappedWards) + ".");
		}
		if (matchedMeters <= 0.0) {
			return null;
		}

		double weightedLightsPerKm = weightedLightsPerKmSum / matchedMeters;
		// Reference benchmark: 75 poles/km => 100
		int score = clamp((int) Math.round((weightedLightsPerKm / 75.0) * 100.0), 10, 100);
		explanation.add(String.format(
				Locale.ROOT,
				"Ward streetlight evidence: distance-weighted %.1f poles/km across %s.",
				weightedLightsPerKm, String.join("; ", matchedLabels)));
		return score;
	}

	private Integer computePointStreetlightScore(
			List<Streetlight> streetlights,
			double distanceKm,
			List<String> explanation,
			List<String> missingNotices) {
		if (streetlights.isEmpty()) {
			return null;
		}
		long operational = streetlights.stream()
				.filter(s -> s.getOperationalStatus() == OperationalStatus.OPERATIONAL)
				.count();
		long verified = streetlights.stream()
				.filter(s -> s.getVerificationStatus() == VerificationStatus.VERIFIED)
				.count();
		long nonOperational = streetlights.stream()
				.filter(s -> s.getOperationalStatus() == OperationalStatus.NON_OPERATIONAL)
				.count();

		double effectiveCount = operational + (streetlights.size() - operational - nonOperational) * 0.5;
		double densityPerKm = effectiveCount / distanceKm;
		// Target reference: ~25 effective streetlights per km => 100
		int baseScore = clamp((int) Math.round((densityPerKm / 25.0) * 100.0), 10, 100);
		if (verified == 0) {
			baseScore = Math.max(10, baseScore - 10);
			missingNotices.add("Streetlight records along this route are unverified.");
		}
		explanation.add(String.format(
				Locale.ROOT,
				"%d streetlight(s) mapped along route (%d operational, %d verified).",
				streetlights.size(), operational, verified));
		return baseScore;
	}

	private Integer computeRoadScore(
			List<RoadSegment> roads,
			List<String> explanation,
			List<String> missingNotices) {
		if (roads.isEmpty()) {
			missingNotices.add("No road-segment metadata available for this route corridor.");
			return null;
		}
		double total = 0.0;
		int unknownLitCount = 0;
		for (RoadSegment road : roads) {
			double segmentScore = switch (road.getHighwayType().toLowerCase(Locale.ROOT)) {
				case "primary", "trunk" -> 80.0;
				case "secondary" -> 75.0;
				case "tertiary", "residential" -> 70.0;
				case "pedestrian", "footway", "living_street" -> 65.0;
				default -> 55.0;
			};
			if (road.getLitStatus() == LitStatus.YES) {
				segmentScore += 15.0;
			} else if (road.getLitStatus() == LitStatus.NO) {
				segmentScore -= 20.0;
			} else {
				unknownLitCount++;
			}
			total += clamp((int) Math.round(segmentScore), 10, 100);
		}
		int avg = (int) Math.round(total / roads.size());
		explanation.add(String.format(
				Locale.ROOT,
				"Evaluated %d intersecting road segment(s) by road class and reported lighting.",
				roads.size()));
		if (unknownLitCount > 0) {
			missingNotices.add(unknownLitCount + " road segment(s) have unknown lighting status.");
		}
		return avg;
	}

	private Integer computeEmergencyScore(
			List<EmergencyPoi> pois,
			double distanceKm,
			List<String> explanation,
			List<String> missingNotices) {
		if (pois.isEmpty()) {
			missingNotices.add("No mapped emergency services found within corridor; coverage may be incomplete.");
			return null;
		}
		double perKm = pois.size() / distanceKm;
		int score = clamp((int) Math.round(45.0 + Math.min(perKm, 3.0) * 18.0), 20, 100);
		explanation.add(pois.size() + " emergency service(s) mapped near this route.");
		return score;
	}

	private SafetyConfidence determineConfidence(
			int availableFactors,
			List<Streetlight> streetlights,
			List<RoadSegment> roads,
			List<EmergencyPoi> pois,
			List<String> missingNotices) {
		Instant cutoff = Instant.now().minus(STALE_THRESHOLD);
		boolean hasStaleData = streetlights.stream().anyMatch(s -> isStale(s.getSourceUpdatedAt(), cutoff))
				|| roads.stream().anyMatch(r -> isStale(r.getSourceUpdatedAt(), cutoff))
				|| pois.stream().anyMatch(p -> isStale(p.getSourceUpdatedAt(), cutoff));
		if (hasStaleData) {
			missingNotices.add("Some geospatial records are older than 180 days.");
		}

		if (availableFactors <= 1) {
			return SafetyConfidence.INSUFFICIENT_DATA;
		}
		if (availableFactors == 2 || hasStaleData) {
			return SafetyConfidence.LOW;
		}
		if (availableFactors == 3) {
			return SafetyConfidence.MEDIUM;
		}
		return SafetyConfidence.HIGH;
	}

	private int computeWeightedScore(
			Integer streetlightScore,
			Integer roadScore,
			Integer emergencyScore,
			Integer crimeRiskScore,
			SafetyConfidence confidence) {
		double weightedSum = 0.0;
		double weightSum = 0.0;

		if (streetlightScore != null) {
			weightedSum += streetlightScore * 0.35;
			weightSum += 0.35;
		}
		if (roadScore != null) {
			weightedSum += roadScore * 0.25;
			weightSum += 0.25;
		}
		if (emergencyScore != null) {
			weightedSum += emergencyScore * 0.20;
			weightSum += 0.20;
		}
		if (crimeRiskScore != null) {
			weightedSum += crimeRiskScore * 0.20;
			weightSum += 0.20;
		}

		if (weightSum == 0.0) {
			return 35; // Low-confidence baseline when zero datasets are available
		}
		double rawAvg = weightedSum / weightSum;
		// Pull toward neutral 50 when confidence is low/insufficient so missing data never inflates safety
		double certaintyFactor = switch (confidence) {
			case HIGH -> 1.0;
			case MEDIUM -> 0.90;
			case LOW -> 0.75;
			case INSUFFICIENT_DATA -> 0.50;
		};
		return clamp((int) Math.round(50.0 + (rawAvg - 50.0) * certaintyFactor), 0, 100);
	}

	private SafetyClassification classifyScore(int score, SafetyConfidence confidence) {
		if (confidence == SafetyConfidence.INSUFFICIENT_DATA) {
			return SafetyClassification.INSUFFICIENT_DATA;
		}
		if (score > 60) {
			return SafetyClassification.GOOD;
		}
		if (score >= 50) {
			return SafetyClassification.MODERATE;
		}
		return SafetyClassification.LOW;
	}

	private double balancedUtility(ScoredRouteResponse route, double minDurationSeconds) {
		double timeEfficiency = minDurationSeconds <= 0.0
				? 100.0
				: Math.min(100.0, (minDurationSeconds / Math.max(route.durationSeconds(), 1.0)) * 100.0);
		return 0.60 * route.safetyScore() + 0.40 * timeEfficiency;
	}

	private ScoredRouteResponse withCategories(
			ScoredRouteResponse route,
			int fastestIdx,
			int safestIdx,
			int balancedIdx) {
		List<RouteCategory> categories = new ArrayList<>();
		if (route.routeIndex() == fastestIdx) {
			categories.add(RouteCategory.FASTEST);
		}
		if (route.routeIndex() == safestIdx) {
			categories.add(RouteCategory.SAFEST);
		}
		if (route.routeIndex() == balancedIdx) {
			categories.add(RouteCategory.BALANCED);
		}
		return new ScoredRouteResponse(
				route.routeIndex(),
				List.copyOf(categories),
				route.travelMode(),
				route.distanceMeters(),
				route.durationSeconds(),
				route.geometry(),
				route.streetNames(),
				route.safetyScore(),
				route.confidence(),
				route.classification(),
				route.factors(),
				route.explanation(),
				route.missingDataNotices());
	}

	private ScoredRouteResponse findByIndex(List<ScoredRouteResponse> list, int index) {
		return list.stream()
				.filter(r -> r.routeIndex() == index)
				.findFirst()
				.orElseThrow();
	}

	private boolean isStale(Instant ts, Instant cutoff) {
		return ts != null && ts.isBefore(cutoff);
	}

	private int countNonNull(Object... values) {
		int count = 0;
		for (Object v : values) {
			if (v != null) {
				count++;
			}
		}
		return count;
	}

	private int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private String resolveCityCode(String cityCode) {
		if (cityCode == null || cityCode.isBlank()) {
			return regionProperties.defaultCityCode();
		}
		return cityCode.trim().toLowerCase(Locale.ROOT);
	}
}
