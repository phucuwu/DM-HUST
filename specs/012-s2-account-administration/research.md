# Research: S2-F12 account administration and shared rate limiting (Phase 0)

**Date** 2026-12-06 · **Spec** [spec.md](spec.md) revision 2 · **Plan** [plan.md](plan.md)
**Status:** PROPOSAL. Each item is A's engineering choice, or restates a recorded decision ([DEC12] = `backend/docs/reviews/sprint2/06-approval-record-s2-f12.md`). No human has reviewed this file. The architect's G2 review is planned for 2026-12-06 ([DEC12] AR-1).

Code facts come from the tree at `5c13a3c`. Paths are relative to `backend/src/main/java/vn/edu/hust/dmhust/` unless stated otherwise.

## R-01 Order of delivery

- **Decision.** The work ships in slices. S1 is the student eligibility contract C-01 (AC 009-02, 009-03), as the user asked; it has the highest value for other teams:
  - B's plan names C-01 its critical path ("Submission cannot run without an eligibility bean");
  - D needs it for allocation.

  S1 needs no schema, no HTTP and no undelivered decision. The other slices follow in the order of [plan.md](plan.md) section 8.
- **Rationale.** S1 depends only on existing tables and on review by B and D. Every other slice needs a schema change (G6), the catalog change (OPEN-01) or email.
- **Alternatives.**
  - The rate limiter first. Rejected: it unblocks only A's own recovery flows, while C-01 unblocks two teams.

## R-02 Where C-01 lives

- **Decision.**
  - The interface is `student.contract.StudentEligibility`.
  - The implementation is `student.application.eligibility.ReadStudentEligibilityHandler`.
  - A new narrow identity contract, `identity.contract.AccountStatusQuery`, provides the account status and its share lock.

  Full shape: [contracts/student-eligibility.md](contracts/student-eligibility.md).
- **Rationale.**
  - Two of the three facts are student data, so the student module owns the contract. This matches B's C-01 ("`student.contract` read port") and D's C-03.
  - `student → identity.contract` already exists and is allowed by `StudentModuleBoundaryTest`.
  - The account status lives in identity, and no module reads another module's tables (constitution §IV).
  - The name `Read…Handler` follows `ResourceNamingRulesTest`, which requires every `*Handler` to be `Manage*Handler` or `Read*Handler`. Precedent: `StudentAccessGateImpl` implements an identity contract from `student.application`.
- **Alternatives.**
  - Put the contract in identity. Rejected: identity would have to read `student`, so identity would depend on student, which already depends on identity: a cycle.
  - Let B or D read both modules. Rejected: it duplicates the eligibility rule in two consumers.

## R-03 Locked read and lock order

- **Decision.** `readLocked` is `MANDATORY` and locks two rows, which it holds until the caller's transaction ends:
  1. `user_account FOR SHARE`, through `AccountStatusQuery.lockForShare`;
  2. `student FOR SHARE`, through `StudentProfileReadRepository.findForShare`, the same statement as the existing `StudentProfileWriteRepository.lockShared`. *Corrected during implementation:* a `Read*Handler` may not depend on a write repository (`ResourceNamingRulesTest`), so the share-lock reads live on the read ports.
- **Rationale.** DR-39: without locks, an allocation commits for an account deactivated meanwhile. Every existing writer of these rows already takes `user_account` before `student`:
  - deactivation (`ManageAccountHandler.deactivateOnce`): `role`, then `user_account FOR UPDATE`;
  - administrator correction (`ManageStudentHandler`): `correctEmail`, then `profiles.lock`;
  - correction approval: `manageStudent.apply`, then `lockOpen`;
  - profile submission: `profiles.lock`.

  So the read cannot deadlock with them. The order is in constitution draft 2.3.0 (§V), requested in [DEC12] L-7.
- **Alternatives.**
  - Optimistic check at the consumer's commit (re-read and compare). Rejected: a check made before commit still races a commit that lands in between.
  - An advisory key per student. Rejected: deactivation does not take it, so the race stays open.

## R-04 Shape of the facts

- **Decision.** Return four facts:
  - `subject` (`STUDENT` or `NOT_A_STUDENT`);
  - `accountActive`;
  - `profileApproved`;
  - optional `enrollment`.

  Add a helper, `eligibleForAccommodation()`. Unknown and Staff accounts both give `NOT_A_STUDENT`.
- **Rationale.**
  - B needs one gate (submission refused). D needs separate reasons: `STUDENT_ACCOUNT_INACTIVE` (001-12) and `STUDENT_NOT_STUDYING` (001-05). So the raw facts are returned, and the helper keeps the rule in one place.
  - The enum is copied into the contract, because `student.domain.EnrollmentStatus` is internal.
  - Merging "unknown" and "staff" reveals nothing that the caller does not need.
- **Alternatives.**
  - Return only a boolean. Rejected: it loses D's reason codes.
  - Return the whole `ProfileRow`. Rejected: it exposes names and contact data against minimum disclosure.

## R-05 Snapshot and batch reads

- **Decision.**
  - `read` and `readAll` are `@Transactional(readOnly = true)`, and join the caller's transaction.
  - `readAll` takes at most 1000 ids. It is implemented with one statement per module: `AccountStatusQuery.findAll`, and a new `StudentProfileReadRepository.findAll`.
- **Rationale.** B's review lists and D's enrollment review list read many students. One query per id would not scale.
- **Alternatives.**
  - A paged, filtered query: "every student not STUDYING". Rejected: it needs D's assignment data and would cross modules.

## R-06 C-01 tests

- **Decision.**
  - `StudentEligibilityFactsIT` covers each state combination.
  - `StudentEligibilityLockIT` and `StudentEligibilityEnrollmentRaceIT` run the concurrent cases with latches, 20 repetitions, on PostgreSQL. They use the existing housing `Race` helper, moved or copied into `src/test/java/.../support` with lead review.
  - Unit tests cover the facts mapping.
  - The existing ArchUnit rules stay green.
- **Rationale.** Constitution §V: concurrency is proven by a real concurrent PostgreSQL test. Existing examples are `LastAdministratorIT` and `ChangePasswordConcurrencyIT`.

## R-07 Rate limiter (S3)

- **Decision.**
  - A platform package `platform.ratelimit` publishes `RateLimiter.decide(Policy, String key)`, which returns `Allowed` or `Denied(retryAfter)`, and `record(Policy, String key, Kind)`, where `Kind` is either "consumes allowance" or "cooldown only".
  - Events go to a PostgreSQL table, `rate_limit_event`.
  - `decide` takes `pg_advisory_xact_lock` on a 64-bit hash of policy and key, deletes that key's events older than the policy window, counts the rest, and checks the cooldown.
  - The consumer calls `record` in the same transaction as its accepted decision.
  - Keys are SHA-256 digests (P-02, AC 011-06).
  - If the store fails, the attempt is denied (P-04).
  - The injected `Clock` gives time.
- **Rationale.**
  - [DEC12] K-2 chose shared PostgreSQL counters.
  - The advisory lock serializes one key across instances without a counter row.
  - Recording in the consumer's transaction means a rollback counts nothing (AC 011-04).
  - Deleting old events while deciding keeps the table small with no scheduler.
- **Lead's conditions (07 L-5).**
  - `decide` and `record` form one atomic step under the same transaction lock; no caller may skip `record` after an accepted decision.
  - Keys are HMAC-SHA-256 of the normalized value (lower-case email, canonical IP) with a secret from the environment; no raw email, IP or token is stored (accepted, 08 AR-6).
  - Acceptance is the commit of the transaction that records the event; no email is sent before it.
  - The advisory lock is the last tier of the identity part: after `user_account` and identity's rows, before any tier of another module (accepted, 08 AR-5 (2)).
  - Per-address thresholds, the stage-to-counter mapping and the public response contract are approved in the S3 and S5 contract reviews.
  - Tests cover the 30-second and 24-hour boundaries, retry time, cleanup, index, multiple instances, restart and concurrency.
- **Alternatives.**
  - In-memory buckets, like `RegistrationRateLimiter`. Rejected: not shared across instances.
  - Bucket4j. Rejected: a new dependency (CVE review), and it still needs a shared store.

## R-08 Credential email (S4)

- **Decision.**
  - An identity port `CredentialMail` has an SMTP adapter on `spring-boot-starter-mail`, configured by `DMS_MAIL_*` variables ([DEC12] L-2). The new dependency needs a CVE review.
  - Mail is sent after commit through `TransactionSynchronization.afterCommit` (P-06).
  - The outcome is audited in its own transaction, without secrets.
  - Tests use a local SMTP container (GreenMail or Mailpit), also reviewed.
- **Rationale.** A failed send must not roll back the business change (001-03, 003-02).
- **Open.** The answer names Supabase. Supabase's built-in mailer serves Supabase Auth, so DMS needs SMTP credentials it can use itself (OPEN-02). Until then no slice that sends mail can ship. There is no production fake.

## R-09 Temporary-password expiry (S4)

- **Decision.**
  - Add `user_account.temporary_password_expires_at` (`timestamptz`, null unless a temporary password is pending). A CHECK keeps it null whenever `must_change_password` is false.
  - Staff creation, administrator reset and replacement set it to issuance + 1 hour.
  - Sign-in and the current-password check of a password change refuse it at or after that instant (001-04, P-01).
- **Rationale.** The forced-change flag already exists (`must_change_password`); only the instant is missing.

## R-10 Account-action links (S5)

- **Decision.**
  - A table `account_action_link` holds: purpose (`PASSWORD_RESET` or `REPLACEMENT_CONFIRMATION`), the SHA-256 of a 256-bit random secret, `issued_at`, `expires_at`, `consumed_at`, `invalidated_at` and `invalidation_reason`.
  - Issuing a new link of a purpose invalidates the older open links of that account and purpose (P-03).
  - Deactivation invalidates every open link in the same transaction as the status change (003-03).
  - Completion finds the link by digest. It then locks `user_account FOR UPDATE`, locks the link `FOR UPDATE`, and rechecks that the account is Active and the link open (003-04, 005-03).
- **Rationale.** This is the same order as deactivation (`user_account` before the link), so a completion and a deactivation serialize. Storing only digests keeps secrets out of the database.

## R-11 Public recovery responses (S5)

- **Decision.**
  - Both public endpoints return `202 Accepted` with the same body for every outcome.
  - A per-account denial returns that same body and does nothing (P-02).
  - Only a per-address denial returns `429` with `Retry-After`.
  - The address comes from the request, behind `DMS_TRUSTED_PROXIES`, as `RegistrationRateLimiter` already does.
- **Rationale.** [DEC12] K-1.

## R-12 Staff accounts and role changes (S6)

- **Decision.**
  - Commands lock `role`, then `user_account FOR UPDATE`, then replace `account_role` rows and revoke sessions.
  - This needs a new revocation reason `ROLE_CHANGED`: the CHECK of `dms_session.revocation_reason` is replaced by a new changeset.
  - The last-administrator guard reuses `lockAdministratorRole` and `otherActiveAdministrators`.
  - The directory searches a new `user_account.full_name_search` column, accent-folded by the application as the student module does with `AccentFolding`.
- **Rationale.** These are existing patterns. The constitution requires session revocation in the same transaction (BR-AUTH-31).
- **Alternatives.**
  - The PostgreSQL `unaccent` extension. Rejected: an extension change in a shared changelog, and folding would differ from the student search.

## R-13 Building assignments and scope (S7)

- **Decision.**
  - Building assignments go in housing ([DEC12] L-4): a table `staff_building_assignment`, and a per-account `staff_scope` row holding `revision`.
  - A change locks the target's `user_account FOR SHARE` (through `AccountStatusQuery.lockForShare`), then `staff_scope` `FOR UPDATE`. It updates the assignments and increments `revision` (008-04, 008-06).
  - The scope contract is `housing.contract.AccommodationScope.of(accountId)`, returning `(Set<UUID> buildings, long revision)`. Callers read it once per request. D and C agreed (07 X-3), on one condition: writes that depend on scope recheck it in their transaction, under a lock synchronized with assignment and role updates. S7 therefore also offers a locked read (`staff_scope` row `FOR SHARE`).
  - For BA-1 (008-07), **revised in S7 (implementation):** identity declares `identity.contract.RoleRemovalParticipant`, and housing implements it, the same inversion as `housing.contract.RoomReservationProbe`. When a role change removes Accommodation Staff, identity calls every participant inside the role-change transaction, after it has locked `user_account` and replaced the roles. Housing then locks `staff_scope` `FOR UPDATE`, ends the open assignments with `end_reason = 'ROLE_REMOVED'`, advances `revision` and audits `STAFF_BUILDINGS_ENDED` with the administrator's reason. A re-granted role starts with no building, and history stays intact.
  - Identity also offers `identity.contract.RoleHolders` (`holds`, `find`): the target check of 008-03 and the selector of 008-01, without exposing other roles or credentials.
- **Rationale.** Housing already owns buildings, and D, C and occupancy already depend on `housing.contract`. With the participant interface, identity depends only on its own contract, so there is no cycle. The revocation happens in the role-change transaction, as the PO-accepted basis of 008-07 states ([DEC13] PO-1). The scope read stays one statement on housing tables, and the revision changes on role removal too, which the grant-time filter could not do without a write from identity.
- **Alternatives.**
  - Identity writes housing tables directly. Rejected: identity cannot depend on housing.
  - The draft grant-time filter (an assignment counts only if made after the current `account_role.assigned_at`). Replaced in S7: the scope revision would not change when the role is removed, every scope read would need an identity call, and the locked read would also need the role row. The lead and the architect review this revision in the S7 PR.

## R-14 Profile evidence files (S9)

- **Decision.**
  - A table `profile_evidence_file` holds versions in PostgreSQL ([DEC12] L-3).
  - Columns: id, student account, slot, version, `content bytea`, content type (PDF, JPEG or PNG, checked by magic bytes), size ≤ 5 MB, SHA-256, `uploaded_at`, `superseded_at` and `removed_at`.
  - A read port `ProfileEvidence.asOf(accountId, Instant)` serves B (C-02).
- **Built in S9 (implementation details).**
  - A slot is a client name of 1 to 40 letters, digits, hyphens or underscores. 2.04 decides which slots it asks for.
  - Adding to a slot that has a current version supersedes it at the new upload instant. Removing marks the current version `removed_at`. Nothing is deleted.
  - `asOf(t)` returns, per slot, the version with `uploaded_at <= t` and neither ending at or before `t`. At the replacement instant itself, the new version is current.
  - Changes of one student serialize on the `student` row (`FOR UPDATE`). Two unique indexes back this: one current version per slot, and one row per slot and version.
  - The type comes from the leading bytes (`%PDF-`, `FF D8 FF`, PNG signature), never from the name or the declared type.
  - The handler refuses more than 5 MB with 400 `TOO_LARGE`. The multipart limit is 6 MB per file and 7 MB per request, so a larger upload gets 413 before it is buffered.
  - The routes are not on the pre-approval allowlist: a student whose profile is not APPROVED gets 403 `PROFILE_NOT_APPROVED`, as for applications.
  - Audit: `PROFILE_EVIDENCE_ADDED` and `PROFILE_EVIDENCE_REMOVED`, with slot, version, type, size and SHA-256, never the bytes. They are not in the student's own history list.
- **Added after the review of #85 (A's decision of 2026-12-13; BA and lead to confirm in the next question sheet, per [DEC13] L-5).**
  - Per-account quota: at most 20 stored versions and 50 MB in all, withdrawn and superseded versions included, checked under the `student` lock before a new version is stored. Over the quota: 409 `EVIDENCE_QUOTA_EXCEEDED`, nothing stored. Without it, kept versions let one account grow the shared database without bound. A retention policy that frees old versions is still open.
  - `asOf` takes the `student` row `FOR SHARE` in the caller's transaction before reading, so it waits for an in-flight upload or withdrawal and returns the same versions before and after that commits. The caller's transaction must not be read-only.
- **Rationale.** The answer chose PostgreSQL. Its transaction and backups cover evidence together with decisions.

## R-15 Google linking and sign-in (S10)

- **Decision.**
  - The authorization code flow is built by hand on the Nimbus library, which `spring-boot-starter-oauth2-resource-server` already brings, so no new dependency is needed.
  - Tables:
    - `google_identity`: `account_id` as primary key, plus `UNIQUE (issuer, subject)`;
    - `oauth_authorization_request`: state digest, nonce, purpose (`LINK` or `SIGN_IN`), account for a link, expiry and consumption.
  - ID token checks: issuer, audience, expiry, signature from JWKS, and nonce.
  - Steps for the Google client are in `huong-dan-google-oauth-s2-f12.md` at the repository root ([DEC12] L-5).
- **Built in S10 (implementation details).**
  - Starts are POST endpoints with CSRF that return the authorization URL, instead of the outline's `GET …/start` redirect, so a cross-site page cannot start a flow:
    - `POST /api/auth/google/sign-in-requests` (public, counted per source address like recovery);
    - `POST /api/me/google-identity/link-requests` (signed in; 409 when already linked).
  - Each start stores the SHA-256 of a random state and of a random browser binding, plus a random nonce, for 10 minutes. The binding goes to an HttpOnly cookie, `SameSite=Lax`, with path `/api/auth/google`. The DMS session cookie cannot be required on the callback, because Google's redirect is cross-site. The binding cookie is what ties the callback to the browser that started it, for sign-in (login CSRF) as well as for linking. The stored account ties a link to the session that started it.
  - The callback consumes the request once (`UPDATE … RETURNING`), compares the binding, then exchanges the code. The ID token is checked for RS256 signature from the JWKS, issuer (either Google spelling), audience, expiry (30 s skew) and nonce.
  - The callback redirects to `${DMS_FRONTEND_BASE_URL}/google/result?outcome=linked|signed-in|failed&reason=…`. On sign-in it sets the session cookies. The redirect carries neither the code nor the state.
  - Google sign-in uses password sign-in's eligibility: refused for a locked account or an expired temporary password, and for an Inactive or role-less account. The forced password change and the profile gate then apply to the session.
  - Without `DMS_GOOGLE_CLIENT_ID` the starts answer 409 `GOOGLE_NOT_CONFIGURED`.
  - PKCE is not used: the client is confidential and the code is exchanged with the secret on the server. The guide's open point stays for the shared-dev manual test.
  - `oauth_authorization_request` gains `binding_digest`, beyond the data-model draft.
  - The tests run the production adapter against a local identity provider: a JDK `HttpServer` with a token endpoint and a JWKS signed by a test key. Google is never called.
- **Rationale.** Constitution §III requires resolution by `iss` + `sub`, never by email, and no account creation.

## R-16 Audit reason (all slices)

- **Decision.** `AuditEntry` gains an optional `reason`. `AuditRecorder` writes it to the existing column `audit_event.reason` for successful operations as well. There is no schema change.
- **Rationale.** BR-S2-ACC-05 and 012-02. This platform change is contract C-11, under lead review.

## R-17 HTTP revisions

- **Decision.** One revision of `specs/002-identity-session/contracts/identity-api.yaml` and `specs/003-student-accounts/contracts/student-api.yaml` per slice that changes them. The three administrator endpoints get a required `{"reason"}` body ([DEC12] F-1). The outline is in [contracts/http-api.md](contracts/http-api.md).
- **Rationale.** Each revision ships with its slice, after frontend review. There are no stub endpoints.

## R-18 No production fakes

- **Decision.**
  - Consumers of C-01 use test-scope doubles until it merges.
  - Mail and Google are reached only through real adapters in production; tests use containers or test-scope verifiers.
  - A slice that needs a missing dependency does not merge.

## R-19 The reviewer's role after the review move (S8)

- **Decision.** A chose this in the S8 implementation session (2026-12-06): record the role the reviewer actually decided in.
  - New column `student.reviewed_by_role`. Profiles reviewed before S8 are backfilled with `HOUSING_MANAGER`, the only role that held `STUDENT_PROFILE_REVIEW` in Sprint 1 (DEC BQ-29b). New reviews write `ACCOMMODATION_STAFF`.
  - A CHECK requires the role exactly when `reviewed_by` is set, and allows only those two values.
  - `reviewedByRole` comes from the column, not from a constant.
  - The history's `actorRole` gains `ACCOMMODATION_STAFF`. Older entries keep `HOUSING_MANAGER`.
  - `student-api.yaml` adds the enum value, and `identity-api.yaml` revises the queue's summary and 403 text. Paths and bodies are unchanged.
- **Rationale.** Audit and history must name the true actor role (constitution, audit). A constant would relabel every Sprint 1 review as Accommodation Staff, or every new review as Housing Manager.
- **Alternatives.**
  - Keep the `HOUSING_MANAGER` label. Rejected: it misstates who reviewed.
  - Derive the role from the audit row on every read. Rejected: an extra query per profile in list views.

[DEC12]: ../../backend/docs/reviews/sprint2/06-approval-record-s2-f12.md
