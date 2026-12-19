# Tasks: S2-F18

Tests first, named with the AC ID. **Gate**: Phase 1 and later only after T001 to T004.

## Phase 0: Approvals

- [ ] T001 Frontend lead approves the spec (G4); record it in `specs/018-frontend-s2-applications/spec.md` Status
- [ ] T002 Lead marks the S1 to S4 routes of `specs/013-s2-applications/contracts/http-api.md` `AGREED` (OPEN-FE-1)
- [ ] T003 Frontend lead chooses the wireframes (OPEN-FE-3)
- [ ] T004 Add S2-F18, its 7 stories and 20 ACs to docs/traceability/registry.json; `trace.py validate --source-prefix backend/docs/ --strict`

## Phase 1: Foundation

- [ ] T005 [P] Types `PublishedIntake`, `Intake`, `OwnApplication`, `ApplicationSummary`, `StaffApplication`, `Appeal` and the request bodies in frontend/src/api/types.ts; the S2-F13 codes in frontend/src/api/errors.ts
- [ ] T006 [P] MSW handlers for every route in the spec, with the contract's error codes, in frontend/src/mocks/applications.ts and applicationHandlers.ts
- [ ] T007 Grants, routes and menu entries in frontend/src/features/auth/permissions.ts and frontend/src/app/routes.tsx
- [ ] T008 Queries and mutations in frontend/src/features/applications/api.ts
- [ ] T009 [P] Vietnamese and English texts in frontend/src/shared/messages.vi.ts and messages.en.ts

## Phase 2: US-001 Apply (P1)

- [ ] T010 [P] Tests AC-S2-F18-001-01 to 001-04 in frontend/src/features/applications/apply.test.tsx
- [ ] T011 IntakesPage and ApplicationForm

## Phase 3: US-002 Follow (P1)

- [ ] T012 [P] Tests AC-S2-F18-002-01 to 002-03 in frontend/src/features/applications/mine.test.tsx
- [ ] T013 MyApplicationsPage and MyApplicationPage

## Phase 4: US-003 Edit or withdraw (P1)

- [ ] T014 [P] Tests AC-S2-F18-003-01 to 003-03 in frontend/src/features/applications/change.test.tsx
- [ ] T015 Edit mode of ApplicationForm and WithdrawDialog

## Phase 5: US-005 Intakes (P1)

- [ ] T016 [P] Tests AC-S2-F18-005-01 to 005-03 in frontend/src/features/applications/staff/intakes.test.tsx
- [ ] T017 IntakeAdminPage, IntakeAdminDetail and IntakeForm

## Phase 6: US-006 Review (P1)

- [ ] T018 [P] Tests AC-S2-F18-006-01 to 006-03 in frontend/src/features/applications/staff/review.test.tsx
- [ ] T019 ReviewListPage, ReviewDetailPage and DecisionDialog

## Phase 7: US-004 Appeal (P2)

- [ ] T020 [P] Tests AC-S2-F18-004-01 and 004-02 in frontend/src/features/applications/appeal.test.tsx
- [ ] T021 AppealDialog on MyApplicationPage

## Phase 8: US-007 Decide appeals (P2)

- [ ] T022 [P] Tests AC-S2-F18-007-01 and 007-02 in frontend/src/features/applications/staff/appeals.test.tsx
- [ ] T023 AppealsPage and AppealDecisionDialog

## Phase 9: Polish

- [ ] T024 Check each page at 360 px and desktop with mocks, and once against the backend on `main`
- [ ] T025 `npm run lint`, `npm run build`, `npm run test:ci`; every AC ID in target/junit.xml. State G8 NOT TESTED in the PR

## Dependencies

- T001 to T004 block everything. Phase 1 blocks Phases 2 to 8.
- Phases 2 to 4 (student) and 5 to 6 (staff) can run in parallel. Phase 7 needs Phase 3; Phase 8 needs Phase 6.
- Small PRs: one for Phase 1 and the student pages (Phases 2 to 4, 7), one for the staff pages (Phases 5, 6, 8).
