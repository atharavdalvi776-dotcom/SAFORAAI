package com.safora.api;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.model.Location;
import com.safora.api.repository.LocationRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class LocationIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private LocationRepository locationRepository;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		locationRepository.deleteAll();
	}

	@Test
	void createAndRetrieveLocationWithPostGis() throws Exception {
		String requestJson = """
				{
				  "name": "Shivajinagar Reference Point",
				  "latitude": 18.5308,
				  "longitude": 73.8475
				}
				""";

		MvcResult createResult = mockMvc.perform(post("/api/locations")
						.contentType(MediaType.APPLICATION_JSON)
						.content(requestJson))
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.name").value("Shivajinagar Reference Point"))
				.andExpect(jsonPath("$.cityCode").value("pune"))
				.andExpect(jsonPath("$.latitude").value(18.5308))
				.andExpect(jsonPath("$.longitude").value(73.8475))
				.andExpect(jsonPath("$.createdAt").isNotEmpty())
				.andExpect(jsonPath("$.updatedAt").isNotEmpty())
				.andReturn();

		String locationHeader = createResult.getResponse().getHeader("Location");
		String id = locationHeader.substring(locationHeader.lastIndexOf('/') + 1);

		mockMvc.perform(get("/api/locations"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].name").value("Shivajinagar Reference Point"));

		mockMvc.perform(get("/api/locations/" + id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(Long.parseLong(id)))
				.andExpect(jsonPath("$.name").value("Shivajinagar Reference Point"));

		// Verify PostGIS ST_DWithin spatial query works against the geography(Point, 4326) column
		List<Location> nearby = locationRepository.findWithinRadiusMeters(18.5310, 73.8478, 500.0);
		assertEquals(1, nearby.size());
		assertEquals("Shivajinagar Reference Point", nearby.get(0).getName());
	}

	@Test
	void createLocationRejectsInvalidInput() throws Exception {
		String invalidJson = """
				{
				  "name": "",
				  "latitude": 95.0,
				  "longitude": 200.0
				}
				""";

		mockMvc.perform(post("/api/locations")
						.contentType(MediaType.APPLICATION_JSON)
						.content(invalidJson))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.latitude").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.longitude").isNotEmpty());
	}

	@Test
	void getUnknownLocationReturnsNotFound() throws Exception {
		mockMvc.perform(get("/api/locations/999999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void updatingLocationAdvancesUpdatedAtTimestamp() throws Exception {
		String requestJson = """
				{
				  "name": "Deccan Gymkhana",
				  "latitude": 18.5158,
				  "longitude": 73.8419
				}
				""";

		MvcResult createResult = mockMvc.perform(post("/api/locations")
						.contentType(MediaType.APPLICATION_JSON)
						.content(requestJson))
				.andExpect(status().isCreated())
				.andReturn();

		String locationHeader = createResult.getResponse().getHeader("Location");
		Long id = Long.parseLong(locationHeader.substring(locationHeader.lastIndexOf('/') + 1));

		Location created = locationRepository.findById(id).orElseThrow();
		Thread.sleep(20);
		created.setName("Deccan Gymkhana Updated");
		Location updated = locationRepository.saveAndFlush(created);

		assertEquals(created.getCreatedAt(), updated.getCreatedAt());
		assertTrue(updated.getUpdatedAt().isAfter(created.getCreatedAt()));
	}
}
