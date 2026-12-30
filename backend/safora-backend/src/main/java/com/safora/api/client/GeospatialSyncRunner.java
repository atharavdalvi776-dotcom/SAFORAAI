package com.safora.api.client;

import com.safora.api.importer.ImportSummary;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Opt-in, one-time startup runner for syncing Pune emergency POIs, streetlights,
 * and road segments from Overpass. Disabled by default.
 */
@Component
@ConditionalOnProperty(name = "safora.geospatial.sync.all-enabled", havingValue = "true")
public class GeospatialSyncRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(GeospatialSyncRunner.class);

	private final OverpassSyncService overpassSyncService;

	public GeospatialSyncRunner(OverpassSyncService overpassSyncService) {
		this.overpassSyncService = overpassSyncService;
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		log.info("geospatial_full_sync_starting");
		List<ImportSummary> summaries = overpassSyncService.syncAllForRegion();
		for (ImportSummary s : summaries) {
			log.info("geospatial_full_sync_item source={} inserted={} updated={} skipped={}",
					s.dataSourceCode(), s.inserted(), s.updated(), s.skipped());
		}
	}
}
