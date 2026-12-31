package com.safora.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import org.locationtech.jts.geom.MultiPolygon;

/**
 * Administrative ward boundary stored as PostGIS geometry(MultiPolygon, 4326).
 */
@Entity
@Table(name = "ward_boundaries")
public class WardBoundary {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "city_code", nullable = false, length = 50)
	private String cityCode;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "data_source_id", nullable = false)
	private DataSource dataSource;

	@Column(name = "ward_name", nullable = false, length = 160)
	private String wardName;

	@Column(name = "normalized_name", nullable = false, length = 160)
	private String normalizedName;

	@JdbcTypeCode(SqlTypes.GEOMETRY)
	@Column(columnDefinition = "geometry(MultiPolygon, 4326)", nullable = false)
	private MultiPolygon boundary;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected WardBoundary() {
	}

	public WardBoundary(
			String cityCode,
			DataSource dataSource,
			String wardName,
			String normalizedName,
			MultiPolygon boundary) {
		this.cityCode = cityCode;
		this.dataSource = dataSource;
		this.wardName = wardName;
		this.normalizedName = normalizedName;
		this.boundary = boundary;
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

	public String getWardName() {
		return wardName;
	}

	public String getNormalizedName() {
		return normalizedName;
	}

	public MultiPolygon getBoundary() {
		return boundary;
	}

	public void setBoundary(MultiPolygon boundary) {
		this.boundary = boundary;
	}

	public void setNormalizedName(String normalizedName) {
		this.normalizedName = normalizedName;
	}
}
