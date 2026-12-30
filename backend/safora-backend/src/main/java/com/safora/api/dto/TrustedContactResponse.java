package com.safora.api.dto;

import java.time.Instant;

public record TrustedContactResponse(
		Long id,
		String name,
		String phone,
		String email,
		String relationship,
		Instant createdAt) {
}
