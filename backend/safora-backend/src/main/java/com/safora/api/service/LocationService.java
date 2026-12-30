package com.safora.api.service;

import com.safora.api.config.RegionProperties;
import com.safora.api.dto.CreateLocationRequest;
import com.safora.api.dto.LocationResponse;
import com.safora.api.exception.ResourceNotFoundException;
import com.safora.api.model.Location;
import com.safora.api.repository.LocationRepository;
import java.util.List;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for managing spatial {@link Location} records.
 */
@Service
@Transactional(readOnly = true)
public class LocationService {

	private static final Logger log = LoggerFactory.getLogger(LocationService.class);
	private static final GeometryFactory WGS84_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

	private final LocationRepository locationRepository;
	private final RegionProperties regionProperties;

	public LocationService(LocationRepository locationRepository, RegionProperties regionProperties) {
		this.locationRepository = locationRepository;
		this.regionProperties = regionProperties;
	}

	@Transactional
	public LocationResponse createLocation(CreateLocationRequest request) {
		String resolvedCityCode = resolveCityCode(request.cityCode());
		// JTS Coordinate uses (x = longitude, y = latitude) in WGS84 (SRID 4326)
		Point point = WGS84_FACTORY.createPoint(new Coordinate(request.longitude(), request.latitude()));
		point.setSRID(4326);

		Location saved = locationRepository.save(new Location(request.name().trim(), resolvedCityCode, point));
		log.info("location_created id={} city_code={} lat={} lng={}",
				saved.getId(), saved.getCityCode(), request.latitude(), request.longitude());
		return toResponse(saved);
	}

	public List<LocationResponse> getAllLocations() {
		return locationRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
				.stream()
				.map(this::toResponse)
				.toList();
	}

	public LocationResponse getLocationById(Long id) {
		Location location = locationRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Location not found with id: " + id));
		return toResponse(location);
	}

	private String resolveCityCode(String requestedCityCode) {
		if (requestedCityCode == null || requestedCityCode.isBlank()) {
			return regionProperties.defaultCityCode();
		}
		return requestedCityCode.trim().toLowerCase();
	}

	private LocationResponse toResponse(Location location) {
		Point point = location.getCoordinates();
		return new LocationResponse(
				location.getId(),
				location.getName(),
				location.getCityCode(),
				point.getY(),
				point.getX(),
				location.getCreatedAt(),
				location.getUpdatedAt());
	}
}
