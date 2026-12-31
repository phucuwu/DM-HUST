# Tasks: S2-F27

Tests first, one Vitest test per AC named with its ID. No code before T001 to T003. One small PR per phase from Phase 1.

**Shared files, touched by several phases**: `frontend/src/features/finance/api.ts`, `helpers.ts`, `frontend/src/mocks/finance.ts`, `financeHandlers.ts`, `frontend/src/shared/messages.vi.ts`, `messages.en.ts`, `frontend/src/features/auth/permissions.ts`, `frontend/src/app/routes.tsx`, `frontend/src/api/types.ts`, `errors.ts`. Do phases one after another, or rebase often. S2-F25 and S2-F26 change some of them too.

**Minimum for a demo** (tariff to invoice): Phase 1, 2, 3, 4, 5. A meter and its assignment come before the tariff, because a tariff belongs to an assignment.

## Phase 0: Approvals

- [x] T001 Frontend lead approves the spec (G4) and answers OPEN-FE-1, OPEN-FE-2
- [x] T002 Frontend lead accepts the plan layouts and this task list (G5)
- [x] T003 Add the S2-F27 entries to `docs/traceability/registry.json`; `trace.py validate --source-prefix backend/docs/ --strict`

## Phase 1: Foundation and access (US-001)

- [x] T004 [US1] Tests AC-S2-F27-001-01 and 001-02 in `frontend/src/features/finance/access.test.tsx`; tests of `Blob` bodies and `formatVndText`
- [x] T005 Types and error codes in `api/types.ts`, `api/errors.ts`; raw body in `api/client.ts`; `formatVndText` in `shared/format.ts`; `useRequestId.ts`, `evidence.ts`
- [x] T006 `FINANCE_ROLES`, menu and routes; `finance` messages (vi, en); mock base with replay and revisions

## Phase 2: Meters and tariffs (US-002, US-003)

- [x] T007 [US2] Tests AC-S2-F27-002-01 to 002-05 in `features/finance/meters.test.tsx`
- [x] T008 [US3] Tests AC-S2-F27-003-01 to 003-03 in `features/finance/tariffs.test.tsx`
- [x] T009 [US2] `MetersPage.tsx`, `MeterPage.tsx`, `AssignDialog.tsx` with mocks
- [x] T010 [US3] `TariffSection.tsx` with mocks

## Phase 3: Readings (US-004, US-005)

- [x] T011 [US4] Tests AC-S2-F27-004-01 to 004-07 in `features/finance/imports.test.tsx`
- [x] T012 [US5] Tests AC-S2-F27-005-01 and 005-02 in `features/finance/manualReadings.test.tsx`
- [x] T013 [US4] `ReadingsPage.tsx`, `ImportFile.tsx`, `ImportPage.tsx` with mocks
- [x] T014 [US5] `ManualReadings.tsx`

## Phase 4: Prepare and issue (US-006, US-007)

- [x] T015 [US6] Tests AC-S2-F27-006-01 to 006-05 in `features/finance/prepare.test.tsx`
- [x] T016 [US7] Tests AC-S2-F27-007-01 to 007-04 in `features/finance/issue.test.tsx`
- [x] T017 [US6] `MonthClosePage.tsx`, `StudentPicker.tsx`, `BatchReview.tsx`, `CalculationDetails.tsx` with mocks
- [x] T018 [US7] Issue bar, confirm dialog and result links

## Phase 5: Invoices (US-008)

- [x] T019 [US8] Tests AC-S2-F27-008-01 to 008-04 in `features/finance/invoices.test.tsx`
- [x] T020 [US8] `InvoicesPage.tsx`, `InvoicePage.tsx` with mocks

## Phase 6: Past balances and readings (US-009, US-010)

- [x] T021 [US9] Tests AC-S2-F27-009-01 and 009-02 in `features/finance/reference.test.tsx`; the reference control
- [x] T022 [US10] Tests AC-S2-F27-010-01 to 010-03 in `features/finance/readings.test.tsx` and `features/finance/meterDirectory.test.tsx`; `ReadingPage.tsx`, correction dialog

## Phase 7: Replacement and tariff changes (US-011, US-012)

- [x] T023 [US11] Tests AC-S2-F27-011-01 and 011-02 in `features/finance/replacement.test.tsx`; `ReplaceDialog.tsx` (needs D-01 answered)
- [x] T024 [US12] Tests AC-S2-F27-012-01 to 012-03 in `features/finance/amendment.test.tsx`; history and amend dialogs

## Phase 8: Results and linked corrections (US-013, record 36 D36-7)

- [x] T025 [US13] Tests AC-S2-F27-013-01 to 013-04 in `features/finance/corrections.test.tsx`
- [x] T026 [US13] `ResultPage.tsx`, reopen and adjustment dialogs

## Phase 9: Checks

- [x] T027 `npm run lint`, `npm run build`, `npm run test:ci`
- [ ] T028 Run the demo path against the backend on `main`; record what was and was not checked

## Dependencies

1 → 2 → 3 → 4 → 5 is the demo path. 6 to 8 need 5; 7 needs 2; 8 also needs 010.
