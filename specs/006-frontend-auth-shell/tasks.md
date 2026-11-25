# Tasks: S1-F06 Frontend sign-in, account gates and app shell

**Input**: [spec.md](./spec.md), [plan.md](./plan.md)

Tests come first in each story and fail before the code exists. Each test name starts with its
AC ID (Principle X). `[P]` = different files, no open dependency.

**Gate**: Phase 2 and later start only after T004–T007 are done (G3, G4, G5).

## Phase 1: Setup

- [x] T001 Scaffold `frontend/` (Vite, React, TS strict, Tailwind, Vitest, MSW) and `.github/workflows/frontend-ci.yml`
- [x] T002 Proxy `/api` to `localhost:8080` in frontend/vite.config.ts; mocks never start in a production build (frontend/src/main.tsx)
- [x] T003 Write frontend/DESIGN.md and frontend/README.md

## Phase 0: Approvals (blocks everything below)

- [x] T004 Record the PO answers FE-01 to FE-07 verbatim in backend/docs/reviews/sprint1/14-approval-record.md
- [x] T004a Record the PO answer to FE-08 (S1-F06 ACs) in the same file
- [x] T005 Add feature S1-F06, US-S1-F06-001 to 005 and their 30 ACs (status `ready`, or `blocked` for AC-S1-F06-004-08; `approval_ref` from T004a) to docs/traceability/registry.json; run `trace.py validate --source-prefix backend/docs/`
- [x] T006 Set constitution 2.1.0 to approved (FE-07)
- [x] T006a Set spec.md status to Approved after FE-08
- [x] T007 Run `/speckit-analyze` and save the report as specs/006-frontend-auth-shell/analysis.md; fix any CRITICAL finding before Phase 2

## Phase 2: Foundation

- [x] T008 [P] Types from the contracts (`Me`, `StudentHome`, `Role`, envelopes, paginated page, `error.details`, the occupancy `Building` totals) in frontend/src/api/types.ts and error codes in frontend/src/api/errors.ts
- [x] T009 [P] Client tests in frontend/src/api/client.test.ts: envelope unwrap and `ApiError`; AC-S1-F06-002-01 (CSRF fetch, header on every unsafe method, cookies sent); AC-S1-F06-002-04 (`CSRF_INVALID` gets a new token); AC-S1-F06-005-03 (one shared refresh, request repeated once; never for refresh, login, logout); AC-S1-F06-005-04 (refresh 401 emits session-expired); AC-S1-F06-005-05 (background header); AC-S1-F06-005-06 (one refresh across tabs, with a fake `navigator.locks`); FR-002 (after sign-in and sign-out, browser storage holds nothing but the refresh timestamp)
- [x] T010 Fetch wrapper in frontend/src/api/csrf.ts and frontend/src/api/client.ts until T009 passes
- [x] T011 [P] Contract-exact MSW handlers for the operations listed in the spec (identity, `getStudentHome`, `listCorrectionRequests`, `readOccupancy`), fixtures (Student per profile status, approved Student with and without `adminChangeNotice`, one account per staff role, temporary-password account) and a scenario switch, in frontend/src/mocks/handlers.ts, fixtures.ts, state.ts
- [x] T012 [P] frontend/src/features/auth/permissions.ts (routes and menu from the access-control matrix, existing routes only), returnTo.ts (AC-S1-F06-002-06), with tests in the same folder; frontend/src/shared/messages.ts (one Vietnamese text per error code, role names, every screen text; FR-003)
- [x] T013 AuthProvider (`Me` query, status, listeners for session-expired, `PASSWORD_CHANGE_REQUIRED`, `PROFILE_NOT_APPROVED`) and guards `RequireAuth`, `GateRoute`, `RequireRole` in frontend/src/features/auth/
- [x] T014 Port AppShell, NavList, MobileNav, UserMenu, Brand, Field, LoadingState, ErrorState, StatusPage, ForbiddenPage, NotFoundPage from the prototype into frontend/src/shared/ui/ (not GoogleLogo); add TextInput. Every visible text goes in frontend/src/shared/messages.ts (FR-003)
- [x] T015 QueryClient (no refetch on focus or reconnect, so only the start-up `Me` call is a background request), providers and the route table from plan.md in frontend/src/app/queryClient.ts, App.tsx, routes.tsx; frontend/src/test/renderApp.tsx
- [x] T016 Page layouts: reuse the layouts the user chose for the prototype (DMHUST_FE: centered sign-in card, sidebar shell, one-column student home, card per staff area); recorded in frontend/DESIGN.md. No new wireframe round, at the user's request to only stop for approvals (2026-11-24)

**Checkpoint**: app starts with mocks; guards work with empty pages.

## Phase 3: US-S1-F06-002 Sign in (P1)

- [x] T017 [P] Tests AC-S1-F06-002-02, 002-03, 002-04 (ACCOUNT_NOT_ELIGIBLE text), 002-05, 002-08 in frontend/src/features/auth/LoginPage.test.tsx
- [x] T018 [P] Test AC-S1-F06-002-07 (gate on `profileStatus` and on 403 `PROFILE_NOT_APPROVED`) in frontend/src/features/auth/gates.test.tsx
- [x] T019 LoginPage in frontend/src/features/auth/LoginPage.tsx
- [x] T020 ProfileStatusPage in frontend/src/features/auth/ProfileStatusPage.tsx

## Phase 4: US-S1-F06-001 Register (P1)

- [x] T021 [P] Tests AC-S1-F06-001-01 to 001-05 in frontend/src/features/auth/RegisterPage.test.tsx (001-01 also checks the email and notice on LoginPage)
- [x] T022 RegisterPage in frontend/src/features/auth/RegisterPage.tsx; LoginPage reads the email and notice from router state

## Phase 5: US-S1-F06-003 Change password (P2)

- [x] T023 [P] Tests AC-S1-F06-003-01 to 003-03 in frontend/src/features/auth/ChangePasswordPage.test.tsx
- [x] T024 ChangePasswordPage (normal and forced) in frontend/src/features/auth/ChangePasswordPage.tsx

## Phase 6: US-S1-F06-004 Shell and homes (P2)

- [x] T025 [P] Tests AC-S1-F06-004-01 and 004-02 in frontend/src/shared/ui/AppShell.test.tsx
- [x] T026 [P] Tests AC-S1-F06-004-03 and 004-05 in frontend/src/features/home/StudentHomePage.test.tsx; AC-S1-F06-004-04, 004-06, 004-07, 004-08 in frontend/src/features/home/StaffHomePage.test.tsx
- [x] T027 `useStudentHome` in frontend/src/features/home/api.ts and StudentHomePage.tsx
- [x] T028 StaffHomePage with the role blocks (pending profiles, open correction requests, occupancy totals) in frontend/src/features/home/StaffHomePage.tsx and its hooks in frontend/src/features/home/api.ts; occupancy block added 2026-11-25 after OPEN-F06-5 closed

## Phase 7: US-S1-F06-005 Sign out and expiry (P3)

- [x] T029 [P] Tests AC-S1-F06-005-01, 005-02 and the expired notice of 005-04 in frontend/src/features/auth/signOut.test.tsx
- [x] T030 Sign-out in frontend/src/shared/ui/UserMenu.tsx; expired notice on LoginPage

## Phase 8: Polish

- [x] T031 [P] Check pages at 360 px and desktop in the browser with mocks (sign-in, forced password change, staff home); the user-menu button got an accessible name
- [ ] T032 **Open**: no Docker or PostgreSQL on the FE machine, so not run yet. Run against the real backend (`local` profile, dev seed) through every story, including two tabs past the 10-minute access lifetime; write any contract mismatch into spec.md as OPEN, never patch around it
- [x] T033 `npm run lint`, `npm run build`, `npm run test:ci` from a clean `npm ci`; check every AC ID appears in target/junit.xml
- [x] T034 Update frontend/README.md with mock scenarios and the backend run steps

## Dependencies

- Phase 1 → Phase 0 → Phase 2 → stories.
- T009 before T010; T008 before T011, T012; T010 and T012 before T013; T013 and T014 before T015.
- T016 before every page task (T019, T020, T022, T024, T027, T028).
- US-S1-F06-002 first; the other stories in any order after it.

## AC coverage

| AC | Task |
| --- | --- |
| 001-01 to 001-05 | T021 |
| 002-01, 002-04 (new token) | T009 |
| 002-02, 002-03, 002-04 (message), 002-05 | T017 |
| 002-06 | T012 |
| 002-08 | T017 |
| 002-07 | T018 |
| 003-01 to 003-03 | T023 |
| 004-01, 004-02 | T025 |
| 004-03 to 004-08 | T026 |
| 005-01, 005-02 | T029 |
| 005-03, 005-05, 005-06 | T009 |
| 005-04 | T009 (event), T029 (notice) |
