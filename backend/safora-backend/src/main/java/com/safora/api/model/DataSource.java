package com.safora.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Tracks metadata, licensing, coverage, and synchronization history for an external dataset.
 */
@Entity
@Table(name = "data_sources")
public class DataSource {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 100)
	private String code;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(length = 150)
	private String license;

	@Column(name = "source_url", length = 500)
	private String sourceUrl;

	@Column(name = "coverage_region", nullable = false, length = 150)
	private String coverageRegion;

	@Column(name = "last_imported_at")
	private Instant lastImportedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "sync_status", nullable = false, length = 30)
	private SyncStatus syncStatus = SyncStatus.NEVER_SYNCED;

	@Column(length = 500)
	private String notes;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected DataSource() {
	}

	public DataSource(String code, String name, String license, String sourceUrl, String coverageRegion) {
		this.code = code;
		this.name = name;
		this.license = license;
		this.sourceUrl = sourceUrl;
		this.coverageRegion = coverageRegion;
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

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getLicense() {
		return license;
	}

	public void setLicense(String license) {
		this.license = license;
	}

	public String getSourceUrl() {
		return sourceUrl;
	}

	public void setSourceUrl(String sourceUrl) {
		this.sourceUrl = sourceUrl;
	}

	public String getCoverageRegion() {
		return coverageRegion;
	}

	public void setCoverageRegion(String coverageRegion) {
		this.coverageRegion = coverageRegion;
	}

	public Instant getLastImportedAt() {
		return lastImportedAt;
	}

	public void setLastImportedAt(Instant lastImportedAt) {
		this.lastImportedAt = lastImportedAt;
	}

	public SyncStatus getSyncStatus() {
		return syncStatus;
	}

	public void setSyncStatus(SyncStatus syncStatus) {
		this.syncStatus = syncStatus;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
