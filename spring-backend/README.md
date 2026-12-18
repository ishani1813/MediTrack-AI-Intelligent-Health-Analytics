# MediTrack Spring Boot API (migration in progress)

Spring Boot 3 / Java 21 port of the FastAPI backend. Goal: the existing React frontend works unchanged.

## Status

| Area | Status |
|---|---|
| Project skeleton, Flyway baseline, JPA entities | done |
| JWT auth (same HS256 token format as FastAPI), BCrypt, RBAC | done |
| `/auth/register`, `/auth/login` | done |
| `/patients/` CRUD, `/patients/{id}/records` | done |
| `/predict/risk`, `/predict/history/{id}` | done (Spring calls Python `/internal/predict`, caches in Redis) |
| `/triage/symptom` | done (Spring calls Python `/internal/triage`) |
| `/analytics/dashboard`, `/analytics/cohort` | done (JPQL + one native query; dashboard cached 120 s in Redis) |
| Redis caching (predictions) | done |
| Testcontainers integration tests, CI job, compose service | done (see "Tests, CI and Docker") |

Auth, patients and records are verified against the real database and FastAPI tokens. Predict/triage/Redis were added later and need their own check (see below).

## Run

```bash
docker compose up -d mysql redis          # from repo root; MySQL is on host port 3307
export JWT_SECRET='<same value as the FastAPI .env, at least 32 characters>'
cd spring-backend && mvn spring-boot:run   # http://localhost:8080
```

The FastAPI container currently publishes host port 8080 too. Stop it, or run Spring with
`--server.port=8081` and point `VITE_API_URL` at it.

**Compatibility check:** log in through FastAPI, copy the token, call Spring with it:
`curl -H "Authorization: Bearer <token>" http://localhost:8081/patients/`.
A 200 means signing, claims and roles are compatible.

## Decisions worth being able to explain

- **Hibernate never touches the schema** (`ddl-auto: none`). Flyway owns it. `V1__baseline.sql` is
  `docker/mysql_init.sql` minus `CREATE DATABASE`/`USE`; `baseline-on-migrate` treats an existing DB as V1.
- **Plain FK ids instead of `@ManyToOne`.** The API never needs parent objects, so no lazy loading or N+1.
- **Trailing slashes kept** (`/patients/`) because Axios calls them that way and Spring 6 no longer
  treats `/patients` and `/patients/` as the same route.
- **snake_case JSON** via `spring.jackson.property-naming-strategy`.
- **Errors are `{"detail": ...}`**, the shape the React app reads.
- **Stateless JWT filter**, no DB hit per request, like FastAPI's `get_current_user`.

## Tests, CI and Docker

- `mvn test`: fast unit tests (JWT, bcrypt compatibility, cache key, analytics maths). No Docker needed.
- `mvn verify`: also runs `ApiIT` (failsafe), which starts a real MySQL and Redis with Testcontainers
  (Docker required) and mocks only the Python model service. It covers registration rules, login errors,
  role checks, patient and record creation, DB-generated timestamps, 422/404 shapes, prediction caching in
  Redis, the 503 path when Python is down, and the analytics endpoints.
- `.github/workflows/spring-ci.yml` runs `mvn verify` on Java 21 for every push to `main`/`dev` and every
  pull request that touches `spring-backend/`.
- Run the API in Docker next to the existing stack (opt-in; stop a local `mvn spring-boot:run` first):
  `docker compose -f docker-compose.yml -f docker-compose.spring.yml up -d --build spring-backend`
  (host port 8081; it needs `JWT_SECRET` and `INTERNAL_API_KEY` in `.env`).

## Calling the Python model service

Python exposes `POST /internal/predict` and `POST /internal/triage` (no DB, no JWT, header `X-Internal-Key`).
Set the same `INTERNAL_API_KEY` in `.env` (read by FastAPI) and in the shell that runs Spring.
If Python is down Spring returns 503 `{"detail":"ML service unavailable"}`; Redis being down only disables caching.
The Python call happens outside any DB transaction. `/predict/risk` also checks that `health_record_id` belongs to `patient_id`.

## Security notes

Both backends (FastAPI and Spring) now enforce these. Spring's behaviour is covered by the Testcontainers integration tests
(`ApiIT`). On the FastAPI side only the access-decision logic is unit-tested (`backend/tests/test_access.py`); its routes have
no HTTP-level tests for this yet.

1. **No self-registration as `admin`.** `/auth/register` returns 403 for `role: "admin"`. (It used to accept any role from
   the request body.) Self-registering as `doctor` still grants access to all patients; decide whether that is acceptable
   before deploying publicly.
2. **No cross-patient access (IDOR).** Staff (doctor, admin) can access any patient. A `patient` user can only access the
   patient row whose `user_id` equals their own id, for `/patients/{id}`, `/patients/{id}/records`,
   `/predict/history/{id}`, `/predict/risk` and `/triage/symptom` with a `patient_id`. Nothing in the API links a user to a
   patient row yet (no endpoint sets `patients.user_id`), so patient-role users currently cannot read any patient data.
3. **Prediction inputs:** a `health_record_id` must belong to the `patient_id` being predicted.
4. **Weak secrets:** `config.py` defaults `JWT_SECRET` to `change-me-in-production` (23 chars). Spring refuses secrets under
   32 bytes at startup. Generate one: `openssl rand -base64 48`.
5. Role changes only take effect when a token expires (24 h by default); there is no revocation.

## Next: ML and triage without a rewrite

`predict.py` and `triage.py` mix DB access with model calls. Split them:

- Python keeps only the pure functions `ml_service.predict(raw_input)` and `rag_service.triage(...)`,
  exposed as internal endpoints (`POST /internal/predict`, `POST /internal/triage`) on a private network.
- Spring validates the JWT, loads the patient and health record, calls Python with `RestClient`
  (timeout + fallback), saves the `predictions` / `triage_sessions` rows, caches in Redis and returns the
  same response shape as today.
