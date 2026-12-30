# Tasks: S3-F22 system test, load test and UAT

**Input**: [spec.md](spec.md) revision 1, [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md).

**Start condition.** Met: A answered the ask sheet and the answers are recorded in record S3-02 (all 23 ACs `ready`). An answer that changes a draft assumption changes the spec first, then these tasks. Tasks marked **(technical)** change no business behaviour and may start earlier only if A says so.

**Tests.** S3-F22 *is* tests; its own tooling gets tests too (Python `unittest` for `qa/`, JUnit for the BLOCKED handling). Each JUnit test method carries method-level `@Tag("AC-S3-F22-…")`; no class-wide AC tag (constitution §IX). Traceability tags in each task follow `docs/traceability/TRACEABILITY_CONTRACT.md` rule 6.

**Format**: `- [ ] Txxx [P?] [USn?] [US-…][AC-…] description, path`. No BR applies (basis WBS/DECISION).

**Progress (2026-12-30, branch `feat/s3-f22-system-tests`):** see [implementation-progress.md](implementation-progress.md). Ticked tasks are written and their own tests pass; BLOCKED stubs (T009 to T011, T014) and human or reference-machine steps stay open.

## Phase 1: Setup

- [x] T001 (technical) Create the `qa/` skeleton with `qa/README.md` stating purpose, the no-real-data rule, environment variables (`DMS_LOAD_STUDENT_PASSWORD`, `LOAD_DB_URL`, never committed) and links to this feature, in `qa/README.md` (Q-9)
- [x] T002 [P] (technical) Create blank report templates exactly as [contracts/reports.md](contracts/reports.md): `specs/022-s3-system-acceptance-test/reports/execution-report-TEMPLATE.md`, `load-report-TEMPLATE.md`, `uat-outcomes.md`, `uat-signoff.md` — decision, name, date and signature fields left empty
- [x] T003 [P] (technical) Add `build/` outputs of `qa/` (`build/load-seed.sql`, `build/k6-summary.json`) to the root `.gitignore`, in `.gitignore`

## Phase 2: Foundational (blocks US-001)

- [x] T004 (technical) [US-S3-F22-001][AC-S3-F22-001-07] Write `JourneySupport`: actors (bootstrap admin, Accommodation Staff, Finance Staff, students S and T) created through routes or the existing `IdentityFixtures` staff fixtures only; a route check against the running application's request mappings; a step log written to `backend/target/system-test/steps.json` with fields `case_id`, `step`, `outcome` (`PASS`/`BLOCKED`), `missing`, `depends_on`; on a missing route, log BLOCKED for the step and its dependants and abort with a JUnit assumption failure, in `backend/src/test/java/vn/edu/hust/dmhust/system/JourneySupport.java`
- [x] T005 [US-S3-F22-001][AC-S3-F22-001-07] TC-S3-F22-001-25: test that a step naming a non-existent route is reported SKIPPED, logged BLOCKED with its dependants, and never PASS, in `backend/src/test/java/vn/edu/hust/dmhust/system/JourneyBlockedStepIT.java`
- [x] T006 (technical) Add a job-trigger helper to `JourneySupport` that runs `InitialRankingJob`, `NoticeFeedJobs` and `ClearanceJobs` through their public run methods, and a `MutableClock` helper to move to a given Vietnam date, in `backend/src/test/java/vn/edu/hust/dmhust/system/JourneySupport.java`

**Checkpoint:** `JourneyBlockedStepIT` green; steps.json produced.

## Phase 3: US-S3-F22-001 — End-to-end journey as a system test (P1) 🎯 MVP

**Goal:** J1, J2, race, isolation and notices pass, or are BLOCKED with the missing item named.
**Independent test:** `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='*JourneyIT,LastBedRaceIT,JourneyBlockedStepIT'` on a clean checkout ([quickstart.md](quickstart.md) §1).

- [x] T007 [US1] [US-S3-F22-001][AC-S3-F22-001-01] TC-001-01 and 001-02: J1.1 register, sign in, submit profile with evidence; J1.2 profile approval — expected results from the S1-F02/S1-F03/S2-F12 ACs cited in the catalogue, in `backend/src/test/java/vn/edu/hust/dmhust/system/RegistrationToPaymentJourneyIT.java`
- [x] T008 [US1] [US-S3-F22-001][AC-S3-F22-001-01] TC-001-03 to 001-05: publish intake, submit application, approve, run ranking job, allocate, check in, in `RegistrationToPaymentJourneyIT.java`
- [ ] T009 (partly, 2026-12-31: prepare and read through the routes, the incomplete case asserted; issue BLOCKED by OPEN-7) [US1] [US-S3-F22-001][AC-S3-F22-001-01] TC-001-06: readings and month-end prepare/issue through the S2-F15 billing-batch routes; BLOCKED via `JourneySupport` until those routes exist (OPEN-7), in `RegistrationToPaymentJourneyIT.java`
- [ ] T010 [US1] [US-S3-F22-001][AC-S3-F22-001-01] TC-001-07 and 001-08: own invoice read, payment claim, receipt confirmation, posted balance 0 through S2-F16 routes; BLOCKED until merged (OPEN-2), in `RegistrationToPaymentJourneyIT.java`
- [ ] T011 [US1] [US-S3-F22-001][AC-S3-F22-001-05] TC-001-23: expected-values table (tariff, rent, readings, nights, room share) computed by hand in the test source, compared with the issued invoice and the balance after receipt, in `RegistrationToPaymentJourneyIT.java`
- [x] T012 [US1] [US-S3-F22-001][AC-S3-F22-001-03] TC-001-21: after the feed job, S has exactly one notice per in-scope outcome of the steps that ran; T has none, in `RegistrationToPaymentJourneyIT.java`
- [x] T013 [US1] [US-S3-F22-001][AC-S3-F22-001-04] TC-001-22: T requests S's profile, application, assignment, invoice, claim and notices by ID after each step that ran; each refused as the owning feature defines, no content, S unchanged, in `RegistrationToPaymentJourneyIT.java`
- [ ] T014 [P] [US1] [US-S3-F22-001][AC-S3-F22-001-02] TC-001-11 to 001-13: J2 checkout releases capacity; clearance not cleared with positive debt and a pending claim; cleared after receipt; billing and payment steps BLOCKED per OPEN-2/OPEN-7, in `backend/src/test/java/vn/edu/hust/dmhust/system/DepartureClearanceJourneyIT.java`
- [x] T015 [P] [US1] [US-S3-F22-001][AC-S3-F22-001-06] TC-001-24: two approved, ranked applications, one free bed, concurrent allocation through the API using `Race`; exactly one assignment, capacity never exceeded, in `backend/src/test/java/vn/edu/hust/dmhust/system/LastBedRaceIT.java`
- [ ] T016 [US1] Run `./mvnw spotless:apply` and the full `./mvnw verify` (Docker); record the outcome of each TC as PASS / FAIL / BLOCKED in `specs/022-s3-system-acceptance-test/implementation-progress.md`; add the new IT paths to any conformance exclusion only if a test requires it (none expected: no new routes)

**Checkpoint:** US-001 delivers 2.09's test evidence (Q-6).

## Phase 4: US-S3-F22-002 — Test execution report with a pass rate (P1)

**Goal:** a reproducible report and pass rate for one commit.
**Independent test:** run `qa/report/pass_rate.py` on fixture XML and check counts ([quickstart.md](quickstart.md) §2).

- [x] T017 [P] [US2] [US-S3-F22-002][AC-S3-F22-002-02] TC-002-02: unit tests with fixture XML: outcome mapping of [data-model.md](data-model.md) ("JUnit `skipped` and a step-log entry `BLOCKED`" → BLOCKED; "absent from every XML" → NOT RUN), rate exactly 95.0% → not met, 95.1% → met, 99% with one critical FAIL → not met, in `qa/report/tests/test_pass_rate.py`
- [x] T018 [P] [US2] [US-S3-F22-002][AC-S3-F22-002-01][AC-S3-F22-002-03][AC-S3-F22-002-04][AC-S3-F22-002-05] TC-002-01, 002-03 to 002-05: tests that the header has commit, environment, commands and XML SHA-256; missing or red CI precondition → "not met"; a FAIL without a defect link stops the report; each `performance` benchmark listed with a figure or NOT TESTED, in `qa/report/tests/test_report.py`
- [x] T019 [US2] [US-S3-F22-002][AC-S3-F22-002-01][AC-S3-F22-002-02] Implement `pass_rate.py`: read the catalogue part (a), the registry (release scope by the agreed rule; `test_links`), JUnit XML, Vitest XML (names starting with an AC ID), the step log; compute outcomes, counts, rate to one decimal and the verdict; write the report per [contracts/reports.md](contracts/reports.md); Python standard library only, in `qa/report/pass_rate.py`
- [ ] T020 [US2] [US-S3-F22-002][AC-S3-F22-002-03][AC-S3-F22-002-04] Release-candidate run: on the commit A names, collect CI XML, run `pass_rate.py`, add defect links (S3-F20 list) and the benchmark table from the `performance` runs (T021, which may run first), and hand the report to a human reviewer; save as `specs/022-s3-system-acceptance-test/reports/execution-report-<date>.md`
- [ ] T021 [P] [US2] [US-S3-F22-002][AC-S3-F22-002-05] On the reference environment, run `SignInPerformanceIT`, `StudentPerformanceIT`, `PostedBalanceQueryPerformanceIT` with `-Ddms.it.excludedGroups= -Dit.test=…`; record figures and targets, or NOT TESTED with the reason, in the execution report

## Phase 5: US-S3-F22-003 — Load of 1,000 to 3,000 concurrent students (P1)

**Goal:** a measured k6 result on the environment of record.
**Independent test:** seed, run, read thresholds ([quickstart.md](quickstart.md) §3).

- [x] T022 [P] [US3] [US-S3-F22-003][AC-S3-F22-003-05] TC-003-05: tests that the same seed yields byte-identical SQL, that the counts match [contracts/load-profile.md](contracts/load-profile.md) "Dataset", and that the generated SQL starts with a guard that aborts unless `current_database()` ends in `_load` and only the bootstrap administrator exists, in `qa/seed/tests/test_generate_seed.py`
- [x] T023 [US3] [US-S3-F22-003][AC-S3-F22-003-05] Implement `generate_seed.py` (seed 20261230; 6 buildings, 750 rooms, 3,000 beds; 3,000 Active Students with approved profiles and assignments; 5 months of readings, issued invoices, 10 notices each; 20 staff; one open intake; one password hash supplied as input, never a literal) against the release-candidate schema; synthetic names and e-mail domain `example.invalid`, in `qa/seed/generate_seed.py` (method Q-8)
- [x] T024 [P] [US3] [US-S3-F22-003][AC-S3-F22-003-04][AC-S3-F22-003-06] Compose file: release-candidate image and `postgres:17`, limits app 2.5 CPUs / 3 GiB and db 1.5 CPUs / 5 GiB, database name `dms_load`, `DMS_DB_POOL_MAX_SIZE=30`, every secret from the environment, no security property overridden, in `qa/load/compose.yaml`
- [x] T025 [US3] [US-S3-F22-003][AC-S3-F22-003-01][AC-S3-F22-003-02][AC-S3-F22-003-06] k6 `student-mix` and `staff-mix`: stages, weights, think time, CSRF and cookie handling, sign-in once per VU, refresh, stage and class tags, the threshold table of the contract, expected statuses per action, the S2-F16 fallback weights, in `qa/load/student-mix.js` and `qa/load/lib/session.js`
- [x] T026 [P] [US3] [US-S3-F22-003][AC-S3-F22-003-03] k6 `intake-burst` (1,000 VUs, one application each in 5 min, 409 expected on repeat) in `qa/load/intake-burst.js`; read-only integrity queries printing PASS/FAIL (capacity per room per date, applications per student and intake ≤ 1, original invoices per student-month ≤ 1) in `qa/load/integrity.sql`
- [x] T027 [P] [US3] [US-S3-F22-003][AC-S3-F22-003-04] Staging smoke (≤ 50 VUs, 5 min, `BASE_URL` from `-e`), in `qa/load/smoke.js`
- [ ] T028 (partly: a ≤ 50-VU smoke of smoke.js and intake-burst.js ran on the shared machine, reports/load-smoke-20261230.md; the 100-VU dry run on A's machine remains) [US3] [US-S3-F22-003][AC-S3-F22-003-01] Dry run at 100 VUs for 5 min on A's machine to validate scripts and seed; fix script errors only; record as a discarded run in the load report
- [ ] T029 [US3] [US-S3-F22-003][AC-S3-F22-003-01][AC-S3-F22-003-02][AC-S3-F22-003-03][AC-S3-F22-003-04] Run of record by A on the release-candidate commit: seed, `student-mix`, integrity, `intake-burst`, integrity; keep the raw k6 summary JSON; write `specs/022-s3-system-acceptance-test/reports/load-report-<date>.md` per the contract; a missed threshold is reported as missed

## Phase 6: US-S3-F22-004 — UAT with users (P2)

**Goal:** a human-signed UAT decision based on recorded outcomes.
**Independent test:** one participant per role completes the script; the signer signs or refuses.

- [x] T030 [US4] [US-S3-F22-004][AC-S3-F22-004-01][AC-S3-F22-004-04] Write the UAT script: scenarios `UAT-STU-NN`, `UAT-ACC-NN`, `UAT-HSG-NN`, `UAT-FIN-NN`, `UAT-ADM-NN` with preconditions, synthetic accounts, steps, expected results, AC IDs, critical flag, and `expected_blocked` for every flow without a screen on the commit under test (on `dd1c2590`: allocation, billing, payments, notices), in `specs/022-s3-system-acceptance-test/reports/uat-script.md`
- [ ] T031 [US4] [US-S3-F22-004][AC-S3-F22-004-05] Prepare the UAT environment (S3-F23 staging or the one A names, Q-12) with synthetic data only and one account per participant; record the URL and commit in the sign-off form header
- [ ] T032 [US4] [US-S3-F22-004][AC-S3-F22-004-02][AC-S3-F22-004-03] Human step (participants, signer): execute, fill `uat-outcomes.md`, decide and sign `uat-signoff.md`. The agent prepares the summary counts only and writes no outcome, name, date, decision or signature
- [ ] T033 [US4] Human step (A): record the signed UAT decision in the next free Sprint 3 approval record under `backend/docs/reviews/sprint3/`; file each UAT FAIL as a defect in S3-F20's list

## Phase 7: Polish and cross-cutting

- [x] T034 Update `specs/022-s3-system-acceptance-test/registry.proposed-delta.json` with the test links of T005, T007 to T015 once they exist; the lead applies it to `docs/traceability/registry.json` after `chore/s3-kickoff` merges (OPEN-5); no `approval_ref` is invented
- [x] T035 Run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` on a branch that contains the S3 checker change; record PASS / FAIL in `implementation-progress.md`
- [ ] T036 Record the 2.09 evidence note (TC-001-01 … 001-08, 001-23, 001-24 outcomes) in the execution report, per the answer to Q-6
- [ ] T037 Re-run `/speckit.analyze` after implementation and update `analysis-report.md`

## Dependencies

- Phase 1 → Phase 2 → US-001. US-002's helper (T017 to T019) depends only on Phase 1; its release-candidate run (T020) needs US-001's tests in CI. US-003 depends only on Phase 1. US-004 needs the release candidate and S3-F23's environment.
- External: T009 and dependants need the S2-F15 billing-batch routes (OPEN-7); T010, T014's payment steps and the invoice weights of T025 need S2-F16 (OPEN-2). T034/T035 need `chore/s3-kickoff` merged.
- Human: T029 (A runs), T032 and T033 (participants, signer, A).

## Parallel opportunities

- T002, T003 with T001.
- In US-001: T014 and T015 alongside T007 to T013 (different files).
- US-002 (T017, T018), US-003 (T022, T024, T026, T027) and US-001 can proceed in parallel after Phase 1/2.

## Implementation strategy

1. **MVP**: Phase 1, Phase 2, T007, T008, T012, T013, T015 — the part of J1 that `main` supports, isolation, notices and the race: 2.09's first evidence.
2. Add US-002's helper, then US-003's scripts and dry run.
3. As S2-F15 billing routes and S2-F16 merge, unblock T009 to T011 and T014.
4. Release candidate: T016, T020, T021, T029, then UAT (T030 to T033).
