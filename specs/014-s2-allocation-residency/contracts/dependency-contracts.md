# S2-F14 dependency contracts (cross-module handoffs)

**Feature** S2-F14 (D, `accommodation`) · **Date** 2026-12-05, updated 2026-12-14 and 2026-12-16 · **Status:** reviewed at G2 ([DEC5] AR-1). The lead accepted the designs of the housing and platform contracts that D writes: C-06, C-14, C-16 and C-17 ([DEC5] L-15, L-17). [DEC5] decides the contracts with B, C and A in substance where noted. Each is agreed only when its producer publishes the revision and the agreement table records it. Until then D tests against a test-scope double and reports the real cross-owner check NOT RUN (research R-16). No production fake is shipped.

The contract IDs follow [spec.md](../spec.md) `## Integration contracts`. C-17 and C-18 are added by this plan.

## 1 Module dependency graph

An arrow means "depends on the published `contract` package of". Nothing depends on `accommodation` except through `accommodation.contract`, and only occupancy does so.

```mermaid
flowchart LR
  accommodation --> identityC[identity.contract]
  accommodation --> studentC[student.contract]
  accommodation --> housingC[housing.contract]
  accommodation --> applicationC[application.contract]
  accommodation --> financeC[finance.contract]
  accommodation --> notificationC[2.08 contract]
  accommodation --> platform
  occupancy --> accommodationC[accommodation.contract]
  occupancy --> housingC
  application --> studentC
  application --> identityC
  housing --> identityC
  student --> identityC
```

**Rule (L-7).** When the producer already depends on the consumer, the consumer declares the interface and the producer implements it. Applied here:

| Interface | Declared in | Implemented by | Why not the other way |
| --- | --- | --- | --- |
| `RoomReservationProbe` (C-12) | `housing.contract` | accommodation | Accommodation depends on housing (C-06, C-17) |
| `AssignmentOverlapProbe` (C-13) | `application.contract` | accommodation | Accommodation depends on application (C-01, C-02) |
| `CurrentRoomProvider` (C-07) | `student.contract` | accommodation | Accommodation depends on student (C-03) |
| `ResidencyFactsPort` (C-09) | `finance.contract` | accommodation | Accommodation depends on finance (C-10) |
| Outcome source and audit scope (C-11, C-15) | 2.08's contract (A; package to be named) | accommodation | Accommodation implements the scope check; a D-owned feed would add 2.08 → accommodation and close a cycle |
| `ResidencyOccupancyQuery` (C-18) | `accommodation.contract` | accommodation | Accommodation does not depend on occupancy |

**Forbidden edges.** ArchUnit forbids each of these, as `housingNeverUsesAccommodation` already does for housing:

- housing, application, finance, student, identity or 2.08 → accommodation;
- accommodation → occupancy;
- platform → any module.

The existing `modulesAreFreeOfCycles` rule stays as it is.

## 2 Global lock order used by every D command

[DEC2] L-2, extended by DM-3 and DR-39, and accepted by [DEC5] L-17. It is in constitution §V since 2.3.0 (2.4.0 adds the `notification` tier), on `main`.

`role` → `user_account` → `student` (DR-39) → `staff_building_assignment` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (ascending id) → shared per-student key → C's finance tiers → publication fence → `assignment_outcome_sequence`

- A staff command rechecks the actor's building scope with `AccommodationScope.lockedOf` at tier `staff_building_assignment` (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-3).
- Within a tier, locks are taken in ascending UUID order.
- No callback ever takes an earlier tier.
- D's own rows (assignment, request, stay, clearance) are locked after the per-student key and before C's tiers.
- C's billing guard is one of C's tiers. Every D residency write takes it after D's rows ([DEC5] C-1). C's issuance, once it holds the guard, reads D's facts without row locks (DR-21).
- Every check runs as a fresh query after the locks are held, under READ COMMITTED.

## 3 Handoffs

### B ↔ D

| | C-01 `AllocationQueue` | C-02 `AllocationClaim` | C-13 `AssignmentOverlapProbe` |
| --- | --- | --- | --- |
| Producer → consumer | B → D | B → D | D implements → B consumes |
| Package | `application.contract` (name pending B's CQ-1) | same | `application.contract` (L-7; [DEC5] B-1) |
| Revision | r2 (`specs/013-s2-applications/contracts/allocation-queue.md`, PR #63), text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); r1 was PROPOSED 2026-12-03 ([APPC]) | r2, same approval. r2 takes D's request: no `Instant now` argument, clock read after the lock ([DEC2] B-2). `allocationClosesAt` is fixed once the intake is published, so the claim does not lock `intake` ([DEC9] Q8-B-2) | r2 declares it in `application.contract` (B-1); same approval |
| Inputs → outputs | `rankedCandidates(Instant at)` → `List<RankedCandidate>` (application id, revision, student, stay dates, score, position, intake closing instant, `blocked`) | `claim(applicationId, expectedRevision)` → `ClaimedApplication` (student, stay dates, revision) | `hasOverlappingAssignment(studentAccountId, LocalDate start, LocalDate endInclusive)` → boolean |
| Transaction and locks | No transaction needed; takes no lock; D never relies on it for correctness | `MANDATORY`. It is the first lock in D's allocation transaction (`application FOR UPDATE`, after `user_account` and `student` (DR-39, [DEC5])). It never starts or commits a transaction | Runs in B's transaction after B holds the per-student key; D takes no lock |
| Semantics | Order: score desc, application time asc, reference asc. Blocked candidates stay listed | Each check is fresh after the lock. A rollback of D's transaction restores the application exactly | Counts the reservation intervals of ALLOCATED and CHECKED_IN rows (BA-1), with the stay converted to business-zone instants. CANCELLED, CHECKED_OUT and any reversed state do not count. A legacy open-ended row overlaps everything after its start (CQ-5 answer, B-4 unconfirmed) |
| Freshness | Snapshot at call time; may be stale | Exact under the lock | Exact under B's key |
| Failure | Exception → D refuses with `ALLOCATION_HELD`; nothing written | `DomainException` codes mapped to D codes (R-14); D's transaction rolls back | Exception → B's transaction fails; D writes nothing |
| Permission scope | D calls it after `ROOM_ALLOCATE` and the room scope pass; no profile data returned | Same | No caller identity; returns a boolean only |
| Cross-owner tests | Queue order and blocked entry ([APPC] §7 row 9) | [APPC] §7 rows 1 to 7: claim and failure codes; claim at the closing instant; two concurrent claims; rollback after a claim; no transaction; edit racing claim | Overlap at the 30 June / 1 July boundary; CheckedIn beyond the expected end; Cancelled ignored; B's submit racing D's allocation on the shared key |
| Status | Text agreed ([DEC9] Q8-LD-1, Q8-D-1). Interface on `main` (PR #123, 2026-12-18, [DEC9] Q8-B-1); B's implementation on `main` (PR #194, 2026-12-28) | Same; B's implementation on `main` (PR #195, 2026-12-28) | Interface on `main` (PR #123); D's implementation `AssignmentOverlapProbeAdapter` on `main` (PR #131, T050) |

### C ↔ D

| | C-09 `ResidencyFactsPort` | C-10 `FinancialReadinessQuery` | C-6 finance change feed |
| --- | --- | --- | --- |
| Producer → consumer | D implements → C | C → D | C → D |
| Package | `finance.contract` | `finance.contract` | `finance.contract.FinanceReadinessChangeFeed`, a feed dedicated to D |
| Revision | C's v1 offer, now on `main` (PR #62): `ResidencyFactsPort` declared by C, with no implementation, plus `FinanceBillingGuard` and its adapter (section 3.1); not agreed; billing guard chosen ([DEC5] C-1) | v1 offer in `specs/015-s2-metering-billing/contracts/integration-v1.md` only. C-2 to C-4 agreed ([DEC5]). Since PR #253 (2026-12-29) C's text is `financial-readiness-query-v1.md`, with the Java interface on `main`, PROPOSED; D answered its questions ([DEC16]) | Decided by [DEC4] C-6 and agreed by C ([DEC5] C-6, no date). C's v1 is on `main` (PR #62) as `FinanceReadinessChangeFeed` with its adapter (FC-4); D's agreement to its text is not recorded |
| Inputs → outputs | Student, stay and room ids, a period and a known revision → effective check-in, check-out, transfer and correction segments with coverage and the stay revision | Trusted actor, student, stay, `scopeRevision` → whether positive debt exists, completeness, reason categories, `FinancialReference` | Cursor and batch limit 100 → immutable events (`eventId`, type, source revision, student, minimal context) and the next cursor |
| Transaction and locks | C's offer: "acquireBillingGuards joins outer transaction; D changes use same guard order". [DEC5] C-1 chose the billing guard: every D residency write takes it after D's rows, and C's issuance reads D's facts without row locks once it holds it (DR-21) | D holds the per-student key, the stay and the clearance rows before calling; C takes only later tiers and changes no D state | Read outside D's locks. Each event is then handled in its own D transaction: per-student key → stay → clearance → C's read path |
| Freshness | Exact for the given revision | One committed cut (`FinancialReference`) | At least once, in cursor order; D deduplicates on `eventId` |
| Failure | Incomplete coverage is returned, never a guess | Failure or incomplete → clearance stays PENDING; checkout is unaffected (006-06) | C unavailable → retried at the next poll; nothing changes |
| Permission scope | Finance minimum facts only | D's minimal projection: no amounts reach staff (BA-9) | Events carry no amounts |
| Cross-owner tests | Midnight transfer; late correction; overstay; revision mismatch | Debt paid → FINAL; incomplete → PENDING; posting racing finalization | Payment → FINAL after one poll; change after FINAL → one review item; duplicate delivery → one item; C down → no change |
| Status | Decided ([DEC5] C-1). The guard port is DELIVERED on `main`, with its schema in the master since PR #169 (FC-1 resolved); D cannot call it before the lock order of FC-2 is agreed. The facts port is implemented by D; C's reader still keys revisions by student (FC-5) | Decided in substance ([DEC5] C-2 to C-4); AGREED (records 29 and 31) and implemented on `main` by C; S5 calls it | Agreed ([DEC5] C-6); DELIVERED on `main` as v1 (FC-4). D consumes it only with C-10, in S5 |

**Retention.** C's `FinanceRetentionHolds v1` is a query that C offers to A, D and the archive owner: a source owner asks it before deleting its own records. It does not protect C's feed from pruning. Nothing is deleted in Sprint 2 (NOT §2.5), so the feed cannot lose an event that D has not read. Before any cleanup is enabled, C keeps feed events until every consumer's checkpoint has passed them, or returns a "cursor expired" answer on which D re-evaluates every PENDING clearance once. This is added to R-10 for C.

#### 3.1 C's delivery on `main`, checked on 2026-12-16

This is D's read-only review of what C merged in PR #62 (`main` @ `bbd8141`), against D's needs above. It records findings and proposals only. It does not record D's, C's or the lead's agreement to any revision. The questions are in the round-9 question sheet (Q9-*).

| `finance.contract` type | On `main` | What D does with it | Fit with D's design |
| --- | --- | --- | --- |
| `FinanceBillingGuard.lock(Set<UUID>)` with `FinanceBillingGuardAdapter` | Interface and adapter, tests `FinanceBillingGuardIT`, `FinanceBillingGuardAdapterTest` | S4 and S6 residency writes call it after the per-student key and D's rows ([DEC5] C-1) | Matches C-1. The adapter needs a read-write caller transaction and upserts one `finance_student_guard` row per student, sorted by unsigned UUID. FC-1 is resolved (PR #169); lock order affected by FC-2 |
| `ResidencyFactsPort.readFacts(studentIds, from, toExclusive, expectedRevisions)` → `ResidencyFactsBatch` (`ResidencySegment`, `Coverage`) | C's `ReadMonthlyRentHandler` uses it but is not wired | D implements it, as C-09 says | Shape matches L-7 (declared by C, implemented by D). Implemented by `ReadResidencyFactsHandler` on the terms of FC-5 (2026-12-28), listed below the findings |
| `FinanceReadinessChangeFeed.readAfter(position, limit)` → `ReadinessPage` (`ReadinessEvent`) | Interface and adapter. Written by C's adjustment and month-result writers | S5 job (C-16) polls it ([DEC4] C-6) | Matches [DEC5] C-6: cursor, `eventId`, student, `financeRevision`, `recordedAt`, `correctsEventId`, no amounts, limit 1 to 100. `highestPosition` is the last position returned (C's `external-handoff.md` §4). FC-4 |
| `FinancialReadinessQuery` (C-10) | Absent on 2026-12-16. Implemented since 2026-12-30 (`ReadStayFinancialReadinessHandler`) | S5 clearance | D's answers: [DEC16]; C's: record 29. D passes the stay's window: from the first held place (or the arrival, when earlier) to the final departure. FC-3 |
| `PostedBalanceQuery` | Interface and adapter | **None.** D does not use it | C's `posted-balance-v1.md` says that D consumes the separate readiness query, not this one: FC-3 |
| `EffectiveHousingFactsPort` | Interface only, used by the same unwired handler | Not assigned to D | C proposes D as its implementer (C's `external-handoff.md` §6, P08 Q09): FC-6 |
| `FinancialOutcomeFeed` | Interface and adapter | None (A's feed) | — |

| ID | Severity | Finding and locator | Counterexample | Proposed handling | Owner, question |
| --- | --- | --- | --- | --- | --- |
| FC-1 | RESOLVED 2026-12-25 (was HIGH, S4 runtime) | **Resolved by PR #169:** the master includes `finance/` after `accommodation/` and before `notification/`, and `FinanceMasterActivationIT` proves the fresh and upgrade orders. Q9-LD-1 needs no answer. As found on 2026-12-16: `backend/src/main/resources/db/changelog/db.changelog-master.xml` includes no `finance/` changesets. C records the same fact in `current-delivery-gaps.md` ("Production Finance schema activation"). `finance_student_guard` therefore does not exist in a database built from the master. | A D check-in that calls `FinanceBillingGuard.lock` fails with a missing-relation error against the production schema, so the arrival is refused. | D does not merge an S4 write that takes the guard until the lead adds `finance/` to the master in a reviewed order (after `student/`, since `finance_student_guard` has an FK to `student`). D's integration tests apply the finance prefix only if the lead accepts that as interim proof. Otherwise S4 tests are NOT RUN for the guard. | Lead and C, Q9-LD-1 |
| FC-2 | RESOLVED 2026-12-28 ([DEC15] Q9-LD-2, Q9-C-1; was MEDIUM, S4, S6 lock order) | The adapter inserts the first guard row of a student, and `fk_finance_student_guard_student_account_id` (`finance/000-finance-write-support.xml`) makes PostgreSQL take `FOR KEY SHARE` on the parent `student` row. That is the `student` tier, which comes before D's rows. The guard's Javadoc says "Callers must already hold any required student FK parent locks". D's lock rows for check-in, transfer, checkout and correction (plan §5) lock no `student` row. | A's `ProfileEvidenceWriteRepositoryAdapter` holds `student FOR UPDATE`. A D check-in that holds the per-student key and the assignment row waits on `student` from inside the finance tier. That is a later tier waiting on an earlier one, which §2 forbids ("no callback ever takes an earlier tier"). | **Proposed, not decided:** every D command that calls the guard first takes `student` at its own tier, before the per-student key. It can do that through `StudentEligibility.readLocked` (`user_account`, then `student`, `FOR SHARE`, [DEC5] DR-39), even where eligibility does not decide the outcome. A test makes A's writer hold `student FOR UPDATE` while D checks in, and expects D to wait before its key, not inside the finance tier. | D proposes; C and lead agree, Q9-C-1, Q9-LD-2 |
| FC-3 | RESOLVED 2026-12-30 (was HIGH, S5) | C-10 `FinancialReadinessQuery` is in `specs/015-s2-metering-billing/contracts/integration-v1.md` ("Readiness is financially ready only if sourceComplete=true, finalChargesComplete=true …") but has no Java type on `main`. `PostedBalanceQuery` covers only issued invoices, does not report final-charge completeness or the stay revision, and returns amounts. | A student checks out on 2026-12-20, and the December utility charge is not issued yet. `PostedBalanceQuery` shows no positive balance, so clearance built on it would become FINAL while `UNRESOLVED_FINAL_CHARGES` still applies (BA-9, 006-03). | OPEN-03 stays OPEN and S5 stays blocked. D does not build clearance on `PostedBalanceQuery`, and does not ship a fake readiness answer (R-16). **2026-12-30:** the interface is on `main` (PR #253) and D answered R-1 to R-6 and G-4 ([DEC16]). Later that day C's implementation reached `main`; `RealReadinessClearanceIT` proves S5 on it. | C, Q9-C-2 |
| FC-4 | INFO | `FinanceReadinessChangeFeed` matches [DEC5] C-6, as the table above shows. | — | D's S5 plan uses it as is. D's agreement to v1 is asked in Q9-D-1 and recorded only when D answers. | D, Q9-D-1 |
| FC-5 | AGREED 2026-12-28 as proposed ([DEC15] Q9-C-3; was MEDIUM, C-09 implementation) | `ReadMonthlyRentHandler.requireCoverage` requires the `expectedRevisions`, `coverage` and `revisions` maps to be keyed by the requested **student** ids. Its caller still names the argument `stayRevisions`. D's C-09 row, and [DEC5] C-2 ("C keys facts by its id"), key the revision by **stay**. The same handler accepts only the status strings `CheckedIn`, `Allocated`, `CheckedOut` and `Cancelled`, and throws "Unknown residency state" on any other value. D stores `ALLOCATED`, `CHECKED_IN`, `CHECKED_OUT` and `CANCELLED` (`accommodation/001-room-assignment.xml`), and S6 adds `REVERSED` (DM-10). The meaning of `heldPlace` is not defined in either feature. | (a) A student checks out on 2026-12-10 and checks in to a new stay on 2026-12-20. A revision keyed by student cannot pin both stays, and a revision keyed by stay fails C's `ids.containsAll(expected.keySet())`. (b) After S6, a reversed check-in segment returned with status `REVERSED` stops the whole month's rent calculation. | Before D writes the adapter, C and D agree in C's handoff: (1) the key of each map (proposed: stay id for `expectedRevisions` and `revisions`, student id for `coverage`, per C-2); (2) the wire status values and whether reversed segments are left out or sent; (3) the meaning of `heldPlace` (proposed: an ALLOCATED interval that holds capacity, never billable). D implements C-09 only after this is recorded. | C and D, Q9-C-3 |
| FC-6 | MEDIUM (ownership) | C's `external-handoff.md` §6 says "P08 Q09 proposes D for the historical adapter" of `EffectiveHousingFactsPort` (rent segments per room). D's plan assigns D only C-06, C-17 and the housing inventory contract ([DEC5] L-15, L-17). Room type and rent history belongs to housing, and the member guide asks for the owner's decision on "Sprint 2 delivery of deferred room-type/rent scheduling". | Without an owner, C's rent calculation cannot run, while D assumes housing supplies it. Both sides then wait on each other. | D does not take the adapter on by itself. The lead names its owner, and D takes it only as a reviewed housing change under [DEC4] L-13 with its own tasks. | Lead, Q9-LD-3 |
| FC-7 | LOW | None of C's v1 contracts on `main` has a recorded producer, consumer or lead agreement. C's own files say "v1 remains offered until owner review". | — | The agreement table keeps "—" for C's row and now names the revision on `main`. | C, D, lead |

**C-09 as implemented (2026-12-28, `ReadResidencyFactsHandler`, proved by `ResidencyFactsIT`):**

- `expectedRevisions` and `revisions` are keyed by stay id, `coverage` by student id. A revision is the decimal text of `residency_stay.revision`.
- Segments are `CheckedIn` (from the arrival to the recorded checkout; an overstay has no other end) and `Allocated` with `heldPlace` true (the bed held before that arrival). Reversed moves and arrivals are left out. `CheckedOut` and `Cancelled` are never sent.
- An assignment without an arrival belongs to no stay and is left out.
- The facts and the coverage end now at the latest. A period that has not begun is `MISSING`. The reader compares the coverage's end with its own period, as `ReadMonthlyRentHandler` does.
- A student with complete coverage and no segment did not live in a room during the period.
- An expected revision that differs marks its student `REVISION_MISMATCH`; the current facts and revisions are still returned. An expected stay that is unknown, or of a student who was not asked for, marks every requested student `MISSING`.
- `revisions` also holds stays that the caller did not expect, so the caller can see a new stay.

**C still has to change** `ReadMonthlyRentHandler#requireCoverage`: it requires the keys of `expectedRevisions` and `revisions` to be the student ids, so it refuses every answer of this port that holds a stay.

**C-09 room roster (FC-5 full-room scope), delivered 2026-12-30 by A under record 31:** `ResidencyRosterPort.readRoster(roomIds, from, toExclusive)` in `finance.contract`, implemented by `ReadResidencyRosterHandler` (accommodation). It lists every resident segment of the rooms, selected for billing or not, with the same segment rules as C-09; coverage and a `room-roster-v1:` revision are keyed by room. Pure read, no lock, joins the caller's transaction. FC-2 protocol as decided in record 31: the caller locks `student` only for the students it selects, at their own tier; unselected co-residents are pinned by the room revision, which Finance reads again under the selected guards before writing, refusing with a typed retry on a change. Details: `specs/015-s2-metering-billing/contracts/monthly-room-utility.md`. Proved by `ResidencyRosterIT`.

### A ↔ D (A: 2.03 and 2.08)

| | C-03 `StudentEligibility` | C-04 `AccommodationScope` | C-07 `CurrentRoomProvider` | C-11 and C-15 (2.08) |
| --- | --- | --- | --- | --- |
| Producer → consumer | A → B, D | A → D | D implements → A (`student.contract`) | D implements → 2.08 (A) |
| Revision | A's C-01 r1.1, AGREED (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1); on `main` (PR #47) | A's C-03, agreed (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-3); on `main` (PR #82) | Interface exists: `Optional<CurrentRoom> forAccount(UUID accountId, LocalDate today)` | Declared by A on `main` (PR #119). D delegated both implementations to A (`backend/docs/reviews/sprint2/22-approval-record-s2-f17.md` D-2) |
| Inputs → outputs | Student account id → account Active, profile approved, enrollment (STUDYING or not), coverage | Staff account id → `Scope(buildings, revision)` | Account and today → building and room label | Outcome source: cursor and limit 100 → outcomes in sequence order and the next cursor. Scope check: staff account and audit-entry reference → in scope or not |
| Transaction and locks | Decided ([DEC5] DR-39): a locked variant inside the caller's transaction takes `user_account FOR SHARE`, then `student FOR SHARE`; A's deactivation and enrollment writes take the same rows `FOR UPDATE` | `of` once per request, without a lock; every staff write then rechecks with `lockedOf` inside its transaction, at tier `staff_building_assignment`, before `application` and `building` (X-3) | Joins the caller's read-only transaction; takes no lock | Read-only, no lock; outcomes are visible only after commit, in commit order |
| Freshness | Exact under the lock (DR-39) | Per request; a change applies from the next request (ACC `### 5.14`) | Current | Committed data only |
| Failure | Unavailable → `ALLOCATION_HELD`; nothing written (P-04) | Unavailable → the request is refused; never treated as campus-wide | Not registered until OPEN-11, so `ReadHomeHandler` keeps `UNASSIGNED` | Exception to 2.08; D state is unaffected |
| Permission scope | Minimum eligibility facts, no profile data | Accommodation Staff only | The student's own room only | Scope check: in scope when at least one room the entry affects is in the staff member's scope (P-11); reveals nothing else |
| Cross-owner tests | Deactivation racing allocation (DR-39); enrollment change after allocation shows in the review list | Scope change applies on the next request without sign-out; out-of-scope record → 404 | Overstaying resident still has a room (A-5); home stays `UNASSIGNED` until OPEN-11 | Feed order equals commit order under two concurrent writers; duplicates deduplicated; scope true and false cases |
| Status | Delivered (OPEN-13) | Delivered (OPEN-02) | Implemented by D and off by default (T140); waiting for A's change (OPEN-11) | C-15 implemented on `main` (PR #168); C-11 not implemented, waits for D's S3 schema (OPEN-23) |

### Housing (written by D under [DEC4] L-13, reviewed by the lead)

| | C-06 `RoomCapacityLock` | C-17 `RoomDirectoryQuery` (new) | C-12 `RoomReservationProbe` |
| --- | --- | --- | --- |
| Direction | housing → accommodation | housing → accommodation | accommodation implements → housing |
| Signature (proposed) | `RoomCapacityFacts lock(Set<UUID> roomIds, Instant from, Instant until)`; and `read(…)` with the same arguments and facts but no lock, added while writing S3 for the T-1 list and for the wider intervals of higher-ranked candidates | `Map<UUID, RoomLabel> labels(Set<UUID> roomIds)` | Existing: `boolean hasBlockingReservation(UUID roomId, LocalDate today)` |
| Transaction and locks | `MANDATORY`. Takes buildings `FOR SHARE`, then room types associated over the interval `FOR SHARE`, then rooms `FOR NO KEY UPDATE`, each tier in ascending id; then reads the facts. No callback. A row that only references a room (an invoice line, a meter assignment) does not wait for this lock, so a writer that depends on the room's status, type or free beds takes a room lock itself. A type that joins the interval while the room lock is awaited cannot be locked in order any more, so the call fails as contention (`409 CONCURRENT_RETRY`) | Read-only, no lock; joins the caller's transaction | Called by housing after `building FOR SHARE` and the room's write lock (`PESSIMISTIC_WRITE`, on PostgreSQL `FOR NO KEY UPDATE`); joins that transaction |
| Output | Per room: status, building id, type segments with status, capacity segments over `[from, until)` | Building id and code, floor (string), room number, room status ([DEC7] Q-R6-1); also for Inactive rooms | Unchanged semantics: every CheckedIn row blocks; an Allocated row blocks while its expected end is null or not before today |
| Failure | Unknown room → D refuses `ROOM_NOT_ALLOCATABLE` or `NOT_FOUND` | Missing label → `NOT_FOUND` for that record | — |
| Tests | Allocation racing a status change to UnderMaintenance (DR-07); allocation racing a capacity revision; two allocations in different rooms of one building proceed concurrently | Inactive room label still returned (008-01) | 009-05: command-written rows give the Sprint 1 results |
| Status | Design accepted ([DEC5] L-17, AR-1); written on the draft S3 branch (`housing.contract.RoomCapacityLock`, 2026-12-26); the lead still reviews the code and the added `read` ([DEC12] Q12-LD-2). L-17 accepted the room tier as `FOR UPDATE`; the change to `FOR NO KEY UPDATE` waits for the owner's approval (R-03) | Design accepted ([DEC5] L-15); D writes it in S1 | Implemented (S1-F04) |

### Platform (written by D or B under [DEC4] L-13, reviewed by the lead)

| | C-14 per-student key | C-16 scheduler |
| --- | --- | --- |
| Proposed form | `platform.persistence.lock.TransactionKeyLock.lock(String namespace, UUID key)`; `pg_advisory_xact_lock` on a 64-bit hash; `MANDATORY` | `platform.config.SchedulingConfig` with `@EnableScheduling`, active only when `dms.scheduling.enabled=true` |
| Users | B (submit, edit) and D (every assignment write), namespace `student-residency` | D's finance-feed poller first; later 2.08's feed consumers |
| Tests | Two transactions on one key serialize; different keys do not; the lock is released at commit and at rollback | Scheduling is off in the `test` profile; the poller is called directly |
| Status | Design accepted ([DEC5] L-15); written in S1 | Design accepted ([DEC5] L-17); written in S5 |

### Occupancy (switch made by D under [DEC4] L-13)

| | C-18: `ResidencyOccupancyQuery` and housing's `RoomInventoryQuery` |
| --- | --- |
| Direction | `accommodation.contract` → occupancy, and `housing.contract` → occupancy |
| Residency | `staysAt(Set<UUID> roomIds, Instant at)` → per room, the assignments that have started and not ended: reserved from, last reserved day, arrival, departure, cancellation. No student is named. `REVERSED` rows never took effect and are left out |
| Inventory | `RoomInventoryQuery` in housing ([DEC5] L-17, plan G-5): `rooms(selection, roomStatus, day)` with the type, status and beds in effect on the day; `rents(selection)` and `beds(selection)`, every past, present and scheduled value. The selection is the campus or a set of buildings, and optionally one building code. Rooms of a deleted building are left out |
| Change from the sketch | The sketch returned two counts from the reservation and residence intervals. The contract returns dated facts instead, and occupancy counts them with its approved S1-F05 rules, which stay in one place. By those rules a resident who stays past the last day still takes a bed until the actual departure; the reservation interval alone would have freed it |
| Consumer | `LiveOccupancyReadRepositoryAdapter` in occupancy. It is the source unless `dms.occupancy.synthetic=true`. With that property set outside a development profile there is no source (`UNAVAILABLE`), as before. The API field `source` gains the value `LIVE`, and `roomId` is set |
| Tests | `RoomInventoryQueryIT`, `LiveOccupancyIT` (real 2.05 commands against a tally of the stored statuses), `OccupancySourceProfileTest` |
| Status | Written by D on 2026-12-27, **not reviewed yet**: the lead reviews both contracts, and the frontend lead the new `source` value. It supplies the live source that AC-S1-F05-001-01, 001-06 and 001-09 were blocked on; their status is unchanged until they are accepted. AC-S1-F05-002-04 (the student's own room) is not part of it: it needs C-07 |

## 4 Agreement table

| Contract | Revision | Producer | Consumer | Lead | Date |
| --- | --- | --- | --- | --- | --- |
| C-01, C-02, C-13 | r2 by B (`specs/013-s2-applications/contracts/allocation-queue.md`, PR #63); decided in substance ([DEC5] B-1, B-4, B-5) | B (r2 author; B's own entry in its agreement row is B's to make) | D: "A" ([DEC9] Q8-D-1) | "A" ([DEC9] Q8-LD-1) | 2026-12-16, relayed, no name |
| C-09, C-10, C-6 feed | C's v1 on `main` (PR #62): `ResidencyFactsPort`, `FinanceBillingGuard` and `FinanceReadinessChangeFeed`. C-10 is offered in text only (section 3.1). Decided in substance ([DEC5] C-1 to C-4, C-6) | — | — | — | — |
| C-03, C-04 | A's C-01 r1.1 and A's C-03 | A | D (and B for C-03): "Đồng ý" at `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1 and X-3 | Not recorded for these revisions | 2026-12-06 |
| C-11, C-15 | declared on `main` (PR #119); C-15 implemented (PR #168) | — | — | — | — |
| C-06, C-17 | this file | D, writing in housing ([DEC4] L-13) | D | "Đồng ý" ([DEC5] L-17 for C-06, L-15 for C-17); the architect's G2 ([DEC5] AR-1) | 2026-12-06, relayed, no name |
| C-14, C-16 | this file | D, writing in platform ([DEC4] L-13) | B and D (C-14); D (C-16) | "Đồng ý" ([DEC5] L-15 for C-14, L-17 for C-16) | 2026-12-06, relayed, no name |

Rows are filled only from a recorded human decision. For B's, C's and A's contracts, the producer and consumer columns wait for the published revision.

[DEC2]: ../../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
[DEC3]: ../../../backend/docs/reviews/sprint2/02-approval-record-s2-f14.md
[DEC4]: ../../../backend/docs/reviews/sprint2/03-approval-record-s2-f14.md
[DEC5]: ../../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC7]: ../../../backend/docs/reviews/sprint2/16-approval-record-s2-f14.md
[DEC9]: ../../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
[DEC12]: ../../../backend/docs/reviews/sprint2/23-approval-record-s2-f14.md
[DEC15]: ../../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md
[DEC16]: ../../../backend/docs/reviews/sprint2/28-approval-record-s2-f14.md
