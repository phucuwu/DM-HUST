# Research: S1-F02 identity, sessions and profile approval

This research records the original feature design. See the [Identity and session guide](../../backend/docs/auth/README.md) for the current implementation.

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Date**: 2026-11-21

Each item gives the decision, the rationale and the alternatives considered.

**Labels:**

- `[ENG]` — engineering policy.
- `[DELEGATED]` — design under BA delegation.
- `[PROPOSAL→OWNER]` — needs the owner's approval before code (security decisions SD-03 to SD-06).

**Verification.** Library and API behavior marked **UNVERIFIED** comes from the planner's knowledge, not from a source checked today. The implementer must confirm it against the official documentation of the exact versions resolved by the Spring Boot 3.5 BOM before relying on it. DEC §3 (R-1 to R-11) lists facts that were checked on 2026-11-20 and 2026-11-21.

## Part A: Security decisions for owner approval (SD-03 to SD-06)

> **APPROVED 2026-11-21** by the owner (SD-03 option A, SD-04, SD-05; SD-06 option A with the frontend lead). Record: `backend/docs/reviews/sprint1/01-ba-decisions.md` §2.6. Read `[PROPOSAL→OWNER]` below as approved.

SD-01 and SD-02 concern the Google flow, which is Sprint 2 (BQ-30). They are not proposed here.

### SD-03. DMS credential and refresh `[PROPOSAL→OWNER]`

**Decision.**

| Element | Proposal |
| --- | --- |
| Access credential | JWT signed by DMS with **HS256**. The algorithm allowlist is exactly `HS256`: tokens with `alg` `none`, `RS*` or any other value are rejected. |
| Signing key | 256-bit random secret from `DMS_JWT_SIGNING_KEY` (Base64). Startup fails if it is missing or shorter than 256 bits. |
| Key rotation | Header `kid`. The verifier accepts the current key and, optionally, one previous key from `DMS_JWT_PREVIOUS_SIGNING_KEY` for at most one access lifetime after a rotation. |
| Claims | `iss` = `dms`, `sub` = account id, `sid` = session id, `iat`, `exp`, `jti`. **No roles, permissions, email or profile state.** |
| Access lifetime | 10 minutes |
| Refresh credential | Opaque 256-bit random value; stored only as SHA-256; belongs to one session; rotated on every use. Reuse revokes the session. A refresh is refused when the session is revoked, idle beyond 30 minutes or its account Inactive. A refresh does not count as activity (BQ-02). ERD1 §11 "Refresh". |
| Refresh lifetime | Bounded by the session: valid while the session is valid. There is no separate absolute lifetime (BR-AUTH-16, 17; GAP-AUTH-06). |

**Rationale.**

- **One issuer and one verifier.** Both sides are the same service, so a symmetric key is simpler and safe if it never leaves the server. Asymmetric keys matter only when third parties verify tokens.
- **Revocation does not depend on the JWT.** Every request is checked against the server-side session (SD-04), so the JWT is not trusted for revocation. Logout, deactivation and password change take effect on the next request (AC-S1-F02-003-09, 012-01).
- **No authority in claims.** Keeping roles out of the token closes FND-45: authorization reads DMS records on every request.
- **Why keep refresh at all.** The owner-confirmed BA decision Q-03 asked for a rotating refresh token. A short access lifetime limits how long a stolen access cookie is useful.

**Alternatives considered.**

- **An opaque session cookie and no JWT.** Simpler, and it satisfies every BR because every request is checked server-side anyway. Rejected only because the owner decision (`ba/README.md`: "The backend issues DMS JWTs for protected APIs") and Constitution III require DMS JWTs. **If the owner prefers this, it removes `refresh_token`, SD-03's key rotation and AC-S1-F02-003-05.**
- **RS256 or EdDSA.** No external verifier exists, so this adds key-pair management for no benefit.
- **Stateless JWT with no session lookup.** Rejected: logout and revocation would wait for expiry (spec §Rejected interpretation).

### SD-04. Session model `[PROPOSAL→OWNER]`

**Decision.**

- **Session row.** `dms_session` (ERD1 §4) is created at sign-in, after re-reading the account `FOR SHARE` (FND-37).
- **Per-request check and touch** for an ordinary request, in **one** conditional statement:
  - set `last_activity_at = now`;
  - only where the session id matches, the session is not revoked, `last_activity_at > now − 30 min`, and the account is Active;
  - one row updated means the request is accepted; zero rows means 401.
- **Background requests.** A request marked `X-Background-Request: true` runs the same predicate as a read, without the update.
- **Every meaningful request writes.** There is **no once-a-minute throttle**. This departs from the DEC §4.1 proposal, for the reason below.
- **No absolute lifetime** (AUTH §3.5).

**Rationale.**

- **Why no throttle.** A throttled touch records activity up to 59 seconds late, so a session could expire up to 59 seconds earlier than BR-AUTH-16 allows. AC-S1-F02-003-01 tests the boundary to the second.
- **The extra write is cheap.** One indexed single-row update per request is negligible at dormitory scale (Technical Context).
- **No race between check and touch.** One statement means an expired session cannot be revived by a request that read it just before expiry.
- **No lost revocation.** The update cannot undo a revocation: it never writes `revoked_at` and requires `revoked_at IS NULL` (FND-38).

**Alternatives considered.**

- **Throttled touch** (DEC §4.1): expiry becomes imprecise (above).
- **Sliding `expires_at` set on each touch:** equivalent, but stores derived data.
- **In-memory sessions:** lost on restart and not shared between instances.

### SD-05. Browser transport, CSRF and CORS `[PROPOSAL→OWNER]`

**Decision** (DEC §3.2, §3.3, §4.1, applied to password sign-in):

| Element | Proposal |
| --- | --- |
| Access cookie | `access_token`: `HttpOnly`; `Secure` from `DMS_COOKIE_SECURE` (`false` only in `local`); `SameSite=Lax`; `Path=/api`; host-only, or `Domain` from `DMS_COOKIE_DOMAIN` when set |
| Refresh cookie | `refresh_token`: `HttpOnly`; `Secure` as above; `SameSite=Strict`; `Path=/api/auth/refresh` |
| Storage in the browser | None. JavaScript never reads either token; no `localStorage` or `sessionStorage`. |
| CSRF | Double-submit token: a readable `XSRF-TOKEN` cookie plus an `X-XSRF-TOKEN` header on every unsafe method. This includes **sign-in and registration** (login CSRF). The SPA first calls `GET /api/auth/csrf`. The SPA request handler from DEC §3 R-4 applies (Spring Security 6.5 has no `csrf.spa()`; UNVERIFIED for the resolved patch version). |
| CORS | Allowlist from `DMS_CORS_ALLOWED_ORIGINS`; `allowCredentials=true`. Methods: GET, POST, PUT, PATCH, DELETE, OPTIONS. Headers: `Content-Type`, `X-XSRF-TOKEN`, `X-Background-Request`. Never `*`. In `local` the default is `http://localhost:5173`; in other profiles a missing value means no cross-origin access. |
| Logout | Revokes the session and its refresh tokens, and expires both cookies |

**Rationale.**

- **HttpOnly cookies** keep tokens away from scripts (XSS) and match the BA decision Q-03.
- **Login CSRF.** Without CSRF on sign-in, a malicious page could sign a victim in to an attacker's account.
- **Same site.** The same-site topology (BQ-03) keeps all cookies first-party.

**Alternatives considered.**

- **`Authorization: Bearer` with tokens held in JavaScript:** exposed to XSS, against Q-03.
- **`SameSite=Strict` on the access cookie:** harmless for password sign-in, but it would break the Sprint 2 Google return navigation (DEC §3.1). `Lax` is kept for consistency.

### SD-06. API and frontend contract `[PROPOSAL→OWNER]` (with the frontend lead, Q-16)

**Decision.**

- **Routes and shapes:** [contracts/identity-api.yaml](contracts/identity-api.yaml), OpenAPI 3.1, every operation marked `x-status: PROPOSAL`.
- **Envelope:** S1-F01's, still `PROVISIONAL` (S1-F01 OI-1).
- **Error codes:**

| Situation | HTTP | `code` |
| --- | --- | --- |
| Unknown email, wrong password, **or** locked account | 401 | `AUTH_INVALID_CREDENTIALS` (one response for all three, BQ-27d) |
| Correct password but account Inactive or without a valid role | 403 | `ACCOUNT_NOT_ELIGIBLE` |
| Missing, expired, revoked or invalid credential | 401 | `AUTH_REQUIRED` |
| Temporary password must be changed | 403 | `PASSWORD_CHANGE_REQUIRED` |
| Student profile not approved | 403 | `PROFILE_NOT_APPROVED` |
| Other missing permission | 403 | `FORBIDDEN` |
| Missing or invalid CSRF token | 403 | `CSRF_INVALID` |
| Field validation, including password policy | 400 | `VALIDATION_FAILED`, with per-field details |
| Email already used at registration | 409 | `EMAIL_ALREADY_USED` (BQ-35) |
| Student ID already reserved | 409 | `STUDENT_ID_TAKEN` |
| Stale profile review | 409 | `PROFILE_VERSION_CONFLICT` |
| Profile not in a reviewable state | 409 | `PROFILE_STATE_CONFLICT` |
| Last administrator | 409 | `LAST_ADMINISTRATOR` |
| Registration rate limit exceeded | **429** | `RATE_LIMITED`, with `Retry-After` |

- **Body content.** 401 and 403 bodies carry only `code` and a generic message: no stack trace, no identifiers, no credential.

**Rationale.** The codes let the frontend show the right screen (change password, waiting for approval) without leaking account existence before a correct password is given.

**Deviation to approve.** APISPEC §5 does not list 429. Constitution VI requires statuses "as APISPEC §5 maps them", so using 429 needs this approval. The alternative is 400 with `RATE_LIMITED`, which misleads clients and proxies.

## Part B: Engineering decisions `[ENG]` / `[DELEGATED]`

### B1. Password hashing

- **Decision.**
  - Argon2id: memory 19 MiB, iterations 2, parallelism 1, a 16-byte salt and a 32-byte hash (the OWASP Password Storage Cheat Sheet minimum; UNVERIFIED for the current edition).
  - Stored through a delegating encoder with an `{argon2}` prefix, so the algorithm can change later without a migration.
  - Parameters are configurable, with tests asserting the minimums.
- **Rationale.**
  - The 64-character policy allows multi-byte Vietnamese text. bcrypt silently truncates input beyond 72 bytes, so two different long passphrases could collide.
  - Argon2id has no such limit.
- **Alternatives considered.**
  - bcrypt cost 12: the truncation risk above.
  - PBKDF2: weaker against GPU attacks at equal cost.
- **Dependency.** Spring Security's `Argon2PasswordEncoder` needs Bouncy Castle (`bcprov`) on the classpath (UNVERIFIED for 6.5). A new dependency needs the usual licence and CVE review (MIT-style Bouncy Castle licence).

### B2. Common-password list

- **Decision.**
  - A bundled resource with at least 10,000 common passwords, compared case-insensitively after Unicode NFC normalisation.
  - The source must be chosen during tasks from a list with a permissive licence; it is recorded in the repository next to the file.
- **Rationale.** BQ-27a requires a check without a network call.
- **Alternative rejected.** A k-anonymity lookup to an online breach service: it needs an external call, and localhost demos may be offline.

### B3. Timing parity for unknown emails

- **Decision.** When the email is unknown, verify the password against a fixed dummy Argon2id hash with the same parameters. Then return the same `AUTH_INVALID_CREDENTIALS`.
- **Rationale.** Without this, response time reveals which emails exist, defeating BQ-27d.
- **Test.** The response is the same; the time is only roughly asserted, as a non-flaky check that both paths run one hash.

### B4. Lockout counter

- **Decision** (revised 2026-11-21 after analysis finding A1).
  - **While locked** (`locked_until > now`): the attempt is refused with the generic 401, after the dummy hash (B3). The counter is **not** incremented and the lock is **not** extended.
  - **Wrong password while open:** one conditional statement, `UPDATE user_account SET failed_login_count = CASE WHEN locked_until IS NOT NULL AND locked_until <= :now THEN 1 ELSE failed_login_count + 1 END, locked_until = CASE WHEN (CASE WHEN locked_until IS NOT NULL AND locked_until <= :now THEN 1 ELSE failed_login_count + 1 END) >= 5 AND (locked_until IS NULL OR locked_until <= :now) THEN :now + interval '15 minutes' WHEN locked_until IS NOT NULL AND locked_until <= :now THEN NULL ELSE locked_until END WHERE id = :id RETURNING failed_login_count, locked_until`.
  - **Corrected 2026-11-21 (T012).** The first version ended with `ELSE locked_until END`, which kept an expired `locked_until`. Every later failure then looked like "the first after a lock" again, reset the count to 1, and the account could never be locked a second time. `LockoutPolicyTest.afterTheLockExpiresTheCountStartsAgain` found it. The first failure after an expired lock now also clears `locked_until`.
  - The first failure after a lock has expired starts a new count at 1, so "five consecutive failures" always means five since the last success or the last lock.
  - **Success:** the count is reset to 0 and `locked_until` to NULL.
- **Boundary.** The lock covers `[T, T+15 min)`. The instant `T+15:00` is unlocked.
- **Concurrency.** Attempts that pass the "not locked" check before the lock is set still run the statement. Each increments exactly once, but the lock is anchored at the **first** crossing of 5 and never moved later. After a burst of N parallel failures the count is between 5 and N, which is why tests assert the lock and the refusal, not an exact count.
- **Rationale.** Correct, race-free counting under parallel attempts (AC-S1-F02-011-04, 011-05).

### B5. Registration rate limit

- **Decision.**
  - A fixed-window counter in memory, keyed by the remote address. The default is 10 per hour (`DMS_REGISTRATION_RATE_LIMIT`, `DMS_REGISTRATION_RATE_WINDOW`), and it uses the injectable clock.
  - `X-Forwarded-For` is **not** trusted unless `DMS_TRUSTED_PROXIES` is set.
- **Rationale.** Sprint 1 runs as a single instance on localhost (BQ-14).
- **Known limit.** Counters reset on restart and are not shared between instances; a database or shared-cache limiter is needed before a multi-instance deployment.
- **Alternative considered.** A database table: durable, but a write on every registration attempt for a Sprint 1 demo.

### B6. Module boundaries

- **Modules.**
  - `modules.identity` owns accounts, roles, sessions, passwords, bootstrap and seed.
  - `modules.student` owns the profile and its approval (ERD1 §2).
- **Avoiding a cycle.**
  - The student module needs the current account, so it depends on `identity.api`.
  - Identity needs to know whether a student is approved to enforce BQ-29c.
  - Identity therefore defines an SPI in `identity.api`, `StudentAccessGate`, which `student` implements. Identity never imports `student`.
- **Allowed operations before approval.** The gate is a security filter: an allowlist of operation IDs permitted before approval. Every other `/api` operation is denied for a Student whose profile is not APPROVED.
- **Rationale.**
  - An allowlist fails closed: a new endpoint is blocked by default.
  - The SPI keeps the module graph acyclic, which ArchUnit enforces.

### B7. Temporary passwords

- **Decision.**
  - 16 characters from a CSPRNG over an unambiguous alphabet (no `0O1lI`).
  - Returned once in the reset response body to the System Administrator; never stored in plain text; never logged.
  - The reset revokes all the target's sessions.
- **Alternative rejected.** An administrator-chosen password: the administrator would then know the user's password beyond first use.

### B8. Bootstrap

- **Decision.**
  - Runs once at startup when `system_bootstrap` has no `INITIAL_ADMIN` row.
  - Reads `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_PASSWORD` and `DMS_BOOTSTRAP_ADMIN_FULL_NAME`. The full name is required because staff accounts carry it (A-3).
  - Applies the password policy.
  - Inserts the account and its role, then the marker, then the audit row (ERD1 §11, N1).
  - Sets `must_change_password = true`.
  - A rejection is audited in a new transaction after rollback (FND-39).
- **Open detail.** BQ-33 named only the password variable. The full-name variable follows from A-3. Confirm it with the BA when reviewing ERD1 revision 3.

### B9. Seeds

- **Decision.**
  - Profiles `local` and `shared-dev` only.
  - Variables come in pairs per role (`DMS_SEED_HOUSING_MANAGER_EMAIL`, `_FULL_NAME`, `_PASSWORD`, and the same for Accommodation Staff).
  - Existing emails are skipped untouched (AC-S1-F02-004-03).
  - Seeded passwords are **not** temporary, for demo convenience. This is part of accepted risk AR-3 and applies to development profiles only.

### B10. Profile approval concurrency

- **Decision.**
  - The `student` row's `version` is the review token: `GET` returns it; approve and reject send it back.
  - The review locks the row `FOR UPDATE` and compares versions.
  - Student-ID uniqueness among PENDING and APPROVED profiles is enforced by a partial unique index, mapped to `STUDENT_ID_TAKEN`.
- **Rationale.** AC-S1-F02-013-09 and 013-03, under the protocol of ERD1 §11.

### B11. Password change and session revocation

- **Decision.** In one transaction:
  1. lock the account `FOR UPDATE`;
  2. verify the current password;
  3. update the hash and clear the forced-change flag;
  4. revoke every session where `id <> current sid`, with a conditional bulk update;
  5. revoke their unrotated refresh tokens.
- **Rationale.** BQ-27b; the same no-reload rule as FND-38.

### B12. Test strategy

| Layer | Tool | Proves |
| --- | --- | --- |
| Domain unit | JUnit 5 | Password policy, the lockout arithmetic on an injected `Clock`, the profile state machine, allowed-operation rules |
| Web and security slice | Spring Security test support, MockMvc | Status codes and error codes; CSRF and CORS; cookies; the pre-approval allowlist; the forced-change gate; identical bodies for unknown email, wrong password and lock |
| Integration | Testcontainers PostgreSQL (never H2) | Constraints: case-insensitive email, partial Student-ID index, classification FKs. Bootstrap; seeds by profile; session check and touch; revocation. |
| Concurrency | Two or more threads behind a latch, against PostgreSQL | Parallel lockout failures; deactivation during sign-in (FND-37); revocation against touch (FND-38); stale approval; the last-administrator race repeated 50 times |
| Architecture | ArchUnit | `identity` never imports `student`; `domain` stays pure |
| Secret leakage | A log-capture appender plus a scan of audit rows and response bodies | Sentinel passwords, hashes and tokens never appear (AC-S1-F02-009-02) |

Every test method carries `@Tag("AC-…")` and its `@Tag("BR-…")` tags (Constitution IX).

### B13. Verification of the UNVERIFIED facts (T005, 2026-11-21)

Checked against the versions the build resolves (Spring Boot 3.5.16 BOM: Spring Security 6.5.11, Nimbus JOSE + JWT 9.37.4; Bouncy Castle 1.86 pinned). Library facts were read from the resolved JARs themselves (`javap`), which is more exact than prose documentation for a given patch version.

| Fact | Outcome | Evidence |
| --- | --- | --- |
| `Argon2PasswordEncoder` needs Bouncy Castle | **Confirmed.** It calls `org.bouncycastle.crypto.generators.Argon2BytesGenerator` and `org.bouncycastle.crypto.params.Argon2Parameters`. | `spring-security-crypto-6.5.11.jar`; API: https://docs.spring.io/spring-security/reference/6.5/features/authentication/password-storage.html#authentication-password-storage-argon2 |
| Its defaults meet the OWASP minimum | **No.** `defaultsForSpringSecurity_v5_8()` is salt 16 B, hash 32 B, parallelism 1, memory 16,384 KiB (16 MiB), iterations 2. Use the constructor `(16, 32, 1, 19456, 2)`. | same JAR |
| OWASP Argon2id minimum | **Confirmed:** "a minimum configuration of 19 MiB of memory, an iteration count of 2, and 1 degree of parallelism" (`m=19456, t=2, p=1`). B1 stands. | https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html |
| Spring Security 6.5 has no `csrf.spa()` | **Confirmed.** `CsrfConfigurer` 6.5.11 has no `spa` method; `CsrfTokenRequestAttributeHandler` and `XorCsrfTokenRequestAttributeHandler` exist, so the S1-F01 `SpaCsrfTokenRequestHandler` is the right mechanism. | `spring-security-config-6.5.11.jar`, `spring-security-web-6.5.11.jar`; https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html#csrf-integration-javascript-spa |
| Nimbus HS256 with `kid` | **Confirmed, with a constraint.** `NimbusJwtDecoder.withSecretKey(SecretKey)` takes one key only, so it cannot pick between the current and the previous key. Rotation needs `new NimbusJwtDecoder(JWTProcessor)` with a `DefaultJWTProcessor` whose `JWSVerificationKeySelector` allows only `HS256` over an `ImmutableJWKSet` of `OctetSequenceKey`s with `kid`. Signing uses `new NimbusJwtEncoder(JWKSource)`, which goes through `DefaultJWSSignerFactory` and supports octet keys (`MACSigner`). | `spring-security-oauth2-jose-6.5.11.jar`, `nimbus-jose-jwt-9.37.4.jar`; https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html |

## Part C: Unknowns resolved

| Technical Context item | Resolution |
| --- | --- |
| Credential format and lifetime | SD-03 proposal |
| Session timer precision | SD-04 (no throttle) |
| Cookie, CSRF and CORS details | SD-05 |
| Error contract | SD-06; the envelope stays provisional (S1-F01) |
| Hash algorithm | B1 |
| Rate-limit storage | B5 (in memory, single instance) |
| Module dependency cycle | B6 (SPI) |

No `NEEDS CLARIFICATION` remains. Everything marked `[PROPOSAL→OWNER]` still needs approval before code (gate G4 and the S1-F02 design-gate row).
