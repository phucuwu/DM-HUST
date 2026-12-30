# S2-F14 backend HTTP API handoff (v1)

**Producer** D (accommodation module) · **Consumers** frontend (screens are out of this assignment), and nothing else in the backend · **Date** 2026-12-05, updated 2026-12-27
**Status:** the student endpoints S-1 to S-4 are **FROZEN as v1** by [DEC5] L-14 ("A", relayed 2026-12-06, no name). The relay does not show whether the lead, the frontend lead or both gave that answer. T-1 to T-16 and the status `REVERSED` (v1.1) are **FROZEN** as implemented by [DEC15] (relayed 2026-12-28, no name), and T-17 to T-19 by [DEC18] (relayed 2026-12-30, no name). The other staff endpoints are BLOCKED shapes: their DTOs are frozen with the lead and the frontend lead before code.
**Machine-readable form:** [accommodation-api.yaml](accommodation-api.yaml) (OpenAPI 3.0.3; `x-status: FROZEN` on S-1 to S-4 and T-1 to T-19, `BLOCKED` elsewhere). `AccommodationContractConformanceIT` reads it and compares the live operations, parameters, status codes and required success fields of S-1 to S-4 with it, as `OccupancyContractConformanceIT` does for occupancy; `BLOCKED` operations are left out.

This handoff is for the backend contract only. It contains no client code.

## 1 Status of each endpoint

| Status | Meaning |
| --- | --- |
| **FROZEN** | Serves `ready` ACs that need no blocked command; frozen as v1 ([DEC5] L-14). Changes follow section 5 |
| **BLOCKED** | Serves a `blocked` AC, or needs a blocked producer such as building scope (OPEN-02). The shape is shown so that producers can agree their contracts; it is not proposed for freeze yet and is not exposed before its slice ships |
| **PROPOSED** | The full shape is sent for the frontend lead's review. The review freezes it. None is left since 2026-12-30 ([DEC18]) |

## 2 Common rules (all endpoints)

- **Base path:** `/api`, with no version prefix (constitution §VI).
- **Authentication:** the existing session. The access JWT is in the `access_token` HttpOnly cookie (Path=/api, SameSite Lax) and the refresh token in `refresh_token` (Path=/api/auth/refresh, SameSite Strict). No new authentication path, cookie or header is added.
- **CSRF:** every unsafe method (POST, PATCH, PUT, DELETE) needs the `X-XSRF-TOKEN` header matching the `XSRF-TOKEN` cookie; otherwise `403 CSRF_INVALID`. CORS uses the existing allowlist.
- **Order of checks:**
  1. authentication (`401 AUTH_REQUIRED`);
  2. operation or classification (`403 FORBIDDEN`);
  3. body validation (`400 VALIDATION_FAILED`);
  4. lookup and record scope (`404 NOT_FOUND`);
  5. business rules (`409`).

  A record outside the caller's ownership or building scope gives the same `404 NOT_FOUND` as a missing one. No response reveals that it exists (constitution §VI, AC-S2-F14-004-02, 008-02, 009-02).
- **Envelopes:** success `{"success": true, "data": …, "message": null}`. Error `{"success": false, "data": null, "error": {"code", "message", "details": [{"field", "code", "message"}]}}`. Unknown JSON fields are refused with `400 VALIDATION_FAILED` and detail code `UNKNOWN_FIELD`.
- **Collections:** query `page` (from 0), `size` (default 20, maximum 100) and `sort=field,asc|desc` from each endpoint's whitelist. The server appends `id` as the unique tie-breaker. The response is `{"items": […], "page", "size", "totalElements", "totalPages"}`.
- **Time:**
  - Instants are ISO-8601 UTC strings, stored with microsecond precision; extra digits are truncated.
  - Dates are `yyyy-MM-dd` business dates in `Asia/Ho_Chi_Minh` (`dms.business-timezone`).
  - An optional `effectiveAt` that is absent means the server clock at recording (P-02). A value later than the recording instant gives `409 EFFECTIVE_TIME_IN_FUTURE` (A-1).
- **Reasons:** nonblank after trimming, at most 1000 Unicode code points (P-06).
- **Contention:** a lock wait beyond the connection's `lock_timeout` (5 s, `application.yml`) gives the platform policy's single error code, `409 CONCURRENT_RETRY` ([DEC3] L-12). S-3 and S-4 are answered without a retry: their transaction is owned by `AuditedOperations`, and `platform.persistence.ContentionRetry` (on `main` since PR #69) refuses to run inside an active transaction. Nothing is partly written.
- **Commands carry no `version`.** Each transition is checked against the current state after locking (research R-10). Responses include `version` where staff see it.

## 3 Student endpoints (own records only)

Caller: an account classified STUDENT. A staff caller gets `403 FORBIDDEN`. No `Operation` is needed (self-service by ownership, P-08). The existing pre-approval restriction applies unchanged.

| # | Method and path | Request → response | Success | ACs | Status |
| --- | --- | --- | --- | --- | --- |
| S-1 | GET `/api/me/room-assignments` | `page`, `size`, `sort` (whitelist `startDate`, `createdAt`; default `startDate,desc`) → page of `OwnRoomAssignment` | 200 | 008-01 | FROZEN |
| S-2 | GET `/api/me/room-assignments/{assignmentId}` | → `OwnRoomAssignment` | 200 | 008-01, 008-02 | FROZEN |
| S-3 | POST `/api/me/room-assignments/{assignmentId}/cancellation-requests` | `{"reason"}` → `OwnCancellationRequest` | 201 | 004-01, 004-02 | FROZEN |
| S-4 | POST `/api/me/cancellation-requests/{requestId}/withdraw` | no body → `OwnCancellationRequest` | 200 | 004-02, 004-03 | FROZEN |

### `OwnRoomAssignment`

| Field | Type | Notes |
| --- | --- | --- |
| `id` | uuid | |
| `status` | `ALLOCATED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED` | v1 has no reversed value. [DEC5] DM-10 and G-4 add `REVERSED` (AC 008-04), which arrives in v1.1 with slice S6 after the frontend lead's review (DR-40). It is implemented on the draft S6 branch; no such row exists before S6 ships |
| `room` | `{roomId, buildingId, buildingCode, floor, roomNumber}`; `floor` and `roomNumber` are strings, as in the housing room API ([DEC7] Q-R6-1) | Labels from `housing.contract.RoomDirectoryQuery` (research R-18), also for an Inactive room (008-01). No capacity, rent or other residents |
| `startDate`, `expectedEndDate` | date, date or null | |
| `upcoming` | boolean | `status = ALLOCATED` and `now` is before 00:00 business time (`Asia/Ho_Chi_Minh`) of the day after `expectedEndDate`; always `true` for an ALLOCATED row without `expectedEndDate`. For an ALLOCATED row this equals `now < reserved_until`, so the value does not change when S3 adds that column. Adds no physical occupancy (008-01). Wording clarified in v1, no shape change ([DEC6] Q-FE-1) |
| `checkedInAt`, `checkedOutAt`, `cancelledAt` | instant or null | Current effective instants |
| `cancellationRequests` | array of `OwnCancellationRequest` | Newest first (`submittedAt` desc, then `id`) |

### `OwnCancellationRequest`

| Field | Type | Notes |
| --- | --- | --- |
| `id`, `assignmentId` | uuid | |
| `status` | `PENDING`, `WITHDRAWN`, `APPROVED`, `REJECTED` | APPROVED and REJECTED appear only once 004-04 ships; the fields exist from v1 so that adding them is not a breaking change |
| `reason` | string | The student's own reason |
| `submittedAt`, `withdrawnAt`, `decidedAt` | instant or null | |
| `decisionReason` | string or null | Optional staff reason (P-05). The reviewer's identity is never returned |

### Errors (student)

| Code | HTTP | When | Endpoints |
| --- | --- | --- | --- |
| `VALIDATION_FAILED` | 400 | Missing, blank or longer than 1000 code points `reason`; unknown field; malformed UUID path variable | S-3 |
| `AUTH_REQUIRED` | 401 | No valid session | all |
| `FORBIDDEN` | 403 | Caller is not classified STUDENT | all |
| `PROFILE_NOT_APPROVED` | 403 | Student whose profile is not APPROVED: the existing pre-approval allowlist refuses every path not on it ([DEC6] Q-BA-1, Q-FE-2) | all |
| `CSRF_INVALID` | 403 | Missing or wrong CSRF token | S-3, S-4 |
| `NOT_FOUND` | 404 | Missing, or another student's assignment or request (004-02, 008-02) | S-2 to S-4 |
| `CANCELLATION_REQUEST_PENDING` | 409 | A Pending request already exists for the assignment (004-01) | S-3 |
| `ASSIGNMENT_STATE_CONFLICT` | 409 | The own assignment is CheckedIn, Cancelled or CheckedOut (004-02) | S-3 |
| `CANCELLATION_REQUEST_STATE_CONFLICT` | 409 | The request is not Pending (004-03) | S-4 |
| `CONCURRENT_RETRY` | 409 | A lock wait past the connection's lock timeout ([DEC3] L-12). It is answered without a retry, because `AuditedOperations` owns the transaction; nothing was written ([DEC6] Q-FE-2) | S-3, S-4 |

### Examples

Submit a request (S-3):

```http
POST /api/me/room-assignments/7b1c9a52-0c33-4d64-9a3e-2f61f0c0a001/cancellation-requests
Cookie: access_token=…; XSRF-TOKEN=abc
X-XSRF-TOKEN: abc
Content-Type: application/json

{"reason": "Family moved closer to campus"}
```

```json
{
  "success": true,
  "data": {
    "id": "0d3e4f10-6f1b-4c3a-8d0e-5a2b9c7e0b11",
    "assignmentId": "7b1c9a52-0c33-4d64-9a3e-2f61f0c0a001",
    "status": "PENDING",
    "reason": "Family moved closer to campus",
    "submittedAt": "2026-12-05T03:00:00Z",
    "withdrawnAt": null,
    "decidedAt": null,
    "decisionReason": null
  },
  "message": null
}
```

A second request while one is Pending:

```json
{
  "success": false,
  "data": null,
  "error": {"code": "CANCELLATION_REQUEST_PENDING", "message": "A cancellation request for this assignment is already pending.", "details": []}
}
```

Own assignments (S-1, abbreviated):

```json
{
  "success": true,
  "data": {
    "items": [
      {
        "id": "7b1c9a52-0c33-4d64-9a3e-2f61f0c0a001",
        "status": "ALLOCATED",
        "room": {"roomId": "5c0e…", "buildingId": "11aa…", "buildingCode": "B5", "floor": "3", "roomNumber": "305"},
        "startDate": "2027-01-10",
        "expectedEndDate": "2027-06-30",
        "upcoming": true,
        "checkedInAt": null,
        "checkedOutAt": null,
        "cancelledAt": null,
        "cancellationRequests": []
      }
    ],
    "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
  },
  "message": null
}
```

All identifiers in examples are synthetic.

## 4 Staff endpoints (Accommodation Staff)

Every staff endpoint needs the operation below and the record's building in the caller's current building scope, read per request from A's contract (C-04). That contract, `housing.contract.AccommodationScope`, is on `main` (PR #82; its use confirmed in [DEC9] Q8-A-2). T-1 and T-2, T-3 to T-14, and T-15 and T-16 (S3, S4 and S6 subsections below) are FROZEN ([DEC15]); the others stay BLOCKED until their slice ships.

| # | Method and path | Operation (proposed, L-4) | Request → response | Success | ACs | Blocked by |
| --- | --- | --- | --- | --- | --- | --- |
| T-1 | GET `/api/allocation-candidates?roomId=` | `ROOM_ALLOCATE` | → candidates in B's order, each with D's room-specific result (qualifies, or a skip reason code) | 200 | 001-01, 001-02 | FROZEN ([DEC15]) |
| T-2 | POST `/api/room-assignments` | `ROOM_ALLOCATE` | `{roomId, applicationId, applicationRevision}` → `RoomAssignment` | 201 | 001-01 to 001-12 | FROZEN ([DEC15]) |
| T-3 | GET `/api/room-assignments` | `ASSIGNMENT_READ` | `roomId`, `buildingId`, `status`, `studentAccountId`; sort `startDate`, `createdAt` → page of `RoomAssignment` | 200 | 009-02 | FROZEN ([DEC15]) |
| T-4 | GET `/api/room-assignments/{id}` | `ASSIGNMENT_READ` | → `RoomAssignment` with residency events and requests | 200 | 009-02, 007-01 | FROZEN ([DEC15]) |
| T-5 | POST `/api/room-assignments/{id}/check-in` | `CHECK_IN_RECORD` | `{effectiveAt?}` → `{assignment, alreadyCompleted}`; continuation when the student holds a CheckedIn stay | 200 | 002-01 to 002-08 | FROZEN ([DEC15]) |
| T-6 | POST `/api/room-assignments/{id}/transfer` | `ROOM_TRANSFER` | `{targetRoomId, effectiveAt?, reason, revisedExpectedEndDate?}` → `{closed, created}` | 201 | 003-01 to 003-05 | FROZEN ([DEC15]) |
| T-7 | POST `/api/room-assignments/{id}/checkout` | `CHECK_OUT_RECORD` | `{effectiveAt?, reason?}` → `{assignment, clearance}` | 200 | 006-01, 006-02, 006-06 | FROZEN ([DEC15]) |
| T-8 | POST `/api/room-assignments/{id}/cancel` | `ASSIGNMENT_CANCEL` | `{reason, effectiveAt?}` → `RoomAssignment` | 200 | 005-02, 005-03 | FROZEN ([DEC15]) |
| T-9 | GET `/api/cancellation-requests?status=` | `ASSIGNMENT_CANCELLATION_DECIDE` | sort `submittedAt` (default asc) → page of `StaffCancellationRequest` | 200 | 004-04 | FROZEN ([DEC15]) |
| T-10 | POST `/api/cancellation-requests/{id}/approve` | `ASSIGNMENT_CANCELLATION_DECIDE` | `{reason?}` → `StaffCancellationRequest` | 200 | 004-04, 004-05 | FROZEN ([DEC15]) |
| T-11 | POST `/api/cancellation-requests/{id}/reject` | `ASSIGNMENT_CANCELLATION_DECIDE` | `{reason?}` → `StaffCancellationRequest` | 200 | 004-04 | FROZEN ([DEC15]) |
| T-12 | GET `/api/no-show-review` | `NO_SHOW_LIST_READ` | sort `reservedUntil` (default asc) → page of `RoomAssignment` | 200 | 005-01 | FROZEN ([DEC15]) |
| T-13 | GET `/api/overstay-conflicts` | `ASSIGNMENT_READ` | → page of conflicts | 200 | 007-03 | FROZEN ([DEC15]) |
| T-14 | GET `/api/enrollment-review` | `ASSIGNMENT_READ` | → Allocated assignments whose student is no longer STUDYING | 200 | 002-06 | FROZEN ([DEC15]) |
| T-15 | POST `/api/residency-events/{eventId}/corrections` | `RESIDENCY_CORRECT` | `{correctedEffectiveAt, reason}` → `ResidencyEvent` | 201 | 007-01, 007-02 | FROZEN ([DEC15]) |
| T-16 | POST `/api/residency-events/{eventId}/reversal` | `RESIDENCY_CORRECT` | `{reason}` → `ResidencyEvent` | 201 | 007-04 to 007-07 | FROZEN ([DEC15]) |
| T-17 | GET `/api/clearances?status=` and `/api/clearances/{id}` | `CLEARANCE_READ` | → `Clearance` (state, blocking categories, reference time only, BA-9) | 200 | 006-05 | FROZEN ([DEC18]) |
| T-18 | GET `/api/clearance-review-items` | `CLEARANCE_READ` | → page of review items | 200 | 006-07 | FROZEN ([DEC18]) |
| T-19 | POST `/api/clearance-review-items/{reviewItemId}/resolve` | `CLEARANCE_REVIEW_RESOLVE` | `{note?}`, at most 1000 code points → the review item, resolved with actor, time and note | 200 | 006-08 | FROZEN ([DEC18]) |

Notes:

- **T-2.** D asks B's claim inside its own transaction and refuses with D codes (research R-14). The response never includes a candidate's profile data.
- **T-5.** A repeat with identical facts returns `200` with `alreadyCompleted: true` and writes nothing (002-02).
- **T-18, T-19.** Staff resolve a review item with T-19, which [DEC5] G-1 decided (AC 006-08). Its operation is `CLEARANCE_REVIEW_RESOLVE` ([DEC15] Q12-LD-3). Resolving an item twice gives `409 CLEARANCE_REVIEW_ITEM_RESOLVED`.
- **Display fields.** The staff DTO's student fields (Student ID, full name) come from `student.contract.StudentLabels` (S2-F12 C-04, on `main`), agreed for staff views and limited to labels. Earlier text said they waited for A's contract (G-2 in [DEC5]); that contract is now delivered.
- **Audit history.** 2.05 serves no audit-history endpoint. 2.08 (A) serves it and calls D's scope check (C-15, [DEC3] L-9).

### S3 shapes for the frontend lead's review (T-1, T-2)

**Status: FROZEN as implemented, 2026-12-28 ([DEC15]).** The rest of this paragraph is as sent for the review. [DEC9] Q8-FE-1 asks D to send the S3 shapes to the frontend lead now that r2 is approved; the DTOs are frozen at that review. Until then T-1 and T-2 stay `x-status: PROPOSED` in [accommodation-api.yaml](accommodation-api.yaml), which now holds their full schemas and an `x-review` note. They are not exposed before S3 ships (section 5). The questions put to the frontend lead with this text are Q11-FE-1 to Q11-FE-3 (round 11).

What is on `main` for these two endpoints: B's interfaces `AllocationQueue` and `AllocationClaim` (PR #123) and B's implementations (PRs #194 and #195); A's `AccommodationScope` (PR #82); `StudentLabels` (S2-F12 C-04), for the Student ID and full name only; the operation `ROOM_ALLOCATE` (PR #69).

#### T-1 GET `/api/allocation-candidates?roomId=` (`listAllocationCandidates`)

The ranked queue of B, in B's order, each candidate evaluated for one room. The list is an unlocked snapshot. It helps staff pick a candidate; T-2 checks everything again under lock (AC-S2-F14-001-02, 001-10).

- **Checks:** `ROOM_ALLOCATE`; `roomId` a UUID (`400 VALIDATION_FAILED`); the room exists and its building is in the caller's scope, otherwise `404 NOT_FOUND`; the room is Available with an Active effective type, otherwise `409 ROOM_NOT_ALLOCATABLE` (001-06, Q11-FE-2).
- **Query:** `roomId` (required), `page`, `size`. No `sort`: the order is B's (score desc, application time asc, reference asc) and nobody can change it (APP-Q03).
- **Response `200`:** `AllocationCandidatePage`, the common page with these extra fields:

| Field | Type | Meaning |
| --- | --- | --- |
| `room` | `RoomLabel` | The room evaluated (the v1 type) |
| `evaluatedAt` | instant | Server time of the snapshot |
| `firstQualifyingApplicationId` | uuid or null | The first candidate in the whole queue, not only this page, whose `result` is `QUALIFIES`. Null when none does. Only this candidate can be allocated R (001-02) |
| `items` | `AllocationCandidate[]` | One page of the queue |

`AllocationCandidate`:

| Field | Type | Source | Meaning |
| --- | --- | --- | --- |
| `applicationId` | uuid | B | Sent back in T-2 |
| `applicationRevision` | int64 | B | Sent back in T-2; a change gives `409 APPLICATION_REVISION_CHANGED` |
| `reference` | string | B | The application reference |
| `position` | int | B | 1-based position in the whole queue |
| `score` | int, 0 to 2 | B | Priority score |
| `applicationTime` | instant | B | |
| `stayStart`, `stayEnd` | date | B | Inclusive business dates of the requested stay |
| `preferences` | string or null | B | Advisory free text; it never blocks an allocation (001-03) |
| `allocationClosesAt` | instant | B | The intake's cutoff; T-2 is refused at or after it (001-04) |
| `student` | `StudentLabel` | `StudentLabels` | `{accountId, studentId, fullName}`; `studentId` and `fullName` are null when the label is Unknown. No other profile data (Q11-FE-1) |
| `result` | `QUALIFIES` or `SKIPPED` | D | For this room, at `evaluatedAt` |
| `skipReason` | enum or null | D | Set exactly when `SKIPPED`: `NOT_STUDYING`, `ACCOUNT_INACTIVE`, `OVERLAPPING_ASSIGNMENT`, `NO_CAPACITY_FOR_STAY`. The closed list of [DEC3] BA-12, the same codes as `allocation_skip.reason_code`. When several apply, the first in this order is shown |

There is no gender field and no field for a staff-entered reason (001-03, [DEC3] BA-12).

#### T-2 POST `/api/room-assignments` (`allocateRoom`)

- **Body:** `{roomId, applicationId, applicationRevision}`, all required, no other field. The stay dates come from the application, not from the request.
- **Checks, after the locks of plan.md "Lock order per command", row Allocate:** `ROOM_ALLOCATE` and the room in the caller's scope (else `404 NOT_FOUND`); B's claim; the room Available with an Active effective type; queue order and skips; capacity in every interval of the stay; no overlapping assignment of the student; the cutoff, with the clock read after the locks.
- **Success `201`:** `RoomAssignment`, and a `Location` header `/api/room-assignments/{id}`. The same transaction writes the assignment, the `allocation_skip` rows of the higher-ranked candidates skipped for this room, a `residency_event` `ALLOCATED`, the audit entry and one outcome record (001-01, 001-02).
- **Failure:** nothing is written except the REJECTED audit entry (001-10). The codes are those of the staff error table below; B's `APPLICATION_NOT_FOUND` becomes `404 NOT_FOUND` and B's `ACCOUNT_INACTIVE` becomes `STUDENT_ACCOUNT_INACTIVE` (research R-14). `CANDIDATE_OUT_OF_ORDER` names no other candidate: staff read T-1 again.
- **Repeat:** the endpoint is not idempotent. A second confirmation of the same application is refused with `APPLICATION_ALREADY_ALLOCATED` or `APPLICATION_REVISION_CHANGED` (001-05).

`RoomAssignment` (the staff DTO; T-3 and T-4 will return it as well):

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | uuid | |
| `version` | int64 | Shown to staff; commands do not send it (section 2) |
| `status` | enum | `ALLOCATED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED` (`REVERSED` with v1.1 and S6) |
| `room` | `RoomLabel` | |
| `student` | `StudentLabel` | As in T-1 |
| `applicationId` | uuid or null | Set on a row created by allocation; null on a transfer or continuation row and on legacy rows |
| `previousAssignmentId` | uuid or null | Set on a transfer or continuation row (S4) |
| `startDate`, `expectedEndDate` | date, date or null | Inclusive business dates |
| `reservedFrom`, `reservedUntil` | instant, instant or null | The reservation interval `[effective_start_at, reserved_until)` (data-model section 1) |
| `checkedInAt`, `checkedOutAt`, `cancelledAt` | instant or null | Current effective instants |
| `endReason` | enum or null | `DEPARTURE`, `TRANSFER`, `CONTINUATION`; set exactly when `CHECKED_OUT` |
| `cancellationKind` | enum or null | `STUDENT_REQUEST`, `STAFF`; set exactly when `CANCELLED` |
| `skips` | array | The candidates skipped for this allocation, in queue order: `{applicationId, queuePosition, reasonCode}`. Empty for other rows |
| `createdAt` | instant | Recording time |

#### Example: T-2 success

```http
POST /api/room-assignments
X-XSRF-TOKEN: …

{"roomId": "3f1c…", "applicationId": "9a20…", "applicationRevision": 4}
```

```json
{
  "success": true,
  "data": {
    "id": "b7e1…",
    "version": 0,
    "status": "ALLOCATED",
    "room": {"roomId": "3f1c…", "buildingId": "11aa…", "buildingCode": "B1", "floor": "3", "roomNumber": "305"},
    "student": {"accountId": "c0de…", "studentId": "20210001", "fullName": "Nguyễn Văn A"},
    "applicationId": "9a20…",
    "previousAssignmentId": null,
    "startDate": "2027-02-01",
    "expectedEndDate": "2027-06-30",
    "reservedFrom": "2027-01-31T17:00:00Z",
    "reservedUntil": "2027-06-30T17:00:00Z",
    "checkedInAt": null,
    "checkedOutAt": null,
    "cancelledAt": null,
    "endReason": null,
    "cancellationKind": null,
    "skips": [{"applicationId": "77b3…", "queuePosition": 1, "reasonCode": "NO_CAPACITY_FOR_STAY"}],
    "createdAt": "2027-01-10T02:15:00Z"
  },
  "message": null
}
```

#### Open points for the review

| ID | Question | D's proposal |
| --- | --- | --- |
| Q11-FE-1 | Does T-1 show each candidate's Student ID and full name? The queue is shared across buildings, so a staff member sees candidates who may end up in other buildings | Yes, labels only, through `StudentLabels`, which was agreed for staff views |
| Q11-FE-2 | A room that is not allocatable: `409 ROOM_NOT_ALLOCATABLE` for the whole T-1 list, or `200` with a flag on `room`? | `409`: the room picker shows only allocatable rooms, and nothing on the list could be allocated |
| Q11-FE-3 | T-1 paged with the common page, plus `firstQualifyingApplicationId` for the whole queue? | Yes: the queue can be long, and the first qualifying candidate may be on a later page |

### S4 shapes for the frontend lead's review (T-3 to T-14)

The full schemas and the codes of each operation are in [accommodation-api.yaml](accommodation-api.yaml). What a client cannot read there:

- **Scope.** Lists hold only records of the caller's current buildings. A single record, or a target room, outside them is `404 NOT_FOUND`.
- **T-3, T-9, T-12, T-13, T-14** use the common page. Filters that name a building or room outside the caller's scope give an empty page, not an error.
- **T-5.** Without `effectiveAt` the arrival is now. For a student who is CHECKED_IN in another assignment it is a continuation: that assignment ends at the same instant with `endReason: CONTINUATION`, and staff need scope over both rooms. A repeat with the recorded time, or with none, answers `alreadyCompleted: true`.
- **T-6** answers `201` with both sides, `closed` and `created`. `revisedExpectedEndDate` can only shorten the stay.
- **T-7** answers the assignment and its clearance, always `PENDING` here. A departure before the expected end date needs a `reason`.
- **T-8, T-10.** T-8 is refused while the student's request is Pending; decide it with T-10 or T-11 instead.
- **T-13** has one item per room: the residents past their planned end, and the later reservations they block.

#### Open points for the review

Q14-FE-1 (the shapes), Q14-FE-2 (two codes not proposed before) and Q14-FE-3 (`404` for a target room out of scope), with D's defaults, are in [DEC13].

### S6 shapes for the frontend lead's review (T-15, T-16)

- **`eventId`** comes from the `events` of T-4. For a transfer or continuation, either of its two events may be named; the answer names the arriving one in `targetEventId`.
- **T-15** changes the effective time of a check-in, transfer, continuation or checkout. **T-16** undoes one of these, or a cancellation. Both answer `201` with the new `CORRECTED` or `REVERSED` event; `oldValues` and `newValues` hold `effectiveAt`, `status` and `reservedUntil`, and for a move also `previousAssignmentId`, `previousStatus` and `previousReservedUntil`. Read T-4 for the assignment's new state.
- **Later events.** T-16 is refused while a later event of the stay stands; reverse the later one first. T-15 is not refused for that, but the new time must stay between the events around it.
- **Scope.** A move needs scope over both rooms; otherwise it is `404 NOT_FOUND`.

Q15-FE-1 to Q15-FE-3, with D's defaults, are in [DEC14].

### S5 shapes (T-17 to T-19), frozen by [DEC18]

- **T-17** answers `id`, `stayId`, `status`, `openedAt`, `blockingCategories`, `referenceTime`, `finalizedAt`, `room` and `student`. `blockingCategories` and `referenceTime` are null until the first evaluation, and `blockingCategories` is empty on a `FINAL` clearance. Filter by `status`; sort by `openedAt`, oldest first by default.
- **Categories:** `POSITIVE_POSTED_BALANCE`, `UNRESOLVED_FINAL_CHARGES`, `FINANCE_INCOMPLETE`. No amount, invoice, payment or finance event id appears in any answer.
- **No finalize command.** A clearance becomes `FINAL` by itself; reading it never evaluates it.
- **T-18** lists the open items only, oldest first by default. An item of a clearance that became `VOID` leaves the list.
- **T-19** takes an optional `note`; a blank note counts as none. The answer is the item with `resolvedAt`, `resolvedBy` and `note`.
- **Scope:** the building of the room the student left. Outside it, `404 NOT_FOUND`.

These shapes are implemented as proposed; the review is Q17-FE-1 in tasks.md, Phase 14.

### Staff error codes (proposed; shapes for review, not freeze)

| Code | HTTP | Source |
| --- | --- | --- |
| `CANDIDATE_OUT_OF_ORDER` | 409 | A higher-ranked candidate qualifies for the room (001-02) |
| `APPLICATION_REVISION_CHANGED`, `APPLICATION_NOT_APPROVED`, `APPLICATION_ALREADY_ALLOCATED`, `ALLOCATION_CLOSED`, `STUDENT_NOT_STUDYING` | 409 | Mapped from B's claim (001-04, 001-05) |
| `STUDENT_ACCOUNT_INACTIVE` | 409 | 001-12 |
| `ALLOCATION_HELD` | 409 | Eligibility or room facts unavailable; nothing recorded (P-04) |
| `ROOM_NOT_ALLOCATABLE` | 409 | Room not Available or effective type not Active (001-06, 003-02) |
| `ROOM_CAPACITY_EXCEEDED` | 409 | Any interval over capacity (001-07, 001-08, 003-05, 007-01, reversals) |
| `STUDENT_ASSIGNMENT_OVERLAP` | 409 | Overlapping reservation, including a violation of the exclusion constraint (001-09) |
| `ASSIGNMENT_STATE_CONFLICT` | 409 | Command not allowed in the current status (003-03, 005-03) |
| `CHECK_IN_PENDING_CANCELLATION` | 409 | 002-03 |
| `CHECK_IN_TIME_CONFLICT` | 409 | Repeat with a different arrival time (002-02) |
| `ARRIVAL_OUTSIDE_RESERVATION` | 409 | 002-05 |
| `ROOM_UNAVAILABLE_FOR_ARRIVAL` | 409 | 002-04 |
| `OVERSTAY_CONFLICT` | 409 | 007-03 |
| `TRANSFER_TARGET_INVALID`, `REVISED_END_INVALID` | 409 | 003-02, 003-01 |
| `REVERSAL_BLOCKED_BY_LATER_EVENT` | 409 | DR-38 |
| `RESIDENCY_EVENT_NOT_CORRECTABLE` | 409 | The event is of a kind that T-15 or T-16 does not change, or was already reversed (Q15-FE-2) |
| `CORRECTION_UNCHANGED` | 409 | T-15 states the time the event already has (Q15-FE-2) |
| `EFFECTIVE_TIME_IN_FUTURE` | 409 | A-1 |
| `EFFECTIVE_TIME_OUT_OF_ORDER` | 409 | The effective time is before the event it follows, for example a departure before the arrival (Q14-FE-2) |
| `CHECKOUT_REASON_REQUIRED` | 409 | A departure before the expected end date without a reason (006-01, Q14-FE-2) |
| `CLEARANCE_REVIEW_ITEM_RESOLVED` | 409 | The review item is already resolved (006-08) |

## 5 Version and compatibility

- **v1** is frozen for S-1 to S-4 ([DEC5] L-14). Adding an optional response field or a new error code to an existing endpoint is backward compatible. Renaming or removing a field, changing a status code, or changing an error code's meaning needs a new revision, the frontend lead's review and a note here.
- **v1.1, planned with S6:** adds `REVERSED` to `OwnRoomAssignment.status` (DR-40). A client may treat the status as a closed set, so a new value is not counted as backward compatible here; it needs the frontend lead's review before S6 ships.
- **Shipping:** an endpoint ships only with its slice ([plan.md](../plan.md) section 8). A BLOCKED endpoint is not exposed at all; there are no `501` placeholders.
- **OpenAPI:** springdoc describes only implemented endpoints (constitution §VI). `OpenApiContentIT.IMPLEMENTED_OPERATIONS` gains each route as it ships.
- **Existing endpoints:** no existing endpoint, status code, cookie or CSRF rule changes. `GET /api/me/home` answers `ASSIGNED` for a student who holds a room today (OPEN-11, C-08; T141).

## 6 Freeze record

| Revision | Scope | Lead | Frontend lead | Date |
| --- | --- | --- | --- | --- |
| v1 | S-1 to S-4 | [DEC5] L-14 "A", relayed 2026-12-06, no name | Not shown separately in the relay | 2026-12-06 |
| v1 (clarified) | S-1, S-2 `upcoming` wording; `PROFILE_NOT_APPROVED` and `CONCURRENT_RETRY` listed. No shape change; v1 keeps its number | D's default at [DEC6] Q-LD-5, pending the lead's confirmation | [DEC6] Q-FE-1, Q-FE-2 "A", signed "Frontend lead" | 2026-12-09 |
| v1 (corrected before release) | `room.buildingName` → `buildingCode`; `room.floor` integer → string. Nothing had shipped and no client used S-1 or S-2 | [DEC7] Q-R6-1 "A", relayed 2026-12-10, no name | The same answer; the relay does not show who gave it | 2026-12-10 |
| v1 (wording after release) | Status lines say S-1 to S-4 are implemented and that `AccommodationContractConformanceIT` reads the YAML; the `CONCURRENT_RETRY` row and the contention rule say S-3 and S-4 are answered without a retry. No shape change; v1 keeps its number | [DEC8] Q7-LD-5 "A", relayed 2026-12-13, no name | [DEC8] Q7-FE-1 "A": the corrected v1 was reviewed. This wording was not put to the frontend lead separately | 2026-12-13 |
| S3 (proposed) | T-1 and T-2 shapes, `RoomAssignment`, `AllocationCandidate`; Q11-FE-1 to Q11-FE-3 | — | Review asked ([DEC9] Q8-FE-1), 2026-12-21. D's default "A" on Q11-FE-0 to 3 ([DEC10]), pending the frontend lead; not frozen | — |
| S3 (implemented as proposed) | T-1 and T-2 on the draft S3 branch, checked by `AccommodationContractConformanceIT`. No shape change against the row above | — | Still D's default ([DEC12]), pending the frontend lead; not frozen | 2026-12-26 |
| S4 (implemented as proposed) | T-3 to T-14 on the draft S4 branch, checked by `AccommodationContractConformanceIT`; Q14-FE-1 to Q14-FE-3 | — | D's default ([DEC13]), pending the frontend lead; not frozen | 2026-12-27 |
| S6 (implemented as proposed) | T-15 and T-16 on the draft S6 branch; Q15-FE-1, Q15-FE-2 | — | D's default ([DEC14]), pending the frontend lead; not frozen | 2026-12-27 |
| v1.1 (proposed) | `REVERSED` in `OwnRoomAssignment.status` (DR-40), on the draft S6 branch; Q15-FE-3 | — | D's default ([DEC14]), pending the frontend lead; not frozen | 2026-12-27 |
| v1.1 and T-1 to T-16 | Frozen as implemented; no shape change (Q11-FE-0 to 3, Q14-FE-1 to 3, Q15-FE-1 to 3) | D | Frontend lead, relayed, no name ([DEC15]) | 2026-12-28 |

[DEC5]: ../../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
[DEC7]: ../../../backend/docs/reviews/sprint2/16-approval-record-s2-f14.md
[DEC8]: ../../../backend/docs/reviews/sprint2/17-approval-record-s2-f14.md
[DEC9]: ../../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
[DEC10]: ../../../backend/docs/reviews/sprint2/20-approval-record-s2-f14.md
[DEC12]: ../../../backend/docs/reviews/sprint2/23-approval-record-s2-f14.md
[DEC13]: ../../../backend/docs/reviews/sprint2/24-approval-record-s2-f14.md
[DEC14]: ../../../backend/docs/reviews/sprint2/25-approval-record-s2-f14.md
[DEC15]: ../../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md
[DEC18]: ../../../backend/docs/reviews/sprint2/33-approval-record-s2-f14.md
