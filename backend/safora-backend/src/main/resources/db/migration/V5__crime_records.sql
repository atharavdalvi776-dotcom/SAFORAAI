-- Phase 5B: Crime-risk data foundation
-- Stores verified or reported crime incidents with spatial provenance for route risk evaluation.

CREATE TABLE IF NOT EXISTS crime_records (
    id BIGSERIAL PRIMARY KEY,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    data_source_id BIGINT NOT NULL REFERENCES data_sources(id),
    external_source_id VARCHAR(120),
    verification_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    source_updated_at TIMESTAMPTZ,
    coordinates geography(Point, 4326) NOT NULL,
    crime_category VARCHAR(64) NOT NULL,
    severity_weight INT NOT NULL DEFAULT 3 CHECK (severity_weight BETWEEN 1 AND 5),
    occurred_at TIMESTAMPTZ,
    locality VARCHAR(160),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_crime_records_coordinates
    ON crime_records USING GIST (coordinates);

CREATE INDEX IF NOT EXISTS idx_crime_records_city_code
    ON crime_records (city_code);

CREATE UNIQUE INDEX IF NOT EXISTS uq_crime_records_source_ext_id
    ON crime_records (city_code, data_source_id, external_source_id)
    WHERE external_source_id IS NOT NULL;
