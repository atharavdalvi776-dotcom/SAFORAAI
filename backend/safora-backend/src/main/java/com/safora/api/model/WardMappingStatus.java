package com.safora.api.model;

/**
 * Verification status of mapping a CSV ward statistic row to an administrative ward polygon.
 */
public enum WardMappingStatus {
	MATCHED,
	AMBIGUOUS,
	UNMATCHED
}
