# Contract: ranked queue, allocation claim and overlap probe (B ↔ D)

**Revision:** r2, 2026-12-06, updated the same day for DR-39 and A's C-01, and on 2026-12-07 for C-01 and C-14 status · **Owner of the queue and claim:** B, S2-F13 (WBS 2.04) · **Owner of the overlap probe implementation:** D, S2-F14 (WBS 2.05)
**Status:** AGREED. The lead approved the r2 text (Q8-LD-1) and D agreed (Q8-D-1) on 2026-12-16; B confirmed B-2, B-3 and B-6 on 2026-12-17. Nothing here is implemented.

This answers OPEN-01 of `specs/014-s2-allocation-residency/spec.md` (D's C-01, C-02 and C-13) and OPEN-03 and OPEN-04 of `specs/013-s2-applications/spec.md`. It is an in-process Java contract between modules of the monolith, not an HTTP API. D maps its failures to HTTP responses.

## Changes from r1

| Item | r1 | r2 | Basis |
| --- | --- | --- | --- |
| Overlap check against assignments (§6) | Method in D's `accommodation.contract`, called by B | `AssignmentOverlapProbe` declared in `application.contract`, implemented by D | B-1 answered A by B on 2026-12-06; lead rule L-7 |
| Claim time | `claim(applicationId, expectedRevision, now)` | `claim(applicationId, expectedRevision)`; the claim reads the injected `Clock` after locking the application | B-2 "A", confirmed by B on 2026-12-17; DR-23 of S2-F14 |
| Per-student key | Open (CQ-2) | Platform advisory transaction lock on a namespace and the student UUID, after `room` in the global order | B-3 "A", confirmed by B on 2026-12-17; L-2 |
| Inactive account | Not checked by the claim | Claim refuses `ACCOUNT_INACTIVE` | B-6 "Đồng ý", confirmed by B on 2026-12-17; BA-5 "A" |
| Eligibility read | A's contract, shape open | `StudentEligibility`: `readLocked` first in B's commands and in D's allocation; `read` inside the claim; `readAll` for the queue | DR-39 "A"; C-01 agreed (07 X-1) |
| Overlap states (CQ-5) | Open | Allocated and CheckedIn reservation intervals only | B-4 confirmed by B on 2026-12-06 |
| `preferences` (CQ-4) | `List<String>` | One advisory free-text `String` | B-5 confirmed by B on 2026-12-06 |
| Lock order (§5) | B's draft order | Global order L-2 with a `student` tier after `user_account` | L-2 "A"; DR-39 "A"; L-17 "Đồng ý"; constitution 2.3.0 (07 O-1) |

Decision IDs B-1 to B-6, BA-5, L-2 and L-7 are recorded in `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`, and DR-39 and L-17 in `05-approval-record-s2-f14.md`, on branch `docs/s2-f05-spec` (not yet on `main`). The eligibility interface is A's `StudentEligibility` (C-01 r1, `specs/012-s2-account-administration/contracts/student-eligibility.md` on `main`), agreed in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1 and implemented on `main` (#47). B's own answers of 2026-12-06 are in [../approval-record.md](../approval-record.md).

## 1 What each side owns

| Concern | Owner |
| --- | --- |
| Applications, intakes, review, ranking, appeals, the queue, the "allocated" marker, and the `AllocationQueue`, `AllocationClaim` and `AssignmentOverlapProbe` interfaces | B |
| Room matching, eligibility of a candidate for a specific room, skip records, assignments, capacity, cancellation, and the `AssignmentOverlapProbe` implementation | D |
| The transaction that allocates (claim + assignment) | D |
| Student eligibility data (account, profile, enrollment) | A, read by both through `StudentEligibility` (C-01) |
| The per-student advisory lock helper | D: `platform.persistence.lock.TransactionKeyLock` (C-14, L-15) |

`accommodation` depends on `application.contract`; `application` never depends on `accommodation` (L-7). B never reads `room_assignment`; D never reads or writes B's tables.

## 2 Queue read: `AllocationQueue`

Package `vn.edu.hust.dmhust.modules.application.contract` (module `application`, L-10).

```java
public interface AllocationQueue {

  /** The shared ranked queue at {@code at}, best candidate first. */
  List<RankedCandidate> rankedCandidates(Instant at);

  record RankedCandidate(
      UUID applicationId,
      long revision,
      String reference,
      UUID studentAccountId,
      UUID intakeId,
      LocalDate stayStart,          // inclusive
      LocalDate stayEnd,            // inclusive
      String preferences,           // advisory free text, may be null (B-5, RES-Q05)
      int score,                    // 0..2
      Instant applicationTime,
      int position,                 // 1-based within the returned list
      Instant allocationClosesAt,   // the candidate's own intake
      Optional<BlockReason> blocked) {}

  enum BlockReason { NOT_STUDYING, ACCOUNT_INACTIVE }
}
```

Rules:

- **Members.** Approved, not allocated, not withdrawn applications of every intake whose `allocationClosesAt` is after `at` and whose first ranking has run (F13-BA-13: every timely application has a result, or the review deadline has passed). Candidates leave at `allocationClosesAt` (F13-BA-14). Since a new intake opens only after the previous one's allocation closes (F13-BA-08), the list holds at most one intake's candidates; the method and its order do not change.
- **Order.** `score` descending, then `applicationTime` ascending, then `reference` ascending. `position` follows that order. No other ordering exists and no caller can change it (APP-Q03).
- **Blocked candidates stay listed.** A candidate who is no longer STUDYING, or whose account is Inactive, keeps their position with `blocked` set, so D can record why a higher-ranked candidate was skipped. `blocked` comes from `StudentEligibility.readAll`, a snapshot without locks. A claim for them is refused (§3). Their approval is not cancelled; after reactivation or a return to STUDYING they can be allocated before the cutoff (BA-5).
- **No room logic.** The list says nothing about which rooms suit a candidate; D decides that and records skips.
- **Read-only and unlocked.** The read takes no lock. D must not rely on it for correctness; the claim rechecks everything under lock.
- **Reads without eligibility (addition to r2, not yet agreed).** Three more reads follow the same membership and order and do not call `StudentEligibility`, so `blocked` is always empty in what they return. D reads eligibility itself (C-01), only for the candidates it shows or passes over. `rankedOrder(at)` is the whole queue. `queued(at, applicationId)` is one candidate, with `position` 0 because it is not calculated. `rankedAbove(at, candidate)` is the part of the queue above a candidate, with its positions, also when that candidate has just been claimed. `rankedCandidates` and the claim are unchanged. B, D and the lead have not recorded an answer to this addition.
- **Privacy.** The record carries no profile data or evidence. D reads what it needs about the student through A's contract.

## 3 Claim inside D's transaction: `AllocationClaim`

```java
public interface AllocationClaim {

  /**
   * Marks the application allocated and locks it against student edits, inside the caller's
   * transaction. Throws DomainException and changes nothing when a check fails.
   */
  ClaimedApplication claim(UUID applicationId, long expectedRevision);

  record ClaimedApplication(
      UUID applicationId,
      long revision,
      UUID studentAccountId,
      UUID intakeId,
      LocalDate stayStart,
      LocalDate stayEnd,
      Instant claimedAt) {}
}
```

Behavior, in order:

1. **Requires an active transaction.** Called without one, it fails at once and changes nothing. It never opens or commits its own transaction.
2. Locks the application row FOR UPDATE. This is the first lock of D's allocation transaction that belongs to B (L-2 tier `application`).
3. **Reads the time from the injected `Clock` after the lock is held** (B-2). A claim that waited for a competing claim therefore sees the real time.
4. Checks, each a fresh read after the lock (ERD v1 §11 general rules):

| Check | Failure code (`DomainException` kind CONFLICT unless noted) |
| --- | --- |
| Application exists | `APPLICATION_NOT_FOUND` (kind NOT_FOUND) |
| `revision == expectedRevision` | `APPLICATION_REVISION_CHANGED` |
| Status is Approved | `APPLICATION_NOT_APPROVED` |
| Not already allocated | `APPLICATION_ALREADY_ALLOCATED` |
| Clock time from step 3 is before the intake's `allocationClosesAt` | `ALLOCATION_CLOSED` |
| Student account is Active (`StudentEligibility.read`) | `ACCOUNT_INACTIVE` |
| Student is STUDYING (`StudentEligibility.read`) | `STUDENT_NOT_STUDYING` |

5. On success: records the allocated marker and `claimedAt` on the application, increments its revision and returns the claimed facts. From then on B refuses student edits and withdrawal (AC-S2-F13-004-03, 004-05) and the application leaves the queue.
6. **Rollback is complete.** If D's transaction later fails (no capacity, room unavailable, any error), the rollback restores the application exactly: unallocated, same revision, editable, back in the queue (AC-S2-F13-007-04). B writes nothing outside D's transaction.

**Eligibility in the claim (DR-39).** D calls `StudentEligibility.readLocked` as the first lock of its allocation transaction, before the claim. It holds `user_account` and `student` FOR SHARE until commit, so a deactivation or enrollment change waits or is waited for. The claim then reads the same facts with `read` in the same transaction. The claim never calls `readLocked` itself: that would take `user_account` and `student` after `application`, against the global order.

D's side (recorded for completeness, owned by D): after its last room lock D rechecks `allocationClosesAt` against the clock again before writing (B-2, DR-23).

Guarantees:

- One application is allocated at most once, also under concurrent claims (AC-S2-F13-007-03).
- No queue consumption without the reservation in the same commit, and no reservation for a stale candidate.
- The revision changes on every student edit, withdrawal, review decision, appeal decision, evidence-triggered re-review and claim, so a candidate read before any of these is refused.

## 4 After allocation

- **Cancellation (2.05).** B is not called. The application stays allocated and never re-enters the queue (AC-S2-F13-006-07, D's AC-S2-F14-004-05). A new stay needs a new application in an open window.
- **Edits and withdrawal.** B refuses them using its own marker; it does not ask D.
- There is deliberately no "release" or "requeue" method.

## 5 Locks and transactions

Global order L-2 with DR-39 and L-17 (constitution §V, 2.3.0): `role` → `user_account` → `student` → `staff_building_assignment` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (ascending id) → shared per-student residency key → accommodation rows → finance tiers → publication fence → `assignment_outcome_sequence`. A transaction skips the tiers it does not need; ascending key within a tier; never an earlier tier after a later one.

- **Per-student key (B-3).** A platform advisory transaction lock (`pg_advisory_xact_lock`) on a fixed namespace and the student's account UUID. B and D call the same platform helper, so "no overlapping active application" (B), "no overlapping assignment" (D) and the probe in §6 serialize. The helper is D's `platform.persistence.lock.TransactionKeyLock` (C-14, design accepted at L-15 in `05-approval-record-s2-f14.md`).
- D's allocation: `readLocked` (`user_account`, `student`) → claim (`application`) → housing locks → per-student key, all in D's transaction.
- B's submission: `readLocked` (`user_account`, `student`) → per-student key; it inserts a new application.
- B's edit: `readLocked` → `intake` FOR SHARE → `application` → per-student key.
- B's approval: `readLocked` → `application` (STUDYING at review, AC-S2-F13-005-02). Rejection takes only `application`.
- B's withdrawal, appeal filing and appeal decision: `application` (→ appeal) only; they read no eligibility.
- B never takes a housing lock, so no cycle exists.

## 6 Overlap probe: `AssignmentOverlapProbe` (B declares, D implements)

```java
// in application.contract, implemented by D in accommodation.infrastructure (L-7)
public interface AssignmentOverlapProbe {

  /** Whether the student holds a reservation overlapping [start, endInclusive]. */
  boolean hasOverlappingAssignment(UUID studentAccountId, LocalDate start, LocalDate endInclusive);
}
```

Semantics (B-4):

- Counts the reservation intervals of ALLOCATED and CHECKED_IN assignments of that student, with the stay converted to business-zone instants. CANCELLED, CHECKED_OUT and any reversed state do not count.
- A CheckedIn assignment counts at least through its expected end date, per D's BA-1 reservation interval.
- Every assignment created by 2.05 has an end date. A legacy row without one overlaps everything after its start.
- Called by B inside B's transaction after B holds the per-student key; the probe takes no lock of its own and returns a boolean only.
- If the probe throws, B's transaction fails and nothing is written.

Until D merges, B wires the probe only in tests (a test-scope double). Production needs D's implementation; no production fake is allowed, so B's submission cannot ship before D's probe (plan slice S3).

## 7 Acceptance tests

| Test | B AC | D AC |
| --- | --- | --- |
| Claim a current Approved candidate inside a transaction; marker set, edits refused afterwards | 007-01, 004-03 | 001-01 |
| Each failure code changes nothing (revision, not approved, allocated, closed, Inactive, not STUDYING, not found) | 007-02 | 001-04, 001-05, 001-12 |
| Clock exactly at `allocationClosesAt` after the lock: refused | 007-02 | 001-04 |
| Claim waits for a competing claim past `allocationClosesAt`: refused | 007-02 | 001-04 |
| Two concurrent claims for one application: one succeeds | 007-03 | 001-08 |
| D's transaction fails after a successful claim: application unallocated, same revision, in queue | 007-04 | 001-10 |
| Claim without a transaction fails and changes nothing | 007-01 | — |
| Student edit racing a claim: one serial order, never an edited allocated application | 004-07 | 001-05 |
| Cancelled allocation is not back in the queue | 006-07 | 004-05 |
| Queue order and blocked NOT_STUDYING and ACCOUNT_INACTIVE entries | 006-01 | 001-02 |
| Probe: 30 June end / 1 July start does not overlap; CheckedIn beyond expected end; Cancelled ignored | 002-06 | per D |
| B's submit racing D's allocation for the same student on the shared key | 002-06, 002-07 | 001-09 |
| Deactivation racing a submission: one serial order, never an application accepted from an account Inactive at commit | 002-02 | — |
| Deactivation racing an allocation: D's `readLocked` serializes it; the claim never calls `readLocked` | 007-01 | 001-05, 001-12 |

Until B's module is merged, D uses only a test-scope double of B's interfaces and marks real cross-feature evidence NOT RUN. Neither side ships a production fake.

## 8 Change control

- Revision numbers increase with each agreed change. B, D and the lead approve each revision; the approver and date are recorded below.
- Adding a field to a record or a value to an enum is backward compatible for D only if D handles unknown values; removing or renaming a field, or changing a failure code, is not.

## 9 Open points

| ID | Question | Status |
| --- | --- | --- |
| CQ-1 | Package and module name | Resolved: `application` (L-10) |
| CQ-2 | Per-student key | Resolved: platform advisory lock (B-3) through D's `TransactionKeyLock` (C-14, L-15) |
| CQ-3 | Shared queue membership during initial review and per-intake expiry (OPEN-08) | Answered by the BA, 2026-12-09 (F13-BA-08, 13, 14); §2 Members updated. The signature is unchanged, so D's review of r2 is not reopened |
| CQ-4 | Shape of `preferences` | Resolved: advisory free text (B-5) |
| CQ-5 | States counted by the probe | Resolved: Allocated and CheckedIn (B-4) |
| CQ-6 | Shape of A's `StudentEligibility` (C-01) | Resolved: B answered X-1 (07 X-1, copied in [../approval-record.md](../approval-record.md)); B's callers are §3 and §5 of this contract |

## Agreement

| Revision | Party | Position | Date | Evidence |
| --- | --- | --- | --- | --- |
| r1 | — | Proposed by B, not agreed | 2026-12-03 | — |
| r2 | D | Asked for B-1 to B-6 | 2026-12-05 | `01-approval-record-s2-f05.md` §5 (branch `docs/s2-f05-spec`) |
| r2 | Lead / PO | L-2, L-7, L-10, BA-5; B-2, B-3, B-6 positions | 2026-12-05 | same record and `02`/`03-approval-record-s2-f14.md` |
| r2 | B | B-1 "A"; B-4 and B-5 confirmed | 2026-12-06 | [../approval-record.md](../approval-record.md) |
| r2 | D + lead | DR-39 "A", L-17 "Đồng ý" (student tier, claim uses the locked read) | 2026-12-06 | `05-approval-record-s2-f14.md` (branch `docs/s2-f05-spec`) |
| r2 | A, B, D | C-01 r1 agreed with clarifications (X-1); r1.1 adds `readAllLocked` | 2026-12-06 | `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1 |
| r2 text | Lead | Q8-LD-1 "A": approves the r2 text as it stands, with the answer to Q8-B-2 | 2026-12-16 | `18-approval-record-s2-f14.md` (branch `docs/s2-f14-round8-record`) |
| r2 text | D | Q8-D-1 "A": agrees; Q8-B-2 is answered, so the agreement is unconditional | 2026-12-16 | same record |
| r2 | B | B-2, B-3 and B-6 confirmed as B's own; Q8-B-2 source cited | 2026-12-17 | [../approval-record.md](../approval-record.md) |
