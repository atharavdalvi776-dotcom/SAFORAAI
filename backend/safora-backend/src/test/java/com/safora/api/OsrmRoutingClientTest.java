package com.safora.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.safora.api.config.RoutingProperties;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.exception.RoutingServiceException;
import com.safora.api.model.TravelMode;
import com.safora.api.routing.OsrmRoutingClient;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

class OsrmRoutingClientTest {

	private MockRestServiceServer mockServer;
	private OsrmRoutingClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		mockServer = MockRestServiceServer.bindTo(builder).build();
		RoutingProperties props = new RoutingProperties(
				"http://localhost:5000", 2000, 3000, 30.0, List.of("WALKING", "DRIVING"));
		client = new OsrmRoutingClient(builder, props, new ObjectMapper());
	}

	@Test
	void parsesMultipleRoutesFromOsrmResponse() {
		String osrmJson = """
				{
				  "code": "Ok",
				  "routes": [
				    {
				      "distance": 1250.5,
				      "duration": 900.0,
				      "geometry": {
				        "type": "LineString",
				        "coordinates": [[73.8410, 18.5150], [73.8475, 18.5308]]
				      },
				      "legs": [
				        { "steps": [ { "name": "Fergusson College Road" } ] }
				      ]
				    },
				    {
				      "distance": 1420.0,
				      "duration": 1020.0,
				      "geometry": {
				        "type": "LineString",
				        "coordinates": [[73.8410, 18.5150], [73.8440, 18.5220], [73.8475, 18.5308]]
				      },
				      "legs": [
				        { "steps": [ { "name": "Jangli Maharaj Road" } ] }
				      ]
				    }
				  ]
				}
				""";

		mockServer.expect(requestTo("http://localhost:5000/route/v1/foot/73.841000,18.515000;73.847500,18.530800?alternatives=true&geometries=geojson&overview=full&steps=true"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withSuccess(osrmJson, MediaType.APPLICATION_JSON));

		RouteCalculationRequest req = new RouteCalculationRequest(
				18.5150, 73.8410, 18.5308, 73.8475, TravelMode.WALKING, true, "pune");

		List<RawRouteCandidate> routes = client.calculateRoutes(req);
		assertEquals(2, routes.size());
		assertEquals(1250.5, routes.get(0).distanceMeters());
		assertEquals(List.of("Fergusson College Road"), routes.get(0).streetNames());
		assertEquals(3, routes.get(1).geometry().size());
		mockServer.verify();
	}

	@Test
	void throwsRoutingServiceExceptionOnOsrmFailure() {
		mockServer.expect(requestTo("http://localhost:5000/route/v1/foot/73.841000,18.515000;73.847500,18.530800?alternatives=true&geometries=geojson&overview=full&steps=true"))
				.andRespond(withServerError());

		RouteCalculationRequest req = new RouteCalculationRequest(
				18.5150, 73.8410, 18.5308, 73.8475, TravelMode.WALKING, true, "pune");

		assertThrows(RoutingServiceException.class, () -> client.calculateRoutes(req));
	}
}
