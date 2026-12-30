package com.safora.api.routing;

import com.safora.api.config.RoutingProperties;
import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.exception.RoutingServiceException;
import com.safora.api.model.TravelMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * OSRM HTTP routing client using Spring RestClient with explicit connect and read timeouts.
 */
@Component
public class OsrmRoutingClient implements RoutingProvider {

	private static final Logger log = LoggerFactory.getLogger(OsrmRoutingClient.class);

	private final RestClient restClient;
	private final RoutingProperties routingProperties;
	private final ObjectMapper objectMapper;

	@Autowired
	public OsrmRoutingClient(
			RoutingProperties routingProperties,
			ObjectMapper objectMapper) {
		this(
				createDefaultBuilder(routingProperties),
				routingProperties,
				objectMapper);
	}

	public OsrmRoutingClient(
			RestClient.Builder restClientBuilder,
			RoutingProperties routingProperties,
			ObjectMapper objectMapper) {
		this.restClient = restClientBuilder
				.baseUrl(routingProperties.baseUrl())
				.build();
		this.routingProperties = routingProperties;
		this.objectMapper = objectMapper;
	}

	private static RestClient.Builder createDefaultBuilder(RoutingProperties routingProperties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(routingProperties.connectTimeoutMs());
		requestFactory.setReadTimeout(routingProperties.readTimeoutMs());
		return RestClient.builder().requestFactory(requestFactory);
	}

	@Override
	public String providerName() {
		return "OSRM";
	}

	@Override
	public List<RawRouteCandidate> calculateRoutes(RouteCalculationRequest request) {
		TravelMode mode = request.resolvedTravelMode();
		validateSupportedMode(mode);

		String coordinates = String.format(
				Locale.ROOT,
				"%.6f,%.6f;%.6f,%.6f",
				request.originLongitude(),
				request.originLatitude(),
				request.destinationLongitude(),
				request.destinationLatitude());

		String responseBody;
		try {
			responseBody = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/route/v1/" + mode.getOsrmProfile() + "/" + coordinates)
							.queryParam("alternatives", request.includeAlternatives())
							.queryParam("geometries", "geojson")
							.queryParam("overview", "full")
							.queryParam("steps", "true")
							.build())
					.retrieve()
					.body(String.class);
		} catch (ResourceAccessException ex) {
			log.error("osrm_timeout_or_unreachable mode={} message={}", mode, ex.getMessage());
			throw new RoutingServiceException("Routing engine timed out or is unreachable", ex);
		} catch (RestClientException ex) {
			log.error("osrm_request_failed mode={} message={}", mode, ex.getMessage());
			throw new RoutingServiceException("Routing engine request failed", ex);
		}

		return parseOsrmResponse(responseBody, mode);
	}

	private void validateSupportedMode(TravelMode mode) {
		List<String> configured = routingProperties.supportedModes();
		if (configured != null && !configured.isEmpty() && !configured.contains(mode.name())) {
			throw new IllegalArgumentException("Travel mode is not enabled on this deployment: " + mode);
		}
	}

	private List<RawRouteCandidate> parseOsrmResponse(String responseBody, TravelMode mode) {
		if (responseBody == null || responseBody.isBlank()) {
			throw new RoutingServiceException("Routing engine returned an empty response");
		}
		JsonNode root = objectMapper.readTree(responseBody);
		String code = root.path("code").asString("");
		if (!"Ok".equalsIgnoreCase(code)) {
			String message = root.path("message").asString("Unknown routing error");
			throw new RoutingServiceException("Routing engine returned status '" + code + "': " + message);
		}

		JsonNode routesNode = root.path("routes");
		if (!routesNode.isArray() || routesNode.isEmpty()) {
			throw new RoutingServiceException("Routing engine returned no candidate routes");
		}

		List<RawRouteCandidate> candidates = new ArrayList<>();
		for (int i = 0; i < routesNode.size(); i++) {
			JsonNode routeNode = routesNode.get(i);
			double distance = routeNode.path("distance").asDouble(0.0);
			double duration = routeNode.path("duration").asDouble(0.0);
			List<CoordinatePoint> geometry = parseGeoJsonLine(routeNode.path("geometry").path("coordinates"));
			if (geometry.size() < 2) {
				continue;
			}
			List<String> streetNames = extractStreetNames(routeNode.path("legs"));
			candidates.add(new RawRouteCandidate(i, mode, distance, duration, geometry, streetNames));
		}

		if (candidates.isEmpty()) {
			throw new RoutingServiceException("Routing engine returned no valid route geometries");
		}
		return candidates;
	}

	private List<CoordinatePoint> parseGeoJsonLine(JsonNode coordsNode) {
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

	private List<String> extractStreetNames(JsonNode legsNode) {
		Set<String> names = new LinkedHashSet<>();
		if (!legsNode.isArray()) {
			return List.of();
		}
		for (JsonNode leg : legsNode) {
			JsonNode steps = leg.path("steps");
			if (!steps.isArray()) {
				continue;
			}
			for (JsonNode step : steps) {
				String name = step.path("name").asString("");
				if (name != null && !name.isBlank()) {
					names.add(name.trim());
				}
			}
		}
		return List.copyOf(names);
	}
}
