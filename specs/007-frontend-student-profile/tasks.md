# Tasks: S1-F07

Tests first, named with the AC ID. **Gate**: Phase 1 and later only after T001–T003.

## Phase 0: Approvals

- [ ] T001 Record the PO answer to FE-09 in backend/docs/reviews/sprint1/15-approval-record.md
- [ ] T002 Add S1-F07, its 6 stories and 21 ACs to docs/traceability/registry.json; `trace.py validate --strict`
- [ ] T003 Run analyze; save specs/007-frontend-student-profile/analysis.md

## Phase 1: Foundation

- [ ] T004 [P] Types `StudentProfile`, `StudentProfileInput`, `HistoryEntry`, `CorrectionRequest` in frontend/src/api/types.ts; enum labels in frontend/src/shared/messages.ts
- [ ] T005 [P] MSW handlers for the 11 operations of the spec, with fixtures per profile state, history entries and open requests, in frontend/src/mocks/
- [ ] T006 [P] ConfirmDialog with optional reason in frontend/src/shared/ui/Dialog.tsx
- [ ] T007 Routes and menu entries in frontend/src/features/auth/permissions.ts and frontend/src/app/routes.tsx

## Phase 2: US-001 Submit own profile (P1)

- [ ] T008 [P] Tests AC-S1-F07-001-01 to 001-04 in frontend/src/features/profile/ProfileForm.test.tsx
- [ ] T009 ProfilePage and ProfileForm in frontend/src/features/profile/

## Phase 3: US-005 Housing Manager review (P1)

- [ ] T010 [P] Tests AC-S1-F07-005-01 to 005-04 in frontend/src/features/review/ReviewQueuePage.test.tsx
- [ ] T011 ReviewQueuePage; link the home count block to it

## Phase 4: US-002 Approved profile and phone (P2)

- [ ] T012 [P] Tests AC-S1-F07-002-01, 002-02 in frontend/src/features/profile/ProfileView.test.tsx
- [ ] T013 ProfileView with the phone form

## Phase 5: US-003 Correction requests (P2)

- [ ] T014 [P] Tests AC-S1-F07-003-01 to 003-04 in frontend/src/features/profile/CorrectionRequestPage.test.tsx
- [ ] T015 CorrectionRequestPage

## Phase 6: US-004 History (P2)

- [ ] T016 [P] Tests AC-S1-F07-004-01 to 004-03 in frontend/src/features/profile/HistoryPage.test.tsx
- [ ] T017 HistoryPage; link from the home notice

## Phase 7: US-006 Correction queue (P2)

- [ ] T018 [P] Tests AC-S1-F07-006-01 to 006-04 in frontend/src/features/review/CorrectionQueuePage.test.tsx
- [ ] T019 CorrectionQueuePage; link the home count block to it

## Phase 8: Polish

- [ ] T020 Check pages at 360 px and desktop with mocks
- [ ] T021 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in target/junit.xml
