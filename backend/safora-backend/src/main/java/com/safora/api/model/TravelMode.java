package com.safora.api.model;

/**
 * Supported travel modes for route generation.
 */
public enum TravelMode {
	WALKING("foot"),
	DRIVING("driving");

	private final String osrmProfile;

	TravelMode(String osrmProfile) {
		this.osrmProfile = osrmProfile;
	}

	public String getOsrmProfile() {
		return osrmProfile;
	}
}
