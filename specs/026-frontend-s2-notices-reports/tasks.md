# Tasks: S2-F26

Tests first, one Vitest test per AC, its name starting with the AC ID. **Gate**: no code before T001 to T003. One small PR per phase. (S) marks a file that several phases, or other features, touch.

## Phase 0: Approvals

- [x] T001 Frontend lead approves spec.md, plan.md and this file; recorded in their Status
- [x] T002 Frontend lead confirms the response shapes (OPEN-FE-1); recorded in spec.md Open items
- [x] T003 Add S2-F26, 8 stories and 28 ACs to `docs/traceability/registry.json` (S); run `trace.py validate`

## Phase 1: Foundation

- [x] T004 Types of the routes in `frontend/src/api/types.ts` (S); `REPORT_CHANGED`, `REPORT_INCOMPLETE` in `api/errors.ts` (S) with texts in `shared/messages.ts`, `messages.vi.ts`, `messages.en.ts` (S)
- [x] T005 MSW data and handlers in `mocks/notices.ts`, `mocks/noticeHandlers.ts`; register in `mocks/handlers.ts` (S)

## Phase 2: Notices and preference (US-001 to 003)

- [x] T006 Tests AC-S2-F26-001-01 to 001-04, 002-01 to 002-04, 003-01 to 003-03 in `features/notices/notices.test.tsx`
- [x] T007 `features/notices/api.ts`, `helpers.ts` (kind texts, targets)
- [x] T008 `useUnreadCount.ts`; number in `shared/ui/NavList.tsx` and `AppShell.tsx` (S)
- [x] T009 `NoticesPage.tsx`, `EmailPreference.tsx`; route, menu entry and icon in `permissions.ts`, `routes.tsx`, `NavList.tsx` (S)

## Phase 3: Failed emails (US-004, 005)

- [x] T010 Tests AC-S2-F26-004-01 to 004-03, 005-01 to 005-03 in `features/notices/failures.test.tsx`
- [x] T011 `FailuresPage.tsx` and its queries in `features/notices/api.ts`; route and menu entry (S)

## Phase 4: Debt report and CSV (US-006, 007)

- [x] T012 Tests AC-S2-F26-006-01 to 006-04, 007-01 to 007-03 in `features/reports/debtReport.test.tsx`
- [x] T013 `features/reports/api.ts` (with `requestFile`), `DebtReportPage.tsx`; route and menu entry (S)

## Phase 5: Audit history (US-008)

- [x] T014 Tests AC-S2-F26-008-01 to 008-04 in `features/audit/audit.test.tsx`
- [x] T015 `features/audit/api.ts`, `AuditHistoryPage.tsx`; route and menu entry (S)

## Phase 6: Checks

- [ ] T016 `npm run lint`, `npm run build`, `npm run test:ci` in `frontend/`
- [ ] T017 Check each page against the backend on `main`; confirm in both languages that no bare error code shows
