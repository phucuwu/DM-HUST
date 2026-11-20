# Sprint 1: BA decisions on the pre-flight questions

**Type:** A decision record plus proposals. First prepared 2026-11-20, **updated 2026-11-21**.

**Inputs.** Both files sit at the repository root and are untracked. Answers are quoted verbatim in Vietnamese below.

| Round | Questions answered | File |
| --- | --- | --- |
| 1 (2026-11-20) | Q-01–Q-17 from the [conflicts report §3](00-source-conflicts.md) | `ask.md` |
| 2 (2026-11-21) | BQ-01–BQ-11, the follow-ups raised by this record | `ask2.md` |

**Authority.** These answers are the latest explicit stakeholder decisions and supersede older draft text. Where an answer departs from an owner-confirmed decision or a security rule in the Auth or Room specification, it is recorded as an **accepted risk or exception** in §5, never applied silently.

**Effect on other reports.** This record supersedes §3 of [00-source-conflicts.md](00-source-conflicts.md), and §1 and §4 of [00-proposed-scope.md](00-proposed-scope.md), wherever they differ.

## 1 Round 1: Q-01 to Q-17

| Q | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- |
| Q-01 | "Có" | Remove change-password and password hashing from WBS 1.06, and "password change works" from WBS 2.03. Sign-in is Google OIDC with a DMS-issued JWT. | DEC-01 **CONFIRMED** |
| Q-02 | "Mọi tk + (a)" | Any Google account may sign in. The administrator provisions an account by email. On the user's first sign-in with a matching email, DMS binds (`iss`, `sub`). | DEC-02/03 **RESOLVED**. BQ-01 refined it (§2). |
| Q-03 | "Dùng JWT, có refresh token, có rotate refresh token, có CSRF token / Cookie HttpOnly / Có request đến các endpoint cần authenticated / Not sure … check kĩ" | Access JWT plus a rotating refresh token, both in HttpOnly cookies, with CSRF protection. Authenticated requests count as activity. CSRF, CORS and SSO research is delegated (§3). | DEC-07 **RESOLVED**. BQ-02 and BQ-03 refined it. |
| Q-04 | "Biến môi trường, trong .env ấy" | The initial System Administrator comes from environment variables (§4.5). | DEC-31 **RESOLVED** |
| Q-05 | "Seed" | Housing Manager and Accommodation Staff accounts are seeded for Sprint 1. | DEC-32 **RESOLVED**, with exception AR-3 |
| Q-06 | "Sức chứa phòng. Số giường = sức chứa của phòng. …" | No BED entity. Bed count equals the effective type capacity. | DEC-18 **RESOLVED**. BQ-11 confirmed the related rule. |
| Q-07 | "… lấy data mới nhất trong db tại thời điểm mở … nút 'Làm mới' / Allocated + CheckedIn" | The dashboard is a snapshot taken on open, with a refresh action. Reserved = Allocated + CheckedIn. | DEC-19 **RESOLVED**. BQ-07: build it in Sprint 1 (§4.7). |
| Q-08 | "Housing Manager. … 3 thuộc tính … Mã toà không trùng case insensitive, ignore toà đã bị xoá … Cho sửa …, ngừng hoạt động được / Làm luôn API …, không seed …" | Housing Manager manages buildings (code, address, floor count). Build the API; no seeding. | DEC-10 **RESOLVED**. BQ-06 refined it (§4.4). |
| Q-09 | "Đúng. … IsActive = false, thu hồi mọi token của user đó" | Archiving a student is PR-AUTH-04 deactivation and revokes all sessions (BR-AUTH-26). | DEC-14 **RESOLVED** |
| Q-10 | "Miễn là ko phải sinh viên thì được tìm kiếm. Tự đề xuất trường … nhiều cột (cẩn thận logic and or) / … cuối tuần duyệt lại doc / Tự đề xuất" | Every staff role may search, with fields and filters delegated. BR-AUTH-147–174 are still pending BA review. | DEC-15 **RESOLVED by delegation**. BQ-04 and BQ-09 refined it (§4.3). |
| Q-11 | "Ok" | PR-RT-01 and PR-RM-05 move to Sprint 2. | DEC-21 **OUT of Sprint 1** |
| Q-12 | "… để chặn đi. Lúc code thì comment #TODO …" | Block transitions to Available until a maintenance module exists. | DEC-24 **CONFIRMED** by BQ-05 (AR-2) |
| Q-13 | "Cái gì cảm giác nhạy cảm thì không cho vd lịch sử giá" | Read permissions delegated; deny anything sensitive. | DEC-34 **RESOLVED by delegation** (§4.2) |
| Q-14 | "… Sửa theo hướng nào dễ dev hơn thì sửa." | The ERD approach is delegated. The restored PNG ERDs predate Room v0.4 (CF-08, CF-17). | DEC-27 **RESOLVED by delegation** (§4.6) |
| Q-15 | "Sprint 2 làm" | Allocation, check-in and checkout move to Sprint 2. | DEC-25, DEC-36 **OUT of Sprint 1** |
| Q-16 | "Tự chốt với frontend … Not sure vụ CORS …" | The envelope DTO is agreed with the frontend. CORS follows §3.2. | DEC-12 **delegated** |
| Q-17 | "Cho phép config thông qua .env, mặc định là VN" | The business timezone is configurable, default `Asia/Ho_Chi_Minh`. | DEC-23 **RESOLVED** |

## 2 Round 2: BQ-01 to BQ-11

| BQ | Question (short) | BA answer (verbatim) | Interpretation | Status |
| --- | --- | --- | --- | --- |
| BQ-01 | Bind only when Google is authoritative for the email (Gmail or Workspace)? | "Không, sinh viên chỉ đăng nhập bằng acc google bình thường, không phân biệt account của workspace, sẽ xác minh danh tính sinh viên sau" | Any Google account may bind by email, with no Gmail or Workspace restriction. Student identity will be verified later by another means. | **DECIDED**, accepted risk AR-1. The later verification step is BQ-15. |
| BQ-02 | Background requests and silent refresh do not reset the 30-minute timer? | "Đồng ý" | As proposed | **CONFIRMED** |
| BQ-03 | Where is the frontend hosted? | "Cùng parent domain, khác subdomain. Ví dụ: backend ở api.example.com, frontend ở app.example.com" | Frontend and API share one registrable domain on different subdomains. They are the same *site* but different *origins*. | **DECIDED** (§3.2). The actual domain is open (BQ-14). |
| BQ-04 | Finance and Maintenance see only student ID, name and email? | "Đồng ý" | As proposed | **CONFIRMED** |
| BQ-05 | Re-confirm: blocking means a room in UnderMaintenance or Inactive cannot return to Available until a maintenance module exists | "Chấp nhận phương án: Nếu 'chặn' thì phòng nào đã chuyển sang UnderMaintenance hoặc Inactive trong Sprint 1 sẽ không bao giờ quay lại Available được cho đến khi có module bảo trì." | Block, knowingly | **CONFIRMED**, AR-2 |
| BQ-06a | Does "deleted" mean deactivated? | "không" | Deleting a building is a **separate** operation from deactivating it. | **DECIDED**. Its rules are BQ-12. |
| BQ-06b | Deactivate only when every room is Inactive? | "đúng" | As proposed | **CONFIRMED** |
| BQ-06c | Is reactivation allowed? | "có" | As proposed | **CONFIRMED** |
| BQ-06d | Is the address required? | "có" | As proposed | **CONFIRMED** |
| BQ-06e | Are floors numbered from 1? | "có, nhưng DB lưu là VARCHAR, không phải INT (phòng trường hợp như Tầng Hầm)" | Floors are numbered from 1, but stored as text so labels such as a basement are possible later. | **DECIDED** (§4.4). Basement rules are BQ-13. |
| BQ-07 | Capacity-only dashboard in Sprint 1, or move it to Sprint 2? | "Làm ngay tại Sprint 1" | Build the full dashboard in Sprint 1. Reserved counts are 0 until allocation exists in Sprint 2. | **DECIDED** (§4.7) |
| BQ-08 | Student reactivation (PR-AUTH-05) in Sprint 1? | *(no answer)* | — | **OPEN** (§6) |
| BQ-09 | Keep optional `gender` for Sprint 2 allocation? | "Có" | As proposed | **CONFIRMED** |
| BQ-10 | Seed staff accounts only in dev and demo? | "Xác nhận !" | As proposed | **CONFIRMED**, AR-3 |
| BQ-11 | Does the Charter §6.3.2 rule against overlapping assignments per student still apply from Sprint 2? | "Đúng !" | Yes, for the Sprint 2 allocation design | **CONFIRMED** |

## 3 Research: CSRF, CORS and Google SSO (delegated in Q-03 and Q-16)

All checks were made on 2026-11-20 and 2026-11-21 against official sources.

| # | Finding | Source |
| --- | --- | --- |
| R-1 | `onrender.com`, `vercel.app`, `netlify.app`, `pages.dev` and `github.io` are public suffixes. Every subdomain under them is a separate site. | Public Suffix List |
| R-2 | `SameSite=Lax` cookies are sent cross-site only on a top-level navigation that uses a safe method (GET). `Strict` cookies are never sent cross-site. | MDN, `Set-Cookie`, SameSite |
| R-3 | Spring keeps the OAuth2 authorization request (`state`, PKCE verifier) in the HttpSession by default (`HttpSessionOAuth2AuthorizationRequestRepository`). | Spring Security 6.5, OAuth2 Client, Authorization Grant Support |
| R-4 | Spring Security 6.5 configures CSRF for single-page apps with `CookieCsrfTokenRepository.withHttpOnlyFalse()` and a custom `SpaCsrfTokenRequestHandler`. The shorter `csrf.spa()` is not in 6.5. | Spring Security 6.5, CSRF, Single-Page Applications |
| R-5 | Google is authoritative for an email only when it ends in `@gmail.com`, or when `email_verified` is true and `hd` is set. Use `sub` as the identifier. | Google Identity, "Verify the Google ID token"; Google OpenID Connect |
| R-6 | Confidential clients can enable PKCE through `requireProofKey` or a request customizer. | Spring Security 6.5, Authorization Grant Support |
| R-7 | `CookieCsrfTokenRepository.setCookieCustomizer(Consumer<ResponseCookieBuilder>)` is available. `setCookieDomain` has been deprecated since 6.1. | Spring Security 6.5 API, `CookieCsrfTokenRepository` |
| R-8 | "Cookies do not provide isolation by port." | RFC 6265 §8.5 |

### 3.1 How cookie and CSRF settings can break SSO

1. If the cookie for the login exchange is `SameSite=Strict`, it is not sent when Google redirects back, so the login fails. Use `Lax` (R-2, R-3).
2. If the callback uses `response_mode=form_post`, it becomes a cross-site POST, which the CSRF filter rejects and which carries no Lax cookies. Keep the default GET callback.
3. A fully stateless configuration breaks the default session-based authorization request storage. Keep a short session for the login exchange only.
4. A frontend and API on different sites turn every API cookie into a third-party cookie, which some browsers block. **BQ-03 avoids this:** `app.example.com` and `api.example.com` are the same site.

### 3.2 Cookie, CSRF and CORS setup for the chosen topology (BQ-03)

- **Same site, different origins.**
  - Cookies set by `api.example.com` are first-party, and both `Lax` and `Strict` cookies are sent on `fetch` calls from `app.example.com`.
  - **CORS is still required**, because the origins differ.
- **CORS.**
  - Read an explicit allowlist from the environment (`DMS_CORS_ALLOWED_ORIGINS`, for example `https://app.example.com`).
  - Set `allowCredentials=true`.
  - Allow the methods GET, POST, PUT, PATCH, DELETE and OPTIONS.
  - Allow the headers `Content-Type`, `X-XSRF-TOKEN` and `X-Background-Request`.
  - Never use `*`.
- **CSRF cookie.**
  - JavaScript on `app.example.com` cannot read a host-only cookie set by `api.example.com`.
  - The `XSRF-TOKEN` cookie is therefore set with `Domain=<parent domain>`, taken from `DMS_COOKIE_DOMAIN`, through `setCookieCustomizer` (R-7). It stays non-HttpOnly, `Secure` and `SameSite=Lax`.
- **Local development.**
  - `localhost:5173` and `localhost:8080` are the same site.
  - Cookies are shared across ports (R-8), so no cookie domain is needed.
  - CORS lists `http://localhost:5173`.
- **Shared dev and production** both need the real parent domain, with `api.*` and `app.*` DNS records (BQ-14).
  - A bare `*.onrender.com` backend cannot share cookies with a frontend on another host (R-1).

## 4 Designs under delegated authority (current version)

These are **proposals** built on the decisions above. The BA may override any of them.

### 4.1 Session and token model (BR-AUTH-12–24, 26, 31; Q-03, BQ-01–03)

| Element | Design |
| --- | --- |
| Sign-in | The frontend sends the browser, as a top-level navigation, to `https://api.<domain>/oauth2/authorization/google`. Spring OAuth2 Login requests the scopes `openid email profile` with `state`, `nonce` and PKCE. The callback is `https://api.<domain>/login/oauth2/code/google` (query-mode GET), registered in the Google console for each environment. A short HttpSession exists only for this exchange; its cookie is `HttpOnly; Secure; SameSite=Lax` and the session is invalidated after success. On success, DMS redirects to the configured `DMS_FRONTEND_BASE_URL` only, never to a redirect target supplied in the request. |
| Account resolution | First look up the account by (`iss`, `sub`). If none is found, match the email case-insensitively against accounts with no Google identity bound yet, and **require `email_verified=true`** (BQ-01 does not distinguish Gmail from Workspace). The account must be Active and have at least one role. The binding is atomic, under a unique (`iss`, `sub`) constraint, and is audited as an identity-binding event. Never create an account (BR-AUTH-88). |
| DMS session record | A server-side row: `sid`, account, `created_at`, `last_activity_at`, `revoked_at`, reason. |
| Access JWT | Signed by DMS, valid for about 10 minutes, carrying the account id and `sid`. Cookie `access_token`: host-only, `HttpOnly; Secure; SameSite=Lax; Path=/api`. |
| Per-request check | Validate the JWT, then look up `sid`. Reject the request if the session is revoked or idle for more than 30 minutes. Otherwise update `last_activity_at` (at most once a minute), **unless** the request carries `X-Background-Request: true` (BQ-02). |
| Refresh | An opaque token, stored hashed, belonging to one session, rotated on every use. Reusing an old token revokes the session. A refresh **does not** count as activity (BQ-02). Cookie `refresh_token`: host-only, `HttpOnly; Secure; SameSite=Strict; Path=/api/auth/refresh`. |
| CSRF | `CookieCsrfTokenRepository.withHttpOnlyFalse()` with a domain customizer and `SpaCsrfTokenRequestHandler` (§3.2). The frontend sends `X-XSRF-TOKEN` on every unsafe method. |
| Logout | `POST /api/auth/logout` revokes the current session only, clears the cookies and returns 204. The Google session is left alone. |
| Deactivation and role change | Revoke every session of the account (BR-AUTH-26, 31). |
| Configuration | `DMS_JWT_SIGNING_KEY`, `DMS_FRONTEND_BASE_URL`, `DMS_CORS_ALLOWED_ORIGINS`, `DMS_COOKIE_DOMAIN`, `DMS_BUSINESS_TIMEZONE` (default `Asia/Ho_Chi_Minh`) and the Google client id and secret. Startup fails if a required secret is missing. |

### 4.2 Read permissions (Q-13)

| Data | Housing Mgr | Accommodation | Finance | Maintenance | Sys Admin | Student |
| --- | --- | --- | --- | --- | --- | --- |
| Building and room directory | ✓ | ✓ | ✓ | ✓ | — | — (own room, from Sprint 2) |
| Room-type details and current capacity | ✓ | ✓ | ✓ | — | — | — |
| Current rent of a room type | ✓ | ✓ | ✓ | — | — | — (own room, from Sprint 2) |
| Rent history and pending schedules | ✓ | — | ✓ | — | — | — |
| Capacity-version history | ✓ | — | — | — | — | — |
| Occupancy dashboard | ✓ | ✓ | — | — | — | — |
| Room, room-type and building audit log | ✓ | — | — | — | — | — |
| Account and role audit log | — | — | — | — | ✓ | — |

### 4.3 Students (Q-10, BQ-04, BQ-09)

**Fields**

- Account: login email, which per Q-02 and BQ-01 is the email of the Google account used to sign in; it is unique and compared case-insensitively. Also classification, status, and Google `iss` and `sub` (null until bound, then immutable).
- Profile: `student_id` (required, unique, immutable), `full_name` (required), `phone`, `faculty`, `academic_program`, `enrollment_status` (STUDYING, ON_LEAVE, GRADUATED or WITHDRAWN) and `gender` (optional; **confirmed**, BQ-09).
- `dob` and `address` are excluded.

**Search**

- Allowed for every staff role.
- **Finance and Maintenance** receive only `student_id`, `full_name` and email (BQ-04). Other staff roles receive the full profile.
- Filters: `studentId` (exact or prefix); `name` (contains, case- and accent-insensitive); `email` and `phone` (contains); `faculty`, `program`, `enrollmentStatus`, `gender` and account `status` (multi-value).
- Different fields combine with **AND**; several values of one field combine with **OR**.
- Pagination and sorting follow APISPEC §7.

**Edit**

- These follow Auth §10.4.
- System Administrator may change `full_name`, email, `faculty`, `academic_program`, `enrollment_status` and `gender`.
- A student may change only their own `phone`.
- `student_id` and the Google identity can never be changed.

### 4.4 Buildings and floors (Q-08, BQ-06)

| Item | Design |
| --- | --- |
| Attributes | `code`: required, unique case-insensitively among **non-deleted** buildings, both Active and Inactive. `address`: **required**. `floor_count`: a positive integer. |
| Statuses | Active or Inactive, plus a separate soft-deleted marker (BQ-06a). |
| Edit | All three attributes are editable (Housing Manager). A new code must stay unique. `floor_count` cannot drop below the highest numbered floor that has a room. |
| Deactivate | Allowed only when every room in the building is Inactive (BQ-06b). An Inactive building receives no new rooms. |
| Reactivate | Allowed (BQ-06c). The code stays reserved while the building is Inactive, so reactivation never collides. |
| Delete *(proposed, BQ-12)* | A soft delete (`deleted_at`, `deleted_by`) by Housing Manager, allowed **only if the building has never had a room**. Rooms are never deleted (BR-RM-13) and must belong to an existing building (BR-RM-02). A deleted building disappears from every list, frees its code for reuse, and cannot be restored. |
| Floors | No separately managed floor entity. A room stores its floor as **VARCHAR** (BQ-06e). In Sprint 1 the value must be an integer string from `1` to `floor_count`. Basement and other labels wait on BQ-13, and need no schema change because the column is text. The floor stays immutable on the room (BR-RM-35). |
| Audit | Every mutation records actor, time, and old and new values. |

### 4.5 Initial administrator and staff seed (Q-04, Q-05, BQ-10)

- **Initial administrator.**
  - `DMS_BOOTSTRAP_ADMIN_EMAIL` (plus an optional name) is read once at startup.
  - If bootstrap is not yet complete, DMS creates an Active Staff account with the System Administrator role, audits the action and marks bootstrap complete.
  - The Google identity binds at that person's first sign-in.
  - On later starts the variable is ignored and the attempt is audited. A second administrator is never created (BR-AUTH-85, 86).
- **Staff seed.**
  - Housing Manager and Accommodation Staff accounts are created only under the `local` and `shared-dev` profiles. Production never seeds staff (**confirmed**, BQ-10).
  - Their emails come from the environment.
  - Each seeded account is audited as created by `SEED`.

### 4.6 ERD v1 (Q-14)

ERD v1 is redrawn directly from Room v0.4, Auth v0.3 and this record, as a **Mermaid `erDiagram` in the repository**. The Liquibase migrations follow it.

It must include ROOM_ASSIGNMENT with the full status lifecycle even though allocation is Sprint 2, because two Sprint 1 features already read it:

- PR-RM-03 must refuse Inactive while capacity-reserving assignments exist (BR-RM-06);
- the dashboard counts reservations (§4.7).

The restored PNGs remain only as history.

### 4.7 Occupancy dashboard (Q-07, BQ-07)

- Built in Sprint 1. Housing Manager and Accommodation Staff may read it.
- Data is read when the dashboard is opened, and a refresh action re-reads it.
- **Per room:** building code, floor, room number, room status, room-type name and status, current capacity, *reserved* and *free*.
  - *Reserved* = Allocated + CheckedIn assignments whose period covers today, in the business timezone.
  - *Free* = capacity − reserved.
- **Per building:** totals of the same figures.
- Filters: building, room status.
- Reserved is 0 until allocation arrives in Sprint 2. Tests must still cover non-zero cases with fixture data.

## 5 Accepted risks and exceptions

| ID | Decision | Rule affected | Risk | Mitigation kept |
| --- | --- | --- | --- | --- |
| AR-1 | BQ-01: any Google account binds by email | R-5 (Google guidance) and BR-AUTH-05/42/92 ("verified" identity) | If Google is not authoritative for an address, for example a non-Gmail consumer account whose mailbox has changed hands, someone other than the student could bind first to a provisioned account. | `email_verified=true` is required; binding happens once and is audited; administrators can see binding status and time; the BA will add identity verification later (BQ-15). Recovering from a wrong binding is outside normal operations (BR-AUTH-155, 156; GAP-AUTH-08). |
| AR-2 | BQ-05: block transitions to Available | BR-RM-50, 51 | Any room moved to UnderMaintenance or Inactive in Sprint 1 stays there until the maintenance module exists. | Code marked `TODO(maintenance)`. Use disposable rooms in demos. |
| AR-3 | Q-05 and BQ-10: seed staff accounts | BR-AUTH-41 | Bypasses administrator provisioning. | Restricted to `local` and `shared-dev` profiles and audited as `SEED`. |
| AR-4 | BQ-06a: buildings can be deleted | No prior BA rule; the general no-delete posture (BR-RM-13, BR-RT-27, BR-AUTH-68) | History loss if deletion is too permissive. | Proposed: soft delete, only for buildings that never had a room (BQ-12). |

## 6 Remaining open questions for the BA

| ID | Question | Blocks |
| --- | --- | --- |
| BQ-08 | *(Not answered.)* Should student reactivation (PR-AUTH-05) be in Sprint 1? Without it, an archived student cannot be restored. | The archive feature |
| BQ-12 | Building deletion: confirm a **soft** delete, allowed **only when the building has never had a room**, with no restore. | Building API |
| BQ-13 | Floor labels beyond numbers, such as a basement: which labels are allowed ("Hầm", "B1", "Trệt"…)? Do they count toward `floor_count`? Sprint 1 accepts only `1` to `floor_count`. | Basement support (not Sprint 1) |
| BQ-14 | What is the real parent domain (for example `app.<domain>` and `api.<domain>`), and who registers and pays for it? `deployment.business.md` declares no paid resources. Shared dev on a bare `*.onrender.com` host cannot share cookies with the frontend (R-1). | Shared-dev and production sign-in |
| BQ-15 | "Sẽ xác minh danh tính sinh viên sau": when and how (for example at check-in in Sprint 2)? What happens when a binding is found to be wrong? | Closing AR-1; the exceptional recovery procedure |

## 7 Current Sprint 1 scope

| Area | Sprint 1 | Notes |
| --- | --- | --- |
| Platform foundation (F-01–F-07), including CORS, CSRF and cookie configuration | **IN** | §3.2, §4.1 |
| ERD v1 (Mermaid) and migrations, including ROOM_ASSIGNMENT | **IN** | §4.6. This is the next task. |
| Sign-in, session and logout (PR-AUTH-01, 02) | **IN** | §4.1. The real domain is BQ-14. |
| Initial administrator (PR-AUTH-07) and staff seed (dev only) | **IN** | §4.5 |
| Manual student creation (PR-AUTH-08 A); student search and edit | **IN** | §4.3 |
| Student archive = deactivation (PR-AUTH-04) | **IN** | Reactivation is BQ-08 |
| Buildings: create, edit, deactivate, reactivate, delete | **IN** | §4.4. Delete rules are BQ-12. |
| Room types (PR-RT-02, 03, 04, 05) | **IN** | — |
| Rooms (PR-RM-01, 02, 03) | **IN** | Transitions to Available are blocked (AR-2) |
| Occupancy dashboard | **IN** | §4.7 |
| Read permissions | **IN** | §4.2 |
| Rent schedule and type reassignment (PR-RT-01, PR-RM-05) | OUT, Sprint 2 | Q-11 |
| Allocation, check-in, checkout (including the BQ-11 rule) | OUT, Sprint 2 | Q-15 |
| Staff provisioning and roles (PR-AUTH-03, 06); bulk import | OUT, Sprint 2 | Q-05 |
