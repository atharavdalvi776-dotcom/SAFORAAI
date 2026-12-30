package com.safora.api.client;

import com.safora.api.importer.ImportSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Opt-in, one-time startup runner for syncing Pune emergency POIs from Overpass.
 * Disabled by default; enable only when explicitly performing an import.
 */
@Component
@ConditionalOnProperty(name = "safora.geospatial.sync.emergency-enabled", havingValue = "true")
public class EmergencyPoiSyncRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(EmergencyPoiSyncRunner.class);

	private final OverpassSyncService overpassSyncService;

	public EmergencyPoiSyncRunner(OverpassSyncService overpassSyncService) {
		this.overpassSyncService = overpassSyncService;
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		log.info("emergency_poi_sync_starting");
		ImportSummary summary = overpassSyncService.syncEmergencyPoisForRegion();
		log.info("emergency_poi_sync_finished source={} inserted={} updated={} skipped={}",
				summary.dataSourceCode(), summary.inserted(), summary.updated(), summary.skipped());
	}
}
