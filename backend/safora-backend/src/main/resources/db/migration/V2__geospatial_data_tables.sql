-- Phase 3: Geospatial Data Foundation
-- Tracks dataset provenance/synchronization metadata and stores streetlights,
-- road segments, and emergency POIs using PostGIS SRID 4326 types.

CREATE TABLE IF NOT EXISTS data_sources (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    license VARCHAR(150),
    source_url VARCHAR(500),
    coverage_region VARCHAR(150) NOT NULL DEFAULT 'Pune Metropolitan Region',
    last_imported_at TIMESTAMPTZ,
    sync_status VARCHAR(30) NOT NULL DEFAULT 'NEVER_SYNCED',
    notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS streetlights (
    id BIGSERIAL PRIMARY KEY,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    data_source_id BIGINT NOT NULL REFERENCES data_sources(id),
    external_source_id VARCHAR(120),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    source_updated_at TIMESTAMPTZ,
    coordinates geography(Point, 4326) NOT NULL,
    operational_status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
    lamp_type VARCHAR(50),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_streetlights_coordinates
    ON streetlights USING GIST (coordinates);

CREATE INDEX IF NOT EXISTS idx_streetlights_city_code
    ON streetlights (city_code);

CREATE UNIQUE INDEX IF NOT EXISTS uq_streetlights_source_ext_id
    ON streetlights (city_code, data_source_id, external_source_id)
    WHERE external_source_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS road_segments (
    id BIGSERIAL PRIMARY KEY,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    data_source_id BIGINT NOT NULL REFERENCES data_sources(id),
    external_source_id VARCHAR(120),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    source_updated_at TIMESTAMPTZ,
    name VARCHAR(200),
    highway_type VARCHAR(50) NOT NULL,
    geometry geometry(LineString, 4326) NOT NULL,
    lit_status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
    one_way BOOLEAN,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_road_segments_geometry
    ON road_segments USING GIST (geometry);

CREATE INDEX IF NOT EXISTS idx_road_segments_city_highway
    ON road_segments (city_code, highway_type);

CREATE UNIQUE INDEX IF NOT EXISTS uq_road_segments_source_ext_id
    ON road_segments (city_code, data_source_id, external_source_id)
    WHERE external_source_id IS NOT NULL;

CREATE TABLE IF NOT EXISTS emergency_pois (
    id BIGSERIAL PRIMARY KEY,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    data_source_id BIGINT NOT NULL REFERENCES data_sources(id),
    external_source_id VARCHAR(120),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    source_updated_at TIMESTAMPTZ,
    name VARCHAR(200) NOT NULL,
    category VARCHAR(40) NOT NULL,
    coordinates geography(Point, 4326) NOT NULL,
    phone VARCHAR(50),
    address VARCHAR(300),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_emergency_pois_coordinates
    ON emergency_pois USING GIST (coordinates);

CREATE INDEX IF NOT EXISTS idx_emergency_pois_city_category
    ON emergency_pois (city_code, category);

CREATE UNIQUE INDEX IF NOT EXISTS uq_emergency_pois_source_ext_id
    ON emergency_pois (city_code, data_source_id, external_source_id)
    WHERE external_source_id IS NOT NULL;
