package com.safora.api.repository;

import com.safora.api.model.CrimeRecord;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository for {@link CrimeRecord} entities with PostGIS spatial queries.
 */
public interface CrimeRecordRepository extends JpaRepository<CrimeRecord, Long> {

	long countByCityCode(String cityCode);

	Optional<CrimeRecord> findByCityCodeAndDataSourceIdAndExternalSourceId(
			String cityCode,
			Long dataSourceId,
			String externalSourceId);

	@Query(value = """
			SELECT *
			FROM crime_records
			WHERE city_code = :cityCode
			  AND ST_DWithin(
				coordinates,
				ST_GeomFromText(:routeLineWkt, 4326)::geography,
				:bufferMeters
			  )
			""", nativeQuery = true)
	List<CrimeRecord> findWithinRouteCorridor(
			@Param("cityCode") String cityCode,
			@Param("routeLineWkt") String routeLineWkt,
			@Param("bufferMeters") double bufferMeters);
}
