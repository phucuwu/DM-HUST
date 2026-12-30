# Tasks: S2-F18

Tests first, named with the AC ID. **Gate**: Phase 1 and later only after T001 to T004.

## Phase 0: Approvals

- [x] T001 Frontend lead approves the spec (G4); record it in `specs/018-frontend-s2-applications/spec.md` Status
- [x] T002 Lead marks the S1 to S4 routes of `specs/013-s2-applications/contracts/http-api.md` `AGREED` (OPEN-FE-1)
- [x] T003 Frontend lead chooses the wireframes (OPEN-FE-3); record the choice in `specs/018-frontend-s2-applications/plan.md` Design decisions
- [x] T004 Add S2-F18, its 7 stories and 20 ACs to `docs/traceability/registry.json`; `trace.py validate --source-prefix backend/docs/ --strict`

## Phase 1: Foundation

- [x] T005 [P] Types `PublishedIntake`, `Intake`, `OwnApplication`, `ApplicationSummary`, `StaffApplication`, `Appeal` and the request bodies in `frontend/src/api/types.ts`; the S2-F13 codes in `frontend/src/api/errors.ts`
- [x] T006 [P] MSW handlers for every route in the spec, with the contract's error codes, in `frontend/src/mocks/applications.ts` and `frontend/src/mocks/applicationHandlers.ts`
- [x] T007 Grants, routes and menu entries in `frontend/src/features/auth/permissions.ts` and `frontend/src/app/routes.tsx`
- [x] T008 Queries and mutations in `frontend/src/features/applications/api.ts`
- [x] T009 [P] Vietnamese and English texts in `frontend/src/shared/messages.vi.ts` and `frontend/src/shared/messages.en.ts`

## Phase 2: US-001 Apply (P1)

- [x] T010 [P] [US1] Tests AC-S2-F18-001-01 to 001-04 in `frontend/src/features/applications/apply.test.tsx`
- [x] T011 [US1] `frontend/src/features/applications/IntakesPage.tsx` and `frontend/src/features/applications/forms/ApplicationForm.tsx`

## Phase 3: US-002 Follow (P1)

- [x] T012 [P] [US2] Tests AC-S2-F18-002-01 to 002-03 in `frontend/src/features/applications/mine.test.tsx`
- [x] T013 [US2] `frontend/src/features/applications/MyApplicationsPage.tsx` and `frontend/src/features/applications/MyApplicationPage.tsx`

## Phase 4: US-003 Edit or withdraw (P1)

- [x] T014 [P] [US3] Tests AC-S2-F18-003-01 to 003-03 in `frontend/src/features/applications/change.test.tsx`
- [x] T015 [US3] Edit mode of `frontend/src/features/applications/forms/ApplicationForm.tsx` and `frontend/src/features/applications/forms/WithdrawDialog.tsx`

## Phase 5: US-005 Intakes (P1)

- [x] T016 [P] [US5] Tests AC-S2-F18-005-01 to 005-03 in `frontend/src/features/applications/staff/intakes.test.tsx`
- [x] T017 [US5] `frontend/src/features/applications/staff/IntakeAdminPage.tsx`, `frontend/src/features/applications/staff/IntakeAdminDetail.tsx` and `frontend/src/features/applications/staff/IntakeForm.tsx`

## Phase 6: US-006 Review (P1)

- [x] T018 [P] [US6] Tests AC-S2-F18-006-01 to 006-03 in `frontend/src/features/applications/staff/review.test.tsx`
- [x] T019 [US6] `frontend/src/features/applications/staff/ReviewListPage.tsx`, `frontend/src/features/applications/staff/ReviewDetailPage.tsx` and `frontend/src/features/applications/staff/DecisionDialog.tsx`

## Phase 7: US-004 Appeal (P2)

- [x] T020 [P] [US4] Tests AC-S2-F18-004-01 and 004-02 in `frontend/src/features/applications/appeal.test.tsx`
- [x] T021 [US4] `frontend/src/features/applications/forms/AppealDialog.tsx`, opened from `frontend/src/features/applications/MyApplicationPage.tsx`

## Phase 8: US-007 Decide appeals (P2)

- [x] T022 [P] [US7] Tests AC-S2-F18-007-01 and 007-02 in `frontend/src/features/applications/staff/appeals.test.tsx`
- [x] T023 [US7] `frontend/src/features/applications/staff/AppealsPage.tsx` and `frontend/src/features/applications/staff/AppealDecisionDialog.tsx`

## Phase 9: Polish

- [x] T024 Check each page under `frontend/src/features/applications/` at 360 px and desktop with mocks, and once against the backend on `main`. Done 2026-12-27 with mocks at both sizes, and against the backend of this stack; each page opened once more on 2026-12-28 against a local backend, on the code that #222 merged
- [x] T025 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in `frontend/target/junit.xml`. State G8 NOT TESTED in the PR

## Phase 10: Evidence files in decisions (2026-12-28, needs S2-F13 S7)

- [x] T026 Add AC-S2-F18-006-04 and 006-05 to `docs/traceability/registry.json`; `EvidenceFile` in `frontend/src/api/types.ts`, the file routes and `EVIDENCE_REQUIRED` in `frontend/src/mocks/applicationHandlers.ts`
- [x] T027 [US6] [US7] Tests AC-S2-F18-006-04 and 006-05 in `frontend/src/features/applications/staff/evidence.test.tsx`; the file download in `frontend/src/api/client.test.ts`
- [x] T028 [US6] [US7] File list and choice in `frontend/src/features/applications/staff/PointFields.tsx`, used by `DecisionDialog.tsx` and `AppealDecisionDialog.tsx` through `useDecision.ts`; `frontend/src/shared/ui/Dialog.tsx` scrolls when it is taller than the screen

## Phase 11: Priority documents (2026-12-28, needs S2-F12 S9)

- [x] T029 Add US-S2-F18-008 and AC-S2-F18-008-01, 008-02, 004-03 and 007-03 to `docs/traceability/registry.json`; the `/api/me/profile/evidence-files` routes in `frontend/src/mocks/applicationHandlers.ts`; a multipart body in `frontend/src/api/client.ts`
- [x] T030 [US8] Tests AC-S2-F18-008-01 and 008-02 in `frontend/src/features/applications/documents.test.tsx`
- [x] T031 [US8] `frontend/src/features/applications/DocumentsPage.tsx`, its route, and the links from the profile and `ApplicationForm.tsx`

## Phase 12: Appeal files (2026-12-28, needs S2-F13 S8)

- [x] T032 [US4] [US7] Tests AC-S2-F18-004-03 in `frontend/src/features/applications/appeal.test.tsx` and 007-03 in `frontend/src/features/applications/staff/appeals.test.tsx`
- [x] T033 [US4] Files in `frontend/src/features/applications/forms/AppealDialog.tsx`
- [x] T034 [US7] File list `frontend/src/features/applications/staff/AppealFiles.tsx`, on each appeal of `AppealsPage.tsx`
- [x] T035 `npm run lint`, `npm run build`, `npm run test:ci`; both pages at 360 px and desktop with mocks

## Dependencies

- T001 to T004 block everything. Phase 1 blocks Phases 2 to 8.
- Phases 2 to 4 (student) and 5 to 6 (staff) can run in parallel. Phase 7 needs Phase 3; Phase 8 needs Phase 6.
- Small PRs: one for Phase 1 and the student pages (Phases 2 to 4, 7), one for the staff pages (Phases 5, 6, 8).
