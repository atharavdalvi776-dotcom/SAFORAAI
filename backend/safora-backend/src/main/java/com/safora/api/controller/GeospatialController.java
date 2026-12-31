package com.safora.api.controller;

import com.safora.api.dto.EmergencyPoiResponse;
import com.safora.api.dto.GeocodingResult;
import com.safora.api.dto.RoadSegmentResponse;
import com.safora.api.dto.StreetlightResponse;
import com.safora.api.model.EmergencyCategory;
import com.safora.api.service.DestinationSearchService;
import com.safora.api.service.GeospatialQueryService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only REST controller for querying Pune geospatial data.
 */
@Validated
@RestController
@RequestMapping("/api/geospatial")
public class GeospatialController {

	private final GeospatialQueryService geospatialQueryService;
	private final DestinationSearchService destinationSearchService;

	public GeospatialController(
			GeospatialQueryService geospatialQueryService,
			DestinationSearchService destinationSearchService) {
		this.geospatialQueryService = geospatialQueryService;
		this.destinationSearchService = destinationSearchService;
	}

	@GetMapping("/geocode")
	public ResponseEntity<List<GeocodingResult>> geocode(
			@RequestParam @NotBlank String query,
			@RequestParam(defaultValue = "5") int limit) {
		return ResponseEntity.ok(destinationSearchService.searchPlaces(query, limit));
	}

	@GetMapping("/streetlights/nearby")
	public ResponseEntity<List<StreetlightResponse>> findNearbyStreetlights(
			@RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
			@RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
			@RequestParam(defaultValue = "250") @Positive double radiusMeters,
			@RequestParam(required = false) String cityCode) {
		return ResponseEntity.ok(
				geospatialQueryService.findNearbyStreetlights(latitude, longitude, radiusMeters, cityCode));
	}

	@GetMapping("/emergency-pois/nearby")
	public ResponseEntity<List<EmergencyPoiResponse>> findNearbyEmergencyPois(
			@RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
			@RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
			@RequestParam(defaultValue = "2000") @Positive double radiusMeters,
			@RequestParam(required = false) EmergencyCategory category,
			@RequestParam(required = false) String cityCode) {
		return ResponseEntity.ok(
				geospatialQueryService.findNearbyEmergencyPois(latitude, longitude, radiusMeters, category, cityCode));
	}

	@GetMapping("/road-segments")
	public ResponseEntity<List<RoadSegmentResponse>> findRoadSegments(
			@RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double minLatitude,
			@RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double maxLatitude,
			@RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double minLongitude,
			@RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double maxLongitude,
			@RequestParam(required = false) String cityCode) {
		return ResponseEntity.ok(
				geospatialQueryService.findRoadSegmentsInBoundingBox(
						minLatitude, maxLatitude, minLongitude, maxLongitude, cityCode));
	}
}
