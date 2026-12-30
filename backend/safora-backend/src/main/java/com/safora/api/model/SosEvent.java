package com.safora.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Emergency SOS event triggered by a user after deliberate confirmation.
 */
@Entity
@Table(name = "sos_events")
public class SosEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(nullable = false)
	private double latitude;

	@Column(nullable = false)
	private double longitude;

	@Column(length = 300)
	private String note;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private SosStatus status = SosStatus.ACTIVE;

	@Enumerated(EnumType.STRING)
	@Column(name = "delivery_status", nullable = false, length = 40)
	private SosDeliveryStatus deliveryStatus = SosDeliveryStatus.RECORDED_PENDING_DISPATCH;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "resolved_at")
	private Instant resolvedAt;

	protected SosEvent() {
	}

	public SosEvent(User user, double latitude, double longitude, String note) {
		this.user = user;
		this.latitude = latitude;
		this.longitude = longitude;
		this.note = note;
	}

	@PrePersist
	void onCreate() {
		this.createdAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public double getLatitude() {
		return latitude;
	}

	public double getLongitude() {
		return longitude;
	}

	public String getNote() {
		return note;
	}

	public SosStatus getStatus() {
		return status;
	}

	public void setStatus(SosStatus status) {
		this.status = status;
	}

	public SosDeliveryStatus getDeliveryStatus() {
		return deliveryStatus;
	}

	public void setDeliveryStatus(SosDeliveryStatus deliveryStatus) {
		this.deliveryStatus = deliveryStatus;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getResolvedAt() {
		return resolvedAt;
	}

	public void setResolvedAt(Instant resolvedAt) {
		this.resolvedAt = resolvedAt;
	}
}
