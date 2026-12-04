# Contract: ranked queue and allocation claim (B → D)

**Revision:** r1 (proposal), 2026-12-03 · **Producer:** B, S2-F13 (WBS 2.04) · **Consumer:** D, S2-F05 (WBS 2.05)
**Status:** PROPOSED. Not agreed. Agreement needs D and the lead (F13-OW-03, F13-D-02). Nothing here is implemented.

This answers OPEN-01 of `specs/012-allocation-residency/spec.md` (D's C-01 and C-02) and OPEN-04 of `specs/013-s2-applications/spec.md`. It is an in-process Java contract between modules of the monolith, not an HTTP API. D maps its failures to HTTP responses.

## 1 What each side owns

| Concern | Owner |
| --- | --- |
| Applications, intakes, review, ranking, appeals, the queue and the "allocated" marker on an application | B |
| Room matching, eligibility of a candidate for a specific room, skip records, assignments, capacity, cancellation | D |
| The transaction that allocates (claim + assignment) | D |
| Student eligibility data (account, profile, enrollment) | A, read by both through A's contract |

B never reads `room_assignment`. D never reads or writes B's tables. Each side calls only the other's `contract` package.

## 2 Queue read: `AllocationQueue`

Proposed package `vn.edu.hust.dmhust.modules.application.contract` (module name pending F13-OW-01).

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
      List<String> preferences,     // advisory only (RES-Q05); shape follows 2.04 intake fields
      int score,                    // 0..2
      Instant applicationTime,
      int position,                 // 1-based within the returned list
      Instant allocationClosesAt,   // the candidate's own intake
      Optional<BlockReason> blocked) {}

  enum BlockReason { NOT_STUDYING }
}
```

Rules:

- **Members.** Approved, not allocated, not withdrawn applications of every intake whose `allocationClosesAt` is after `at` (F13-BA-03: one shared queue). Whether an intake still under initial review contributes candidates, and expiry per intake, wait for OPEN-08.
- **Order.** `score` descending, then `applicationTime` ascending, then `reference` ascending. `position` follows that order. No other ordering exists and no caller can change it (APP-Q03).
- **Blocked candidates stay listed.** A candidate whose student is no longer STUDYING keeps their position with `blocked = NOT_STUDYING`, so D can record why a higher-ranked candidate was skipped. A claim for them is refused (section 3). Their approval is not cancelled.
- **No room logic.** The list says nothing about which rooms suit a candidate; D decides that and records skips.
- **Read-only and unlocked.** The read takes no lock. D must not rely on it for correctness; the claim rechecks everything under lock.
- **Privacy.** The record carries no profile data or evidence. D reads what it needs about the student through A's contract.

## 3 Claim inside D's transaction: `AllocationClaim`

```java
public interface AllocationClaim {

  /**
   * Marks the application allocated and locks it against student edits, inside the caller's
   * transaction. Throws DomainException and changes nothing when a check fails.
   */
  ClaimedApplication claim(UUID applicationId, long expectedRevision, Instant now);

  record ClaimedApplication(
      UUID applicationId,
      long revision,
      UUID studentAccountId,
      UUID intakeId,
      LocalDate stayStart,
      LocalDate stayEnd) {}
}
```

Behavior, in order, after the lock is held:

1. **Requires an active transaction.** Called without one, it fails at once and changes nothing. It never opens or commits its own transaction.
2. Locks the application row FOR UPDATE.
3. Checks, each a fresh read after the lock (ERD v1 §11 general rules):

| Check | Failure code (`DomainException` kind CONFLICT unless noted) |
| --- | --- |
| Application exists | `APPLICATION_NOT_FOUND` (kind NOT_FOUND) |
| `revision == expectedRevision` | `APPLICATION_REVISION_CHANGED` |
| Status is Approved | `APPLICATION_NOT_APPROVED` |
| Not already allocated | `APPLICATION_ALREADY_ALLOCATED` |
| `now` is before the intake's `allocationClosesAt` | `ALLOCATION_CLOSED` |
| Student is STUDYING (A's contract) | `STUDENT_NOT_STUDYING` |

4. On success: records the allocated marker and `now` on the application, increments its revision and returns the claimed facts. From then on B refuses student edits and withdrawal (AC-S2-F13-004-03, 004-05) and the application leaves the queue.
5. **Rollback is complete.** If D's transaction later fails (no capacity, room unavailable, any error), the rollback restores the application exactly: unallocated, same revision, editable, back in the queue (AC-S2-F13-007-04). B writes nothing outside D's transaction.

Guarantees:

- One application is allocated at most once, also under concurrent claims (AC-S2-F13-007-03).
- No queue consumption without the reservation in the same commit, and no reservation for a stale candidate.
- The revision changes on every student edit, withdrawal, review decision, appeal decision and evidence-triggered re-review, so a candidate read before any of these is refused.

## 4 After allocation

- **Cancellation (2.05).** B is not called. The application stays allocated and never re-enters the queue (AC-S2-F13-006-07, D's AC-S2-F05-004-05). A new stay needs a new application in an open window.
- **Edits and withdrawal.** B refuses them using its own marker; it does not ask D.
- There is deliberately no "release" or "requeue" method.

## 5 Locks and transactions

Global order, extending ERD v1 §11 and matching D's DR-09:

`intake` → `application` → `building` → `room_type` → `room` (ascending id) → per-student key

- D's allocation: claim (application) → housing locks → per-student key, all in D's transaction.
- B's commands (edit, withdraw, review, appeal decision): `intake` (FOR SHARE when only reading the window) → `application` → per-student key. B never takes a housing lock, so no cycle exists.
- B's submission inserts a new application and takes only the per-student key.
- **Per-student key.** B and D must lock the **same** key, so that "no overlapping active application" (B) and "no overlapping assignment" (D, and B's AC-S2-F13-002-06) serialize. Which row or advisory key it is stays open with D's DR-09 and the lead.

Change from the earlier proposal in F13-OW-03 (housing locks before `intake` → `application`): this revision puts `application` first, as D proposed. B's commands take no housing lock, so this order has no cycle and lets D claim before locking rooms.

## 6 Request from B to D (reverse direction)

B also needs, for AC-S2-F13-002-06:

```java
// in D's accommodation.contract
boolean hasOverlappingAssignment(UUID studentAccountId, LocalDate start, LocalDate endInclusive);
```

- Counts Allocated and CheckedIn assignments of that student; Cancelled and CheckedOut do not count.
- An assignment without an end date counts as open-ended.
- Called by B inside B's transaction after B holds the per-student key.
- D to confirm the states and the treatment of open-ended and CheckedIn horizons (D's OPEN-10).

## 7 Acceptance tests

| Test | B AC | D AC |
| --- | --- | --- |
| Claim a current Approved candidate inside a transaction; marker set, edits refused afterwards | 007-01, 004-03 | 001-01 |
| Each failure code changes nothing (revision, not approved, allocated, closed, not STUDYING, not found) | 007-02 | 001-04, 001-05 |
| Claim exactly at `allocationClosesAt` is refused | 007-02 | 001-04 |
| Two concurrent claims for one application: one succeeds | 007-03 | 001-08 |
| D's transaction fails after a successful claim: application unallocated, same revision, in queue | 007-04 | 001-10 |
| Claim without a transaction fails and changes nothing | 007-01 | — |
| Student edit racing a claim: one serial order, never an edited allocated application | 004-07 | 001-05 |
| Cancelled allocation is not back in the queue | 006-07 | 004-05 |
| Queue order and blocked NOT_STUDYING entry | 006-01 | 001-02 |

Until B's module is merged, D uses only a test-scope double of these interfaces and marks real cross-feature evidence NOT RUN. Neither side ships a production fake.

## 8 Change control

- Revision numbers increase with each agreed change. Both D and B, and the lead, approve each revision; the approver and date are recorded here.
- Adding a field to a record is backward compatible; removing or renaming one, or changing a failure code, is not.

## 9 Open points

| ID | Question | Who |
| --- | --- | --- |
| CQ-1 | Package and module name (`application`), F13-OW-01 | Lead |
| CQ-2 | Per-student key: which row or advisory lock, shared by B and D | D + lead |
| CQ-3 | Shared queue membership during initial review and per-intake expiry (OPEN-08) | BA |
| CQ-4 | Shape of `preferences` (free text or room-type/building references) | B + D, after the intake fields are fixed |
| CQ-5 | States counted by `hasOverlappingAssignment` and open-ended or CheckedIn horizons | D |

## Agreement

| Revision | Approved by | Role | Date |
| --- | --- | --- | --- |
| r1 | — | — | — |
