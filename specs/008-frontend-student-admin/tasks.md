# Tasks: S1-F08

Tests first, named with the AC ID. **Gate**: Phase 1 and later only after T001–T003.

## Phase 0: Approvals

- [x] T001 Record the PO answer to FE-10 in backend/docs/reviews/sprint1/15-approval-record.md
- [x] T002 Add S1-F08, its 5 stories and 16 ACs to docs/traceability/registry.json; `trace.py validate --strict`
- [ ] T003 Run analyze (not run yet; the S1-F06 analyze covered the shared client and rules); save specs/008-frontend-student-admin/analysis.md

## Phase 1: Foundation

- [x] T004 [P] Types `StudentProfileView`, `ProfileCorrection`, `AccountStateChange` in frontend/src/api/types.ts
- [x] T005 [P] MSW handlers for the 6 operations, with role-shaped responses, in frontend/src/mocks/
- [x] T006 Route and menu entry "Sinh viên" for every staff role in permissions.ts and routes.tsx

## Phase 2: US-001 Search (P1)

- [x] T007 [P] Tests AC-S1-F08-001-01 to 001-05 in frontend/src/features/students/SearchPage.test.tsx
- [x] T008 SearchPage with filters in the URL

## Phase 3: US-002 Profile page (P1)

- [x] T009 [P] Tests AC-S1-F08-002-01, 002-02 in frontend/src/features/students/StudentPage.test.tsx
- [x] T010 StudentPage

## Phase 4: US-003 Correction (P2)

- [x] T011 [P] Tests AC-S1-F08-003-01 to 003-04 in frontend/src/features/students/CorrectionForm.test.tsx
- [x] T012 CorrectionForm

## Phase 5: US-004 and US-005 Account actions (P2)

- [x] T013 [P] Tests AC-S1-F08-004-01 to 004-03 and 005-01, 005-02 in frontend/src/features/students/AccountActions.test.tsx
- [x] T014 AccountActions (archive, reactivate, password reset)

## Phase 6: Polish

- [x] T015 Check pages at 360 px and desktop with mocks
- [x] T016 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in target/junit.xml
