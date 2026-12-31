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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

/**
 * Crime incident point entity stored as PostGIS geography(Point, 4326).
 */
@Entity
@Table(name = "crime_records")
public class CrimeRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "city_code", nullable = false, length = 50)
	private String cityCode;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "data_source_id", nullable = false)
	private DataSource dataSource;

	@Column(name = "external_source_id", length = 120)
	private String externalSourceId;

	@Enumerated(EnumType.STRING)
	@Column(name = "verification_status", nullable = false, length = 30)
	private VerificationStatus verificationStatus = VerificationStatus.UNVERIFIED;

	@Column(name = "source_updated_at")
	private Instant sourceUpdatedAt;

	@JdbcTypeCode(SqlTypes.GEOGRAPHY)
	@Column(columnDefinition = "geography(Point, 4326)", nullable = false)
	private Point coordinates;

	@Column(name = "crime_category", nullable = false, length = 64)
	private String crimeCategory;

	@Column(name = "severity_weight", nullable = false)
	private int severityWeight = 3;

	@Column(name = "occurred_at")
	private Instant occurredAt;

	@Column(length = 160)
	private String locality;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected CrimeRecord() {
	}

	public CrimeRecord(
			String cityCode,
			DataSource dataSource,
			String externalSourceId,
			Point coordinates,
			String crimeCategory,
			int severityWeight) {
		this.cityCode = cityCode;
		this.dataSource = dataSource;
		this.externalSourceId = externalSourceId;
		this.coordinates = coordinates;
		this.crimeCategory = crimeCategory;
		this.severityWeight = severityWeight;
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public String getCityCode() {
		return cityCode;
	}

	public DataSource getDataSource() {
		return dataSource;
	}

	public String getExternalSourceId() {
		return externalSourceId;
	}

	public VerificationStatus getVerificationStatus() {
		return verificationStatus;
	}

	public void setVerificationStatus(VerificationStatus verificationStatus) {
		this.verificationStatus = verificationStatus;
	}

	public Instant getSourceUpdatedAt() {
		return sourceUpdatedAt;
	}

	public void setSourceUpdatedAt(Instant sourceUpdatedAt) {
		this.sourceUpdatedAt = sourceUpdatedAt;
	}

	public Point getCoordinates() {
		return coordinates;
	}

	public void setCoordinates(Point coordinates) {
		this.coordinates = coordinates;
	}

	public String getCrimeCategory() {
		return crimeCategory;
	}

	public void setCrimeCategory(String crimeCategory) {
		this.crimeCategory = crimeCategory;
	}

	public int getSeverityWeight() {
		return severityWeight;
	}

	public void setSeverityWeight(int severityWeight) {
		this.severityWeight = severityWeight;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

	public void setOccurredAt(Instant occurredAt) {
		this.occurredAt = occurredAt;
	}

	public String getLocality() {
		return locality;
	}

	public void setLocality(String locality) {
		this.locality = locality;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
