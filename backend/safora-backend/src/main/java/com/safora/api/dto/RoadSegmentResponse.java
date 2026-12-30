package com.safora.api.dto;

import com.safora.api.model.LitStatus;
import com.safora.api.model.VerificationStatus;
import java.time.Instant;
import java.util.List;

/**
 * Public API representation of a road network segment.
 */
public record RoadSegmentResponse(
		Long id,
		String cityCode,
		String dataSourceCode,
		String externalSourceId,
		VerificationStatus verificationStatus,
		String name,
		String highwayType,
		LitStatus litStatus,
		Boolean oneWay,
		List<CoordinatePoint> coordinates,
		Instant sourceUpdatedAt) {

	public record CoordinatePoint(double latitude, double longitude) {
	}
}
