# Feature Specification: S1-F02 Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning

> Sprint 2 source update, 2026-12-02: Accommodation Staff replaces Housing Manager for profile approval. WBS 2.03 adds reasoned account administration, one-hour emailed temporary passwords, inbox-confirmed replacements, Google linking and self-service Forgot password with independent shared limits. Preserve original Sprint 1 AC wording and evidence until replacement implementation contracts and ACs are reviewed. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/sprint1-preflight` (spec directory `specs/002-identity-session`; the registry's `spec_path` already points here)

**Created**: 2026-11-21. **Revised**: 2026-11-21 (revision 2 after BA rounds 5 and 6; revision 2.1 after round 7).

**Status**: Approved. All 73 Sprint 1 ACs are `ready` (`backend/docs/reviews/sprint1/05-approval-record.md` item 10, 2026-11-21); the others are `deferred` or `superseded`. SD-03 to SD-06 approved by the owner (DEC §2.6).

**Input**: User description: "Specify feature S1-F02, Google login, local account eligibility, DMS application sessions and minimum administrator provisioning. Trace every statement to PR-AUTH and BR-AUTH IDs." Revised after the owner replaced Google-only sign-in with email and password (BQ-25).

**Governing documents**:

- Constitution: `.specify/memory/constitution.md`, version 2.0.1 (2.0.0 accepted by the owner on 2026-11-21; the 2.0.1 wording fixes await approval in the same PR).
- Design gate: `backend/docs/reviews/sprint1/04-design-gate.md` (S1-F02 row; §3.1; §5.1)
- Trace registry: `docs/traceability/registry.json`

This spec is the canonical owner of the US and AC wording below. BR and PR wording stays in the original BA file, cited by ID only.

**Abbreviations used for sources** (all paths repository-relative):

| Short name | Path |
| --- | --- |
| AUTH | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md` (v0.3, "Draft, pending BA review") |
| BAREADME | `backend/docs/ba/README.md` §Confirmed decisions (owner, 2026-11-11) |
| MATRIX | `backend/docs/ba/access-control-matrix.md` (owner-approved) |
| APISPEC | `backend/docs/conventions/api-specification.md` |
| ARCH | `backend/docs/architecture.md` |
| DEC | `backend/docs/reviews/sprint1/01-ba-decisions.md` (rounds 1–6) |
| AUDIT | `backend/docs/reviews/sprint1/01-diagram-audit.md` |
| ERD1 | `backend/docs/design/erd-v1.md` (revision 3, draft) |
| CSV | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |

## Source and design gate

**Source discovery.** The Auth source was located through `backend/docs/reviews/sprint1/00-source-inventory.md` (SRC-06). There is no root `docs/` copy and no `docs/spec-kit-inputs/`. WBS rows come from the committed CSV: `2,1.06,` (in scope), `2,1.07,` (student profiles) and `2,2.03,` (boundary).

**Repository state.** No backend code exists (`00-source-inventory.md` §1.1). `backend/docs/auth/README.md` and ARCH describe Auth stub classes and bootstrap security code. **None of them exist.** This spec does not claim, keep or rename any stub.

**Required gate inputs.**

| Input | State |
| --- | --- |
| AUDIT | Present |
| `02-independent-counter-review.md` | **Absent.** Its role is filled by AUDIT §5 and §11. ERD1 revisions 2.1 to 3 have **not** been re-checked independently. |
| `03-design-decisions.md` | **Absent.** Its role is filled by DEC. |
| Gate verdict for S1-F02 | `04-design-gate.md` §2: **BLOCKED** for the identity and session schema and the sign-in code. Spec and plan may proceed. |

**P0 and P1 findings.** No P0 exists. FND-37 and FND-38 (P1) are "addressed in text" by AI self-review plus a same-family check, which keeps them open (condition C6). AC-S1-F02-011-09 and AC-S1-F02-003-06 are `blocked` by them. FND-06 (P1, the legacy ERD does not make the Google subject unique) applies only to Google linking, which is now Sprint 2.

### Decision history that shapes this revision

| Round | Decision | Effect |
| --- | --- | --- |
| 1 (Q-01, Q-02) | Google-only sign-in, binding by email at first sign-in | **Superseded** by round 6 |
| 5 (BQ-20) | The BA rejected the premise of the binding question and asked for email and password sign-in, a personal Google account as an extra or linked method, and manager-approved student profiles (conflict CF-21) | Resolved in round 6 |
| 6 (BQ-25) | **The owner confirmed the BQ-20 model** ("A. Chấp nhận cách mới", "Chủ dự án") | Replaces the 2026-11-11 identity-provider decision and Q-01 |
| 6 (BQ-26) | Students **register themselves** with email and password; administrators do not pre-create student accounts | Replaces PR-AUTH-08 Method A |
| 6 (BQ-27) | Password policy, change, administrator reset, lockout; session rules unchanged | US-S1-F02-011, 012 |
| 6 (BQ-28) | Google is linked later from a signed-in session; any Google email; no unlinking | US-S1-F02-014 (Sprint 2); AR-1 retired |
| 6 (BQ-29) | Profile approval for Student accounts only, by a Housing Manager; before approval only own profile, password change and logout | US-S1-F02-013 |
| 6 (BQ-29g) | Profile approval replaces the identity check at check-in | AC-S1-F02-007-04 superseded |
| 6 (BQ-30) | Sprint 1: password sign-in, change, administrator reset, profile approval, sessions. Sprint 2: Google linking and sign-in, reset by email | US-S1-F02-002, 014 deferred |
| 6 (BQ-23, BQ-24) | Staff seeds stay; Staff provisioning is Sprint 2. The last-administrator race moves here from S1-F03 | AC-S1-F02-007-01 deferred; AC-S1-F03-004-05 superseded |
| 7 (BQ-31–BQ-35) | Anyone may register; recovery when someone registers with another person's email (AR-6); bootstrap password from the environment; student import dropped; duplicate email reported plainly with a rate limit (AR-7) | AC-S1-F02-010-06 to 010-08, 010-10, 010-11, 001-07; AC-S1-F02-007-03 superseded |

**Auth v0.3 is not yet revised.** BR-AUTH-01, 05, 42, 46, 73, 78, 79, 80, 84, 90, 91, 92, 94 and 138 assume SSO-only sign-in or administrator provisioning of students, and BR-AUTH-95 and 97–137 describe the dropped CSV import (BQ-34). They are `disputed` in the registry until the BA revises Auth v0.3. ACs below cite them only where the rule still holds in substance, and new behavior is cited to its DEC decision (basis DECISION). No BR ID is invented.

**Source conflicts.**

| ID | Conflict | Handling |
| --- | --- | --- |
| CF-F02-1 | Verified SSO identity at provisioning (BR-AUTH-42, 84, 92) against binding at first sign-in (FND-35) | **Resolved** by BQ-25 and BQ-28: there is no SSO identity at provisioning; identity verification is profile approval. AC-S1-F02-001-04 and 002-05 are `superseded`. |
| CF-F02-2 | The brief asked for minimal Staff provisioning in Sprint 1 | **Resolved** by BQ-23 A: development seeds in Sprint 1; PR-AUTH-03 in Sprint 2, required before any shared deployment. |
| CF-F02-3 | WBS 1.06 "change password", "Passwords hashed"; WBS 2.03 "password change works" | **Reversed** by BQ-25: these clauses are now in scope (US-S1-F02-011, 012). AC-S1-F02-002-10 is `superseded`. |
| CF-21 | Google-only sign-in against email and password | **Resolved** by the owner (BQ-25). Constitution amendment 2.0.0 drafted. |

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

Conceptual notation is not a physical schema. A crow's-foot "UK" or an entity box does not by itself fix a column, an index or a lock. ERD1 §7 and §11 state the physical rules; they are a draft pending C6.

| # | Topic | D-03 walk | Counterexample | ERD1 revision 3 | Verdict |
| --- | --- | --- | --- | --- | --- |
| 1 | Student or Staff classification | N-01 `account_type` is unconstrained. E-05 and E-04 put no classification guard on N-05. E-09 lets any account hold a STUDENT row. | A self-registered account receives HOUSING_MANAGER through N-05, or a Staff account gets an N-08 row (FND-08, FND-09). | Composite foreign keys on `account_role`; `student.classification = 'STUDENT'`; registration always creates STUDENT (§12) | **D-03 fails. ERD1 passes on paper** (C6). AC-S1-F02-006-01, 010-04. |
| 2 | Password credential | N-01 has **no password column**. D-03 was drawn for SSO-only sign-in. | Using D-03 leaves nowhere to store a hash, a failure count or a forced-change flag. | `password_hash`, `failed_login_count`, `locked_until`, `must_change_password`, `password_changed_at` | **D-03 is obsolete for this model.** US-S1-F02-011, 012. |
| 3 | Identity verification | N-01 `sso_verified_at` assumes verification of an SSO identity before use (BR-AUTH-42, 84, 92). N-08 has no state. | Under BQ-29, verification means a Housing Manager approves the profile. D-03 cannot tell a pending profile from an approved one, so a student would get full access at once. | `student.profile_status` PENDING, APPROVED, REJECTED, with reviewer and reason | **D-03 fails. ERD1 passes on paper.** US-S1-F02-013. |
| 4 | Uniqueness of a linked Google identity (Sprint 2) | N-01 `sso_subject` has no UK (FND-06, P1). | Two accounts share one Google subject; a Google sign-in resolves an arbitrary one. | `account_identity` unique (`iss`, `sub`) and unique `account_id`; rows never updated (no unlinking) | **D-03 fails. ERD1 passes on paper.** AC-S1-F02-002-06, 014-01. |
| 5 | Role-assignment history and revocation | N-05 keeps `assigned_at` and `revoked_at` but has no uniqueness rule. | Two live N-05 rows for one role, or a query that forgets `revoked_at IS NULL` and keeps a revoked role effective. | `account_role` primary key (`account_id`, `role_code`); revocation deletes the row; history only in `audit_event` (BR-AUTH-35) | **FND-44 (P3).** No Sprint 1 path changes roles (AC-S1-F02-004-03). |
| 6 | Role-permission map and revocation | E-01, E-02 make permissions runtime data with no revocation time on N-04. | A revoked role stays usable while a credential that carries it as a claim is still valid. | No PERMISSION tables; map in code (ERD1 §9) | **FND-45 (P2).** DMS records are the only authority for roles (AC-S1-F02-005-01, 006-01); claim content is SD-03. |
| 7 | Session identity | E-03 to N-06 gives a per-session row; N-01 `auth_version` allows a global revoke counter. | Logout by bumping `auth_version` ends **all** sessions (against BR-AUTH-23); logout by expiry alone does not take effect until expiry (against BR-AUTH-12, 14). | `dms_session` per session, checked on every request | **Pass**, provided every request is checked server-side (AC-S1-F02-003-09). |
| 8 | Refresh token | E-10 to N-07 is drawn as if decided. | Adopting N-07 because it is drawn fixes a lifecycle the owner deferred. | `refresh_token` (DEC Q-03; SD-03 approved 2026-11-21, which closes FND-24) | **Approved** (SD-03); mandatory, because the access JWT lives 10 minutes. AC-S1-F02-003-05 is `blocked` only by FND-38 (C6). |
| 9 | Actorless bootstrap and anonymous registration audit | E-07 is zero-or-one at USER_ACCOUNT (AUDIT R-01). No bootstrap marker (FND-10). | A NOT NULL actor forces a fake self-reference for bootstrap; a registration has no signed-in actor either. | `system_bootstrap`; `audit_event.actor_type` BOOTSTRAP, SEED, SYSTEM, USER with a CHECK (FND-32) | **ERD1 passes on paper.** AC-S1-F02-001-01, 009-01. |
| 10 | Import-error retention | E-11 to N-10; N-09 has no "errors expired" state (FND-11). | Import History cannot say whether errors expired or never existed (BR-AUTH-137). | Not in ERD1 | **Out of Sprint 1; fate open (BQ-34).** AC-S1-F02-007-03. |
| 11 | Atomic last-administrator protection | Not expressible in any ERD. | Two administrators deactivate each other at the same moment and both commit (BR-AUTH-67). | ERD1 §11 lock order; READ COMMITTED; fresh count | **Design text only** (FND-31). AC-S1-F02-008-02. |
| 12 | Login lockout under concurrency | Not in D-03. | Ten parallel wrong passwords each read count 4 and each write 5, so the lock arrives late or never. | One conditional increment that returns the new count (ERD1 §11) | **ERD1 passes on paper.** AC-S1-F02-011-05. |

**Gate ID.** These verdicts are registered in `04-design-gate.md` (S1-F02 row; FND-44, FND-45; SD-01 to SD-06).

### Security decisions that block executable sign-in

**Update 2026-11-21: SD-03 to SD-06 are APPROVED by the owner (DEC §2.6), as written in [research.md](research.md) Part A; SD-06 also by the frontend lead.** SD-01 and SD-02 remain open for Sprint 2. Original text: DEC §3–§4.1 held BA-delegated proposals, binding only once the owner approved them.

| ID | Decision | Proposal on file (SD-03 to SD-06 approved 2026-11-21; SD-01, SD-02 open) | Blocks |
| --- | --- | --- | --- |
| SD-01 | Google callback route and response mode; `state`, `nonce`, PKCE | DEC §4.1 "Sign-in" | Google sign-in and linking (Sprint 2); AC-S1-F02-002-14 |
| SD-02 | Post-login redirect policy for the Google flow | DEC §4.1 | AC-S1-F02-002-19 (Sprint 2) |
| SD-03 | DMS credential: algorithm and allowlist, key storage and rotation, claims, access lifetime; refresh credential and its rotation and revocation | DEC Q-03, §4.1 "Access JWT", "Refresh"; ERD1 §11 | AC-S1-F02-003-05; the `refresh_token` changeset; every credential-issuing endpoint, including password sign-in |
| SD-04 | Server-side session model for the 30-minute rule with immediate revocation; marking background requests | DEC §4.1; BQ-02 | Session code for US-S1-F02-003 |
| SD-05 | Browser transport and storage of credentials; CSRF, including for the sign-in and registration requests; CORS allowlist | DEC Q-03, §3.2, §3.3 | AC-S1-F02-003-07, 003-08 |
| SD-06 | API and frontend contract: routes, DTOs, error codes, 401 and 403 bodies | DEC Q-16; route proposals below | AC-S1-F02-005-07 |

**Rejected interpretation.** A purely stateless JWT, where logout only deletes the client's copy and the server accepts the credential until it expires, does **not** satisfy BR-AUTH-12, 14, 16, 26 or 31, nor BQ-27b (sign out other sessions on password change). Any SD-03 or SD-04 proposal must pass AC-S1-F02-003-09 and AC-S1-F02-012-01.

### Feature-level sign-in sequence (condition C4)

**Approved 2026-11-21** (approval record item 4). Business-level; every mechanism step names the SD item that decides it. It supersedes diagrams D-11 and D-12 (FND-25).

1. **Register** (students only): email and password → Student account, Active, Student role, profile not submitted (US-S1-F02-010).
2. **Sign in**: email and password. Unknown email and wrong password get the same answer; five consecutive failures lock password sign-in for 15 minutes (US-S1-F02-011).
3. DMS checks the account is Active and holds a valid role, then creates a server-side session and issues its own credential (SD-03, SD-04).
4. If the password is temporary (bootstrap or administrator reset), the user may only change it or sign out (AC-S1-F02-011-07).
5. A student whose profile is not APPROVED may only view, edit and submit their own profile, change the password and sign out (US-S1-F02-013).
6. A Housing Manager approves the profile; the student's full Student permissions apply from the next request.
7. Sprint 2: the signed-in user links a Google account and may then sign in with Google (US-S1-F02-014, 002).

### User-facing routes

**Agreed 2026-11-21** with the owner and the frontend lead (SD-06, DEC §2.6). The current routes are summarized below and defined in [contracts/identity-api.yaml](contracts/identity-api.yaml). The 26 November resource-path update moved the administrator password reset under `/api/accounts`.

| Purpose | Route | Status |
| --- | --- | --- |
| Register a student account | `POST /api/auth/register` | AGREED |
| Sign in with email and password | `POST /api/auth/login` | AGREED |
| Log out of the current session | `POST /api/auth/logout` → 204 | AGREED |
| Change own password | `POST /api/me/password` | AGREED |
| Administrator reset to a temporary password | `POST /api/accounts/{accountId}/password-reset` | AGREED |
| Current account, roles and profile state | `GET /api/me` | AGREED |
| View, edit and submit own student profile | `GET`, `PUT /api/me/student-profile` | AGREED |
| List pending profiles; approve; reject | `GET /api/student-profiles?status=PENDING`; `POST …/{accountId}/approve`; `POST …/{accountId}/reject` | AGREED |
| Refresh the DMS credential | `POST /api/auth/refresh` | AGREED |
| Google linking and sign-in | Sprint 2 | — |

## User Scenarios & Testing *(mandatory)*

Personas: **Prospective student** (not yet registered); **Student**; **Staff** (Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff); **System Administrator**; **Technical Operator** (AUTH §1.3); **Security reviewer**; **Developer** (seed data). Test-only fixtures may create states that no Sprint 1 operation can reach, such as two System Administrators. Every such case says so. All time-dependent cases use the injectable clock of S1-F01.

### US-S1-F02-010 - Student self-registration (Priority: P1)

A student creates their own DMS account with an email address and a password, without waiting for an administrator.

**Why this priority**: It is the only way a student account comes into existence (BQ-26). Sources: DEC BQ-26, BQ-27a, BQ-31, BQ-32, BQ-35, §4.10; BR-AUTH-58, 61, 93, 96, 141, 143–146.

**Independent Test**: Register with a fresh email; register again with the same email in another case; register with weak passwords and with forged fields; check accounts, roles and audit rows.

**Acceptance Scenarios**:

##### AC-S1-F02-010-01 (positive · DECISION)

**Given** no account uses email E, **When** a person registers with E and a password that meets the policy, **Then**:

- one account is created, classified Student, Active, holding only the Student role;
- its profile is not submitted, so it has only the pre-approval permissions (AC-S1-F02-013-01);
- the password is stored only as a one-way hash;
- the registration is audited.

(DEC BQ-26; BR-AUTH-58, 61, 93, 96)

##### AC-S1-F02-010-02 (negative · BR)

**Given** an account, Active or Inactive, with email `a@x.com`, **When** someone registers with ` A@X.com `, **Then** registration is rejected and no account is created or changed. The database also refuses a direct insert that differs only in case. (BR-AUTH-143, 144, 145, 146)

##### AC-S1-F02-010-03 (negative · DECISION)

**Given** a registration, **When** the password has fewer than 8 or more than 64 characters, or is on the common-password list, **Then** registration is rejected. A password without upper case, digits or symbols but of valid length is accepted. (DEC BQ-27a)

##### AC-S1-F02-010-04 (negative · BR)

**Given** a registration request, **When** it tries to set the classification, a role, the account status or the profile-approval state, **Then** the request is rejected with an error and nothing is created. A self-registered account is never Staff. (BR-AUTH-58, 60; DEC BQ-26)

##### AC-S1-F02-010-05 (negative · BR)

**Given** a registration with a missing or malformed email or a missing password, **When** it is submitted, **Then** it is rejected and nothing is created. (BR-AUTH-141)

##### AC-S1-F02-010-06 (positive · DECISION)

**Given** an email in any domain, including personal mailboxes, **When** a person registers with it, **Then** registration is accepted subject to the other rules; no domain list is applied. (DEC BQ-31)

##### AC-S1-F02-010-07 (positive · DECISION)

**Given** account X registered with email E by someone other than E's owner, **When**:

1. a Housing Manager rejects X's profile with a reason;
2. a System Administrator changes X's email to an unusable value and deactivates X;
3. the owner of E registers with E;

**Then** step 3 succeeds, X keeps its history, and each step is audited with actor, time and reason. (DEC BQ-32, AR-6; BR-AUTH-143, 144; AUTH §10.4 "University email | View only | May correct")

##### AC-S1-F02-010-08 (negative · DECISION)

**Given** an email already used by any account, **When** someone registers with it, **Then** registration is rejected with a message stating that the email is already in use, and nothing is created or changed. (DEC BQ-35, AR-7)

##### AC-S1-F02-010-09 (positive · DECISION)

**Given** a successful registration, **When** it completes, **Then** no session is opened; the person signs in with the new credentials. (DEC §4.10)

##### AC-S1-F02-010-10 (deferred)

**Given** a new registration, **When** it completes, **Then** the account cannot be used until the person proves ownership of the email through a code or link sent to it. *Deferred:* Sprint 2 (BQ-32).

##### AC-S1-F02-010-11 (boundary · DECISION)

**Given** the configured registration limit per source address and time window (*proposal:* 10 per hour), **When** a source address exceeds it, **Then** further registrations from that address are refused until the window passes on the injectable clock, and other addresses are unaffected. (DEC BQ-35)

---

### US-S1-F02-011 - Sign in with email and password (Priority: P1)

A registered user signs in with their email and password and reaches the home view for their role. Guessing is slowed down, and nobody can learn from the answers which emails have accounts.

**Why this priority**: The main sign-in method (BQ-25). Sources: DEC BQ-25, BQ-27d, §4.10; WBS 1.06 ("Login", "Passwords hashed"); BR-AUTH-03, 27, 87.

**Independent Test**: Sign in with a correct password, a wrong one, an unknown email, an Inactive account and a role-less account; fail five times in a row and move the clock.

**Acceptance Scenarios**:

##### AC-S1-F02-011-01 (positive · DECISION)

**Given** an Active account holding a valid role, **When** the user signs in with its email (any letter case, surrounding spaces trimmed) and the correct password, **Then** a new DMS session is created, DMS issues its own credential for it (SD-03, SD-05), and the session's permissions are those of the account's DMS roles and, for a student, its profile state. (DEC BQ-25; BR-AUTH-03, 87)

##### AC-S1-F02-011-02 (negative · DECISION)

**Given** an unknown email, or a known email with a wrong password, **When** the user signs in, **Then** no session is created, and both cases return the same status code and the same body. (DEC BQ-27d)

##### AC-S1-F02-011-03 (negative · BR)

Two separate cases, each with the correct password:

- **Given** the account is Inactive, **When** the user signs in, **Then** access is denied, no session is created and the account stays Inactive. (BR-AUTH-27)
- **Given** the account is Active but holds no valid role, **When** the user signs in, **Then** access is denied and no session is created. (BR-AUTH-03; AUTH §2.4 "Local account has no valid assigned role")

##### AC-S1-F02-011-04 (boundary · DECISION)

**Given** an account with four consecutive failed sign-ins, **When** the fifth fails at time T, **Then**:

- sign-in with the **correct** password is refused at T+14:59 with the same generic response;
- it succeeds at T+15:01;
- a successful sign-in resets the failure count, so four more failures do not lock.

(DEC BQ-27d)

##### AC-S1-F02-011-05 (concurrency · DECISION)

**Given** an account with no failures, **When** ten wrong-password attempts arrive in parallel, **Then** the account is locked, and no sign-in with the correct password succeeds until 15 minutes after the fifth failure is recorded. (DEC BQ-27d; ERD1 §11 "Password sign-in failure")

##### AC-S1-F02-011-06 (security · WBS)

**Given** any account, **When** the database, logs, audit rows and every API response are inspected, **Then** the password appears only as a salted, adaptive one-way hash in the account record, and the hash itself is never returned by any API. (CSV `2,1.06,` "Passwords hashed"; DEC §4.10)

##### AC-S1-F02-011-07 (security · DECISION)

**Given** an account whose password is temporary (bootstrap or administrator reset), **When** it signs in, **Then** every operation except changing the password and logging out returns 403 until the password is changed. (DEC BQ-27c)

##### AC-S1-F02-011-08 (negative · DECISION)

**Given** a locked account, **When** an unknown email is also tried, **Then** both answers are identical, so the lock does not reveal that the account exists. (DEC BQ-27d)

##### AC-S1-F02-011-09 (concurrency · BR)

**Given** a sign-in has read the account as Active, **When** a System Administrator deactivates the account and commits first, **Then** no usable session results, and the first API call with any credential from that sign-in returns 401. The test pauses sign-in after the account read, deactivates, then resumes. Supersedes AC-S1-F02-002-08. (BR-AUTH-26, 27; AUDIT FND-37)

---

### US-S1-F02-012 - Password change and administrator reset (Priority: P1)

A user changes their own password, and a System Administrator can give a user who forgot theirs a temporary password.

**Why this priority**: WBS 1.06 "change password"; Sprint 1 has no email reset (BQ-27c). Sources: DEC BQ-27b, BQ-27c, §4.10.

**Independent Test**: Change a password with two sessions open; reset one as an administrator; try both as an unauthorized user.

**Acceptance Scenarios**:

##### AC-S1-F02-012-01 (positive · DECISION)

**Given** a signed-in user with sessions A (current) and B, **When** they change the password giving the correct current password and a valid new one, **Then** the new password works, the old one does not, session B is rejected on its next request, session A keeps working, and the change is audited. (DEC BQ-27b)

##### AC-S1-F02-012-02 (negative · DECISION)

**Given** a signed-in user, **When** they give a wrong current password, **Then** the change is rejected, nothing changes and no session is revoked. (DEC BQ-27b)

##### AC-S1-F02-012-03 (negative · DECISION)

**Given** a signed-in user, **When** the new password breaks the policy of AC-S1-F02-010-03, **Then** the change is rejected and nothing changes. (DEC BQ-27a)

##### AC-S1-F02-012-04 (positive · DECISION)

**Given** a System Administrator and a target account with open sessions, **When** the administrator resets the target's password, **Then**:

- DMS generates a temporary password and shows it once to the administrator;
- every session of the target is revoked;
- the target must change the password at its next sign-in (AC-S1-F02-011-07);
- the reset is audited without the password.

(DEC BQ-27c, §4.10)

##### AC-S1-F02-012-05 (security · DECISION)

**Given** an account that is not a System Administrator, **When** it calls the reset operation for any account, **Then** 403. **And given** a System Administrator, **When** it targets its own account, **Then** 403 and nothing changes; administrators change their own password through the normal change (AC-S1-F02-012-01). No operation lets anyone read an existing password. (DEC BQ-27c)

##### AC-S1-F02-012-06 (deferred)

**Given** a user who forgot the password, **When** they request a reset by email, **Then** a single-use, expiring reset link is sent. *Deferred:* Sprint 2 (BQ-27c, BQ-30); needs an email service.

---

### US-S1-F02-013 - Student profile submission and Housing Manager approval (Priority: P1)

After registering, a student fills in their profile. A Housing Manager checks it and approves or rejects it. Until approval, the student can do nothing else in DMS.

**Why this priority**: This is the identity verification the BA asked for (BQ-20, BQ-29); it replaces administrator provisioning and the check-in identity check. Sources: DEC BQ-29a–g, §4.10; BR-AUTH-142, 158, 159; AUTH §10.4; WBS 1.07.

**Independent Test**: Register, sign in, try a forbidden call, submit a profile, reject it, resubmit, approve it, then repeat the forbidden call and an edit of the Student ID.

**Acceptance Scenarios**:

##### AC-S1-F02-013-01 (security · DECISION)

**Given** a signed-in student whose profile is not submitted, PENDING or REJECTED, **When** they call anything other than reading their own account summary (`GET /api/me`), obtaining a CSRF token, viewing (including its change history), editing or submitting their own profile, changing their password or logging out, **Then** 403 `PROFILE_NOT_APPROVED`. The account summary and the CSRF token are technical necessities of the allowed actions, not extra permissions. (DEC BQ-29c)

##### AC-S1-F02-013-02 (positive · DECISION)

**Given** a student without an approved profile, **When** they submit Student ID and full name (required) and optionally phone, faculty, academic program, enrollment status and gender, **Then** the profile is saved as PENDING with its submission time, and the submission is audited. (DEC BQ-29e, §4.10)

##### AC-S1-F02-013-03 (negative · BR)

**Given** another student's profile that is PENDING or APPROVED with Student ID S, **When** a student submits S, **Then** the submission is rejected and nothing changes. A REJECTED profile does not reserve its Student ID. (BR-AUTH-142; DEC §4.10)

##### AC-S1-F02-013-04 (negative · DECISION)

**Given** a profile submission, **When** a required field is missing, a field exceeds its agreed length (A-5), or the enrollment status or gender is outside the agreed values (A-4), **Then** it is rejected and identifies each invalid field. (DEC BQ-22d, BQ-22e)

##### AC-S1-F02-013-05 (positive · DECISION)

**Given** a PENDING profile, **When** a Housing Manager approves it, **Then** it becomes APPROVED with reviewer and time recorded, the approval is audited, and the student's next request has full Student permissions without signing in again. (DEC BQ-29b, §4.10)

##### AC-S1-F02-013-06 (negative · DECISION)

**Given** a PENDING profile, **When** a Housing Manager rejects it without a reason, **Then** the rejection is refused. **When** they reject it with a reason, **Then** it becomes REJECTED, the student sees the reason, and the student may edit and resubmit, which makes it PENDING again, with no limit on attempts. (DEC BQ-29d)

##### AC-S1-F02-013-07 (security · DECISION)

**Given** an account holding no Housing Manager role (System Administrator, Accommodation Staff, Finance Staff, Maintenance Staff or Student), **When** it approves or rejects a profile, **Then** 403. (DEC BQ-29b; MATRIX "System Administrator does not automatically inherit")

##### AC-S1-F02-013-08 (negative · BR)

**Given** an APPROVED profile, **When** the student changes anything but the phone number, **Then** the request is rejected and the profile is unchanged; a phone change is saved. **And** no normal operation, by anyone, changes an approved Student ID. (BR-AUTH-158, 159; DEC BQ-29f; AUTH §10.4)

##### AC-S1-F02-013-09 (concurrency · DECISION)

**Given** a Housing Manager opened version V of a PENDING profile, **When** the student edits it (version V+1) before the approval is sent, **Then** the approval of V is refused as stale, and the profile stays PENDING. (DEC §4.10)

##### AC-S1-F02-013-10 (positive · DECISION)

**Given** a Staff account, **When** it signs in, **Then** it is never subject to profile approval. (DEC BQ-29a)

##### AC-S1-F02-013-11 (positive · DECISION)

**Given** a Housing Manager, **When** they open the review list, **Then** they see the PENDING profiles, oldest submission first, paginated, and can open each one. Other roles get 403. (DEC BQ-29b; APISPEC §7)

---

### US-S1-F02-003 - Session lifetime and logout (Priority: P1)

A signed-in user stays signed in while they are actively using DMS and is signed out after 30 minutes without meaningful activity. Logging out ends only the session in that browser.

**Why this priority**: Explicit BA rules (PR-AUTH-02, AUTH §3.5), unchanged by round 6 (BQ-27e). Sources: BR-AUTH-12–24, 75; DEC BQ-02.

**Independent Test**: With the injectable clock, open two sessions, advance time, make requests, log out of one, and check every acceptance and rejection.

**Acceptance Scenarios**:

##### AC-S1-F02-003-01 (boundary · BR)

**Given** a session whose last meaningful activity was at time T on the injectable clock, **When** a request arrives at T+29:59, **Then** it is accepted. **When** a request arrives at T+30:01 with no activity in between, **Then** it returns 401, and the session can never be used again; the user must sign in anew. (BR-AUTH-16, 18, 19, 20, 75)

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
- DMS makes no call that ends a linked Google session.

(BR-AUTH-12, 13, 14, 15, 23)

##### AC-S1-F02-003-05 (security · DECISION)

**Given** a refresh credential that has already been rotated, **When** it is presented again, **Then** the request is rejected and the whole session is revoked. **When** a refresh is attempted on a revoked, idle or Inactive-account session, **Then** it is refused and nothing new is issued. (DEC Q-03; ERD1 §11 "Refresh")

##### AC-S1-F02-003-06 (concurrency · BR)

**Given** a request that is recording session activity, **When** an administrator revokes the account's sessions concurrently, **Then** the session stays revoked whatever the interleaving. (BR-AUTH-14, 26; AUDIT FND-38)

##### AC-S1-F02-003-07 (security · DECISION)

**Given** a credential-bearing state-changing request (POST, PUT, PATCH or DELETE) without a valid CSRF token, **When** it is received, **Then** it is rejected with 403. The protection also covers sign-in and registration requests as SD-05 decides. (DEC Q-03, §3.2)

##### AC-S1-F02-003-08 (security · DECISION)

**Given** a cross-origin request with credentials, **When** its origin is in the configured allowlist, **Then** it is allowed; **otherwise** the browser receives no permissive cross-origin headers. A wildcard origin is never used. (DEC BQ-03, §3.2, §3.3)

##### AC-S1-F02-003-09 (security · BR)

**Given** a user logged out of session A, **When** a credential of A that has not yet reached its own expiry time is presented, **Then** the response is 401. Logout takes effect on the very next request. (BR-AUTH-12, 14)

##### AC-S1-F02-003-10 (negative · BR)

**Given** the session's invalidation cannot be recorded (for example, the database is unavailable), **When** the user logs out, **Then** DMS does not report a successful logout. (AUTH §3.4 "Session invalidation fails"; BR-AUTH-12)

##### AC-S1-F02-003-11 (negative · BR)

**Given** a session that has already expired or been invalidated, **When** the user logs out or calls a protected route with it, **Then** the user is treated as unauthenticated (401), and the session is never restored. (AUTH §3.4; BR-AUTH-14, 19)

##### AC-S1-F02-003-12 (boundary · BR)

**Given** a session with meaningful activity at least every 29 minutes, **When** 12 hours of simulated time pass, **Then** it is still valid. No absolute session lifetime is imposed. (AUTH §3.5 "No absolute maximum session lifetime is currently required."; BR-AUTH-17; GAP-AUTH-06)

---

### US-S1-F02-001 - Initial System Administrator bootstrap (Priority: P1)

A technical operator sets environment variables before the first start, and DMS creates exactly one initial System Administrator, through a controlled, audited, non-public procedure that can never run again.

**Why this priority**: Without an administrator nobody can reset passwords or manage accounts. Sources: PR-AUTH-07 (AUTH §8); BR-AUTH-83, 85, 86; DEC Q-04, §4.5, §4.10.

**Independent Test**: Start against an empty database with the variables set; restart with them set again; start two instances at once; start after a student has registered with the same email.

**Acceptance Scenarios**:

##### AC-S1-F02-001-01 (positive · BR)

**Given** an empty database and `DMS_BOOTSTRAP_ADMIN_EMAIL` set, **When** the application starts, **Then**:

- exactly one Active Staff account with the System Administrator role exists, with the credential of AC-S1-F02-001-07;
- bootstrap is marked complete;
- a BOOTSTRAP audit event with outcome SUCCESS exists;
- no session is created.

(BR-AUTH-83, 85, 86; AUTH §8.6)

##### AC-S1-F02-001-02 (negative · BR)

**Given** bootstrap is complete, **When** the application restarts with the variables set, to the same or a different email, **Then** no account is created or changed, and a REJECTED audit event is recorded even though the attempt failed. (BR-AUTH-85, 86; AUTH §8.4 "Initialization already completed"; FND-39)

##### AC-S1-F02-001-03 (concurrency · BR)

**Given** an empty database, **When** two instances start concurrently with the variables set, **Then** exactly one bootstrap succeeds and exactly one administrator exists. (BR-AUTH-85; ERD1 §11 "PR-AUTH-07 Bootstrap")

##### AC-S1-F02-001-04 (security · BR, **superseded**)

**Given** the initial administrator is provisioned, **When** BR-AUTH-84's requirement for a verified SSO identity at provisioning is evaluated, **Then** the expected behavior was undefined. *Superseded:* there is no SSO identity at provisioning under BQ-25 and BQ-28; the initial credential is AC-S1-F02-001-07.

##### AC-S1-F02-001-05 (security · BR)

**Given** any profile, **When** the API, the configuration and the startup paths are inspected and exercised, **Then**:

- bootstrap runs only from the start-up environment variables;
- no HTTP route, request parameter, header, profile flag or default value can create or promote an administrator;
- no default email or default password exists; with the variables unset on an empty database, no account is created.

(BR-AUTH-85; AUTH §8.4 "Technical Operator unauthorized"; Constitution III "no backdoor")

##### AC-S1-F02-001-06 (negative · BR)

**Given** bootstrap is not complete, and `DMS_BOOTSTRAP_ADMIN_EMAIL` equals (case-insensitively) the email of an existing account, for example a student who registered first, **When** the application starts, **Then** bootstrap is rejected, no role is added to the existing account, bootstrap stays incomplete, and a REJECTED audit event is recorded. (AUTH §8.4 "SSO identity already registered"; BR-AUTH-86, 146, 61)

##### AC-S1-F02-001-07 (security · DECISION)

**Given** an empty database, `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_PASSWORD` and `DMS_BOOTSTRAP_ADMIN_FULL_NAME`, **When** bootstrap runs, **Then** the initial administrator's password is that value, stored only as a hash, and must be changed at first sign-in (AC-S1-F02-011-07), and the account carries that full name. **When** the password variable is missing or breaks the policy of AC-S1-F02-010-03, or the full name is missing, **Then** no administrator is created and the reason is logged without the password value. (DEC BQ-33; the full name follows from BQ-22c, staff accounts carry their full name, and is to be confirmed at AC approval)

---

### US-S1-F02-005 - Operation-level and resource-level authorization (Priority: P1)

Every signed-in user can do exactly what their DMS roles allow and see only the records they are entitled to.

**Why this priority**: WBS 1.06 acceptance ("Student cannot call Admin's APIs or see other students' data") and the owner-approved MATRIX. Sources: BR-AUTH-04, 49, 54; MATRIX; DEC §4.2.

**Independent Test**: For each role, including combined roles, call one representative operation per owner and assert 2xx or 403. Repeat the student case for another student's record.

**Acceptance Scenarios**:

##### AC-S1-F02-005-01 (security · BR)

**Given** a Student-classified account, approved or not, **When** it calls any staff or administrator operation, **Then** the response is 403. (BR-AUTH-04; CSV `2,1.06,`)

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

##### AC-S1-F02-005-07 (security · DECISION)

**Given** an unauthenticated request (401) or a forbidden request (403), **When** the response is returned, **Then** its JSON body follows the agreed security envelope, and it contains no stack trace, internal identifier or credential. (ARCH §HTTP and security "Replace this with the agreed JSON security envelope"; S1-F01 OI-3)

---

### US-S1-F02-006 - Account classification and role invariants (Priority: P1)

Whatever path creates or changes an account (registration, bootstrap, seed, later administration), the classification and role rules always hold.

**Why this priority**: Cross-process rules (AUTH §11.3: "Implementations must enforce the relevant rules regardless of which interface or process triggers the operation"). Sources: BR-AUTH-43, 51, 53, 55, 56, 58–61, 143–146, 154–156.

**Independent Test**: Through every Sprint 1 creation path, and directly against the database, attempt each forbidden combination.

**Acceptance Scenarios**:

##### AC-S1-F02-006-01 (negative · BR)

**Given** a Student account, **When** any path (registration, seed, fixture) would give it a staff role, or would give a Staff account the Student role, **Then** both the application and the database reject it. (BR-AUTH-53, 55, 60, 61; FND-08)

##### AC-S1-F02-006-02 (negative · BR)

**Given** an account already holding a role, **When** the same role is assigned again, **Then** exactly one assignment exists and permissions are unchanged. (BR-AUTH-51)

##### AC-S1-F02-006-03 (negative · BR)

**Given** an existing account, **When** any request tries to change its classification, **Then** the request is rejected with an error (not silently ignored) and the classification is unchanged. (BR-AUTH-58, 59; ERD1 §12)

##### AC-S1-F02-006-04 (negative · BR)

**Given** an Inactive account with login email `a@x.com`, **When** bootstrap or the development seed would create an account with ` A@X.com `, **Then** it is rejected. Registration has its own case in AC-S1-F02-010-02. (BR-AUTH-143, 144, 145, 146)

##### AC-S1-F02-006-05 (negative · BR)

**Given** any Sprint 1 creation path, **When** it would create a Staff account with no role, or leave an Active account with no role, **Then** it is rejected. (BR-AUTH-43, 56)

##### AC-S1-F02-006-06 (negative · BR, **deferred**)

**Given** an account with a linked Google account, **When** any normal operation tries to replace or remove the link, **Then** it is rejected and the link is unchanged. *Deferred:* linking is Sprint 2 (BQ-30). (BR-AUTH-154, 155; DEC BQ-28)

---

### US-S1-F02-008 - Last System Administrator protection (Priority: P2)

A System Administrator can never, alone or racing another administrator, leave DMS without an Active System Administrator.

**Why this priority**: BR-AUTH-63–67 are explicit. In Sprint 1 only one administrator exists, so the race is reachable only with test fixtures. The protection lives in the shared deactivation use case (PR-AUTH-04), which S1-F03 also uses. This story owns the race since BQ-24 (AC-S1-F03-004-05 is superseded).

**Independent Test**: With fixtures for one and for two Active administrators, deactivate in sequence and concurrently, many times, and count Active administrators.

**Acceptance Scenarios**:

##### AC-S1-F02-008-01 (negative · BR)

**Given** exactly one Active System Administrator, **When** that administrator deactivates their own account, or any path tries to deactivate it, **Then** the operation is rejected, the account stays Active, its sessions stay valid, and a REJECTED audit event is recorded. (BR-AUTH-63, 64; AUTH §5.4 "Account is the last Active System")

##### AC-S1-F02-008-02 (concurrency · BR)

**Given** exactly two Active System Administrators (test fixture), **When** each deactivates the other at the same moment, **Then** exactly one deactivation succeeds, the other is rejected as a conflict, and at least one Active System Administrator remains. The test repeats the race at least 50 times. Supersedes AC-S1-F03-004-05 (BQ-24). (BR-AUTH-63, 64, 67; ERD1 §11; FND-31)

##### AC-S1-F02-008-03 (security · BR, **superseded**)

**Given** the single bootstrap administrator account was bound to the wrong Google identity, **When** the operator recovers it, **Then** a runbook removes the wrong binding. *Superseded:* under BQ-28 there is no binding by email, so a wrong binding cannot happen; AR-5 is retired. A leaked initial password is covered by AC-S1-F02-001-07 and 011-07.

---

### US-S1-F02-009 - Security audit of identity events without leaking secrets (Priority: P2)

A security reviewer can reconstruct who registered, signed in, was locked out, changed or reset a password, was approved or rejected, or was revoked, and when, without the audit trail or the logs ever holding a password or a credential.

**Why this priority**: BR-AUTH-86 requires auditing of bootstrap and repeat attempts; DEC §4.10 lists the new events; the no-leak rule protects every other control. Sources: BR-AUTH-86, 96; DEC §4.10; APISPEC §11.

**Independent Test**: Run the whole S1-F02 test suite with sentinel values for every password, secret and token, then scan the audit table, the captured logs and every response body.

**Acceptance Scenarios**:

##### AC-S1-F02-009-01 (positive · BR)

**Given** the operations of this feature (bootstrap success and rejection, seed creation, registration, lockout, password change, administrator reset, profile submission, approval and rejection, session revocation caused by deactivation or password change), **When** each runs, **Then** one audit event records its actor type (USER, SYSTEM, SEED or BOOTSTRAP), the actor account only when the actor type is USER, the target, the outcome and the time. (BR-AUTH-86, 96; DEC §4.10; ERD1 §7 `audit_event`; FND-32)

##### AC-S1-F02-009-02 (security · TECHNICAL)

**Given** sentinel values for user passwords, temporary passwords, password hashes, DMS credentials, refresh credentials, the signing key and the bootstrap password, **When** the full test suite runs, **Then** none of these values appears in any audit row, captured log line (at every level enabled in `local` and `default`) or response body, except the one-time display of a temporary password to the administrator who reset it. (APISPEC §11 "Do not log OAuth client secrets, DMS tokens, signing keys or database passwords.")

---

### US-S1-F02-004 - Controlled staff seed for development and demo (Priority: P3)

A developer running locally gets ready-made Housing Manager and Accommodation Staff accounts for demos. Production never receives them, and seeding can never change an existing account.

**Why this priority**: The BA kept seeds for Sprint 1 (DEC Q-05, BQ-10, BQ-23). The seed is an accepted bypass of BR-AUTH-41 (AR-3), so its limits must be tested.

**Independent Test**: Start under `local` with the seed variables, then under `default` with the same variables, and restart each.

**Acceptance Scenarios**:

##### AC-S1-F02-004-01 (positive · DECISION)

**Given** the `local` or `shared-dev` profile and the seed variables (emails, full names and passwords), **When** the application starts, **Then** the Housing Manager and Accommodation Staff accounts exist, Active, with their roles and the given passwords, and each creation is audited as SEED. (DEC BQ-10, BQ-23, §4.5)

##### AC-S1-F02-004-02 (security · DECISION)

**Given** the `default` profile, or no profile, with the seed variables set, **When** the application starts, **Then** no staff account is seeded. (DEC §4.5 "Production never seeds staff"; AR-3)

##### AC-S1-F02-004-03 (negative · BR)

**Given** a seeded account already exists, **When** the application restarts with the same email but different seed roles or password, **Then** the account's roles, classification and password are unchanged, and no duplicate is created. No Sprint 1 path changes the roles of an existing account. (BR-AUTH-51, 59, 30; AC-S1-F02-007-05)

---

### US-S1-F02-002 - Sign in with a linked Google account (Priority: P3, Sprint 2)

From Sprint 2, a user who has linked a personal Google account can sign in with it instead of the password. A Google account that is not linked gets no access and creates nothing.

**Why this priority**: Sprint 2 (BQ-30). The Google-response checks are kept so the Sprint 2 work starts from tested requirements. Sources: PR-AUTH-01 (AUTH §2) where it still applies; BR-AUTH-02, 06, 72, 76, 88, 89; APISPEC §8.1; DEC BQ-28.

**Acceptance Scenarios**:

##### AC-S1-F02-002-01 (positive · BR, **deferred**)

**Given** an Active account that holds a valid role and has a linked Google account, **When** the user signs in through Google, **Then** a new DMS session is created, DMS issues its own credential, and the session's permissions are those of the account's DMS roles and profile state. *Deferred:* Sprint 2 (BQ-30). (PR-AUTH-01 main flow steps 7–13; BR-AUTH-01, 03, 46, 73)

##### AC-S1-F02-002-02 (negative · BR, **deferred**)

**Given** no DMS account is linked to the Google identity, **When** sign-in completes at Google, **Then** access is denied, and no account, link or session is created, even if the Google email equals an account's email. *Deferred:* Sprint 2. (BR-AUTH-02, 87, 88, 89)

##### AC-S1-F02-002-03 (negative · BR, **deferred**)

**Given** a linked account that is Inactive, or Active with no valid role, **When** the user signs in with Google, **Then** access is denied and no session is created. *Deferred:* Sprint 2. (BR-AUTH-03, 27)

##### AC-S1-F02-002-04 (security · BR, **deferred**)

**Given** a Google authentication result that is expired, or an authorization code that is invalid or already used, **When** the callback is processed, **Then** sign-in is rejected and no session is created. *Deferred:* Sprint 2. (BR-AUTH-06, 76)

##### AC-S1-F02-002-05 (positive · DECISION, **superseded**)

First-sign-in binding of a provisioned account by matching email, with a confirmation screen. *Superseded:* BQ-28 links Google only from a signed-in session (AC-S1-F02-014-01); BQ-16 is superseded.

##### AC-S1-F02-002-06 (negative · BR, **deferred**)

**Given** a Google identity (`iss`, `sub`) already linked to another account, Active or Inactive, **When** a second account tries to link it, **Then** the link is refused and both accounts are unchanged. *Deferred:* Sprint 2. (BR-AUTH-72)

##### AC-S1-F02-002-07 (negative · DECISION, **superseded**)

Binding refused when Google reports `email_verified=false`. *Superseded:* linking no longer uses the email (BQ-28).

##### AC-S1-F02-002-08 (concurrency · BR, **superseded**)

Sign-in racing deactivation. *Superseded by AC-S1-F02-011-09*, which states the same rule for every sign-in method in Sprint 1.

##### AC-S1-F02-002-09 (negative · BR, **superseded**)

Google outage blocks every new sign-in. *Superseded by AC-S1-F02-002-20:* with password sign-in, a Google outage blocks only Google sign-in.

##### AC-S1-F02-002-10 (security · BR, **superseded**)

No local password of any kind. *Superseded:* the owner chose email and password sign-in (BQ-25); see US-S1-F02-011 and 012.

##### AC-S1-F02-002-11 (security · BR, **deferred**)

**Given** an otherwise valid ID token whose issuer is not Google's (`https://accounts.google.com` or `accounts.google.com`), **When** the callback is processed, **Then** sign-in is rejected and no session is created. A token from a different issuer with the same `sub` as a linked account is never matched to that account. *Deferred:* Sprint 2. (BR-AUTH-06; APISPEC §8.1 step 3)

##### AC-S1-F02-002-12 (security · BR, **deferred**)

**Given** an ID token issued by Google for a different OAuth client (wrong audience), **When** the callback is processed, **Then** sign-in is rejected and no session is created. *Deferred:* Sprint 2. (BR-AUTH-06; APISPEC §8.1 step 3)

##### AC-S1-F02-002-13 (security · BR, **deferred**)

**Given** an ID token with an invalid signature, or signed by a key that Google did not publish, **When** the callback is processed, **Then** sign-in is rejected and no session is created. *Deferred:* Sprint 2. (BR-AUTH-06; APISPEC §8.1 step 3)

##### AC-S1-F02-002-14 (security · DECISION, **deferred**)

**Given** a callback whose `state` is missing, does not match, or has already been used, or whose `nonce` or PKCE verifier does not match the request DMS started, **When** it is processed, **Then** sign-in is rejected and no session is created. *Deferred:* Sprint 2, and still needs SD-01. (BR-AUTH-06; APISPEC §8.1 "CSRF/state protection, PKCE applicability")

##### AC-S1-F02-002-15 (negative · BR, **deferred**)

**Given** the user cancels at Google, **When** the callback carries an error instead of a code, **Then** the user returns to the sign-in page, no session is created and no account is changed. *Deferred:* Sprint 2. (AUTH §2.4 "User cancels SSO authentication"; BR-AUTH-76)

##### AC-S1-F02-002-16 (security · BR, **deferred**)

**Given** account A is linked to (`iss`, `sub1`), **When** a different Google account (`iss`, `sub2`) with the same email signs in, **Then** access is denied and A's link is unchanged. Email is never a key. *Deferred:* Sprint 2. (BR-AUTH-154, 155; APISPEC §8.1 step 4)

##### AC-S1-F02-002-17 (security · BR, **deferred**)

**Given** a Google response carrying claims such as `hd`, group, role or email domain, **When** a session is created, **Then** the session's permissions equal exactly the account's DMS roles; nothing is inferred from provider claims. *Deferred:* Sprint 2. (BR-AUTH-02, 49; ARCH §HTTP and security; FND-45)

##### AC-S1-F02-002-18 (security · DECISION)

**Given** a Google ID token or Google access token, or any token not issued by DMS, **When** it is presented to any `/api` route as the request credential, **Then** the response is 401. Only a DMS-issued credential authenticates API requests. (APISPEC §8.1 step 6, TD-021) *Note:* this AC is built in Sprint 1 (tasks T013, T077) although its story is Sprint 2; it stays here because published IDs are immutable.

##### AC-S1-F02-002-19 (security · DECISION, **deferred**)

**Given** a Google sign-in started with a caller-supplied redirect target, **When** sign-in succeeds, **Then** DMS redirects only to the configured frontend base URL. *Deferred:* Sprint 2, and still needs SD-02. (DEC §4.1 "Sign-in")

##### AC-S1-F02-002-20 (negative · DECISION, **deferred**)

**Given** Google is unavailable, **When** users sign in, **Then** Google sign-in fails with an appropriate error, password sign-in keeps working, and existing sessions are unaffected. *Deferred:* Sprint 2. (BR-AUTH-81, 82; DEC BQ-25)

---

### US-S1-F02-014 - Link a personal Google account (Priority: P3, Sprint 2)

A signed-in user links their personal Google account so they can sign in with Google later.

**Why this priority**: BQ-28 A; Sprint 2 (BQ-30).

**Acceptance Scenarios**:

##### AC-S1-F02-014-01 (positive · DECISION, **deferred**)

**Given** a signed-in user with no linked Google account, **When** they link a Google account from the profile page and Google authenticates them, **Then** the (`iss`, `sub`) pair is linked to their account, whatever the Google email, and the link is audited. A user with a link cannot link a second one. *Deferred:* Sprint 2 (BQ-30). (DEC BQ-28; BR-AUTH-72)

##### AC-S1-F02-014-02 (negative · BR, **deferred**)

**Given** a user with a linked Google account, **When** they look for a way to unlink it, **Then** none exists, and any attempt through the API is rejected. *Deferred:* Sprint 2. (DEC BQ-28 "người dùng không được gỡ liên kết"; BR-AUTH-154, 155)

---

### US-S1-F02-007 - Identity processes deferred to Sprint 2 (Priority: P3, tag SPRINT-2-CANDIDATE)

Account administration outside the Sprint 1 slice. Recorded so it is not claimed as done in Sprint 1. Sources: DEC Q-05, BQ-23, BQ-30, §7; CSV `2,2.03,`.

**Acceptance Scenarios**:

##### AC-S1-F02-007-01 (deferred)

**Given** a System Administrator, **When** a Staff account is provisioned through the application, **Then** the PR-AUTH-03 rules apply. *Deferred:* Sprint 2 (BQ-23 A); required before any shared deployment. (BR-AUTH-41–47)

##### AC-S1-F02-007-02 (deferred)

**Given** a System Administrator, **When** an account's roles are changed, **Then** PR-AUTH-06 applies, including last-administrator protection and auditing of previous and new roles. *Deferred:* PR-AUTH-06 is Sprint 2. (BR-AUTH-30–35, 48, 56, 65, 66)

##### AC-S1-F02-007-03 (superseded)

CSV or XLSX student import (PR-AUTH-08 Method B). *Superseded:* dropped by BQ-34; students get accounts only by self-registration. (BR-AUTH-95, 97–137 are disputed until the BA revises Auth v0.3.)

##### AC-S1-F02-007-04 (superseded)

Wrong-binding correction at check-in. *Superseded:* BQ-29g drops the check-in identity check, and BQ-28 removes binding by email.

##### AC-S1-F02-007-05 (deferred)

**Given** an account with two open sessions, **When** an actual role change commits, **Then** both sessions are rejected on their next request and the user must sign in again with the new permissions. **When** the requested roles equal the current roles, **Then** no session is invalidated. *Deferred:* no Sprint 1 path changes an existing account's roles (AC-S1-F02-004-03). (BR-AUTH-31, 32, 33, 34; AUTH §7.4 "Requested roles are unchanged")

##### AC-S1-F02-007-06 (deferred)

**Given** two Active System Administrators, **When** one is deactivated while the other's System Administrator role is removed at the same moment, **Then** at least one Active System Administrator remains. *Deferred:* role removal is Sprint 2. (BR-AUTH-65, 67; FND-31 "mixed test")

---

### Edge Cases

- **Email with surrounding spaces or different case** at registration and sign-in: trimmed and compared case-insensitively (AC-S1-F02-010-02, 011-01).
- **Lock expiry exactly at 15:00**: the plan fixes whether the boundary instant is locked; tests use ±1 second (AC-S1-F02-011-04).
- **Password change while a refresh is in flight**: the other session must stay revoked (SD-03, FND-38).
- **Administrator resets their own password**: refused with 403; the normal change applies (AC-S1-F02-012-05).
- **A student edits a PENDING profile** while a Housing Manager reviews it: stale approval refused (AC-S1-F02-013-09).
- **Rejected profile with a Student ID another student then claims**: allowed, because a REJECTED profile reserves nothing (AC-S1-F02-013-03).
- **Background polling only**: the session expires at 30 minutes (AC-S1-F02-003-02).
- **Deactivating an account that holds System Administrator and another staff role**: last-administrator protection still applies (AC-S1-F02-008-01).
- **Registration with someone else's email**: accepted risk AR-6; recovery in AC-S1-F02-010-07.
- **Bootstrap password that breaks the policy**: no administrator is created (AC-S1-F02-001-07).

## Requirements *(mandatory)*

### Functional Requirements

**Registration**

- **FR-001**: A person MUST be able to register a Student account with an email and a password. The account MUST be Student-classified, Active, hold only the Student role and start without an approved profile. Duplicate emails, ignoring case and including Inactive accounts, MUST be rejected. *(AC-S1-F02-010-01 to 010-05, 010-09)*
- **FR-002**: Any email domain MUST be accepted. A duplicate email MUST be reported plainly, and registrations per source address MUST be rate-limited. An email registered by someone else MUST be recoverable through the audited AR-6 procedure; email verification follows in Sprint 2. *(AC-S1-F02-010-06 to 010-08, 010-10, 010-11)*

**Password sign-in and passwords**

- **FR-003**: Users MUST sign in with email and password. Only Active accounts with a valid role get a session. Unknown email and wrong password MUST look identical. *(AC-S1-F02-011-01 to 011-03; BR-AUTH-03, 27)*
- **FR-004**: Five consecutive failures MUST lock password sign-in for the account for 15 minutes, counted exactly under concurrency, without revealing whether the account exists. *(AC-S1-F02-011-04, 011-05, 011-08)*
- **FR-005**: Passwords MUST be stored only as salted, adaptive one-way hashes and never exposed. A temporary password MUST be changed before any other operation. *(AC-S1-F02-011-06, 011-07)*
- **FR-006**: Users MUST be able to change their password with the current one; this MUST revoke their other sessions. System Administrators MUST be able to reset a password to a temporary one, which revokes all the account's sessions. *(AC-S1-F02-012-01 to 012-05)*
- **FR-007**: Sign-in racing deactivation MUST NOT leave a usable session. *(AC-S1-F02-011-09)*

**Profile approval**

- **FR-008**: Until a Housing Manager approves its profile, a Student account MUST be limited to its own profile, password change and logout. *(AC-S1-F02-013-01, 013-10)*
- **FR-009**: Students MUST be able to submit and resubmit their profile; Housing Managers MUST be able to list, approve and reject (with a reason) pending profiles; stale approvals MUST be refused. *(AC-S1-F02-013-02 to 013-07, 013-09, 013-11)*
- **FR-010**: After approval the Student ID MUST never change through normal operations, and the student MAY change only the phone number. *(AC-S1-F02-013-08; BR-AUTH-158, 159)*

**Sessions and logout (PR-AUTH-02)**

- **FR-011**: Each session MUST expire after 30 consecutive minutes without meaningful activity, with its own timer. Background requests and refreshes MUST NOT extend it. No absolute lifetime is imposed. *(AC-S1-F02-003-01 to 003-03, 003-12; BR-AUTH-16–24)*
- **FR-012**: Logout MUST end only the current session, take effect on the next request, and never be reported as successful when it failed. *(AC-S1-F02-003-04, 003-09 to 003-11)*
- **FR-013**: Revocation MUST be durable against concurrent activity updates. Refresh, CSRF and cross-origin rules MUST follow SD-03 and SD-05 once approved. *(AC-S1-F02-003-05 to 003-08)*

**Initial administrator and seeds (PR-AUTH-07)**

- **FR-014**: Exactly one initial System Administrator MUST be created, once, from the start-up environment, audited, with no other path to create or promote an administrator and no default credential. *(AC-S1-F02-001-01 to 001-03, 001-05 to 001-07; BR-AUTH-83, 85, 86)*
- **FR-015**: Staff seeds MUST exist only in `local` and `shared-dev`, MUST be audited, and MUST never change an existing account. *(AC-S1-F02-004-01 to 004-03)*

**Authorization and invariants**

- **FR-016**: Every operation MUST check both the operation permission and the record scope. System Administrator MUST NOT inherit housing or accommodation rights. Only DMS-issued credentials authenticate API requests. *(AC-S1-F02-005-01 to 005-07, 002-18)*
- **FR-017**: Classification, role compatibility, role uniqueness, at-least-one-role and case-insensitive email uniqueness MUST hold on every path, enforced in the database wherever possible. *(AC-S1-F02-006-01 to 006-05)*
- **FR-018**: No operation may leave DMS without an Active System Administrator, including under concurrency. *(AC-S1-F02-008-01, 008-02; BR-AUTH-63–67)*

**Audit**

- **FR-019**: Identity events MUST be audited with actor type, and no password, hash, credential or secret may appear in audit, logs or responses. *(AC-S1-F02-009-01, 009-02)*

**Deferred (Sprint 2)**

- **FR-020**: Google linking and Google sign-in, reset by email, email verification, Staff provisioning, role management, role-change revocation and the mixed last-administrator race are deferred and MUST NOT be reported as done in Sprint 1. *(US-S1-F02-002, 014, 007; AC-S1-F02-006-06, 010-10, 012-06)*

### Key Entities

- **Account**: login email (unique, case-insensitive, across all accounts), classification (Student or Staff, immutable; Student when self-registered), Active or Inactive state, full name for staff (BQ-22c), password credential. Never deleted (BR-AUTH-68).
- **Password credential**: one-way hash, change time, consecutive-failure count, lock-until time, forced-change flag.
- **Student profile**: Student ID, full name, optional contact and academic fields, approval state (PENDING, APPROVED, REJECTED; absent = not submitted), reviewer, review time, rejection reason.
- **Role and role assignment**: six fixed roles (AUTH §1.4). An assignment links an account to a role compatible with its classification.
- **DMS session**: one per sign-in, with its last meaningful activity time and revocation state; the server-side authority checked on every request.
- **Refresh credential**: opaque, stored hashed, bound to one session, rotated on every use (SD-03, approved).
- **Linked Google identity** (Sprint 2): (`iss`, `sub`), unique; one per account; never removed.
- **Bootstrap marker**: records that initial administrator provisioning completed.
- **Audit event**: actor type, optional actor account, target, outcome, reason, old and new values, time.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A new student can register, sign in and submit a complete profile in **under 3 minutes**.
- **SC-002**: **0** sessions result from sign-in attempts with a wrong password, an unknown email, an Inactive or role-less account, or a locked account, across every negative scenario.
- **SC-003**: Responses for an unknown email, a wrong password and a locked account are **indistinguishable** in status and body in **100%** of tests.
- **SC-004**: **0** operations outside the allowed list succeed for a student whose profile is not approved; **100%** of Student operations are available on the request after approval.
- **SC-005**: After logout or password change, **0** requests made with a revoked session's credential are accepted, while **100%** of requests on the sessions that should survive still succeed.
- **SC-006**: Sessions are accepted at 29 minutes 59 seconds and rejected at 30 minutes 1 second of inactivity in **100%** of runs.
- **SC-007**: In at least 50 repeated runs of the two-administrator race, at least one Active System Administrator remains **every time**.
- **SC-008**: **0** occurrences of any sentinel password, hash, credential or secret in audit records, logs or responses across the full test suite.

## Assumptions

- **Technology** follows Constitution Principle IV (`[ENG]`). The hashing algorithm and its parameters are chosen in the plan; the spec requires only a salted, adaptive one-way hash.
- **Meaningful activity** means an authenticated request that is not marked as background and is not a credential refresh (DEC BQ-02).
- **"Valid role"** (BR-AUTH-03) means a role compatible with the account's classification.
- **Approval effect.** Approval takes effect on the student's next request without a new sign-in, because approval is not a role change (DEC §4.10 proposal).
- **Student ID reservation.** A Student ID is unique among PENDING and APPROVED profiles; a REJECTED profile reserves nothing (DEC §4.10 proposal).
- **Local only.** Sprint 1 runs on localhost (BQ-14).
- **Two-administrator states** exist in Sprint 1 only as test fixtures.
- **Auth v0.3** will be revised by the BA; until then the disputed BRs are cited only where their substance still holds.

## Non-goals

Out of scope for S1-F02 in Sprint 1:

- Google linking and Google sign-in (Sprint 2; US-S1-F02-002, 014).
- Self-service password reset by email and email verification at registration (Sprint 2; AC-S1-F02-012-06, 010-10).
- Staff provisioning and role management through the application (Sprint 2; BQ-23).
- Administrator creation of student accounts and CSV/XLSX import (dropped, BQ-26 and BQ-34).
- Identity check at check-in (dropped, BQ-29g).
- Student search and administrator profile edits (S1-F03), buildings, rooms and the dashboard (S1-F04, S1-F05).
- Choosing token algorithms, cookie attributes, CSRF or CORS details here (SD-03 to SD-06).
- Restoring, keeping or renaming the Auth stub classes described in `auth/README.md`. They do not exist.

## Dependencies

- **Upstream**: S1-F01 (HTTP conventions, security baseline, migrations, audit, business calendar, module rules).
- **Sibling**: S1-F03 uses this feature's sign-in, sessions, deactivation revocation, last-administrator protection and the approved student profile.
- **Decisions**: BA revision of Auth v0.3; C4 (this spec's sequence proposal); C6 (human review of FND-37, 38 and of ERD1 revisions 2.1 to 3).

## Owner decisions preventing `ready`

| # | Decision needed | Affects | Owner |
| --- | --- | --- | --- |
| D-1 | ~~Approve the ACs~~ **Approved 2026-11-21**: all 73 Sprint 1 ACs `ready` (approval record item 10) | — | — |
| D-2 | ~~BR-AUTH-42, 84, 92 against first-sign-in binding~~ **Answered (BQ-20, BQ-25).** | — | — |
| D-3 | ~~SD-03 to SD-06~~ **Approved 2026-11-21 (DEC §2.6).** SD-01 and SD-02 wait for Sprint 2. | — | — |
| D-4 | ~~Human review (C6) of FND-37, FND-38 and ERD1~~ **Closed 2026-11-21** by the PO (approval record item 3) | — | — |
| D-5 | ~~Recovery for a wrongly bound sole administrator~~ **Answered (BQ-19), then superseded (BQ-28).** | — | — |
| D-6 | ~~Staff provisioning in Sprint 1~~ **Answered (BQ-23 A).** | — | — |
| D-7 | ~~Owner of the two-administrator race~~ **Answered (BQ-24 A).** | — | — |
| D-8 | ~~A-3 and A-5~~ **Answered (BQ-22).** | — | — |
| D-9 | ~~Confirm the BQ-20 reversal~~ **Answered (BQ-25, owner).** | — | — |
| D-10 | ~~BQ-31 to BQ-35~~ **Answered (round 7).** | — | — |
| D-11 | ~~Approve constitution 2.0.x~~ **Approved 2026-11-21** (approval record item 1); formal PR merge follows | — | — |
| D-12 | Revise Auth v0.3 for BQ-25 to BQ-35. **The BA asked the team to draft it** (approval record item 11); the draft is Auth v0.4, pending BA review. Blocks no Sprint 1 S1-F02 AC. | Disputed BRs | BA |

### Items to confirm when approving the ACs (D-1)

**Accepted 2026-11-21** as part of the approved ACs (approval record item 10). These AC details were team proposals (DEC §4.10 and research):

| AC | Proposal |
| --- | --- |
| AC-S1-F02-010-09 | Registration opens no session; the person signs in afterwards |
| AC-S1-F02-010-11 | Registration limit of 10 per source address per hour, configurable |
| AC-S1-F02-011-08 | A locked account gets the same generic answer as a wrong password |
| AC-S1-F02-012-04 | An administrator reset revokes every session of the target |
| AC-S1-F02-012-05 | An administrator cannot reset their own password |
| AC-S1-F02-013-03 | A Student ID is reserved by PENDING and APPROVED profiles only |
| AC-S1-F02-013-05 | Approval takes effect on the student's next request, without signing in again |
| AC-S1-F02-013-09 | An approval based on a stale profile version is refused |
| AC-S1-F02-001-07 | `DMS_BOOTSTRAP_ADMIN_FULL_NAME` is required |

## Open items (not solved here)

| ID | Item | Source | Handling |
| --- | --- | --- | --- |
| OI-1 | Messages shown for denied sign-in, lock and registration | DEC BQ-27d; BQ-35; SD-06 | Generic until decided |
| OI-2 | GAP-AUTH-06: an active DMS session has no absolute lifetime | AUTH §12 | Accepted provisional risk |
| OI-3 | Field-level validation `details` shape | SD-06 | **Resolved 2026-11-21**: `[{field, code, message}]` (approval record item 8a) |
| OI-4 | Whether a Housing Manager can see the student's email and registration time when reviewing | DEC BQ-29b | Plan proposes yes; confirm with the BA |

## Traceability

**Registry.** `docs/traceability/registry.json` holds every US and AC above with the statuses shown. Superseded ACs keep their IDs with `superseded_by`. Code, test, database, design and delivery links are **empty**, because no asset exists. US-S1-F02-007 also carries WBS 2.03; US-S1-F02-013 carries WBS 1.07.

**Links to add only when each asset exists:**

| Asset | AC |
| --- | --- |
| Identity changesets (`user_account` with password columns, `role`, `account_role`, `dms_session`, `system_bootstrap`, `student` with approval) | US-S1-F02-006, 008, 010, 011, 013; AC-S1-F02-001-03 |
| `refresh_token` changeset | AC-S1-F02-003-05, only after SD-03 |
| `account_identity` changeset | US-S1-F02-014 (Sprint 2) |
| Registration, sign-in, password, session and logout code | US-S1-F02-003, 010, 011, 012 |
| Profile submission and review code | US-S1-F02-013 |
| Bootstrap and seed code, profile files | US-S1-F02-001, 004 |
| Approved sign-in sequence (C4) | `design_links` for US-S1-F02-011 |

**Source map:**

| Story | WBS (original CSV) | BA process and rules | Other sources | Basis |
| --- | --- | --- | --- | --- |
| US-S1-F02-010 | 1.06 | BR-AUTH-58, 60, 61, 93, 96, 141, 143–146 | DEC BQ-26, BQ-27a, BQ-31, BQ-32, BQ-35, AR-6, AR-7, §4.10 | DECISION, BR |
| US-S1-F02-011 | 1.06 | BR-AUTH-03, 26, 27, 87 | DEC BQ-25, BQ-27c, BQ-27d, §4.10; ERD1 §11 | DECISION, BR, WBS |
| US-S1-F02-012 | 1.06 | — | DEC BQ-27a–c, §4.10 | DECISION |
| US-S1-F02-013 | 1.06, 1.07 | BR-AUTH-142, 158, 159; AUTH §10.4 | DEC BQ-22d, BQ-22e, BQ-29, §4.10 | DECISION, BR |
| US-S1-F02-003 | 1.06 | PR-AUTH-02; BR-AUTH-12–24, 26, 75 | DEC Q-03, BQ-02, BQ-03, BQ-27e | BR, DECISION |
| US-S1-F02-001 | 1.06 | PR-AUTH-07; BR-AUTH-83–86 | DEC Q-04, BQ-33, §4.5, §4.10 | BR, DECISION |
| US-S1-F02-005 | 1.06, 1.03 | BR-AUTH-04, 49, 54 | MATRIX; DEC §4.2; ARCH | BR, DECISION |
| US-S1-F02-006 | 1.06, 1.07 | BR-AUTH-43, 51, 53, 55, 56, 58–61, 143–146, 154, 155 | ERD1 §7, §12 | BR |
| US-S1-F02-008 | 1.06 | PR-AUTH-04; BR-AUTH-63, 64, 67 | DEC BQ-24; ERD1 §11 | BR |
| US-S1-F02-009 | 1.06 | BR-AUTH-86, 96 | DEC §4.10; APISPEC §11 | BR, TECHNICAL |
| US-S1-F02-004 | 1.06, 1.08 | BR-AUTH-30, 51, 59 | DEC Q-05, BQ-10, BQ-23, AR-3 | DECISION, BR |
| US-S1-F02-002 | 1.06 | PR-AUTH-01; BR-AUTH-02, 03, 06, 27, 72, 76, 81, 82, 87–89, 154, 155 | APISPEC §8.1; DEC BQ-28, BQ-30 | BR (deferred) |
| US-S1-F02-014 | 1.06 | BR-AUTH-72, 154, 155 | DEC BQ-28 | DECISION (deferred) |
| US-S1-F02-007 | 1.06, 2.03 | PR-AUTH-03, 06; BR-AUTH-30–35, 41–48, 56, 65–67 | DEC BQ-23, BQ-34 (import dropped) | BR (deferred) |

No BR ID was invented. BR-AUTH-08 to 10 (defined only in the DOCX exemplar) and BR-AUTH-147 to 174 (texts missing) are not used.
