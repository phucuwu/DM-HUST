# Implementation Plan: S2-F14 room allocation and residency lifecycle (backend)

**Branch** `docs/s2-f05-spec` (plan); code later on a `feat/` branch per slice · **Date** 2026-12-05 · **Spec** [spec.md](spec.md) revision 7
**Status:** DRAFT. No human has reviewed this plan. The spec is not accepted (G4, PO-1), so this plan **does not authorize implementation**. It plans the `draft` ACs and isolates the `blocked` ones. Every API and design choice below is a proposal until the reviewer named in [section 10](#10-freeze-and-review-before-code) records approval.

**Artifacts:**

- [research.md](research.md)
- [data-model.md](data-model.md)
- [contracts/http-api.md](contracts/http-api.md) and [contracts/accommodation-api.yaml](contracts/accommodation-api.yaml)
- [contracts/dependency-contracts.md](contracts/dependency-contracts.md)
- [quickstart.md](quickstart.md)
- [design-gate.md](design-gate.md)
- [design-review.md](design-review.md) r7

## Summary

The existing `accommodation` module gains the 2.05 workflow:

- **Allocation:** immediate, ranked allocation from B's queue.
- **Residency events:** check-in (including continuation), transfer, checkout, staff and student-requested cancellation.
- **Records:** history kept with corrections and reversals, an administrative clearance separate from departure, and a cursor feed of outcomes.

The Sprint 1 `room_assignment` table is extended, not cloned. The plan adds new contracts in housing (room lock, room labels) and in platform (per-student key, scheduler); [DEC4] L-13 says D writes them and the lead reviews them.

Only six draft ACs can be built without a blocked producer: the student's own cancellation requests and reads (004-01 to 004-03, 008-01, 008-02), with their audit (009-03). The other ten draft ACs are rules of commands that are still blocked, and ship with those commands.

## 1 Technical context

| Item | Value |
| --- | --- |
| Language and framework | Java 21, Spring Boot 4, Spring MVC, Spring Data JPA with Hibernate `ddl-auto: validate`, Liquibase, springdoc 3.2.1, Jackson 3 (existing; **no new dependency**) |
| Storage | PostgreSQL 17, one schema, READ COMMITTED; extension `btree_gist` through a `platform/` changeset ([DEC3] L-11) |
| Testing | JUnit 5; unit tests with mocked `PlatformTransactionManager` and `Clock.fixed`; `PostgresIT` (Testcontainers `postgres:17`); MockMvc HTTP tests; two-thread latch races in the style of `Race.run`; ArchUnit (`ArchitectureRulesTest`, `ModuleLayersTest`, `ResourceNamingRulesTest`); `OpenApiContentIT`; contract conformance against [accommodation-api.yaml](contracts/accommodation-api.yaml) |
| Target | The existing backend service (`Dockerfile`, `heroku.yml`); backend only |
| Project type | Modular monolith web service |
| Performance | No source sets a target and none is invented. The design keeps lock sections to the rooms and student involved, the outcome counter last, and queries indexed (data model section 2) |
| Constraints | Global lock order [DEC2] L-2 plus DM-3 (section 5). Fresh checks after locks. Injected `Clock` (UTC) and `BusinessCalendar` (`dms.business-timezone`, default `Asia/Ho_Chi_Minh`). `statement_timeout=30000` until the shared timeout policy ([DEC3] L-12) is delivered |
| Scale | One dormitory; intakes of a few thousand applications (B's plan); assignments of the same order per term |

No NEEDS CLARIFICATION remains in this table. Open questions are tracked as blockers (section 2) or gaps (section 11).

## 2 Scope: planned versus isolated

Counts from spec revision 7: 56 ACs, 16 `draft`, 40 `blocked`, none `ready`.

| Group | ACs | Plan depth | Ships in |
| --- | --- | --- | --- |
| **A. Draft, independent** | 004-01, 004-02, 004-03, 008-01, 008-02; 009-03 for these writes | Full: API frozen first, data, locks, tests | S1 |
| **B. Draft, rules of blocked commands** | 001-09, 001-10 (allocation); 002-02, 002-03, 002-05 (check-in); 003-03 (transfer); 005-01 (no-show list); 005-03, 006-06 (cancellation and checkout); 009-05 (Inactive guard with real rows) | Full rule design and tests; built with the host command | S3, S4 |
| **C. Blocked** | The other 40 | Blocker named; attachment point and contract shape only | S3 to S7 when unblocked |

Isolated blocked items and what unblocks them:

| Blocker | Owner | ACs | Unblocks slice |
| --- | --- | --- | --- |
| DR-07 room lock (design of C-06 by D, review) | D, architect, lead | All capacity-affecting ACs | S3, S4, S6 |
| OPEN-01 B's contract r2 (B-1, B-4, B-5) | B, D, lead | 001-01 to 001-05, 001-12, 004-05 | S3 |
| OPEN-02 building scope (C-04) | A | 003-04, 009-02 and every staff endpoint | S2 → S3 to S7 |
| OPEN-03 C's readiness and feed | C | 002-08, 006-02 to 006-05, 006-07 | S5 |
| OPEN-04 operations in the catalog | lead, A, PO | 006-05, 009-01 | S2 |
| OPEN-11 `StudentHome` change | A, frontend lead | 008-03 | S7 |
| OPEN-13 and DR-39 eligibility | A (and lead for the lock tier, or BA) | 001-05, 001-12, 002-06 | S3 |
| OPEN-15 billing consistency | C, D, lead | 007-02 | S6 |
| OPEN-23 2.08 contracts | A, D, lead | 009-04, 009-06 | S7 |
| DR-38, DM-10 reversal rules | architect, PO | 007-04 to 007-07 | S6 |

## 3 Constitution check

Pre-design and post-design results are the same unless marked.

| Principle or gate | Result |
| --- | --- |
| I Source provenance | PASS for the plan: every AC cites literal locators (generator check: 0 problems). Gaps are OPEN items or section 11, never filled. |
| II Diagram skepticism | BLOCKED for schema and code until the architect's G2/G6 verdict on design review r7. DR-07 (P1), DR-38 (P2) and DR-39 (P2) are open. Diagram inspection is in design review section 2; no new diagram affects 2.05. |
| III Security | PASS by design: operation and record scope on every write and sensitive read; 404 for foreign or out-of-scope records; cookie JWT, refresh, CSRF, CORS and session rules unchanged. Staff endpoints wait for A's scope contract; no fake scope. |
| IV Modular monolith | PASS by design. Contracts only across modules, and the graph has no cycle ([dependency-contracts.md](contracts/dependency-contracts.md) section 1). Layout follows `architecture.md`, with JPA in `infrastructure.persistence.entity`. No `modules.auth`, and no `api` package used as an inter-module contract. Changes D makes in housing and platform are under [DEC4] L-13 with lead review. |
| V Data integrity | PASS by design: append-only changesets with one change each; Hibernate validate; FK, UNIQUE, CHECK and exclusion constraints in the database; non-declarative invariants under named locks with concurrency tests; `Clock` and business zone. **OPEN:** constitution §V still says `building → room_type → room`. The extended order is decided ([DEC2] L-2) but not written (R-01), and DR-39 proposes one more tier. |
| VI HTTP | OPEN: DTOs, codes and sorting are drafts until frozen (section 10). |
| VII Quality | Tests listed in section 9, with real PostgreSQL concurrency proofs. Implementation also needs `tasks.md` and the analyze report, which do not exist yet. |
| VIII Scope | PASS: backend only; no frontend artifact, mock or test; no notification delivery or billing logic. |
| IX Traceability | BLOCKED: the registry delta cannot be applied until `trace.py` accepts S2 IDs (OPEN-12) and an authorized human locks [DEC2] to [DEC4]. `// TRACE:` markers and `@Tag("AC-…")` are planned per test method. |
| X Frontend | Not in scope; HTTP handoff only. |
| G1 Sources | PASS on `main`; the three decision records await a human lock. |
| G2 Design gate | PENDING ([design-gate.md](design-gate.md)). |
| G3 Registry | NOT TESTED: the delta is not applied. The dry run passes non-strict validation. |
| G4 Spec accepted | BLOCKED: PO-1. |
| G5 Plan, checklist, tasks, analyze | IN PROGRESS: plan and checklist exist; `tasks.md` and the analyze report do not. |
| G6 Schema re-check | PENDING: architect, data model section 7 per group. |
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
├── contract/                              new: ResidencyOccupancyQuery  (S7, C-18)
├── application/
│   ├── AccommodationActor                 like HousingActor (research R-13)
│   ├── AccommodationError                 409 codes → DomainException.conflict
│   ├── roomassignment/                    ManageRoomAssignmentHandler (allocate, check-in,
│   │                                      continuation, transfer, checkout, cancel),
│   │                                      ReadRoomAssignmentHandler (exists; extended)
│   ├── cancellationrequest/               ManageCancellationRequestHandler (submit, withdraw,
│   │                                      decide), ReadCancellationRequestHandler
│   ├── residencyevent/                    ManageResidencyEventHandler (correct, reverse),
│   │                                      ReadResidencyEventHandler
│   ├── clearance/                         ManageClearanceHandler (open, evaluate),
│   │                                      ReadClearanceHandler
│   ├── outcome/                           ReadAssignmentOutcomeHandler (feed source)
│   └── port/read/                         *ReadRepository + *Row records, one per file
├── domain/                                pure Java: AssignmentStatus (exists), RoomAssignment,
│   │                                      ReservationInterval, ResidenceInterval,
│   │                                      CancellationRequest, ResidencyEvent, ResidencyStay,
│   │                                      Clearance, SkipReason, AllocationRules
│   └── repository/write/                  *WriteRepository
└── infrastructure/
    ├── housing/RoomReservationProbeAdapter          exists (C-12)
    ├── application/AssignmentOverlapProbeAdapter     C-13 (S3)
    ├── finance/ResidencyFactsAdapter, FinanceFeedPoller   C-09, C-6 (S5, S6)
    ├── student/CurrentRoomProviderAdapter            C-07 (S7, after OPEN-11)
    ├── notification/…                                C-11, C-15 (S7, after OPEN-23)
    └── persistence/{adapter,entity,jpa}/             RoomAssignmentEntity made writable
                                                      (created/apply/toDomain), new entities

modules/housing/contract/                  RoomCapacityLock (C-06), RoomDirectoryQuery (C-17):
                                           written by D, reviewed by the lead ([DEC4] L-13)
platform/persistence/lock/TransactionKeyLock     C-14 (first of B and D, S1)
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
- **Clearance evaluation:** never inside the checkout transaction. Checkout commits a PENDING clearance; evaluation runs later in its own transaction (poller or first read). A finance failure therefore never blocks a departure (006-06, SC-006).

### Lock order per command

Global order: `role` → `user_account` → (`student`, DR-39) → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (ascending id) → per-student key → D's rows → C's finance tiers → publication fence → `assignment_outcome_sequence`.

Each listed lock is taken in this order, and every check is a fresh query after the last lock.

| Command | Locks, in order | Checks after the locks | Writes (one transaction) | Slice |
| --- | --- | --- | --- | --- |
| Submit request (S-3) | per-student key (caller) | Own assignment; status ALLOCATED; no PENDING request | `cancellation_request`, audit | S1 |
| Withdraw request (S-4) | per-student key → request `FOR UPDATE` | Own request; status PENDING | Request WITHDRAWN, audit | S1 |
| Allocate | (eligibility rows, DR-39) → B's claim (`application`) → `RoomCapacityLock`: buildings, types (share), room (update) → per-student key | Queue order and skips; room Available, type Active; capacity in every interval; no overlap; account Active; cutoff with the clock read after the locks | Assignment, skips, `residency_event`, audit, outcome | S3 |
| Check-in | room tiers → key → requests of the assignment | ALLOCATED; inside the reservation; no PENDING request; room Available; overstay conflict; repeat check | Assignment, stay, event, audit, outcome | S4 |
| Continuation check-in | both rooms' tiers → key | Previous assignment CHECKED_IN; same instant | Two assignments, events, audit, outcome | S4 |
| Transfer | both rooms' tiers → key | CHECKED_IN; target valid; capacity from t; revised end not later and not before the date of t | Close and create, linked events, audit, outcome | S4 |
| Approve request | room tiers → key → request | Request PENDING; assignment ALLOCATED | Request, assignment CANCELLED, event, audit, one outcome | S4 |
| Reject request | key → request | Request PENDING | Request, audit, outcome | S4 |
| Staff cancellation | room tiers → key → requests | ALLOCATED; no PENDING request | Assignment, event, audit, outcome | S4 |
| Checkout | room tiers → key → stay | CHECKED_IN; effective time not in the future | Assignment, stay, PENDING clearance, event, audit, outcome | S4 |
| Clearance evaluation | key → stay → clearance → C's read path (C's tiers) | Clearance PENDING or FINAL; C's result | Clearance or review item, audit | S5 |
| Correction or reversal | every affected room's tiers → key → stay → events | Latest event (DR-38); capacity; overlap | Events, assignments, audit, outcome | S6 |
| Housing status change (existing) | building (share) → room (update) → probe reads | Unchanged | Unchanged | — |
| B's submit (B) | key → C-13 probe reads | B's rules | B's rows | B |

The room lock serializes D's capacity writes with housing's status and type changes (DR-07). The per-student key serializes all writes for one student across B and D. The exclusion constraint is the second guard.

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
| `housing.application.room.ManageRoomHandler.changeStatus` → `RoomReservationProbe` → `ReadRoomAssignmentHandler` (`RoomAssignmentJpaRepository.blocksInactive`) | Unchanged contract. Rows now come from D's commands. A reversed state, if DM-10 adds it, must not block | 009-05 re-runs AC-S1-F04-008-02, 008-10 and 008-11 with command-written rows; a race between allocation and the status change |
| `student.application.home.ReadHomeHandler` (`ObjectProvider<CurrentRoomProvider>`) | No provider bean until OPEN-11 | The existing home tests stay green; 008-03 is added later |
| `occupancy` synthetic adapter | Unchanged; profile-gated | The switch is S7 (C-18) |
| `platform.audit.AuditRecorder`, `AuditedOperations` | Reused for every write and refusal | 009-03 test per command |
| `platform.web` envelopes, `PageQuery`, `GlobalExceptionHandler` | Reused | HTTP tests |
| Security (`PlatformSecurityConfig`, `IdentitySecurityConfig`, cookies, CSRF) | Unchanged; new routes under `/api` | 401, 403 and `CSRF_INVALID` tests per route |
| `identity.contract.Permissions`, `IdentityQueries` | Used through `AccommodationActor` | 009-01 tests once L-4 is delivered |
| `OpenApiContentIT.IMPLEMENTED_OPERATIONS` | Each shipped route is added | Existing test |

## 7 API

The handoff is in [contracts/http-api.md](contracts/http-api.md) and [contracts/accommodation-api.yaml](contracts/accommodation-api.yaml). It covers method and path, request and response, permission and row scope, errors, cookie and CSRF, pagination with whitelisted sort keys and the `id` tie-breaker, examples, and version notes.

S-1 to S-4 are proposed for freeze now. Staff endpoints are shapes for producer agreement only.

## 8 Delivery slices

Merge rule: a slice merges only when every AC it claims is complete, with tests, and its producers are real. There are no stub endpoints, no production fakes and no partial commands.

| Slice | Contents | Entry criteria (all needed) | Can merge before others? |
| --- | --- | --- | --- |
| **S1** Student requests and reads | `cancellation_request`; `TransactionKeyLock`; `RoomDirectoryQuery`; writable `RoomAssignmentEntity`; S-1 to S-4; audit (004-01 to 004-03, 008-01, 008-02, 009-03) | PO accepts those ACs (G4); architect G6 for `cancellation_request`; S-1 to S-4 frozen; lead reviews C-14 and C-17 | Yes. It has no production effect until S3 creates assignments; the lead may prefer to hold it until S3 |
| **S2** Catalog and scope (others) | L-4 operations; A's `AccommodationScope` | Lead, A, PO | Delivered by others; D adds nothing |
| **S3** Allocation | 001-01 to 001-12; outcome recording; C-13 | OPEN-01 with B merged; OPEN-13 and DR-39; DR-07 reviewed; S2; G6 for the S3 schema; L-10 and L-11 delivered | After S1 and S2 |
| **S4** Arrival, moves, departure, cancellations | 002-01 to 002-07, 003-*, 004-04, 004-05, 005-*, 006-01, 006-02, 006-06, 009-05 | S3 (data comes from allocations); DR-07; OPEN-04 | After S3 |
| **S5** Clearance | 002-08, 006-03 to 006-05, 006-07; scheduler and poller | OPEN-03 and C's feed delivered | After S4 |
| **S6** Corrections and reversals | 007-01 to 007-07 | OPEN-15; DR-38 and DM-10 reviewed | After S4 |
| **S7** Consumers | 009-04 (read side), 009-06, 008-03, occupancy switch (C-18), billing facts (C-09) | OPEN-23, OPEN-11, OPEN-15; housing inventory contract | Each part independently |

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

No code starts for a slice until its rows below are approved by a human and recorded. Nobody has approved any row yet.

| Item | Reviewers | Needed for |
| --- | --- | --- |
| Per-AC acceptance (PO-1) | PO | Every slice (G4) |
| Design review r7, data model, DR-07, DR-38, DR-39, DM-10 | Architect (G2/G6) | Schema and code of each area |
| HTTP v1 S-1 to S-4 | Lead and frontend lead (consumer review, `architecture.md`) | S1 |
| Staff HTTP shapes | Lead and frontend lead | S3 onwards |
| C-06 `RoomCapacityLock`, C-17 `RoomDirectoryQuery` | Lead (housing change), architect | S1 (C-17), S3 (C-06) |
| C-14 key, C-16 scheduler | Lead | S1, S5 |
| C-01, C-02, C-13 r2 | B, D, lead | S3 |
| C-03 with the DR-39 lock tier, C-04 | A, B, D, lead (and BA if the race is accepted) | S2, S3 |
| C-09, C-10, C-6 feed | C, D, lead | S5, S6 |
| C-11, C-15 | A, D, lead | S7 |
| Operations (L-4), changelog order (L-10), `btree_gist` (L-11), timeout policy (L-12), constitution order (R-01) | Lead (decided; delivery pending) | S2, S3 |
| Lock of [DEC2] to [DEC4]; checker patch (OPEN-12) | Authorized human; lead | Registry (G3, G8) |

## 11 Gaps found while planning

| ID | Gap | Owner |
| --- | --- | --- |
| G-1 | How staff close a clearance review item (006-07 says only that it appears in the work list) | BA, PO |
| G-2 | Student fields in staff DTOs (Student ID, name) need a read contract from A | A |
| G-3 | Skip reasons for higher-ranked candidates are read fresh after the room lock but without those candidates' keys. A concurrent change can make a skip record stale but cannot over-allocate. Is that acceptable? | Architect |
| G-4 | Whether a student sees an assignment that was reversed (DM-10) | PO |
| G-5 | The occupancy switch needs a housing inventory contract, not yet designed (C-18) | D, lead |
| G-6 | Until L-12 is delivered, D sets no `lock_timeout` of its own | Lead |

## Complexity tracking

| Item | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| `residency_event` beside `audit_event` | C needs effective facts and revisions with integrity (DR-10) | Parsing audit JSON couples billing to the audit format (research R-09) |
| Gapless outcome counter, locked last | Consumers must never skip a committed outcome | `bigserial` order is not commit order (R-06) |
| Two guards for the per-student rule | Decided by [DEC2] AR-2 | One guard alone, rejected there |
| D writes housing and platform contracts | [DEC4] L-13 | No other owner exists |
| A scheduler | Decided by [DEC4] C-6 | Without it a payment never reaches a pending clearance (DR-31) |
