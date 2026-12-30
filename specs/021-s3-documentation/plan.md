# Implementation Plan: S3-F21 — API reference, ERD and SRS version 3, and user guides

**Branch**: `docs/s3-f21-documentation` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md) | **Status**: DRAFT. Rests on draft assumptions D-01 to D-15 and plan questions P-01 to P-04, all pending A's confirmation (`ask-s3-f21.md`)

## Summary

3.03 produces five deliverables and four build checks that keep them true:

| Deliverable | Form | Check that keeps it true |
| --- | --- | --- |
| API reference | `docs/api/openapi.json` exported with every opt-in route on, plus the interactive view where `dms.docs.public=true` | `OpenApiContentIT` inventory grows from 123 to 153 operations; a new check compares the committed copy with the export |
| API test-coverage report | `backend/target/api-coverage/report.md` and `.json`, built in CI from requests recorded by passing MockMvc tests | The report generator fails the build on a gap once the baseline gaps are closed (AC-S3-F21-002-05) |
| ERD version 3 | `docs/design/erd-v3.md`, one Mermaid diagram per module plus an overview and an invariants section | `ErdV3ConformanceIT` compares it with `information_schema` of a freshly migrated Testcontainers database |
| SRS version 3 | `docs/srs/srs-v3.md`, generated from `docs/traceability/registry.json` and the specs, with a hand-written introduction | `SrsV3ConsistencyTest` checks every story and AC of the registry appears once with its status |
| User guides | `docs/guides/huong-dan-sinh-vien.md`, `docs/guides/huong-dan-can-bo.md` (Vietnamese, D-03), screenshots in `docs/guides/images/` | Non-author walkthrough records in `specs/021-s3-documentation/walkthroughs/`; `DocumentationLinksTest` |
| Technical index and configuration reference | `docs/technical/README.md`, `docs/technical/configuration.md` | `ConfigurationReferenceTest`, `DocumentationLinksTest` |

No business behavior, route, field, error code or table changes. Tests added to close coverage gaps exercise existing behavior only; a test that exposes a defect is handed to the owning feature and 3.02.

## Technical Context

**Language/Version**: Java 21 (backend tests and checks); Markdown and Mermaid (documents); Python 3 only if P-01 places generators under `tools/`
**Primary Dependencies**: Spring Boot 4, springdoc-openapi (already present), MockMvc, Testcontainers PostgreSQL, JUnit 5; `@redocly/cli` already used in CI for lint
**Storage**: none new. ERD check reads `information_schema` and `pg_catalog` of the test database
**Testing**: JUnit `*Test` (no Docker) and `*IT` (Testcontainers), method-level `@Tag("AC-S3-F21-…")`
**Target Platform**: repository documents; CI on GitHub Actions
**Project Type**: web service plus SPA; this feature adds documents and test-scope code
**Performance Goals**: the recorder adds no measurable time to `./mvnw verify` (target: under 5% of the ~7 minute run)
**Constraints**: no edit under `backend/docs/` (source-locked); no edit to `docs/traceability/registry.json` or `tools/` without the lead (proposals only); no secret in any document; frontend code is not changed
**Scale/Scope**: 153 operations, 69 tables, 127 stories and 662 ACs at the baseline; 11 student and 13 staff screen tasks, plus 12 operation groups without a screen (`contracts/guide-task-inventory.md`)

## Constitution Check

*Gate before Phase 0; re-checked after Phase 1 (result at the end).*

| Principle / gate | Verdict | Notes |
| --- | --- | --- |
| I Source provenance | PASS | Every AC cites the WBS row or a constitution locator; no invented API, role, table or enum. Gaps go to the ask sheet |
| II Diagram skepticism | PASS | ERD v3 is a new artifact built from the migrated schema, not from the PNG ERDs; ERD v1 and the PNGs are untouched (AC-003-03). No schema change, so no P0/P1 design finding applies |
| III Security | PASS | Guides and examples use fictitious data only (005-03); no secret values (001-04, 006-03, 007-01). Interactive view stays off unless `dms.docs.public=true` |
| IV Modular monolith | PASS | Recorder and checks are test-scope; nothing is added to `src/main` |
| V Data integrity | PASS | No changeset |
| VI HTTP and contracts | PASS | The reference documents only implemented operations (001-01, 001-03) |
| VII Quality | PASS with note | Analyze report and checklist are in this folder; implementation waits for A's answers ([S3-01]) |
| VIII Scope control | PASS | Behavior defects found by new tests go to their owners and 3.02 |
| IX Traceability | PASS with note | Registry delta proposed only (`registry.proposed-delta.json`); S3 IDs need `chore/s3-kickoff` merged. Guide ACs proved by walkthrough cannot reach G8 (D-14) |
| X Frontend | PASS | Guides describe existing screens only (005-04, 006-04); no frontend change |
| **Root `docs/` layout** | **DEVIATION, pending** | Constitution scope paragraph: "repository-root `docs/` holds traceability only (layout TRC-LAYOUT option B)". D-02 places deliverables there. Needs the owner's agreement and a PATCH amendment drafted by the agent, approved by the owner (Q-2). Fallback if refused: `documentation/` at the root, same structure |
| G1 Source inventory | PASS | Sources listed in spec §Source status |
| G2 Design gate | N/A | No diagram-derived schema or code |
| G3 Registry validates | NOT TESTED | Delta is not applied; validate after `chore/s3-kickoff` merges and the lead applies it |
| G4 Spec accepted | BLOCKED | Every AC `draft`; needs A's recorded answers |
| G5 Plan, checklist, tasks, analyze | PASS once this run completes | `plan.md`, `checklists/requirements.md`, `tasks.md`, `analysis-report.md` |
| G6 Schema re-check | N/A | No changeset |
| G7 Build green | NOT TESTED | Nothing implemented yet |
| G8 Strict trace evidence | NOT TESTED | Nothing implemented yet; guide walkthrough ACs stay NOT TESTED by design (D-14) |
| G9 Human review | NOT TESTED | PR review after implementation |

## Design

### D1. API reference (US-001)

1. Extend `OpenApiContentIT` to start with every `dms.finance.*.enabled` property and `dms.notification.debt-report.enabled` set to `true`, and add the 30 Finance operations to `IMPLEMENTED_OPERATIONS` (123 → 153). The existing equality assertion then gives AC-001-01 and 001-03 for all routes.
2. Mark opt-in operations in the document: an `x-dms-opt-in` extension and a description sentence naming the property and its default `false`, added by an `OpenApiCustomizer` bean. The document must say it wherever it is served, so the customizer lives in `platform.web` (main code, documentation only, no behavior). This is the only `src/main` change and is documentation metadata; it needs A's agreement (P-02).
3. Per-operation completeness (001-02): a new assertion in `OpenApiContentIT` that each operation has `summary`, `security` or an explicit public marker, and the error responses required by the rule in AC-S3-F21-001-02 (401 protected, 403 permission-gated, 400 takes input, 404 path variable, 409/429 when its handler or a filter can return them). Missing annotations are added to controllers as `@Operation`/`@ApiResponse` documentation only. Where a route's real error set is unknown, the check lists it and the owner confirms.
4. Commit `docs/api/openapi.json`; `OpenApiPublishedCopyIT` fails when it differs from the export (whitespace-normalized). CI lints the published copy with the same Redocly rule set.
5. 001-04: `OpenApiSecretScanTest` scans the published copy for secret-looking values (the `RepositoryHygieneTest` patterns) and for email addresses outside `example.*` domains; the existing `dms.docs.public` default stays `false` and a test asserts 404 on `/v3/api-docs` without it.

### D2. API test-coverage report (US-002)

1. **Recorder (test scope).** A `MockMvcBuilderCustomizer` registered by a test-only auto-configuration (listed in `src/test/resources/META-INF/spring.factories`, which already exists) adds `alwaysDo(ApiCallRecorder)`. For each request it writes one JSON line to `target/api-coverage/calls-<fork>.jsonl`: HTTP method, the matched pattern (`HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE`, or `UNMATCHED`), response status, request content type, and the current test's unique ID. The three `standaloneSetup` tests are listed as not recorded.
2. **Test identity.** A JUnit `BeforeEachCallback`/`AfterEachCallback` extension, auto-registered through `junit-platform.properties` and a `ServiceLoader` entry, keeps the test ID in an inheritable thread-local. Calls from worker threads in concurrency tests inherit it.
3. **Report generator.** Joins the call lines with the Surefire and Failsafe XML of the same run, keeps only calls from tests that passed, and classifies each operation: positive (2xx/3xx), unauthenticated (401), forbidden (403), invalid input (400). Expected categories per operation come from the reference: 401/403 if the operation has a security requirement, 400 if it has parameters or a body. Output: `report.json` (contract in `contracts/api-coverage-report.schema.json`) and `report.md`. Where the generator lives is P-01.
4. **Gate.** CI runs the generator after `verify`. Mode `report` while baseline gaps are open; switched to `enforce` (non-zero exit on any gap) by the last task of US-002. Changing the CI workflow is a shared-file change that needs the lead (P-03).
5. **Closing gaps.** Tests are added in each module's existing `*ApiIT`/authorization classes, one test method per missing category, tagged with the AC of the owning feature when one exists, else `@Tag("AC-S3-F21-002-0x")`. If a new test shows a defect (for example 200 where 403 is expected), it is not weakened: it is handed to the owner and 3.02 and the gap stays visible.

### D3. ERD version 3 (US-003)

1. `docs/design/erd-v3.md`: overview (module map), one `erDiagram` per module (identity, student, housing, accommodation, application, finance, notification, platform), each table with its columns, PK/FK/UK markers, then cross-module foreign keys, then "Rules the schema cannot show" linking ERD v1 §12, the Sprint 2 `data-model.md` files and constitution §V by locator, then the diff against ERD v1.
2. A one-off generator (P-01) reads the migrated database and writes the Mermaid skeleton; the author adds module grouping and prose.
3. `ErdV3ConformanceIT` parses the Mermaid blocks and compares tables, columns, PKs, FKs and unique constraints with `information_schema`/`pg_catalog` of a freshly migrated Testcontainers database (excluding Liquibase's own tables). Any difference fails with the object name.
4. 003-03: `SourceDocsUnchangedTest` is not needed: `trace.py validate --strict` already detects drift of locked sources, and the PR diff shows any `backend/docs/` change. The AC is proved by the existing source-lock check plus a task that asserts `git diff --stat origin/main -- backend/docs` is empty in the PR.

### D4. SRS version 3 (US-004)

1. Structure: 1 Introduction (purpose, scope, definitions, references); 2 Overall description (actors and roles, operating environment, constraints, assumptions); 3 Requirements by business area, one subsection per feature with its stories, their ACs (ID, title, kind, status, BR IDs linked to sources, spec link); 4 Quality requirements (security, sessions, concurrency, performance, localization) by constitution locator; 5 Open and blocked items; Appendix: status counts.
2. Sections 1, 2 and 4 are hand-written; 3, 5 and the appendix are generated from the registry (P-01). AC titles come from the spec headings; BR wording is never copied (004-02).
3. `SrsV3ConsistencyTest` loads the registry and the SRS and checks each story and AC appears once with its registry status, and that the SRS shows no AC as delivered unless `implemented` (004-03).

### D5. User guides (US-005, US-006)

1. Inventory first: `contracts/guide-task-inventory.md` lists every frontend route with its roles (from `frontend/src/features/auth/permissions.ts`) and every backend operation without a screen. Guide sections map one to one to that inventory.
2. Each task section: purpose, who may do it, steps, expected result, common messages (taken from `frontend/src/shared/messages.ts` so the wording matches the screen), screenshot.
3. Screenshots: a local run (`local` profile, development seed plus a fictitious demo data script) at 1366×768 desktop and one phone width per guide; file names follow the task ID. No real data (005-03). Replaced by staging captures when S3-F23 provides demo data (D-11).
4. Walkthroughs: a non-author follows each task on the stated commit and fills `walkthroughs/<guide>-<date>.md` (contract in `contracts/walkthrough-record.md`). Every failed step is fixed and re-walked.
5. PDF export for hand-in with a Markdown-to-PDF tool in a local or CI step, not committed (D-04).

### D6. Technical index and configuration reference (US-007)

1. `docs/technical/README.md` links (does not copy) `README.md`, `backend/README.md`, `backend/docs/architecture.md`, `backend/docs/deployment.technical.md`, the changelog README, `frontend/README.md`, `frontend/DESIGN.md`, the deliverables above and the traceability contract.
2. `docs/technical/configuration.md`: one row per environment variable referenced in `backend/src/main/resources/application*.yml` (21 `${VAR}` names at the baseline) and in `backend/.env.example` and `frontend/.env.example`, with purpose, required, default, secret yes/no.
3. `ConfigurationReferenceTest` extracts `${VAR` placeholders and fails if one is missing from the table or a table row names no placeholder; it also fails if a row's default column contains a value for a variable marked secret.
4. `DocumentationLinksTest` resolves every relative link and `#anchor` in `docs/**/*.md` (excluding `docs/traceability/`) against the file tree and GitHub's heading-slug rule.

## Project Structure

### Documentation (this feature)

```text
specs/021-s3-documentation/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── api-coverage-report.schema.json
│   ├── documentation-layout.md
│   ├── guide-task-inventory.md
│   └── walkthrough-record.md
├── checklists/requirements.md
├── tasks.md
├── analysis-report.md
└── registry.proposed-delta.json
```

### Deliverables and code (repository root; D-02 pending)

```text
docs/
├── api/openapi.json
├── design/erd-v3.md
├── srs/srs-v3.md
├── guides/
│   ├── huong-dan-sinh-vien.md
│   ├── huong-dan-can-bo.md
│   └── images/
├── technical/
│   ├── README.md
│   └── configuration.md
└── traceability/            (unchanged)

backend/src/main/java/vn/edu/hust/dmhust/platform/web/
└── OpenApiOptInCustomizer.java          (documentation metadata only; P-02)

backend/src/test/java/vn/edu/hust/dmhust/
├── platform/web/OpenApiContentIT.java   (extended)
├── platform/web/OpenApiPublishedCopyIT.java
├── docs/ErdV3ConformanceIT.java
├── docs/SrsV3ConsistencyTest.java
├── docs/ConfigurationReferenceTest.java
├── docs/DocumentationLinksTest.java
├── docs/OpenApiSecretScanTest.java
└── support/apicoverage/ (ApiCallRecorder, TestIdExtension, auto-configuration)
```

**Structure Decision**: deliverables live outside `backend/docs/` (source-locked) in repository-root `docs/` per D-02; checks are backend tests so that `trace.py` sees their JUnit results (D-14). ArchUnit: the new `docs` test package holds tests only and imports no module internals.

## Plan questions (added to the ask sheet)

| ID | Question | Recommended |
| --- | --- | --- |
| P-01 | Where do the generators (coverage report, ERD skeleton, SRS) live? | `tools/docs/` as Python scripts, with self-tests, reviewed by the lead (shared tooling) |
| P-02 | May 3.03 add documentation-only code to `src/main` (`OpenApiOptInCustomizer`, `@Operation`/`@ApiResponse` annotations)? | Yes, documentation metadata only, no behavior change |
| P-03 | May the CI workflow gain the coverage-report step (report mode, then enforce)? | Yes, with the lead's review; never weakens an existing gate |
| P-04 | Which ERD v1 content is superseded by ERD v3? | None: ERD v1 stays the Sprint 1 record; ERD v3 is the current model and links ERD v1 |

## Complexity Tracking

| Deviation | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| Deliverables in root `docs/` (constitution: traceability only) | Readers expect `docs/`; `backend/docs/` is locked; guides are not backend documents | `specs/021-…/` hides user guides inside a feature folder; `documentation/` is the fallback if the owner refuses |
| Test-scope recorder and generator | "100% APIs tested" needs executed evidence (constitution §VIII); a path grep found only a lower bound | Static scan misses helper-built paths and counts failed or skipped tests |

## Post-design Constitution Check

Unchanged from the table above. The only open deviation is the root `docs/` layout (Q-2). No ERROR: the deviation is recorded and waits for the owner.
