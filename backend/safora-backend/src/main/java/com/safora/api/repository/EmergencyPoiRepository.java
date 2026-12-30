package com.safora.api.repository;

import com.safora.api.model.EmergencyPoi;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link EmergencyPoi	@Query(value = """
			SELECT *
			FROM emergency_pois
			WHERE city_code = :cityCode
			  AND ST_DWithin(
				coordinates,
				ST_GeomFromText(:routeLineWkt, 4326)::geography,
				:bufferMeters
			  )
			""", nativeQuery = true)
	List<EmergencyPoi> findWithinRouteCorridor(
			@Param("cityCode") String cityCode,
			@Param("routeLineWkt") String routeLineWkt,
			@Param("bufferMeters") double bufferMeters);
} entities with PostGIS radius and category queries.
 */
public interface EmergencyPoiRepository extends JpaRepository<EmergencyPoi, Long> {

	Optional<EmergencyPoi> findByCityCodeAndDataSourceIdAndExternalSourceId(
			String cityCode,
			Long dataSourceId,
			String externalSourceId);

	@Query(value = """
			SELECT *
			FROM emergency_pois
			WHERE city_code = :cityCode
			  AND (CAST(:category AS VARCHAR) IS NULL OR category = CAST(:category AS VARCHAR))
			  AND ST_DWithin(
				coordinates,
				ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
				:radiusMeters
			  )
			ORDER BY ST_Distance(
				coordinates,
				ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography
			) ASC
			""", nativeQuery = true)
	List<EmergencyPoi> findWithinRadiusMeters(
			@Param("cityCode") String cityCode,
			@Param("latitude") double latitude,
			@Param("longitude") double longitude,
			@Param("radiusMeters") double radiusMeters,
			@Param("category") String category);
	@Query(value = """
			SELECT *
			FROM emergency_pois
			WHERE city_code = :cityCode
			  AND ST_DWithin(
				coordinates,
				ST_GeomFromText(:routeLineWkt, 4326)::geography,
				:bufferMeters
			  )
			""", nativeQuery = true)
	List<EmergencyPoi> findWithinRouteCorridor(
			@Param("cityCode") String cityCode,
			@Param("routeLineWkt") String routeLineWkt,
			@Param("bufferMeters") double bufferMeters);
}
