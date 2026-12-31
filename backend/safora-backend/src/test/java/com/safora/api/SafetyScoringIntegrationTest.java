package com.safora.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.model.TravelMode;
import com.safora.api.repository.CrimeRecordRepository;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import com.safora.api.routing.RoutingProvider;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SafetyScoringIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RoutingProvider routingProvider;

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

	@Autowired
	private CrimeRecordRepository crimeRecordRepository;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		crimeRecordRepository.deleteAll();
		streetlightRepository.deleteAll();
		roadSegmentRepository.deleteAll();
		emergencyPoiRepository.deleteAll();
		dataSourceRepository.deleteAll();
	}

	@Test
	void compareRoutesRanksFastestVsSafestWithExplainableFactors() throws Exception {
		// Seed streetlight, lit primary road, and police station along Route 1 (around 18.530, 73.847)
		DataSourceSpec slSpec = new DataSourceSpec("score_sl", "SL", "ODbL", null, "Pune");
		String slCsv = """
				external_source_id,latitude,longitude,operational_status,verification_status
				sl-r1-1,18.5302,73.8472,OPERATIONAL,VERIFIED
				sl-r1-2,18.5306,73.8476,OPERATIONAL,VERIFIED
				""";
		importService.importStreetlightsFromCsv(
				new ByteArrayInputStream(slCsv.getBytes(StandardCharsets.UTF_8)), slSpec, "pune");

		DataSourceSpec roadSpec = new DataSourceSpec("score_roads", "Roads", "ODbL", null, "Pune");
		String roadJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "id": "way-r1",
				      "properties": { "name": "JM Road", "highway": "primary", "lit": "yes" },
				      "geometry": { "type": "LineString", "coordinates": [[73.8470, 18.5300], [73.8480, 18.5310]] }
				    }
				  ]
				}
				""";
		importService.importRoadSegmentsFromGeoJson(
				new ByteArrayInputStream(roadJson.getBytes(StandardCharsets.UTF_8)), roadSpec, "pune");

		DataSourceSpec poiSpec = new DataSourceSpec("score_pois", "POIs", "ODbL", null, "Pune");
		String poiJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "id": "poi-r1",
				      "properties": { "name": "Deccan Police Station", "category": "POLICE_STATION" },
				      "geometry": { "type": "Point", "coordinates": [73.8475, 18.5305] }
				    }
				  ]
				}
				""";
		importService.importEmergencyPoisFromGeoJson(
				new ByteArrayInputStream(poiJson.getBytes(StandardCharsets.UTF_8)), poiSpec, "pune");

		// Route 0: faster, no mapped safety features (located at 18.500, 73.800)
		RawRouteCandidate route0 = new RawRouteCandidate(
				0, TravelMode.WALKING, 900.0, 600.0,
				List.of(new CoordinatePoint(18.5000, 73.8000), new CoordinatePoint(18.5010, 73.8010)),
				List.of("Unmapped Alley"));

		// Route 1: slightly longer, well-mapped safety features
		RawRouteCandidate route1 = new RawRouteCandidate(
				1, TravelMode.WALKING, 1100.0, 780.0,
				List.of(new CoordinatePoint(18.5300, 73.8470), new CoordinatePoint(18.5310, 73.8480)),
				List.of("JM Road"));

		when(routingProvider.providerName()).thenReturn("OSRM");
		when(routingProvider.calculateRoutes(any())).thenReturn(List.of(route0, route1));

		String body = """
				{
				  "originLatitude": 18.5300,
				  "originLongitude": 73.8470,
				  "destinationLatitude": 18.5310,
				  "destinationLongitude": 73.8480,
				  "travelMode": "WALKING"
				}
				""";

		mockMvc.perform(post("/api/routes/compare")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.disclaimer", containsString("do not guarantee")))
				.andExpect(jsonPath("$.fastestRoute.routeIndex").value(0))
				.andExpect(jsonPath("$.fastestRoute.confidence").value("INSUFFICIENT_DATA"))
				.andExpect(jsonPath("$.safestRoute.routeIndex").value(1))
				.andExpect(jsonPath("$.safestRoute.confidence").value("MEDIUM"))
				.andExpect(jsonPath("$.safestRoute.factors.crimeRisk").value(nullValue()))
				.andExpect(jsonPath("$.safestRoute.missingDataNotices", hasItem(containsString("Crime-risk"))))
				.andExpect(jsonPath("$.allRoutes", hasSize(2)));
	}

	@Test
	void rerouteEndpointRecalculatesRoutesFromLivePosition() throws Exception {
		RawRouteCandidate rerouted = new RawRouteCandidate(
				0, TravelMode.WALKING, 650.0, 480.0,
				List.of(new CoordinatePoint(18.5305, 73.8473), new CoordinatePoint(18.5310, 73.8480)),
				List.of("JM Road"));

		when(routingProvider.providerName()).thenReturn("OpenRouteService");
		when(routingProvider.rerouteFromPosition(eq(18.5305), eq(73.8473), any()))
				.thenReturn(List.of(rerouted));

		String body = """
				{
				  "currentLatitude": 18.5305,
				  "currentLongitude": 73.8473,
				  "destinationLatitude": 18.5310,
				  "destinationLongitude": 73.8480,
				  "travelMode": "WALKING"
				}
				""";

		mockMvc.perform(post("/api/routes/reroute")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.provider").value("OpenRouteService"))
				.andExpect(jsonPath("$.fastestRoute.distanceMeters").value(650.0))
				.andExpect(jsonPath("$.allRoutes", hasSize(1)));

		// Invalid coordinates must return 400 Bad Request
		mockMvc.perform(post("/api/routes/reroute")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "currentLatitude": 95.0,
								  "currentLongitude": 73.8473,
								  "destinationLatitude": 18.5310,
								  "destinationLongitude": 73.8480
								}
								"""))
				.andExpect(status().isBadRequest());
	}
}
