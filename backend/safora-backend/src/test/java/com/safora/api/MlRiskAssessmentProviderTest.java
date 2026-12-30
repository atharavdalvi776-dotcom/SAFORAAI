package com.safora.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.safora.api.config.MlServiceProperties;
import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.model.TravelMode;
import com.safora.api.routing.RoutingProvider.RawRouteCandidate;
import com.safora.api.safety.MlRiskAssessmentProvider;
import com.safora.api.safety.RiskAssessmentProvider.RiskAssessment;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

class MlRiskAssessmentProviderTest {

	private final RawRouteCandidate sampleRoute = new RawRouteCandidate(
			0,
			TravelMode.WALKING,
			1000.0,
			720.0,
			List.of(new CoordinatePoint(18.5204, 73.8567), new CoordinatePoint(18.5250, 73.8600)),
			List.of("MG Road"));

	@Test
	void returnsUnavailableWhenDisabled() {
		MlServiceProperties props = new MlServiceProperties(false, "http://localhost:8000", 1000, 1000);
		MlRiskAssessmentProvider provider = new MlRiskAssessmentProvider(RestClient.builder(), props, new ObjectMapper());

		RiskAssessment result = provider.assessRoute("pune", sampleRoute, List.of(), 5);
		assertFalse(result.available());
		assertNull(result.safetyContributionScore());
	}

	@Test
	void handlesUntrainedAndPredictedResponsesFromFastApi() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		MlServiceProperties props = new MlServiceProperties(true, "http://localhost:8000", 1000, 1000);
		MlRiskAssessmentProvider provider = new MlRiskAssessmentProvider(builder, props, new ObjectMapper());

		server.expect(requestTo("http://localhost:8000/predict-risk"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withSuccess("""
						{
						  "prediction_available": false,
						  "status": "MODEL_NOT_TRAINED",
						  "risk_score": null,
						  "safety_contribution_score": null,
						  "model_version": "untrained-baseline",
						  "note": "No verified crime-risk model has been trained yet."
						}
						""", MediaType.APPLICATION_JSON));

		RiskAssessment untrained = provider.assessRoute("pune", sampleRoute, List.of(), 5);
		assertFalse(untrained.available());
		assertNull(untrained.safetyContributionScore());

		server.reset();
		server.expect(requestTo("http://localhost:8000/predict-risk"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withSuccess("""
						{
						  "prediction_available": true,
						  "status": "PREDICTED",
						  "risk_score": 22.5,
						  "safety_contribution_score": 78,
						  "model_version": "v1.0.0",
						  "note": "ML risk inference completed."
						}
						""", MediaType.APPLICATION_JSON));

		RiskAssessment predicted = provider.assessRoute("pune", sampleRoute, List.of(), 5);
		assertTrue(predicted.available());
		assertEquals(78, predicted.safetyContributionScore());
		assertEquals("v1.0.0", predicted.modelVersion());
		server.verify();
	}
}
