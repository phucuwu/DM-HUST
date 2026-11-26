# Research: S1-F03 student profile viewing, corrections, search, archive and profile processes

This research records the original feature design. See the [Student profiles guide](../../backend/docs/student/profiles.technical.md) for the current implementation.

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Date**: 2026-11-21

**Labels.** `[ENG]` marks engineering policy (Constitution IV, VII). `[APPROVAL NEEDED]` marked a choice that changes an approved contract, the schema or a module rule. **All such choices were approved on 2026-11-21** (`backend/docs/reviews/sprint1/10-approval-record.md`, K-1 to K-5).

**Verification.** UNVERIFIED marks library behavior that the implementer must check against the Spring Boot 3.5 BOM versions.

**Baseline in the repository (verified 2026-11-21):**

- S1-F01 is implemented on `feat/s1-f01-platform-foundation`, and its code is on this branch:
  - `platform.web`: `ApiResponse`, `ApiErrorResponse`, `PageQuery`, `PageRequestResolver`, `PageResponse`, `Sortable`, `ConflictException`, `InvalidRequestException`;
  - `platform.audit`: `AuditEntry`, `AuditRecorder`, `AuditedOperations`;
  - `platform.time.BusinessCalendar`;
  - `platform.security`: the CSRF and CORS baseline.
- S1-F02 is planned and its tasks are generated. Its code is **not** on this branch. From the S1-F02 tasks, S1-F03 needs:
  - the `student` table (T018) and the `user_account` table (T015);
  - `identity.api.IdentityQueries` (T030) and `identity.api.Permissions` (T078);
  - `identity.api.AccountLifecycle#deactivate` with the last-administrator guard (T083);
  - `StudentAccessGate` (T028, T063);
  - profile submission and review (T061, T062).

## R1. Module placement

- **Decision.**
  - Everything about the profile lives in `modules.student`: reads, administrator corrections, search, correction requests, history and the notice.
  - Account-level operations live in `modules.identity`: deactivation (already S1-F02's `AccountLifecycle#deactivate`), reactivation (new, `AccountLifecycle#reactivate`) and the email change (new, `AccountAdministration#correctEmail`).
  - `student` calls them through `identity.api`. `identity` never imports `student` (S1-F02 research B6).
- **Rationale.** ERD1 §2 ownership: `user_account` belongs to identity, `student` to student. Constitution IV forbids reaching another module except through its `api`.

## R2. Reading account data during search `[APPROVAL NEEDED]`

- **Problem.** Search filters by email and account status, and pages and sorts across both tables. A Java API call per page cannot filter or paginate in SQL. A SQL join from `student` into `user_account` breaks the rule against querying another module's tables (APISPEC §10; Constitution IV).
- **Decision.**
  - `identity` publishes a read-only view, `account_directory` (`account_id`, `login_email`, `classification`, `is_active`), created by an identity changeset and documented as part of identity's API. It is the only identity relation the student module may read in SQL.
  - A test asserts that every native and JPQL query in `modules.student` names only `student`, `profile_correction_request`, `account_directory` or `audit_event`.
- **Alternatives considered.**
  - Copying email and status onto `student`: two sources of truth, which must be kept in step.
  - Putting search in identity: it would then own profile fields.
  - Two-step filtering in Java: pagination becomes wrong.
- **Needs** the architect's or PO's approval as a documented exception to "only through the Java `api`" (plan Complexity Tracking).

## R3. Field visibility and role-before-lookup

- **Decision.**
  - `student.domain.ProfileVisibility` is a pure function from (caller roles, caller-is-owner, profile state) to the set of visible fields and states, taken from the spec matrix (approved D-1a, D-1e).
  - Controllers check the operation permission through `identity.api.Permissions` **before** any repository call, so an unpermitted caller gets 403 whatever the target.
  - For a permitted caller, an unknown id, a Staff account id and a profile in a state the role may not see all produce the same `NOT_FOUND` body.
  - Response DTOs are built from the visible field set; hidden fields are absent, not null (AC-S1-F03-005-02).
- **Rationale.** One table-driven policy is testable field by field (SC-002).

## R4. Administrator corrections

- **Decision.** `student.application.CorrectProfile(actor, accountId, version, changes)` runs in one transaction:
  1. If the email changes, call `identity.api.AccountAdministration.correctEmail`, which locks `user_account` `FOR UPDATE` and updates `login_email`. This follows the ERD1 §11 order: account before student.
  2. Lock `student` `FOR UPDATE`.
  3. Require APPROVED, else `PROFILE_STATE_CONFLICT` (D-1b).
  4. Require the given `version`, else `PROFILE_VERSION_CONFLICT` (AC-S1-F03-002-10).
  5. Reject `studentId` and `phone` in the payload with `VALIDATION_FAILED`, naming the field; nothing is applied (AC-S1-F03-002-04, 002-09).
  6. Apply full name, faculty, academic program, enrollment status and gender, and recompute `full_name_search`.
  7. Write one audit event per request (`PROFILE_CORRECTED`), with field-level old and new values and `actorRole` (R7).
- **Email clash.** A clash on the `lower(login_email)` unique index maps to 409 `EMAIL_ALREADY_USED` and rolls everything back (AC-S1-F03-002-06, 002-07; tested by a 50-run race).
- **Sessions.** Kept (D-1c).
- **No-op payload** (spec edge case): returns 200 without an audit row.

## R5. Archive and reactivation

- **Decision.**
  - **Archive** is `POST /api/admin/accounts/{accountId}/deactivate`, calling S1-F02's `AccountLifecycle#deactivate`: last-administrator guard, session revocation, audit. An already Inactive account returns 200 with `changed: false` and writes no audit row (AC-S1-F03-004-02).
  - **Reactivation** is new, `AccountLifecycle#reactivate`: lock `user_account` `FOR UPDATE`; Inactive → Active; clear `deactivated_at`; no session; audit `ACCOUNT_REACTIVATED`. An already Active account returns `changed: false`.
  - These routes work for any account, Student or Staff, as PR-AUTH-04 and 05 do.
  - The Housing Manager queue hides PENDING profiles of Inactive accounts (D-1d): S1-F02's `ListPendingProfiles` gains an `account_directory.is_active` filter.
- **Rationale.** One lifecycle implementation, with the S1-F02 guard and revocation reused.

## R6. Search

- **Decision.**
  - `GET /api/students` with these filters:
    - `studentId`: exact or prefix;
    - `name`: contains, accent- and case-insensitive, on `full_name_search`;
    - `email`, `phone`: contains, case-insensitive;
    - multi-value: `faculty`, `program`, `enrollmentStatus`, `gender`, `accountStatus`, `profileStatus`.
  - Different fields combine with AND, values of one field with OR.
  - `accountStatus` defaults to ACTIVE only.
  - The profile states a role may see are enforced on top of any `profileStatus` filter.
  - Finance and Maintenance may filter only by `studentId`, `name` and `email`. Any other filter gets 403 `FORBIDDEN` (AC-S1-F03-003-06).
  - LIKE wildcards in input are escaped.
  - Sort keys: `studentId`, `fullName`, `submittedAt`; the tie-breaker is `account_id`. Pagination is the platform's.
- **Accent folding** uses the same normalizer that S1-F02 uses for `full_name_search`: NFD, strip combining marks, map `đ` to `d`, lower case.
- **Indexes.** B-tree on `lower(student_id)` and on `full_name_search`. No `pg_trgm`: at about 20,000 students a sequential `LIKE '%…%'` stays well under the target, and extensions need database privileges `[ENG]`.

## R7. Change history (P-2)

- **Decision.**
  - History is read from `audit_event` (no new table), through a new platform read API, `platform.audit.AuditQuery#forTarget(targetType, targetId, eventTypes, page)`.
  - The student module asks for its own profile's target and a whitelist of event types:
    - `PROFILE_SUBMITTED`, `PROFILE_APPROVED`, `PROFILE_REJECTED`;
    - `PROFILE_CORRECTED`, `PROFILE_PHONE_UPDATED`;
    - `CORRECTION_REQUESTED`, `CORRECTION_REQUEST_APPROVED`, `CORRECTION_REQUEST_REJECTED`.
  - Security events are never on the whitelist (AC-S1-F03-009-03).
- **Actor role at the time.** Every profile event records `actorRole` (STUDENT, HOUSING_MANAGER or SYSTEM_ADMINISTRATOR) inside `new_values`, written by the use case from the caller's roles at that moment. The history shows only that role, never `actor_account_id` (AC-S1-F03-009-02). No column is added to `audit_event`.
- **Dependency on S1-F02.** Its profile events (T061, T062) must carry the same target (`STUDENT_PROFILE`, the account id), field-level old and new values, and `actorRole`. If S1-F02 is implemented first without them, S1-F03 adds a task to extend those writes. History entries written before that point would lack the role and show "unknown"; this cannot happen if S1-F02 adopts the shape before its first release.
- **Alternative considered.** A dedicated `profile_change` table: it duplicates the audit trail.

## R8. Administrator-change notice (P-3)

- **Decision.**
  - New column `student.history_last_viewed_at`.
  - The notice shows when a `PROFILE_CORRECTED` or `CORRECTION_REQUEST_APPROVED` event exists with `occurred_at` later than that column (or the column is null). It carries the latest such date (AC-S1-F03-010-01).
  - `GET /api/me/student-profile/history` sets the column to now in the same transaction. A read with a recorded side effect is acceptable here, because the effect is idempotent and owned by the caller (AC-S1-F03-010-02).
- **Alternative considered.** An explicit "mark seen" POST: one more call for the frontend, with no added safety.

## R9. Correction requests (P-1)

- **Decision.**
  - New table `profile_correction_request`. Shape in [data-model.md](data-model.md).
  - At most one OPEN request per account, through a partial unique index on `account_id` where `status = 'OPEN'`. A concurrent second submission hits the index and gets 409 `CORRECTION_REQUEST_ALREADY_OPEN` (AC-S1-F03-008-03).
  - Requested changes are stored as JSON of field to value. Only the six allowed keys are accepted, each validated with the same rules as the field (AC-S1-F03-008-02).
  - **Decision by an administrator:**
    1. lock the request `FOR UPDATE`;
    2. require OPEN, else 409 `CORRECTION_REQUEST_STATE_CONFLICT` (AC-S1-F03-008-10);
    3. on approval, apply the changes through `CorrectProfile` **in the same transaction**, so a failure such as a taken email rolls back the decision too and the request stays OPEN; the response returns the failure (AC-S1-F03-008-07, D-6b);
    4. record the decision on the request with time, decider and reason.
  - Rejection needs a reason.
  - Lock order: `user_account` (if the email changes) → `student` → `profile_correction_request`. The order matches ERD1 §11 extended.

## R10. Student home (US-S1-F03-006, 010)

- **Decision.** `GET /api/me/home` returns:
  - the own profile summary;
  - `room`, `{ "state": "UNASSIGNED" }` in Sprint 1;
  - `adminChangeNotice`, either `{ "changedAt": … }` or null.
- **Room state source.** The SPI `student.api.CurrentRoomProvider`:
  - The accommodation module implements it later (S1-F05, Sprint 2).
  - With no implementation bean, the home reports UNASSIGNED. That is true in Sprint 1, because no allocation can exist (Q-15).
  - The test for AC-S1-F03-006-02 supplies a fake provider that knows only student B's assignment, and asserts that A sees UNASSIGNED.
- **Unexpected parameters.** Any query parameter on the home route is rejected with 400 (AC-S1-F03-006-02).

## R11. API contract and error codes `[APPROVAL NEEDED for the new routes]`

- **SD-07 (approved).** Routes and codes for spec sections 002 to 007. The OpenAPI file [contracts/student-api.yaml](contracts/student-api.yaml) gives the field names for the frontend lead's review.
- **New since SD-07** (processes approved afterwards, D-4 and D-6). These need the same PO and frontend approval:
  - `POST`, `GET /api/me/student-profile/correction-requests`;
  - `GET /api/admin/correction-requests`;
  - `POST /api/admin/correction-requests/{requestId}/approve` and `/reject`;
  - `GET /api/me/student-profile/history`;
  - the `adminChangeNotice` field of `/api/me/home`;
  - the codes `CORRECTION_REQUEST_ALREADY_OPEN` and `CORRECTION_REQUEST_STATE_CONFLICT`.

## R12. Test strategy

| Layer | Proves |
| --- | --- |
| Domain unit | `ProfileVisibility` for every role, state and field (SC-002); correction-request validation; accent folding |
| Web and security | 403-before-lookup with identical bodies; single 404; field sets per role; Finance and Maintenance filter refusal; unexpected home parameters |
| Testcontainers integration | Corrections and their audit; email clash including Inactive accounts; archive and reactivation; the queue filter; search filters, zero results and pagination; history and notice; the `account_directory` view |
| Concurrency (latch, 50 runs) | Email race (AC-S1-F03-002-07); stale correction (002-10); double request submission (008-03); double decision (008-10) |
| Architecture | `student` imports only `identity.api` and `platform`; the student-module SQL table whitelist (R2) |

Every test method carries `@Tag("AC-…")` and `@Tag("BR-…")` (Constitution IX).

No `NEEDS CLARIFICATION` remains. The items marked `[APPROVAL NEEDED]` are listed in plan.md §Approvals.
