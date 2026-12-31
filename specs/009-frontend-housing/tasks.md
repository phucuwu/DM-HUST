# Tasks: S1-F09

Tests first, named with the AC ID. **Gate**: Phase 1 and later only after T001–T003.

## Phase 0: Approvals

- [x] T001 Record the PO answer to FE-11 in backend/docs/reviews/sprint1/19-approval-record.md
- [x] T002 Add S1-F09, its 5 stories and 20 ACs to docs/traceability/registry.json; `trace.py validate --strict`
- [x] T003 Run analyze; save specs/009-frontend-housing/analysis.md

## Phase 1: Foundation

- [x] T004 [P] Types `Building`, `RoomType`, `Room`, housing statuses in frontend/src/api/types.ts; labels in frontend/src/shared/messages.ts
- [x] T005 [P] MSW handlers for the directory reads and every housing mutation, with the contract's error codes, in frontend/src/mocks/housing.ts, housingHandlers.ts (occupancy filters in handlers.ts)
- [x] T006 Grants, routes and menu entries in frontend/src/features/auth/permissions.ts and frontend/src/app/routes.tsx
- [x] T007 Queries and mutations in frontend/src/features/housing/api.ts

## Phase 2: US-001 Read (P1)

- [x] T008 [P] Tests AC-S1-F09-001-01 to 001-04 in frontend/src/features/housing/directory.test.tsx and filter cancellation in frontend/src/features/housing/cancellation.test.tsx
- [x] T009 BuildingsPage, BuildingPage, RoomTypesPage, RoomTypePage, RoomsPage, RoomPage (read parts)

## Phase 3: US-002 Buildings (P1)

- [x] T010 [P] Tests AC-S1-F09-002-01 to 002-04 in frontend/src/features/housing/buildings.test.tsx
- [x] T011 BuildingForm, edit, deactivate, reactivate, delete

## Phase 4: US-004 Rooms (P1)

- [x] T012 [P] Tests AC-S1-F09-004-01 to 004-04 in frontend/src/features/housing/rooms.test.tsx
- [x] T013 RoomForm (building, floor select, number, type), rename, StatusForm

## Phase 5: US-003 Room types (P2)

- [x] T014 [P] Tests AC-S1-F09-003-01 to 003-04 in frontend/src/features/housing/roomTypes.test.tsx
- [x] T015 RoomTypeForm, edit, CapacityForm, deactivate, reactivate

## Phase 6: US-005 Occupancy dashboard (P1)

- [x] T016 [P] Tests AC-S1-F09-005-01 to 005-04 in frontend/src/features/housing/occupancy.test.tsx
- [x] T017 OccupancyPage with filters and conditional room links

## Phase 7: Polish

- [x] T018 Check pages at 360 px and desktop with mocks (rooms list, occupancy dashboard)
- [x] T019 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in target/junit.xml

## Phase: Scheduled changes (approved 2026-12-31)

- [x] T020 Tests AC-S1-F09-003-05 and 004-05 in frontend/src/features/housing/scheduledChanges.test.tsx
- [x] T021 RentChangePanel on the room type page, TypeChangePanel on the room page
