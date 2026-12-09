# S2-F12 dependency contracts (cross-module handoffs)

**Feature** S2-F12 (A) · **Date** 2026-12-06 · **Status:** PROPOSAL. A contract is agreed only when its producer, its consumers and, where required, the lead record approval in its revision table. Until then consumers test against test-scope doubles and report cross-owner checks NOT RUN. No production fake ships.

## 1 Module dependency graph (after S2-F12)

An arrow means "depends on the published `contract` package of". `application` (B) and `finance` (C) are planned modules that do not exist on `main` yet.

```mermaid
flowchart LR
  student --> identity
  housing --> identity
  application --> student
  application --> identity
  accommodation --> student
  accommodation --> housing
  accommodation --> identity
  finance --> housing
  finance --> student
  occupancy --> housing
  identity --> platform
  student --> platform
  housing --> platform
```

New edges come from this feature:

- `application → student.contract` and `accommodation → student.contract` (C-01, C-04);
- `finance → student.contract` (C-04);
- `housing → identity.contract` for `AccountStatusQuery`, `RoleHolders` and `RoleRemovalParticipant` (C-03, S7). It already exists for permissions. Housing implements `RoleRemovalParticipant`; identity calls it without depending on housing.

Forbidden, and checked by ArchUnit:

- identity → student;
- identity → housing;
- student → housing;
- platform → any module.

## 2 Handoffs produced by A

| ID | Contract | Package | Consumers | Inputs → outputs | Transaction and locks | Freshness | Failure | Permission scope | Cross-owner tests | Status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| C-01 | `StudentEligibility` ([full contract](student-eligibility.md)) | `student.contract` | B, D | account id(s) → `Facts` | `read`/`readAll` join the caller's transaction, no lock; `readLocked` is MANDATORY: `user_account` share, then `student` share | Committed data; locked facts hold at the caller's commit | Unknown or staff → `NOT_A_STUDENT`; database errors propagate | No profile field beyond the four facts | B: submission refused for each ineligible state. D: deactivation racing allocation | r1 built in S1; AGREED by B and D (10 X-1) |
| C-02 | `ProfileEvidence.asOf(accountId, instant)` → `EvidenceFile(fileId, slot, version, contentType, sizeBytes, sha256, uploadedAt)`; `content(accountId, fileId)` → bytes | `student.contract` | B | account, instant → file versions (reference, slot, type, size, uploaded at) and content on request | Joins the caller's read transaction | Immutable versions | Unknown → empty | Called only for an application under review in the caller's scope; B checks scope | B: as-of read reproduces a decision | Built in S9 (`ProfileEvidenceIT`: as-of reads around a replacement and a removal); AGREED by B (10 X-2) |
| C-03 | `AccommodationScope.of(accountId)` and `lockedOf(accountId)` → `Scope(buildings, revision)` | `housing.contract` | D, C, B, occupancy | staff account → (building ids, revision) | `of`: read per request, one statement, no lock. `lockedOf`: MANDATORY, `staff_scope FOR SHARE` to the caller's commit, for writes that recheck scope (07 X-3) | Next request after the change commits; the revision advances on every building change and on the loss of the role | Not Accommodation Staff → empty set (role removal ends the assignments) | The account's own scope | `StaffBuildingAccessIT`: next read after commit, the locked read holding off a removal. D: removed building refused on the next request | Built in S7 (`ReadStaffScopeHandler`); AGREED by C and D (10 X-3) |
| C-04 | `StudentLabels.of(accountIds)` → `Map<UUID, Label>`, `Label` = `Known(accountId, studentId, fullName)` or `Unknown(accountId)` | `student.contract` | D, C | account ids (at most 1000) → one label per distinct id. `Known` only for a Student whose profile is PENDING or APPROVED (the states that keep the Student ID unique); any other id is `Unknown` | Joins the caller's read transaction; no lock | Committed data | `IllegalArgumentException` above 1000 ids; `NullPointerException` for `null` | Labels only: no email, study, financial or evidence data | D and C: unknown id and staff id give unknown | AGREED for labels (07 X-4); built in S2 (`ReadStudentLabelsHandler`). The PENDING/APPROVED rule is confirmed by C and D (10 X-4) |
| C-05 | Operation catalog additions | `identity.contract.Operation` | all | — | — | — | — | Grants per [DEC12] L-1 | `OperationPermissionsTest` | Decided; lead delivers in the single catalog change |
| C-06 | `RateLimiter.acquire(RateLimitPolicy, RateLimitSubject)` → `Allowed` or `Denied(retryAt, LIMITED \| UNAVAILABLE)`; `recordCooldown(policy, subject)` | `platform.ratelimit` | identity (S5 first; later others) | `RateLimitPolicy(name, cooldown, cap, window)`; `RateLimitSubject.email`, `address`, `account`. `acquire` decides and records in one call | MANDATORY: the caller's transaction; `pg_advisory_xact_lock("RLMT", hash)` per (policy, key), held to commit; statements in a JDBC savepoint | Exact, injected `Clock` | Store error or lock timeout → `Denied(UNAVAILABLE)`, caller's transaction still usable (P-04); no secret → `Denied(UNAVAILABLE)` | Keys are HMAC-SHA-256 with `DMS_RATE_LIMIT_KEY`; logs carry the policy name and SQL state only | `RateLimiterIT`, `RateLimitWindowTest`, `RateLimitKeysTest` | Built in S3 under the lead's conditions (07 L-5): atomic decide and record, HMAC keys, lock in the inventory, acceptance at commit. Thresholds and the public response belong to the S5 contract review |
| C-07 | `CredentialMail` | `identity` internal port | identity | message → sent or failed | After commit | — | Failure recorded, never rolled back (P-06) | No secrets in logs | Mail container | Provider open (OPEN-02) |
| C-10 | `CurrentRoomProvider` javadoc | `student.contract` | D implements | — | — | — | — | — | — | A agreed ([DEC12] A-5); javadoc corrected in S2: a CHECKED_IN assignment stays current after its expected end until checkout or transfer (2.05 BSP §1.4) |
| C-11 | `AuditEntry` reason | `platform.audit` | all | — | Same transaction | — | — | No secrets | Platform tests | Built in S4; accepted by the lead (10 L-4) |
| — | `RoleHolders` (`holds`, `find`) | `identity.contract` | housing (S7) | account and role → held; role and filters → page of (id, name, email, active) | Joins the caller's transaction; `holds` after `lockForShare` cannot be overtaken by a role change | Committed data | Unknown → not held | Name, email and status only: no credentials, no other roles | `StaffBuildingAccessIT` | Built in S7; accepted by the lead (10 L-4) |
| — | `RoleRemovalParticipant` | `identity.contract` (housing implements) | identity calls it | account, removed role, actor, reason, time | MANDATORY: inside the role change, after `user_account` and the roles; housing then locks `staff_scope` | — | An exception rolls the role change back | — | `StaffBuildingAccessIT` (008-07) | Built in S7; replaces the R-13 grant-time filter; accepted by the architect and the lead (10 AR-2, L-4) |
| — | `AccountStatusQuery` | `identity.contract` | student (C-01), housing (C-03) | account id(s) → classification and active; `lockForShare` | `lockForShare` is MANDATORY, `user_account FOR SHARE` | Committed data | Unknown → empty | No credentials or roles | Through C-01 and C-03 tests | r1 built in S1; accepted by the lead (10 L-4) |

## 3 Global lock order

S2-F12 uses the order in constitution draft 2.3.0 (§V), requested in [DEC12] L-7:

`role` → `user_account` → `student` → `staff_building_assignment` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` → per-student key → accommodation rows → finance tiers → publication fence → `assignment_outcome_sequence`

The per-command locks are in [data-model.md](../data-model.md) section 3.

## 4 Agreement table

| Contract | Revision | Producer | Consumers | Lead | Date |
| --- | --- | --- | --- | --- | --- |
| C-01 with `AccountStatusQuery` | r1, built in S1 | A | B and D agreed (07 X-1; as built, 10 X-1) | approved (07 L-1; 10 L-4) | 2026-12-07 |
| C-02 | built in S9 (`ReadProfileEvidenceHandler`) | A | B agreed (07 X-2; as built, 10 X-2) | — | 2026-12-07 |
| C-03 | built in S7, with the locked read `lockedOf` | A | D and C agreed (07 X-3; as built, 10 X-3) | — | 2026-12-07 |
| C-04 | built in S2 | A | D and C agreed for labels (07 X-4); PENDING/APPROVED rule confirmed (10 X-4) | — | 2026-12-07 |
| C-06 | built in S3 | A | — | accepted with conditions (07 L-5) | 2026-12-06 |
| C-11 | built in S4 | A | — | accepted (07 L-5; 10 L-4) | 2026-12-07 |

Rows are filled only from a recorded human decision.

[DEC12]: ../../../backend/docs/reviews/sprint2/06-approval-record-s2-f12.md
