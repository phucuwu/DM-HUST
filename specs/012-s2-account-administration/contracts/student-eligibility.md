# C-01 `StudentEligibility`: published contract for B (2.04) and D (2.05)

**Producer** A (student module, S2-F12) · **Consumers** B (`application` module, 2.04) and D (`accommodation` module, 2.05) · **Revision** r1 AGREED with clarifications, 2026-12-06; r1.1 adds `readAllLocked` (additive, section 7), 2026-12-06 · **ACs** AC-S2-F12-009-02, AC-S2-F12-009-03 (both `ready`, [DEC12] PO-1)

**Status:** AGREED. B and D agreed r1 with the clarifications of section 3.5, and the lead approved `AccountStatusQuery` (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md`, X-1 and L-1). Consumers use a test-scope double until A's implementation merges, and report cross-owner checks as NOT RUN until then.

## 1 Why this contract exists

The 2.04 BSP makes three facts gate application submission, review and allocation: an Active Student account, an approved profile, and enrollment STUDYING ([APP] §2.2 and §2.4; ACC-Q01). These facts live in two modules:

- the account status in `identity` (`user_account.is_active`, `classification`);
- the profile status and the enrollment status in `student` (`student.profile_status`, `student.enrollment_status`).

No module may read another module's tables. This contract is therefore the only way B and D obtain the facts.

2.05 also found a race (DR-39, decided in D's round-4 record): an allocation can commit for an account that was deactivated meanwhile. The fix is the locked variant in section 3.2, which makes a concurrent deactivation or enrollment change wait, or be waited for.

## 2 Package and dependency direction

| Item | Location | Owner |
| --- | --- | --- |
| Interface `StudentEligibility` and its records and enums | `vn.edu.hust.dmhust.modules.student.contract` | A |
| Implementation `ReadStudentEligibilityHandler` | `vn.edu.hust.dmhust.modules.student.application.eligibility` | A |
| Account status read and share lock `AccountStatusQuery` (section 6) | `vn.edu.hust.dmhust.modules.identity.contract` | A, lead review |

Dependency edges:

- `application → student.contract` and `accommodation → student.contract` are new, and allowed;
- `student → identity.contract` already exists.

Neither `student` nor `identity` imports `application` or `accommodation`, so no cycle arises (dependency rule L-7). The ArchUnit rule `StudentModuleBoundaryTest` ("student depends only on student, identity.contract and platform") stays true.

## 3 Interface

```java
package vn.edu.hust.dmhust.modules.student.contract;

/** Student eligibility facts for other modules (AC-S2-F12-009-02, 009-03). */
public interface StudentEligibility {

  /** Snapshot read; joins the caller's transaction when there is one. Takes no lock. */
  Facts read(UUID accountId);

  /** Snapshot read of several accounts; one entry per requested id, unknown ids included. */
  Map<UUID, Facts> readAll(Collection<UUID> accountIds);

  /**
   * Locked read inside the caller's transaction (MANDATORY propagation). Takes
   * user_account FOR SHARE, then student FOR SHARE, and holds both until the caller's
   * transaction ends. Call it before taking any lock of a later tier.
   */
  Facts readLocked(UUID accountId);

  /**
   * Locked read of several accounts inside the caller's transaction (MANDATORY propagation).
   * Takes every user_account row FOR SHARE in ascending id order, then every student row
   * FOR SHARE in ascending id order, and holds them until the caller's transaction ends.
   * One entry per distinct requested id, unknown ids included; at most 1000 ids. Call it
   * once, with every id the transaction needs, before taking any lock of a later tier.
   */
  Map<UUID, Facts> readAllLocked(Collection<UUID> accountIds);

  record Facts(
      UUID accountId,
      Subject subject,
      boolean accountActive,
      boolean profileApproved,
      Optional<Enrollment> enrollment) {

    /** Active Student account, approved profile and enrollment STUDYING ([APP] §2.2). */
    public boolean eligibleForAccommodation() {
      return subject == Subject.STUDENT && accountActive && profileApproved
          && enrollment.filter(e -> e == Enrollment.STUDYING).isPresent();
    }
  }

  enum Subject { STUDENT, NOT_A_STUDENT }

  enum Enrollment { STUDYING, ON_LEAVE, GRADUATED, WITHDRAWN }
}
```

### 3.1 Field semantics

| Field | Meaning | Source |
| --- | --- | --- |
| `subject` | `STUDENT` when the account exists and is classified Student. `NOT_A_STUDENT` for an unknown id or a Staff account, so the answer never says which | `user_account.classification` |
| `accountActive` | The account is Active. Always `false` when `subject` is `NOT_A_STUDENT` | `user_account.is_active` |
| `profileApproved` | A profile exists with status APPROVED. `false` for no profile, PENDING or REJECTED | `student.profile_status` |
| `enrollment` | The enrollment status, or empty when the profile has none or no profile exists. "Blank" in the BSP is empty here | `student.enrollment_status` |
| `eligibleForAccommodation()` | All three gates at once. Consumers that need a specific refusal reason read the fields instead | derived |

Nothing else of the profile is returned: no name, Student ID, faculty or evidence. Labels are contract C-04, and evidence is C-02.

### 3.2 Locked reads (`readLocked`, `readAllLocked`)

- **Propagation** is `MANDATORY` for both. Calling one outside a transaction throws `IllegalTransactionStateException`, and the consumer's tests prove that it is called inside one.
- **Lock order of `readLocked`:**
  1. `user_account` row `FOR SHARE`, through `identity.contract.AccountStatusQuery.lockForShare` (section 6);
  2. `student` row `FOR SHARE`, when one exists.
- **Lock order of `readAllLocked`:** by tier, never interleaved.
  1. Every requested `user_account` row `FOR SHARE`, in one statement ordered by `id`, through `AccountStatusQuery.lockAllForShare` (section 6).
  2. Then the `student` rows of the Student accounts among them `FOR SHARE`, in one statement ordered by `account_id`.

  "Ascending id order" is PostgreSQL's `uuid` order. PostgreSQL sorts before it applies the locking clause, so a `SELECT … ORDER BY id FOR SHARE` locks the rows in that order. Java's `UUID.compareTo` compares signed halves and orders some ids differently, so no implementation sorts ids in Java and locks them one by one.

  Both tiers come before every other tier of the global order (constitution §V 2.3.0): `role` → `user_account` → `student` → … → `application` → … → `room` → per-student key → ….
- **One locked call per transaction.** A transaction makes one C-01 locked call that names every account it needs, before any later tier. A second locked call may only name accounts the transaction already holds: a new account would take `user_account` after `student`, which constitution §V forbids ("never takes an earlier tier after a later one").
- **Writers that conflict:**

  | Writer | What it takes | Effect |
  | --- | --- | --- |
  | Deactivation | `role`, then `user_account FOR UPDATE` (`ManageAccountHandler.deactivateOnce`) | Waits for, or is waited for by, the locked read |
  | Administrator correction of enrollment | `user_account` when the email changes, then `student FOR UPDATE` (`ManageStudentHandler`) | Same |
  | Correction-request approval | the correction first, through `ManageStudentHandler.apply` (`user_account` when the email changes, then `student FOR UPDATE`), then the request row | Same |
  | The student's own profile submission or resubmission | `student FOR UPDATE` | Same |

  All of these follow `user_account` → `student`, so they never deadlock with the locked read.
- **Guarantee:** if the caller commits, then no deactivation or enrollment change that contradicts the returned facts committed before the caller's commit. In other words, the facts hold at the caller's commit instant.
- **Cost:** the share locks block an administrator who deactivates or corrects that student until the caller commits. Consumers keep the transaction short.

### 3.3 Snapshot reads (`read`, `readAll`)

- `@Transactional(readOnly = true)` with the default propagation: they join the caller's transaction, or open a read-only one.
- They take no lock. Use them for lists and displays, such as B's review queue and D's enrollment review list (T-14 in D's draft). They are not for a decision that must hold at commit.
- `readAll` accepts at most 1000 ids per call; above that it throws `IllegalArgumentException`. The result has exactly one entry per distinct requested id. `readAllLocked` has the same cap and the same result shape.

### 3.4 Failures

| Situation | Behavior |
| --- | --- |
| Unknown account id | `Facts(subject = NOT_A_STUDENT, accountActive = false, profileApproved = false, enrollment = empty)`; no exception |
| Staff account | Same as unknown |
| Database error or lock timeout | The exception propagates, and the caller's transaction rolls back. The consumer maps it: B and D answer with their own codes, for example D's `ALLOCATION_HELD` (D's research R-14) |
| `null` id, `null` collection or a `null` element | `NullPointerException` |
| More than 1000 distinct ids (`readAll`, `readAllLocked`) | `IllegalArgumentException`, before any query or lock |
| Empty collection (`readAll`, `readAllLocked`) | Empty map, without a query |

There is no caching: every call reads committed data.

### 3.5 Clarifications agreed with B and D (07-approval-record-s2-f12.md, X-1)

- `readLocked` is required for every write decision that depends on eligibility: submission, edit, review and allocation. It runs in the same transaction as that write, before any intake, application or room lock. Facts are never cached or reused across transactions.
- `readAll` serves reads only. It never replaces the locked read, and no write right is inferred from it.
- A transaction that needs several students locks them by tier, in a stable id order, and never repeats `readLocked` in a way that inverts the lock order (D's answer, 07 X-1). It calls `readAllLocked` once with all the ids: every `user_account` row first, then every `student` row (section 3.2). *Corrected in r1.1:* r1 said "calls `readLocked` in ascending account id order", which interleaves the tiers (account, student, account, …) against constitution §V 2.3.0 and against D's verbatim answer.
- `NOT_A_STUDENT` discloses no other fact. A missing profile or a blank enrollment is never eligible.
- C-01 is not used to cancel an allocation or block a check-in because enrollment changed after allocation. 2.05 follows RES-Q02 for that case.

## 4 What each consumer does with it

| Consumer | Call | When | Uses |
| --- | --- | --- | --- |
| B, submission and edit (AC-S2-F13-002-01, 002-02) | `readLocked` | First, before taking the intake or application rows | `eligibleForAccommodation()`; refusal `STUDENT_NOT_ELIGIBLE` |
| B, review (AC-S2-F13-005-02) | `readLocked` | Before the application row | `enrollment` (STUDYING required at review) |
| B, claim for D (AC-S2-F13-007-01) | none: D has already locked the facts in the same transaction | — | — |
| D, allocation (AC-S2-F14-001-05, 001-12) | `readLocked` | First lock of the allocation transaction, before B's claim and the room lock | `accountActive` (`STUDENT_ACCOUNT_INACTIVE`) and `enrollment` (`STUDENT_NOT_STUDYING`) |
| D, enrollment review list (AC-S2-F14-002-06) | `readAll` | Read-only list | `enrollment` |

## 5 Tests that prove the contract (owned by A)

| Test | Proves | AC |
| --- | --- | --- |
| `StudentEligibilityFactsIT` | The facts of each combination: Active or Inactive; no profile, PENDING, APPROVED or REJECTED; each enrollment and blank; a Staff account; an unknown id. `readAll` returns an entry for every id. No profile field beyond the four facts leaves the contract | 009-02 |
| `StudentEligibilityLockIT` | `readLocked` outside a transaction throws. Inside one, a concurrent deactivation waits until the caller commits; the reverse order also serializes. 20 repetitions; no deadlock. `readAllLocked` outside a transaction throws; inside one it holds every requested `user_account` row before it waits on any `student` row | 009-03 |
| `StudentEligibilityEnrollmentRaceIT` | An administrator correction of enrollment races `readLocked` and serializes the same way | 009-03 |
| `ArchitectureRulesTest`, `StudentModuleBoundaryTest` (existing) | No cycle; student still depends only on student, `identity.contract` and platform | — |

**Consumer-side contract tests** belong to B and D. With A's implementation, they run against the real bean. Until A's code is merged, they run against a test-scope double that is never registered in a production profile.

## 6 Identity contract addition (lead review)

The student module cannot read `user_account`. A adds a narrow contract in identity:

```java
package vn.edu.hust.dmhust.modules.identity.contract;

/** Account status for other modules; never exposes credentials or roles. */
public interface AccountStatusQuery {

  record AccountStatus(UUID accountId, Classification classification, boolean active) {}

  /** Snapshot; empty for an unknown id. */
  Optional<AccountStatus> find(UUID accountId);

  Map<UUID, AccountStatus> findAll(Collection<UUID> accountIds);

  /** user_account FOR SHARE in the caller's transaction (MANDATORY); empty for an unknown id. */
  Optional<AccountStatus> lockForShare(UUID accountId);

  /**
   * user_account FOR SHARE for every existing id, in one statement in ascending id order, in
   * the caller's transaction (MANDATORY). Unknown ids are absent; at most 1000 ids.
   */
  Map<UUID, AccountStatus> lockAllForShare(Collection<UUID> accountIds);
}
```

- **Implementation:** `ReadAccountStatusHandler` in `identity.application.account`, using new share-lock reads on the read port `AccountReadRepository`. A share lock changes no state, and `ResourceNamingRulesTest` forbids a `Read*Handler` to depend on a write repository (corrected during implementation; r1 said "the existing write repository").
- **Added in r1.1:** `lockAllForShare`, for `readAllLocked` (section 3.2). Additive under section 7.
- **Second consumer:** housing will use `lockForShare` for building-assignment changes (lock tier `staff_building_assignment`, constitution draft 2.3.0).

## 7 Versioning and compatibility

- r1 is additive: no existing contract, endpoint or table changes.
- **Additive (no new revision needed):** a new optional method, or a new `Enrollment` value with consumer notice. Consumers must treat an unknown enrollment as not STUDYING.
- **Breaking (new revision, reviewed by B, D and the lead):** removing or renaming a field, or changing lock semantics.

## 8 Data and schema

None. The contract reads existing columns: `user_account.classification`, `user_account.is_active`, `student.profile_status`, `student.enrollment_status`. No changeset, so no G6 entry is needed for this slice.

## 9 Revision and agreement

| Revision | Date | Change | Producer (A) | B | D | Lead (section 6) |
| --- | --- | --- | --- | --- | --- | --- |
| r1 | 2026-12-06 | First proposal, with the clarifications of section 3.5 | proposed by A | agreed, with clarifications (07 X-1, Developer B) | agreed (07 X-1, Developer D) | approved (07 L-1) |
| r1.1 | 2026-12-06 | Adds `readAllLocked` and `AccountStatusQuery.lockAllForShare`, and corrects the third clarification of section 3.5 to D's verbatim answer (found by `/speckit-analyze`, [analysis-report.md](../analysis-report.md) C1). Additive under section 7: no existing method, field or lock semantics changes. Section 6 also corrects an implementation note: the share-lock reads use the read port | proposed by A | notice in the S1 PR (T022) | notice in the S1 PR (T022) | notice in the S1 PR (T022) |
| r1.1 implemented | 2026-12-06 | Implemented on branch `feat/s2-f12-eligibility`, commits `e3ac2ac` (identity: `AccountStatusQuery`, `ReadAccountStatusHandler`) and `06e1ec8` (student: `StudentEligibility`, `ReadStudentEligibilityHandler`). AC-S2-F12-009-02 and 009-03 stay `ready` until a real CI run records their tests as passed (constitution §IX) | implemented by A | — | — | — |

Only a recorded human decision fills a column. The agreements are recorded verbatim in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md`.

[APP]: ../../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md
