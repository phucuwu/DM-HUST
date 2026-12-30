# Tasks: S3-F19 code review and behaviour-preserving refactoring

**Input**: [spec.md](spec.md) revision 1, [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/review-log-format.md](contracts/review-log-format.md), [quickstart.md](quickstart.md)

**Status**: G4 PASS (record S3-02); all tasks may start. Tests are required by the spec (golden values, ArchUnit, ratchet), so test tasks come first in each story.

Format: `- [ ] Tnnn [P?] [USn?] description (AC…)`. Paths are repo-relative. Java root: `backend/src/main/java/vn/edu/hust/dmhust/` (written `…/` below); test root `backend/src/test/java/vn/edu/hust/dmhust/` (written `test/…`).

## Phase 1: Setup

- [X] T001 Confirm PR #291 (record S3-01, S3 IDs in the checker) is merged to `main`; until then record G8 as BLOCKED in `specs/019-s3-code-review-refactor/plan.md` Constitution Check
- [X] T002 After A's answers are recorded, apply the entries of `specs/019-s3-code-review-refactor/registry.proposed-delta.json` to `docs/traceability/registry.json` in the first implementation PR, with `approval_ref` only to that record, and run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`
- [X] T003 Re-measure the baseline B-1 to B-12 on the current `main` with the commands of research R-01 and update the numbers in `specs/019-s3-code-review-refactor/spec.md` `## Review baseline` if any changed — done 2026-12-30 on `243ea302`: no production change since `dd1c2590`, so B-1 to B-12 stand

## Phase 2: Foundational

- [X] T004 Create `specs/019-s3-code-review-refactor/review-log.md` with the four sections of `contracts/review-log-format.md` (Coverage, Findings, Open PR decisions, Defect gate) and the header "Review commit: `<sha>`"
- [X] T005 [P] Create `specs/019-s3-code-review-refactor/architecture-update-log.md` with the table header of `contracts/review-log-format.md`

## Phase 3: US-S3-F19-002 Review the codebase and record every finding (P1) — documentation only

**Goal**: one place with every finding and every PR decision. **Independent test**: every area row filled; every finding has ID, severity, location, disposition, owner; 35 PR rows.

- [X] T006 [US2] Fill the Coverage table in `specs/019-s3-code-review-refactor/review-log.md` for `accommodation`, `application`, `finance`, `housing`, `identity`, `notification`, `occupancy`, `student`, `platform` and every folder under `frontend/src/features/`, running the ten checks of research R-03; each cell PASS, `RF-NN` or "NOT TESTED: <reason>" (AC-S3-F19-002-01)
- [X] T007 [US2] Add findings RF-01 to RF-12 from research R-07 and every new finding from T006 to the Findings table; each with `severity` in {Critical, High, Medium, Low} and exactly one disposition `fixed (PR)`, `routed (item)` or `accepted (reason, who)`; "A Critical or High finding cannot be `accepted`" (AC-S3-F19-002-02)
- [X] T008 [US2] Re-list open PRs with `gh pr list --state open --search "head:t3/"`; for each, record the decision from research R-04 (`3.01-merge`, `3.01-conditional`, `route-3.02`, `route-3.04`, `route-3.05`, `close`) with a one-line reason in the Open PR decisions table; any PR adding a file under `backend/src/main/resources/db/changelog/` is never `3.01-merge` (AC-S3-F19-002-03)
- [ ] T009 [US2] (left to A: the agent does not comment on others' PRs) Post a comment on each routed PR naming the target item (3.02 S3-F20, 3.04 S3-F22, 3.05 S3-F23) and the reason — only after A confirms C-2 (AC-S3-F19-002-03)
- [ ] T010 [US2] (left to A: the agent does not review or merge others' PRs) For each `3.01-merge` PR: review it as A (G9), check behaviour per AC-S3-F19-003-01, record the result in the Reviewer column; the repository owner merges. #238 waits for a security review of BR-AUTH-16 session revocation timing; #237 is decided before T014 (AC-S3-F19-002-03)

## Phase 4: US-S3-F19-004 Architecture update log (P2) — documentation only

**Goal**: drift and structural changes logged without editing locked sources. **Independent test**: one row per merged 3.01 PR and one per drift item.

- [X] T011 [US4] Read `backend/docs/architecture.md` (never edit it) and compare each stated rule and package with the code at the review commit; add one `drift` row per difference to `specs/019-s3-code-review-refactor/architecture-update-log.md` (AC-S3-F19-004-02)
- [ ] T012 [US4] For every merged 3.01 PR from Phases 5–7, add a row with date, PR, kind (`added`, `moved`, `merged`, `removed`, `rule`, `drift`), change, `enforced_by` (rule or test name, or "none: <reason>") and reason (finding ID or AC) to `specs/019-s3-code-review-refactor/architecture-update-log.md` (AC-S3-F19-004-01)

## Phase 5: US-S3-F19-003 Behaviour-preserving refactors (P2)

**Goal**: duplication and dead code removed; nothing observable changes. **Independent test**: per PR, OpenAPI export identical, no changeset, no assertion changed, `./mvnw verify` green (quickstart §2).

Each task below is its own PR. Before each PR run `./mvnw spotless:apply`, then `./mvnw verify`; do the steps of quickstart §2 and paste the results in the PR (AC-S3-F19-003-01).

### Fingerprint hashing (RF-03, AC-S3-F19-003-02)

- [X] T013 [US3] On unchanged `main` code, write `test/modules/finance/domain/FingerprintGoldenTest.java` calling each of the 15 Finance whole-value SHA-256 call sites (research R-05 list from `grep -rn 'MessageDigest.getInstance("SHA-256")' …/modules/finance`, except `domain/ReadingImportRequestIdentity.java`) through its public entry point with fixed inputs, asserting the current hex values; green on `main` before any refactor; method tags `@Tag("AC-S3-F19-003-02")`
- [X] T014 [US3] Add `…/modules/finance/domain/Sha256.java` (plain JDK: `hex(String)`, `hex(byte[])`, and a length-prefixed line builder `lines(String prefix, String... values)` reproducing `prefix` + for each value `'\n' + length + ':' + value`) with `// TRACE: US-S3-F19-003 AC-S3-F19-003-02`; replace the private hashing code in the 15 classes, keeping each caller's prefix and field order unchanged; T013 stays green unchanged

### Finance identifiers (RF-04, AC-S3-F19-003-03)

- [X] T015 [US3] Compare the private `invalid(…)` of each of the 11 Finance controllers in `…/modules/finance/api/`; list in the PR any controller whose error is not `DomainException.validation(List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")))`; those keep their local parser
- [X] T016 [US3] Add HTTP tests in `test/modules/finance/api/FinanceIdentifierParsingTest.java` asserting status, error code and body for a malformed identifier on one route per distinct shape found in T015, green on `main` first; tags `@Tag("AC-S3-F19-003-03")` — done as `FinanceRequestValuesTest` (unit; T015 found one error shape only) plus the 14 existing Finance HTTP ITs, all green
- [X] T017 [US3] Add `…/modules/finance/api/FinanceRequestValues.java` with one precompiled UUID pattern and `uuid(String value, String field)` (and the nullable variant used by `FinanceEvidenceController`); replace the private `uuid(` helpers in the matching controllers; T016 and existing Finance HTTP tests stay green unchanged; `// TRACE: US-S3-F19-003 AC-S3-F19-003-03`

### Business zone (RF-05, AC-S3-F19-003-04)

- [X] T018 [US3] Add the ArchUnit rule `productionModulesUseTheBusinessZone` (no call to `java.time.ZoneId.of` outside `platform.time`) and its failing-fixture test to `test/architecture/ArchitectureRulesTest.java`, following the existing production/fixture pattern; tags `@Tag("AC-S3-F19-003-04")`
- [X] T019 [US3] Expose the zone as a constant `ZoneId` in `…/platform/time/BusinessCalendar.java` (value from `DEFAULT_ZONE`, unchanged) and replace `ZoneId.of("Asia/Ho_Chi_Minh")` in the 18 classes of B-8 (17 under `…/modules/finance/`, `…/modules/notification/domain/ReminderOccurrence.java`); instance code that already holds a `BusinessCalendar` uses `calendar.zone()`; T018 passes; existing tests unchanged

### Dead code and markers (RF-07, RF-09, RF-10, AC-S3-F19-003-05, 003-07)

- [X] T020 [P] [US3] Remove `…/modules/identity/infrastructure/persistence/jpa/SystemBootstrapJpaRepository.java` after confirming no Spring wiring or test needs it; check `DmsSessionJpaRepository` and `RefreshTokenJpaRepository` the same way and remove only those with no production use, deleting tests that exercised only them; record the outcome per class in `review-log.md` (AC-S3-F19-003-05) — `SystemBootstrapJpaRepository` removed; `SystemBootstrapEntity` kept (registry-linked, AC-S1-F02-001-05); the two test-only JPA repositories accepted (RF-09)
- [X] T021 [P] [US3] Record `…/modules/finance/application/billing/ReadBillingHandler.java` and `…/application/tariff/ReadTariffHandler.java` as `accepted`, owner S2-F15, in `review-log.md` (C-6); do not remove (AC-S3-F19-003-05)
- [X] T022 [P] [US3] Decide the `TODO(maintenance)` in `…/modules/housing/domain/RoomStatus.java:40` against BR-RM-50/51 without changing behaviour: either point it at its review-log finding or remove it with the reason in the PR; search `backend/src/main` and `frontend/src` again for `TODO|FIXME|XXX|HACK` and handle every new hit the same way (AC-S3-F19-003-07)

### SpotBugs baseline (RF-06, AC-S3-F19-003-06)

- [X] T023 [US3] Check every caller of `MeResponse`, `AccountViewResult`, `CorrectionRequestRules.Checked`, `AuditEntry`, `AuditQuery.AuditView` for `null` collection elements (which `List.copyOf` rejects); list results in the PR
- [X] T024 [US3] Add defensive copies (`List.copyOf`/`Set.copyOf`/`Map.copyOf` in the compact constructor) to the five types of T023 in `…/modules/identity/api/response/MeResponse.java`, `…/modules/identity/application/account/AccountViewResult.java`, `…/modules/student/domain/CorrectionRequestRules.java`, `…/platform/audit/AuditEntry.java`, `…/platform/audit/AuditQuery.java`; remove their `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` `<Match>` entries from `backend/spotbugs-exclude.xml` (at least 8); SpotBugs reports 0; JSON of `/me` and account and audit reads unchanged under existing tests

## Phase 6: US-S3-F19-005 Guardrails (P3)

**Goal**: removed problems cannot return. **Independent test**: quickstart §4.

- [X] T025 [US5] Add `backend/src/test/resources/architecture/large-classes.txt` with the production classes over 400 lines at T003's commit as `<fully.qualified.ClassName> <maxLines>` (11 on `dd1c2590`), and `test/architecture/ClassSizeRatchetTest.java` that fails when a listed class exceeds its number or an unlisted production class exceeds 400 lines; "Entries may be removed or lowered, never added or raised"; tags `@Tag("AC-S3-F19-005-01")` (C-8)
- [X] T026 [P] [US5] Write the CI proposal (a) `backend-ci` also on `push` to `main`, (b) frontend `npm audit --omit=dev --audit-level=high` step, as a finding note for the lead in `review-log.md` and a draft branch; do not edit `.github/workflows/` on `main` without the lead's recorded agreement (AC-S3-F19-005-02, C-5) — branch `chore/s3-f19-ci-proposal`, also updates `CiWorkflowTest`; awaiting the lead

## Phase 7: US-S3-F19-001 Zero code defects (P1) — release-candidate gate

**Goal**: a yes/no answer at the release candidate. **Independent test**: every defect-gate row PASS.

- [X] T027 [US1] Upgrade frontend development dependencies in `frontend/package.json` and `frontend/package-lock.json` (`vitest` to a fixed 5.x, `jsdom` to 29.x, transitive `cross-spawn`, `minimatch`) in one PR; `npm audit --audit-level=high` exits 0; `npm run lint`, `npm run build`, `npm run test:ci` green with no test assertion changed (AC-S3-F19-001-03, C-7) — branch `chore/s3-f19-frontend-devdeps`; `test.poolOptions` moved to `test.execArgv` for Vitest 5
- [ ] T028 [US1] Add a weakening check to every 3.01 PR description: `git diff origin/main -- backend/spotbugs-exclude.xml | grep -c '^+.*<Match>'` = 0 and no new `@Disabled`, `eslint-disable`, `@ts-ignore`, `@ts-expect-error` (quickstart §1) (AC-S3-F19-001-05)
- [ ] T029 [US1] On the commit 3.05 deploys (C-9), run quickstart §1 and read the CI run for `./mvnw verify`, Trivy fs and image, and `trace.py evidence --strict`; record G-1 to G-5 as PASS, BLOCKED or NOT TESTED with evidence in `review-log.md` `## Defect gate` (AC-S3-F19-001-01, 001-02, 001-03, 001-04, 001-05)
- [ ] T030 [US1] Count findings by severity and state in `review-log.md`; G-6 is PASS only if no Critical or High is `open` and every open Medium/Low has a reason and owner (AC-S3-F19-001-06)

## Phase 8: Polish

- [ ] T031 Update AC statuses in `docs/traceability/registry.json` only with real CI evidence (`implemented` needs code link, test and a passing CI JUnit record); never set `ready` without the recorded approval
- [X] T032 Run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` before each PR

## Dependencies

- T001 → T002 → every code PR (registry must accept S3 IDs).
- T004/T005 → Phases 3, 4. Phase 3 needs no answer except T009 (C-2) and T010 (C-2, C-10).
- G4 (A's answers recorded) → Phases 5, 6, 7 code tasks.
- T013 → T014; T015 → T016 → T017; T018 → T019; T023 → T024. T010's decision on #237 → T014.
- Phases 5 and 6 → T029, T030. T012 runs after each merge.
- Sprint 2 Finance PRs #285, #287, #290 should land before T014, T017, T019 to avoid refactoring under open feature work (plan Risks).

## Parallel opportunities

- T004 ∥ T005; T020 ∥ T021 ∥ T022 (different files); T026 ∥ any Phase 5 task.
- The four refactor groups (T013–T014, T015–T017, T018–T019, T023–T024) touch mostly different files and can be separate PRs in parallel, but cap local `./mvnw verify` runs at 2–3 at once (Docker limit).
- T027 (frontend) ∥ all backend tasks.

## Implementation strategy

1. **MVP**: Phase 2 + Phase 3 (review log with findings and PR decisions). It answers "what is wrong and who fixes it" and needs no code.
2. Phase 5 refactors one PR at a time, smallest first: T020–T022, T018–T019, T023–T024, T015–T017, T013–T014.
3. Phase 6 guardrails, then T027.
4. Phase 7 at the release candidate.

## Task count

32 tasks: Setup 3, Foundational 2, US2 5, US4 2, US3 12, US5 2, US1 4, Polish 2.

[S3-01]: ../../backend/docs/reviews/sprint3/01-approval-record-s3.md
