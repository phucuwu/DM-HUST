# Sprint 1 pre-flight: requirements traceability

**Type:** Read-only audit output. Prepared 2026-11-19. Decision (DEC) and question (Q) IDs are defined in the [conflicts report](00-source-conflicts.md).

## 0 Conventions

**Status values**

- **IN:** in Sprint 1 backend scope, and the business rules are specified well enough to design against. Some rows still need the gates listed in the [proposed scope](00-proposed-scope.md), such as the diagram review or token decisions.
- **OUT:** excluded from Sprint 1 backend work, either by a stronger source or because it is not backend work.
- **OPEN:** scope or rules are unresolved. The governing question is named in the row.

**Source abbreviations.** Paths are relative to the repository root.

| Abbreviation | Path |
| --- | --- |
| CSV | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` (restored by the user and committed 2026-11-21; originally read at `backend/`; see the inventory status update) |
| AUTH | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md` |
| ROOM | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` |
| CHARTER | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| MATRIX | `backend/docs/ba/access-control-matrix.md` |
| BAREADME | `backend/docs/ba/README.md` |
| APISPEC | `backend/docs/conventions/api-specification.md` |
| ARCHOV | `backend/docs/ba/software-architecture-overview.md` |
| ARCH | `backend/docs/architecture.md` |
| DEV | `backend/docs/conventions/development.md` |

Sprint 1 header row in the CSV: "Sprint 1: Foundation + Dormitory Management", weeks 10–11. Deliverable: "Working student profile + room/bed management". AC: "Demo running software".

## WBS 1.01: Refine user stories and acceptance criteria (PO/BA, 3 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-01 | — (BA activity) | — | Produce SRS v1 and a sprint backlog whose stories use the reconciled role names and processes. | "At least 5 stories (Admin/Student) with testable AC" → the stories must name System Administrator, Housing Manager, Accommodation Staff or Student (DEC-08), not a generic "Admin". | CSV row 1.01 | **OUT** of backend code. These reports feed it. It needs answers to Q-01–Q-17. |

## WBS 1.02: UI/UX prototype (Fullstack, 3 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-02 | — (UX) | BR-AUTH-01, 78 | Login is a "Sign in with Google" redirect, not a password form. | "Login, student list/detail, room/bed and student building flows navigable…" → the login screen has no password field (DEC-01). Bed flows depend on Q-06. | CSV row 1.02; AUTH §2 PR-AUTH-01; APISPEC §8.1 | **OUT** of backend scope. It depends on backend contracts (T-03b). |

## WBS 1.03: Architecture, API contracts and RBAC (Architecture, 3 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-03a | — | — | A component diagram for one modular monolith, PostgreSQL and the Google IdP. | "Frontend, backend, database responsibilities clear" | ARCHOV §1–3; ARCH §Approved structure; D-02 (diagram review pending) | **OPEN**. The module inventory is preliminary (DEC-28). |
| T-03b | All Sprint 1 endpoints | — | One contract record per endpoint, using the APISPEC §12 template. Routes use `/api`; ordinary JSON uses the envelope; invalid input returns 400; pagination is 0-based with default 20 and maximum 100; OpenAPI is generated code-first (DEC-30). | "OpenAPI (auth/student/room)" → contract records plus generated springdoc output. | APISPEC §2–7, §9, §12; DEV §Coding and API rules | **IN**. The DTO field freeze waits on Q-16. |
| T-03c | — | BR-AUTH-04, 48, 49, 53, 61; MATRIX grants | Roles: Student, plus the staff roles Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff and System Administrator. Operation grants follow MATRIX. System Administrator has no implicit housing rights. | "Admin/Student permissions defined" → per-role operation permissions as in MATRIX. | AUTH §1.4, §7.5; MATRIX §Reconciled operation grants; BAREADME §Confirmed decisions | **IN** for mutation grants. Read grants are **OPEN** (Q-13). |

## WBS 1.04: ERD v1 and database migrations (Architecture, 3 SP)

Migrations are gated by the adversarial diagram review and by Q-14. ARCH §Persistence: "Do not generate tables from preliminary ERD images without reconciling current process rules."

| ID | Entity area | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-04a | Account, role, student profile | BR-AUTH-05, 51, 53, 56, 58–61, 72, 142–146, 154–161 | One local account per identity. Classification is immutable. Email is unique case-insensitively. Student ID is unique and immutable. Roles are compatible with classification. | "User, Student … mapped" | AUTH §1.4–1.6, §7.5, §9.3, §10.3; ARCHOV §3 (STUDENT PK = `student_id`) | **OPEN**: the identity-linking columns wait on Q-02, and the attribute set on Q-10. |
| T-04b | Building, floor | BR-RM-02, 35 | A room belongs to an existing building and to a floor in that building. Building and floor are immutable on a room. | "Building … mapped" | ROOM §1.1–1.2; CHARTER §6.2 | **OPEN** (Q-08) |
| T-04c | Room, room type, capacity version, rent price, type association | BR-RM-03, 39, 56; BR-RT-05, 11, 19, 25, 27, 31 | Room number unique per building. No capacity or rent column on the room. A stable `room_type_id` with sequential immutable capacity versions and separately effective-dated rents. Room-to-type associations keep their effective intervals. | "Room … mapped" | ROOM §Definitions, §2 intro, §2.6–2.7; MATRIX §Business constraints | **IN** after the diagram review |
| T-04d | Residency (room assignment) | BR-RM-01, 40; CHARTER §6.3.2 rules | Statuses Allocated, CheckedIn, CheckedOut and Cancelled, with effective periods. | "Residency mapped" | CHARTER §6.2 ("Room assignment"); ROOM §Definitions | **OPEN**: the allocation process is unspecified (Q-15). |
| T-04e | Bed | — | No BA source defines a bed entity. | "Bed … mapped" | CSV row 1.04 against ROOM, CHARTER §6.2 and all ERDs | **OPEN**: disputed (DEC-18, Q-06) |
| T-04f | One active assignment per student | CHARTER §6.3.2: "A student cannot have overlapping Allocated or CheckedIn room assignments for the same period." | A database-level guard against overlapping capacity-reserving assignments for one student. | "one active bed per student enforced by DB constraint" → the reconciled wording depends on Q-06. | CHARTER §6.3.2 | **OPEN** (Q-06, Q-15) |
| T-04g | Audit records | BR-RM-38, BR-RT-10, BR-AUTH-35, 40, 47, 86, 96 | Actor, time, previous and new values, and the effective date where one applies. Rejected room-type deactivations are audited too. | — | ROOM §General business rules, §2.6; AUTH §4.6, §7.5 | **IN** after the diagram review |
| T-04h | Seed data | — | Synthetic data only | "seed data" | `backend/docs/deployment.business.md` ("Use synthetic test data") | **IN** |

## WBS 1.05: Repository, CI and deployable skeleton (DevOps, 3 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-05 | — | — | Create the skeleton that the docs describe but the repository lacks: Java 21, Spring Boot 3.5, PostgreSQL via Compose on localhost, an empty Liquibase master, Hibernate `validate`, Spotless, Surefire/Failsafe, Testcontainers, ArchUnit, CI `verify` on every pull request, and deny-by-default bootstrap security. | "Clean build and repeatable startup; tests run on every pull request" (unchanged) | ARCH (all sections); DEV §Tests and checks; `backend/docs/deployment.technical.md`; inventory §1.1 | **IN** (foundation) |

## WBS 1.06: Login, change password and role-based home (Fullstack, 3 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-06a | PR-AUTH-01 User Login | BR-AUTH-01–06, 73, 76, 78–80, 87–89 | Google OIDC authorization-code flow. Validate issuer, audience, signature and expiry. Resolve the local account by linked identity. Deny when the account is missing, Inactive or has no role, and never auto-create one. Then issue the DMS credential. | "Login" | AUTH §2; APISPEC §8.1; ARCHOV §4; BAREADME §Confirmed decisions | **IN**, gated by Q-02, Q-03, Q-04 |
| T-06b | PR-AUTH-02 Logout and session | BR-AUTH-12–24; also 26, 31 | Logout ends only the current session. A 30-minute sliding inactivity limit applies. Background requests do not extend a session. Concurrent sessions are independent. | (implied) | AUTH §3.3–3.6 | **IN**, gated by Q-03 |
| T-06c | — | BR-AUTH-78, 79; AUTH §1.2 out of scope | No local password and no change-password function. | "change password" → **removed** (DEC-01) | CSV row 1.06 against AUTH §1.2 and §10.2 | **OUT** (Q-01 records the backlog amendment) |
| T-06d | — | AUTH §1.7 assumption 5 | DMS stores no passwords. | "Passwords hashed" → **not applicable** | AUTH §1.7 | **OUT** |
| T-06e | Authorization (cross-cutting) | BR-AUTH-03, 04, 49; MATRIX | A Student-classified account is denied every staff operation (403). Student-owned resources are checked against the authenticated account's own student record. | "Student cannot call Admin's APIs or see other students' data" → "…staff operations…" | AUTH §2.5, §7.5; ARCHOV §4 "Known architectural policy"; APISPEC §5.1, §10 | **IN** |
| T-06f | Role-based home and own profile | AUTH §10.4 view rights | After sign-in, the user's roles decide the landing area. A Student sees their own profile fields. | "Students see their own profile" | AUTH §2.3 step 13, §10.4 | **IN**, gated by T-06a |
| T-06g | Own room | BR-RM-40 | Show the student's own Allocated or CheckedIn assignment if one exists. | "…and room" | CHARTER §5.1 Student services | **OPEN**: no assignments can exist until allocation is specified (Q-15) |
| T-06h | PR-AUTH-07 Initial System Administrator | BR-AUTH-83–86, 63 | A controlled, one-time procedure creates an Active Staff account with the System Administrator role. A repeat attempt is rejected and audited. | (prerequisite for any staff login) | AUTH §8 | **IN**, gated by Q-02, Q-04 |

## WBS 1.07: Administrator manages student profiles (Fullstack, 5 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-07a | PR-AUTH-08, Method A (manual creation) | BR-AUTH-90–96, 138–146, 158 | A System Administrator creates an Active Student account with the Student role. Required fields: SSO identity, Student ID, full name, university email. Duplicate identity, Student ID or email (case-insensitive) is rejected. The action is audited. | "Create … persists to DB; duplicate student ID rejected" → BR-AUTH-142 | AUTH §9.2–9.4, §9.9 | **IN**, gated by Q-02 (what the SSO-identity field holds) and T-04a |
| T-07b | Edit profile | §10.4 field rights; BR-AUTH-154–161; BR-AUTH-147–174 (**UNVERIFIED**, undefined) | A System Administrator may correct name and email and update faculty, program and enrollment status. Student ID and SSO identity are never editable. | "edit" | AUTH §10.3, §10.4 | **OPEN** (Q-10; GAP-AUTH-07) |
| T-07c | Search | — | No rule exists. If approved, use paginated search under APISPEC §7. | "search" | AUTH §10.4 ("defined separately"); APISPEC §7 | **OPEN** (Q-10) |
| T-07d | Archive | Candidates: BR-AUTH-25–29, 63, 64, 67, 68–70 (PR-AUTH-04) | Undefined. The candidate is account deactivation, which preserves history but blocks sign-in. | "archive keeps history" | CSV row 1.07; AUTH §5, §10.1 | **OPEN** (DEC-14, Q-09) |
| T-07e | Delete | BR-AUTH-68 | No permanent deletion. | The "D" in "CRUD" → **not provided** | AUTH §10.1; APISPEC §12 | **OUT** |
| T-07f | PR-AUTH-08, Method B (CSV/XLSX import) | BR-AUTH-97–137 | Partial success, duplicate handling, retained history, 90-day error retention. | — | AUTH §9.5–9.8; CSV row 2.03 | **OUT** (Sprint 2; GAP-AUTH-05) |
| T-07g | PR-AUTH-03, 04, 05, 06 (staff provisioning, deactivate, reactivate, roles) | BR-AUTH-25–47, 48–67 | As specified. Needed so that Housing Manager and Accommodation Staff accounts exist. | — | AUTH §4–7; CSV row 2.03 | **OPEN** (Q-05) |

## WBS 1.08: Administrator manages buildings, rooms, beds and occupancy (Fullstack, 8 SP)

Under DEC-08, "Administrator" means Housing Manager for room and room-type configuration, and Accommodation Staff for allocation and residency.

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-08a | Building and floor management | BR-RM-02 | No process exists. The minimum is that buildings and floors exist before rooms do. | "buildings" | ROOM §1.1 Preconditions; CHARTER §5.1, §6.2 | **OPEN** (Q-08) |
| T-08b | PR-RT-02 Create Room Type | BR-RT-02, 07, 10, 11, 19, 21, 25, 26 | Housing Manager only. Requires a case-insensitively unique name and a positive-integer capacity and rent. Creates a generated ID, capacity version v1, an initial rent effective on creation, and status Active. Audited. | (prerequisite of PR-RM-01, CF-08) | ROOM §2.1, §2.6 | **IN** |
| T-08c | PR-RT-03 Edit Room Type Information | BR-RT-10, 25, 28, 31 | Edit name or description while Active or Inactive. No new capacity version and no change to rent history. Audited with old and new values. | — | ROOM §2.2 | **IN** |
| T-08d | PR-RT-04 Revise Room Type Capacity | BR-RT-10, 11, 18, 19, 29, 30 | Allowed only when no room references the type and no pending reassignment targets it. Creates the next immutable version immediately. An unchanged value is a no-op. | — | ROOM §2.3 | **IN** |
| T-08e | PR-RT-05 Deactivate or Reactivate Room Type | BR-RT-10, 21–23, 34 | Deactivation is rejected while an incoming reassignment is pending, and that rejection is audited. Existing rooms and reservations are kept. Reactivation is direct. | — | ROOM §2.5 | **IN** |
| T-08f | PR-RT-01 Schedule Room Type Rent Price Change | BR-RT-01–06, 14–17, 20, 24, 32, 33 | One immutable pending change per type. The effective date is the first month after the latest already-generated obligation. | — | ROOM §2.4; BAREADME §Room and pricing conflict | **OPEN**: recommended to defer to Sprint 2 (Q-11, Q-17) |
| T-08g | PR-RM-01 Create Room | BR-RM-01–03, 38–40, 52; BR-RT-11, 19 | Housing Manager only. Requires an existing building, a floor in that building, a room number unique within the building, and an Active type on its latest version. No capacity or rent is entered. Starts Available. Audited. | "rooms" | ROOM §1.1; MATRIX §Business constraints | **IN**; depends on T-08a |
| T-08h | PR-RM-02 Update Room Information | BR-RM-03, 35, 38, 39 | Only the room number is editable here. Attempts to change building or floor, set capacity or rent, or change type are rejected. Audited. | — | ROOM §1.2 | **IN** |
| T-08i | PR-RM-03 Change Room Status | BR-RM-05, 06, 08, 09, 13, 15, 23, 38, 40, 49; BR-RM-50, 51 | Follows the ROOM §1.3 transition table. Inactive is refused while any current or future capacity-reserving assignment exists. Transitions to Available require completed blocking maintenance. | "rooms under maintenance accept no residents" → no **new** assignments; existing ones remain (BR-RM-08, 09) | ROOM §1.3 | **IN** for transitions not involving Available. **OPEN** for transitions to Available (Q-12). |
| T-08j | PR-RM-05 Schedule Room Type Reassignment | BR-RM-42–47, 53–56; BR-RT-23 | Future-effective and immutable. Validated against all overlapping reservations and protects generated obligations. | — | ROOM §1.4 | **OPEN**: recommended to defer (Q-11) |
| T-08k | Capacity invariant and lock protocol | BR-RM-01, 40, 56 | Allocated plus CheckedIn assignments never exceed the effective capacity version over any overlapping period. Every competing write path takes the agreed room-row lock. | "Capacity never exceeded" | ROOM §Definitions; ARCH §Persistence and concurrency ("Tests must demonstrate the last bed cannot be double allocated"); ARCHOV §7 | **OPEN**: designable now, but only exercisable once allocation exists (Q-15) |
| T-08l | Eligibility for new assignments | BR-RM-05, 52, 53; BR-RT-22 | A new assignment needs the room Available **and** its current type Active. | "rooms under maintenance accept no residents" | ROOM §1.3, §General business rules | **IN** as a domain rule. Exercised only by allocation (Q-15). |
| T-08m | Allocation, check-in, checkout (Accommodation Staff) | CHARTER §6.3.2–6.3.3 rules; MATRIX grants | No process specification exists. ROOM §4 lists it as unresolved. | "occupancy" | CHARTER §6.3.2, §6.3.3; MATRIX; ROOM §4; CSV row 2.05 | **OPEN** (Q-15, DEC-25) |
| T-08n | Occupancy dashboard | BR-RM-01, 40 | The metric definitions are undefined (reserved, occupied, free; as of when). | "free-bed counts match DB" | CSV row 1.08; ROOM §Definitions | **OPEN** (Q-07, Q-13) |
| T-08o | Beds | — | No BA source defines one. | "beds" | CSV row 1.08 against ROOM and CHARTER §6.2 | **OPEN** (Q-06) |
| T-08p | Room and room-type audit | BR-RM-38, BR-RT-10 | Every mutation is audited. | — | ROOM §General business rules, §2.6 | **IN** |
| T-08q | No deletion of rooms or types | BR-RM-13, BR-RT-27 | No DELETE operation. Deactivate by status instead. | — | ROOM §1.3, §2.6; APISPEC §12 | **IN**, as an explicit negative requirement |

## WBS 1.09: Test, integrate and sprint review (QA + team, 5 SP)

| ID | Process | Rules | Expected behaviour | AC (CSV → reconciled) | Source | Status |
| --- | --- | --- | --- | --- | --- | --- |
| T-09 | All IN rows | — | Unit tests for domain transitions; HTTP and security tests for contracts and permissions; PostgreSQL Testcontainers tests for constraints and concurrency. Skipped checks are reported as skipped, never as passed. | "Core flow demonstrated, blocking defects fixed" | DEV §Tests and checks | **IN** |

## Coverage summary

| Status | Rows |
| --- | --- |
| IN | T-03b, T-03c (mutations), T-04c, T-04g, T-04h, T-05, T-06a, T-06b, T-06e, T-06f, T-06h, T-07a, T-08b–T-08e, T-08g, T-08h, T-08i (partial), T-08l, T-08p, T-08q, T-09 |
| OUT | T-01, T-02, T-06c, T-06d, T-07e, T-07f |
| OPEN | T-03a, T-04a, T-04b, T-04d, T-04e, T-04f, T-06g, T-07b, T-07c, T-07d, T-07g, T-08a, T-08f, T-08i (to Available), T-08j, T-08k, T-08m, T-08n, T-08o |

Several IN rows are blocked by OPEN prerequisites:

- T-06a, T-06b and T-06h wait on Q-02, Q-03 and Q-04.
- T-07a waits on Q-02.
- T-08g waits on T-08a (Q-08).
- T-04c and T-04g wait on the diagram review.
