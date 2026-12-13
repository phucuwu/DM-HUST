# S2-F12 backend HTTP API outline (draft)

**Producer** A (identity, student and housing modules) · **Consumers** frontend · **Date** 2026-12-06 · **Status:** OUTLINE, not frozen. Slice S1 (C-01) adds **no** HTTP endpoint. Each endpoint below is designed in detail, and frozen with the frontend lead, in the slice that ships it ([plan.md](../plan.md) section 8). Nothing here is implemented.

**Common rules:**

- the existing `/api` conventions: cookie session, CSRF on unsafe methods, the `ApiResponse` and `ApiErrorResponse` envelopes;
- unknown fields are refused;
- pagination: page from 0, size 20 by default and 100 at most, whitelisted sort with `id` as tie-breaker;
- 401, then 403, then 400, then 404, then 409, and 429 for per-address limits;
- reasons are nonblank, at most 1000 code points.

## 1 Changes to agreed Sprint 1 endpoints ([DEC12] F-1)

| Endpoint | Today | Revision | Slice | ACs |
| --- | --- | --- | --- | --- |
| `POST /api/accounts/{accountId}/deactivate` | No body; AGREED (`specs/003-student-accounts/contracts/student-api.yaml`) | Required body `{"reason"}`; 400 without it | S4 | 003-01 |
| `POST /api/accounts/{accountId}/reactivate` | Same | Same | S4 | 003-01 |
| `POST /api/accounts/{accountId}/password-reset` | No body; returns `{temporaryPassword}`; AGREED (`specs/002-identity-session/contracts/identity-api.yaml`) | Required body `{"reason"}`. The response adds `expiresAt`, and the password is also emailed | S4 | 003-01, 003-02 |
| `GET/POST /api/student-profiles…` (review) | Operation `STUDENT_PROFILE_REVIEW` granted to Housing Manager | Same paths and bodies; granted to Accommodation Staff. Responses: `reviewedByRole` is the role the reviewer decided in (`HOUSING_MANAGER` for Sprint 1 reviews, `ACCOMMODATION_STAFF` after), and the history's `actorRole` gains `ACCOMMODATION_STAFF` (research R-19). Built in S8 | S8 | 009-01 |
| `POST /api/auth/login` | — | Refuses an expired temporary password with the existing invalid-credentials response | S4 | 001-04 |
| `POST /api/me/password` | — | Refuses an expired temporary password as the current password (P-01) | S4 | 001-04 |

## 2 New endpoints

| # | Method and path | Caller | Request → response | Slice | ACs |
| --- | --- | --- | --- | --- | --- |
| N-1 | `POST /api/staff-accounts` | `STAFF_ACCOUNT_CREATE` | `{fullName, email, roles[]}` → account with a one-time `temporaryPassword` and `expiresAt` (201) | S6 | 001-01 to 001-03 |
| N-2 | `PUT /api/staff-accounts/{accountId}/roles` | `STAFF_ROLE_CHANGE` | `{roles[], reason}` → account (200) | S6 | 002-01 to 002-05 |
| N-3 | `GET /api/staff-accounts` | `STAFF_DIRECTORY_READ` | `fullName`, `email`, `role` (repeatable), `status` (repeatable), paging → page | S6 | 007-01, 007-02 |
| N-4 | `POST /api/auth/temporary-password/replacement-requests` | public | `{email}` → 202 with the common body | S5 | 004-01, 004-03, 004-04, 004-06 |
| N-5 | `POST /api/auth/temporary-password/confirmations` | public | `{token}` → 202 with the common body; a new temporary password is emailed | S5 | 004-02, 004-05 |
| N-6 | `POST /api/auth/password-reset-requests` | public | `{email}` → 202 with the common body | S5 | 005-01, 005-02 |
| N-7 | `POST /api/auth/password-resets` | public | `{token, newPassword}` → 204; every session revoked | S5 | 005-03 to 005-05 |
| N-8 | `POST /api/auth/google/sign-in-requests` (public) and `POST /api/me/google-identity/link-requests` (signed in); `GET /api/me/google-identity` (link status) | public or signed in, with CSRF | → `{authorizationUrl}` (200) and the `google_binding` cookie; 409 `GOOGLE_NOT_CONFIGURED` or `GOOGLE_ALREADY_LINKED`; 429 per address for sign-in. Built in S10; POST instead of the outline's GET redirect (research R-15) | S10 | 006-01, 006-02, 006-04 |
| N-9 | `GET /api/auth/google/callback` | browser redirect from Google | `code`, `state`, `error` and the binding cookie → 302 to `${DMS_FRONTEND_BASE_URL}/google/result?outcome=linked\|signed-in\|failed[&reason=…]`, without the parameters; session cookies on sign-in. Built in S10 | S10 | 006-01 to 006-04 |
| N-10 | `GET /api/staff-building-access` | `STAFF_BUILDING_ASSIGN` | `fullName`, `email` (partial, case and accents ignored), `status` and `building` (repeatable), paging → page of `{accountId, fullName, email, status, buildings[{id, code}]}`. Built in S7 | S7 | 008-01 |
| N-11 | `PUT /api/staff-building-access/{accountId}` | `STAFF_BUILDING_ASSIGN` | `{add[], remove[], reason}` → `{accountId, buildings[{id, code}], revision, changed}` (200). 403 `SELF_ASSIGNMENT` for the caller's own account; 400 `VALIDATION_FAILED` (`reason` `REQUIRED`/`TOO_LONG`, `add` `REQUIRED` when both lists are empty, `remove` `CONFLICTING`, `add`/`remove` `REFERENCE_NOT_FOUND`); 404 unknown account; 409 `NOT_ACCOMMODATION_STAFF`. Built in S7 | S7 | 008-02 to 008-06 |
| N-12 | `GET /api/me/profile/evidence-files` (`history=true` for every version), `POST /api/me/profile/evidence-files` (multipart `slot`, `file`; 201), `POST /api/me/profile/evidence-files/{slot}/remove` (204; a POST action, because no route under `/api/me` deletes, BR-AUTH-68), `GET /api/me/profile/evidence-files/{fileId}/content` (the bytes; 404 for any file not the caller's) | Student, own profile, APPROVED | `student-api.yaml` S9 revision. Built in S9 | S9 | 010-01, 010-03 |

Paths, field names and error codes are proposals.

## 3 Version and compatibility

- **Section 1:** each item is a breaking change of an AGREED contract. It ships as a new revision of the owning YAML, together with the frontend change ([DEC12] F-1: "frontend cập nhật cùng lúc").
- **Section 2:** each new endpoint is frozen with the frontend lead before its slice merges.
- **OpenAPI:** an endpoint is documented only when implemented (`OpenApiContentIT`).

## 4 Frontend handoff (09 F-1: the frontend follows after the Sprint 2 backend)

| Slice | Change the frontend must make | Contract |
| --- | --- | --- |
| S4 | `POST /api/accounts/{accountId}/deactivate`, `/reactivate` and `/password-reset` need a JSON body `{"reason"}` (1 to 500 characters); without it the answer is 400 `VALIDATION_FAILED`, detail `reason` `REQUIRED` or `TOO_LONG` | `student-api.yaml`, `identity-api.yaml` (S4 revision) |
| S4 | The reset response adds `expiresAt` (ISO-8601, one hour after issuance); show it with the one-time password, and say the password was also emailed | `identity-api.yaml` |
| S4 | `POST /api/me/password` can answer 400 with detail `currentPassword` `EXPIRED`: offer to request a new temporary password | `identity-api.yaml` |
| S4 | Sign-in with an expired temporary password gives the usual invalid-credentials answer | — |
| S5 | New public pages: Forgot password (email form → `POST /api/auth/password-reset-requests`, always 202), `/reset-password?token=` (→ `POST /api/auth/password-resets`, 204, or 409 `LINK_UNUSABLE`, or 400), a "new temporary password" request form (→ `POST /api/auth/temporary-password/replacement-requests`, always 202) and `/temporary-password/confirm?token=` (→ `POST /api/auth/temporary-password/confirmations`, 202 or 409). All four can answer 429 with `Retry-After` | `identity-api.yaml` (S5 revision) |
| S6 | System Administrator screens: staff directory (`GET /api/staff-accounts`, filters `fullName`, `email`, repeatable `role` and `status`, paging), create staff (`POST /api/staff-accounts`, show `temporaryPassword` and `expiresAt` once) and change roles (`PUT /api/staff-accounts/{accountId}/roles` with `{roles, reason}`; `changed` false means nothing changed; 409 `LAST_ADMINISTRATOR`) | `identity-api.yaml` (S6 revision) |
| S7 | Accommodation Staff screen: a selector (`GET /api/staff-building-access`, filters `fullName`, `email`, repeatable `status` and `building`, paging) and a building editor for another member (`PUT /api/staff-building-access/{accountId}` with `{add[], remove[], reason}`). Hide the editor for the signed-in member's own row (the API answers 403 `SELF_ASSIGNMENT`). Show `NOT_ACCOMMODATION_STAFF` (409) and the 400 details | N-10, N-11 above |
| S8 | Move the profile review queue and the approve and reject actions from the Housing Manager's navigation to Accommodation Staff's; a Housing Manager now gets 403. Add `ACCOMMODATION_STAFF` to the `actorRole` type and its label (`frontend/src/api/types.ts`, `actorRoleLabel`); `reviewedByRole` can be `HOUSING_MANAGER` or `ACCOMMODATION_STAFF` | `identity-api.yaml`, `student-api.yaml` (S8 revision) |
| S9 | Student screen for supporting files: list (`GET /api/me/profile/evidence-files`, `history=true` for past versions), upload to a slot (multipart `slot` and `file`; PDF, JPEG or PNG, at most 5 MB; 400 details `slot` `INVALID`, `file` `REQUIRED`, `TOO_LARGE` or `UNSUPPORTED_TYPE`; 413 above 6 MB; 409 `EVIDENCE_QUOTA_EXCEEDED` once the account stores 20 versions or 50 MB in all), remove (`POST …/{slot}/remove`), and download (`GET …/{fileId}/content`). Only for an APPROVED profile (403 `PROFILE_NOT_APPROVED` otherwise) | `student-api.yaml` (S9 revision) |
| S10 | "Link Google" on the profile: `GET /api/me/google-identity` for the status (no unlink action exists), then `POST /api/me/google-identity/link-requests` and `window.location = authorizationUrl`. "Sign in with Google" on the sign-in page: `POST /api/auth/google/sign-in-requests`, then go to `authorizationUrl`. Hide both when `available` is false or on 409 `GOOGLE_NOT_CONFIGURED`. A new route `/google/result` reads `outcome` (`linked`, `signed-in`, `failed`) and `reason` (`REQUEST_INVALID`, `CANCELLED`, `GOOGLE_FAILED`, `ALREADY_LINKED`, `IDENTITY_IN_USE`, `NOT_LINKED`, `NOT_ELIGIBLE`). On `signed-in`, load `/api/me` as after a password sign-in. The Vite proxy must forward `/api/auth/google/callback` | `identity-api.yaml` (S10 revision) |

[DEC12]: ../../../backend/docs/reviews/sprint2/06-approval-record-s2-f12.md
