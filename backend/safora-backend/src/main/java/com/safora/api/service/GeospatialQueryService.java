package com.safora.api.service;

import com.safora.api.config.RegionProperties;
import com.safora.api.dto.EmergencyPoiResponse;
import com.safora.api.dto.RoadSegmentResponse;
import com.safora.api.dto.RoadSegmentResponse.CoordinatePoint;
import com.safora.api.dto.StreetlightResponse;
import com.safora.api.model.EmergencyCategory;
import com.safora.api.model.EmergencyPoi;
import com.safora.api.model.RoadSegment;
import com.safora.api.model.Streetlight;
import com.safora.api.repository.EmergencyPoiRepository;
import com.safora.api.repository.RoadSegmentRepository;
import com.safora.api.repository.StreetlightRepository;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only spatial query service for streetlights, emergency POIs, and road segments.
 */
@Service
@Transactional(readOnly = true)
public class GeospatialQueryService {

	private final StreetlightRepository streetlightRepository;
	private final EmergencyPoiRepository emergencyPoiRepository;
	private final RoadSegmentRepository roadSegmentRepository;
	private final RegionProperties regionProperties;

	public GeospatialQueryService(
			StreetlightRepository streetlightRepository,
			EmergencyPoiRepository emergencyPoiRepository,
			RoadSegmentRepository roadSegmentRepository,
			RegionProperties regionProperties) {
		this.streetlightRepository = streetlightRepository;
		this.emergencyPoiRepository = emergencyPoiRepository;
		this.roadSegmentRepository = roadSegmentRepository;
		this.regionProperties = regionProperties;
	}

	public List<StreetlightResponse> findNearbyStreetlights(
			double latitude,
			double longitude,
			double radiusMeters,
			String cityCode) {
		String resolvedCity = resolveCityCode(cityCode);
		return streetlightRepository.findWithinRadiusMeters(resolvedCity, latitude, longitude, radiusMeters)
				.stream()
				.map(this::toStreetlightResponse)
				.toList();
	}

	public List<EmergencyPoiResponse> findNearbyEmergencyPois(
			double latitude,
			double longitude,
			double radiusMeters,
			EmergencyCategory category,
			String cityCode) {
		String resolvedCity = resolveCityCode(cityCode);
		String categoryName = category == null ? null : category.name();
		return emergencyPoiRepository.findWithinRadiusMeters(resolvedCity, latitude, longitude, radiusMeters, categoryName)
				.stream()
				.map(this::toEmergencyPoiResponse)
				.toList();
	}

	public List<RoadSegmentResponse> findRoadSegmentsInBoundingBox(
			double minLatitude,
			double maxLatitude,
			double minLongitude,
			double maxLongitude,
			String cityCode) {
		if (minLatitude >= maxLatitude || minLongitude >= maxLongitude) {
			throw new IllegalArgumentException("Bounding box min coordinates must be less than max coordinates");
		}
		String resolvedCity = resolveCityCode(cityCode);
		return roadSegmentRepository.findWithinBoundingBox(
						resolvedCity, minLatitude, maxLatitude, minLongitude, maxLongitude)
				.stream()
				.map(this::toRoadSegmentResponse)
				.toList();
	}

	private String resolveCityCode(String cityCode) {
		if (cityCode == null || cityCode.isBlank()) {
			return regionProperties.defaultCityCode();
		}
		return cityCode.trim().toLowerCase();
	}

	private StreetlightResponse toStreetlightResponse(Streetlight s) {
		return new StreetlightResponse(
				s.getId(),
				s.getCityCode(),
				s.getDataSource().getCode(),
				s.getExternalSourceId(),
				s.getVerificationStatus(),
				s.getOperationalStatus(),
				s.getLampType(),
				s.getCoordinates().getY(),
				s.getCoordinates().getX(),
				s.getSourceUpdatedAt());
	}

	private EmergencyPoiResponse toEmergencyPoiResponse(EmergencyPoi poi) {
		return new EmergencyPoiResponse(
				poi.getId(),
				poi.getCityCode(),
				poi.getDataSource().getCode(),
				poi.getExternalSourceId(),
				poi.getVerificationStatus(),
				poi.getName(),
				poi.getCategory(),
				poi.getPhone(),
				poi.getAddress(),
				poi.getCoordinates().getY(),
				poi.getCoordinates().getX(),
				poi.getSourceUpdatedAt());
	}

	private RoadSegmentResponse toRoadSegmentResponse(RoadSegment segment) {
		List<CoordinatePoint> points = Arrays.stream(segment.getGeometry().getCoordinates())
				.map(c -> new CoordinatePoint(c.y, c.x))
				.toList();
		return new RoadSegmentResponse(
				segment.getId(),
				segment.getCityCode(),
				segment.getDataSource().getCode(),
				segment.getExternalSourceId(),
				segment.getVerificationStatus(),
				segment.getName(),
				segment.getHighwayType(),
				segment.getLitStatus(),
				segment.getOneWay(),
				points,
				segment.getSourceUpdatedAt());
	}
}
