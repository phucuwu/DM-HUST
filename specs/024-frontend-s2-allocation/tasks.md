# Tasks: S2-F24

Tests first, named with the AC ID. **Gate**: no code before T001 to T003 and G5; staff pages also need T004, and the student pages are merged only after T005. One small PR per phase from Phase 1 on.

## Phase 0: Approvals

- [x] T001 Frontend lead approves the spec (G4); recorded in `specs/024-frontend-s2-allocation/spec.md` Status
- [x] T002 Frontend lead chooses the wireframes (OPEN-FE-6); recorded in `specs/024-frontend-s2-allocation/plan.md` decision 9
- [x] T003 Add S2-F24, its 11 stories and 41 ACs to `docs/traceability/registry.json`; `trace.py validate --source-prefix backend/docs/ --strict`
- [x] T004 Frontend lead confirms the T-1 to T-19 shapes in writing (OPEN-FE-1); record it in `specs/024-frontend-s2-allocation/spec.md` Open items
- [x] T005 The home page has the room states of `StudentHome` (S2-F14 T141), or the lead agrees to other wording on the home page (OPEN-FE-3)
- [ ] T006 Lead answers OPEN-FE-2 (page to assign buildings) and OPEN-FE-5 (who builds this feature)

## Phase 1: Foundation

- [x] T007 [P] Types of S-1 to S-4 and T-1 to T-19 in `frontend/src/api/types.ts`; the S2-F14 codes in `frontend/src/api/errors.ts`, with their Vietnamese and English texts in `frontend/src/shared/messages.vi.ts` and `frontend/src/shared/messages.en.ts`; a text of `STUDENT_NOT_STUDYING` that also fits allocation
- [x] T008 [P] MSW data and handlers for every route in the spec, with the contract's error codes, in `frontend/src/mocks/residency.ts` and `frontend/src/mocks/residencyHandlers.ts`
- [x] T009 [P] Optional reason limit, counted in code points, with its test, in `frontend/src/shared/ui/Dialog.tsx` and `frontend/src/shared/ui/Dialog.test.tsx`; other users keep 500

## Phase 2: US-004 Find and read an assignment (P1)

**Independent test**: with mock assignments, staff filter the list, open one and see its history; an unknown address shows "not found".

- [x] T010 [P] [US4] Tests AC-S2-F24-004-01 to 004-04 in `frontend/src/features/residency/staff/assignments.test.tsx`
- [x] T011 [US4] Queries in `frontend/src/features/residency/api.ts`; status tones and labels in `frontend/src/features/residency/helpers.ts`
- [x] T012 [US4] `frontend/src/features/residency/staff/AssignmentsPage.tsx`, `AssignmentPage.tsx` and `EventHistory.tsx`; "Lưu trú" in `frontend/src/features/auth/permissions.ts` and `frontend/src/app/routes.tsx`

## Phase 3: US-003 Allocate a room (P1)

**Independent test**: staff choose a room, allocate the first qualifying candidate and land on the new assignment; each refusal shows its message and reloads.

- [x] T013 [P] [US3] Tests AC-S2-F24-003-01 to 003-06 in `frontend/src/features/residency/staff/allocation.test.tsx`
- [x] T014 [US3] `frontend/src/features/residency/staff/RoomPicker.tsx` (building, all pages of its Available rooms)
- [x] T015 [US3] `frontend/src/features/residency/staff/AllocationPage.tsx`; its route and menu entry

## Phase 4: US-005 and US-006 Check-in and checkout (P1)

**Independent test**: an Allocated assignment is checked in, then checked out with a Pending clearance, now and at an entered Vietnam time.

- [x] T016 [P] [US5] Tests AC-S2-F24-005-01 to 005-04 in `frontend/src/features/residency/staff/checkIn.test.tsx`
- [x] T017 [P] [US6] Tests AC-S2-F24-006-01 to 006-03 in `frontend/src/features/residency/staff/checkout.test.tsx`
- [x] T018 [US5] `frontend/src/features/residency/staff/EffectiveTimeField.tsx` and `CheckInDialog.tsx`, opened from `AssignmentPage.tsx`
- [x] T019 [US6] `frontend/src/features/residency/staff/CheckoutDialog.tsx`, opened from `AssignmentPage.tsx`

## Phase 5: US-007 Decide cancellations (P1)

**Independent test**: staff approve one request, reject another, and cancel an assignment without a request.

- [x] T020 [P] [US7] Tests AC-S2-F24-007-01 to 007-04 in `frontend/src/features/residency/staff/cancellations.test.tsx`
- [x] T021 [US7] `frontend/src/features/residency/staff/CancellationRequestsPage.tsx`, its route and menu entry, and `CancelDialog.tsx`, opened from `AssignmentPage.tsx`

## Phase 6: US-001 and US-002 My room and cancellation request (P1)

**Independent test**: a student sees their room first, asks to cancel, withdraws the request, and cannot open another student's assignment.

- [x] T022 [P] [US1] Tests AC-S2-F24-001-01 to 001-03 in `frontend/src/features/residency/myRoom.test.tsx`
- [x] T023 [P] [US2] Tests AC-S2-F24-002-01 to 002-04 in `frontend/src/features/residency/cancellation.test.tsx`
- [x] T024 [US1] `frontend/src/features/residency/MyRoomPage.tsx` and `MyAssignmentPage.tsx`; routes and the "Phòng của tôi" menu entry
- [x] T025 [US2] `frontend/src/features/residency/CancellationRequests.tsx`, used by both pages

## Phase 7: US-008 Transfer (P2)

**Independent test**: a resident moves to another room and the new assignment links to the closed one; a refusal leaves them where they are.

- [x] T026 [P] [US8] Tests AC-S2-F24-008-01 to 008-03 in `frontend/src/features/residency/staff/transfer.test.tsx`
- [x] T027 [US8] `frontend/src/features/residency/staff/TransferDialog.tsx`, with `RoomPicker.tsx`, opened from `AssignmentPage.tsx`

## Phase 8: US-009 and US-010 Work lists and clearances (P2)

**Independent test**: each list shows its items and opens the assignment; a review item is resolved and leaves the list.

- [x] T028 [P] [US9] Tests AC-S2-F24-009-01 to 009-03 in `frontend/src/features/residency/staff/workLists.test.tsx`
- [x] T029 [P] [US10] Tests AC-S2-F24-010-01 to 010-04 in `frontend/src/features/residency/staff/clearances.test.tsx`
- [x] T030 [US9] `frontend/src/features/residency/staff/WorkListsPage.tsx`, its route and menu entry
- [x] T031 [US10] `frontend/src/features/residency/staff/ClearancesPage.tsx`, its route and menu entry

## Phase 9: US-011 Correct a recorded event (P3)

**Independent test**: a check-in time is corrected and a checkout reversed; the history keeps the original events.

- [x] T032 [P] [US11] Tests AC-S2-F24-011-01 to 011-03 in `frontend/src/features/residency/staff/corrections.test.tsx`
- [x] T033 [US11] `frontend/src/features/residency/staff/CorrectionDialog.tsx`, opened from `EventHistory.tsx`

## Phase 10: Checks

- [ ] T034 In each PR: `npm run lint`, `npm run build`, `npm run test:ci`; the AC IDs of the phase in `frontend/target/junit.xml`; its pages at 360 px and desktop with mocks. State G8 NOT TESTED
- [ ] T035 After Phase 9: every page under `frontend/src/features/residency/` once against the backend on `main`, with a staff account that has a building; edge cases of the spec (`CONCURRENT_RETRY`, no building, last item of a page, device in another time zone); SC-001 to SC-005

## Dependencies

- T001 to T003 and G5 block all code. T004 blocks Phases 2 to 5 and 7 to 9. T005 blocks the merge of Phase 6 only.
- Phase 1 blocks the rest. Phase 2 blocks Phases 3 to 5 and 7 to 9, which open or extend the assignment page. Phase 6 needs only Phase 1.
- Phase 7 also needs Phases 3 (`RoomPicker`) and 4 (`EffectiveTimeField`); Phases 5 and 9 need Phase 4 (`EffectiveTimeField`).
- Parallel: the `[P]` tasks within a phase; Phase 6 beside any staff phase.
- First useful release: Phases 1 to 4 (allocate, check in, check out).
