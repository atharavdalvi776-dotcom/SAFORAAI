# SaforaAI Spring Boot Backend

Java 21 + Spring Boot 4.0.11 orchestration backend for authentication, geospatial storage/queries, OSRM routing, explainable safety scoring, ML risk integration, and Safety Circle/SOS workflows.

## Run Locally
```bash
./mvnw clean test
./mvnw spring-boot:run
```

Default profile is `dev` (`application-dev.properties`). For production, set `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`.
