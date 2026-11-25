# Implementation Plan: S1-F06 Frontend sign-in, account gates and app shell

**Branch**: `feat/fe-s1-auth-shell` | **Date**: 2026-11-23 | **Spec**: [spec.md](./spec.md)

## Summary

A React client for the identity API: register, sign in, CSRF, refresh, sign out, password change,
the `Me` gates and a role-based shell with the Student and staff homes. The shell and design come
from the team's earlier prototype (DMHUST_FE); its Google sign-in and room card are not reused.

## Technical context

- **Language**: TypeScript 5.8, strict.
- **Framework**: React 19, Vite 6, React Router 7 (declarative), TanStack Query 5.
- **Styling**: Tailwind v4, tokens in `src/index.css`, rules in `DESIGN.md`.
- **Icons**: lucide-react.
- **Testing**: Vitest 3, Testing Library, jsdom, MSW 2 for the API. JUnit XML to
  `target/junit.xml`.
- **Target**: current Chrome, Edge, Firefox, Safari; phone (360 px) and desktop.
- **Backend**: same origin through the Vite proxy in development (`/api` → `localhost:8080`).

## Constitution Check

| Item | Result |
| --- | --- |
| I Provenance | PASS. Every AC cites the backend AC or decision it shows; no new BR. |
| II Diagram skepticism | N/A. No schema or diagram used. |
| III Security | PASS. Cookies only, CSRF on every unsafe request, one sign-in error message. |
| IV Modular monolith | N/A to the client. Folders follow backend modules (`auth`, `student`). |
| V Data integrity | N/A. No data stored on the client. |
| VI HTTP and contracts | PASS. Only `AGREED` operations; envelope and error codes as agreed. |
| VII Quality | PASS planned. Tests first per story. Independent review at PR. |
| VIII Scope | PASS. Out-of-scope screens listed in the spec. |
| IX Traceability | PARTIAL. S1-F06 is in the registry; test names carry AC IDs; G8 waits on OPEN-F06-2. |
| X Frontend | PASS planned. Constitution 2.1.0 approved (14-approval-record FE-07). |
| G1 | PASS (existing inventory). |
| G2, G6 | N/A. |
| G3 | PASS. `trace.py validate --strict` passes with S1-F06 (2026-11-24). |
| G4 | PASS. 30 ACs `ready` (14-approval-record FE-08); AC-S1-F06-004-08 unblocked 2026-11-25. |
| G5 | This plan, `tasks.md`, `checklists/requirements.md`; [analysis.md](./analysis.md). |
| G7 | `npm ci`, lint, build, `test:ci` in `frontend-ci`. |
| G8 | NOT TESTED (OPEN-F06-2). |
| G9 | Owner review at PR. |

## Design decisions

1. **One fetch wrapper** (`src/api/client.ts`) does: `credentials: 'include'`, JSON envelope
   unwrap, `ApiError {status, code, details}`, CSRF token fetch and header, the background header,
   and the single shared refresh on 401. Pages never call `fetch`.
2. **CSRF**: read `XSRF-TOKEN` from `document.cookie` before each unsafe request; if missing, call
   `GET /api/auth/csrf` first. On 403 `CSRF_INVALID`, fetch a new token and fail the request (the
   user retries); no silent replay of a sign-in.
3. **Refresh**: on 401 `AUTH_REQUIRED` from any call except `refresh`, `login`, `logout`, start one
   `refresh` promise shared by all callers, then repeat each request once. On refresh 401, emit a
   `session-expired` event. Across tabs the refresh runs inside a Web Lock (`navigator.locks`,
   name `dms-refresh`). The tab holding the lock writes the finish time to `localStorage` (a
   timestamp, not a credential); a tab whose request was sent before that time skips the refresh
   and only repeats its request (AC-S1-F06-005-06).
4. **Session state**: `Me` is a TanStack Query (`['me']`). `AuthProvider` derives `status`
   (`loading`, `signed-out`, `must-change-password`, `profile-gate`, `ready`) from it and listens
   for `session-expired`, `PASSWORD_CHANGE_REQUIRED` and `PROFILE_NOT_APPROVED`.
5. **Routing**: `RequireAuth` sends signed-out users to `/dang-nhap?returnTo=`. `GateRoute` sends
   gated users to `/doi-mat-khau` or `/ho-so`. `RequireRole` shows 403. Route paths are Vietnamese
   without accents.
6. **Permissions**: `src/features/auth/permissions.ts` maps each route and menu entry to roles,
   copied from the access-control matrix. Only routes that exist are listed.
7. **Staff home**: one block per role (FE-03). Counts use `size=1` and read `totalElements`; each
   block's query runs only when `Me.roles` has that role, so no call is made that would return 403.
8. **Texts**: every visible string lives in `src/shared/messages.ts`, keyed by screen, so a second
   language can be added if FE-05 ends in B.
9. **Background**: no refetch on window focus or reconnect; the start-up `Me` call passes
   `background: true` (AC-S1-F06-005-05).

## Project structure

```
frontend/src/
  api/          client.ts, errors.ts, csrf.ts, types.ts (Me, StudentHome, envelopes)
  app/          App.tsx, routes.tsx, queryClient.ts
  features/
    auth/       AuthProvider, guards, permissions, returnTo,
                LoginPage, RegisterPage, ChangePasswordPage, ProfileStatusPage
    home/       StudentHomePage, StaffHomePage, staff blocks, api.ts
  shared/       messages.ts (every visible text)
  shared/ui/    AppShell, NavList, MobileNav, UserMenu, Brand, Field, TextInput,
                LoadingState, ErrorState, StatusPage, ForbiddenPage, NotFoundPage
  mocks/        handlers.ts (contract-exact), fixtures.ts, state.ts, browser.ts, server.ts
  test/         setup.ts, renderApp.tsx
```

## Routes

| Path | Who | Page |
| --- | --- | --- |
| `/dang-nhap` | signed out | LoginPage |
| `/dang-ky` | signed out | RegisterPage |
| `/doi-mat-khau` | signed in | ChangePasswordPage |
| `/ho-so` | Student | ProfileStatusPage |
| `/` | signed in | StudentHomePage or StaffHomePage by classification |
| `*` | any | NotFoundPage |
