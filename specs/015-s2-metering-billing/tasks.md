# Tasks: S2-F15 backend metering, billing and debt

## Current C-owned persistence execution (runner CI)

Completion evidence at head a79185d is recorded in publication-ci-evidence.json, runner48330766537/artifact16298647865. It supersedes historical pending-runtime notes on T153/T159–T164. These checked items describe their specific owned slices. Full HTTP/producer workflow tasks retain their separate status. T165 is the next feed change and requires evidence for its own revision.

T165 now has runtime evidence at head00af864 in feed-ci-evidence.json, runner48334721404/artifact16299594369. All740 JUnit cases passed, including the committed-snapshot/read-only/gap/pagination assertions. The backend-tests job succeeded through dependency scan. The separate image CVE gate remains failed, and A/D consumer delivery remains outside T165.

T166/T167 now have runtime evidence at heade76a63e in import-ci-evidence.json, runner48342242675/artifact16304204956. All746 cases passed. The three import PostgreSQL methods executed successfully after the fixture correction. Historical pending-runtime notes on those tasks are superseded by this evidence. Full semantic coordination and authenticated HTTP are separate work.

The user directs continuation of all independent C work and chooses the existing CI runner for real PostgreSQL. Draft PR https://github.com/phucuwu/DM-HUST/pull/62 enables the unchanged pull_request workflow. No new approval wait is introduced. Prefix schema tests are separate from coordinated production-master integration; no existing shared migration/config is edited.

- [x] T150 [S2-F15:T150] [WBS 2.06][TECHNICAL] Enable existing backend CI by opening draft PR62; owner: feature execution evidence. Dependency:T149. Evidence: actual draft URL, baseline run48098638083; run start is not passing JUnit evidence.
- [x] T151 [S2-F15:T151] [US-S2-F15-002][AC-S2-F15-002-01] Write MeterSchemaIT and FinanceSchemaFixtureSupport, compile locally and execute RED against actual PostgreSQL in CI before Finance DDL. Owner: finance/infrastructure/persistence test package. Dependency:T150. Assert actual owned tables/zero business seed, utility/unit/precision/uniqueness and append-only rerun. Evidence: runner XML, not missing-file/compile/Docker failure.
- [x] T152 [S2-F15:T152] [US-S2-F15-002][AC-S2-F15-002-01] Implement finance/000-finance-write-support.xml and001-finance-meter.xml after T151 RED. No master edit, one change per changeset; prefix-only until shared integration accepted. Evidence: real PostgreSQL GREEN/XML and source-grounded schema recheck.
- [x] T153 [S2-F15:T153] [US-S2-F15-004][US-S2-F15-009][AC-S2-F15-004-05][AC-S2-F15-009-01][AC-S2-F15-009-02] Publish FinanceBillingGuard and implement C-owned guard persistence with mandatory caller transaction; test missing tx/read-only/sorted locks/rollback/concurrent writers on CI. Owner: finance/contract and infrastructure/persistence, assigned tests. Dependency:T152. This is C guard delivery, not D adapter delivery; no source locks or D writes.
- [ ] T154 [S2-F15:T154] [US-S2-F15-002][US-S2-F15-003][AC-S2-F15-002-01][AC-S2-F15-002-02][AC-S2-F15-002-05][AC-S2-F15-002-08][AC-S2-F15-003-01][AC-S2-F15-003-02] Implement assignment/import/reading/tariff prefix schema and focused owned repositories after failing constraint/transaction tests. Owner: finance/002..005 XML, domain and persistence tests/adapters. Dependency:T152. Prove history/current revision consistency and import atomicity; HTTP authorization remains dependent on actual A capability.
- [x] T155 [S2-F15:T155] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-04] Implement bounded RFC4180 CSV parsing/whole-file source validation after failing tests; exact timestamps/decimals/header/BOM/row counts, no partial accepted subset, immutable outputs. Owner: finance metering input source/test files. Dependency:T143, independent of A/D. Register actual supplemental TC IDs and method tags.

## Current execution authorization

The actual user now authorizes implementation despite the reported gate/checklist state; see [implementation-authorization.md](implementation-authorization.md), `## Actual user decision`. Earlier blanket wait-for-approval prose is historical where this decision overrides it. No lead/consumer approval or producer delivery is invented. T143 onward decomposes independent pure-domain work from the original integration-sized tasks; a policy test does not complete an original HTTP/DB task.

- [x] T143 [S2-F15:T143] [WBS 2.06][TECHNICAL] Record the actual human authorization and independent domain execution cut. Owner: implementation-authorization.md and tasks.md. Dependency: none; evidence: actual user text, no manufactured external approval.
- [x] T144 [S2-F15:T144] [US-S2-F15-004][AC-S2-F15-004-01][AC-S2-F15-004-02][AC-S2-F15-004-03][AC-S2-F15-004-04] Write and run meaningful failing night/rent boundary tests in the originally allocated FinanceF1500401Test..00404Test files. Dependency: T143. Domain-only synthetic facts; no D delivery claim. Evidence: actual RED Surefire XML.
- [x] T145 [S2-F15:T145] [US-S2-F15-005][AC-S2-F15-005-01][AC-S2-F15-005-02][AC-S2-F15-005-04] Write and run meaningful failing utility/remainder/zero-night tests in FinanceF1500501Test/00502Test/00504Test. Dependency: T143. Evidence: actual RED XML.
- [x] T146 [S2-F15:T146] [US-S2-F15-004][US-S2-F15-005][AC-S2-F15-004-01][AC-S2-F15-004-02][AC-S2-F15-004-03][AC-S2-F15-004-04][AC-S2-F15-005-01][AC-S2-F15-005-02][AC-S2-F15-005-04] Implement pure BillableNightPolicy, UtilitySharePolicy and exact-value support under finance/domain. Dependencies: T144,T145. Assert left-limit midnight, month length, no overlapping residency facts, half-up largest remainder/unsigned UUID, immutable inputs/results and bounded exact money. Evidence: passing methods XML plus boundary/negative cases; no HTTP/producer completion.
- [x] T147 [S2-F15:T147] [US-S2-F15-002][US-S2-F15-006][US-S2-F15-008][US-S2-F15-009][AC-S2-F15-002-03][AC-S2-F15-002-04][AC-S2-F15-002-06][AC-S2-F15-006-01][AC-S2-F15-008-01][AC-S2-F15-008-02][AC-S2-F15-008-03][AC-S2-F15-008-04][AC-S2-F15-009-01][AC-S2-F15-009-02] Write failing policy tests for readings/rollover, issuance dates, posted balances/as-of/credit/completeness. Owner: finance/domain tests, named in execution evidence. Dependency:T143. Assertions derive from original tagged ACs; real adapters remain required separately.
- [x] T148 [S2-F15:T148] [US-S2-F15-002][US-S2-F15-006][US-S2-F15-008][US-S2-F15-009][AC-S2-F15-002-03][AC-S2-F15-002-04][AC-S2-F15-002-06][AC-S2-F15-006-01][AC-S2-F15-008-01][AC-S2-F15-008-02][AC-S2-F15-008-03][AC-S2-F15-008-04][AC-S2-F15-009-01][AC-S2-F15-009-02] Implement MeterReadingPolicy, BillingCalendarPolicy, PostedBalancePolicy and FinancialReadinessPolicy. Dependency:T147. Owner: finance/domain. Evidence: real positive/negative/boundary XML, no default-zero completeness or partial producer integration claim.
- [x] T149 [S2-F15:T149] [WBS 2.06][TECHNICAL] Run formatter, domain/architecture/existing unit checks and available backend gates; inspect XML, register actual symbols/methods, record unsupported integration honestly and commit/push owned changes. Dependencies:T146,T148. Owner: finance source/tests, registry, feature execution report. Do not mark whole AC implemented from local PASS.

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


**Date**: 2026-12-08 | **Branch**: feat/s2-metering-billing | **Baseline**: main065527c integrated by b5e1bcb | **Offer**: p07-upstream-1.

**Conditional review backlog, not an implementation authorization.** The user confirmed the proposed design directions and Q1–Q5; all 50 ACs retain 5 draft/45 blocked pending the applicable actual admission/consumer gates in questions-before-implementation.md. User requests tasks from accepted behavior: source-confirmed requirements are mapped below, while all code/test/schema work is explicitly BLOCKED until accepted ACs/contracts and gates exist. The real P05 user confirmation is recorded in refinement-decisions.md; task generation itself still grants no external/global acceptance. Only review-preparation tasks marked REVIEW_READY may proceed now. No Java, SQL migration or new test source is generated in P04.

## Format and evidence rules

Txxx is local; S2-F15:Txxx is the unique feature-qualified reference. Only T003 is checked for executed read-only verification; all behavioral tasks remain unchecked. USn labels map to US-S2-F15-00n (US10 -> 010). Proposed TC IDs/class#method names are stable review allocations, not existing registered tests. Before renaming, review/update the mapping and owning tasks. TC-S2 formats are supported by merged main; historical F15-P00-11 is resolved. Every test method needs @Tag("AC-...") and each linked @Tag("BR-...") at method level; never claim class-level coverage. Relevant Java methods need TRACE US/AC/BR, not fabricated BRs for technical tasks.

Tests first: each implementation task depends on its behavioral test's meaningful RED assertion (not syntax/infrastructure failure), then the final delivery task requires passing JUnit XML and CI evidence at the real SHA. Proposed method names contain no assertion by themselves. No local PASS or skipped test promotes an AC. Registry links are added with actual code/tests in the same implementation PR; source-lock only authorized humans, never agent trace.py lock. Current main format/source baseline already supplies assigned S2 compatibility; do not reimplement it.

## Phase 1: Review setup / contract PR (no project reinitialization)

- [ ] T001 [S2-F15:T001]  Prepare separate contract-review PR content and completion-gap inventory; do not open/send automatically.

  - **Owner/files**: C: `specs/015-s2-metering-billing/contracts/http-api.md`, `contracts/openapi.proposed.json`, `contracts/dependency-contract.md`, `design-gate.md`.
  - **Depends on**: None; **status**: REVIEW_READY; **blockers**: None for drafting; actual review/approval remains external.
  - **Assertion**: Every proposed endpoint/DTO has an AC purpose; meter/tariff/history/evidence read/upload contracts are now drafted; any unaccepted contracts remain explicit blocking gaps, not silently outside coverage.
  - **Evidence**: Reviewable backend contract-only diff with unresolved choices and named A/D/housing/frontend-consumer reviewers; no invented approvals.

- [ ] T002 [S2-F15:T002]  Record real spec/design and refined money/input/retention decisions and obtain lead review before implementation.

  - **Owner/files**: C documentation only: `specs/015-s2-metering-billing/spec.md`, `research.md`, `data-model.md`, `design-gate.md`; human approval owner lead/BA as applicable.
  - **Depends on**: T001; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Each AC to execute is actually ready with verifiable approval; selected scale/maxima/comparator/cardinality/cutoff/retention are not re-asked; affected schema/consumer acceptance stays blocked.
  - **Evidence**: Actual human decision text/date/role and reviewed diff, not agent-generated approval_ref.

- [x] T003 [S2-F15:T003] [WBS 2.06][TECHNICAL] Verify merged S2 checker/source compatibility and draft graph registration, without editing shared tools or source-lock.

  - **Owner/files**: C read-only verification: `tools/traceability/traceability/trace.py`, checker self-tests, canonical `docs/traceability/registry.json`; feature draft append only, source-lock unchanged from main.
  - **Depends on**: None (independent read-only verification); **status**: DONE_READ_ONLY_VERIFICATION; **blockers**: None for this verified format/base-source substep; F15 G4/G6 are not claimed passed.
  - **Assertion**: Merged checker accepts real S1/S2 formats and original BR-S2-ACC/APP/PAY/NOT,32 self-tests pass; canonical plus F15 draft source graph validates with unchanged main lock and no existing record changes.
  - **Evidence**: main065527c merged by b5e1bcb,32 unchanged checker tests PASS with canonical workspace TEMP (Windows sandbox/default8.3 TEMP failures recorded,not hidden); strict validation after actual draft registration. No new approval_ref,source-lock/checker patch or Java runtime evidence.

- [ ] T004 [S2-F15:T004]  Freeze real producer/consumer contracts, version, global guards and transaction ordering.

  - **Owner/files**: C with D/A/assigned housing owner: `specs/015-s2-metering-billing/contracts/dependency-contract.md`, `plan.md`.
  - **Depends on**: T001, T002; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Use existing merged AccountStatusQuery instead of duplicate subject port; pin PR53/58/59/60/61 and D/B actual offered revisions, publish C guard/query/feed contracts before expecting D adapters; no mutually waiting delivery prerequisite. Every producer must later have actual accepted revision; effective facts and posted-time facts differ correctly; no cyclic imports, stale clearance or default-zero source.
  - **Evidence**: Actual owner acceptances and contract test inventory. Current p07-upstream-1 is PROPOSED, upstream evidence pinned in upstream-review.json; actual C interface acceptances/adapters pending.

- [ ] T005 [S2-F15:T005]  Freeze complete backend HTTP/security/file contract and shared operation catalog handoff.

  - **Owner/files**: C+A+lead and affected consumers: `specs/015-s2-metering-billing/contracts/http-api.md`, `contracts/openapi.proposed.json`; reviewed proposed changes to `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/contract/Operation.java` and authorization map owned by A.
  - **Depends on**: T002, T004; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Existing cookie/CSRF/status semantics preserved; every in-scope history/exception/evidence action has agreed DTO/permission/scope/error/limits; no new503 mapping; FINANCE_CHARGE_ADJUST exactly matches pending PR61, central audit viewer belongs to A. Confirm fresh actor/session revalidation capability with A; AccountStatusQuery alone does not refresh roles.
  - **Evidence**: Frozen contract version and named consumer approval, all schema fields/limits testable, no frontend code.

## Phase 2: Foundational migration and contract evidence (serialized)

P05 schema-prefix protocol (selected AN04 correction): T007 authors `FinanceSchemaFixtureSupport` using real PostgreSQL and Liquibase, no full application boot. Apply the unchanged production baseline master and then each owned finance XML in dependency order in separate Liquibase updates on the same database, checking DATABASECHANGELOG identities to avoid reapplication. Before production finance inclusion, these are schema-only tests, not Hibernate/HTTP evidence. After T027, the master may already include those XMLs; the same identity check must skip previously applied files, never include the same changesets twice in a synthetic combined tree. T027 separately proves production-master fresh/populated upgrade and full Hibernate validation. Tests must fail for actual missing constraints, never because an uncoordinated master include or unfinished JPA boot is unavailable.

No shared catalog/master/registry parallel editing. Proposed data-model constraints below remain blocked until T002/T004/T005 and G6; one change per changeset.

- [ ] T006 [S2-F15:T006] [WBS 2.06][TECHNICAL] Write architecture and existing-authentication contract regressions first.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/FinanceBoundariesTest.java`, `api/FinanceAuthenticationIT.java`; existing `backend/src/test/java/vn/edu/hust/dmhust/architecture/ArchitectureRulesTest.java` coordinated with owner.
  - **Depends on**: T002, T003, T004, T005; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: No foreign repository/API import or cycle; platform isolated; unauthorized/CSRF/expired-session requests have zero financial effect.
  - **Evidence**: Meaningful red boundary/security fixtures, then real JUnit XML after implementation; source `backend/docs/architecture.md`, Module layout / HTTP and security.

- [ ] T007 [S2-F15:T007] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_meter before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/MeterSchemaIT.java`; planned shared test-only `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/FinanceSchemaFixtureSupport.java` (serialized fixture ownership).
  - **Depends on**: T002, T003, T004, T005, T006; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_meter constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_meter.id`, `data-model.md` -> `finance_meter.utility`, `data-model.md` -> `finance_meter.unit`, `data-model.md` -> `finance_meter.register_identity`, `data-model.md` -> `finance_meter.register_limit`, `data-model.md` -> `finance_meter.evidence_revision`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T008 [S2-F15:T008] [WBS 2.06][TECHNICAL] Add only approved append-only finance_meter persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/001-finance-meter.xml`, `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/MeterEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/MeterSchemaIT.java`.
  - **Depends on**: T007; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_meter.id`, `data-model.md` -> `finance_meter.utility`, `data-model.md` -> `finance_meter.unit`, `data-model.md` -> `finance_meter.register_identity`, `data-model.md` -> `finance_meter.register_limit`, `data-model.md` -> `finance_meter.evidence_revision`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 additional owned schema**: `data-model.md` -> `finance_publication_fence.id`; `data-model.md` -> `finance_publication_fence.ledger_revision`; `data-model.md` -> `finance_student_guard.student_account_id`; `data-model.md` -> `finance_room_utility_guard.room_id`; `data-model.md` -> `finance_room_utility_guard.utility`; `data-model.md` -> `finance_student_month_guard.student_account_id`; `data-model.md` -> `finance_student_month_guard.billing_month`; `data-model.md` -> `finance_request.actor_id`; `data-model.md` -> `finance_request.operation`; `data-model.md` -> `finance_request.resource_key`; `data-model.md` -> `finance_request.request_id`; `data-model.md` -> `finance_request.payload_sha256`; `data-model.md` -> `finance_request.response_json`; `data-model.md` -> `finance_request.created_at`; `data-model.md` -> `finance_evidence.id`; `data-model.md` -> `finance_evidence.kind`; `data-model.md` -> `finance_evidence.content`; `data-model.md` -> `finance_evidence.sha256`; `data-model.md` -> `finance_evidence.size_bytes`; `data-model.md` -> `finance_evidence.media_type`; `data-model.md` -> `finance_evidence.actor_id`; `data-model.md` -> `finance_evidence.created_at`; `data-model.md` -> `finance_evidence.retention_held`. Add tables/history in the already-owned finance XML or `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml` for T008; one change per changeset. Extend the preceding RED schema test before GREEN, asserting actual bounds/keys/history; no external module/source-lock edits.

  - **P06 constraint completion**: `data-model.md` -> `finance_publication_fence.last_posted_at`, `data-model.md` -> `finance_source_correction.id`, `data-model.md` -> `finance_source_correction.source_kind`, `data-model.md` -> `finance_source_correction.source_id`, `data-model.md` -> `finance_source_correction.previous_revision`, `data-model.md` -> `finance_source_correction.corrected_revision`, `data-model.md` -> `finance_source_correction.evidence_reference`, `data-model.md` -> `finance_source_correction.reason`, `data-model.md` -> `finance_source_correction.actor_id`, `data-model.md` -> `finance_source_correction.recorded_at`, `data-model.md` -> `finance_meter.normalized_identity`, `data-model.md` -> `finance_meter.revision`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

  - **P07 upstream storage/counter assertions**: `data-model.md` -> `finance_evidence.content` stores bounded private BYTEA with size/octet_length consistency; `data-model.md` -> `finance_publication_fence.last_notice_position`, `data-model.md` -> `finance_publication_fence.last_readiness_position` are transactional counters. Preceding T007 RED proves exact byte bound/length/SHA and rollback, no S3 credentials or unapproved deletion.

- [ ] T009 [S2-F15:T009] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_meter_assignment before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/MeterAssignmentSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T008; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_meter_assignment constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_meter_assignment.id`, `data-model.md` -> `finance_meter_assignment.meter_id`, `data-model.md` -> `finance_meter_assignment.room_id`, `data-model.md` -> `finance_meter_assignment.effective_from`, `data-model.md` -> `finance_meter_assignment.effective_to`, `data-model.md` -> `finance_meter_assignment.evidence_reference`, `data-model.md` -> `finance_meter_assignment.utility`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T010 [S2-F15:T010] [WBS 2.06][TECHNICAL] Add only approved append-only finance_meter_assignment persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/002-finance-meter-assignment.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/MeterAssignmentEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/MeterAssignmentSchemaIT.java`.
  - **Depends on**: T009; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_meter_assignment.id`, `data-model.md` -> `finance_meter_assignment.meter_id`, `data-model.md` -> `finance_meter_assignment.room_id`, `data-model.md` -> `finance_meter_assignment.effective_from`, `data-model.md` -> `finance_meter_assignment.effective_to`, `data-model.md` -> `finance_meter_assignment.evidence_reference`, `data-model.md` -> `finance_meter_assignment.utility`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 additional owned schema**: `data-model.md` -> `finance_meter_assignment_revision.id`; `data-model.md` -> `finance_meter_assignment_revision.assignment_id`; `data-model.md` -> `finance_meter_assignment_revision.revision`; `data-model.md` -> `finance_meter_assignment_revision.effective_from`; `data-model.md` -> `finance_meter_assignment_revision.effective_to`; `data-model.md` -> `finance_meter_assignment_revision.meter_id`; `data-model.md` -> `finance_meter_assignment_revision.room_id`; `data-model.md` -> `finance_meter_assignment_revision.utility`; `data-model.md` -> `finance_meter_assignment_revision.evidence_reference`; `data-model.md` -> `finance_meter_assignment_revision.source_correction_id`; `data-model.md` -> `finance_meter_assignment_revision.reason`; `data-model.md` -> `finance_meter_assignment_revision.recorded_at`; `data-model.md` -> `finance_meter_assignment_revision.actor_id`. Add tables/history in the already-owned finance XML or `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml` for T008; one change per changeset. Extend the preceding RED schema test before GREEN, asserting actual bounds/keys/history; no external module/source-lock edits.

  - **P06 constraint completion**: `data-model.md` -> `finance_meter_assignment.current_revision`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T011 [S2-F15:T011] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_import before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/ImportSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T010; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_import constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_import.id`, `data-model.md` -> `finance_import.source_digest`, `data-model.md` -> `finance_import.source_reference`, `data-model.md` -> `finance_import.actor`, `data-model.md` -> `finance_import.outcome`, `data-model.md` -> `finance_import.revision`, `data-model.md` -> `finance_import.recorded_at`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T012 [S2-F15:T012] [WBS 2.06][TECHNICAL] Add only approved append-only finance_import persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/003-finance-import.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/ImportEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/ImportSchemaIT.java`.
  - **Depends on**: T011; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_import.id`, `data-model.md` -> `finance_import.source_digest`, `data-model.md` -> `finance_import.source_reference`, `data-model.md` -> `finance_import.actor`, `data-model.md` -> `finance_import.outcome`, `data-model.md` -> `finance_import.revision`, `data-model.md` -> `finance_import.recorded_at`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

- [ ] T013 [S2-F15:T013] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_reading before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/ReadingSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T012; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_reading constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_reading.id`, `data-model.md` -> `finance_reading.meter_id`, `data-model.md` -> `finance_reading.observed_at`, `data-model.md` -> `finance_reading.accepted_at`, `data-model.md` -> `finance_reading.register_value`, `data-model.md` -> `finance_reading.unit`, `data-model.md` -> `finance_reading.import_id`, `data-model.md` -> `finance_reading.source_revision`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T014 [S2-F15:T014] [WBS 2.06][TECHNICAL] Add only approved append-only finance_reading persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/004-finance-reading.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/ReadingEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/ReadingSchemaIT.java`.
  - **Depends on**: T013; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_reading.id`, `data-model.md` -> `finance_reading.meter_id`, `data-model.md` -> `finance_reading.observed_at`, `data-model.md` -> `finance_reading.accepted_at`, `data-model.md` -> `finance_reading.register_value`, `data-model.md` -> `finance_reading.unit`, `data-model.md` -> `finance_reading.import_id`, `data-model.md` -> `finance_reading.source_revision`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 additional owned schema**: `data-model.md` -> `finance_source_correction.id`; `data-model.md` -> `finance_source_correction.source_kind`; `data-model.md` -> `finance_source_correction.source_id`; `data-model.md` -> `finance_source_correction.previous_revision`; `data-model.md` -> `finance_source_correction.corrected_revision`; `data-model.md` -> `finance_source_correction.evidence_reference`; `data-model.md` -> `finance_source_correction.reason`; `data-model.md` -> `finance_source_correction.actor_id`; `data-model.md` -> `finance_source_correction.recorded_at`; `data-model.md` -> `finance_reading_revision.id`; `data-model.md` -> `finance_reading_revision.reading_id`; `data-model.md` -> `finance_reading_revision.revision`; `data-model.md` -> `finance_reading_revision.register_value`; `data-model.md` -> `finance_reading_revision.observed_at`; `data-model.md` -> `finance_reading_revision.source_correction_id`; `data-model.md` -> `finance_reading_revision.evidence_reference`; `data-model.md` -> `finance_reading_revision.recorded_at`; `data-model.md` -> `finance_reading_revision.actor_id`. Add tables/history in the already-owned finance XML or `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml` for T008; one change per changeset. Extend the preceding RED schema test before GREEN, asserting actual bounds/keys/history; no external module/source-lock edits.

  - **P06 constraint completion**: `data-model.md` -> `finance_reading.current_revision`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T015 [S2-F15:T015] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_tariff before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/TariffSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T014; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_tariff constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_tariff.id`, `data-model.md` -> `finance_tariff.utility`, `data-model.md` -> `finance_tariff.assignment_scope`, `data-model.md` -> `finance_tariff.unit_price`, `data-model.md` -> `finance_tariff.effective_month`, `data-model.md` -> `finance_tariff.actor`, `data-model.md` -> `finance_tariff.recorded_at`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T016 [S2-F15:T016] [WBS 2.06][TECHNICAL] Add only approved append-only finance_tariff persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/005-finance-tariff.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/TariffEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/TariffSchemaIT.java`.
  - **Depends on**: T015; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_tariff.id`, `data-model.md` -> `finance_tariff.utility`, `data-model.md` -> `finance_tariff.assignment_scope`, `data-model.md` -> `finance_tariff.unit_price`, `data-model.md` -> `finance_tariff.effective_month`, `data-model.md` -> `finance_tariff.actor`, `data-model.md` -> `finance_tariff.recorded_at`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 additional owned schema**: `data-model.md` -> `finance_tariff_revision.id`; `data-model.md` -> `finance_tariff_revision.tariff_id`; `data-model.md` -> `finance_tariff_revision.revision`; `data-model.md` -> `finance_tariff_revision.action`; `data-model.md` -> `finance_tariff_revision.unit_price`; `data-model.md` -> `finance_tariff_revision.effective_month`; `data-model.md` -> `finance_tariff_revision.source_correction_id`; `data-model.md` -> `finance_tariff_revision.reason`; `data-model.md` -> `finance_tariff_revision.recorded_at`; `data-model.md` -> `finance_tariff_revision.actor_id`. Add tables/history in the already-owned finance XML or `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml` for T008; one change per changeset. Extend the preceding RED schema test before GREEN, asserting actual bounds/keys/history; no external module/source-lock edits.

  - **P06 constraint completion**: `data-model.md` -> `finance_tariff.current_revision`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T017 [S2-F15:T017] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_month_result before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/MonthResultSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T016; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_month_result constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_month_result.id`, `data-model.md` -> `finance_month_result.student_account_id`, `data-model.md` -> `finance_month_result.billing_month`, `data-model.md` -> `finance_month_result.revision`, `data-model.md` -> `finance_month_result.result_history`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T018 [S2-F15:T018] [WBS 2.06][TECHNICAL] Add only approved append-only finance_month_result persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/006-finance-month-result.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/MonthResultEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/MonthResultSchemaIT.java`.
  - **Depends on**: T017; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_month_result.id`, `data-model.md` -> `finance_month_result.student_account_id`, `data-model.md` -> `finance_month_result.billing_month`, `data-model.md` -> `finance_month_result.revision`, `data-model.md` -> `finance_month_result.result_history`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 additional owned schema**: `data-model.md` -> `finance_month_result_revision.id`; `data-model.md` -> `finance_month_result_revision.result_id`; `data-model.md` -> `finance_month_result_revision.revision`; `data-model.md` -> `finance_month_result_revision.state`; `data-model.md` -> `finance_month_result_revision.basis_json`; `data-model.md` -> `finance_month_result_revision.source_coverage_json`; `data-model.md` -> `finance_month_result_revision.source_correction_id`; `data-model.md` -> `finance_month_result_revision.recorded_at`; `data-model.md` -> `finance_month_result_revision.actor_id`. Add tables/history in the already-owned finance XML or `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml` for T008; one change per changeset. Extend the preceding RED schema test before GREEN, asserting actual bounds/keys/history; no external module/source-lock edits.

  - **P06 constraint completion**: `data-model.md` -> `finance_month_result.state`, `data-model.md` -> `finance_month_result.current_revision_id`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T019 [S2-F15:T019] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_invoice before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/InvoiceSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T018; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_invoice constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_invoice.id`, `data-model.md` -> `finance_invoice.month_result_id`, `data-model.md` -> `finance_invoice.reference`, `data-model.md` -> `finance_invoice.issued_at`, `data-model.md` -> `finance_invoice.due_date`, `data-model.md` -> `finance_invoice.original_total`, `data-model.md` -> `finance_invoice.basis_revision`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T020 [S2-F15:T020] [WBS 2.06][TECHNICAL] Add only approved append-only finance_invoice persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/007-finance-invoice.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/InvoiceEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/InvoiceSchemaIT.java`.
  - **Depends on**: T019; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_invoice.id`, `data-model.md` -> `finance_invoice.month_result_id`, `data-model.md` -> `finance_invoice.reference`, `data-model.md` -> `finance_invoice.issued_at`, `data-model.md` -> `finance_invoice.due_date`, `data-model.md` -> `finance_invoice.original_total`, `data-model.md` -> `finance_invoice.basis_revision`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 constraint completion**: `data-model.md` -> `finance_invoice.issued_ledger_revision`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T021 [S2-F15:T021] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_invoice_line before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/InvoiceLineSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T020; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_invoice_line constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_invoice_line.id`, `data-model.md` -> `finance_invoice_line.invoice_id`, `data-model.md` -> `finance_invoice_line.room_id`, `data-model.md` -> `finance_invoice_line.room_type_id`, `data-model.md` -> `finance_invoice_line.service_month`, `data-model.md` -> `finance_invoice_line.assignment_revision`, `data-model.md` -> `finance_invoice_line.rent_revision`, `data-model.md` -> `finance_invoice_line.reading_revision`, `data-model.md` -> `finance_invoice_line.tariff_revision`, `data-model.md` -> `finance_invoice_line.nights`, `data-model.md` -> `finance_invoice_line.month_days`, `data-model.md` -> `finance_invoice_line.quantity`, `data-model.md` -> `finance_invoice_line.exact_basis`, `data-model.md` -> `finance_invoice_line.rounded_amount`, `data-model.md` -> `finance_invoice_line.rounding_rule_version`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T022 [S2-F15:T022] [WBS 2.06][TECHNICAL] Add only approved append-only finance_invoice_line persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/008-finance-invoice-line.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/InvoiceLineEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/InvoiceLineSchemaIT.java`.
  - **Depends on**: T021; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_invoice_line.id`, `data-model.md` -> `finance_invoice_line.invoice_id`, `data-model.md` -> `finance_invoice_line.room_id`, `data-model.md` -> `finance_invoice_line.room_type_id`, `data-model.md` -> `finance_invoice_line.service_month`, `data-model.md` -> `finance_invoice_line.assignment_revision`, `data-model.md` -> `finance_invoice_line.rent_revision`, `data-model.md` -> `finance_invoice_line.reading_revision`, `data-model.md` -> `finance_invoice_line.tariff_revision`, `data-model.md` -> `finance_invoice_line.nights`, `data-model.md` -> `finance_invoice_line.month_days`, `data-model.md` -> `finance_invoice_line.quantity`, `data-model.md` -> `finance_invoice_line.exact_basis`, `data-model.md` -> `finance_invoice_line.rounded_amount`, `data-model.md` -> `finance_invoice_line.rounding_rule_version`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 constraint completion**: `data-model.md` -> `finance_invoice_line.kind`, `data-model.md` -> `finance_invoice_line.basis_refs_json`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T023 [S2-F15:T023] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_adjustment before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/AdjustmentSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T022; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_adjustment constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_adjustment.id`, `data-model.md` -> `finance_adjustment.invoice_id`, `data-model.md` -> `finance_adjustment.amount`, `data-model.md` -> `finance_adjustment.reason`, `data-model.md` -> `finance_adjustment.actor`, `data-model.md` -> `finance_adjustment.posted_at`, `data-model.md` -> `finance_adjustment.service_period`, `data-model.md` -> `finance_adjustment.source_correction_identity`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T024 [S2-F15:T024] [WBS 2.06][TECHNICAL] Add only approved append-only finance_adjustment persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/009-finance-adjustment.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/AdjustmentEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/AdjustmentSchemaIT.java`.
  - **Depends on**: T023; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_adjustment.id`, `data-model.md` -> `finance_adjustment.invoice_id`, `data-model.md` -> `finance_adjustment.amount`, `data-model.md` -> `finance_adjustment.reason`, `data-model.md` -> `finance_adjustment.actor`, `data-model.md` -> `finance_adjustment.posted_at`, `data-model.md` -> `finance_adjustment.service_period`, `data-model.md` -> `finance_adjustment.source_correction_identity`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 correction cardinality assertion**: one source reading correction affecting three student invoices creates three linked deltas, each unique by (invoice_id,source_correction_identity); retry adds none. Global uniqueness of correction ID on adjustment is forbidden. Preceding T023 RED covers this before T024 GREEN.

  - **P06 constraint completion**: `data-model.md` -> `finance_adjustment.ledger_revision`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

- [ ] T025 [S2-F15:T025] [WBS 2.06][TECHNICAL] Write PostgreSQL schema/upgrade assertions for candidate finance_outcome before its changesets.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/OutcomeSchemaIT.java`.
  - **Depends on**: T002, T003, T004, T005, T024; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Exercise accepted finance_outcome constraints against real PostgreSQL, including invalid insert and a schema-only prefix upgrade on a real PostgreSQL connection. Use the test-only FinanceSchemaFixtureSupport protocol below; no full Spring/JPA boot or production-master GREEN is claimed here. Resolve: `data-model.md` -> `finance_outcome.event_id`, `data-model.md` -> `finance_outcome.source_id`, `data-model.md` -> `finance_outcome.source_revision`, `data-model.md` -> `finance_outcome.owner`, `data-model.md` -> `finance_outcome.recipient`, `data-model.md` -> `finance_outcome.type`, `data-model.md` -> `finance_outcome.posted_at`. Never guess pending constraints.
  - **Evidence**: Red behavioral/schema report distinguishing missing constraint from broken infrastructure; no H2, no fabricated production backfill.

- [ ] T026 [S2-F15:T026] [WBS 2.06][TECHNICAL] Add only approved append-only finance_outcome persistence and changesets after its failing schema test.

  - **Owner/files**: `backend/src/main/resources/db/changelog/finance/010-finance-outcome.xml`; `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/entity/OutcomeEntity.java`; `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/OutcomeSchemaIT.java`.
  - **Depends on**: T025; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Implement only reviewed fields/invariants: `data-model.md` -> `finance_outcome.event_id`, `data-model.md` -> `finance_outcome.source_id`, `data-model.md` -> `finance_outcome.source_revision`, `data-model.md` -> `finance_outcome.owner`, `data-model.md` -> `finance_outcome.recipient`, `data-model.md` -> `finance_outcome.type`, `data-model.md` -> `finance_outcome.posted_at`. Separate table/index/FK/check into individual changesets within the new file; keep old assignment/audit/Room schema and identity intact. Source: data-model.md candidate relation row and migration sequence.
  - **Evidence**: G6 approval plus passing exact schema-only prefix methods/JUnit XML (production-master boot/upgrade waits for T027), new immutable changeset IDs and valid Hibernate mappings. F16 receipt/effect tables are dependencies, not created here.

  - **P06 additional owned schema**: `data-model.md` -> `finance_ledger_event.id`; `data-model.md` -> `finance_ledger_event.invoice_id`; `data-model.md` -> `finance_ledger_event.kind`; `data-model.md` -> `finance_ledger_event.signed_amount`; `data-model.md` -> `finance_ledger_event.posted_at`; `data-model.md` -> `finance_ledger_event.ledger_revision`; `data-model.md` -> `finance_ledger_event.event_ordinal`; `data-model.md` -> `finance_ledger_event.source_id`; `data-model.md` -> `finance_ledger_event.actor_id`; `data-model.md` -> `finance_financial_reference.id`; `data-model.md` -> `finance_financial_reference.as_of`; `data-model.md` -> `finance_financial_reference.ledger_revision`; `data-model.md` -> `finance_financial_reference.authorized_context_hash`; `data-model.md` -> `finance_financial_reference.created_at`; `data-model.md` -> `finance_financial_reference.retained_by_source`. Add tables/history in the already-owned finance XML or `backend/src/main/resources/db/changelog/finance/000-finance-write-support.xml` for T008; one change per changeset. Extend the preceding RED schema test before GREEN, asserting actual bounds/keys/history; no external module/source-lock edits.

  - **P06 constraint completion**: `data-model.md` -> `finance_outcome.audience`, `data-model.md` -> `finance_outcome.ledger_revision`, `data-model.md` -> `finance_outcome.position`. Extend preceding RED schema test and owned changesets; no source/global approval inferred.

  - **P07 feed/reference assertions**: `data-model.md` -> `finance_outcome.stream`, `data-model.md` -> `finance_outcome.position`, `data-model.md` -> `finance_outcome.corrects_event_id`, `data-model.md` -> `finance_outcome.record_type`, `data-model.md` -> `finance_outcome.record_ref`. T025 RED proves independent gapless NOTICE/READINESS positions under rollback and out-of-order commits; limited page highestPosition=last returned, no consumer C ack/write. Internal read-reference capture is lock-free; C interactive reference command stays outside notification transactions.

- [ ] T027 [S2-F15:T027] [WBS 2.06][TECHNICAL] Coordinate finance master include order and run fresh/upgrade atomicity tests.

  - **Owner/files**: `backend/src/main/resources/db/changelog/db.changelog-master.xml` (lead-coordinated); `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/FinanceMigrationIT.java`.
  - **Depends on**: T008, T010, T012, T014, T016, T018, T020, T022, T024, T026; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Coordinate actual adopted base: platform→identity→student→housing→application→accommodation→finance→notification (notification last); PR61/60 are not silently present. Include finance after referenced identity/student/housing/accommodation and BEFORE notification; only after schema-only prefix tests: this is the first full production-master/Hibernate boot proof, not a prerequisite hidden inside T008–T026. Files meter -> assignment -> import -> reading -> tariff -> month result/history -> invoice -> lines -> adjustment -> outcome; failed changeset rolls back itself and startup never double-applies.
  - **Evidence**: Real PostgreSQL empty+populated-upgrade+failed-change+schema-validation XML, old row/history comparison, reviewed include diff. No applied changeset edits.

## Phase 3: US-S2-F15-001 - Foundational authorization subset; full workflows finish at T139 (P1)

**Goal / independent criterion**: prove the foundational authorization subset of the five cases below, then carry explicit full-route/workflow evidence to T139. T038 may admit subsequent resource work only after actual prerequisites, not declare US001 complete. Absent actual D/housing/F16 producer keeps dependent integration BLOCKED; no fake routes or producer success.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version.

### Behavioral tests FIRST

- [ ] T028 [S2-F15:T028] [US1] [US-S2-F15-001][AC-S2-F15-001-01][BR-AUTH-03][BR-AUTH-49] Write failing TC-S2-F15-001-01 behavioral method `FinanceF1500101IT#provesAc00101` for Finance-wide operations.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500101IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an Active Finance Staff account and valid data in another building, When it captures/accepts readings, maintains utility tariffs, previews, issues or adjusts charges, Then authorize that finance operation across buildings without requiring an Accommodation building assignment. P05 phase boundary: this task authors foundational authorization/session/CSRF subset evidence against existing identity contracts and the selected Finance operation policy, without assuming financial workflows already work. The complete GWT above is the eventual AC target; its real-route/workflow proof is deferred explicitly to T139 after US002/006/007/009/010. No 404-from-unimplemented-route is meaningful RED; no fake FinanceAccess endpoint or production fake producer is allowed. Required method tags: @Tag("AC-S2-F15-001-01"), @Tag("BR-AUTH-03"), @Tag("BR-AUTH-49").
  - **Evidence**: Meaningful RED for the stated foundational subset, not full AC completion; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T029 [S2-F15:T029] [US1] [US-S2-F15-001][AC-S2-F15-001-02] Write failing TC-S2-F15-001-02 behavioral method `FinanceF1500102IT#provesAc00102` for One actor and optional review.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500102IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005; **status**: BLOCKED; **blockers**: F15-P00-09; AC draft; accepted contract missing.
  - **Assertion**: Given one authorized Finance member, When that member prepares, reviews and issues a ready batch or accepts a valid import, Then no mandatory second approver is required; optional review never replaces validity checks. P05 phase boundary: this task authors foundational authorization/session/CSRF subset evidence against existing identity contracts and the selected Finance operation policy, without assuming financial workflows already work. The complete GWT above is the eventual AC target; its real-route/workflow proof is deferred explicitly to T139 after US002/006/007/009/010. No 404-from-unimplemented-route is meaningful RED; no fake FinanceAccess endpoint or production fake producer is allowed. Required method tags: @Tag("AC-S2-F15-001-02").
  - **Evidence**: Meaningful RED for the stated foundational subset, not full AC completion; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T030 [S2-F15:T030] [US1] [US-S2-F15-001][AC-S2-F15-001-03][BR-AUTH-04][BR-AUTH-49] Write failing TC-S2-F15-001-03 behavioral method `FinanceF1500103IT#provesAc00103` for Deny unrelated roles.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500103IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an account holding only Student, Housing Manager, Accommodation Staff, Maintenance Staff or System Administrator, When it requests a Finance mutation without a Finance grant, Then deny it without financial effect; explicit multiple roles grant only their actual permission union. P05 phase boundary: this task authors foundational authorization/session/CSRF subset evidence against existing identity contracts and the selected Finance operation policy, without assuming financial workflows already work. The complete GWT above is the eventual AC target; its real-route/workflow proof is deferred explicitly to T139 after US002/006/007/009/010. No 404-from-unimplemented-route is meaningful RED; no fake FinanceAccess endpoint or production fake producer is allowed. Required method tags: @Tag("AC-S2-F15-001-03"), @Tag("BR-AUTH-04"), @Tag("BR-AUTH-49").
  - **Evidence**: Meaningful RED for the stated foundational subset, not full AC completion; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T031 [S2-F15:T031] [US1] [US-S2-F15-001][AC-S2-F15-001-04] Write failing TC-S2-F15-001-04 behavioral method `FinanceF1500104IT#provesAc00104` for Purpose-limited disclosure.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500104IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-07, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given Finance needs billing facts or Accommodation Staff needs clearance, When information is requested, Then provide only authorized information for that purpose; Finance receives no unrestricted profile/evidence access, and the D clearance projection exposes only state/blocking categories/reference time to staff, with no amounts, invoice identifiers or raw receipt evidence. P05 phase boundary: this task authors foundational authorization/session/CSRF subset evidence against existing identity contracts and the selected Finance operation policy, without assuming financial workflows already work. The complete GWT above is the eventual AC target; its real-route/workflow proof is deferred explicitly to T139 after US002/006/007/009/010. No 404-from-unimplemented-route is meaningful RED; no fake FinanceAccess endpoint or production fake producer is allowed. Required method tags: @Tag("AC-S2-F15-001-04").
  - **Evidence**: Meaningful RED for the stated foundational subset, not full AC completion; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T032 [S2-F15:T032] [US1] [US-S2-F15-001][AC-S2-F15-001-05] Write failing TC-S2-F15-001-05 behavioral method `FinanceF1500105IT#provesAc00105` for Existing authentication and CSRF boundary.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500105IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given no valid active DMS session, or an unsafe request missing a valid CSRF token, When a protected F15 operation is requested, Then existing authentication/CSRF denials apply and no mutation occurs; billing introduces no alternative credential transport or bypass of existing account gates. P05 phase boundary: this task authors foundational authorization/session/CSRF subset evidence against existing identity contracts and the selected Finance operation policy, without assuming financial workflows already work. The complete GWT above is the eventual AC target; its real-route/workflow proof is deferred explicitly to T139 after US002/006/007/009/010. No 404-from-unimplemented-route is meaningful RED; no fake FinanceAccess endpoint or production fake producer is allowed. Required method tags: @Tag("AC-S2-F15-001-05").
  - **Evidence**: Meaningful RED for the stated foundational subset, not full AC completion; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T033 [S2-F15:T033] [US1] [US-S2-F15-001][AC-S2-F15-001-01][BR-AUTH-03][BR-AUTH-49] Implement foundational permission policy for AC-S2-F15-001-01; do not expand scope to another owner.

  - **Owner/files**: C-owned `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/authorization/FinanceAuthorizationPolicy.java` consuming existing `identity.contract` only; the exact policy name is a refinement candidate. A owns coordinated Operation/permission-map changes under T005. Real controllers/handlers belong to their resource tasks later; no FinanceAccess controller, table, read/write repositories or adapters.
  - **Depends on**: T028; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy only the foundational authorization subset identified in T028 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. No standalone FinanceAccess resource/storage is introduced; later resource commands use TransactionTemplate and focused ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Partial foundational TC-S2-F15-001-01 method XML after real RED; full AC remains incomplete until T139 actual-route coverage; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T034 [S2-F15:T034] [US1] [US-S2-F15-001][AC-S2-F15-001-02] Implement foundational permission policy for AC-S2-F15-001-02; do not expand scope to another owner.

  - **Owner/files**: C-owned `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/authorization/FinanceAuthorizationPolicy.java` consuming existing `identity.contract` only; the exact policy name is a refinement candidate. A owns coordinated Operation/permission-map changes under T005. Real controllers/handlers belong to their resource tasks later; no FinanceAccess controller, table, read/write repositories or adapters.
  - **Depends on**: T029, T033; **status**: BLOCKED; **blockers**: F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy only the foundational authorization subset identified in T029 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. No standalone FinanceAccess resource/storage is introduced; later resource commands use TransactionTemplate and focused ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Partial foundational TC-S2-F15-001-02 method XML after real RED; full AC remains incomplete until T139 actual-route coverage; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T035 [S2-F15:T035] [US1] [US-S2-F15-001][AC-S2-F15-001-03][BR-AUTH-04][BR-AUTH-49] Implement foundational permission policy for AC-S2-F15-001-03; do not expand scope to another owner.

  - **Owner/files**: C-owned `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/authorization/FinanceAuthorizationPolicy.java` consuming existing `identity.contract` only; the exact policy name is a refinement candidate. A owns coordinated Operation/permission-map changes under T005. Real controllers/handlers belong to their resource tasks later; no FinanceAccess controller, table, read/write repositories or adapters.
  - **Depends on**: T030, T034; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy only the foundational authorization subset identified in T030 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. No standalone FinanceAccess resource/storage is introduced; later resource commands use TransactionTemplate and focused ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Partial foundational TC-S2-F15-001-03 method XML after real RED; full AC remains incomplete until T139 actual-route coverage; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T036 [S2-F15:T036] [US1] [US-S2-F15-001][AC-S2-F15-001-04] Implement foundational permission policy for AC-S2-F15-001-04; do not expand scope to another owner.

  - **Owner/files**: C-owned `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/authorization/FinanceAuthorizationPolicy.java` consuming existing `identity.contract` only; the exact policy name is a refinement candidate. A owns coordinated Operation/permission-map changes under T005. Real controllers/handlers belong to their resource tasks later; no FinanceAccess controller, table, read/write repositories or adapters.
  - **Depends on**: T031, T035; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-07, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy only the foundational authorization subset identified in T031 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. No standalone FinanceAccess resource/storage is introduced; later resource commands use TransactionTemplate and focused ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Partial foundational TC-S2-F15-001-04 method XML after real RED; full AC remains incomplete until T139 actual-route coverage; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T037 [S2-F15:T037] [US1] [US-S2-F15-001][AC-S2-F15-001-05] Implement foundational permission policy for AC-S2-F15-001-05; do not expand scope to another owner.

  - **Owner/files**: C-owned `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/authorization/FinanceAuthorizationPolicy.java` consuming existing `identity.contract` only; the exact policy name is a refinement candidate. A owns coordinated Operation/permission-map changes under T005. Real controllers/handlers belong to their resource tasks later; no FinanceAccess controller, table, read/write repositories or adapters.
  - **Depends on**: T032, T036; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy only the foundational authorization subset identified in T032 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. No standalone FinanceAccess resource/storage is introduced; later resource commands use TransactionTemplate and focused ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Partial foundational TC-S2-F15-001-05 method XML after real RED; full AC remains incomplete until T139 actual-route coverage; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T038 [S2-F15:T038] [US1] [US-S2-F15-001][AC-S2-F15-001-01][AC-S2-F15-001-02][AC-S2-F15-001-03][AC-S2-F15-001-04][AC-S2-F15-001-05] Record foundational Finance authorization checkpoint and deferred full-route evidence (not full US001 completion).

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T033, T034, T035, T036, T037; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: The foundational authorization subset passes; full source-linked GWT/workflow evidence is explicitly reserved for T139. Do not mark US001/its ACs implemented at this checkpoint; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual subset method XML, explicit missing real-route coverage, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 4: US-S2-F15-002 - Accept trustworthy room utility readings (P1)

**Goal / independent criterion**: satisfy all 8 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version.

### Behavioral tests FIRST

- [ ] T039 [S2-F15:T039] [US2] [US-S2-F15-002][AC-S2-F15-002-01] Write failing TC-S2-F15-002-01 behavioral method `FinanceF1500201IT#provesAc00201` for Effective meter assignment and history.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500201IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given room-level electricity in kWh or water in cubic metres, When a reading is accepted, Then establish room, meter identity, utility, unit, observed instant, cumulative value and effective assignment; each billed meter serves one room at that time and assignment/replacement history remains available. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T040 [S2-F15:T040] [US2] [US-S2-F15-002][AC-S2-F15-002-02] Write failing TC-S2-F15-002-02 behavioral method `FinanceF1500202IT#provesAc00202` for Whole-file validation and acceptance.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500202IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-09; AC draft; accepted contract missing.
  - **Assertion**: Given valid rows and one invalid/unresolved row, including the final row, When Finance attempts acceptance, Then accept no new row from that file; identify valid, duplicate and exception rows and permit corrected resubmission. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T041 [S2-F15:T041] [US2] [US-S2-F15-002][AC-S2-F15-002-03] Write failing TC-S2-F15-002-03 behavioral method `FinanceF1500203IT#provesAc00203` for Identical duplicate has one effect.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500203IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-09; AC draft; accepted contract missing.
  - **Assertion**: Given identical values for the same meter and observed instant within a file or against accepted data, When validation and acceptance repeat, Then identify the duplicate, count it once and add no duplicate consumption. Real PostgreSQL with independent transactions/latches for concurrent attempts, injected mid-command failure and post-rollback query assertions; no sleeps as race proof. Required method tags: @Tag("AC-S2-F15-002-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T042 [S2-F15:T042] [US2] [US-S2-F15-002][AC-S2-F15-002-04] Write failing TC-S2-F15-002-04 behavioral method `FinanceF1500204IT#provesAc00204` for Conflicting duplicate preserves accepted value.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500204IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-09; AC draft; accepted contract missing.
  - **Assertion**: Given different values for the same meter and observed instant, When acceptance is requested, Then preserve the accepted value and hold the entire file until the conflict is resolved. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-04").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T043 [S2-F15:T043] [US2] [US-S2-F15-002][AC-S2-F15-002-05] Write failing TC-S2-F15-002-05 behavioral method `FinanceF1500205IT#provesAc00205` for Baseline and supported chronological coverage.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500205IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a first usable reading or reversed/out-of-sequence values, a missing cutoff or gap, When consumption is prepared, Then the first reading establishes only a baseline; use the preceding accepted closing as the next opening, retain actual observation times and hold unsupported input instead of inventing zero consumption. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-05").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T044 [S2-F15:T044] [US2] [US-S2-F15-002][AC-S2-F15-002-06] Write failing TC-S2-F15-002-06 behavioral method `FinanceF1500206IT#provesAc00206` for Replacement and rollover evidence.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500206IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given replacement old-final/new-opening readings or a rollover with documented register limit and observations, When consumption is prepared, Then sum supported continuous segments; missing evidence remains an exception blocking affected issuance. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-06").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T045 [S2-F15:T045] [US2] [US-S2-F15-002][AC-S2-F15-002-07] Write failing TC-S2-F15-002-07 behavioral method `FinanceF1500207IT#provesAc00207` for Review anomalies and preserve acceptance trail.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500207IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given unusual consumption or another exception, When Finance resolves it and accepts a fully valid import, Then preserve inputs, resulting consumption, actor, source, observed/accepted times and exception resolution; unverified input cannot make an affected charge ready. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-07").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T046 [S2-F15:T046] [US2] [US-S2-F15-002][AC-S2-F15-002-08] Write failing TC-S2-F15-002-08 behavioral method `FinanceF1500208IT#provesAc00208` for Correction before and after issuance.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500208IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an accepted reading is corrected, When its charge is unissued, Then require a new preview; Given its charge has issued, When correction proceeds, Then preserve original billing inputs and use the linked adjustment process. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-002-08").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T047 [S2-F15:T047] [US2] [US-S2-F15-002][AC-S2-F15-002-01] Implement the accepted vertical slice for AC-S2-F15-002-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T039, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T039 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T048 [S2-F15:T048] [US2] [US-S2-F15-002][AC-S2-F15-002-02] Implement the accepted vertical slice for AC-S2-F15-002-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T040, T047, T038; **status**: BLOCKED; **blockers**: F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T040 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T049 [S2-F15:T049] [US2] [US-S2-F15-002][AC-S2-F15-002-03] Implement the accepted vertical slice for AC-S2-F15-002-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T041, T048, T038; **status**: BLOCKED; **blockers**: F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T041 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T050 [S2-F15:T050] [US2] [US-S2-F15-002][AC-S2-F15-002-04] Implement the accepted vertical slice for AC-S2-F15-002-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T042, T049, T038; **status**: BLOCKED; **blockers**: F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T042 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T051 [S2-F15:T051] [US2] [US-S2-F15-002][AC-S2-F15-002-05] Implement the accepted vertical slice for AC-S2-F15-002-05; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T043, T050, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T043 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-05 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T052 [S2-F15:T052] [US2] [US-S2-F15-002][AC-S2-F15-002-06] Implement the accepted vertical slice for AC-S2-F15-002-06; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T044, T051, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T044 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-06 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T053 [S2-F15:T053] [US2] [US-S2-F15-002][AC-S2-F15-002-07] Implement the accepted vertical slice for AC-S2-F15-002-07; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T045, T052, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T045 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-07 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T054 [S2-F15:T054] [US2] [US-S2-F15-002][AC-S2-F15-002-08] Implement the accepted vertical slice for AC-S2-F15-002-08; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ManageMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meterimport/ReadMeterImportHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/MeterImportReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/MeterImportWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/MeterImportWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterImportController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding); meter identity/assignment additionally `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/meter/ManageMeterHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/MeterController.java`
  - **Depends on**: T046, T053, T038; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T046 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-002-08 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T055 [S2-F15:T055] [US2] [US-S2-F15-002][AC-S2-F15-002-01][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-04][AC-S2-F15-002-05][AC-S2-F15-002-06][AC-S2-F15-002-07][AC-S2-F15-002-08] Reconcile US-S2-F15-002 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T047, T048, T049, T050, T051, T052, T053, T054; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 5: US-S2-F15-003 - Maintain effective utility tariffs separately from rent (P1)

**Goal / independent criterion**: satisfy all 3 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version.

### Behavioral tests FIRST

- [ ] T056 [S2-F15:T056] [US3] [US-S2-F15-003][AC-S2-F15-003-01] Write failing TC-S2-F15-003-01 behavioral method `FinanceF1500301IT#provesAc00301` for Future-month tariff changes.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500301IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an ordinary tariff change requested during a month, When its effective period is scheduled, Then it starts on the first day of a future month; an ordinary mid-month or retrospective effective date is rejected. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-003-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T057 [S2-F15:T057] [US3] [US-S2-F15-003][AC-S2-F15-003-02] Write failing TC-S2-F15-003-02 behavioral method `FinanceF1500302IT#provesAc00302` for Unique applicable monthly tariff.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500302IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-03, F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given accepted consumption and tariff history, When preparing a room utility charge, Then use one effective tariff per utility/meter assignment for the billing month, retain the historical rate and hold missing/inconsistent tariffs before issuance. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-003-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T058 [S2-F15:T058] [US3] [US-S2-F15-003][AC-S2-F15-003-03][BR-RM-39][BR-RT-01][BR-RT-09] Write failing TC-S2-F15-003-03 behavioral method `FinanceF1500303IT#provesAc00303` for No room rent or capacity override.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500303IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038; **status**: BLOCKED; **blockers**: F15-P00-09; AC draft; accepted contract missing.
  - **Assertion**: Given a tariff operation or billing input, When a room-level rent/capacity override is offered, Then reject the override; rent and capacity remain derived from the effective type, and Housing Manager retains rent-schedule authority. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-003-03"), @Tag("BR-RM-39"), @Tag("BR-RT-01"), @Tag("BR-RT-09").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T059 [S2-F15:T059] [US3] [US-S2-F15-003][AC-S2-F15-003-01] Implement the accepted vertical slice for AC-S2-F15-003-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/utilitytariff/ManageUtilityTariffHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/utilitytariff/ReadUtilityTariffHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilityTariffPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/UtilityTariffReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/UtilityTariffWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/UtilityTariffReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/UtilityTariffWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/UtilityTariffController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T056, T038; **status**: BLOCKED; **blockers**: F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T056 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-003-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T060 [S2-F15:T060] [US3] [US-S2-F15-003][AC-S2-F15-003-02] Implement the accepted vertical slice for AC-S2-F15-003-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/utilitytariff/ManageUtilityTariffHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/utilitytariff/ReadUtilityTariffHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilityTariffPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/UtilityTariffReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/UtilityTariffWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/UtilityTariffReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/UtilityTariffWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/UtilityTariffController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T057, T059, T038; **status**: BLOCKED; **blockers**: F15-P00-03, F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T057 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-003-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T061 [S2-F15:T061] [US3] [US-S2-F15-003][AC-S2-F15-003-03][BR-RM-39][BR-RT-01][BR-RT-09] Implement the accepted vertical slice for AC-S2-F15-003-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/utilitytariff/ManageUtilityTariffHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/utilitytariff/ReadUtilityTariffHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilityTariffPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/UtilityTariffReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/UtilityTariffWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/UtilityTariffReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/UtilityTariffWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/UtilityTariffController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T058, T060, T038; **status**: BLOCKED; **blockers**: F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T058 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-003-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T062 [S2-F15:T062] [US3] [US-S2-F15-003][AC-S2-F15-003-01][AC-S2-F15-003-02][AC-S2-F15-003-03] Reconcile US-S2-F15-003 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T059, T060, T061; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 6: US-S2-F15-004 - Calculate rent from effective billable nights (P1)

**Goal / independent criterion**: satisfy all 6 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. D/housing facts, locks and revision required.

### Behavioral tests FIRST

- [ ] T063 [S2-F15:T063] [P] [US4] [US-S2-F15-004][AC-S2-F15-004-01] Write failing TC-S2-F15-004-01 behavioral method `FinanceF1500401Test#provesAc00401` for Day-ending midnight reference.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500401Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an effective CheckedIn stay, When each day is billed in Vietnam time, Then count one night only if CheckedIn immediately before the midnight ending that day; check-in exactly at that midnight adds no preceding night. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-004-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T064 [S2-F15:T064] [P] [US4] [US-S2-F15-004][AC-S2-F15-004-02] Write failing TC-S2-F15-004-02 behavioral method `FinanceF1500402Test#provesAc00402` for Transfer exactly at midnight.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500402Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a linked transfer A to B at local midnight, When billing the night ending at that instant, Then attribute it once to A, occupied immediately before midnight; subsequent nights use effective destination facts. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-004-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T065 [S2-F15:T065] [P] [US4] [US-S2-F15-004][AC-S2-F15-004-03] Write failing TC-S2-F15-004-03 behavioral method `FinanceF1500403Test#provesAc00403` for Same-day, allocation and temporary absence.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500403Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given arrival/departure before the same day-ending midnight, an Allocated/no-show stay, or a temporarily absent CheckedIn student retaining the place, When nights are counted, Then the first two contribute zero nights with no separate no-show fee, while the retained CheckedIn place remains billable until actual effective checkout/transfer. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-004-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T066 [S2-F15:T066] [P] [US4] [US-S2-F15-004][AC-S2-F15-004-04][BR-RT-04][BR-RT-09][BR-RT-14] Write failing TC-S2-F15-004-04 behavioral method `FinanceF1500404Test#provesAc00404` for Actual month length and rent segment.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500404Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-02, F15-P00-03, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given known nights and effective room/type monthly rents, When rent is prepared, Then exact segment rent is monthly rent multiplied by segment nights divided by actual days in the billed month, including leap/non-leap February and 30/31-day months. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-004-04"), @Tag("BR-RT-04"), @Tag("BR-RT-09"), @Tag("BR-RT-14").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T067 [S2-F15:T067] [US4] [US-S2-F15-004][AC-S2-F15-004-05][BR-RM-39][BR-RT-03][BR-RT-04][BR-RT-05][BR-RT-07][BR-RT-09][BR-RT-14][BR-RT-15][BR-RT-16][BR-RT-17][BR-RT-32][BR-RM-54][BR-RM-55] Write failing TC-S2-F15-004-05 behavioral method `FinanceF1500405IT#provesAc00405` for Historical prices and generated-obligation protection.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500405IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-02, F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a later price/type change and previously generated paid/unpaid obligations including later months beyond a gap, When billing selects source facts or supplies scheduling attribution, Then use billed-period type/rent history, preserve existing obligations and retain room/type/month attribution protecting the latest affected billed month. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-004-05"), @Tag("BR-RM-39"), @Tag("BR-RT-03"), @Tag("BR-RT-04"), @Tag("BR-RT-05"), @Tag("BR-RT-07"), @Tag("BR-RT-09"), @Tag("BR-RT-14"), @Tag("BR-RT-15"), @Tag("BR-RT-16"), @Tag("BR-RT-17"), @Tag("BR-RT-32"), @Tag("BR-RM-54"), @Tag("BR-RM-55").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 source/guard assertion**: D stable residency_stay UUID spans transfers; D writes take C BillingGuard after their own rows, C reads D facts without D row locks under that guard. Use real producer race; do not call locked housing/D queries after finance tiers.

- [ ] T068 [S2-F15:T068] [US4] [US-S2-F15-004][AC-S2-F15-004-06] Write failing TC-S2-F15-004-06 behavioral method `FinanceF1500406IT#provesAc00406` for Late residency correction and continuing overstay.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500406IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given late-recorded residency or a correction, When charges are prepared/revisited, Then use D-owned effective facts and retain recorded-time/source basis; expected end alone does not end CheckedIn residence, and issued differences use adjustments rather than overwritten originals. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-004-06").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T069 [S2-F15:T069] [US4] [US-S2-F15-004][AC-S2-F15-004-01] Implement the accepted vertical slice for AC-S2-F15-004-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/BillableNightPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T063, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T063 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-004-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T070 [S2-F15:T070] [US4] [US-S2-F15-004][AC-S2-F15-004-02] Implement the accepted vertical slice for AC-S2-F15-004-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/BillableNightPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T064, T069, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T064 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-004-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T071 [S2-F15:T071] [US4] [US-S2-F15-004][AC-S2-F15-004-03] Implement the accepted vertical slice for AC-S2-F15-004-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/BillableNightPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T065, T070, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T065 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-004-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T072 [S2-F15:T072] [US4] [US-S2-F15-004][AC-S2-F15-004-04][BR-RT-04][BR-RT-09][BR-RT-14] Implement the accepted vertical slice for AC-S2-F15-004-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/BillableNightPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T066, T071, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-02, F15-P00-03, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T066 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-004-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T073 [S2-F15:T073] [US4] [US-S2-F15-004][AC-S2-F15-004-05][BR-RM-39][BR-RT-03][BR-RT-04][BR-RT-05][BR-RT-07][BR-RT-09][BR-RT-14][BR-RT-15][BR-RT-16][BR-RT-17][BR-RT-32][BR-RM-54][BR-RM-55] Implement the accepted vertical slice for AC-S2-F15-004-05; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/BillableNightPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T067, T072, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-02, F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T067 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-004-05 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 source/guard assertion**: D stable residency_stay UUID spans transfers; D writes take C BillingGuard after their own rows, C reads D facts without D row locks under that guard. Use real producer race; do not call locked housing/D queries after finance tiers.

- [ ] T074 [S2-F15:T074] [US4] [US-S2-F15-004][AC-S2-F15-004-06] Implement the accepted vertical slice for AC-S2-F15-004-06; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/BillableNightPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T068, T073, T038, T055, T062; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T068 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-004-06 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T075 [S2-F15:T075] [US4] [US-S2-F15-004][AC-S2-F15-004-01][AC-S2-F15-004-02][AC-S2-F15-004-03][AC-S2-F15-004-04][AC-S2-F15-004-05][AC-S2-F15-004-06] Reconcile US-S2-F15-004 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T069, T070, T071, T072, T073, T074; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: After all listed prerequisites, author the separate pure-domain test files marked [P] concurrently; each has its own immutable facts/Clock. Compile/test execution remains serialized in the shared backend target. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 7: US-S2-F15-005 - Allocate room utilities and reconcile previews (P1)

**Goal / independent criterion**: satisfy all 4 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. D/housing facts, locks and revision required.

### Behavioral tests FIRST

- [ ] T076 [S2-F15:T076] [P] [US5] [US-S2-F15-005][AC-S2-F15-005-01] Write failing TC-S2-F15-005-01 behavioral method `FinanceF1500501Test#provesAc00501` for All-resident proportional denominator.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500501Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-03, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given room utility charges and billable resident nights, When a selected student/batch is calculated, Then share each charge by resident nights divided by all billable resident nights in that room; selection or scope filtering must not shrink that denominator. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-005-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T077 [S2-F15:T077] [P] [US5] [US-S2-F15-005][AC-S2-F15-005-02] Write failing TC-S2-F15-005-02 behavioral method `FinanceF1500502Test#provesAc00502` for Deterministic exact reconciliation.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500502Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075; **status**: BLOCKED; **blockers**: F15-P00-03, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given approved precision and remainder/tie rules with complete inputs, When preparing rent segments and utility shares, Then exact/decimal arithmetic yields shares reconciling to room charges and lines reconciling to invoice totals; repeat calculation and ties produce identical outcomes under the approved rule. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-005-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T078 [S2-F15:T078] [US5] [US-S2-F15-005][AC-S2-F15-005-03] Write failing TC-S2-F15-005-03 behavioral method `FinanceF1500503IT#provesAc00503` for Explain exceptions and hold selected batch.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500503IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-03, F15-P00-08, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given missing/unverified reading, residency or tariff data, unsupported segments or unreconciled shares, When Finance previews selected cases, Then expose authorized source periods, units, rates, nights, rounding and exceptions and hold affected invoices and the entire selected issuance batch. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-005-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T079 [S2-F15:T079] [P] [US5] [US-S2-F15-005][AC-S2-F15-005-04] Write failing TC-S2-F15-005-04 behavioral method `FinanceF1500504Test#provesAc00504` for Zero resident nights.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500504Test.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-03, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a resident has zero billable nights in a room with other billable residents, When utilities are allocated, Then that resident receives zero share there; a whole month with no billable residents is a deferred case, not silently charged as zero. Independent exact expected values and immutable Clock/business-calendar inputs; no mirror-of-implementation assertions. Required method tags: @Tag("AC-S2-F15-005-04").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T080 [S2-F15:T080] [US5] [US-S2-F15-005][AC-S2-F15-005-01] Implement the accepted vertical slice for AC-S2-F15-005-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilitySharePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T076, T075; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-03, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T076 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-005-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T081 [S2-F15:T081] [US5] [US-S2-F15-005][AC-S2-F15-005-02] Implement the accepted vertical slice for AC-S2-F15-005-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilitySharePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T077, T080, T075; **status**: BLOCKED; **blockers**: F15-P00-03, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T077 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-005-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T082 [S2-F15:T082] [US5] [US-S2-F15-005][AC-S2-F15-005-03] Implement the accepted vertical slice for AC-S2-F15-005-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilitySharePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T078, T081, T075; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-03, F15-P00-08, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T078 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-005-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T083 [S2-F15:T083] [US5] [US-S2-F15-005][AC-S2-F15-005-04] Implement the accepted vertical slice for AC-S2-F15-005-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ManageChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/calculation/ReadChargePreviewHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/UtilitySharePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/ChargePreviewReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/ChargePreviewWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/ChargePreviewWriteRepositoryAdapter.java`
  - **Depends on**: T079, T082, T075; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-03, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T079 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-005-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T084 [S2-F15:T084] [US5] [US-S2-F15-005][AC-S2-F15-005-01][AC-S2-F15-005-02][AC-S2-F15-005-03][AC-S2-F15-005-04] Reconcile US-S2-F15-005 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T080, T081, T082, T083; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: After all listed prerequisites, author the separate pure-domain test files marked [P] concurrently; each has its own immutable facts/Clock. Compile/test execution remains serialized in the shared backend target. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 8: US-S2-F15-006 - Issue unique recoverable monthly results (P1)

**Goal / independent criterion**: satisfy all 6 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. D/housing facts, locks and revision required. A event/report/retention consumer acceptance required.

### Behavioral tests FIRST

- [ ] T085 [S2-F15:T085] [US6] [US-S2-F15-006][AC-S2-F15-006-01] Write failing TC-S2-F15-006-01 behavioral method `FinanceF1500601IT#provesAc00601` for Month-end and due-date boundary.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500601IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given selected month and Finance-selected due date, When issuing, Then reject advance issuance and due dates before issuance; after month-end allow a due date on/after issuance, with payment on time through the end of that Vietnam date. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-006-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T086 [S2-F15:T086] [US6] [US-S2-F15-006][AC-S2-F15-006-02] Write failing TC-S2-F15-006-02 behavioral method `FinanceF1500602IT#provesAc00602` for Whole selected batch and stale previews.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500602IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-04, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given one selected case is incomplete or a preview changed due to newer facts, When issuing, Then create no new invoice for that unready selected batch; refresh unissued stale calculations and require every selected case to pass before issue. Real PostgreSQL with independent transactions/latches for concurrent attempts, injected mid-command failure and post-rollback query assertions; no sleeps as race proof. Required method tags: @Tag("AC-S2-F15-006-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T087 [S2-F15:T087] [US6] [US-S2-F15-006][AC-S2-F15-006-03][BR-RT-03][BR-RM-55] Write failing TC-S2-F15-006-03 behavioral method `FinanceF1500603IT#provesAc00603` for One original invoice and preserved basis.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500603IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given ready eligible student-months, When issuing, Then create at most one original invoice per student-month with stable reference, issuance/due dates, original lines and total; retain residency, room/type/rent, reading, tariff and rounding attribution. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-006-03"), @Tag("BR-RT-03"), @Tag("BR-RM-55").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T088 [S2-F15:T088] [US6] [US-S2-F15-006][AC-S2-F15-006-04] Write failing TC-S2-F15-006-04 behavioral method `FinanceF1500604IT#provesAc00604` for Completed no-charge result.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500604IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a fully reconciled zero total, When the case completes, Then retain a completed no-charge student-month result and basis without a collectible invoice; reruns find that completed result. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-006-04").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T089 [S2-F15:T089] [US6] [US-S2-F15-006][AC-S2-F15-006-05] Write failing TC-S2-F15-006-05 behavioral method `FinanceF1500605IT#provesAc00605` for Concurrent rerun and interruption recovery.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500605IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given overlapping concurrent batches, repeated requests or technical interruption, When recovering, Then preserve completed invoices/no-charge results, revalidate pending work and prevent duplicate originals, lost issued outputs and newly issued unready cases; exact atomic/recovery boundaries await design review. Real PostgreSQL with independent transactions/latches for concurrent attempts, injected mid-command failure and post-rollback query assertions; no sleeps as race proof. Required method tags: @Tag("AC-S2-F15-006-05").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T090 [S2-F15:T090] [US6] [US-S2-F15-006][AC-S2-F15-006-06][BR-S2-NOT-01] Write failing TC-S2-F15-006-06 behavioral method `FinanceF1500606IT#provesAc00606` for Publish recorded issuance once.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500606IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given issuance succeeds or rolls back, When outcomes reach the owner and 2.08, Then each issued invoice is published to its owner once, retries create no second logical issuance outcome and rolled-back issuance produces no success outcome. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-006-06"), @Tag("BR-S2-NOT-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T091 [S2-F15:T091] [US6] [US-S2-F15-006][AC-S2-F15-006-01] Implement the accepted vertical slice for AC-S2-F15-006-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ManageBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ReadBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/InvoiceIssuancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BillingBatchReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BillingBatchWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/BillingBatchController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T085, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T085 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-006-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T092 [S2-F15:T092] [US6] [US-S2-F15-006][AC-S2-F15-006-02] Implement the accepted vertical slice for AC-S2-F15-006-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ManageBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ReadBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/InvoiceIssuancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BillingBatchReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BillingBatchWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/BillingBatchController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T086, T091, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-04, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T086 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-006-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T093 [S2-F15:T093] [US6] [US-S2-F15-006][AC-S2-F15-006-03][BR-RT-03][BR-RM-55] Implement the accepted vertical slice for AC-S2-F15-006-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ManageBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ReadBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/InvoiceIssuancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BillingBatchReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BillingBatchWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/BillingBatchController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T087, T092, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T087 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-006-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T094 [S2-F15:T094] [US6] [US-S2-F15-006][AC-S2-F15-006-04] Implement the accepted vertical slice for AC-S2-F15-006-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ManageBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ReadBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/InvoiceIssuancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BillingBatchReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BillingBatchWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/BillingBatchController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T088, T093, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T088 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-006-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T095 [S2-F15:T095] [US6] [US-S2-F15-006][AC-S2-F15-006-05] Implement the accepted vertical slice for AC-S2-F15-006-05; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ManageBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ReadBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/InvoiceIssuancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BillingBatchReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BillingBatchWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/BillingBatchController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T089, T094, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T089 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-006-05 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T096 [S2-F15:T096] [US6] [US-S2-F15-006][AC-S2-F15-006-06][BR-S2-NOT-01] Implement the accepted vertical slice for AC-S2-F15-006-06; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ManageBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/billingbatch/ReadBillingBatchHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/InvoiceIssuancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BillingBatchReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BillingBatchWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BillingBatchWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/BillingBatchController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T090, T095, T055, T062, T075, T084; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T090 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-006-06 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T097 [S2-F15:T097] [US6] [US-S2-F15-006][AC-S2-F15-006-01][AC-S2-F15-006-02][AC-S2-F15-006-03][AC-S2-F15-006-04][AC-S2-F15-006-05][AC-S2-F15-006-06] Reconcile US-S2-F15-006 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T091, T092, T093, T094, T095, T096; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 9: US-S2-F15-007 - Correct charges without rewriting originals (P1)

**Goal / independent criterion**: satisfy all 5 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. F16 verified posting/reversal producer required.

### Behavioral tests FIRST

- [ ] T098 [S2-F15:T098] [US7] [US-S2-F15-007][AC-S2-F15-007-01][BR-RT-03] Write failing TC-S2-F15-007-01 behavioral method `FinanceF1500701IT#provesAc00701` for Reasoned positive and negative adjustments.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500701IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an issued obligation and authorized correction, When Finance posts an adjustment, Then retain amount, nonblank reason, actor, affected period, recorded time and source linkage with original lines and prior adjustments unchanged; missing reason or adjusted charges below zero is rejected without financial effect. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-007-01"), @Tag("BR-RT-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T099 [S2-F15:T099] [US7] [US-S2-F15-007][AC-S2-F15-007-02] Write failing TC-S2-F15-007-02 behavioral method `FinanceF1500702IT#provesAc00702` for Correction delta applied once.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500702IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given corrected residency/reading inputs and existing linked adjustments, When correction repeats or races, Then show and apply only the difference against the already-posted basis once; correction of a prior adjustment remains a linked audited entry. Real PostgreSQL with independent transactions/latches for concurrent attempts, injected mid-command failure and post-rollback query assertions; no sleeps as race proof. Required method tags: @Tag("AC-S2-F15-007-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T100 [S2-F15:T100] [US7] [US-S2-F15-007][AC-S2-F15-007-03] Write failing TC-S2-F15-007-03 behavioral method `FinanceF1500703IT#provesAc00703` for Original due date and immediate overdue debit.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500703IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given the original due date ended in Vietnam time, When a debit adjustment creates positive outstanding, Then retain that due date and show the positive amount overdue immediately; no new payment period is granted. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-007-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T101 [S2-F15:T101] [US7] [US-S2-F15-007][AC-S2-F15-007-04] Write failing TC-S2-F15-007-04 behavioral method `FinanceF1500704IT#provesAc00704` for Credit stays on source invoice.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500704IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given confirmed receipts exceed charges after a downward adjustment, When recalculating, Then report invoice credit separately without offsetting another invoice, transferring credit, refunding or writing off genuine debt. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-007-04").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T102 [S2-F15:T102] [US7] [US-S2-F15-007][AC-S2-F15-007-05] Write failing TC-S2-F15-007-05 behavioral method `FinanceF1500705IT#provesAc00705` for Corrected no-charge first issuance.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500705IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a closed no-charge month becomes chargeable after authorized correction, When reopened for controlled first issuance, Then preserve the old no-charge result and correction trail with the same student-month key; rerun alone does not reopen it. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-007-05").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T103 [S2-F15:T103] [US7] [US-S2-F15-007][AC-S2-F15-007-01][BR-RT-03] Implement the accepted vertical slice for AC-S2-F15-007-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ManageInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ReadInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/ChargeAdjustmentPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/InvoiceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/InvoiceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T098, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T098 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-007-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T104 [S2-F15:T104] [US7] [US-S2-F15-007][AC-S2-F15-007-02] Implement the accepted vertical slice for AC-S2-F15-007-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ManageInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ReadInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/ChargeAdjustmentPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/InvoiceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/InvoiceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T099, T103, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T099 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-007-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T105 [S2-F15:T105] [US7] [US-S2-F15-007][AC-S2-F15-007-03] Implement the accepted vertical slice for AC-S2-F15-007-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ManageInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ReadInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/ChargeAdjustmentPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/InvoiceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/InvoiceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T100, T104, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T100 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-007-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T106 [S2-F15:T106] [US7] [US-S2-F15-007][AC-S2-F15-007-04] Implement the accepted vertical slice for AC-S2-F15-007-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ManageInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ReadInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/ChargeAdjustmentPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/InvoiceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/InvoiceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T101, T105, T097; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T101 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-007-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T107 [S2-F15:T107] [US7] [US-S2-F15-007][AC-S2-F15-007-05] Implement the accepted vertical slice for AC-S2-F15-007-05; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ManageInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/invoice/ReadInvoiceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/ChargeAdjustmentPolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/InvoiceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/InvoiceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/InvoiceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T102, T106, T097; **status**: BLOCKED; **blockers**: F15-P00-04, F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T102 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-007-05 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T108 [S2-F15:T108] [US7] [US-S2-F15-007][AC-S2-F15-007-01][AC-S2-F15-007-02][AC-S2-F15-007-03][AC-S2-F15-007-04][AC-S2-F15-007-05] Reconcile US-S2-F15-007 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T103, T104, T105, T106, T107; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 10: US-S2-F15-008 - Supply one authoritative current and as-of balance (P1)

**Goal / independent criterion**: satisfy all 5 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. F16 verified posting/reversal producer required. A event/report/retention consumer acceptance required.

### Behavioral tests FIRST

- [ ] T109 [S2-F15:T109] [US8] [US-S2-F15-008][AC-S2-F15-008-01][BR-S2-PAY-02] Write failing TC-S2-F15-008-01 behavioral method `FinanceF1500801IT#provesAc00801` for Net verified postings only.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500801IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given original charges, debit/credit adjustments and net confirmed receipt postings with authorized reversals, When calculating an invoice, Then adjusted charges are original charges plus net adjustments and balance is adjusted charges minus net confirmed receipts; Pending/rejected/withdrawn claims have no financial effect. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-008-01"), @Tag("BR-S2-PAY-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T110 [S2-F15:T110] [US8] [US-S2-F15-008][AC-S2-F15-008-02] Write failing TC-S2-F15-008-02 behavioral method `FinanceF1500802IT#provesAc00802` for Positive balances aggregate before credits.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500802IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given invoice A owes 600000 VND and B has 700000 VND credit, When returning student totals, Then positive outstanding is 600000 VND and credit is separate; netting the invoices must not produce a debt-free result. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-008-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T111 [S2-F15:T111] [US8] [US-S2-F15-008][AC-S2-F15-008-03] Write failing TC-S2-F15-008-03 behavioral method `FinanceF1500803IT#provesAc00803` for Posting time distinct from service month.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500803IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given a correction posted later for an earlier service month, When querying before, at and after its posting reference, Then include only issued invoices/events posted at or before each reference and preserve service attribution without changing earlier posted balances. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-008-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T112 [S2-F15:T112] [US8] [US-S2-F15-008][AC-S2-F15-008-04] Write failing TC-S2-F15-008-04 behavioral method `FinanceF1500804IT#provesAc00804` for Incomplete input never becomes zero.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500804IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an unavailable/incomplete financial input, When totals are requested, Then flag affected results incomplete and retain known amounts separately; only a complete set proving zero returns zero, and no final reconciled total is supplied for incomplete results. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-008-04").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T113 [S2-F15:T113] [US8] [US-S2-F15-008][AC-S2-F15-008-05] Write failing TC-S2-F15-008-05 behavioral method `FinanceF1500805IT#provesAc00805` for Payment and report consumers reconcile.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500805IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given the same authorized records and reference, When payment, report/export and clearance consumers obtain balances, Then original/adjusted charges, net receipts, outstanding, credit and due interpretation agree with the finance query; consumers do not invent an independent balance basis. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-008-05").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T114 [S2-F15:T114] [US8] [US-S2-F15-008][AC-S2-F15-008-01][BR-S2-PAY-02] Implement the accepted vertical slice for AC-S2-F15-008-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ManageBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ReadBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/PostedBalancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BalanceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BalanceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T109, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T109 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-008-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T115 [S2-F15:T115] [US8] [US-S2-F15-008][AC-S2-F15-008-02] Implement the accepted vertical slice for AC-S2-F15-008-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ManageBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ReadBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/PostedBalancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BalanceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BalanceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T110, T114, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T110 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-008-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T116 [S2-F15:T116] [US8] [US-S2-F15-008][AC-S2-F15-008-03] Implement the accepted vertical slice for AC-S2-F15-008-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ManageBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ReadBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/PostedBalancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BalanceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BalanceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T111, T115, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T111 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-008-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T117 [S2-F15:T117] [US8] [US-S2-F15-008][AC-S2-F15-008-04] Implement the accepted vertical slice for AC-S2-F15-008-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ManageBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ReadBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/PostedBalancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BalanceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BalanceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T112, T116, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T112 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-008-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T118 [S2-F15:T118] [US8] [US-S2-F15-008][AC-S2-F15-008-05] Implement the accepted vertical slice for AC-S2-F15-008-05; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ManageBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/balance/ReadBalanceHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/PostedBalancePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/BalanceReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/BalanceWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/BalanceWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/InvoiceController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T113, T117, T097, T108; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T113 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-008-05 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 pure-query assertion**: financial snapshot/reference read allocates nothing and takes no C row/advisory lock, including when consumer holds notification rows; same cut returns consistent positive debt/separate credit and due boundary. Shared last-tier→earlier-tier lock acquisition is forbidden.

- [ ] T119 [S2-F15:T119] [US8] [US-S2-F15-008][AC-S2-F15-008-01][AC-S2-F15-008-02][AC-S2-F15-008-03][AC-S2-F15-008-04][AC-S2-F15-008-05] Reconcile US-S2-F15-008 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T114, T115, T116, T117, T118; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 11: US-S2-F15-009 - Supply financial readiness for administrative clearance (P1)

**Goal / independent criterion**: satisfy all 4 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. D/housing facts, locks and revision required. F16 verified posting/reversal producer required.

### Behavioral tests FIRST

- [ ] T120 [S2-F15:T120] [US9] [US-S2-F15-009][AC-S2-F15-009-01] Write failing TC-S2-F15-009-01 behavioral method `FinanceF1500901IT#provesAc00901` for All positive posted debt including not-yet-due.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500901IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given positive dormitory invoice balances after departure, including amounts still within due date, When D requests clearance information, Then evaluate total positive posted outstanding across all student invoices using the authoritative finance basis and return a debt-present/completeness/reference projection to D without monetary amounts; Pending claims and other-invoice credits do not clear it. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-009-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 D projection assertion**: C computes debt sum internally but returns nullable debt-present flag,completeness,3 BA-9 categories/reference; no amounts or invoice IDs even for cross-building/not-yet-due debt. stayId is D residency_stay, not initial assignment.

- [ ] T121 [S2-F15:T121] [US9] [US-S2-F15-009][AC-S2-F15-009-02] Write failing TC-S2-F15-009-02 behavioral method `FinanceF1500902IT#provesAc00902` for Resolve every final student-month.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500902IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-04, F15-P00-05, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given all applicable student-months for a stay, When final-charge readiness is evaluated, Then complete only when each month has a reconciled issued invoice or no-charge result and known corrections are resolved; awaiting normal final month-end billing remains incomplete despite departure. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-009-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T122 [S2-F15:T122] [US9] [US-S2-F15-009][AC-S2-F15-009-03] Write failing TC-S2-F15-009-03 behavioral method `FinanceF1500903IT#provesAc00903` for Reevaluation versus concurrent changes and failure.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500903IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an earlier readiness result and later receipt/reversal/adjustment, When D reevaluates clearance, Then supply the authoritative result under the reviewed version/freshness contract; concurrent changes or producer failure must not silently reuse stale debt-free information or default to zero. Real PostgreSQL with independent transactions/latches for concurrent attempts, injected mid-command failure and post-rollback query assertions; no sleeps as race proof. Required method tags: @Tag("AC-S2-F15-009-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 D feed assertion**: committed cursor stream read outside D locks,per-event D transaction/dedup. After FINAL,one unique review item only; no auto reopen. C outage preserves D state; CURSOR_EXPIRED cannot silently skip pending clearances. No producer callback,delete job or A-style SingleRunJobs transaction surrounding earlier D locks.

- [ ] T123 [S2-F15:T123] [US9] [US-S2-F15-009][AC-S2-F15-009-04] Write failing TC-S2-F15-009-04 behavioral method `FinanceF1500904IT#provesAc00904` for Residency and clearance transitions stay D-owned.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500904IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given departure, transfer or finance-query failure, When finance supplies its result, Then finance neither modifies assignment records nor releases capacity nor transitions administrative clearance; departure alone changes no posted debt. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-009-04").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T124 [S2-F15:T124] [US9] [US-S2-F15-009][AC-S2-F15-009-01] Implement the accepted vertical slice for AC-S2-F15-009-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ManageFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ReadFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinalChargePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialReadinessReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialReadinessWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessWriteRepositoryAdapter.java`; published `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/contract/FinancialReadinessQuery.java` (D owns transitions)
  - **Depends on**: T120, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T120 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-009-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 D projection assertion**: C computes debt sum internally but returns nullable debt-present flag,completeness,3 BA-9 categories/reference; no amounts or invoice IDs even for cross-building/not-yet-due debt. stayId is D residency_stay, not initial assignment.

- [ ] T125 [S2-F15:T125] [US9] [US-S2-F15-009][AC-S2-F15-009-02] Implement the accepted vertical slice for AC-S2-F15-009-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ManageFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ReadFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinalChargePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialReadinessReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialReadinessWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessWriteRepositoryAdapter.java`; published `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/contract/FinancialReadinessQuery.java` (D owns transitions)
  - **Depends on**: T121, T124, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-04, F15-P00-05, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T121 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-009-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T126 [S2-F15:T126] [US9] [US-S2-F15-009][AC-S2-F15-009-03] Implement the accepted vertical slice for AC-S2-F15-009-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ManageFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ReadFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinalChargePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialReadinessReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialReadinessWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessWriteRepositoryAdapter.java`; published `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/contract/FinancialReadinessQuery.java` (D owns transitions)
  - **Depends on**: T122, T125, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-05, F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T122 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-009-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 D feed assertion**: committed cursor stream read outside D locks,per-event D transaction/dedup. After FINAL,one unique review item only; no auto reopen. C outage preserves D state; CURSOR_EXPIRED cannot silently skip pending clearances. No producer callback,delete job or A-style SingleRunJobs transaction surrounding earlier D locks.

- [ ] T127 [S2-F15:T127] [US9] [US-S2-F15-009][AC-S2-F15-009-04] Implement the accepted vertical slice for AC-S2-F15-009-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ManageFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/clearance/ReadFinancialReadinessHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinalChargePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialReadinessReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialReadinessWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialReadinessWriteRepositoryAdapter.java`; published `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/contract/FinancialReadinessQuery.java` (D owns transitions)
  - **Depends on**: T123, T126, T075, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-01, F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T123 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-009-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T128 [S2-F15:T128] [US9] [US-S2-F15-009][AC-S2-F15-009-01][AC-S2-F15-009-02][AC-S2-F15-009-03][AC-S2-F15-009-04] Reconcile US-S2-F15-009 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T124, T125, T126, T127; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Phase 12: US-S2-F15-010 - Retain evidence and publish authorized financial outcomes (P1)

**Goal / independent criterion**: satisfy all 4 source-linked cases below with authorized actors and real inputs. Isolated calculation fixtures prove arithmetic only; absent actual D/housing/F16 producer keeps integration BLOCKED.

**Upstream**: p07-upstream-1 is proposed, not an accepted producer version. A event/report/retention consumer acceptance required.

### Behavioral tests FIRST

- [ ] T129 [S2-F15:T129] [US10] [US-S2-F15-010][AC-S2-F15-010-01] Write failing TC-S2-F15-010-01 behavioral method `FinanceF1501001IT#provesAc01001` for Source-linked financial audit.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501001IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given meter acceptance, tariff change, issuance or adjustment, When recorded, Then retain actor, source identity, recorded time, effective/service period where applicable, original/correcting values and required reason so authorized reviewers can explain the financial outcome. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-010-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

  - **P07 audit ownership assertion**: emit metadata-only FINANCE AuditContext via platform PR59,actor role/effective_at/corrects link. A owns GET /api/audit-history; no duplicate C global viewer. C resource history/evidence remains authorized and tested. Finance NoticeKind mapping to A is an offered handoff,not already wired by PR60.

- [ ] T130 [S2-F15:T130] [US10] [US-S2-F15-010][AC-S2-F15-010-02][BR-S2-NOT-01] Write failing TC-S2-F15-010-02 behavioral method `FinanceF1501002IT#provesAc01002` for Consumer delivery failure leaves posting intact.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501002IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-06, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an invoice issued or adjustment changing amount owed, When 2.08 delivery is delayed, duplicated or fails, Then retain the finance outcome and stable source identity for deduplication; delivery and read state do not alter invoice or balance state. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-010-02"), @Tag("BR-S2-NOT-01").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T131 [S2-F15:T131] [US10] [US-S2-F15-010][AC-S2-F15-010-03] Write failing TC-S2-F15-010-03 behavioral method `FinanceF1501003IT#provesAc01003` for Retention and financial dependency extensions.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501003IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-10, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given records supporting issued charges/confirmed receipts and linked financial audit, When retention eligibility is evaluated, Then retain at least ten years from relevant accounting year-end, extend for unresolved balances/disputes and longer applicable requirements, and preserve links needed to reproduce balances; archive/disposal mechanics await refinement. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-010-03").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

- [ ] T132 [S2-F15:T132] [US10] [US-S2-F15-010][AC-S2-F15-010-04][BR-S2-NOT-02] Write failing TC-S2-F15-010-04 behavioral method `FinanceF1501004IT#provesAc01004` for Protect history and evidence retrieval.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501004IT.java`.
  - **Depends on**: T006, T027, T002, T003, T004, T005, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-10, F15-P00-09; AC blocked; accepted contract missing.
  - **Assertion**: Given an audit query or consumer link, When access is evaluated, Then apply current source permissions, omit credentials/raw receipt copies/profile files from audit responses and retrieve evidence only through its authorized owner record; report unavailable expected history as a gap. Real HTTP for permission/resource/CSRF cases; PostgreSQL for persisted/history/negative outcomes, compare before/after rows and financial effects. Required method tags: @Tag("AC-S2-F15-010-04"), @Tag("BR-S2-NOT-02").
  - **Evidence**: Meaningful RED assertion before implementation; capture actual class#method, command/SHA and XML. Proposed TC is NOT RUN/unregistered, not evidence of delivery.

### Implementation AFTER failing behavior (serialized shared resource files)

- [ ] T133 [S2-F15:T133] [US10] [US-S2-F15-010][AC-S2-F15-010-01] Implement the accepted vertical slice for AC-S2-F15-010-01; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ManageFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ReadFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinancialEvidencePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialHistoryReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialHistoryWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/FinancialHistoryController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T129, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T129 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-010-01 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

  - **P07 audit ownership assertion**: emit metadata-only FINANCE AuditContext via platform PR59,actor role/effective_at/corrects link. A owns GET /api/audit-history; no duplicate C global viewer. C resource history/evidence remains authorized and tested. Finance NoticeKind mapping to A is an offered handoff,not already wired by PR60.

- [ ] T134 [S2-F15:T134] [US10] [US-S2-F15-010][AC-S2-F15-010-02][BR-S2-NOT-01] Implement the accepted vertical slice for AC-S2-F15-010-02; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ManageFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ReadFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinancialEvidencePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialHistoryReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialHistoryWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/FinancialHistoryController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T130, T133, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-06, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T130 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-010-02 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T135 [S2-F15:T135] [US10] [US-S2-F15-010][AC-S2-F15-010-03] Implement the accepted vertical slice for AC-S2-F15-010-03; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ManageFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ReadFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinancialEvidencePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialHistoryReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialHistoryWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/FinancialHistoryController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T131, T134, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-10, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T131 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-010-03 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T136 [S2-F15:T136] [US10] [US-S2-F15-010][AC-S2-F15-010-04][BR-S2-NOT-02] Implement the accepted vertical slice for AC-S2-F15-010-04; do not expand scope to another owner.

  - **Owner/files**: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ManageFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/history/ReadFinancialHistoryHandler.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/FinancialEvidencePolicy.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/port/read/FinancialHistoryReadRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/repository/write/FinancialHistoryWriteRepository.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryReadRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/infrastructure/persistence/adapter/FinancialHistoryWriteRepositoryAdapter.java`, `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/FinancialHistoryController.java` and its frozen request/response DTOs in `api/request/` and `api/response/` (T005 records exact accepted names before coding)
  - **Depends on**: T132, T135, T055, T062, T097, T108, T119; **status**: BLOCKED; **blockers**: F15-P00-07, F15-P00-10, F15-P00-09; accepted AC/G6/global locks absent.
  - **Assertion**: Satisfy the exact scenario in T132 with real contracts; preserve source basis, immutable history, scope and agreed transaction/locks. Commands use TransactionTemplate, reads focused read ports; pure domain and no foreign-table SQL. No default-success/unavailable-to-zero adapter.
  - **Evidence**: Passing TC-S2-F15-010-04 method XML after real RED; exact TRACE markers, reviewed owned files, updated real code/test/db links in docs/traceability/registry.json serialized with delivery. No status promotion without relevant CI SHA.

- [ ] T137 [S2-F15:T137] [US10] [US-S2-F15-010][AC-S2-F15-010-01][AC-S2-F15-010-02][AC-S2-F15-010-03][AC-S2-F15-010-04] Reconcile US-S2-F15-010 behavioral evidence, HTTP/producer coverage and owned trace links.

  - **Owner/files**: `specs/015-s2-metering-billing/spec.md`, `tasks.md`, `contracts/`; exact test/handler files of this phase; serialized `docs/traceability/registry.json`.
  - **Depends on**: T133, T134, T135, T136; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: All source-linked cases run with true producer revisions where needed; denied/failed actions have no partial effects, exact assertions are independent. No missing endpoint/history/evidence contract masquerades as implemented coverage.
  - **Evidence**: Actual per-method XML, accepted contract revision/consumer evidence and registry links for real files only. Untested upstream stays BLOCKED/NOT RUN.

**Parallel example**: No [P] in this phase: shared resource files, database/producer transactions or owned evidence require serialization. Never parallel-edit identity permissions, migration master, registry or source-lock.

## Final Phase: Regression, backend contract and CI proof

- [ ] T138 [S2-F15:T138] [WBS 2.06][TECHNICAL] Prove Sprint 1 regressions and real cross-owner capacity/billing guard races.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/housing/infrastructure/persistence/RoomStatusRaceIT.java`, `CapacityRevisionRaceIT.java`; C-owned `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/integration/ResidencyBillingContractIT.java`; actual B/D tests remain owned by B/D.
  - **Depends on**: T038, T055, T062, T075, T084, T097, T108, T119, T128, T137; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Real D allocation vs allocation proves last bed at most once; transfer/price schedule vs allocation/issuance preserves atomicity and old obligations. Existing room FK/guards, auth/profile and F05 denial/time semantics unchanged. Source: plan.md transactions and dependency-contract.md B->D context.
  - **Evidence**: Real producer command race XML and unchanged Sprint 1 behavioral XML; no fixture-only result claimed as producer delivery.

- [ ] T139 [S2-F15:T139] [WBS 2.06][TECHNICAL] Verify complete agreed HTTP wire contract and code-first OpenAPI; reject placeholders and unrelated API regressions.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/api/FinanceHttpContractIT.java`, `backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiContentIT.java` (shared owner coordination), `specs/015-s2-metering-billing/contracts/openapi.proposed.json`.
  - **Depends on**: T138, T005; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Finish deferred AC-S2-F15-001-01..05 GWT on actual meter/import/tariff/preview/issue/adjustment/history/clearance contracts, including one actor end-to-end; no foundational grant-only test is full AC proof. Every frozen route/field/error/ownership/CSRF/pagination/sort matches real requests and exported OpenAPI, including accepted history/upload/error refinements missing from P03 candidate. No unimplemented route published.
  - **Evidence**: Actual backend HTTP XML and exported OpenAPI lint under unchanged CI; consumer handoff acceptance, no frontend test claim.

  - **P07 adopted-base assertion**: pending PR61/53/58/59/60 helpers/contracts only used after actual merge/review; verify shared audit-history and immutable query integration through real HTTP,not a C copy of A. No financial payload in D projection/events; no ProfileEvidence reuse for Finance blobs; no private bytes in audit.

- [ ] T141 [S2-F15:T141] [US8][US-S2-F15-008][AC-S2-F15-008-05][WBS 2.06][TECHNICAL] Write a real PostgreSQL posted-balance/report-size acceptance test for the upstream3s commitment.

  - **Owner/files**: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/PostedBalanceQueryPerformanceIT.java`; synthetic finance-owned fixtures in the same acceptance support package; `contracts/contract-examples.json` documents target only.
  - **Depends on**: T119, T005; **status**: BLOCKED; **blockers**: accepted query contract/AC and reference measurement environment Q08, actual finance implementation not yet admitted.
  - **Assertion**:15000 issued invoices/3000students/5months with adjustments,partial receipts,credits and historical cut; exact detail/totals agreement,no per-invoice producer RPC,no producer locks. Assert the agreed3s C-query budget on the agreed reference environment; record cold/warm/samples/hardware/DB and SQL plan. No fabricated duration or claim from design fixtures.
  - **Evidence**: Planned `TC-S2-F15-008-202` / `PostedBalanceQueryPerformanceIT#fifteenThousandInvoicesReconcileWithinAgreedBudget`,method-level @Tag("AC-S2-F15-008-05"); source main F17 record13, literal heading: ``### C-1. Tốc độ của `PostedBalanceQuery` (gap G-4)`` records “Có, đáp ứng được”. Actual per-method XML,reference machine/SHA and measured timings required,not P07 PASS. Existing global gates unchanged; no ignored/skipped benchmark evidence.

- [ ] T142 [S2-F15:T142] [US8][US-S2-F15-008][AC-S2-F15-008-05][WBS 2.06][TECHNICAL] Resolve any measured query-budget failure and reconcile producer/consumer performance evidence.

  - **Owner/files**: C-owned finance `application/balance/ReadBalanceHandler.java` and `infrastructure/persistence/adapter/BalanceReadRepositoryAdapter.java` (actual existing resource names from T114–T118 govern); new append-only finance index changeset if justified; `quickstart.md`, `analysis-report.md`,actual registry test/db links in same implementation PR.
  - **Depends on**: T141; **status**: BLOCKED; **blockers**: T141 actual environment/test evidence and admitted code; G6 review if a new index is needed.
  - **Assertion**: Correctness/reference semantics and operation/row scope survive optimization; one-cut bulk result meets accepted budget with reproducible plan. If already within target, record actual proof and make no unnecessary production change. Never add a fake persisted authoritative balance,skip tests,edit A/CI or quietly lower target.
  - **Evidence**: Actual passing T141 XML and query plan/timings at same SHA; A consumer reconciliation report. T140 cannot claim full feature completion until this accepted target has actual evidence.

- [ ] T140 [S2-F15:T140] [WBS 2.06][TECHNICAL] Run full backend/evidence and final lead review; commit/push owned implementation only after evidence.

  - **Owner/files**: `backend/pom.xml` and `.github/workflows/backend-ci.yml` read-only command sources; generated `backend/target/surefire-reports/`, `failsafe-reports/`, image reports, `traceability/`; `specs/015-s2-metering-billing/quickstart.md` and PR description.
  - **Depends on**: T139, T142; **status**: BLOCKED; **blockers**: G2/G4/G6/G9; F15-P00-09; relevant AC/source contract approval absent.
  - **Assertion**: Spotless then clean verify (Docker), actual HTTP/OpenAPI, SpotBugs, CVE/image-smoke and strict trace evidence all meet existing gates at actual SHA; skips/missing/upstream absence never PASS. No source BA edits/lock command/security/CI weakening.
  - **Evidence**: Real command results/JUnit+image artifacts/CI URL and SHA; distinguish COMPLETE/PARTIAL/BLOCKED/NOT RUN, retain source/consumer revisions, request human review. No agent merge/deploy.

## Dependencies and incremental strategy

Review contract PR -> actual approvals/tool/source acceptance -> shared contracts/G6/schema evidence -> story slices -> Sprint 1/HTTP/OpenAPI regressions -> full CI proof. Each task lists exact predecessor IDs; references are feature-local Txxx in this file, unique qualified ID alongside. Story dependency graph:

```mermaid
flowchart LR
  US1 --> US2
  US1 --> US3
  US2 --> US4
  US3 --> US4
  US4 --> US5
  US5 --> US6
  US6 --> US7
  US7 --> US8
  US8 --> US9
  US8 --> US10
```

Smallest useful delivery proposal: admission/authorization plus accepted meter/import/tariff slice (US001/002/003), independently of D only after these exact contracts/ACs are ready. US1 alone proves access policy but is not a useful standalone billing product. This is not authorization to merge partial financial behavior. Do not merge a dependent path with production fake occupancy/debt. Evidence/registry/master changes are serialized. Per-step commits/push follow standing user authorization; no merge/deploy.

## Proposed TC allocation (not canonical registry or runtime evidence)

| AC | Stable proposed TC | Owning file and JUnit class#method | RED task -> implementation task |
| --- | --- | --- | --- |

| AC-S2-F15-001-01 | TC-S2-F15-001-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500101IT.java` / `FinanceF1500101IT#provesAc00101` | T028 -> T033 |
| AC-S2-F15-001-02 | TC-S2-F15-001-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500102IT.java` / `FinanceF1500102IT#provesAc00102` | T029 -> T034 |
| AC-S2-F15-001-03 | TC-S2-F15-001-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500103IT.java` / `FinanceF1500103IT#provesAc00103` | T030 -> T035 |
| AC-S2-F15-001-04 | TC-S2-F15-001-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500104IT.java` / `FinanceF1500104IT#provesAc00104` | T031 -> T036 |
| AC-S2-F15-001-05 | TC-S2-F15-001-05 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500105IT.java` / `FinanceF1500105IT#provesAc00105` | T032 -> T037 |
| AC-S2-F15-002-01 | TC-S2-F15-002-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500201IT.java` / `FinanceF1500201IT#provesAc00201` | T039 -> T047 |
| AC-S2-F15-002-02 | TC-S2-F15-002-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500202IT.java` / `FinanceF1500202IT#provesAc00202` | T040 -> T048 |
| AC-S2-F15-002-03 | TC-S2-F15-002-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500203IT.java` / `FinanceF1500203IT#provesAc00203` | T041 -> T049 |
| AC-S2-F15-002-04 | TC-S2-F15-002-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500204IT.java` / `FinanceF1500204IT#provesAc00204` | T042 -> T050 |
| AC-S2-F15-002-05 | TC-S2-F15-002-05 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500205IT.java` / `FinanceF1500205IT#provesAc00205` | T043 -> T051 |
| AC-S2-F15-002-06 | TC-S2-F15-002-06 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500206IT.java` / `FinanceF1500206IT#provesAc00206` | T044 -> T052 |
| AC-S2-F15-002-07 | TC-S2-F15-002-07 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500207IT.java` / `FinanceF1500207IT#provesAc00207` | T045 -> T053 |
| AC-S2-F15-002-08 | TC-S2-F15-002-08 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500208IT.java` / `FinanceF1500208IT#provesAc00208` | T046 -> T054 |
| AC-S2-F15-003-01 | TC-S2-F15-003-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500301IT.java` / `FinanceF1500301IT#provesAc00301` | T056 -> T059 |
| AC-S2-F15-003-02 | TC-S2-F15-003-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500302IT.java` / `FinanceF1500302IT#provesAc00302` | T057 -> T060 |
| AC-S2-F15-003-03 | TC-S2-F15-003-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500303IT.java` / `FinanceF1500303IT#provesAc00303` | T058 -> T061 |
| AC-S2-F15-004-01 | TC-S2-F15-004-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500401Test.java` / `FinanceF1500401Test#provesAc00401` | T063 -> T069 |
| AC-S2-F15-004-02 | TC-S2-F15-004-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500402Test.java` / `FinanceF1500402Test#provesAc00402` | T064 -> T070 |
| AC-S2-F15-004-03 | TC-S2-F15-004-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500403Test.java` / `FinanceF1500403Test#provesAc00403` | T065 -> T071 |
| AC-S2-F15-004-04 | TC-S2-F15-004-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500404Test.java` / `FinanceF1500404Test#provesAc00404` | T066 -> T072 |
| AC-S2-F15-004-05 | TC-S2-F15-004-05 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500405IT.java` / `FinanceF1500405IT#provesAc00405` | T067 -> T073 |
| AC-S2-F15-004-06 | TC-S2-F15-004-06 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500406IT.java` / `FinanceF1500406IT#provesAc00406` | T068 -> T074 |
| AC-S2-F15-005-01 | TC-S2-F15-005-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500501Test.java` / `FinanceF1500501Test#provesAc00501` | T076 -> T080 |
| AC-S2-F15-005-02 | TC-S2-F15-005-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500502Test.java` / `FinanceF1500502Test#provesAc00502` | T077 -> T081 |
| AC-S2-F15-005-03 | TC-S2-F15-005-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500503IT.java` / `FinanceF1500503IT#provesAc00503` | T078 -> T082 |
| AC-S2-F15-005-04 | TC-S2-F15-005-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/domain/FinanceF1500504Test.java` / `FinanceF1500504Test#provesAc00504` | T079 -> T083 |
| AC-S2-F15-006-01 | TC-S2-F15-006-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500601IT.java` / `FinanceF1500601IT#provesAc00601` | T085 -> T091 |
| AC-S2-F15-006-02 | TC-S2-F15-006-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500602IT.java` / `FinanceF1500602IT#provesAc00602` | T086 -> T092 |
| AC-S2-F15-006-03 | TC-S2-F15-006-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500603IT.java` / `FinanceF1500603IT#provesAc00603` | T087 -> T093 |
| AC-S2-F15-006-04 | TC-S2-F15-006-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500604IT.java` / `FinanceF1500604IT#provesAc00604` | T088 -> T094 |
| AC-S2-F15-006-05 | TC-S2-F15-006-05 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500605IT.java` / `FinanceF1500605IT#provesAc00605` | T089 -> T095 |
| AC-S2-F15-006-06 | TC-S2-F15-006-06 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500606IT.java` / `FinanceF1500606IT#provesAc00606` | T090 -> T096 |
| AC-S2-F15-007-01 | TC-S2-F15-007-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500701IT.java` / `FinanceF1500701IT#provesAc00701` | T098 -> T103 |
| AC-S2-F15-007-02 | TC-S2-F15-007-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500702IT.java` / `FinanceF1500702IT#provesAc00702` | T099 -> T104 |
| AC-S2-F15-007-03 | TC-S2-F15-007-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500703IT.java` / `FinanceF1500703IT#provesAc00703` | T100 -> T105 |
| AC-S2-F15-007-04 | TC-S2-F15-007-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500704IT.java` / `FinanceF1500704IT#provesAc00704` | T101 -> T106 |
| AC-S2-F15-007-05 | TC-S2-F15-007-05 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500705IT.java` / `FinanceF1500705IT#provesAc00705` | T102 -> T107 |
| AC-S2-F15-008-01 | TC-S2-F15-008-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500801IT.java` / `FinanceF1500801IT#provesAc00801` | T109 -> T114 |
| AC-S2-F15-008-02 | TC-S2-F15-008-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500802IT.java` / `FinanceF1500802IT#provesAc00802` | T110 -> T115 |
| AC-S2-F15-008-03 | TC-S2-F15-008-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500803IT.java` / `FinanceF1500803IT#provesAc00803` | T111 -> T116 |
| AC-S2-F15-008-04 | TC-S2-F15-008-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500804IT.java` / `FinanceF1500804IT#provesAc00804` | T112 -> T117 |
| AC-S2-F15-008-05 | TC-S2-F15-008-05 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500805IT.java` / `FinanceF1500805IT#provesAc00805` | T113 -> T118 |
| AC-S2-F15-009-01 | TC-S2-F15-009-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500901IT.java` / `FinanceF1500901IT#provesAc00901` | T120 -> T124 |
| AC-S2-F15-009-02 | TC-S2-F15-009-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500902IT.java` / `FinanceF1500902IT#provesAc00902` | T121 -> T125 |
| AC-S2-F15-009-03 | TC-S2-F15-009-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500903IT.java` / `FinanceF1500903IT#provesAc00903` | T122 -> T126 |
| AC-S2-F15-009-04 | TC-S2-F15-009-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1500904IT.java` / `FinanceF1500904IT#provesAc00904` | T123 -> T127 |
| AC-S2-F15-010-01 | TC-S2-F15-010-01 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501001IT.java` / `FinanceF1501001IT#provesAc01001` | T129 -> T133 |
| AC-S2-F15-010-02 | TC-S2-F15-010-02 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501002IT.java` / `FinanceF1501002IT#provesAc01002` | T130 -> T134 |
| AC-S2-F15-010-03 | TC-S2-F15-010-03 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501003IT.java` / `FinanceF1501003IT#provesAc01003` | T131 -> T135 |
| AC-S2-F15-010-04 | TC-S2-F15-010-04 | `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceF1501004IT.java` / `FinanceF1501004IT#provesAc01004` | T132 -> T136 |

## P04 admission and completion

Lead review is requested on this concrete backlog, the requirement checklist and outstanding contract/G6/source decisions before any implementation. No checkbox is completed by generation. File paths and TC names are planned assets, not claims they exist. The tests/implementations remain blocked even when tests can be authored in parallel after future admission. No task grants authority to write source-lock or another owner internals.


## Supplemental schema/architecture/contract test allocations

These are proposed exact class/method IDs and method-level tags for foundational/final test tasks, not canonical registrations. Each source-grounded technical test is linked to the actual behavioral AC it strengthens; its assertions remain those in the owning task. Finalize/reconcile trace IDs with the reviewed checker before implementation, never weaken ID validation.

| Owning task | Proposed TC / JUnit method | AC/BR method tags |
| --- | --- | --- |
| T007 | `TC-S2-F15-002-101` / `MeterSchemaIT#rejectsInvalidMeterAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-002-01")` |
| T009 | `TC-S2-F15-002-102` / `MeterAssignmentSchemaIT#rejectsInvalidMeterAssignmentAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-002-01")` |
| T011 | `TC-S2-F15-002-103` / `ImportSchemaIT#rejectsInvalidImportAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-002-02")` |
| T013 | `TC-S2-F15-002-104` / `ReadingSchemaIT#rejectsInvalidReadingAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-002-03")` |
| T015 | `TC-S2-F15-003-105` / `TariffSchemaIT#rejectsInvalidTariffAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-003-02")` |
| T017 | `TC-S2-F15-006-106` / `MonthResultSchemaIT#rejectsInvalidMonthResultAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-006-04")` |
| T019 | `TC-S2-F15-006-107` / `InvoiceSchemaIT#rejectsInvalidInvoiceAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-006-03"), @Tag("BR-RT-03"), @Tag("BR-RM-55")` |
| T021 | `TC-S2-F15-005-108` / `InvoiceLineSchemaIT#rejectsInvalidInvoiceLineAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-005-02")` |
| T023 | `TC-S2-F15-007-109` / `AdjustmentSchemaIT#rejectsInvalidAdjustmentAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-007-01"), @Tag("BR-RT-03")` |
| T025 | `TC-S2-F15-006-110` / `OutcomeSchemaIT#rejectsInvalidOutcomeAndPreservesUpgradeHistory` | `@Tag("AC-S2-F15-006-06"), @Tag("BR-S2-NOT-01")` |
| T006 | `TC-S2-F15-001-201` / `FinanceBoundariesTest#rejectsForeignModuleInternals`; `TC-S2-F15-001-202` / `FinanceAuthenticationIT#deniesInvalidSessionAndCsrf` | `@Tag("AC-S2-F15-001-05")`; source architecture and existing auth contract; no fabricated BR |
| T138 | `TC-S2-F15-004-201` / `ResidencyBillingContractIT#realProducerRacePreservesCapacityAndBilledHistory` | `@Tag("AC-S2-F15-004-05")` and each BR from that AC where actually asserted; do not use tags to claim untested rules |
| T139 | `TC-S2-F15-001-203` / `FinanceHttpContractIT#agreedRoutesEnforceScopeAndWireContract` | `@Tag("AC-S2-F15-001-01")`, `@Tag("BR-AUTH-03")`, `@Tag("BR-AUTH-49")` where asserted; route-specific AC tags on separate methods for all remaining assertions |

Supplemental methods may need additional separate negative/race methods during approved implementation. Allocate new stable TC IDs deliberately, retain method-level AC/BR tags and update actual registry links only when real methods exist. Existing Sprint 1 methods keep their original TC IDs/tags and receive no invented new proof from this table.

## P05 refinement acceptance and deferred authorization evidence

The actual user decision is in [refinement-decisions.md](refinement-decisions.md). Do not repeat Q1–Q5 as if the user never answered. Concrete R01–R10 and external reviews remain BLOCKED; no implementation is authorized by generated task text. For every task, those residuals take precedence over historical “proposal not selected” wording. The 140 task IDs and all previous AC/BR/TC allocations remain stable.

T028–T038 are a foundational authorization checkpoint, not a substitute workflow. T139 owns complete HTTP/workflow GWT proof after real resource implementation. Add planned supplemental method mappings `FinanceHttpContractIT#financeAcrossBuildingsCompletesRealRoutes` (`TC-S2-F15-001-211`, AC001-01), `#oneFinanceAcceptsAndIssuesWithoutSecondApprover` (`TC-S2-F15-001-212`, AC001-02), `#unrelatedRolesCannotMutateFinance` (`TC-S2-F15-001-213`, AC001-03), `#purposeScopedResponsesHidePrivateEvidence` (`TC-S2-F15-001-214`, AC001-04), and `#realRoutesPreserveSessionAndCsrf` (`TC-S2-F15-001-215`, AC001-05), each with its original US/AC/applicable method-level BR tags and real XML later. Existing original T028–T032 TC mappings remain partial subset evidence, not falsely marked complete. All new TC names are planned, not canonical registry/executable evidence.

Selected DTO corrections are tested by T078/T082 for AC005-03 and T112/T117 for AC008-04, then actual HTTP/OpenAPI T139. If these task numbers do not correspond to those ACs at validation, fix the locator rather than attach a false assertion. New assertions: preview contains period/unit/rate/night/rational/remainder/source explanations; incomplete totals null with known partials separate; repeating fractions never rounded prematurely; decimal regex accepts `1.5` and rejects backslash variants. Proposed API revision p05-refined-1 is still not affected-consumer freeze.

## P06 concrete inputs and current admission dependencies

Current user delegation is verbatim in [engineering-resolutions.md](engineering-resolutions.md); all63 questions now have concrete C-selected answers, value limits and proposed owner contracts. Earlier R01–R10 rows are historical definitions; C-owned missing-choice work is supplied, not a request for the user to select again. The current external actions are Q01–Q11 in questions-before-implementation.md. The P06 E01 format/base-source subset is resolved; E02/E03 now have concrete upstream revisions and remaining integration actions; E04 S3 provisioning is retired by C-owned BYTEA, subject to Finance schema/backup review. Task statuses stay blocked until applicable actions/AC admission; no fake implementation or other-owner acceptance.

T005 freezes the complete p06 catalog, validation-limits, reference temporal semantics and exact permission set. T039–T055 include raw file5MiB/50000 CSV rows vs500 manual rows, paginated row reports, evidence/replacement/correction/resubmission contracts, whole-file acceptance and no partial-subset bypass. T056–T062 include assignment-specific tariff, initial vs ordinary future schedule, append-only amendments/history. T063–T084 test numeric18,6, money28, exact rational scale and selected Q1 comparator; no source duplicate/overlap guess. T085–T097 test max250 selected cases, body requestId idempotency and stale conflict, atomic source/outcome cut. T098–T108 test correction origin→many invoices once each. T109–T119/T139 test FinancialReference revision+asOf, null totals, known partial and in-flight writer fence counterexample; do not label as physical commit timestamp proof. T120–T128 keep D transitions out of scope and force fresh guard check. T129–T137 test retained evidence/dependencies/outcomes and private retrieval. Exact DTO/request/response files derive one record per frozen OpenAPI schema in finance/api/request and response; no new generic FinanceAccess resource.

All tests first, actual method-level AC/BR tags and stable TC IDs from existing mapping; additional methods receive a reviewed unused TC before registration. No frontend task/test, production fake source or gate bypass. E01–E04 actual assignee/SHA/date remain external facts, never populated by C from a chosen design.

P06 immutable/history proof: T019–T026 RED/schema tests verify finance-owned fact UPDATE/DELETE rejection and new-source insertion; T121/T125 verify result reopening publishes changed readiness and an old FinancialReference retains its prior result history. No zero internal event becomes debt/invoice/notification. T139 validates AdjustmentPage financialReference together with InvoicePage and same-cut totals.

## P07 current upstream execution boundary

Merged baseline/source/checker and registered draft graph verified by T003. Read upstream-reconciliation.md instead of acting on historical P03/P06 unsupported-ID/lock/S3 assumptions. Tasks now142,original T001–T140 and TC allocations preserved; only completed read-only T003 is checked. T141/T142 add source-grounded real performance proof before T140. Original five P02 policy choices unchanged; two blocked draft ACs explicitly narrowed for D privacy,with matching GWT in spec/registry/RED tasks. No AC ready,code/test/schema implemented status or other owner's signature manufactured.

Remaining actual blockers/questions: questions-before-implementation.md. No source-lock write/shared checker patch,unreviewed PR merge,foreign internals edit,frontend deliverable or production fake. C can publish accepted guard/DTO/query contracts to enable D without circular “wait for D before publishing C” task ordering,then require real integration separately.

## P08 selected contract/task assertions (no completion claim)

Current revision p08-selected-1. Original142 T IDs/TC allocations/dependency graph and1 completed T003 unchanged. Extend the existing tests before implementation; no parallel shared permission/master/registry edits. Proposed owner filenames below are future coordinated changes, not C authorization to edit A/D internals.

| Task | Additional exact assertion and expected evidence | Source / affected requirements |
| --- | --- | --- |
| T001/T002/T004/T005 | Present P08 packet and integration-v1; accepted slice/real review evidence, no fabricated approval | P08 Q01/Q02/Q11; all applicable ACs |
| T006, T028–T037 | RED FinanceAuthenticationIT rechecks actor/session every attempt; role loss while waiting, deactivate before retry, logout before/after authorization point; complete sorted early account lock set; no fake active-only authorization | P08 Q06; AC001-01/03/05; actual A ActorAuthorizationGuard.java is a proposed dependency owned by A |
| T063–T074/T085–T108 | Source adapter revisions/facts under C guard; changed candidate set restarts full command, late source correction vs issue rolls back consistently; no fake source | P08 Q03/Q09; original tagged source/nights/issuance ACs |
| T109–T119 | Exact internal readAt/readReportAt/dueOn/firstOverdueOn and immutable logical reference; forged future cut invalid; BigInteger greater than2^53, labels never remove debt | P08 Q05/Q07; AC008-01..05; A report adapter remains A owned |
| T120–T128 | expectedStayRevision vs coverage, fresh finalize reference under guard, D snapshot projection no money; per-event dedup/checkpoint/crash/ordering tests reviewed and implemented by D, C tests producer failure and guard | P08 Q03/Q04; AC009-01..04; no C D-state transition |
| T138/T139 | Real integrated notice/report/receipt capabilities and cookie/CSRF/OpenAPI; no declared integrated producer from docs-only port; missing integration remains BLOCKED | P08 Q02/Q05/Q10; original cross-feature AC/BR tags |
| T141/T142 | Reference protocol:5warmups/20samples/p95 sample19<=3s on chosen4vCPU8GiB runner; exact15k-row results, record cold separately, same-SHA plans/hardware evidence | P08 Q08; AC008-05, TC-S2-F15-008-202 remains future evidence |

No additional implementation task is marked ready by selecting a proposal. Owner/schema/contract review precedes any protected production change. Proposed A/D paths belong in their handoff PRs; C-owned tests assert interfaces only after real admitted producer integration exists.


- [x] T156 [S2-F15:T156] [US-S2-F15-002][US-S2-F15-003][AC-S2-F15-002-01][AC-S2-F15-003-01][AC-S2-F15-003-02] Implement Meter identity, assignment overlap and UtilityTariff schedule/resolution after failing FinanceMeterPolicyTest/UtilityTariffTest. Owner: corresponding finance/domain source/tests. Dependency:T143 only for pure policies. Assert NFC/Locale.ROOT/codepoint bounds, both temporal cardinalities, future-month/initial unused month, explicit zero and no cross-assignment price fallback. Actual5tests RED then GREEN; real persistence tests separately gate T154.

- [x] T157 [S2-F15:T157] [US-S2-F15-002][US-S2-F15-003][US-S2-F15-005][AC-S2-F15-002-05][AC-S2-F15-002-06][AC-S2-F15-003-02][AC-S2-F15-005-02] Implement RoomUtilityCharge and its three test methods. Owned files: finance/domain/RoomUtilityCharge.java, UtilityTariff.java, finance/domain/RoomUtilityChargeTest.java, registry links CODE-S2-F15-029 and supplemental test IDs. Dependency:T156. Assert continuous monthly cutoff coverage, replacement/rollover evidence, assignment tariff scope and one room-total rounding. Evidence: runner48216298198/artifact16244330913 at a87ff08. Full issuance ACs retain their original lifecycle status.
- [x] T158 [S2-F15:T158] [US-S2-F15-002][US-S2-F15-003][AC-S2-F15-002-01][AC-S2-F15-003-02] Implement assignment and initial tariff read/write repositories with PostgreSQL tests. Owned files: MeterAssignmentWriteRepository, TariffReadRepository, TariffWriteRepository and their Finance adapters, MeterAssignmentRepositoryIT. Dependency:T152,T156. Assertions: both overlap directions, touching intervals, simultaneous first assignment, rollback of projections/history, tariff effective boundary and zero vs missing. Evidence: three methods in runner48216298198. Amendments and authenticated commands remain separate.
- [x] T159 [S2-F15:T159] [US-S2-F15-004][US-S2-F15-005][AC-S2-F15-004-04][AC-S2-F15-005-03][BR-RT-04][BR-RT-09][BR-RT-14] Publish Finance snapshot records/ports and ReadMonthlyRentHandler, owned contract and billing application/tests. Dependency:T146 only for the C reader. Assert left-limit historical price and rejection of stale/incomplete/foreign/ambiguous facts. Local344-unit/SpotBugs PASS; actual new runner48326030887 pending. Producer D adapter delivery is separate from C reader completion.
- [x] T160 [S2-F15:T160] [US-S2-F15-002][AC-S2-F15-002-03][AC-S2-F15-002-04] Implement canonical ReadingWriteRepository and adapter, supplemental MeterAssignmentRepositoryIT method. Dependency:T152. Assert one canonical duplicate, immutable revision, valid row followed by conflict rolls back and replay returns canonical ID. Owned Finance files and registry only. Compiled locally; real PostgreSQL runner48326030887 pending. Whole import workflow T154 remains open.
- [x] T161 [S2-F15:T161] [US-S2-F15-006][AC-S2-F15-006-03][AC-S2-F15-006-04] Implement month-result/original-invoice schema prefix and InvoiceSchemaIT. Owned files: finance/006-finance-month-result.xml, 007-finance-invoice.xml, FinanceSchemaFixtureSupport.java, InvoiceSchemaIT.java, schema-recheck.md and registered DB/test links. Dependency:T152 and existing Finance history function. Assert deferred owned revision, one original per result, immutable original/history, positive collectible amount and Vietnam due-date boundary. Local compilation PASS; PostgreSQL pending. Invoice lines, command reconciliation and ledger publication remain T021–T026.
- [x] T162 [S2-F15:T162] [US-S2-F15-005][US-S2-F15-006][US-S2-F15-007][US-S2-F15-008][AC-S2-F15-005-02][AC-S2-F15-006-06][AC-S2-F15-007-01][AC-S2-F15-007-02][AC-S2-F15-008-03][BR-RT-03] Implement Finance008–010 schema and ChargeHistorySchemaIT, registered DB and supplemental TC links. Dependencies:T161, existing source-correction and Finance history function. Owned files: finance/008-finance-invoice-line.xml, 009-finance-adjustment.xml, 010-finance-ledger-outcome.xml, FinanceSchemaFixtureSupport.java, ChargeHistorySchemaIT.java, schema-recheck.md. Assert applicable charge source fields, leap-month length, immutable histories, correction once per invoice across multiple invoices, ledger source/ordinal uniqueness and separate stream positions. Compilation PASS; actual runner evidence pending. This schema task does not complete issuance, publication or authoritative read commands.
- [x] T163 [S2-F15:T163] [US-S2-F15-006][US-S2-F15-009][AC-S2-F15-006-06][AC-S2-F15-009-03] Implement PublicationWriteRepository and PublicationWriteRepositoryAdapter, with two supplemental ChargeHistorySchemaIT methods. Dependencies:T162. Owning files are the corresponding Finance domain/repository/write and infrastructure/persistence files plus assigned tests/registry. Assert mandatory transaction, publication fence last, atomic ledger/outcome/counter rollback, distinct stream positions, uniqueness rejection rollback, monotonic microsecond posting time and concurrent publishers serialized through commit. Compilation PASS; local architecture/SpotBugs and PostgreSQL runner evidence pending. Source authorization, command idempotency and A/D/F16 consumption remain distinct tasks.
- [x] T164 [S2-F15:T164] [US-S2-F15-008][AC-S2-F15-008-01] Constrain signed ledger effects consistently at domain/DB boundaries. Owned files: PublicationWriteRepository.java, finance/011-finance-ledger-sign.xml, FinanceSchemaFixtureSupport.java, PublicationWriteRepositoryAdapterTest.java, ChargeHistorySchemaIT.java and actual registry links. Dependency:T162. Technical basis: data-model.md signed_amount and schema-recheck.md publication representation. Assert positive original/reversal, negative receipt, nonzero signed adjustment, zero internal event and money bound. Three local unit methods pass; PostgreSQL sign CHECK evidence pending. Real F16 posting/source validation remains an upstream integration requirement.
- [x] T165 [S2-F15:T165] [US-S2-F15-006][US-S2-F15-009][AC-S2-F15-006-06][AC-S2-F15-009-03] Publish C-owned FinancialOutcomeFeed and FinanceReadinessChangeFeed, their immutable contract records, OutcomeFeedReadRepository and three persistence adapters. Owned Finance files and OutcomeFeedReadRepositoryAdapterTest/ChargeHistorySchemaIT, actual registry links, integration-v1.md. Dependency:T163. Assertions: one committed SQL snapshot, no row locks/writes, stream separation, pagination uses last returned position, empty cursor retention, future cursor/limit rejection, gaps fail securely, owner/correction metadata retained and D response minimizes fields. One actual unit RED followed by GREEN; three local unit methods pass. New PostgreSQL read tests and architecture/SpotBugs verification pending. A/D consumption and workflow delivery remain upstream-owned.
- [x] T166 [S2-F15:T166] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-07] Implement complete source row reporting and immutable ReadingImport value. Owner files: MeterReadingCsvParser.java, ReadingImportValidation.java, ReadingImport.java and ReadingImportReportTest/ReadingImportTest. Dependencies:T155,T160. Assert invalid final row keeps complete VALID/DUPLICATE/EXCEPTION diagnostics while ready=false and uniqueReadings stays empty; reports contiguous, source immutable, acceptance preserves actual actor/time and rejects stale/unresolved inputs. Actual1-case RED from missing report, then all13 targeted unit cases PASS. Independent full-source semantic command validation remains unfinished.
- [x] T167 [S2-F15:T167] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-07] Add ImportReadRepository/ImportWriteRepository and adapters, canonical import linkage and append-only012-finance-import-history.xml. Owner files: corresponding Finance ports/adapters, ReadingWriteRepository.java/adapter, FinanceSchemaFixtureSupport.java, ImportRepositoryIT.java, feature design/evidence/registry. Dependencies:T166,T160. Assert source digest matches retained evidence, changed resubmission preserves parent, exception/accepted source reports resist mutation, CAS acceptance records acceptor, canonical rows/history/acceptance roll back together, and upgrade retains unknown legacy acceptor without backfilling an invented actor. Compile PASS; PostgreSQL pending. Repositories require the caller's authorized complete command transaction and prior semantic validation.
- [x] T168 [S2-F15:T168] [US-S2-F15-002][AC-S2-F15-002-01][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-04][AC-S2-F15-002-05][AC-S2-F15-002-06] Implement ReadingBatchPolicy against explicit authoritative snapshot facts, with ReadingBatchPolicyTest. Owner files: finance/domain/ReadingBatchPolicy.java and its domain test, registered symbols/methods. Dependencies:T166,T148,T156. Assert all-row withholding, existing/file duplicates, canonical conflict, temporal assignment cardinalities, known history coverage, evidence, unit/precision/future/value boundaries, actual old-final cutoff, ordinary out-of-sequence review and exact matched rollover proof. Six policy scenarios derive from the cited import ACs; actual5-case RED from the temporary unimplemented method then targeted GREEN. Concrete snapshot loading/structured evidence decoding/coordinator remain C-owned work.
- [x] T169 [S2-F15:T169] [US-S2-F15-002][US-S2-F15-005][AC-S2-F15-002-06][AC-S2-F15-005-02] Correct full-cycle consumption when documented closing register exceeds opening. Owner files: MeterReadingPolicy.java, MeterReadingPolicyTest.java, RoomUtilityChargeTest.java and feature review/evidence/registry. Dependencies:T148,T157. Source: BIL §2.1 step5, review finding F15-IMP-ROL-01. Repro opening10/closing20/limit100/verified one cycle: actual RED expected110/actual10, then GREEN. Test normal room-charge entry with opening1/closing2/limit10 charges11 at rate1. Keep ordinary no-rollover difference unchanged. Actual15 targeted policy/room methods PASS; full local and CI evidence pending.

- [x] T170 [S2-F15:T170] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-05][AC-S2-F15-002-06] Implement guarded Finance ReadingSnapshotReadRepository and exact RolloverEvidenceDecoder v1, shared lexical rules, reused assignment read indexes and real tests. Owner files: corresponding Finance sources, ReadingSnapshotRepositoryIT, ReadingSnapshotReadRepositoryAdapterTest, RolloverEvidenceDecoderTest, MeterReadingCsvParserTest, contracts/rollover-evidence-v1.md and registry. Dependencies:T168,T167,T158. TECHNICAL basis: the private structured encoding and chunk/cursor limits realize BIL section2.1 steps2–6 and the selected evidence contract, without inventing a business rule. Assert strict purpose/schema/precision/one-cycle evidence, actual neighboring/latest observations, known empty history vs failed producer, retained bytes/digest agreement, serialized concurrent predecessor and mandatory caller write transaction. Actual decoder2-case RED then GREEN; PostgreSQL snapshot proof PASS: run48441513845/artifact16352981055 at285a459; all761 tests and all gates pass. Complete import coordinator, request-id replay and integrated A authorization remain separate work.

- [x] T171 [S2-F15:T171] [US-S2-F15-006][AC-S2-F15-006-05] Implement owned request replay persistence with RequestWriteRepository, FinanceRequest, adapter, append-only Finance013 and corresponding RequestWriteRepositoryAdapterTest/RequestRepositoryIT, contracts/request-replay.md and registry. Dependency:T152, existing Finance000 request key and global request lock tier. TECHNICAL basis: http-api.md idempotency contract and BIL section2.3 recovery. Assert mandatory caller write transaction; actor/operation/resource/request scope; same payload returns the original object; changed payload conflicts; failed/missing completion cannot commit a claim or effect; response and metadata immutable; real concurrent duplicate and legacy completed-response upgrade. Actual2 unit RED failures before implementation, then GREEN; formatted367-unit/architecture and zero-finding SpotBugs PASS; actual PostgreSQL PASS in run48443265428/artifact16354130375 atc1aecdd, all766 tests and all gates green. Command-specific canonical payload builders and A-protected HTTP integration remain separate.

- [x] T172 [S2-F15:T172] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-04][AC-S2-F15-002-07] Implement internal complete CSV staging/acceptance coordinator and immutable acceptance-time canonical mapping. Owner files: ReadingImportProcessor, ReadingImportAcceptance, ImportAcceptanceWriteRepository/adapter, Finance014/fixture, ReadingImportProcessorTest/IT, contracts/csv-import-processing.md and corresponding registry/evidence. Dependencies:T170,T167,T160; future entry handler also requires early T171 claim and actual A authorization. TECHNICAL basis: BIL section2.1 and the immutable staged report versus fresh duplicate counterexample in the feature contract. Assert source integrity, mandatory caller write transaction, all-row semantic revalidation under meter guards, post-wait source revision check, first canonical provenance, actual accepted duplicate classification, whole-source rollback/retry and concurrent imports. Actual2-case RED (1failure/1error), then unit GREEN; formatted369-unit/architecture and zero-finding SpotBugs PASS; actual four PostgreSQL methods PASS in run48448596178/artifact16356247042 at5c8b4fd, all772 tests/all gates green. This internal CSV slice does not complete manual JSON/correction or protected HTTP/replay integration.

- [x] T173 [S2-F15:T173] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-04][AC-S2-F15-002-07] Implement whole manual JSON source validation and internal stageManual/accept integration, preserving CSV behavior through shared row/report validation. Owner files: ManualReadingSourceValidation, MeterReadingCsvParser, ReadingImportValidation, ReadingImportProcessor, their actual tests, contracts/manual-source-v1.md and registry/evidence. Dependencies:T172. TECHNICAL basis: selected Q05/Q06/Q07, BIL section2.1 and the whole-source/manual-subset contract; exact retained array encoding is a documented technical choice, not a new BR. Assert1..500 rows, closed string fields/strict JSON, same decimal/offset/unit rules, full ordered typed-source match, no valid subset bypass from CSV or JSON, complete bad-row/conflict diagnostics, actual500-row PostgreSQL canonical dedup/mapping/actor. Actual3-method RED before implementation, followed by targeted JSON/CSV tests GREEN; formatted372-unit/architecture and zero-finding SpotBugs PASS; actual500-row PostgreSQL scenario PASS in run48451640157/artifact16356757626 atade307b, all776 tests/all gates green. Root request orchestration and A-protected HTTP remain separate.

- [x] T174 [S2-F15:T174] [US-S2-F15-002][AC-S2-F15-002-02][AC-S2-F15-002-03][AC-S2-F15-002-07] Integrate actual request replay with complete CSV/manual staging and acceptance. Owner files: ReadingImportRequestIdentity, ReadingImportCommands, their unit tests, added ReadingImportProcessorIT methods, contracts/import-command-replay-v1.md and registry/evidence. Dependencies:T171,T173. TECHNICAL basis: selected http-api.md idempotency contract and BIL section2.1 retained/atomic source acceptance; canonical encoding/private namespace is a documented technical choice. Assert key/field binding, decimal equivalence, mode/source/parent/revision mismatch, original staging/acceptance snapshot after lost response, no second effect, malformed cache and missing/read-only transaction failure, actual rollback of request/parent/canonical/history/mapping, concurrent retry. Actual4-case RED before implementation, then6 targeted unit methods GREEN; formatted378-unit/architecture and zero-finding SpotBugs PASS; three new PostgreSQL command cases PASS in run48454836181/artifact16359291497 at2929609; all785 tests/all gates green. Caller still needs actual fresh A authorization before the early claim; no new HTTP/auth adapter.

- [x] T175 [S2-F15:T175] [US-S2-F15-006][US-S2-F15-008][AC-S2-F15-006-03][AC-S2-F15-008-01][AC-S2-F15-008-02][AC-S2-F15-008-03][AC-S2-F15-008-04][AC-S2-F15-008-05][BR-S2-PAY-02] Implement persisted PostedBalanceQuery v1 producer and immutable student-month identity support. Owned files: Finance contract Balance*/InvoiceKey/Known* and PostedBalanceQuery, PostedBalanceReadRepository, its query/read adapters and SQL, Finance015/fixture, PostedBalanceQueryAdapterTest/PostedBalanceReadRepositoryAdapterTest/PostedBalanceQueryIT, contracts/posted-balance-v1.md and registry/evidence. Dependencies:T162,T163,T165. TECHNICAL basis: p08-selected-1 integration-v1.md posted query and explicit diagnostics/cursor constraints; F15-IMP-BAL-01 protects immutable original ownership. Assert one lock-free committed snapshot, inclusive posting/revision cuts independent of service month, whole-filter totals, no cross-invoice credit offset, strict empty scope, unsigned stable pagination, reminder boundaries, missing/inconsistent source fails without zero, concurrency visibility and identity immutability. Four actual unit RED cases preceded implementation; formatted382-unit/architecture and zero-finding SpotBugs PASS; all six PostgreSQL methods PASS in run48461454025/artifact16360814396 at7043e14; all799 cases and all gates green. Real A purpose/row authorization, F16 receipt posting and D final-charge clearance remain separately blocked integrations, never default adapters.

- [x] T176 [S2-F15:T176] [US-S2-F15-002][AC-S2-F15-002-08] Implement immutable SourceCorrection metadata and focused read/write repositories, preserving existing schema. Owned files: SourceCorrection, SourceCorrectionReadRepository/SourceCorrectionWriteRepository and adapters, SourceCorrectionWriteRepositoryAdapterTest/SourceCorrectionRepositoryIT, contracts/source-correction-origin.md and registry/evidence. Dependencies:T152,T166, existing Finance000/002 origin/evidence keys and immutable trigger. TECHNICAL basis: data-model.md finance_source_correction and engineering-resolutions.md Q14; metadata does not itself modify any real source/charge. Assert mandatory write caller transaction, exact retained origin, existing correction-purpose evidence no later than recording, rollback, immutable UPDATE/DELETE rejection and concurrent natural-origin dedup without rewrite. Actual one-method behavioral RED before implementation, followed by targeted GREEN; formatted383-unit/architecture and zero-finding SpotBugs PASS; all three PostgreSQL scenarios PASS in run48461454025/artifact16360814396 at7043e14; all799 cases and all gates green. Source-specific correction validation and charge fanout remain unfinished C work; no new shared contract or production fake.

- [ ] T177 [S2-F15:T177] [US-S2-F15-003][AC-S2-F15-003-01][AC-S2-F15-003-02] Implement future tariff amendment/cancellation domain transition. Owner files: UtilityTariff.java, UtilityTariffTest.java, contracts/tariff-amendment.md and registry/evidence. Dependency:T156; TECHNICAL basis: engineering-resolutions.md Q13, immutable effective assignment/month schedule and BIL section2.2/BIL-Q03. Assert stable identity/month, new revision, explicit zero vs cancellation, previous-rate fallback, stale/used/effective/cancelled/invalid transition rejection, Vietnam midnight boundary and revision overflow. Two behavioral RED scenarios preceded implementation; formatted386-unit/architecture and zero-finding SpotBugs PASS; actual CI proof pending. This is the domain transition, not whole tariff workflow: real protected-basis loading, locks/CAS, reasoned immutable origin/history, request replay and authenticated entry remain separate C work and actual A integration.

- [ ] T178 [S2-F15:T178] [US-S2-F15-003][AC-S2-F15-003-01][AC-S2-F15-003-02] Implement owned tariff revision read and atomic amendment persistence. Owner files: TariffReadRepository/TariffWriteRepository, their adapters, TariffAmendmentWriteRepositoryAdapterTest and two MeterAssignmentRepositoryIT methods, contracts/tariff-amendment.md and registry/evidence. Dependencies:T177,T176,T158. TECHNICAL basis: data-model.md finance_tariff_revision plus engineering-resolutions.md Q13/Q14. Assert mandatory write transaction, exact retained TARIFF origin binding, CAS current identity/revision/price, immutable append/rollback, zero-vs-NULL cancellation, previous-rate fallback and concurrent stale rejection. One actual unit RED preceded implementation; formatted387-unit/architecture and zero-finding SpotBugs PASS; two new real PostgreSQL scenarios compile, runtime evidence pending. Repository is not a completed command: protected-basis loading, clock policy, guards/authorization, request replay and publication remain caller work; no client authority, fake adapter or foreign table query.
