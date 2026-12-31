# Research: S3-F21

Each item: decision, rationale, alternatives. Items marked "pending" depend on A's answers (`ask-s3-f21.md`).

## R-1 How to measure "100% APIs tested"

- **Decision:** Record, at the MockMvc layer, every request a test sends (method, matched route pattern, status), tag it with the test's unique ID, and keep only requests from tests that passed in the same run's JUnit XML. Classify per operation into positive, 401, 403 and 400.
- **Rationale:** All 95 HTTP test classes use MockMvc (56 through `@AutoConfigureMockMvc`, 3 `standaloneSetup`); none uses a real HTTP client. The matched pattern (`HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE`) maps a concrete URL to its operation without regex guessing. Joining with JUnit XML satisfies constitution §VIII (a skip or failure is never a pass).
- **Evidence for rejecting static analysis:** a literal-path scan of `backend/src/test` on 2026-12-30 matched 146 of 153 operations to an HTTP test and 123 to a 401/403 assertion. A grep then found the remaining 7 paths (`check-in`, `transfer`, `checkout`, `cancel`, appeal file, application evidence file, `password-resets`) in HTTP test classes that build paths in helpers. The scan cannot tell a passing test from a skipped one and cannot see helper-built paths, so its numbers are a lower bound only.
- **Alternatives:** JaCoCo controller-method coverage (shows a line ran, not which status was asserted, and counts unit tests); springdoc + a contract-testing tool (adds a dependency and does not see existing tests); manual matrix (not executable, drifts).

## R-2 Opt-in routes in the reference

- **Decision (pending D-07):** Export the OpenAPI document with every opt-in property on; mark each opt-in operation with its property and default.
- **Rationale:** 32 operations are off by default; 30 of them are absent from today's `backend/target/openapi.json`. A reader of a reference that omits them cannot learn the Finance API at all. Marking them keeps "documents only implemented behavior" true, because they are implemented.
- **Alternatives:** a second document for opt-in routes (two sources of truth); omit until enabled (fails AC-001-01).

## R-3 ERD notation and check

- **Decision (pending D-08):** Mermaid `erDiagram` in Markdown, one diagram per module, checked against `information_schema` of a migrated Testcontainers database.
- **Rationale:** renders on GitHub, diffs as text, parses for the check. 69 tables in one diagram would be unreadable; module grouping matches the ownership rule (constitution §IV).
- **Alternatives:** draw.io or PNG (cannot be checked; the PNG ERDs are already historical, constitution §II); SchemaSpy or dbdocs HTML (generated, not reviewable in a PR, adds tooling).

## R-4 SRS form

- **Decision (pending D-10):** Generated from the registry and spec headings, with hand-written introduction, overall description and quality requirements, loosely following the IEEE 830 / ISO 29148 outline.
- **Rationale:** the registry already holds 127 stories and 662 ACs with status; generating avoids a second, drifting copy and respects §IX (spec owns wording, BA files own BR wording).
- **Alternatives:** narrative SRS written by hand (duplicates specs, drifts within days while Sprint 2 is open); "the specs are the SRS" (fails the WBS deliverable "SRS v3").

## R-5 Guide language and format

- **Decision (pending D-03, D-04):** Vietnamese Markdown guides in the repository; PDF export for hand-in, not committed. Technical documents in English.
- **Rationale:** the users are HUST students and staff; the interface defaults to Vietnamese (S1-F11 AC-001-02). FE-05 named the user guide among the things the language choice affects. Repository artifacts are English by team convention.
- **Alternatives:** bilingual guides (doubles the work and walkthroughs for 1 point of estimate); Word documents (not reviewable in PRs).

## R-6 Where checks run

- **Decision (pending D-14):** Backend JUnit tests (`*Test` without Docker, `*IT` with Testcontainers) that read repository-root files, as `RepositoryHygieneTest` and `CiWorkflowTest` already do.
- **Rationale:** `trace.py evidence --strict` reads JUnit XML only; a check outside JUnit cannot prove an AC.
- **Alternatives:** CI shell steps (invisible to the traceability gate); frontend Vitest (wrong layer for schema and OpenAPI).

## R-7 Screens available for the guides

- **Finding:** `frontend/src/features/auth/permissions.ts` lists the routes. Student: sign-in, registration, password change, home, profile, correction request, history, documents, intakes, own applications (list and detail with edit, withdraw, appeal). Staff: home, buildings, room types, rooms, occupancy, room history, student search and record, profile review, correction queue, intake administration, application review, appeals.
- **No screen yet:** staff account administration (System Administrator), allocation and residency (2.05), metering, billing and debt (2.06), payments (2.07, not built), notices and email preference (2.08), audit history, notice failures.
- **Consequence:** the "Admin" guide in the strict sense (System Administrator) has almost nothing on screen today; D-01 broadens it to all staff and D-09 lists what has no screen.

## R-8 Root `docs/` layout

- **Finding:** the constitution says "repository-root `docs/` holds traceability only (layout TRC-LAYOUT option B)", chosen 2026-11-21 (`backend/docs/reviews/sprint1/04-design-gate.md` C5). `backend/docs/` is source-locked.
- **Decision (pending D-02):** propose new subfolders under root `docs/` with a PATCH amendment for the owner; fallback `documentation/`.
