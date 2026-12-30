package com.safora.api.dto;

import java.time.Instant;

/**
 * Public API representation of a stored geographic location.
 */
public record LocationResponse(
		Long id,
		String name,
		String cityCode,
		double latitude,
		double longitude,
		Instant createdAt,
		Instant updatedAt) {
}
