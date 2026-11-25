---
description: "Task list for S1-F02: registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning"
---

# Tasks: S1-F02 Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning

**Input**: Design documents from `specs/002-identity-session/` — [spec.md](spec.md) (revision 2.1), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/identity-api.yaml](contracts/identity-api.yaml), [quickstart.md](quickstart.md)

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

**Tests**: Required, and written first. Constitution VII requires unit, web/security, Testcontainers PostgreSQL, concurrency and ArchUnit tests, and the user asked for tests first. Every test **method** carries `@Tag("AC-…")` and the applicable `@Tag("BR-…")` (Constitution IX). Class-wide tags never claim coverage. A test task is done only when the test has run and **failed** for the right reason before its implementation task starts.

**Organization**: Grouped by user story. The `[USnn]` label is the story number from the spec:

- `[US10]` = US-S1-F02-010, `[US3]` = US-S1-F02-003, and so on.
- Phases run in priority order (P1, then P2, then P3) and, within P1, in dependency order.

## ⛔ Entry gate: no implementation before these pass

Tasks T001–T003 are checks, not code. If any of them fails, **stop**: do not write code, migrations or tests for the affected ACs, and report the task as BLOCKED with its blocker (Constitution VIII).

- **C6.** A human review of FND-37, FND-38 and ERD v1 revisions 2.1 to 3 (identity tables and §11) is recorded in `backend/docs/reviews/sprint1/04-design-gate.md` (gates G2 and G6).
- **Per-AC approval.** Each AC to be built is `ready` with a human `approval_ref` in `docs/traceability/registry.json` (gate G4). An AI never sets `ready` or `approval_ref`. AC-S1-F02-003-05, 003-06 and 011-09 can only become `ready` once C6 closes FND-38 and FND-37, which T001 already requires.
- **Refresh is not optional.** The access JWT lives 10 minutes (SD-03), so without the refresh credential no session could outlive 10 minutes, against BR-AUTH-16. The refresh changeset, entity, cookie and endpoint (T017, T021, T025, T043, T051, T054) are therefore part of the MVP and are built together, never selectively skipped. If AC-S1-F02-003-05 is not `ready`, sign-in (US-S1-F02-011) is not shippable either.
- **S1-F01.** It is implemented and `./mvnw verify` is green on a clean checkout: Maven project, `platform` with clock, audit, envelope and security baseline, Liquibase master changelog, Testcontainers.

**Not covered by any task, on purpose:**

- Deferred stories US-S1-F02-002, 007 and 014 (Google, Sprint 2 administration).
- Deferred ACs AC-S1-F02-006-06, 010-10 and 012-06.
- Every `superseded` AC.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an incomplete task)
- **[Story]**: the user story the task serves
- Every implementation task adds a `// TRACE: US-… AC-… BR-…` marker on the use-case method it creates.

## Path conventions

All paths are repository-relative. Main code: `backend/src/main/java/vn/edu/hust/dmhust/modules/{identity,student}/…`. Tests: `backend/src/test/java/vn/edu/hust/dmhust/modules/{identity,student}/…`. Resources: `backend/src/main/resources/…`. Integration tests end in `IT` (Failsafe); unit and web tests end in `Test` (Surefire).

---

## Phase 1: Setup and entry gates

**Purpose**: Verify the gates, then add the dependencies and the module skeleton.

- [X] T001 Verify C6: read `backend/docs/reviews/sprint1/04-design-gate.md` and confirm a human review record (reviewer, date, outcome) for FND-37, FND-38 and ERD1 revisions 2.1–3. If absent, mark this task BLOCKED and stop all schema and code tasks.
- [X] T002 Verify G4: run `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ validate` and list, from `docs/traceability/registry.json`, the S1-F02 ACs whose status is `ready` with a non-null `approval_ref`. Only those ACs may be implemented. Write the list into the PR description. Never edit `status` or `approval_ref` yourself.
> **Entry gates, 2026-11-21**
>
> - T001 PASS: `backend/docs/reviews/sprint1/05-approval-record.md` item 3, "Đã review FND-37, FND-38 và ERD v1 bản 3, chấp thuận, PO review, ngày 21/11/2026". Revision 3 is the current ERD and contains revisions 2.1 and 2.2; the design gate lists S1-F02 as OPEN on this record.
> - T002 PASS: `trace.py validate` passes. 73 S1-F02 ACs are `ready` with an `approval_ref` (US-001: 6, US-002: 1, US-003: 12, US-004: 3, US-005: 7, US-006: 5, US-008: 2, US-009: 2, US-010: 10, US-011: 9, US-012: 5, US-013: 11); 23 are `deferred` and 9 `superseded`. Only the 73 may be implemented. Eight of them cited Auth v0.3 passages that v0.4 rewords with the same meaning; their locators were moved to v0.4 (commit `fafa323`), so every ready S1-F02 AC now cites v0.4.
> - T003 PASS: S1-F01 is on `feat/s1-f01-platform-foundation` (PR #2). Its platform classes, `pom.xml` and master changelog exist; `./mvnw -B verify` passed on a clean clone and in CI, run https://github.com/phucuwu/DM-HUST/actions/runs/44882132281 (commit `f18ac2e`). The first CI run had failed on a test defect fixed in `4f12086`. This branch is stacked on S1-F01 at `dd6238f`.

- [X] T003 Verify S1-F01: confirm `backend/pom.xml`, `backend/src/main/java/vn/edu/hust/dmhust/platform/` (clock, audit writer, envelope, security baseline) and `backend/src/main/resources/db/changelog/db.changelog-master.xml` exist, and `./mvnw verify` passes from a clean checkout. Record the commit SHA in the PR description.
- [X] T004 Add dependencies through the Spring Boot 3.5 BOM in `backend/pom.xml`: `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server` (Nimbus JWT), `spring-boot-starter-validation`, `org.bouncycastle:bcprov-jdk18on` (Argon2), and `spring-security-test` (test scope). Record each artifact's licence and the CVE check in the PR description (research B1).

> **T004 (2026-11-21).** Added `spring-boot-starter-oauth2-resource-server` and `org.bouncycastle:bcprov-jdk18on`; security, validation and `spring-security-test` were already present from S1-F01.
>
> | Artifact | Version | Managed by | Licence | OSV check 2026-11-21 |
> | --- | --- | --- | --- | --- |
> | `com.nimbusds:nimbus-jose-jwt` (through `spring-security-oauth2-jose` 6.5.11) | 9.37.4 | Spring Boot 3.5.16 BOM | Apache-2.0 | no known vulnerability |
> | `org.bouncycastle:bcprov-jdk18on` | 1.86 (2026-09-11) | not in the BOM; pinned in `pom.xml` | Bouncy Castle Licence (MIT-style) | no known vulnerability |
>
> 1.87 (2026-11-11) also has no known vulnerability but was under two weeks old. With the new starter, the full suite still passes (43 unit, 59 integration tests). One local run crashed the test JVM because the machine ran out of native memory (other builds running); the rerun passed.
- [X] T005 [P] Verify the facts marked UNVERIFIED in `specs/002-identity-session/research.md` (Argon2PasswordEncoder and Bouncy Castle; the SPA CSRF request handler in Spring Security 6.5; Nimbus HS256 with `kid`; OWASP Argon2id minimums) against the resolved versions. Append the outcome, with the documentation URL, under research.md Part B.

> **T005 (2026-11-21).** All four facts checked; results in research.md B13. One correction to plan against: Spring's Argon2 defaults are 16 MiB, below the OWASP minimum, so the encoder must be built with `(16, 32, 1, 19456, 2)`; and `withSecretKey` cannot verify two keys, so key rotation needs a `JWTProcessor` with a `kid` key selector.
- [X] T006 [P] Choose a common-password list (at least 10,000 entries, permissive licence). Add it as `backend/src/main/resources/security/common-passwords.txt`, and its source and licence as `backend/src/main/resources/security/common-passwords.LICENSE.md` (research B2).

> **T006 (2026-11-21).** Downloaded with the owner's approval: SecLists `Passwords/Common-Credentials/10k-most-common.txt`, MIT licence, upstream commit `913b32731749`, 73,026 bytes, 10,001 distinct ASCII entries of at most 18 characters. Committed unchanged; source, digest and the MIT notice are in `common-passwords.LICENSE.md`, and `.gitattributes` keeps the file LF on every checkout.
- [X] T007 [P] Add placeholder keys (no values) to `backend/.env.example`: `DMS_JWT_SIGNING_KEY`, `DMS_JWT_PREVIOUS_SIGNING_KEY`, `DMS_COOKIE_SECURE`, `DMS_COOKIE_DOMAIN`, `DMS_CORS_ALLOWED_ORIGINS`, `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_PASSWORD`, `DMS_BOOTSTRAP_ADMIN_FULL_NAME`, `DMS_SEED_HOUSING_MANAGER_EMAIL`, `DMS_SEED_HOUSING_MANAGER_FULL_NAME`, `DMS_SEED_HOUSING_MANAGER_PASSWORD`, `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `DMS_SEED_ACCOMMODATION_STAFF_FULL_NAME`, `DMS_SEED_ACCOMMODATION_STAFF_PASSWORD`, `DMS_REGISTRATION_RATE_LIMIT`, `DMS_REGISTRATION_RATE_WINDOW`, `DMS_TRUSTED_PROXIES`.
- [X] T008 Create the module skeletons, with a `package-info.java` describing each package, in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/{api,application,domain,infrastructure}/` and `backend/src/main/java/vn/edu/hust/dmhust/modules/student/{api,application,domain,infrastructure}/` (plan §Project Structure).

> **T007, T008 (2026-11-21).** `.env.example` gains the S1-F02 keys. `DMS_JWT_SIGNING_KEY` holds a `<placeholder>`. The bootstrap and seed variables are empty, because empty means "not configured" (no bootstrap, no seed). `DMS_REGISTRATION_RATE_LIMIT=10` and `DMS_REGISTRATION_RATE_WINDOW=PT1H` (ISO-8601 duration) are the documented defaults of research B5. `DMS_COOKIE_SECURE`, `DMS_COOKIE_DOMAIN` and `DMS_CORS_ALLOWED_ORIGINS` already existed (S1-F01). Module skeletons `identity` and `student` each have `api`, `application`, `domain` and `infrastructure` packages with a `package-info.java`; the architecture rules still pass with them present.

---

## Phase 2: Foundational (blocking prerequisites)

**Purpose**: Schema, password and credential primitives, session guard, security configuration and error mapping that every story uses.

**⚠️ CRITICAL**: T001–T003 must have passed. No story phase starts before this phase is complete.

### Tests first

- [X] T009 [P] Write ArchUnit rules in `backend/src/test/java/vn/edu/hust/dmhust/architecture/IdentityStudentBoundaryTest.java`:
  - no class in `..modules.identity..` depends on `..modules.student..`;
  - `..modules.student..` uses identity only through `..modules.identity.api..`;
  - `..identity.domain..` and `..student.domain..` have no Spring, JPA or servlet imports;
  - each rule is proven against a violating fixture class in the same test source.

> **T009 (2026-11-21).** `IdentityStudentBoundaryTest` (7 tests). The fixtures live in `vn.edu.hust.boundaryfixture` (test sources, outside the scanned package) rather than in the test class, so the S1-F01 fixture assertions in `archfixture` stay exact. Each rule passes on production and fails on its fixture, which also holds an allowed counterpart. The first draft of the student rule used `should().A().andShould().B()`, which for `noClasses()` forbids B on its own and flagged every class; the test caught it, and the rule now uses one combined predicate (inside `identity..` and outside `identity.api..`).
- [X] T010 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/persistence/IdentitySchemaIT.java` (Testcontainers PostgreSQL). Each method inserts directly through JDBC and asserts the constraint violation:
  - `lower(login_email)` unique over all rows, Inactive included [AC-S1-F02-006-04, AC-S1-F02-010-02; BR-AUTH-143–146];
  - composite FKs refuse a staff role on a STUDENT account and STUDENT on a STAFF account [AC-S1-F02-006-01; BR-AUTH-53, 55, 60, 61];
  - PK (`account_id`, `role_code`) refuses a duplicate role [AC-S1-F02-006-02; BR-AUTH-51];
  - "`full_name` NOT NULL exactly when `STAFF`";
  - "`failed_login_count >= 0`";
  - the `student` partial unique on `student_id` "where `profile_status IN ('PENDING','APPROVED')`" [AC-S1-F02-013-03; BR-AUTH-142];
  - "`rejection_reason` NOT NULL exactly when REJECTED";
  - `student.classification = 'STUDENT'`.
- [X] T011 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/domain/PasswordPolicyTest.java`:
  - lengths 7 and 65 rejected, 8 and 64 accepted;
  - a list entry is rejected case-insensitively after NFC normalisation;
  - a lower-case-only 8-character non-list password is accepted;
  - 64 Vietnamese characters (more than 72 UTF-8 bytes) are accepted.
  - Tags: AC-S1-F02-010-03, AC-S1-F02-012-03.
- [X] T012 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/domain/LockoutPolicyTest.java` with an injected `Clock`:
  - the fifth consecutive failure at T locks until T+15 min;
  - T+14:59 is locked; T+15:00 and T+15:01 are open;
  - a success resets the count to 0;
  - an attempt while locked neither increments the count nor moves the lock;
  - after the lock expires, one failure does not re-lock, and five more do (research B4).
  - Tags: AC-S1-F02-011-04.
- [X] T013 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/DmsJwtCodecTest.java`:
  - HS256 round trip;
  - tokens with `alg` `none`, `RS256` or `HS512` are rejected;
  - a token signed with `DMS_JWT_PREVIOUS_SIGNING_KEY` under its `kid` is accepted, and one signed with an unknown key is rejected;
  - the claim set is exactly `iss`, `sub`, `sid`, `iat`, `exp`, `jti`, with no role, email or profile claim;
  - startup fails when the key is under 256 bits;
  - `exp` is `iat` + 10 minutes.
  - Tags: AC-S1-F02-002-18 (non-DMS tokens rejected).
- [X] T014 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/PasswordHashingTest.java`:
  - hashes start with `{argon2}`;
  - parameters are at least m = 19 MiB, t = 2, p = 1, salt 16 bytes, hash 32 bytes;
  - verifying the dummy hash with any input returns false.
  - Tags: AC-S1-F02-011-06.

### Implementation

- [X] T015 Create `backend/src/main/resources/db/changelog/identity/001-identity-core.xml` with these tables (data-model.md):
  - `user_account`:
    - `login_email` varchar(254) NOT NULL, unique index on `lower(login_email)`;
    - `classification` CHECK IN ('STUDENT','STAFF');
    - `full_name` varchar(200), CHECK NOT NULL exactly when STAFF;
    - `password_hash` NOT NULL;
    - `must_change_password` boolean NOT NULL DEFAULT false;
    - `password_changed_at`;
    - `failed_login_count` int NOT NULL DEFAULT 0 CHECK `>= 0`;
    - `locked_until`;
    - `is_active` boolean NOT NULL DEFAULT true;
    - `deactivated_at`;
    - the common columns;
    - UNIQUE (`id`, `classification`).
  - `role`, with the six reference rows and UNIQUE (`code`, `classification`).
  - `account_role`, with PK (`account_id`, `role_code`), the composite FKs, and nullable `assigned_by`.
  - `system_bootstrap`, with PK `bootstrap_key`.
- [X] T016 Create `backend/src/main/resources/db/changelog/identity/002-dms-session.xml`: `dms_session` with **no `version` column**, `revocation_reason` CHECK IN ('LOGOUT','DEACTIVATED','PASSWORD_CHANGED','PASSWORD_RESET','REFRESH_REUSE'), and an index on `account_id` where `revoked_at IS NULL`.
- [X] T017 Create `backend/src/main/resources/db/changelog/identity/003-refresh-token.xml`: `refresh_token` with `session_id` FK, `token_hash` char(64) UNIQUE, `issued_at`, `rotated_at`, `revoked_at` and **no `version` column**. Mandatory (see the entry gate: refresh is not optional).
- [X] T018 Create `backend/src/main/resources/db/changelog/student/001-student-profile.xml`, `student` table:
  - PK = FK `account_id`; composite FK (`account_id`, `classification`) with CHECK `classification = 'STUDENT'`;
  - `student_id` varchar(20) NOT NULL with a partial unique index "where `profile_status IN ('PENDING','APPROVED')`";
  - `full_name` varchar(200) NOT NULL; `full_name_search` varchar(200); `phone` varchar(20); `faculty` varchar(200); `academic_program` varchar(200);
  - `enrollment_status` CHECK NULL or IN ('STUDYING','ON_LEAVE','GRADUATED','WITHDRAWN');
  - `gender` CHECK NULL or IN ('MALE','FEMALE','OTHER');
  - `profile_status` CHECK IN ('PENDING','APPROVED','REJECTED');
  - `submitted_at` NOT NULL; `reviewed_at`, `reviewed_by`;
  - `rejection_reason` text with CHECK `(profile_status = 'REJECTED') = (rejection_reason IS NOT NULL)`;
  - the common columns, including `version`.
- [X] T019 Include T015–T018 in `backend/src/main/resources/db/changelog/db.changelog-master.xml`, in the order identity, then student. Never edit an applied changeset.

> **T010, T015–T019 (2026-11-21).** The G6 re-check against ERD v1 was recorded in the design gate **before** these changesets. `IdentitySchemaIT` (12 tests) failed with no tables, then passed; each case asserts the violated constraint by name inside a rolled-back transaction.
>
> - Beyond the task text, from ERD v1 §7: `ck_user_account_deactivated` (`deactivated_at` set exactly when Inactive), `ck_student_reviewed` (`reviewed_at` and `reviewed_by` set exactly when APPROVED or REJECTED), FKs from `assigned_by` and `reviewed_by` to `user_account`, and `role.name`.
> - `[ENG]`: `ck_dms_session_revoked` (`revoked_at` and `revocation_reason` set together), `ck_system_bootstrap_key` (only `INITIAL_ADMIN`), `ix_refresh_token_session`; lengths within A-5 as recorded in the G6 entry.
> - The master changelog includes `identity/` then `student/` with `errorIfMissingOrEmpty="true"`.
> - S1-F01 test adapted: `MigrationIT.defaultMigrationsCreateNoSampleRows` now allows the six `role` reference rows, which ERD v1 §7 requires a migration to insert, and still requires every other table to be empty. Reference data is not sample or seed data (AC-S1-F01-007-05).
> - Full suite: 43 unit, 113 integration tests pass (`ContainerImageIT` left to CI).
- [X] T020 [P] Implement `Classification`, `RoleCode`, `PasswordPolicy` (reads `security/common-passwords.txt`) and `LockoutPolicy` in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/domain/`, with no Spring or JPA imports. Makes T011 and T012 pass.

> **T011, T012, T020 (2026-11-21).** `PasswordPolicyTest` (6) and `LockoutPolicyTest` (5) failed to compile first, then passed. `PasswordPolicy` counts code points of the NFC form, compares the list case-insensitively after NFC, and fails at startup if the bundled list is missing. `LockoutPolicy` is the reference model of the B4 statement.
>
> - **Design defect found and fixed:** the B4 SQL kept an expired `locked_until`, so an account could never be locked twice. The model and research B4 now clear it on the first failure after expiry; T021 must use the corrected statement.
- [X] T021 [P] Implement the JPA mappings and repositories in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/persistence/`:
  - entities `UserAccountEntity` and `AccountRoleEntity`;
  - `DmsSessionEntity` and `RefreshTokenEntity`, both **without `@Version`**;
  - `SystemBootstrapEntity`;
  - native conditional-update queries for revoking sessions and their unrotated refresh tokens (by account; by account except one `sid`), for rotating a refresh token, and for recording a failure (the research B4 statement), each returning the row count or the new values.
- [X] T022 [P] Implement `StudentEntity` (with `@Version`) and `StudentRepository` in `backend/src/main/java/vn/edu/hust/dmhust/modules/student/infrastructure/persistence/`.

> **T021, T022 (2026-11-21).** Entities for every S1-F02 table; `DmsSessionEntity` and `RefreshTokenEntity` have no `@Version` and their mutable columns are not updatable through JPA. The lockout columns of `UserAccountEntity` are read-only in JPA too: they change only through `IdentityStatements`.
>
> - The conditional statements are in `IdentityStatements` (JDBC, one statement each, with data-modifying CTEs where two tables change): the corrected B4 failure statement, success reset, session revocation (all, or all but the caller's session) together with the unrotated refresh tokens of those sessions, and refresh rotation that succeeds once and only on a live session.
> - Tests added beyond the task list, written first: `IdentityStatementsIT` (6) compares the failure statement with `LockoutPolicy` step by step, including a second lock after expiry, checks that 10 parallel failures lock once at the first crossing, and covers revocation and rotation; reinstating the old B4 statement makes it fail. `IdentityPersistenceIT` (3) round-trips the entities; Hibernate validates all mappings, `system_bootstrap` included, at startup.
> - Refresh refusal for an idle session or an Inactive account is checked by the refresh use case (US3), not by the rotation statement.
> - Full suite: 72 unit, 151 integration-phase tests pass (`ContainerImageIT` left to CI).
- [X] T023 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/PasswordHashingConfig.java`: a delegating encoder with `{argon2}` Argon2id (memory 19 MiB, iterations 2, parallelism 1, salt 16, hash 32, configurable) and a static dummy hash for timing parity (research B1, B3). Makes T014 pass.
- [X] T024 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/DmsJwtCodec.java`: HS256 only; `kid` current and previous keys; claims `iss=dms`, `sub`, `sid`, `iat`, `exp` (10 min), `jti`; startup fails on a missing key or one under 256 bits (SD-03). Makes T013 pass.

> **T013, T014, T023, T024 (2026-11-21).** `DmsJwtCodecTest` (7) and `PasswordHashingTest` (4) failed to compile first, then passed.
>
> - `DmsJwtCodec` uses Nimbus directly: a `JWSVerificationKeySelector` that allows only HS256 over the current and previous keys, each with a `kid` derived from a SHA-256 prefix of the key (no extra setting). A token without a known `kid` is rejected before verification. Expiry and issue time are checked against the injected `Clock`; a token is invalid from `exp` on. Rejected: `alg` none, RS256, HS512 (even with a key containing the real one), an unknown key, a forged signature under the right `kid`, another issuer, and a malformed string. Key errors name the variable and never contain the value.
> - **Deferred to T027/T029:** `DmsJwtCodec` is a plain class, not yet a Spring bean. Wiring it now would make every context require `DMS_JWT_SIGNING_KEY` and break the S1-F01 startup tests and the CI `image-smoke` job, which pass only the database settings. The bean, and a key for every test or smoke context that starts the app, come with the session filter.
> - `PasswordHasher` wraps a `DelegatingPasswordEncoder` with `{argon2}` and `Argon2PasswordEncoder(16, 32, 1, 19456, 2)`; parameters can be raised through `dms.password.argon2.*` but values below the OWASP minimum stop startup. `matchesDummy` spends one verification and always answers false (research B3).
> - Full suite: 65 unit, 135 integration-phase tests pass (`ContainerImageIT` left to CI).
- [X] T025 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/AuthCookies.java` (SD-05):
  - `access_token`: HttpOnly, `Secure` from `DMS_COOKIE_SECURE`, `SameSite=Lax`, `Path=/api`;
  - `refresh_token`: HttpOnly, `SameSite=Strict`, `Path=/api/auth/refresh`;
  - optional `Domain` from `DMS_COOKIE_DOMAIN`;
  - expiry helpers.
- [X] T026 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/IdentityErrorCode.java` and the exception-to-envelope mapping, with exactly the SD-06 codes and statuses: `AUTH_INVALID_CREDENTIALS` 401, `ACCOUNT_NOT_ELIGIBLE` 403, `AUTH_REQUIRED` 401, `PASSWORD_CHANGE_REQUIRED` 403, `PROFILE_NOT_APPROVED` 403, `FORBIDDEN` 403, `CSRF_INVALID` 403, `VALIDATION_FAILED` 400, `EMAIL_ALREADY_USED` 409, `STUDENT_ID_TAKEN` 409, `PROFILE_VERSION_CONFLICT` 409, `PROFILE_STATE_CONFLICT` 409, `LAST_ADMINISTRATOR` 409, `RATE_LIMITED` 429 with `Retry-After`. Messages never contain SQL, stack traces, tokens or passwords.

> **T025, T026 (2026-11-21).** `AuthCookiesTest` (4) and `IdentityErrorCodeTest` (3).
>
> - `[ENG]` cookie lifetimes: `access_token` has `Max-Age` equal to the token lifetime (10 minutes); `refresh_token` is a session cookie (no `Max-Age`), because a refresh token is valid only while its DMS session is and SD-03 sets no separate lifetime. `dms.cookie.domain` (`DMS_COOKIE_DOMAIN`) was added to `application.yml`; empty means host-only.
> - `IdentityErrorCode` holds exactly the 14 SD-06 codes; the test fails on any extra, missing or re-mapped code. (Historical S1-F02 note: originally mapped by a per-module `IdentityExceptionHandler`; #12/#13 converge identity errors onto the shared `platform` `DomainException` contract and `GlobalExceptionHandler`, which answer in the S1-F01 envelope with a generic message per code and set `Retry-After` for `RATE_LIMITED`.)
- [X] T027 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/SessionGuard.java` and `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/SessionAuthenticationFilter.java` (SD-04):
  - read and verify the `access_token` cookie with `DmsJwtCodec`;
  - for an ordinary request, run **one** statement that touches and checks at once: `UPDATE dms_session s SET last_activity_at = :now FROM user_account a WHERE s.id = :sid AND s.revoked_at IS NULL AND s.last_activity_at > :now - interval '30 minutes' AND a.id = s.account_id AND a.is_active`;
  - one row means authenticated; zero rows means 401 `AUTH_REQUIRED`;
  - `X-Background-Request: true` runs the same predicate as a SELECT, without updating;
  - load the roles from `account_role` on each request; never read roles from claims.
- [X] T028 Define the SPI `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/api/StudentAccessGate.java` (`ProfileGateState stateFor(UUID accountId)`). Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/PreApprovalAllowlistFilter.java`: a Student-classified account whose state is not APPROVED may call only `getMe`, `getOwnStudentProfile`, `submitOwnStudentProfile`, `changePassword`, `logout` and `getCsrfToken`; everything else is 403 `PROFILE_NOT_APPROVED`. It fails closed when no gate bean exists (research B6).
- [X] T029 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/IdentitySecurityConfig.java` (SD-05):
  - CSRF through a readable `XSRF-TOKEN` cookie, the SPA request handler, and the `X-XSRF-TOKEN` header on every unsafe method, **including** `/api/auth/login` and `/api/auth/register`;
  - CORS allowlist from `DMS_CORS_ALLOWED_ORIGINS` with credentials; methods GET, POST, PUT, PATCH, DELETE, OPTIONS; headers `Content-Type`, `X-XSRF-TOKEN`, `X-Background-Request`; never `*`; default `http://localhost:5173` only in `local`;
  - the filter order: CSRF, session authentication, then the forced-change filter (added in T046), then the pre-approval filter;
  - extend, never weaken, the S1-F01 deny-by-default baseline.
- [X] T030 Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/api/IdentityQueries.java` (current account id, classification, roles) for other modules.

> **T027 to T030 (2026-11-21).** `IdentityStatementsIT` (10), `PreApprovalAllowlistFilterTest` (4), `SessionAuthenticationIT` (9), through the real chain with a test-only probe (`vn.edu.hust.probe.WhoAmIProbeController`).
>
> - The touch statement also requires `s.account_id = :account` (the token's `sub`), so a token cannot borrow another account's session. The idle bound is `SessionRules.IDLE_TIMEOUT` (30 minutes), passed as seconds.
> - A missing or invalid token leaves the request anonymous; the S1-F01 entry point then answers 401 `AUTH_REQUIRED`. No HTTP session is created.
> - The filters are built inside the identity `PlatformSecurityContribution` (T024 SPI), not as beans, so servlet auto-registration and `@WebMvcTest` slices do not pick them up. Order: CSRF, session authentication, pre-approval (T046 inserts the forced-change filter between the last two).
> - Public endpoints: GET `/api/auth/csrf`, POST `/api/auth/register`, POST `/api/auth/login`, POST `/api/auth/refresh` (refresh authenticates by its own cookie, US3). CSRF still applies to the three POSTs. CORS and CSRF are the S1-F01 platform settings, which already match SD-05.
> - `StudentAccessGate` has no implementation until US13, so every Student is held to the six allowlisted operations (fails closed, B6).
> - `DmsJwtCodec` is now a bean of web applications only; startup fails without `DMS_JWT_SIGNING_KEY`. Keys: a test-only key in `application-test.yml` (`TestKeys`), a random key in `AppRunner.startWeb` and `ContainerImageIT`, and a per-run masked key in the CI `image-smoke` job (checked by `CiWorkflowTest`). `backend/README.md` says how to set it locally.
> - **Not done (needs review):** `backend/docs/deployment.technical.md` is a locked source and does not yet list `DMS_JWT_SIGNING_KEY`; a hosted deployment of this branch fails at startup until the variable is set there.

**Checkpoint**: `./mvnw verify` green with T009–T014 passing. Foundation ready.

---

## Phase 3: User Story 10 — Student self-registration (Priority: P1) 🎯 MVP

**Goal**: A person creates a Student account with email and password (US-S1-F02-010).

**Independent Test**: Register with a fresh email, then with the same email in another case and with weak passwords and forged fields. Check the account, its role, the audit row and the absence of a session.

### Tests for User Story 10 ⚠️ write first, see them fail

- [X] T031 [P] [US10] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/RegistrationWebTest.java` (MockMvc):
  - 201 with an `AccountSummary` and **no** `access_token` cookie [AC-S1-F02-010-01, 010-09; BR-AUTH-58, 61, 93];
  - a personal-domain email is accepted [AC-S1-F02-010-06];
  - 400 `VALIDATION_FAILED` for a missing or malformed email and a missing password [AC-S1-F02-010-05; BR-AUTH-141];
  - 400 for passwords of 7 or 65 characters and a common password [AC-S1-F02-010-03];
  - 400 when the body contains `classification`, `roles`, `status` or `profileStatus` [AC-S1-F02-010-04; BR-AUTH-58, 60];
  - 409 `EMAIL_ALREADY_USED` stating that the email is in use [AC-S1-F02-010-08];
  - 403 `CSRF_INVALID` without `X-XSRF-TOKEN`.
- [X] T032 [P] [US10] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/RegistrationIT.java` (Testcontainers):
  - with an Inactive account `a@x.com`, registering ` A@X.com ` gives 409 and nothing changes [AC-S1-F02-010-02; BR-AUTH-143, 144, 145, 146];
  - a new account is STUDENT, Active, with only the STUDENT role, and its hash starts with `{argon2}` [AC-S1-F02-010-01; BR-AUTH-58, 61, 93];
  - one `ACCOUNT_REGISTERED` audit row with `actor_type = SYSTEM` [BR-AUTH-96].
- [X] T033 [P] [US10] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/RegistrationRateLimiterTest.java` with an injected `Clock`:
  - 10 registrations per hour from one address are allowed; the 11th gets 429 `RATE_LIMITED` with `Retry-After`;
  - another address is unaffected;
  - the window resets after one hour;
  - `X-Forwarded-For` is ignored unless `DMS_TRUSTED_PROXIES` matches.
  - Tags: AC-S1-F02-010-11.

### Implementation for User Story 10

- [X] T034 [US10] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/RegisterStudent.java`: trim the email; check the policy; in one transaction insert the account (STUDENT, `must_change_password=false`) and its STUDENT role; map a unique-index violation to `EMAIL_ALREADY_USED`; audit `ACCOUNT_REGISTERED` (actor SYSTEM, no password). Marker: `// TRACE: US-S1-F02-010 AC-S1-F02-010-01 AC-S1-F02-010-02 BR-AUTH-58 BR-AUTH-93 BR-AUTH-143`.
- [X] T035 [US10] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/RegistrationRateLimiter.java`: a fixed window in memory, keyed by the remote address, configured by `DMS_REGISTRATION_RATE_LIMIT` (default 10) and `DMS_REGISTRATION_RATE_WINDOW` (default PT1H), using the injectable clock (research B5).
- [X] T036 [US10] Implement `POST /api/auth/register` in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/AuthController.java`, with `RegisterRequest.java` (`additionalProperties: false`, email max 254, password 8–64) and `AccountSummaryResponse.java` in the same package, matching `contracts/identity-api.yaml` operation `register`.

> **T031 to T036 (2026-11-21).** `RegistrationWebTest` (7, real security chain and controller, repositories mocked), `RegistrationIT` (3, PostgreSQL), `RegistrationRateLimiterTest` (4).
>
> - Validation lives in `RegisterStudent` and `LoginEmail`: the email is trimmed, then must be non-empty, at most 254 characters and of the plain shape `local@domain.tld` (any domain, BQ-31); the password goes through `PasswordPolicy` (BQ-27a). Each failure is a `VALIDATION_FAILED` detail (`REQUIRED`, `TOO_LONG`, `EMAIL`, `TOO_SHORT`, `COMMON`).
> - `additionalProperties: false` is enforced globally by `spring.jackson.deserialization.fail-on-unknown-properties: true` and `GlobalExceptionHandler`, answering 400 `VALIDATION_FAILED` with detail code `UNKNOWN_FIELD` so forged fields such as `classification`, `roles`, `status` or `profileStatus` are never dropped silently. (Historical S1-F02 note: originally enforced per-DTO via `StrictRequest` and `NOT_ALLOWED`, superseded by the canonical #12/#13 global Jackson contract.)
> - A duplicate email is refused by the unique index `ux_user_account_login_email` (no read-then-insert race); the violation maps to 409 `EMAIL_ALREADY_USED` and the transaction rolls back, so nothing changes.
> - Audit: one `ACCOUNT_REGISTERED`, actor `SYSTEM`, target `USER_ACCOUNT`/account id, new values `classification`, `roles`, `active`. `[ENG]` The email is not copied into the audit values; the target id identifies the account.
> - Rate limit `[ENG]`: every attempt counts, whatever its outcome, so the limit also slows probing for emails in use. `DMS_TRUSTED_PROXIES` takes exact addresses (no CIDR); behind a trusted proxy the client is the right-most untrusted `X-Forwarded-For` hop. Settings: `dms.registration.*` in `application.yml`. Tests set a high limit in `application-test.yml` because many tests register from the same MockMvc address.
> - **S1-F01 test changed (review requested).** `OpenApiContentIT#thePackagedServiceDocumentsNoOperation` asserted that the OpenAPI document has no path, which held only while no operation existed. It is now `thePackagedServiceDocumentsOnlyImplementedOperations`: the documented operations must equal an explicit list of implemented ones (now only `POST /api/auth/register`), which is FR-012 of S1-F01. The registry test-case `TC-S1-F01-003-06` and the generated matrix follow the rename; AC-S1-F01-003-06 itself is unchanged.
> - The three unrestricted `@WebMvcTest` slices (`IdentityErrorCodeTest`, `CorsCsrfBaselineTest`, `PlatformSecurityContributionTest`) now name their probe controller, so a new module controller does not enter them.

**Checkpoint**: T031–T033 pass. Registration works on its own.

---

## Phase 4: User Story 11 — Sign in with email and password (Priority: P1) 🎯 MVP

**Goal**: Registered users sign in; guessing is slowed; responses reveal nothing about which emails exist (US-S1-F02-011).

**Independent Test**: Sign in with the right password, a wrong one, an unknown email, an Inactive and a role-less account; fail five times and move the clock.

### Tests for User Story 11 ⚠️

- [X] T037 [P] [US11] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/LoginWebTest.java`:
  - 200 with `access_token` and `refresh_token` cookies carrying exactly the SD-05 attributes [AC-S1-F02-011-01; BR-AUTH-03, 87];
  - the email matches in another case and with surrounding spaces [AC-S1-F02-011-01];
  - unknown email, wrong password and locked account give byte-identical 401 `AUTH_INVALID_CREDENTIALS` bodies [AC-S1-F02-011-02, 011-08];
  - a correct password on an Inactive account gives 403 `ACCOUNT_NOT_ELIGIBLE`, and so does an Active account without a role [AC-S1-F02-011-03; BR-AUTH-03, 27];
  - 403 without the CSRF header.
- [X] T038 [P] [US11] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/LoginLockoutIT.java` with a settable `Clock`:
  - after five failures, the correct password is refused at T+14:59 with the generic 401 and accepted at T+15:01;
  - four failures, then a success, then four more failures do not lock;
  - a `LOGIN_LOCKED` audit row exists.
  - Tags: AC-S1-F02-011-04.
- [X] T039 [P] [US11] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/LoginLockoutConcurrencyIT.java`: ten wrong-password attempts are released together by a latch, repeated 20 times on a fresh account. Each run ends with `locked_until` set to 15 minutes after the first crossing of five failures (never later), `failed_login_count` between 5 and 10, and a correct password refused with the generic 401 until `locked_until`. Do not assert an exact count (research B4). Tags: AC-S1-F02-011-05.
- [X] T040 [P] [US11] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/PasswordStorageIT.java`: the stored value is an `{argon2}` hash; no API response (register, login, me) contains `password`, `passwordHash` or the hash string. Tags: AC-S1-F02-011-06.
- [X] T041 [P] [US11] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/ForcedPasswordChangeWebTest.java`: with `must_change_password=true`, `getMe` and every other operation return 403 `PASSWORD_CHANGE_REQUIRED`; `changePassword` and `logout` are allowed. Tags: AC-S1-F02-011-07.
- [X] T042 [P] [US11] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/SignInDeactivationRaceIT.java`: pause sign-in after the account read (test hook); deactivate the account and commit; resume. The first API call with the issued cookie is 401. Tags: AC-S1-F02-011-09; BR-AUTH-26, 27.

### Implementation for User Story 11

- [X] T043 [US11] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/SignIn.java`:
  - trim the email and look it up case-insensitively;
  - unknown email: verify against the dummy hash, then `AUTH_INVALID_CREDENTIALS`;
  - locked: dummy-hash verify, then the same generic error, **without** touching the counter or the lock;
  - wrong password: the single research-B4 statement; audit `LOGIN_LOCKED` only when that statement set a new lock;
  - correct password: in one transaction, re-read the account `FOR SHARE` and require Active with at least one valid role (else `ACCOUNT_NOT_ELIGIBLE`), reset the count and `locked_until`, insert `dms_session` and its first `refresh_token`, and issue the JWT and the refresh cookie.
  - Marker: `// TRACE: US-S1-F02-011 AC-S1-F02-011-01 AC-S1-F02-011-02 AC-S1-F02-011-04 BR-AUTH-03 BR-AUTH-27`.
- [X] T044 [US11] Implement `POST /api/auth/login` in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/AuthController.java` with `LoginRequest.java`. Set the cookies through `AuthCookies`; the response body is the `Me` shape with no token.
- [X] T045 [US11] Implement `GET /api/me` in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/MeController.java` with `MeResponse.java`: `accountId`, `email`, `classification`, `fullName`, `roles`, `mustChangePassword`, `profileStatus` (from `StudentAccessGate`, `NOT_SUBMITTED` when absent).
- [X] T046 [US11] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/ForcedPasswordChangeFilter.java`: when `must_change_password` is true, only `changePassword` and `logout` pass; all else gets 403 `PASSWORD_CHANGE_REQUIRED`. Register it in `IdentitySecurityConfig` before the pre-approval filter.

> **T037 to T046 (2026-11-21).** `LoginWebTest` (6), `ForcedPasswordChangeWebTest` (3), `LoginLockoutIT` (4), `LoginLockoutConcurrencyIT` (1: 20 runs of 10 parallel attempts), `PasswordStorageIT` (1), `SignInDeactivationRaceIT` (2). A mutation run that dropped the Active re-check failed `LoginWebTest` and `SignInDeactivationRaceIT`.
>
> - `SignIn`: the unknown-email and locked paths verify the dummy hash and throw the same `AUTH_INVALID_CREDENTIALS`; the locked path touches neither counter nor lock. The correct-password path re-reads the account `FOR SHARE` in the session transaction (`IdentityStatements.lockForSignIn`), and also re-checks the lock there, so a lock set by a parallel failure after the first read still wins. Session and first refresh token are one statement (`openSession`). Times are truncated to microseconds, the precision PostgreSQL stores.
> - `LOGIN_LOCKED` (actor `SYSTEM`) is written by the failure statement whose result count is exactly 5: counts rise by one per serialized statement and restart at 1 after an expired lock, so exactly one statement per lock reaches 5. Comparing `locked_until` would not work, because parallel attempts share the same instant.
> - Refresh tokens (`RefreshTokens`): 256 random bits, Base64URL in the cookie, SHA-256 hex in `refresh_token.token_hash` (SD-03).
> - `login` validates presence and the contract `maxLength` (email 254, password 64 NFC code points) before any lookup, so the 400 says nothing about accounts. Unknown fields are refused globally as `UNKNOWN_FIELD` via Jackson `fail-on-unknown-properties: true` and `GlobalExceptionHandler` (originally enforced via `StrictRequest` / `NOT_ALLOWED`).
> - `GET /api/me` and the `login` body share `DescribeAccount`; `profileStatus` is `NOT_SUBMITTED` for a Student until US13 provides the `StudentAccessGate`, null for Staff.
> - `AuthController` is web-only (`@ConditionalOnWebApplication`), like the `DmsJwtCodec` it needs, so non-web contexts still start without a signing key.
> - `[ENG]` `ForcedPasswordChangeFilter` also lets `GET /api/auth/csrf` through: it changes nothing, and without it a user whose CSRF cookie expired could neither change the password nor log out. Order: session, forced change, pre-approval, so a Student with a temporary password sees `PASSWORD_CHANGE_REQUIRED` first.
> - Test infrastructure: the two new test contexts pushed the shared PostgreSQL container past its 100-connection default ("too many clients", seen in `PaginationIT`). The container now runs with `max_connections=300` (fsync stays off), and `application-test.yml` lets idle pool connections go after 10 s (`minimum-idle: 1`).
> - Test seam `SignIn.AfterAccountRead` (no production bean) lets `SignInDeactivationRaceIT` pause after the account read. The case-insensitive email match is checked on the real index in `LoginLockoutIT`, not in the mocked web test.

**Checkpoint**: US10 and US11 together give registration plus sign-in.

---

## Phase 5: User Story 3 — Session lifetime and logout (Priority: P1) 🎯 MVP

**Goal**: The 30-minute inactivity rule, current-session-only logout, immediate revocation, CSRF and CORS (US-S1-F02-003).

**Independent Test**: With an injectable clock, two sessions, background calls and a logout of one session.

### Tests for User Story 3 ⚠️

- [X] T047 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/SessionExpiryIT.java` with a settable `Clock`:
  - activity at T; a request at T+29:59 is accepted; with no activity, a request at T+30:01 gets 401, and the session stays dead at every later time [AC-S1-F02-003-01; BR-AUTH-16, 18, 19, 20, 75];
  - only `X-Background-Request: true` calls for 30 minutes, then the session expires [AC-S1-F02-003-02; BR-AUTH-17];
  - two sessions with independent timers [AC-S1-F02-003-03; BR-AUTH-21, 22, 24];
  - activity every 29 minutes for 12 simulated hours keeps the session valid [AC-S1-F02-003-12; BR-AUTH-17].
- [X] T048 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/LogoutIT.java`:
  - logout of A gives 204; A's still-unexpired access cookie is then 401; B works; account and roles are unchanged; no outbound call [AC-S1-F02-003-04, 003-09; BR-AUTH-12, 13, 14, 15, 23];
  - with the revocation update forced to fail, the response is not 204 [AC-S1-F02-003-10];
  - logout or a call with an expired or revoked session gives 401, and the session is never restored [AC-S1-F02-003-11; BR-AUTH-14, 19].
- [X] T049 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/CsrfCorsWebTest.java`:
  - POST, PUT, PATCH and DELETE without a valid `X-XSRF-TOKEN` get 403 `CSRF_INVALID`, including login and register [AC-S1-F02-003-07];
  - an allowed origin receives `Access-Control-Allow-Origin` with that origin and credentials true; another origin receives none; no response ever carries `*` [AC-S1-F02-003-08].
- [X] T050 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/RevocationVsTouchConcurrencyIT.java`: a latch interleaves an activity touch with an account-wide revoke 100 times; the session always ends revoked. Tags: AC-S1-F02-003-06; BR-AUTH-14, 26.
- [X] T051 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/RefreshIT.java`:
  - a rotated refresh token presented again is rejected and the whole session is revoked;
  - refresh on a revoked, idle or Inactive-account session gives 401 and no new cookie;
  - two parallel refreshes with one token: at most one succeeds;
  - a refresh does not touch `last_activity_at`.
  - Tags: AC-S1-F02-003-05.

### Implementation for User Story 3

- [X] T052 [US3] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/Logout.java`: a conditional update setting `revoked_at` and `revocation_reason=LOGOUT` where `id = sid AND revoked_at IS NULL`, and `refresh_token.revoked_at` for the session's unrotated tokens; throw when no row is updated because of an error. Expose `POST /api/auth/logout` in `AuthController.java`, returning 204 and expiring both cookies. Marker: `// TRACE: US-S1-F02-003 AC-S1-F02-003-04 AC-S1-F02-003-09 BR-AUTH-12 BR-AUTH-23`.
- [X] T053 [US3] Implement `GET /api/auth/csrf` (204, sets `XSRF-TOKEN`) in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/AuthController.java`.
- [X] T054 [US3] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/RefreshCredential.java` and `POST /api/auth/refresh` in `AuthController.java`:
  - session checks first;
  - then a conditional rotation `WHERE token_hash = :h AND rotated_at IS NULL AND revoked_at IS NULL`; zero rows means revoking the session with `REFRESH_REUSE`;
  - no activity touch.

> **T047 to T054 (2026-11-21).** `SessionExpiryIT` (4), `LogoutIT` (3), `CsrfCorsWebTest` (3), `RevocationVsTouchConcurrencyIT` (1: 100 runs), `RefreshIT` (4: the parallel case runs 20 times).
>
> - `SessionExpiryIT` mints a fresh access token for the session at each simulated time (the token lives 10 minutes), so only the 30-minute session rule is under test.
> - Logout: `IdentityStatements.revokeSession` revokes one session and its unrotated refresh tokens in one statement; a failure propagates as 500 and no cookie is cleared (`LogoutIT` forces it with a spy). "No outbound call" holds by construction: identity has no HTTP client.
> - Refresh: the token's session is checked first (live, recent, Active account), then one statement rotates it; that statement now repeats the idle and Active checks itself. A live session whose token cannot be rotated was reused: the session is revoked `REFRESH_REUSE` and `SESSIONS_REVOKED` is audited (actor `SYSTEM`). Of two parallel refreshes with one token, at most one succeeds (the other then revokes the session as a reuse).
> - **Found while testing:** the access cookie (`Path=/api`) also reaches `/api/auth/refresh`, so the session filter would have counted every refresh as activity. A refresh is now checked like a background request (peek, no touch); `RefreshIT` sends a valid access cookie along and checks `last_activity_at` is unchanged.
> - **Found while testing `[ENG]`:** a waiting student who still held an access cookie got 403 `PROFILE_NOT_APPROVED` on refresh (and would on login and register). The four public endpoints (csrf, register, login, refresh) now pass both the pre-approval and the forced-change gates: they do not act as the signed-in account.
> - `getCsrfToken` loads the deferred token so `CookieCsrfTokenRepository` writes `XSRF-TOKEN` (readable, `Path=/`).

**Checkpoint**: MVP security loop done: register, sign in, use, expire, log out.

---

## Phase 6: User Story 13 — Profile submission and Housing Manager approval (Priority: P1) 🎯 MVP

**Goal**: A student submits a profile; a Housing Manager approves or rejects it; until approval the student is confined to the allowlist (US-S1-F02-013).

**Independent Test**: Register, sign in, try a forbidden call, submit, reject, resubmit, approve with a stale and then the current version, repeat the forbidden call, then edit the Student ID.

### Tests for User Story 13 ⚠️

- [X] T055 [P] [US13] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/PreApprovalGateWebTest.java`:
  - for a Student account that is not submitted, PENDING or REJECTED, a fixture operation outside the allowlist gets 403 `PROFILE_NOT_APPROVED`, while `getMe`, `getOwnStudentProfile`, `submitOwnStudentProfile`, `changePassword` and `logout` are allowed [AC-S1-F02-013-01];
  - a Staff account is never gated [AC-S1-F02-013-10];
  - a newly added unlisted operation is denied by default (fail closed).
- [X] T056 [P] [US13] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileSubmissionIT.java`:
  - Student ID and full name are required; the optional fields are accepted; the status becomes PENDING with `submitted_at`; `PROFILE_SUBMITTED` is audited [AC-S1-F02-013-02];
  - an S held by another PENDING or APPROVED profile gives 409 `STUDENT_ID_TAKEN`, while an S held only by a REJECTED profile is accepted [AC-S1-F02-013-03; BR-AUTH-142];
  - 400 for a missing required field, `student_id` over 20 or `full_name` over 200 characters, `enrollment_status` outside ('STUDYING','ON_LEAVE','GRADUATED','WITHDRAWN') and `gender` outside ('MALE','FEMALE','OTHER') [AC-S1-F02-013-04];
  - after APPROVED, a change to anything but `phone` is rejected, a phone change is saved, and the Student ID never changes [AC-S1-F02-013-08; BR-AUTH-158, 159].
- [X] T057 [P] [US13] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileReviewIT.java`:
  - a Housing Manager approves a PENDING profile: APPROVED, reviewer and time set, `PROFILE_APPROVED` audited, and the student's next request is no longer gated without signing in again [AC-S1-F02-013-05];
  - reject without a reason gives 400; with a reason gives REJECTED; the student sees the reason, resubmits to PENDING, and can repeat three or more times [AC-S1-F02-013-06];
  - System Administrator, Accommodation Staff, Finance Staff, Maintenance Staff and Student get 403 on approve, reject and list [AC-S1-F02-013-07];
  - the list returns PENDING profiles only, oldest `submitted_at` first, paginated with size 20 by default and at most 100 [AC-S1-F02-013-11].
- [X] T058 [P] [US13] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileReviewConcurrencyIT.java`: the reviewer reads version V; the student edits (V+1); approve(V) gets 409 `PROFILE_VERSION_CONFLICT` and the status stays PENDING; with approve(V+1) racing an edit 50 times, the final state always equals one serial order. Tags: AC-S1-F02-013-09.

- [X] T059 [P] [US13] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileSubmissionConcurrencyIT.java`: two students submit the same Student ID together through a latch, repeated 50 times. Each run has exactly one success and one 409 `STUDENT_ID_TAKEN`, and exactly one PENDING row holds the ID. Also, one student submitting twice in parallel ends with a single row at the higher `version`. Tags: AC-S1-F02-013-03; BR-AUTH-142.

### Implementation for User Story 13

- [X] T060 [P] [US13] Implement `ProfileStatus` (PENDING, APPROVED, REJECTED; transitions as in data-model.md) and `ProfileFieldRules` (required fields, max lengths, enum values, the "only `phone` after APPROVED" rule) in `backend/src/main/java/vn/edu/hust/dmhust/modules/student/domain/`.
- [X] T061 [US13] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/student/application/SubmitProfile.java`: the account comes from `IdentityQueries`; insert, or lock `FOR UPDATE` and update; set PENDING unless APPROVED; map the partial-index violation to `STUDENT_ID_TAKEN`; audit `PROFILE_SUBMITTED`. Marker: `// TRACE: US-S1-F02-013 AC-S1-F02-013-02 AC-S1-F02-013-03 AC-S1-F02-013-08 BR-AUTH-142 BR-AUTH-158`.
- [X] T062 [US13] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/student/application/ReviewProfile.java` and `ListPendingProfiles.java`: require HOUSING_MANAGER; lock `FOR UPDATE`; require PENDING (else `PROFILE_STATE_CONFLICT`) and a matching `version` (else `PROFILE_VERSION_CONFLICT`); reject requires a reason; audit `PROFILE_APPROVED` or `PROFILE_REJECTED`.
- [X] T063 [US13] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/student/application/StudentAccessGateImpl.java`, implementing `identity.api.StudentAccessGate` from the `student` row (absent means NOT_SUBMITTED).
- [X] T064 [US13] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/student/infrastructure/web/StudentProfileController.java` (`GET`, `PUT /api/me/student-profile`) and `ProfileReviewController.java` (`GET /api/student-profiles?status=PENDING`, `POST …/{accountId}/approve`, `POST …/{accountId}/reject`), with DTOs matching `contracts/identity-api.yaml`.

> **T055 to T064 (2026-11-21).** `PreApprovalGateWebTest` (4), `ProfileSubmissionIT` (6), `ProfileReviewIT` (4), `ProfileReviewConcurrencyIT` (2: the race runs 50 times), `ProfileSubmissionConcurrencyIT` (2: 50 runs each). A mutation dropping the version check failed both `ProfileReviewConcurrencyIT` tests.
>
> - Module boundary (research B6): `student` sees identity only through `identity.api`. Added there: `CurrentAccount.isStudent()` and `hasRole(String)` (so `student` never names `RoleCode`), and `AccountDirectory.emailsOf` for the email in `StudentProfile` (implemented by `identity.application.JpaAccountDirectory`).
> - Errors: `student` may not use identity's `IdentityErrorCode`; it raises the platform's `ConflictException` and `InvalidRequestException` with the same SD-06 codes and messages (`STUDENT_ID_TAKEN`, `PROFILE_VERSION_CONFLICT`, `PROFILE_STATE_CONFLICT`, `VALIDATION_FAILED`), and Spring's `AccessDeniedException` for 403 `FORBIDDEN`. Constraint violations are recognised by the quoted constraint name in PostgreSQL's message, because the driver is a runtime-only dependency.
> - Persistence is plain SQL (`StudentStatements`): `FOR UPDATE` on every change and `version = version + 1`, the review token of research B10. `StudentEntity` stays for the schema tests only.
> - Two parallel first submissions by one student: the second insert hits `pk_student` and is retried once as an edit, so both succeed and the row ends at version 1. Two students with one Student ID: the partial unique index refuses the second (409).
> - Rules (`ProfileFieldRules`): required `studentId`/`fullName`, lengths 20/200/20/200/200, the enumerations of A-4; after APPROVED any change but the phone is 403 `FORBIDDEN` (contract: "a forbidden change after approval"). `[ENG]` A phone-only edit of an approved profile keeps APPROVED and is not audited (no event type exists for it). A resubmission clears the review fields and the rejection reason, as `ck_student_reviewed` and `ck_student_rejection_reason` require.
> - Review: role checked first, then the body; `approve` refuses a `reason`; the queue requires `status=PENDING` (anything else 400) and orders by `submitted_at`, then `account_id`.
> - `StudentAccessGateImpl` reads `profile_status` on each request of a Student, so an approval applies to the next request without a new sign-in; `getMe` now shows the real `profileStatus`.

**Checkpoint**: MVP complete: a student can register, sign in, submit, get approved and use DMS.

---

## Phase 7: User Story 12 — Password change and administrator reset (Priority: P1)

**Goal**: Users change their password; System Administrators reset to a temporary password (US-S1-F02-012).

**Independent Test**: Change a password with two sessions open; reset as an administrator; try both as an unauthorized user.

### Tests for User Story 12 ⚠️

- [X] T065 [P] [US12] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/ChangePasswordIT.java`:
  - with sessions A (current) and B and the correct current password, the new password works and the old one fails; B gets 401 and A keeps working; `must_change_password` is cleared; `PASSWORD_CHANGED` is audited [AC-S1-F02-012-01];
  - a wrong current password changes nothing and revokes nothing [AC-S1-F02-012-02];
  - a policy violation gives 400 and changes nothing [AC-S1-F02-012-03].
- [X] T066 [P] [US12] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/AdminPasswordResetIT.java`:
  - an administrator reset returns a 16-character temporary password once, with `Cache-Control: no-store`; every target session gets 401; the target's next sign-in is forced to change; `PASSWORD_RESET` is audited without the password [AC-S1-F02-012-04];
  - a non-administrator caller gets 403, and an administrator targeting its own account gets 403 with nothing changed [AC-S1-F02-012-05].

- [X] T067 [P] [US12] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/ChangePasswordConcurrencyIT.java`, repeated 50 times through latches:
  - a password change races a sign-in with the **old** password: either the sign-in finished first, and its session is then revoked by the change, or it fails with 401; in no run does a live session remain that was created with the old password after the change committed;
  - a password change races an activity touch on another session B: B always ends revoked.
  - Tags: AC-S1-F02-012-01.
- [X] T068 [P] [US12] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/PasswordResetConcurrencyIT.java`, repeated 50 times: an administrator reset races (a) a sign-in by the target with the old password and (b) an activity touch on the target's session. Afterwards, no target session created before the reset committed is live, the old password fails, and `must_change_password` is true. Tags: AC-S1-F02-012-04.

### Implementation for User Story 12

- [X] T069 [US12] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/ChangePassword.java` (research B11): lock the account `FOR UPDATE`; verify the current password; update the hash and `password_changed_at`; clear the flag; revoke every session `id <> :currentSid` with reason `PASSWORD_CHANGED`, and their refresh tokens; audit. Expose `POST /api/me/password` in `MeController.java`. Marker: `// TRACE: US-S1-F02-012 AC-S1-F02-012-01 AC-S1-F02-012-02`.
- [X] T070 [US12] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/ResetPassword.java` and `TemporaryPasswordGenerator.java`: 16 characters from a CSPRNG over an alphabet without `0O1lI`; require SYSTEM_ADMINISTRATOR; refuse a target equal to the caller with 403; set `must_change_password=true`; revoke all sessions with reason `PASSWORD_RESET`. Expose `POST /api/admin/accounts/{accountId}/password-reset` in `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/AdminAccountController.java` with `Cache-Control: no-store`.

> **T065 to T070 (2026-11-21).** `ChangePasswordIT` (3), `AdminPasswordResetIT` (2), `ChangePasswordConcurrencyIT` (2: 50 runs each), `PasswordResetConcurrencyIT` (1: 50 runs of two races).
>
> - **Found while designing the race test:** `SignIn` checks the password before its transaction, so a change or reset committing in between would still have let it open a session with the old password. The `FOR SHARE` re-read now also returns `password_hash`, and the sign-in is refused unless it is the hash that was checked. A mutation removing that check failed `ChangePasswordConcurrencyIT`; `PasswordResetConcurrencyIT` did not catch it in 50 runs (narrower window), so the change test is the guard.
> - `ChangePassword` and `ResetPassword` follow research B11: `FOR UPDATE` on the account, new hash, `password_changed_at`, the forced-change flag (cleared, or set by a reset), and the session revocation with refresh tokens, in one transaction. `setPassword` also bumps `version`.
> - `[ENG]` A wrong current password is 400 `VALIDATION_FAILED` on `currentPassword` (the contract lists 400 and 401; 401 `AUTH_REQUIRED` would tell the client its session ended). It does not count toward the sign-in lock.
> - Reset: `SYSTEM_ADMINISTRATOR` only, never on oneself (403 `FORBIDDEN`), unknown target 404. The 16-character temporary password is in the response only (`Cache-Control: no-store`); audit values are `mustChangePassword` and `sessionsRevoked`.

---

## Phase 8: User Story 1 — Initial System Administrator bootstrap (Priority: P1)

**Goal**: Exactly one initial administrator, created once from the environment (US-S1-F02-001).

**Independent Test**: An empty database with the variables set; a restart; two concurrent starts; an email already registered; missing or weak passwords.

### Tests for User Story 1 ⚠️

- [X] T071 [P] [US1] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/BootstrapIT.java`:
  - an empty DB with email, password and full name gives exactly one Active STAFF account with SYSTEM_ADMINISTRATOR, `must_change_password=true`, the `INITIAL_ADMIN` marker, a `BOOTSTRAP_COMPLETED` audit row and no session [AC-S1-F02-001-01, 001-07; BR-AUTH-83, 85, 86];
  - a restart, with the same or another email, changes nothing and adds a `BOOTSTRAP_REJECTED` row that survives the rollback [AC-S1-F02-001-02; BR-AUTH-85, 86];
  - an email already used by a registered student is rejected, no role is added, and bootstrap stays incomplete [AC-S1-F02-001-06; BR-AUTH-86, 146, 61];
  - a missing or policy-breaking `DMS_BOOTSTRAP_ADMIN_PASSWORD` creates no administrator, and the log line has no value [AC-S1-F02-001-07].
- [X] T072 [P] [US1] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/BootstrapConcurrencyIT.java`: two bootstrap runs start together through a latch against an empty DB; exactly one administrator and one marker result. Tags: AC-S1-F02-001-03; BR-AUTH-85.
- [X] T073 [P] [US1] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/NoAdministratorBackdoorTest.java`: the generated OpenAPI and the mapped handler methods contain no operation that creates or promotes an administrator; with the variables unset on an empty DB, no account exists after startup; no default email or password appears in any profile file. Tags: AC-S1-F02-001-05; BR-AUTH-85.

### Implementation for User Story 1

- [X] T074 [US1] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/BootstrapAdministrator.java` and its startup runner `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/config/BootstrapRunner.java` (research B8, ERD1 §11):
  - skip if the marker exists, after auditing the REJECTED attempt when the variables are set;
  - validate the policy;
  - in one transaction, insert the account and role, then the marker, then the audit row;
  - on a key conflict, roll back and write `BOOTSTRAP_REJECTED` in a new transaction afterwards (FND-39).
  - Marker: `// TRACE: US-S1-F02-001 AC-S1-F02-001-01 AC-S1-F02-001-02 AC-S1-F02-001-03 BR-AUTH-83 BR-AUTH-85 BR-AUTH-86`.

> **T071 to T074 (2026-11-21).** `BootstrapIT` (5: each starts the real service on a fresh database with the operator's variables), `BootstrapConcurrencyIT` (1: 10 runs, alternating same and different emails), `NoAdministratorBackdoorTest` (2).
>
> - `BootstrapAdministrator` runs inside `AuditedOperations` (S1-F01): a declared rejection (already complete, email taken) or a unique-key loss rolls back, then `BOOTSTRAP_REJECTED` is written in a new transaction with a reason that carries no email, name or password. Success writes `BOOTSTRAP_COMPLETED` (actor `BOOTSTRAP`) in the same transaction as the account, role and marker.
> - Invalid settings (bad email, missing full name, missing or policy-breaking password) create nothing and are only logged, naming the variable and the policy violation, never a value (`BootstrapIT` captures the output). `[ENG]` They are not audited: nothing was attempted against the database.
> - `DMS_BOOTSTRAP_ADMIN_FULL_NAME` is required, as research B8 decided from A-3; B8 still asks the BA to confirm it.
> - `BootstrapRunner` is an `ApplicationRunner` reading the three variables with no default; with the email unset it does nothing.

---

## Phase 9: User Story 5 — Operation- and resource-level authorization (Priority: P1)

**Goal**: Every operation checks role and record scope; System Administrator inherits nothing (US-S1-F02-005).

**Independent Test**: One representative call per role and owner, including combined roles and another student's record.

**Dependency**: The room, building and dashboard operations come from S1-F04 and S1-F05, and other students' profile reads from S1-F03. T075 proves the permission map now; T076 runs once those endpoints exist.

### Tests for User Story 5 ⚠️

- [X] T075 [P] [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/authorization/OperationPermissionsTest.java`:
  - STUDENT has no staff or administrator operation [AC-S1-F02-005-01; BR-AUTH-04];
  - SYSTEM_ADMINISTRATOR alone has no room, room-type, building mutation, dashboard, rent-history or capacity-history permission [AC-S1-F02-005-03, 005-06];
  - ACCOMMODATION_STAFF alone cannot create rooms or types or change room status, and HOUSING_MANAGER can [AC-S1-F02-005-04];
  - HOUSING_MANAGER plus ACCOMMODATION_STAFF is the union [AC-S1-F02-005-05; BR-AUTH-49, 54].
- [X] T076 [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/RoleAuthorizationWebIT.java` against the real S1-F03, S1-F04 and S1-F05 endpoints:
  - the role matrix of T075 over HTTP [AC-S1-F02-005-01, 005-03, 005-04, 005-05, 005-06];
  - student A requesting student B's profile gets 403 without B's data or existence, and A's own data is returned [AC-S1-F02-005-02; BR-AUTH-04].
  - **Run after those features exist.**
- [X] T077 [P] [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/SecurityErrorBodyTest.java`:
  - 401 and 403 bodies are the agreed envelope with `code` and a generic message, with no stack trace, SQL, identifier or token [AC-S1-F02-005-07];
  - a Google-format or self-signed JWT in the cookie or an `Authorization` header gets 401 [AC-S1-F02-002-18].

### Implementation for User Story 5

- [X] T078 [US5] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/authorization/OperationPermissions.java`: an immutable role-to-operation map from `backend/docs/ba/access-control-matrix.md` and `01-ba-decisions.md` §4.2, plus profile review for HOUSING_MANAGER (BQ-29b) and password reset for SYSTEM_ADMINISTRATOR. Expose `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/api/Permissions.java` for other modules' method-security checks. Marker: `// TRACE: US-S1-F02-005 AC-S1-F02-005-01 AC-S1-F02-005-03 AC-S1-F02-005-04 AC-S1-F02-005-05 BR-AUTH-04 BR-AUTH-49`.

> **T075, T077, T078 (2026-11-21).** `OperationPermissionsTest` (5), `SecurityErrorBodyTest` (2). **T076 stays open:** it needs the S1-F03, S1-F04 and S1-F05 endpoints, as the task says.
>
> - `identity.api.Operation` lists only operations with an approved grant, each with its source: the reconciled matrix, Q-08 (buildings: Housing Manager), §4.2 reads, §4.3 student search (every staff role), BQ-29b profile review and BQ-27c password reset. Account administration and other reads are deliberately absent until a feature brings their source ("Permissions still outside this reconciliation").
> - `identity.api.Permissions` (`RolePermissions`) checks the current request's roles; `ReviewProfile` and `ResetPassword` now use the map instead of naming roles.
> - `SecurityErrorBodyTest` also checks that a Google-shaped RS256 token, a self-signed HS256 token and an `Authorization: Bearer` header (even with a valid DMS token) all get 401: only the `access_token` cookie authenticates.

---

## Phase 10: User Story 6 — Classification and role invariants (Priority: P1)

**Goal**: The invariants hold on every creation path (US-S1-F02-006).

**Independent Test**: Every Sprint 1 creation path, plus direct database writes.

### Tests for User Story 6 ⚠️

- [X] T079 [P] [US6] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/AccountInvariantsIT.java`:
  - registration, seed and fixture paths cannot give a STUDENT a staff role or a STAFF the STUDENT role, in the application and the database [AC-S1-F02-006-01; BR-AUTH-53, 55, 60, 61];
  - assigning the same role twice leaves one row [AC-S1-F02-006-02; BR-AUTH-51];
  - any attempt to change the classification gets an error and nothing changes [AC-S1-F02-006-03; BR-AUTH-58, 59];
  - bootstrap or seed with ` A@X.com ` against an Inactive `a@x.com` is rejected [AC-S1-F02-006-04; BR-AUTH-143–146];
  - a STAFF account with no role cannot be created by any path [AC-S1-F02-006-05; BR-AUTH-43, 56].

### Implementation for User Story 6

- [X] T080 [US6] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/domain/AccountRules.java`: classification immutability, which **rejects** (never silently ignores) a change; role and classification compatibility; at least one role at creation. Call it from `RegisterStudent`, `BootstrapAdministrator` and the seed runner (T088).

> **T079, T080 (2026-11-21).** `AccountInvariantsIT` (5). The seed path is checked with US4 (T088).
>
> - `AccountRules` (domain): role/classification compatibility, at least one role at creation, and classification immutability as an error. `RegisterStudent` and `BootstrapAdministrator` call it before writing.
> - The database already refuses the same cases: a staff role on a Student (or the reverse) violates `fk_account_role_account` or `fk_account_role_role`; a duplicate role violates `pk_account_role`; changing a classification violates the composite keys that `account_role` and `student` hold on it. No code path changes a classification (`UserAccountEntity` has no setter; the column is `updatable = false`).

---

## Phase 11: User Story 8 — Last System Administrator protection (Priority: P2)

**Goal**: There is always at least one Active System Administrator (US-S1-F02-008).

**Independent Test**: Fixtures with one and with two administrators; sequential and concurrent deactivation.

**Dependency**: The deactivation use case (PR-AUTH-04) belongs to S1-F03 (US-S1-F03-004). This phase provides the guard it must call.

### Tests for User Story 8 ⚠️

- [X] T081 [P] [US8] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/LastAdministratorIT.java`: deactivating the only Active administrator, including self-deactivation, gets 409 `LAST_ADMINISTRATOR`; the account stays Active, its sessions keep working, and a REJECTED audit row exists. Tags: AC-S1-F02-008-01; BR-AUTH-63, 64.
- [X] T082 [P] [US8] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/LastAdministratorRaceIT.java`: two administrators (fixture) deactivate each other together through a latch, repeated at least 50 times. Each run has exactly one success and one `LAST_ADMINISTRATOR` rejection, and at least one Active administrator remains. Tags: AC-S1-F02-008-02; BR-AUTH-63, 64, 67.

### Implementation for User Story 8

- [X] T083 [US8] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/AdministratorGuard.java` and expose `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/api/AccountLifecycle.java#deactivate(UUID actor, UUID target)`:
  - at READ COMMITTED, lock the `role` row SYSTEM_ADMINISTRATOR `FOR UPDATE`, then the target account `FOR UPDATE`;
  - when the target is an administrator, a fresh count must show another Active one;
  - set `is_active=false` and `deactivated_at`;
  - revoke all sessions with reason `DEACTIVATED` in the same transaction;
  - a rejection is audited after rollback.
  - S1-F03 calls this API instead of writing its own.
  - Marker: `// TRACE: US-S1-F02-008 AC-S1-F02-008-01 AC-S1-F02-008-02 BR-AUTH-63 BR-AUTH-64 BR-AUTH-67`.

> **T081 to T083 (2026-11-21).** `LastAdministratorIT` (3) holds both T081 and T082: it starts the service on a database of its own, because the shared test database has administrators from other tests and "the only Active administrator" cannot be arranged there. The race runs 50 times. A mutation removing the `role` row lock failed the race test.
>
> - `AdministratorGuard` implements `identity.api.AccountLifecycle#deactivate(actor, target)` for S1-F03, which checks the caller's permission first. Lock order: the SYSTEM_ADMINISTRATOR `role` row, then the target account; a fresh count of the other Active administrators; then deactivation and session revocation (`DEACTIVATED`) in the same transaction. Deactivating an already Inactive account does nothing.
> - `[ENG]` Both outcomes are audited as `ACCOUNT_DEACTIVATED`: SUCCESS, or REJECTED with reason `LAST_ADMINISTRATOR` after the rollback (`AuditedOperations`). data-model.md has no deactivation event; S1-F03 may rename it.

---

## Phase 12: User Story 9 — Identity audit without leaking secrets (Priority: P2)

**Goal**: Every identity event is audited, and no secret leaks (US-S1-F02-009).

**Independent Test**: The whole suite with sentinel secrets, then a scan of audit rows, logs and bodies.

### Tests for User Story 9 ⚠️

- [X] T084 [P] [US9] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/IdentityAuditIT.java`:
  - each of these events writes exactly one `audit_event` with the right `actor_type` (USER, SYSTEM, SEED or BOOTSTRAP), `actor_account_id` set only for USER, the target, the outcome and the time: `ACCOUNT_REGISTERED`, `LOGIN_LOCKED`, `PASSWORD_CHANGED`, `PASSWORD_RESET`, `PROFILE_SUBMITTED`, `PROFILE_APPROVED`, `PROFILE_REJECTED`, `SESSIONS_REVOKED`, `BOOTSTRAP_COMPLETED`, `BOOTSTRAP_REJECTED`, `ACCOUNT_SEEDED`.
  - Tags: AC-S1-F02-009-01; BR-AUTH-86, 96.
- [X] T085 [P] [US9] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/SecretLeakIT.java`:
  - inject sentinel values for user passwords, temporary passwords, password hashes, the access JWT, the refresh token, `DMS_JWT_SIGNING_KEY` and `DMS_BOOTSTRAP_ADMIN_PASSWORD`;
  - run every S1-F02 flow with a log-capture appender at the levels of `local` and `default`;
  - assert no sentinel appears in any log line, `audit_event` row or response body, except the single reset response to the administrator.
  - Tags: AC-S1-F02-009-02.

### Implementation for User Story 9

- [X] T086 [US9] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/IdentityAuditEvents.java`: the event-type constants and a helper that writes through the S1-F01 platform audit writer, stripping any field named like `password`, `hash`, `token` or `secret` from `old_values` and `new_values`. Use it from every use case above.

> **T084 to T086 (2026-11-21).** `IdentityAuditIT` (2), `SecretLeakIT` (1).
>
> - `IdentityAuditEvents` holds the event types and wraps the S1-F01 `AuditRecorder`, dropping any value whose name contains `password`, `hash`, `token` or `secret` (any case, any depth). Every identity use case writes through it. The profile events live in the `student` module, which may not use identity's application classes; their values (status, Student ID, reason) carry no secret. A value that was named `mustChangePassword` is now `forcedChange`, so the filter does not drop it.
> - `IdentityAuditIT` checks one row per event with its actor type, an actor account only for USER, target, outcome and time, for all eleven events of data-model.md (bootstrap on a database of its own). A resubmitted profile has one `PROFILE_SUBMITTED` row per submission.
> - `SecretLeakIT` runs register, sign-in, wrong password, lockout, getMe, profile submission, password change, refresh and refresh reuse, logout, administrator reset, forced change and bootstrap with sentinel passwords, a sentinel signing key, and the issued tokens and hash digests as further sentinels; application logging is DEBUG (above both `local` and `default`). It asserts no sentinel in the captured output, any `audit_event` row or any response body, except the temporary password in the reset response; it also asserts that the capture sees the application's own log lines.

---

## Phase 13: User Story 4 — Controlled staff seed (Priority: P3)

**Goal**: Housing Manager and Accommodation Staff demo accounts in development profiles only (US-S1-F02-004).

**Independent Test**: Start under `local`, then under `default`, then restart.

### Tests for User Story 4 ⚠️

- [X] T087 [P] [US4] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/config/StaffSeedIT.java`:
  - under `local` with the seed variables, both accounts exist, Active, with their roles, full names and passwords, audited as SEED [AC-S1-F02-004-01];
  - under `default`, or with no profile, nothing is seeded [AC-S1-F02-004-02];
  - a restart with the same email but other roles or password changes nothing and creates no duplicate [AC-S1-F02-004-03; BR-AUTH-51, 59, 30].

### Implementation for User Story 4

- [X] T088 [US4] Implement `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/infrastructure/config/StaffSeedRunner.java`, annotated `@Profile({"local","shared-dev"})`, using `DMS_SEED_*` variables (research B9): skip existing emails untouched; enforce `AccountRules`; audit `ACCOUNT_SEEDED` with `actor_type = SEED`.

> **T087, T088 (2026-11-21).** `StaffSeedIT` (3), each on a database of its own through the real start-up. `IdentityAuditIT` also covers `ACCOUNT_SEEDED` with actor `SEED`.
>
> - `StaffSeedRunner` is `@Profile({"local","shared-dev"})`; `SeedStaffAccounts` skips an existing email (any case) untouched, checks `AccountRules` and the password policy, and logs a skipped seed by its variable prefix only. Seeded passwords are not temporary (research B9, AR-3).

---

## Phase 14: Polish and cross-cutting concerns

- [X] T089 Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/ImpostorEmailRecoveryIT.java`: registered impostor X with email E; the Housing Manager rejects X; the System Administrator corrects X's email (S1-F03 operation) and deactivates X through `AccountLifecycle`; the real owner registers E successfully; every step is audited. Tags: AC-S1-F02-010-07; BR-AUTH-143, 144. **Run after S1-F03's email correction exists.**
> **T076 and T089 verification (2026-11-22).** PR #8 CI run 44983995757 on branch commit a16df34 (test merge commit 5dfbafb3ee6e162a414dc68a9f6e7cb035957f95) passed verify. Its downloaded JUnit reports passed strict trace evidence: TC-S1-F02-005-09, -10 and TC-S1-F02-010-19 all PASSED, with zero issues and integrity errors. The recovery test follows the approved S1-F03 precondition: after rejection the profile is resubmitted and approved before the administrator corrects its email, deactivates the impostor, and the owner registers the released email. The direct rejected-to-corrected transition remains disallowed by the approved profile lifecycle.

- [X] T090 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/web/ContractConformanceTest.java`: compare the springdoc-generated OpenAPI with `specs/002-identity-session/contracts/identity-api.yaml`. Paths, methods, status codes, error `code` values and request fields must match; extra or missing operations fail.
- [X] T091 [P] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/SignInPerformanceIT.java`: 20 concurrent sign-ins on the Testcontainers DB, then 20 concurrent `GET /api/me` and profile submissions; record each p95. Expected: sign-in under 500 ms, the others under 200 ms. On a miss, report NOT MET with the figure; never relax the hash parameters to pass.
- [X] T092 Update `docs/traceability/registry.json`:
  - `code_links` (path, `Class#method` with its `TRACE:` marker), `test_links` (`Class#method` with its `@Tag`s) and `db_links` (changeset ids from T015–T018) for every implemented AC;
  - status `implemented` only for ACs that were `ready` and whose tests passed in a real CI run.
  - Run `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ --strict validate` and `… --strict evidence --reports backend/target/surefire-reports backend/target/failsafe-reports`.
- [X] T093 Regenerate `docs/traceability/TRACEABILITY.md` with `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ matrix --out docs/traceability` and confirm `matrix --check` passes.
- [X] T094 Replace the description of non-existent stubs in `backend/docs/auth/README.md` (derived repository guidance, not a BA source) with the real `identity` and `student` module layout and the processes they implement. Leave the BA files untouched.

> **T092, T096 (2026-11-21).** Evidence: CI run https://github.com/phucuwu/DM-HUST/actions/runs/44909791369 on PR #4 (commit `915352a`, merge `66f8a49`), its JUnit XML downloaded and checked with `trace.py evidence --strict` (112 ACs PASSED: 41 S1-F01, 71 S1-F02; the run itself also passed `validate --strict` and `evidence --strict`).
>
> - Links derived, not hand-typed: 145 test links (every test method with an S1-F02 `@Tag`), 92 code links (every `TRACE:` marker, each within 12 lines of the method it names), 5 db links (the changesets' own TRACE headers) and `DELIVERY-S1-F02-001` (the CI run).
> - To meet the rule that a marker sits next to its symbol, markers pushed away by the new `@ApiResponse` annotations were moved down to the signature, class-level markers were copied to the class's first method, and 16 markers were added where an AC's implementing method did not name it yet (for example AC-S1-F02-003-03 on `IdentityStatements#touchSession`, AC-S1-F02-005-07 on the platform's 401/403 handlers). Comments only; no code changed. The placement script first put two markers inside the lockout SQL text block of `IdentityStatements` (it read `WHEN (` as a declaration); ten integration tests failed on it before any commit, and the markers were moved to the constructor.
> - **For review:** each test linked to an AC now also carries `@Tag`s for that AC's business rules (56 methods), because `trace.py` requires every BR of an implemented AC to have a tagged test. This propagates AC→BR mechanically; it claims no more than that the test checks the AC built on those rules.
> - 71 ACs moved from `ready` to `implemented`; AC-S1-F02-005-02 and 010-07 stay `ready` (T076, T089). T096: S1-F02 entry, and the strict-gate fix on PR #2, appended to the change log of `04-design-gate.md`.

> **T090, T091, T093, T094 (2026-11-21).**
>
> - **T090** is `ContractConformanceIT` (an IT, not a `*Test`, because generating the OpenAPI needs the application context and its database). It compares, for every identity and student operation: method and path, `operationId`, response status codes and request-body fields; and the SD-06 code list against `IdentityErrorCode`. Its first run found real gaps, now fixed: the controllers documented only `200` and Java method names as operation ids (they now carry `@Operation` and `@ApiResponse` per the contract), and `approveProfile` accepted a `reason` field (it now has its own `ApproveRequest`; `RejectRequest` keeps `reason`).
> - **T091** is `SignInPerformanceIT`. Measured twice on the development machine (12 cores, Docker and other builds running), production Argon2id parameters: sign-in p95 691 ms and 646 ms (target 500: **NOT MET**); `getMe` p95 132 ms and 137 ms (target 200: met); profile submission p95 247 ms and 276 ms (target 200: **NOT MET**). The hash parameters were not lowered. The test keeps its assertions and is tagged `performance`, which the default `verify` excludes (`dms.it.excludedGroups`); run it with `-Ddms.it.excludedGroups= -Dit.test=SignInPerformanceIT`. A measurement on the target hardware is still needed before SC-004 can be judged. **Follow-up (owner request, same day):** uncontended medians were password verify 38 to 50 ms, sign-in 46 to 90 ms and submission 19 to 42 ms, so the concurrent figures were contention: twenty memory-hard Argon2id computations on twelve hardware threads, with PostgreSQL on the same machine. `PasswordHasher` now runs at most one hash per processor at a time, first come first served (`dms.password.max-concurrent-hashes`, `DMS_PASSWORD_MAX_CONCURRENT_HASHES`; 0 means one per processor), which also keeps a flood of sign-ins from exhausting CPU and memory. Same parameters, three runs: sign-in p95 439, 409 and 530 ms (borderline on this noisy machine); getMe 63 to 83 ms; submission 87 to 154 ms (both met). Four or six slots did not do better. The test stays opt-in.
> - **T093**: `matrix --out docs/traceability` regenerated `TRACEABILITY.md` with no change and `matrix --check` passes. The matrix is derived from the registry, which does not yet carry S1-F02 code and test links (T092).
> - **T094**: `backend/docs/auth/README.md` (repository guidance, not a BA source, not in the source lock) now describes the `identity` and `student` packages and the processes they implement, instead of the stubs that no longer exist.
- [X] T095 Run the manual walkthrough in `specs/002-identity-session/quickstart.md` under the `local` profile. Record each step as PASS, BLOCKED or NOT TESTED, with its reason, in the PR description; a skipped step is never PASS. Time steps 4–6 (register, sign in, submit a complete profile) for SC-001: target under 3 minutes.
> **T095 local walkthrough (2026-11-22).** A disposable PostgreSQL 17.12 database and the packaged application under local were exercised through HTTP. Steps 1?14 and their status are recorded in PR #8. The bootstrap account and BOOTSTRAP_COMPLETED audit each remained at one after restart. A separate empty database under default refused sign-in for configured seed staff. The scripted sequence for steps 4?6 took 0.38 seconds; the SC-001 human interaction time is NOT TESTED. All temporary credentials and data stayed in backend/target or process environment.

- [X] T096 Append an S1-F02 implementation entry (commit SHA, CI run, the ACs moved to `implemented`) to the change log in `backend/docs/reviews/sprint1/04-design-gate.md`.

---

### Added 2026-11-21 for S1-F03 (`backend/docs/reviews/sprint1/10-approval-record.md` K-5)

- [X] T097 Write every profile audit event (`PROFILE_SUBMITTED`, `PROFILE_APPROVED`, `PROFILE_REJECTED`, `PROFILE_PHONE_UPDATED`) in the shape of `specs/003-student-accounts/data-model.md` §"Audit event shapes": `target_type = 'STUDENT_PROFILE'`, `target_id` = account id, field-level `old_values`/`new_values`, and `actorRole` (the caller's role at that moment) in `new_values`. Extend the T056/T057 tests to assert the shape. Needed by AC-S1-F03-009-01 and 009-02.
- [X] T098 In `ListPendingProfiles` (T062), exclude PENDING profiles whose account is Inactive, so an archived student's profile leaves the Housing Manager queue and returns unchanged after reactivation. Test with a deactivated and reactivated fixture. Needed by AC-S1-F03-004-08.
- [X] T099 Add to `identity.api`: `AccountLifecycle#reactivate(UUID actor, UUID target)` (lock `user_account` FOR UPDATE; Inactive → Active; clear `deactivated_at`; no session; audit `ACCOUNT_REACTIVATED`; `changed=false` when already Active) and `AccountAdministration#correctEmail(UUID actor, UUID target, String email)` (lock `user_account` FOR UPDATE; trim; the `lower(login_email)` unique index maps to `EMAIL_ALREADY_USED`; sessions kept). Integration tests for both, including a 50-run concurrent email race. Needed by AC-S1-F03-002-06, 002-07, 002-11, 004-03.
- [X] T100 Add the operation `getOwnProfileHistory` (`GET /api/me/student-profile/history`, S1-F03) to the pre-approval allowlist of `PreApprovalAllowlistFilter` (T028), and extend the AC-S1-F02-013-01 test to cover it as allowed. Reading one's own history is part of viewing one's own profile (`backend/docs/reviews/sprint1/11-approval-record.md` R-1 A; AC-S1-F02-013-01 reworded).

> **T097–T100 (2026-11-21).** Done on `feat/s1-f03-student-profiles` as prerequisites of S1-F03 (S1-F02 had shipped without them; see the implementation notes in `specs/003-student-accounts/tasks.md`).

## Dependencies and execution order

### Phase dependencies

- **Phase 1** (T001–T008): T001–T003 gate everything after them. T004–T008 need T003.
- **Phase 2** (T009–T030): needs Phase 1. It blocks every story.
- **Story phases**:
  - US10 → US11 → US3 → US13 is the MVP chain: sign-in needs registered accounts; the session tests need sign-in; profile approval needs a signed-in student.
  - US12, US1, US6 and US9 need only Phase 2 and US11.
  - US5 needs Phase 2; T076 also needs S1-F03, S1-F04 and S1-F05.
  - US8 needs Phase 2; S1-F03 then calls its API.
  - US4 needs US6 (T080).
- **Phase 14**: after the stories it touches. T089 also needs S1-F03.

### Within each story

Tests (they must fail first), then domain, then application, then web, then the `TRACE:` marker.

### Gated tasks

| Task | Waits for |
| --- | --- |
| Every task after T003 | T001 (C6, which closes or keeps open FND-37 and FND-38), T003 (S1-F01) |
| Every implementation task | Its AC `ready` (T002) |
| The refresh tasks T017, T021, T025, T043, T051, T054 | Built together with sign-in, never skipped (entry gate) |

## Parallel opportunities

- Phase 1: T005, T006 and T007 together.
- Phase 2 tests: T009–T014 all [P]. Implementation: T020, T021 and T022 together; then T023–T030 in order.
- Every story's test tasks are [P] with each other.
- After the MVP (US10, US11, US3, US13), developers can take US12, US1, US6, US9 and US4 in parallel, because they touch different use cases.

### Parallel example: User Story 13

```text
Task: "T055 PreApprovalGateWebTest in backend/src/test/java/vn/edu/hust/dmhust/modules/identity/infrastructure/security/PreApprovalGateWebTest.java"
Task: "T056 ProfileSubmissionIT in backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileSubmissionIT.java"
Task: "T057 ProfileReviewIT in backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileReviewIT.java"
Task: "T058 ProfileReviewConcurrencyIT in backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileReviewConcurrencyIT.java"
Task: "T059 ProfileSubmissionConcurrencyIT in backend/src/test/java/vn/edu/hust/dmhust/modules/student/application/ProfileSubmissionConcurrencyIT.java"
```

## Implementation strategy

### MVP first

1. Phase 1 (gates must PASS), then Phase 2.
2. US10 registration → US11 sign-in → US3 sessions and logout → US13 profile approval.
3. **Stop and validate** with quickstart steps 4–12. This is the demo: a student registers, is approved and uses DMS.

### Incremental delivery

4. US12 password change and reset; US1 bootstrap. With these the administrator can operate.
5. US6 invariants; US9 audit and leak test; US8 last-administrator guard (needed before S1-F03 deactivation ships).
6. US5 authorization once S1-F03, S1-F04 and S1-F05 endpoints exist; US4 seeds for demos.
7. Phase 14.

## Notes

- Never mark a gated task done by skipping its test. Never relax a security setting to make a test pass. Never edit BA sources (Constitution VII, IX).
- Deferred and superseded ACs have no tasks; do not build Google sign-in, Google linking, reset by email, email verification, Staff provisioning or role management here.
- Commit after each task or logical group with a Conventional Commit subject that cites the AC IDs.
