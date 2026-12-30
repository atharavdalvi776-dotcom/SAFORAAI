package com.safora.api.controller;

import com.safora.api.dto.SosEventResponse;
import com.safora.api.dto.TriggerSosRequest;
import com.safora.api.security.AuthenticatedUser;
import com.safora.api.service.SafetyCircleService;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/api/sos")
public class SosController {

	private final SafetyCircleService safetyCircleService;

	public SosController(SafetyCircleService safetyCircleService) {
		this.safetyCircleService = safetyCircleService;
	}

	@PostMapping("/trigger")
	public ResponseEntity<SosEventResponse> triggerSos(
			@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody TriggerSosRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(safetyCircleService.triggerSos(user.id(), request));
	}

	@PostMapping("/{id}/resolve")
	public ResponseEntity<SosEventResponse> resolveSos(
			@AuthenticationPrincipal AuthenticatedUser user,
			@PathVariable Long id) {
		return ResponseEntity.ok(safetyCircleService.resolveSos(user.id(), id));
	}

	@GetMapping("/history")
	public ResponseEntity<List<SosEventResponse>> getSosHistory(@AuthenticationPrincipal AuthenticatedUser user) {
		return ResponseEntity.ok(safetyCircleService.getSosHistory(user.id()));
	}
}
