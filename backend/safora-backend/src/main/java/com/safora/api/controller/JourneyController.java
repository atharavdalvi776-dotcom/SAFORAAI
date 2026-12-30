package com.safora.api.controller;

import com.safora.api.dto.JourneyResponse;
import com.safora.api.dto.StartJourneyRequest;
import com.safora.api.dto.UpdateJourneyLocationRequest;
import com.safora.api.security.AuthenticatedUser;
import com.safora.api.service.SafetyCircleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/journeys")
public class JourneyController {

	private final SafetyCircleService safetyCircleService;

	public JourneyController(SafetyCircleService safetyCircleService) {
		this.safetyCircleService = safetyCircleService;
	}

	@PostMapping("/start")
	public ResponseEntity<JourneyResponse> startJourney(
			@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody StartJourneyRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(safetyCircleService.startJourney(user.id(), request));
	}

	@PostMapping("/{id}/location")
	public ResponseEntity<JourneyResponse> updateLocation(
			@AuthenticationPrincipal AuthenticatedUser user,
			@PathVariable Long id,
			@Valid @RequestBody UpdateJourneyLocationRequest request) {
		return ResponseEntity.ok(safetyCircleService.updateJourneyLocation(user.id(), id, request));
	}

	@PostMapping("/{id}/complete")
	public ResponseEntity<JourneyResponse> completeJourney(
			@AuthenticationPrincipal AuthenticatedUser user,
			@PathVariable Long id) {
		return ResponseEntity.ok(safetyCircleService.completeJourney(user.id(), id));
	}

	@GetMapping("/active")
	public ResponseEntity<JourneyResponse> getActiveJourney(@AuthenticationPrincipal AuthenticatedUser user) {
		return ResponseEntity.ok(safetyCircleService.getActiveJourney(user.id()));
	}

	@GetMapping("/shared/{shareCode}")
	public ResponseEntity<JourneyResponse> getSharedJourney(@PathVariable String shareCode) {
		return ResponseEntity.ok(safetyCircleService.getSharedJourney(shareCode));
	}
}
