# Feature Specification: S1-F08 Frontend staff student management

> Sprint 2 source update, 2026-12-02: Approved 2.03 requires nonblank audited reasons for deactivation, reactivation and administrator password reset, and adds temporary-password expiry/email recovery. The existing forms/contracts below need a reviewed implementation update. New staff administration and operational building assignment remain separate workflows. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/fe-s1-f07-f08-specs` (spec)

**Created**: 2026-11-24

**Status**: Approved 2026-11-24 (`backend/docs/reviews/sprint1/15-approval-record.md` FE-10). All
ACs are `ready`.

**Input**: "WBS 1.07 on the frontend: staff search students and open a profile by role; the
System Administrator corrects, archives, reactivates and resets the password."

**Governing documents**:

- Constitution 2.1.0, Principle X.
- Contracts consumed (all `AGREED`):
  - `specs/003-student-accounts/contracts/student-api.yaml`: `searchStudents`,
    `getStudentProfile`, `correctStudentProfile`, `deactivateAccount`, `reactivateAccount`
  - `specs/002-identity-session/contracts/identity-api.yaml`: `resetPassword`
- Field rules: field-level matrix and state visibility in `specs/003-student-accounts/spec.md`
  (approved, D-1a, D-1e).
- Depends on S1-F06.

No new business rule.

## Scope

**In**: student search for every staff role, the profile page by role, administrator correction,
archive and reactivation, administrator password reset for a student account.

**Out**: creating student accounts (students self-register), staff account management (Sprint 2,
no staff list operation exists), CSV import.

## User Scenarios & Testing

### US-S1-F08-001 Search students (P1)

Shows US-S1-F03-003.

##### AC-S1-F08-001-01 (positive · DECISION)

**Given** a Housing Manager, Accommodation Staff or System Administrator, **When** they search by
Student ID, name or email and filter by enrollment status, gender, profile status or account
status, **Then** the client calls `searchStudents` with those filters and shows a table of Student
ID, full name, email, profile status and account status, 20 per page, with sort by Student ID,
name or submission time. (AC-S1-F03-003-01, 003-04)

##### AC-S1-F08-001-02 (security · DECISION)

**Given** a Finance or Maintenance Staff user, **Then** the search offers only Student ID, name and
email, and the table shows only Student ID, full name and email. (AC-S1-F03-003-02, 003-06)

##### AC-S1-F08-001-03 (boundary · DECISION)

**Given** filters that match nothing, **When** the search returns an empty page, **Then** an empty
message shows with a way to clear the filters. (AC-S1-F03-003-05)

##### AC-S1-F08-001-04 (positive · BR)

**Given** the default search, **Then** it shows Active accounts only; archived students appear only
when the account-status filter includes "Đã lưu trữ". (AC-S1-F03-003-01; BR-AUTH-71)

##### AC-S1-F08-001-05 (security · DECISION)

**Given** a student account, **Then** no menu entry leads to the search, and its address shows the
403 page. (AC-S1-F03-003-03)

### US-S1-F08-002 View a student's profile (P1)

Shows US-S1-F03-005.

##### AC-S1-F08-002-01 (positive · DECISION)

**Given** a staff user opens a student from the results, **When** `getStudentProfile` returns,
**Then** the page shows only the fields present in the response, with labels in Vietnamese; a
field absent for the role is not shown at all, while a present `null` shows "Chưa cập nhật".
(AC-S1-F03-005-01, 005-02, 005-03)

##### AC-S1-F08-002-02 (negative · DECISION)

**Given** a profile page, **When** the response is 404, **Then** the page says the student was not
found, the same for every cause. (AC-S1-F03-005-05, 005-06)

### US-S1-F08-003 Administrator corrects a profile (P2)

Shows US-S1-F03-002.

##### AC-S1-F08-003-01 (positive · DECISION)

**Given** a System Administrator on an APPROVED profile, **When** they edit full name, email,
faculty, academic program, enrollment status or gender and save, **Then** the client sends
`correctStudentProfile` with the profile's `version` and only the changed fields, and shows the
returned profile. Student ID and phone are shown read-only and never sent. (AC-S1-F03-002-03,
002-04, 002-05, 002-09)

##### AC-S1-F08-003-02 (negative · BR)

**Given** a correction, **When** the response is 409 `EMAIL_ALREADY_USED`, **Then** the email field
says it is used by another account; when 400, the field errors show. (AC-S1-F03-002-06)

##### AC-S1-F08-003-03 (concurrency · DECISION)

**Given** a correction, **When** the response is 409 `PROFILE_VERSION_CONFLICT`, **Then** the page
says the profile changed meanwhile, reloads it and keeps nothing silently. (AC-S1-F03-002-10)

##### AC-S1-F08-003-04 (negative · DECISION)

**Given** a profile that is not APPROVED, **Then** no edit action is offered; a 409
`PROFILE_STATE_CONFLICT` says the profile is not approved yet. Only the System Administrator sees
the edit action. (AC-S1-F03-002-08)

### US-S1-F08-004 Archive and reactivate (P2)

Shows US-S1-F03-004.

##### AC-S1-F08-004-01 (positive · BR)

**Given** a System Administrator on an Active student, **When** they choose "Lưu trữ" and confirm in
a dialog, **Then** `deactivateAccount` is sent and the account shows as archived; `changed: false`
says it was already archived. (AC-S1-F03-004-01, 004-02)

##### AC-S1-F08-004-02 (positive · BR)

**Given** an archived student, **When** the administrator chooses "Kích hoạt lại" and confirms,
**Then** `reactivateAccount` is sent and the account shows as Active. (AC-S1-F03-004-03)

##### AC-S1-F08-004-03 (security · BR)

**Given** a staff user who is not a System Administrator, **Then** neither action is offered.
(AC-S1-F03-004-04)

### US-S1-F08-005 Administrator resets a password (P2)

Shows US-S1-F02-012.

##### AC-S1-F08-005-01 (positive · DECISION)

**Given** a System Administrator on a student's page, **When** they choose "Đặt lại mật khẩu" and
confirm, **Then** `resetPassword` is sent and the temporary password shows once with a copy
button and a note that it will not be shown again and must be changed at next sign-in. It is
never stored, logged or put in the URL, and it is gone when the dialog closes.
(AC-S1-F02-012-04; BR-AUTH-192)

##### AC-S1-F08-005-02 (security · DECISION)

**Given** the administrator's own account, **Then** no reset action is offered; a 403 shows that an
administrator cannot reset their own password. (AC-S1-F02-012-05)

### Edge cases

- A search that returns 403 for Finance or Maintenance means a filter they may not use was sent;
  it should not happen because the filters are hidden.
- Archiving a student who is signed in ends their session on the next request (backend); the page
  only shows the new status.

## Requirements

- **FR-001**: Only the operations listed in Governing documents are called (Principle X).
- **FR-002**: Filters, columns and actions follow the field matrix for the user's roles; the
  backend still decides.
- **FR-003**: Search filters live in the URL query, so Back keeps them.
- **FR-004**: Every list and page shows loading, empty and error states.

## Key entities

- **StudentProfileView**, **AccountStateChange** (student-api).

## Success criteria

- **SC-001**: Every AC has a Vitest test named with its AC ID; `npm run test:ci` passes.

## Open items

| ID | Item | Effect |
| --- | --- | --- |
| OPEN-F08-1 | Closed 2026-11-24: FE-10 approved; registry entry added. | — |
| OPEN-F08-2 | No operation lists staff accounts, so password reset and archive cover students only in Sprint 1. | Scope |

## Assumptions

- Routes: `/sinh-vien` (search), `/sinh-vien/:accountId` (profile).
- Labels: account status Đang hoạt động / Đã lưu trữ.
