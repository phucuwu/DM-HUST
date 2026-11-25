# Implementation Plan: S1-F09 Frontend buildings, room types, rooms and occupancy

**Spec**: [spec.md](./spec.md) | **Date**: 2026-11-25

## Technical context

Same stack and shared client as S1-F06 to S1-F08. Reuses `Dialog.tsx` (confirm with optional
reason), `fields.tsx` (`SelectField`, `Pager`, `StatusBadge`), `form.tsx` and the search-page
table pattern of S1-F08.

## Constitution Check

| Item | Result |
| --- | --- |
| I, VI, X | PASS planned. Only `AGREED` operations (`housing-api.md` incl. directory addendum, `occupancy-api.yaml`). |
| III | PASS planned. Mutations through the shared client (CSRF); actions shown by grant, backend decides. |
| IX | Waits on OPEN-F09-1 (registry). G8 NOT TESTED (Principle X). |
| G4 | BLOCKED until the PO approves the ACs. |
| G5 | This plan, tasks.md, checklist; analyze before code this time (lesson from S1-F07, S1-F08 P1). |

## Design decisions

1. **Grants in one place**: `permissions.ts` gets `DIRECTORY_ROLES`, `ROOM_TYPE_READERS`,
   `RENT_READERS`, `HOUSING_MANAGER` and `DASHBOARD_ROLES`, copied from `OperationPermissions`.
2. **Routes**: list pages with filters in the URL; detail pages carry the edit and status actions
   for the Housing Manager. Create forms open in a dialog from the list.
3. **Versioned edits**: forms keep the loaded `version`; `VERSION_CONFLICT` invalidates the detail
   query and tells the user to redo the change.
4. **Floor choices**: a select built from the chosen building's `floorCount` ("1".."n"), so invalid
   floors cannot be typed.
5. **Room status**: only `UNDER_MAINTENANCE` and `INACTIVE` are offered (AR-2); the current status
   is shown with the shared labels.
6. **Status vocabularies**: one label map for housing (`AVAILABLE`, ...) and one for occupancy
   (`Available`, ...), both to the same Vietnamese words.
7. **Dashboard**: reuses the occupancy query of the staff home; room numbers link only when
   `roomId` is set.
8. **Mocks**: in-memory buildings, room types and rooms with the contract's errors, so the forms are
   testable without the backend.

## Structure

```
frontend/src/features/housing/
  api.ts                 queries and mutations
  BuildingsPage, BuildingPage, RoomTypesPage, RoomTypePage, RoomsPage, RoomPage
  forms/                 BuildingForm, RoomTypeForm, RoomForm, CapacityForm, StatusForm
  OccupancyPage.tsx
frontend/src/mocks/housing.ts, housingHandlers.ts
```
