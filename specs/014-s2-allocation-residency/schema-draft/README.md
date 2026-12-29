# S3 schema for the G6 re-check

**Update 2026-12-28.** The architect gave G6 GO, relayed ([26-approval-record-s2-f14.md](../../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md)).

**Update 2026-12-26.** The drafts are now changesets, `backend/src/main/resources/db/changelog/accommodation/004-*.xml` to `014-*.xml`, on the draft branch `feat/s2-f14-s3-allocation` ([DEC12]). Only comments changed. **The G6 verdict is still not given**, and the branch does not merge before it. This file stays as the reasoning for DM-12 to DM-17. The sections below describe the drafts as they were submitted on 2026-12-17; the tests they name are now `AccommodationMigrationIT`.

**Status:** DRAFT, submitted for the architect's G6 re-check of the S3 group ([design-gate.md](../design-gate.md), "Schema re-check (G6) checklist per group"). The G6 verdict is **not given**. It is recorded only from the architect's own answer, in a numbered approval record under `backend/docs/reviews/sprint2/`.

**Why this folder.** The lead chose a schema-only PR before any S3 code ([DEC9] Q8-LD-2, option A: "D gửi PR chỉ có data-model/changeset nháp của S3 (không code) để kiến trúc sư duyệt G6 trước"). The master changelog includes `db/changelog/accommodation/` with `includeAll`, so a file placed there runs on every database, including the deployed one, as soon as it merges. The drafts therefore live here, where nothing runs them. After G6 is GO, the S3 implementation PR moves them to `backend/src/main/resources/db/changelog/accommodation/`, with any changes the review asks for and with numbers assigned in merge order. From then on they are applied changesets and append-only.

**Basis:** [data-model.md](../data-model.md) §0 to §2 (room_assignment), §3 (new tables), §4 (locks), §7 (S3 migration group); design review DR-03, DR-10, DR-11, DR-19, DR-24, DR-29, DR-30; points DM-1 to DM-11.

## What the drafts contain

34 changesets in 11 files, one change each, in the order of data-model.md §7. Ids follow `accommodation-<NNN>-<name>`, author `dms-accommodation`. Each has a rollback.

| File | Changesets | data-model.md |
| --- | --- | --- |
| [004-room-assignment-effective-start.xml](../../../backend/src/main/resources/db/changelog/accommodation/004-room-assignment-effective-start.xml) | add `effective_start_at`; backfill 00:00 business time on `start_date`; `NOT NULL` | §1, §2; DM-4 |
| [005-room-assignment-reserved-until.xml](../../../backend/src/main/resources/db/changelog/accommodation/005-room-assignment-reserved-until.xml) | add `reserved_until`; backfill; `CHECK (reserved_until >= effective_start_at)` | §1, §2; BA-1 |
| [006-residency-stay.xml](../../../backend/src/main/resources/db/changelog/accommodation/006-residency-stay.xml) | create `residency_stay`; index on the student | §3; C-2, DM-5 |
| [007-room-assignment-stay.xml](../../../backend/src/main/resources/db/changelog/accommodation/007-room-assignment-stay.xml) | add `stay_id` and its FK; one stay per legacy arrived row; link the rows | §2; BA-2 |
| [008-room-assignment-origin.xml](../../../backend/src/main/resources/db/changelog/accommodation/008-room-assignment-origin.xml) | add `application_id` (FK to B's `accommodation_application`, `UNIQUE`); add `previous_assignment_id` (self FK, `UNIQUE`); the origin CHECK | §2; DR-11, DM-1 |
| [009-room-assignment-end-reason.xml](../../../backend/src/main/resources/db/changelog/accommodation/009-room-assignment-end-reason.xml) | add `end_reason`; add `cancellation_kind`; backfill legacy terminal rows | §2 |
| [010-room-assignment-state-checks.xml](../../../backend/src/main/resources/db/changelog/accommodation/010-room-assignment-state-checks.xml) | six state CHECKs, one per changeset | §2; DM-11, DM-12 |
| [011-room-assignment-overlap.xml](../../../backend/src/main/resources/db/changelog/accommodation/011-room-assignment-overlap.xml) | the per-student exclusion constraint; indexes `(student_account_id, status)` and `(stay_id)` | §2; AR-2 (2), DM-2, DM-11 |
| [012-residency-event.xml](../../../backend/src/main/resources/db/changelog/accommodation/012-residency-event.xml) | create `residency_event`; the reversal, stay and assignment indexes | §3; DR-10, DM-13, DM-14 |
| [013-allocation-skip.xml](../../../backend/src/main/resources/db/changelog/accommodation/013-allocation-skip.xml) | create `allocation_skip` | §3; BA-12, DM-9 |
| [014-assignment-outcome.xml](../../../backend/src/main/resources/db/changelog/accommodation/014-assignment-outcome.xml) | create `assignment_outcome_sequence`; create `assignment_outcome` | §3; L-8, DM-3, DM-15, DM-16 |

What the drafts do not touch: `ck_room_assignment_status` (gains `REVERSED` only in S6, DM-11), the S5 tables (`clearance`, `clearance_review_item`, `finance_feed_checkpoint`), and every table of another module.

## Points for the architect

DM-1 to DM-11 are in [data-model.md §6](../data-model.md#6-open-points-for-the-architect). Writing the changesets raised the points below. Each is a proposal: none is decided until the architect answers.

| ID | Point | What the draft does | Alternative |
| --- | --- | --- | --- |
| DM-12 | data-model.md §2 writes the departure and cancellation checks as `(status = 'CHECKED_OUT') = (checked_out_at IS NOT NULL AND end_reason IS NOT NULL)`. That form accepts a CHECKED_IN row that still has an `end_reason`, for example after a reversed checkout. The column table in §2 says each column is "set exactly when" the status holds. | One CHECK per column: `checked_out_at`, `end_reason`, `cancelled_at` and `cancellation_kind` are each set exactly when their status holds (010). Tested: a leftover `end_reason` on a CHECKED_IN row is refused. | Keep the combined form of §2 and enforce the rest in the handler |
| DM-13 | The two events of a transfer or continuation reference each other through `linked_event_id`, and a `residency_event` row is never updated. Whichever row is inserted first references a row that does not exist yet. | `fk_residency_event_linked` is `DEFERRABLE INITIALLY DEFERRED`, so the pair is checked at commit. Tested: a pair inserted in one transaction commits; a dangling link fails at commit with 23503. | Link only the second event to the first, and drop the CHECK that both carry the link |
| DM-14 | ERD v1 §1 gives append-only tables `created_at` and `created_by`. `residency_event` already has `recorded_at` and `actor_account_id`, and `allocation_skip` is written in the allocation's transaction. | No extra columns: `recorded_at` and `actor_account_id` are the created columns of `residency_event`, as `submitted_at` is for `cancellation_request` (S1, G6 GO). `allocation_skip` takes its time from its assignment. `residency_stay` is mutable and carries all five common columns. | Add `created_at` and `created_by` to both tables |
| DM-15 | 2.08's `OutcomeEvent` (`notification.contract`, PR #119 by A, merged 2026-12-17) has `correctsEventId`. `assignment_outcome` in data-model.md §3 has no column for it. | Adds `corrects_event_id`, a FK to `assignment_outcome(event_id)`, allowed only on `CORRECTED` and `REVERSED` rows. | Drop the column if A removes `correctsEventId` from 2.08's contract (it is still there on `main`) |
| DM-16 | data-model.md §3 seeds `assignment_outcome_sequence` with its single row. `MigrationIT#defaultMigrationsCreateNoSampleRows` (AC-S1-F01-007-05) allows rows only in `role` after the default migrations, so a seed row fails that gate. Running the drafts inside the master confirmed it. | No seed changeset, and the gate stays as it is. The writer creates, locks and increments the row in one statement: `INSERT … VALUES (1, :n) ON CONFLICT (id) DO UPDATE SET last_sequence = last_sequence + :n RETURNING last_sequence`. The row stays locked until commit, so numbers stay gapless and in commit order (DM-3). Tested: the first call returns 1, the next counts on, and a second row is refused. | Seed the row and extend the gate's reference-data list (a change to an S1 test, owned by the lead) |
| DM-17 | Legacy rows get columns and stays but no `residency_event` rows, so C's `ResidencyFactsPort` (C-09), which reads events, would not see them. Sprint 1 has no production writer of `room_assignment` (§2 "Backfill"), so deployed databases are expected to hold none. | No event backfill. | Backfill one `ALLOCATED` or `CHECKED_IN` event per legacy row, with the migration as actor (needs a system actor in `user_account`) |

Two more notes for the re-check, not schema changes:

- **Business zone (DM-4).** 004 and 005 read the changelog parameter `dms.businessTimezone`, default `Asia/Ho_Chi_Minh`. The implementation PR passes `DMS_BUSINESS_TIMEZONE` through `spring.liquibase.parameters`, next to `dms.business-timezone` in `application.yml`. Liquibase keeps the first value a property receives, and a parameter is set before the changelog is read, so the parameter wins over the default. The implementation PR tests this with a zone other than the default.
- **C's revision keys (FC-5, Q9-C-3).** C's `ReadMonthlyRentHandler` keys revisions by student, and `residency_stay.revision` is kept per stay. Each residency event increments exactly one stay's revision, so the sum of a student's stay revisions also increases with every change to that student's facts. D can therefore answer either keying without a schema change. The choice stays with C and D under Q9-C-3.

## Effect on existing tests when the drafts become changesets

With the drafts copied into `db/changelog/accommodation/` (locally, not committed), 38 of the 53 tests in the 10 classes that touch `room_assignment` fail, in 9 classes, for one reason: `null value in column "effective_start_at"`. They insert `room_assignment` rows directly with the Sprint 1 column list:

- `AccommodationFixtures#assignment` (accommodation, D);
- `HousingFixtures#assignment` (housing; D changes it under [DEC4] L-13, reviewed by the lead);
- `RoomAssignmentSchemaIT` (accommodation, D): its three Sprint 1 schema tests.

The S3 implementation PR updates these inserts to give `effective_start_at`, `reserved_until` and, for arrived rows, a `residency_stay`. It also updates the CHECKED_OUT and CANCELLED fixtures with `end_reason` and `cancellation_kind`. The Sprint 1 rules they prove do not change. `MigrationIT` passes unchanged with the drafts in the master, including the fresh-database order and the no-sample-rows gate.

## Verification

The draft test `S3SchemaDraftIT` is now [AccommodationMigrationIT](../../../backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/infrastructure/persistence/AccommodationMigrationIT.java), a regular test that CI runs. It has one method more: the backfill in a business zone other than the default. From `backend/`, with Docker running:

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=AccommodationMigrationIT
```

Each test builds a database with `main`'s master changelog (the Sprint 1 state of `room_assignment`), then applies the S3 changesets on PostgreSQL 17 (Testcontainers).

| Test | Proves |
| --- | --- |
| `upgradeBackfillsEveryKindOfLegacyRow` | From Sprint 1: open-ended and bounded ALLOCATED, CHECKED_IN, CHECKED_OUT and CANCELLED rows get the intervals of §1, a stay for each arrived row, `DEPARTURE` and `STAFF` |
| `anArrivedLegacyRowWithoutAnArrivalInstantStopsTheUpgrade` | A legacy row that breaks a rule stops the migration at that changeset; nothing after it is recorded and the row is unchanged |
| `overlappingLegacyReservationsOfOneStudentStopTheUpgrade` | The exclusion constraint is not created over overlapping legacy rows |
| `freshDatabaseGetsEveryDraftOnceAndNoRows` | Every changeset runs once, a rerun applies nothing, and no new table holds a row (DM-16) |
| `everyDraftRollsBackToTheSprint1Schema` | Rolling back all 34 changesets restores the Sprint 1 columns and drops the new tables |
| `oneStudentsReservationsNeverOverlapButMayTouch` | Overlap refused (23P01), touching half-open ranges allowed, open-ended ranges overlap later ones, a CANCELLED row stops counting |
| `stateColumnsAreSetExactlyWhenTheirStatusHolds` | Stay and state CHECKs (23514), including DM-12 |
| `theTwoEventsOfAMoveReferenceEachOtherWithinOneTransaction` | DM-13 |
| `eventRulesHold` | Arrival not recorded before it took effect; one reversal per event (23505); a reversal needs a reason |
| `theOutcomeSequenceIsCreatedByItsFirstWriterAndCountsWithoutGaps` | DM-16 |
| `aCancellationDecisionOutcomeNamesItsRequestAndDecision` | `CANCELLATION_DECIDED` needs its request and decision |

Local result on 2026-12-17, on `main` @ `59a54cb` with the drafts of this PR: `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0`. That run was local evidence for the drafts, before CI ran these files. Concurrency (last unit, duplicate allocation, the outcome sequence under two writers) is proved by the S3 implementation's race tests (plan.md §9), not here.

## After the verdict

- **GO:** the S3 implementation PR moves the files into `db/changelog/accommodation/`, applies the review's changes, updates the fixtures above, turns the verification into regular migration tests with AC tags, and wires `dms.businessTimezone`. B's interfaces are on `main` (PR #123, [DEC9] Q8-B-1); the implementation PR still waits for B's implementations, as tasks.md T051 says.
- **Changes asked:** D revises the drafts here in a new PR and asks again.

[DEC4]: ../../../backend/docs/reviews/sprint2/03-approval-record-s2-f14.md
[DEC9]: ../../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
[DEC12]: ../../../backend/docs/reviews/sprint2/23-approval-record-s2-f14.md
