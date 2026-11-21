# Implementation Plan: S1-F02 Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning

**Branch**: `docs/sprint1-preflight` (the setup script reported `002-identity-session`, the spec directory name; no branch was created) | **Date**: 2026-11-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/002-identity-session/spec.md` (revision 2.1)

**Status: plan only. Implementation is gated.** No code, migration or test may be written for S1-F02 until the gates in §Constitution Check marked BLOCKED are cleared. This plan proposes SD-03 to SD-06 for the owner's approval; it does not approve them.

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

**Performance Goals**: sign-in under 500 ms p95, including one Argon2id verification; other identity endpoints under 200 ms p95; on developer hardware at 20 concurrent users. Dormitory scale is at most about 20,000 accounts and 1,000 live sessions. These are planning targets, not BA requirements.

**Constraints**:

- Session expiry is exact to the second (BR-AUTH-16).
- No secret in logs, audit rows or bodies.
- READ COMMITTED with the ERD1 §11 lock order.
- No absolute session lifetime.
- A single instance in Sprint 1, because the in-memory registration rate limit is per instance.

**Scale/Scope**: 14 stories; 105 ACs, of which 67 are in Sprint 1 and draft, 6 blocked, 23 deferred and 9 superseded. 12 proposed operations.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution in force: **1.0.0**. Draft amendment **2.0.0** (Principle III, owner decision BQ-25) waits for the owner's approval by PR.

### Gates G1–G9

| Gate | Result | Evidence or blocker |
| --- | --- | --- |
| G1 Source inventory and conflicts | **PASS** | `00-source-inventory.md`; `01-ba-decisions.md` rounds 1–7; CF-21 resolved |
| G2 Design gate | **PASS for planning; BLOCKED for implementation** | `04-design-gate.md` S1-F02: BLOCKED for identity and session schema and sign-in code. FND-37, FND-38 (P1) and ERD1 revisions 2.1 to 3 await human review (C6). |
| G3 Registry validates | **PASS** | `trace.py --source-prefix backend/docs/ validate` passed on 2026-11-21 (commit `556dc87`) |
| G4 ACs `ready` with `approval_ref` | **BLOCKED** | No AC is `ready`. Spec decisions D-1, D-3, D-4, D-11 and D-12 are open. |
| G5 Plan, checklist, tasks, analyze | **PARTIAL** | Plan and checklist exist; `tasks.md` and the `/speckit.analyze` report are not yet produced |
| G6 Schema re-check before the first changeset | **BLOCKED** | ERD1 revision 3 identity tables are not human-reviewed (C6) |
| G7 Build and tests green | **NOT TESTED** | No code; S1-F01 not implemented |
| G8 Strict trace evidence | **NOT TESTED** | No tests or JUnit XML |
| G9 Human review | **NOT TESTED** | — |

### Principles

| Principle | Check | Result |
| --- | --- | --- |
| I Provenance | Every design choice is labelled `[ENG]`, `[DELEGATED]` or `[PROPOSAL→OWNER]` in research.md; no BR is invented | PASS |
| II Diagram skepticism | Uses ERD1 revision 3, not the legacy PNGs; D-03 walked in the spec | PASS |
| III Security (1.0.0 text) | **Conflict.** 1.0.0 says "There MUST be no local password … endpoint". This plan adds password sign-in, change and reset. | **JUSTIFIED DEVIATION** (Complexity Tracking): owner decision BQ-25 wins under Governance; amendment 2.0.0 drafted. Implementation waits for the owner to approve it. |
| III Security (2.0.0 draft text) | Password hashing, lockout, identical responses, no roles from claims, session revocation, no backdoor, bootstrap and seeds | PASS against the draft |
| IV Modular monolith | `identity` and `student` modules; `student → identity.api`; SPI for the approval gate; no `platform` → module import; ArchUnit rules | PASS |
| V Data integrity | Liquibase only; DB constraints for email, classification, Student-ID reservation; lock order `role` → `user_account` → `student`; READ COMMITTED; concurrency tests named | PASS (design) |
| VI HTTP | `/api` without version; envelope provisional; statuses per APISPEC §5, **except 429** | **JUSTIFIED DEVIATION** (Complexity Tracking), submitted for approval as part of SD-06 |
| VII Quality | Required test layers planned (research B12); no H2; no skipped tests | PASS (plan) |
| VIII Scope | Google, email reset, email verification, Staff provisioning, role management excluded; import dropped (BQ-34) | PASS |
| IX Traceability | Contract operations carry `x-ac`; tests to carry method-level `@Tag`; `TRACE:` markers planned; no `ready` without approval | PASS |

**Gate decision:** planning may complete (Phase 0 and Phase 1 below). **Implementation MUST NOT start** while G2, G4 or G6 is BLOCKED, or before constitution 2.0.0 is approved.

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
└── tasks.md                # Phase 2 (/speckit.tasks), not created here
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

## Approval requested from the owner

| ID | Proposal (research.md) | Choice needed |
| --- | --- | --- |
| SD-03 | HS256 access JWT, 10 minutes, no roles in claims, rotating opaque refresh token bound to the session; *or* drop JWT and refresh for an opaque session cookie | Approve, or choose the alternative |
| SD-04 | One-statement check and touch per request, no throttle, background header | Approve |
| SD-05 | HttpOnly cookies, CSRF including sign-in and registration, CORS allowlist | Approve |
| SD-06 | Contract, error codes and HTTP 429 | Approve with the frontend lead |

The Vietnamese request for these approvals is `ask6.md` at the repository root (not committed, like earlier rounds).

## Complexity Tracking

| Violation | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| Constitution 1.0.0 Principle III forbids password endpoints | The owner replaced Google-only sign-in with email and password (BQ-25). Governance: "If it contradicts a later recorded owner or BA decision, the decision wins and this file MUST be amended." Amendment 2.0.0 is drafted. | Keeping 1.0.0 would mean building against an owner decision. Implementation still waits for the amendment's approval. |
| HTTP 429 is not in APISPEC §5 (Constitution VI) | A rate limit on registration is required (BQ-35), and 429 with `Retry-After` is the standard signal | 400 `RATE_LIMITED` misleads clients and proxies about retryability |
| DEC §4.1 throttled activity touch replaced by an unthrottled touch | A once-a-minute throttle can end a session up to 59 seconds early, breaking BR-AUTH-16 and AC-S1-F02-003-01 | One extra indexed single-row update per request is negligible at this scale |
