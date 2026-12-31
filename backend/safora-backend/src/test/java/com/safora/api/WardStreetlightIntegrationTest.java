package com.safora.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.model.TravelMode;
import com.safora.api.model.WardMappingStatus;
import com.safora.api.model.WardStreetlightStat;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.WardBoundaryRepository;
import com.safora.api.repository.WardStreetlightStatRepository;
import com.safora.api.routing.RoutingProvider;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(properties = "safora.geospatial.ward-bootstrap-enabled=true")
class WardStreetlightIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RoutingProvider routingProvider;

	@Autowired
	private WardBoundaryRepository wardBoundaryRepository;

	@Autowired
	private WardStreetlightStatRepository wardStreetlightStatRepository;

	@Autowired
	private DataSourceRepository dataSourceRepository;

	@AfterAll
	void cleanUp() {
		wardStreetlightStatRepository.deleteAll();
		wardBoundaryRepository.deleteAll();
		dataSourceRepository.deleteAll();
	}

	@Test
	void bootstrapImportsAll15WardsAndVerifiedCsvMappings() {
		assertEquals(15, wardBoundaryRepository.countByCityCode("pune"));
		assertEquals(15, wardStreetlightStatRepository.countByCityCode("pune"));

		List<WardStreetlightStat> stats =
				wardStreetlightStatRepository.findByCityCodeOrderByZoneNameAscCsvWardNameAsc("pune");
		long matched = stats.stream().filter(s -> s.getMappingStatus() == WardMappingStatus.MATCHED).count();
		long ambiguous = stats.stream().filter(s -> s.getMappingStatus() == WardMappingStatus.AMBIGUOUS).count();
		long unmatched = stats.stream().filter(s -> s.getMappingStatus() == WardMappingStatus.UNMATCHED).count();

		assertEquals(12, matched);
		assertEquals(2, ambiguous);
		assertEquals(1, unmatched);
	}

	@Test
	void compareRoutesUsesDistanceWeightedWardStreetlightEvidenceAcrossMultipleWards() throws Exception {
		// Route crossing Admin Ward 01 Aundh (18.559, 73.807) -> Admin Ward 02 Ghole Road (18.528, 73.842)
		RawRouteCandidate multiWardRoute = new RawRouteCandidate(
				0,
				TravelMode.WALKING,
				4500.0,
				3200.0,
				List.of(
						new CoordinatePoint(18.5590, 73.8070),
						new CoordinatePoint(18.5450, 73.8250),
						new CoordinatePoint(18.5280, 73.8420)),
				List.of("University Road", "FC Road"));

		when(routingProvider.calculateRoutes(any())).thenReturn(List.of(multiWardRoute));

		mockMvc.perform(post("/api/routes/compare")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "originLatitude": 18.5590,
								  "originLongitude": 73.8070,
								  "destinationLatitude": 18.5280,
								  "destinationLongitude": 73.8420,
								  "travelMode": "WALKING",
								  "alternatives": false,
								  "cityCode": "pune"
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.safestRoute.factors.streetlightCoverage", notNullValue()))
				.andExpect(jsonPath("$.safestRoute.classification", notNullValue()))
				.andExpect(jsonPath("$.safestRoute.explanation",
						hasItem(containsString("Ward streetlight evidence:"))));
	}
}
