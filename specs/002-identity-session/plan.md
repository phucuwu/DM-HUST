# Implementation Plan: S1-F02 Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning

**Branch**: `docs/sprint1-preflight` (the setup script reported `002-identity-session`, the spec directory name; no branch was created) | **Date**: 2026-11-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/002-identity-session/spec.md` (revision 2.1)

**Status: plan only. Implementation is gated.** No code, migration or test may be written for S1-F02 until the gates in §Constitution Check marked BLOCKED are cleared. **Update 2026-11-21:** the owner approved SD-03 to SD-06 (DEC §2.6) and accepted constitution 2.0.0; the remaining blockers are C6 and per-AC approval.

## Summary

S1-F02 delivers the identity slice of Sprint 1:

- self-registration of Student accounts with email and password;
- password sign-in with lockout;
- password change, and administrator reset to a temporary password;
- student profile submission with Housing Manager approval, which gates every other Student operation;
- server-side DMS sessions with a 30-minute inactivity timeout and immediate revocation;
- the one-time bootstrap of the initial System Administrator;
- development-only staff seeds;
- last-administrator protection.

Google linking and sign-in are Sprint 2.

**Technical approach** (details in [research.md](research.md)):

- **Credentials and sessions.** A short-lived DMS JWT with no authority in its claims (SD-03). Every request is checked against a `dms_session` row and touched in one conditional statement, with no throttle (SD-04).
- **Browser transport.** HttpOnly cookies, CSRF on every unsafe request including sign-in and registration, and a CORS allowlist (SD-05).
- **Contract.** A proposed contract and error codes (SD-06, [contracts/identity-api.yaml](contracts/identity-api.yaml)).
- **Passwords.** Argon2id hashing; constant-time behavior for unknown emails; an atomic lockout counter.
- **Modules.** `identity` and `student`, kept acyclic by an SPI (`StudentAccessGate`) that `student` implements.

## Technical Context

**Language/Version**: Java 21 (Constitution IV, `[ENG]`)

**Primary Dependencies**:

- Spring Boot 3.5: Web, Security, Data JPA, Validation.
- Spring Security OAuth2 Resource Server, for Nimbus JWT encoding and decoding with HS256.
- Bouncy Castle (`bcprov`), for Argon2id. This is a new dependency and needs licence and CVE review.
- Liquibase; springdoc-openapi.

All versions come from the Spring Boot 3.5 BOM. API details marked UNVERIFIED in research must be checked against those versions.

**Storage**: PostgreSQL, one schema. Tables: `user_account`, `role`, `account_role`, `dms_session`, `system_bootstrap`, `student`; `refresh_token` only after SD-03; `audit_event` from S1-F01 ([data-model.md](data-model.md)).

**Testing**: JUnit 5; Spring Security test support with MockMvc; Testcontainers PostgreSQL (never H2); latch-based concurrency tests; ArchUnit; log capture for secret-leak checks (research B12).

**Target Platform**: Linux container or developer machine. Sprint 1 runs on localhost only (BQ-14).

**Project Type**: Web service (REST JSON API) within the backend modular monolith.

**Performance Goals**: sign-in under 500 ms p95, including one Argon2id verification; `GET /api/me` and profile submission under 200 ms p95 (both measured by task T091); on developer hardware at 20 concurrent users. Dormitory scale is at most about 20,000 accounts and 1,000 live sessions. These are planning targets, not BA requirements.

**Constraints**:

- Session expiry is exact to the second (BR-AUTH-16).
- No secret in logs, audit rows or bodies.
- READ COMMITTED with the ERD1 §11 lock order.
- No absolute session lifetime.
- A single instance in Sprint 1, because the in-memory registration rate limit is per instance.

**Scale/Scope**: 14 stories; 105 ACs: 70 draft, 3 blocked, 23 deferred and 9 superseded. 12 proposed operations.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution: **2.0.1** (2.0.0 accepted by the owner on 2026-11-21, DEC §2.6; the 2.0.1 wording fixes D1 and D2 from `/speckit.analyze` await owner approval in the same PR). Formal PR approval when the code is complete. The 1.0.0 Principle III conflict below is therefore resolved.

### Gates G1–G9

| Gate | Result | Evidence or blocker |
| --- | --- | --- |
| G1 Source inventory and conflicts | **PASS** | `00-source-inventory.md`; `01-ba-decisions.md` rounds 1–7; CF-21 resolved |
| G2 Design gate | **PASS for planning; BLOCKED for implementation** | `04-design-gate.md` S1-F02: BLOCKED for identity and session schema and sign-in code. FND-37, FND-38 (P1) and ERD1 revisions 2.1 to 3 await human review (C6). |
| G3 Registry validates | **PASS** | `trace.py --source-prefix backend/docs/ validate` passed on 2026-11-21 (commit `556dc87`) |
| G4 ACs `ready` with `approval_ref` | **BLOCKED** | No AC is `ready`. Spec decisions D-1 and D-4 are open; D-3 and D-11 answered (DEC §2.6). D-12 is open but blocks no Sprint 1 S1-F02 AC. |
| G5 Plan, checklist, tasks, analyze | **PARTIAL** | Plan, checklist, `tasks.md` (96 tasks) and the analysis report (`analysis.md`, all findings resolved or justified) exist; G5 PASS pending human acceptance |
| G6 Schema re-check before the first changeset | **BLOCKED** | ERD1 revision 3 identity tables are not human-reviewed (C6) |
| G7 Build and tests green | **NOT TESTED** | No code; S1-F01 not implemented |
| G8 Strict trace evidence | **NOT TESTED** | No tests or JUnit XML |
| G9 Human review | **NOT TESTED** | — |

### Principles

| Principle | Check | Result |
| --- | --- | --- |
| I Provenance | Every design choice is labelled `[ENG]`, `[DELEGATED]` or `[PROPOSAL→OWNER]` in research.md; no BR is invented | PASS |
| II Diagram skepticism | Uses ERD1 revision 3, not the legacy PNGs; D-03 walked in the spec | PASS |
| III Security (1.0.0 text) | 1.0.0 said "There MUST be no local password … endpoint". | **RESOLVED**: amendment 2.0.0 accepted by the owner (DEC §2.6) |
| III Security (2.0.1 text) | Password hashing, lockout, identical responses, no roles from claims, session revocation, no backdoor, bootstrap and seeds | PASS |
| IV Modular monolith | `identity` and `student` modules; `student → identity.api`; SPI for the approval gate; no `platform` → module import; ArchUnit rules | PASS |
| V Data integrity | Liquibase only; DB constraints for email, classification, Student-ID reservation; lock order `role` → `user_account` → `student`; READ COMMITTED; concurrency tests named | PASS (design) |
| VI HTTP | `/api` without version; envelope per APISPEC §4; statuses per APISPEC §5 plus 429 | PASS: 429 approved by the owner and the frontend lead (SD-06, DEC §2.6) |
| VII Quality | Required test layers planned (research B12); no H2; no skipped tests | PASS (plan) |
| VIII Scope | Google, email reset, email verification, Staff provisioning, role management excluded; import dropped (BQ-34) | PASS |
| IX Traceability | Contract operations carry `x-ac`; tests to carry method-level `@Tag`; `TRACE:` markers planned; no `ready` without approval | PASS |

**Gate decision:** planning is complete. **Implementation MUST NOT start** while G2, G4 or G6 is BLOCKED (C6 human review; per-AC approval).

### Post-design re-check (after Phase 1)

Re-evaluated after writing data-model.md and the contract. No new violation:

- The contract exposes no token in a body and no hash in any schema (Me, StudentProfile).
- Error codes hide account existence before a correct password.
- The data model keeps `refresh_token` provisional.
- The module SPI keeps the graph acyclic.

The two justified deviations below are unchanged.

## Project Structure

### Documentation (this feature)

```text
specs/002-identity-session/
├── spec.md                 # revision 2.1
├── plan.md                 # this file
├── research.md             # Phase 0: SD-03..SD-06 proposals, engineering decisions B1–B12
├── data-model.md           # Phase 1: entities, constraints, state machines
├── quickstart.md           # Phase 1: validation guide (not runnable yet)
├── contracts/
│   └── identity-api.yaml   # Phase 1: OpenAPI 3.1 PROPOSAL (SD-06)
├── checklists/
│   └── requirements.md
└── tasks.md                # Phase 2 (/speckit.tasks): 96 tasks, tests first, gated by T001–T003
```

### Source Code (repository root)

The backend does not exist yet; S1-F01 creates the Maven project and `platform`. S1-F02 adds two business modules.

```text
backend/
├── pom.xml                                   # S1-F01
├── src/main/java/vn/edu/hust/dmhust/
│   ├── platform/                             # S1-F01: clock, audit, security baseline, envelope, soft delete
│   └── modules/
│       ├── identity/
│       │   ├── api/                          # IdentityQueries (current account, roles); StudentAccessGate SPI
│       │   ├── application/                  # RegisterStudent, SignIn, Logout, ChangePassword, ResetPassword,
│       │   │                                 #   SessionGuard, BootstrapAdministrator, SeedStaff, DeactivationGuard (last admin)
│       │   ├── domain/                       # PasswordPolicy, LockoutPolicy, Classification, Role, SessionRules
│       │   └── infrastructure/
│       │       ├── persistence/              # JPA entities and repositories; conditional-update queries
│       │       ├── security/                 # JWT codec (HS256), cookie writer, CSRF/CORS config, session filter,
│       │       │                             #   pre-approval allowlist filter, Argon2id encoder, rate limiter
│       │       └── web/                      # AuthController, MeController, AdminAccountController; DTOs
│       └── student/
│           ├── api/                          # —
│           ├── application/                  # SubmitProfile, ReviewProfile, ListPendingProfiles; StudentAccessGate impl
│           ├── domain/                       # ProfileStatus state machine, ProfileFieldRules
│           └── infrastructure/
│               ├── persistence/
│               └── web/                      # StudentProfileController, ProfileReviewController
├── src/main/resources/
│   ├── db/changelog/                         # identity and student changesets (after G6)
│   └── security/common-passwords.txt         # research B2, with its licence note
└── src/test/java/vn/edu/hust/dmhust/modules/{identity,student}/   # unit, web, *IT, concurrency, ArchUnit
```

**Structure Decision.** A single backend Maven project, a modular monolith (Constitution IV). The module names follow ERD1 §2.

- `identity` replaces the "auth" name used by `backend/docs/auth/README.md`, which describes stubs that do not exist.
- Profile approval lives in `student`, because it changes the `student` row. Identity enforces the gate through the SPI.

## Owner approvals (received 2026-11-21, DEC §2.6)

| ID | Proposal (research.md) | Outcome |
| --- | --- | --- |
| SD-03 | HS256 access JWT, 10 minutes, no roles in claims, rotating opaque refresh token bound to the session | **Approved (option A)** |
| SD-04 | One-statement check and touch per request, no throttle, background header | **Approved** |
| SD-05 | HttpOnly cookies, CSRF including sign-in and registration, CORS allowlist | **Approved** |
| SD-06 | Contract, error codes and HTTP 429 | **Approved (option A), owner and frontend lead** |

Source: `ask6.md` at the repository root (not committed, like earlier rounds), quoted verbatim in DEC §2.6.

## Complexity Tracking

| Violation | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| (Resolved) Constitution 1.0.0 Principle III forbade password endpoints | The owner replaced Google-only sign-in with email and password (BQ-25). Governance: "If it contradicts a later recorded owner or BA decision, the decision wins and this file MUST be amended." Amendment 2.0.0 is drafted. | Keeping 1.0.0 would mean building against an owner decision. Implementation still waits for the amendment's approval. |
| (Approved, SD-06) HTTP 429 is not in APISPEC §5 (Constitution VI) | A rate limit on registration is required (BQ-35), and 429 with `Retry-After` is the standard signal | 400 `RATE_LIMITED` misleads clients and proxies about retryability |
| (Approved, SD-06) 403 `ACCOUNT_NOT_ELIGIBLE` on sign-in, where the caller is not yet authenticated; APISPEC §5 defines 403 for authenticated callers | The frontend must tell "wrong credentials" (401) apart from "correct password, but this account may not sign in" without revealing existence before the password is proven | Returning 401 for both would hide a real, actionable state from the legitimate owner |
| (Approved, SD-04) DEC §4.1 throttled activity touch replaced by an unthrottled touch | A once-a-minute throttle can end a session up to 59 seconds early, breaking BR-AUTH-16 and AC-S1-F02-003-01 | One extra indexed single-row update per request is negligible at this scale |
