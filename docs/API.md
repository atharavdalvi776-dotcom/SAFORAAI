# SaforaAI REST API Reference

## Public Endpoints
- `GET /api/health` — Application status
- `POST /api/auth/register` — Register user, returns JWT `accessToken` & `refreshToken`
- `POST /api/auth/login` — Authenticate user
- `POST /api/auth/refresh` — Rotate refresh token
- `POST /api/auth/logout` — Revoke refresh token
- `GET /api/geospatial/streetlights/nearby?latitude=&longitude=&radiusMeters=`
- `GET /api/geospatial/emergency-pois/nearby?latitude=&longitude=&radiusMeters=&category=`
- `GET /api/geospatial/road-segments?minLatitude=&maxLatitude=&minLongitude=&maxLongitude=`
- `POST /api/routes/calculate` — Candidate routes with PostGIS corridor counts
- `POST /api/routes/compare` — Fastest, Safest, and Balanced routes with explainable safety scores
- `POST /api/routes/reroute` — Recalculate safety-scored routes from a user's live GPS position
- `GET /api/journeys/shared/{shareCode}` — Read live shared journey by share code

## Authenticated Endpoints (`Authorization: Bearer <token>`)
- `GET /api/users/me`, `PUT /api/users/me`
- `GET /api/trusted-contacts`, `POST /api/trusted-contacts`, `DELETE /api/trusted-contacts/{id}`
- `POST /api/journeys/start` (requires `consentGiven: true`), `POST /api/journeys/{id}/location`, `POST /api/journeys/{id}/complete`, `GET /api/journeys/active`
- `POST /api/sos/trigger` (requires `confirmed: true`), `POST /api/sos/{id}/resolve`, `GET /api/sos/history`
- `POST /api/admin/geospatial/import/streetlights/csv` — Multipart CSV import for streetlights (`file`, `sourceCode`, `sourceName`, optional `license`, `sourceUrl`, `cityCode`)
- `POST /api/admin/geospatial/import/crime-records/csv` — Multipart CSV import for crime-risk records (`file`, `sourceCode`, `sourceName`, optional `license`, `sourceUrl`, `cityCode`)
