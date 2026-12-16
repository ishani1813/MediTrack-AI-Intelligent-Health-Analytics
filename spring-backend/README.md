# MediTrack Spring Boot API (migration in progress)

Spring Boot 3 / Java 21 port of the FastAPI backend. Goal: the existing React frontend works unchanged.

## Status

| Area | Status |
|---|---|
| Project skeleton, Flyway baseline, JPA entities | done |
| JWT auth (same HS256 token format as FastAPI), BCrypt, RBAC | done |
| `/auth/register`, `/auth/login` | done |
| `/patients/` CRUD, `/patients/{id}/records` | done |
| `/predict/risk`, `/predict/history/{id}` | TODO (needs Python internal service, see below) |
| `/triage/symptom` | TODO (same) |
| `/analytics/dashboard`, `/analytics/cohort` | TODO (plain SQL aggregation, portable) |
| Redis caching | TODO |
| Testcontainers integration tests, CI job | TODO |

**Not compiled or run yet.** It was written without access to Maven Central. First thing to do:
`./mvnw verify` (or `mvn verify`) and fix whatever the compiler says. The two unit tests
(`JwtServiceTest`, `PasswordCompatTest`) use a real python-jose token and a real passlib hash.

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

## Known issues inherited from the FastAPI version

1. **Anyone could self-register as `admin`** (`role` came from the request body). Changed here: admin
   self-registration returns 403. Self-registering as `doctor` still grants access to all patients;
   decide whether that is acceptable before deploying.
2. **IDOR:** `GET /patients/{id}`, `/patients/{id}/records` and `/predict/history/{id}` only require a
   valid token, so a `patient` user can read any patient. Kept for parity, flagged in code.
3. **Weak default secret:** `config.py` defaults `JWT_SECRET` to `change-me-in-production` (23 chars).
   Spring refuses secrets under 32 bytes at startup. Generate one: `openssl rand -base64 48`.
4. Role changes only take effect when a token expires (24 h by default); there is no revocation.

## Next: ML and triage without a rewrite

`predict.py` and `triage.py` mix DB access with model calls. Split them:

- Python keeps only the pure functions `ml_service.predict(raw_input)` and `rag_service.triage(...)`,
  exposed as internal endpoints (`POST /internal/predict`, `POST /internal/triage`) on a private network.
- Spring validates the JWT, loads the patient and health record, calls Python with `RestClient`
  (timeout + fallback), saves the `predictions` / `triage_sessions` rows, caches in Redis and returns the
  same response shape as today.
