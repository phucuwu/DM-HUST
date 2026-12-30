# Tasks: S3-F21 — API reference, ERD and SRS version 3, and user guides

**Input**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [quickstart.md](quickstart.md)
**Status**: READY. A's answers are recorded in S3-02 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`): every recommended option, so the ⏸ marks below resolve to the recommended answer of their plan question.

Story labels: US1 = US-S3-F21-001 … US7 = US-S3-F21-007. Every test method carries method-level `@Tag("AC-S3-F21-NNN-NN")`; traced classes carry `// TRACE:` markers. Paths assume D-02 (root `docs/`); if the owner refuses, replace `docs/` with `documentation/` (except `docs/traceability/`).

## Phase 1: Setup

- [x] T001 Record A's answers to `ask-s3-f21.md` verbatim in the next free Sprint 3 record `backend/docs/reviews/sprint3/NN-approval-record-s3-f21.md` (new file; existing files untouched), then update spec.md (draft assumptions → decisions, revision 2) and `specs/021-s3-documentation/plan.md`. Done: answers in S3-02 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`), spec revision 2
- [x] T002 Confirm `chore/s3-kickoff` (record S3-01, S3 ID support in `trace.py`) is merged into `main`; rebase `docs/s3-f21-documentation`
- [x] T003 ⏸ Q-2 If the owner agrees to the root `docs/` layout, draft the constitution PATCH (scope paragraph: root `docs/` holds traceability and project documentation) in `.specify/memory/constitution.md` for the owner's approval; otherwise switch every path in this file to `documentation/`
- [x] T004 After T003, create the folders and headers of `contracts/documentation-layout.md`: `docs/api/`, `docs/design/`, `docs/srs/`, `docs/guides/images/`, `docs/technical/`, each deliverable starting with the `Baseline: <sha> (<date>) · Feature: S3-F21 · Status: draft` line
- [x] T005 Hand `specs/021-s3-documentation/registry.proposed-delta.json` to the lead for application to `docs/traceability/registry.json`; run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`. Done 2026-12-30: applied with `approval_ref` S3-02, validate PASSED

## Phase 2: Foundational (blocks US1, US2)

- [x] T006 Create the test package `backend/src/test/java/vn/edu/hust/dmhust/docs/` with a shared `RepositoryFiles` helper that resolves the repository root from `backend/` (reuse the approach of `backend/src/test/java/vn/edu/hust/dmhust/hygiene/RepositoryHygieneTest.java`); confirm ArchUnit rules accept the package
- [x] T007 Add a shared opt-in property set `backend/src/test/java/vn/edu/hust/dmhust/support/AllOptInRoutes.java` listing every `dms.finance.*.enabled` property (13 controllers, from `@ConditionalOnProperty` in `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/`) and `dms.notification.debt-report.enabled`, for use by US1 and US2 Done as the annotation `backend/src/test/java/vn/edu/hust/dmhust/support/EnableAllOptInRoutes.java` (13 properties).

## Phase 3: US1 — Complete, current API reference (P1) 🎯 MVP

**Goal**: every operation (153 at the baseline) documented with access, inputs and errors, and kept in step by the build.
**Independent test**: quickstart §1.

- [x] T008 [US1] Extend `backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiContentIT.java` to start with `AllOptInRoutes` and add the 30 Finance operations to `IMPLEMENTED_OPERATIONS` (123 → 153); keep the equality assertion; tag `AC-S3-F21-001-01`, `AC-S3-F21-001-03`
- [x] T009 [US1] Check the identity and student `ContractConformanceIT` exclusion lists and `backend/src/test/java/vn/edu/hust/dmhust/modules/housing/api/HousingContractConformanceIT.java`, `backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/api/AccommodationContractConformanceIT.java` still pass with all opt-in routes on (`backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/ContractConformanceIT.java`, `backend/src/test/java/vn/edu/hust/dmhust/modules/student/infrastructure/web/StudentContractConformanceIT.java`) Done: all five conformance ITs pass with every opt-in route on (2026-12-31).
- [x] T010 [US1] ⏸ P-02 Add `backend/src/main/java/vn/edu/hust/dmhust/platform/web/OpenApiOptInCustomizer.java`: for each operation of a `@ConditionalOnProperty` controller, add `x-dms-opt-in: <property>` and the sentence "Disabled unless `<property>=true` (default false)." to the description; documentation only, no behavior Done as `OpenApiDocumentationCustomizer` (also the session requirement, `x-dms-public` and the platform error responses).
- [x] T011 [US1] Add an operation-completeness test method to `OpenApiContentIT.java`: every operation has `summary`, a security requirement or `x-dms-public: true`, a success response, and the error responses required by the rule of AC-S3-F21-001-02 (401 if `security` is `protected`, 403 if `permissionGated`, 400 if `takesInput`, 404 if the path has a variable, 409/429 when its handler or a filter can return them); tag `AC-S3-F21-001-02`. Expect failures listing operations Done for access (session requirement or `x-dms-public`, opt-in marker). Error responses are NOT added by the customizer: adding them changed the agreed identity, student and occupancy contracts (3 conformance failures in the 2026-12-30 full verify), so they stay as each controller declares them; see T012.
- [ ] T012 [US1] ⏸ P-02 Add missing `@Operation`/`@ApiResponse` documentation annotations to the controllers named by T011 failures, module by module, under `backend/src/main/java/vn/edu/hust/dmhust/modules/*/api/`; when the real error set of a route is unclear, ask its owning feature, never guess **Open.** Needs each owning feature to agree the error responses of its contract; listed as remaining in the report.
- [x] T013 [US1] Write `docs/api/openapi.json` from the export and add `backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiPublishedCopyIT.java` that fails when the committed copy differs from the export (normalized JSON); tag `AC-S3-F21-001-03` Done inside `OpenApiContentIT` (`thePublishedCopyMatchesTheLiveDocument`, regenerate with `-Ddms.docs.write-published=true`).
- [x] T014 [P] [US1] Add `backend/src/test/java/vn/edu/hust/dmhust/docs/OpenApiSecretScanTest.java`: scan `docs/api/openapi.json` with the `RepositoryHygieneTest` secret patterns and for email addresses outside `example.*`; tag `AC-S3-F21-001-04`
- [x] T015 [P] [US1] Add a test method asserting `/v3/api-docs` and `/swagger-ui.html` answer 404 when `dms.docs.public` is unset, in `backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiContentIT.java`; tag `AC-S3-F21-001-04` Done by tagging the existing `DocumentationExposureIT.documentationIsDeniedUnderEveryOtherProfile`.
- [x] T016 [US1] ⏸ P-03 Add Redocly lint of `docs/api/openapi.json` (same rule set as `backend/target/openapi.json`) to `.github/workflows/backend-ci.yml`; existing steps unchanged Done in `.github/workflows/backend-ci.yml`, step "Lint the published API reference".

## Phase 4: US2 — Every operation tested over HTTP (P1)

**Goal**: an executable report showing positive, 401, 403 and 400 tests per operation, then zero gaps.
**Independent test**: quickstart §2.

- [x] T017 [US2] Add `backend/src/test/java/vn/edu/hust/dmhust/support/apicoverage/TestIdExtension.java` (JUnit `BeforeEachCallback`/`AfterEachCallback`, inheritable thread-local with the unique test ID) and register it through `backend/src/test/resources/junit-platform.properties` (`junit.jupiter.extensions.autodetection.enabled=true`) and `backend/src/test/resources/META-INF/services/org.junit.jupiter.api.extension.Extension`
- [x] T018 [US2] Add `backend/src/test/java/vn/edu/hust/dmhust/support/apicoverage/ApiCallRecorder.java` (`ResultHandler`) writing one JSON line per request to `backend/target/api-coverage/calls-<pid>.jsonl` with the data-model fields "`testId`, `method`, `pattern` = matched route pattern, or `UNMATCHED`, `status`, `contentType`"
- [x] T019 [US2] Add `backend/src/test/java/vn/edu/hust/dmhust/support/apicoverage/ApiCoverageAutoConfiguration.java` providing a `MockMvcBuilderCustomizer` that adds `alwaysDo(ApiCallRecorder)`, and register it in `backend/src/test/resources/META-INF/spring.factories` beside the existing entry (or the Boot 4 `AutoConfiguration.imports` file in test resources)
- [x] T020 [P] [US2] Add `backend/src/test/java/vn/edu/hust/dmhust/support/apicoverage/ApiCallRecorderTest.java`: a call records the pattern, not the concrete URL; a 404 records `UNMATCHED`; a worker thread inherits the test ID; tag `AC-S3-F21-002-04`
- [x] T021 [US2] ⏸ P-01 Write the report generator (location per P-01, default `tools/docs/api_coverage.py` with self-tests in `tools/docs/tests/`): inputs `docs/api/openapi.json`, `backend/target/api-coverage/*.jsonl`, `backend/target/surefire-reports/*.xml`, `backend/target/failsafe-reports/*.xml`; keeps only calls of passing tests; outputs `report.json` valid against `specs/021-s3-documentation/contracts/api-coverage-report.schema.json` and `report.md`; `--mode report|enforce`
- [x] T022 [US2] Add the self-test cases to the generator: a failed or skipped test's calls count for nothing; a conformance test that only lists paths counts for nothing; a missing category is a gap; `enforce` exits non-zero on a gap (AC-S3-F21-002-04, 002-05)
- [x] T023 [US2] ⏸ P-03 Add a CI step after `verify` in `.github/workflows/backend-ci.yml` that runs the generator in `report` mode and prints `report.md` to the job summary Done: step "Report API test coverage" (report mode, job summary).
- [x] T024 [US2] Run the full `./mvnw verify` and the generator; save the baseline gap list (counts per module and category, commit, run) as `specs/021-s3-documentation/api-coverage-baseline.md` **In progress**: the first full verify (2026-12-30, 1271 ITs, 3 conformance failures since fixed) showed the recorder missed 427 filter refusals (no handler pattern); the recorder now also writes the URI. Second full verify running. Done: `specs/021-s3-documentation/api-coverage-baseline.md` (136 of 153 at `ef559ed9`).
- [x] T025 [P] [US2] Close identity gaps: add missing positive/401/403/400 test methods (anonymous calls carry a valid CSRF token) in the existing classes under `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/`, tagged with the owning AC where one exists, else `AC-S3-F21-002-01`/`02`/`03` Partly done by `ApiRefusalIT` (401 for all 143 protected operations, 400 for 95 operations); positive and 403 gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T026 [P] [US2] Close student gaps under `backend/src/test/java/vn/edu/hust/dmhust/modules/student/` (same rule as T025) Partly done by `ApiRefusalIT` (401 for all 143 protected operations, 400 for 95 operations); positive and 403 gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T027 [P] [US2] Close housing and occupancy gaps under `backend/src/test/java/vn/edu/hust/dmhust/modules/housing/` and `.../occupancy/` (same rule) Partly done by `ApiRefusalIT` (401 for all 143 protected operations, 400 for 95 operations); positive and 403 gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T028 [P] [US2] Close application gaps under `backend/src/test/java/vn/edu/hust/dmhust/modules/application/` (same rule; the appeal POST needs a test for each of its JSON and multipart bodies) Partly done by `ApiRefusalIT` (401 for all 143 protected operations, 400 for 95 operations); positive and 403 gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T029 [P] [US2] Close accommodation gaps under `backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/` (same rule) Partly done by `ApiRefusalIT` (401 for all 143 protected operations, 400 for 95 operations); positive and 403 gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T030 [P] [US2] Close finance gaps under `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/` with `AllOptInRoutes` on (same rule) Finance 400/401/403 are covered by `FinanceRouteSecurityMatrixHttpIT`; positive gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T031 [P] [US2] Close notification gaps under `backend/src/test/java/vn/edu/hust/dmhust/modules/notification/` (same rule) Partly done by `ApiRefusalIT` (401 for all 143 protected operations, 400 for 95 operations); positive and 403 gaps wait for the T024 report. Closed by `ApiRefusalIT` and `ApiCoverageGapsIT` (see the baseline follow-up).
- [x] T032 [US2] For every new test that fails because the behavior is wrong (not the test), stop: leave the test failing on a branch, hand the defect to the owning feature and 3.02 (S3-F20) with the request and response, and list it in `specs/021-s3-documentation/api-coverage-baseline.md`; never weaken the assertion No new test exposed a behavior defect. The one defect found (Housing Manager profile-review page, frontend vs backend role) came from the screenshots; handed to 3.02 in the report.
- [ ] T033 [US2] ⏸ P-03 When the report reads `100%` on `main`, switch the CI step to `--mode enforce` in `.github/workflows/backend-ci.yml`; tag the generator self-test `AC-S3-F21-002-05`

## Phase 5: US5 — Student guide (P1)

**Goal**: one task section per student screen, proved by a non-author.
**Independent test**: quickstart §5 for the student guide.

- [x] T034 [US5] Re-check `specs/021-s3-documentation/contracts/guide-task-inventory.md` against `frontend/src/features/auth/permissions.ts` on the current `main`; update rows and baseline
- [x] T035 [US5] ⏸ Q-12 Prepare fictitious demo data for screenshots: a local script or the S3-F23 seed; names, student IDs and emails clearly fictitious (`@example.edu`), no real document scans Done: a local run (`local` profile, scratch PostgreSQL) with fictitious accounts and data created through the API; nothing committed but the images.
- [x] T036 [US5] Write `docs/guides/huong-dan-sinh-vien.md` (Vietnamese): introduction, how to read the guide, SV-01 to SV-11 each with purpose, steps, expected result, common messages copied from `frontend/src/shared/messages.vi.ts`; section "Chức năng chưa có trên giao diện" for SV-90 to SV-94 without steps (AC-S3-F21-005-01, 005-04)
- [x] T037 [US5] Capture screenshots for SV-01 to SV-11 at desktop 1366×768 and one phone width into `docs/guides/images/` named `<taskId>-<width>.png`; review each for personal data, cookies and tokens (AC-S3-F21-005-03)
- [ ] T038 [US5] Non-author walkthrough of the student guide per `contracts/walkthrough-record.md`; record in `specs/021-s3-documentation/walkthroughs/student-<date>.md`; fix and re-walk each failed step (AC-S3-F21-005-02) **Open**: needs a team member who did not write the guide.

## Phase 6: US6 — Staff guide (P1)

**Goal**: one section per role with its screens, first sign-in, and what has no screen.
**Independent test**: quickstart §5 for the staff guide.

- [x] T039 [US6] Build the role-to-task table from `backend/docs/ba/access-control-matrix.md` and `frontend/src/features/auth/permissions.ts`; flag each difference between the two (for example profile review: Housing Manager on screen, Accommodation Staff in the Sprint 2 role decision) to the owning feature and 3.02 (AC-S3-F21-006-02) Defect found on the running app: the Housing Manager's profile-review page shows "Không tải được dữ liệu" (backend answers 403; approval moved to Accommodation Staff, who has no screen). Handed to 3.02 (S3-F20) in the report; documented in CB-04.
- [x] T040 [US6] Write `docs/guides/huong-dan-can-bo.md` (Vietnamese): role table, CB-01 to CB-13 under each role that may open them, "Chức năng chưa có trên giao diện" for CB-90 to CB-96 (AC-S3-F21-006-01, 006-04)
- [x] T041 [US6] Write the first-sign-in and operator start-up section: temporary password and forced change, the on-screen "Quên mật khẩu" hint, creation of the first System Administrator from `DMS_BOOTSTRAP_ADMIN_*` (names only, never values) (AC-S3-F21-006-03)
- [x] T042 [US6] Capture staff screenshots per role into `docs/guides/images/` (same naming and privacy review as T037)
- [ ] T043 [US6] Non-author walkthrough per role; record in `specs/021-s3-documentation/walkthroughs/staff-<date>.md`; fix and re-walk (AC-S3-F21-006-04) **Open**: needs a team member who did not write the guide.

## Phase 7: US3 — ERD version 3 (P2)

**Goal**: ERD equal to the migrated schema, checked in the build.
**Independent test**: quickstart §3.

- [x] T044 [US3] ⏸ P-01 Write the ERD skeleton generator (location per P-01): reads `information_schema`/`pg_catalog` of a migrated database and emits one Mermaid `erDiagram` per Liquibase changelog folder (identity, student, housing, accommodation, application, finance, notification, platform) Done as `tools/docs/erd.py` reading `target/erd/schema.json` written by `ErdV3ConformanceIT`.
- [x] T045 [US3] Write `docs/design/erd-v3.md`: overview, the eight module diagrams (69 tables at the baseline), cross-module foreign keys, "Rules the schema cannot show" linking `backend/docs/design/erd-v1.md` §12, the Sprint 2 `data-model.md` files and constitution §V by locator, the diff against ERD v1, and the statement that the PNG ERDs are historical (AC-S3-F21-003-02)
- [x] T046 [US3] Add `backend/src/test/java/vn/edu/hust/dmhust/docs/ErdV3ConformanceIT.java`: migrate a fresh Testcontainers database, parse the Mermaid blocks of `docs/design/erd-v3.md`, compare tables, columns, PKs, FKs and unique constraints both ways, excluding `databasechangelog` and `databasechangeloglock`; tag `AC-S3-F21-003-01`
- [x] T047 [US3] In the PR, show `git diff --stat origin/main -- backend/docs` is empty except the new Sprint 3 record of T001, and `trace.py validate --strict` reports no source drift (AC-S3-F21-003-03; outside G8 by D-14) Done: `git diff --stat origin/main -- backend/docs` was empty on 2026-12-31 (S3-02 came from main).

## Phase 8: US4 — SRS version 3 (P2)

**Goal**: one requirements document with every story and AC and its status.
**Independent test**: quickstart §4.

- [x] T048 [US4] ⏸ P-01 Write the SRS generator (location per P-01): from `docs/traceability/registry.json` and spec AC headings, emit section 3 (per feature: stories, ACs with ID, title, kind, status, BR IDs linked to source and locator, spec link), section 5 (blocked and deferred ACs with blockers) and the status appendix; never copy BR text
- [x] T049 [US4] Write `docs/srs/srs-v3.md` sections 1, 2 and 4 by hand (purpose, scope, actors and roles, environment, constraints, quality requirements by constitution locator) and insert the generated sections (AC-S3-F21-004-01, 004-02)
- [x] T050 [US4] Add `backend/src/test/java/vn/edu/hust/dmhust/docs/SrsV3ConsistencyTest.java`: every registry story and AC appears exactly once with its status; no AC other than `implemented` is shown as delivered; no BR text longer than its ID and title appears; tags `AC-S3-F21-004-01`, `004-02`, `004-03`

## Phase 9: US7 — Technical index and configuration reference (P3)

**Goal**: one entry point; every setting described; every link works.
**Independent test**: quickstart §6.

- [x] T051 [P] [US7] Write `docs/technical/README.md`: links to `README.md`, `backend/README.md`, `backend/AGENTS.md`, `backend/docs/architecture.md`, `backend/docs/deployment.technical.md`, `backend/src/main/resources/db/changelog/README.md`, `frontend/README.md`, `frontend/DESIGN.md`, `docs/traceability/TRACEABILITY_CONTRACT.md` and the S3-F21 deliverables; copies nothing
- [x] T052 [P] [US7] Write `docs/technical/configuration.md`: one row per `${VAR}` in `backend/src/main/resources/application*.yml` (21 at the baseline) and per variable in `backend/.env.example` and `frontend/.env.example`, with purpose, required, default, secret yes/no; no secret value
- [x] T053 [US7] Add `backend/src/test/java/vn/edu/hust/dmhust/docs/ConfigurationReferenceTest.java`: every placeholder has a row and every row a placeholder or example entry; a secret row has an empty default; tag `AC-S3-F21-007-01`
- [x] T054 [US7] Add `backend/src/test/java/vn/edu/hust/dmhust/docs/DocumentationLinksTest.java`: resolve every relative link and `#anchor` (GitHub slug rule) in `docs/**/*.md` except `docs/traceability/`; tag `AC-S3-F21-007-02`

## Phase 10: Polish and cross-cutting

- [ ] T055 Regenerate every deliverable on the release-candidate commit (D-12) and update the `Baseline:` lines
- [ ] T056 Export PDFs of both guides for hand-in (not committed) (D-04)
- [x] T057 Update `backend/README.md` (not `backend/docs/`) and root `README.md` "Check your work" with the new checks and the coverage report; add the new tests' run times Done in root `README.md` and `AGENTS.md`.
- [ ] T058 Run `./mvnw spotless:apply` then `./mvnw verify` in `backend/`; run `trace.py validate --strict` and `trace.py evidence --strict`; report each check as PASS, BLOCKED or NOT TESTED; guide walkthrough ACs (005-02, 006-04) are NOT TESTED by G8 by design (D-14)

## Dependencies

- Phase 1 blocks everything; T001 (answers) blocks all, T003 decides paths.
- Phase 2 blocks US1 and US2. US2's generator (T021) needs `docs/api/openapi.json` from US1 (T013).
- US5 and US6 are independent of US1 to US4; they share T035 demo data. US6's T039 may raise defects for 3.02.
- US3, US4, US7 are independent of each other and of US1/US2 (US7's link test covers whatever deliverables exist).
- Phase 10 after all stories.

## Parallel opportunities

- US1: T014 and T015 together after T013.
- US2: T025 to T031 (one module each) in parallel after T024; cap parallel `./mvnw verify` runs at 2 to 3 (Docker limit).
- US5 and US6 writing (T036, T040) in parallel; US3, US4, US7 in parallel with each other.

## Implementation strategy

1. MVP = US1 (complete reference for all 153 operations) and the US2 baseline report (T017 to T024): together they make "Swagger API docs" and the measured part of "100% APIs tested" visible.
2. Then US5 and US6 (the WBS's second acceptance clause), then the US2 gap closing to 100%, then US3, US4, US7.
3. Each story is a separate PR in merge order; behavior defects found along the way go to their owners and never block unrelated stories.

## AC coverage

| AC | Tasks |
| --- | --- |
| 001-01 | T007, T008, T010 |
| 001-02 | T011, T012 |
| 001-03 | T008, T013, T016 |
| 001-04 | T014, T015 |
| 002-01 | T021, T024, T025–T031 |
| 002-02 | T021, T025–T031 |
| 002-03 | T021, T025–T031 |
| 002-04 | T017–T020, T022 |
| 002-05 | T022, T023, T033 |
| 003-01 | T044, T046 |
| 003-02 | T045 |
| 003-03 | T047 |
| 004-01 | T048, T049, T050 |
| 004-02 | T048, T050 |
| 004-03 | T050 |
| 005-01 | T034, T036 |
| 005-02 | T038 |
| 005-03 | T035, T037 |
| 005-04 | T036 |
| 006-01 | T040 |
| 006-02 | T039 |
| 006-03 | T041 |
| 006-04 | T040, T043 |
| 007-01 | T052, T053 |
| 007-02 | T051, T054 |
