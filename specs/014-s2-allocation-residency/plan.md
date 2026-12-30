# Implementation Plan: S2-F14 room allocation and residency lifecycle (backend)

**Branch** `docs/s2-f05-spec` (plan); code later on a `feat/` branch per slice · **Date** 2026-12-05, updated 2026-12-09 ([DEC6]) and 2026-12-14 (P00 continuation for S2 and S3) · **Spec** [spec.md](spec.md) revision 9
**Status:** REVIEWED. The architect passed G2 on this plan's design ([DEC5] AR-1). Every review that slice S1 needs is recorded in [DEC5]: the PO's acceptance of its six ACs (PO-1), G6 for `cancellation_request` (AR-1), the freeze of S-1 to S-4 (L-14), and the lead's acceptance of C-14 and C-17 (L-15). These answers were relayed and carry no name. **S1 may be implemented once G5 is complete** (`tasks.md` and the analyze report). Every other slice still needs the rows of [section 10](#10-freeze-and-review-before-code) that are marked open.

**Artifacts:**

- [research.md](research.md)
- [data-model.md](data-model.md)
- [contracts/http-api.md](contracts/http-api.md) and [contracts/accommodation-api.yaml](contracts/accommodation-api.yaml)
- [contracts/dependency-contracts.md](contracts/dependency-contracts.md)
- [quickstart.md](quickstart.md)
- [design-gate.md](design-gate.md)
- [design-review.md](design-review.md) r8

## Summary

The existing `accommodation` module gains the 2.05 workflow:

- **Allocation:** immediate, ranked allocation from B's queue.
- **Residency events:** check-in (including continuation), transfer, checkout, staff and student-requested cancellation.
- **Records:** history kept with corrections and reversals, an administrative clearance separate from departure, and a cursor feed of outcomes.

The Sprint 1 `room_assignment` table is extended, not cloned. The plan adds new contracts in housing (room lock, room labels) and in platform (per-student key, scheduler); [DEC4] L-13 says D writes them and the lead reviews them.

The six ACs that need no blocked producer are now `ready` ([DEC5] PO-1): the student's own cancellation requests and reads (004-01 to 004-03, 008-01, 008-02), with their audit (009-03). The other `draft` ACs are rules of staff commands. Those commands wait for producers (building scope, B's claim, A's eligibility), and the rules ship with them.

## 1 Technical context

| Item | Value |
| --- | --- |
| Language and framework | Java 21, Spring Boot 4, Spring MVC, Spring Data JPA with Hibernate `ddl-auto: validate`, Liquibase, springdoc 3.2.1, Jackson 3 (existing; **no new dependency**) |
| Storage | PostgreSQL 17, one schema, READ COMMITTED; extension `btree_gist` through a `platform/` changeset ([DEC3] L-11) |
| Testing | JUnit 5; unit tests with mocked `PlatformTransactionManager` and `Clock.fixed`; `PostgresIT` (Testcontainers `postgres:17`); MockMvc HTTP tests; two-thread latch races in the style of `Race.run`; ArchUnit (`ArchitectureRulesTest`, `ModuleLayersTest`, `ResourceNamingRulesTest`); `OpenApiContentIT`; contract conformance against [accommodation-api.yaml](contracts/accommodation-api.yaml) |
| Target | The existing backend service (`Dockerfile`, `heroku.yml`); backend only |
| Project type | Modular monolith web service |
| Performance | No source sets a target and none is invented. The design keeps lock sections to the rooms and student involved, the outcome counter last, and queries indexed (data model section 2) |
| Constraints | Global lock order [DEC2] L-2 plus DM-3 (section 5). Fresh checks after locks. Injected `Clock` (UTC) and `BusinessCalendar` (`dms.business-timezone`, default `Asia/Ho_Chi_Minh`). `statement_timeout=30000` and `lock_timeout=5000` on every connection; a lock wait past it is `409 CONCURRENT_RETRY` ([DEC3] L-12; on `main` since PR #69, re-applying #61) |
| Scale | One dormitory; intakes of a few thousand applications (B's plan); assignments of the same order per term |

No NEEDS CLARIFICATION remains in this table. Open questions are tracked as blockers (section 2) or gaps (section 11).

## 2 Scope: planned versus isolated

Counts from spec revision 9: 58 ACs, 6 `ready`, 31 `draft`, 21 `blocked`.

| Group | ACs | Plan depth | Ships in |
| --- | --- | --- | --- |
| **A. Ready, independent** | 004-01, 004-02, 004-03, 008-01, 008-02; 009-03 for these writes ([DEC5] PO-1) | Full: API frozen ([DEC5] L-14), data, locks, tests | S1 |
| **B. Draft, staff commands** | Allocation: 001-06 to 001-11. Arrival and moves: 002-01 to 002-05, 002-07, 002-08, 003-01 to 003-03, 003-05. Cancellations, no-shows and departure: 004-04, 005-01 to 005-03, 006-01, 006-06. Corrections and reversals: 007-01, 007-03 to 007-07, 008-04. Regression: 009-05 | Full rule design and tests. The PO accepts them per slice ([DEC5] PO-1 (2)); built with the host command once its producers exist | S3, S4, S6 |
| **C. Blocked** | The other 21 | Blocker named; attachment point and contract shape only | S3 to S7 when unblocked |

Isolated blocked items and what unblocks them:

| Blocker | Owner | ACs | Unblocks slice |
| --- | --- | --- | --- |
| OPEN-01 B's contract r2: text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); interfaces on `main` (PR #123, 2026-12-18, [DEC9] Q8-B-1); B's implementations on `main` since 2026-12-28 (PR #194 for the queue, PR #195 for the claim) | B | 001-01 to 001-05, 001-12, 004-05 | S3 |
| OPEN-02 building scope (C-04): DELIVERED on `main` by PR #82 (2026-12-12) as `housing.contract.AccommodationScope` (`of`, `lockedOf`); agreed at `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-3 | A | 003-04, 009-02 and every staff endpoint | S2 → S3 to S7 |
| OPEN-03 C's handoff: readiness and feed (decided in [DEC5]). Both are on `main`; FC-3 is resolved | C | 006-02 to 006-05, 006-07, 006-08 | S5 |
| OPEN-04 operations in the catalog (on `main` since PR #69 (2026-12-10, re-applying #61)) | lead, A, PO | 006-05, 009-01 | S2 |
| OPEN-24 operation for resolving a review item | lead, A, PO | 006-08 | S5 |
| OPEN-11 `StudentHome` change (decided, [DEC5] A-3) | A, frontend lead | 008-03 | S7 |
| OPEN-13 eligibility with the locked read (DR-39): DELIVERED on `main` by PR #47 as `student.contract.StudentEligibility` (C-01 r1.1, `readLocked`, `readAllLocked`); agreed at `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1 | A | 001-05, 001-12, 002-06 | S3 |
| OPEN-15 C's billing guard port (decided, [DEC5] C-1). DELIVERED on `main` (PR #62) and agreed as v1; FC-1 (PR #169), FC-2 and FC-5 resolved ([DEC15]) | C, lead | 007-02 | S6 |
| OPEN-23 2.08 contracts: C-15 implemented by A (PR #168); the C-11 feed is delegated to A and waits for the S3 schema | A, D, lead | 009-04, 009-06 | S7 |

## 3 Constitution check

Pre-design and post-design results are the same unless marked.

| Principle or gate | Result |
| --- | --- |
| I Source provenance | PASS for the plan: every AC cites literal locators (generator check: 0 problems). Gaps are OPEN items or section 11, never filled. |
| II Diagram skepticism | PASS: the architect passed G2 on design review r7 ([DEC5] AR-1), which closes DR-07, DR-01, DR-30 and DR-38 and decides DR-39 and DM-10. r8 adds DM-11 (P2, fixed in the data model) and DR-40 (P3); the G6 re-check of S3 covers DM-11. Diagram inspection is in design review section 2; no new diagram affects 2.05. |
| III Security | PASS by design: operation and record scope on every write and sensitive read; 404 for foreign or out-of-scope records; cookie JWT, refresh, CSRF, CORS and session rules unchanged. Staff endpoints wait for A's scope contract; no fake scope. |
| IV Modular monolith | PASS by design. Contracts only across modules, and the graph has no cycle ([dependency-contracts.md](contracts/dependency-contracts.md) section 1). Layout follows `architecture.md`, with JPA in `infrastructure.persistence.entity`. No `modules.auth`, and no `api` package used as an inter-module contract. Changes D makes in housing and platform are under [DEC4] L-13 with lead review. |
| V Data integrity | PASS by design: append-only changesets with one change each; Hibernate validate; FK, UNIQUE, CHECK and exclusion constraints in the database; non-declarative invariants under named locks with concurrency tests; `Clock` and business zone. Constitution §V carries the extended global order since 2.3.0 (2.4.0 adds the `notification` tier), with the `student` and `staff_building_assignment` tiers ([DEC2] L-2; [DEC5] L-17). |
| VI HTTP | PASS for S-1 to S-4, frozen as v1 ([DEC5] L-14). Staff DTOs stay drafts until frozen (section 10). |
| VII Quality | Tests listed in section 9, with real PostgreSQL concurrency proofs. Implementation also needs `tasks.md` and the analyze report, which do not exist yet. |
| VIII Scope | PASS: backend only; no frontend artifact, mock or test; no notification delivery or billing logic. |
| IX Traceability | BLOCKED: `trace.py` accepts S2 IDs on `main` (OPEN-12 delivered, PR #45), but the registry delta cannot be applied until an authorized human locks [DEC2] to [DEC6]. That lock is due before S1 merges ([DEC6] Q-BA-2); otherwise S1 follows the S2-F12 precedent: registry unchanged, NOT TESTED in the PR ([DEC6] Q-LD-6, D's default). `// TRACE:` markers and `@Tag("AC-…")` are planned per test method. |
| X Frontend | Not in scope; HTTP handoff only. |
| G1 Sources | PASS on `main`; the four decision records await a human lock. |
| G2 Design gate | PASS ([DEC5] AR-1 (2); [design-gate.md](design-gate.md)). |
| G3 Registry | NOT TESTED: the delta is not applied. The dry run passes non-strict validation. |
| G4 Spec accepted | PARTIAL: the six ACs of S1 are `ready` ([DEC5] PO-1). |
| G5 Plan, checklist, tasks, analyze | IN PROGRESS: plan and checklist exist; `tasks.md` and the analyze report do not. |
| G6 Schema re-check | PASS for `cancellation_request` ([DEC5] AR-1 (1)); pending for the S3 to S6 groups. |
| G7 to G9 | NOT TESTED: no code. |

## 4 Project structure

### Documentation

```text
specs/014-s2-allocation-residency/
├── spec.md, design-review.md, lead-handoff.md, registry-delta.json, checklists/
├── plan.md, research.md, data-model.md, quickstart.md, design-gate.md   (this plan)
└── contracts/  http-api.md, accommodation-api.yaml, dependency-contracts.md
```

### Source (proposed; `backend/src/main/java/vn/edu/hust/dmhust/`)

```text
modules/accommodation/                     (D; exists with read-only Sprint 1 code)
├── api/                                   new: controllers inject handlers directly
│   ├── MeRoomAssignmentController         S-1, S-2                     (S1)
│   ├── MeCancellationRequestController    S-3, S-4                     (S1)
│   ├── RoomAssignmentController, CancellationRequestController,
│   │   AllocationCandidateController, NoShowReviewController,
│   │   ResidencyEventController, ClearanceController                  (S3 to S6)
│   ├── request/                           one record per body
│   └── response/                          DTOs; never JPA entities
├── contract/                              ResidencyOccupancyQuery  (S7, C-18)
├── application/
│   ├── AccommodationActor                 like HousingActor (research R-13)
│   ├── roomassignment/                    ManageRoomAssignmentHandler (allocate, check-in,
│   │                                      continuation, transfer, checkout, cancel),
│   │                                      ReadRoomAssignmentHandler (exists; extended)
│   ├── cancellationrequest/               ManageCancellationRequestHandler (submit, withdraw,
│   │                                      decide), ReadCancellationRequestHandler
│   ├── residencyevent/                    ManageResidencyEventHandler (correct, reverse),
│   │                                      ReadResidencyEventHandler
│   ├── clearance/                         ManageClearanceHandler (evaluate, feed),
│   │                                      ClearanceJobs, ManageClearanceReviewItemHandler,
│   │                                      ReadClearanceHandler
│   ├── outcome/                           ReadAssignmentOutcomeHandler (feed source)
│   └── port/read/                         *ReadRepository + *Row records, one per file
├── domain/                                pure Java: AccommodationError (409 codes →
│   │                                      DomainException.conflict, as housing's HousingError),
│   │                                      AssignmentStatus (exists), RoomAssignment,
│   │                                      ReservationInterval, ResidenceInterval,
│   │                                      CancellationRequest, ResidencyEvent, ResidencyStay,
│   │                                      Clearance, SkipReason, AllocationRules
│   └── repository/write/                  *WriteRepository
└── infrastructure/
    ├── housing/RoomReservationProbeAdapter          exists (C-12)
    ├── application/AssignmentOverlapProbeAdapter     C-13 (S3)
    ├── (C-6 is read by application/clearance/ClearanceJobs, S5) C-09 is application/billing/ReadResidencyFactsHandler
    ├── student/CurrentRoomProviderAdapter            C-07 (S7, after OPEN-11)
    ├── notification/…                                C-11, C-15 (S7, after OPEN-23)
    └── persistence/{adapter,entity,jpa}/             RoomAssignmentEntity made writable (S3, [DEC6] Q-LD-8)
                                                      (created/apply/toDomain), new entities

modules/housing/contract/                  RoomCapacityLock (C-06), RoomDirectoryQuery (C-17):
                                           written by D, reviewed by the lead ([DEC4] L-13)
platform/persistence/lock/TransactionKeyLock     C-14 (its own platform PR before S1, [DEC6] Q-LD-3)
platform/config/SchedulingConfig                 C-16 (S5)

backend/src/main/resources/db/changelog/accommodation/   002-… (data model section 7)
backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/   unit, IT, race, HTTP, contract
```

**Structure decision.** Use the existing module and the per-resource layout of `backend/docs/architecture.md`. No new module is created for 2.05.

## 5 Ownership, transactions and locks

### Ownership

| Area | Owner | Change made by | Review |
| --- | --- | --- | --- |
| `modules/accommodation/**`, `db/changelog/accommodation/**`, accommodation tests | D | D | Architect (schema), lead (PR) |
| `housing.contract.RoomCapacityLock`, `RoomDirectoryQuery` and their housing implementations | Housing (no named owner) | D ([DEC4] L-13) | Lead; architect for the lock |
| `platform.persistence.lock`, `platform.config.SchedulingConfig` | Platform | D or B ([DEC4] L-13) | Lead |
| `identity.contract.Operation`, `OperationPermissions` | Lead and A | Lead and A ([DEC2] L-4) | PO |
| `db.changelog-master.xml`, `platform/` `btree_gist` changeset | Lead | Lead ([DEC3] L-10, L-11) | — |
| Constitution §V order | Owner | Lead drafts (R-01) | Repository owner |
| B's, C's and A's contracts | B, C, A | Each owner | D as consumer, lead |

The module dependency graph, and the rule for who declares which interface, are in [dependency-contracts.md](contracts/dependency-contracts.md) section 1.

### Transactions

- **Commands:** one `TransactionTemplate` transaction per command, as in `ManageRoomHandler`. The actor check runs before it.
- **Refusals:** `AuditedOperations.run` writes the `REJECTED` audit after the rollback (001-10, 009-03).
- **Reads:** `@Transactional(readOnly = true, isolation = REPEATABLE_READ)`.
- **Clearance evaluation:** never inside the checkout transaction. Checkout commits a PENDING clearance; evaluation runs later in its own transaction, by a job only (the feed poll or the sweep of PENDING clearances); a read never evaluates (S5-D4). A finance failure therefore never blocks a departure (006-06, SC-006).

### Lock order per command

Global order, accepted by [DEC5] L-17 and written in constitution §V (2.3.0): `role` → `user_account` → `student` (DR-39) → `staff_building_assignment` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (ascending id) → per-student key → D's rows → C's finance tiers → publication fence → `assignment_outcome_sequence`.

**Building scope in staff writes** (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-3, which D agreed): every staff command reads the actor's scope with `AccommodationScope.of` for the request, then rechecks it in its transaction with `AccommodationScope.lockedOf(actor)`, at tier `staff_building_assignment`. That is after `StudentEligibility.readLocked` when the command needs it, and before `application`, `building` and every later tier. A scope removed while the command runs therefore either waits for it or makes it fail. The rows below list only the other locks.

Each listed lock is taken in this order, and every check is a fresh query after the last lock.

| Command | Locks, in order | Checks after the locks | Writes (one transaction) | Slice |
| --- | --- | --- | --- | --- |
| Submit request (S-3) | per-student key (caller) | Own assignment; status ALLOCATED; no PENDING request | `cancellation_request`, audit | S1 |
| Withdraw request (S-4) | per-student key → request `FOR UPDATE` | Own request; status PENDING | Request WITHDRAWN, audit | S1 |
| Allocate | eligibility rows (`user_account`, `student` `FOR SHARE`, DR-39) → actor's scope (`staff_building_assignment` `FOR SHARE`, `lockedOf`) → B's claim (`application`) → `RoomCapacityLock`: buildings, types (share), room (update) → per-student key | Queue order and skips; room Available, type Active; capacity in every interval; no overlap; account Active; cutoff with the clock read after the locks | Assignment, skips, `residency_event`, audit, outcome | S3 |
| Check-in | room tiers → key → requests of the assignment | ALLOCATED; inside the reservation; no PENDING request; room Available; overstay conflict; repeat check | Assignment, stay, event, audit, outcome | S4 |
| Continuation check-in | both rooms' tiers → key | Previous assignment CHECKED_IN; same instant | Two assignments, events, audit, outcome | S4 |
| Transfer | both rooms' tiers → key | CHECKED_IN; target valid; capacity from t; revised end not later and not before the date of t | Close and create, linked events, audit, outcome | S4 |
| Approve request | room tiers → key → request | Request PENDING; assignment ALLOCATED | Request, assignment CANCELLED, event, audit, one outcome | S4 |
| Reject request | key → request | Request PENDING | Request, audit, outcome | S4 |
| Staff cancellation | room tiers → key → requests | ALLOCATED; no PENDING request | Assignment, event, audit, outcome | S4 |
| Checkout | room tiers → key → stay | CHECKED_IN; effective time not in the future | Assignment, stay, PENDING clearance, event, audit, outcome | S4 |
| Clearance evaluation | account and student (A's locked read) → key → stays → clearances → C's guard → C's reference and `evaluate` | Clearance PENDING or FINAL; C's result | Clearance or review item, audit | S5 |
| Correction or reversal | every affected room's tiers → key → stay → events | Latest event (DR-38); capacity; overlap | Events, assignments, audit, outcome | S6 |
| Housing status change (existing) | building (share) → room (update) → probe reads | Unchanged | Unchanged | — |
| B's submit (B) | key → C-13 probe reads | B's rules | B's rows | B |

Every residency write (check-in, continuation, transfer, checkout, correction and reversal) also takes C's billing guard through C's port, after D's rows ([DEC5] C-1). C's issuance reads D's facts without row locks once it holds the guard (DR-21). The room lock serializes D's capacity writes with housing's status and type changes (DR-07). The per-student key serializes all writes for one student across B and D. The exclusion constraint is the second guard.

### Failure behavior

| Failure | Result |
| --- | --- |
| Business rule fails after the locks | `409` code; full rollback; `REJECTED` audit after the rollback |
| Producer unavailable (eligibility, room facts) | `409 ALLOCATION_HELD`; nothing written; the candidate keeps their position (P-04) |
| B's claim refuses | D code ([research R-14](research.md#r-14-error-mapping-of-other-modules-failures)); D's transaction rolls back, which restores the application |
| Constraint violation (exclusion, unique) | Mapped by a constraint translator, as `HousingConstraintTranslator` does, to `STUDENT_ASSIGNMENT_OVERLAP` or `CANCELLATION_REQUEST_PENDING` |
| Lock or statement timeout, deadlock (40P01) | The shared contention code once L-12 is delivered; full rollback. The fixed global order should prevent deadlocks, and the race tests check for them |
| Audit or outcome insert fails | The whole command rolls back; there is never a write without its audit and outcome |
| C unavailable during evaluation | Clearance stays PENDING; retried at the next poll |
| Poller crashes between event and checkpoint | The event is replayed, and its effect is idempotent |

## 6 How existing paths participate

| Existing path | Participation | Proof |
| --- | --- | --- |
| `housing.application.room.ManageRoomHandler.changeStatus` → `RoomReservationProbe` → `ReadRoomAssignmentHandler` (`RoomAssignmentJpaRepository.blocksInactive`) | Unchanged contract. Rows now come from D's commands. The `REVERSED` state ([DEC5] DM-10) must not block | 009-05 re-runs AC-S1-F04-008-02, 008-10 and 008-11 with command-written rows; a race between allocation and the status change |
| `student.application.home.ReadHomeHandler` (`ObjectProvider<CurrentRoomProvider>`) | No provider bean until OPEN-11: D's adapter is off by default (T140) | The existing home tests stay green; `CurrentRoomProviderAdapterIT` proves the adapter |
| `occupancy` read port (`OccupancyReadRepository`) | Gains a live adapter over C-18; the synthetic one stays profile-gated and opt-in. A report runs in one `REPEATABLE READ` snapshot | S7 (C-18): `LiveOccupancyIT`; the S1-F05 tests stay green |
| `platform.audit.AuditRecorder`, `AuditedOperations` | Reused for every write and refusal | 009-03 test per command |
| `platform.web` envelopes, `PageQuery`, `GlobalExceptionHandler` | Reused | HTTP tests |
| Security (`PlatformSecurityConfig`, `IdentitySecurityConfig`, cookies, CSRF) | Unchanged; new routes under `/api` | 401, 403 and `CSRF_INVALID` tests per route |
| `identity.contract.Permissions`, `IdentityQueries` | Used through `AccommodationActor` | 009-01 tests once L-4 is delivered |
| `OpenApiContentIT.IMPLEMENTED_OPERATIONS` | Each shipped route is added | Existing test |

## 7 API

The handoff is in [contracts/http-api.md](contracts/http-api.md) and [contracts/accommodation-api.yaml](contracts/accommodation-api.yaml). It covers method and path, request and response, permission and row scope, errors, cookie and CSRF, pagination with whitelisted sort keys and the `id` tie-breaker, examples, and version notes.

S-1 to S-4 are frozen as v1 ([DEC5] L-14). Staff endpoints are shapes for producer agreement only.

## 8 Delivery slices

Merge rule: a slice merges only when every AC it claims is complete, with tests, and its producers are real. There are no stub endpoints, no production fakes and no partial commands.

| Slice | Contents | Entry criteria (all needed) | Can merge before others? |
| --- | --- | --- | --- |
| **P0** Platform lock ([DEC6] Q-LD-3) | `TransactionKeyLock` (C-14) and its PostgreSQL tests, in its own PR reviewed by the lead. B calls it too ([DEC6] Q-B-1) | Met: design accepted ([DEC5] L-15) | Yes: first, so that B can use it |
| **S1** Student requests and reads | `cancellation_request`; `RoomDirectoryQuery`; S-1 to S-4; audit with `AuditContext` (domain `RESIDENCY`), rebased on PR #59 before merge ([DEC6] Q-LD-4, Q-A-1) (004-01 to 004-03, 008-01, 008-02; 009-03 for these writes, staying `in_progress`, [DEC6] Q-BA-3). Builds on P0. Writable `RoomAssignmentEntity` moves to S3 ([DEC6] Q-LD-8) | **Met** ([DEC5] PO-1, AR-1 (1), L-14, L-15), except G5: `tasks.md` and the analyze report | Yes: it merges as soon as it is complete ([DEC5] L-16) |
| **S2** Catalog and scope (others) | L-4 operations; A's `AccommodationScope` | Lead, A, PO | Delivered by others; D adds nothing |
| **S3** Allocation | 001-01 to 001-12; outcome recording; C-13 | OPEN-01 with B merged (text approved, [DEC9] Q8-LD-1; interfaces on `main`, PR #123; B's implementations on `main` since 2026-12-28 (PR #194 for the queue, PR #195 for the claim)); OPEN-13 with the locked read (DR-39, delivered); S2; PO acceptance of the ACs (done, [DEC9] Q8-BA-1); G6 re-check of the S3 schema, with DM-11, in a schema-only PR before any code ([DEC9] Q8-LD-2); the frontend lead's review of the S3 HTTP shapes (Q8-FE-1); G5 through its own tasks and analysis PR (Q8-LD-3); L-10 and L-11 delivered | After S1 and S2 |
| **S4** Arrival, moves, departure, cancellations | 002-01 to 002-08, 003-*, 004-04, 004-05, 005-*, 006-01, 006-02, 006-06, 009-05 | S3 (data comes from allocations); OPEN-04; PO acceptance; C's billing guard port for residency writes ([DEC5] C-1) | After S3 |
| **S5** Clearance | 006-03 to 006-05, 006-07, 006-08; scheduler and poller | OPEN-03 and C's feed delivered; OPEN-24; G6 re-check | After S4 |
| **S6** Corrections and reversals | 007-01 to 007-07, 008-04; HTTP v1.1 with `REVERSED` (DR-40) | OPEN-15 delivered; G6 re-check; the frontend lead reviews v1.1 | After S4 |
| **S7** Consumers | 009-04 (read side), 009-06, 008-03, occupancy switch (C-18) with the housing inventory contract D writes ([DEC5] L-17), billing facts (C-09) | OPEN-23, OPEN-11, OPEN-15 | Each part independently |

S3, S4 and S6 are on `main` since 2026-12-27 (PRs #172 to #174). S4 was written on D's defaults ([record 24](../../backend/docs/reviews/sprint2/24-approval-record-s2-f14.md)). That meets none of its entry criteria. S6 was written the same way ([record 25](../../backend/docs/reviews/sprint2/25-approval-record-s2-f14.md)).

009-01 (grants) and 009-02 (scope) are checked in every staff slice once S2 lands.

## 9 Test plan

Every test method carries `@Tag("AC-S2-F14-…")` and its BR tags, and the use-case methods carry `// TRACE:` markers.

| Kind | What it proves | Proposed tests |
| --- | --- | --- |
| Unit (domain) | Interval arithmetic: 00:00 business time after the expected end date, the half-open boundary, the transfer instant. State machines. Skip reasons. The repeat rule | `ReservationIntervalTest`, `RoomAssignmentTransitionsTest`, `CancellationRequestTest`, `AllocationRulesTest` (005-01, 002-05, 002-02, 003-03) |
| Integration (PostgreSQL) | Each AC scenario through handlers; partial unique index; CHECKs; exclusion constraint | `CancellationRequestIT`, `OwnRoomAssignmentReadIT` (S1); then one IT per handler |
| **Last capacity** | Exactly one of two concurrent allocations takes the last unit, 20 repetitions; the independent tally never exceeds capacity | `AllocationLastUnitRaceIT` (001-08, SC-001, SC-005), `TransferVsAllocationRaceIT` (003-05), `AllocationVsRoomStatusRaceIT` (DR-07), `AllocationVsCapacityRevisionRaceIT` |
| **Duplicates** | Two concurrent submits leave one PENDING; a repeated check-in writes nothing; a duplicate feed event raises one review item; a double approval decides once; overlapping allocations for one student, one commits | `CancellationRequestDuplicateRaceIT` (004-01), `CheckInRepeatIT` (002-02), `FinanceFeedDuplicateIT` (006-07), `RequestDecisionRaceIT` (004-04), `StudentOverlapRaceIT` (001-09) |
| **Atomic cross-module and rollback** | After a successful claim, a later failure leaves no assignment, skip, event or outcome, and the application is unallocated again, with only the REJECTED audit. A transfer fails between its two sides and nothing changes. A failure while recording the outcome rolls back the command | `AllocationRollbackIT` (001-10, [APPC] §7 row 5), `TransferAtomicityIT` (003-01), `OutcomeAtomicityIT` (009-04) |
| Feed order | Outcomes are read in commit order under concurrent writers | `OutcomeFeedOrderRaceIT` |
| Eligibility race | Deactivation racing allocation (DR-39) | `AllocationVsDeactivationRaceIT` |
| Negative and HTTP security | Each 409 code; 404 for foreign and out-of-scope records; 401, 403, `CSRF_INVALID`; staff routes refused for System Administrator, Housing Manager, Finance and Maintenance; student routes refused for staff; validation (blank or 1001-code-point reason, unknown field) | `MeCancellationRequestApiIT`, `MeRoomAssignmentApiIT` (S1); one API IT per staff controller |
| Time | Cutoff at 23:59:59.999999 and at 00:00 business time; a future effective time is refused; a business zone set by property | `NoShowCutoffIT`, `EffectiveTimeIT` (fixed `Clock` per class, research R-11) |
| Migration | Fresh database and upgrade from Sprint 1 with legacy rows, then `validate`; a bad legacy row stops the run | `AccommodationMigrationIT` |
| Architecture | New forbidden edges (section 1 of the dependency contracts); naming rules | `ArchitectureRulesTest` additions |
| Contract | HTTP shape against the YAML for shipped routes; each handoff's cross-owner tests with test-scope doubles. Real cross-owner evidence is reported NOT RUN until the producer merges | `AccommodationContractConformanceIT`; contract tests per [dependency-contracts.md](contracts/dependency-contracts.md) |
| Regression | Sprint 1 Inactive guard with real rows | `InactiveGuardWithAssignmentsIT` (009-05) |

The test data is synthetic: fixed UUID principals and fixtures, with no real student data.

## 10 Freeze and review before code

No code starts for a slice until its rows below are approved by a human and recorded. The rows S1 needs are approved in [DEC5], relayed with no name; S1 also needs G5.

| Item | Reviewers | Needed for | Status |
| --- | --- | --- | --- |
| Per-AC acceptance (PO-1) | PO | Every slice (G4) | Done for the six ACs of S1 ([DEC5] PO-1 (1)); the rest slice by slice ([DEC5] PO-1 (2)) |
| Design review r7, data model, DR-07, DR-38, DR-39, DM-10 | Architect (G2/G6) | Schema and code of each area | G2 passed and G6 passed for `cancellation_request` ([DEC5] AR-1); DM-10 decided. G6 re-check of the S3 to S6 groups pending, with DM-11 |
| HTTP v1 S-1 to S-4 | Lead and frontend lead (consumer review, `architecture.md`) | S1 | Frozen ([DEC5] L-14). The relayed answer does not show whether the frontend lead gave it |
| HTTP v1.1: `REVERSED` in the student status (DR-40) | Lead and frontend lead | S6 | Open; implemented on the draft S6 branch as D's default (Q15-FE-3) |
| Staff HTTP shapes | Lead and frontend lead | S3 onwards | D sends the S3 part of `contracts/http-api.md` for the frontend lead's review; the DTOs freeze there ([DEC9] Q8-FE-1) |
| C-06 `RoomCapacityLock`, C-17 `RoomDirectoryQuery` | Lead (housing change), architect | S1 (C-17), S3 (C-06) | Designs accepted ([DEC5] L-15, L-17, AR-1); code review at merge |
| C-14 key, C-16 scheduler | Lead | S1, S5 | Designs accepted ([DEC5] L-15, L-17); code review at merge |
| C-01, C-02, C-13 r2 | B, D, lead | S3 | Text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); `allocationClosesAt` is fixed after publication, so the claim does not lock `intake` (Q8-B-2). B merged the interfaces (PR #123, 2026-12-18) and D implemented C-13 (PR #131) ([DEC9] Q8-B-1); B's implementations of C-01 and C-02 are on `main` since 2026-12-28 (PR #194 for the queue, PR #195 for the claim). `RealQueueAllocationIT` proves D's side on them |
| C-03 with the DR-39 lock tier, C-04 | A, B, D, lead | S2, S3 | Delivered on `main`: C-03 as A's C-01 r1.1 (PR #47), C-04 as A's `AccommodationScope` (PR #82). Agreed at `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1 and X-3 |
| C-09 (with the billing guard), C-10, C-6 feed | C, D, lead | S4 to S6 | Decided ([DEC5] C-1 to C-4, C-6). On `main` (PR #62): the guard, the declared facts port and the feed; C-10 is on `main` since 2026-12-30. FC-1 is resolved (PR #169); FC-2 and FC-5 are agreed ([DEC15]); FC-3 (C-10) is resolved; FC-6 has C's adapter on `main` |
| C-11, C-15 | A, D, lead | S7 | Declared by A (PR #119), implementation delegated to A by D. C-15 on `main` (PR #168); C-11 follows the S3 schema |
| OPEN-24: operation for resolving a review item | Lead, A, PO | S5 | Resolved: `CLEARANCE_REVIEW_RESOLVE` ([DEC15] Q12-LD-3, record 33) |
| Operations (L-4), changelog order (L-10), `btree_gist` (L-11), timeout policy (L-12) | Lead | S2, S3 | On `main` since PR #69 (2026-12-10, re-applying #61); `btree_gist` still needs G6 |
| Constitution order (R-01) | Lead | S3 | Delivered: constitution 2.3.0 and 2.4.0 §V on `main` |
| Lock of [DEC2] to [DEC6] | Authorized human | Registry (G3, G8) | Due before S1 merges ([DEC6] Q-BA-2); not in `source-lock.json` on 2026-12-09. The checker patch (OPEN-12) is on `main` |

## 11 Gaps found while planning

| ID | Gap | Owner | Status |
| --- | --- | --- | --- |
| G-1 | How staff close a clearance review item (006-07 says only that it appears in the work list) | BA, PO | Resolved by the new 006-08 ([DEC5] G-1); its operation is open (OPEN-24) |
| G-2 | Student fields in staff DTOs (Student ID, name) need a read contract from A | A | Unanswered ([DEC5] G-2) |
| G-3 | Skip reasons for higher-ranked candidates are read fresh after the room lock but without those candidates' keys. A concurrent change can make a skip record stale but cannot over-allocate. Is that acceptable? | Architect | Accepted: a skip record is a snapshot ([DEC5] G-3) |
| G-4 | Whether a student sees an assignment that was reversed (DM-10) | PO | Yes, as reversed ([DEC5] G-4): the new 008-04, and DR-40 for the HTTP change |
| G-5 | The occupancy switch needs a housing inventory contract (C-18). Written: `housing.contract.RoomInventoryQuery` | D, lead | D wrote it ([DEC5] L-17); the lead's review is open |
| G-6 | Until L-12 is delivered, D sets no `lock_timeout` of its own | Lead | Closed: L-12 (`lock_timeout=5000`) is on `main` since PR #69 (2026-12-10, re-applying #61) |

## Complexity tracking

| Item | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| `residency_event` beside `audit_event` | C needs effective facts and revisions with integrity (DR-10) | Parsing audit JSON couples billing to the audit format (research R-09) |
| Gapless outcome counter, locked last | Consumers must never skip a committed outcome | `bigserial` order is not commit order (R-06) |
| Two guards for the per-student rule | Decided by [DEC2] AR-2 | One guard alone, rejected there |
| D writes housing and platform contracts | [DEC4] L-13 | No other owner exists |
| A scheduler | Decided by [DEC4] C-6 | Without it a payment never reaches a pending clearance (DR-31) |
