package com.safora.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TrustedContactRequest(
		@NotBlank(message = "Contact name is required") @Size(max = 120) String name,
		@NotBlank(message = "Phone number is required") @Size(max = 30) String phone,
		@Email(message = "Email must be valid") @Size(max = 180) String email,
		@Size(max = 60) String relationship) {
}
