package com.safora.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import com.safora.api.config.OpenRouteServiceProperties;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.exception.RoutingServiceException;
import com.safora.api.model.TravelMode;
import com.safora.api.routing.OpenRouteServiceClient;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

class OpenRouteServiceClientTest {

	private MockRestServiceServer mockServer;
	private OpenRouteServiceClient client;

	private final RouteCalculationRequest sampleRequest = new RouteCalculationRequest(
			18.5150, 73.8410, 18.5308, 73.8475, TravelMode.WALKING, true, "pune");

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		mockServer = MockRestServiceServer.bindTo(builder).build();
		OpenRouteServiceProperties props = new OpenRouteServiceProperties(
				"https://api.heigit.org", "test-ors-key", 3000, 5000);
		client = new OpenRouteServiceClient(builder, props, new ObjectMapper());
	}

	@Test
	void throwsMeaningfulErrorWhenApiKeyMissing() {
		OpenRouteServiceProperties props = new OpenRouteServiceProperties(
				"https://api.heigit.org", "", 3000, 5000);
		OpenRouteServiceClient unconfigured = new OpenRouteServiceClient(
				RestClient.builder(), props, new ObjectMapper());

		RoutingServiceException ex = assertThrows(
				RoutingServiceException.class,
				() -> unconfigured.calculateRoutes(sampleRequest));
		assertTrue(ex.getMessage().contains("OPENROUTESERVICE_API_KEY"));
	}

	@Test
	void parsesMultipleGeoJsonRoutesAndSendsAuthorizationHeader() {
		String orsGeoJson = """
				{
				  "type": "FeatureCollection",
				  "features": [
				    {
				      "type": "Feature",
				      "properties": {
				        "summary": { "distance": 1340.2, "duration": 960.5 },
				        "segments": [
				          { "steps": [ { "name": "Fergusson College Road" }, { "name": "-" } ] }
				        ]
				      },
				      "geometry": {
				        "type": "LineString",
				        "coordinates": [[73.8410, 18.5150], [73.8475, 18.5308]]
				      }
				    },
				    {
				      "type": "Feature",
				      "properties": {
				        "summary": { "distance": 1510.0, "duration": 1080.0 },
				        "segments": [
				          { "steps": [ { "name": "Jangli Maharaj Road" } ] }
				        ]
				      },
				      "geometry": {
				        "type": "LineString",
				        "coordinates": [[73.8410, 18.5150], [73.8440, 18.5220], [73.8475, 18.5308]]
				      }
				    }
				  ]
				}
				""";

		mockServer.expect(requestTo("https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header(HttpHeaders.AUTHORIZATION, "test-ors-key"))
				.andRespond(withSuccess(orsGeoJson, MediaType.APPLICATION_JSON));

		List<RawRouteCandidate> routes = client.calculateRoutes(sampleRequest);
		assertEquals("OpenRouteService", client.providerName());
		assertEquals(2, routes.size());
		assertEquals(1340.2, routes.get(0).distanceMeters());
		assertEquals(960.5, routes.get(0).durationSeconds());
		assertEquals(List.of("Fergusson College Road"), routes.get(0).streetNames());
		assertEquals(18.5150, routes.get(0).geometry().get(0).latitude());
		assertEquals(73.8410, routes.get(0).geometry().get(0).longitude());
		assertEquals(3, routes.get(1).geometry().size());
		mockServer.verify();
	}

	@Test
	void handlesAuthRateLimitBadRequestAndServerErrors() {
		mockServer.expect(requestTo("https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson"))
				.andRespond(withStatus(HttpStatus.UNAUTHORIZED));
		RoutingServiceException authEx = assertThrows(
				RoutingServiceException.class, () -> client.calculateRoutes(sampleRequest));
		assertTrue(authEx.getMessage().contains("authentication failed"));

		mockServer.reset();
		mockServer.expect(requestTo("https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson"))
				.andRespond(withTooManyRequests());
		RoutingServiceException rateEx = assertThrows(
				RoutingServiceException.class, () -> client.calculateRoutes(sampleRequest));
		assertTrue(rateEx.getMessage().contains("rate limit"));

		mockServer.reset();
		mockServer.expect(requestTo("https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson"))
				.andRespond(withBadRequest());
		RoutingServiceException badEx = assertThrows(
				RoutingServiceException.class, () -> client.calculateRoutes(sampleRequest));
		assertTrue(badEx.getMessage().contains("No valid route"));

		mockServer.reset();
		mockServer.expect(requestTo("https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson"))
				.andRespond(withServerError());
		RoutingServiceException srvEx = assertThrows(
				RoutingServiceException.class, () -> client.calculateRoutes(sampleRequest));
		assertTrue(srvEx.getMessage().contains("temporarily unavailable"));

		mockServer.reset();
		mockServer.expect(requestTo("https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson"))
				.andRespond(withSuccess("{\"type\":\"FeatureCollection\",\"features\":[]}", MediaType.APPLICATION_JSON));
		RoutingServiceException emptyEx = assertThrows(
				RoutingServiceException.class, () -> client.calculateRoutes(sampleRequest));
		assertTrue(emptyEx.getMessage().contains("no candidate routes"));
	}
}
