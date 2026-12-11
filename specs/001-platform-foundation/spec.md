# Feature Specification: S1-F01 Backend foundation, reliable database bootstrap, shared API/security foundations and CI

> Sprint 2 source update, 2026-12-02: S2-PLAT-RL adds shared rate limiting for password recovery and inbox-confirmation emails. NOT-Q04 adds retention requirements for future notification, financial and accommodation records. Derive the platform design and delivery ACs separately. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/sprint1-preflight` (spec directory `specs/001-platform-foundation`; the registry's `spec_path` already points here)

**Created**: 2026-11-21

**Status**: Approved. Every AC is `ready` (approval record item 9, 2026-11-21), except AC-S1-F01-010-02, which is `deferred`.

**Input**: User description: "Specify feature S1-F01, Backend foundation, reliable database bootstrap, shared API/security foundations and CI, for a repository with no backend implementation yet."

**Governing documents**:

- Constitution 1.0.0: `.specify/memory/constitution.md`
- Design gate: `backend/docs/reviews/sprint1/04-design-gate.md`
- Trace registry: `docs/traceability/registry.json`

This spec is the canonical owner of the US and AC wording below. BR wording stays in the original BA files.

## Source and design gate

**Repository state, verified 2026-11-21 with `git ls-files`.**

- `backend/` contains only `README.md` ("Temporary placeholder") and `docs/`.
- None of the following exist: build file, wrapper, sources, tests, changelog, Compose file, Dockerfile, CI workflow or `.env.example`.
- `backend/docs/architecture.md`, `conventions/development.md`, `auth/README.md` and `deployment.technical.md` describe such assets as if they existed. Those statements are **false for this repository** (`00-source-inventory.md` §1.1).
- This feature therefore builds the foundation from nothing. It does not "restore" or "keep" any existing stub or bootstrap code.

**Required gate inputs.**

| Input | State |
| --- | --- |
| `backend/docs/reviews/sprint1/01-diagram-audit.md` | Present |
| `02-independent-counter-review.md` | **Absent.** Its role is filled by `01-diagram-audit.md` §5 (independent check) and §11 (re-check). |
| `03-design-decisions.md` | **Absent.** Its role is filled by `01-ba-decisions.md`. |
| Gate verdict for S1-F01 | `04-design-gate.md` §2: **OPEN WITH CONDITIONS**. No P0 or P1 finding affects S1-F01. |

The P1 findings FND-28, 29, 37 and 38 affect S1-F02 and S1-F04. They are not approved and stay open there. Nothing in this spec designs around them.

**Adversarial check of the context and architecture diagrams** (`backend/docs/ba/Diagram/system context diagram.png` and `system architecture diagram.png`, both inspected visually on 2026-11-21; they are images with no structural source):

| Diagram element | Confirmed decision | Verdict for S1-F01 |
| --- | --- | --- |
| Application tier drawn as one "Modular Monolith" with six business modules and one PostgreSQL database | ARCHOV §2 (one modular monolith, one schema) | Consistent. Not a microservice split. The six-module list is unapproved (FND-22), so S1-F01 creates **no business module**. |
| "HUST SSO, External Identity Provider", in both diagrams | Google OpenID Connect (owner decision, 2026-11-11) | Finding **FND-18** (P2). Not an instruction. Sign-in is out of scope here. |
| "Authentication & Authorization, Spring Security" between the REST API and every module | Every business route requires DMS authentication (APISPEC TD-021, TD-023) | Consistent with denying unauthenticated business access (US-S1-F01-003, US-S1-F01-008). No public business endpoint is implied. |
| "Local File Handler" and "Backend Upload Directory" for payment receipts | No approved upload design. The hosted filesystem is temporary (`deployment.technical.md` §Limits). | Finding **FND-21** (P2, FUTURE). S1-F01 adds no file storage. |
| "Manages buildings, rooms and beds" assigned to Accommodation Staff (context diagram) | Housing Manager owns room configuration (MATRIX); no bed entity (Q-06) | Finding **FND-19**. Not relevant to S1-F01. |
| Local passwords and automatic schema creation | Neither diagram shows them | Nothing to reject. Q-01 (no local passwords) and the Liquibase-only rule still apply. |

**Deployment sources.** `deployment.technical.md` and `deployment.business.md` describe a Render Free + Neon Free shared-dev setup. They are **accepted environment designs, not evidence of a deployment**: no deployment asset or log exists. BA decision BQ-14 defers all hosting, so shared-dev deployment is `deferred` (US-S1-F01-010).

## User Scenarios & Testing *(mandatory)*

Personas: **Backend developer**, **Frontend developer** (API client), **Database administrator (DBA)**, **Reviewer** (CI consumer), **Operator** (runs a deployed instance).

### US-S1-F01-001 - Buildable, testable backend skeleton with CI (Priority: P1)

A backend developer clones the clean repository and gets one command that builds the service and runs every test. Every pull request runs the same checks automatically, and a broken test cannot reach `main` unnoticed.

**Why this priority**: Every other story, and every later feature, needs a repeatable build and a trustworthy CI signal. Sources: WBS 1.05 ("Clean build and repeatable startup; tests run on every pull request") and WBS 1.09.

**Independent Test**: On a clean machine with only the documented prerequisites, run the documented build command, then open a pull request that adds a deliberately failing test and observe CI.

**Acceptance Scenarios**:

##### AC-S1-F01-001-01 (positive · TECHNICAL)

**Given** a clean checkout with JDK 21 and Docker, **When** `./mvnw verify` runs, **Then**:

- the build compiles;
- the formatting check passes;
- unit tests (`*Test`) and PostgreSQL Testcontainers integration tests (`*IT`) execute and pass;
- a run that finds zero tests fails.

##### AC-S1-F01-001-02 (positive · TECHNICAL)

**Given** a pull request, **When** CI runs, **Then** the `verify` job runs and reports pass or fail. A newer run for the same pull request cancels the superseded run. Skipped and cancelled checks retain their respective statuses.

##### AC-S1-F01-001-03 (negative · TECHNICAL)

- **Given** the local Compose stack, **When** PostgreSQL starts, **Then** it is bound to localhost only.
- **Given** a required database secret is missing, **When** the application starts, **Then** startup fails instead of using a default credential.

##### AC-S1-F01-001-04 (negative · TECHNICAL)

**Given** a branch that adds a test asserting a false condition, **When** CI runs on its pull request, **Then** the `verify` job fails, the failing test is named in the JUnit report, and no later packaging step reports success for that commit.

##### AC-S1-F01-001-05 (negative · TECHNICAL)

**Given** Docker is unavailable to the build, **When** `./mvnw verify` runs, **Then** integration verification fails. The integration tests are never silently skipped or counted as passed.

##### AC-S1-F01-001-06 (positive · TECHNICAL, superseded by AC-S1-F01-001-07)

**Given** a successful CI run, **When** it completes, **Then** it has packaged the runnable service artifact from the same commit and kept the JUnit XML reports as downloadable run artifacts labelled with that commit SHA.

##### AC-S1-F01-001-07 (positive · TECHNICAL)

**Given** a successful CI run, **When** it completes, **Then**:

- it has verified JUnit XML evidence for the commit and packaged the runnable service on the CI runner;
- the run has zero downloadable artifacts.

##### Owner decision on CI artifact retention

On 2026-12-11, the repository owner approved AC-S1-F01-001-07 as the replacement for AC-S1-F01-001-06 in the T3 Code conversation for PR #80.

---

### US-S1-F01-007 - Schema created from zero by versioned migrations (Priority: P1)

A DBA creates the complete database schema on an empty PostgreSQL database using only the versioned migrations in the repository. The running service never creates or alters tables itself. Migrations stay append-only, and sample data is never mixed into them.

**Why this priority**: The first business tables (S1-F02 to S1-F05) depend on a trustworthy migration path. Sources: WBS 1.04 ("Design ERD v1 and implement database migrations"); ARCHOV §6 and §8; `architecture.md` §Persistence and concurrency.

**Independent Test**: Start the service against an empty database, restart it, then tamper with an applied migration and start it again.

**Acceptance Scenarios**:

##### AC-S1-F01-007-01 (positive · TECHNICAL)

**Given** an empty PostgreSQL database, **When** the service starts, **Then**:

- every changeset in the master changelog is applied exactly once, in order;
- the migration history table records each changeset;
- schema validation passes and readiness reports UP.

##### AC-S1-F01-007-02 (positive · TECHNICAL)

**Given** a database already migrated to the current changelog, **When** the service restarts, **Then** zero changesets are applied and startup succeeds.

##### AC-S1-F01-007-03 (negative · TECHNICAL)

**Given** a changeset that is already applied, **When** its content is edited and the service or CI runs against that database, **Then** the run fails with a checksum mismatch naming the changeset, and no schema change is made.

##### AC-S1-F01-007-04 (negative · TECHNICAL)

**Given** a persistence mapping that does not match the migrated schema (for example, a mapped table or column that no changeset creates), **When** the service starts, **Then** startup fails with a schema-validation error, and the service has created or altered no table.

##### AC-S1-F01-007-05 (negative · TECHNICAL)

**Given** a fresh database and the default profile, **When** migrations complete, **Then** no sample or seed rows exist. Any sample data is kept outside the versioned schema changelog, or in a separately labelled set that runs only in non-production profiles.

---

### US-S1-F01-008 - Safe exposure of health and API documentation by profile (Priority: P1)

An operator can probe readiness without credentials. Frontend developers can read API documentation in local and shared-dev environments. Under the default profile, documentation is not public, readiness never reveals internal details, and no other management endpoint is reachable.

**Why this priority**: These are the only unauthenticated surfaces this feature creates, so they must be safe from the first commit. Sources: `architecture.md` §HTTP and security and §Operational scope; APISPEC §9 (restrict Swagger UI in production); `deployment.business.md`.

**Independent Test**: Start the service under each profile and probe the documentation, readiness and management paths without credentials, with the database up and down.

**Acceptance Scenarios**:

##### AC-S1-F01-008-01 (positive · TECHNICAL)

**Given** the `local` or `shared-dev` profile, **When** an unauthenticated client GETs the OpenAPI document or the Swagger UI, **Then** the response is 200.

##### AC-S1-F01-008-02 (negative · TECHNICAL)

**Given** the default profile, **When** an unauthenticated client requests the OpenAPI document or the Swagger UI, **Then** the request is denied and no documentation content is returned.

##### AC-S1-F01-008-03 (security · TECHNICAL)

**Given** any profile, **When** an unauthenticated client GETs the readiness probe, **Then**:

- it receives 200 with status `UP` while the database is reachable;
- it receives 503 with status `DOWN` while the database is unreachable;
- in both cases the body contains no host name, version, exception text or component details.

##### AC-S1-F01-008-04 (negative · TECHNICAL)

**Given** any profile, **When** an unauthenticated client requests any management endpoint other than the health probes (for example environment, configuration, beans, metrics or loggers), **Then** the request is denied or not found, and no content is returned.

##### AC-S1-F01-008-05 (security · TECHNICAL)

**Given** a request from an arbitrary origin (for example `https://evil.example`), **When** it reaches any `/api` route or the documentation, **Then** the response carries no `Access-Control-Allow-Origin` header for that origin. The real allowlist is OPEN (§Open items) and is not decided here.

##### AC-S1-F01-008-06 (security · TECHNICAL)

**Given** CSRF protection is enabled, **When** an unauthenticated client sends a state-changing request (POST, PUT, PATCH or DELETE) without a CSRF token to any `/api` route, **Then** it is rejected with 401 or 403, and no handler runs.

---

### US-S1-F01-009 - Configuration and secret safety (Priority: P1)

A backend developer configures the service only through environment variables, or a git-ignored `.env` copied from a placeholder `.env.example`. Wrong or missing secrets fail fast and clearly. No secret is committed, defaulted or logged.

**Why this priority**: A leaked credential cannot be undone. Sources: APISPEC §11 (TD-025); `architecture.md` §Operational scope.

**Independent Test**: Follow the documented setup on a clean machine; then start the service with a wrong password and with a sentinel secret value, and inspect logs and responses.

**Acceptance Scenarios**:

##### AC-S1-F01-009-01 (positive · TECHNICAL)

**Given** a clean clone, **When** a developer copies `.env.example`, fills in local database credentials, and runs the documented start commands for local PostgreSQL and the service, **Then** readiness reports UP. Repeating the same steps from a clean state gives the same result.

##### AC-S1-F01-009-02 (negative · TECHNICAL)

**Given** wrong database credentials, **When** the service starts, **Then** it exits with a non-zero status and a message identifying a database connection failure. The configured password value appears in no log line.

##### AC-S1-F01-009-03 (negative · TECHNICAL)

**Given** the repository, **When** CI runs, **Then** it fails if any of these holds:

- a `.env` file is tracked;
- `.env.example` contains a non-placeholder value;
- any committed configuration file gives a required secret a default value.

##### AC-S1-F01-009-04 (security · TECHNICAL)

**Given** sentinel values for the database password and any other configured secret, **When** the service starts, serves requests and fails a request, **Then** no sentinel value appears in any log line or response body.

---

### US-S1-F01-002 - Module boundaries are enforced (Priority: P2)

Developers get an automatic check that keeps the modular monolith modular. Modules talk only through published Java contracts: `contract` for every business module. `platform` depends on no business module. Domain policies stay framework-free; modules permit JPA-backed entities in `domain.entity`, as approved by the owner on 2026-11-24. There are no cycles.

**Why this priority**: The cost of violations grows with every module, but no business module exists yet. Sources: WBS 1.03; `architecture.md` §Approved structure; ARCHOV §3; APISPEC §10.

**Independent Test**: Run the architecture rule suite against the real code and against a test-only fixture of deliberately violating classes.

**Acceptance Scenarios**:

##### AC-S1-F01-002-01 (negative · TECHNICAL)

**Given** the ArchUnit rules, **When** a business module imports another module's unpublished package, **Then** the build fails.

##### AC-S1-F01-002-02 (negative · TECHNICAL)

**Given** the ArchUnit rules, **When** code under `platform` imports any business module, **Then** the build fails.

##### AC-S1-F01-002-03 (negative · TECHNICAL)

**Given** the architecture rules, **When** two modules depend on each other directly or through a chain, **Then** the build fails and names the cycle.

##### AC-S1-F01-002-04 (negative · TECHNICAL)

**Given** the architecture rules, **When** a class in any module's `domain` package depends on HTTP, Spring or persistence types, except JPA mappings in each module's `domain.entity`, **Then** the build fails.

##### AC-S1-F01-002-05 (negative · TECHNICAL)

**Given** the architecture rules, **When** a web-layer class exposes a persistence entity type in a public method signature, **Then** the build fails.

---

### US-S1-F01-003 - Shared HTTP conventions (Priority: P2)

Frontend developers get one predictable API boundary: `/api` routes, one envelope for ordinary JSON, a fixed status mapping, standard pagination, and OpenAPI that lists only what actually exists. Envelope details that are not yet agreed are visibly marked provisional.

**Why this priority**: The conventions must exist before the first business endpoint (S1-F02), but they deliver no business value alone. Sources: WBS 1.03; APISPEC §3–§7 and §9; DEC Q-16.

**Independent Test**: Exercise the conventions through test-only fixture endpoints. These are compiled into the test classpath only and never shipped. Then inspect the generated OpenAPI document of the packaged service.

**Acceptance Scenarios**:

##### AC-S1-F01-003-01 (positive · TECHNICAL)

**Given** any business endpoint, **When** its route is inspected, **Then** it starts with `/api` and has no version segment such as `/api/v1`.

##### AC-S1-F01-003-02 (security · TECHNICAL)

**Given** any ordinary JSON success or error response, **When** it is returned, **Then**:

- it uses the single shared envelope;
- an error carries a stable machine-readable code and a human-readable message;
- the message never contains SQL, a stack trace, a token or a credential.

Exact field names and optional fields stay provisional until frozen with the frontend (AC-S1-F01-003-07).

##### AC-S1-F01-003-03 (negative · TECHNICAL)

**Given** each of the following requests, **When** it is handled, **Then** it gets the listed status. Invalid input is never 422.

| Request | Status |
| --- | --- |
| Malformed input | 400 |
| Unauthenticated call | 401 |
| Forbidden call | 403 |
| Missing resource | 404 |
| Business conflict | 409 |

##### AC-S1-F01-003-04 (boundary · TECHNICAL)

**Given** a paginated collection:

- **When** `page` and `size` are omitted, **Then** page 0 with size 20 is returned.
- **When** size is 100, **Then** it is accepted.
- **When** size is 101, negative or malformed, **Then** the response is 400.
- Items with equal sort keys are ordered by a stable unique tie-breaker.

##### AC-S1-F01-003-05 (security · TECHNICAL)

**Given** the bootstrap security policy, **When** an unauthenticated client calls any `/api` route with any method, including with HTTP Basic credentials or a form-login style post, **Then** the response is 401, or 403 `CSRF_INVALID` for a state-changing request (POST, PUT, PATCH or DELETE) without a CSRF token (wording amended 2026-11-21, `backend/docs/reviews/sprint1/06-approval-record.md` Q2). No built-in login mechanism, generated default user or generated password exists.

The JSON body of this 401 is OPEN until the authentication contract (S1-F02).

##### AC-S1-F01-003-06 (negative · TECHNICAL)

**Given** the packaged service of this feature, **When** its OpenAPI document is generated, **Then** it lists no business operation.

**Given** a test-only authenticated principal, **When** it calls any `/api` path, **Then** the response is 404 in the error envelope. No business route returns a 2xx placeholder.

##### AC-S1-F01-003-07 (positive · DECISION)

**Given** the generated OpenAPI document, **When** the shared envelope schemas are inspected, **Then** every field whose name or presence is not yet frozen with the frontend is described as `PROVISIONAL`. The open list is in §Open items, item OI-1.

---

### US-S1-F01-004 - Automatic soft-delete filtering with explicit bypass (Priority: P3)

Developers get one platform mechanism. Soft-deleted rows disappear from every normal query, and an explicit, scoped bypass exists for audit and history reads.

**Why this priority**: It is needed only by building deletion (S1-F04). Sources: DEC PLAT-1, BQ-12, BQ-17 and §4.8.

**Independent Test**: A PostgreSQL integration test using a test-only soft-deletable entity.

**Acceptance Scenarios**:

##### AC-S1-F01-004-01 (positive · DECISION)

**Given** a soft-deleted row of a soft-deletable entity, **When** it is queried through JPQL, a Spring Data derived query or a load by id, **Then** it is not returned.

##### AC-S1-F01-004-02 (positive · DECISION)

**Given** a soft-deleted row, **When** code reads it through the platform bypass, **Then** it is returned. **When** the bypassed operation throws, **Then** the filter is active again for the next query in the session.

##### AC-S1-F01-004-03 (negative · DECISION)

**Given** the architecture rules, **When** a soft-deletable entity lacks the filter annotation, or its repository exposes a hard-delete method, **Then** the build fails.

---

### US-S1-F01-005 - Audit trail for audited operations (Priority: P3)

Auditors can rely on one platform audit mechanism. Audited changes are recorded atomically with the change. Rejections that must be audited survive the rollback. Actors that are not DMS accounts are identified explicitly.

**Why this priority**: The business operations that produce audit records arrive in S1-F02 to S1-F04. S1-F01 delivers the mechanism and its fixture tests. The business-specific assertions behind the BR IDs below are completed by those features' tests. Sources: BR-RM-38, BR-RT-10, BR-AUTH-40, BR-AUTH-47, BR-AUTH-86, BR-AUTH-96; ERD v1 §6.

**Independent Test**: A PostgreSQL integration test with a test-only audited operation that commits, and one that is rejected and rolled back.

**Condition (design gate)**: the audit table changeset waits for assumption A-5 (column lengths, ERD v1 §10; BA question BQ-22e in `ask3.md`).

**Acceptance Scenarios**:

##### AC-S1-F01-005-01 (positive · BR)

**Given** an audited operation succeeds, **When** it commits, **Then** exactly one audit record exists with actor, time, target, previous values and new values (and the effective date where relevant), committed atomically with the change.

##### AC-S1-F01-005-02 (negative · BR)

**Given** an operation that must be audited even when rejected (a room-type deactivation blocked by a pending incoming reassignment, or a repeated bootstrap), **When** it is rejected and its transaction rolls back, **Then** a REJECTED audit record still exists.

##### AC-S1-F01-005-03 (positive · DECISION)

**Given** an action without a DMS account actor (bootstrap, seed, a system job or a declined first binding), **When** it is audited, **Then** the actor account is empty and the actor type identifies the source. An action by a signed-in user always records that user's account.

---

### US-S1-F01-006 - Single business calendar for dates (Priority: P3)

Every business date (effective dates, "today" for reservations) comes from one configured business timezone over a UTC clock, so dates never differ between writing and reading.

**Why this priority**: The first consumer is S1-F04. Source: DEC Q-17.

**Independent Test**: A unit test with a fixed clock.

**Acceptance Scenarios**:

##### AC-S1-F01-006-01 (boundary · DECISION)

**Given** `DMS_BUSINESS_TIMEZONE` is unset, **When** the UTC clock reads 2026-12-31T17:30Z, **Then** the business date is 2027-01-01 (Asia/Ho_Chi_Minh). **Given** the variable is set to another zone, **Then** that zone is used for both writing and reading effective dates.

---

### US-S1-F01-010 - Deployable container image and optional shared-dev deployment (Priority: P3)

An operator can build a container image of the service from the repository. Later, once the owner supplies hosting accounts and secrets, the operator can deploy it to the documented shared-dev environment.

**Why this priority**: WBS 1.05 asks for a "deployable skeleton", but BA decision BQ-14 runs Sprint 1 on localhost only and defers hosting.

**Independent Test**: Build the image locally and run it against a local database. The deployment itself is deferred.

**Acceptance Scenarios**:

##### AC-S1-F01-010-01 (positive · TECHNICAL)

**Given** a clean checkout, **When** the documented image build runs and the container starts with database settings supplied through its environment, **Then**:

- the process runs as a non-root user;
- readiness reports UP;
- an unauthenticated `/api` request returns 401.

##### AC-S1-F01-010-02 (positive · TECHNICAL, **deferred**)

**Given** owner-provisioned Render Free and Neon Free accounts with secrets set in the hosting dashboard, **When** the commit is deployed under the `shared-dev` profile, **Then** a smoke check records all of the following:

- readiness 200 `UP`;
- the documentation reachable;
- `/api/rooms` returning 401;
- the deployed commit SHA.

This evidence is stored separately from JUnit results.

*Deferred: BQ-14 (localhost only in Sprint 1). Creating hosting accounts is out of scope.*

---

### Edge Cases

- **Database unreachable at startup, compared with during operation.** Startup fails (AC-S1-F01-009-02). A database lost later turns readiness DOWN without leaking details (AC-S1-F01-008-03).
- **Two service instances starting against one empty database at the same time.** Migrations must not be applied twice. The migration tool's lock must serialize them, and the plan must test this.
- **A migration that fails halfway.** The service must not start with a partially applied changeset reported as applied.
- **Integration tests unable to start PostgreSQL in CI.** The run fails (AC-S1-F01-001-05).
- **Profile misconfiguration.** No profile is active, or an unknown profile name is given. The service must behave as the default profile, with documentation denied, never as `local`.
- **Pagination with `page` beyond the last page.** Returns an empty data list with correct metadata, not an error.
- **The architecture rules finding no classes** because no business module exists yet. Each rule must still be proven against the violating fixture, so it cannot pass vacuously.

## Requirements *(mandatory)*

### Functional Requirements

**Build and CI**

- **FR-001**: The repository MUST build and run all tests from a clean checkout with one documented command. Prerequisites: JDK 21 and Docker. *(AC-S1-F01-001-01)*
- **FR-002**: CI MUST run the full verification on every pull request and cancel superseded runs for that pull request. It MUST fail on any failing, erroring or missing test. *(AC-S1-F01-001-02, AC-S1-F01-001-04, AC-S1-F01-001-05)*
- **FR-003**: CI MUST check JUnit XML evidence for the commit and package the service without publishing run artifacts. *(AC-S1-F01-001-07)*

**Migrations**

- **FR-004**: The database schema MUST be created and changed only by append-only, versioned migrations. The service MUST validate the schema at startup and MUST NOT create or alter it. *(AC-S1-F01-007-01 to AC-S1-F01-007-04)*
- **FR-005**: Sample or seed data MUST NOT be part of the schema changelog that runs in the default profile. *(AC-S1-F01-007-05)*

**Exposure and security**

- **FR-006**: Unauthenticated access to every `/api` route MUST be denied. No built-in login, default user or permissive cross-origin policy may exist. *(AC-S1-F01-003-05, AC-S1-F01-008-05, AC-S1-F01-008-06)*
- **FR-007**: The readiness probe MUST be reachable without authentication and MUST reflect database availability without exposing details. All other management endpoints MUST be unreachable. *(AC-S1-F01-008-03, AC-S1-F01-008-04)*
- **FR-008**: API documentation MUST be public only under `local` and `shared-dev`. *(AC-S1-F01-008-01, AC-S1-F01-008-02)*

**Configuration and secrets**

- **FR-009**: All secrets MUST come from the environment or a git-ignored `.env`. Missing or wrong secrets MUST stop startup with a clear message. No secret may be committed, defaulted or logged. *(AC-S1-F01-001-03, AC-S1-F01-009-01 to AC-S1-F01-009-04)*

**Architecture**

- **FR-010**: Module boundaries (published `contract` only, `platform` isolation, clean domain, no cycles, no entity exposure) MUST be checked automatically. Each rule MUST be proven against a violating fixture. *(AC-S1-F01-002-01 to AC-S1-F01-002-05)*

**HTTP conventions**

- **FR-011**: Ordinary JSON MUST use one shared envelope, with the status mapping and pagination of APISPEC §5 and §7. Fields that are not frozen MUST be marked provisional. *(AC-S1-F01-003-01 to AC-S1-F01-003-04, AC-S1-F01-003-07)*
- **FR-012**: OpenAPI MUST document only implemented operations. This feature MUST ship no business endpoint and no placeholder success. *(AC-S1-F01-003-06)*

**Platform mechanisms**

- **FR-013**: The platform MUST provide automatic soft-delete filtering with an explicit bypass, an audit mechanism, and a business calendar. None of them may depend on a business module. *(US-S1-F01-004, US-S1-F01-005, US-S1-F01-006)*

**Deployment**

- **FR-014**: The service MUST be packageable as a container image that runs as a non-root user. Shared-dev deployment is deferred. *(AC-S1-F01-010-01, AC-S1-F01-010-02)*

### Key Entities

- **Migration history**: the record of which versioned changesets have been applied, with their checksums. It is owned by the migration tool and is the only schema-bookkeeping table this feature creates.
- **Audit record** (US-S1-F01-005): actor account (optional), actor type, action, target, outcome (including REJECTED), previous and new values, effective date where relevant, and time. Its physical shape follows ERD v1 §6 once A-5 is confirmed.
- **Environment profile**: `default`, `local` and `shared-dev`, each a named set of exposure and configuration rules. Profile names come from `architecture.md` and `deployment.technical.md`.

No business entity (account, student, building, room) is created by this feature.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A developer new to the repository goes from a clean clone to a running service reporting ready in **15 minutes or less**, using only the written setup instructions (excluding download time). The same steps succeed on a second, clean attempt.
- **SC-002**: **100%** of pull requests run the verification. A deliberately failing test is reported as a failure **every time** (zero false passes over the deliberate-failure check).
- **SC-003**: The schema is built from an empty database with **zero manual steps**. A restart applies **zero** changes. A tampered applied migration is detected **every time**.
- **SC-004**: **Zero** business endpoints are reachable without authentication, and **zero** management endpoints other than readiness, in every profile.
- **SC-005**: **Zero** secret values appear in the repository, in committed configuration, in logs, or in response bodies across the full test suite (sentinel-value check).
- **SC-006**: **Every** architecture rule is proven to fail on at least one deliberately violating fixture.
- **SC-007**: Frontend developers can find **every** implemented endpoint in the generated documentation. The documentation lists **zero** endpoints that do not exist.

## Assumptions

- **Technology** follows Constitution Principle IV and the repository conventions, which are engineering policy (`[ENG]`) and not BA requirements:
  - Java 21, Spring Boot 3.5 and the Maven Wrapper;
  - PostgreSQL with Liquibase;
  - Testcontainers, ArchUnit and Spotless;
  - springdoc OpenAPI;
  - GitHub Actions.

  Naming them in ACs makes the ACs executable. It is not a new product decision.
- **CI trigger**: pull requests. Making `verify` a required check is a repository setting that the owner applies (`development.md` §Git and review).
- **Platform stories US-S1-F01-004 to US-S1-F01-006** stay in this feature, as assigned in the candidate baseline 00C. Their IDs are immutable. They are platform mechanisms and contain no business behavior.
- **Test-only fixtures** (endpoints, entities and audited operations) exist only in test sources. They are the evidence for conventions before any business module exists.
- **Profiles**: `default` behaves as production-like, with documentation denied. `local` is for development on localhost (BQ-14). `shared-dev` follows `deployment.technical.md`, but is not deployed in Sprint 1.

## Non-goals

These are out of scope for S1-F01:

- Any Auth, Student, Building, Room-type or Room behavior, schema or endpoint.
- Sign-in, JWT issuance, sessions, cookies and refresh tokens (S1-F02).
- The final CORS allowlist and cookie or CSRF token delivery to the SPA (S1-F02, DEC §3.2–3.3).
- The JSON body of 401 and 403 security responses.
- Business error codes. These are owned by each module (APISPEC §10).
- File uploads and receipt storage (FND-21).
- Rate limiting, request tracing and operational metrics (APISPEC §11, open).
- Creating Render or Neon accounts, setting hosting secrets, or any actual deployment (BQ-14).
- Restoring, keeping or renaming the Auth stub classes described in `auth/README.md`. They do not exist.

## Dependencies

- **Upstream**: none in the codebase. This is the first feature.
- **Decisions and approvals**:
  - Constitution 1.0.0 merged by the owner.
  - Design-gate condition C2 (A-5) for the audit table only.
  - Approval references for the ACs (next section).
- **Downstream**: S1-F02 to S1-F05 depend on this feature for HTTP conventions, security baseline, migrations, audit, soft delete, business calendar and module rules (baseline 00C §10).

## Owner decisions preventing `ready`

| # | Decision needed | Affects | Owner |
| --- | --- | --- | --- |
| D-1 | ~~Approve the ACs~~ **Approved 2026-11-21**: all ACs `ready` (`backend/docs/reviews/sprint1/05-approval-record.md` item 9) | — | — |
| D-2 | ~~Freeze the envelope~~ **Resolved 2026-11-21**: core fields by SD-06; `error.details` shape and pagination names by approval record item 8 | — | — |
| D-3 | ~~Confirm assumption A-5 (column lengths) via BQ-22e~~ **Answered 2026-11-21: confirmed (BQ-22e).** | US-S1-F01-005 audit table | BA / team (C2) |
| D-4 | ~~Engineering choices~~ **Approved 2026-11-21** (approval record item 5), including HTTP 405 and 415 | — | — |
| D-5 | ~~Review the `trace.py --source-prefix` change~~ **Approved 2026-11-21** (approval record item 6) | — | — |
| D-6 | Lift the BQ-14 deferral and provision hosting | AC-S1-F01-010-02 | Owner |

## Open items (not solved here)

| ID | Item | Source | Handling |
| --- | --- | --- | --- |
| OI-1 | Envelope details | APISPEC §4 | **Resolved 2026-11-21**: SD-06 plus approval record item 8; no field remains `PROVISIONAL` |
| OI-2 | CORS allowlist, and cookie and CSRF token delivery to the SPA | APISPEC §11 ("Open"); DEC §3.2–3.3 (delegated design) | No permissive policy here (AC-S1-F01-008-05); decided in S1-F02 **Resolved 2026-11-21 by SD-05** (DEC §2.6); mechanism in S1-F01 (research R4). |
| OI-3 | JSON body of security 401 and 403 responses | `architecture.md` §HTTP and security | S1-F02 **Resolved 2026-11-21 by SD-06** (DEC §2.6): `AUTH_REQUIRED`, `FORBIDDEN`, `CSRF_INVALID` in the envelope. |
| OI-4 | Request tracing, rate limits, upload limits, idempotency | APISPEC §11 | Out of Sprint 1 scope |

## Traceability

**Registry.** `docs/traceability/registry.json` holds every US and AC above, with status `draft`, except AC-S1-F01-010-02, which is `deferred`. Code, test, database and delivery links are **empty** because no asset exists yet.

**Delivery links**, to be added only when each asset exists and maps to an AC:

| Asset | AC |
| --- | --- |
| GitHub Actions workflow | AC-S1-F01-001-02, 001-04, 001-07 |
| Compose file | AC-S1-F01-001-03, AC-S1-F01-009-01 |
| Dockerfile | AC-S1-F01-010-01 |
| Render Blueprint | AC-S1-F01-010-02 |
| Spring profile files | US-S1-F01-008 |
| Health smoke commands | AC-S1-F01-010-01, 010-02 |

Deployed-service evidence and its commit SHA are recorded separately from JUnit XML.

**Source map:**

| Story | WBS (original Sprint CSV) | Other sources (repo-relative path, locator) | Basis |
| --- | --- | --- | --- |
| US-S1-F01-001 | 1.05, 1.09 | `backend/docs/conventions/development.md` §Tests and checks; `backend/docs/architecture.md` §Operational scope | TECHNICAL |
| US-S1-F01-002 | 1.03 | `architecture.md` §Approved structure; `backend/docs/conventions/api-specification.md` §10 | TECHNICAL |
| US-S1-F01-003 | 1.03 | `api-specification.md` §3–§9; `backend/docs/reviews/sprint1/01-ba-decisions.md` Q-16 | TECHNICAL, DECISION |
| US-S1-F01-004 | 1.04 | `01-ba-decisions.md` PLAT-1, §4.8 | DECISION |
| US-S1-F01-005 | 1.04, 1.07, 1.08 | Room v0.4 BR-RM-38, BR-RT-10; Auth v0.3 BR-AUTH-40, 47, 86, 96; `backend/docs/design/erd-v1.md` §6 | BR, DECISION |
| US-S1-F01-006 | 1.04 | `01-ba-decisions.md` Q-17 | DECISION |
| US-S1-F01-007 | 1.04 | `architecture.md` §Persistence and concurrency; `backend/docs/ba/software-architecture-overview.md` §6, §8 | TECHNICAL |
| US-S1-F01-008 | 1.03, 1.05 | `architecture.md` §HTTP and security; `api-specification.md` §9; `backend/docs/deployment.business.md` | TECHNICAL |
| US-S1-F01-009 | 1.05 | `api-specification.md` §11; `architecture.md` §Operational scope | TECHNICAL |
| US-S1-F01-010 | 1.05 | `backend/docs/deployment.technical.md`; `01-ba-decisions.md` BQ-14 | TECHNICAL |

No BR ID was invented. Every TECHNICAL or DECISION AC names its real source in the registry's `source_refs`.
