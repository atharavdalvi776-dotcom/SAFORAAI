package com.safora.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import com.safora.api.client.EmergencyPoiSyncRunner;
import com.safora.api.client.GeospatialSyncRunner;
import com.safora.api.client.NominatimGeocodingClient;
import com.safora.api.client.OverpassSyncService;
import com.safora.api.config.ExternalApiProperties;
import com.safora.api.config.ExternalApiProperties.Nominatim;
import com.safora.api.config.ExternalApiProperties.Overpass;
import com.safora.api.config.ExternalApiProperties.Twilio;
import com.safora.api.config.RegionProperties;
import com.safora.api.dto.GeocodingResult;
import com.safora.api.importer.GeospatialImportService;
import com.safora.api.importer.ImportSummary;
import com.safora.api.model.EmergencyCategory;
import com.safora.api.model.EmergencyPoi;
import com.safora.api.model.LitStatus;
import com.safora.api.model.OperationalStatus;
import com.safora.api.model.RoadSegment;
import com.safora.api.model.SosDeliveryStatus;
import com.safora.api.model.SosEvent;
import com.safora.api.model.Streetlight;
import com.safora.api.model.TrustedContact;
import com.safora.api.model.User;
import com.safora.api.model.VerificationStatus;
import com.safora.api.repository.DataSourceRepository;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import com.safora.api.safety.TwilioSosNotificationDispatcher;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
class ExternalIntegrationsTest {

	@Autowired
	private RegionProperties regionProperties;

	@Autowired
	private GeospatialImportService importService;

	@Autowired
	private EmergencyPoiRepository emergencyPoiRepository;

	@Autowired
	private StreetlightRepository streetlightRepository;

	@Autowired
	private RoadSegmentRepository roadSegmentRepository;

	@Autowired
	private DataSourceRepository dataSourceRepository;

	@Autowired
	private ApplicationContext applicationContext;

	@BeforeEach
	@AfterEach
	void cleanUp() {
		streetlightRepository.deleteAll();
		roadSegmentRepository.deleteAll();
		emergencyPoiRepository.deleteAll();
		dataSourceRepository.deleteAll();
	}

	@Test
	void nominatimParsesPuneSearchResults() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties props = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));

		server.expect(requestTo(org.hamcrest.Matchers.containsString("/search?q=Baner")))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withSuccess("""
						[
						  {
						    "display_name": "Baner, Pune, Maharashtra, India",
						    "lat": "18.5590",
						    "lon": "73.7868",
						    "type": "suburb"
						  }
						]
						""", MediaType.APPLICATION_JSON));

		NominatimGeocodingClient client = new NominatimGeocodingClient(
				builder, props, regionProperties, new ObjectMapper());
		List<GeocodingResult> results = client.search("Baner", 5);
		assertEquals(1, results.size());
		assertEquals(18.5590, results.get(0).latitude());
		assertEquals(73.7868, results.get(0).longitude());
		// Second identical call is served from TTL cache without hitting MockRestServiceServer again
		List<GeocodingResult> cached = client.search("Baner", 5);
		assertEquals(1, cached.size());
		server.verify();
	}

	@Test
	void nominatimReturnsEmptyListOnServerError() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties props = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));

		server.expect(requestTo(org.hamcrest.Matchers.containsString("/search?q=Kothrud")))
				.andRespond(withServerError());

		NominatimGeocodingClient client = new NominatimGeocodingClient(
				builder, props, regionProperties, new ObjectMapper());
		assertEquals(0, client.search("Kothrud", 5).size());
		server.verify();
	}

	@Test
	void overpassSyncImportsNodeWayRelationAndDeduplicates() throws Exception {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties props = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));

		String overpassPayload = """
				{
				  "elements": [
				    {
				      "type": "node",
				      "id": 123,
				      "lat": 18.5308,
				      "lon": 73.8475,
				      "tags": {
				        "amenity": "police",
				        "name": "Shivajinagar Police Station"
				      }
				    },
				    {
				      "type": "way",
				      "id": 456,
				      "center": { "lat": 18.5250, "lon": 73.8450 },
				      "tags": {
				        "amenity": "hospital",
				        "name": "Sahyadri Hospital",
				        "phone": "+912067213000"
				      }
				    },
				    {
				      "type": "relation",
				      "id": 789,
				      "center": { "lat": 18.5150, "lon": 73.8550 },
				      "tags": {
				        "amenity": "fire_station",
				        "name": "Pune Fire Brigade"
				      }
				    },
				    {
				      "type": "way",
				      "id": 999,
				      "tags": {
				        "amenity": "clinic",
				        "name": "Missing Center Clinic"
				      }
				    }
				  ]
				}
				""";

		String expectedQuery = "[out:json][timeout:25];(nwr[\"amenity\"~\"police|hospital|clinic|fire_station\"](18.4000,73.6800,18.6800,74.0200););out center;";
		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header(HttpHeaders.CONTENT_TYPE,
						org.hamcrest.Matchers.containsString(MediaType.APPLICATION_FORM_URLENCODED_VALUE)))
				.andExpect(content().formDataContains(java.util.Map.of("data", expectedQuery)))
				.andRespond(withSuccess(overpassPayload, MediaType.APPLICATION_JSON));

		OverpassSyncService service = new OverpassSyncService(
				builder, props, regionProperties, importService, new ObjectMapper());
		ImportSummary first = service.syncEmergencyPoisForRegion();
		assertEquals(3, first.inserted());
		assertEquals(0, first.updated());
		assertEquals(1, first.skipped());
		assertEquals(3, emergencyPoiRepository.count());

		List<EmergencyPoi> stored = emergencyPoiRepository.findAll();
		assertTrue(stored.stream().anyMatch(p -> "osm-node-123".equals(p.getExternalSourceId())
				&& p.getCategory() == EmergencyCategory.POLICE_STATION
				&& p.getVerificationStatus() == VerificationStatus.UNVERIFIED));
		assertTrue(stored.stream().anyMatch(p -> "osm-way-456".equals(p.getExternalSourceId())
				&& p.getCategory() == EmergencyCategory.HOSPITAL
				&& Math.abs(p.getCoordinates().getY() - 18.5250) < 0.0001
				&& Math.abs(p.getCoordinates().getX() - 73.8450) < 0.0001));
		assertTrue(stored.stream().anyMatch(p -> "osm-relation-789".equals(p.getExternalSourceId())
				&& p.getCategory() == EmergencyCategory.FIRE_STATION));

		// Re-sync must update without creating duplicates
		server.reset();
		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withSuccess(overpassPayload, MediaType.APPLICATION_JSON));
		ImportSummary second = service.syncEmergencyPoisForRegion();
		assertEquals(0, second.inserted());
		assertEquals(3, second.updated());
		assertEquals(3, emergencyPoiRepository.count());
		server.verify();
	}

	@Test
	void overpassHandlesEmptyAndMalformedResponsesSafelyAndRunnerIsDisabledByDefault() throws Exception {
		assertFalse(applicationContext.containsBean("emergencyPoiSyncRunner"));
		assertEquals(0, applicationContext.getBeansOfType(EmergencyPoiSyncRunner.class).size());

		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties props = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));

		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withSuccess("", MediaType.APPLICATION_JSON));

		OverpassSyncService service = new OverpassSyncService(
				builder, props, regionProperties, importService, new ObjectMapper());
		ImportSummary emptySummary = service.syncEmergencyPoisForRegion();
		assertEquals(0, emptySummary.inserted());
		assertEquals(0, emptySummary.updated());

		server.reset();
		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withSuccess("{not-valid-json", MediaType.APPLICATION_JSON));
		ImportSummary malformedSummary = service.syncEmergencyPoisForRegion();
		assertEquals(0, malformedSummary.inserted());
		assertEquals(1, malformedSummary.skipped());
		server.verify();
	}

	@Test
	void twilioDispatcherRemainsPendingWhenDisabledAndDispatchesWhenEnabled() {
		User user = new User("Test User", "t@example.com", "hash", null, "pune");
		SosEvent event = new SosEvent(user, 18.5204, 73.8567, "Help");
		TrustedContact contact = new TrustedContact(user, "Meera", "+919800000001", null, "Sister");

		ExternalApiProperties disabledProps = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));
		TwilioSosNotificationDispatcher disabledDispatcher = new TwilioSosNotificationDispatcher(
				RestClient.builder(), disabledProps);
		assertEquals(SosDeliveryStatus.RECORDED_PENDING_DISPATCH,
				disabledDispatcher.dispatch(event, List.of(contact)));

		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties enabledProps = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(true, "https://api.twilio.com", "AC123", "token123", "+15005550006"));
		server.expect(requestTo("https://api.twilio.com/2010-04-01/Accounts/AC123/Messages.json"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

		TwilioSosNotificationDispatcher enabledDispatcher = new TwilioSosNotificationDispatcher(
				builder, enabledProps);
		assertEquals(SosDeliveryStatus.DISPATCHED_TO_CONTACTS,
				enabledDispatcher.dispatch(event, List.of(contact)));
		server.verify();

		// Failure scenario: Twilio returns 500 -> DELIVERY_FAILED
		server.reset();
		server.expect(requestTo("https://api.twilio.com/2010-04-01/Accounts/AC123/Messages.json"))
				.andRespond(withServerError());
		assertEquals(SosDeliveryStatus.DELIVERY_FAILED,
				enabledDispatcher.dispatch(event, List.of(contact)));
		server.verify();
	}

	@Test
	void overpassRetriesOnRateLimitAndSucceeds() throws Exception {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties props = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));

		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withTooManyRequests());
		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withSuccess("{\"elements\":[]}", MediaType.APPLICATION_JSON));

		OverpassSyncService service = new OverpassSyncService(
				builder, props, regionProperties, importService, new ObjectMapper());
		ImportSummary summary = service.syncEmergencyPoisForRegion();
		assertEquals(0, summary.inserted());
		server.verify();
	}

	@Test
	void overpassSyncImportsStreetlightsAndRoadSegmentsWithDeduplication() {
		assertEquals(0, applicationContext.getBeansOfType(GeospatialSyncRunner.class).size());

		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ExternalApiProperties props = new ExternalApiProperties(
				new Nominatim("https://nominatim.openstreetmap.org", "SaforaAI-Test"),
				new Overpass("https://overpass-api.de", "SaforaAI-Test"),
				new Twilio(false, "https://api.twilio.com", "", "", ""));

		String streetlightPayload = """
				{
				  "elements": [
				    {
				      "type": "node",
				      "id": 7001,
				      "lat": 18.5308,
				      "lon": 73.8475,
				      "tags": { "highway": "street_lamp", "lamp_type": "LED" }
				    }
				  ]
				}
				""";

		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withSuccess(streetlightPayload, MediaType.APPLICATION_JSON));

		OverpassSyncService service = new OverpassSyncService(
				builder, props, regionProperties, importService, new ObjectMapper());
		ImportSummary slSummary = service.syncStreetlightsForRegion();
		assertEquals(1, slSummary.inserted());
		List<Streetlight> lights = streetlightRepository.findAll();
		assertEquals(1, lights.size());
		assertEquals("osm-node-7001", lights.get(0).getExternalSourceId());
		assertEquals(OperationalStatus.UNKNOWN, lights.get(0).getOperationalStatus());
		assertEquals(VerificationStatus.UNVERIFIED, lights.get(0).getVerificationStatus());

		String roadPayload = """
				{
				  "elements": [
				    {
				      "type": "way",
				      "id": 8001,
				      "tags": { "highway": "primary", "name": "JM Road", "lit": "yes" },
				      "geometry": [
				        { "lat": 18.5200, "lon": 73.8450 },
				        { "lat": 18.5250, "lon": 73.8470 }
				      ]
				    }
				  ]
				}
				""";

		server.reset();
		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withSuccess(roadPayload, MediaType.APPLICATION_JSON));

		ImportSummary roadSummary = service.syncRoadSegmentsForRegion();
		assertEquals(1, roadSummary.inserted());
		List<RoadSegment> roads = roadSegmentRepository.findAll();
		assertEquals(1, roads.size());
		assertEquals("osm-way-8001", roads.get(0).getExternalSourceId());
		assertEquals(LitStatus.YES, roads.get(0).getLitStatus());

		// Re-sync deduplicates
		server.reset();
		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withSuccess(roadPayload, MediaType.APPLICATION_JSON));
		ImportSummary roadReimport = service.syncRoadSegmentsForRegion();
		assertEquals(0, roadReimport.inserted());
		assertEquals(1, roadReimport.updated());
		server.verify();
	}
}
