package com.safora.api.importer;

/**
 * Metadata describing an external geospatial dataset being imported.
 */
public record DataSourceSpec(
		String code,
		String name,
		String license,
		String sourceUrl,
		String coverageRegion) {
}
