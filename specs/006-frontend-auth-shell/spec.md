# Feature Specification: S1-F06 Frontend sign-in, account gates and app shell

**Feature Branch**: `feat/fe-s1-auth-shell`

**Created**: 2026-11-23

**Status**: Draft. All ACs are `draft` until the owner approves them. The feature ID `S1-F06` is a
proposal and is not in `docs/traceability/registry.json` yet.

**Input**: "Start the Sprint 1 frontend: register, sign in, sign out, change password, session
expiry and the role-based home, using the agreed identity API."

**Governing documents**:

- Constitution 2.1.0 (draft), Principle X. Until it is approved this spec cannot pass G4.
- Contracts consumed (all `AGREED`):
  - `specs/002-identity-session/contracts/identity-api.yaml` (SD-06, owner and frontend lead)
  - `specs/003-student-accounts/contracts/student-api.yaml`, operation `getStudentHome` only
- Access: `backend/docs/ba/access-control-matrix.md`; DEC §4.2.

This feature adds no business rule. Each story names the backend story whose behavior it shows;
the BR wording stays in the BA files and the backend ACs stay in their own specs.

## Scope

**In**: registration form, sign-in form, CSRF handling, sign-out, own password change (normal and
forced), session expiry and refresh, the account gates in `Me`, the app shell with role-based
navigation, the Student home and a plain staff home.

**Out** (later frontend features): profile submission and review (US-S1-F02-013 screens), admin
password reset screen, student search and edit, buildings, room types, rooms, occupancy,
correction requests and change history. Google linking and forgotten-password are Sprint 2.

## User Scenarios & Testing

### US-S1-F06-001 Register a Student account (P1)

Shows US-S1-F02-010. A new student creates an account with an email and password, then signs in.

**Independent test**: register with a new email; you land on the sign-in page with a notice and
are not signed in.

##### AC-S1-F06-001-01 (positive · DECISION)

**Given** the registration page, **When** the person submits a valid email and a password of
8–64 characters, **Then** the client calls `register`, and on 201 opens the sign-in page with the
email filled in and the notice "Đã tạo tài khoản. Hãy đăng nhập." No session is opened.
(AC-S1-F02-010-01, 010-09)

##### AC-S1-F06-001-02 (negative · DECISION)

**Given** the registration form, **When** the email is empty or malformed, or the password is
shorter than 8 or longer than 64 characters, or the confirmation differs, **Then** the form shows
the error next to the field and sends nothing. (AC-S1-F02-010-03, 010-05)

##### AC-S1-F06-001-03 (negative · DECISION)

**Given** a submitted registration, **When** the response is 409 `EMAIL_ALREADY_USED`, **Then** the
email field shows "Email này đã được dùng." **When** it is 400 `VALIDATION_FAILED`, **Then** each
item in `error.details` is shown next to its field. (AC-S1-F02-010-08; DEC BQ-35)

##### AC-S1-F06-001-04 (boundary · DECISION)

**Given** a submitted registration, **When** the response is 429 `RATE_LIMITED`, **Then** the page
says to try again later, using `Retry-After` in minutes when present. (AC-S1-F02-010-11)

##### AC-S1-F06-001-05 (security · DECISION)

**Given** the registration form, **Then** it asks only for email, password and confirmation. It
never sends a classification, role, status or profile field. (AC-S1-F02-010-04)

### US-S1-F06-002 Sign in and land on the right page (P1)

Shows US-S1-F02-011 and the gates of US-S1-F02-012 and 013.

**Independent test**: sign in as a student with an approved profile, as a student without one,
as a staff member and as an account with a temporary password; each lands on its page.

##### AC-S1-F06-002-01 (security · DECISION)

**Given** no `XSRF-TOKEN` cookie, **When** the client is about to send its first POST, PUT, PATCH
or DELETE, **Then** it first calls `getCsrfToken`, then sends the request with `X-XSRF-TOKEN`
set to the cookie value. Every unsafe request carries the header, including `register` and
`login`. Every request sends cookies. (AC-S1-F02-003-07; SD-05)

##### AC-S1-F06-002-02 (positive · DECISION)

**Given** valid credentials, **When** `login` returns 200 with `Me`, **Then** the client goes to:
the change-password page if `mustChangePassword` is true; else, for a Student whose
`profileStatus` is not `APPROVED`, the profile-status page; else the page in `returnTo` if the
roles allow it; else the role's home. (AC-S1-F02-011-01, 011-07, 013-01, 013-10)

##### AC-S1-F06-002-03 (negative · DECISION)

**Given** a sign-in attempt, **When** the response is 401 `AUTH_INVALID_CREDENTIALS`, **Then** the
page shows one message, "Email hoặc mật khẩu không đúng.", for every cause (unknown email, wrong
password, locked account). The password field is cleared. (AC-S1-F02-011-02, 011-04, 011-08;
DEC BQ-27d)

##### AC-S1-F06-002-04 (negative · BR)

**Given** a sign-in attempt, **When** the response is 403 `ACCOUNT_NOT_ELIGIBLE`, **Then** the page
says the account cannot be used and to contact the dormitory office. **When** it is 403
`CSRF_INVALID`, **Then** the client gets a new token and the user may retry. (AC-S1-F02-011-03)

##### AC-S1-F06-002-05 (negative · TECHNICAL)

**Given** a sign-in attempt, **When** the network fails or the response is 5xx, **Then** the page
says the system is not reachable and to try again. Double submit sends one request.

##### AC-S1-F06-002-06 (security · TECHNICAL)

**Given** `returnTo` in the sign-in URL, **Then** it is used only if it is a path starting with a
single `/`. Any other value is ignored.

##### AC-S1-F06-002-07 (positive · DECISION)

**Given** a signed-in Student whose `profileStatus` is `NOT_SUBMITTED`, `PENDING` or `REJECTED`,
**When** any page loads, or any response is 403 `PROFILE_NOT_APPROVED`, **Then** the interface
offers only the profile-status page, change password and sign out. The profile-status page states the status in words. (AC-S1-F02-013-01;
DEC BQ-29c) *The profile form itself is a later feature; until then the page links to nothing
else.*

### US-S1-F06-003 Change password (P2)

Shows US-S1-F02-012.

**Independent test**: change your password; the old one no longer signs in. Sign in with a
temporary password; you can do nothing until you change it.

##### AC-S1-F06-003-01 (positive · DECISION)

**Given** a signed-in user on the change-password page, **When** they submit the current password
and a new one of 8–64 characters (typed twice), **Then** the client calls `changePassword`, and on
204 says "Đã đổi mật khẩu. Các thiết bị khác đã bị đăng xuất." and the user stays signed in.
(AC-S1-F02-012-01)

##### AC-S1-F06-003-02 (negative · DECISION)

**Given** a password change, **When** the response is 400, **Then** the field errors from
`error.details` are shown and nothing else changes. (AC-S1-F02-012-02, 012-03)

##### AC-S1-F06-003-03 (security · DECISION)

**Given** `Me.mustChangePassword` is true, or any response is 403 `PASSWORD_CHANGE_REQUIRED`,
**Then** the client shows only the change-password page and sign out, with a note that a
temporary password must be changed first. After a successful change it reloads `Me` and goes to
the home. (AC-S1-F02-011-07)

### US-S1-F06-004 App shell and role-based home (P2)

**Independent test**: sign in with each role; the menu shows only that role's entries and typing
another role's address shows "Không có quyền".

##### AC-S1-F06-004-01 (positive · DECISION)

**Given** a signed-in user, **Then** every page shows the full name (or the email when
`fullName` is null), the role names in Vietnamese and a sign-out action, at phone and desktop
widths. (US-S1-F02-005)

##### AC-S1-F06-004-02 (security · DECISION)

**Given** a signed-in user, **Then** the menu shows only entries for pages that this feature or an
earlier one delivered and that the access-control matrix allows for one of `Me.roles`. Opening an
address the roles do not allow shows the 403 page; an unknown address shows the 404 page.
(MATRIX; DEC §4.2)

##### AC-S1-F06-004-03 (positive · DECISION)

**Given** a Student with an approved profile, **When** the home loads, **Then** it shows the
student ID and full name from `getStudentHome`, the room state `UNASSIGNED` as "Chưa được xếp
phòng", and, when `adminChangeNotice` is present, a notice that the office changed the profile on
that date. (AC-S1-F03-006-01, 006-02, 010-01)

##### AC-S1-F06-004-04 (positive · DECISION)

**Given** a Staff account, **When** the home loads, **Then** it greets the user and lists their
roles. It shows no figures, because no agreed operation returns a staff summary. (AC-S1-F02-013-10)

##### AC-S1-F06-004-05 (negative · TECHNICAL)

**Given** any page that loads data, **When** loading, failing or empty, **Then** it shows a
skeleton, an error with "Thử lại", or an empty message; the user stays signed in.

### US-S1-F06-005 Sign out and session expiry (P3)

Shows US-S1-F02-003.

**Independent test**: sign out and press Back; nothing protected shows. Wait past the idle time;
the next action sends you to sign in with a notice.

##### AC-S1-F06-005-01 (positive · BR)

**Given** a signed-in user, **When** they sign out and `logout` returns 204 or 401, **Then** the
client clears all cached data, replaces the history entry with the sign-in page, and Back shows
no protected content. (AC-S1-F02-003-04, 003-09, 003-11)

##### AC-S1-F06-005-02 (negative · BR)

**Given** a sign-out, **When** `logout` returns 500 or the network fails, **Then** the client says
sign-out did not complete and keeps the user on the page so they can retry. (AC-S1-F02-003-10)

##### AC-S1-F06-005-03 (positive · DECISION)

**Given** a request that returns 401 `AUTH_REQUIRED`, **When** it is not itself `refresh`, `login`
or `logout`, **Then** the client calls `refresh` once (shared by all requests waiting at that
moment) and, on 204, repeats the request. (AC-S1-F02-003-05; SD-03)

##### AC-S1-F06-005-04 (negative · BR)

**Given** `refresh` returns 401, **Then** the client clears cached data and opens the sign-in page
with "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại." and `returnTo` set to the current path.
(AC-S1-F02-003-01, 003-11)

##### AC-S1-F06-005-05 (security · DECISION)

**Given** a request the user did not trigger (refetch on window focus, polling, the `Me` check on
app start), **Then** it carries `X-Background-Request: true`. (AC-S1-F02-003-02; SD-04)

##### AC-S1-F06-005-06 (concurrency · TECHNICAL)

**Given** two or more tabs of the app whose access cookie expired at the same time, **When** they
each get 401, **Then** only one `refresh` runs across all tabs; the other tabs wait for it and
repeat their request without refreshing again, and the user stays signed in. A second refresh
with the old cookie would revoke the whole session. (ERD1 §11.1 "Refresh"; AC-S1-F02-003-05)

### Edge cases

- The access token lives 10 minutes, the session 30 minutes idle: a user who is active keeps
  working through refreshes without seeing anything.
- Two tabs: signing out in one tab makes the other tab's next request go to sign-in.
- A 5xx with `INTERNAL_ERROR` or an unknown code shows a generic error, never the server text.
- Roles or account status changed by an administrator while signed in: the next request returns
  401 and AC-S1-F06-005-04 applies.
- Very long names and emails wrap; nothing is cut off at 360 px.

## Requirements

- **FR-001**: The client uses only the operations listed in Governing documents. *(Principle X)*
- **FR-002**: Credentials stay in HttpOnly cookies; the client never stores a token, password or
  credential in browser storage or a URL. *(SD-05)*
- **FR-003**: The interface is in Vietnamese. Error codes map to fixed Vietnamese messages; server
  `message` text is not shown for codes the client knows.
- **FR-004**: Hiding a menu entry is never the only control; the backend decides.
- **FR-005**: The look follows `frontend/DESIGN.md`.

## Key entities

- **Me** (`identity-api.yaml#/components/schemas/Me`): `accountId`, `email`, `classification`,
  `fullName`, `roles`, `mustChangePassword`, `profileStatus`.
- **StudentHome** (`student-api.yaml#/components/schemas/StudentHome`): `profile`, `room.state`,
  `adminChangeNotice`.

## Success criteria

- **SC-001**: Every AC above has a Vitest test named with its AC ID, and `npm run test:ci` passes.
- **SC-002**: A new student can register and reach the profile-status page in under 2 minutes.
- **SC-003**: Signed-out or expired users see 0 protected pages, including through Back.

## Open items

| ID | Item | Effect |
| --- | --- | --- |
| OPEN-F06-1 | Feature ID S1-F06 and these US/AC IDs need owner approval and a registry entry. | G3, G4 |
| OPEN-F06-2 | `trace.py` does not read frontend tests (Principle X). | G8 NOT TESTED |
| OPEN-F06-3 | The profile form and review queue are not in this feature; the profile-status page has no actions yet. | AC-S1-F06-002-07 |
| OPEN-F06-4 | No agreed operation returns data for a staff home summary. | AC-S1-F06-004-04 |

## Assumptions

- The dev server proxies `/api` to `localhost:8080`, so the browser sees one origin.
- Role names in Vietnamese: Sinh viên, Quản lý nhà ở, Nhân viên lưu trú, Nhân viên tài chính,
  Nhân viên bảo trì, Quản trị hệ thống. The owner may change the wording.
