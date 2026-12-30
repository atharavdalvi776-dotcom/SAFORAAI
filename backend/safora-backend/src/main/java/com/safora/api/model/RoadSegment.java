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
import org.locationtech.jts.geom.LineString;

/**
 * Road network segment entity stored as PostGIS geometry(LineString, 4326).
 * Lighting status reflects only the road dataset's own attribute and is never inferred from streetlights.
 */
@Entity
@Table(name = "road_segments")
public class RoadSegment {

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

	@Column(length = 200)
	private String name;

	@Column(name = "highway_type", nullable = false, length = 50)
	private String highwayType;

	@JdbcTypeCode(SqlTypes.GEOMETRY)
	@Column(columnDefinition = "geometry(LineString, 4326)", nullable = false)
	private LineString geometry;

	@Enumerated(EnumType.STRING)
	@Column(name = "lit_status", nullable = false, length = 30)
	private LitStatus litStatus = LitStatus.UNKNOWN;

	@Column(name = "one_way")
	private Boolean oneWay;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected RoadSegment() {
	}

	public RoadSegment(
			String cityCode,
			DataSource dataSource,
			String externalSourceId,
			String highwayType,
			LineString geometry) {
		this.cityCode = cityCode;
		this.dataSource = dataSource;
		this.externalSourceId = externalSourceId;
		this.highwayType = highwayType;
		this.geometry = geometry;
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

	public String getHighwayType() {
		return highwayType;
	}

	public void setHighwayType(String highwayType) {
		this.highwayType = highwayType;
	}

	public LineString getGeometry() {
		return geometry;
	}

	public void setGeometry(LineString geometry) {
		this.geometry = geometry;
	}

	public LitStatus getLitStatus() {
		return litStatus;
	}

	public void setLitStatus(LitStatus litStatus) {
		this.litStatus = litStatus;
	}

	public Boolean getOneWay() {
		return oneWay;
	}

	public void setOneWay(Boolean oneWay) {
		this.oneWay = oneWay;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
