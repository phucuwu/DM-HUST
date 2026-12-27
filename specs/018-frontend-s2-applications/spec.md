# Feature Specification: S2-F18 Frontend accommodation applications, review and appeals

**Feature Branch**: `docs/fe-s2-f13-spec`

**Created**: 2026-12-20

**Status**: Approved by the frontend lead (G4), 2026-12-20, the user's message "3. Duyệt". OPEN-FE-1 closed 2026-12-22 (lead). AC-S2-F18-006-04 and 006-05 added 2026-12-28 at the frontend lead's request: "Làm luôn phần chọn giấy tờ ở trang duyệt FE". US-S2-F18-008, AC-S2-F18-004-03 and 007-03 added 2026-12-28 on the frontend lead's message "Thanh bảo tôi làm luôn / Architect cũng duyệt luôn rồi. Làm nốt đi"; their text was written after it, so the lead confirms it on the PR.

**Input**: WBS 2.04 on the frontend (2.04 is "Fullstack"): students apply to an intake and follow their application; Accommodation Staff manage intakes, review applications and decide appeals.

**Governing documents**:

- Constitution 2.4.0, Principle X.
- Contract consumed: `specs/013-s2-applications/contracts/http-api.md`. Student DTOs frozen 2026-12-19 (S3), staff DTOs frozen 2026-12-20 (S4). The S1 to S4 routes are `AGREED` (OPEN-FE-1, 2026-12-22).
- Backend: S2-F13 slices S1 to S4, S7 for the evidence routes and S8 for the appeal files; S2-F12 slice S9 for `/api/me/profile/evidence-files` (`specs/013-s2-applications/spec.md`).
- Grants: `ACCOMMODATION_INTAKE_MANAGE`, `ACCOMMODATION_APPLICATION_REVIEW`, `ACCOMMODATION_APPEAL_REVIEW` (Accommodation Staff), classification `STUDENT`.
- Depends on S1-F06 (client, session, shell) and the shared form, dialog and table pieces of S1-F07 to S1-F09.

No new business rule. Each story names the backend story it shows.

## Scope

**In**: student intake list, application form, own applications, edit, withdraw and appeal; staff intake management, application list and detail, approve and reject, appeal list, uphold and dismiss.

**Out**: the allocation queue page and the queue position value (S2-F13 S5, OPEN-FE-2); the history of replaced documents (S2-F12); notifications (2.08).

## Access

| Page | Who |
| --- | --- |
| "Đợt đăng ký" (open intakes), "Hồ sơ đăng ký của tôi" | `STUDENT` |
| "Giấy tờ ưu tiên" | `STUDENT` |
| "Quản lý đợt đăng ký" | roles with `ACCOMMODATION_INTAKE_MANAGE` |
| "Xét duyệt hồ sơ" | roles with `ACCOMMODATION_APPLICATION_REVIEW` |
| "Khiếu nại" | roles with `ACCOMMODATION_APPEAL_REVIEW` |

The backend enforces every permission; hiding a menu entry is a convenience only.

## User Scenarios & Testing

### US-S2-F18-001 Apply to an open intake (P1)

Shows US-S2-F13-002.

##### AC-S2-F18-001-01 (positive)

**Given** a student, **When** they open "Đợt đăng ký", **Then** the published intakes load from `GET /api/me/intakes` with their dates, eligibility text and document rules, and a notice says that submitting does not guarantee accommodation.

##### AC-S2-F18-001-02 (positive)

**Given** an intake that is open now, **When** the student fills the stay dates (inside the intake's stay), optional preferences (at most 500 characters), the two priority claims and accepts the declaration, and submits, **Then** `POST /api/me/applications` is sent and the new application opens with its reference.

##### AC-S2-F18-001-03 (negative)

**Given** the form, **When** `stayStart` is after `stayEnd`, preferences exceed 500 characters or the declaration is not accepted, **Then** the form shows the error at the field and sends nothing.

##### AC-S2-F18-001-04 (negative)

**Given** a submission refused by the backend, **When** the response carries `INTAKE_NOT_OPEN`, `STUDENT_NOT_ELIGIBLE`, `STAY_OUTSIDE_INTAKE`, `APPLICATION_ACTIVE_EXISTS`, `ASSIGNMENT_STAY_OVERLAP`, `APPEAL_PENDING` or `VALIDATION_FAILED` details, **Then** the page shows the matching message in the selected language and keeps the input.

### US-S2-F18-002 Follow my applications (P1)

Shows US-S2-F13-003.

##### AC-S2-F18-002-01 (positive)

**Given** a student, **When** they open "Hồ sơ đăng ký của tôi", **Then** `GET /api/me/applications` lists reference, intake, status, requested dates and submission time, newest first, with paging.

##### AC-S2-F18-002-02 (positive)

**Given** a decided application, **When** the student opens it, **Then** it shows the decision (result, reason for a rejection, score for an approval, decision time, appeal deadline for a rejection) and the appeal outcome when there is one. It never shows reviewer identity or points per category (the DTO has none).

##### AC-S2-F18-002-03 (positive)

**Given** `queuePosition` is not null, **When** the application is shown, **Then** the position appears with the note that it may change. While it is null, nothing about a position is shown.

### US-S2-F18-003 Edit or withdraw (P1)

Shows US-S2-F13-004.

##### AC-S2-F18-003-01 (positive)

**Given** an active, not allocated application, **When** the student edits it, **Then** `PATCH /api/me/applications/{id}` is sent with the shown `revision` and the page shows the new state, including UNDER_REVIEW for an edited approval.

##### AC-S2-F18-003-02 (positive)

**Given** the same, **When** the student confirms a withdrawal with an optional reason (at most 500), **Then** `POST …/withdraw` is sent with `revision` and the application shows WITHDRAWN.

##### AC-S2-F18-003-03 (negative)

**Given** a stale page, **When** the backend answers `APPLICATION_REVISION_CHANGED`, **Then** the page says the application changed, reloads it and keeps nothing stale on screen. `APPLICATION_ALLOCATED`, `INTAKE_NOT_OPEN` and `APPLICATION_STATE_CONFLICT` show their messages. Edit and withdraw are not offered when `allocated` is true or the status is final.

### US-S2-F18-004 Appeal a rejection (P2)

Shows US-S2-F13-008 (student side).

##### AC-S2-F18-004-01 (positive)

**Given** a rejected application without an appeal and before `appealOpenUntil`, **When** the student submits a reason (at most 2000), **Then** `POST /api/me/applications/{id}/appeals` is sent and the appeal shows PENDING.

##### AC-S2-F18-004-02 (negative)

**Given** the appeal deadline has passed or an appeal exists, **When** the page is shown, **Then** no appeal action is offered; if the backend answers `APPEAL_WINDOW_CLOSED` or `APPEAL_EXISTS`, the message is shown and the application reloads.

##### AC-S2-F18-004-03 (positive)

**Given** the appeal form, **When** the student adds up to 5 files (PDF, JPG or PNG, at most 5 MB each) and sends it, **Then** the reason and the files are sent together as a multipart form; without files the JSON form is sent as before. A sixth file, an empty or larger file or another type is refused with a message and nothing is sent.

### US-S2-F18-005 Manage intakes (P1)

Shows US-S2-F13-001.

##### AC-S2-F18-005-01 (positive)

**Given** Accommodation Staff, **When** they open "Quản lý đợt đăng ký", **Then** `GET /api/intakes` lists intakes with status and dates, and they can create a draft (name only) and edit a draft with `version`.

##### AC-S2-F18-005-02 (positive)

**Given** a draft, **When** staff publish it, **Then** `POST …/publish` is sent with `version`; a published intake shows no edit action. Before it opens, staff can cancel it after confirming.

##### AC-S2-F18-005-03 (negative)

**Given** a refused command, **When** the backend answers `INTAKE_INCOMPLETE`, `INTAKE_PUBLISHED`, `INTAKE_WINDOW_OVERLAP`, `INTAKE_ALREADY_OPEN`, `INTAKE_NOT_PUBLISHED` or `INTAKE_VERSION_CHANGED`, **Then** the page shows the matching message; for a version change it reloads the intake.

### US-S2-F18-006 Review applications (P1)

Shows US-S2-F13-005.

##### AC-S2-F18-006-01 (positive)

**Given** Accommodation Staff, **When** they open "Xét duyệt hồ sơ", **Then** `GET /api/applications` lists applications filtered by intake and status, oldest submission first, with paging; opening one loads `GET /api/applications/{id}` with its revisions, reviews and appeal.

##### AC-S2-F18-006-02 (positive)

**Given** a SUBMITTED or UNDER_REVIEW application, **When** staff approve with a point (0 or 1) for each claimed category, or reject with a reason (at most 1000), **Then** the command is sent with the shown `revision` and the detail shows the new review. A point is offered only for a claimed category.

##### AC-S2-F18-006-03 (negative)

**Given** a refused decision, **When** the backend answers `APPLICATION_REVISION_CHANGED`, `STUDENT_NOT_STUDYING`, `REVIEW_CLOSED` or `APPLICATION_STATE_CONFLICT`, **Then** the message is shown and the application reloads.

##### AC-S2-F18-006-04 (positive)

**Given** an application with a claimed category, **When** staff approve it or uphold its appeal, **Then** `GET /api/applications/{id}/evidence` lists the student's files of that category, each file can be downloaded, and a point of 1 is sent with the chosen files as `evidenceRefs`.

##### AC-S2-F18-006-05 (negative)

**Given** a claimed category, **When** it has no file, **Then** 1 point is not offered; **When** 1 point has no chosen file, **Then** nothing is sent; **When** the backend answers `NOT_CURRENT`, **Then** the message is shown and the files reload.

### US-S2-F18-007 Decide appeals (P2)

Shows US-S2-F13-008 (staff side).

##### AC-S2-F18-007-01 (positive)

**Given** staff with `ACCOMMODATION_APPEAL_REVIEW`, **When** they open "Khiếu nại", **Then** `GET /api/appeals` lists appeals filtered by status, oldest first; they can uphold (points as in approval, optional note) or dismiss (note required), after confirming that the decision is final.

##### AC-S2-F18-007-02 (negative)

**Given** a refused decision, **When** the backend answers `APPEAL_DECIDED` or `STUDENT_NOT_STUDYING`, **Then** the message is shown and the list reloads.

##### AC-S2-F18-007-03 (positive)

**Given** staff with `ACCOMMODATION_APPEAL_REVIEW`, **When** they open the files of an appeal, **Then** `GET /api/appeals/{id}/files` lists them and each can be downloaded; an appeal without files says so.

### US-S2-F18-008 Keep my priority documents (P1)

Shows US-S2-F12-010 (2.03, student side) for the files that S2-F13 reads (S7-H1). Built in S2-F18 at A's request.

##### AC-S2-F18-008-01 (positive)

**Given** a student with an approved profile, **When** they open "Giấy tờ ưu tiên" from the profile or from a claimed category of the application form, **Then** the current files are listed per category, and they can add a file to a free slot of the category (`disability`, `hardship`, then `_2`, `_3`), replace one in its slot, download it, or remove it after confirming.

##### AC-S2-F18-008-02 (negative)

**Given** the same page, **When** the file is empty, larger than 5 MB or not a PDF, JPG or PNG, **Then** nothing is sent and a message says why; **When** the backend refuses it (`EVIDENCE_QUOTA_EXCEEDED` or another code), **Then** the message is shown and the list is unchanged.

### Edge cases

- A claim without a profile file is refused on apply and edit (`EVIDENCE_REQUIRED`, S2-F13 002-08); the page says so and links to "Giấy tờ ưu tiên" (US-S2-F18-008).
- Changing a document of an Approved application sends it back to review while the window is open (S2-F13 005-04); the documents page says so.
- Every page shows loading, empty and error states and works at phone and desktop widths.
- Times are shown in Vietnam time; dates are shown as dates (stay dates have no time).
- All text is in `messages.vi.ts` and `messages.en.ts` (S1-F11).

## Requirements

- **FR-001** The frontend calls only the routes and fields listed above, as written in the contract.
- **FR-002** Every command sends the `revision` or `version` it showed, and a conflict reloads the record.
- **FR-003** MSW mocks follow the contract exactly; each AC has a Vitest test named with its ID.

## Success Criteria

- **SC-001** A student can apply, see the result and appeal without help, in the two languages.
- **SC-002** A reviewer can decide an application in at most three actions from the list.
- **SC-003** No screen shows another student's data or a reviewer's identity to a student.

## Open items

| ID | Item | Owner |
| --- | --- | --- |
| OPEN-FE-1 | Closed 2026-12-22: the lead marked the S1 to S4 routes `AGREED` | — |
| OPEN-FE-2 | Queue page and position need S2-F13 S5 and its frozen `QueueEntry` | B, frontend lead |
| OPEN-FE-3 | Screen layouts: wireframes chosen by the frontend lead before code | Frontend lead |

## Assumptions

- The S1 shell, `RequireRole` and the permission helpers are reused; staff menus use the operations above through `Me.roles` and the matrix.
- The "no guarantee" and "position may change" notices are frontend text (S2-F13 handoff list).
