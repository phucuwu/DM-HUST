# Sprint 1: BA answers to the pre-flight questions

**Type:** A decision record plus proposals. Prepared 2026-11-20.

**Input:** the BA's answers to Q-01–Q-17 from the [conflicts report §3](00-source-conflicts.md), supplied by the user in `ask.md` at the repository root (untracked). The answers are quoted verbatim in Vietnamese below.

**Authority:** these answers are the latest explicit stakeholder decisions, so they supersede older draft text. Where an answer conflicts with an owner-confirmed decision or a security rule in the Auth or Room specifications, this record **flags** the conflict instead of silently overriding the rule (§4).

**Effect on other reports:** this record supersedes §3 of [00-source-conflicts.md](00-source-conflicts.md) and §1 and §4 of [00-proposed-scope.md](00-proposed-scope.md) wherever they differ.

## 1 Decisions

| Q | BA answer (verbatim) | Interpretation | Updated status |
| --- | --- | --- | --- |
| Q-01 | "Có" | Remove change-password and password hashing from WBS 1.06, and "password change works" from WBS 2.03. Sign-in uses Google OIDC, and DMS issues its own JWT. | DEC-01 **CONFIRMED** |
| Q-02 | "Mọi tk + (a)" | Any Google account may sign in. An administrator provisions a user by email. On the user's first sign-in with a verified matching email, DMS binds (`iss`, `sub`), and `sub` is the key from then on. | DEC-02, DEC-03 **RESOLVED**. One safeguard needs confirmation (§4, BQ-01). |
| Q-03 | "Dùng JWT, có refresh token, có rotate refresh token, có CSRF token / Cookie HttpOnly / Có request đến các endpoint cần authenticated / Not sure … có 1 số policy CSRF có thể chặn tính năng SSO, check kĩ" | Access JWT and a rotating refresh token, both in HttpOnly cookies, with CSRF tokens. "Meaningful activity" means any authenticated request. CSRF, CORS and SSO interaction is delegated for research (§2). | DEC-07 **RESOLVED** (mechanism). The design is in §3.1. BQ-02 and BQ-03 remain open. |
| Q-04 | "Biến môi trường, trong .env ấy" | Bootstrap the initial System Administrator from environment variables, once (§3.5). | DEC-31 **RESOLVED** |
| Q-05 | "Seed" | Housing Manager and Accommodation Staff accounts for Sprint 1 are seeded. PR-AUTH-03 and 06 stay in Sprint 2. | DEC-32 **RESOLVED**. This conflicts with BR-AUTH-41 (BQ-10). |
| Q-06 | "Sức chứa phòng. Số giường = sức chứa của phòng. … phòng có 4 giường thì nhận tối đa 4 sinh viên" | No BED entity. Bed count equals the room's effective type capacity. The backlog AC is read as the capacity limit (BR-RM-01). | DEC-18 **RESOLVED** (no BED). DEC-20 reinterpreted; see BQ-11. |
| Q-07 | "User mở dashboard -> lấy data mới nhất trong db … nút 'Làm mới' / Allocated + CheckedIn" | A snapshot taken when the dashboard is opened, with a refresh action. Reserved = Allocated + CheckedIn assignments whose period covers now. Free = capacity − reserved. | DEC-19 metric **RESOLVED**. BQ-07 covers Sprint 1 data. |
| Q-08 | "Housing Manager. … 3 thuộc tính … Mã toà không trùng case insensitive, ignore toà đã bị xoá … Cho sửa 3 thuộc tính trên, ngừng hoạt động được / Làm luôn API phần này, không seed. Nếu thấy vẫn thiếu thông tin … báo lại để làm thêm BSP" | Housing Manager manages buildings with three attributes: code, address and number of floors. The code is unique case-insensitively, ignoring removed buildings. All three are editable. Buildings can be deactivated. Build the API; no seeding. | DEC-10 **RESOLVED** with gaps. A proposed model is in §3.4; the remaining gaps are BQ-06. |
| Q-09 | "Đúng. … IsActive = false, thu hồi mọi token của user đó" | Archiving a student is PR-AUTH-04 deactivation, which revokes every session and token (BR-AUTH-26). | DEC-14 **RESOLVED**. PR-AUTH-04 for students moves into Sprint 1. |
| Q-10 | "Miễn là ko phải sinh viên thì được tìm kiếm. Tự đề xuất trường, lọc trên tất cả các trường, … nhiều cột (cẩn thận logic and or) / [BR-AUTH-147–174] để cuối tuần duyệt lại doc / [attributes] Tự đề xuất" | Every non-student role may search students. Fields and filters are delegated to development. The texts of BR-AUTH-147–174 are pending BA review. | DEC-15 **RESOLVED by delegation** (§3.3). This conflicts with Auth §10.4 (BQ-04). |
| Q-11 | "Ok" | PR-RT-01 and PR-RM-05 move to Sprint 2. | DEC-21 **OUT of Sprint 1** |
| Q-12 | "Đ hiểu câu hỏi lắm, để chặn đi. Lúc code thì comment #TODO …" | Block transitions to Available until a maintenance module exists, and mark the code with `TODO`. | DEC-24 **DECIDED, re-confirmation requested**, because the BA said they did not fully understand the question (BQ-05). |
| Q-13 | "Cái gì cảm giác nhạy cảm thì không cho vd lịch sử giá" | Read permissions are delegated, with the instruction to deny anything sensitive, such as price history. | DEC-34 **RESOLVED by delegation** (§3.2) |
| Q-14 | "Ủa 3 ERD đều gen từ 2 file kia ra mà nhỉ. Sửa theo hướng nào dễ dev hơn thì sửa." | The ERD approach is delegated. Note: the restored PNG ERDs do **not** match the current specs (`ERD_room_management.png` stores capacity and rent on ROOM and has no ROOM_TYPE), so they predate Room v0.4. | DEC-27 **RESOLVED by delegation** (§3.6) |
| Q-15 | "Sprint 2 làm" | Allocation, check-in and checkout move to Sprint 2. | DEC-25, DEC-36 **OUT of Sprint 1** |
| Q-16 | "Tự chốt với frontend … Tham khảo file api convention + các standard phổ biến. Not sure vụ CORS" | Agree the envelope DTO with the frontend. CORS is covered by the §2 research. | DEC-12 **delegated**. CORS waits on BQ-03. |
| Q-17 | "Cho phép config thông qua .env, mặc định là VN" | Billing timezone comes from configuration, default `Asia/Ho_Chi_Minh`. Billing itself is Sprint 2. | DEC-23 **RESOLVED** |

## 2 Research: CSRF, CORS and Google SSO (delegated in Q-03 and Q-16)

All checks were made on 2026-11-20 against official sources.

| # | Finding | Source |
| --- | --- | --- |
| R-1 | `onrender.com`, `vercel.app`, `netlify.app`, `pages.dev` and `github.io` are **public suffixes**. Each subdomain under them is a separate *site*, so a frontend on `x.vercel.app` and an API on `y.onrender.com` are cross-site. | Public Suffix List (`publicsuffix.org/list/public_suffix_list.dat`), lines for each suffix |
| R-2 | A `SameSite=Lax` cookie is sent on a cross-site request only for a top-level navigation that uses a safe method (GET). It is not sent on cross-site `fetch()` or POST. A `Strict` cookie is never sent cross-site. | MDN, `Set-Cookie` header, SameSite |
| R-3 | By default, Spring Security keeps the OAuth2 authorization request (`state` and the PKCE verifier) in the **HttpSession** between the redirect to Google and the callback (`HttpSessionOAuth2AuthorizationRequestRepository`). | Spring Security 6.5 reference, OAuth2 Client, Authorization Grant Support |
| R-4 | Spring Security 6.5, the version that Spring Boot 3.5 uses, configures CSRF for single-page apps with `CookieCsrfTokenRepository.withHttpOnlyFalse()` and a custom `SpaCsrfTokenRequestHandler`. The shorter `csrf.spa()` appears only in newer reference docs and is **not** in 6.5. | Spring Security 6.5 and current reference, Servlet, CSRF, Single-Page Applications |
| R-5 | Google is authoritative for an email only when it ends in `@gmail.com`, or when `email_verified` is true and `hd` is set (Google Workspace). Otherwise, Google says "Google is not authoritative and password or other challenge methods are recommended". Google also says to use `sub`, not email, as the unique identifier. | Google Identity, "Verify the Google ID token on your server side"; Google OpenID Connect docs |
| R-6 | PKCE runs automatically for public clients. Confidential clients can enable it (`requireProofKey`, or a request customizer). | Spring Security 6.5, Authorization Grant Support |

### 2.1 How a CSRF or cookie policy can break SSO (the BA's concern)

1. **The cookie for the login session is `SameSite=Strict`.** Google's redirect back to the callback is a cross-site navigation, so a Strict cookie is not sent. Spring cannot find the stored authorization request (R-2, R-3), and the login fails with `authorization_request_not_found`. The fix is to make that cookie `Lax`.
2. **The callback uses `response_mode=form_post`.** That makes the callback a cross-site POST: Lax cookies are not sent and the CSRF filter rejects it. The fix is to keep Spring's default query-mode GET callback, which the CSRF filter does not check because GET is a safe method.
3. **The application is fully stateless (`SessionCreationPolicy.STATELESS`).** The default HttpSession repository then has nowhere to keep the authorization request, and the login fails. The fix is to allow a short-lived session for the login exchange only (invalidated after success), or to implement a cookie-based `AuthorizationRequestRepository`.
4. **The frontend and API are on different sites** (R-1). Every API cookie, including the access, refresh and CSRF cookies, is then a third-party cookie:
   - it needs `SameSite=None; Secure`;
   - Safari blocks third-party cookies by default, so sign-in would fail there;
   - the double-submit CSRF pattern breaks, because frontend JavaScript cannot read a cookie set for the API's domain.

   The fix is a same-site deployment (BQ-03).

### 2.2 Recommended CORS position

- **Production: no CORS at all.** Serve the frontend and the API from one origin. The frontend host reverse-proxies `/api/**`, `/oauth2/**` and `/login/oauth2/**` to the backend, or both run under subdomains of one registrable domain with a custom domain. Cookies are then first-party, and `SameSite=Lax` works.
- **Local development:** use the frontend dev server's proxy, which also needs no CORS.
- **Only if cross-origin cannot be avoided:**
  - read an explicit allowlist from the environment (`DMS_CORS_ALLOWED_ORIGINS`) and never use `*`;
  - set `allowCredentials=true`;
  - set cookies with `SameSite=None; Secure`;
  - return the CSRF token in a response body, not only in a cookie;
  - accept that browsers that block third-party cookies will not work.

## 3 Proposed designs under delegated authority

These are **proposals**. The BA may override any of them; the rest of the work builds on them only after acceptance.

### 3.1 Session and token model (Q-03 within BR-AUTH-12–24, 26 and 31)

| Element | Proposal |
| --- | --- |
| Sign-in | Spring OAuth2 Login with Google, scopes `openid email profile`, `state`, `nonce` and PKCE. The query-mode GET callback is proxied same-origin. A short HttpSession exists only for the login exchange; its cookie is `HttpOnly; Secure; SameSite=Lax`, and the session is invalidated after success. |
| Account resolution | First look up the account by (`iss`, `sub`). If none is found, look for an account with a matching email that has no Google identity bound yet. Bind only when Google is authoritative for that email (R-5, BQ-01). The binding is atomic, under a unique (`iss`, `sub`) constraint. Then require the account to be Active with at least one role. Never create an account (BR-AUTH-88). |
| DMS session record | A server-side row (`sid`, account, created_at, last_activity_at, revoked_at, reason) that represents the session (BR-AUTH-21, 22). |
| Access JWT | Short-lived (proposed 10 minutes), signed by DMS, carrying `sub` (the account id) and `sid`. Cookie `access_token`: `HttpOnly; Secure; SameSite=Lax; Path=/api`. |
| Per-request check | Validate the JWT. Then look up `sid`: reject the request if the session is revoked or `last_activity_at` is older than 30 minutes. Otherwise update `last_activity_at`, at most once a minute. This one indexed lookup provides the sliding 30-minute inactivity limit (BR-AUTH-16–19), immediate effect of logout (BR-AUTH-14) and immediate invalidation on deactivation or role change (BR-AUTH-26, 31). A JWT alone cannot do this. |
| Refresh token | An opaque random value, stored hashed, belonging to one session, valid only while that session is valid. **Rotated on every use.** Reusing an already-rotated token revokes the whole session (reuse detection). Cookie `refresh_token`: `HttpOnly; Secure; SameSite=Strict; Path=/api/auth/refresh`. |
| Activity semantics | Authenticated requests count as activity (BA answer). A silent refresh does **not** count. Requests marked as background (for example by an `X-Background-Request` header) do not count either; that rule waits on BQ-02. |
| CSRF | `CookieCsrfTokenRepository.withHttpOnlyFalse()` with `SpaCsrfTokenRequestHandler` (R-4). The frontend sends `X-XSRF-TOKEN` on every unsafe method, including refresh and logout. |
| Logout | `POST /api/auth/logout` revokes only the current session (BR-AUTH-23), clears the cookies, returns 204, and leaves the Google session alone (BR-AUTH-13). |
| Deactivation and role change | Revoke every session of the account (BR-AUTH-26, 31; Q-09). |
| Secrets | The JWT signing key comes from the environment; startup fails if it is missing (APISPEC §11). |

### 3.2 Read permissions (Q-13: "deny what is sensitive")

This builds on [access-control-matrix.md](../../ba/access-control-matrix.md) and System Administrator's lack of implicit housing rights.

| Data | Housing Mgr | Accommodation | Finance | Maintenance | Sys Admin | Student |
| --- | --- | --- | --- | --- | --- | --- |
| Building and room directory (code, address, floors, room number, floor, type name, status, capacity) | ✓ | ✓ | ✓ | ✓ | — | — (own room only, from Sprint 2) |
| Room-type details (name, description, status, current capacity) | ✓ | ✓ | ✓ | — | — | — |
| Current rent of a room type | ✓ | ✓ | ✓ | — | — | — (own room, with invoices in Sprint 2) |
| Rent history and pending schedules | ✓ | — | ✓ | — | — | — |
| Capacity-version history | ✓ | — | — | — | — | — |
| Occupancy dashboard | ✓ | ✓ | — | — | — | — |
| Room and room-type audit log | ✓ | — | — | — | — | — |
| Account and role audit log | — | — | — | — | ✓ | — |

### 3.3 Student attributes, search and edit (Q-10)

**Account fields** (USER_ACCOUNT):

- Login email, unique and compared case-insensitively. Under Q-02 this is the Google account's email (BQ-01).
- Classification, and status Active or Inactive.
- Google `iss` and `sub`: null until the first sign-in, then immutable.

**Profile fields** (STUDENT):

- `student_id`: required, unique, immutable (BR-AUTH-142, 158).
- `full_name`: required.
- `phone`: optional; the student may update it (§10.4).
- `faculty` and `academic_program`: optional free text.
- `enrollment_status`: optional enum STUDYING, ON_LEAVE, GRADUATED or WITHDRAWN.
- `gender`: optional enum. It is proposed for Sprint 2 dormitory allocation (BQ-09).
- **Excluded:** `dob` and `address`. No process needs them, so they are left out to minimise personal data.

**Search**

- Who may search: every staff role (the BA answer). Finance and Maintenance would receive a reduced projection, see BQ-04.
- Filters:
  - `studentId`: exact or prefix match.
  - `name`: contains; case- and accent-insensitive, for Vietnamese names.
  - `email` and `phone`: contains.
  - `faculty`, `program`, `enrollmentStatus`, `gender`, account `status`: multi-value.
- **Logic:**
  - Different fields combine with **AND**.
  - Several values for the same field combine with **OR** (`status=ACTIVE&status=INACTIVE`).
  - An empty filter is ignored.
- Pagination and sorting follow APISPEC §7. Sortable fields are `studentId`, `fullName` and `createdAt`, with the id as tie-breaker.

**Edit**

- These follow Auth §10.4.
- System Administrator may change `full_name`, email, `faculty`, `academic_program` and `enrollment_status`.
- A student may change only their own `phone`.
- `student_id` and the Google identity can never be changed.
- BR-AUTH-147–174 are still missing; the BA will review them at the weekend.

### 3.4 Buildings and floors (Q-08)

| Item | Proposal |
| --- | --- |
| Attributes | `code`: required, case-insensitively unique among **Active** buildings (the BA's "ignore deleted buildings"). `address`: required. `floor_count`: a positive integer. |
| Floors | No separately managed floor entity. A room's floor is an integer from 1 to `floor_count`, which satisfies BR-RM-02. The floor stays immutable on the room (BR-RM-35). |
| Edit | All three attributes are editable. A new code must stay unique. `floor_count` cannot drop below the highest floor that has a room. |
| "Deleted" | Read as **deactivated**. There is no hard delete, consistent with BR-RM-13 and BR-RM-15 history rules. |
| Deactivate | Allowed only when every room in the building is Inactive. A deactivated building receives no new rooms. |
| Reactivate | Allowed if no Active building currently uses the same code. |
| Audit | Every mutation records actor, time, and old and new values, as rooms do (BR-RM-38). |
| Who | Housing Manager only. Reads follow §3.2. |

### 3.5 Initial administrator and seeding (Q-04, Q-05)

- **Initial administrator.**
  - `DMS_BOOTSTRAP_ADMIN_EMAIL` (plus an optional name) is read once at startup.
  - If bootstrap is not yet complete, DMS creates an Active Staff account with the System Administrator role, audits the action and marks bootstrap complete.
  - The Google identity binds at that person's first sign-in, per Q-02.
  - On later starts, a set variable is ignored and the attempt is audited (BR-AUTH-85, 86). A second administrator is never created.
- **Staff seed.**
  - Housing Manager and Accommodation Staff accounts are created only under the `local` and `shared-dev` profiles, never in production.
  - Their emails come from the environment, so no real emails are committed.
  - Each seeded account is audited as created by `SEED`.

### 3.6 ERD v1 (Q-14)

Redraw ERD v1 directly from Room v0.4, Auth v0.3 and this record, as a **Mermaid `erDiagram` kept in the repository**. A text diagram can be diffed and reviewed in a pull request, and the Liquibase migrations follow it. The restored PNGs stay as history; the evidence of mismatch is in CF-08 and CF-17.

## 4 Conflicts and follow-up questions for the BA

| ID | Question | Why it matters |
| --- | --- | --- |
| BQ-01 | Bind a Google identity by email only when Google is authoritative for that email: `@gmail.com`, or `email_verified` together with `hd` (R-5). Other Google accounts would be refused, and the student would have to sign in with the exact Gmail the administrator entered. Agree? This also means the "university email" field becomes the **Google sign-in email**. | Prevents takeover through an email address Google does not vouch for |
| BQ-02 | Auth §3.5 says "Automatic background requests must not indefinitely extend session validity", but the BA answer counts every authenticated request. Agree that background requests (marked by a header) and silent refreshes do not reset the 30-minute timer? | Without this, a polling page keeps a session alive forever |
| BQ-03 | Where will the frontend be hosted? HttpOnly cookies need the frontend and API on the **same site**: a reverse proxy, or a custom domain (R-1, §2.1). | It decides CORS, cookie and CSRF configuration and whether Safari works |
| BQ-04 | Auth §10.4 says "Finance and Maintenance roles do not automatically receive unrestricted access to complete student profiles", yet the BA answer lets every staff role search. Proposal: Finance and Maintenance see only `student_id`, `full_name` and email; other staff see the full profile. | Conflict with the Auth specification |
| BQ-05 | Re-confirm Q-12. "Block" means that any room moved to UnderMaintenance or Inactive in Sprint 1 **can never return to Available** until a maintenance module exists, so a Sprint 1 demo cannot undo it. The alternative: allow the transition, because no maintenance records can exist yet, and leave a `TODO`. Which one? | Operational dead end |
| BQ-06 | Buildings: (a) Does "deleted" mean deactivated? (b) Deactivate only when all rooms are Inactive? (c) Is reactivation allowed? (d) Is the address required? (e) Are floors numbered from 1? | Missing building rules (the BA invited this report) |
| BQ-07 | No assignments exist until Sprint 2, so a Sprint 1 dashboard would show reserved = 0 and free = capacity. Ship a capacity-only dashboard in Sprint 1 and add reserved and free in Sprint 2, or move the whole dashboard to Sprint 2? | Avoids building on an unspecified assignment schema |
| BQ-08 | Include student reactivation (PR-AUTH-05) in Sprint 1 so an archived student can be restored? | Otherwise archiving cannot be undone in Sprint 1 |
| BQ-09 | Keep `gender` as an optional field for Sprint 2 allocation by gender? (`dob` and `address` are excluded.) | Allocation eligibility in Sprint 2 |
| BQ-10 | Seeding staff accounts bypasses BR-AUTH-41 ("Only authorized System Administrators may create staff accounts"). Confirm that seeding is limited to development and demo environments. | Conflict with the Auth specification |
| BQ-11 | The answer to Q-06 reads "one active bed per student" as the room capacity limit. The Charter §6.3.2 rule "A student cannot have overlapping Allocated or CheckedIn room assignments" still applies in Sprint 2. Confirm. | Allocation design in Sprint 2 |

## 5 Updated Sprint 1 scope

| Area | Sprint 1 | Notes |
| --- | --- | --- |
| Platform foundation (F-01–F-07) | **IN** | Unchanged |
| ERD v1 (Mermaid) and migrations | **IN** | Next task (§3.6) |
| Sign-in, session and logout (PR-AUTH-01, 02) | **IN** | §3.1. BQ-01–03 refine it. |
| Initial administrator (PR-AUTH-07) | **IN** | §3.5 |
| Staff seed (development only) | **IN** | BQ-10 |
| Manual student creation (PR-AUTH-08 A) | **IN** | — |
| Student search and edit | **IN** | §3.3; BQ-04 |
| Student archive = deactivation (PR-AUTH-04) | **IN** | BQ-08 asks about reactivation |
| Buildings (with floor count) | **IN** | §3.4; BQ-06 |
| Room types (PR-RT-02, 03, 04, 05) | **IN** | — |
| Rooms (PR-RM-01, 02, 03) | **IN** | Transitions to Available follow BQ-05 |
| Occupancy dashboard | **IN** (scope per BQ-07) | — |
| Read permissions | **IN** | §3.2 |
| Rent schedule and type reassignment (PR-RT-01, PR-RM-05) | OUT, Sprint 2 | Q-11 |
| Allocation, check-in, checkout | OUT, Sprint 2 | Q-15 |
| Staff provisioning and role management (PR-AUTH-03, 06) | OUT, Sprint 2 | Q-05 |
| Bulk import (PR-AUTH-08 B) | OUT, Sprint 2 | Unchanged |
