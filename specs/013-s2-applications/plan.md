# Implementation Plan: S2-F13 accommodation applications, ranking and appeals

**Branch**: `docs/s2-f13-r2` (plan revision for contract r2); code on `feat/s2-applications` (F13-OW-06) · **Date**: 2026-12-06 · **Spec**: [spec.md](spec.md)
**Status:** DRAFT. The spec is not accepted (Q1), so this plan does not authorize implementation. It covers the 27 `draft` ACs and shows where the 23 `blocked` ACs attach once their owners deliver.

## Summary

A new backend module `application` holds intakes, applications, reviews, appeals and the shared ranked queue. Staff and students use HTTP endpoints ([contracts/http-api.md](contracts/http-api.md)). 2.05 uses a Java contract ([contracts/allocation-queue.md](contracts/allocation-queue.md)) to read the queue and claim a candidate inside its own transaction. 2.08 reads outcomes and audit entries as set out in [contracts/notification-producer.md](contracts/notification-producer.md). Student eligibility and profile files come from A's contracts.

## Technical Context

- **Language/Version**: Java 21, Spring Boot 4 (existing)
- **Storage**: PostgreSQL, Liquibase changesets in `db/changelog/application/` ([data-model.md](data-model.md))
- **Testing**: JUnit 5; unit tests for domain rules; PostgreSQL Testcontainers integration tests; concurrent tests with two threads behind a latch (ERD v1 §11 proof obligations); HTTP security tests (CSRF, 401, 403, foreign records); ArchUnit; `OpenApiContentIT`
- **Constraints**: READ COMMITTED; every guarding check is a fresh query after locks; global lock order L-2 with the `student` tier (DR-39, L-17; contract r2 §5); injected `Clock`, zone `Asia/Ho_Chi_Minh`
- **Scale**: one dormitory, intakes of a few thousand applications; the queue is one indexed ordered query

## Constitution Check

| Principle / gate | Status |
| --- | --- |
| I Source provenance | PASS for the plan: every AC cites literal locators (157 checked). Gaps are OPEN items, none filled |
| II Design-diagram skepticism | PASS: G2 OPEN for S0 to S2, design direction for S3 to S6; no further diagram audit (`backend/docs/reviews/sprint2/14-approval-record-s2-f13.md` AR-1, AR-8) |
| III Security and least privilege | PASS by design: operation check first, own-record filter, 404 for foreign records, CSRF unchanged, no profile data in the queue contract |
| IV Modular monolith | PASS by design: module `application` (L-10), contracts only across modules, consumer-declared probe (L-7), layout per `architecture.md` |
| V Data integrity and temporality | PASS by design: append-only changesets, one change each, Hibernate validate; instants UTC, dates in business zone |
| VI HTTP and contracts | PASS for S1 to S4: student and staff DTOs frozen by the frontend lead (2026-12-19, 2026-12-20, [approval-record.md](approval-record.md)). OPEN for the S5 queue DTOs (T075) and for the contract header until the lead marks the routes agreed |
| VII Quality | Required tests listed below; concurrency proofs for 002-07, 004-07, 007-03 |
| VIII Scope control | PASS: no frontend, no room logic, no notification delivery |
| IX Traceability | PASS for the checker: Sprint 2 IDs accepted on `main` (#45). The delta is applied with the code (tasks T003) |
| X Frontend | Not in scope; HTTP handoff only |
| G1 Sources | PASS: Sprint 2 sources registered and locked on `main` (#43) |
| G2 Design gate | OPEN for S0 to S2, design direction for S3 to S6 (14 AR-1) |
| G3 Registry validates | PASS for S0 to S4 (`trace.py validate --strict`) |
| G4 Spec accepted | PASS for all 55 ACs (PO-F13-01, PO-F13-06, PO-F13-08); see the gate table in [spec.md](spec.md) |
| G5 Plan, checklist, tasks, analyze | PASS for S3 to S7 ([approval-record.md](approval-record.md)); S8 waits for the reviewer on its PR |
| G6 Schema re-check | OPEN for the six tables (14 AR-2); the EXCLUDE constraint waits for the `btree_gist` changeset (14 AR-4) |
| G7 to G9 | S1 to S4 on `main` with `./mvnw verify` green in CI and a human review per PR; S5 and S6 not started |

## Project Structure

```text
backend/src/main/java/vn/edu/hust/dmhust/modules/application/
├── contract/            AllocationQueue, AllocationClaim (+ records)
├── api/                 IntakeController, ApplicationController, AllocationQueueController,
│                        AppealController, MeIntakeController, MeApplicationController
│   ├── request/
│   └── response/
├── application/
│   ├── intake/          ManageIntakeHandler, ReadIntakeHandler, IntakeResult
│   ├── application/     ManageApplicationHandler, ReadApplicationHandler, ...Result
│   ├── appeal/          ManageAppealHandler, ReadAppealHandler, AppealResult
│   ├── allocationqueue/ ReadAllocationQueueHandler, ManageAllocationClaimHandler (implements the contract)
│   └── port/read/       IntakeReadRepository, ApplicationReadRepository, ... + *Row records
├── domain/              Intake, Application, ReviewDecision, Appeal, QueueOrder, AppealDeadline
│   └── repository/write/ IntakeWriteRepository, ApplicationWriteRepository, AppealWriteRepository
└── infrastructure/persistence/{entity,jpa,adapter}/

backend/src/main/resources/db/changelog/application/   001-intake.xml, 002-application.xml, ...
backend/src/test/java/vn/edu/hust/dmhust/modules/application/  unit, IT, race and HTTP tests
```

Shared files touched only through the lead: `identity.contract.Operation` and `RolePermissions` (one change for B, C and D, L-4), `db.changelog-master.xml` (`application/` before `accommodation/`, L-10), `docs/traceability/registry.json`, and the per-student advisory lock helper, D's `platform.persistence.lock.TransactionKeyLock` (C-14, design accepted at L-15 in `05-approval-record-s2-f14.md`).

## Transactions and locks

| Command | Locks, in order | Checks after locking |
| --- | --- | --- |
| Publish intake | `intake` FOR UPDATE | Unpublished; required fields; `version` |
| Submit | `readLocked` (C-01) → per-student key | Intake published and open; eligibility (C-01, under the share locks); dates inside intake; no active application in intake (the cross-intake overlap check is dropped, AR-F13-10); no overlapping assignment (`AssignmentOverlapProbe`, implemented by D); no pending appeal for the intake |
| Edit | `readLocked` (C-01) → `intake` FOR SHARE → `application` FOR UPDATE → per-student key | Own; window open; not allocated; `revision`; same checks as submit excluding itself |
| Withdraw | `application` FOR UPDATE | Own; active; not allocated; `revision` |
| Approve / reject | approve: `readLocked` (C-01) → `application` FOR UPDATE; reject: `application` FOR UPDATE | Status SUBMITTED or UNDER_REVIEW; `revision`; STUDYING for approval (C-01) |
| File appeal | `application` FOR UPDATE | Own; REJECTED; latest review is the rejection; before `appeal_open_until`; no appeal for it |
| Decide appeal | `application` FOR UPDATE → appeal FOR UPDATE. On uphold, `StudentEligibility.readLocked` first (F13-BA-06); this changes the table of 14 AR-6 and goes to the architect with S4 | Appeal PENDING; on uphold, student STUDYING (008-07), new review row; queue entry only while allocation is open |
| Claim (D's transaction) | `application` FOR UPDATE, after D's `readLocked` | Contract r2 §3 (clock read after the lock; Active account and STUDYING through `read`) |

The per-student key is a platform advisory transaction lock on a namespace and the student UUID, shared with D and placed after `room` in the global order L-2 (B-3). It is D's `platform.persistence.lock.TransactionKeyLock` (C-14, design accepted at L-15 in `05-approval-record-s2-f14.md`). The claim reads the `Clock` after its lock (B-2) and also refuses an Inactive account (B-6, BA-5).

## Delivery slices

| Slice | Contents | Depends on | Can merge before A and D deliver? |
| --- | --- | --- | --- |
| S0 | Changesets, entities, operations in the catalog | Q1; L-4 catalog change by the lead and A; architect's G6 | Yes, after the architect approves the model |
| S1 | Intake: create, edit, publish, fixed policy, window, student list (US-001) | S0 | Yes |
| S2 | Domain rules without other modules: queue order, appeal deadline, stay range, state machine (unit tests) | S0 | Yes |
| S3 | Submission, edit, withdraw, own reads (US-002 to US-004). **Merged 2026-12-19 (#139)** | S1, **C-01 implemented by A**, C-03 by D for 002-06 | **No.** Submission cannot run without an eligibility bean, and no production fake is allowed. 002-06 can follow later only if D's contract arrives after S3 |
| S4 | Review and appeal decisions (US-005, US-008). **Coded 2026-12-20 (`feat/s2-applications-s4`)** | S3; C-02 for evidence ACs | Partly: decisions with points entered by staff; evidence references wait for A |
| S5 | Queue read, claim and probe interfaces (US-006, US-007) | S3, S4; D and the lead agree contract r2 | Interfaces merged with S0. **Coded 2026-12-27** in three PRs: queue read (#194), claim, ranking history |
| S6 | Outcomes for 2.08 (009-04). **Coded 2026-12-27** in two PRs: audit context and scope, outcome feed | Pull cursor feed (L-8); shapes agreed with A (2.08) | No |
| S7 | Profile evidence: files behind claims and points, staff file routes (002-08, 005-01, 005-03, 005-05, 008-05). **Coded 2026-12-28 (`feat/s2-applications-s7-*`)** | S4; C-02 | Yes |
| S8 | Review again after a profile file changes (005-04); files with an appeal (008-02). **Coded 2026-12-28 (`feat/s2-applications-s8-*`)** | S7; C-02 change notice; G6 of `application_appeal_file` | Yes |

**Critical path:** the PO's acceptance (Q1) and the architect's G2 and G6. A's eligibility contract (C-01) is agreed and on `main` (#47), so S3 also needs D's `TransactionKeyLock` (C-14) and `AssignmentOverlapProbe` implementation.

## Test plan

- **Unit:** `QueueOrder` (score, time, reference; equal scores; equal times), `AppealDeadline` (24 Nov 07:00 → open until 2 Dec 00:00 Vietnam time; month and year ends), stay-range and inclusive-overlap arithmetic (30 June / 1 July), state transitions.
- **Integration (PostgreSQL):** every AC scenario through handlers; partial unique index; changesets from empty and from the Sprint 1 schema.
- **Concurrency:** two simultaneous submissions (002-07); edit versus review and versus claim (004-07); two claims (007-03); claim followed by rollback (007-04).
- **HTTP security:** every staff endpoint refused for System Administrator, Housing Manager, Finance and Maintenance without Accommodation Staff; student endpoints refused for staff; foreign record → 404; unsafe methods without CSRF → 403.
- **Contract tests:** the rows of contract r2 §7, run with D's test-scope double until D merges (reported NOT RUN for real cross-feature evidence).

## Complexity Tracking

| Item | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| `queue_calculation` history table | BR-S2-APP-01 requires reproducible results | Recomputing from current rows cannot show a past order after later edits |
| Shared per-student lock with D | Overlap rules span B's applications and D's assignments | Separate locks let two transactions each miss the other's insert |
