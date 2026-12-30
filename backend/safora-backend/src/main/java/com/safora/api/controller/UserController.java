package com.safora.api.controller;

import com.safora.api.dto.UpdateProfileRequest;
import com.safora.api.dto.UserProfileResponse;
import com.safora.api.security.AuthenticatedUser;
import com.safora.api.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated user profile endpoints.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

	private final AuthService authService;

	public UserController(AuthService authService) {
		this.authService = authService;
	}

	@GetMapping("/me")
	public ResponseEntity<UserProfileResponse> getProfile(@AuthenticationPrincipal AuthenticatedUser user) {
		return ResponseEntity.ok(authService.getProfile(user.id()));
	}

	@PutMapping("/me")
	public ResponseEntity<UserProfileResponse> updateProfile(
			@AuthenticationPrincipal AuthenticatedUser user,
			@Valid @RequestBody UpdateProfileRequest request) {
		return ResponseEntity.ok(authService.updateProfile(user.id(), request));
	}
}
