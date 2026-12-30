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
 * Emergency point of interest (police station, hospital, etc.) stored as PostGIS geography(Point, 4326).
 */
@Entity
@Table(name = "emergency_pois")
public class EmergencyPoi {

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

	@Column(nullable = false, length = 200)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 40)
	private EmergencyCategory category;

	@JdbcTypeCode(SqlTypes.GEOGRAPHY)
	@Column(columnDefinition = "geography(Point, 4326)", nullable = false)
	private Point coordinates;

	@Column(length = 50)
	private String phone;

	@Column(length = 300)
	private String address;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected EmergencyPoi() {
	}

	public EmergencyPoi(
			String cityCode,
			DataSource dataSource,
			String externalSourceId,
			String name,
			EmergencyCategory category,
			Point coordinates) {
		this.cityCode = cityCode;
		this.dataSource = dataSource;
		this.externalSourceId = externalSourceId;
		this.name = name;
		this.category = category;
		this.coordinates = coordinates;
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

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public EmergencyCategory getCategory() {
		return category;
	}

	public void setCategory(EmergencyCategory category) {
		this.category = category;
	}

	public Point getCoordinates() {
		return coordinates;
	}

	public void setCoordinates(Point coordinates) {
		this.coordinates = coordinates;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
