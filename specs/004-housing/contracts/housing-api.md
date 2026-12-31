# Housing API contract (S1-F04)

**Status: AGREED** 2026-11-21 (decision D-2, "A", addressed to the frontend and backend leads; `backend/docs/reviews/sprint1/07-approval-record-s1-f04-plan.md`). A later change needs the same agreement (Constitution VI). The envelope, status mapping, `error.details` shape and pagination follow the agreed platform contract (`specs/001-platform-foundation/contracts/platform-http.md`; SD-06; approval record item 8).

**Common rules.**

- **Authentication.** Every route requires an authenticated DMS session (401 otherwise).
- **Authorization.** Every mutation below is for **Housing Manager only**. Read grants are specified in the directory addendum. Any other role gets 403 `FORBIDDEN`, and nothing changes (research R2).
- **CSRF.** Every mutation is an unsafe method, so it needs the `X-XSRF-TOKEN` header (SD-05).
- **Unknown fields.** A JSON field the DTO does not declare gives 400 `VALIDATION_FAILED` (research R3, step 2).
- **Forbidden fields.** A forbidden field that is present gives 400 `VALIDATION_FAILED` with a detail whose code is `FIELD_NOT_EDITABLE` (research R3, step 1).
- **No-op.** A request that changes nothing gives 200, the current record and `"message": "No change"`, and writes no audit row (DA-11).
- **Edit conflicts.** Edits carry `version`. A stale value gives 409 `VERSION_CONFLICT` (research R10).
- **Missing records.** A missing or soft-deleted target gives 404 `NOT_FOUND`. A missing or deleted reference in the body gives 400 `VALIDATION_FAILED` with detail code `REFERENCE_NOT_FOUND`.
- **Reads.** Lists and details are covered by the directory addendum (FE-04); price history remains S1-F05. Every response below returns the record it created or changed.

## Edits and field lengths (addendum, AGREED)

Added on 2026-11-21 by the `/speckit.analyze` remediation (findings C1, M2). **AGREED** 2026-11-21 ("A. Đồng ý", addressed to the frontend and backend leads; `backend/docs/reviews/sprint1/08-approval-record-s1-f04-analyze.md` item A-2; no name or date given). Frontend forms should check the same lengths so users see the error early.

- **PATCH semantics.** An omitted field is left unchanged. An explicit `null` gives 400 `VALIDATION_FAILED` for a required field (`code`, `address`, `floorCount`, `name`, `roomNumber`). For the optional `description`, an explicit `null` clears it.
- **Lengths**, checked after trimming leading and trailing spaces (ERD1 §10 A-5, confirmed by BQ-22e):

| Field | Maximum |
| --- | --- |
| `code`, `roomNumber`, `floor` | 20 |
| `name` | 200 |
| `address` | 500 |

  A longer value gives 400 `VALIDATION_FAILED` with the field named, never a database error.

## Buildings (US-S1-F04-001)

| Method and route | Body | Success | Errors |
| --- | --- | --- | --- |
| `POST /api/buildings` | `code`, `address`, `floorCount` | 201 `Building` | 400 (missing or invalid value); 409 `BUILDING_CODE_TAKEN` |
| `PATCH /api/buildings/{buildingId}` | `version`; any of `code`, `address`, `floorCount` | 200 `Building` | 409 `BUILDING_CODE_TAKEN`, `FLOOR_COUNT_BELOW_USED_FLOOR`, `VERSION_CONFLICT` |
| `POST /api/buildings/{buildingId}/deactivate` | — | 200 `Building` | 409 `BUILDING_HAS_ACTIVE_ROOMS` |
| `POST /api/buildings/{buildingId}/reactivate` | — | 200 `Building` | — |
| `DELETE /api/buildings/{buildingId}` | — | 204 (soft delete) | 409 `BUILDING_HAS_ROOMS` |

`Building`: `id`, `code`, `address`, `floorCount`, `status` (`ACTIVE`, `INACTIVE`), `version`.

## Room types (US-S1-F04-002 to 005)

| Method and route | Body | Success | Errors |
| --- | --- | --- | --- |
| `POST /api/room-types` | `name`, `description`?, `bedCapacity`, `monthlyRent` (positive integers) | 201 `RoomType` | 400; 409 `ROOM_TYPE_NAME_TAKEN` |
| `PATCH /api/room-types/{roomTypeId}` | `version`; `name`? and `description`? only. `bedCapacity` and `monthlyRent` are forbidden fields; their message names the capacity-revision and rent-scheduling operations. | 200 `RoomType` | 409 `ROOM_TYPE_NAME_TAKEN`, `VERSION_CONFLICT` |
| `POST /api/room-types/{roomTypeId}/capacity-versions` | `bedCapacity` | 201 `RoomType` with the new version, or 200 no-op if unchanged | 409 `ROOM_TYPE_IN_USE`, `GENERATED_OBLIGATIONS_EXIST` |
| `POST /api/room-types/{roomTypeId}/deactivate` | — | 200 `RoomType` | 409 `ROOM_TYPE_HAS_PENDING_REASSIGNMENT` (REJECTED audit row) |
| `POST /api/room-types/{roomTypeId}/reactivate` | — | 200 `RoomType` | — |

`RoomType`: `id`, `name`, `description`, `status`, `capacityVersion` (number), `bedCapacity`, `monthlyRent`, `rentEffectiveFrom` (date), `version`.

There is **no** `DELETE` route for room types (BR-RT-27) and no rent route (PR-RT-01 is Sprint 2).

## Rooms (US-S1-F04-006 to 008)

| Method and route | Body | Success | Errors |
| --- | --- | --- | --- |
| `POST /api/rooms` | `buildingId`, `floor` (text), `roomNumber`, `roomTypeId`. Forbidden fields: `bedCapacity`, `capacity`, `monthlyRent`, `rent`. | 201 `Room` | 400 (floor format, `FLOOR_OUT_OF_RANGE`, `REFERENCE_NOT_FOUND`); 409 `ROOM_NUMBER_TAKEN`, `BUILDING_INACTIVE`, `ROOM_TYPE_INACTIVE` |
| `PATCH /api/rooms/{roomId}` | `version`, `roomNumber`. Forbidden fields: `buildingId`, `floor`, `roomTypeId`, `status`, `bedCapacity`, `capacity`, `monthlyRent`, `rent`. | 200 `Room` | 409 `ROOM_NUMBER_TAKEN`, `VERSION_CONFLICT` |
| `POST /api/rooms/{roomId}/status` | `status`: `AVAILABLE`, `UNDER_MAINTENANCE` or `INACTIVE` | 200 `Room` (or no-op) | 400 (other value); 409 `ROOM_HAS_RESERVATIONS`, `MAINTENANCE_COMPLETION_REQUIRED`, `BUILDING_INACTIVE` |

`Room`: `id`, `buildingId`, `buildingCode`, `floor`, `roomNumber`, `status`, `roomTypeId`, `roomTypeName`, `capacityVersion`, `bedCapacity`, `monthlyRent`, `version`. `bedCapacity` and `monthlyRent` are **derived** read-only values (BR-RM-39).

There is **no** `DELETE` route for rooms (BR-RM-13).

## Scheduled changes (US-S1-F04-009)

Rules, order and locks: [scheduled-changes.md](scheduled-changes.md).

| Method and route | Body | Success | Errors |
| --- | --- | --- | --- |
| GET /api/room-types/{roomTypeId}/rent-changes | none | 200 `RentChanges` | — |
| `POST /api/room-types/{roomTypeId}/rent-changes` | `monthlyRent`, `effectiveFrom` | 201 `RentChanges` (200 no-op) | 409 `RENT_CHANGE_PENDING`, `ROOM_TYPE_INACTIVE`, `EFFECTIVE_DATE_CHANGED` |
| GET /api/rooms/{roomId}/type-changes | none | 200 `RoomTypeChanges` | — |
| `POST /api/rooms/{roomId}/type-changes` | `roomTypeId`, `effectiveFrom` | 201 `RoomTypeChanges` (200 no-op) | 400 `REFERENCE_NOT_FOUND`; 409 `ROOM_TYPE_CHANGE_PENDING`, `ROOM_TYPE_INACTIVE`, `EFFECTIVE_DATE_CHANGED`, `ROOM_CAPACITY_EXCEEDED` |

## Error codes declared by the housing module

| Code | Status | Meaning |
| --- | --- | --- |
| `BUILDING_CODE_TAKEN` | 409 | Another non-deleted building has this code, ignoring case |
| `FLOOR_COUNT_BELOW_USED_FLOOR` | 409 | A room uses a floor above the requested count |
| `BUILDING_HAS_ACTIVE_ROOMS` | 409 | Deactivation while a room is not Inactive |
| `BUILDING_HAS_ROOMS` | 409 | Deletion of a building that has a room |
| `BUILDING_INACTIVE` | 409 | Room creation, or leaving Inactive, in an Inactive building |
| `ROOM_TYPE_NAME_TAKEN` | 409 | Another type, Active or Inactive, has this name, ignoring case |
| `ROOM_TYPE_IN_USE` | 409 | Capacity revision of a type with a current or pending room association |
| `ROOM_TYPE_HAS_PENDING_REASSIGNMENT` | 409 | Deactivation while a pending incoming association targets the type |
| `ROOM_TYPE_INACTIVE` | 409 | Room creation with an Inactive type |
| `ROOM_NUMBER_TAKEN` | 409 | The building has this room number, ignoring case |
| `ROOM_HAS_RESERVATIONS` | 409 | Inactive while a current or future reservation exists |
| `MAINTENANCE_COMPLETION_REQUIRED` | 409 | Transition to Available in Sprint 1 (AR-2) |
| `RENT_CHANGE_PENDING` | 409 | The type already has a scheduled rent change |
| `ROOM_TYPE_CHANGE_PENDING` | 409 | The room already has a scheduled type change |
| `ROOM_CAPACITY_EXCEEDED` | 409 | Reservations from the effective date on need more beds than the target type has |
| `EFFECTIVE_DATE_CHANGED` | 409 | The date sent is not the one the change would take effect on |
| `VERSION_CONFLICT` | 409 | Stale `version` on an edit |
| `GENERATED_OBLIGATIONS_EXIST` | 409 | A rent-rate, room-type or capacity change would touch a billing month with a generated obligation (issued invoice, paid or unpaid, or a NO_CHARGE result). `error.details` holds one `BILLED_MONTH` entry per protected month: `field` is `billingMonth`, `message` is the month as `YYYY-MM`, ascending. See "Generated obligations" below |
| `FIELD_NOT_EDITABLE`, `FLOOR_OUT_OF_RANGE`, `REFERENCE_NOT_FOUND` | 400 detail codes | Inside `error.details` of `VALIDATION_FAILED` |
| `BILLED_MONTH` | 409 detail code | Inside `error.details` of `GENERATED_OBLIGATIONS_EXIST` only |

Messages never reveal another record's data (Constitution VI). For example, `ROOM_NUMBER_TAKEN` names the number the caller sent, not the existing room's id.

## Generated obligations (record 29; housing owner's delegation to A, record 30)

Housing calls Finance's GeneratedObligationGuard v1 (`specs/015-s2-metering-billing/contracts/generated-obligation-guard-v1.md`) before every rent-rate, room-type or capacity change (G-1). The capacity revision is refused by it; a scheduled rent or room-type change (US-S1-F04-009) asks for the latest billed month and starts after it.

- **Order (G-3).** The change locks its own `room_type` and `room` rows (constitution §V), then asks Finance in the same transaction, then writes. Finance takes no lock and writes nothing; a refusal rolls the housing transaction back.
- **Interval (G-6).** Instants mapped to Vietnam months. A capacity revision applies from today's business midnight, open-ended, to the type (`roomTypeIds`). A rent schedule is `[effectiveFrom, next schedule start)` or open-ended, to the type; a room's type change is `[effectiveFrom, ∞)` to the room.
- **Refusal.** 409 `GENERATED_OBLIGATIONS_EXIST` when an issued invoice, paid or unpaid, or a NO_CHARGE result (G-5) is attributed to the scope in a touched month, including a billed month after an unbilled gap. A NO_CHARGE result whose basis names no room is attributed through its student's residency in that month; it blocks every room only when that residency cannot be decided (guard contract §9). The message names the latest protected month; the change can take effect only from the month after it.
- **Data minimisation (G-7).** Finance gives housing the invoice list. The Housing Manager receives only the protected months (`BILLED_MONTH` details) and never an invoice, result, student or amount; the invoice ids are written to the server log with the refusal.
- **Module boundary.** Finance already depends on `housing.contract`, so housing declares `housing.contract.GeneratedObligationProbe` and Finance implements it over its guard (`finance.infrastructure.housing.GeneratedObligationProbeAdapter`), as accommodation implements `RoomReservationProbe`.

## Effective housing history (FC-6)

`housing.contract.EffectiveHousingHistory#read(roomIds, from, toExclusive, expectedRevisions)` answers, for at most 1000 rooms and a half-open interval, each room's segments of one room type and one monthly rent (whole VND), with coverage and a revision keyed by room. It reads the existing immutable `room_type_association` and `room_type_rent_price` rows only (no new table or changeset); a later schedule never replaces an earlier rate. It joins the caller's transaction and takes no lock. Finance adapts it to its `EffectiveHousingFactsPort` (`finance.infrastructure.housing.EffectiveHousingFactsAdapter`); the reasons map one to one to `Coverage.SourceProblem`.

- Boundaries are 00:00 in the business zone of each `effective_from` date.
- Before a room's first association it did not exist: no segment, not a gap, coverage still complete.
- `MISSING`: unknown room, or an expected revision of a room that was not requested (every room). `INCONSISTENT`: no association, or a span whose type has no rent in force. `REVISION_MISMATCH`: the expected revision differs; current facts are still returned.
- Revision: `housing-v1:` and the SHA-256 of the association and rent rows that decide the interval, so a housing change inside the interval changes it and one outside does not.

## Directory reads (DEP-F09-1, DEP-F09-2, DEP-F09-3)

x-status: AGREED

Owner authorized these FE dependencies on 2026-11-25. FE-04 approval is recorded in
`backend/docs/reviews/sprint1/14-approval-record.md` on branch `docs/fe-s1-f09-housing-pending`.
Field names reuse the schemas above.

| Route | Optional filters | Required operation | Response data |
| --- | --- | --- | --- |
| GET /api/buildings | status: ACTIVE, INACTIVE | BUILDING_ROOM_DIRECTORY_READ | Page of Building |
| GET /api/buildings/{buildingId} | none | BUILDING_ROOM_DIRECTORY_READ | Building |
| GET /api/room-types | status: ACTIVE, INACTIVE | ROOM_TYPE_DETAILS_READ | Page of RoomType |
| GET /api/room-types/{roomTypeId} | none | ROOM_TYPE_DETAILS_READ | RoomType |
| GET /api/rooms | buildingId: UUID, floor: positive numeric text, status: AVAILABLE, UNDER_MAINTENANCE, INACTIVE | BUILDING_ROOM_DIRECTORY_READ | Page of Room |
| GET /api/rooms/{roomId} | none | BUILDING_ROOM_DIRECTORY_READ | Room |

- Standard success/data/message envelope. Lists return items/page/size/totalElements/totalPages.
  Defaults: page=0, size=20; page >= 0, size=1..100. Beyond-last pages retain correct totals.
- Stable default order: id ascending. sort=id,asc or sort=id,desc; other sort fields return 400.
- Omitted filters include all statuses. Deleted buildings are excluded from lists and details.
  A nonexistent buildingId filter returns an empty page. Floor matches stored text exactly.
- Current business date determines rent and room associations. Type capacity is its latest
  version; room capacity uses its current association's pinned version. Future rent is excluded.
- monthlyRent is omitted from RoomType and Room without CURRENT_RENT_READ;
  rentEffectiveFrom is null when hidden. Role grants remain the existing operation matrix.
- 401 unauthenticated; 403 missing operation; 404 missing/deleted detail;
  400 VALIDATION_FAILED for invalid UUID, status, floor or pagination. GET needs no CSRF.
- List items and totals share a read-only repeatable-read transaction.
