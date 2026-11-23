# Tasks: S1-F06 Frontend sign-in, account gates and app shell

**Input**: [spec.md](./spec.md), [plan.md](./plan.md)

Tests come first in each story and are named with the AC ID. `[P]` = can run in parallel.

**Gate**: no task after T003 starts before the owner approves constitution 2.1.0 and the ACs in
spec.md (G4).

## Phase 1: Setup

- [x] T001 Scaffold `frontend/` (Vite, React, TS strict, Tailwind, Vitest, MSW) and `frontend-ci`
- [x] T002 Proxy `/api` to `localhost:8080` in vite.config.ts; mock mode off in production builds
- [x] T003 Write DESIGN.md and README.md

## Phase 2: Foundation

- [ ] T004 [P] Types from the contracts (`Me`, `StudentHome`, envelopes, error codes) in src/api/types.ts, src/api/errors.ts
- [ ] T005 [P] Tests for the client: envelope, `ApiError`, CSRF fetch and header, background header, shared refresh, refresh 401 event in src/api/client.test.ts
- [ ] T006 Fetch wrapper with CSRF and refresh in src/api/csrf.ts, src/api/client.ts
- [ ] T007 [P] Contract-exact MSW handlers and fixtures (one account per role, temp password, each profile status) in src/mocks/
- [ ] T008 [P] permissions.ts, returnTo.ts, messages.ts with tests in src/features/auth/
- [ ] T009 AuthProvider and guards (`RequireAuth`, `GateRoute`, `RequireRole`) in src/features/auth/
- [ ] T010 Port the shell and shared states from the prototype; role names in UserMenu in src/shared/ui/
- [ ] T011 Routes and providers in src/app/

## Phase 3: US-S1-F06-002 Sign in (P1)

- [ ] T012 [P] Tests AC-S1-F06-002-01 to 002-07 in src/features/auth/LoginPage.test.tsx, src/features/auth/gates.test.tsx
- [ ] T013 LoginPage (ui-ux skill: wireframes first) in src/features/auth/LoginPage.tsx
- [ ] T014 ProfileStatusPage in src/features/auth/ProfileStatusPage.tsx

## Phase 4: US-S1-F06-001 Register (P1)

- [ ] T015 [P] Tests AC-S1-F06-001-01 to 001-05 in src/features/auth/RegisterPage.test.tsx
- [ ] T016 RegisterPage in src/features/auth/RegisterPage.tsx

## Phase 5: US-S1-F06-003 Change password (P2)

- [ ] T017 [P] Tests AC-S1-F06-003-01 to 003-03 in src/features/auth/ChangePasswordPage.test.tsx
- [ ] T018 ChangePasswordPage (normal and forced) in src/features/auth/ChangePasswordPage.tsx

## Phase 6: US-S1-F06-004 Shell and homes (P2)

- [ ] T019 [P] Tests AC-S1-F06-004-01 to 004-05 in src/features/home/*.test.tsx, src/shared/ui/AppShell.test.tsx
- [ ] T020 `getStudentHome` hook and StudentHomePage in src/features/home/
- [ ] T021 StaffHomePage in src/features/home/StaffHomePage.tsx

## Phase 7: US-S1-F06-005 Sign out and expiry (P3)

- [ ] T022 [P] Tests AC-S1-F06-005-01 to 005-05 in src/features/auth/session.test.tsx
- [ ] T023 Sign-out in UserMenu and the expired notice on LoginPage

## Phase 8: Polish

- [ ] T024 Check every page at 360 px and desktop; ui-ux review
- [ ] T025 Run against the real backend (`local` profile) and note any contract mismatch in spec.md
- [ ] T026 `npm run lint`, `npm run build`, `npm run test:ci`; update quickstart in README.md

## Dependencies

Setup → Foundation → stories. US-S1-F06-002 first (everything needs sign-in); the others in any
order after it.
