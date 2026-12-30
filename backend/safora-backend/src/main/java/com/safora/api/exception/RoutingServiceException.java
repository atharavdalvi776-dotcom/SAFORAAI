package com.safora.api.exception;

/**
 * Thrown when the external routing engine (OSRM) is unavailable, times out, or returns an invalid response.
 */
public class RoutingServiceException extends RuntimeException {

	public RoutingServiceException(String message) {
		super(message);
	}

	public RoutingServiceException(String message, Throwable cause) {
		super(message, cause);
	}
}
