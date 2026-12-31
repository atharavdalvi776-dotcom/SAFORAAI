-- Phase 5C: Pune administrative ward boundaries and ward-level streetlight statistics

CREATE TABLE IF NOT EXISTS ward_boundaries (
    id BIGSERIAL PRIMARY KEY,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    data_source_id BIGINT NOT NULL REFERENCES data_sources(id),
    ward_name VARCHAR(160) NOT NULL,
    normalized_name VARCHAR(160) NOT NULL,
    boundary geometry(MultiPolygon, 4326) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ward_boundaries_boundary
    ON ward_boundaries USING GIST (boundary);

CREATE INDEX IF NOT EXISTS idx_ward_boundaries_city_code
    ON ward_boundaries (city_code);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ward_boundaries_city_ward_name
    ON ward_boundaries (city_code, ward_name);

CREATE TABLE IF NOT EXISTS ward_streetlight_statistics (
    id BIGSERIAL PRIMARY KEY,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    data_source_id BIGINT NOT NULL REFERENCES data_sources(id),
    ward_boundary_id BIGINT REFERENCES ward_boundaries(id),
    source_record_id VARCHAR(64),
    zone_name VARCHAR(80) NOT NULL,
    csv_ward_name VARCHAR(160) NOT NULL,
    mapping_status VARCHAR(32) NOT NULL,
    mapping_note VARCHAR(300),
    number_of_poles INT NOT NULL,
    led_bulbs INT NOT NULL,
    non_led_poles INT NOT NULL,
    road_length_km DOUBLE PRECISION NOT NULL,
    lights_per_km DOUBLE PRECISION NOT NULL,
    total_streets VARCHAR(32),
    adequate_lighting_streets VARCHAR(32),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ward_streetlight_boundary_id
    ON ward_streetlight_statistics (ward_boundary_id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ward_streetlight_city_csv_ward
    ON ward_streetlight_statistics (city_code, csv_ward_name);
