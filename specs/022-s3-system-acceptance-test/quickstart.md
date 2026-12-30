# Quickstart: validating S3-F22

Nothing here runs yet: the tests and scripts are planned in [tasks.md](tasks.md) and wait for A's answers. Commands are the intended ones; paths under `qa/` are pending Q-9.

## 1. System tests (AC-001-xx)

Prerequisites: Docker running (Testcontainers), a clean checkout of the release-candidate commit.

```sh
cd backend
./mvnw spotless:apply
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='*JourneyIT,LastBedRaceIT,JourneyBlockedStepIT'
```

Expected: each J1/J2 step PASS, or SKIPPED with `target/system-test/steps.json` naming the missing route (BLOCKED) — on `dd1c2590` that is J1.6 onward (OPEN-2, OPEN-7). Then the full `./mvnw verify`, which includes them.

## 2. Execution report (AC-002-xx)

```sh
python3 qa/report/pass_rate.py \
  --registry docs/traceability/registry.json \
  --junit backend/target/failsafe-reports backend/target/surefire-reports \
  --vitest frontend/target/junit.xml \
  --steps backend/target/system-test/steps.json \
  --catalogue specs/022-s3-system-acceptance-test/contracts/system-test-catalogue.md \
  --commit "$(git rev-parse HEAD)" --out specs/022-s3-system-acceptance-test/reports/execution-report-<date>.md
python3 -m unittest discover -s qa/report/tests -p 'test_*.py'
```

Expected: counts per outcome, pass rate, verdict line per [contracts/reports.md](contracts/reports.md). The Tester then adds defect links and the benchmark table and asks a human to review.

## 3. Load test (AC-003-xx), on the environment of record

```sh
# A's machine; values from the environment, never committed
export DMS_LOAD_STUDENT_PASSWORD=... DMS_JWT_SIGNING_KEY=... POSTGRES_PASSWORD=...
docker compose -f qa/load/compose.yaml up -d            # app 2.5 CPU/3 GiB, db 1.5 CPU/5 GiB
python3 qa/seed/generate_seed.py --seed 20261230 --out build/load-seed.sql
psql "$LOAD_DB_URL" -f build/load-seed.sql              # refuses a database not named *_load
k6 run --summary-export build/k6-summary.json qa/load/student-mix.js
psql "$LOAD_DB_URL" -f qa/load/integrity.sql
k6 run qa/load/intake-burst.js && psql "$LOAD_DB_URL" -f qa/load/integrity.sql
```

Expected: k6 exits 0 only if every threshold of [contracts/load-profile.md](contracts/load-profile.md) passes; each integrity line prints PASS. Close other heavy programs; a run on a loaded machine is discarded and repeated.

Staging smoke (separate section of the load report): `k6 run -e BASE_URL=<staging URL> qa/load/smoke.js`.

## 4. UAT (AC-004-xx)

1. Tester prepares synthetic accounts per role on the UAT environment (Q-12) and prints `reports/uat-script.md`.
2. Each participant executes the scenarios and fills `reports/uat-outcomes.md` themselves.
3. The signer reads the outcome summary and fills `reports/uat-signoff.md`.
4. The Tester records the signed decision in a new approval record (A's step); the agent does not.
