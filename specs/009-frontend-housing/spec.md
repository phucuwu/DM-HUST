# Feature Specification: S1-F09 Frontend buildings, room types, rooms and occupancy (pending)

**Feature Branch**: `docs/fe-s1-f09-housing-pending`

**Created**: 2026-11-24

**Status**: Dependencies delivered 2026-11-25 (PR #19, `backend/docs/reviews/sprint1/18-fe-housing-read-delivery.md`).
US and AC are not written yet; they follow the now `AGREED` contracts and go to the PO. `S1-F09` is not in
`docs/traceability/registry.json`.

**Input**: WBS 1.08 on the frontend: Housing Manager manages buildings, room types and rooms;
staff read the occupancy dashboard.

## Why this is pending

The housing contract has write operations only. Reads were moved to S1-F05
(`specs/004-housing/contracts/housing-api.md`, "Reads. Lists, details and price history are
S1-F05."), and S1-F05 deferred the directory (AC-S1-F05-002-01, `deferred`). Without a list or
detail operation the client cannot show records, cannot pick a building or room type when
creating a room, and has no `id` or `version` for the `PATCH` operations.

The PO approved adding the reads to Sprint 1 (`backend/docs/reviews/sprint1/14-approval-record.md`
FE-04, "A"). The backend owns that change: it goes through the S1-F04 or S1-F05 spec and
contract, with owner approval and registry entries (Constitution Principle X, IX).

## Dependencies

| ID | Needed from the backend | Grant already in `OperationPermissions` | Blocks |
| --- | --- | --- | --- |
| DEP-F09-1 | `GET /api/buildings` (paginated, `status` filter) and `GET /api/buildings/{buildingId}`, with `id`, `code`, `address`, `floorCount`, `status`, `version` | `BUILDING_ROOM_DIRECTORY_READ` | Building list, edit, deactivate, reactivate, delete |
| DEP-F09-2 | `GET /api/room-types` (paginated, `status` filter) and `GET /api/room-types/{roomTypeId}`, with `id`, `name`, `description`, `status`, `bedCapacity`, `monthlyRent`, `rentEffectiveFrom`, `capacityVersion`, `version`; `monthlyRent` only with `CURRENT_RENT_READ` | `ROOM_TYPE_DETAILS_READ`, `CURRENT_RENT_READ` | Room type list and edit; room type choice when creating a room |
| DEP-F09-3 | `GET /api/rooms` (paginated, `buildingId`, `floor`, `status` filters) and `GET /api/rooms/{roomId}`, with the `Room` fields of `housing-api.md` including `id` and `version` | `BUILDING_ROOM_DIRECTORY_READ` | Room list, rename, status change |
| DEP-F09-4 | `x-status: AGREED` on `specs/005-occupancy-read-access/contracts/occupancy-api.yaml`, the allowed values of `roomStatus`, and whether each dashboard room carries a `roomId` | `OCCUPANCY_DASHBOARD_READ` | Occupancy dashboard; AC-S1-F06-004-08 (OPEN-F06-5) |

Field names follow the `Building`, `RoomType` and `Room` schemas already agreed in
`specs/004-housing/contracts/housing-api.md`. The new operations need the same agreement as D-2:
the backend proposes them, the frontend lead confirms them.

## Delivered contract notes

- Lists sort only by `id` (`sort=id,asc` or `sort=id,desc`); default order is `id` ascending.
- Housing statuses are upper case (`ACTIVE`, `INACTIVE`; rooms `AVAILABLE`, `UNDER_MAINTENANCE`,
  `INACTIVE`), while the occupancy `roomStatus` uses `Available`, `UnderMaintenance`, `Inactive`.
- `monthlyRent` is absent without `CURRENT_RENT_READ` (`MAINTENANCE_STAFF`), and
  `rentEffectiveFrom` is then `null`.
- Dashboard `roomId` is always `null` with `SYNTHETIC_DEV_ONLY`; link to a room only when it is set.
- GET needs no CSRF; 400 for an invalid UUID, status, floor or page.

## Planned scope

- Housing Manager: buildings (create, edit, deactivate, reactivate, delete when it never had a
  room), room types (create, edit name and description, revise capacity, deactivate, reactivate),
  rooms (create, rename, change status; Available stays blocked in Sprint 1, AR-2).
- Read-only lists for the other roles with directory grants (DEC §4.2).
- Occupancy dashboard for Housing Manager (campus) and Accommodation Staff (assigned buildings),
  labelled "Dữ liệu mẫu" while the source is `SYNTHETIC_DEV_ONLY`.

US and AC wording, plan and tasks follow when DEP-F09-1 to 4 are agreed; the ACs then go to the PO
for approval like S1-F06 to S1-F08.

## Tracking

The request to the backend is `backend/docs/reviews/sprint1/16-frontend-dependency-request.md`, with one checkbox per dependency.
