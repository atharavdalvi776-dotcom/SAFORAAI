package com.safora.api.model;

/**
 * Explicit delivery state for SOS notifications.
 * Never claims messages were delivered unless external dispatch succeeded.
 */
public enum SosDeliveryStatus {
	RECORDED_PENDING_DISPATCH,
	DISPATCHED_TO_CONTACTS,
	DELIVERY_FAILED
}
