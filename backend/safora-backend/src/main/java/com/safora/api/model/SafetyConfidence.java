package com.safora.api.model;

/**
 * Confidence level of a computed route safety score based on available data coverage and freshness.
 */
public enum SafetyConfidence {
	HIGH,
	MEDIUM,
	LOW,
	INSUFFICIENT_DATA
}
