package com.safora.api.dto;

public record AuthResponse(
		String accessToken,
		String refreshToken,
		String tokenType,
		UserProfileResponse user) {
}
