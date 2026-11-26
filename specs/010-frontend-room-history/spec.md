# Feature Specification: S1-F10 Frontend room rent and capacity history

**Feature Branch**: `docs/fe-s1-f10-room-history` (spec), `feat/fe-s1-f10-f11` (code)

**Created**: 2026-11-26

**Status**: Approved 2026-11-26 (`backend/docs/reviews/sprint1/20-approval-record.md` FE-12). All
ACs are `ready`.

**Input**: The last Sprint 1 read permission on the frontend (DEC §4.2 "Rent history and pending
schedules", "Capacity-version history"): staff read each room's rent and capacity history.

**Governing documents**:

- Constitution 2.1.0, Principle X.
- Contract consumed (`AGREED` 2026-11-25): `specs/005-occupancy-read-access/contracts/occupancy-api.yaml`,
  operations `readRoomRentHistory` and `readRoomCapacityHistory`.
- Backend ACs shown: AC-S1-F05-002-02 (rent history), AC-S1-F05-002-03 (capacity history).
- Grants: `ROOM_RENT_HISTORY_READ` and `ROOM_CAPACITY_HISTORY_READ`, held by `HOUSING_MANAGER`
  (campus) and `ACCOMMODATION_STAFF` (assigned buildings). `FINANCE_STAFF` holds neither
  (`backend/docs/reviews/sprint1/03-design-decisions.md`, "T014 room history approval").
- Depends on S1-F06 and the shared table and filter pieces of S1-F09.

No new business rule.

## Scope

**In**: one page "Lịch sử phòng" with a rent tab and a capacity tab, a building filter, source
labels.

**Out**: type-level rent or capacity history (no agreed operation), changing rents or capacity
(S1-F09 and Sprint 2 rent scheduling), a student's own room rent (Sprint 2).

## User Scenarios & Testing

### US-S1-F10-001 Read room rent and capacity history (P2)

Shows US-S1-F05-002.

**Independent test**: a Housing Manager opens the page, switches between rent and capacity, and
filters by building; a Finance Staff user cannot open it.

##### AC-S1-F10-001-01 (positive · DECISION)

**Given** a Housing Manager or Accommodation Staff user, **When** they open "Lịch sử phòng",
**Then** the rent tab lists the entries of `readRoomRentHistory` in the order returned, each with
building, floor, room, room type, effective date and monthly rent in đồng; an entry whose
effective date is after today is labelled "Sắp áp dụng". (AC-S1-F05-002-02)

##### AC-S1-F10-001-02 (positive · DECISION)

**Given** the same page, **When** the user opens the capacity tab, **Then** it lists the entries of
`readRoomCapacityHistory` with building, floor, room, room type, effective date and beds, with the
same "Sắp áp dụng" label for future entries. (AC-S1-F05-002-03)

##### AC-S1-F10-001-03 (positive · DECISION)

**Given** either tab, **When** the user picks a building, **Then** the client sends `building` with
that label and shows only its entries; the choices are the buildings present in the unfiltered
history, so no label is typed. The tab and building live in the URL. (AC-S1-F05-002-02, 002-03)

##### AC-S1-F10-001-04 (boundary · DECISION)

**Given** either tab, **When** `source` is `SYNTHETIC_DEV_ONLY`, **Then** a "Dữ liệu mẫu" label shows;
**when** it is `UNAVAILABLE`, **Then** the tab says the data is not available yet; **when** there are
no entries, **Then** an empty message shows. (AC-S1-F05-002-02, 002-03)

##### AC-S1-F10-001-05 (security · DECISION)

**Given** a user without the room history grants (`FINANCE_STAFF`, `MAINTENANCE_STAFF`,
`SYSTEM_ADMINISTRATOR`, `STUDENT`), **Then** no "Lịch sử phòng" entry is shown and the address
shows the 403 page. (AC-S1-F05-002-02, 002-03)

### Edge cases

- The response marks entries with `Cache-Control: no-store`; the client keeps no copy after the
  page is left.
- Long room types wrap; the table scrolls sideways inside its card at 360 px.

## Requirements

- **FR-001**: Only the two operations above are called (Principle X).
- **FR-002**: Money uses the `vi-VN` format with "đ"; dates use the business timezone.
- **FR-003**: Loading, empty and error states on each tab.

## Success criteria

- **SC-001**: Every AC has a Vitest test named with its AC ID; `npm run test:ci` passes.

## Open items

| ID | Item | Effect |
| --- | --- | --- |
| OPEN-F10-1 | Closed 2026-11-26: FE-12 approved; registry entry added. | — |
| OPEN-F10-2 | The history source is `SYNTHETIC_DEV_ONLY` locally and `UNAVAILABLE` elsewhere until live sources exist (S1-F05). | AC-S1-F10-001-04 |

## Assumptions

- Route: `/lich-su-phong?tab=rent|capacity&building=…`.
- Menu entry "Lịch sử phòng" for `HOUSING_MANAGER` and `ACCOMMODATION_STAFF`.
