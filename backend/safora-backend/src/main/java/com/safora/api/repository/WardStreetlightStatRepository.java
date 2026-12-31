package com.safora.api.repository;

import com.safora.api.model.WardStreetlightStat;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WardStreetlightStatRepository extends JpaRepository<WardStreetlightStat, Long> {

	long countByCityCode(String cityCode);

	Optional<WardStreetlightStat> findByCityCodeAndCsvWardName(String cityCode, String csvWardName);

	List<WardStreetlightStat> findByCityCodeOrderByZoneNameAscCsvWardNameAsc(String cityCode);

	@Query(value = """
			SELECT wb.ward_name AS wardName,
			       wss.zone_name AS zoneName,
			       wss.csv_ward_name AS csvWardName,
			       wss.mapping_status AS mappingStatus,
			       wss.lights_per_km AS lightsPerKm,
			       wss.number_of_poles AS numberOfPoles,
			       wss.led_bulbs AS ledBulbs,
			       wss.non_led_poles AS nonLedPoles,
			       wss.road_length_km AS wardRoadLengthKm,
			       ST_Length(
			           ST_Intersection(
			               ST_GeomFromText(:routeLineWkt, 4326),
			               wb.boundary
			           )::geography
			       ) AS intersectedMeters
			FROM ward_boundaries wb
			LEFT JOIN ward_streetlight_statistics wss
			       ON wss.ward_boundary_id = wb.id
			WHERE wb.city_code = :cityCode
			  AND ST_Intersects(ST_GeomFromText(:routeLineWkt, 4326), wb.boundary)
			ORDER BY intersectedMeters DESC
			""", nativeQuery = true)
	List<WardRouteIntersection> findWardIntersectionsForRoute(
			@Param("cityCode") String cityCode,
			@Param("routeLineWkt") String routeLineWkt);

	interface WardRouteIntersection {
		String getWardName();
		String getZoneName();
		String getCsvWardName();
		String getMappingStatus();
		Double getLightsPerKm();
		Integer getNumberOfPoles();
		Integer getLedBulbs();
		Integer getNonLedPoles();
		Double getWardRoadLengthKm();
		Double getIntersectedMeters();
	}
}
