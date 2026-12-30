# Quickstart: validate S3-F20

Run from the repository root unless a folder is named. Docker is needed for the backend checks.

## 1. Flaky tests (US-S3-F20-002)

```sh
cd backend
./mvnw spotless:apply
# DEF-01: the class alone, 20 times
for i in $(seq 1 20); do ./mvnw -q test-compile failsafe:integration-test failsafe:verify -Dit.test=DeliveryRetryIT || break; done
# DEF-02: the full check, 5 runs in a row on the reference machine
for i in 1 2 3 4 5; do ./mvnw -B clean verify -Dit.test='*IT,!ContainerImageIT' || break; done
```

Expected: every run passes; the JUnit XML of each run has the same executed-test count and no skipped test.

Proof of DEF-01's fix: a local, uncommitted 3-second sleep at the end of the class's `@BeforeEach` still lets the class pass.

## 2. Frontend fixes (US-S3-F20-003 to -005)

```sh
cd frontend
npm ci
npm run lint && npm run build && npm run test:ci
npm test -- -t "AC-S3-F20"
```

Expected: every test named `AC-S3-F20-…` passes, including the error-catalogue coverage test (AC-S3-F20-004-05) and the per-route accessibility test (AC-S3-F20-005-02, jsdom layer).

## 3. UI test run (US-S3-F20-006)

1. `cd backend && docker compose up -d && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local`.
2. `cd frontend && npm run dev`; sign in with the seed accounts of each role (`backend/README.md`, `frontend/README.md`).
3. Follow the matrix and checklist in [contracts/ui-test-log-format.md](./contracts/ui-test-log-format.md); write the run into `ui-test-log.md`.
4. For C3, force the error state by stopping the backend while the page is open; for the time-limit check, use DevTools network throttling "Offline" after load.
5. For C9, run the axe browser extension at V1 and V4.

Expected: every row is complete; every FAIL has a register ID and a screenshot.

## 4. Register closure (US-S3-F20-001)

Open `defect-register.md`; check that the summary counts match the rows and that every `fixed` row has a merged PR and evidence, every `wont_fix` and `not_a_defect` row a decision by A or the lead.

## 5. Traceability

```sh
python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
```

Until the checker supports S3 IDs (OPEN-F20-4), S3-F20 is not in `registry.json`; the proposed entries are in `registry.proposed-delta.json`. The command must still pass on the unchanged registry.
