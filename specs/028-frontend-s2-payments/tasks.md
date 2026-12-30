# Tasks: S2-F28

Tests first, one Vitest test per AC named with its ID. No code before T001 to T003. One small PR per phase.

**Two builders**: after Phase 1, student phases (2 to 4) and Finance phases (5 to 9) can run at the same time.

- Student owns `features/invoices/`, `mocks/paymentsStudentHandlers.ts`, the `invoices` message block.
- Finance owns `features/finance/payments/`, `mocks/paymentsFinanceHandlers.ts`, the `payments` message block.
- Shared, set up in Phase 1: `permissions.ts`, `routes.tsx`, `api/types.ts`, `api/errors.ts`, `mocks/payments.ts`. A later change there is small and rebased at once. S2-F25 to S2-F27 change some of them too.

**Minimum for a demo with a real backend**: Phases 1 to 6, plus the account part of Phase 9 first (instructions and confirm need a receiving account).

## Phase 0: Approvals

- [x] T001 Frontend lead approves the spec (G4) and answers OPEN-FE-1 to OPEN-FE-3
- [x] T002 Frontend lead accepts the plan layouts and this task list (G5)
- [x] T003 Add the S2-F28 entries to `docs/traceability/registry.json`; `trace.py validate --source-prefix backend/docs/ --strict`

## Phase 1: Shared base (both sides)

- [x] T004 Types, error codes, the five routes with placeholder pages and menu entries, the two message blocks, mock store; take from S2-F27 or add `FINANCE_ROLES`, `formatVndText`, the `requestId` hook

## Phase 2: Student invoices (US-001, US-002)

- [x] T005 [US1] Tests AC-S2-F28-001-01 to 001-03 in `features/invoices/list.test.tsx`
- [x] T006 [US2] Tests AC-S2-F28-002-01 and 002-02 in `features/invoices/detail.test.tsx`
- [x] T007 [US1] [US2] `InvoiceListPage.tsx`, `InvoicePage.tsx`, `ClaimList.tsx` with mocks

## Phase 3: Transfer instructions (US-003)

- [x] T008 [US3] Tests AC-S2-F28-003-01 to 003-03 in `features/invoices/transfer.test.tsx`; `TransferBlock.tsx`

## Phase 4: Student claims (US-004, US-005)

- [x] T009 [US4] Tests AC-S2-F28-004-01 to 004-04 in `features/invoices/claim.test.tsx`
- [x] T010 [US5] Tests AC-S2-F28-005-01 to 005-03 in `features/invoices/withdraw.test.tsx`
- [x] T011 [US4] [US5] `ClaimForm.tsx`, withdraw dialog, proof download

## Phase 5: Claim queue and rejection (US-006, US-007)

- [x] T012 [US6] Tests AC-S2-F28-006-01 to 006-03 in `features/finance/payments/queue.test.tsx`
- [x] T013 [US7] Tests AC-S2-F28-007-01 and 007-02 in `features/finance/payments/reject.test.tsx`
- [x] T014 [US6] [US7] `ClaimQueuePage.tsx`, `ClaimPanel.tsx` with mocks

## Phase 6: Confirmation (US-008)

- [x] T015 [US8] Tests AC-S2-F28-008-01 to 008-05 in `features/finance/payments/confirm.test.tsx`; `ConfirmForm.tsx`

## Phase 7: Exception list (US-009)

- [x] T016 [US9] Tests AC-S2-F28-009-01 to 009-04 in `features/finance/payments/exceptions.test.tsx`; `ExceptionsPage.tsx`, `ExceptionForm.tsx`

## Phase 8: Corrections (US-010, needs Phase 7)

- [x] T017 [US10] Tests AC-S2-F28-010-01 to 010-04 in `features/finance/payments/correction.test.tsx`; `CorrectionBlock.tsx`

## Phase 9: Receiving account and QR (US-011, US-012)

- [x] T018 [US11] Tests AC-S2-F28-011-01 to 011-03 in `features/finance/payments/accounts.test.tsx`
- [x] T019 [US12] Tests AC-S2-F28-012-01 and 012-02 in `features/finance/payments/qr.test.tsx`
- [x] T020 [US11] [US12] `AccountsPage.tsx` with mocks

## Phase 10: Checks

- [x] T021 `npm run lint`, `npm run build`, `npm run test:ci` (tests run as two shards of vitest run)
- [ ] T022 Run the demo path against the backend; record what was and was not checked

## Dependencies

1 → 2 → 3 → 4 (student). 1 → 5 → 6 → 7 → 8 (Finance); 9 needs only 1.
