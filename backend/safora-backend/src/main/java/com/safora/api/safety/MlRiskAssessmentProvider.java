package com.safora.api.safety;

import com.safora.api.config.MlServiceProperties;
import com.safora.api.model.RoadSegment;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Integrates the Python FastAPI ML risk prediction service into {@link com.safora.api.service.SafetyScoringService}.
 * Gracefully reports crime-risk as unavailable when disabled, unreachable, or untrained.
 */
@Primary
@Component("mlRiskAssessmentProvider")
public class MlRiskAssessmentProvider implements RiskAssessmentProvider {

	private static final Logger log = LoggerFactory.getLogger(MlRiskAssessmentProvider.class);

	private final MlServiceProperties properties;
	private final RestClient restClient;
	private final ObjectMapper objectMapper;

	@Autowired
	public MlRiskAssessmentProvider(MlServiceProperties properties, ObjectMapper objectMapper) {
		this(createDefaultBuilder(properties), properties, objectMapper);
	}

	public MlRiskAssessmentProvider(
			RestClient.Builder builder,
			MlServiceProperties properties,
			ObjectMapper objectMapper) {
		this.properties = properties;
		this.restClient = builder.baseUrl(properties.baseUrl()).build();
		this.objectMapper = objectMapper;
	}

	private static RestClient.Builder createDefaultBuilder(MlServiceProperties props) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(props.connectTimeoutMs());
		factory.setReadTimeout(props.readTimeoutMs());
		return RestClient.builder().requestFactory(factory);
	}

	@Override
	public RiskAssessment assessRoute(
			String cityCode,
			RawRouteCandidate route,
			List<RoadSegment> intersectingRoads,
			int nearbyStreetlightsCount) {
		if (!properties.enabled()) {
			return RiskAssessment.unavailable("Crime-risk prediction service is disabled in current configuration.");
		}

		double primaryRatio = intersectingRoads.isEmpty()
				? 0.0
				: (double) intersectingRoads.stream()
						.filter(r -> "primary".equalsIgnoreCase(r.getHighwayType())
								|| "trunk".equalsIgnoreCase(r.getHighwayType()))
						.count() / intersectingRoads.size();

		Map<String, Object> payload = Map.of(
				"city_code", cityCode,
				"distance_meters", Math.max(route.distanceMeters(), 1.0),
				"duration_seconds", Math.max(route.durationSeconds(), 1.0),
				"streetlight_count", nearbyStreetlightsCount,
				"road_segment_count", intersectingRoads.size(),
				"primary_road_ratio", Math.round(primaryRatio * 1000.0) / 1000.0);

		try {
			String body = restClient.post()
					.uri("/predict-risk")
					.contentType(MediaType.APPLICATION_JSON)
					.body(payload)
					.retrieve()
					.body(String.class);

			JsonNode root = objectMapper.readTree(body);
			boolean available = root.path("prediction_available").asBoolean(false);
			String modelVersion = root.path("model_version").asString("unknown");
			String note = root.path("note").asString("No details returned");
			if (!available) {
				return RiskAssessment.unavailable(note);
			}
			int safetyScore = root.path("safety_contribution_score").asInt(50);
			return new RiskAssessment(true, safetyScore, modelVersion, note);
		} catch (RestClientException ex) {
			log.warn("ml_service_unreachable url={} message={}",
					properties.baseUrl(), ex.getMessage().toLowerCase(Locale.ROOT));
			return RiskAssessment.unavailable("Crime-risk prediction service is currently unreachable.");
		}
	}
}
