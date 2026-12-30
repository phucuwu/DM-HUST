# QA assets for the release candidate (S3-F22, WBS 3.04)

This folder holds what runs **outside** the backend and frontend builds for the system test, the load test and the user acceptance test of Sprint 3. It is defined in [`specs/022-s3-system-acceptance-test/`](../specs/022-s3-system-acceptance-test/) and was agreed by A in record S3-02 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`). The system tests themselves are JUnit tests in `backend/src/test/java/vn/edu/hust/dmhust/system/` and run in `./mvnw verify`.

| Folder | What | Spec |
| --- | --- | --- |
| `report/` | `pass_rate.py`: test execution report and pass rate of one run | US-S3-F22-002 |
| `load/` | k6 scripts, the resource-limited compose file, integrity checks | US-S3-F22-003 |
| `seed/` | deterministic generator of the synthetic load dataset | AC-S3-F22-003-05 |

## Rules

- **Synthetic data only.** Every account the seed or a test creates uses `example.invalid`. Never load the seed into a database that holds real people's data; the generated SQL refuses any database whose name does not end in `_load`, or that has accounts other than the bootstrap administrator.
- **No secret in the repository.** Passwords, signing keys and database passwords come from the environment. Put them in your shell or an untracked file, never in this folder.
- **Never lower a security control to reach a threshold** (AC-S3-F22-003-06). A missed threshold is reported as missed.
- **The load test of record runs on A's machine only** (record S3-02, Q-1): app and PostgreSQL limited to 4 CPUs / 8 GiB together, k6 on the host, no other build or test running. A staging run is a smoke run (at most 50 VUs) and is never 3.04's result.
- **Humans fill UAT outcomes and sign-off.** An agent may prepare the forms and copy counts, nothing else.

## Environment variables

| Variable | Used by | Notes |
| --- | --- | --- |
| `LOAD_DB_PASSWORD`, `LOAD_DB_USER` (default `dms_load`), `LOAD_DB_PORT` (default 55432) | compose, psql | throwaway database `dms_load` |
| `DMS_JWT_SIGNING_KEY`, `DMS_RATE_LIMIT_KEY` | compose | any strong random values for the load stack |
| `DMS_LOAD_ADMIN_PASSWORD` | compose | bootstrap administrator of the load stack |
| `DMS_LOAD_STUDENT_PASSWORD` | k6 | the password whose hash the seed uses (see `seed/README.md`) |
| `BASE_URL` | k6 | default `http://localhost:8080` |
| `LOAD_DB_URL` | psql | e.g. `postgresql://dms_load:$LOAD_DB_PASSWORD@localhost:55432/dms_load` |

## Deviations from production settings (repeat them in the load report)

| ID | Setting | Why | Effect on the result |
| --- | --- | --- | --- |
| D-1 | `DMS_COOKIE_SECURE=false` | The stack serves plain HTTP on loopback; k6 does not send `Secure` cookies over HTTP | Transport flag only; authentication, CSRF, session checks, hashing and rate limits are unchanged |
| D-2 | `DMS_DB_POOL_MAX_SIZE=30` | Contract load-profile.md (default 10) | Tuning by environment, no code change |

## Run order (load test of record, A's machine)

```sh
# 0. quiet machine: no other Docker build, Maven run or agent; Docker VM 4 CPUs / 8 GiB
#    (WSL2 .wslconfig processors=4, memory=8GB); no LOAD_*_CPUS / LOAD_*_MEMORY overrides
docker compose -f qa/load/compose.yaml up -d --build
# 1. hash: see seed/README.md, then
python3 qa/seed/generate_seed.py --password-hash-file build/load-hash.txt --out build/load-seed.sql
psql "$LOAD_DB_URL" -v ON_ERROR_STOP=1 -f build/load-seed.sql
# 2. dry run (T028), then the run of record (T029)
PROFILE=dryrun k6 run --summary-export build/k6-dryrun.json qa/load/student-mix.js
k6 run --summary-export build/k6-summary.json qa/load/student-mix.js
psql "$LOAD_DB_URL" -X -A -t -f qa/load/integrity.sql
k6 run -e INTAKE_ID=... -e STAY_START=... -e STAY_END=... qa/load/intake-burst.js
psql "$LOAD_DB_URL" -X -A -t -f qa/load/integrity.sql
docker compose -f qa/load/compose.yaml logs app | grep -c '"level":"ERROR"'   # must be 0 (JSON logs)
docker compose -f qa/load/compose.yaml down -v
```

Write the result in `specs/022-s3-system-acceptance-test/reports/load-report-<date>.md` from `load-report-TEMPLATE.md`.

A first smoke of the kit (≤ 50 VUs, shared machine, not a result) is in `specs/022-s3-system-acceptance-test/reports/load-smoke-20261230.md`.

## Execution report

```sh
python3 qa/report/pass_rate.py \
  --registry docs/traceability/registry.json \
  --catalogue specs/022-s3-system-acceptance-test/contracts/system-test-catalogue.md \
  --junit backend/target/surefire-reports backend/target/failsafe-reports \
  --vitest frontend/target/junit.xml \
  --steps backend/target/system-test/steps.json \
  --ci backend-verify=PASS frontend-lint=PASS frontend-build=PASS frontend-test=PASS trace-strict=PASS \
  --defects build/defects.json --benchmarks build/benchmarks.json \
  --commit "$(git rev-parse HEAD)" --date 2027-01-05 \
  --command "./mvnw verify" --command "npm run test:ci" \
  --out specs/022-s3-system-acceptance-test/reports/execution-report-2027-01-05.md
python3 -m unittest discover -s qa/report/tests -p 'test_*.py'
node --test qa/load/tests/notices.test.mjs
```

All five CI components must be given and PASS; any other label is listed but never counts.

Exit code 0 = criterion met, 1 = not met, 2 = report stopped (a FAIL without a defect link).
