package com.safora.api.repository;

import com.safora.api.model.Location;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link Location} entities with PostGIS spatial queries.
 */
public interface LocationRepository extends JpaRepository<Location, Long> {

	List<Location> findAllByCityCodeOrderByIdAsc(String cityCode);

	/**
	 * Finds locations within the given radius (in meters) of a WGS84 point using PostGIS ST_DWithin.
	 */
	@Query(value = """
			SELECT *
			FROM locations
			WHERE ST_DWithin(
				coordinates,
				ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
				:radiusMeters
			)
			ORDER BY ST_Distance(
				coordinates,
				ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography
			) ASC
			""", nativeQuery = true)
	List<Location> findWithinRadiusMeters(
			@Param("latitude") double latitude,
			@Param("longitude") double longitude,
			@Param("radiusMeters") double radiusMeters);
}
