package com.safora.api.dto;

import com.safora.api.model.EmergencyCategory;
import com.safora.api.model.VerificationStatus;
import java.time.Instant;

/**
 * Public API representation of an emergency point of interest.
 */
public record EmergencyPoiResponse(
		Long id,
		String cityCode,
		String dataSourceCode,
		String externalSourceId,
		VerificationStatus verificationStatus,
		String name,
		EmergencyCategory category,
		String phone,
		String address,
		double latitude,
		double longitude,
		Instant sourceUpdatedAt) {
}
