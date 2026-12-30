package com.safora.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.safora.api.repository.JourneyRepository;
import com.safora.api.repository.RefreshTokenRepository;
import com.safora.api.repository.SosEventRepository;
import com.safora.api.repository.TrustedContactRepository;
import com.safora.api.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class AuthAndSafetyCircleIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private TrustedContactRepository trustedContactRepository;

	@Autowired
	private JourneyRepository journeyRepository;

	@Autowired
	private SosEventRepository sosEventRepository;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		sosEventRepository.deleteAll();
		journeyRepository.deleteAll();
		trustedContactRepository.deleteAll();
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void unauthenticatedProfileRequestReturnsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void fullAuthRefreshTrustedContactsJourneyAndSosFlow() throws Exception {
		// 1. Register
		MvcResult regResult = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "fullName": "Aarav Sharma",
								  "email": "aarav@example.com",
								  "password": "StrongPassword123",
								  "phone": "+919876543210"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andExpect(jsonPath("$.user.preferredCityCode").value("pune"))
				.andReturn();

		JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
		String accessToken = regJson.get("accessToken").asString();
		String refreshToken = regJson.get("refreshToken").asString();

		// 2. Get & update profile
		mockMvc.perform(get("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("aarav@example.com"));

		mockMvc.perform(put("/api/users/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "fullName": "Aarav S.",
								  "phone": "+919876543211",
								  "preferredCityCode": "pune"
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fullName").value("Aarav S."));

		// 3. Refresh token rotation & old-token rejection
		mockMvc.perform(post("/api/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"refreshToken\":\"" + refreshToken + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty());

		mockMvc.perform(post("/api/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"refreshToken\":\"" + refreshToken + "\"}"))
				.andExpect(status().isBadRequest());

		// 4. Trusted contacts
		MvcResult contactResult = mockMvc.perform(post("/api/trusted-contacts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Meera Sharma",
								  "phone": "+919800000001",
								  "email": "meera@example.com",
								  "relationship": "Sister"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn();
		long contactId = objectMapper.readTree(contactResult.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(get("/api/trusted-contacts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)));

		// 5. Journey sharing requires explicit consent
		mockMvc.perform(post("/api/journeys/start")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "originLatitude": 18.5204,
								  "originLongitude": 73.8567,
								  "destinationLatitude": 18.5679,
								  "destinationLongitude": 73.9143,
								  "consentGiven": false
								}
								"""))
				.andExpect(status().isBadRequest());

		MvcResult journeyResult = mockMvc.perform(post("/api/journeys/start")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "originLatitude": 18.5204,
								  "originLongitude": 73.8567,
								  "destinationLatitude": 18.5679,
								  "destinationLongitude": 73.9143,
								  "consentGiven": true
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("ACTIVE"))
				.andReturn();

		JsonNode journeyJson = objectMapper.readTree(journeyResult.getResponse().getContentAsString());
		long journeyId = journeyJson.get("id").asLong();
		String shareCode = journeyJson.get("shareCode").asString();

		mockMvc.perform(post("/api/journeys/" + journeyId + "/location")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"latitude\": 18.5350, \"longitude\": 73.8800}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentLatitude").value(18.5350));

		mockMvc.perform(get("/api/journeys/shared/" + shareCode))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentLatitude").value(18.5350));

		mockMvc.perform(post("/api/journeys/" + journeyId + "/complete")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("COMPLETED"));

		// 6. SOS requires deliberate confirmation
		mockMvc.perform(post("/api/sos/trigger")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "latitude": 18.5350,
								  "longitude": 73.8800,
								  "confirmed": false
								}
								"""))
				.andExpect(status().isBadRequest());

		MvcResult sosResult = mockMvc.perform(post("/api/sos/trigger")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "latitude": 18.5350,
								  "longitude": 73.8800,
								  "note": "Need assistance",
								  "confirmed": true
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("ACTIVE"))
				.andExpect(jsonPath("$.deliveryStatus").value("RECORDED_PENDING_DISPATCH"))
				.andExpect(jsonPath("$.trustedContactsCount").value(1))
				.andReturn();

		long sosId = objectMapper.readTree(sosResult.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(post("/api/sos/" + sosId + "/resolve")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("RESOLVED"));

		mockMvc.perform(get("/api/sos/history")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)));

		mockMvc.perform(delete("/api/trusted-contacts/" + contactId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isNoContent());
	}
}
