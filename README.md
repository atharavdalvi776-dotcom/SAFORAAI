# SaforaAI — Safety-Focused Navigation Application

SaforaAI helps users in the **Pune Metropolitan Region** (and future cities) compare **Fastest**, **Safest**, and **Balanced** routes using transparent, evidence-based safety context—without ever claiming a route is guaranteed safe.

## Architecture
- **Mobile (`mobile/`):** Flutter (Material 3, OpenStreetMap via `flutter_map`, Provider state management)
- **Backend (`backend/safora-backend/`):** Java 25, Spring Boot 4.0.11, Spring Data JPA, Hibernate Spatial, Flyway, Spring Security (JWT)
- **Database (`docker-compose.yml`):** PostgreSQL 17 + PostGIS 3.5 (`SRID 4326`)
- **Routing (`routing/`):** OSRM (`prepare-pune-osrm.sh`)
- **ML Risk Service (`ml-service/`):** Python 3.12, FastAPI, Scikit-learn, Pydantic

## Quick Start
1. Start PostgreSQL + PostGIS:
   ```bash
   docker compose up -d postgres
   ```
2. Run Backend Tests & Server:
   ```bash
   ./backend/safora-backend/mvnw -f backend/safora-backend/pom.xml clean test
   ./backend/safora-backend/mvnw -f backend/safora-backend/pom.xml spring-boot:run
   ```
3. Run Python ML Service Tests:
   ```bash
   ml-service/.venv/bin/pytest -c ml-service/pytest.ini ml-service/tests
   ```
4. Run Flutter Checks:
   ```bash
   cd mobile && flutter analyze && flutter test
   ```

See [docs/API.md](docs/API.md), [docs/GEOSPATIAL_DATA_MODEL.md](docs/GEOSPATIAL_DATA_MODEL.md), [docs/SAFETY_SCORING.md](docs/SAFETY_SCORING.md), and [docs/PROGRESS.md](docs/PROGRESS.md).
