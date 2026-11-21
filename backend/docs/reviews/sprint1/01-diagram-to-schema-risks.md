# Sprint 1: conceptual ERD to relational schema, mapping risks

**Type:** Read-only review output, prepared 2026-11-21.

**Scope:** maps the conceptual and logical diagrams to a proposed relational schema and marks every element's status. It is **not** a migration and contains no production SQL. Physical proposals here are **proposals**, not approved migrations.

Companion reports: [01-diagram-audit.md](01-diagram-audit.md) (findings `FND-xx`) and [01-design-invariants.md](01-design-invariants.md) (`INV-xx`). Paths and diagram IDs follow the [source inventory](00-source-inventory.md).

**Baseline.** The proposed baseline is ERD1, `backend/docs/design/erd-v1.md`. It was written by the reviewing agent, so its review is self-review; an independent check is recorded in [01-diagram-audit.md §5](01-diagram-audit.md).

The legacy diagrams are mapped only to record what **must not** be carried over:

- D-03, D-04 and D-05, the PNG ERDs under `backend/docs/ba/ERD/`.
- D-06–D-08, the deleted `.drawio` files, known only from the historical parse.

## 0 Tags

| Tag | Meaning |
| --- | --- |
| **PHYSICAL** | Intended as a stored table or column in ERD v1 |
| **DERIVED** | Computed from other data and never persisted, even when a diagram draws it as an attribute |
| **ASSUMED** | A design assumption that needs team or BA confirmation (ERD1 §10, A-1 to A-6) |
| **FUTURE** | Belongs to Sprint 2 or later; it must not be built ahead of its specification |
| **BLOCKED** | Cannot be finalised until a named decision or specification exists |
| **TRANSIENT** | Lives only in the short login session; never persisted |
| **DROP** | Present in a legacy diagram and must not be carried into the schema |

## 1 Legacy diagram elements and their disposition

| Legacy element | Where | Disposition | Tag | Reason | Finding |
| --- | --- | --- | --- | --- | --- |
| `ROOM.capacity` (int), `ROOM.rent_price` (decimal) | D-04 ROOM | Do not persist; derive from type association, version and rent history | **DROP** | BR-RM-39, BR-RT-09, BR-RT-11 | FND-01 |
| `ROOM.bed_capacity`, `ROOM.monthly_rent` (dashed ellipses = derived, per legend) | D-08 cells `ROOM_bed_capacity`, `ROOM_monthly_rent` (historical) | Derived; correct as drawn, but a translation hazard | **DERIVED** | The legend defines a dashed ellipse as derived | Retraction R-03 |
| `ROOM_ASSIGNMENT(assigned_at, ended_at)` with no status | D-04 | Replace with the lifecycle model (status plus planned period) | **DROP** | BR-RM-40, BR-RM-06 | FND-03 |
| `FLOOR(floor_id, building_id, floor_number)` | D-04 | Not a table. The floor is a text label on ROOM, validated against `building.floor_count`. | **DROP** | DEC Q-08, BQ-06e, BQ-13 | FND-05 |
| FLOOR weak entity + `has_floor` identifying relationship | D-08 (historical) | Correct Chen notation; superseded by the decision above | — | — | Retraction R-04 |
| `BUILDING(building_code UK, building_name, description)` | D-04 | Becomes `building(code, address, floor_count, status, is_deleted…)` | **PHYSICAL** (changed) | DEC Q-08, BQ-06 | — |
| `BUILDING.total_floors` | D-05 | Becomes `floor_count` | **PHYSICAL** | DEC Q-08 | — |
| ROOM–ROOM_TYPE n:1 `reassign_type(effective_date, status)` | D-05 | Becomes the associative table `room_type_association` with a history row per period and a capacity-version FK | **PHYSICAL** (restructured) | ROOM §Definitions; BR-RM-45, BR-RM-56 | FND-15 |
| ROOM–STUDENT M:N `assignment(start_date, end_date, status)` | D-05 | Becomes the associative table `room_assignment` with its own key | **FUTURE** (writes), **PHYSICAL** (table) | Relationship identity forbids repeats | FND-16 |
| `USER_ACCOUNT.sso_provider`, `sso_tenant_id`, `sso_subject`, `sso_verified_at` | D-03 | Become `account_identity(provider_issuer, provider_subject, …)` with history; `sso_tenant_id` is dropped | **PHYSICAL** / **DROP** | DEC BQ-01, BQ-16; FND-06, FND-14 | FND-06, FND-14 |
| `USER_ACCOUNT.auth_version` | D-03 | Replaced by per-session revocation (`dms_session.revoked_at`). Equivalent intent. | **DROP** (alternative chosen) | DEC §4.1 | — |
| `TOKEN_SESSION(expires_at, revoked_at, revocation_reason)` | D-03 | Becomes `dms_session` with `last_activity_at` | **PHYSICAL** | BR-AUTH-16–24 | Retraction R-05 |
| `USER_ROLE(user_role_id PK, account_id, role_id, assigned_at, revoked_at)` | D-03 | Becomes `account_role` with PK (`account_id`, `role_code`) and a composite FK for classification | **PHYSICAL** (restructured) | BR-AUTH-51, 53, 61 | FND-08 |
| `PERMISSION`, `ROLE_PERMISSION` | D-03 | Not in ERD1; the map lives in code | **ASSUMED** (A-3) | ARCHOV §3 lists them as "representative" | FND-34 |
| `STUDENT(student_id PK, account_id FK,UK, …, enrollment_year)` | D-03 | Becomes `student(account_id PK FK, student_id UK, enrollment_status, …)` | **ASSUMED** (A-1) / **PHYSICAL** | AUTH §9.3 names enrollment *status* | FND-13, FND-34 |
| `STUDENT(gender, dob, address)` | D-05 | `gender` kept as optional; `dob` and `address` dropped | **PHYSICAL** / **DROP** | DEC Q-10, BQ-09 | — |
| `STUDENT_IMPORT_BATCH`, `STUDENT_IMPORT_ERROR` | D-03 | Not in ERD1 | **FUTURE**, **BLOCKED** (GAP-AUTH-05, file schema) | Bulk import is Sprint 2 (WBS 2.03) | FND-11 |
| `AUDIT_EVENT(actor_account_id, subject_account_id, related_batch_id, event_type, occurred_at, details_json)` | D-03 | Becomes the generic `audit_event(actor_type, actor_account_id NULL, target_type, target_id, outcome, old_values, new_values)` | **PHYSICAL** (restructured) | BR-RM-38, BR-RT-10, BR-AUTH-86 | FND-12; Retraction R-01 |
| `ROOM_STATUS_HISTORY` | D-04 | Covered by `audit_event` | **DROP** | ERD1 §9 | — |
| `MAINTENANCE` / `MAINTENANCE_REQUEST(is_blocking, status…)` | D-05, D-08 (historical) | Not in ERD1 | **FUTURE**, **BLOCKED** (maintenance specification) | DEC BQ-05: Available transitions are blocked instead | — |
| `PAYMENT_OBLIGATION(billing_month, amount, payment_status, generated_at)` | D-08 (historical) | Not in ERD1 | **FUTURE**, **BLOCKED** (billing specification, WBS 2.02 and 2.06) | Needed by BR-RT-15/32 and BR-RM-44/55 | INV-35 |
| `effective_from` = "first day of the next eligible month" for **all** rows | D-08 notes cell (historical) | Initial rows are effective on the creation date; only later changes use the billing-month rule | — | BR-RT-07; PR-RM-01 | FND-36, FND-27 |

## 2 ERD v1 mapping, table by table

Common columns (`created_at`, `created_by`, `updated_at`, `updated_by`, `version`) are **PHYSICAL** on every mutable table and are not repeated below. Two exceptions from the audit:

- `created_by` and `updated_by` must be **nullable**, because bootstrap, seed and migration rows have no account actor (FND-32).
- `dms_session` and `refresh_token` must **not** use optimistic `version` (FND-38).

### 2.1 identity

| Table.column | Tag | Constraint (in words) | Risk | Ref |
| --- | --- | --- | --- | --- |
| `user_account.id` | PHYSICAL | uuid PK, generated by the application | — | — |
| `user_account.login_email` | PHYSICAL | Unique on lower-case value across **all** rows | A plain `UNIQUE` in PostgreSQL is case-sensitive, so a functional index is required. | INV-06 |
| `user_account.classification` | PHYSICAL | CHECK STUDENT/STAFF; unique (`id`, `classification`) as the composite-FK target | Immutability is not a DB property unless a trigger is added. | INV-01 |
| `user_account.display_name` | ASSUMED (A-3) | Optional | — | ERD1 §10 |
| `user_account.is_active`, `deactivated_at` | PHYSICAL | — | Deactivation must also revoke sessions (in the use case, not the DB). | INV-12 |
| `account_identity.*` | PHYSICAL | Partial unique indexes on (`iss`, `sub`) and on (`account_id`), each where status is ACTIVE; CHECK that `unbound_at` and `reason` exist when the status is not ACTIVE | The BLOCKED rule ("never rebind this `sub` to this account") is an application check, not a constraint. | INV-07 |
| Pending binding awaiting confirmation | TRANSIENT | Login session only | Lost on session expiry, which is intended. | DEC BQ-16 |
| `role.*` | PHYSICAL (reference data) | Six rows inserted by a migration; unique (`code`, `classification`) | A changed role list needs a new changeset, never an edit of the old one. | — |
| `account_role.*` | PHYSICAL | PK (`account_id`, `role_code`); composite FKs carry `classification` | Composite FKs need the unique (`id`, `classification`) target to exist first. | INV-02, INV-03 |
| `dms_session.*` | PHYSICAL | Index on `account_id` where not revoked; **no `version` column** | Hot per-request path: one PK lookup joined with `user_account.is_active` (FND-37); throttle the `last_activity_at` update. Revocation and activity updates are conditional single-column updates, never a full-entity flush (FND-38). | INV-10–12 |
| `refresh_token.*` | PHYSICAL | `token_hash` unique; **no `version` column** | Only hashes are stored. Rotation is a conditional update (`rotated_at IS NULL`) with a row-count check, so two parallel refreshes cannot both win (FND-38). | INV-14 |
| `system_bootstrap.*` | PHYSICAL | Single key row | — | INV-13 |

### 2.2 student

| Table.column | Tag | Constraint (in words) | Risk | Ref |
| --- | --- | --- | --- | --- |
| `student.account_id` | ASSUMED (A-1), PHYSICAL | PK and FK to the account; `classification` column fixed to STUDENT with a composite FK | Departs from ARCHOV §3's representative "PK = `student_id`". | FND-34, INV-17 |
| `student.student_id` | PHYSICAL | Unique; no update path | Length and format are unconfirmed (A-5; GAP-AUTH-05). | INV-16 |
| `student.full_name_search` | DERIVED but stored | Lower case with diacritics removed (including đ to d), computed by the application | It must be recomputed whenever `full_name` changes; stale data breaks search. | DEC §4.3 |
| `student.enrollment_status`, `student.gender` | ASSUMED (A-4) | CHECK lists, nullable | The enum values are unconfirmed. | — |
| Edit rules for the remaining fields | BLOCKED (partial) | — | The texts of BR-AUTH-147–149, 151–153 and 162–174 are missing. | INV-18 |

### 2.3 housing

| Table.column | Tag | Constraint (in words) | Risk | Ref |
| --- | --- | --- | --- | --- |
| `building.code` | PHYSICAL | Unique on lower-case value where not deleted | Soft delete and uniqueness interact: the index **must** be partial. | INV-30 |
| `building.address`, `building.floor_count` | PHYSICAL | `address` NOT NULL; `floor_count > 0` | Reducing `floor_count` races with room creation, so a lock is needed. | FND-29 |
| `building.status` | PHYSICAL | ACTIVE/INACTIVE | Deactivation races with room status changes, so a lock is needed. | FND-29 |
| `building.is_deleted`, `deleted_at`, `deleted_by` | PHYSICAL | CHECK that a deleted row has `deleted_at`; filtered by the platform | Native SQL and `@ManyToOne` loads bypass the filter (DEC §4.8). | INV-31 |
| `room.building_id`, `room.floor` | PHYSICAL | FK; text label with a CHECK for a canonical positive-integer string; neither is updatable, and an attempted change is **rejected**, not ignored | Text compares lexicographically (`'9' > '10'`), so cast before comparing with `floor_count` (FND-40). The upper bound `floor_count` stays an application check under the building lock (FND-29). | INV-19 |
| `room.room_number` | PHYSICAL, ASSUMED (A-2: case-insensitive) | Unique (`building_id`, lower(`room_number`)) | — | INV-20 |
| `room.status` | PHYSICAL | CHECK on the three values | Must not be read as "has a free bed" (MATRIX). | INV-29 |
| Room capacity, room rent | **DERIVED** | From `room_type_association` → version / `room_type_rent_price` | A naive implementation might add columns "for speed". Forbidden. | INV-21 |
| `room_type.name` | PHYSICAL | Unique on lower-case value across all rows | — | INV-28 |
| `room_type.status` | PHYSICAL | ACTIVE/INACTIVE | Deactivation racing room creation is benign (R-07). Racing a Sprint 2 incoming reassignment needs the `room_type` lock (FND-41). | FND-41 |
| `room_type_capacity_version.*` | PHYSICAL | Unique (type, version_number); unique (`id`, `room_type_id`); `bed_capacity > 0`; insert-only | A concurrent revision makes one insert fail (acceptable). The race with room creation needs a lock. | INV-24, INV-25 |
| `room_type_rent_price.*` | PHYSICAL | Unique (type, `effective_from`); `monthly_rent > 0`; insert-only | Sprint 1 writes only the initial row; scheduling is FUTURE. | INV-27 |
| `room_type_association.*` | PHYSICAL | Unique (room, `effective_from`); composite FK (version, type) | The initial row's date is not stated in ERD1. | FND-27, INV-23 |
| Latest version; effective type, capacity and rent at a date | **DERIVED** | ERD1 §8 | Must use the business timezone for "today". | — |

### 2.4 accommodation and platform

| Table.column | Tag | Constraint (in words) | Risk | Ref |
| --- | --- | --- | --- | --- |
| `room_assignment` (table) | PHYSICAL in Sprint 1; writes are **FUTURE** | Status CHECK; `expected_end_date ≥ start_date` | The columns are **ASSUMED** before the allocation specification exists, so Sprint 2 may need an additive migration. | FND-33 |
| `room_assignment.expected_end_date` | ASSUMED (A-6) | Nullable | Open-ended semantics are undefined (ROOM §4). | — |
| Per-student non-overlap constraint | FUTURE | Exclusion constraint (needs the `btree_gist` extension) | Extension availability on the target PostgreSQL must be checked. | INV-34 |
| Reserved today; free today | **DERIVED** | ERD1 §8 | This is **not** the query for PR-RM-03, which needs current *or future* reservations. | FND-30 |
| `audit_event.*` | PHYSICAL | No FK, so `platform` stays module-independent; indexes on target and on actor | ERD1 lacks a CHECK tying `actor_type = USER` to a non-null actor. An unauthenticated binding decline must not be attributed to the account (FND-32). REJECTED rows must be written in an independent transaction (FND-39). | FND-32, FND-39 |

## 3 Translation hazards, conceptual to physical

1. **Derived attributes drawn as attributes.** Room capacity, room rent, reserved and free beds, and the effective type are drawn in some diagrams but are never columns.
2. **Chen relationship attributes.** A Chen M:N or n:1 relationship with time attributes, such as `assignment` and `reassign_type` in D-05, cannot hold repeated or historical pairs. It must become an associative table with its own key.
3. **Weak entities.** A partial key, such as `floor_number` in D-08, needs owner scope (building plus number) in a physical schema. ERD1 removes the table instead, per the BA decision.
4. **Uniqueness semantics.** "Unique" in the BA rules is often **case-insensitive** (email, type name, building code) and sometimes **scoped** (room number per building, active bindings, non-deleted buildings). A plain `UNIQUE` is wrong in each of these cases.
5. **Soft delete combined with uniqueness.** Every unique key on a soft-deletable table must exclude deleted rows, and every native query must filter them.
6. **Composite foreign keys used for invariants** (classification, version belongs to type) need matching unique keys on the referenced table, created in the right order.
7. **Time.** Instants are stored as UTC `timestamptz`. Business dates (effective dates, assignment periods, "today") use `DMS_BUSINESS_TIMEZONE`. Mixing the two moves boundaries by one day near midnight.
8. **Money.** Rent is a whole VND `bigint`. Sprint 2 proration may need a decimal type for **obligations**; that decision is FUTURE.
9. **Cross-module foreign keys.** Allowed between business modules (ARCHOV §3), never from `platform` tables.

## 4 Migration ordering and immutability risks (no SQL)

- Changesets are append-only (ARCH §Persistence and concurrency). A wrong first migration is corrected by a new changeset, never by editing the old one, so **confirm A-1 to A-6 before the first business changeset.**
- A dependency-safe order:
  1. `audit_event`
  2. `user_account` (with its unique (`id`, `classification`))
  3. `role` with its reference rows
  4. `account_role`, `account_identity`, `dms_session`, `refresh_token`, `system_bootstrap`
  5. `student`
  6. `building`
  7. `room_type`, then `room_type_capacity_version` and `room_type_rent_price`
  8. `room`, then `room_type_association`
  9. `room_assignment`
- Extensions:
  - none required for Sprint 1;
  - `pg_trgm` optional for name search;
  - `btree_gist` needed in Sprint 2.
  - Hosted PostgreSQL (Neon, deferred under BQ-14) must be checked for availability when deployment resumes.
- Tests must use the same major PostgreSQL version as deployment. The deployment docs name PostgreSQL 17 on Neon; Testcontainers should match.

## 5 BLOCKED and FUTURE register

| Item | Status | Unblocked by |
| --- | --- | --- |
| PAYMENT_OBLIGATION and billing-protection logic (BR-RT-15/16/32, BR-RM-44/55) | FUTURE, BLOCKED | Billing specification and ERD v2 (WBS 2.02, 2.06) |
| Bulk import tables and the error purge | FUTURE, BLOCKED | GAP-AUTH-05 file schema (WBS 2.03) |
| Allocation semantics: open-ended periods, cancellation, no-show | FUTURE, BLOCKED | Accommodation process specification (ROOM §4; WBS 2.05) |
| Maintenance requests and blocking issues | FUTURE, BLOCKED | Maintenance specification; until then Available transitions are blocked (DEC BQ-05) |
| Identity-mismatch report at check-in | FUTURE | Sprint 2 check-in (DEC §4.9) |
| Remaining student field-edit rules | BLOCKED (partial) | Texts of BR-AUTH-147–174 |
| Assumptions A-1 to A-6 | ASSUMED | Team or BA confirmation before the first changeset |
