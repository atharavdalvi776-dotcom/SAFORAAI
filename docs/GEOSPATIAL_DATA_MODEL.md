# SaforaAI Geospatial Data Model & Import Guide

## 1. Spatial Types & Coordinate System
All geospatial tables use **WGS84 (`SRID 4326`)**:
- **Point entities** (`streetlights`, `emergency_pois`, `locations`) use **`geography(Point, 4326)`** so `ST_DWithin` and `ST_Distance` operate directly in meters.
- **Road segments** (`road_segments`) use **`geometry(LineString, 4326)`** for fast bounding-box intersection (`ST_Intersects`) and OSRM/network alignment, with `::geography` casts when meter-accurate distance queries are needed.

All tables include `city_code` (default `pune`) so the schema supports Pune Metropolitan Region at launch and scales cleanly to additional cities.

## 2. Data Provenance (`data_sources`)
Every imported record references `data_sources(id)` and stores:
- **Dataset metadata:** `code`, `name`, `license`, `source_url`, `coverage_region`
- **Sync tracking:** `last_imported_at`, `sync_status` (`NEVER_SYNCED`, `SYNCING`, `SUCCEEDED`, `FAILED`)
- **Per-record provenance:** `external_source_id`, `source_updated_at`, `verification_status` (`UNVERIFIED`, `VERIFIED`, `NEEDS_REVIEW`, `DEPRECATED`)

### Deduplication & Missing External IDs
- When `external_source_id` is present, partial unique indexes on `(city_code, data_source_id, external_source_id) WHERE external_source_id IS NOT NULL` guarantee idempotent upserts on re-import.
- When `external_source_id` is missing, records are stored with `external_source_id = NULL` rather than treating geometry alone as a permanent unique identifier.

### Lighting Independence Rule
`road_segments.lit_status` (`YES`, `NO`, `UNKNOWN`) reflects **only** the road dataset's own lighting attribute. It is never inferred from nearby `streetlights` records, and missing data is represented as `UNKNOWN` rather than assumed unsafe.

## 3. Import Formats (`GeospatialImportService`)

### Streetlights CSV
Expected header columns:
```csv
external_source_id,latitude,longitude,operational_status,lamp_type,verification_status,source_updated_at
```

### Emergency POIs & Road Segments GeoJSON
Standard GeoJSON `FeatureCollection`:
- **Emergency POIs:** `Point` features with `id` (or `properties.external_source_id`) and `properties`: `name`, `category` (`POLICE_STATION`, `HOSPITAL`, `CLINIC`, `FIRE_STATION`, `PHARMACY`, `OTHER_EMERGENCY`), `phone`, `address`, `verification_status`, `source_updated_at`.
- **Road Segments:** `LineString` features with `id` (or `properties.external_source_id`) and `properties`: `highway` (or `highway_type`), `name`, `lit` (`yes`/`no`), `oneway` (`true`/`false`), `verification_status`, `source_updated_at`.
