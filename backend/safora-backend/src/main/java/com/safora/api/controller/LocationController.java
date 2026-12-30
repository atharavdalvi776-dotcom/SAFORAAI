package com.safora.api.controller;

import com.safora.api.dto.CreateLocationRequest;
import com.safora.api.dto.LocationResponse;
import com.safora.api.service.LocationService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST controller for storing and retrieving spatial locations.
 */
@RestController
@RequestMapping("/api/locations")
public class LocationController {

	private final LocationService locationService;

	public LocationController(LocationService locationService) {
		this.locationService = locationService;
	}

	@PostMapping
	public ResponseEntity<LocationResponse> createLocation(@Valid @RequestBody CreateLocationRequest request) {
		LocationResponse created = locationService.createLocation(request);
		URI locationUri = ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}")
				.buildAndExpand(created.id())
				.toUri();
		return ResponseEntity.created(locationUri).body(created);
	}

	@GetMapping
	public ResponseEntity<List<LocationResponse>> getAllLocations() {
		return ResponseEntity.ok(locationService.getAllLocations());
	}

	@GetMapping("/{id}")
	public ResponseEntity<LocationResponse> getLocationById(@PathVariable Long id) {
		return ResponseEntity.ok(locationService.getLocationById(id));
	}
}
