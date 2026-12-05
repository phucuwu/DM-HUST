# S2-F14 dependency contracts (cross-module handoffs)

**Feature** S2-F14 (D, `accommodation`) · **Date** 2026-12-05 · **Status:** PROPOSAL. Nothing here is agreed. A contract is agreed only when its producer, its consumer and the lead record approval in the contract's own revision table. Until then D tests against a test-scope double and reports the real cross-owner check NOT RUN (research R-16). No production fake is shipped.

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

[DEC2] L-2, extended by DM-3. The lead still delivers the constitution text (R-01).

`role` → `user_account` → (`student`, proposed by DR-39) → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (ascending id) → shared per-student key → C's finance tiers → publication fence → `assignment_outcome_sequence`

- Within a tier, locks are taken in ascending UUID order.
- No callback ever takes an earlier tier.
- D's own rows (assignment, request, stay, clearance) are locked after the per-student key and before C's tiers.
- Every check runs as a fresh query after the locks are held, under READ COMMITTED.

## 3 Handoffs

### B ↔ D

| | C-01 `AllocationQueue` | C-02 `AllocationClaim` | C-13 `AssignmentOverlapProbe` |
| --- | --- | --- | --- |
| Producer → consumer | B → D | B → D | D implements → B consumes |
| Package | `application.contract` (name pending B's CQ-1) | same | `application.contract` (L-7; B-1 unanswered) |
| Revision | r1 PROPOSED 2026-12-03 ([APPC]) | r1 PROPOSED; D asks r2: no `Instant now` argument, clock read after the lock ([DEC2] B-2) | Proposed by D; replaces [APPC] §6 |
| Inputs → outputs | `rankedCandidates(Instant at)` → `List<RankedCandidate>` (application id, revision, student, stay dates, score, position, intake closing instant, `blocked`) | `claim(applicationId, expectedRevision)` → `ClaimedApplication` (student, stay dates, revision) | `hasOverlappingAssignment(studentAccountId, LocalDate start, LocalDate endInclusive)` → boolean |
| Transaction and locks | No transaction needed; takes no lock; D never relies on it for correctness | `MANDATORY`. It is the first lock in D's allocation transaction (`application FOR UPDATE`, after `user_account`/`student` if DR-39 is accepted). It never starts or commits a transaction | Runs in B's transaction after B holds the per-student key; D takes no lock |
| Semantics | Order: score desc, application time asc, reference asc. Blocked candidates stay listed | Each check is fresh after the lock. A rollback of D's transaction restores the application exactly | Counts the reservation intervals of ALLOCATED and CHECKED_IN rows (BA-1), with the stay converted to business-zone instants. CANCELLED, CHECKED_OUT and any reversed state do not count. A legacy open-ended row overlaps everything after its start (CQ-5 answer, B-4 unconfirmed) |
| Freshness | Snapshot at call time; may be stale | Exact under the lock | Exact under B's key |
| Failure | Exception → D refuses with `ALLOCATION_HELD`; nothing written | `DomainException` codes mapped to D codes (R-14); D's transaction rolls back | Exception → B's transaction fails; D writes nothing |
| Permission scope | D calls it after `ROOM_ALLOCATE` and the room scope pass; no profile data returned | Same | No caller identity; returns a boolean only |
| Cross-owner tests | Queue order and blocked entry ([APPC] §7 row 9) | [APPC] §7 rows 1 to 7: claim and failure codes; claim at the closing instant; two concurrent claims; rollback after a claim; no transaction; edit racing claim | Overlap at the 30 June / 1 July boundary; CheckedIn beyond the expected end; Cancelled ignored; B's submit racing D's allocation on the shared key |
| Status | Waiting for B-1, B-4, B-5 (OPEN-01) | Same | Same |

### C ↔ D

| | C-09 `ResidencyFactsPort` | C-10 `FinancialReadinessQuery` | C-6 finance change feed |
| --- | --- | --- | --- |
| Producer → consumer | D implements → C | C → D | C → D |
| Package | `finance.contract` | `finance.contract` | `finance.contract` (`FinancialOutcomeFeed` opened to D, or a dedicated feed) |
| Revision | C's v1 offer (`external-handoff.md`, branch `feat/s2-metering-billing`); not agreed | v1 offer; not agreed | Decided by [DEC4] C-6; C's revision of its handoff pending (R-10) |
| Inputs → outputs | Student, stay and room ids, a period and a known revision → effective check-in, check-out, transfer and correction segments with coverage and the stay revision | Trusted actor, student, stay, `scopeRevision` → whether positive debt exists, completeness, reason categories, `FinancialReference` | Cursor and batch limit 100 → immutable events (`eventId`, type, source revision, student, minimal context) and the next cursor |
| Transaction and locks | C's offer: "acquireBillingGuards joins outer transaction; D changes use same guard order". The billing guard versus revisions choice is open (C-1, OPEN-15, DR-21) | D holds the per-student key, the stay and the clearance rows before calling; C takes only later tiers and changes no D state | Read outside D's locks. Each event is then handled in its own D transaction: per-student key → stay → clearance → C's read path |
| Freshness | Exact for the given revision | One committed cut (`FinancialReference`) | At least once, in cursor order; D deduplicates on `eventId` |
| Failure | Incomplete coverage is returned, never a guess | Failure or incomplete → clearance stays PENDING; checkout is unaffected (006-06) | C unavailable → retried at the next poll; nothing changes |
| Permission scope | Finance minimum facts only | D's minimal projection: no amounts reach staff (BA-9) | Events carry no amounts |
| Cross-owner tests | Midnight transfer; late correction; overstay; revision mismatch | Debt paid → FINAL; incomplete → PENDING; posting racing finalization | Payment → FINAL after one poll; change after FINAL → one review item; duplicate delivery → one item; C down → no change |
| Status | Blocked: OPEN-15 | Blocked: OPEN-03 | Mechanism decided; delivery by C |

**Retention.** C's `FinanceRetentionHolds v1` is a query that C offers to A, D and the archive owner: a source owner asks it before deleting its own records. It does not protect C's feed from pruning. Nothing is deleted in Sprint 2 (NOT §2.5), so the feed cannot lose an event that D has not read. Before any cleanup is enabled, C keeps feed events until every consumer's checkpoint has passed them, or returns a "cursor expired" answer on which D re-evaluates every PENDING clearance once. This is added to R-10 for C.

### A ↔ D (A: 2.03 and 2.08)

| | C-03 `StudentEligibility` | C-04 `AccommodationScope` | C-07 `CurrentRoomProvider` | C-11 and C-15 (2.08) |
| --- | --- | --- | --- | --- |
| Producer → consumer | A → B, D | A → D | D implements → A (`student.contract`) | D implements → 2.08 (A) |
| Revision | None offered (A-1, OPEN-13) | None (A-2, OPEN-02) | Interface exists: `Optional<CurrentRoom> forAccount(UUID accountId, LocalDate today)` | None (OPEN-23) |
| Inputs → outputs | Student account id → account Active, profile approved, enrollment (STUDYING or not), coverage | Staff account id → building ids, `scopeRevision` | Account and today → building and room label | Outcome source: cursor and limit 100 → outcomes in sequence order and the next cursor. Scope check: staff account and audit-entry reference → in scope or not |
| Transaction and locks | DR-39 proposal: a locked variant inside the caller's transaction takes `user_account FOR SHARE`, then `student FOR SHARE`; A's deactivation and enrollment writes take the same rows `FOR UPDATE` | Read once per request before any lock; never inside D's lock section | Joins the caller's read-only transaction; takes no lock | Read-only, no lock; outcomes are visible only after commit, in commit order |
| Freshness | Exact under the lock (if DR-39 is accepted); otherwise a snapshot | Per request; a change applies from the next request (ACC `### 5.14`) | Current | Committed data only |
| Failure | Unavailable → `ALLOCATION_HELD`; nothing written (P-04) | Unavailable → the request is refused; never treated as campus-wide | Not registered until OPEN-11, so `ReadHomeHandler` keeps `UNASSIGNED` | Exception to 2.08; D state is unaffected |
| Permission scope | Minimum eligibility facts, no profile data | Accommodation Staff only | The student's own room only | Scope check: in scope when at least one room the entry affects is in the staff member's scope (P-11); reveals nothing else |
| Cross-owner tests | Deactivation racing allocation (DR-39); enrollment change after allocation shows in the review list | Scope change applies on the next request without sign-out; out-of-scope record → 404 | Overstaying resident still has a room (A-5); home stays `UNASSIGNED` until OPEN-11 | Feed order equals commit order under two concurrent writers; duplicates deduplicated; scope true and false cases |
| Status | Blocked: OPEN-13 | Blocked: OPEN-02 | Blocked: OPEN-11 | Blocked: OPEN-23 |

### Housing (written by D under [DEC4] L-13, reviewed by the lead)

| | C-06 `RoomCapacityLock` | C-17 `RoomDirectoryQuery` (new) | C-12 `RoomReservationProbe` |
| --- | --- | --- | --- |
| Direction | housing → accommodation | housing → accommodation | accommodation implements → housing |
| Signature (proposed) | `RoomCapacityFacts lock(Set<UUID> roomIds, Instant from, Instant until)` | `Map<UUID, RoomLabel> labels(Set<UUID> roomIds)` | Existing: `boolean hasBlockingReservation(UUID roomId, LocalDate today)` |
| Transaction and locks | `MANDATORY`. Takes buildings `FOR SHARE`, then room types associated over the interval `FOR SHARE`, then rooms `FOR UPDATE`, each tier in ascending id; then reads the facts. No callback | Read-only, no lock; joins the caller's transaction | Called by housing after `building FOR SHARE` and `room FOR UPDATE`; joins that transaction |
| Output | Per room: status, building id, type segments with status, capacity segments over `[from, until)` | Building id and name, floor, room number, room status; also for Inactive rooms | Unchanged semantics: every CheckedIn row blocks; an Allocated row blocks while its expected end is null or not before today |
| Failure | Unknown room → D refuses `ROOM_NOT_ALLOCATABLE` or `NOT_FOUND` | Missing label → `NOT_FOUND` for that record | — |
| Tests | Allocation racing a status change to UnderMaintenance (DR-07); allocation racing a capacity revision; two allocations in different rooms of one building proceed concurrently | Inactive room label still returned (008-01) | 009-05: command-written rows give the Sprint 1 results |
| Status | Owner decided (D); design pending architect review (DR-07) | Proposed by this plan | Implemented (S1-F04) |

### Platform (written by D or B under [DEC4] L-13, reviewed by the lead)

| | C-14 per-student key | C-16 scheduler |
| --- | --- | --- |
| Proposed form | `platform.persistence.lock.TransactionKeyLock.lock(String namespace, UUID key)`; `pg_advisory_xact_lock` on a 64-bit hash; `MANDATORY` | `platform.config.SchedulingConfig` with `@EnableScheduling`, active only when `dms.scheduling.enabled=true` |
| Users | B (submit, edit) and D (every assignment write), namespace `student-residency` | D's finance-feed poller first; later 2.08's feed consumers |
| Tests | Two transactions on one key serialize; different keys do not; the lock is released at commit and at rollback | Scheduling is off in the `test` profile; the poller is called directly |

### Occupancy (switch made by D under [DEC4] L-13)

| | C-18 `ResidencyOccupancyQuery` (sketch) |
| --- | --- |
| Direction | `accommodation.contract` → occupancy |
| Shape | For an instant and a set of rooms: reserved count (reservation interval) and physical count (residence interval) per room |
| Status | Isolated slice. It needs a housing read contract for the room inventory, capacity and rent history that the synthetic adapter reads today; that contract is not proposed yet. It realizes AC-S1-F05-001-01 and 002-04; their status changes only in the delivering PR |

## 4 Agreement table

| Contract | Revision | Producer | Consumer | Lead | Date |
| --- | --- | --- | --- | --- | --- |
| C-01, C-02, C-13 | r2 (to be written by B) | — | — | — | — |
| C-09, C-10, C-6 feed | v1 offer | — | — | — | — |
| C-03, C-04 | none | — | — | — | — |
| C-11, C-15 | none | — | — | — | — |
| C-06, C-17 | proposal (this file) | — | — | — | — |
| C-14, C-16 | proposal (this file) | — | — | — | — |

No row is filled in by an agent.
