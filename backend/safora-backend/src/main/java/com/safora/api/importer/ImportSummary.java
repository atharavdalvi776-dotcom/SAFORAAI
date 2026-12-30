package com.safora.api.importer;

/**
 * Summary counts produced by a geospatial dataset import run.
 */
public record ImportSummary(
		String dataSourceCode,
		int inserted,
		int updated,
		int skipped) {
}
