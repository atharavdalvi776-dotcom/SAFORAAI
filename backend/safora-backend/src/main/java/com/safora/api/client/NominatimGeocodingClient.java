package com.safora.api.client;

import com.safora.api.config.ExternalApiProperties;
import com.safora.api.config.RegionProperties;
import com.safora.api.dto.GeocodingResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Free, keyless OpenStreetMap Nominatim geocoding client bounded to the configured region.
 * Enforces Nominatim's 1 request/second policy and caches responses in memory.
 */
@Component
public class NominatimGeocodingClient {

	private static final Logger log = LoggerFactory.getLogger(NominatimGeocodingClient.class);
	private static final long MIN_INTERVAL_MS = 1_100L;
	private static final long CACHE_TTL_SECONDS = 900L;
	private static final int MAX_CACHE_SIZE = 500;

	private final RestClient restClient;
	private final ExternalApiProperties properties;
	private final RegionProperties regionProperties;
	private final ObjectMapper objectMapper;
	private final Map<String, CachedEntry> cache = new ConcurrentHashMap<>();
	private final Object throttleLock = new Object();
	private long lastRequestAtMs = 0L;

	@Autowired
	public NominatimGeocodingClient(
			ExternalApiProperties properties,
			RegionProperties regionProperties,
			ObjectMapper objectMapper) {
		this(createDefaultBuilder(properties), properties, regionProperties, objectMapper);
	}

	public NominatimGeocodingClient(
			RestClient.Builder builder,
			ExternalApiProperties properties,
			RegionProperties regionProperties,
			ObjectMapper objectMapper) {
		this.restClient = builder.baseUrl(properties.nominatim().baseUrl()).build();
		this.properties = properties;
		this.regionProperties = regionProperties;
		this.objectMapper = objectMapper;
	}

	private static RestClient.Builder createDefaultBuilder(ExternalApiProperties props) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(3000);
		factory.setReadTimeout(5000);
		return RestClient.builder().requestFactory(factory);
	}

	public List<GeocodingResult> search(String query, int limit) {
		if (query == null || query.isBlank()) {
			return List.of();
		}
		int boundedLimit = Math.min(Math.max(limit, 1), 10);
		String cacheKey = query.trim().toLowerCase(Locale.ROOT) + "|" + boundedLimit;

		CachedEntry cached = cache.get(cacheKey);
		if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
			return cached.results();
		}

		var box = regionProperties.boundingBox();
		String viewbox = String.format(
				Locale.ROOT,
				"%.4f,%.4f,%.4f,%.4f",
				box.minLongitude(), box.maxLatitude(), box.maxLongitude(), box.minLatitude());

		try {
			throttle();
			String body = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/search")
							.queryParam("q", query.trim())
							.queryParam("format", "jsonv2")
							.queryParam("limit", boundedLimit)
							.queryParam("viewbox", viewbox)
							.queryParam("bounded", 1)
							.build())
					.header(HttpHeaders.USER_AGENT, properties.nominatim().userAgent())
					.retrieve()
					.body(String.class);

			JsonNode array = objectMapper.readTree(body);
			if (!array.isArray()) {
				return List.of();
			}
			List<GeocodingResult> results = new ArrayList<>();
			for (JsonNode item : array) {
				double lat = Double.parseDouble(item.path("lat").asString("NaN"));
				double lon = Double.parseDouble(item.path("lon").asString("NaN"));
				if (Double.isNaN(lat) || Double.isNaN(lon)) {
					continue;
				}
				results.add(new GeocodingResult(
						item.path("display_name").asString(""),
						lat,
						lon,
						item.path("type").asString("place")));
			}
			List<GeocodingResult> immutable = List.copyOf(results);
			if (cache.size() >= MAX_CACHE_SIZE) {
				cache.clear();
			}
			cache.put(cacheKey, new CachedEntry(immutable, Instant.now().plusSeconds(CACHE_TTL_SECONDS)));
			return immutable;
		} catch (RestClientException | NumberFormatException ex) {
			log.warn("nominatim_search_failed query={} message={}", query, ex.getMessage());
			return List.of();
		}
	}

	private void throttle() {
		synchronized (throttleLock) {
			long now = System.currentTimeMillis();
			long waitMs = (lastRequestAtMs + MIN_INTERVAL_MS) - now;
			if (waitMs > 0 && lastRequestAtMs > 0) {
				try {
					Thread.sleep(waitMs);
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
				}
			}
			lastRequestAtMs = System.currentTimeMillis();
		}
	}

	private record CachedEntry(List<GeocodingResult> results, Instant expiresAt) {
	}
}
