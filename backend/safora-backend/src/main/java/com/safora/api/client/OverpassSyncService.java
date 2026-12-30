package com.safora.api.client;

import com.safora.api.config.ExternalApiProperties;
import com.safora.api.config.RegionProperties;
import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.importer.ImportSummary;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Fetches real OpenStreetMap emergency POIs (nodes, ways, and relations via out center)
 * using the Overpass API for the configured region bounding box and imports them with ODbL provenance.
 */
@Service
public class OverpassSyncService {

	private static final Logger log = LoggerFactory.getLogger(OverpassSyncService.class);

	private final RestClient restClient;
	private final ExternalApiProperties properties;
	private final RegionProperties regionProperties;
	private final GeospatialImportService importService;
	private final ObjectMapper objectMapper;

	@Autowired
	public OverpassSyncService(
			ExternalApiProperties properties,
			RegionProperties regionProperties,
			GeospatialImportService importService,
			ObjectMapper objectMapper) {
		this(createDefaultBuilder(), properties, regionProperties, importService, objectMapper);
	}

	public OverpassSyncService(
			RestClient.Builder builder,
			ExternalApiProperties properties,
			RegionProperties regionProperties,
			GeospatialImportService importService,
			ObjectMapper objectMapper) {
		this.restClient = builder.baseUrl(properties.overpass().baseUrl()).build();
		this.properties = properties;
		this.regionProperties = regionProperties;
		this.importService = importService;
		this.objectMapper = objectMapper;
	}

	private static RestClient.Builder createDefaultBuilder() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(5000);
		factory.setReadTimeout(25000);
		return RestClient.builder().requestFactory(factory);
	}

	public ImportSummary syncEmergencyPoisForRegion() throws IOException {
		log.info("overpass_sync_starting city_code={}", regionProperties.defaultCityCode());
		var box = regionProperties.boundingBox();
		String query = String.format(
				Locale.ROOT,
				"[out:json][timeout:25];(nwr[\"amenity\"~\"police|hospital|clinic|fire_station\"](%.4f,%.4f,%.4f,%.4f););out center;",
				box.minLatitude(), box.minLongitude(), box.maxLatitude(), box.maxLongitude());

		String body = executeWithRetry(query);
		ConversionResult converted = convertOverpassElementsToGeoJson(body);
		log.info("overpass_elements_parsed elements={} valid_features={} skipped_during_conversion={}",
				converted.fetchedCount(), converted.validFeaturesCount(), converted.skippedDuringConversion());

		DataSourceSpec spec = new DataSourceSpec(
				"overpass_osm_emergency",
				"OpenStreetMap Overpass Emergency POIs",
				"ODbL 1.0",
				properties.overpass().baseUrl() + "/api/interpreter",
				regionProperties.defaultCityName());

		ImportSummary summary = importService.importEmergencyPoisFromGeoJson(
				new ByteArrayInputStream(converted.geoJson().getBytes(StandardCharsets.UTF_8)),
				spec,
				regionProperties.defaultCityCode());

		int totalSkipped = converted.skippedDuringConversion() + summary.skipped();
		log.info("overpass_sync_completed fetched={} inserted={} updated_duplicates={} skipped={}",
				converted.fetchedCount(), summary.inserted(), summary.updated(), totalSkipped);
		return new ImportSummary(summary.dataSourceCode(), summary.inserted(), summary.updated(), totalSkipped);
	}

	public ImportSummary syncStreetlightsForRegion() {
		log.info("overpass_streetlights_sync_starting city_code={}", regionProperties.defaultCityCode());
		var box = regionProperties.boundingBox();
		String query = String.format(
				Locale.ROOT,
				"[out:json][timeout:45];(node[\"highway\"=\"street_lamp\"](%.4f,%.4f,%.4f,%.4f););out body;",
				box.minLatitude(), box.minLongitude(), box.maxLatitude(), box.maxLongitude());

		String body = executeWithRetry(query);
		ConversionResult converted = convertOverpassStreetlightsToGeoJson(body);
		log.info("overpass_streetlights_parsed elements={} valid_features={} skipped={}",
				converted.fetchedCount(), converted.validFeaturesCount(), converted.skippedDuringConversion());

		DataSourceSpec spec = new DataSourceSpec(
				"overpass_osm_streetlights",
				"OpenStreetMap Overpass Streetlights",
				"ODbL 1.0",
				properties.overpass().baseUrl() + "/api/interpreter",
				regionProperties.defaultCityName());

		ImportSummary summary = importService.importStreetlightsFromGeoJson(
				new ByteArrayInputStream(converted.geoJson().getBytes(StandardCharsets.UTF_8)),
				spec,
				regionProperties.defaultCityCode());

		int totalSkipped = converted.skippedDuringConversion() + summary.skipped();
		log.info("overpass_streetlights_sync_completed fetched={} inserted={} updated_duplicates={} skipped={}",
				converted.fetchedCount(), summary.inserted(), summary.updated(), totalSkipped);
		return new ImportSummary(summary.dataSourceCode(), summary.inserted(), summary.updated(), totalSkipped);
	}

	public ImportSummary syncRoadSegmentsForRegion() {
		log.info("overpass_roads_sync_starting city_code={}", regionProperties.defaultCityCode());
		var box = regionProperties.boundingBox();
		String query = String.format(
				Locale.ROOT,
				"[out:json][timeout:60];(way[\"highway\"~\"^(primary|trunk|secondary|tertiary|residential|living_street|pedestrian|footway)$\"](%.4f,%.4f,%.4f,%.4f););out geom;",
				box.minLatitude(), box.minLongitude(), box.maxLatitude(), box.maxLongitude());

		String body = executeWithRetry(query);
		ConversionResult converted = convertOverpassRoadsToGeoJson(body);
		log.info("overpass_roads_parsed elements={} valid_features={} skipped={}",
				converted.fetchedCount(), converted.validFeaturesCount(), converted.skippedDuringConversion());

		DataSourceSpec spec = new DataSourceSpec(
				"overpass_osm_roads",
				"OpenStreetMap Overpass Road Network",
				"ODbL 1.0",
				properties.overpass().baseUrl() + "/api/interpreter",
				regionProperties.defaultCityName());

		ImportSummary summary = importService.importRoadSegmentsFromGeoJson(
				new ByteArrayInputStream(converted.geoJson().getBytes(StandardCharsets.UTF_8)),
				spec,
				regionProperties.defaultCityCode());

		int totalSkipped = converted.skippedDuringConversion() + summary.skipped();
		log.info("overpass_roads_sync_completed fetched={} inserted={} updated_duplicates={} skipped={}",
				converted.fetchedCount(), summary.inserted(), summary.updated(), totalSkipped);
		return new ImportSummary(summary.dataSourceCode(), summary.inserted(), summary.updated(), totalSkipped);
	}

	public List<ImportSummary> syncAllForRegion() throws IOException {
		return List.of(
				syncEmergencyPoisForRegion(),
				syncStreetlightsForRegion(),
				syncRoadSegmentsForRegion());
	}

	private String executeWithRetry(String query) {
		int maxAttempts = 3;
		long backoffMs = 500L;
		MultiValueMap<String, String> formBody = new LinkedMultiValueMap<>();
		formBody.add("data", query);

		for (int attempt = 1; attempt <= maxAttempts; attempt++) {
			try {
				log.info("overpass_request_attempt attempt={} max_attempts={}", attempt, maxAttempts);
				ResponseEntity<String> response = restClient.post()
						.uri("/api/interpreter")
						.header(HttpHeaders.USER_AGENT, properties.overpass().userAgent())
						.contentType(MediaType.APPLICATION_FORM_URLENCODED)
						.body(formBody)
						.retrieve()
						.toEntity(String.class);
				log.info("overpass_response_received attempt={} status={}", attempt, response.getStatusCode().value());
				return response.getBody();
			} catch (RestClientException ex) {
				if (attempt == maxAttempts) {
					log.error("overpass_sync_failed attempts={} message={}", attempt, ex.getMessage());
					throw ex;
				}
				log.warn("overpass_retry attempt={} backoff_ms={} message={}", attempt, backoffMs, ex.getMessage());
				try {
					Thread.sleep(backoffMs);
				} catch (InterruptedException ie) {
					Thread.currentThread().interrupt();
					throw ex;
				}
				backoffMs *= 2;
			}
		}
		throw new IllegalStateException("Unreachable");
	}

	private ConversionResult convertOverpassElementsToGeoJson(String overpassJson) {
		if (overpassJson == null || overpassJson.isBlank()) {
			return new ConversionResult("{\"type\":\"FeatureCollection\",\"features\":[]}", 0, 0, 0);
		}
		JsonNode root;
		try {
			root = objectMapper.readTree(overpassJson);
		} catch (JacksonException ex) {
			log.warn("overpass_malformed_json message={}", ex.getMessage());
			return new ConversionResult("{\"type\":\"FeatureCollection\",\"features\":[]}", 0, 0, 1);
		}

		JsonNode elements = root.path("elements");
		List<Map<String, Object>> features = new ArrayList<>();
		int fetchedCount = 0;
		int skipped = 0;

		if (elements.isArray()) {
			fetchedCount = elements.size();
			for (JsonNode el : elements) {
				String type = el.path("type").asString("");
				long osmId = el.path("id").asLong(-1L);
				if (osmId <= 0 || (!"node".equals(type) && !"way".equals(type) && !"relation".equals(type))) {
					skipped++;
					continue;
				}

				JsonNode coordNode = "node".equals(type) ? el : el.path("center");
				double lat = coordNode.path("lat").asDouble(Double.NaN);
				double lon = coordNode.path("lon").asDouble(Double.NaN);
				if (!isValidWgs84(lat, lon)) {
					skipped++;
					continue;
				}

				JsonNode tags = el.path("tags");
				String name = tags.path("name").asString("");
				if (name.isBlank()) {
					skipped++;
					continue;
				}
				String amenity = tags.path("amenity").asString("");
				String category = switch (amenity) {
					case "police" -> "POLICE_STATION";
					case "hospital" -> "HOSPITAL";
					case "clinic" -> "CLINIC";
					case "fire_station" -> "FIRE_STATION";
					default -> "OTHER_EMERGENCY";
				};

				Map<String, Object> props = new LinkedHashMap<>();
				props.put("name", name.trim());
				props.put("category", category);
				props.put("verification_status", "UNVERIFIED");

				String phone = firstNonBlank(tags.path("phone").asString(""), tags.path("contact:phone").asString(""));
				if (phone != null) {
					props.put("phone", phone);
				}
				String address = firstNonBlank(tags.path("addr:full").asString(""), tags.path("addr:street").asString(""));
				if (address != null) {
					props.put("address", address);
				}

				Map<String, Object> feature = new LinkedHashMap<>();
				feature.put("type", "Feature");
				feature.put("id", "osm-" + type + "-" + osmId);
				feature.put("properties", props);
				feature.put("geometry", Map.of("type", "Point", "coordinates", List.of(lon, lat)));
				features.add(feature);
			}
		}

		String json = objectMapper.writeValueAsString(Map.of("type", "FeatureCollection", "features", features));
		return new ConversionResult(json, fetchedCount, features.size(), skipped);
	}

	private ConversionResult convertOverpassStreetlightsToGeoJson(String overpassJson) {
		if (overpassJson == null || overpassJson.isBlank()) {
			return new ConversionResult("{\"type\":\"FeatureCollection\",\"features\":[]}", 0, 0, 0);
		}
		JsonNode root;
		try {
			root = objectMapper.readTree(overpassJson);
		} catch (JacksonException ex) {
			log.warn("overpass_streetlights_malformed_json message={}", ex.getMessage());
			return new ConversionResult("{\"type\":\"FeatureCollection\",\"features\":[]}", 0, 0, 1);
		}

		JsonNode elements = root.path("elements");
		List<Map<String, Object>> features = new ArrayList<>();
		int fetchedCount = 0;
		int skipped = 0;

		if (elements.isArray()) {
			fetchedCount = elements.size();
			for (JsonNode el : elements) {
				if (!"node".equals(el.path("type").asString(""))) {
					skipped++;
					continue;
				}
				long osmId = el.path("id").asLong(-1L);
				double lat = el.path("lat").asDouble(Double.NaN);
				double lon = el.path("lon").asDouble(Double.NaN);
				if (osmId <= 0 || !isValidWgs84(lat, lon)) {
					skipped++;
					continue;
				}
				JsonNode tags = el.path("tags");
				Map<String, Object> props = new LinkedHashMap<>();
				props.put("operational_status", "UNKNOWN");
				props.put("verification_status", "UNVERIFIED");
				String lampType = firstNonBlank(tags.path("lamp_type").asString(""), tags.path("light:method").asString(""));
				if (lampType != null) {
					props.put("lamp_type", lampType);
				}

				Map<String, Object> feature = new LinkedHashMap<>();
				feature.put("type", "Feature");
				feature.put("id", "osm-node-" + osmId);
				feature.put("properties", props);
				feature.put("geometry", Map.of("type", "Point", "coordinates", List.of(lon, lat)));
				features.add(feature);
			}
		}

		String json = objectMapper.writeValueAsString(Map.of("type", "FeatureCollection", "features", features));
		return new ConversionResult(json, fetchedCount, features.size(), skipped);
	}

	private ConversionResult convertOverpassRoadsToGeoJson(String overpassJson) {
		if (overpassJson == null || overpassJson.isBlank()) {
			return new ConversionResult("{\"type\":\"FeatureCollection\",\"features\":[]}", 0, 0, 0);
		}
		JsonNode root;
		try {
			root = objectMapper.readTree(overpassJson);
		} catch (JacksonException ex) {
			log.warn("overpass_roads_malformed_json message={}", ex.getMessage());
			return new ConversionResult("{\"type\":\"FeatureCollection\",\"features\":[]}", 0, 0, 1);
		}

		JsonNode elements = root.path("elements");
		List<Map<String, Object>> features = new ArrayList<>();
		int fetchedCount = 0;
		int skipped = 0;

		if (elements.isArray()) {
			fetchedCount = elements.size();
			for (JsonNode el : elements) {
				if (!"way".equals(el.path("type").asString(""))) {
					skipped++;
					continue;
				}
				long osmId = el.path("id").asLong(-1L);
				JsonNode geomNode = el.path("geometry");
				if (osmId <= 0 || !geomNode.isArray() || geomNode.size() < 2) {
					skipped++;
					continue;
				}
				List<List<Double>> coords = new ArrayList<>();
				boolean invalidPoint = false;
				for (JsonNode pt : geomNode) {
					double lat = pt.path("lat").asDouble(Double.NaN);
					double lon = pt.path("lon").asDouble(Double.NaN);
					if (!isValidWgs84(lat, lon)) {
						invalidPoint = true;
						break;
					}
					coords.add(List.of(lon, lat));
				}
				if (invalidPoint || coords.size() < 2) {
					skipped++;
					continue;
				}

				JsonNode tags = el.path("tags");
				String highway = tags.path("highway").asString("");
				if (highway.isBlank()) {
					skipped++;
					continue;
				}
				Map<String, Object> props = new LinkedHashMap<>();
				props.put("highway", highway.trim());
				props.put("verification_status", "UNVERIFIED");
				String name = tags.path("name").asString("");
				if (!name.isBlank()) {
					props.put("name", name.trim());
				}
				String lit = tags.path("lit").asString("");
				if (!lit.isBlank()) {
					props.put("lit", lit.trim());
				}
				String oneway = tags.path("oneway").asString("");
				if (!oneway.isBlank()) {
					props.put("oneway", oneway.trim());
				}

				Map<String, Object> feature = new LinkedHashMap<>();
				feature.put("type", "Feature");
				feature.put("id", "osm-way-" + osmId);
				feature.put("properties", props);
				feature.put("geometry", Map.of("type", "LineString", "coordinates", coords));
				features.add(feature);
			}
		}

		String json = objectMapper.writeValueAsString(Map.of("type", "FeatureCollection", "features", features));
		return new ConversionResult(json, fetchedCount, features.size(), skipped);
	}

	private boolean isValidWgs84(double lat, double lon) {
		return Double.isFinite(lat) && Double.isFinite(lon)
				&& lat >= -90.0 && lat <= 90.0
				&& lon >= -180.0 && lon <= 180.0;
	}

	private String firstNonBlank(String primary, String fallback) {
		if (primary != null && !primary.isBlank()) {
			return primary.trim();
		}
		if (fallback != null && !fallback.isBlank()) {
			return fallback.trim();
		}
		return null;
	}

	private record ConversionResult(
			String geoJson,
			int fetchedCount,
			int validFeaturesCount,
			int skippedDuringConversion) {
	}
}
