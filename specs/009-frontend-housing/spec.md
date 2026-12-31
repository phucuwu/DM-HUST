# Feature Specification: S1-F09 Frontend buildings, room types, rooms and occupancy

> Sprint 2 source update, 2026-12-02: Housing Manager retains facilities and room/type schedules. Accommodation Staff owns application/residency work, including immediate allocation and verified departure independent of financial clearance. Existing housing/occupancy views consume the agreed Sprint 1 contracts until the derived Sprint 2 operations are delivered. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/fe-s1-f09-housing-pending`

**Created**: 2026-11-24. **Revised**: 2026-11-25 (US and AC written after the backend delivery).

**Status**: Approved 2026-11-25 (`backend/docs/reviews/sprint1/19-approval-record.md` FE-11). All
ACs are `ready`.

**Input**: WBS 1.08 on the frontend: the Housing Manager manages buildings, room types and rooms;
staff with directory grants read them; the Housing Manager and Accommodation Staff read the
occupancy dashboard.

**Governing documents**:

- Constitution 2.1.0, Principle X.
- Contracts consumed (all `AGREED`):
  - `specs/004-housing/contracts/housing-api.md`: every mutation of buildings, room types and rooms,
    and the "Directory reads" addendum (2026-11-25)
  - `specs/005-occupancy-read-access/contracts/occupancy-api.yaml`: `readOccupancy`
- Grants: `OperationPermissions` (`BUILDING_MANAGE`, `ROOM_*`, `ROOM_TYPE_*`,
  `BUILDING_ROOM_DIRECTORY_READ`, `ROOM_TYPE_DETAILS_READ`, `CURRENT_RENT_READ`,
  `OCCUPANCY_DASHBOARD_READ`), from `backend/docs/ba/access-control-matrix.md` and DEC §4.2.
- Backend delivery: `backend/docs/reviews/sprint1/18-fe-housing-read-delivery.md` (PR #19).
- Depends on S1-F06 (client, session, shell) and the shared form, dialog and table pieces of
  S1-F07 and S1-F08.

No new business rule. Each story names the backend story it shows.

## Scope

**In**: lists and details of buildings, room types and rooms; Housing Manager create, edit and
status actions on them; the occupancy dashboard.

**Added 2026-12-31**: rent scheduling and type reassignment (003-05, 004-05; contract
`specs/004-housing/contracts/scheduled-changes.md`). **Out**: rent and capacity
history pages (S1-F05 history reads; later), a student's own room (Sprint 2), allocation, check-in
and checkout (Sprint 2).

## Access

| Page | Roles (from `OperationPermissions`) |
| --- | --- |
| Buildings, rooms (read) | `HOUSING_MANAGER`, `ACCOMMODATION_STAFF`, `FINANCE_STAFF`, `MAINTENANCE_STAFF` |
| Room types (read) | `HOUSING_MANAGER`, `ACCOMMODATION_STAFF`, `FINANCE_STAFF` |
| Rent shown | roles with `CURRENT_RENT_READ`: `HOUSING_MANAGER`, `ACCOMMODATION_STAFF`, `FINANCE_STAFF` |
| Create, edit, status actions | `HOUSING_MANAGER` |
| Occupancy dashboard | `HOUSING_MANAGER` (campus), `ACCOMMODATION_STAFF` (assigned buildings) |

## User Scenarios & Testing

### US-S1-F09-001 Read buildings, room types and rooms (P1)

Shows AC-S1-F05-002-01 (directory released 2026-11-25).

##### AC-S1-F09-001-01 (positive · DECISION)

**Given** a staff user with the directory grant, **When** they open "Tòa nhà", "Loại phòng" or
"Phòng", **Then** the list loads from `GET /api/buildings`, `GET /api/room-types` or
`GET /api/rooms`, 20 per page, ordered by `id`, with a status filter (rooms also by building and
floor), and an empty message when nothing matches. Opening a row shows its detail from the
matching `GET .../{id}`. (AC-S1-F05-002-01)

##### AC-S1-F09-001-02 (security · DECISION)

**Given** a `MAINTENANCE_STAFF` user, **Then** no "Loại phòng" entry or page is offered, and rent
is never shown; for any role, a `monthlyRent` absent from the response is shown as nothing, not as
zero. (AC-S1-F05-002-01; DEC §4.2)

##### AC-S1-F09-001-03 (positive · DECISION)

**Given** the room list, **When** the user filters by building, floor and status, **Then** the
client sends `buildingId`, `floor` (text, as stored) and `status` (`AVAILABLE`,
`UNDER_MAINTENANCE`, `INACTIVE`); the floor choices are "1" to the building's floor count.
(AC-S1-F04-006-06)

##### AC-S1-F09-001-04 (security · DECISION)

**Given** a `SYSTEM_ADMINISTRATOR` or `STUDENT` user without other roles, **Then** no housing
entry is shown and every housing address shows the 403 page. (AC-S1-F05-002-01)

### US-S1-F09-002 Manage buildings (P1)

Shows US-S1-F04-001.

##### AC-S1-F09-002-01 (positive · DECISION)

**Given** a Housing Manager, **When** they create a building with code (≤ 20), address (≤ 500)
and a floor count greater than 0, **Then** `POST /api/buildings` is sent and the new building shows
as Active. A 409 `BUILDING_CODE_TAKEN` shows on the code field. Non-Housing Manager users see no
create or edit action. (AC-S1-F04-001-01, 001-07)

##### AC-S1-F09-002-02 (negative · DECISION)

**Given** a building, **When** the Housing Manager edits it, **Then** only changed fields are sent
with `version`. 409 `FLOOR_COUNT_BELOW_USED_FLOOR` says rooms use a higher floor; 409
`VERSION_CONFLICT` says the building changed meanwhile and reloads it. (AC-S1-F04-001-02, 001-08)

##### AC-S1-F09-002-03 (negative · DECISION)

**Given** a building, **When** the Housing Manager deactivates it after confirming, **Then**
`deactivate` is sent; 409 `BUILDING_HAS_ACTIVE_ROOMS` says every room must be Inactive first. An
Inactive building offers "Kích hoạt lại". (AC-S1-F04-001-03)

##### AC-S1-F09-002-04 (negative · DECISION)

**Given** a building, **When** the Housing Manager deletes it after confirming that this cannot be
undone, **Then** `DELETE` is sent and the building leaves the list; 409 `BUILDING_HAS_ROOMS` says a
building that ever had a room cannot be deleted. (AC-S1-F04-001-04)

### US-S1-F09-003 Manage room types (P2)

Shows US-S1-F04-002 to 005.

##### AC-S1-F09-003-01 (positive · BR)

**Given** a Housing Manager, **When** they create a room type with a name (≤ 200), optional
description, and positive whole numbers for capacity and monthly rent, **Then** `POST
/api/room-types` is sent; 409 `ROOM_TYPE_NAME_TAKEN` shows on the name field. (AC-S1-F04-002-01,
002-02)

##### AC-S1-F09-003-02 (positive · BR)

**Given** a room type, **When** the Housing Manager edits it, **Then** only the name and description
can be changed and are sent with `version`; capacity and rent are shown read-only.
(AC-S1-F04-003-01)

##### AC-S1-F09-003-03 (negative · BR)

**Given** a room type, **When** the Housing Manager revises its capacity, **Then**
`capacity-versions` is sent with the new positive capacity; 409 `ROOM_TYPE_IN_USE` says a type used
by a room cannot change capacity; a 200 with "No change" says nothing changed. (AC-S1-F04-004-01,
004-02)

##### AC-S1-F09-003-04 (negative · BR)

**Given** a room type, **When** the Housing Manager deactivates or reactivates it after
confirming, **Then** the action is sent; 409 `ROOM_TYPE_HAS_PENDING_REASSIGNMENT` is explained.
(AC-S1-F04-005-01, 005-02, 005-03)

##### AC-S1-F09-003-05 (positive · BR)

**Given** an Active room type, **When** the Housing Manager opens "Đổi giá thuê", **Then** the page lists the past, current and scheduled rents and the date the server offers, with the latest billed month when it moved the date; a new whole positive rent is sent with that date only after a confirmation that names both rents, the date and that it cannot be edited or cancelled. While a change is pending, or the type is Inactive, no form is offered; a refusal is explained and the dates are read again.
(AC-S1-F04-009-01, 009-04, 009-07; approved by Toàn, 2026-12-31)

### US-S1-F09-004 Manage rooms (P1)

Shows US-S1-F04-006 to 008.

##### AC-S1-F09-004-01 (positive · BR)

**Given** a Housing Manager, **When** they create a room by choosing an Active building, a floor
from "1" to its floor count, a room number (≤ 20) and an Active room type, **Then** `POST
/api/rooms` is sent with exactly those four fields; capacity and rent are not asked. 409
`ROOM_NUMBER_TAKEN`, `BUILDING_INACTIVE`, `ROOM_TYPE_INACTIVE` and the 400 detail
`FLOOR_OUT_OF_RANGE` show next to their fields. (AC-S1-F04-006-01, 006-02, 006-04, 006-05, 006-06)

##### AC-S1-F09-004-02 (negative · BR)

**Given** a room, **When** the Housing Manager renames it, **Then** only `roomNumber` is sent with
`version`; building, floor and type are not editable. 409 `ROOM_NUMBER_TAKEN` and
`VERSION_CONFLICT` are explained. (AC-S1-F04-007-01, 007-02)

##### AC-S1-F09-004-03 (negative · BR)

**Given** a room, **When** the Housing Manager changes its status, **Then** only
`UNDER_MAINTENANCE` and `INACTIVE` are offered in Sprint 1, with a note that Available needs
maintenance completion (AR-2). 409 `MAINTENANCE_COMPLETION_REQUIRED`, `ROOM_HAS_RESERVATIONS` and
`BUILDING_INACTIVE` are explained. (AC-S1-F04-008-01, 008-03, 008-04)

##### AC-S1-F09-004-04 (security · BR)

**Given** any room, **Then** no delete action exists; an Inactive room stays listed and readable.
(AC-S1-F04-008-07)

##### AC-S1-F09-004-05 (positive · BR)

**Given** a room, **When** the Housing Manager opens "Đổi loại phòng", **Then** the page lists the past, current and scheduled types with their capacity, the date the server offers and the most beds reserved from that date; only other Active types can be chosen, a type with fewer beds than reserved is refused on the field, and the change is sent with that date only after a confirmation. While a change is pending no form is offered; a refusal is explained and the dates are read again. No other role sees the action.
(AC-S1-F04-009-02, 009-05, 009-07; approved by Toàn, 2026-12-31)

### US-S1-F09-005 Occupancy dashboard (P1)

Shows US-S1-F05-001.

##### AC-S1-F09-005-01 (positive · DECISION)

**Given** a Housing Manager or Accommodation Staff user, **When** they open "Tình hình chỗ ở",
**Then** the page shows the building totals and a room table (building, floor, room, status, type,
total beds, reserved, physical, free, can take a new allocation) from `readOccupancy`, with filters
by building and `roomStatus` (`Available`, `UnderMaintenance`, `Inactive`). A `null` measure shows
"—". (AC-S1-F05-001-01, 001-07)

##### AC-S1-F09-005-02 (positive · DECISION)

**Given** the dashboard, **When** `source` is `SYNTHETIC_DEV_ONLY`, **Then** a "Dữ liệu mẫu" label
shows; **when** it is `UNAVAILABLE`, **Then** the page says the data is not available yet instead
of showing zeros. (AC-S1-F05-001-09)

##### AC-S1-F09-005-03 (positive · DECISION)

**Given** a dashboard room, **When** its `roomId` is a UUID, **Then** the room number links to the
room detail; **when** it is `null` (always for `SYNTHETIC_DEV_ONLY`), **Then** it is plain text.
(`18-fe-housing-read-delivery.md`, nullable roomId)

##### AC-S1-F09-005-04 (security · DECISION)

**Given** a user without `OCCUPANCY_DASHBOARD_READ`, **Then** no dashboard entry is shown and the
address shows the 403 page. (AC-S1-F05-001-03)

### Edge cases

- Two Housing Managers edit the same record: the second save gets `VERSION_CONFLICT` and reloads.
- A filter `buildingId` that no longer exists gives an empty page, not an error.
- Long addresses and names wrap at 360 px; tables scroll sideways inside their card.

## Requirements

- **FR-001**: Only the operations listed in Governing documents are called (Principle X).
- **FR-002**: Actions follow the grants in Access; the backend decides.
- **FR-003**: Housing statuses use the upper-case values of `housing-api.md`; the dashboard uses
  the occupancy values; both show the same Vietnamese labels.
- **FR-004**: List filters live in the URL query.
- **FR-005**: Every list and form shows loading, empty and error states; destructive actions ask
  for confirmation.

## Key entities

- **Building**, **RoomType**, **Room** (`housing-api.md`); **OccupancySnapshot** with building
  totals and rooms (`occupancy-api.yaml`).

## Success criteria

- **SC-001**: Every AC has a Vitest test named with its AC ID; `npm run test:ci` passes.
- **SC-002**: A Housing Manager can create a building, a room type and a room and see them in the
  lists in under 3 minutes.

## Open items

| ID | Item | Effect |
| --- | --- | --- |
| OPEN-F09-1 | Closed 2026-11-25: FE-11 approved; registry entry added. | — |
| OPEN-F09-2 | Dashboard data is `SYNTHETIC_DEV_ONLY` until live accommodation sources exist (S1-F05). | AC-S1-F09-005-02 |
| OPEN-F09-3 | Run against the real backend needs Docker or PostgreSQL on a team machine. | SC-002 |

## Assumptions

- Routes: `/toa-nha`, `/toa-nha/:buildingId`, `/loai-phong`, `/loai-phong/:roomTypeId`, `/phong`,
  `/phong/:roomId`, `/tinh-hinh-cho-o`.
- Labels: Đang hoạt động / Ngừng hoạt động (building, type); Sẵn sàng / Đang bảo trì / Ngừng sử
  dụng (room).

## Delivered contract notes

- Lists sort only by `id` (`sort=id,asc` or `sort=id,desc`); default order is `id` ascending.
- `monthlyRent` is absent without `CURRENT_RENT_READ`, and `rentEffectiveFrom` is then `null`.
- GET needs no CSRF; 400 for an invalid UUID, status, floor or page.

## Tracking

Backend request: `backend/docs/reviews/sprint1/16-frontend-dependency-request.md` (DEP-F09-1 to 4
delivered by PR #19).
