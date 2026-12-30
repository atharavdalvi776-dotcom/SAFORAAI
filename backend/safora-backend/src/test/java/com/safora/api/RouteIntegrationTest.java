package com.safora.api;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.exception.RoutingServiceException;
import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.model.TravelMode;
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
class RouteIntegrationTest {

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

	@BeforeEach
	@AfterEach
	void cleanUp() {
		streetlightRepository.deleteAll();
		roadSegmentRepository.deleteAll();
		emergencyPoiRepository.deleteAll();
		dataSourceRepository.deleteAll();
	}

	@Test
	void calculateRoutesEnrichesWithPostGisCorridorCounts() throws Exception {
		DataSourceSpec slSpec = new DataSourceSpec("route_test_sl", "SL", "ODbL", null, "Pune");
		String slCsv = """
				external_source_id,latitude,longitude,operational_status
				sl-corridor-1,18.5155,73.8415,OPERATIONAL
				""";
		importService.importStreetlightsFromCsv(
				new ByteArrayInputStream(slCsv.getBytes(StandardCharsets.UTF_8)), slSpec, "pune");

		when(routingProvider.providerName()).thenReturn("OSRM");
		when(routingProvider.calculateRoutes(any())).thenReturn(List.of(
				new RawRouteCandidate(
						0,
						TravelMode.WALKING,
						1200.0,
						860.0,
						List.of(
								new CoordinatePoint(18.5150, 73.8410),
								new CoordinatePoint(18.5160, 73.8420)),
						List.of("FC Road"))));

		String body = """
				{
				  "originLatitude": 18.5150,
				  "originLongitude": 73.8410,
				  "destinationLatitude": 18.5160,
				  "destinationLongitude": 73.8420,
				  "travelMode": "WALKING",
				  "alternatives": true
				}
				""";

		mockMvc.perform(post("/api/routes/calculate")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cityCode").value("pune"))
				.andExpect(jsonPath("$.provider").value("OSRM"))
				.andExpect(jsonPath("$.routes", hasSize(1)))
				.andExpect(jsonPath("$.routes[0].distanceMeters").value(1200.0))
				.andExpect(jsonPath("$.routes[0].nearbyStreetlightsCount").value(1));
	}

	@Test
	void returnsServiceUnavailableWhenRoutingEngineFails() throws Exception {
		when(routingProvider.calculateRoutes(any()))
				.thenThrow(new RoutingServiceException("OSRM unreachable"));

		String body = """
				{
				  "originLatitude": 18.5150,
				  "originLongitude": 73.8410,
				  "destinationLatitude": 18.5160,
				  "destinationLongitude": 73.8420
				}
				""";

		mockMvc.perform(post("/api/routes/calculate")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.status").value(503));
	}
}
