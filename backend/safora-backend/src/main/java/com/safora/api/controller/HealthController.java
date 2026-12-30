package com.safora.api.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing health check endpoints for the SaforaAI backend.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

	/**
	 * Returns the current health status and metadata of the application.
	 *
	 * @return health status payload
	 */
	@GetMapping("/health")
	public HealthResponse health() {
		return new HealthResponse("SaforaAI", "running", "0.1.0");
	}

	/**
	 * Response payload for the health endpoint.
	 */
	public record HealthResponse(String application, String status, String version) {
	}
}
