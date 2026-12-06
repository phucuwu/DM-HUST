# C-01 `StudentEligibility`: published contract for B (2.04) and D (2.05)

**Producer** A (student module, S2-F12) · **Consumers** B (`application` module, 2.04) and D (`accommodation` module, 2.05) · **Revision** r1 AGREED with clarifications, 2026-12-06 · **ACs** AC-S2-F12-009-02, AC-S2-F12-009-03 (both `ready`, [DEC12] PO-1)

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

### 3.2 Locked read (`readLocked`)

- **Propagation** is `MANDATORY`. Calling it outside a transaction throws `IllegalTransactionStateException`, and the consumer's tests prove that it is called inside one.
- **Lock order:**
  1. `user_account` row `FOR SHARE`, through `identity.contract.AccountStatusQuery.lockForShare` (section 6);
  2. `student` row `FOR SHARE`, when one exists.

  Both tiers come before every other tier of the global order (constitution §V, draft 2.3.0): `role` → `user_account` → `student` → … → `application` → … → `room` → per-student key → ….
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
- `readAll` accepts at most 1000 ids per call; above that it throws `IllegalArgumentException`. The result has exactly one entry per distinct requested id.

### 3.4 Failures

| Situation | Behavior |
| --- | --- |
| Unknown account id | `Facts(subject = NOT_A_STUDENT, accountActive = false, profileApproved = false, enrollment = empty)`; no exception |
| Staff account | Same as unknown |
| Database error or lock timeout | The exception propagates, and the caller's transaction rolls back. The consumer maps it: B and D answer with their own codes, for example D's `ALLOCATION_HELD` (D's research R-14) |
| `null` id | `NullPointerException` |

There is no caching: every call reads committed data.

### 3.5 Clarifications agreed with B and D (07-approval-record-s2-f12.md, X-1)

- `readLocked` is required for every write decision that depends on eligibility: submission, edit, review and allocation. It runs in the same transaction as that write, before any intake, application or room lock. Facts are never cached or reused across transactions.
- `readAll` serves reads only. It never replaces the locked read, and no write right is inferred from it.
- A transaction that needs the facts of several students calls `readLocked` in ascending account id order, so the lock order is never inverted.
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
| `StudentEligibilityLockIT` | `readLocked` outside a transaction throws. Inside one, a concurrent deactivation waits until the caller commits; the reverse order also serializes. 20 repetitions; no deadlock | 009-03 |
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
}
```

- **Implementation:** `ReadAccountStatusHandler` in `identity.application.account`, using new methods on the existing write repository. `AccountWriteRepository` already holds `lockActive` (`FOR UPDATE`), and the share lock sits beside it.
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

Only a recorded human decision fills a column. The agreements are recorded verbatim in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md`.

[APP]: ../../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md
