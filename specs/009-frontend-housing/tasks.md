# Tasks: S1-F09

Tests first, named with the AC ID. **Gate**: Phase 1 and later only after T001–T003.

## Phase 0: Approvals

- [ ] T001 Record the PO answer to FE-11 in backend/docs/reviews/sprint1/19-approval-record.md
- [ ] T002 Add S1-F09, its 5 stories and 20 ACs to docs/traceability/registry.json; `trace.py validate --strict`
- [ ] T003 Run analyze; save specs/009-frontend-housing/analysis.md

## Phase 1: Foundation

- [ ] T004 [P] Types `Building`, `RoomType`, `Room`, housing statuses in frontend/src/api/types.ts; labels in frontend/src/shared/messages.ts
- [ ] T005 [P] MSW handlers for the directory reads and every housing mutation, with the contract's error codes, in frontend/src/mocks/housing.ts, housingHandlers.ts
- [ ] T006 Grants, routes and menu entries in frontend/src/features/auth/permissions.ts and frontend/src/app/routes.tsx
- [ ] T007 Queries and mutations in frontend/src/features/housing/api.ts

## Phase 2: US-001 Read (P1)

- [ ] T008 [P] Tests AC-S1-F09-001-01 to 001-04 in frontend/src/features/housing/directory.test.tsx
- [ ] T009 BuildingsPage, BuildingPage, RoomTypesPage, RoomTypePage, RoomsPage, RoomPage (read parts)

## Phase 3: US-002 Buildings (P1)

- [ ] T010 [P] Tests AC-S1-F09-002-01 to 002-04 in frontend/src/features/housing/buildings.test.tsx
- [ ] T011 BuildingForm, edit, deactivate, reactivate, delete

## Phase 4: US-004 Rooms (P1)

- [ ] T012 [P] Tests AC-S1-F09-004-01 to 004-04 in frontend/src/features/housing/rooms.test.tsx
- [ ] T013 RoomForm (building, floor select, number, type), rename, StatusForm

## Phase 5: US-003 Room types (P2)

- [ ] T014 [P] Tests AC-S1-F09-003-01 to 003-04 in frontend/src/features/housing/roomTypes.test.tsx
- [ ] T015 RoomTypeForm, edit, CapacityForm, deactivate, reactivate

## Phase 6: US-005 Occupancy dashboard (P1)

- [ ] T016 [P] Tests AC-S1-F09-005-01 to 005-04 in frontend/src/features/housing/occupancy.test.tsx
- [ ] T017 OccupancyPage with filters and conditional room links

## Phase 7: Polish

- [ ] T018 Check pages at 360 px and desktop with mocks
- [ ] T019 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in target/junit.xml
