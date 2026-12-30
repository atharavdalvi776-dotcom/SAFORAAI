package com.safora.api.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for the active city-region and its geographic bounds.
 * Defaults to Pune Metropolitan Region while keeping multi-city expansion possible.
 */
@Validated
@ConfigurationProperties(prefix = "safora.region")
public record RegionProperties(
		@NotBlank String defaultCityCode,
		@NotBlank String defaultCityName,
		@NotNull Double centerLatitude,
		@NotNull Double centerLongitude,
		@Valid @NotNull BoundingBox boundingBox) {

	/**
	 * Checks whether the given WGS84 coordinates fall within the configured region bounding box.
	 */
	public boolean contains(double latitude, double longitude) {
		return latitude >= boundingBox.minLatitude()
				&& latitude <= boundingBox.maxLatitude()
				&& longitude >= boundingBox.minLongitude()
				&& longitude <= boundingBox.maxLongitude();
	}

	/**
	 * Geographic bounding box in WGS84 degrees.
	 */
	public record BoundingBox(
			@NotNull Double minLatitude,
			@NotNull Double maxLatitude,
			@NotNull Double minLongitude,
			@NotNull Double maxLongitude) {
	}
}
