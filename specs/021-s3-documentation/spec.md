# S3-F21 — API reference, ERD and SRS version 3, and user guides

**Feature branch** `docs/s3-f21-documentation` · **Created** 2026-12-30 · **Revised** 2026-12-30 (revision 2: A's answers recorded in S3-02) · **Feature directory** `specs/021-s3-documentation/` · **Status** ACCEPTED by A as PO/lead delegate: all 25 ACs `ready` ([S3-02] `## Effect`). The decisions D-01 to D-15 and P-01 to P-04 are confirmed

**Input**: WBS 3.03, "Write technical, business docs, user guides". Deliverable: "Swagger API docs; ERD/SRS v3; User Guide (Admin & Student)". Acceptance: "100% APIs tested; Complete User Guides provided for Admin & Students". Estimate 1 point, week 15 ([WBS] `2,3.03,`).

**Owner** A, by delegation: record S3-01 assigns WBS 3.01 to 3.05 to A and maps 3.03 to S3-F21 in this folder ([S3-01] `## Sprint 3 features`). The same record fixes the loop: specify, clarify, plan, tasks and analyze, then stop at an ask sheet; implementation starts after A answers ([S3-01] `**Decisions.**`).

The team, the teaching staff and the people who will run the dormitory get one current, checked set of documents:

- an API reference that lists every operation the backend serves, with who may call it, what it accepts and every error it returns;
- a measured statement that every operation is tested over HTTP, including its refusals;
- a data model (ERD version 3) that matches the database the migrations build today, Sprint 2 tables included;
- a requirements specification (SRS version 3) that consolidates the Sprint 1 and Sprint 2 stories and criteria, with the delivery status of each;
- a user guide for students and one for staff, written against the screens that exist.

3.03 adds no business behavior. It describes, measures and checks what Sprints 1 and 2 built. Where a check finds a gap (an undocumented route, an untested refusal, a table missing from the ERD), the gap is listed and closed under the rules of its owning feature.

## Clarifications

### Session 2026-12-30

The agent could not ask A during the first run and adopted each recommended option as a draft. A then agreed to every recommended option of `ask-s3-f21.md` ("tôi đồng ý tất cả phương án đề xuất trong các file md này", [S3-02]). Each answer below is now **confirmed**.

- Q: Who does "Admin" in "User Guide (Admin & Student)" cover? → A (confirmed, [S3-02]): all staff roles, in one staff guide with a section per role (D-01, Q-1).
- Q: Where do the new documents live, given that the constitution keeps root `docs/` for traceability only? → A (confirmed, [S3-02]): under root `docs/` in new subfolders, with a constitution PATCH drafted for the owner; nothing under `backend/docs/` (D-02, Q-2).
- Q: What does "100% APIs tested" measure? → A (confirmed, [S3-02]): per operation, a passing positive test, a 401/403 refusal test when protected and a 400 test when it takes input, counted from an executed CI run (D-05, Q-5; AC-S3-F21-002-01 to 002-04).
- Q: Who closes the test gaps the report finds? → A (confirmed, [S3-02]): 3.03 writes the missing HTTP tests; behavior defects go to the owning feature and 3.02 (D-06, Q-6).
- Q: How do the guides treat operations that have no screen? → A (confirmed, [S3-02]): list them as "not yet available in the interface", with no steps (D-09, Q-10; AC-S3-F21-005-04, 006-04).

## Approval status

| Approval | Status | Evidence |
| --- | --- | --- |
| **WBS 3.03 deliverable and acceptance** | CONFIRMED (Sprint plan) | [WBS] `2,3.03,` |
| **Assignment of 3.03 to A** as S3-F21 | RELAYED DECISION | [S3-01] `## Sprint 3 features` |
| **Interface language** Vietnamese and English | CONFIRMED DECISION (PO), frontend only | [FE13] `| FE-13 |`; [FE05] `FE-05. Ngôn ngữ giao diện` |
| **Code-first OpenAPI** | AUTHORITATIVE (APISPEC Approved) | [APISPEC] `**Approved (TD-020):**` |
| **Answers to `ask-s3-f21.md`** (Q-1 to Q-17, P-01 to P-04): every recommended option | RELAYED DECISION (A), 2026-12-30 | [S3-02] `## The five sheets, as answered` |
| **Approval of this specification** (PO-1: all 25 ACs; G2 not applicable) | **Accepted** (A, as PO and lead delegate under S3-01) | [S3-02] `## Effect` |

Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification. That decision is [S3-02] `## Effect`; every AC below is `ready` with that `approval_ref`.

## Assignment scope

In scope:

- the published API reference (OpenAPI document and its rendered view) for every implemented operation;
- an executable API test-coverage report and the HTTP tests needed to reach the acceptance bar ("100% APIs tested", defined in AC-S3-F21-002-01 to 002-04);
- ERD version 3 and a check that keeps it equal to the migrated schema;
- SRS version 3, consolidated from the specs and the registry;
- a technical documentation index and a configuration reference for developers and operators;
- user guides for students and for staff, with screenshots from the running application.

Out of scope:

- any change to business behavior, routes, fields, roles, error codes or schema. Documentation-only metadata in code (OpenAPI annotations and a customizer that adds descriptions) is in scope if A agrees (P-02); A documentation finding that needs one goes to the owning feature (S1-F02 to S2-F18) and its owner;
- editing existing files under `backend/docs/` (source-locked BA material, constitution §II and §IX). ERD version 1 and the PNG ERDs stay as they are; ERD version 3 is a new artifact;
- system and acceptance testing, load tests and the UAT report (3.04, S3-F22);
- the staging deployment and its demo data (3.05, S3-F23). The guides depend on it for screenshots (D-11);
- documenting screens that do not exist. Operations without a screen are listed in the guides as "not yet available in the interface" (D-09).

**Personas:**

- Student: reads the student guide.
- Staff by role (System Administrator, Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff): read the staff guide (D-01).
- Developer and operator (team members, lecturer, future maintainers): read the API reference, ERD, SRS, technical index and configuration reference.
- Reviewer (PO, lead, lecturer): checks the coverage report and the walkthrough records.

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [WBS] Sprint plan, row 3.03 | CONFIRMED | Deliverable, acceptance, estimate |
| [S3-01] Sprint 3 assignment record | RELAYED DECISION (A) | Owner, feature ID, loop |
| [CONST] Constitution 2.4.0 | `[ENG]` / `[OWNER]` as labelled | §II (diagrams are evidence), §VI (OpenAPI documents only agreed behavior), §IX (traceability), §X (frontend) |
| [APISPEC] API specification | AUTHORITATIVE for TD-020 | Code-first OpenAPI |
| [ERD1] ERD v1 | Delegated design, Sprint 1 | Baseline for ERD v3; never edited |
| [MATRIX] Access-control matrix | CONFIRMED DECISION (owner) | Role tables in the staff guide |
| [FE05], [FE13] Sprint 1 approval records | CONFIRMED DECISION (PO) | Interface language; FE-05 names the user guide as affected |
| Specs 001 to 018 and `docs/traceability/registry.json` | PROPOSAL to ACCEPTED, per feature | Content of SRS v3 |
| `backend/src/main/resources/db/changelog/` | Repository state | Content of ERD v3 |
| `backend/src/main/java/**/api/*Controller.java`, `backend/src/test/` | Repository state | Route inventory and test coverage |

## Repository baseline (measured 2026-12-30 on `origin/main` `dd1c2590`)

These numbers ground the ACs. They come from a static scan of the source tree; the executable report of US-S3-F21-002 replaces them.

| Measure | Value |
| --- | --- |
| Controller classes | 50 in 8 modules |
| Handler methods | 154 |
| Distinct operations (method + path) | 153. `POST /api/me/applications/{applicationId}/appeals` has a JSON and a multipart handler |
| Operations behind an opt-in property, off by default | 30 Finance routes (13 `dms.finance.*.enabled` properties). The 2 debt-report routes also have a property (`dms.notification.debt-report.enabled`), but `application.yml` turns it on (record 22 C-3), so they are on by default. Corrected during implementation; the first revision counted 32 |
| Operations in the exported OpenAPI document checked by `OpenApiContentIT` | 123. The 30 opt-in Finance operations are not in `backend/target/openapi.json` |
| Operations with an HTTP test found by a literal-path scan | 146 of 153 (lower bound; tests that build paths in helpers are missed, and a grep finds the remaining 7 paths in HTTP test classes) |
| Operations with a 401/403 assertion found in the same test | 123 of 153 (lower bound, same limit) |
| Liquibase tables | 69 |
| Tables named in ERD v1 | 16; 53 Sprint 2 tables are not in any ERD |
| Registry | 17 features, 127 stories, 662 ACs |
| Frontend screens | Sprint 1 identity, profile, housing, occupancy and room history; Sprint 2 applications, review and appeals. No screens for staff account administration, allocation and residency, metering and billing, or notifications |

## User Scenarios & Testing

Each AC lists its basis, kind and sources. Kinds follow the registry: `positive`, `negative`, `security`, `boundary`, `concurrency`. Basis `WBS` cites the Sprint plan row; `DECISION` cites a recorded decision; `TECHNICAL` gives a reason. "Decision" names a confirmed decision from [Decisions](#decisions-confirmed-by-a-s3-02).

### US-S3-F21-001 — Read one complete, current API reference (P1)

A developer or reviewer opens the API reference and finds every operation the backend serves, with the roles that may call it, the request and response shapes and the errors it returns.

- **Persona:** Developer, reviewer
- **Independent test:** Compare the operations in the published reference with the operations the application registers when every opt-in property is on. The two sets are equal, and each operation carries the documented fields.
- **Sources:** [WBS] `2,3.03,` · [APISPEC] `**Approved (TD-020):**` · [CONST] `OpenAPI (springdoc, code-first) documents only implemented, agreed behavior.`

#### AC-S3-F21-001-01 · Document every implemented operation · `ready`

Given the application started with every opt-in route property set to `true`, when the API reference is generated, then it contains exactly the operations the application registers (153 at the baseline), each once, and no operation that is not implemented. Operations behind an opt-in property say so, naming the property and its default.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-06
- **Sources:** [WBS] `Swagger API docs` · [CONST] `OpenAPI (springdoc, code-first) documents only implemented, agreed behavior.`

#### AC-S3-F21-001-02 · Describe access, inputs and errors for each operation · `ready`

Given any operation in the reference, then it has a summary, the operation permission or "public", the success status, the request schema where there is a body or parameters, the response schema or "no content", and its error responses with their error codes under this rule: 401 when protected, 403 when some signed-in role is refused, 400 when it takes input, 404 when it has a path variable, 409 and 429 when its handler or a filter on its path can return them. An operation whose error set cannot be derived this way is listed for its owning feature to confirm.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `Swagger API docs` · [CONST] `401, 403, 404, 409 and 400 MUST be used as APISPEC §5 maps them`

#### AC-S3-F21-001-03 · Fail the build when the reference and the routes differ · `ready`

Given a route added, removed or renamed in code without the matching change to the reference inventory, when the backend build runs, then it fails and names the differing operation.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Basis note:** Keeps 001-01 true after this feature ends. `OpenApiContentIT` already does this for the 123 default operations; the opt-in operations are not covered.
- **Sources:** [CONST] `OpenAPI (springdoc, code-first) documents only implemented, agreed behavior.`

#### AC-S3-F21-001-04 · Publish no secrets and keep the interactive view off by default · `ready`

Given the reference and its examples, then they contain no real credential, token, signing key, email address of a real person or personal data. Given a deployment without `dms.docs.public=true`, then the interactive view and the raw document are not served.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** security · **Decision:** D-07
- **Basis note:** Existing behavior of `application.yml`; this AC keeps it under test while the documentation grows.
- **Sources:** [CONST] `Error bodies MUST NOT leak SQL, stack traces, tokens,`

### US-S3-F21-002 — Show that every operation is tested over HTTP (P1)

A reviewer opens one report and sees, for every operation, the passing HTTP tests that exercise it, its refusals included. The report comes from a real CI run.

- **Persona:** Reviewer, developer
- **Independent test:** Run the backend verification in CI and open the generated coverage report. Every operation shows at least one passing test in each required category; removing one test makes the report show the gap.
- **Sources:** [WBS] `100% APIs tested` · [CONST] `Required tests: unit tests for domain rules; HTTP and security tests for contracts and`

#### AC-S3-F21-002-01 · Exercise every operation in a passing HTTP test · `ready`

Given the coverage report of a CI run, then each of the operations of AC-S3-F21-001-01 is listed with at least one passing test that sends that method to that path through the HTTP layer and receives a 2xx or 3xx response.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-05
- **Sources:** [WBS] `100% APIs tested`

#### AC-S3-F21-002-02 · Test the refusal of every protected operation · `ready`

Given an operation that needs an authenticated caller, then at least one passing test shows an anonymous call (carrying a valid CSRF token, so that the refusal is about authentication) answered 401, and, when the operation needs a permission some role lacks, at least one passing test shows a signed-in caller without it answered 403. Nothing changes in either case.

- **Basis:** WBS · **BR:** none · **Kind:** security · **Decision:** D-05
- **Basis note:** Public operations (sign-in, registration, CSRF, refresh, recovery, Google callback) are exempt from the 403 test and are listed as public in the report.
- **Sources:** [WBS] `100% APIs tested` · [CONST] `Every write and every sensitive read MUST enforce both the operation permission and the`

#### AC-S3-F21-002-03 · Test invalid input for every operation that takes input · `ready`

Given an operation with a path variable, query parameter or body, then at least one passing test sends an invalid value and asserts 400 with the error envelope.

- **Basis:** WBS · **BR:** none · **Kind:** negative · **Decision:** D-05
- **Sources:** [CONST] `Validation happens at the API, application/domain and database layers; invalid input is 400.`

#### AC-S3-F21-002-04 · Count only executed, passing tests · `ready`

Given a CI run, then the report is built from the requests the passing tests actually sent and from the JUnit results of that run. A failed, skipped or not-run test counts for nothing, a test that only lists a path (as the conformance tests do) counts for nothing, and the report states the commit and run it comes from.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Basis note:** Constitution §VIII: a skip is never a pass. The baseline numbers above come from a static scan and are not evidence.
- **Sources:** [CONST] `A skip is never a pass.`

#### AC-S3-F21-002-05 · Show every gap · `ready`

Given an operation without a passing test in a required category, then the report lists it as a gap with the missing category, and the overall result reads "not 100%". The build fails on a gap once the gaps found at the baseline are closed.

- **Basis:** WBS · **BR:** none · **Kind:** boundary · **Decision:** D-06
- **Sources:** [WBS] `100% APIs tested`

### US-S3-F21-003 — Read a data model that matches the database (P2)

A developer opens ERD version 3 and sees every table of the current schema, Sprint 2 included, grouped by owning module, with keys, relationships and the rules the database cannot express.

- **Persona:** Developer, reviewer
- **Independent test:** Migrate an empty PostgreSQL database and compare its tables, columns, primary keys, foreign keys and unique constraints with ERD version 3. Nothing is missing on either side.
- **Sources:** [WBS] `ERD/SRS v3` · [CONST] `Liquibase is the only schema writer` · [ERD1] `## 9 Deliberately not in ERD v1`

#### AC-S3-F21-003-01 · Show every table, column and relationship of the migrated schema · `ready`

Given a database migrated to the latest changeset, then every table (69 at the baseline), column, primary key, foreign key and unique constraint appears in ERD version 3 under its owning module, and ERD version 3 shows nothing the database lacks. A check run in the backend build compares the two and fails on a difference.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-08
- **Sources:** [WBS] `ERD/SRS v3` · [CONST] `Liquibase is the only schema writer`

#### AC-S3-F21-003-02 · Record the rules the schema cannot show · `ready`

Given ERD version 3, then it lists the invariants enforced only by the application and the lock order, each with the locator of its source (ERD v1 §12, the Sprint 2 `data-model.md` files, constitution §V), without restating business-rule wording.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [ERD1] `## 12 Invariants enforced only by the application` · [CONST] `Every write MUST take the agreed database row locks in one global order`

#### AC-S3-F21-003-03 · Leave the source diagrams untouched · `ready`

Given ERD version 3 is published, then ERD v1, the three PNG ERDs and every file that existed under `backend/docs/` before this feature are byte-identical to their state before it (new decision records are added as new files only), and ERD version 3 states that the PNG ERDs are historical.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Basis note:** Constitution §II: source diagrams are never overwritten; corrections go into new design artifacts.
- **Sources:** [CONST] `Source diagrams and BA documents MUST NOT be overwritten or "corrected" without explicit owner`

### US-S3-F21-004 — Read one requirements specification for the whole system (P2)

A reviewer reads SRS version 3 and finds the system's scope, actors, every Sprint 1 and Sprint 2 user story with its acceptance criteria and delivery status, the quality requirements and the open items.

- **Persona:** Reviewer, developer, lecturer
- **Independent test:** Generate SRS version 3 from the registry and compare it with the registry: every story and AC appears once, with the registry's status.
- **Sources:** [WBS] `ERD/SRS v3` · [CONST] `owns US and AC wording.`

#### AC-S3-F21-004-01 · Include every story and AC with its status · `ready`

Given the registry at the documented baseline, then SRS version 3 contains every Sprint 1 and Sprint 2 story (127 at the baseline) and AC (662) once, grouped by feature and business area, each with its status, its spec link and its source links.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-10
- **Sources:** [WBS] `ERD/SRS v3`

#### AC-S3-F21-004-02 · Link business rules instead of restating them · `ready`

Given SRS version 3, then every business rule appears as its ID with a link to its BA source and locator; no business-rule text is copied or reworded.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Basis note:** Constitution §IX: BA files own BR wording, which is never duplicated or rewritten.
- **Sources:** [CONST] `own the BR wording, which is never duplicated or`

#### AC-S3-F21-004-03 · Claim no delivery beyond the evidence · `ready`

Given an AC that is `draft`, `ready`, `in_progress`, `blocked` or `deferred`, then SRS version 3 shows it as not delivered, with the blocker where one is named; only `implemented` ACs are shown as delivered.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [CONST] `claim production readiness`

### US-S3-F21-005 — Use the system as a student with the student guide (P1)

A student who has never used the system follows the guide from registration to a submitted application and finds every screen they can open.

- **Persona:** Student
- **Independent test:** A person who did not write the guide follows each task on the running application with a new student account and reaches the stated result without help.
- **Sources:** [WBS] `User Guide (Admin & Student)` · [WBS] `Complete User Guides provided for Admin & Students`

#### AC-S3-F21-005-01 · Cover every screen a student can open · `ready`

Given the student screens of the frontend at the baseline (registration, sign-in, password change, home, profile and its documents, correction requests and history, intakes, own applications, edit, withdraw and appeal), then the student guide has one task section per screen with its purpose, the steps, the expected result and the common error messages with what to do.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-03, D-09
- **Sources:** [WBS] `Complete User Guides provided for Admin & Students`

#### AC-S3-F21-005-02 · Prove each task on the running application · `ready`

Given the student guide, then a walkthrough record shows each task followed on the running application by a person who did not write it, with the date, the commit and the result; a step that does not match the screen is fixed before the guide is published.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-13
- **Sources:** [WBS] `Complete User Guides provided for Admin & Students`

#### AC-S3-F21-005-03 · Show no real personal data or credentials · `ready`

Given any screenshot or example in the guide, then it shows only fictitious demo data, and no password, token, cookie value or real person's name, student ID, email or document.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** security · **Decision:** D-11
- **Basis note:** Student profiles hold personal data; a guide is shared beyond the team.
- **Sources:** [CONST] `Passwords MUST be stored only as a salted, adaptive one-way hash, and MUST never appear in logs,`

#### AC-S3-F21-005-04 · Say what is not yet in the interface · `ready`

Given a student operation the backend serves without a screen (room assignments and cancellation requests, notices and the email preference, invoices), then the guide lists it under "not yet available in the interface" and gives no steps for it.

- **Basis:** DECISION · **BR:** none · **Kind:** negative · **Decision:** D-09
- **Basis note:** Constitution §X: the interface offers only what exists; a guide must not describe screens that do not.
- **Sources:** [CONST] `A screen that needs data no agreed operation returns`

### US-S3-F21-006 — Run the dormitory as staff with the staff guide (P1)

Each staff member finds what their role can do on screen, how to do it, and what to do on first sign-in.

- **Persona:** System Administrator, Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff (D-01)
- **Independent test:** For each role, a person who did not write the guide signs in with a demo account of that role and follows every task in that role's section.
- **Sources:** [WBS] `User Guide (Admin & Student)` · [MATRIX] `## Reconciled operation grants`

#### AC-S3-F21-006-01 · Cover every staff screen, per role · `ready`

Given the staff screens of the frontend at the baseline (staff home, building, room-type and room management, occupancy and room history, student search and record, profile review and correction queue, intake administration, application review and appeals), then the staff guide has one task section per screen, under each role that may open it, with steps, expected result and common errors.

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-01, D-09
- **Sources:** [WBS] `Complete User Guides provided for Admin & Students`

#### AC-S3-F21-006-02 · Give a role-to-task table that matches the access rules · `ready`

Given the staff guide, then it opens with a table of tasks against roles that agrees with the access-control matrix and with the screens each role sees; a role that may not do a task is shown as not allowed.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Sources:** [MATRIX] `## Reconciled operation grants` · [CONST] `and the access-control matrix. `

#### AC-S3-F21-006-03 · Explain first sign-in and the System Administrator's start-up · `ready`

Given a new staff account or the bootstrap System Administrator, then the guide explains the temporary-password sign-in, the forced password change, account recovery, and, for the operator, how the first System Administrator is created from the environment, without showing any secret value.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Sources:** [CONST] `The initial System Administrator is created once, from environment variables, audited, and never` · [CONST] `A password set by an administrator reset is temporary`

#### AC-S3-F21-006-04 · Prove each staff task and list what has no screen · `ready`

Given the staff guide, then a walkthrough record shows each task followed per role by a person who did not write it, and every staff operation without a screen (staff account administration, allocation and residency, metering and billing, notice failures, audit history, debt report) is listed under "not yet available in the interface".

- **Basis:** WBS · **BR:** none · **Kind:** positive · **Decision:** D-09, D-13
- **Sources:** [WBS] `Complete User Guides provided for Admin & Students`

### US-S3-F21-007 — Find and run the system from the technical documentation (P3)

A new developer or operator starts from one index, finds setup, build, test, deployment, architecture and every configuration setting, and every link works.

- **Persona:** Developer, operator
- **Independent test:** Follow the index from a clean checkout; every link resolves and every setting the application reads is described.
- **Sources:** [WBS] `Write technical, business docs, user guides`

#### AC-S3-F21-007-01 · Describe every setting the application reads · `ready`

Given the configuration files and the environment variables they reference, then the configuration reference lists each variable once with its purpose, whether it is required, its default and whether it is a secret, and never a secret value. A check in the build fails when a referenced variable is missing from the reference.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `Write technical, business docs, user guides` · [CONST] `commit secrets`

#### AC-S3-F21-007-02 · Keep every documentation link working · `ready`

Given the documentation index and the documents it links (this feature's deliverables and the existing READMEs), then every relative link and anchor resolves to an existing file and heading, checked in the build.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Basis note:** A broken link in a guide is a defect the reader cannot work around.
- **Sources:** [WBS] `Write technical, business docs, user guides`

### Edge cases

- **Opt-in routes.** 30 operations are off by default. The reference documents them with their property (001-01); the coverage report counts their tests with the property on (002-01).
- **One path, two content types.** The appeal submission has a JSON and a multipart handler; it is one operation with two request bodies, and each body needs a test.
- **Non-JSON responses.** CSV export, file content, `204`, and the Google callback redirect are exempt from the JSON envelope; the reference and the tests use their real media type and status.
- **Moving target.** Sprint 2 is not closed ([S3-01] answers); F14, F15 and F17 still change routes and tables. Every deliverable states its baseline commit and is regenerated at the release candidate (D-12).
- **A documentation check finds a behavior gap.** For example, an operation without a 403 test that, when tested, is not refused. The defect goes to the owning feature and 3.02 (S3-F20); this feature does not change the behavior.
- **A screen changes after a walkthrough.** The walkthrough record names the commit; a change to that screen reopens its section.
- **Roles without screens.** Finance Staff and Maintenance Staff see little on screen today; their sections say so rather than being left out.

## Requirements

### Functional requirements

- **FR-001**: The API reference MUST cover every implemented operation, opt-in ones included, and nothing else (001-01, 001-03).
- **FR-002**: Each operation MUST state access, inputs, success and error responses (001-02).
- **FR-003**: The test-coverage report MUST be built from an executed CI run and show, per operation, positive, refusal and invalid-input tests, and every gap (002-01 to 002-05).
- **FR-004**: ERD version 3 MUST equal the migrated schema, checked in the build, and record application-only invariants by locator (003-01, 003-02).
- **FR-005**: No file under `backend/docs/` may be edited (003-03).
- **FR-006**: SRS version 3 MUST include every story and AC with its registry status and link, not restate, business rules (004-01 to 004-03).
- **FR-007**: The student and staff guides MUST cover every existing screen per role, be proved by a non-author walkthrough, use only fictitious data and list operations without a screen (005-01 to 006-04).
- **FR-008**: The technical index and configuration reference MUST be complete and link-checked (007-01, 007-02).
- **FR-009**: Every deliverable MUST state its baseline commit and generation date.

### Key entities

- **Operation**: one HTTP method and path the backend serves; attributes: module, permission or public, opt-in property, request and response media types.
- **Coverage record**: per operation, the passing tests in each category (positive, 401, 403, 400) of one CI run.
- **Schema object**: table, column, key or constraint of the migrated database, with its owning module.
- **Guide task**: a screen or flow, the roles that may open it, its steps and its walkthrough result.
- **Walkthrough record**: who followed which tasks, on which commit and date, with the outcome.

## Success criteria

- **SC-001**: 100% of the operations the application registers appear in the published reference, and 0 documented operations are missing from the application.
- **SC-002**: 100% of operations have a passing positive test, 100% of protected operations a passing refusal test, and 100% of operations with input a passing invalid-input test, in one CI run.
- **SC-003**: 0 differences between ERD version 3 and the migrated schema.
- **SC-004**: 100% of registry stories and ACs appear in SRS version 3 with their registry status.
- **SC-005**: Every student and staff task in the guides was completed by a non-author on the running application without outside help.
- **SC-006**: 0 broken links and 0 undocumented configuration variables.

## Decisions (confirmed by A, S3-02)

Each was the recommended option of its question in `ask-s3-f21.md`; A agreed to all of them ([S3-02]). The plan questions P-01 to P-04 were answered the same way (plan.md).

| ID | Decision | Question |
| --- | --- | --- |
| D-01 | "Admin" in the WBS means all staff. One staff guide with a section per role (System Administrator, Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff) | Q-1 |
| D-02 | Deliverables live under repository-root `docs/` (`docs/api/`, `docs/design/`, `docs/srs/`, `docs/guides/`, `docs/technical/`). The constitution scope paragraph is amended by a PATCH (2.4.1) drafted by the agent; ratification by the repository owner at PR review | Q-2 |
| D-03 | User guides in Vietnamese; API reference, ERD, SRS and technical docs in English, like the other repository artifacts | Q-3 |
| D-04 | Markdown in the repository is the master; a PDF of each guide is exported for hand-in, not kept in git | Q-4 |
| D-05 | "100% APIs tested" means AC-S3-F21-002-01 to 002-03: positive, 401/403 and 400 tests per operation; not every documented error code | Q-5 |
| D-06 | 3.03 writes the missing HTTP tests to close the gaps it finds; behavior defects go to the owning feature and 3.02 | Q-6 |
| D-07 | Opt-in Finance and debt-report routes are in the published reference with a "disabled by default" note; the interactive view is on in staging and off in production | Q-7, Q-8 |
| D-08 | ERD version 3 is Mermaid in Markdown, one diagram per module plus an overview, with a build check against the migrated schema | Q-9 |
| D-09 | Guides describe only existing screens and list the rest as "not yet available in the interface" | Q-10 |
| D-10 | SRS version 3 is generated from the registry and the specs, with a short hand-written introduction (scope, actors, quality requirements) | Q-11 |
| D-11 | Screenshots are taken from a local run seeded with fictitious demo data; the staging demo data of S3-F23 is used once it exists | Q-12 |
| D-12 | Baseline is `main` at the start of the work; everything is regenerated at the release candidate | Q-13 |
| D-13 | The walkthrough is done by a team member who did not write the guide; the record is a Markdown file in this folder | Q-14 |
| D-14 | Documentation checks run as backend JUnit tests so their results reach the traceability gate. ACs proved otherwise stay outside G8 (NOT TESTED) and say so: the walkthrough ACs 005-02 and 006-04, and 003-03, which rests on the source-lock check of `trace.py validate --strict` | Q-15 |
| D-15 | New documents are not BA sources and are not added to `source-lock.json` | Q-16 |

## Dependencies

- Record S3-01 and the checker change accepting `US-S3-…`/`AC-S3-…` IDs merged in PR #291; the registry entries were applied on 2026-12-30.
- S3-F23 (3.05) for staging demo data and the staging interactive view (D-07, D-11).
- S3-F22 (3.04) consumes the coverage report; S3-F20 (3.02) receives behavior defects found here.
- Sprint 2 features still in progress (F14, F15, F17) change the baseline until they close.

## Source keys

| Key | Path |
| --- | --- |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [S3-01] | `backend/docs/reviews/sprint3/01-approval-record-s3.md` |
| [S3-02] | `backend/docs/reviews/sprint3/02-approval-record-s3.md` |
| [CONST] | `.specify/memory/constitution.md` |
| [APISPEC] | `backend/docs/conventions/api-specification.md` |
| [ERD1] | `backend/docs/design/erd-v1.md` |
| [MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [FE05] | `backend/docs/reviews/sprint1/14-approval-record.md` |
| [FE13] | `backend/docs/reviews/sprint1/20-approval-record.md` |
