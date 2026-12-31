package com.safora.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.client.NominatimGeocodingClient;
import com.safora.api.dto.GeocodingResult;
import com.safora.api.importer.DataSourceSpec;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.EmergencyPoiRepository;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DestinationSearchIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private NominatimGeocodingClient geocodingClient;

	@Autowired
	private GeospatialImportService importService;

	@Autowired
	private EmergencyPoiRepository emergencyPoiRepository;

	@Autowired
	private DataSourceRepository dataSourceRepository;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		emergencyPoiRepository.deleteAll();
		dataSourceRepository.deleteAll();
	}

	@Test
	void geocodeFallsBackToCorrectedPuneLocalityOnTypo() throws Exception {
		when(geocodingClient.search(eq("Hinjwdi"), anyInt())).thenReturn(List.of());
		when(geocodingClient.search(eq("Hinjewadi, Pune"), anyInt())).thenReturn(List.of(
				new GeocodingResult("Hinjewadi, Pune, Maharashtra", 18.5913, 73.7389, "suburb")));

		mockMvc.perform(get("/api/geospatial/geocode").param("query", "Hinjwdi"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].displayName", containsString("Hinjewadi")));
	}

	@Test
	void geocodeFallsBackToLocalPostGisPlacesWhenNominatimHasNoMatches() throws Exception {
		DataSourceSpec spec = new DataSourceSpec("poi_search_test", "Search Test POIs", "ODbL", null, "Pune");
		String geoJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "id": "poi-s-1",
				      "geometry": { "type": "Point", "coordinates": [73.8419, 18.5158] },
				      "properties": { "name": "Sahyadri Hospital Deccan", "category": "HOSPITAL" }
				    }
				  ]
				}
				""";
		importService.importEmergencyPoisFromGeoJson(
				new ByteArrayInputStream(geoJson.getBytes(StandardCharsets.UTF_8)), spec, "pune");

		when(geocodingClient.search(eq("Sahydri Hospitl"), anyInt())).thenReturn(List.of());

		mockMvc.perform(get("/api/geospatial/geocode").param("query", "Sahydri Hospitl"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].displayName", containsString("Sahyadri Hospital Deccan")));
	}
}
