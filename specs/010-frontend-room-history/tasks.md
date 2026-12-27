# Tasks: S1-F10

Tests first, named with the AC ID. **Gate**: Phase 1 only after T001–T003.

## Phase 0: Approvals

- [x] T001 Record the PO answer to FE-12 in backend/docs/reviews/sprint1/20-approval-record.md
- [x] T002 Add S1-F10, its story and 5 ACs to docs/traceability/registry.json; `trace.py validate --strict`
- [x] T003 Run analyze; save specs/010-frontend-room-history/analysis.md

## Phase 1: Build

- [x] T004 [P] Types and mock handlers for `readRoomRentHistory`, `readRoomCapacityHistory` in frontend/src/api/types.ts, frontend/src/mocks/
- [x] T005 [P] Tests AC-S1-F10-001-01 to 001-05 in frontend/src/features/housing/history.test.tsx and filter cancellation in frontend/src/features/housing/cancellation.test.tsx
- [x] T006 Grants, route, menu entry, queries and RoomHistoryPage in frontend/src/features/housing/

## Phase 2: Polish

- [x] T007 Check the page at 360 px and desktop with mocks
- [x] T008 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in target/junit.xml
