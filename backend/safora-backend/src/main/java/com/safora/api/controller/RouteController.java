package com.safora.api.controller;

import com.safora.api.dto.RerouteRequest;
import com.safora.api.dto.RouteCalculationRequest;
import com.safora.api.dto.RouteCalculationResponse;
import com.safora.api.dto.RouteComparisonResponse;
import com.safora.api.service.RouteService;
import com.safora.api.service.SafetyScoringService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for route calculation, alternatives, and safety comparison.
 */
@RestController
@RequestMapping("/api/routes")
public class RouteController {

	private final RouteService routeService;
	private final SafetyScoringService safetyScoringService;

	public RouteController(RouteService routeService, SafetyScoringService safetyScoringService) {
		this.routeService = routeService;
		this.safetyScoringService = safetyScoringService;
	}

	@PostMapping("/calculate")
	public ResponseEntity<RouteCalculationResponse> calculateRoutes(
			@Valid @RequestBody RouteCalculationRequest request) {
		return ResponseEntity.ok(routeService.calculateRoutes(request));
	}

	@PostMapping("/compare")
	public ResponseEntity<RouteComparisonResponse> compareRoutes(
			@Valid @RequestBody RouteCalculationRequest request) {
		return ResponseEntity.ok(safetyScoringService.compareRoutes(request));
	}

	@PostMapping("/reroute")
	public ResponseEntity<RouteComparisonResponse> reroute(
			@Valid @RequestBody RerouteRequest request) {
		return ResponseEntity.ok(safetyScoringService.rerouteAndCompare(request));
	}
}
