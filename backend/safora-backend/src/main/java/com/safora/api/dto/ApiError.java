package com.safora.api.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Standard error response payload returned by {@link com.safora.api.exception.GlobalExceptionHandler}.
 */
public record ApiError(
		Instant timestamp,
		int status,
		String error,
		String message,
		String path,
		Map<String, String> fieldErrors) {
}
