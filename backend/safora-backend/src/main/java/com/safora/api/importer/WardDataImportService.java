package com.safora.api.importer;

import com.safora.api.model.DataSource;
import com.safora.api.model.SyncStatus;
import com.safora.api.model.WardBoundary;
import com.safora.api.model.WardMappingStatus;
import com.safora.api.model.WardStreetlightStat;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.WardBoundaryRepository;
import com.safora.api.repository.WardStreetlightStatRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Imports Pune administrative ward GeoJSON polygons and ward-level streetlight CSV statistics.
 * Uses verified 1:1 ward mappings only; ambiguous or unmatched CSV wards are preserved with
 * explicit mapping statuses rather than guessed.
 */
@Service
public class WardDataImportService {

	private static final Logger log = LoggerFactory.getLogger(WardDataImportService.class);
	private static final GeometryFactory WGS84 = new GeometryFactory(new PrecisionModel(), 4326);

	/**
	 * Verified 1:1 mappings from CSV "Ward Name" to 2017 PMC GeoJSON "properties.name".
	 * Wards split or reorganized after 2017 (Sihagad Road, Wanvadi Ramtekadi, Kondhawa Yewalewadi)
	 * are intentionally omitted here so they are flagged as AMBIGUOUS/UNMATCHED rather than guessed.
	 */
	private static final Map<String, String> VERIFIED_WARD_MAPPINGS = Map.ofEntries(
			Map.entry("Nagar Road", "Admin Ward 07 Nagar Road"),
			Map.entry("Dhole Patil", "Admin Ward 05 Dhole Patil Rd"),
			Map.entry("Yewada", "Admin Ward 06 Yerawda - Sangamwadi"),
			Map.entry("Aundh", "Admin Ward 01 Aundh"),
			Map.entry("Ghole Road", "Admin Ward 02 Ghole Road"),
			Map.entry("Kotharud Bawadhan", "Admin Ward 03 Kothrud Karveroad"),
			Map.entry("Dhankawadi", "Admin Ward 14 Dhankawadi"),
			Map.entry("Warje Karveroad", "Admin Ward 04 Warje Karvenagar"),
			Map.entry("Hadapsar", "Admin Ward 13 Hadapsar"),
			Map.entry("Kasba Vishrambaugh", "Admin Ward 08 KasbaVishrambaugwada"),
			Map.entry("Bhawani Peth", "Admin Ward 12 Bhavani Peth"),
			Map.entry("Bibvewadi", "Admin Ward 11 Bibwewadi")
	);

	private static final Map<String, String> AMBIGUOUS_WARDS = Map.of(
			"Wanvadi Ramtekadi",
			"Ambiguous against 2017 GeoJSON: combined with Kondhwa in 'Admin Ward 15 Kondhwa Wanavdi'.",
			"Kondhawa Yewalewadi",
			"Ambiguous against 2017 GeoJSON: combined with Wanawadi in 'Admin Ward 15 Kondhwa Wanavdi'."
	);

	private final DataSourceRepository dataSourceRepository;
	private final WardBoundaryRepository wardBoundaryRepository;
	private final WardStreetlightStatRepository wardStreetlightStatRepository;
	private final ObjectMapper objectMapper;

	public WardDataImportService(
			DataSourceRepository dataSourceRepository,
			WardBoundaryRepository wardBoundaryRepository,
			WardStreetlightStatRepository wardStreetlightStatRepository,
			ObjectMapper objectMapper) {
		this.dataSourceRepository = dataSourceRepository;
		this.wardBoundaryRepository = wardBoundaryRepository;
		this.wardStreetlightStatRepository = wardStreetlightStatRepository;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public ImportSummary importWardBoundariesFromGeoJson(
			InputStream geoJsonStream,
			DataSourceSpec sourceSpec,
			String cityCode) throws IOException {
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
			JsonNode props = feature.get("properties");
			String wardName = props != null && props.hasNonNull("name")
					? props.get("name").asText().trim()
					: null;
			if (wardName == null || wardName.isBlank()) {
				skipped++;
				continue;
			}
			MultiPolygon multiPolygon = parseMultiPolygon(feature.get("geometry"));
			if (multiPolygon == null || !multiPolygon.isValid()) {
				skipped++;
				continue;
			}

			String normalized = normalizeName(wardName);
			Optional<WardBoundary> existing = wardBoundaryRepository.findByCityCodeAndWardName(cityCode, wardName);
			WardBoundary entity = existing.orElseGet(
					() -> new WardBoundary(cityCode, dataSource, wardName, normalized, multiPolygon));
			entity.setBoundary(multiPolygon);
			entity.setNormalizedName(normalized);
			wardBoundaryRepository.save(entity);
			if (existing.isPresent()) {
				updated++;
			} else {
				inserted++;
			}
		}

		return finishSync(dataSource, inserted, updated, skipped);
	}

	@Transactional
	public WardCsvImportResult importWardStreetlightCsv(
			InputStream csvStream,
			DataSourceSpec sourceSpec,
			String cityCode) throws IOException {
		DataSource dataSource = upsertDataSource(sourceSpec);
		int inserted = 0;
		int updated = 0;
		int skipped = 0;
		int matched = 0;
		List<String> ambiguous = new ArrayList<>();
		List<String> unmatched = new ArrayList<>();

		try (BufferedReader reader = new BufferedReader(new InputStreamReader(csvStream, StandardCharsets.UTF_8))) {
			String headerLine = reader.readLine();
			if (headerLine == null) {
				return new WardCsvImportResult(finishSync(dataSource, 0, 0, 0), 0, List.of(), List.of());
			}
			Map<String, Integer> header = CsvLineParser.indexHeader(headerLine);
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isBlank()) {
					continue;
				}
				List<String> row = CsvLineParser.parseLine(line);
				String csvWardName = CsvLineParser.getField(row, header, "Ward Name");
				String zoneName = CsvLineParser.getField(row, header, "Zone Name");
				if (csvWardName == null || zoneName == null) {
					skipped++;
					continue;
				}

				Optional<WardStreetlightStat> existing =
						wardStreetlightStatRepository.findByCityCodeAndCsvWardName(cityCode, csvWardName);
				WardStreetlightStat entity = existing.orElseGet(
						() -> new WardStreetlightStat(cityCode, dataSource, csvWardName));

				entity.setSourceRecordId(CsvLineParser.getField(row, header, "_id"));
				entity.setZoneName(zoneName);
				entity.setNumberOfPoles(parseInt(CsvLineParser.getField(row, header, "Number of Poles")));
				entity.setLedBulbs(parseInt(CsvLineParser.getField(row, header, "No. of LED Bulbs")));
				entity.setNonLedPoles(parseInt(
						CsvLineParser.getField(row, header, "No. of poles with conventional / non LED Lights")));
				entity.setRoadLengthKm(parseDouble(CsvLineParser.getField(row, header, "Total length of roads (in km)")));
				entity.setLightsPerKm(parseDouble(
						CsvLineParser.getField(row, header, "Number of street lights / poles per km of road")));
				entity.setTotalStreets(CsvLineParser.getField(row, header, "Total no. of streets"));
				entity.setAdequateLightingStreets(
						CsvLineParser.getField(row, header, "No. of streets with adequate street lighting facilties"));

				String targetGeoJsonName = VERIFIED_WARD_MAPPINGS.get(csvWardName);
				if (targetGeoJsonName != null) {
					Optional<WardBoundary> boundary =
							wardBoundaryRepository.findByCityCodeAndWardName(cityCode, targetGeoJsonName);
					if (boundary.isPresent()) {
						entity.setWardBoundary(boundary.get());
						entity.setMappingStatus(WardMappingStatus.MATCHED);
						entity.setMappingNote("Verified 1:1 mapping to '" + targetGeoJsonName + "'.");
						matched++;
					} else {
						entity.setWardBoundary(null);
						entity.setMappingStatus(WardMappingStatus.UNMATCHED);
						entity.setMappingNote("Target boundary '" + targetGeoJsonName + "' not found in DB.");
						unmatched.add(csvWardName);
					}
				} else if (AMBIGUOUS_WARDS.containsKey(csvWardName)) {
					entity.setWardBoundary(null);
					entity.setMappingStatus(WardMappingStatus.AMBIGUOUS);
					entity.setMappingNote(AMBIGUOUS_WARDS.get(csvWardName));
					ambiguous.add(csvWardName);
				} else {
					entity.setWardBoundary(null);
					entity.setMappingStatus(WardMappingStatus.UNMATCHED);
					entity.setMappingNote("No 1:1 matching ward polygon in 2017 GeoJSON (Tilak Road / Sahakarnagar structure).");
					unmatched.add(csvWardName);
				}

				wardStreetlightStatRepository.save(entity);
				if (existing.isPresent()) {
					updated++;
				} else {
					inserted++;
				}
			}
		}

		ImportSummary summary = finishSync(dataSource, inserted, updated, skipped);
		log.info("ward_csv_import_completed matched={} ambiguous={} unmatched={}",
				matched, ambiguous, unmatched);
		return new WardCsvImportResult(summary, matched, ambiguous, unmatched);
	}

	private MultiPolygon parseMultiPolygon(JsonNode geometry) {
		if (geometry == null || !geometry.hasNonNull("type") || !geometry.has("coordinates")) {
			return null;
		}
		String type = geometry.get("type").asText();
		JsonNode coords = geometry.get("coordinates");
		if ("Polygon".equalsIgnoreCase(type)) {
			Polygon poly = toPolygon(coords);
			return poly == null ? null : WGS84.createMultiPolygon(new Polygon[]{poly});
		}
		if ("MultiPolygon".equalsIgnoreCase(type) && coords.isArray()) {
			List<Polygon> polys = new ArrayList<>();
			for (JsonNode polyNode : coords) {
				Polygon poly = toPolygon(polyNode);
				if (poly != null) {
					polys.add(poly);
				}
			}
			return polys.isEmpty() ? null : WGS84.createMultiPolygon(polys.toArray(Polygon[]::new));
		}
		return null;
	}

	private Polygon toPolygon(JsonNode ringsNode) {
		if (ringsNode == null || !ringsNode.isArray() || ringsNode.isEmpty()) {
			return null;
		}
		LinearRing shell = toRing(ringsNode.get(0));
		if (shell == null) {
			return null;
		}
		List<LinearRing> holes = new ArrayList<>();
		for (int i = 1; i < ringsNode.size(); i++) {
			LinearRing hole = toRing(ringsNode.get(i));
			if (hole != null) {
				holes.add(hole);
			}
		}
		return WGS84.createPolygon(shell, holes.toArray(LinearRing[]::new));
	}

	private LinearRing toRing(JsonNode ringNode) {
		if (ringNode == null || !ringNode.isArray() || ringNode.size() < 4) {
			return null;
		}
		List<Coordinate> coords = new ArrayList<>();
		for (JsonNode pt : ringNode) {
			if (!pt.isArray() || pt.size() < 2) {
				return null;
			}
			coords.add(new Coordinate(pt.get(0).asDouble(), pt.get(1).asDouble()));
		}
		if (!coords.get(0).equals2D(coords.get(coords.size() - 1))) {
			coords.add(new Coordinate(coords.get(0)));
		}
		return WGS84.createLinearRing(coords.toArray(Coordinate[]::new));
	}

	private DataSource upsertDataSource(DataSourceSpec spec) {
		DataSource ds = dataSourceRepository.findByCode(spec.code())
				.orElseGet(() -> new DataSource(
						spec.code(), spec.name(), spec.license(), spec.sourceUrl(), spec.coverageRegion()));
		ds.setName(spec.name());
		ds.setLicense(spec.license());
		ds.setSourceUrl(spec.sourceUrl());
		ds.setCoverageRegion(spec.coverageRegion());
		return dataSourceRepository.save(ds);
	}

	private ImportSummary finishSync(DataSource ds, int inserted, int updated, int skipped) {
		ds.setLastImportedAt(Instant.now());
		ds.setSyncStatus(SyncStatus.SUCCEEDED);
		ds.setNotes(String.format(Locale.ROOT, "inserted=%d, updated=%d, skipped=%d", inserted, updated, skipped));
		dataSourceRepository.save(ds);
		return new ImportSummary(ds.getCode(), inserted, updated, skipped);
	}

	private String normalizeName(String raw) {
		return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
	}

	private int parseInt(String raw) {
		if (raw == null || raw.isBlank() || "NA".equalsIgnoreCase(raw.trim())) {
			return 0;
		}
		return Integer.parseInt(raw.trim());
	}

	private double parseDouble(String raw) {
		if (raw == null || raw.isBlank() || "NA".equalsIgnoreCase(raw.trim())) {
			return 0.0;
		}
		return Double.parseDouble(raw.trim());
	}

	public record WardCsvImportResult(
			ImportSummary summary,
			int matchedCount,
			List<String> ambiguousWards,
			List<String> unmatchedWards) {
	}
}
