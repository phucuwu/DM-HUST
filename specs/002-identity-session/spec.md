# Feature Specification: S1-F02 Google login, local account eligibility, DMS application sessions and minimum administrator provisioning

**Feature Branch**: `docs/sprint1-preflight` (spec directory `specs/002-identity-session`; the registry's `spec_path` already points here)

**Created**: 2026-11-21

**Status**: Draft. ACs are `draft`, `blocked` or `deferred`. **No AC is `ready`**: no human approval reference exists, and the security decisions SD-01 to SD-06 below are unapproved. **Updated 2026-11-21 after BA round 5:** the sign-in method is in conflict (CF-21, see §BA round 5), so every AC that depends on Google-only sign-in is `blocked`.

**Input**: User description: "Specify feature S1-F02, Google login, local account eligibility, DMS application sessions and minimum administrator provisioning. Trace every statement to PR-AUTH and BR-AUTH IDs."

**Governing documents**:

- Constitution 1.0.0: `.specify/memory/constitution.md` (Principle III governs this feature)
- Design gate: `backend/docs/reviews/sprint1/04-design-gate.md` (S1-F02 row and §7 below)
- Trace registry: `docs/traceability/registry.json`

This spec is the canonical owner of the US and AC wording below. BR and PR wording stays in the original BA file, cited here by ID only.

**Abbreviations used for sources** (all paths repository-relative):

| Short name | Path |
| --- | --- |
| AUTH | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md` (v0.3, "Draft, pending BA review"; owner-endorsed as the authoritative Auth source) |
| BAREADME | `backend/docs/ba/README.md` §Confirmed decisions (owner, 2026-11-11) |
| MATRIX | `backend/docs/ba/access-control-matrix.md` (owner-approved) |
| APISPEC | `backend/docs/conventions/api-specification.md` |
| ARCH | `backend/docs/architecture.md` |
| DEC | `backend/docs/reviews/sprint1/01-ba-decisions.md` |
| AUDIT | `backend/docs/reviews/sprint1/01-diagram-audit.md` |
| ERD1 | `backend/docs/design/erd-v1.md` (revision 2.1, draft) |
| CSV | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |

## Source and design gate

**Source discovery.** The Auth source was located through `backend/docs/reviews/sprint1/00-source-inventory.md` (SRC-06). There is no root `docs/` copy and no `docs/spec-kit-inputs/`. The applicable confirmed-decisions README is BAREADME (SRC-02, tier T1). WBS rows come from the committed CSV: `2,1.06,` (in scope) and `2,2.03,` (boundary only).

**Repository state.** No backend code exists (`00-source-inventory.md` §1.1). `backend/docs/auth/README.md` and ARCH describe Auth stub classes (`LoginStubService.java` and others) and bootstrap security code. **None of them exist.** This spec does not claim, keep or rename any stub; every behavior below is new.

**Required gate inputs.**

| Input | State |
| --- | --- |
| AUDIT | Present |
| `02-independent-counter-review.md` | **Absent.** Its role is filled by AUDIT §5 (independent check) and §11 (re-check of ERD1 revision 2). Revision 2.1 has **not** been re-checked. |
| `03-design-decisions.md` | **Absent.** Its role is filled by DEC. |
| Gate verdict for S1-F02 | `04-design-gate.md` §2: **BLOCKED** for the session, token and identity schema and for the sign-in code. Spec and plan may proceed. |

**P0 and P1 findings affecting this feature.** No P0 exists. The P1 findings are **not approved or resolved**: each is "addressed in text" by AI self-review plus a same-family check, which keeps it open (audit condition C6).

| Finding | Subject | Effect in this spec |
| --- | --- | --- |
| FND-37 | A session created for an account deactivated during sign-in | AC-S1-F02-002-08 is `blocked` |
| FND-38 | Optimistic `version` on session and token tables undoes revocation | AC-S1-F02-003-06 is `blocked` |
| FND-06 | Legacy ERD D-03 does not make the Google subject unique | Legacy ERD rejected as a schema source; the requirement itself is BR-AUTH-05 (AC-S1-F02-002-06) |

The audit prompts were already run (AUDIT §1–§11). The remaining step, a human review, cannot be done by an AI. The affected work therefore stays BLOCKED rather than re-running the audit.

**Source conflicts recorded, not resolved here.**

| ID | Conflict | Sources | Handling |
| --- | --- | --- | --- |
| CF-F02-1 | The brief and APISPEC TD-021 require resolving the account by issuer plus stable subject, "not by email alone", and BR-AUTH-42, 84 and 92 require a **verified SSO identity at provisioning**. The BA instead decided that administrators provision by email and DMS binds (`iss`, `sub`) at the user's first sign-in (accepted risk AR-1). | AUTH §4.6, §8.5, §9.9; APISPEC §8.1 step 4; DEC Q-02, BQ-01, BQ-16, §5 AR-1; Constitution III exception | Recorded as FND-35, sent to the BA as BQ-20 (`ask3.md`). **Superseded by CF-21:** the BA rejected the premise and asked for email and password sign-in (§BA round 5). After binding, (`iss`, `sub`) is the only key (AC-S1-F02-002-16). The first-binding AC is `blocked`. |
| CF-F02-2 | The brief asks for a minimal administrator workflow that provisions Student **and Staff** accounts. The BA placed Staff provisioning (PR-AUTH-03) and role management (PR-AUTH-06) in Sprint 2 and seeds Sprint 1 staff in development profiles only. | DEC Q-05, BQ-10, §7; AR-3 | Student manual provisioning is in S1-F03 (US-S1-F03-001). Staff provisioning stays `deferred` (AC-S1-F02-007-01). Owner decision D-6. |
| CF-F02-3 | WBS 1.06 says "change password" and "Passwords hashed"; WBS 2.03 says "password change works" | CSV `2,1.06,`, `2,2.03,`; DEC Q-01; AUTH BR-AUTH-78, 79 | Superseded by DEC-01: no local password anywhere (AC-S1-F02-002-10) |

### BA round 5 (2026-11-21): effect on this spec

Answers are recorded verbatim in DEC §2.3.

- **BQ-20 → conflict CF-21 (DEC §5.1).** The BA rejected the premise of CF-F02-1. The BA wants **email and password as the main sign-in method**, a personal Google account only as an additional method or linked later, and a "verification" step in which the user fills in a student-profile form after the first sign-in and a manager approves it before the user gets further permission. This contradicts Q-01, the owner decision of 2026-11-11, Auth v0.3 (BR-AUTH-01, 46, 73, 78, 79; PR-AUTH-08) and Constitution Principle III. It is **not applied**. Until the owner confirms it and BQ-25–BQ-30 (`ask4.md`) are answered:
  - AC-S1-F02-001-04, 002-01, 002-05, 002-07, 002-09 and 002-10 are `blocked` by CF-21;
  - the Google-response checks (002-04, 002-11 to 002-19), session rules (US-S1-F02-003), authorization (US-S1-F02-005), account invariants (US-S1-F02-006) and last-administrator rules (US-S1-F02-008) do not depend on the sign-in method and stay as written;
  - if CF-21 is confirmed, this spec gains password sign-in, password change, Google linking and profile-approval stories, and AC-S1-F02-002-10 is superseded.
- **BQ-19 → A.** Accepted risk AR-5. AC-S1-F02-008-03 is now `deferred`: a runbook is due before any shared deployment.
- **BQ-22.** A-5 is confirmed. A-3 is rejected: the name shown for an account is the person's full name, never a nickname.
- **BQ-18 → A** (S1-F04 only). OQ-1 is closed.

### Adversarial check of the account-management ERD

**Diagrams.** D-03 is `backend/docs/ba/ERD/ERD_account_management.png`. It was re-inspected visually on 2026-11-21. It is a raster image with no element IDs, so this spec assigns **N-** IDs to its entities and **E-** IDs to its edges. ERD1 §3–§4 (Mermaid, called D-14 in AUDIT) is the proposed replacement. The D-06 `.drawio` file no longer exists, so it is not used.

| ID | D-03 element | Notation as drawn |
| --- | --- | --- |
| N-01 | USER_ACCOUNT: `account_id` PK, `university_email` UK, `account_type`, `status`, `sso_provider`, `sso_tenant_id`, `sso_subject`, `sso_verified_at`, `auth_version`, `created_at`, `updated_at`, `deactivated_at` | — |
| N-02 | ROLE: `role_id` PK, `role_code` UK, `role_category`, `description` | — |
| N-03 | PERMISSION: `permission_id` PK, `permission_code` UK, `resource`, `action`, `description` | — |
| N-04 | ROLE_PERMISSION: `role_permission_id` PK, `role_id` FK, `permission_id` FK, `granted_at` | — |
| N-05 | USER_ROLE: `user_role_id` PK, `account_id` FK, `role_id` FK, `assigned_at`, `revoked_at` | — |
| N-06 | TOKEN_SESSION: `session_id` PK, `account_id` FK, `created_at`, `expires_at`, `revoked_at`, `revocation_reason` | — |
| N-07 | REFRESH_TOKEN: `refresh_token_id` PK, `session_id` FK, `token_hash` UK, `issued_at`, `expires_at`, `used_at`, `revoked_at` | — |
| N-08 | STUDENT: `student_id` PK (string), `account_id` FK+UK, `full_name`, `phone`, `faculty`, `academic_program`, `enrollment_year` | — |
| N-09 | STUDENT_IMPORT_BATCH, N-10 STUDENT_IMPORT_ERROR, N-11 AUDIT_EVENT (`actor_account_id` FK, `subject_account_id` FK, `related_batch_id` FK, `event_type`, `occurred_at`, `details_json`) | — |
| E-01 | PERMISSION → ROLE_PERMISSION "assigned to" | one to zero-or-many |
| E-02 | ROLE → ROLE_PERMISSION "grants" | one to zero-or-many |
| E-03 | USER_ACCOUNT → TOKEN_SESSION "authenticates through" | one to zero-or-many |
| E-04 | ROLE → USER_ROLE "assigned through" | one to zero-or-many |
| E-05 | USER_ACCOUNT → USER_ROLE "holds" | one to zero-or-many |
| E-06 | USER_ACCOUNT → STUDENT_IMPORT_BATCH "initiates" | one to zero-or-many |
| E-07 | USER_ACCOUNT → AUDIT_EVENT "actor" | **zero-or-one** to zero-or-many |
| E-08 | USER_ACCOUNT → AUDIT_EVENT "subject" | zero-or-one to zero-or-many |
| E-09 | USER_ACCOUNT → STUDENT "represents" | one to zero-or-one |
| E-10 | TOKEN_SESSION → REFRESH_TOKEN "contains" | one to zero-or-many |
| E-11 | STUDENT_IMPORT_BATCH → STUDENT_IMPORT_ERROR "contains" | one to zero-or-many |
| E-12 | STUDENT_IMPORT_BATCH → AUDIT_EVENT "referenced by" | zero-or-one to zero-or-many |

ERD1 relationships used below: "holds" (USER_ACCOUNT–ACCOUNT_ROLE), "granted as" (ROLE–ACCOUNT_ROLE), "has bindings" (USER_ACCOUNT–ACCOUNT_IDENTITY), "opens" (USER_ACCOUNT–DMS_SESSION), "issues" (DMS_SESSION–REFRESH_TOKEN), "initial admin" (USER_ACCOUNT–SYSTEM_BOOTSTRAP), "student profile" (USER_ACCOUNT–STUDENT).

Conceptual notation is not a physical schema. A crow's-foot "UK" or an entity box does not by itself fix a column, an index or a lock. ERD1 §7 and §11 state the physical rules; they are a draft pending C2 and C6.

| # | Topic | D-03 walk | Counterexample | ERD1 | Verdict |
| --- | --- | --- | --- | --- | --- |
| 1 | Student or Staff classification | N-01 `account_type` is an unconstrained string. E-05 and E-04 put no classification guard on N-05. E-09 lets any account hold a STUDENT row. | A Student account holds HOUSING_MANAGER through N-05, or a Staff account gets an N-08 row. BR-AUTH-53, 60 and 61 are broken with nothing structural to stop it (FND-08, FND-09). | `account_role` composite foreign keys on (`account_id`, `classification`) and (`role_code`, `classification`); `student.classification = 'STUDENT'` | **D-03 fails. ERD1 passes on paper** (C6 pending). AC-S1-F02-006-01. |
| 2 | Uniqueness of the external identity | N-01 `sso_subject` has no UK; only the email is UK (FND-06, P1). | Two accounts carry the same subject. Sign-in resolves an arbitrary one, possibly mixing a Student with a Staff account. | `account_identity` partial unique (`iss`, `sub`) where ACTIVE; at most one ACTIVE row per account | **D-03 fails. ERD1 passes on paper.** AC-S1-F02-002-06, 002-16. |
| 3 | Verified identity at provisioning | N-01 `sso_verified_at` assumes the identity is verified **before** the account is used, which matches BR-AUTH-42, 84 and 92. | Under AR-1 nothing is verified at provisioning, so `sso_verified_at` would be NULL or misleading for every account. | `account_identity.bound_at` records the first-sign-in binding instead | **Conflict CF-F02-1 / FND-35, now CF-21.** Neither diagram decides it. If CF-21 is confirmed, N-01 also needs a password credential, and BQ-28 decides when a Google identity is linked. AC-S1-F02-001-04 and 002-05 are `blocked`. |
| 4 | Role-assignment history and revocation semantics | N-05 keeps history through `assigned_at` and `revoked_at`, but has no uniqueness rule. | Two live N-05 rows for one role; or a query that forgets `revoked_at IS NULL` keeps a revoked role effective. A role revoked and re-granted leaves no way to tell which row is current. | `account_role` primary key (`account_id`, `role_code`). A revocation deletes the row. History lives only in `audit_event` old and new values (BR-AUTH-35). | **New finding FND-44 (P3).** ERD1's choice removes the "forgotten filter" class of bug. The price: "who held System Administrator on date X" can only be answered by replaying audit. Nothing in Sprint 1 changes roles (AC-S1-F02-004-03), so it blocks nothing now. |
| 5 | Role-permission many-to-many and revocation | E-01 and E-02 make permissions runtime data, with no revocation timestamp on N-04. | A role or permission is removed while a still-valid DMS access credential carries the old role or permission as a claim. The holder keeps acting with the revoked right until the credential expires. | No PERMISSION or ROLE_PERMISSION tables; the role-to-permission map lives in code (ERD1 §9). Sessions are revoked on deactivation and role change. | **New finding FND-45 (P2).** Neither diagram says where authorization reads roles from. Requirement: DMS records are the only authority for roles; credential claims never are (AC-S1-F02-002-17). The claim content is part of SD-03. |
| 6 | Session identity | E-03 to N-06 gives a per-session row. N-01 `auth_version` allows a global "revoke everything" counter. | If logout were done only by bumping `auth_version`, it would end **all** sessions, against BR-AUTH-23. If done by `expires_at` alone with no server-side check, logout would not take effect until expiry, against BR-AUTH-12 and 14. | `dms_session` row per session; per-request check of revoked, idle and account Active (ERD1 §11) | **Pass**, provided every request is checked server-side (AC-S1-F02-003-09). |
| 7 | Refresh token | E-10 to N-07 is drawn as if decided. | Adopting N-07 because it is drawn would fix a token lifecycle that the owner deferred (BAREADME: "token delivery/storage, revocation mechanisms … are deferred"). | `refresh_token`, from DEC Q-03 (BA level only; owner sign-off UNVERIFIED, FND-24) | **PROVISIONAL.** No changeset for `refresh_token` and no refresh endpoint until SD-03 is approved. AC-S1-F02-003-05 is `blocked`. |
| 8 | Actorless initial bootstrap audit | E-07 is zero-or-one at USER_ACCOUNT, verified in a crop (AUDIT R-01). The bootstrap has no completion marker (FND-10). | A repeat bootstrap cannot be detected reliably without a marker. A NOT NULL actor would force a fake self-reference. | `system_bootstrap` single row; `audit_event.actor_type = BOOTSTRAP` with a CHECK tying `actor_account_id` to `actor_type = USER` (FND-32 addressed) | **D-03 partial; ERD1 passes on paper.** AC-S1-F02-001-01, 001-02, 009-01. |
| 9 | Import-error retention | E-11 to N-10 with `created_at` lets a 90-day purge be derived. N-09 has no "errors expired" state (FND-11). | After the purge, Import History cannot say whether errors expired or never existed (BR-AUTH-137). | Not in ERD1 (Sprint 2, ERD v2) | **Out of Sprint 1.** AC-S1-F02-007-03 is `deferred`. |
| 10 | Atomic last-administrator protection | Not expressible in any ERD. D-03 shows nothing. | Two administrators deactivate each other at the same moment. Each check sees another Active administrator, and both commit (BR-AUTH-67). | ERD1 §11: lock the `role` row SYSTEM_ADMINISTRATOR, then the account row; READ COMMITTED; fresh count after locking | **Design text only** (FND-31 partial, OQ-3 open). AC-S1-F02-008-02. |
| 11 | Microsoft-era attribute | N-01 `sso_tenant_id` | — | Absent | Legacy (FND-14). Not adopted. |

**Gate ID.** Every verdict above is registered in `04-design-gate.md` (S1-F02 row; findings FND-44 and FND-45; security decisions SD-01 to SD-06).

### Security decisions that block executable sign-in

The owner confirmed the provider (Google OpenID Connect) and that DMS issues its own JWT (BAREADME). The owner explicitly **deferred** everything below. DEC §3–§4.1 holds BA-delegated **proposals** for each item. Under Constitution III these become binding only when the owner approves them. **They are BLOCKED, not approved.** Approving the provider choice does not approve any of them.

| ID | Decision needed | Proposal on file (not approved) | Blocks |
| --- | --- | --- | --- |
| SD-01 | Google callback route and response mode; `state`, `nonce` and PKCE; where the authorization request is kept during the exchange | DEC §4.1 "Sign-in"; §3.1 items 1–3 | AC-S1-F02-002-14; every sign-in endpoint |
| SD-02 | Redirect policy: which post-login destinations are allowed; registered redirect URIs per environment | DEC §4.1 (configured frontend base URL only); §3.3 | AC-S1-F02-002-19 |
| SD-03 | DMS credential: signing algorithm and allowlist, key storage and rotation, key identifier, claims, access lifetime; whether a refresh credential exists and how it rotates and is revoked | DEC Q-03, §4.1 "Access JWT", "Refresh"; ERD1 §11 | AC-S1-F02-003-05; the `refresh_token` changeset; every credential-issuing endpoint |
| SD-04 | Session model that meets the 30-minute inactivity rule with immediate revocation: server-side session check per request; how a client marks a request as background | DEC §4.1 "DMS session record", "Per-request check"; BQ-02 | Implementation of US-S1-F02-003. The business ACs stay `draft`, but no session code is written before SD-04. |
| SD-05 | Browser transport and storage of credentials; CSRF protection; CORS allowlist | DEC Q-03, §3.2, §3.3 | AC-S1-F02-003-07, 003-08 |
| SD-06 | API and frontend contract: routes, request and response DTOs, error codes, 401 and 403 bodies, confirmation-screen data | DEC Q-16 (agree with frontend); the route proposals below | AC-S1-F02-005-07 |

**Rejected interpretation.** A purely stateless JWT, where logout only deletes the client's copy and the server accepts the credential until it expires, does **not** satisfy BR-AUTH-12, 14, 16, 26 or 31. Any SD-03 or SD-04 proposal must pass AC-S1-F02-003-09 and AC-S1-F02-003-01.

### Feature-level sign-in sequence (proposal for condition C4)

This replaces diagrams D-11 and D-12 (FND-25) as the reference for implementation **once a human approves it**. It is business-level: every mechanism step names the SD item that decides it.

1. The user chooses Sign in. DMS starts a Google OpenID Connect authorization request (SD-01).
2. Google authenticates the user, or the user cancels, or Google is unavailable.
   - Cancel → back to the login page; no session (AC-S1-F02-002-15).
   - Unavailable → error message; no session; existing sessions unaffected (AC-S1-F02-002-09).
3. DMS validates the response: issuer, audience, signature, expiry and request integrity (AC-S1-F02-002-04, 002-11 to 002-14). Any failure → reject; no session.
4. DMS resolves the local account:
   - by (`iss`, `sub`) if a binding exists (AC-S1-F02-002-16);
   - otherwise by the first-binding rule, **blocked** by FND-35 (AC-S1-F02-002-05).
   - No account → deny; nothing is created (AC-S1-F02-002-02).
5. DMS re-reads the account: it must be Active and hold at least one valid role (AC-S1-F02-002-03, 002-08).
6. DMS creates a server-side session and issues its own credential (SD-03, SD-04). It never forwards or accepts the Google token as a DMS credential (AC-S1-F02-002-18).
7. DMS redirects to the configured frontend only (SD-02, AC-S1-F02-002-19).

### User-facing routes: contract proposals only

These come from DEC §4.1 and are **not agreed with the frontend** (SD-06). The plan must not treat them as fixed.

| Purpose | Proposed route | Status |
| --- | --- | --- |
| Start Google sign-in (top-level navigation) | `GET /oauth2/authorization/google` | PROPOSAL |
| Google callback | `GET /login/oauth2/code/google` | PROPOSAL |
| Confirm or decline the first binding | `POST` route to be named | PROPOSAL, blocked by FND-35 |
| Log out of the current session | `POST /api/auth/logout` → 204 | PROPOSAL |
| Refresh the DMS credential | `POST /api/auth/refresh` | PROPOSAL, blocked by SD-03 |
| Current account and roles, for the role-based home (WBS 1.06) | `GET /api/me` | PROPOSAL (new in this spec) |

## User Scenarios & Testing *(mandatory)*

Personas: **Student**; **Staff** (Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff); **System Administrator**; **Technical Operator** (AUTH §1.3); **Security reviewer**; **Developer** (seed data). Test-only fixtures may create states that no Sprint 1 operation can reach, such as two System Administrators. Every such case says so.

### US-S1-F02-002 - Sign in with Google to a pre-provisioned account (Priority: P1)

A student or staff member who already has a DMS account signs in with Google and lands on the home view for their role. A person with no DMS account, an Inactive account or no valid role gets no access, even when Google accepts them.

**Why this priority**: Without it nobody can use DMS, and it is the main security boundary. Sources: PR-AUTH-01 (AUTH §2); BR-AUTH-01–06, 73, 76, 78–82, 87–89; WBS 1.06 ("role-based home").

**Independent Test**: With a Google test identity bound to an Active Student account, sign in and call the current-account route. Repeat with an unknown identity, an Inactive account and each tampered response; none may yield a session.

**Acceptance Scenarios**:

##### AC-S1-F02-002-01 (positive · BR, **blocked** by CF-21)

**Given** an Active account that holds at least one valid role and has an ACTIVE Google binding, **When** the user signs in through Google, **Then**:

- a new DMS session is created for that account;
- DMS issues its own credential for that session (delivery per SD-03 and SD-05);
- the user is redirected to the configured frontend;
- the permissions of the session are those of the account's DMS roles.

(PR-AUTH-01 main flow steps 7–13; BR-AUTH-01, 03, 46, 73)

*Blocked:* CF-21 changes the main sign-in method and adds profile approval before a student gets permissions.

##### AC-S1-F02-002-02 (negative · BR)

**Given** no DMS account matches the Google identity, **When** sign-in completes at Google, **Then** access is denied, and no account, binding or session is created. This holds whatever the user's university affiliation or Google domain. (BR-AUTH-02, 87, 88, 89; AUTH §2.4 "Local account does not exist")

##### AC-S1-F02-002-03 (negative · BR)

Two separate cases, each with a bound Google identity:

- **Given** the account is Inactive, **When** the user signs in, **Then** access is denied and no session is created. The account stays Inactive. (BR-AUTH-03, 27; AUTH §2.6 "No local account is automatically created or reactivated")
- **Given** the account is Active but holds no valid role, **When** the user signs in, **Then** access is denied and no session is created. (BR-AUTH-03; AUTH §2.4 "Local account has no valid assigned role")

##### AC-S1-F02-002-04 (security · BR)

**Given** a Google authentication result that is expired, or an authorization code that is invalid or already used, **When** the callback is processed, **Then** sign-in is rejected and no session is created. (BR-AUTH-06, 76)

##### AC-S1-F02-002-05 (positive · DECISION, **blocked** by FND-35 and CF-21)

**Given** a provisioned account with no Google binding, whose login email equals the Google account's verified email (case-insensitive), **When** the user confirms "this is me" on the first-sign-in screen, **Then** the (`iss`, `sub`) binding is written atomically and audited, and a session opens. When the user declines, nothing is bound, the decline is audited, and the user is signed out.

*Blocked:* BR-AUTH-05, 42, 84 and 92 require a verified identity at provisioning; the BA decision binds at first sign-in (CF-F02-1). Sources: DEC BQ-01, BQ-16, §4.1.

##### AC-S1-F02-002-06 (negative · BR)

**Given** a Google identity (`iss`, `sub`) already bound to another account, Active or Inactive, **When** a second account would bind it, **Then** the binding is refused and both accounts are unchanged. (BR-AUTH-05, 72)

##### AC-S1-F02-002-07 (negative · DECISION, **blocked** by CF-21)

**Given** the Google response reports `email_verified=false`, **When** a first binding is attempted, **Then** nothing is bound and access is denied. (DEC §4.1) *Blocked:* under CF-21 a Google account may instead be linked from a signed-in session (BQ-28).

##### AC-S1-F02-002-08 (concurrency · BR, **blocked** by FND-37 and C6)

**Given** a sign-in, or a first-sign-in confirmation, is in progress after the account was read as Active, **When** a System Administrator deactivates the account and commits first, **Then**:

- no session usable on the Inactive account results;
- the first API call with any credential from that sign-in returns 401.

The test pauses sign-in after the account read, deactivates, then resumes. (BR-AUTH-26, 27; AUDIT FND-37)

##### AC-S1-F02-002-09 (negative · BR, **blocked** by CF-21)

**Given** Google sign-in is unavailable, **When** a user tries to sign in, **Then** an appropriate error is shown and no session is created. **And** existing DMS sessions keep working, subject to the normal logout, expiry and deactivation rules. (BR-AUTH-80, 81, 82) *Blocked:* with password sign-in, a Google outage would not block every new sign-in (CF-21).

##### AC-S1-F02-002-10 (security · BR, **blocked** by CF-21)

**Given** the DMS API and its OpenAPI document, **When** they are inspected, **Then** no local username/password login, password change, password reset or password fallback exists. The WBS 1.06 clauses "change password" and "Passwords hashed" are superseded by DEC Q-01. (BR-AUTH-78, 79) *Blocked:* the BA's BQ-20 answer asks for email and password sign-in, which reverses Q-01 (CF-21).

##### AC-S1-F02-002-11 (security · BR)

**Given** an otherwise valid ID token whose issuer is not Google's (`https://accounts.google.com` or `accounts.google.com`), **When** the callback is processed, **Then** sign-in is rejected and no session is created. A token from a different issuer with the same `sub` as a bound account is never matched to that account. (BR-AUTH-06; APISPEC §8.1 step 3)

##### AC-S1-F02-002-12 (security · BR)

**Given** an ID token issued by Google for a different OAuth client (wrong audience), **When** the callback is processed, **Then** sign-in is rejected and no session is created. (BR-AUTH-06; APISPEC §8.1 step 3)

##### AC-S1-F02-002-13 (security · BR)

**Given** an ID token with an invalid signature, or signed by a key that Google did not publish, **When** the callback is processed, **Then** sign-in is rejected and no session is created. (BR-AUTH-06; APISPEC §8.1 step 3)

##### AC-S1-F02-002-14 (security · DECISION, **blocked** by SD-01)

**Given** a callback whose `state` is missing, does not match, or has already been used, or whose `nonce` or PKCE verifier does not match the request DMS started, **When** it is processed, **Then** sign-in is rejected and no session is created. (BR-AUTH-06; APISPEC §8.1 "CSRF/state protection, PKCE applicability" listed as open)

##### AC-S1-F02-002-15 (negative · BR)

**Given** the user cancels at Google, so the callback carries an error instead of a code, **When** it is processed, **Then** the user returns to the login page, no session is created and no account is changed. (AUTH §2.4 "User cancels SSO authentication"; BR-AUTH-76)

##### AC-S1-F02-002-16 (security · BR)

**Given** account A is bound to (`iss`, `sub1`), **When** a different Google account (`iss`, `sub2`) signs in with the same verified email as A's login email, **Then** access is denied, A's binding is unchanged, and no second binding is created. Email is never the key once an account is bound. (BR-AUTH-05, 154, 155; APISPEC §8.1 step 4)

##### AC-S1-F02-002-17 (security · BR)

**Given** a Google response carrying claims such as `hd`, group, role or email domain, **When** a session is created, **Then** the session's permissions equal exactly the account's DMS-assigned roles. No role is added, removed or inferred from provider claims. Authorization decisions read DMS records, not role claims inside a credential. (BR-AUTH-02, 49; ARCH §HTTP and security; FND-45)

##### AC-S1-F02-002-18 (security · DECISION)

**Given** a valid Google ID token or Google access token, **When** it is presented to any `/api` route as the request credential, **Then** the response is 401. Only a DMS-issued credential authenticates API requests. (APISPEC §8.1 step 6, TD-021)

##### AC-S1-F02-002-19 (security · DECISION, **blocked** by SD-02)

**Given** a sign-in started with a caller-supplied redirect target (absolute URL, other host or scheme-relative path), **When** sign-in succeeds, **Then** DMS redirects only to the configured frontend base URL, never to the supplied target. (DEC §4.1 "Sign-in")

---

### US-S1-F02-003 - Session lifetime and logout (Priority: P1)

A signed-in user stays signed in while they are actively using DMS and is signed out after 30 minutes without meaningful activity. Logging out ends only the session in that browser, never the Google session and never the user's other sessions.

**Why this priority**: These are explicit BA rules (PR-AUTH-02, AUTH §3.5), and they are where a careless token design fails silently. Sources: BR-AUTH-12–24, 75; DEC BQ-02.

**Independent Test**: With an injectable clock, open two sessions, advance time, make requests, log out of one, and check every acceptance and rejection.

**Acceptance Scenarios**:

##### AC-S1-F02-003-01 (boundary · BR)

**Given** a session whose last meaningful activity was at time T on the injectable clock, **When** a request arrives at T+29:59, **Then** it is accepted. **When** a request arrives at T+30:01 with no activity in between, **Then** it returns 401, and the session can never be used again; the user must sign in anew. Expiry does not touch the Google session. (BR-AUTH-16, 18, 19, 20, 75)

##### AC-S1-F02-003-02 (negative · DECISION)

**Given** a session, **When** for 30 minutes only background requests (marked as background per SD-04) or credential refreshes occur, **Then** the session expires at the 30-minute mark exactly as if idle. (BR-AUTH-17; AUTH §3.5 "Automatic background requests must not indefinitely extend session validity"; DEC BQ-02)

##### AC-S1-F02-003-03 (positive · BR)

**Given** two sessions of one account, **When** one expires, **Then** the other keeps its own timer and stays valid. (BR-AUTH-21, 22, 24)

##### AC-S1-F02-003-04 (positive · BR)

**Given** two sessions A and B of one account, **When** the user logs out of A, **Then**:

- the logout succeeds;
- A is rejected on every later request;
- B still works;
- the account, its roles and its records are unchanged;
- DMS makes no call that ends the Google session.

(BR-AUTH-12, 13, 14, 15, 23)

##### AC-S1-F02-003-05 (security · DECISION, **blocked** by SD-03 and FND-24)

**Given** a refresh credential that has already been rotated, **When** it is presented again, **Then** the request is rejected and the whole session is revoked. **When** a refresh is attempted on a revoked, idle or Inactive-account session, **Then** it is refused and nothing new is issued. (DEC Q-03; ERD1 §11 "Refresh")

##### AC-S1-F02-003-06 (concurrency · BR, **blocked** by FND-38 and C6)

**Given** a request that is recording session activity, **When** an administrator revokes the account's sessions concurrently, **Then** the session stays revoked whatever the interleaving. (BR-AUTH-14, 26; AUDIT FND-38)

##### AC-S1-F02-003-07 (security · DECISION, **blocked** by SD-05)

**Given** a credential-bearing state-changing request (POST, PUT, PATCH or DELETE) without a valid CSRF token, **When** it is received, **Then** it is rejected with 403. The Google callback still succeeds. (DEC Q-03, §3.2)

##### AC-S1-F02-003-08 (security · DECISION, **blocked** by SD-05)

**Given** a cross-origin request with credentials, **When** its origin is in the configured allowlist, **Then** it is allowed; **otherwise** the browser receives no permissive cross-origin headers. A wildcard origin is never used. (DEC BQ-03, §3.2, §3.3)

##### AC-S1-F02-003-09 (security · BR)

**Given** a user logged out of session A, **When** a credential of A that has not yet reached its own expiry time is presented, **Then** the response is 401. Logout takes effect on the very next request; it does not wait for credential expiry. (BR-AUTH-12, 14; rejected stateless interpretation above)

##### AC-S1-F02-003-10 (negative · BR)

**Given** the session's invalidation cannot be recorded (for example, the database is unavailable), **When** the user logs out, **Then** DMS does not report a successful logout, and the session is not treated as ended by the client-facing response. (AUTH §3.4 "Session invalidation fails"; BR-AUTH-12)

##### AC-S1-F02-003-11 (negative · BR)

**Given** a session that has already expired or been invalidated, **When** the user logs out or calls a protected route with it, **Then** the user is treated as unauthenticated (401 or the login page), and the session is never restored. (AUTH §3.4; BR-AUTH-14, 19)

##### AC-S1-F02-003-12 (boundary · BR)

**Given** a session with meaningful activity at least every 29 minutes, **When** 12 hours of simulated time pass, **Then** it is still valid. No absolute session lifetime is imposed. (AUTH §3.5 "No absolute maximum session lifetime is currently required."; BR-AUTH-17; GAP-AUTH-06 accepted provisional risk)

---

### US-S1-F02-001 - Initial System Administrator bootstrap (Priority: P1)

A technical operator sets one environment variable before the first start, and DMS creates exactly one initial System Administrator, through a controlled, audited, non-public procedure that can never run again.

**Why this priority**: Without an administrator no other account can be provisioned. Sources: PR-AUTH-07 (AUTH §8); BR-AUTH-83–86; DEC Q-04, §4.5.

**Independent Test**: Start against an empty database with the variable set; restart with it set again; start two instances at once. Check accounts, the bootstrap marker and audit rows.

**Acceptance Scenarios**:

##### AC-S1-F02-001-01 (positive · BR)

**Given** an empty database and `DMS_BOOTSTRAP_ADMIN_EMAIL` set, **When** the application starts, **Then**:

- exactly one Active Staff account with the System Administrator role exists;
- bootstrap is marked complete;
- a BOOTSTRAP audit event with outcome SUCCESS exists;
- no session is created.

(BR-AUTH-83, 85, 86; AUTH §8.6)

##### AC-S1-F02-001-02 (negative · BR)

**Given** bootstrap is complete, **When** the application restarts with the variable set, to the same or a different email, **Then** no account is created or changed, and a REJECTED audit event is recorded even though the attempt failed. (BR-AUTH-85, 86; AUTH §8.4 "Initialization already completed"; FND-39)

##### AC-S1-F02-001-03 (concurrency · BR)

**Given** an empty database, **When** two instances start concurrently with the variable set, **Then** exactly one bootstrap succeeds and exactly one administrator exists. (BR-AUTH-85; ERD1 §11 "PR-AUTH-07 Bootstrap")

##### AC-S1-F02-001-04 (security · BR, **blocked** by FND-35 and CF-21)

**Given** the initial administrator is provisioned, **When** BR-AUTH-84's requirement for a verified SSO identity at provisioning is evaluated, **Then** the expected behavior is undefined until the BA reconciles BR-AUTH-84 with binding at first sign-in (CF-F02-1).

##### AC-S1-F02-001-05 (security · BR)

**Given** any profile, **When** the API, the configuration and the startup paths are inspected and exercised, **Then**:

- bootstrap runs only from the start-up environment variable;
- no HTTP route, request parameter, header, profile flag or default value can create or promote an administrator;
- with the variable unset on an empty database, no account is created and the absence is logged without inventing a default email.

(BR-AUTH-85; AUTH §8.4 "Technical Operator unauthorized"; Constitution III "no backdoor")

##### AC-S1-F02-001-06 (negative · BR)

**Given** bootstrap is not complete, and `DMS_BOOTSTRAP_ADMIN_EMAIL` equals (case-insensitively) the email of an existing account, **When** the application starts, **Then** bootstrap is rejected, no role is added to the existing account, bootstrap stays incomplete, and a REJECTED audit event is recorded. (AUTH §8.4 "SSO identity already registered"; BR-AUTH-86, 146, 61)

---

### US-S1-F02-005 - Operation-level and resource-level authorization (Priority: P1)

Every signed-in user can do exactly what their DMS roles allow and see only the records they are entitled to: a student never reaches staff operations or another student's data, and a System Administrator does not inherit housing or accommodation rights.

**Why this priority**: WBS 1.06 acceptance ("Student cannot call Admin's APIs or see other students' data") and the owner-approved MATRIX. Sources: BR-AUTH-04, 49, 54; MATRIX; DEC §4.2.

**Independent Test**: For each role, including combined roles, call one representative operation per owner and assert 2xx or 403. Repeat the student case for another student's record.

**Acceptance Scenarios**:

##### AC-S1-F02-005-01 (security · BR)

**Given** a Student-classified account, **When** it calls any staff or administrator operation, **Then** the response is 403. (BR-AUTH-04; CSV `2,1.06,`)

##### AC-S1-F02-005-02 (security · BR)

**Given** student A is signed in, **When** A requests student B's profile or room data, **Then** access is refused without revealing B's data or whether B exists. A's own data is returned. (BR-AUTH-04; CSV `2,1.06,`)

##### AC-S1-F02-005-03 (security · DECISION)

**Given** an account holding only System Administrator, **When** it calls a room or room-type mutation, **Then** 403. (MATRIX "System Administrator does not automatically inherit housing or accommodation privileges")

##### AC-S1-F02-005-04 (security · DECISION)

**Given** an account holding only Accommodation Staff, **When** it creates a room or room type or changes room status, **Then** 403; **and** the same call by a Housing Manager is allowed. (MATRIX reconciled operation grants)

##### AC-S1-F02-005-05 (positive · BR)

**Given** a Staff account holding both Housing Manager and Accommodation Staff, **When** it calls operations of either role, **Then** both are allowed. (BR-AUTH-49, 54; MATRIX)

##### AC-S1-F02-005-06 (security · DECISION)

**Given** an account holding only System Administrator, **When** it calls a building mutation, reads the occupancy dashboard, or reads rent or capacity history, **Then** 403. (DEC §4.2, System Administrator column; MATRIX)

##### AC-S1-F02-005-07 (security · DECISION, **blocked** by SD-06)

**Given** an unauthenticated request (401) or a forbidden request (403), **When** the response is returned, **Then** its JSON body follows the agreed security envelope, and it contains no stack trace, internal identifier or credential. (ARCH §HTTP and security "Replace this with the agreed JSON security envelope"; S1-F01 OI-3)

---

### US-S1-F02-006 - Account classification, identity and role invariants (Priority: P1)

Whatever path creates or changes an account (bootstrap, seed, student creation, later administration), the classification, identity and role rules always hold, so no shortcut can produce an invalid account.

**Why this priority**: These are cross-process rules (AUTH §11.3: "Implementations must enforce the relevant rules regardless of which interface or process triggers the operation"). Sources: BR-AUTH-43, 51, 53, 55, 56, 58–61, 143–146, 154, 155.

**Independent Test**: Through every Sprint 1 creation path, and directly against the database, attempt each forbidden combination.

**Acceptance Scenarios**:

##### AC-S1-F02-006-01 (negative · BR)

**Given** a Student account, **When** any path (provisioning, seed, fixture) would give it a staff role, or would give a Staff account the Student role, **Then** both the application and the database reject it. (BR-AUTH-53, 55, 60, 61; FND-08)

##### AC-S1-F02-006-02 (negative · BR)

**Given** an account already holding a role, **When** the same role is assigned again, **Then** exactly one assignment exists and permissions are unchanged. (BR-AUTH-51)

##### AC-S1-F02-006-03 (negative · BR)

**Given** an existing account, **When** any request tries to change its classification, **Then** the request is rejected with an error (not silently ignored) and the classification is unchanged. (BR-AUTH-58, 59; ERD1 §12)

##### AC-S1-F02-006-04 (negative · BR)

**Given** an Inactive account with login email `a@x.com`, **When** bootstrap or the development seed would create an account with ` A@X.com `, **Then** it is rejected, and the database also refuses a direct insert that differs only in case. (BR-AUTH-143, 144, 145, 146. Student creation has its own case in AC-S1-F03-001-04.)

##### AC-S1-F02-006-05 (negative · BR)

**Given** any Sprint 1 creation path, **When** it would create a Staff account with no role, or leave an Active account with no role, **Then** it is rejected. (BR-AUTH-43, 56)

##### AC-S1-F02-006-06 (negative · BR)

**Given** an account with an ACTIVE Google binding, **When** any normal operation (account edit, seed re-run, sign-in with another identity) tries to replace or remove that binding, **Then** it is rejected and the binding is unchanged. Only the approved exceptional procedure (Sprint 2, AC-S1-F02-007-04) may end a binding. (BR-AUTH-154, 155, 156)

---

### US-S1-F02-008 - Last System Administrator protection (Priority: P2)

A System Administrator can never, alone or racing another administrator, leave DMS without an Active System Administrator.

**Why this priority**: BR-AUTH-63–67 are explicit, and a lockout has no in-application recovery in Sprint 1 (OQ-3). In Sprint 1 only one administrator exists, so the race is reachable only with test fixtures. The protection lives in the shared deactivation use case (PR-AUTH-04), which S1-F03 also uses.

**Independent Test**: With fixtures for one and for two Active administrators, deactivate in sequence and concurrently, many times, and count Active administrators.

**Acceptance Scenarios**:

##### AC-S1-F02-008-01 (negative · BR)

**Given** exactly one Active System Administrator, **When** that administrator deactivates their own account, or any path tries to deactivate it, **Then** the operation is rejected, the account stays Active, its sessions stay valid, and a REJECTED audit event is recorded. (BR-AUTH-63, 64; AUTH §5.4 "Account is the last Active System")

##### AC-S1-F02-008-02 (concurrency · BR)

**Given** exactly two Active System Administrators (test fixture), **When** each deactivates the other at the same moment, **Then** exactly one deactivation succeeds, the other is rejected as a conflict, and at least one Active System Administrator remains. The test repeats the race at least 50 times. (BR-AUTH-63, 64, 67; AUTH §5.4 "Concurrent administrative changes"; ERD1 §11; FND-31)

##### AC-S1-F02-008-03 (security · BR, **deferred**)

**Given** the single bootstrap administrator account was bound by the wrong person, **When** the operator recovers it on a shared deployment, **Then** a written operator runbook removes the wrong binding and records who did it, when and why. *Deferred:* BQ-19 answer A, accepted risk AR-5. On localhost in Sprint 1 the recovery is recreating the database; the runbook is due before any shared deployment, which is itself deferred (BQ-14). (BR-AUTH-64, 156; FND-31)

---

### US-S1-F02-009 - Security audit of identity events without leaking secrets (Priority: P2)

A security reviewer can reconstruct who was provisioned, bound, denied or revoked, and when, without the audit trail or the logs ever holding a credential.

**Why this priority**: BR-AUTH-86 requires auditing of bootstrap and repeat attempts. The binding flow is audited by decision (DEC §4.1). The no-leak rule protects every other control. Sources: BR-AUTH-86; DEC §4.1; APISPEC §11.

**Independent Test**: Run the whole S1-F02 test suite with sentinel values for every secret and token, then scan the audit table, the captured logs and every response body.

**Acceptance Scenarios**:

##### AC-S1-F02-009-01 (positive · BR)

**Given** the operations of this feature (bootstrap success and rejection, seed creation, identity binding and decline, session revocation caused by deactivation), **When** each runs, **Then** one audit event records its actor type (USER, SYSTEM, SEED or BOOTSTRAP), the actor account only when the actor type is USER, the target, the outcome and the time. (BR-AUTH-86; DEC §4.1, §4.5; ERD1 §7 `audit_event`; FND-32)

##### AC-S1-F02-009-02 (security · TECHNICAL)

**Given** sentinel values for the Google client secret, authorization code, ID token, PKCE verifier, DMS credential, refresh credential and signing key, **When** the full test suite runs, **Then** none of these values appears in any audit row, captured log line (at every level enabled in `local` and `default`) or response body. (APISPEC §11 "Do not log OAuth client secrets, DMS tokens, signing keys or database passwords.")

---

### US-S1-F02-004 - Controlled staff seed for development and demo (Priority: P3)

A developer running locally gets ready-made Housing Manager and Accommodation Staff accounts for demos. Production never receives them, and seeding can never change an existing account.

**Why this priority**: The BA chose seeds over Staff provisioning for Sprint 1 (DEC Q-05, BQ-10). The seed is an accepted bypass of BR-AUTH-41 (AR-3), so its limits must be tested.

**Independent Test**: Start under `local` with the seed variables, then under `default` with the same variables, and restart each.

**Acceptance Scenarios**:

##### AC-S1-F02-004-01 (positive · DECISION)

**Given** the `local` or `shared-dev` profile and the seed variables, **When** the application starts, **Then** the Housing Manager and Accommodation Staff accounts exist, Active and with their roles, and each creation is audited as SEED. (DEC BQ-10, §4.5)

##### AC-S1-F02-004-02 (security · DECISION)

**Given** the `default` profile, or no profile, with the seed variables set, **When** the application starts, **Then** no staff account is seeded. (DEC §4.5 "Production never seeds staff"; AR-3)

##### AC-S1-F02-004-03 (negative · BR)

**Given** a seeded account already exists, **When** the application restarts with the same email but different seed roles, **Then** the account's roles, classification and binding are unchanged, and no duplicate is created. No Sprint 1 path changes the roles of an existing account. (BR-AUTH-51, 59, 30; AC-S1-F02-007-05)

---

### US-S1-F02-007 - Identity processes deferred to Sprint 2 (Priority: P3, tag SPRINT-2-CANDIDATE)

Full account administration outside the minimal Sprint 1 slice. These are recorded so they are not claimed as done in Sprint 1. Sources: DEC Q-05, §7; CSV `2,2.03,`.

**Acceptance Scenarios**:

##### AC-S1-F02-007-01 (deferred)

**Given** a System Administrator, **When** a Staff account is provisioned through the application, **Then** the PR-AUTH-03 rules apply. *Deferred:* PR-AUTH-03 is Sprint 2 (DEC Q-05); CF-F02-2. (BR-AUTH-41–47)

##### AC-S1-F02-007-02 (deferred)

**Given** a System Administrator, **When** an account's roles are changed, **Then** PR-AUTH-06 applies, including last-administrator protection and auditing of previous and new roles. *Deferred:* PR-AUTH-06 is Sprint 2. (BR-AUTH-30–35, 48, 56, 65, 66)

##### AC-S1-F02-007-03 (deferred)

**Given** a CSV or XLSX student import, **When** it runs, **Then** PR-AUTH-08 Method B applies: partial success, duplicate handling, history, and 90-day error-detail purge. *Deferred:* bulk import, import history and the 90-day retention are Sprint 2 candidates. (BR-AUTH-95, 97–137)

##### AC-S1-F02-007-04 (deferred)

**Given** a wrong identity binding is detected at check-in, **When** the approved correction procedure runs, **Then** the binding becomes BLOCKED, the account is restored to its rightful owner, and every step is audited. *Deferred:* Sprint 2 (DEC BQ-15, BQ-16, §4.9). (BR-AUTH-156, 157, 160, 161)

##### AC-S1-F02-007-05 (deferred)

**Given** an account with two open sessions, **When** an actual role change commits, **Then** both sessions are rejected on their next request and the user must sign in again with the new permissions. **When** the requested roles equal the current roles, **Then** no session is invalidated. *Deferred:* no Sprint 1 path changes an existing account's roles (AC-S1-F02-004-03); PR-AUTH-06 is Sprint 2. (BR-AUTH-31, 32, 33, 34; AUTH §7.4 "Requested roles are unchanged")

##### AC-S1-F02-007-06 (deferred)

**Given** two Active System Administrators, **When** one is deactivated while the other's System Administrator role is removed at the same moment, **Then** at least one Active System Administrator remains. *Deferred:* role removal is Sprint 2. (BR-AUTH-65, 67; FND-31 "mixed test")

---

### Edge Cases

- **Google returns a different email for a bound user** (the user renamed their Google address). The binding by (`iss`, `sub`) still resolves the account. The login email is not silently updated.
- **Clock skew** between DMS and Google when checking ID-token expiry. The tolerance is part of SD-01; it must be small and fixed, never unlimited.
- **Two browser tabs refreshing at once** would trip refresh-reuse detection (ERD1 §11). Handled under SD-03; until then no refresh exists.
- **Sign-in completes after the account is reactivated.** A session created in a race with deactivation must not revive (AUDIT §11, FND-37 re-check F4).
- **Callback replay** (the same authorization response used twice). Rejected under AC-S1-F02-002-04 and 002-14.
- **Bootstrap email with surrounding spaces or different case.** Trimmed and compared case-insensitively (AC-S1-F02-001-06, 006-04).
- **Deactivating an account that holds System Administrator and another staff role.** Last-administrator protection still applies (AC-S1-F02-008-01).
- **Background polling only.** The session expires at 30 minutes (AC-S1-F02-003-02).
- **Error wording on denied sign-in.** Whether the message distinguishes "no account", "Inactive" and "no role" is a UX and enumeration decision under SD-06. Until it is decided, all three show the same generic denial.

## Requirements *(mandatory)*

### Functional Requirements

**Sign-in and eligibility (PR-AUTH-01)**

- **FR-001**: New DMS sessions MUST be established only through Google sign-in followed by resolution of a pre-existing local account. No account is ever created by sign-in. *(AC-S1-F02-002-01, 002-02; BR-AUTH-01, 02, 73, 87–89)*
- **FR-002**: Only Active accounts with at least one valid role MUST receive a session. The check MUST hold even when deactivation races sign-in. *(AC-S1-F02-002-03, 002-08; BR-AUTH-03, 27)*
- **FR-003**: DMS MUST validate the Google response's issuer, audience, signature, expiry and request integrity, and reject cancellations and failures without a session. *(AC-S1-F02-002-04, 002-11 to 002-15; BR-AUTH-06, 76)*
- **FR-004**: A bound account MUST be resolved only by (`iss`, `sub`). One identity MUST belong to at most one account, including Inactive accounts. The first-binding rule is blocked (FND-35). *(AC-S1-F02-002-05 to 002-07, 002-16; BR-AUTH-05, 72, 154, 155)*
- **FR-005**: Roles MUST come only from DMS records. A Google token MUST never be accepted as a DMS credential. *(AC-S1-F02-002-17, 002-18; BR-AUTH-02, 49)*
- **FR-006**: There MUST be no local password mechanism of any kind, including during a Google outage. A Google outage MUST block new sign-ins but MUST NOT end existing sessions. *(AC-S1-F02-002-09, 002-10; BR-AUTH-78–82)*

**Sessions and logout (PR-AUTH-02)**

- **FR-007**: Each session MUST expire after 30 consecutive minutes without meaningful activity, with its own timer. Background requests and refreshes MUST NOT extend it. No absolute lifetime is imposed. *(AC-S1-F02-003-01 to 003-03, 003-12; BR-AUTH-16–24)*
- **FR-008**: Logout MUST end only the current session, take effect on the next request, leave the Google session alone, and never be reported as successful when it failed. *(AC-S1-F02-003-04, 003-09 to 003-11; BR-AUTH-12–15, 23)*
- **FR-009**: Revocation MUST be durable against concurrent activity updates. *(AC-S1-F02-003-06; BR-AUTH-14, 26)*
- **FR-010**: Refresh, CSRF and cross-origin rules MUST follow SD-03 and SD-05 once approved. *(AC-S1-F02-003-05, 003-07, 003-08)*

**Initial administrator and seeds (PR-AUTH-07)**

- **FR-011**: Exactly one initial System Administrator MUST be created, once, from the start-up environment, audited, with no other path to create or promote an administrator. *(AC-S1-F02-001-01 to 001-06; BR-AUTH-83–86)*
- **FR-012**: Staff seeds MUST exist only in `local` and `shared-dev`, MUST be audited, and MUST never change an existing account. *(AC-S1-F02-004-01 to 004-03)*

**Authorization**

- **FR-013**: Every operation MUST check both the operation permission and the record scope. System Administrator MUST NOT inherit housing or accommodation rights. *(AC-S1-F02-005-01 to 005-06; BR-AUTH-04, 49, 54; MATRIX)*
- **FR-014**: Security error responses MUST follow the agreed envelope once SD-06 is decided. *(AC-S1-F02-005-07)*

**Account invariants**

- **FR-015**: Classification, role compatibility, role uniqueness, at-least-one-role, case-insensitive email uniqueness and identity immutability MUST hold on every path, enforced in the database wherever possible. *(AC-S1-F02-006-01 to 006-06)*
- **FR-016**: No operation may leave DMS without an Active System Administrator, including under concurrency. *(AC-S1-F02-008-01 to 008-03; BR-AUTH-63–67)*

**Audit**

- **FR-017**: Identity events MUST be audited with actor type, and no credential or secret may appear in audit, logs or responses. *(AC-S1-F02-009-01, 009-02)*

**Deferred (Sprint 2)**

- **FR-018**: Staff provisioning, role management, bulk import, wrong-binding correction, role-change revocation and the mixed last-administrator race are deferred and MUST NOT be reported as done in Sprint 1. *(AC-S1-F02-007-01 to 007-06)*

### Key Entities

- **Local account**: login email (unique, case-insensitive, across all accounts), classification (Student or Staff, immutable), Active or Inactive state, optional display name. Never deleted (BR-AUTH-68).
- **Identity binding**: the link between an account and a Google identity (`iss`, `sub`), with the email seen at binding and the binding time. At most one live binding per account and per identity. A binding is never edited (BR-AUTH-154, 155).
- **Role and role assignment**: six fixed roles (AUTH §1.4). An assignment links an account to a role compatible with its classification.
- **DMS session**: one per sign-in, with its last meaningful activity time and revocation state. It is the server-side authority checked on every request.
- **Refresh credential**: **PROVISIONAL** until SD-03 (FND-24; ERD analysis row 7).
- **Bootstrap marker**: records that initial administrator provisioning completed.
- **Audit event**: actor type, optional actor account, target, outcome, reason, old and new values, time (shared with S1-F01).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: **0** sessions result from sign-in attempts by unknown, Inactive or role-less accounts, or from rejected Google responses, across every negative scenario in this spec.
- **SC-002**: After logout, **0** requests made with that session's credential are accepted, while **100%** of requests on the user's other sessions still succeed.
- **SC-003**: With simulated time, sessions are accepted at 29 minutes 59 seconds and rejected at 30 minutes 1 second of inactivity in **100%** of runs. Background-only traffic never keeps a session alive past 30 minutes.
- **SC-004**: In at least 50 repeated runs of the two-administrator race, at least one Active System Administrator remains **every time**.
- **SC-005**: **0** occurrences of any sentinel credential or secret in audit records, logs or responses across the full test suite.
- **SC-006**: **0** password-related operations appear in the published API document.
- **SC-007**: A provisioned and bound student goes from the login page to their own home view in **under 1 minute**, excluding the time spent at Google.

## Assumptions

- **Provider.** Pending CF-21. Until then, Google OpenID Connect stands in for the university SSO (GAP-AUTH-01: "Use Google SSO for now as proof of concept"; BAREADME). FND-18 (diagrams say "HUST SSO") is not an instruction.
- **Technology** follows Constitution Principle IV (`[ENG]`). This spec names no library. The DEC §4.1 references to specific framework classes are proposals for SD-01 to SD-05.
- **Student manual creation and deactivation/reactivation** are specified in S1-F03 (US-S1-F03-001, US-S1-F03-004). This feature owns only the cross-cutting identity, session, last-administrator and role invariants they rely on.
- **Meaningful activity** means an authenticated request that is not marked as background and is not a credential refresh (DEC BQ-02). The marking mechanism is SD-04.
- **"Valid role"** (BR-AUTH-03) means a role compatible with the account's classification, from the six fixed roles.
- **Local only.** Sprint 1 runs on localhost (BQ-14). Shared-dev and production apply later; the profile rules still hold.
- **Two-administrator states** exist in Sprint 1 only as test fixtures, because no Sprint 1 operation creates a second administrator.

## Non-goals

Out of scope for S1-F02:

- Staff provisioning (PR-AUTH-03) and role assignment or revocation (PR-AUTH-06) through the application: Sprint 2 (CF-F02-2).
- Bulk CSV/XLSX import, import history and 90-day error retention: Sprint 2 candidates, **not** claimed in Sprint 1.
- The wrong-binding correction procedure (DEC §4.9): Sprint 2.
- Student profile search and editing (S1-F03) and building, room and dashboard behavior (S1-F04, S1-F05). This feature only states which roles may reach them.
- University SSO account management, single logout from Google, and synchronization of Google account status (BR-AUTH-74, 77 are scope exclusions).
- Choosing token algorithms, cookie attributes, CSRF or CORS details here. They are SD-01 to SD-06.
- Restoring, keeping or renaming the Auth stub classes described in `auth/README.md`. They do not exist.

## Dependencies

- **Upstream**: S1-F01 (HTTP conventions, security baseline that denies everything, migrations, audit, business calendar, module rules).
- **Sibling**: S1-F03 uses this feature's sign-in, sessions, deactivation-revocation and last-administrator protection.
- **Decisions**: SD-01 to SD-06; CF-21 (BQ-20 reversal; follow-ups BQ-25–BQ-30); C2 (A-3 rejected, needs the identity revision); C4 (this spec's sequence proposal); C6 (human review of FND-37, 38 and of ERD1 revision 2.1).

## Owner decisions preventing `ready`

| # | Decision needed | Affects | Owner |
| --- | --- | --- | --- |
| D-1 | Review and approve this spec's US and AC wording, and record a verifiable `approval_ref` per AC | All ACs | PO / BA, architect |
| D-2 | ~~Settle BR-AUTH-42, 84 and 92 against first-sign-in binding~~ **Answered 2026-11-21 (BQ-20): premise rejected; replaced by D-9.** | — | BA |
| D-3 | Approve or replace the delegated proposals for SD-01 to SD-06, including owner sign-off on refresh credentials (FND-24) | AC-S1-F02-002-14, 002-19, 003-05, 003-07, 003-08, 005-07; all sign-in, session and credential code | Owner, architect, frontend lead |
| D-4 | Human review (C6) of FND-37, FND-38 and ERD1 revision 2.1 identity tables and §11 protocol | AC-S1-F02-002-08, 003-06; the identity changesets | Human reviewer |
| D-5 | ~~Define the Sprint 1 recovery for a wrongly bound sole administrator~~ **Answered (BQ-19 A, AR-5).** | AC-S1-F02-008-03 (now deferred) | BA, owner |
| D-6 | Confirm that Staff provisioning and role management stay in Sprint 2 (DEC Q-05) despite the brief's request for a minimal Staff workflow; or pull PR-AUTH-03 into Sprint 1, which would add a new story and supersede AC-S1-F02-007-01 | AC-S1-F02-007-01 | Owner, BA |
| D-7 | Approve moving the two-administrator race from AC-S1-F03-004-05 to AC-S1-F02-008-02 (same behavior, now owned by the identity feature), or keep both | AC-S1-F03-004-05, AC-S1-F02-008-02 | PO / BA |
| D-8 | ~~Confirm A-3 and A-5~~ **Answered (BQ-22):** A-5 confirmed; A-3 rejected (full name, never a nickname) | Identity changesets | BA / team |
| D-9 | Owner confirms or rejects the BQ-20 reversal (CF-21: email and password sign-in, Google as an extra or linked method, profile approval), and the BA answers BQ-25–BQ-30 in `ask4.md`. A confirmation also needs a Constitution III amendment and an Auth v0.3 revision. | AC-S1-F02-001-04, 002-01, 002-05, 002-07, 002-09, 002-10; AC-S1-F03-001-01, 001-07; every sign-in story | Owner, BA |

## Open items (not solved here)

| ID | Item | Source | Handling |
| --- | --- | --- | --- |
| OI-1 | Whether denial messages distinguish unknown, Inactive and role-less accounts (enumeration risk against helpfulness) | AUTH §2.4 "Deny access"; SD-06 | Same generic denial until decided |
| OI-2 | Exact meaning of "SSO identity cannot be verified" (AUTH §4.5, §8.4) under AR-1 | FND-35 | Waits on D-2 |
| OI-3 | GAP-AUTH-06: an active DMS session may outlive a disabled Google account | AUTH §12 | Accepted provisional risk; security review required by the BA source |
| OI-4 | Whether `GET /api/me` (role-based home) is the agreed contract | WBS 1.06; SD-06 | PROPOSAL |

## Traceability

**Registry.** `docs/traceability/registry.json` holds every US and AC above with the statuses shown: `draft`, `blocked` with `blocked_by`, or `deferred` with a `reason`. Code, test, database, design and delivery links are **empty**, because no asset exists. Story US-S1-F02-007 also carries WBS 2.03 as its boundary row.

**Links to add only when each asset exists:**

| Asset | AC |
| --- | --- |
| Identity changesets (`user_account`, `account_identity`, `role`, `account_role`, `dms_session`, `system_bootstrap`) | US-S1-F02-006, 008; AC-S1-F02-002-06, 001-03 |
| `refresh_token` changeset | AC-S1-F02-003-05, only after SD-03 |
| Sign-in, session and logout code | US-S1-F02-002, 003 |
| Bootstrap and seed code, profile files | US-S1-F02-001, 004 |
| Approved PR-AUTH-01 sequence (C4) | `design_links` for US-S1-F02-002 |

**Source map:**

| Story | WBS (original CSV) | BA process and rules | Other sources | Basis |
| --- | --- | --- | --- | --- |
| US-S1-F02-001 | 1.06 | PR-AUTH-07; BR-AUTH-83–86 | DEC Q-04, §4.5; ERD1 §11 | BR |
| US-S1-F02-002 | 1.06 | PR-AUTH-01; BR-AUTH-01–06, 49, 72, 73, 76, 78–82, 87–89, 154, 155 | APISPEC §8.1 (TD-021); DEC Q-01, BQ-01, BQ-16, §4.1 | BR, DECISION |
| US-S1-F02-003 | 1.06 | PR-AUTH-02; BR-AUTH-12–24, 26, 75 | DEC Q-03, BQ-02, BQ-03, §3.2, §3.3; ERD1 §11 | BR, DECISION |
| US-S1-F02-004 | 1.06, 1.08 | BR-AUTH-30, 51, 59 | DEC Q-05, BQ-10, §4.5, AR-3 | DECISION, BR |
| US-S1-F02-005 | 1.06, 1.03 | BR-AUTH-04, 49, 54 | MATRIX; DEC §4.2; ARCH | BR, DECISION |
| US-S1-F02-006 | 1.06, 1.07 | BR-AUTH-43, 51, 53, 55, 56, 58–61, 143–146, 154–156 | ERD1 §7, §12 | BR |
| US-S1-F02-007 | 1.06, 2.03 | PR-AUTH-03, 06, 08 (Method B); BR-AUTH-30–35, 41–48, 56, 65–67, 95, 97–137, 156–161 | DEC Q-05, §4.9, §7 | BR (deferred) |
| US-S1-F02-008 | 1.06 | PR-AUTH-04; BR-AUTH-63, 64, 67 | ERD1 §11, §12; AUDIT FND-31 | BR |
| US-S1-F02-009 | 1.06 | BR-AUTH-86 | DEC §4.1, §4.5; APISPEC §11; ERD1 §7 | BR, TECHNICAL |

No BR ID was invented. BR-AUTH-08 to 10 (defined only in the DOCX exemplar) and BR-AUTH-147 to 174 (texts missing) are not used.
