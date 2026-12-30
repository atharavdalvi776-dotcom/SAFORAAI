package com.safora.api.dto;

/**
 * Geocoded place suggestion returned by Nominatim within the active city region.
 */
public record GeocodingResult(
		String displayName,
		double latitude,
		double longitude,
		String type) {
}
