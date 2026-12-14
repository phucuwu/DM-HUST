# S2-F14 backend HTTP API handoff (v1)

**Producer** D (accommodation module) · **Consumers** frontend (screens are out of this assignment), and nothing else in the backend · **Date** 2026-12-05, updated 2026-12-13
**Status:** the student endpoints S-1 to S-4 are **FROZEN as v1** by [DEC5] L-14 ("A", relayed 2026-12-06, no name). The relay does not show whether the lead, the frontend lead or both gave that answer. The staff endpoints are BLOCKED shapes, not frozen: before code, each one's DTOs are frozen with the lead and the frontend lead (`backend/docs/architecture.md`: "freeze each endpoint's DTOs with the frontend before shipping it"). Operation names wait for the catalog change ([DEC2] L-4). S-1 to S-4 are implemented on `main` (PR #77 and #79, merged 2026-12-11); no staff endpoint is.
**Machine-readable form:** [accommodation-api.yaml](accommodation-api.yaml) (OpenAPI 3.0.3; `x-status: FROZEN` on S-1 to S-4, `BLOCKED` elsewhere). `AccommodationContractConformanceIT` reads it and compares the live operations, parameters, status codes and required success fields of S-1 to S-4 with it, as `OccupancyContractConformanceIT` does for occupancy; `BLOCKED` operations are left out.

This handoff is for the backend contract only. It contains no client code.

## 1 Status of each endpoint

| Status | Meaning |
| --- | --- |
| **FROZEN** | Serves `ready` ACs that need no blocked command; frozen as v1 ([DEC5] L-14). Changes follow section 5 |
| **BLOCKED** | Serves a `blocked` AC, or needs a blocked producer such as building scope (OPEN-02). The shape is shown so that producers can agree their contracts; it is not proposed for freeze yet and is not exposed before its slice ships |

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
| `status` | `ALLOCATED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED` | v1 has no reversed value. [DEC5] DM-10 and G-4 add `REVERSED` (AC 008-04), which arrives in v1.1 with slice S6 after the frontend lead's review (DR-40). No such row exists before S6 ships |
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

Every staff endpoint needs the operation below and the record's building in the caller's current building scope, read per request from A's contract (C-04). Until A delivers that contract (OPEN-02), **every staff endpoint is BLOCKED**, including those that serve draft ACs.

| # | Method and path | Operation (proposed, L-4) | Request → response | Success | ACs | Blocked by |
| --- | --- | --- | --- | --- | --- | --- |
| T-1 | GET `/api/allocation-candidates?roomId=` | `ROOM_ALLOCATE` | → candidates in B's order, each with D's room-specific result (qualifies, or a skip reason code) | 200 | 001-01, 001-02 | OPEN-01, OPEN-02, OPEN-13 |
| T-2 | POST `/api/room-assignments` | `ROOM_ALLOCATE` | `{roomId, applicationId, applicationRevision}` → `RoomAssignment` | 201 | 001-01 to 001-12 | OPEN-01, OPEN-02, OPEN-13 |
| T-3 | GET `/api/room-assignments` | `ASSIGNMENT_READ` | `roomId`, `buildingId`, `status`, `studentAccountId`; sort `startDate`, `createdAt` → page of `RoomAssignment` | 200 | 009-02 | OPEN-02, OPEN-04 |
| T-4 | GET `/api/room-assignments/{id}` | `ASSIGNMENT_READ` | → `RoomAssignment` with residency events and requests | 200 | 009-02, 007-01 | OPEN-02, OPEN-04 |
| T-5 | POST `/api/room-assignments/{id}/check-in` | `CHECK_IN_RECORD` | `{effectiveAt?}` → `{assignment, alreadyCompleted}`; continuation when the student holds a CheckedIn stay | 200 | 002-01 to 002-08 | OPEN-02 |
| T-6 | POST `/api/room-assignments/{id}/transfer` | `ROOM_TRANSFER` | `{targetRoomId, effectiveAt?, reason, revisedExpectedEndDate?}` → `{closed, created}` | 201 | 003-01 to 003-05 | OPEN-02, OPEN-04 |
| T-7 | POST `/api/room-assignments/{id}/checkout` | `CHECK_OUT_RECORD` | `{effectiveAt?, reason?}` → `{assignment, clearance}` | 200 | 006-01, 006-02, 006-06 | OPEN-02, OPEN-03 |
| T-8 | POST `/api/room-assignments/{id}/cancel` | `ASSIGNMENT_CANCEL` | `{reason, effectiveAt?}` → `RoomAssignment` | 200 | 005-02, 005-03 | OPEN-02, OPEN-04 |
| T-9 | GET `/api/cancellation-requests?status=` | `ASSIGNMENT_CANCELLATION_DECIDE` | sort `submittedAt` (default asc) → page of `StaffCancellationRequest` | 200 | 004-04 | OPEN-02, OPEN-04 |
| T-10 | POST `/api/cancellation-requests/{id}/approve` | `ASSIGNMENT_CANCELLATION_DECIDE` | `{reason?}` → `StaffCancellationRequest` | 200 | 004-04, 004-05 | OPEN-01, OPEN-02 |
| T-11 | POST `/api/cancellation-requests/{id}/reject` | `ASSIGNMENT_CANCELLATION_DECIDE` | `{reason?}` → `StaffCancellationRequest` | 200 | 004-04 | OPEN-02, OPEN-04 |
| T-12 | GET `/api/no-show-review` | `NO_SHOW_LIST_READ` | sort `reservedUntil` (default asc) → page of `RoomAssignment` | 200 | 005-01 | OPEN-02, OPEN-04 |
| T-13 | GET `/api/overstay-conflicts` | `ASSIGNMENT_READ` | → page of conflicts | 200 | 007-03 | OPEN-02 |
| T-14 | GET `/api/enrollment-review` | `ASSIGNMENT_READ` | → Allocated assignments whose student is no longer STUDYING | 200 | 002-06 | OPEN-02, OPEN-13 |
| T-15 | POST `/api/residency-events/{eventId}/corrections` | `RESIDENCY_CORRECT` | `{correctedEffectiveAt, reason}` → `ResidencyEvent` | 201 | 007-01, 007-02 | OPEN-02, OPEN-15 |
| T-16 | POST `/api/residency-events/{eventId}/reversal` | `RESIDENCY_CORRECT` | `{reason}` → `ResidencyEvent` | 201 | 007-04 to 007-07 | OPEN-02 |
| T-17 | GET `/api/clearances?status=` and `/api/clearances/{id}` | `CLEARANCE_READ` | → `Clearance` (state, blocking categories, reference time only, BA-9) | 200 | 006-05 | OPEN-02, OPEN-03, OPEN-04 |
| T-18 | GET `/api/clearance-review-items` | `CLEARANCE_READ` | → page of review items | 200 | 006-07 | OPEN-02, OPEN-03 |
| T-19 | POST `/api/clearance-review-items/{reviewItemId}/resolve` | open (OPEN-24) | `{note?}`, at most 1000 code points → the review item, resolved with actor, time and note | 200 | 006-08 | OPEN-02, OPEN-03, OPEN-24 |

Notes:

- **T-2.** D asks B's claim inside its own transaction and refuses with D codes (research R-14). The response never includes a candidate's profile data.
- **T-5.** A repeat with identical facts returns `200` with `alreadyCompleted: true` and writes nothing (002-02).
- **T-18, T-19.** Staff resolve a review item with T-19, which [DEC5] G-1 decided (AC 006-08). The lead still chooses its operation (OPEN-24). Resolving an item twice gives `409 CLEARANCE_REVIEW_ITEM_RESOLVED`.
- **Display fields.** The staff DTO's student fields (Student ID, name) need A's student read contract, which is not yet agreed (with C-03; G-2 is unanswered in [DEC5]).
- **Audit history.** 2.05 serves no audit-history endpoint. 2.08 (A) serves it and calls D's scope check (C-15, [DEC3] L-9).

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
| `EFFECTIVE_TIME_IN_FUTURE` | 409 | A-1 |
| `CLEARANCE_REVIEW_ITEM_RESOLVED` | 409 | The review item is already resolved (006-08) |

## 5 Version and compatibility

- **v1** is frozen for S-1 to S-4 ([DEC5] L-14). Adding an optional response field or a new error code to an existing endpoint is backward compatible. Renaming or removing a field, changing a status code, or changing an error code's meaning needs a new revision, the frontend lead's review and a note here.
- **v1.1, planned with S6:** adds `REVERSED` to `OwnRoomAssignment.status` (DR-40). A client may treat the status as a closed set, so a new value is not counted as backward compatible here; it needs the frontend lead's review before S6 ships.
- **Shipping:** an endpoint ships only with its slice ([plan.md](../plan.md) section 8). A BLOCKED endpoint is not exposed at all; there are no `501` placeholders.
- **OpenAPI:** springdoc describes only implemented endpoints (constitution §VI). `OpenApiContentIT.IMPLEMENTED_OPERATIONS` gains each route as it ships.
- **Existing endpoints:** no existing endpoint, status code, cookie or CSRF rule changes. `GET /api/me/home` stays `UNASSIGNED` until A's reviewed `StudentHome` change (OPEN-11, C-08).

## 6 Freeze record

| Revision | Scope | Lead | Frontend lead | Date |
| --- | --- | --- | --- | --- |
| v1 | S-1 to S-4 | [DEC5] L-14 "A", relayed 2026-12-06, no name | Not shown separately in the relay | 2026-12-06 |
| v1 (clarified) | S-1, S-2 `upcoming` wording; `PROFILE_NOT_APPROVED` and `CONCURRENT_RETRY` listed. No shape change; v1 keeps its number | D's default at [DEC6] Q-LD-5, pending the lead's confirmation | [DEC6] Q-FE-1, Q-FE-2 "A", signed "Frontend lead" | 2026-12-09 |
| v1 (corrected before release) | `room.buildingName` → `buildingCode`; `room.floor` integer → string. Nothing had shipped and no client used S-1 or S-2 | [DEC7] Q-R6-1 "A", relayed 2026-12-10, no name | The same answer; the relay does not show who gave it | 2026-12-10 |
| v1 (wording after release) | Status lines say S-1 to S-4 are implemented and that `AccommodationContractConformanceIT` reads the YAML; the `CONCURRENT_RETRY` row and the contention rule say S-3 and S-4 are answered without a retry. No shape change; v1 keeps its number | [DEC8] Q7-LD-5 "A", relayed 2026-12-13, no name | [DEC8] Q7-FE-1 "A": the corrected v1 was reviewed. This wording was not put to the frontend lead separately | 2026-12-13 |
| v1.1 | `REVERSED` in `OwnRoomAssignment.status` (DR-40) | — | — | — |

[DEC5]: ../../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
[DEC7]: ../../../backend/docs/reviews/sprint2/16-approval-record-s2-f14.md
[DEC8]: ../../../backend/docs/reviews/sprint2/17-approval-record-s2-f14.md
