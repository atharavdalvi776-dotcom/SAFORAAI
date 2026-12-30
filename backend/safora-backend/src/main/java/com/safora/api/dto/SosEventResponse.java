package com.safora.api.dto;

import com.safora.api.model.SosDeliveryStatus;
import com.safora.api.model.SosStatus;
import java.time.Instant;

public record SosEventResponse(
		Long id,
		double latitude,
		double longitude,
		String note,
		SosStatus status,
		SosDeliveryStatus deliveryStatus,
		int trustedContactsCount,
		String notice,
		Instant createdAt,
		Instant resolvedAt) {
}
