package com.safora.api;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.importer.ImportSummary;
import com.safora.api.model.TravelMode;
import com.safora.api.repository.CrimeRecordRepository;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.RefreshTokenRepository;
import com.safora.api.repository.UserRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class CrimeRecordIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@MockitoBean
	private RoutingProvider routingProvider;

	@Autowired
	private GeospatialImportService importService;

	@Autowired
	private CrimeRecordRepository crimeRecordRepository;

	@Autowired
	private DataSourceRepository dataSourceRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private UserRepository userRepository;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		crimeRecordRepository.deleteAll();
		dataSourceRepository.deleteAll();
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void csvAndGeoJsonImportDeduplicatesAndScoresRoutes() throws Exception {
		DataSourceSpec spec = new DataSourceSpec("crime_test_src", "Test Crime Data", "CC-BY-4.0", null, "Pune");
		String csv = """
				external_source_id,latitude,longitude,crime_category,severity_weight,locality,verification_status
				cr-1,18.5305,73.8475,ROBBERY,5,Shivajinagar,VERIFIED
				cr-2,18.5308,73.8478,ASSAULT,4,Shivajinagar,VERIFIED
				cr-bad,999.0,73.8478,THEFT,2,Invalid,UNVERIFIED
				""";

		ImportSummary first = importService.importCrimeRecordsFromCsv(
				new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), spec, "pune");
		assertEquals(2, first.inserted());
		assertEquals(0, first.updated());
		assertEquals(1, first.skipped());

		// Re-importing same external IDs updates without creating duplicates
		ImportSummary second = importService.importCrimeRecordsFromCsv(
				new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), spec, "pune");
		assertEquals(0, second.inserted());
		assertEquals(2, second.updated());
		assertEquals(2, crimeRecordRepository.countByCityCode("pune"));

		// GeoJSON import
		String geoJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "id": "cr-geo-1",
				      "geometry": { "type": "Point", "coordinates": [73.8480, 18.5310] },
				      "properties": { "crime_category": "THEFT", "severity_weight": "3", "locality": "Shivajinagar" }
				    }
				  ]
				}
				""";
		ImportSummary geoSummary = importService.importCrimeRecordsFromGeoJson(
				new ByteArrayInputStream(geoJson.getBytes(StandardCharsets.UTF_8)), spec, "pune");
		assertEquals(1, geoSummary.inserted());
		assertEquals(3, crimeRecordRepository.countByCityCode("pune"));

		// Route 0 passes through 18.5305,73.8475 (near 3 crime records); Route 1 is ~2km away (0 records)
		RawRouteCandidate highRiskRoute = new RawRouteCandidate(
				0, TravelMode.WALKING, 1000.0, 720.0,
				List.of(new CoordinatePoint(18.5300, 73.8470), new CoordinatePoint(18.5312, 73.8482)),
				List.of("Route Near Incidents"));
		RawRouteCandidate lowerRiskRoute = new RawRouteCandidate(
				1, TravelMode.WALKING, 1200.0, 860.0,
				List.of(new CoordinatePoint(18.5100, 73.8300), new CoordinatePoint(18.5120, 73.8320)),
				List.of("Alternative Corridor"));

		when(routingProvider.calculateRoutes(any()))
				.thenReturn(List.of(highRiskRoute, lowerRiskRoute));

		mockMvc.perform(post("/api/routes/compare")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "originLatitude": 18.5300,
								  "originLongitude": 73.8470,
								  "destinationLatitude": 18.5312,
								  "destinationLongitude": 73.8482,
								  "travelMode": "WALKING",
								  "alternatives": true,
								  "cityCode": "pune"
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allRoutes[0].factors.crimeRisk", lessThan(80)))
				.andExpect(jsonPath("$.allRoutes[1].factors.crimeRisk", greaterThan(90)));
	}

	@Test
	void adminCsvImportEndpointRequiresAuthAndImportsCrimeCsv() throws Exception {
		MockMultipartFile csvFile = new MockMultipartFile(
				"file",
				"pune-crime.csv",
				"text/csv",
				("external_source_id,latitude,longitude,crime_category,severity_weight,locality\n"
						+ "adm-1,18.5204,73.8567,THEFT,2,Deccan\n")
						.getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/api/admin/geospatial/import/crime-records/csv")
						.file(csvFile)
						.param("sourceCode", "admin_crime_csv")
						.param("sourceName", "Admin Crime CSV"))
				.andExpect(status().isUnauthorized());

		String regBody = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "fullName": "Admin User",
								  "email": "admin-import@safora.ai",
								  "password": "Password123!"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String token = objectMapper.readTree(regBody).get("accessToken").asText();

		mockMvc.perform(multipart("/api/admin/geospatial/import/crime-records/csv")
						.file(csvFile)
						.header("Authorization", "Bearer " + token)
						.param("sourceCode", "admin_crime_csv")
						.param("sourceName", "Admin Crime CSV")
						.param("cityCode", "pune"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.inserted").value(1));
	}
}
