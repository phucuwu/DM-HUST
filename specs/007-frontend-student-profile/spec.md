# Feature Specification: S1-F07 Frontend student profile, review, corrections and history

> Sprint 2 source update, 2026-12-02: Approved 2.03 confirms Accommodation Staff as profile reviewer; 2.04 adds scoped profile evidence and application-only STUDYING gates. OPEN-F07-3 still identifies the pending backend/contract/UI delivery change. Housing Manager review ACs below describe the Sprint 1 agreement and do not prove delivery of the new role split. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/fe-s1-f07-f08-specs` (spec)

**Created**: 2026-11-24

**Status**: Approved 2026-11-24 (`backend/docs/reviews/sprint1/15-approval-record.md` FE-09). All
ACs are `ready`.

**Input**: "Finish the Sprint 1 frontend: students submit their profile, the Housing Manager
reviews it, approved students ask for corrections and see their change history, and the System
Administrator decides correction requests."

**Governing documents**:

- Constitution 2.1.0, Principle X.
- Contracts consumed (all `AGREED`):
  - `specs/002-identity-session/contracts/identity-api.yaml`: `getOwnStudentProfile`,
    `submitOwnStudentProfile`, `listProfilesForReview`, `approveProfile`, `rejectProfile`
  - `specs/003-student-accounts/contracts/student-api.yaml`: `getOwnProfileHistory`,
    `listOwnCorrectionRequests`, `submitCorrectionRequest`, `listCorrectionRequests`,
    `approveCorrectionRequest`, `rejectCorrectionRequest`
- Field rules: the field-level matrix in `specs/003-student-accounts/spec.md` (approved, D-1a).
- Depends on S1-F06 (client, session, shell).

No new business rule. Each story names the backend story it shows.

## Scope

**In**: own profile form before approval (submit, edit, resubmit after rejection), own profile
view and phone update after approval, correction requests by the student, own change history,
the Housing Manager review queue, the System Administrator correction-request queue.

**Out**: staff search and profile pages, administrator correction and archive (S1-F08), Google
linking (Sprint 2).

## User Scenarios & Testing

### US-S1-F07-001 Submit own profile (P1)

Shows US-S1-F02-013. A student without an approved profile fills in and submits it.

**Independent test**: a new student submits the profile and sees "Đang chờ duyệt"; a rejected
student sees the reason, edits and resubmits.

##### AC-S1-F07-001-01 (positive · DECISION)

**Given** a student whose profile is not submitted, **When** they fill in Student ID and full name
(required) and optionally phone, faculty, academic program, enrollment status and gender, and
submit, **Then** the client calls `submitOwnStudentProfile`, reloads `Me`, and the page shows the
status "Đang chờ duyệt". Enrollment status and gender are chosen from the agreed values only.
(AC-S1-F02-013-02; BQ-22d)

##### AC-S1-F07-001-02 (negative · DECISION)

**Given** the profile form, **When** a required field is empty or a field is longer than its
limit (Student ID 20, phone 20, full name, faculty and academic program 200), **Then** the error
shows next to the field and nothing is sent. **When** the response is 400 `VALIDATION_FAILED`,
**Then** each item of `error.details` shows next to its field. (AC-S1-F02-013-04; BQ-22e)

##### AC-S1-F07-001-03 (negative · BR)

**Given** a submission, **When** the response is 409 `STUDENT_ID_TAKEN`, **Then** the Student ID
field says the ID is already used, without naming who uses it. (AC-S1-F02-013-03)

##### AC-S1-F07-001-04 (positive · DECISION)

**Given** a PENDING or REJECTED profile, **When** the page opens, **Then** the form is filled with
the saved values from `getOwnStudentProfile`, a REJECTED profile shows its rejection reason, and
the student may edit and submit again, which makes it PENDING. (AC-S1-F02-013-02, 013-06)

### US-S1-F07-002 Approved profile and phone update (P2)

Shows US-S1-F02-013 after approval.

##### AC-S1-F07-002-01 (positive · DECISION)

**Given** a student with an APPROVED profile, **When** they open "Hồ sơ của tôi", **Then** every
own field shows read-only except the phone, with links to request a correction and to the change
history. (Field matrix, "Student, own, after approval")

##### AC-S1-F07-002-02 (positive · BR)

**Given** an APPROVED profile, **When** the student changes the phone and saves, **Then** the client
sends `submitOwnStudentProfile` with every other field unchanged, the new phone is shown, and the
status stays "Đã duyệt". (AC-S1-F02-013-08)

### US-S1-F07-003 Ask for a correction (P2)

Shows US-S1-F03-008.

##### AC-S1-F07-003-01 (positive · DECISION)

**Given** an approved student with no open request, **When** they choose one or more of full name,
email, faculty, academic program, enrollment status and gender, give a new value for each and a
reason, and send, **Then** the client calls `submitCorrectionRequest` with only the chosen fields,
and the request shows as "Đang chờ xử lý". The Student ID and phone are not offered.
(AC-S1-F03-008-01, 008-02)

##### AC-S1-F07-003-02 (negative · BR)

**Given** the correction form, **When** no field is chosen, the reason is empty or longer than
500 characters, or a value breaks its rule (lengths, email format, allowed values), **Then** the
errors show and nothing is sent; server `error.details` show next to their fields.
(AC-S1-F03-008-02)

##### AC-S1-F07-003-03 (negative · DECISION)

**Given** an open request exists, **When** the page opens, **Then** the form is replaced by the open
request and a note that only one request can be open; a 409 `CORRECTION_REQUEST_ALREADY_OPEN`
shows the same note. (AC-S1-F03-008-03)

##### AC-S1-F07-003-04 (positive · DECISION)

**Given** past requests, **When** the student opens the request list, **Then** they see their own
requests newest first with status, proposed values, reason and, when decided, the decision
reason. (AC-S1-F03-008-08, 008-09)

### US-S1-F07-004 Own change history (P2)

Shows US-S1-F03-009 and 010.

##### AC-S1-F07-004-01 (positive · DECISION)

**Given** a student, **When** they open the history, **Then** entries from `getOwnProfileHistory`
show newest first, each with time, event in words, the actor's role in words (never a name),
each changed field with old and new value, and the reason when present; more pages load on
request. (AC-S1-F03-009-01, 009-02)

##### AC-S1-F07-004-02 (boundary · DECISION)

**Given** a student with no history, **When** they open it, **Then** an empty message shows, not an
error. (AC-S1-F03-009-05)

##### AC-S1-F07-004-03 (positive · DECISION)

**Given** the home shows the "changed by the office" notice, **When** the student opens the history
from the notice's link, **Then** the cached home is refreshed, so the notice is gone when they go
back. (AC-S1-F03-010-02)

### US-S1-F07-005 Housing Manager reviews profiles (P1)

Shows US-S1-F02-013 for the reviewer.

##### AC-S1-F07-005-01 (positive · DECISION)

**Given** a Housing Manager, **When** they open "Duyệt hồ sơ", **Then** PENDING profiles from
`listProfilesForReview` show oldest submission first, 20 per page, with Student ID, full name and
submission time; opening one shows every submitted field. Only the Housing Manager sees this menu
entry; others get the 403 page. (AC-S1-F02-013-11, 013-07)

##### AC-S1-F07-005-02 (positive · DECISION)

**Given** an opened PENDING profile, **When** the Housing Manager approves it, **Then** the client
sends `approveProfile` with the profile's `version`, says it was approved and removes it from the
list. (AC-S1-F02-013-05)

##### AC-S1-F07-005-03 (negative · DECISION)

**Given** an opened PENDING profile, **When** the Housing Manager rejects it, **Then** a reason of
1–500 characters is required before `rejectProfile` is sent; on success the profile leaves the
list. (AC-S1-F02-013-06)

##### AC-S1-F07-005-04 (concurrency · DECISION)

**Given** an opened profile, **When** approve or reject returns 409 `PROFILE_VERSION_CONFLICT` or
`PROFILE_STATE_CONFLICT`, **Then** the page says the profile changed or was already decided and
reloads the list; nothing is retried silently. (AC-S1-F02-013-09)

### US-S1-F07-006 System Administrator decides correction requests (P2)

Shows US-S1-F03-008 for the administrator.

##### AC-S1-F07-006-01 (positive · DECISION)

**Given** a System Administrator, **When** they open "Yêu cầu sửa hồ sơ", **Then** OPEN requests show
oldest first, paginated, each with Student ID, full name, the current-to-proposed changes and
the reason. Only the System Administrator sees this entry; others get the 403 page.
(AC-S1-F03-008-05, 008-09)

##### AC-S1-F07-006-02 (positive · DECISION)

**Given** an OPEN request, **When** the administrator approves it, **Then** the request leaves the
list with a confirmation. **When** the response is 409 `EMAIL_ALREADY_USED`, **Then** the page says
the proposed email is used by another account and the request stays OPEN. (AC-S1-F03-008-06,
008-07)

##### AC-S1-F07-006-03 (negative · DECISION)

**Given** an OPEN request, **When** the administrator rejects it, **Then** a reason of 1–500
characters is required; on success the request leaves the list. (AC-S1-F03-008-08)

##### AC-S1-F07-006-04 (concurrency · DECISION)

**Given** an OPEN request, **When** approve or reject returns 409
`CORRECTION_REQUEST_STATE_CONFLICT`, **Then** the page says it was already decided and reloads the
list. (AC-S1-F03-008-10)

### Edge cases

- `getOwnStudentProfile` returns 404 for a profile never submitted: the form opens empty.
- A profile approved while the student has the form open: the next save returns 403; `Me` is
  reloaded and the approved view shows.
- Long names, faculties and reasons wrap at 360 px.

## Requirements

- **FR-001**: Only the operations listed in Governing documents are called (Principle X).
- **FR-002**: Field labels and enum values are shown in Vietnamese from the message module;
  Student ID, gender and enrollment status values are never typed free-form.
- **FR-003**: Decision buttons are disabled while a request is in flight, so a double click sends
  one request.
- **FR-004**: Every list shows loading, empty and error states.

## Key entities

- **StudentProfile** (identity-api): own profile and review item, with `status`,
  `rejectionReason`, `version`.
- **HistoryEntry**, **CorrectionRequest** (student-api).

## Success criteria

- **SC-001**: Every AC has a Vitest test named with its AC ID; `npm run test:ci` passes.
- **SC-002**: The demo flow register → submit → Housing Manager approves → student home works with
  mocks and with the real backend.

## Open items

| ID | Item | Effect |
| --- | --- | --- |
| OPEN-F07-1 | Closed 2026-11-24: FE-09 approved; registry entry added. | — |
| OPEN-F07-2 | Run against the real backend needs Docker or PostgreSQL on a team machine. | SC-002 |
| OPEN-F07-3 | BA role split (`Sprint_2_Role_Responsibilities_Decision.md`, 2026-11-24) moves profile approval to Accommodation Staff; the identity contract and backend still allow only the Housing Manager. The client follows the contract (user decision 2026-11-24) and keeps the reviewer role in one constant (`PROFILE_REVIEWER`); AC-S1-F07-005-01 and AC-S1-F06-004-06 change with the backend reconciliation. | AC-S1-F07-005-01, AC-S1-F06-004-06 |

## Assumptions

- Vietnamese labels: Đang học, Bảo lưu, Đã tốt nghiệp, Thôi học; Nam, Nữ, Khác.
- Routes: `/ho-so`, `/ho-so/yeu-cau-sua`, `/ho-so/lich-su`, `/duyet-ho-so`, `/yeu-cau-sua-ho-so`.
