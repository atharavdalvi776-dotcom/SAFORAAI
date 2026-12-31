package com.safora.api.importer;

import com.safora.api.config.RegionProperties;
import com.safora.api.repository.WardBoundaryRepository;
import com.safora.api.repository.WardStreetlightStatRepository;
import java.io.InputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Idempotently seeds Pune administrative ward polygons and ward-level streetlight CSV statistics
 * from bundled source resources if not yet imported.
 */
@Component
@ConditionalOnProperty(
		name = "safora.geospatial.ward-bootstrap-enabled",
		havingValue = "true",
		matchIfMissing = true)
public class WardDataBootstrapRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(WardDataBootstrapRunner.class);
	private static final String WARDS_GEOJSON_PATH = "data/geospatial/source/pune-admin-wards.geojson";
	private static final String STREETLIGHT_CSV_PATH = "data/geospatial/source/ward-streetlight-statistics.csv";

	private final WardDataImportService importService;
	private final WardBoundaryRepository wardBoundaryRepository;
	private final WardStreetlightStatRepository wardStreetlightStatRepository;
	private final RegionProperties regionProperties;

	public WardDataBootstrapRunner(
			WardDataImportService importService,
			WardBoundaryRepository wardBoundaryRepository,
			WardStreetlightStatRepository wardStreetlightStatRepository,
			RegionProperties regionProperties) {
		this.importService = importService;
		this.wardBoundaryRepository = wardBoundaryRepository;
		this.wardStreetlightStatRepository = wardStreetlightStatRepository;
		this.regionProperties = regionProperties;
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		String cityCode = regionProperties.defaultCityCode();

		ClassPathResource geoJsonResource = new ClassPathResource(WARDS_GEOJSON_PATH);
		if (wardBoundaryRepository.countByCityCode(cityCode) == 0 && geoJsonResource.exists()) {
			try (InputStream in = geoJsonResource.getInputStream()) {
				ImportSummary summary = importService.importWardBoundariesFromGeoJson(
						in,
						new DataSourceSpec(
								"pmc_admin_wards_2017",
								"Pune Municipal Corporation Administrative Wards (2017 GeoJSON)",
								"ODbL / Open Civic Data",
								"https://github.com/datameet/Pune_wards",
								regionProperties.defaultCityName()),
						cityCode);
				log.info("ward_boundaries_bootstrapped inserted={} updated={} skipped={}",
						summary.inserted(), summary.updated(), summary.skipped());
			}
		}

		ClassPathResource csvResource = new ClassPathResource(STREETLIGHT_CSV_PATH);
		if (wardStreetlightStatRepository.countByCityCode(cityCode) == 0 && csvResource.exists()) {
			try (InputStream in = csvResource.getInputStream()) {
				WardDataImportService.WardCsvImportResult result = importService.importWardStreetlightCsv(
						in,
						new DataSourceSpec(
								"pmc_ward_streetlight_csv",
								"Pune Ward-Level Streetlight Statistics CSV",
								"Open Government Data",
								null,
								regionProperties.defaultCityName()),
						cityCode);
				log.info("ward_streetlight_csv_bootstrapped inserted={} matched={} ambiguous={} unmatched={}",
						result.summary().inserted(),
						result.matchedCount(),
						result.ambiguousWards(),
						result.unmatchedWards());
			}
		}
	}
}
