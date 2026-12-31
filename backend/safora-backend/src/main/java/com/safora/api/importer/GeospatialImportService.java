package com.safora.api.importer;

import com.safora.api.config.RegionProperties;
import com.safora.api.model.CrimeRecord;
import com.safora.api.model.DataSource;
import com.safora.api.model.EmergencyCategory;
import com.safora.api.model.EmergencyPoi;
import com.safora.api.model.LitStatus;
import com.safora.api.model.OperationalStatus;
import com.safora.api.model.RoadSegment;
import com.safora.api.model.Streetlight;
import com.safora.api.model.SyncStatus;
import com.safora.api.model.VerificationStatus;
import com.safora.api.repository.CrimeRecordRepository;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Modular CSV and GeoJSON import pipeline for geospatial datasets.
 * Tracks source provenance, deduplicates by (city_code, data_source, external_source_id)
 * when an external ID is available, and never infers road lighting from streetlight proximity.
 */
@Service
public class GeospatialImportService {

	private static final Logger log = LoggerFactory.getLogger(GeospatialImportService.class);
	private static final GeometryFactory WGS84_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

	private final DataSourceRepository dataSourceRepository;
	private final StreetlightRepository streetlightRepository;
	private final RoadSegmentRepository roadSegmentRepository;
	private final EmergencyPoiRepository emergencyPoiRepository;
	private final CrimeRecordRepository crimeRecordRepository;
	private final RegionProperties regionProperties;
	private final ObjectMapper objectMapper;

	public GeospatialImportService(
			DataSourceRepository dataSourceRepository,
			StreetlightRepository streetlightRepository,
			RoadSegmentRepository roadSegmentRepository,
			EmergencyPoiRepository emergencyPoiRepository,
			CrimeRecordRepository crimeRecordRepository,
			RegionProperties regionProperties,
			ObjectMapper objectMapper) {
		this.dataSourceRepository = dataSourceRepository;
		this.streetlightRepository = streetlightRepository;
		this.roadSegmentRepository = roadSegmentRepository;
		this.emergencyPoiRepository = emergencyPoiRepository;
		this.crimeRecordRepository = crimeRecordRepository;
		this.regionProperties = regionProperties;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public ImportSummary importStreetlightsFromCsv(
			InputStream csvStream,
			DataSourceSpec sourceSpec,
			String cityCode) throws IOException {
		String resolvedCity = resolveCityCode(cityCode);
		DataSource dataSource = upsertDataSource(sourceSpec);
		int inserted = 0;
		int updated = 0;
		int skipped = 0;

		try (BufferedReader reader = new BufferedReader(new InputStreamReader(csvStream, StandardCharsets.UTF_8))) {
			String headerLine = reader.readLine();
			if (headerLine == null) {
				return finishSync(dataSource, 0, 0, 0);
			}
			Map<String, Integer> header = CsvLineParser.indexHeader(headerLine);
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isBlank()) {
					continue;
				}
				List<String> row = CsvLineParser.parseLine(line);
				Double lat = parseDouble(CsvLineParser.getField(row, header, "latitude"));
				Double lng = parseDouble(CsvLineParser.getField(row, header, "longitude"));
				if (!isValidCoordinate(lat, lng)) {
					skipped++;
					continue;
				}

				String externalId = CsvLineParser.getField(row, header, "external_source_id");
				Point point = createPoint(lng, lat);

				Optional<Streetlight> existing = externalId != null
						? streetlightRepository.findByCityCodeAndDataSourceIdAndExternalSourceId(
								resolvedCity, dataSource.getId(), externalId)
						: Optional.empty();

				Streetlight entity = existing.orElseGet(
						() -> new Streetlight(resolvedCity, dataSource, externalId, point));
				entity.setCoordinates(point);
				entity.setOperationalStatus(parseOperationalStatus(
						CsvLineParser.getField(row, header, "operational_status")));
				entity.setLampType(truncate(CsvLineParser.getField(row, header, "lamp_type"), 50));
				entity.setVerificationStatus(parseVerificationStatus(
						CsvLineParser.getField(row, header, "verification_status")));
				entity.setSourceUpdatedAt(parseInstant(
						CsvLineParser.getField(row, header, "source_updated_at")));

				streetlightRepository.save(entity);
				if (existing.isPresent()) {
					updated++;
				} else {
					inserted++;
				}
			}
			return finishSync(dataSource, inserted, updated, skipped);
		} catch (RuntimeException | IOException ex) {
			markSyncFailed(dataSource);
			throw ex;
		}
	}

	@Transactional
	public ImportSummary importStreetlightsFromGeoJson(
			InputStream geoJsonStream,
			DataSourceSpec sourceSpec,
			String cityCode) {
		String resolvedCity = resolveCityCode(cityCode);
		DataSource dataSource = upsertDataSource(sourceSpec);
		int inserted = 0;
		int updated = 0;
		int skipped = 0;

		try {
			JsonNode root = objectMapper.readTree(geoJsonStream);
			JsonNode features = root.path("features");
			if (!features.isArray()) {
				return finishSync(dataSource, 0, 0, 0);
			}

			for (JsonNode feature : features) {
				JsonNode geometry = feature.path("geometry");
				if (!"Point".equalsIgnoreCase(geometry.path("type").asString())) {
					skipped++;
					continue;
				}
				JsonNode coords = geometry.path("coordinates");
				if (!coords.isArray() || coords.size() < 2) {
					skipped++;
					continue;
				}
				double lng = coords.get(0).asDouble(Double.NaN);
				double lat = coords.get(1).asDouble(Double.NaN);
				if (!isValidCoordinate(lat, lng)) {
					skipped++;
					continue;
				}

				JsonNode props = feature.path("properties");
				String externalId = extractFeatureId(feature, props);
				Point point = createPoint(lng, lat);

				Optional<Streetlight> existing = externalId != null
						? streetlightRepository.findByCityCodeAndDataSourceIdAndExternalSourceId(
								resolvedCity, dataSource.getId(), externalId)
						: Optional.empty();

				Streetlight entity = existing.orElseGet(
						() -> new Streetlight(resolvedCity, dataSource, externalId, point));
				entity.setCoordinates(point);
				entity.setOperationalStatus(parseOperationalStatus(textOrNull(props, "operational_status")));
				entity.setLampType(truncate(textOrNull(props, "lamp_type"), 50));
				entity.setVerificationStatus(parseVerificationStatus(textOrNull(props, "verification_status")));
				entity.setSourceUpdatedAt(parseInstant(textOrNull(props, "source_updated_at")));

				streetlightRepository.save(entity);
				if (existing.isPresent()) {
					updated++;
				} else {
					inserted++;
				}
			}
			return finishSync(dataSource, inserted, updated, skipped);
		} catch (RuntimeException ex) {
			markSyncFailed(dataSource);
			throw ex;
		}
	}

	@Transactional
	public ImportSummary importEmergencyPoisFromGeoJson(
			InputStream geoJsonStream,
			DataSourceSpec sourceSpec,
			String cityCode) {
		String resolvedCity = resolveCityCode(cityCode);
		DataSource dataSource = upsertDataSource(sourceSpec);
		int inserted = 0;
		int updated = 0;
		int skipped = 0;

		try {
			JsonNode root = objectMapper.readTree(geoJsonStream);
			JsonNode features = root.path("features");
			if (!features.isArray()) {
				return finishSync(dataSource, 0, 0, 0);
			}

			for (JsonNode feature : features) {
				JsonNode geometry = feature.path("geometry");
				if (!"Point".equalsIgnoreCase(geometry.path("type").asString())) {
					skipped++;
					continue;
				}
				JsonNode coords = geometry.path("coordinates");
				if (!coords.isArray() || coords.size() < 2) {
					skipped++;
					continue;
				}
				double lng = coords.get(0).asDouble(Double.NaN);
				double lat = coords.get(1).asDouble(Double.NaN);
				if (!isValidCoordinate(lat, lng)) {
					skipped++;
					continue;
				}

				JsonNode props = feature.path("properties");
				String name = textOrNull(props, "name");
				if (name == null) {
					skipped++;
					continue;
				}

				String externalId = extractFeatureId(feature, props);
				EmergencyCategory category = parseEmergencyCategory(textOrNull(props, "category"));
				Point point = createPoint(lng, lat);

				Optional<EmergencyPoi> existing = externalId != null
						? emergencyPoiRepository.findByCityCodeAndDataSourceIdAndExternalSourceId(
								resolvedCity, dataSource.getId(), externalId)
						: Optional.empty();

				String resolvedName = truncate(name, 200);
				EmergencyPoi entity = existing.orElseGet(
						() -> new EmergencyPoi(resolvedCity, dataSource, externalId, resolvedName, category, point));
				entity.setName(resolvedName);
				entity.setCategory(category);
				entity.setCoordinates(point);
				entity.setPhone(truncate(textOrNull(props, "phone"), 50));
				entity.setAddress(truncate(textOrNull(props, "address"), 300));
				entity.setVerificationStatus(parseVerificationStatus(textOrNull(props, "verification_status")));
				entity.setSourceUpdatedAt(parseInstant(textOrNull(props, "source_updated_at")));

				emergencyPoiRepository.save(entity);
				if (existing.isPresent()) {
					updated++;
				} else {
					inserted++;
				}
			}
			return finishSync(dataSource, inserted, updated, skipped);
		} catch (RuntimeException ex) {
			markSyncFailed(dataSource);
			throw ex;
		}
	}

	@Transactional
	public ImportSummary importRoadSegmentsFromGeoJson(
			InputStream geoJsonStream,
			DataSourceSpec sourceSpec,
			String cityCode) {
		String resolvedCity = resolveCityCode(cityCode);
		DataSource dataSource = upsertDataSource(sourceSpec);
		int inserted = 0;
		int updated = 0;
		int skipped = 0;

		try {
			JsonNode root = objectMapper.readTree(geoJsonStream);
			JsonNode features = root.path("features");
			if (!features.isArray()) {
				return finishSync(dataSource, 0, 0, 0);
			}

			Map<String, RoadSegment> existingByExtId = new java.util.HashMap<>();
			for (RoadSegment existingSeg : roadSegmentRepository.findAllByCityCodeAndDataSourceId(
					resolvedCity, dataSource.getId())) {
				if (existingSeg.getExternalSourceId() != null) {
					existingByExtId.put(existingSeg.getExternalSourceId(), existingSeg);
				}
			}

			List<RoadSegment> batch = new java.util.ArrayList<>(1000);
			for (JsonNode feature : features) {
				JsonNode geometry = feature.path("geometry");
				if (!"LineString".equalsIgnoreCase(geometry.path("type").asString())) {
					skipped++;
					continue;
				}
				LineString lineString = parseLineString(geometry.path("coordinates"));
				if (lineString == null) {
					skipped++;
					continue;
				}

				JsonNode props = feature.path("properties");
				String rawHighway = textOrNull(props, "highway");
				String highwayType = rawHighway != null ? rawHighway : textOrNull(props, "highway_type");
				if (highwayType == null) {
					skipped++;
					continue;
				}

				String externalId = extractFeatureId(feature, props);
				RoadSegment existing = externalId != null ? existingByExtId.get(externalId) : null;

				String resolvedHighway = truncate(highwayType, 50);
				RoadSegment entity = existing != null
						? existing
						: new RoadSegment(resolvedCity, dataSource, externalId, resolvedHighway, lineString);
				entity.setName(truncate(textOrNull(props, "name"), 200));
				entity.setHighwayType(resolvedHighway);
				entity.setGeometry(lineString);
				// Strictly from road dataset's own attribute; never inferred from streetlights
				entity.setLitStatus(parseLitStatus(textOrNull(props, "lit")));
				entity.setOneWay(parseBooleanOrNull(props.get("oneway")));
				entity.setVerificationStatus(parseVerificationStatus(textOrNull(props, "verification_status")));
				entity.setSourceUpdatedAt(parseInstant(textOrNull(props, "source_updated_at")));

				batch.add(entity);
				if (existing != null) {
					updated++;
				} else {
					inserted++;
					if (externalId != null) {
						existingByExtId.put(externalId, entity);
					}
				}
				if (batch.size() >= 1000) {
					roadSegmentRepository.saveAll(batch);
					batch.clear();
				}
			}
			if (!batch.isEmpty()) {
				roadSegmentRepository.saveAll(batch);
			}
			return finishSync(dataSource, inserted, updated, skipped);
		} catch (RuntimeException ex) {
			markSyncFailed(dataSource);
			throw ex;
		}
	}

	private DataSource upsertDataSource(DataSourceSpec spec) {
		DataSource ds = dataSourceRepository.findByCode(spec.code())
				.orElseGet(() -> new DataSource(
						spec.code(),
						spec.name(),
						spec.license(),
						spec.sourceUrl(),
						spec.coverageRegion()));
		ds.setName(spec.name());
		ds.setLicense(spec.license());
		ds.setSourceUrl(spec.sourceUrl());
		ds.setCoverageRegion(spec.coverageRegion());
		ds.setSyncStatus(SyncStatus.SYNCING);
		return dataSourceRepository.save(ds);
	}

	private ImportSummary finishSync(DataSource ds, int inserted, int updated, int skipped) {
		ds.setSyncStatus(SyncStatus.SUCCEEDED);
		ds.setLastImportedAt(Instant.now());
		dataSourceRepository.save(ds);
		log.info("geospatial_import_completed source={} inserted={} updated={} skipped={}",
				ds.getCode(), inserted, updated, skipped);
		return new ImportSummary(ds.getCode(), inserted, updated, skipped);
	}

	private void markSyncFailed(DataSource ds) {
		ds.setSyncStatus(SyncStatus.FAILED);
		dataSourceRepository.save(ds);
	}

	private String resolveCityCode(String cityCode) {
		if (cityCode == null || cityCode.isBlank()) {
			return regionProperties.defaultCityCode();
		}
		return truncate(cityCode.trim().toLowerCase(Locale.ROOT), 50);
	}

	private String truncate(String value, int maxLength) {
		if (value == null || value.length() <= maxLength) {
			return value;
		}
		return value.substring(0, maxLength);
	}

	private Point createPoint(double longitude, double latitude) {
		Point point = WGS84_FACTORY.createPoint(new Coordinate(longitude, latitude));
		point.setSRID(4326);
		return point;
	}

	private LineString parseLineString(JsonNode coordsNode) {
		if (!coordsNode.isArray() || coordsNode.size() < 2) {
			return null;
		}
		Coordinate[] coords = new Coordinate[coordsNode.size()];
		for (int i = 0; i < coordsNode.size(); i++) {
			JsonNode pair = coordsNode.get(i);
			if (!pair.isArray() || pair.size() < 2) {
				return null;
			}
			double lng = pair.get(0).asDouble(Double.NaN);
			double lat = pair.get(1).asDouble(Double.NaN);
			if (!isValidCoordinate(lat, lng)) {
				return null;
			}
			coords[i] = new Coordinate(lng, lat);
		}
		LineString line = WGS84_FACTORY.createLineString(coords);
		line.setSRID(4326);
		return line;
	}

	private boolean isValidCoordinate(Double lat, Double lng) {
		return lat != null && lng != null
				&& !lat.isNaN() && !lng.isNaN()
				&& lat >= -90.0 && lat <= 90.0
				&& lng >= -180.0 && lng <= 180.0;
	}

	private String extractFeatureId(JsonNode feature, JsonNode props) {
		String id = textOrNull(feature, "id");
		if (id != null) {
			return id;
		}
		return textOrNull(props, "external_source_id");
	}

	private String textOrNull(JsonNode node, String field) {
		JsonNode value = node.get(field);
		if (value == null || value.isNull()) {
			return null;
		}
		String text = value.asString();
		return text == null || text.isBlank() ? null : text.trim();
	}

	private Double parseDouble(String raw) {
		if (raw == null) {
			return null;
		}
		try {
			return Double.parseDouble(raw);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private Instant parseInstant(String raw) {
		if (raw == null) {
			return null;
		}
		try {
			return Instant.parse(raw);
		} catch (RuntimeException ex) {
			return null;
		}
	}

	private Boolean parseBooleanOrNull(JsonNode node) {
		if (node == null || node.isNull()) {
			return null;
		}
		if (node.isBoolean()) {
			return node.asBoolean();
		}
		String text = node.asString();
		if ("yes".equalsIgnoreCase(text) || "true".equalsIgnoreCase(text)) {
			return Boolean.TRUE;
		}
		if ("no".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
			return Boolean.FALSE;
		}
		return null;
	}

	private OperationalStatus parseOperationalStatus(String raw) {
		if (raw == null) {
			return OperationalStatus.UNKNOWN;
		}
		try {
			return OperationalStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			return OperationalStatus.UNKNOWN;
		}
	}

	private VerificationStatus parseVerificationStatus(String raw) {
		if (raw == null) {
			return VerificationStatus.UNVERIFIED;
		}
		try {
			return VerificationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			return VerificationStatus.UNVERIFIED;
		}
	}

	private LitStatus parseLitStatus(String raw) {
		if (raw == null) {
			return LitStatus.UNKNOWN;
		}
		String normalized = raw.trim().toUpperCase(Locale.ROOT);
		if ("YES".equals(normalized) || "TRUE".equals(normalized)) {
			return LitStatus.YES;
		}
		if ("NO".equals(normalized) || "FALSE".equals(normalized)) {
			return LitStatus.NO;
		}
		return LitStatus.UNKNOWN;
	}

	private EmergencyCategory parseEmergencyCategory(String raw) {
		if (raw == null) {
			return EmergencyCategory.OTHER_EMERGENCY;
		}
		try {
			return EmergencyCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			return EmergencyCategory.OTHER_EMERGENCY;
		}
	}

	@Transactional
	public ImportSummary importCrimeRecordsFromCsv(
			InputStream csvStream,
			DataSourceSpec sourceSpec,
			String cityCode) throws IOException {
		String resolvedCity = resolveCityCode(cityCode);
		DataSource dataSource = upsertDataSource(sourceSpec);
		int inserted = 0;
		int updated = 0;
		int skipped = 0;

		try (BufferedReader reader = new BufferedReader(new InputStreamReader(csvStream, StandardCharsets.UTF_8))) {
			String headerLine = reader.readLine();
			if (headerLine == null) {
				return finishSync(dataSource, 0, 0, 0);
			}
			Map<String, Integer> header = CsvLineParser.indexHeader(headerLine);
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isBlank()) {
					continue;
				}
				List<String> row = CsvLineParser.parseLine(line);
				Double lat = parseDouble(CsvLineParser.getField(row, header, "latitude"));
				Double lng = parseDouble(CsvLineParser.getField(row, header, "longitude"));
				if (!isValidCoordinate(lat, lng)) {
					skipped++;
					continue;
				}

				String externalId = CsvLineParser.getField(row, header, "external_source_id");
				Point point = createPoint(lng, lat);
				String category = normalizeCrimeCategory(CsvLineParser.getField(row, header, "crime_category"));
				int severity = parseSeverityWeight(CsvLineParser.getField(row, header, "severity_weight"));

				Optional<CrimeRecord> existing = externalId != null
						? crimeRecordRepository.findByCityCodeAndDataSourceIdAndExternalSourceId(
								resolvedCity, dataSource.getId(), externalId)
						: Optional.empty();

				CrimeRecord entity = existing.orElseGet(
						() -> new CrimeRecord(resolvedCity, dataSource, externalId, point, category, severity));
				entity.setCoordinates(point);
				entity.setCrimeCategory(category);
				entity.setSeverityWeight(severity);
				entity.setLocality(truncate(CsvLineParser.getField(row, header, "locality"), 160));
				entity.setOccurredAt(parseInstant(CsvLineParser.getField(row, header, "occurred_at")));
				entity.setVerificationStatus(parseVerificationStatus(
						CsvLineParser.getField(row, header, "verification_status")));
				entity.setSourceUpdatedAt(parseInstant(
						CsvLineParser.getField(row, header, "source_updated_at")));

				crimeRecordRepository.save(entity);
				if (existing.isPresent()) {
					updated++;
				} else {
					inserted++;
				}
			}
		}

		return finishSync(dataSource, inserted, updated, skipped);
	}

	@Transactional
	public ImportSummary importCrimeRecordsFromGeoJson(
			InputStream geoJsonStream,
			DataSourceSpec sourceSpec,
			String cityCode) throws IOException {
		String resolvedCity = resolveCityCode(cityCode);
		DataSource dataSource = upsertDataSource(sourceSpec);
		JsonNode root = objectMapper.readTree(geoJsonStream);
		JsonNode features = root.get("features");
		if (features == null || !features.isArray()) {
			return finishSync(dataSource, 0, 0, 0);
		}

		int inserted = 0;
		int updated = 0;
		int skipped = 0;

		for (JsonNode feature : features) {
			JsonNode geometry = feature.get("geometry");
			if (geometry == null || !"Point".equalsIgnoreCase(textOrNull(geometry, "type"))) {
				skipped++;
				continue;
			}
			JsonNode coords = geometry.get("coordinates");
			if (coords == null || !coords.isArray() || coords.size() < 2) {
				skipped++;
				continue;
			}
			double lng = coords.get(0).asDouble(Double.NaN);
			double lat = coords.get(1).asDouble(Double.NaN);
			if (!isValidCoordinate(lat, lng)) {
				skipped++;
				continue;
			}

			JsonNode props = feature.get("properties");
			String rawExternalId = textOrNull(props, "external_source_id");
			String externalId = rawExternalId != null ? rawExternalId : textOrNull(feature, "id");
			Point point = createPoint(lng, lat);
			String category = normalizeCrimeCategory(textOrNull(props, "crime_category"));
			int severity = parseSeverityWeight(textOrNull(props, "severity_weight"));

			Optional<CrimeRecord> existing = externalId != null
					? crimeRecordRepository.findByCityCodeAndDataSourceIdAndExternalSourceId(
							resolvedCity, dataSource.getId(), externalId)
					: Optional.empty();

			CrimeRecord entity = existing.orElseGet(
					() -> new CrimeRecord(resolvedCity, dataSource, externalId, point, category, severity));
			entity.setCoordinates(point);
			entity.setCrimeCategory(category);
			entity.setSeverityWeight(severity);
			entity.setLocality(truncate(textOrNull(props, "locality"), 160));
			entity.setOccurredAt(parseInstant(textOrNull(props, "occurred_at")));
			entity.setVerificationStatus(parseVerificationStatus(textOrNull(props, "verification_status")));
			entity.setSourceUpdatedAt(parseInstant(textOrNull(props, "source_updated_at")));

			crimeRecordRepository.save(entity);
			if (existing.isPresent()) {
				updated++;
			} else {
				inserted++;
			}
		}

		return finishSync(dataSource, inserted, updated, skipped);
	}

	private String normalizeCrimeCategory(String raw) {
		if (raw == null || raw.isBlank()) {
			return "OTHER";
		}
		return truncate(raw.trim().toUpperCase(Locale.ROOT), 64);
	}

	private int parseSeverityWeight(String raw) {
		if (raw == null || raw.isBlank()) {
			return 3;
		}
		try {
			int parsed = Integer.parseInt(raw.trim());
			return Math.max(1, Math.min(5, parsed));
		} catch (NumberFormatException ex) {
			return 3;
		}
	}
}
