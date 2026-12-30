# SaforaAI — Development Progress

## Completed Phases

- [x] **Phase 1 — Foundation:** Java 21, Spring Boot 4.0.11, `dev`/`prod` profiles, Pune `RegionProperties`, structured logging, `GlobalExceptionHandler`, `/api/health`.
- [x] **Phase 2 — Database & Location:** PostgreSQL 17 + PostGIS 3.5, Flyway `V1`, Hibernate Spatial, `Location` entity (`geography(Point, 4326)`), `/api/locations` CRUD & `ST_DWithin` queries.
- [x] **Phase 3 — Geospatial Data Foundation:** Flyway `V2`, `data_sources`, `streetlights` (`geography(Point, 4326)`), `road_segments` (`geometry(LineString, 4326)`), `emergency_pois` (`geography(Point, 4326)`), `GIST` & partial unique indexes, CSV & GeoJSON import pipeline with deduplication, `/api/geospatial/**` endpoints.
- [x] **Phase 4 — Map & Routing Engine:** `RoutingProvider`, `OsrmRoutingClient` with timeouts, `RouteService`, `POST /api/routes/calculate`, `docker-compose.yml` OSRM service & `routing/prepare-pune-osrm.sh`.
- [x] **Phase 5 — Safety Scoring Engine:** Explainable `SafetyScoringService`, `POST /api/routes/compare` (Fastest/Safest/Balanced), uncertainty handling for missing/stale data, `docs/SAFETY_SCORING.md`.
- [x] **Phase 6 — Python ML Microservice:** `ml-service/` FastAPI + Scikit-learn pipeline (`/health`, `/predict-risk`, `/train`), explicit `MODEL_NOT_TRAINED` state when no verified dataset is trained, `MlRiskAssessmentProvider` in Spring Boot.
- [x] **Phase 7 — Authentication & User Management:** Flyway `V3`, `users` & `refresh_tokens`, BCrypt hashing, JWT access tokens + refresh-token rotation, `/api/auth/**`, `/api/users/me`.
- [x] **Phase 8 — Flutter Mobile Application:** Complete 18-screen Material 3 app in `mobile/` with OpenStreetMap, route comparison, safety explanation, emergency POIs, Safety Circle, Journey Sharing, and SOS.
- [x] **Phase 9 — SOS & Safety Features:** Flyway `V4`, trusted contacts, consent-gated journey sharing, confirmation-gated SOS events with honest `RECORDED_PENDING_DISPATCH` delivery state.
- [x] **Phase 10 — Testing, Security & Deployment:** Dockerfiles, `docker-compose.yml` full-stack profiles, `.env.example`, READMEs, API docs, and full test verification.

## External Dependencies & Remaining User Actions (Non-Code)
1. **OSRM Map Data:** Run `./routing/prepare-pune-osrm.sh` (downloads Maharashtra OSM `.pbf`) and `docker compose --profile routing up -d osrm` to enable live OSRM routing.
2. **Real Pune Datasets:** Import verified OpenStreetMap/PMC streetlights, road segments, and emergency POIs via `GeospatialImportService` (no fake data was seeded).
3. **ML Training Data:** Supply verified labeled risk data to `POST /train` on `ml-service` before enabling `ML_SERVICE_ENABLED=true`.
4. **SOS SMS/Push Dispatch:** Configure an external SMS/push provider (e.g., Twilio/FCM) to transition `SosDeliveryStatus` from `RECORDED_PENDING_DISPATCH` to `DISPATCHED_TO_CONTACTS`.
5. **Production Secrets:** Set `DB_PASSWORD` and `JWT_SECRET` (min 32 chars) via environment variables before running the `prod` profile.
