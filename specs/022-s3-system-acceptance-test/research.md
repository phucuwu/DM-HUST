# Research: S3-F22 system test, load test and UAT

**Date** 2026-12-30 · **Spec** [spec.md](spec.md) revision 2. Every decision here was a proposal; A accepted all of them in record S3-02 (question ID given where one applies). Repository facts were checked on `origin/main` `dd1c2590`.

## Facts found in the repository

| # | Fact | Where | Consequence |
| --- | --- | --- | --- |
| F-1 | Three `@Tag("performance")` benchmarks exist and are excluded from the default `verify` by `dms.it.excludedGroups=performance` | `backend/pom.xml` line 34; `SignInPerformanceIT`, `StudentPerformanceIT`, `PostedBalanceQueryPerformanceIT` | They are in-process p95 checks at 20 concurrent callers or one query; they do not show 1,000 to 3,000 users. Reported under AC-002-05, not as the load test |
| F-2 | The only reference-environment run is S2-F15's 15k-invoice benchmark on A's machine (4 vCPU / 8 GiB WSL2 VM), p95 ≤ 310.8 ms | [BENCH] §10; record 29 Q-11 | Precedent for the environment (R-05) and dataset size (3,000 students × 5 months = 15,000 invoices) |
| F-3 | Self-registration is rate-limited per client IP, default 10 per hour | `RegistrationConfig` (`dms.registration.rate-limit:10`, `rate-window:PT1H`) | 3,000 load accounts cannot be registered through the API from one generator; they are seeded (R-07). Only the system test registers |
| F-4 | Password hashing is Argon2id at the OWASP minimum, with concurrent hashes capped at the processor count | `PasswordHasher` | Sign-in is CPU-bound and queues; it gets its own threshold and is spread over the ramp (R-04) |
| F-5 | The connection pool defaults to 10 (`DMS_DB_POOL_MAX_SIZE`) | `application.yml` line 18 | Tuning by environment is allowed and recorded; no code change (R-05) |
| F-6 | No payment-claim or receipt route is on `main`; S2-F16 work is on `feat/s2-f16-*` branches | controller list on `dd1c2590` | J1.7, J1.8, J2.3 BLOCKED until merged (OPEN-2) |
| F-7 | Month-end billing prepare/issue has no HTTP route; "the billing-batch routes (B-1 tables, G6) are not on this branch" | `FinanceBillingAdmissionConfiguration` Javadoc | J1.6 and later billing steps BLOCKED until merged (OPEN-7) |
| F-8 | Scheduled jobs exist for ranking, review deadlines, clearance, notice feed, delivery, reminders, cleanup | `InitialRankingJob`, `ClearanceJobs`, `NoticeFeedJobs`, … | The system test triggers them through their job entry points (R-02) |
| F-9 | Frontend features on `main`: applications, auth, home, housing, profile, review, students. No allocation, billing, payment or notice screens | `frontend/src/features/` | UAT scenarios for those flows are BLOCKED (OPEN-3) |
| F-10 | `main` deploys to Heroku (`heroku-deploy.yml`, app `dm-hust`); S3-01 fixes Render + Neon for staging (3.05) | `.github/workflows/heroku-deploy.yml`; [S3-01] | UAT environment depends on S3-F23 (OPEN-4) |
| F-11 | `trace.py` accepts only S1/S2 IDs on `main`; S3 IDs are accepted on `chore/s3-kickoff` | `tools/traceability/traceability/trace.py` lines 21 to 24 | Registry delta stays a proposal until that branch merges (OPEN-5) |
| F-12 | The test support has `PostgresIT` (shared Testcontainers PostgreSQL, profile `test`), `MutableClock`, `TestSessions`, `Race`, `AppRunner` | `backend/src/test/java/vn/edu/hust/dmhust/support/` | System tests reuse them; no new test dependency |
| F-13 | No browser end-to-end tool (Playwright, Cypress) is in the repository | `frontend/package.json` | Browser automation is out of scope (Q-10) |

## Decisions

### R-01 System tests are backend integration tests over the full HTTP stack

- **Decision:** journeys J1 and J2 and the race case are JUnit integration tests in a new test package `vn.edu.hust.dmhust.system`, extending `PostgresIT`, calling the real controllers through MockMvc with the production security filter chain, session cookies and CSRF (`TestSessions`). Each test method carries `@Tag("AC-S3-F22-…")` and the class carries `@Tag("system")` (selection only, never coverage). They run in the default `./mvnw verify` and therefore in CI.
- **Rationale:** reuses the existing pyramid and support classes, needs no new dependency or CVE review, runs on a real PostgreSQL as §VII requires, and gives JUnit XML that `trace.py evidence` already reads.
- **Alternatives:** a real port with an HTTP client (`RANDOM_PORT`): closer to the wire but duplicates cookie handling that `TestSessions` already proves; keep as an option if A wants it. Browser tests (Playwright): new tool, new CI job, and the screens for half the journey do not exist (F-9, F-13).

### R-02 Time and jobs inside a journey

- **Decision:** the journey uses the test profile's `MutableClock` to move to the day after month-end and to due dates. Scheduled jobs are triggered by calling the job bean's public run method, never by writing their rows. Staff and student actions use only routes; a missing route makes the step BLOCKED (AC-001-07), never a handler call.
- **Rationale:** jobs have no route by design; billing issuance is a staff action that is meant to have one (F-7).
- **Alternatives:** waiting for the scheduler (slow, flaky); calling internal handlers for missing routes (would show a pass that users cannot reproduce).

### R-03 BLOCKED reporting in JUnit

- **Decision:** a journey step whose route is absent is checked first by an OpenAPI/route lookup; if absent, the step and its dependants are recorded as BLOCKED in a step log written next to the JUnit XML (`target/system-test/steps.json`), and the test method is aborted with an assumption failure so JUnit reports it SKIPPED, never passed. The report maps SKIPPED-with-step-log to BLOCKED.
- **Rationale:** §VIII forbids counting a skip as a pass; JUnit has no BLOCKED outcome.
- **Alternatives:** failing the test (turns CI red for a known dependency gap; blocks unrelated merges). Chosen behaviour confirmed by A (Q-7).

### R-04 Load profile

- **Decision:** k6, one scenario `student-mix` with `ramping-vus` (0 → 1,000 in 5 min, hold 10, → 3,000 in 10, hold 15, down 2), think time uniform 3 to 10 s, mix as in the spec; a 20-VU `staff-mix` scenario in parallel; a separate `intake-burst` run (1,000 VUs, one application each, 5 min). Thresholds are expressed per stage with k6 tags (`stage:hold1k`, `stage:hold3k`) and per request class (`class:read|write|signin`), so the tool itself fails the run.
- **Rationale:** WBS names k6/JMeter; k6 keeps scripts as reviewable text and thresholds in code. Think time 3 to 10 s is a usual web-reading pace; at 3,000 VUs it gives about 460 requests/s, about 30 times the busiest real minute a 3,000-student dormitory is likely to see, so it is a conservative stress.
- **Alternatives:** JMeter (XML plans, harder to review); a closed-loop load with no think time (measures throughput, not concurrent students). Figures confirmed by A (Q-2, Q-4).

### R-05 Environment of record

- **Decision:** A's machine, as in record 29 (its Q-11). A compose file `qa/load/compose.yaml` runs the release-candidate image (root `Dockerfile`) and `postgres:17` with Docker CPU and memory limits: application 2.5 CPUs / 3 GiB, PostgreSQL 1.5 CPUs / 5 GiB (4 CPUs / 8 GiB total). k6 runs on the host. The pool size is set to 30 by environment and recorded. Staging gets only `qa/load/smoke.js` (≤ 50 VUs, 5 min), reported separately.
- **Rationale:** free tiers (Render Free web service, Neon Free compute) are sized for demos and sleep when idle; a 3,000-VU result there is impossible and a failure there says nothing about the release. A's machine is already the agreed reference (record 29).
- **Alternatives:** a paid cloud VM for the run (costs money, needs an owner decision); staging only (cannot meet the acceptance). Confirmed by A (Q-1).

### R-06 Pass rate

- **Decision:** catalogue = system cases (US-001) + one AC-level case per release-scope AC. Release scope by default = S1 and S2 ACs with status `ready`, `in_progress` or `implemented` in `docs/traceability/registry.json` at the freeze commit. An AC-level case is PASS when the registry links at least one test to it and every linked test passed in that run's XML (`trace.py evidence` logic); otherwise FAIL (a linked test failed), NOT RUN (no linked test, or the test did not run) or BLOCKED (AC `blocked`, only if A puts blocked ACs in scope). Critical cases: all system cases of J1 and J2, and every `security` AC in scope.
- **Rationale:** the system cases alone (about 15) make 95% equal to 100%; all test methods (about 1,700 links) hide missing features. Indicative figure from the registry on `dd1c2590` (statuses, not a test run): 404 of 562 in-scope ACs are `implemented`, about 72%, so the rule is demanding and honest.
- **Alternatives:** system cases only; all JUnit test cases; frontend ACs excluded until `trace.py` reads Vitest (Principle X). Confirmed by A (Q-3). Frontend ACs are counted from Vitest test names starting with the AC ID, read by the report helper, since `trace.py` does not read them.

### R-07 Seed data

- **Decision:** a deterministic generator `qa/seed/generate_seed.py` (Python standard library only, seed 20261230) writes one SQL file for `psql` against the load database at the release-candidate schema: buildings, room types, rooms for 3,000 beds; 3,000 Student accounts with approved profiles and one Argon2id hash computed once from `DMS_LOAD_STUDENT_PASSWORD` by the running application's own hasher (via a one-off registration of a template account, whose hash is then copied); assignments; five months of readings, issued invoices and notices; 20 staff accounts with roles. It refuses to run unless the target database name ends in `_load` and holds no account other than the bootstrap administrator.
- **Rationale:** registration is rate-limited (F-3); a new application seed path would be a new bootstrap path that §III forbids without an owner decision; a separate generator touches only a throwaway database. Constitution §III says Student accounts are created only by self-registration and that no other bootstrap path may exist in any profile; the seed respects this the way `IdentityFixtures` does in the integration tests (direct `INSERT INTO user_account`): it is fixture data in a throwaway database, never a product path, never run against staging or production. A confirms this reading in Q-8.
- **Alternatives:** raising the registration limit for the load profile (weakens a control, AC-003-06); an in-application `load` profile seeder (new bootstrap path). Confirmed by A (Q-8).

### R-08 Where the new files live

- **Decision:** a new top-level `qa/` folder: `qa/load/` (k6 scripts, compose, smoke), `qa/seed/` (generator), `qa/report/` (pass-rate and report helpers, Python standard library, with unit tests). Backend system tests stay in `backend/src/test/java/.../system/`. Report templates and filled reports live in this feature folder under `reports/`.
- **Rationale:** the material is not backend or frontend code; `tools/` is the traceability tooling and is out of bounds for this feature.
- **Alternatives:** `backend/loadtest/` (not backend-only); `tools/qa/` (needs the lead). Confirmed by A (Q-9).

### R-09 UAT

- **Decision:** templates in `reports/`: `uat-script.md` (scenarios per role, AC IDs, critical flag), `uat-outcomes.md` (one row per scenario per participant, blank), `uat-signoff.md` (blank form). The Tester prepares synthetic accounts for each participant on the UAT environment. The PO signs (Q-5). Scenarios whose screens are missing are pre-marked "expected BLOCKED: screen missing" in the script so the participant can confirm, not guess.
- **Rationale:** WBS "Passed UAT" needs a human decision; §IX forbids an agent recording it.

### R-10 Relation to 2.09

- **Decision:** S3-F22 delivers 2.09's test evidence (AC-001-01, 001-05, 001-06) and says so in the execution report; it does not mark 2.09 done. Confirmed by A (Q-6).

## Not researched further

- Observability during the load run beyond the k6 summary, Docker stats and the server log (enough for AC-003-02 and 003-03).
- Production capacity planning: 3.04 asks for a test result, not a sizing.
