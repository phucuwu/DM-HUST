# Data model: S1-F03

**Source of truth.** [ERD v1](../../backend/docs/design/erd-v1.md) §4, §7, §11 and §12. **Revision 4** of ERD v1 was **approved by the PO** on 2026-11-21 (`backend/docs/reviews/sprint1/10-approval-record.md` K-1, K-2). Where this file and ERD1 disagree, ERD1 wins.

**Gate G6.** Passed for revision 4 (K-1).

## Existing structures used (from S1-F02, not changed except where noted)

| Structure | Owner | Used for |
| --- | --- | --- |
| `user_account` | identity | Email correction through `identity.contract.AccountAdministration`. The identity module owns archive and reactivation. |
| `student` | student | Viewing, corrections, search, history target |
| `audit_event` | platform | Audit of every change; source of the change history and the notice |
| `role`, `account_role` | identity | Caller roles, through `identity.contract.Permissions` |

## New in revision 4 (approved)

### `account_directory` (identity, read-only view)

| Column | Source |
| --- | --- |
| `account_id` | `user_account.id` |
| `login_email` | `user_account.login_email` |
| `classification` | `user_account.classification` |
| `is_active` | `user_account.is_active` |

Published by identity as part of its API, so the student module can filter and sort search results in SQL (research R2). It exposes no password, lockout or session data.

### `student.history_last_viewed_at` (new column)

`timestamptz`, nullable. Set when the student opens their change history (research R8).

### `profile_correction_request` (student)

| Column | Type | Rules |
| --- | --- | --- |
| `id` | uuid | PK |
| `account_id` | uuid | NOT NULL, FK → `student.account_id` |
| `status` | varchar | `OPEN`, `APPROVED` or `REJECTED` |
| `requested_changes` | jsonb | NOT NULL. Keys only from `fullName`, `email`, `faculty`, `academicProgram`, `enrollmentStatus`, `gender`; at least one key. Values validated as the profile fields (A-4, A-5). |
| `reason` | text | NOT NULL, 1–500 characters |
| `submitted_at` | timestamptz | NOT NULL |
| `decided_at`, `decided_by` | timestamptz, uuid | set exactly when the status is not OPEN; `decided_by` is a System Administrator account |
| `decision_reason` | text | NOT NULL exactly when REJECTED |
| common columns | — | `created_at`, `created_by`, `updated_at`, `updated_by`, `version` |

**Constraints:**

- Partial unique index on (`account_id`) where `status = 'OPEN'`: at most one open request per student (AC-S1-F03-008-03).
- `CHECK ((status = 'OPEN') = (decided_at IS NULL))`.
- `CHECK ((status = 'REJECTED') = (decision_reason IS NOT NULL))`.
- Index on (`status`, `submitted_at`) for the administrator queue.
- Rows are never deleted.

### Audit event shapes (no schema change)

Profile events use `target_type = 'STUDENT_PROFILE'` and `target_id` = the account id. `new_values` always contains `actorRole`. Field-level changes are stored as `old_values` and `new_values` maps.

| Event | Written by | Fields |
| --- | --- | --- |
| `PROFILE_SUBMITTED` | S1-F02 | submitted fields |
| `PROFILE_APPROVED` | S1-F02 | — |
| `PROFILE_REJECTED` | S1-F02 | `rejectionReason` |
| `PROFILE_PHONE_UPDATED` | S1-F02 (approved-profile edit) | `phone` |
| `PROFILE_CORRECTED` | S1-F03 | corrected fields |
| `CORRECTION_REQUESTED` | S1-F03 | requested fields, reason |
| `CORRECTION_REQUEST_APPROVED`, `CORRECTION_REQUEST_REJECTED` | S1-F03 | request id; `decisionReason` when rejected |
| `ACCOUNT_DEACTIVATED`, `ACCOUNT_REACTIVATED` | identity | target type `ACCOUNT`; **not** in the student history |

## State machines

**Correction request:**

```text
(submit) ──▶ OPEN ──approve (applied in the same transaction)──▶ APPROVED
               │
               └──reject with reason──▶ REJECTED
```

A failed apply leaves the request OPEN.

**Notice** (derived, not stored):

```text
shown  ⇔  exists PROFILE_CORRECTED or CORRECTION_REQUEST_APPROVED
          with occurred_at > coalesce(history_last_viewed_at, -∞)
```

**Account** (identity): ACTIVE ⇄ INACTIVE (deactivate/reactivate); the profile state is untouched by either.

## Lock order (extends ERD1 §11)

`role` (SYSTEM_ADMINISTRATOR) → `user_account` → `student` → `profile_correction_request`. READ COMMITTED; every check is a fresh query after locking.

| Operation | Locks | Checks |
| --- | --- | --- |
| Administrator correction | `user_account` FOR UPDATE (only if the email changes), `student` FOR UPDATE | APPROVED; version matches; email unique (index) |
| Correction request submission | `student` FOR SHARE | APPROVED; one OPEN (partial index) |
| Correction request decision | `user_account` (if the email changes), `student`, request FOR UPDATE | request OPEN; then the correction checks |
| Reactivation | `user_account` FOR UPDATE | Inactive |
| Deactivation | S1-F02 `AccountLifecycle` (role row, then account) | last administrator |
