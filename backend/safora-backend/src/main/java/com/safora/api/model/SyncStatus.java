package com.safora.api.model;

/**
 * Synchronization state of an external geospatial dataset.
 */
public enum SyncStatus {
	NEVER_SYNCED,
	SYNCING,
	SUCCEEDED,
	FAILED
}
