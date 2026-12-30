package com.safora.api.dto;

import com.safora.api.model.UserRole;
import java.time.Instant;

public record UserProfileResponse(
		Long id,
		String fullName,
		String email,
		String phone,
		String preferredCityCode,
		UserRole role,
		Instant createdAt) {
}
