# S2-F12 data model (Phase 1 of the plan)

**Status:** DRAFT for the architect's G2/G6 review, planned for 2026-12-06 ([DEC12] AR-1). Nothing here is agreed. No changeset is written for a group before its G6 re-check.

**Conventions:**

- the ERD v1 §1 conventions, and the existing identity and student changesets;
- `uuid` keys made by the application, and `timestamptz` in UTC from the injected `Clock`;
- enumerations as `varchar` with a `CHECK`;
- every change is a new changeset with one change each (`db/changelog/README.md`);
- applied changesets are never edited.

## 0 Slice S1 (C-01): no schema change

C-01 reads existing columns only:

| Column | Table (module) | Used as |
| --- | --- | --- |
| `classification`, `is_active` | `user_account` (identity) | `subject`, `accountActive` |
| `profile_status` | `student` (student) | `profileApproved` |
| `enrollment_status` | `student` (student) | `enrollment` |

The locks are row locks on these rows (`FOR SHARE`); no column is added. Slice S2 (C-04, labels) also reads existing columns only: `student.student_id`, `student.full_name`.

## 1 New and changed tables of later slices (proposals)

| Slice | Table or change | Owner module | Key columns and constraints |
| --- | --- | --- | --- |
| S3 | `rate_limit_event` (new) | platform | `id` uuid PK, `policy` varchar(40), `key_digest` char(64) (HMAC-SHA-256), `occurred_at` timestamptz, `consumes_allowance` boolean. Index `(policy, key_digest, occurred_at)`. Rows of the same key older than the policy window are deleted while deciding, inside the same lock. **G6 OPEN** (`08-approval-record-s2-f12.md` AR-6) |
| S4 | `user_account.temporary_password_expires_at` (new column) | identity | Nullable `timestamptz`; `CHECK (temporary_password_expires_at IS NULL OR must_change_password)` |
| S5 | `account_action_link` (new) | identity | `id`, `account_id` FK, `purpose` (`PASSWORD_RESET`, `REPLACEMENT_CONFIRMATION`), `secret_digest` char(64) UNIQUE, `issued_at`, `expires_at`, `consumed_at`, `invalidated_at`, `invalidation_reason` (`SUPERSEDED`, `DEACTIVATED`, `FLOW_ENDED`). CHECK: at most one of `consumed_at` and `invalidated_at` is set |
| S6 | `user_account.full_name_search` (new column) | identity | Accent-folded full name, set for Staff accounts; index for the directory filter |
| S6 | `dms_session` revocation reason CHECK | identity | Replaced to add `ROLE_CHANGED`: drop and add, two changesets |
| S7 | `staff_scope` (new) | housing | `account_id` PK, `revision` bigint, `version`. One row per Accommodation Staff account, created on first assignment |
| S7 | `staff_building_assignment` (new) | housing | `id`, `account_id`, `building_id` FK `building`, `assigned_at`, `assigned_by`, `ended_at`, `ended_by`, `end_reason`. Partial UNIQUE `(account_id, building_id)` where `ended_at IS NULL` |
| S8 | `student.reviewed_by_role` (new column) | student | `varchar(30)`, the role the reviewer decided in. `student-005` adds it; `student-006` backfills `HOUSING_MANAGER` for every reviewed profile; `student-007` CHECK: set exactly when `reviewed_by` is set, value `HOUSING_MANAGER` or `ACCOMMODATION_STAFF` (research R-19) |
| S9 | `profile_evidence_file` (new) | student | `id`, `account_id` FK `student`, `slot` varchar(40), `version` int, `content` bytea, `content_type` (`application/pdf`, `image/jpeg`, `image/png`), `size_bytes` ≤ 5 242 880, `sha256`, `uploaded_at`, `superseded_at`, `removed_at`. UNIQUE `(account_id, slot, version)` |
| S10 | `google_identity` (new) | identity | `account_id` PK FK, `issuer`, `subject` varchar(255), `linked_at`. UNIQUE `(issuer, subject)`. Never updated or deleted |
| S10 | `oauth_authorization_request` (new) | identity | `id`, `state_digest` UNIQUE, `nonce`, `purpose` (`LINK`, `SIGN_IN`), `account_id` (for `LINK`), `issued_at`, `expires_at`, `consumed_at` |
| All | `audit_event.reason` | platform | Existing column. Written for successful operations too (research R-16); no schema change |

## 2 Relationships (later slices)

| From | To | Cardinality | Enforced by |
| --- | --- | --- | --- |
| `user_account` | `account_action_link` | 1 to 0..* | FK. At most one open link per account and purpose: partial unique index where neither `consumed_at` nor `invalidated_at` is set |
| `user_account` | `google_identity` | 1 to 0..1 | PK on `account_id`; `UNIQUE (issuer, subject)` |
| `user_account` (Accommodation Staff) | `staff_building_assignment` | 1 to 0..* | FK to `user_account(id)`, a database-level reference as `profile_correction_request` already makes from student. The code checks the role only through `identity.contract` |
| `building` | `staff_building_assignment` | 1 to 0..* | FK within housing |
| `student` | `profile_evidence_file` | 1 to 0..* | FK within student |

## 3 Lock tiers used by S2-F12 (constitution draft 2.3.0)

| Command | Locks, in order |
| --- | --- |
| C-01 `readLocked` | `user_account` (share) → `student` (share) |
| C-01 `readAllLocked` | every `user_account` row (share, one statement, ascending `id`) → every `student` row (share, one statement, ascending `account_id`); never per id in a loop |
| Staff creation | none before the insert; email uniqueness through the existing unique index on `lower(login_email)` |
| Role change | `role` (administrator guard) → `user_account` (update) → `account_role` rows → when Accommodation Staff is removed, `staff_scope` (update) → its assignment rows (S7, `RoleRemovalParticipant`) → session revocation |
| Deactivation (extended) | `role` → `user_account` (update) → open `account_action_link` rows (invalidate) → sessions |
| Link completion | `user_account` (update) → the link (update) |
| Building-assignment change | target `user_account` (share) → `staff_scope` (update) → assignment rows |
| Rate-limit decision | advisory lock `pg_advisory_xact_lock("RLMT", hash of policy and key)` in the two-integer key space, which never meets a single `bigint` key; taken after the consumer's own identity row locks and released at commit |

## 4 Migration plan

| Group | Changesets | Needs |
| --- | --- | --- |
| S1, S2 | none | G6 not applicable (08 AR-3); verified in the code PR |
| S3 | create `rate_limit_event`; its index (both in `db/changelog/platform/`) | G6 OPEN (08 AR-6) |
| S4 | add `temporary_password_expires_at`; its CHECK | G6 |
| S5 | create `account_action_link`; its partial unique index | G6 |
| S6 | add `full_name_search`, backfill Staff rows, index; replace the revocation-reason CHECK | G6 |
| S7 | `housing-004` create `staff_scope`; `housing-005` create `staff_building_assignment`; `housing-006` its end CHECKs (`end_reason` in `REMOVED`, `ROLE_REMOVED`; end columns set together; `ended_at >= assigned_at`); `housing-007` the partial unique open index; `housing-008` the open-by-building index for the selector filter | G6; master changelog unchanged (housing is already included) |
| S8 | `student-005` add `reviewed_by_role`; `student-006` backfill; `student-007` its CHECK (research R-19) | **G6-S8 not open**: 09 AR-1 did not cover S8, which was planned without a schema change. The architect must open it before merge |
| S9 | create `profile_evidence_file` | G6 |
| S10 | `identity-016` create `google_identity`; `identity-017` `UNIQUE (issuer, subject)`; `identity-018` create `oauth_authorization_request`, with `binding_digest` char(64) added (research R-15); `identity-019` its CHECKs (purpose, account set exactly for `LINK`, expiry after issue) | G6 (OPEN, 09 AR-1) |

Each group is tested from an empty database and from the Sprint 1 head, and then `ddl-auto: validate` must pass. Test data is synthetic.

[DEC12]: ../../backend/docs/reviews/sprint2/06-approval-record-s2-f12.md
