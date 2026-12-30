# SaforaAI External Integrations Security & Reliability Audit

## 1. OpenStreetMap Nominatim (`NominatimGeocodingClient`)
- **Usage Policy & User-Agent:** Sends a configurable `User-Agent` (`NOMINATIM_USER_AGENT`, default `SaforaAI/0.1.0 (contact@safora.local)`). Set a real contact email in production.
- **Request Throttling:** Enforces a synchronized minimum `1100ms` interval between outbound requests (`<= 1 req/s`).
- **Caching:** Uses a bounded in-memory TTL cache (`15 minutes`, max `500` entries) keyed by normalized `(query, limit)` to avoid repeated upstream calls.
- **Timeouts & Errors:** `3s` connect / `5s` read timeouts; `4xx`/`5xx`/network errors log a warning without leaking secrets and return an empty list gracefully.

## 2. OpenStreetMap Overpass (`OverpassSyncService`)
- **Rate Limits & Retry:** Retries up to 3 attempts with exponential backoff (`500ms`, `1000ms`) on transient HTTP `429`/`5xx`/network errors.
- **Timeout Handling:** `5s` connect / `15s` read timeouts and `[timeout:25]` in Overpass QL.
- **Duplicate Prevention & Attribution:** Uses `osm-node-<id>` as `external_source_id` against `uq_emergency_pois_source_ext_id`, and records `ODbL 1.0` license + source URL in `data_sources`.

## 3. Twilio Programmable Messaging (`TwilioSosNotificationDispatcher`)
- **Credential Security:** `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM_NUMBER` are read exclusively from environment variables and never logged or exposed to Flutter.
- **Delivery Status Tracking:** Tracks `RECORDED_PENDING_DISPATCH` (when unconfigured/disabled), `DISPATCHED_TO_CONTACTS`, and `DELIVERY_FAILED`.
- **Duplicate SOS Prevention:** `SafetyCircleService.triggerSos` deduplicates repeated `ACTIVE` SOS triggers within `60 seconds` so double-taps do not send duplicate SMS alerts.
- **Indian SMS Delivery Requirements (TRAI DLT):** Sending transactional/emergency SMS to `+91` numbers in India requires **TRAI DLT registration** (Entity ID, approved Sender ID/Header, and pre-approved Message Template ID) configured in Twilio before enabling production SMS dispatch.

## 4. Firebase Cloud Messaging (FCM)
- **Backend/Client Separation:** No Firebase service-account keys are stored in Flutter or Git. Only the backend should hold the Firebase Admin SDK service-account JSON (via `GOOGLE_APPLICATION_CREDENTIALS` env var).
- **Device Token Handling:** When FCM is enabled in a future release, device tokens must be stored per authenticated user in a dedicated `device_tokens` table and rotated/removed on logout.

## 5. Repository & Secret Hygiene
- Root `.gitignore` excludes `.env`, `.env.*`, `*.pem`, `*.key`, `*firebase-adminsdk*.json`, `google-services.json`, `GoogleService-Info.plist`, `.venv/`, and `routing/data/`.
- `RequestLoggingFilter`, `AuthService`, and `TwilioSosNotificationDispatcher` never log passwords, JWTs, refresh tokens, or API secrets.
