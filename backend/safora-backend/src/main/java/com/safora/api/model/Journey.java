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
 * Tracks a user's live shared journey with explicit consent.
 */
@Entity
@Table(name = "journeys")
public class Journey {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "share_code", nullable = false, unique = true, length = 32)
	private String shareCode;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private JourneyStatus status = JourneyStatus.ACTIVE;

	@Column(name = "origin_latitude", nullable = false)
	private double originLatitude;

	@Column(name = "origin_longitude", nullable = false)
	private double originLongitude;

	@Column(name = "destination_latitude", nullable = false)
	private double destinationLatitude;

	@Column(name = "destination_longitude", nullable = false)
	private double destinationLongitude;

	@Column(name = "current_latitude")
	private Double currentLatitude;

	@Column(name = "current_longitude")
	private Double currentLongitude;

	@Column(name = "last_location_at")
	private Instant lastLocationAt;

	@Column(name = "consent_given", nullable = false)
	private boolean consentGiven;

	@Column(name = "started_at", nullable = false, updatable = false)
	private Instant startedAt;

	@Column(name = "ended_at")
	private Instant endedAt;

	protected Journey() {
	}

	public Journey(
			User user,
			String shareCode,
			double originLatitude,
			double originLongitude,
			double destinationLatitude,
			double destinationLongitude,
			boolean consentGiven) {
		this.user = user;
		this.shareCode = shareCode;
		this.originLatitude = originLatitude;
		this.originLongitude = originLongitude;
		this.destinationLatitude = destinationLatitude;
		this.destinationLongitude = destinationLongitude;
		this.currentLatitude = originLatitude;
		this.currentLongitude = originLongitude;
		this.consentGiven = consentGiven;
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.startedAt = now;
		this.lastLocationAt = now;
	}

	public Long getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public String getShareCode() {
		return shareCode;
	}

	public JourneyStatus getStatus() {
		return status;
	}

	public void setStatus(JourneyStatus status) {
		this.status = status;
	}

	public double getOriginLatitude() {
		return originLatitude;
	}

	public double getOriginLongitude() {
		return originLongitude;
	}

	public double getDestinationLatitude() {
		return destinationLatitude;
	}

	public double getDestinationLongitude() {
		return destinationLongitude;
	}

	public Double getCurrentLatitude() {
		return currentLatitude;
	}

	public void setCurrentLatitude(Double currentLatitude) {
		this.currentLatitude = currentLatitude;
	}

	public Double getCurrentLongitude() {
		return currentLongitude;
	}

	public void setCurrentLongitude(Double currentLongitude) {
		this.currentLongitude = currentLongitude;
	}

	public Instant getLastLocationAt() {
		return lastLocationAt;
	}

	public void setLastLocationAt(Instant lastLocationAt) {
		this.lastLocationAt = lastLocationAt;
	}

	public boolean isConsentGiven() {
		return consentGiven;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

	public void setEndedAt(Instant endedAt) {
		this.endedAt = endedAt;
	}
}
