package com.safora.api.repository;

import com.safora.api.model.RoadSegment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link RoadSegment	@Query(value = """
			SELECT *
			FROM road_segments
			WHERE city_code = :cityCode
			  AND ST_DWithin(
				geometry::geography,
				ST_GeomFromText(:routeLineWkt, 4326)::geography,
				:bufferMeters
			  )
			ORDER BY id ASC
			""", nativeQuery = true)
	List<RoadSegment> findIntersectingRouteCorridor(
			@Param("cityCode") String cityCode,
			@Param("routeLineWkt") String routeLineWkt,
			@Param("bufferMeters") double bufferMeters);

	@Query(value = """
			SELECT DISTINCT ON (name)
			       name AS name,
			       LOWER(highway_type) AS placeType,
			       ST_Y(ST_Centroid(geometry)) AS latitude,
			       ST_X(ST_Centroid(geometry)) AS longitude
			FROM road_segments
			WHERE city_code = :cityCode
			  AND name IS NOT NULL
			  AND LOWER(name) LIKE LOWER(CONCAT('%', :pattern, '%'))
			LIMIT 40
			""", nativeQuery = true)
	List<EmergencyPoiRepository.NamedPlaceCandidate> findNamedCandidates(
			@Param("cityCode") String cityCode,
			@Param("pattern") String pattern);
} entities stored as geometry(LineString, 4326).
 */
public interface RoadSegmentRepository extends JpaRepository<RoadSegment, Long> {

	Optional<RoadSegment> findByCityCodeAndDataSourceIdAndExternalSourceId(
			String cityCode,
			Long dataSourceId,
			String externalSourceId);

	List<RoadSegment> findAllByCityCodeAndDataSourceId(String cityCode, Long dataSourceId);

	@Query(value = """
			SELECT *
			FROM road_segments
			WHERE city_code = :cityCode
			  AND ST_Intersects(
				geometry,
				ST_MakeEnvelope(:minLongitude, :minLatitude, :maxLongitude, :maxLatitude, 4326)
			  )
			ORDER BY id ASC
			""", nativeQuery = true)
	List<RoadSegment> findWithinBoundingBox(
			@Param("cityCode") String cityCode,
			@Param("minLatitude") double minLatitude,
			@Param("maxLatitude") double maxLatitude,
			@Param("minLongitude") double minLongitude,
			@Param("maxLongitude") double maxLongitude);

	@Query(value = """
			SELECT *
			FROM road_segments
			WHERE city_code = :cityCode
			  AND ST_DWithin(
				geometry::geography,
				ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
				:radiusMeters
			  )
			ORDER BY ST_Distance(
				geometry::geography,
				ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography
			) ASC
			""", nativeQuery = true)
	List<RoadSegment> findNearPointMeters(
			@Param("cityCode") String cityCode,
			@Param("latitude") double latitude,
			@Param("longitude") double longitude,
			@Param("radiusMeters") double radiusMeters);
	@Query(value = """
			SELECT *
			FROM road_segments
			WHERE city_code = :cityCode
			  AND ST_DWithin(
				geometry::geography,
				ST_GeomFromText(:routeLineWkt, 4326)::geography,
				:bufferMeters
			  )
			ORDER BY id ASC
			""", nativeQuery = true)
	List<RoadSegment> findIntersectingRouteCorridor(
			@Param("cityCode") String cityCode,
			@Param("routeLineWkt") String routeLineWkt,
			@Param("bufferMeters") double bufferMeters);

	@Query(value = """
			SELECT DISTINCT ON (name)
			       name AS name,
			       LOWER(highway_type) AS placeType,
			       ST_Y(ST_Centroid(geometry)) AS latitude,
			       ST_X(ST_Centroid(geometry)) AS longitude
			FROM road_segments
			WHERE city_code = :cityCode
			  AND name IS NOT NULL
			  AND LOWER(name) LIKE LOWER(CONCAT('%', :pattern, '%'))
			LIMIT 40
			""", nativeQuery = true)
	List<EmergencyPoiRepository.NamedPlaceCandidate> findNamedCandidates(
			@Param("cityCode") String cityCode,
			@Param("pattern") String pattern);
}
