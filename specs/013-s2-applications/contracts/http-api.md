# S2-F13 HTTP API

**Status:** The S1 to S4 routes, their DTOs and error codes are AGREED (lead, 2026-12-22, OPEN-FE-1; [approval-record.md](../approval-record.md)). `GET /api/allocation-queue` (S5) is still a proposal; its DTOs are frozen. Operation names wait for F13-OW-02.

## Common rules

- Existing session rules apply: `access_token` HttpOnly cookie, CSRF (`XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header) on every unsafe method, existing CORS allowlist. No new authentication path.
- Success and error bodies use the agreed envelope; collections use the paginated envelope (`page` from 0, `size` default 20, maximum 100) with a stable unique tie-breaker.
- The operation is checked before any validation or lookup. A student asking for another student's record gets the same `404 NOT_FOUND` as for a missing one (AC-S2-F13-003-02).
- Commands on an existing application send the `revision` the caller saw; a different stored revision gives `409 APPLICATION_REVISION_CHANGED`.
- Times are ISO-8601 instants in UTC; dates are `yyyy-MM-dd`.

## Staff (Accommodation Staff)

| Method and path | Operation (proposed) | Request → response | Success | AC |
| --- | --- | --- | --- | --- |
| POST `/api/intakes` | `ACCOMMODATION_INTAKE_MANAGE` | IntakeDraft → Intake | 201 | 001-01 |
| PATCH `/api/intakes/{intakeId}` | `ACCOMMODATION_INTAKE_MANAGE` | IntakeDraft + `version` → Intake; the body replaces the whole draft | 200 | 001-01, 001-02, 001-05 |
| POST `/api/intakes/{intakeId}/publish` | `ACCOMMODATION_INTAKE_MANAGE` | `{version}` → Intake | 200 | 001-01, 001-05, 001-06 |
| POST `/api/intakes/{intakeId}/cancel` | `ACCOMMODATION_INTAKE_MANAGE` | `{version}` → Intake; a second cancel answers "No change" | 200 | 001-07 |
| GET `/api/intakes` | `ACCOMMODATION_INTAKE_MANAGE` | `published`, page → IntakePage | 200 | 001-01 |
| GET `/api/intakes/{intakeId}` | `ACCOMMODATION_INTAKE_MANAGE` | → Intake | 200 | 001-01 |
| GET `/api/applications` | `ACCOMMODATION_APPLICATION_REVIEW` | `intakeId`, `status`, page; default sort `submittedAt,asc` then `reference` → ApplicationSummaryPage | 200 | 005-01 |
| GET `/api/applications/{applicationId}` | `ACCOMMODATION_APPLICATION_REVIEW` | → StaffApplication (revisions, reviews, appeal) | 200 | 005-01 |
| GET `/api/applications/{applicationId}/evidence` | `ACCOMMODATION_APPLICATION_REVIEW` | → list of the student's files at the cutoff (S7) | 200 | 005-03, 005-05 |
| GET `/api/applications/{applicationId}/evidence/{fileId}` | `ACCOMMODATION_APPLICATION_REVIEW` | → the file's bytes, as an attachment (S7) | 200 | 005-03, 009-02 |
| POST `/api/applications/{applicationId}/approve` | `ACCOMMODATION_APPLICATION_REVIEW` | `{revision, disabilityPoint, hardshipPoint, evidenceRefs}` → StaffApplication | 200 | 005-01 to 005-03, 005-07 |
| POST `/api/applications/{applicationId}/reject` | `ACCOMMODATION_APPLICATION_REVIEW` | `{revision, reason}` → StaffApplication | 200 | 005-01, 005-02, 005-07 |
| GET `/api/allocation-queue` | `ACCOMMODATION_APPLICATION_REVIEW` | page → QueueEntryPage (order of contract r2 §2) | 200 | 006-01 |
| GET `/api/appeals` | `ACCOMMODATION_APPEAL_REVIEW` | `status`, page; default sort `filedAt,asc` then `id` → AppealPage | 200 | 008-04 |
| POST `/api/appeals/{appealId}/uphold` | `ACCOMMODATION_APPEAL_REVIEW` | `{decisionNote, disabilityPoint, hardshipPoint, evidenceRefs}` → Appeal | 200 | 008-04 to 008-06 |
| POST `/api/appeals/{appealId}/dismiss` | `ACCOMMODATION_APPEAL_REVIEW` | `{decisionNote}` → Appeal | 200 | 008-04 |

No endpoint moves a queue position or reopens an intake (AC-S2-F13-001-03, 006-04).

IntakeDraft: `name` (required), `opensAt`, `closesAt`, `stayStart`, `stayEnd`, `reviewDeadline` (instant) or `reviewDeadlineDate` (date, meaning 00:00 Vietnam time of the next day; not both), `allocationClosesAt`, `eligibilityText`, `documentRules` (`{"DISABILITY": [..], "FINANCIAL_HARDSHIP": [..]}`, at most 20 documents of at most 200 characters per category). Only the name is needed for a draft; fields that are present must be in order, or 400. Publishing fills a missing review deadline with 00:00 of the eighth day after the closing date (001-05). Intake adds `id`, `rankingPolicy`, `status` (`DRAFT`, `PUBLISHED`, `CANCELLED`), `publishedAt`, `cancelledAt` and `version`. Students get PublishedIntake: the same fields without `status`, `publishedAt`, `cancelledAt` and `version`; the "no guarantee" notice is frontend text.

## Student (own records only)

| Method and path | Request → response | Success | AC |
| --- | --- | --- | --- |
| GET `/api/me/intakes` | page → PublishedIntakePage (published, not cancelled; latest opening first) | 200 | 001-04, 001-07 |
| POST `/api/me/applications` | `{intakeId, stayStart, stayEnd, preferences, claimsDisability, claimsHardship, declarationAccepted}` → OwnApplication | 201 | 002-01 to 002-09 |
| GET `/api/me/applications` | page → OwnApplicationPage | 200 | 003-01 |
| GET `/api/me/applications/{applicationId}` | → OwnApplication | 200 | 003-01, 003-02 |
| PATCH `/api/me/applications/{applicationId}` | `{revision, stayStart, stayEnd, preferences, claimsDisability, claimsHardship}` → OwnApplication | 200 | 004-01 to 004-03 |
| POST `/api/me/applications/{applicationId}/withdraw` | `{revision, reason?}` → OwnApplication | 200 | 004-04, 004-05 |
| POST `/api/me/applications/{applicationId}/appeals` | `{reason}` → OwnApplication | 201 | 008-01, 008-03 |

Student operations require classification STUDENT and act only on the caller's own records (AC-S2-F13-009-02). The shapes below are **frozen** by the frontend lead on 2026-12-19 ([../approval-record.md](../approval-record.md), last section).

### Student DTOs (S3)

**SubmitApplicationRequest**

| Field | Type | Rule |
| --- | --- | --- |
| `intakeId` | uuid | Required |
| `stayStart`, `stayEnd` | date | Required; `stayStart <= stayEnd`, else 400 |
| `preferences` | string | Optional, at most 500 characters, advisory |
| `claimsDisability`, `claimsHardship` | boolean | Required |
| `declarationAccepted` | boolean | Must be `true`, else 400 `VALIDATION_FAILED` |

**EditApplicationRequest**: `revision` (long, required) plus `stayStart`, `stayEnd`, `preferences`, `claimsDisability`, `claimsHardship` with the rules above. The body replaces all editable fields; the declaration is not asked again.

**WithdrawApplicationRequest**: `revision` (long, required), `reason` (string, optional, at most 500 characters).

**OwnApplication**

| Field | Type | Note |
| --- | --- | --- |
| `id` | uuid | |
| `reference` | string | `APP-{yyyy}-{000000}` |
| `intakeId`, `intakeName` | uuid, string | |
| `status` | string | `SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `REJECTED`, `WITHDRAWN` |
| `allocated` | boolean | `true` once 2.05 has allocated it; edits and withdrawal are then refused |
| `stayStart`, `stayEnd` | date | |
| `preferences` | string or null | |
| `claimsDisability`, `claimsHardship` | boolean | |
| `submittedAt` | instant | Never changes |
| `applicationTime` | instant | `submittedAt`, then the latest edit time |
| `revision` | long | Send it back with edit and withdraw |
| `withdrawnAt`, `withdrawalReason` | instant or null, string or null | |
| `decision` | object or null | Latest review: `result` (`APPROVED`, `REJECTED`), `reason` (rejection only), `score` (0 to 2, approval only), `decidedAt`, `appealOpenUntil` (rejection only) |
| `appeal` | object or null | `status` (`PENDING`, `UPHELD`, `DISMISSED`), `filedAt`, `decisionNote`, `decidedAt` |
| `queuePosition` | integer or null | 1-based; `null` when not in the queue, and always `null` until S5 |
| `positionMayChange` | boolean | Always `true` |

It never contains another applicant's data, a reviewer's identity, evidence references or the points per category.

**OwnApplicationPage**: the paginated envelope of `OwnApplication`, newest `submittedAt` first, then `reference`.

### Staff DTOs (S4)

Frozen by the frontend lead on 2026-12-20 ([approval-record.md](../approval-record.md)). Paging, envelope and errors as elsewhere.

**ApplicationSummary** (items of `ApplicationSummaryPage`): `id`, `reference`, `intakeId`, `intakeName`, `studentAccountId`, `studentId`, `studentName`, `status`, `allocated`, `stayStart`, `stayEnd`, `claimsDisability`, `claimsHardship`, `submittedAt`, `applicationTime`, `revision`.

**StaffApplication**: every `ApplicationSummary` field, plus `preferences`, `withdrawnAt`, `withdrawalReason`, and:

| Field | Type | Content |
| --- | --- | --- |
| `revisions` | list | `revision`, `changedAt`, `stayStart`, `stayEnd`, `preferences`, `claimsDisability`, `claimsHardship`; oldest first |
| `reviews` | list | `id`, `revision`, `result`, `reason`, `disabilityPoint`, `hardshipPoint`, `score`, `evidenceRefs`, `decidedBy` (null for the automatic rejection), `decidedAt`, `appealOpenUntil`, `viaAppealId`; oldest first |
| `appeal` | `Appeal` or null | The latest appeal |

**Appeal** (also the items of `AppealPage`): `id`, `applicationId`, `reference`, `studentName`, `rejectionReviewId`, `reason`, `filedAt`, `status`, `decisionNote`, `decidedBy`, `decidedAt`.

**Request bodies**

| Body | Fields |
| --- | --- |
| ApproveRequest | `revision` (required), `disabilityPoint`, `hardshipPoint` (0 or 1, required; 1 only for a claimed category, else 400), `evidenceRefs` (list of `{fileId, version}`, optional; see "Evidence routes (S7)") |
| RejectRequest | `revision` (required), `reason` (required, nonblank, at most 1000) |
| FileAppealRequest (student) | `reason` (required, nonblank, at most 2000) → `OwnApplication` |
| UpholdRequest | `decisionNote` (optional, at most 1000), `disabilityPoint`, `hardshipPoint`, `evidenceRefs` as in ApproveRequest |
| DismissRequest | `decisionNote` (required, nonblank, at most 1000) |

### Evidence routes (S7)

Agreed 2026-12-27 (S7-H1 to S7-H3, [approval-record.md](../approval-record.md)); built with slice S7.

- The list holds the metadata of C-02 `EvidenceFile`: `fileId`, `slot`, `version`, `contentType`, `sizeBytes`, `sha256`, `uploadedAt`; ordered by `slot`.
- A slot starting with `disability` supports the disability claim, one starting with `hardship` the hardship claim.
- The cutoff is the one the decision uses (T112): for a review, now while the window is open and the closing instant after it; for an appeal, now.
- A point of 1 needs at least one reference of that category in `evidenceRefs`; else 400 with the detail `EVIDENCE_REQUIRED` on `disabilityPoint` or `hardshipPoint`.
- Every reference must be a version of this student current at the cutoff; else 400 with the detail `NOT_CURRENT` on `evidenceRefs`.
- A file that is not this student's gives 404. The content is sent with its stored type and `nosniff`.

### Appeal files (S8)

Written 2026-12-28 with slice S8; the frontend lead asked for it. No existing DTO or route changes.

| Method and path | Who | Content |
| --- | --- | --- |
| `POST /api/me/applications/{id}/appeals`, `multipart/form-data` | Student | Parts `reason` (as in FileAppealRequest) and `files` (0 to 5) → 201 `OwnApplication`. The JSON form stays, without files |
| `GET /api/appeals/{appealId}/files` | `ACCOMMODATION_APPEAL_REVIEW` | List of `fileId`, `contentType`, `sizeBytes`, `sha256`, `uploadedAt` |
| `GET /api/appeals/{appealId}/files/{fileId}` | `ACCOMMODATION_APPEAL_REVIEW` | The file as an attachment, stored type, `nosniff`, `no-store`; 404 for a file of another appeal |

- PDF, JPEG or PNG by content, 1 byte to 5 MB each. Else 400 on `files`: `TOO_MANY`, `REQUIRED`, `TOO_LARGE`, `UNSUPPORTED_TYPE`. A refused file stores nothing, not even the appeal.
- An appeal file is read by the reviewer; it is not a profile file. A priority point still needs a profile file (S7-H2).

### Queue DTOs (S5)

**Proposed, not frozen** (analysis S5-M1). The frontend lead freezes this before the endpoint ships (T075).

**QueueEntry** (items of `QueueEntryPage`, in the fixed order of contract r2 §2; the endpoint accepts no `sort`): `position` (1-based in the whole queue), `applicationId`, `reference`, `revision`, `intakeId`, `score` (0 to 2), `applicationTime`, `stayStart`, `stayEnd`, `preferences`, `allocationClosesAt`, `blocked` (`NOT_STUDYING`, `ACCOUNT_INACTIVE` or null). No student name, code or profile data (contract §2 "Privacy"); staff open the application for that.

## Error codes (proposed)

| Code | HTTP | When |
| --- | --- | --- |
| `VALIDATION_FAILED` | 400 | Syntax, required fields, lengths, `stayStart > stayEnd`, blank rejection or appeal reason |
| `AUTH_REQUIRED`, `FORBIDDEN`, `CSRF_INVALID` | 401, 403, 403 | Existing |
| `NOT_FOUND` | 404 | Missing or not the caller's |
| `INTAKE_INCOMPLETE` | 409 | Publish without a required field (001-01) |
| `INTAKE_PUBLISHED` | 409 | Any change to a published intake, or publishing it again (001-02) |
| `INTAKE_NOT_PUBLISHED` | 409 | Cancelling an intake that is not published (001-07) |
| `INTAKE_ALREADY_OPEN` | 409 | Cancelling at or after `opensAt` (001-07) |
| `INTAKE_WINDOW_OVERLAP` | 409 | Publishing an intake that opens at or before the allocation close of a published, not cancelled intake (001-06) |
| `INTAKE_VERSION_CHANGED` | 409 | Stale intake `version` |
| `INTAKE_NOT_OPEN` | 409 | Unpublished, not yet open, or at/after `closesAt` for submissions and edits (001-03, 002-03, 004-03) |
| `STUDENT_NOT_ELIGIBLE` | 409 | Account Inactive or not STUDYING; `details` names the failed gate (002-02). A profile that is not approved is refused before this, by the pre-approval filter: 403 `PROFILE_NOT_APPROVED` (S1-F02). Nothing is written in either case. |
| `STAY_OUTSIDE_INTAKE` | 409 | Dates outside the intake's stay range (002-04) |
| `APPLICATION_ACTIVE_EXISTS` | 409 | Another active application in the same intake (002-05) |
| `ASSIGNMENT_STAY_OVERLAP` | 409 | Overlap with an Allocated or CheckedIn assignment (002-06) |
| `EVIDENCE_REQUIRED` | 409 | Submit or edit claims a category without a current profile file for it (002-08) |
| `APPEAL_PENDING` | 409 | New application while an appeal for the intake is pending (002-09) |
| `APPLICATION_REVISION_CHANGED` | 409 | Stale `revision` (005-07 and every command) |
| `APPLICATION_STATE_CONFLICT` | 409 | Command not allowed in the current status |
| `APPLICATION_ALLOCATED` | 409 | Edit or withdrawal after allocation (004-03, 004-05) |
| `APPEAL_WINDOW_CLOSED` | 409 | At or after `appealOpenUntil` (008-01) |
| `APPEAL_EXISTS` | 409 | Second appeal against one rejection (008-01) |
| `APPEAL_DECIDED` | 409 | Second decision on an appeal (008-04) |
| `STUDENT_NOT_STUDYING` | 409 | Approval of a non-STUDYING student (005-02) |
| `REVIEW_CLOSED` | 409 | An ordinary review at or after the intake's `reviewDeadline` (005-06); frozen with S4 |
