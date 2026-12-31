# Research: S2-F14 room allocation and residency (Phase 0)

**Date** 2026-12-05, updated 2026-12-06 · **Spec** [spec.md](spec.md) revision 9 · **Plan** [plan.md](plan.md)
**Status:** REVIEWED at G2 by the architect's relayed verdict ([DEC5] AR-1, no name), together with the plan's contracts. Each decision below is D's engineering choice or restates a recorded decision. A "Decided" label cites the record that settled the business or ownership question; the technical form still needs the reviewer named in [plan.md](plan.md#freeze-and-review-before-code).

Code facts are from the tree at `5b7b187` (`backend/`); paths are relative to `backend/src/main/java/vn/edu/hust/dmhust/` unless stated.

## R-01 What this plan covers

- **Decision.** The plan works out in detail the 16 ACs that were `draft` in revision 8. Six of them are now `ready` ([DEC5] PO-1 (1)): 004-01 to 004-03, 008-01, 008-02 and 009-03. The PO reviews the other ten with their slices ([DEC5] PO-1 (2)). Revision 9 makes 20 more ACs `draft` once DR-07 and DR-01 closed and the stay identity was decided ([DEC5] AR-1, C-2); they keep the designs below and need the PO's acceptance before build. Every `blocked` AC is listed with its blocker and the point where it attaches, and gets only the contract shape needed to freeze its dependencies. Of the 16 draft ACs, six can be built without any blocked command: 004-01 to 004-03, 008-01, 008-02 and 009-03 for those writes. The other ten are constraints on commands that are still blocked, and they are built with those commands.
- **Rationale.** The user's instruction says to "only plan accepted behavior; isolate blocked items". Constitution §VII forbids implementation before an accepted spec. §IX forbids treating a draft as approved.
- **Alternatives.**
  - Plan every AC to task level: rejected, because it would design around unanswered owners' questions.
  - Plan only the six independent ACs: rejected, because the contracts that unblock the rest must be frozen before code.

## R-02 Two intervals on `room_assignment`

- **Decision.** Add `effective_start_at` and `reserved_until` as stored instants. Capacity and the per-student rule use the reservation interval `[effective_start_at, reserved_until)`. Occupancy, billing, the current room and the Inactive guard use the residence interval `[checked_in_at, checked_out_at)`.
- **Rationale.** Decided by [DEC2] BA-1 and AR-2 (1). Converting a business date to an instant depends on `dms.business-timezone`, so a generated column would freeze the zone. Storing the value lets the no-show cutoff of 005-01 take effect at 00:00 business time with no job.
- **Alternatives.**
  - Derive the intervals on every query: rejected, because they cannot be indexed and the exclusion constraint cannot use them.
  - Date-only periods (ERD v1 §1): rejected by DR-03, because the moves of one day collide.

## R-03 Room lock: `housing.contract.RoomCapacityLock` (written by D)

- **Decision.** D writes a new housing contract under [DEC4] L-13, and the lead reviews it. `RoomCapacityLock.lock(Set<UUID> roomIds, Instant from, Instant until)` requires an active transaction. It takes three tiers of locks, each in ascending UUID order:
  1. every distinct building of the rooms `FOR SHARE`;
  2. every room type associated with those rooms over the interval `FOR SHARE`;
  3. the rooms `FOR NO KEY UPDATE`.

  It then returns `RoomCapacityFacts` read after the locks: room status, building, type status per segment, and effective capacity segments over the interval. It never calls back into accommodation.
- **Rationale.** DR-07: without the room lock, an allocation and a Housing Manager closing the room both commit. `ManageRoomHandler.changeStatus` takes `buildings.findForShare` then `rooms.findForUpdate`. Taking a room write lock in the allocation serializes the two, and the shared building and type locks block concurrent type and capacity changes without serializing allocations to different rooms. The existing `findForShare`/`findForUpdate` repository methods already express this order (`housing/infrastructure/persistence/jpa/*JpaRepository`).
- **Alternatives.**
  - `building FOR UPDATE`: correct but serializes every allocation in a building.
  - Advisory locks per room: they bypass the row-lock order that housing uses, so housing and accommodation would not serialize.
  - Reading facts without locks: the DR-07 counterexample.
- **Lock mode of the rooms (changed from `FOR UPDATE`; waits for the owner's approval).** `FOR UPDATE` also blocks the `FOR KEY SHARE` lock that PostgreSQL takes on a room when a row that references it is inserted. A billing issue holds the student's billing guard while it inserts the invoice lines; a check-in holds the room while it waits for that guard. For one student and room this was a deadlock. `FOR NO KEY UPDATE` lets the foreign key check pass and still excludes itself, `FOR SHARE`, `FOR UPDATE` and every update of the room, so DR-07 and the last-bed rule hold. It is also what Hibernate sends for `rooms.findForUpdate` on PostgreSQL. The order of the tiers is unchanged. The price: a foreign key insert no longer waits for the room lock, so a writer that depends on the room's status, type or free beds must take a room lock itself. Every such writer does today.
- **Open for review:** the exact type rows. They are the room's associations overlapping the interval, read from housing's own tables inside housing. The class name must also fit `ResourceNamingRulesTest`.

## R-04 Shared per-student key

- **Decision.** Add a generic platform lock, `platform.persistence.lock.TransactionKeyLock.lock(String namespace, UUID key)`, as `@Transactional(propagation = MANDATORY)`. It uses `pg_advisory_xact_lock(bigint)` on a 64-bit hash of the namespace and the UUID. B and D both use namespace `student-residency`. It sits after `room` in the global order ([DEC2] L-2).
- **Rationale.** The form is [DEC2] B-3. [DEC4] L-13 says the first of B and D to need it adds it, and the lead reviews it. The platform package stays free of business imports, as the ArchUnit rule "platform never uses modules" requires. A hash collision only serializes two students' commands; it never breaks correctness.
- **Alternatives.** A guard-row table (C's pattern) needs a row per student, created on conflict, and a migration that platform would own for business data.

## R-05 Exclusion constraint

- **Decision.** `EXCLUDE USING gist (student_account_id WITH =, tstzrange(effective_start_at, reserved_until, '[)') WITH &&) WHERE (status NOT IN ('CANCELLED','REVERSED'))`. `REVERSED` is listed from S3 on, so the reversals of S6 need no change to the constraint (DM-11). `btree_gist` is created by a `platform/` changeset that the lead delivers.
- **Rationale.** [DEC2] AR-2 (2) and [DEC3] L-11. It is the second guard behind the per-student key; a missed lock still cannot store an overlap. The constraint violation maps to `409 STUDENT_ASSIGNMENT_OVERLAP`.
- **Alternatives.** The lock alone (L-11 option B) was not chosen.

## R-06 Outcome feed

- **Decision.** `assignment_outcome` with a gapless `sequence` taken from a single-row `assignment_outcome_sequence`. The row is locked `FOR UPDATE` as the last lock of every outcome-writing transaction (DM-3). Consumers read `sequence > cursor` in pages of at most 100 and deduplicate on `event_id`.
- **Rationale.** With a `bigserial`, sequence order is not commit order. A consumer that has read 11 could then miss 10 when it commits later. Taking the counter last keeps commit order and holds the lock only for the final insert. Decided as a pull feed by [DEC2] L-8; r4 rejected the bottleneck concern at dormitory scale.
- **Alternatives.**
  - `bigserial` plus a snapshot horizon (`pg_snapshot_xmin`): correct but harder to test.
  - A per-consumer push: rejected by L-8.

## R-07 Scheduler and the finance-feed poller

- **Decision.**
  - `platform.config.SchedulingConfig` enables `@EnableScheduling` only when `dms.scheduling.enabled=true`; it is false in `test`.
  - A D component polls C's feed every `dms.accommodation.finance-feed.poll-interval` (proposed default `PT1M`).
  - Each event is handled in its own `TransactionTemplate` transaction. The checkpoint advances afterwards in a separate transaction, with an optimistic `version`.
  - Tests call the poll method directly.
- **Revised for S5 (2026-12-30, S5-D2 to S5-D4 in tasks.md).** `platform.scheduling` now provides `SchedulingConfig` and `SingleRunJobs`, and D reuses both. One event is one `runOnce` transaction that writes the effect and the checkpoint together, so there is no second transaction and no `version`. A second job sweeps PENDING clearances. Both jobs need `dms.accommodation.clearance.enabled=true`; the default is `false` until C's readiness query exists.
- **Rationale.** [DEC4] C-6 and L-13. The backend has no scheduler today (no `@Scheduled`, `@EnableScheduling` or `@Async`). The approach adds no new dependency, so no CVE review is needed. Under several instances, duplicates are absorbed by `UNIQUE (clearance_id, finance_event_id)` and by idempotent re-evaluation.
- **Alternatives.**
  - ShedLock: a new dependency needing review.
  - A database job (`pg_cron`): it is not available on every host and lives outside the application's tests.
- **Attaches to:** 006-04 and 006-07 (blocked by OPEN-03). The scheduler is built only with them.

## R-08 Transactions and audit

- **Decision.**
  - Every command runs in one transaction built from `PlatformTransactionManager` (`new TransactionTemplate(transactions)`), as `ManageRoomHandler` does.
  - The actor check (`permissions.require(op)`) happens before the transaction.
  - Audit is written with `AuditRecorder.record(AuditEntry.byUser(...))` inside the transaction. Once PR #59 merges, each entry carries `AuditContext` (domain `RESIDENCY`, the actor's role, the effective instant), as 2.08's producer contract §5 asks ([DEC6] Q-LD-4, Q-A-1, the latter pending A's confirmation). A refused command leaves only its REJECTED entry, written by `AuditedOperations` in a new transaction.
  - A refusal goes through `AuditedOperations.run(...)` outside the transaction, so that only the `REJECTED` row remains (001-10, 009-03).
  - Reads use `@Transactional(readOnly = true, isolation = REPEATABLE_READ)`, like `ReadRoomHandler`.
- **Rationale.** These are existing patterns, so no new transaction style is introduced. `AuditRecorder` is `MANDATORY` and stamps with the injected `Clock`.
- **Alternatives.** `@Transactional` on command handlers: not the current pattern for commands.

## R-09 `residency_event` beside `audit_event`

- **Decision.** Keep `audit_event` as the audit of record for every write, unchanged. Add `residency_event` as the business record of effective facts and their revisions.
- **Rationale.**
  - C's `ResidencyFactsPort` needs effective versus recorded times, corrections, reversals and a stay revision with foreign keys (DR-10).
  - `audit_event` has `target_id varchar(100)`, free JSON and no foreign keys, and C would have to parse its JSON.
  - This extends the audit structure rather than cloning it: audit still records every write.
- **Alternatives.** Reading C's facts from `audit_event`: rejected, because it couples billing to the audit format and gives no referential integrity.

## R-10 Command inputs: no `version`, effective time optional

- **Decision.**
  - Commands on an assignment carry no `version`. Correctness rests on state checks after the locks.
  - Responses carry `version` for display.
  - `effectiveAt` is optional; when absent, the server's `Clock` is used. A value later than the recording instant is refused (`EFFECTIVE_TIME_IN_FUTURE`, A-1, P-02).
  - Instants are truncated to microseconds (`timestamptz(6)`, P-01).
- **Rationale.** 002-02 requires a repeated identical check-in to report "already completed". A stale `version` would turn that repeat into a conflict. Every 2.05 transition is guarded by its current state under lock, so a version adds no safety.
- **Alternatives.** A required `version`, as in housing PATCH: breaks 002-02.

## R-11 Time and business dates

- **Decision.** Use the injected `Clock` (UTC) and `BusinessCalendar` (`platform/time`) with `dms.business-timezone`.
  - `reserved_until = start of (expectedEndDate + 1 day)` in the business zone.
  - A legacy open-ended row keeps `reserved_until` null.
  - The DM-4 backfill uses a Liquibase parameter that defaults to `Asia/Ho_Chi_Minh`.
- **Test note.** `MutableClock.withZone` throws, so `BusinessCalendar.today()` fails with it. Time-moving tests use `Clock.fixed` beans per test class, as `HousingWebIT` does. Alternatively, a zone-aware mutable clock can be added to `src/test/.../support`; that is a shared test-support change, reviewed by the lead.

## R-12 HTTP conventions

- **Decision.** Follow `platform/web`:
  - **Envelopes:** `ApiResponse{success, data, message}` and `ApiErrorResponse{success, data, error{code, message, details[]}}`.
  - **Business errors:** 409 through a module enum `AccommodationError`, which raises `DomainException.conflict`, like `HousingError`.
  - **Paging and sorting:** `@Sortable PageQuery` (page from 0, size 20 by default and 100 at most, whitelisted sort, tie-breaker `id`) and `PageResponse{items, page, size, totalElements, totalPages}`.
  - **Request bodies:** unknown fields are refused (`fail-on-unknown-properties`).
  - **Order of checks:** operation first, then validation, then lookup. A foreign or out-of-scope record gives `404 NOT_FOUND`.
  - **Session:** cookie session and CSRF (`XSRF-TOKEN` / `X-XSRF-TOKEN`) unchanged.
- **Rationale.** Constitution §VI and the existing code; `architecture.md` requires DTOs to be frozen with the frontend lead before shipping.

## R-13 Authorization in accommodation

- **Decision.**
  - **Staff:** an `AccommodationActor` in `accommodation.application` mirrors `HousingActor`. It calls `Permissions.require(op)`, returns the account id, and gives 401 when anonymous and 403 when the operation is missing.
  - **Building scope:** read per request from A's contract (C-04).
  - **Students:** the caller must be classified STUDENT (`IdentityQueries.current()`). Records are filtered by `student_account_id` with no operation, as P-08 proposes. The existing pre-approval restriction (`StudentAccessGate`) applies unchanged.
- **Rationale.** The code has no method security. Student annotations are enforced by an interceptor inside the student module, which accommodation must not import.
- **Delivered:** A publishes building scope as `housing.contract.AccommodationScope` (`of`, `lockedOf`; PR #82, OPEN-02). Staff endpoints read it per request; no production fake of the scope is allowed.

## R-14 Error mapping of other modules' failures

- **Decision.** D maps every producer failure to a D code, using the same name where the meaning is the same: `APPLICATION_REVISION_CHANGED`, `ALLOCATION_CLOSED`, `STUDENT_NOT_STUDYING`, and so on. B's `APPLICATION_NOT_FOUND` becomes `404 NOT_FOUND`. A producer outage becomes `409 ALLOCATION_HELD` (P-04).
- **Rationale.** D's HTTP contract must not change when a producer renames a code.
- **Alternatives.** Passing B's exceptions through: it couples D's API to B's internals.

## R-15 Migrations

- **Decision.**
  - New changesets go in `db/changelog/accommodation/002-…` onwards, `author dms-accommodation`, one change each. Columns are added nullable, then backfilled, then constrained.
  - The run is tested two ways: from an empty database, and from the Sprint 1 head with legacy rows inserted through test fixtures.
  - `ddl-auto: validate` must pass after both.
  - The master changelog includes `application/` before `accommodation/` ([DEC3] L-10, delivered by the lead) before D adds the `application_id` foreign key.
- **Rationale.** `db/changelog/README.md` and constitution §V.
- **Alternatives.** A single changeset per table with constraints inline is allowed for new tables only, because a new table has no data to backfill.

## R-16 No production fakes; contract doubles in test scope only

- **Decision.** Until a producer merges its contract and implementation, D uses a test-scope double in contract tests and reports the real cross-feature check as NOT RUN. A slice whose behavior needs a missing producer is not merged. There are no stub endpoints and no `501` placeholders.
- **Rationale.** The user's instruction; B's contract r1 §7; C's handoff ("no unavailable contracts replaced by default-success adapters").

## R-17 Existing Sprint 1 paths

- **Inactive guard.** `RoomReservationProbe.hasBlockingReservation(roomId, today)` keeps its semantics (C-12). `RoomAssignmentJpaRepository.blocksInactive` must ignore any new non-blocking status (DM-10). 009-05 re-runs the Sprint 1 cases with command-written rows.
- **Student home.** `ReadHomeHandler` uses `ObjectProvider<CurrentRoomProvider>.getIfAvailable()`. D registers no provider bean until A's reviewed `StudentHome` change (OPEN-11), so the agreed enum `[UNASSIGNED]` is never violated.
- **Occupancy.** `SyntheticOccupancyReadRepositoryAdapter` stays profile-gated. D's switch under [DEC4] L-13 adds a real adapter that reads only `accommodation.contract` and `housing.contract`. That needs the outcome feed and housing read contracts, so it is a later, isolated slice.
- **`RoomAssignmentEntity`.** It is `@Immutable` today. Writing requires the housing entity pattern (`created`, `apply`, `toDomain`); the class is owned by D. S1 writes no `room_assignment` row, so the change waits for S3 ([DEC6] Q-LD-8).

## R-18 Room labels for student reads

- **Decision.** 008-01 needs building and room labels, also for an Inactive room. D adds `housing.contract.RoomDirectoryQuery.labels(Set<UUID>)` under [DEC4] L-13, with lead review. It returns labels without capacity or rent.
- **Rationale.** No housing contract offers labels, and accommodation must not query housing tables.
- **Alternatives.** Copying labels into `room_assignment`: it would duplicate housing data that can change (room number metadata).

## R-19 Reversal representation (DM-10)

- **Decision (decided by [DEC5] DM-10 "A" and accepted at G2, AR-1).** A new status `REVERSED` is used only for an assignment whose creating event was reversed. Capacity, the exclusion constraint, occupancy and the Inactive guard exclude it, as they exclude CANCELLED. A dependency check refuses a reversal while a later, non-reversed event of the stay exists (DR-38, P-10).
- **Student view.** The student still sees a `REVERSED` assignment, with that status ([DEC5] G-4, AC 008-04). HTTP v1 has no such value, so it is added in a reviewed contract revision with S6 (DR-40).
- **Attaches to:** 007-04 to 007-07 and 008-04, `draft` since DR-07 closed.

## R-20 Eligibility race (finding DR-39, decided)

- **Finding.** A's eligibility is read without a lock (C-03 as offered). The account is deactivated, or the enrollment changes, after D's check but before D commits. The allocation then commits for an Inactive or non-STUDYING student, against 001-05 and 001-12. B's claim has the same gap.
- **Proposal.**
  - A's `StudentEligibility` takes `user_account FOR SHARE`, a tier that [DEC2] L-2 already places before `application`.
  - It also takes `student FOR SHARE` as a new tier right after `user_account`.
  - A's deactivation and enrollment writes lock the same rows `FOR UPDATE`.
  - The alternative is that the BA accepts the race and relies on the enrollment review list (OPEN-06).
- **Decided:** option A ([DEC5] DR-39), accepted at G2 (AR-1). The lead accepted the order with the `student` tier ([DEC5] L-17).
- **Owner:** A delivers the locked read with C-03 (A-1, unanswered), and the lead writes the tier into constitution §V (R-01). It is recorded in [design-review.md](design-review.md) section 4e and [design-gate.md](design-gate.md).

## R-21 Files and email

Not relevant. 2.05 stores no files and sends no email: 2.08 delivers notices, and no attachment is in scope.

[DEC2]: ../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
[DEC3]: ../../backend/docs/reviews/sprint2/02-approval-record-s2-f14.md
[DEC4]: ../../backend/docs/reviews/sprint2/03-approval-record-s2-f14.md
[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
