package com.safora.api.routing;

import com.safora.api.config.OpenRouteServiceProperties;
import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.exception.RoutingServiceException;
import com.safora.api.model.TravelMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Hosted OpenRouteService (HeiGIT) Directions v2 client implementing {@link RoutingProvider}.
 * Requests GeoJSON routes and alternative routes without hosting local OSRM map data.
 */
@Primary
@Component
public class OpenRouteServiceClient implements RoutingProvider {

	private static final Logger log = LoggerFactory.getLogger(OpenRouteServiceClient.class);

	private final RestClient restClient;
	private final OpenRouteServiceProperties properties;
	private final ObjectMapper objectMapper;

	@Autowired
	public OpenRouteServiceClient(
			OpenRouteServiceProperties properties,
			ObjectMapper objectMapper) {
		this(createDefaultBuilder(properties), properties, objectMapper);
	}

	public OpenRouteServiceClient(
			RestClient.Builder builder,
			OpenRouteServiceProperties properties,
			ObjectMapper objectMapper) {
		this.restClient = builder.baseUrl(properties.baseUrl()).build();
		this.properties = properties;
		this.objectMapper = objectMapper;
	}

	private static RestClient.Builder createDefaultBuilder(OpenRouteServiceProperties props) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(props.connectTimeoutMs());
		factory.setReadTimeout(props.readTimeoutMs());
		return RestClient.builder().requestFactory(factory);
	}

	@Override
	public String providerName() {
		return "OpenRouteService";
	}

	@Override
	public List<RawRouteCandidate> calculateRoutes(RouteCalculationRequest request) {
		if (properties.apiKey() == null || properties.apiKey().isBlank()) {
			throw new RoutingServiceException(
					"OpenRouteService API key is not configured. Set OPENROUTESERVICE_API_KEY.");
		}

		TravelMode mode = request.resolvedTravelMode();
		String profile = mapProfile(mode);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("coordinates", List.of(
				List.of(request.originLongitude(), request.originLatitude()),
				List.of(request.destinationLongitude(), request.destinationLatitude())));
		if (request.includeAlternatives()) {
			payload.put("alternative_routes", Map.of(
					"target_count", 3,
					"weight_factor", 1.4,
					"share_factor", 0.6));
		}

		String responseBody;
		try {
			responseBody = restClient.post()
					.uri("/openrouteservice/v2/directions/{profile}/geojson", profile)
					.header(HttpHeaders.AUTHORIZATION, properties.apiKey().trim())
					.header(HttpHeaders.ACCEPT, "application/geo+json, application/json")
					.contentType(MediaType.APPLICATION_JSON)
					.body(payload)
					.retrieve()
					.body(String.class);
		} catch (HttpClientErrorException ex) {
			int code = ex.getStatusCode().value();
			if (code == 401 || code == 403) {
				log.error("ors_auth_failed status={}", code);
				throw new RoutingServiceException("OpenRouteService authentication failed. Verify API key.", ex);
			}
			if (code == 429) {
				log.warn("ors_rate_limited status=429");
				throw new RoutingServiceException("OpenRouteService rate limit exceeded. Please try again shortly.", ex);
			}
			if (code == 400 || code == 404) {
				log.warn("ors_bad_request status={}", code);
				throw new RoutingServiceException(
						"No valid route found for the provided coordinates.", ex);
			}
			log.error("ors_client_error status={}", code);
			throw new RoutingServiceException("Routing request rejected by OpenRouteService.", ex);
		} catch (HttpServerErrorException ex) {
			log.error("ors_server_error status={}", ex.getStatusCode().value());
			throw new RoutingServiceException("OpenRouteService is temporarily unavailable.", ex);
		} catch (ResourceAccessException ex) {
			log.error("ors_timeout_or_unreachable message={}", ex.getMessage());
			throw new RoutingServiceException("OpenRouteService timed out or is unreachable.", ex);
		} catch (RestClientException ex) {
			log.error("ors_request_failed message={}", ex.getMessage());
			throw new RoutingServiceException("OpenRouteService request failed.", ex);
		}

		return parseGeoJsonResponse(responseBody, mode);
	}

	private String mapProfile(TravelMode mode) {
		return switch (mode) {
			case WALKING -> "foot-walking";
			case DRIVING -> "driving-car";
		};
	}

	private List<RawRouteCandidate> parseGeoJsonResponse(String responseBody, TravelMode mode) {
		if (responseBody == null || responseBody.isBlank()) {
			throw new RoutingServiceException("OpenRouteService returned an empty response.");
		}
		JsonNode root = objectMapper.readTree(responseBody);
		JsonNode features = root.path("features");
		if (!features.isArray() || features.isEmpty()) {
			throw new RoutingServiceException("OpenRouteService returned no candidate routes.");
		}

		List<RawRouteCandidate> candidates = new ArrayList<>();
		for (int i = 0; i < features.size(); i++) {
			JsonNode feature = features.get(i);
			List<CoordinatePoint> geometry = parseLineString(feature.path("geometry").path("coordinates"));
			if (geometry.size() < 2) {
				continue;
			}
			JsonNode props = feature.path("properties");
			JsonNode summary = props.path("summary");
			double distance = summary.path("distance").asDouble(0.0);
			double duration = summary.path("duration").asDouble(0.0);
			List<String> streetNames = extractStreetNames(props.path("segments"));
			candidates.add(new RawRouteCandidate(i, mode, distance, duration, geometry, streetNames));
		}

		if (candidates.isEmpty()) {
			throw new RoutingServiceException("OpenRouteService returned no valid route geometries.");
		}
		return candidates;
	}

	private List<CoordinatePoint> parseLineString(JsonNode coordsNode) {
		List<CoordinatePoint> points = new ArrayList<>();
		if (!coordsNode.isArray()) {
			return points;
		}
		for (JsonNode pair : coordsNode) {
			if (pair.isArray() && pair.size() >= 2) {
				double lng = pair.get(0).asDouble();
				double lat = pair.get(1).asDouble();
				points.add(new CoordinatePoint(lat, lng));
			}
		}
		return points;
	}

	private List<String> extractStreetNames(JsonNode segmentsNode) {
		Set<String> names = new LinkedHashSet<>();
		if (!segmentsNode.isArray()) {
			return List.of();
		}
		for (JsonNode segment : segmentsNode) {
			JsonNode steps = segment.path("steps");
			if (!steps.isArray()) {
				continue;
			}
			for (JsonNode step : steps) {
				String name = step.path("name").asString("");
				if (name != null && !name.isBlank() && !"-".equals(name.trim())) {
					names.add(name.trim());
				}
			}
		}
		return List.copyOf(names);
	}
}
