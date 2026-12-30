CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS locations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    city_code VARCHAR(50) NOT NULL DEFAULT 'pune',
    coordinates geography(Point, 4326) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_locations_coordinates
    ON locations USING GIST (coordinates);

CREATE INDEX IF NOT EXISTS idx_locations_city_code
    ON locations (city_code);
