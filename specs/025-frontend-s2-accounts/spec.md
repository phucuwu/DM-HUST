# Feature Specification: S2-F25 Frontend accounts, recovery and building access

**Feature Branch**: `docs/fe-s2-remaining-specs`

**Created**: 2026-12-31

**Status**: Approved by the frontend lead (G4 and G5), 2026-12-31, the user's message "Duyệt cả ba": the proposed defaults of the open items owned by the frontend lead apply. Items of other owners stay open until they answer; the frontend follows the code on `main` meanwhile.

**Input**: WBS 2.03 on the frontend (2.03 is "Fullstack"): password recovery by email, Google sign-in and linking, staff account administration, and building access of Accommodation Staff. The backend is S2-F12, on `main`.

**Governing documents**:

- Constitution, Principles I, VII, IX and X.
- Contract consumed: `specs/012-s2-account-administration/contracts/http-api.md` (N-1 to N-11 and section 4) and `specs/002-identity-session/contracts/identity-api.yaml`; `specs/003-student-accounts/contracts/student-api.yaml` (deactivate, reactivate); `GET /api/buildings` of `specs/004-housing/contracts/housing-api.md`. The new routes are not marked AGREED yet (OPEN-FE-1).
- Each route, field and code below was compared with the controllers and DTOs of `identity` and `housing`; differences are in [analysis.md](./analysis.md).
- Depends on S1-F06 (client, session, shell), S1-F07 and S1-F08 (account and student pages) and S1-F11 (languages).

No new business rule. Each story names the backend story it shows.

## Scope

**In**: forgot and reset password; new temporary password by email; Google sign-in and linking; staff accounts (list, details, create, roles, deactivate, reactivate, reset); the required reason on the existing student actions; building access.

**Out**:

- unlinking Google: there is no route and `| BR-AUTH-179 |` forbids it;
- account import (named in the 2.03 plan row, no route);
- building access for anyone but Accommodation Staff; supporting files (S2-F12 US-010, already built in S2-F18); rate limits and audit screens.

## Access

| Page (working name) | Route | Who | Operation |
| --- | --- | --- | --- |
| "Quên mật khẩu", "Xin mật khẩu tạm mới" | new public pages | anyone | public routes |
| Reset, confirm and Google result | `/reset-password`, `/temporary-password/confirm`, `/google/result` (fixed by the backend) | anyone | public routes |
| "Liên kết Google" | new page | any signed-in account without a gate | own identity |
| "Tài khoản cán bộ" | new page | System Administrator | `STAFF_ACCOUNT_CREATE`, `STAFF_ROLE_CHANGE`, `STAFF_DIRECTORY_READ`, `ACCOUNT_DEACTIVATE`, `ACCOUNT_REACTIVATE`, `PASSWORD_RESET` |
| "Phân công tòa nhà" | new page | Accommodation Staff | `STAFF_BUILDING_ASSIGN` |

The backend enforces every permission; hiding a menu entry is a convenience only.

## User Scenarios & Testing

### US-S2-F25-001 Recover a forgotten password (P1)

**Persona**: Account owner. Shows US-S2-F12-005. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 5.16 Confirmed self-service Forgot password scope` · [ACC] `### 5.18 Confirmed reset-link lifecycle` · [ACC] `### 5.19 Confirmed sessions after successful self-service reset` · [ACC] `### 5.20 Confirmed recovery eligibility and public response` · [AUTH] `| BR-AUTH-187 |`

##### AC-S2-F25-001-01 (positive)

**Given** a signed-out visitor on "Đăng nhập", **When** they choose "Quên mật khẩu?", enter an email and send, **Then** `POST /api/auth/password-reset-requests` `{email}` is sent and, on 202, the page shows one fixed message: if the account can use this, an email is on its way. The old text that says to contact the dormitory office is gone.

##### AC-S2-F25-001-02 (negative)

**Given** the request form, **When** the email is blank or not an email address, **Then** the error shows at the field and nothing is sent. Every email that is sent gets the same 202 message, so the page never says whether an account exists. On 429 `RATE_LIMITED` the page says to try again later, with the seconds of `Retry-After` when present.

##### AC-S2-F25-001-03 (positive)

**Given** a link `/reset-password?token=…`, **When** the page opens and the user enters a new password twice and confirms, **Then** the token is removed from the address at once and kept only in memory, `POST /api/auth/password-resets` `{token, newPassword}` is sent, and on 204 the page says the password was changed and that every device was signed out, with a link to "Đăng nhập". Any signed-in state held by this browser is dropped.

##### AC-S2-F25-001-04 (negative)

**Given** the reset page, **When** there is no token, or the answer is 409 `LINK_UNUSABLE`, **Then** the page says the link can no longer be used and links to "Quên mật khẩu". A password outside 8 to 64 characters or a mismatch is refused before sending; 400 `VALIDATION_FAILED` on `newPassword` (`TOO_SHORT`, `TOO_LONG`, `COMMON`) shows at the field and the same token can be sent again. The token is never written to storage or logs.

### US-S2-F25-002 Get a new temporary password by email (P2)

**Persona**: Account owner with a temporary password. Shows US-S2-F12-004. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.5 Request a replacement temporary-password email` · [ACC] `### 5.4 Confirmed temporary-password expiry` · [ACC] `### 5.5 Confirmed reissue after email failure or expiry, 24/11/2026` · [ACC] `| ACC-Q05 |` · [AUTH] `| BR-AUTH-193 |`

##### AC-S2-F25-002-01 (positive)

**Given** a signed-out visitor on "Xin mật khẩu tạm mới", **When** they enter an email and send, **Then** `POST /api/auth/temporary-password/replacement-requests` `{email}` is sent and, on 202, the page shows the same fixed message for every email.

##### AC-S2-F25-002-02 (positive)

**Given** a link `/temporary-password/confirm?token=…`, **When** the page opens, **Then** the token is removed from the address and nothing is sent yet. **When** the user presses "Xác nhận", `POST /api/auth/temporary-password/confirmations` `{token}` is sent and, on 202, the page says that a new temporary password was emailed, with a link to "Đăng nhập".

##### AC-S2-F25-002-03 (negative)

**Given** either page, **When** there is no token, the answer is 409 `LINK_UNUSABLE`, or 429 `RATE_LIMITED`, **Then** the page shows the matching message: an unusable link offers a new request; a rate limit says to try again later. An invalid email is refused before sending.

##### AC-S2-F25-002-04 (negative)

**Given** a user on "Đổi mật khẩu" whose temporary password has expired, **When** `POST /api/me/password` answers 400 with `currentPassword` `EXPIRED`, **Then** the field says the temporary password has expired, not that it is wrong, and links to "Xin mật khẩu tạm mới".

### US-S2-F25-003 Sign in with Google (P3)

**Persona**: Account owner with a linked Google identity. Shows US-S2-F12-006. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.4 Link personal Google identity` · [ACC] `Do not match accounts by email.` · [AUTH] `| BR-AUTH-76 |` · [AUTH] `| BR-AUTH-180 |`

##### AC-S2-F25-003-01 (positive)

**Given** a signed-out visitor on "Đăng nhập", **When** they press "Đăng nhập bằng Google", **Then** `POST /api/auth/google/sign-in-requests` is sent once and the browser goes to the returned `authorizationUrl`.

##### AC-S2-F25-003-02 (positive)

**Given** the browser comes back to `/google/result?outcome=signed-in`, **When** the page loads, **Then** the session is read with `GET /api/me` as after a password sign-in and the user lands on the page their gate or role gives. Without a session the page says that sign-in failed.

##### AC-S2-F25-003-03 (negative)

**Given** the browser comes back with `outcome=failed`, **When** the `reason` is `NOT_LINKED`, `NOT_ELIGIBLE`, `CANCELLED`, `GOOGLE_FAILED`, `REQUEST_INVALID` or anything else, **Then** a fixed text for that reason (a general one for an unknown value) shows with a way back to "Đăng nhập", nothing from the address is printed, the parameters are removed, and no session is assumed.

##### AC-S2-F25-003-04 (negative)

**Given** the sign-in request is refused, **When** the answer is 409 `GOOGLE_NOT_CONFIGURED` or 429 `RATE_LIMITED`, **Then** for the first the button is hidden and a notice says Google sign-in is not available; for the second the page says to try again later. Password sign-in keeps working.

### US-S2-F25-004 Link my Google account (P3)

**Persona**: Signed-in account owner. Shows US-S2-F12-006. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.4 Link personal Google identity` · [AUTH] `| BR-AUTH-177 |` · [AUTH] `| BR-AUTH-178 |` · [AUTH] `| BR-AUTH-179 |`

##### AC-S2-F25-004-01 (positive)

**Given** a signed-in user without a gate, not yet linked, with `available` true, **When** they open "Liên kết Google" and press "Liên kết", **Then** `GET /api/me/google-identity` gave the status, `POST /api/me/google-identity/link-requests` is sent and the browser goes to the returned `authorizationUrl`.

##### AC-S2-F25-004-02 (positive)

**Given** the browser comes back to `/google/result?outcome=linked`, **When** the page loads, **Then** it says the Google account is linked, links back to "Liên kết Google", and the status is read again.

##### AC-S2-F25-004-03 (negative)

**Given** a link that cannot be made, **When** the callback reason is `ALREADY_LINKED` or `IDENTITY_IN_USE`, or the link request answers 409 `GOOGLE_ALREADY_LINKED` or `GOOGLE_NOT_CONFIGURED`, **Then** the matching text shows and the status is read again; nothing else changes.

##### AC-S2-F25-004-04 (negative)

**Given** an account that is linked, or `available` false, **When** the card is shown, **Then** a linked account shows the link time and offers no unlink and no second link; with `available` false and no link, no button shows and the page says Google is not available.

### US-S2-F25-005 Find staff accounts (P1)

**Persona**: System Administrator. Shows US-S2-F12-007. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.6 Browse and filter the staff administration directory` · [ACC] `### 5.11 Confirmed directory filter behavior` · [MATRIX] `| Browse the staff administration directory |`

##### AC-S2-F25-005-01 (positive)

**Given** a System Administrator on "Tài khoản cán bộ", **When** the page loads or filters change, **Then** `GET /api/staff-accounts` is called with `fullName`, `email`, `role`, `status`, `page` and `size`, and the table shows name, email, roles and status, with the total and paging. The filters and page are kept in the address. Loading, empty and error states exist.

##### AC-S2-F25-005-02 (negative)

**Given** a signed-in user without the System Administrator role, **When** they look at the menu or open the address, **Then** there is no menu entry, the page shows the forbidden state and no staff account request is made.

##### AC-S2-F25-005-03 (positive)

**Given** a row of the list, **When** the administrator opens it, **Then** a detail panel shows that row's name, email, roles and status, with the actions allowed for it. It closes back to the same filtered page.

### US-S2-F25-006 Create a staff account (P1)

**Persona**: System Administrator. Shows US-S2-F12-001. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.1 Create staff account` · [ACC] `### 5.2 Confirmed initial-password delivery` · [AUTH] `| BR-AUTH-41 |` · [AUTH] `| BR-AUTH-202 |` · [AUTH] `| BR-AUTH-204 |` · [MATRIX] `| Create/administer staff accounts and assign staff roles |`

##### AC-S2-F25-006-01 (positive)

**Given** the create form with a full name, an email and at least one staff role, **When** the administrator sends it, **Then** `POST /api/staff-accounts` `{fullName, email, roles}` is sent and, on 201, `temporaryPassword` and `expiresAt` show once, with the note that it was also emailed. After closing, the password is in no state, cache, storage or address, and the list is read again.

##### AC-S2-F25-006-02 (negative)

**Given** the create form, **When** a field is missing or too long, no role is chosen, or the answer is 400 `VALIDATION_FAILED` or 409 `EMAIL_ALREADY_USED`, **Then** the error shows at the field (the email field for `EMAIL_ALREADY_USED`), the typed values stay and no password shows. The Student role is not offered.

### US-S2-F25-007 Change the roles of a staff account (P1)

**Persona**: System Administrator. Shows US-S2-F12-002. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.2 Assign or revoke staff roles` · [ACC] `### 5.6 Confirmed mandatory administrator reasons` · [AUTH] `| BR-AUTH-31 |` · [AUTH] `| BR-AUTH-65 |` · [AUTH] `| BR-AUTH-66 |`

##### AC-S2-F25-007-01 (positive)

**Given** the detail panel of a staff account, **When** the administrator picks a new set of roles, gives a reason (1 to 500 characters) and confirms, **Then** `PUT /api/staff-accounts/{accountId}/roles` `{roles, reason}` is sent; on 200 with `changed` true the panel and list show the new roles and a note says the account must sign in again.

##### AC-S2-F25-007-02 (negative)

**Given** the role form, **When** no role or no reason is given, or the answer is `changed` false, 409 `LAST_ADMINISTRATOR`, 400 with `accountId` `NOT_STAFF`, or 404 `NOT_FOUND`, **Then** missing input is refused before sending; `changed` false says nothing changed; each refusal shows its own text and the list is read again.

##### AC-S2-F25-007-03 (positive)

**Given** an administrator changing their own roles, **When** the change succeeds and their session is ended by the server, **Then** the app returns to "Đăng nhập" through the usual expired-session handling, with no retry of the change.

### US-S2-F25-008 Deactivate, reactivate and reset with a reason (P1)

**Persona**: System Administrator. Shows US-S2-F12-003. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.3 Deactivate, reactivate or reset credentials` · [ACC] `### 5.3 Confirmed reset-password delivery` · [ACC] `### 5.6 Confirmed mandatory administrator reasons` · [AUTH] `| BR-AUTH-192 |`

##### AC-S2-F25-008-01 (positive)

**Given** the detail panel of a staff account, **When** the administrator deactivates or reactivates it with a reason, **Then** `POST /api/accounts/{accountId}/deactivate` or `/reactivate` `{reason}` is sent, the status updates, and `changed` false says it already was in that state.

##### AC-S2-F25-008-02 (positive)

**Given** a student page "Sinh viên" opened by a System Administrator, **When** they archive, reactivate or reset the password, **Then** the dialog requires a reason and each call sends `{reason}`; a reset (also offered on a staff account) calls `POST /api/accounts/{accountId}/password-reset`, shows `temporaryPassword` and `expiresAt` once and says it was also emailed.

##### AC-S2-F25-008-03 (negative)

**Given** any of these dialogs, **When** the reason is blank or over 500 characters, or the answer is 409 `LAST_ADMINISTRATOR`, 404 `NOT_FOUND` or 403 `FORBIDDEN`, **Then** a bad reason is refused before sending; a refusal shows its text and the account is read again. Reset is never offered for one's own account.

### US-S2-F25-009 See who works in which building (P1)

**Persona**: Accommodation Staff. Shows US-S2-F12-008. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 2.7 Assign or remove Accommodation Staff building access` · [ACC] `### 5.15 Confirmed building-assignment screen` · [ACC] `### 5.23 Adopted facilities/accommodation split` · [MATRIX] `| Assign/remove another Accommodation Staff member's building access |`

##### AC-S2-F25-009-01 (positive)

**Given** an Accommodation Staff member on "Phân công tòa nhà", **When** the page loads or filters change, **Then** `GET /api/staff-building-access` is called with `fullName`, `email`, `status`, `building`, `page` and `size`, and each row shows name, email, status and building codes, with paging and loading, empty and error states.

##### AC-S2-F25-009-02 (negative)

**Given** a user without the Accommodation Staff role, Housing Manager and System Administrator included, **When** they look at the menu or open the address, **Then** there is no menu entry, the page shows the forbidden state and no request is made. The signed-in member's own row offers no edit.

### US-S2-F25-010 Change another member's buildings (P1)

**Persona**: Accommodation Staff. Shows US-S2-F12-008. WBS 2.03.

**Sources**: [CSV] `2,2.03,` · [ACC] `### 5.13 Confirmed building-change reasons and immediate effect` · [ACC] `### 5.24 Building assignments for other staff only`

##### AC-S2-F25-010-01 (positive)

**Given** another member's row, **When** the signed-in member ticks or clears buildings, gives a reason and confirms, **Then** `PUT /api/staff-building-access/{accountId}` `{add, remove, reason}` is sent with only the differences; on 200 the row shows the new codes and `changed` false says nothing changed.

##### AC-S2-F25-010-02 (negative)

**Given** the building dialog, **When** nothing differs or the reason is blank or too long, or the answer is 403 `SELF_ASSIGNMENT`, 409 `NOT_ACCOMMODATION_STAFF`, 404 `NOT_FOUND` or 400 `VALIDATION_FAILED` (`add` or `remove` `REFERENCE_NOT_FOUND`), **Then** nothing is sent for the first two; each refusal shows its own text and the list and buildings are read again.

Source keys: [CSV] = `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`; [ACC] = `backend/docs/ba/Business Process Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md`; [AUTH] = `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`; [MATRIX] = `backend/docs/ba/access-control-matrix.md`.

## Requirements

- **FR-001** Public recovery pages show one fixed acknowledgement and never tell whether an account exists.
- **FR-002** Tokens and passwords are held in memory only: never in storage, query cache, logs, or an address after first use.
- **FR-003** Only the routes named above are called, through the shared client, with CSRF on unsafe methods.
- **FR-004** All texts exist in Vietnamese and English; server messages are not shown.
- **FR-005** Commands are never retried by themselves; a submit button is disabled while its request runs.

## Success Criteria

- **SC-001** Every AC has one passing Vitest test named with its ID.
- **SC-002** A person who forgot the password gets back in using only the sign-in page and the email.
- **SC-003** An administrator creates, re-roles and deactivates a staff account without any API tool.
- **SC-004** An Accommodation Staff member gives a colleague a building without any API tool.

## Edge cases

- A signed-in user opens an email link: the page works and, after a reset, the browser is signed out.
- Reloading a link page after the token was removed shows "open the link in the email again".
- A lost answer to a create: the list is read again; nothing is resent automatically.

## Assumptions

- The backend setting `DMS_FRONTEND_BASE_URL` points to this app, and the web host serves the app for `/reset-password`, `/temporary-password/confirm` and `/google/result`.
- Real email and real Google need the settings of S2-F12 OPEN-02 and OPEN-11; without them these flows are checked with mocks only.
- The dev proxy for `/api` already covers the Google callback.

## Open items

| ID | Item | Proposed default | Owner |
| --- | --- | --- | --- |
| OPEN-FE-1 | The contract of N-1 to N-11 is an outline "not frozen"; `identity-api.yaml` marks these routes as slice revisions or PROPOSED, not AGREED. Principle X needs AGREED. `staff-building-access` is in no YAML. | Confirm the shapes as built on `main` before code | Frontend lead |
| OPEN-FE-2 | No route reads one staff account. | Details in a panel fed by the list row; no address of its own | Frontend lead |
| OPEN-FE-3 | Reason length: the common rule of `http-api.md` says 1000, its section 4, the YAML and the code say 500. | 500 | A |
| OPEN-FE-4 | A signed-out page cannot ask whether Google is available. | Show the button; hide it after `GOOGLE_NOT_CONFIGURED` | Frontend lead |
| OPEN-FE-5 | The handoff says "Link Google on the profile", but staff have no profile page. | One page "Liên kết Google" for every role, in the user menu | Frontend lead |
| OPEN-FE-6 | Page layouts in [plan.md](./plan.md). | As proposed there | Frontend lead |
