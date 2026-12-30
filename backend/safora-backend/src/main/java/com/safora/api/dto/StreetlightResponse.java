package com.safora.api.dto;

import com.safora.api.model.OperationalStatus;
import com.safora.api.model.VerificationStatus;
import java.time.Instant;

/**
 * Public API representation of a streetlight.
 */
public record StreetlightResponse(
		Long id,
		String cityCode,
		String dataSourceCode,
		String externalSourceId,
		VerificationStatus verificationStatus,
		OperationalStatus operationalStatus,
		String lampType,
		double latitude,
		double longitude,
		Instant sourceUpdatedAt) {
}
