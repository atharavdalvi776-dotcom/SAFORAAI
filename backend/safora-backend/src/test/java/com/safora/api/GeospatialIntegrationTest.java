package com.safora.api;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.importer.ImportSummary;
import com.safora.api.model.DataSource;
import com.safora.api.model.LitStatus;
import com.safora.api.model.RoadSegment;
import com.safora.api.model.SyncStatus;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class GeospatialIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private GeospatialImportService importService;

	@Autowired
	private DataSourceRepository dataSourceRepository;

	@Autowired
	private StreetlightRepository streetlightRepository;

	@Autowired
	private RoadSegmentRepository roadSegmentRepository;

	@Autowired
	private EmergencyPoiRepository emergencyPoiRepository;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		streetlightRepository.deleteAll();
		roadSegmentRepository.deleteAll();
		emergencyPoiRepository.deleteAll();
		dataSourceRepository.deleteAll();
	}

	@Test
	void csvStreetlightImportDeduplicatesAndSupportsNearbyQuery() throws Exception {
		DataSourceSpec spec = new DataSourceSpec(
				"test_streetlights_csv",
				"Test Streetlight Dataset",
				"ODbL",
				"https://example.org/streetlights.csv",
				"Pune Test Fixture");

		String csv = """
				external_source_id,latitude,longitude,operational_status,lamp_type,verification_status,source_updated_at
				sl-1,18.5204,73.8567,OPERATIONAL,LED,VERIFIED,2026-01-01T00:00:00Z
				,18.5208,73.8570,UNKNOWN,LED,UNVERIFIED,
				bad-row,99.0,73.8570,OPERATIONAL,LED,VERIFIED,
				""";

		ImportSummary firstRun = importService.importStreetlightsFromCsv(
				new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), spec, null);
		assertEquals(2, firstRun.inserted());
		assertEquals(0, firstRun.updated());
		assertEquals(1, firstRun.skipped());

		// Re-importing with same external_source_id updates rather than duplicating
		String reimportCsv = """
				external_source_id,latitude,longitude,operational_status,lamp_type,verification_status,source_updated_at
				sl-1,18.5204,73.8567,NON_OPERATIONAL,LED,VERIFIED,2026-01-02T00:00:00Z
				""";
		ImportSummary secondRun = importService.importStreetlightsFromCsv(
				new ByteArrayInputStream(reimportCsv.getBytes(StandardCharsets.UTF_8)), spec, "pune");
		assertEquals(0, secondRun.inserted());
		assertEquals(1, secondRun.updated());
		assertEquals(2, streetlightRepository.count());

		DataSource savedSource = dataSourceRepository.findByCode("test_streetlights_csv").orElseThrow();
		assertEquals(SyncStatus.SUCCEEDED, savedSource.getSyncStatus());

		mockMvc.perform(get("/api/geospatial/streetlights/nearby")
						.param("latitude", "18.5205")
						.param("longitude", "73.8568")
						.param("radiusMeters", "200"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].externalSourceId").value("sl-1"))
				.andExpect(jsonPath("$[0].operationalStatus").value("NON_OPERATIONAL"));
	}

	@Test
	void geoJsonEmergencyPoiImportDeduplicatesAndFiltersByCategory() throws Exception {
		DataSourceSpec spec = new DataSourceSpec(
				"test_emergency_geojson",
				"Test Emergency POIs",
				"ODbL",
				"https://example.org/emergency.geojson",
				"Pune Test Fixture");

		String geoJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "id": "poi-police-1",
				      "properties": {
				        "name": "Test Police Chowky",
				        "category": "POLICE_STATION",
				        "phone": "100",
				        "verification_status": "VERIFIED"
				      },
				      "geometry": { "type": "Point", "coordinates": [73.8475, 18.5308] }
				    },
				    {
				      "type": "Feature",
				      "id": "poi-hospital-1",
				      "properties": {
				        "name": "Test General Hospital",
				        "category": "HOSPITAL",
				        "verification_status": "UNVERIFIED"
				      },
				      "geometry": { "type": "Point", "coordinates": [73.8490, 18.5320] }
				    }
				  ]
				}
				""";

		ImportSummary first = importService.importEmergencyPoisFromGeoJson(
				new ByteArrayInputStream(geoJson.getBytes(StandardCharsets.UTF_8)), spec, "pune");
		assertEquals(2, first.inserted());

		ImportSummary second = importService.importEmergencyPoisFromGeoJson(
				new ByteArrayInputStream(geoJson.getBytes(StandardCharsets.UTF_8)), spec, "pune");
		assertEquals(0, second.inserted());
		assertEquals(2, second.updated());
		assertEquals(2, emergencyPoiRepository.count());

		mockMvc.perform(get("/api/geospatial/emergency-pois/nearby")
						.param("latitude", "18.5310")
						.param("longitude", "73.8480")
						.param("radiusMeters", "1000"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));

		mockMvc.perform(get("/api/geospatial/emergency-pois/nearby")
						.param("latitude", "18.5310")
						.param("longitude", "73.8480")
						.param("radiusMeters", "1000")
						.param("category", "POLICE_STATION"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].name").value("Test Police Chowky"));
	}

	@Test
	void geoJsonRoadSegmentImportSupportsBoundingBoxAndDoesNotInferLighting() throws Exception {
		// Import a streetlight right next to the road segment
		DataSourceSpec slSpec = new DataSourceSpec("sl_src", "SL", "ODbL", null, "Pune");
		String slCsv = """
				external_source_id,latitude,longitude,operational_status
				sl-near-road,18.5158,73.8419,OPERATIONAL
				""";
		importService.importStreetlightsFromCsv(
				new ByteArrayInputStream(slCsv.getBytes(StandardCharsets.UTF_8)), slSpec, "pune");

		DataSourceSpec roadSpec = new DataSourceSpec(
				"test_roads_geojson",
				"Test Road Network",
				"ODbL",
				"https://example.org/roads.geojson",
				"Pune Test Fixture");

		String roadGeoJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "id": "way-100",
				      "properties": {
				        "name": "FC Road Segment",
				        "highway": "primary",
				        "oneway": true
				      },
				      "geometry": {
				        "type": "LineString",
				        "coordinates": [
				          [73.8410, 18.5150],
				          [73.8425, 18.5165]
				        ]
				      }
				    }
				  ]
				}
				""";

		ImportSummary summary = importService.importRoadSegmentsFromGeoJson(
				new ByteArrayInputStream(roadGeoJson.getBytes(StandardCharsets.UTF_8)), roadSpec, "pune");
		assertEquals(1, summary.inserted());

		// Re-import deduplicates
		ImportSummary reimport = importService.importRoadSegmentsFromGeoJson(
				new ByteArrayInputStream(roadGeoJson.getBytes(StandardCharsets.UTF_8)), roadSpec, "pune");
		assertEquals(0, reimport.inserted());
		assertEquals(1, reimport.updated());

		// LitStatus must remain UNKNOWN (never inferred from nearby streetlights)
		List<RoadSegment> near = roadSegmentRepository.findNearPointMeters("pune", 18.5158, 73.8419, 100.0);
		assertEquals(1, near.size());
		assertEquals(LitStatus.UNKNOWN, near.get(0).getLitStatus());

		mockMvc.perform(get("/api/geospatial/road-segments")
						.param("minLatitude", "18.5140")
						.param("maxLatitude", "18.5180")
						.param("minLongitude", "73.8400")
						.param("maxLongitude", "73.8440"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].name").value("FC Road Segment"))
				.andExpect(jsonPath("$[0].litStatus").value("UNKNOWN"))
				.andExpect(jsonPath("$[0].coordinates", hasSize(2)));
	}
}
