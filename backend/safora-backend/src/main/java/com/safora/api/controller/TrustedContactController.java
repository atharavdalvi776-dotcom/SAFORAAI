package com.safora.api.controller;

import com.safora.api.dto.TrustedContactRequest;
import com.safora.api.dto.TrustedContactResponse;
import com.safora.api.security.AuthenticatedUser;
import com.safora.api.service.SafetyCircleService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trusted-contacts")
public class TrustedContactController {

	private final SafetyCircleService safetyCircleService;

	public TrustedContactController(SafetyCircleService safetyCircleService) {
		this.safetyCircleService = safetyCircleService;
	}

	@GetMapping
	public ResponseEntity<List<TrustedContactResponse>> listContacts(
			@AuthenticationPrincipal AuthenticatedUser user) {
		return ResponseEntity.ok(safetyCircleService.listContacts(user.id()));
	}

	@PostMapping
	public ResponseEntity<TrustedContactResponse> addContact(
			@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody TrustedContactRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(safetyCircleService.addContact(user.id(), request));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteContact(
			@AuthenticationPrincipal AuthenticatedUser user,
			@PathVariable Long id) {
		safetyCircleService.deleteContact(user.id(), id);
		return ResponseEntity.noContent().build();
	}
}
