<!--
Sync Impact Report
- 2.4.1 (PATCH, draft), 2026-12-30: scope paragraph lets root `docs/` hold the WBS 3.03 project
  documentation beside traceability. Basis: S3-F21 Q-2 option A, answered by A
  (`backend/docs/reviews/sprint3/02-approval-record-s3.md`). Drafted by an AI agent; ratification by
  the repository owner at PR review.
- 2.4.0 (MINOR), 2026-12-06: §V adds the `notification` tier (2.08) as the last tier; a 2.08
  transaction takes no lock of another module. Basis: S2-F17 plan gap G-2. Drafted by an AI agent at
  the S2-F17 owner's request; agreed by the repository owner on 2026-12-06
  (`backend/docs/reviews/sprint2/13-approval-record-s2-f17.md`, O-1).
- 2.3.0 (MINOR, draft), 2026-12-06: §V replaces the short lock order with the Sprint 2 global order,
  adding the `student` and `staff_building_assignment` tiers. Basis: lock-order decisions L-2
  (`backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`), L-17 and DR-39
  (`05-approval-record-s2-f14.md`), and L-7 (`06-approval-record-s2-f12.md`). Drafted by an AI agent
  at the S2-F12 owner's request; approved by the repository owner on 2026-12-06
  (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md`, O-1).
- 2.1.1 (PATCH), 2026-11-26: owner ratified Principle IV wording at 756fbcb to reflect the existing owner decisions on backend architecture.
- Version: 2.0.1 -> 2.1.0 (MINOR: new Principle X, frontend scope added)
- Added: Principle X "Frontend Client"; frontend rows in the gate table
- Changed: title and scope paragraph now include `frontend/`; Workflow: contributors open pull
  requests, the owner reviews, approves and merges
- Status: approved by the PO 2026-11-24 (`backend/docs/reviews/sprint1/14-approval-record.md` FE-07)
-->

# HUST Dormitory Management System (DMS) Constitution

**Source synchronization, 2026-12-02:** Version 2.2.0 is a draft amendment aligning references with the existing Sprint 2 BA approvals. The prior 2.1.1 ratification is preserved; this edit records no new ratification. Later recorded business decisions govern their stated scope under Principle I and Governance. See `backend/docs/reviews/sprint2/00-source-reconciliation.md` for sources and pending implementation changes.

This constitution governs the backend in `backend/`, the frontend in `frontend/` (Principle X) and
the traceability assets in `docs/traceability/` and `tools/traceability/`. Original BA sources live under `backend/docs/`; repository-root `docs/`
holds traceability (layout TRC-LAYOUT option B) and, from 2.4.1, the project documentation of WBS 3.03
(`docs/api/`, `docs/design/`, `docs/srs/`, `docs/guides/`, `docs/technical/`). Those documents are not BA sources.

Every rule carries a provenance label (defined in §Source Authority and Provenance Labels).
`[ENG]` marks an engineering policy: binding on contributors through this constitution, but **not**
an approved BA requirement, and never citable as a BR.

## Backend architecture override (owner, 2026-11-24)

The owner extended the identity rework to every business module and explicitly superseded conflicting architecture rules. HTTP controllers/DTOs live in `api`; published Java contracts live in `contract`; JPA annotations are allowed on `domain.entity`; application command/query handlers are injected directly; focused repository read/write interfaces share one datasource and transaction manager. Platform retains technical packages, as confirmed by the owner. These decisions override Principle IV's older package and JPA restrictions. Business behavior and schema are preserved. See `backend/docs/architecture.md` for layer responsibilities.

## Core Principles

### Owner update for issue 15 (2026-11-25)

The owner explicitly selected "Move entities into infrastructure" and "Migrate to Spring Boot 4" during implementation of issue #15. JPA mappings now belong in `modules.<name>.infrastructure.persistence`; business domains are framework-free, and their repository contracts expose pure domain types. This supersedes the 2026-11-24 `domain.entity` JPA exception above. The Boot 4 migration retains Java 21 and the existing business behavior, schema, HTTP contracts and security boundaries. CVE scanning remains enabled without non-applicability exceptions. Other prior owner decisions remain applicable. `[OWNER]`

### I. Source Provenance and Bounded Authority

- Every approved behavior MUST trace to at least one of: an actual repo-relative source path plus
  heading or rule locator; a business process or rule ID (`PR-*`, `BR-AUTH-*`, `BR-RM-*`,
  `BR-RT-*`); a Sprint WBS item from the original Sprint CSV; or an explicit, recorded, authorized
  decision (owner decision in `backend/docs/ba/README.md` or `access-control-matrix.md`, or a BA
  decision in `backend/docs/reviews/sprint1/01-ba-decisions.md`). `[ENG]`
- Each source statement MUST be classified as AUTHORITATIVE, CONFIRMED DECISION, DRAFT, PROPOSAL,
  CONFLICT, OPEN, FUTURE or RETIRED (definitions in §Source Authority). `[ENG]`
- A later, recorded owner or BA reconciliation resolves the historical conflict it names, and only
  that conflict. Draft prose and diagram labels MUST NOT be treated as approved by default.
  `[OWNER]` (`ba/README.md`, source-specific approval and confirmed decisions)
- Contributors and agents MUST NOT invent APIs, role grants, student fields, tables, enum values or
  state transitions. A gap is recorded as OPEN with the question to ask, never filled silently.
  `[ENG]`
- A missing rule text (today BR-AUTH-147–149, 151–153, 162–174) MUST NOT be paraphrased into
  existence; ACs that need it stay `blocked`. `[ENG]`

### II. Design-Diagram Skepticism (Hard Gate)

Original draw.io/XML, PNG ERDs, sequence, context, architecture and deployment diagrams are
evidence to audit, not blueprints. The three PNG ERDs in `backend/docs/ba/ERD/` are historical and
MUST NOT be used as a schema source (audit `01-diagram-audit.md` FND-01, 02, 03, 06, 15). `[DEC]`
(Q-14 delegation; audit condition C3)

Before planning a feature that a diagram affects, an agent MUST:

1. inspect the actual source diagrams structurally (Mermaid or XML parse) and visually where a
   rendering exists, and say which of the two was possible;
2. challenge entities, keys (including weak and composite keys), cardinality, participation,
   temporal constraints, relationships, lifecycle states, concurrency, RBAC, security, source
   precedence and cross-diagram consistency;
3. separate conceptual or derived attributes from persisted columns (for example, room capacity
   and rent are derived, BR-RM-39);
4. record each finding with counterexample, supporting source evidence, a false-positive check
   and a proposed correction;
5. update `backend/docs/reviews/sprint1/04-design-gate.md` with the feature's gate verdict.

`[ENG]` for steps 1–5.

- Any unresolved P0 or P1 finding, or any unapproved irreversible choice (schema shape, identity
  binding, data deletion), that affects an area BLOCKS schema, migration and code for that area.
  Independent, unaffected tasks MAY proceed and MUST be listed as such in the gate. `[ENG]`
- A finding resolved only by AI self-review or same-family review is "addressed in text", not
  closed, until a human reviewer confirms it (audit condition C6). `[ENG]`
- Source diagrams and BA documents MUST NOT be overwritten or "corrected" without explicit owner
  authorization. Corrections go into new design artifacts (for example `backend/docs/design/`).
  `[ENG]`

### III. Security, Data Ownership and Least Privilege

**Identity.**

- Email and password is the main sign-in method. A personal Google account may be linked later
  from a signed-in session and then used to sign in. The backend issues its own DMS JWTs for
  protected APIs. `[OWNER]` BQ-25 (2026-11-21), replacing the 2026-11-11 identity-provider
  decision; `[DEC]` BQ-28, BQ-30 (Google linking is Sprint 2)
- Student accounts are created only by self-registration; staff accounts only by the one-time
  bootstrap of the initial System Administrator (PR-AUTH-07, §Bootstrap and seeds), an
  administrator (Sprint 2) or the development seed. A self-registered account is always
  Student-classified. `[DEC]` BQ-26, BQ-23, Q-04; `[BA]` BR-AUTH-83
- Only an Active account that holds at least one valid role MAY receive DMS credentials. A Student
  whose profile is not yet approved MAY only view and edit its own profile, change its password and
  sign out. `[BA]` BR-AUTH-03, 56; `[DEC]` BQ-29c
- Passwords MUST be stored only as a salted, adaptive one-way hash, and MUST never appear in logs,
  audit rows or responses. Policy: 8–64 characters, common passwords rejected; five consecutive
  failures lock password sign-in for 15 minutes; unknown email and wrong password give the same
  response. `[DEC]` BQ-27; WBS 1.06
- A linked Google identity MUST be resolved by issuer plus stable subject (`iss`, `sub`), never by
  email. Linking happens only from a signed-in session; there is no binding by email and no user
  unlinking. Successful Google sign-in MUST NOT create an account. `[BA]` BR-AUTH-72, 88, 154, 155;
  `[DEC]` BQ-28
- Staff roles and permissions MUST come only from DMS records, never from provider claims. `[ENG]`
  (ARCH §HTTP and security)
- Auth v0.4 is the current identity source authorized for official use. Auth v0.3 and its
  SSO-only/admin-provisioned-student assumptions remain historical; consult the registry for
  individual rule status. Later approved Sprint 2 decisions override conflicting Auth v0.4
  actor, administration and recovery wording within their stated scope. `[OWNER]` BQ-25;
  `[BA]` Sprint 2 index approval record and account BSP section 5.

**Approved Sprint 2 responsibilities and boundaries.**

- Accommodation Staff owns student profile approval, intake windows/policies and scoped
  accommodation processing. Housing Manager retains facilities and room/type rent scheduling.
  Preserve profile states, the pre-approval gate, reasons and audit. `[BA]` Sprint 2 role decision;
  ACC-Q01 and ACC-Q03.
- Accommodation Staff may change only another Accommodation Staff member's building assignments,
  for any building, with an audited nonblank reason. Enforce the new scope immediately without
  invalidating sessions. Assignment authority grants no wider operational record access and no
  administrator staff directory. Account-role changes remain administrator-only and invalidate
  sessions. `[BA]` account BSP sections 5.23 to 5.24; ACC-Q03.
- Every Active Finance Staff member may manage metering, tariffs, billing, receipt confirmation
  and corrections, debt reports/CSV and financial audit across the dormitory. These grants do not
  broaden student-profile/evidence access. `[BA]` BIL-Q01, BIL-Q04, PAY-Q04, NOT-Q03, NOT-Q04.
- Self-service Forgot password and inbox-confirmed temporary-password replacement are approved
  Sprint 2 scope. Each policy has a separate per-account 30-second cooldown and five accepted
  requests per rolling 24 hours. Accepted requests count even if delivery fails; denials do not.
  Preserve the approved reset-link and credential lifecycle. Per-IP controls, confirmation-link
  details and shared counter design remain technical refinement. `[BA]` ACC-Q05, ACC-Q06;
  S2-PLAT-RL.
- Use the approved ranked queue without manual ranking overrides and allocate immediately under
  the published exact cutoff. Record verified departure and release capacity separately from
  financial clearance. Pending claims and credits on other invoices do not clear positive posted
  debt. `[BA]` APP-Q03; RES-Q03 to RES-Q05.

These business approvals do not establish Sprint 2 delivery. Derive reviewed implementation ACs
and contracts before changing executable behavior; retain historical Sprint 1 evidence.

**Accounts and roles.**

- Account classification (Student or Staff) is set at creation and MUST NOT change through normal
  operations. `[BA]` BR-AUTH-58, 59
- A Student account holds only the Student role; Student and staff roles MUST NOT coexist on one
  account; duplicate role assignments are rejected. `[BA]` BR-AUTH-51, 53, 55, 61
- System Administrator MUST NOT implicitly inherit Housing Manager, Accommodation Staff or finance
  permissions. Effective permissions are the union of explicitly assigned roles. `[OWNER]`
  (`access-control-matrix.md`); `[BA]` BR-AUTH-49
- Every write and every sensitive read MUST enforce both the operation permission and the record
  scope (ownership or resource filter), not only authentication. `[BA]` APISPEC TD-023
- Read grants not written in an approved source follow the delegated table in DEC §4.2 and default
  to deny for anything sensitive. `[DEC]` Q-13 (delegated)

**Sessions.**

- A session expires after 30 consecutive minutes without meaningful authenticated activity; each
  session has its own timer; concurrent sessions are allowed. `[BA]` BR-AUTH-16, 17, 21, 22, 24
- Background requests and silent refresh MUST NOT reset the timer. `[DEC]` BQ-02
- Logout terminates only the current DMS session and never a linked Google session. `[BA]` BR-AUTH-12,
  13, 23
- Deactivation and every actual role change MUST invalidate all of the account's sessions, in the
  same transaction as the account change. `[BA]` BR-AUTH-26, 31; transaction rule `[ENG]`
- Token model: an HS256 access JWT (10 minutes, no roles in claims) plus a rotating refresh token
  bound to the session, both in HttpOnly cookies; CSRF on every unsafe request, including sign-in
  and registration; a CORS allowlist; a server-side session check and touch on every request with
  no throttle. `[OWNER]` SD-03–SD-05 (DEC §2.6, 2026-11-21); `[DEC]` Q-03

**Last administrator.**

- An operation that would leave no Active System Administrator MUST be rejected. `[BA]` BR-AUTH-64,
  65
- The protection MUST be atomic under concurrency: lock order `role` row, then `user_account`,
  READ COMMITTED, count re-run after locking, proven by a concurrent integration test. `[ENG]`
  (ERD v1 §11; FND-31)

**Bootstrap and seeds.**

- The initial System Administrator is created once, from environment variables, audited, and never
  re-created. Its initial password MUST be changed at first sign-in. `[DEC]` Q-04; `[BA]` BR-AUTH-85,
  86; `[DEC]` BQ-33 (`DMS_BOOTSTRAP_ADMIN_PASSWORD`)
- A password set by an administrator reset is temporary: until it is changed, the account may only
  change its password and sign out. `[DEC]` BQ-27c
- Staff seeds exist only in the `local` and `shared-dev` profiles, audited as `SEED`, with passwords
  taken from the environment. `[DEC]` Q-05, BQ-10, BQ-23 (accepted risk AR-3)
- No other bootstrap path, default credential, debug login or backdoor may exist in any profile.
  `[ENG]`

### IV. Modular Monolith

The following are `[ENG]` unless marked otherwise. The
[2026-11-24 backend architecture override](#backend-architecture-override-owner-2026-11-24)
and the [2026-11-25 owner update for issue 15](#owner-update-for-issue-15-2026-11-25)
record the decisions behind the current rules.

- Java 21, Maven Wrapper, Liquibase and one PostgreSQL schema. Modular monolith with one
  schema `[BA]` ARCHOV §1–3. Use Spring Boot 4 `[OWNER]` issue #15.
- Root package `vn.edu.hust.dmhust`. Business modules live under `modules.<name>` and shared
  technical code lives under `platform`.
- Business modules use `api`, `contract`, `application`, `domain` and `infrastructure` as
  needed. HTTP controllers and DTOs live in `api`, and controllers inject application command
  and query handlers directly. `[OWNER]` 2026-11-24 architecture override.
- A module MUST reach another module only through the target module's published Java
  `contract`. `[OWNER]` 2026-11-24 architecture override. `platform` MUST NOT import any
  business module. `[DEC]` PLAT-1.
- `domain` MUST NOT depend on HTTP, Spring or JPA. Keep JPA mappings in
  `infrastructure.persistence`. Domain repository contracts expose pure domain types.
  `[OWNER]` issue #15. Focused read and write repository interfaces share one datasource
  and transaction manager. `[OWNER]` 2026-11-24 architecture override. API responses MUST NOT
  expose JPA entities.
- ArchUnit tests MUST enforce these boundaries.
- Modules and tables MUST NOT be created for behavior that is not approved for the current
  sprint. The single sanctioned exception is the Sprint 1 `room_assignment` table, read-only in
  Sprint 1 (`[DEC]` Q-14 delegation; FND-33).

### V. Data Integrity and Temporality

**Schema discipline.** `[ENG]` unless marked.

- Liquibase is the only schema writer; Hibernate runs with schema validation and never creates or
  updates schema. `[BA]` ARCHOV ("Liquibase creates/changes the schema")
- An applied changeset MUST NEVER be edited or deleted; corrections are new changesets.
- Approved FK, NOT NULL, UNIQUE and CHECK constraints are enforced in the database. Invariants that
  cannot be expressed declaratively are listed (ERD v1 §12), enforced in the application under a
  stated lock, and covered by tests.
- Before the first Liquibase changeset of an area, the proposed entities MUST be re-checked against
  the source drawings, Room v0.4, Auth v0.3, the BA decisions and the design gate.

**Housing rules.**

- Room numbers are unique within a building; building and floor are immutable once a room exists.
  `[BA]` BR-RM-03, 35. Case-insensitive uniqueness is assumption A-2 `[DELEGATED]`.
- Rooms MUST NOT store capacity or rent and MUST NOT accept overrides of either. `[BA]` BR-RM-39;
  `[OWNER]`
- Room-type capacity versions are immutable and separate from the effective-dated rent history of
  the logical type. `[BA]` BR-RT-05, 18, 30; `[OWNER]`
- Initial effective records (created with the room or type) MUST NOT be conflated with scheduled
  future changes. `[ENG]` (FND-27, FND-36)
- Historical associations and reservations MUST be preserved; rooms, room types and accounts are
  never hard-deleted. `[BA]` BR-RM-13, BR-RT-27, BR-AUTH-68
- Only entities with an approved delete operation are soft-deletable (today: BUILDING only, and
  only if it never had a room). Soft-delete filtering and its explicit bypass live in `platform`.
  `[DEC]` BQ-12, BQ-17, PLAT-1
- Already-generated payment obligations, paid or unpaid, including future billed months after
  gaps, MUST be preserved by any schedule or reassignment. `[BA]` BR-RT-15, 16, BR-RM-55; FUTURE
  for Sprint 1 (schedules are Sprint 2, Q-11)

**Capacity and concurrency.**

- Allocated and CheckedIn assignments both reserve capacity for overlapping periods; only
  CheckedIn counts as physical occupancy. `[BA]` BR-RM-01, 40; Room v0.4 §"Assignment and
  occupancy definitions"
- Every write MUST take the agreed database row locks in one global order under READ COMMITTED,
  then re-check before writing: `role` -> `user_account` -> `student` ->
  `staff_building_assignment` -> `finance_request` -> `intake` -> `application` -> `building` ->
  `room_type` -> `room` -> the shared per-student advisory key -> accommodation rows (assignment,
  cancellation request, stay, clearance) -> finance tiers -> publication fence ->
  `assignment_outcome_sequence`. A transaction skips the tiers it does not need, takes the locks of
  one tier in ascending key order, and never takes an earlier tier after a later one. A change to
  staff building assignments locks the target's `user_account` row before its assignment rows.
  The rows of module `notification` (2.08), with its job advisory locks, form the last tier, and a
  2.08 transaction never takes a lock of another module.
  `[ENG]` (ERD v1 §11 for `building` -> `room_type` -> `room`; Sprint 2 lock-order decisions L-2,
  L-17, DR-39 and L-7 in `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`,
  `05-approval-record-s2-f14.md` and `06-approval-record-s2-f12.md`; the `notification` tier: O-1 in
  `13-approval-record-s2-f17.md`)
- Concurrency safety MUST be demonstrated by a real concurrent PostgreSQL test; it MUST NOT be
  claimed from a read-only view, a single-threaded test or a code review.
- Timestamps are stored in UTC through an injected `Clock`; business dates use the configured
  business timezone, default `Asia/Ho_Chi_Minh`. `[DEC]` Q-17; `Clock` rule `[ENG]`

### VI. HTTP and Contracts

- Business routes use `/api` with no version prefix. `[BA]` APISPEC TD-016
- Ordinary JSON uses the shared success and error envelopes; redirects, `204 No Content` and binary
  or streamed responses are exempt. `[BA]` APISPEC TD-015
- Envelope field names and the endpoint inventory (APISPEC §12) are illustrative until frozen with
  the frontend; DTO details are agreed with the frontend. `[DEC]` Q-16 (delegated)
- Validation happens at the API, application/domain and database layers; invalid input is 400.
  `[BA]` APISPEC TD-018; development conventions
- Collections use zero-based offset pagination in SQL, default size 20, maximum 100, whitelisted
  sort keys and a stable unique tie-breaker. `[BA]` APISPEC TD-019; tie-breaker `[ENG]`
- 401, 403, 404, 409 and 400 MUST be used as APISPEC §5 maps them, plus 429 for rate limits and
  the identity error codes approved as SD-06. Error bodies MUST NOT leak SQL, stack traces, tokens,
  credentials or existence of records the caller cannot see. `[BA]` APISPEC §5; `[OWNER]` SD-06;
  existence-hiding `[ENG]`
- **Exceptions to existence-hiding**, and only these: registration states that an email is already
  in use (`[DEC]` BQ-35, accepted risk AR-7); and a uniqueness conflict on a value the caller is
  submitting, such as a Student ID, is reported as a conflict on that value without revealing the
  record that holds it (`[ENG]`). Sign-in responses never reveal whether an account exists
  (`[DEC]` BQ-27d).
- OpenAPI (springdoc, code-first) documents only implemented, agreed behavior. `[BA]` APISPEC
  TD-020; "only agreed behavior" `[ENG]`

### VII. Quality and Independent Challenge

All rules in this principle are `[ENG]`.

- Implementation of a feature MUST NOT start until these exist and are linked: source inventory;
  adjudicated diagram findings with a gate verdict in `04-design-gate.md`; registry entries;
  recorded decisions; an accepted `spec.md`; `plan.md`; a checklist; `tasks.md`; and a
  `/speckit.analyze` report.
- `/speckit.analyze` checks only Spec Kit artifacts. It does not replace the Principle II design
  gate unless explicitly extended with a source and diagram review.
- Required tests: unit tests for domain rules; HTTP and security tests for contracts and
  permissions; Testcontainers PostgreSQL integration tests (never H2) for constraints, migrations
  and queries; concurrency tests for every locked path; ArchUnit for module boundaries.
- CI MUST be reproducible from a clean checkout with `./mvnw verify`.
- It is forbidden to fake green tests, skip or disable failing tests to pass a gate, ignore build
  errors, weaken security to make a test pass, commit secrets, or claim production readiness
  without evidence.
- Repository-state claims in design documents MUST be verified against the actual tree before use.
  As of 2026-11-21, `backend/` contains only `README.md` and `docs/`; the scaffolding described in
  `backend/docs/architecture.md`, `auth/README.md` and `deployment.technical.md` does not exist.

### VIII. Scope Control and Learning Loop

- Sprint 1 MUST NOT silently absorb Sprint 2 workflows: allocation, check-in, checkout, rent
  schedules, type reassignment, staff provisioning and roles, bulk import, and identity
  correction. `[DEC]` Q-05, Q-11, Q-15, BQ-15 (scope table, DEC §7)
- When sources disagree: log the dispute with both locators, propose the minimal viable options,
  ask an authorized human for high-risk forks (identity, deletion, money, irreversible schema),
  and continue safe, unaffected tasks. `[ENG]`
- When implementation reveals a flaw, return to the source-traced spec and design review. A
  business specification, BA document or original diagram MUST NOT be rewritten to match code.
  `[ENG]`
- Every reported check is one of: **PASS** (verified by executed evidence), **BLOCKED** (cannot
  proceed; blocker named) or **NOT TESTED** (not executed; reason named). A skip is never a pass.
  `[ENG]`

### IX. Executable Bidirectional Requirements Traceability

All rules in this principle are `[ENG]`, adopted from `docs/traceability/TRACEABILITY_CONTRACT.md`.

- Every implementation-relevant feature MUST maintain the chain: source WBS/PR/BR -> canonical US
  -> testable AC -> task -> code symbol, API or DB asset -> JUnit test method -> CI outcome. The
  reverse graph is generated by `tools/traceability/traceability/trace.py`; no hand-written reverse
  index is allowed.
- Ownership:
  - `specs/<feature>/spec.md` owns US and AC wording.
  - `docs/traceability/registry.json` owns the links.
  - The original BA files under `backend/docs/` own the BR wording, which is never duplicated or
    rewritten.
  - `docs/traceability/source-lock.json` holds hashes of human-reviewed sources.
- IDs `US-S1-Fnn-NNN` and `AC-S1-Fnn-NNN-NN` are immutable once published, and original BR IDs
  never change. AC-to-BR links are many-to-many.
- An AC with no applicable BR declares basis `WBS`, `TECHNICAL` or `DECISION` with a reason.
  Inventing a BR to satisfy a metric is forbidden.
- Every evidence link MUST point to an existing repo-relative file and specific locator or symbol.
- AC statuses `draft`, `ready`, `in_progress`, `implemented`, `blocked`, `deferred` and `superseded`
  are distinct. `ready` and later require an `approval_ref` to a verifiable human decision. An AI
  MUST NOT approve its own requirement or fabricate an approval or review ID.
- An unresolved material design, BA or security issue sets the affected AC to `blocked`, with the
  blocker named; it is never hidden.
- Code markers:
  - Relevant use-case methods carry a grep-able `// TRACE: US-… AC-… BR-…` marker.
  - Test methods carry method-level `@Tag("AC-…")` and the applicable `@Tag("BR-…")`.
  - Class-wide tags MUST NOT claim coverage.
- `implemented` requires a code link, a meaningful executable test and a successful real CI run
  whose JUnit XML records that test as passed. FAILED, SKIPPED, NOT_RUN or a missing report is
  never PASS.
- The gate is `trace.py validate --strict` and `trace.py evidence --strict` (each with
  `--source-prefix backend/docs/`) against a clean `./mvnw verify`. A human reviewer still judges
  whether the assertions are semantically adequate.
- Any change to approved AC/BR semantics, a referenced source file, a security or data invariant,
  or a migration MUST run `trace.py impact`, update the affected specs, registry and tests, and
  obtain authorized review.
- Tests MUST NOT be "fixed" by editing BA sources, disabling security, skipping tests or relabeling
  unapproved decisions.

### X. Frontend Client

Principles I, III, VI, VIII and IX apply to `frontend/` as written. This principle adds the rules
that only a browser client needs. The principle was approved with amendment 2.1.0 (FE-07).

**Contracts.**

- The frontend calls only operations marked `AGREED` in `specs/*/contracts/`, with the field
  names, enums and error codes written there. It MUST NOT invent an endpoint, field, role, enum,
  state or error code. A screen that needs data no agreed operation returns records the gap as
  OPEN in its spec and is not built from guesses. `[OWNER]` SD-06; `[ENG]`
- A contract change requested by the frontend goes through the owning feature's spec and contract,
  never through a frontend-only workaround. `[ENG]`

**Credentials and requests.**

- Credentials live only in the HttpOnly cookies the backend sets. The frontend MUST NOT read,
  store or send a token itself, and MUST NOT keep any credential in `localStorage`,
  `sessionStorage`, IndexedDB or a URL. `[OWNER]` SD-05
- Every request sends cookies (`credentials: 'include'`). Before the first unsafe request the
  client calls `GET /api/auth/csrf`, then sends `X-XSRF-TOKEN` with the `XSRF-TOKEN` cookie value
  on every POST, PUT, PATCH and DELETE, including register and login. `[OWNER]` SD-05
- Requests the user did not trigger (polling, refetch on focus) send `X-Background-Request: true`,
  so they never count as activity. `[OWNER]` SD-04
- Passwords exist only in the form field while the user types. They MUST NOT be logged, cached,
  put in query state or sent anywhere except the agreed operation. `[DEC]` BQ-27; `[ENG]`

**Access in the interface.**

- The backend enforces every permission. Hiding a menu entry or route is a convenience and never
  the only control. `[BA]` MATRIX; `[ENG]`
- Navigation and routes follow `Me.roles` and the access-control matrix. The gates in `Me`
  (`mustChangePassword`, `profileStatus`) are mirrored: while a gate is open the interface offers
  only what the backend allows in that state. `[DEC]` BQ-27, BQ-29c
- Sign-in errors MUST NOT reveal whether an account exists; `AUTH_INVALID_CREDENTIALS` has one
  message for every cause. `[DEC]` BQ-27d

**Quality.**

- Stack: React with TypeScript in strict mode, built with Vite. `[ENG]`
- Every page shows loading, empty and error states and works at phone and desktop widths. `[ENG]`
- Mock data (MSW) follows the agreed contract exactly and is never on in a production build.
  `[ENG]`
- Each frontend AC has at least one Vitest test whose name starts with the AC ID. Vitest writes
  JUnit XML to `frontend/target/junit.xml`. `[ENG]`
- `trace.py` does not read frontend code or tests yet. Until it does, frontend ACs are recorded in
  the registry but G8 is NOT TESTED for them, and this is stated in each frontend PR. `[ENG]` OPEN

## Source Authority and Provenance Labels

**Status categories** (apply to every source statement and design element):

| Category | Meaning |
| --- | --- |
| AUTHORITATIVE | Owns the normative wording, including Auth v0.4, Room v0.4 and approved Sprint 2 BSPs within their recorded scope. Approval of each implementation BR/AC remains separately tracked. |
| CONFIRMED DECISION | An explicit owner or BA answer recorded verbatim (`ba/README.md`, `access-control-matrix.md`, DEC rounds 1–4). |
| DRAFT | Source prose not individually confirmed. Evidence, not approval. |
| PROPOSAL | A design under delegated authority or by a contributor, awaiting acceptance. |
| CONFLICT | Two sources disagree and no recorded reconciliation covers it. |
| OPEN | A question the sources do not answer (for example OQ-1–OQ-3). |
| FUTURE | Valid, but outside the current sprint. |
| RETIRED | Superseded by a later recorded decision; kept for history. |

**Precedence**, highest first:

1. A recorded owner decision.
2. A recorded BA decision in DEC, which records any departure from a BR as an accepted risk (AR-2–AR-4, AR-6, AR-7; AR-1 and AR-5 retired).
   Later recorded BA decisions in the Sprint 2 role decision and approved BSPs supersede earlier
   BA assignments/policies within the conflicts they resolve. The 29 November consolidated index
   confirms 2.04 version 0.1 and approves the five other BSPs at version 0.2. Its historical
   walkthrough remains below the approved specification.
3. The current BA specifications (Auth v0.4, Room v0.4 and approved Sprint 2 BSPs), then the Charter v0.4 and APISPEC "Approved" items.
4. ARCHOV and repository conventions.
5. Delegated designs (DEC §4, ERD v1).
6. Original diagrams, which are always below text.

**Provenance labels used in this file:**

| Label | Meaning |
| --- | --- |
| `[BA]` | Stated in an AUTHORITATIVE BA source or an APISPEC "Approved" item. |
| `[OWNER]` | Owner-confirmed decision (`backend/docs/ba/README.md`, `access-control-matrix.md`). |
| `[DEC]` | BA decision in `backend/docs/reviews/sprint1/01-ba-decisions.md`. |
| `[DELEGATED]` | Design made under BA-delegated authority; PROPOSAL until an AC that uses it is approved. |
| `[ENG]` | Engineering policy. Binding as process; not BA-approved; not a requirement source. |

## Quality Gates and Development Workflow

**Gate sequence for each feature** (each step is PASS, BLOCKED or NOT TESTED):

| # | Gate | Evidence |
| --- | --- | --- |
| G1 | Source inventory and conflicts current | `backend/docs/reviews/sprint1/00-*.md` |
| G2 | Design gate for the feature (Principle II) | `04-design-gate.md` entry, no open P0/P1 on the feature's area |
| G3 | Registry validates | `trace.py validate --source-prefix backend/docs/` |
| G4 | Spec accepted; ACs to be built are `ready` with `approval_ref` | `specs/<feature>/spec.md`, registry |
| G5 | Plan, checklist, tasks, analyze report | `specs/<feature>/` |
| G6 | Schema re-check before the first changeset of an area | Gate entry citing ERD v1 and sources |
| G7 | Build and tests green from a clean checkout | `./mvnw verify` JUnit XML |
| G8 | Strict trace evidence | `trace.py validate --strict` and `evidence --strict` |
| G9 | Human review of semantics, security and invariants | PR review by an authorized human |

**Frontend gates.** G1, G3, G4, G5 and G9 apply as written. G2 and G6 do not apply (no schema).
G7 is `npm ci`, `npm run lint`, `npm run build` and `npm test` in `frontend/` from a clean
checkout. G8 is NOT TESTED until `trace.py` reads frontend evidence (Principle X). `[ENG]`

For Sprint 2, G1 also requires `backend/docs/reviews/sprint2/00-source-reconciliation.md`
and the registry's `source_documents` inventory. Locking an approved business source before
implementation ACs are derived does not satisfy G4, G7 or G8 for that source's delivery.

**Design-review artifacts** (`backend/docs/reviews/sprint1/`):

- `00-source-inventory.md`
- `00-source-conflicts.md`
- `01-ba-decisions.md`
- `01-diagram-audit.md`
- `01-design-invariants.md`
- `01-diagram-to-schema-risks.md`
- `04-design-gate.md`
- `04-constitution-audit.md`
- `backend/docs/design/erd-v1.md`

The files `02-independent-counter-review.md` and `03-design-decisions.md` do not exist. Their roles
are filled by `01-diagram-audit.md` §5 and §11, and by `01-ba-decisions.md`.

**Workflow.** `[ENG]`

- Work on topic branches with Conventional Commit subjects and small PRs.
- Each PR cites rule IDs and test evidence.
- Pull requests are opened by contributors; the repository owner reviews, approves and merges
  them. `[OWNER]` `backend/docs/reviews/sprint1/14-approval-record.md` FE-07

## Governance

- This constitution supersedes conflicting engineering practice in the repository. It never
  supersedes BA or owner authority on business behavior. If it contradicts a later recorded owner
  or BA decision, the decision wins and this file MUST be amended.
- Amendments are made by PR. Each PR states the version bump, the rationale and the provenance
  label of each changed rule, and needs approval by the repository owner. An AI agent may draft an
  amendment but cannot approve or ratify it.
- Versioning:
  - MAJOR: removing or redefining a principle or gate.
  - MINOR: adding a principle, section or materially expanded rule.
  - PATCH: wording only.
- Every `/speckit.plan` MUST include a Constitution Check against Principles I–X and gates G1–G9.
  Every PR review MUST confirm compliance or record a justified, approved deviation.
- Runtime guidance: `backend/docs/conventions/development.md`, `api-specification.md`,
  `docs/traceability/TRACEABILITY_CONTRACT.md` and, for the frontend, `frontend/README.md`.
  Where they conflict with this file, raise an amendment rather than choosing silently.

**Version**: 2.4.1 draft (root `docs/` also holds the WBS 3.03 documentation; S3-F21 Q-2, record S3-02; pending owner ratification) on top of 2.4.0 (the `notification` lock tier, agreed by the repository owner on 2026-12-06: `backend/docs/reviews/sprint2/13-approval-record-s2-f17.md` O-1) on top of 2.3.0 (Sprint 2 lock order, approved by the repository owner on 2026-12-06: `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` O-1) on top of 2.2.0 draft (source reconciliation dated 2026-12-02, still pending owner ratification). **Prior ratified version**: 2.1.1 (Principle IV ratified by the owner 2026-11-26); 2.1.0 (approved by the PO 2026-11-24: `backend/docs/reviews/sprint1/14-approval-record.md` FE-07; 2.0.1 approved 2026-11-21: `05-approval-record.md` items 1 and 2) | **Ratified**: 2026-11-21 | **Last ratified amendment**: 2026-11-26
