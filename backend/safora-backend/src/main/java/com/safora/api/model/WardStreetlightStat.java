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

/**
 * Official ward-level streetlight statistics imported from CSV without altering source figures.
 */
@Entity
@Table(name = "ward_streetlight_statistics")
public class WardStreetlightStat {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "city_code", nullable = false, length = 50)
	private String cityCode;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "data_source_id", nullable = false)
	private DataSource dataSource;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "ward_boundary_id")
	private WardBoundary wardBoundary;

	@Column(name = "source_record_id", length = 64)
	private String sourceRecordId;

	@Column(name = "zone_name", nullable = false, length = 80)
	private String zoneName;

	@Column(name = "csv_ward_name", nullable = false, length = 160)
	private String csvWardName;

	@Enumerated(EnumType.STRING)
	@Column(name = "mapping_status", nullable = false, length = 32)
	private WardMappingStatus mappingStatus;

	@Column(name = "mapping_note", length = 300)
	private String mappingNote;

	@Column(name = "number_of_poles", nullable = false)
	private int numberOfPoles;

	@Column(name = "led_bulbs", nullable = false)
	private int ledBulbs;

	@Column(name = "non_led_poles", nullable = false)
	private int nonLedPoles;

	@Column(name = "road_length_km", nullable = false)
	private double roadLengthKm;

	@Column(name = "lights_per_km", nullable = false)
	private double lightsPerKm;

	@Column(name = "total_streets", length = 32)
	private String totalStreets;

	@Column(name = "adequate_lighting_streets", length = 32)
	private String adequateLightingStreets;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected WardStreetlightStat() {
	}

	public WardStreetlightStat(String cityCode, DataSource dataSource, String csvWardName) {
		this.cityCode = cityCode;
		this.dataSource = dataSource;
		this.csvWardName = csvWardName;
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

	public WardBoundary getWardBoundary() {
		return wardBoundary;
	}

	public void setWardBoundary(WardBoundary wardBoundary) {
		this.wardBoundary = wardBoundary;
	}

	public String getSourceRecordId() {
		return sourceRecordId;
	}

	public void setSourceRecordId(String sourceRecordId) {
		this.sourceRecordId = sourceRecordId;
	}

	public String getZoneName() {
		return zoneName;
	}

	public void setZoneName(String zoneName) {
		this.zoneName = zoneName;
	}

	public String getCsvWardName() {
		return csvWardName;
	}

	public WardMappingStatus getMappingStatus() {
		return mappingStatus;
	}

	public void setMappingStatus(WardMappingStatus mappingStatus) {
		this.mappingStatus = mappingStatus;
	}

	public String getMappingNote() {
		return mappingNote;
	}

	public void setMappingNote(String mappingNote) {
		this.mappingNote = mappingNote;
	}

	public int getNumberOfPoles() {
		return numberOfPoles;
	}

	public void setNumberOfPoles(int numberOfPoles) {
		this.numberOfPoles = numberOfPoles;
	}

	public int getLedBulbs() {
		return ledBulbs;
	}

	public void setLedBulbs(int ledBulbs) {
		this.ledBulbs = ledBulbs;
	}

	public int getNonLedPoles() {
		return nonLedPoles;
	}

	public void setNonLedPoles(int nonLedPoles) {
		this.nonLedPoles = nonLedPoles;
	}

	public double getRoadLengthKm() {
		return roadLengthKm;
	}

	public void setRoadLengthKm(double roadLengthKm) {
		this.roadLengthKm = roadLengthKm;
	}

	public double getLightsPerKm() {
		return lightsPerKm;
	}

	public void setLightsPerKm(double lightsPerKm) {
		this.lightsPerKm = lightsPerKm;
	}

	public String getTotalStreets() {
		return totalStreets;
	}

	public void setTotalStreets(String totalStreets) {
		this.totalStreets = totalStreets;
	}

	public String getAdequateLightingStreets() {
		return adequateLightingStreets;
	}

	public void setAdequateLightingStreets(String adequateLightingStreets) {
		this.adequateLightingStreets = adequateLightingStreets;
	}
}
