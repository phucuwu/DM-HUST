# Tasks: S2-F25

Tests first, named with the AC ID. **Gate**: no code before T001 to T003. One small PR per phase. Paths are under `frontend/src/` unless written in full. **[S]** marks a file that several phases (and sibling features) touch: `api/types.ts`, `api/errors.ts`, `shared/messages.vi.ts`, `shared/messages.en.ts`, `app/routes.tsx`, `features/auth/permissions.ts`, `mocks/handlers.ts`, `mocks/accountHandlers.ts`.

## Phase 0: Approvals

- [x] T001 Frontend lead approves the spec and layouts (G4; OPEN-FE-2, FE-4 to FE-6)
- [x] T002 Frontend lead confirms the N-1 to N-11 shapes (OPEN-FE-1) ; 500 characters as in the code until A answers OPEN-FE-3
- [x] T003 Add the S2-F25 entries to `docs/traceability/registry.json` and run `trace.py validate --source-prefix backend/docs/ --strict`

## Phase 1: Foundation and the reason on student actions (US-008)

- [x] T004 Types [S], error codes [S] and their vi and en texts [S]
- [x] T005 [P] `mocks/accounts.ts`, `mocks/accountHandlers.ts` [S], registered in `mocks/handlers.ts` [S]; `mocks/profileHandlers.ts` requires the reason
- [x] T006 Test AC-S2-F25-008-02 in `features/students/students.test.tsx`; update the existing S1-F08 tests that send no reason
- [x] T007 Reason field and `expiresAt` in `features/students/api.ts` and `StudentPage.tsx`

## Phase 2: US-001 and US-002 Recovery

**Independent test**: with mock tokens, a password is reset and a temporary password is requested and confirmed; the address never keeps a token.

- [ ] T008 [P] Tests AC-S2-F25-001-01 to 001-04 in `features/recovery/forgotPassword.test.tsx`
- [ ] T009 [P] Tests AC-S2-F25-002-01 to 002-03 in `features/recovery/temporaryPassword.test.tsx`; 002-04 in `features/auth/ChangePasswordPage.test.tsx`
- [ ] T010 `features/recovery/` (api, `useLinkToken`, four pages); routes [S]
- [ ] T011 Links in `features/auth/LoginPage.tsx`; expired case in `ChangePasswordPage.tsx`

## Phase 3: US-005 and US-006 Directory and create

**Independent test**: an administrator filters the list, opens a row, creates an account and sees the password once; another role is refused.

- [ ] T012 [P] Tests AC-S2-F25-005-01 to 005-03 in `features/staffAccounts/directory.test.tsx`
- [ ] T013 [P] Tests AC-S2-F25-006-01 and 006-02 in `features/staffAccounts/create.test.tsx`
- [ ] T014 `features/staffAccounts/` api, list page, detail dialog, create and one-time password dialogs; route and menu [S]

## Phase 4: US-007 and US-008 Roles and account state

**Independent test**: roles change, deactivate, reactivate and reset from the detail dialog, including every refusal.

- [ ] T015 [P] Tests AC-S2-F25-007-01 to 007-03 in `features/staffAccounts/roles.test.tsx`
- [ ] T016 [P] Tests AC-S2-F25-008-01 and 008-03 in `features/staffAccounts/accountState.test.tsx`
- [ ] T017 `RolesDialog.tsx` and the actions of `StaffDetailDialog.tsx`

## Phase 5: US-009 and US-010 Building access

**Independent test**: a member gives a colleague a building and takes it away; the own row cannot be edited.

- [ ] T018 [P] Tests AC-S2-F25-009-01 and 009-02 in `features/buildingAccess/list.test.tsx`
- [ ] T019 [P] Tests AC-S2-F25-010-01 and 010-02 in `features/buildingAccess/change.test.tsx`
- [ ] T020 `features/buildingAccess/` api, page and dialog; route and menu [S]

## Phase 6: US-003 and US-004 Google

**Independent test**: each callback outcome shows its text; sign-in and link leave for the returned address.

- [ ] T021 [P] Tests AC-S2-F25-003-01 to 003-04 in `features/google/googleSignIn.test.tsx`
- [ ] T022 [P] Tests AC-S2-F25-004-01 to 004-04 in `features/google/googleLink.test.tsx`
- [ ] T023 `features/google/`; button in `LoginPage.tsx`; `shared/ui/UserMenu.tsx`; routes [S]

## Phase 7: Check

- [ ] T024 `npm ci`, `npm run lint`, `npm run build`, `npm run test:ci`
- [ ] T025 Walk each page against the backend on `main`; record what email and Google settings did not allow
- [ ] T026 Both languages and a phone width on every new page

**Order**: 0, 1, then 2 to 6 in any order; 4 needs 3.
