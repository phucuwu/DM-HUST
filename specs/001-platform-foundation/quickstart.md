# Quickstart validation: S1-F01

**Status:** runnable. §1–§3 were run by hand on 2026-11-21 on commit `6a0180b`; the results, including two adaptations and the findings, are in the T064 note of [tasks.md](tasks.md). §4 needs a real CI run (pull request), so it is NOT TESTED. Nothing here may be reported as PASS until it has actually run (Constitution VIII).

## Prerequisites

- JDK 21 and Docker, the only documented prerequisites (AC-S1-F01-001-01).
- `approval_ref` on the ACs being built (gate G4).
- A gate entry re-checking the `audit_event` changeset against ERD v1 §6–§7 (gate G6).

## 1. Automated proof (primary)

```text
cd backend
./mvnw -B verify
cd ..
python tools/traceability/traceability/trace.py --source-prefix backend/docs/ --strict validate
python tools/traceability/traceability/trace.py --source-prefix backend/docs/ --strict evidence --reports backend/target/surefire-reports backend/target/failsafe-reports
```

Expected:

- formatting check, unit tests (`*Test`) and Testcontainers integration tests (`*IT`) pass;
- a run that finds zero tests fails;
- every in-scope S1-F01 AC has a method-level `@Tag` test that passed.

## 2. Clean-clone setup (SC-001, target 15 minutes or less)

| # | Step | Expected | AC |
| --- | --- | --- | --- |
| 1 | `cp backend/.env.example backend/.env`, then fill `POSTGRES_*`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `.env` is ignored by git | AC-S1-F01-009-01, 009-03 |
| 2 | `docker compose -f backend/compose.yaml up -d` | PostgreSQL listens on `127.0.0.1:5432` only | AC-S1-F01-001-03 |
| 3 | `SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run` in `backend/` | Migrations applied once; startup succeeds | AC-S1-F01-007-01 |
| 4 | `curl -s localhost:8080/actuator/health/readiness` | `{"status":"UP"}` and nothing else | AC-S1-F01-008-03 |
| 5 | Restart the service | Zero changesets applied | AC-S1-F01-007-02 |
| 6 | `curl -i localhost:8080/api/anything` | 401 in the error envelope | AC-S1-F01-003-05 |
| 7 | `curl -i localhost:8080/v3/api-docs` under `local` | 200, `paths` empty | AC-S1-F01-008-01, 003-06 |
| 8 | Restart with no profile and repeat step 7 | Denied, no content | AC-S1-F01-008-02 |
| 9 | `curl -i localhost:8080/actuator/env` | Denied or 404, no content | AC-S1-F01-008-04 |
| 10 | `curl -i -H 'Origin: https://evil.example' localhost:8080/api/anything` | No `Access-Control-Allow-Origin` | AC-S1-F01-008-05 |
| 11 | `docker compose stop` while the service runs, then repeat step 4 | 503 `{"status":"DOWN"}`, no details | AC-S1-F01-008-03 |
| 12 | Restart with a wrong `DB_PASSWORD` | Non-zero exit; database connection error; password in no log line | AC-S1-F01-009-02 |

Repeat steps 1–4 from a clean state; the result must be the same (AC-S1-F01-009-01). Record the elapsed time for SC-001.

## 3. Container image

```text
docker build -t dms-backend:local backend
docker run --rm --network host -e DB_URL=… -e DB_USERNAME=… -e DB_PASSWORD=… dms-backend:local
```

Expected: `id -u` inside the container is not 0; readiness UP; `/api/anything` returns 401 (AC-S1-F01-010-01). Shared-dev deployment is deferred (AC-S1-F01-010-02, BQ-14).

## 4. CI

Open a pull request that adds a deliberately failing test. Expected:

- the `verify` job fails and names the test;
- the final packaging step is skipped after a test failure (AC-S1-F01-001-04);
- the run has zero downloadable artifacts. The traceability gate reads JUnit XML on the CI runner (AC-S1-F01-001-07).

Run the `docker-unavailable` job: it passes only because Maven failed (AC-S1-F01-001-05).

## Evidence to keep

- JUnit XML and the CI run URL with the commit SHA.
- `trace.py evidence` output.
- The SC-001 timing.
- Every step above that was NOT TESTED, with the reason.
