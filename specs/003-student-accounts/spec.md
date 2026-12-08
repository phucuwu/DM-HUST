# Feature Specification: S1-F03 Student profile viewing, corrections, search and archive

> Sprint 2 source update, 2026-12-02: The latest role decision moves profile approval to Accommodation Staff. WBS 2.03 requires reasons on account actions; approved 2.04 requires scoped profile evidence and STUDYING eligibility for applications, review and allocation. Existing visibility/history behavior below is the Sprint 1 baseline and requires explicit reconciliation, including the reviewer role shown in student history. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/s1-f03-spec` (spec directory `specs/003-student-accounts`; the registry's `spec_path` already points here)

**Created**: 2026-11-21

**Status**: Approved by the PO on 2026-11-21 (`backend/docs/reviews/sprint1/07-approval-record.md`, D-1f), revised the same day with US-S1-F03-008 to 010 from the approved processes (`08-approval-record.md`). All 51 in-scope ACs are `ready`: the 33 earlier ones (`07-approval-record.md`) and the 18 new ones (`09-approval-record.md`, D-6). AC-S1-F03-010-04 is `deferred`.

**Input**: User description: "Specify feature S1-F03, Student provisioning-compatible profile and safe self-service/admin viewing." The brief's title assumed administrator provisioning; the current sources replace it (see CF-F03-1), so this spec covers what remains of S1-F03 once accounts and profiles are created by S1-F02.

**Governing documents**: Constitution 2.0.1 (`.specify/memory/constitution.md`); design gate `backend/docs/reviews/sprint1/04-design-gate.md`; trace registry `docs/traceability/registry.json`.

This spec is the canonical owner of the US and AC wording below. BR and PR wording stays in the BA files, cited by ID only.

| Short name | Path |
| --- | --- |
| AUTH4 | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` (authorized for official use by the BA, `01-ba-decisions.md` §2.8) |
| AUTH3 | `…/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md` (history; the trace registry still cites it until a human review reference for v0.4 exists, DEC §2.8) |
| DEC | `backend/docs/reviews/sprint1/01-ba-decisions.md` |
| APPROVAL | `backend/docs/reviews/sprint1/05-approval-record.md` |
| ARCHOV | `backend/docs/ba/software-architecture-overview.md` |
| ERD1 | `backend/docs/design/erd-v1.md` (revision 3, accepted by the PO, APPROVAL item 3) |
| APISPEC | `backend/docs/conventions/api-specification.md` |
| CSV | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| F02 | `specs/002-identity-session/spec.md` (ready) |

## Source and design gate

**Discovery.** Sources were located through `backend/docs/reviews/sprint1/00-source-inventory.md`. There is no root `docs/` copy of BA material and no `docs/spec-kit-inputs/`.

**Repository state.** S1-F01 is implemented on branch `feat/s1-f01-platform-foundation` (this branch starts from it). S1-F02 is specified, planned and `ready`, but not implemented. No student module code exists.

**Required gate inputs.**

| Input | State |
| --- | --- |
| `01-diagram-audit.md` | Present |
| `02-independent-counter-review.md` | **Absent.** Role filled by `01-diagram-audit.md` §5 and §11. |
| `03-design-decisions.md` | **Absent.** Role filled by DEC. |
| Gate verdict for S1-F03 | `04-design-gate.md` §2: OPEN WITH CONDITIONS for deactivation and reactivation; the profile-edit block was lifted by APPROVAL item 12 (work from the Auth §10.4 table, now AUTH4 §10.5) |
| P0/P1 findings on this area | None open. FND-37 and FND-38 were closed by the PO (APPROVAL item 3). FND-28 and FND-29 concern housing (S1-F04). |

**Absent source, recorded as a real gap.** There is **no Student Profile Management process specification** (00-source-inventory §3.1; AUTH4 GAP-AUTH-07; BR-AUTH-147–149, 151–153 and 162–174 have no text, BQ-21). This spec does not invent one. Only behavior that AUTH4 §10.5, DEC §4.3 and the approval record establish is specified; everything else is OPEN and denied by default (US-S1-F03-007).

**Scope boundary with S1-F02 and Sprint 2 (no duplicates).**

| Behavior | Owner |
| --- | --- |
| Registration, email uniqueness at registration (BR-AUTH-143–146) | AC-S1-F02-010-01, 010-02 |
| Profile submission, Student-ID uniqueness (BR-AUTH-142), field validation | AC-S1-F02-013-02, 013-03, 013-04 |
| Pre-approval restriction; Housing Manager review | AC-S1-F02-013-01, 013-05 to 013-07, 013-09, 013-11 |
| Student edits after approval (phone only); approved Student ID immutable for the student | AC-S1-F02-013-08 |
| Linked Google identity uniqueness and immutability | AC-S1-F02-002-06, 006-06, 014-02 (Sprint 2) |
| Own room details when an assignment exists | AC-S1-F05-002-04 (deferred, Sprint 2) |
| WBS 2.03 "admin CRUD/import" | Import dropped (BQ-34); staff CRUD is PR-AUTH-03, Sprint 2 |
| **This feature** | Viewing by role, administrator corrections, search, archive (deactivation) and reactivation of student accounts, the student home's profile and room state |

**Conflicts between the brief and the current sources (recorded, not applied).**

| ID | Brief says | Current source | Handling |
| --- | --- | --- | --- |
| CF-F03-1 | Student creation is a System Administrator operation (PR-AUTH-08), not public registration | AUTH4 §9: "PR-AUTH-08 (administrator provisioning and bulk import of students) is retired."; owner decision BQ-25, BA decisions BQ-26, BQ-29e, BQ-34 | Follows AUTH4, **confirmed by the owner (D-3 A, 2026-11-21)**. Student accounts come only from self-registration (S1-F02). US-S1-F03-001 stays `superseded`. |
| CF-F03-2 | Reject duplicate provider identities at student creation | AUTH4 §12: Google linking is Sprint 2 and optional; no identity exists at creation | Owned by S1-F02 (deferred ACs above) |
| CF-F03-3 | Auth 10.4: administrator enters the phone "at provisioning only" | AUTH4 §10.5: System Administrator phone "View only"; there is no provisioning step | Follows AUTH4 (AC-S1-F03-002-09) |
| CF-F03-4 | Student may "view identity" | AUTH4 §10.5: linked Google identity view only; nothing to show until Sprint 2 | Field shown as absent in Sprint 1 |

### ERD challenge: STUDENT to USER_ACCOUNT

Diagrams and notes: D-03 (`ERD_account_management.png`; N-/E- IDs from the S1-F02 spec), D-05 (`erd_dormitory_hust.png`), ARCHOV §3 representative mapping, ERD1 revision 3 §2, §4, §7, §11. Conceptual notation does not fix physical ownership: ERD1 §2 assigns `student` to the student module and `user_account` to identity, so a profile correction that touches the email crosses module boundaries through `identity`'s published API (Constitution IV).

| # | Topic | Diagram evidence | Counterexample | ERD1 revision 3 | Verdict |
| --- | --- | --- | --- | --- | --- |
| 1 | One-to-one account association | D-03 E-09 USER_ACCOUNT → STUDENT one to zero-or-one, N-08 `account_id` FK+UK; D-05 "has_acc" 1:1 | D-03 N-08 keyed by `student_id`: a Student-ID correction (BR-AUTH-160) would cascade through every reference | `student` PK = `account_id` (A-1, confirmed BQ-22a) | **Pass.** The association is structural; the profile can never move to another account. |
| 2 | Student vs Staff | D-03 E-09 carries no classification guard (FND-09) | A Staff account receives a student row and appears in student search | Composite FK with `classification = 'STUDENT'` | **D-03 fails; ERD1 passes.** AC-S1-F03-003-07. |
| 3 | Stable university Student ID | D-03 N-08 `student_id` PK; ARCHOV §3 "PK = university-issued `student_id`" | Under AUTH4 the student types the ID; while PENDING it may change, and two pending profiles could race for one ID | Partial unique index where PENDING or APPROVED; immutable once APPROVED (BR-AUTH-142, 158, 159 as reworded in AUTH4 §14.2) | **Pass with rewording.** The ID is stable only from approval. AC-S1-F03-002-04, 004-07. |
| 4 | Identity immutability | D-03 N-01 `sso_subject` (no UK, FND-06) | — | `account_identity` is Sprint 2 | **Out of Sprint 1.** CF-F03-4. |
| 5 | Read and update permissions | Not expressible in any diagram | A diagram reader assumes "student" data is uniformly readable by staff | — | **Text only:** AUTH4 §10.5, DEC §4.2–4.3, BQ-04. Field matrix below. |
| 6 | Status and archival | D-03 N-01 `status`, `deactivated_at`; D-05 ACCOUNT `status`; no archive concept anywhere | "Archive" implemented as a DELETE, or as a profile state, would lose history or desynchronize the account | `user_account.is_active` (account) and `student.profile_status` (approval) are separate; no delete (BR-AUTH-68) | **Pass:** archive = account deactivation (Q-09). AC-S1-F03-004-01, 004-07. |
| 7 | Case-insensitive email uniqueness | D-03 N-01 `university_email` UK, case unspecified (FND-07) | An administrator corrects A's email to `B@X.com` while B holds `b@x.com` | Unique index on `lower(login_email)` over all rows | **ERD1 passes; the correction path must map the conflict.** AC-S1-F03-002-06, 002-07. |
| 8 | CSV/XLSX import dependency | D-03 N-09 STUDENT_IMPORT_BATCH, N-10 STUDENT_IMPORT_ERROR | — | Not in ERD1 | **No dependency:** import removed (BQ-34; AUTH4 §14.1 retires BR-AUTH-95, 97–137) |
| 9 | Personal data beyond Auth | D-05 STUDENT `gender`, `dob`, `address` | Collecting `dob` and `address` with no rule or purpose | `gender` kept (BQ-09); `dob`, `address` excluded (DEC §4.3) | **Pass.** |
| 10 | Academic year vs status | D-03 N-08 `enrollment_year` | — | `enrollment_status` (A-4, confirmed) | **D-03 obsolete** (FND-13) |
| 11 | Profile history | No history entity in D-03 | Corrections overwrite name or email with no trace | `audit_event` old and new values (ERD1 §6) | **Pass** (AC-S1-F03-002-03) |

**Gate ID.** Registered in `04-design-gate.md` (S1-F03 row; decision SD-07 below).

### Field-level authorization matrix

"Approved" means an AUTH4 rule or table, an owner or BA decision, or the approval record. Cells marked "proposal" were the team's defaults; **the whole matrix was approved by the PO (D-1a, 2026-11-21)**. Everything not listed is **denied**.

| Field | Student, own, after approval | Student, own, before approval | System Administrator | Housing Manager | Accommodation Staff | Finance / Maintenance | Source |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Student ID | View | View, edit, submit | View; never edit | View | View | View | AUTH4 §10.5; BR-AUTH-158, 159; BQ-04 |
| Full name | View | View, edit, submit | View, **correct** | View | View | View | AUTH4 §10.5; BQ-04 |
| Email (login) | View | View | View, **correct** | View | View | View | AUTH4 §10.5; BQ-04 |
| Phone | View, **update** | View, edit | View | View | View | — | AUTH4 §10.5 |
| Faculty, academic program, enrollment status | View | View, edit | View, **update** | View | View | — | AUTH4 §10.5 |
| Gender | View | View, edit | View, **update** | View | View | — | DEC §4.3 (BA-delegated), BQ-09 |
| Profile state, rejection reason | View | View | View | View | — (proposal) | — | AUTH4 §10.2 (HM review); proposal for others |
| Reviewer, review time | — | — | View | View | — (proposal) | — | Proposal |
| Account status (Active/Inactive) | — | — | View | View | View | — (proposal) | BR-AUTH-71; DEC §4.3 search filter |
| Linked Google identity | View (Sprint 2) | View (Sprint 2) | View (Sprint 2) | — | — | — | AUTH4 §10.5 |
| Own room | View own state (US-S1-F03-006) | — | — | — | — | — | CSV 1.06; F05 |

Visibility by profile state (approved, D-1e): Accommodation Staff, Finance and Maintenance see only APPROVED profiles; Housing Manager and System Administrator see every state.

### Security decision SD-07 (approved)

| ID | Decision | Content | Status |
| --- | --- | --- | --- |
| SD-07 | S1-F03 API contract: routes, DTO names, error codes (as SD-06 did for S1-F02) | Routes and error codes below | **Approved by the PO (D-2 A, 2026-11-21).** The frontend lead fixes the field names when the OpenAPI file is sent with the plan. |

**Current routes.** [The student API contract](contracts/student-api.yaml) carries the field names accepted in `10-approval-record.md` K-4. The 26 November resource-path update moved profile correction to `PATCH /api/students/{accountId}`, account deactivation and reactivation to `POST /api/accounts/{accountId}/deactivate` and `/reactivate`, and staff correction-request operations to `/api/correction-requests`. The contract also lists student self-service and staff directory reads.

**Error choice (403 vs 404).** Role checks run **before** any lookup: a caller without the operation permission gets 403 whether the target exists or not, so 403 reveals nothing. A caller with the permission gets 404 for an unknown account, a Staff account, or a profile outside its visible states, so 404 does not separate "does not exist" from "not visible to you" (Constitution VI existence hiding).

## User Scenarios & Testing *(mandatory)*

Personas: **Student**; **System Administrator**; **Housing Manager**; **Accommodation Staff**; **Finance Staff**; **Maintenance Staff**.

### US-S1-F03-002 - View and correct a student profile (Priority: P1)

A student sees their own profile and nothing of anyone else's. A System Administrator corrects the fields AUTH4 lets them correct, and every correction is kept in the audit trail.

**Why this priority**: WBS 1.07 ("Administrator manages student profiles") and WBS 1.06 ("SV sees own profile"). Sources: AUTH4 §10.5; BR-AUTH-04, 142–146, 154, 155, 158, 159; DEC §4.3; APPROVAL item 12.

**Independent Test**: Two approved students A and B and a System Administrator. A reads own profile; A tries every way to reach B's; the administrator corrects A's fields; check stored data and audit rows after each success and failure.

**Acceptance Scenarios**:

##### AC-S1-F03-002-01 (security · BR)

**Given** approved students A and B, **When** A reads their own profile, **Then** A receives A's fields as the matrix allows. **And** no operation available to a Student takes another student's identifier: A calling the staff profile operation with B's id, A's own id or an unknown id receives the same 403, issued before any lookup, and no data of B. (BR-AUTH-04; ARCHOV §4 "Student profile access must compare the requested student record with the authenticated account-to-student association")

##### AC-S1-F03-002-02 (superseded)

Student updates own phone; other fields rejected. *Superseded by AC-S1-F02-013-08*, which states the same behavior and is `ready`.

##### AC-S1-F03-002-03 (positive · DECISION)

**Given** an APPROVED profile, **When** a System Administrator corrects the full name or email, or updates the faculty, academic program or enrollment status, **Then**:

- the change is saved;
- the Student ID and profile state are unchanged;
- one audit event records the actor, time, target, and old and new values.

(AUTH4 §10.5; APPROVAL item 12)

##### AC-S1-F03-002-04 (negative · BR)

**Given** an APPROVED profile, **When** a System Administrator's correction includes a different Student ID (or, from Sprint 2, a linked Google identity), **Then** the whole request is rejected with an error naming the field, and nothing is persisted, including the other fields of the same request. (BR-AUTH-158, 159, 154, 155)

##### AC-S1-F03-002-05 (positive · DECISION)

**Given** an APPROVED profile, **When** a System Administrator updates the gender to an allowed value (A-4), **Then** it is saved and audited; a value outside the list is rejected. (DEC §4.3; BQ-09; BQ-22d)

##### AC-S1-F03-002-06 (negative · BR)

**Given** account B with email `b@x.com`, Active or Inactive, **When** a System Administrator corrects A's email to ` B@X.com `, **Then** the correction is rejected as an email already in use, and neither account changes. (BR-AUTH-143, 144, 146)

##### AC-S1-F03-002-07 (concurrency · BR)

**Given** accounts A and B, **When** two System Administrators concurrently correct A to `new@x.com` and B to `NEW@x.com`, **Then** exactly one succeeds, the other is rejected as an email already in use, and only one account holds the email. (BR-AUTH-143, 146; ERD1 §7 `lower(login_email)` index)

##### AC-S1-F03-002-08 (negative · DECISION)

**Given** a profile that is not submitted, PENDING or REJECTED, **When** a System Administrator tries to correct it, **Then** the request is rejected as a state conflict and nothing changes. Before approval the student owns the content and the Housing Manager decides (AUTH4 §10.2). *Approved: D-1b.*

##### AC-S1-F03-002-09 (negative · DECISION)

**Given** an APPROVED profile, **When** a System Administrator's correction includes a phone number, **Then** the request is rejected and nothing changes. (AUTH4 §10.5 "Phone number | May update own | View only"; CF-F03-3)

##### AC-S1-F03-002-10 (concurrency · DECISION)

**Given** an APPROVED profile at version V, **When** the student updates the phone and a System Administrator submits a correction, both based on version V, **Then** the first to commit is saved, the second is rejected as stale, and no change is lost silently. (DEC §4.10 versioning; ERD1 §11)

##### AC-S1-F03-002-11 (positive · DECISION)

**Given** a System Administrator corrected an account's email, **When** the student next signs in, **Then** the new email works, the old one is treated as unknown, the password is unchanged, and existing sessions are not revoked (*approved: D-1c*). This is the email step of the AUTH4 BR-AUTH-206 recovery procedure. (AUTH4 §9.4 BR-AUTH-206)

---

### US-S1-F03-005 - Staff view a student's profile by role (Priority: P1)

Staff who need a student's details for their work see exactly the fields their role allows, and nothing about students they may not see.

**Why this priority**: Accommodation work in Sprint 2 depends on it; Finance and Maintenance must not receive full profiles. Sources: AUTH4 §10.5 "Additional viewing permissions"; DEC §4.2, §4.3; BQ-04; BR-AUTH-71.

**Independent Test**: One approved, one pending and one Inactive student; one account per staff role; read each profile with each role and compare the returned field set with the matrix.

**Acceptance Scenarios**:

##### AC-S1-F03-005-01 (positive · DECISION)

**Given** an APPROVED student, **When** a Housing Manager or an Accommodation Staff member reads the profile, **Then** every matrix field for that role is returned, including the account status. (AUTH4 §10.5 "Housing Managers and Accommodation Staff may view student profiles for authorized accommodation operations"; DEC §4.3)

##### AC-S1-F03-005-02 (security · DECISION)

**Given** an APPROVED student, **When** a Finance Staff or Maintenance Staff member reads the profile, **Then** the response contains only Student ID, full name and email; other fields are absent, not masked. (BQ-04; AUTH4 §10.5 "Finance and Maintenance roles do not receive unrestricted access to complete student profiles.")

##### AC-S1-F03-005-03 (positive · BR)

**Given** a student account, Active or Inactive, in any profile state, **When** a System Administrator reads it, **Then** the full profile, profile state and account status are returned. (BR-AUTH-71; AUTH4 §10.5 "System Administrators may view profiles for account administration.")

##### AC-S1-F03-005-04 (security · BR)

**Given** any Student-classified account, **When** it calls the staff profile operation, **Then** 403, before any lookup, for any target id. (BR-AUTH-04)

##### AC-S1-F03-005-05 (negative · DECISION)

**Given** a staff role allowed to read profiles, **When** the target id is unknown, or belongs to a Staff account, **Then** 404 with the same body in both cases. (Constitution VI existence hiding; APISPEC §5)

##### AC-S1-F03-005-06 (security · DECISION)

**Given** a PENDING, REJECTED or not-submitted profile, **When** an Accommodation Staff, Finance Staff or Maintenance Staff member reads it, **Then** 404, as for an unknown id. Housing Managers and System Administrators can read it. *Approved: D-1e.*

---

### US-S1-F03-003 - Search students (Priority: P2)

Staff find students quickly by the fields their role may see, and never learn more through the search than through a profile read.

**Why this priority**: WBS 1.07 ("search"). Sources: DEC Q-10, BQ-04, §4.3; APISPEC §7; BR-AUTH-71.

**Independent Test**: A fixture of students with accented names, several faculties, one Inactive and one pending; run combined filters per role.

**Acceptance Scenarios**:

##### AC-S1-F03-003-01 (positive · DECISION)

**Given** students exist, **When** a staff user filters by several fields, **Then** different fields combine with AND, several values of one field combine with OR, results are paginated, and Inactive (archived) students appear only with an explicit account-status filter. (DEC Q-10, §4.3; BR-AUTH-71)

##### AC-S1-F03-003-02 (security · DECISION)

**Given** a Finance Staff or Maintenance Staff user, **When** they search students, **Then** each result contains only Student ID, full name and email. (BQ-04)

##### AC-S1-F03-003-03 (security · DECISION)

**Given** a Student-classified account, **When** it calls the student search, **Then** 403. (DEC Q-10 "Miễn là ko phải sinh viên thì được tìm kiếm")

##### AC-S1-F03-003-04 (positive · DECISION)

**Given** a student named "Nguyễn Văn Đức", **When** a staff user searches for "nguyen van duc", **Then** that student is found. (DEC §4.3 "case- and accent-insensitive")

##### AC-S1-F03-003-05 (boundary · DECISION)

**Given** filters that match no student, **When** a staff user searches, **Then** the response is a successful page with no items and a total of 0, never 404. (APISPEC §7; APPROVAL item 8b)

##### AC-S1-F03-003-06 (security · DECISION)

**Given** a Finance Staff or Maintenance Staff user, **When** they filter by a field they cannot see (phone, faculty, academic program, enrollment status, gender or account status), **Then** the request is rejected with 403 and returns no results, so filters cannot be used to infer hidden values. (BQ-04; Constitution VI)

##### AC-S1-F03-003-07 (negative · DECISION)

**Given** Staff accounts and students without a submitted profile, **When** any staff user searches, **Then** only Student accounts with a submitted profile are returned, in the states the role may see (US-S1-F03-005). (ERD1 §7 composite FK; AUTH4 §1.4)

---

### US-S1-F03-004 - Archive (deactivate) and reactivate a student account (Priority: P2)

A System Administrator archives a student who leaves, which simply deactivates the account, and can reactivate it later. Nothing is deleted.

**Why this priority**: WBS 1.07 ("archive keeps history"). "Archive" is PR-AUTH-04 deactivation (Q-09) and reactivation is PR-AUTH-05 (BQ-08). Sources: AUTH4 §5, §6, §13.1; BR-AUTH-25–29, 36–40, 68–70, 142, 144.

**Independent Test**: Archive an approved student with an open session; check the session, sign-in, profile, Student ID reservation and email reservation; reactivate and check again.

**Acceptance Scenarios**:

##### AC-S1-F03-004-01 (positive · BR)

**Given** an Active student with an open session, **When** a System Administrator archives (deactivates) the account, **Then** it becomes Inactive, the very next API call on that session returns 401, sign-in is refused, history and roles are kept, any linked Google account is unaffected, and the action is audited. (BR-AUTH-25–29, 69, 70; DEC Q-09) *BR-AUTH-29 is not applicable in Sprint 1, because no Google account can be linked yet; it is re-added in Sprint 2 (`11-approval-record.md` R-2).*

##### AC-S1-F03-004-02 (negative · BR)

**Given** an already Inactive account, **When** it is deactivated again, **Then** the administrator is informed and nothing changes. (BR-AUTH-25; AUTH4 §5 "Already Inactive")

##### AC-S1-F03-004-03 (positive · BR)

**Given** an Inactive student, **When** a System Administrator reactivates it, **Then** it becomes Active with its roles, profile, profile state and history preserved, no session is created, and the action is audited. (BR-AUTH-36–40; DEC BQ-08)

##### AC-S1-F03-004-04 (security · BR)

**Given** a signed-in account that is not a System Administrator, **When** it deactivates or reactivates an account, **Then** 403. (BR-AUTH-25, 36)

##### AC-S1-F03-004-05 (superseded)

Two administrators deactivating each other. *Superseded by AC-S1-F02-008-02* (BQ-24 A).

##### AC-S1-F03-004-06 (negative · BR)

**Given** the API, **When** it is inspected, **Then** no operation permanently deletes an account or a student profile; archive has no DELETE form. (BR-AUTH-68)

##### AC-S1-F03-004-07 (positive · BR)

**Given** an archived student with an APPROVED profile, **When** another person registers with the same email, or another student submits the same Student ID, **Then** both are rejected: the archived account keeps its email and Student ID reserved, and its profile fields and state are unchanged. (BR-AUTH-28, 70, 142, 144)

##### AC-S1-F03-004-08 (negative · DECISION)

**Given** an archived student whose profile is PENDING, **When** a Housing Manager opens the review list, **Then** that profile is not listed, and it reappears unchanged after reactivation. *Approved: D-1d.* (AUTH4 §10.2)

---

### US-S1-F03-006 - Student home: own profile and room state (Priority: P2)

An approved student's home shows their own profile summary and their room situation, which in Sprint 1 is always "no room assigned yet".

**Why this priority**: WBS 1.06 ("SV sees own profile and room"). Allocation is Sprint 2 (Q-15), so the room part must be an honest empty state. Sources: CSV `2,1.06,`; DEC Q-15; ERD1 §8; AC-S1-F05-002-04 (deferred).

**Independent Test**: An approved student with no assignment; a second student with a fixture assignment; call the home with and without injected identifiers.

**Acceptance Scenarios**:

##### AC-S1-F03-006-01 (positive · DECISION)

**Given** an approved student with no ALLOCATED or CHECKED_IN assignment covering today (business calendar), **When** they open their home, **Then** it shows their own profile summary and a room state of "unassigned", documented as such; no room, building or rent is invented. (CSV 1.06; DEC Q-15; ERD1 §8 "Reserved today")

##### AC-S1-F03-006-02 (security · BR)

**Given** student B has a fixture assignment, **When** student A opens the home, including with B's account id or Student ID added as a path or query parameter, **Then** A's home is unchanged: no field of B and no room of B appears, and an unexpected parameter is rejected or ignored without effect. (BR-AUTH-04; ARCHOV §4)

---

### US-S1-F03-008 - Student correction request (Priority: P2)

An approved student who finds a wrong value in a field only an administrator may change asks for a correction, with a reason. A System Administrator accepts or refuses it, and the student sees the outcome.

**Why this priority**: Approved by the PO for Sprint 1 (DEC §2.10, P-1 A, P-4 B). It fills part of GAP-AUTH-07 without assigning text to BR-AUTH-147–174. Sources: DEC §4.11 P-1; `08-approval-record.md` P-1; AUTH4 §10.5; BR-AUTH-160.

**Independent Test**: An approved student submits a request for name and email; a second submission is refused; an administrator rejects, the student resubmits, an administrator approves; one approval fails on a taken email.

**Acceptance Scenarios**:

##### AC-S1-F03-008-01 (positive · DECISION)

**Given** a student with an APPROVED profile and no open request, **When** they submit a request naming one or more of full name, email, faculty, academic program, enrollment status and gender, a proposed value for each, and a reason, **Then** an Open request is stored and audited, and the profile itself is unchanged.

##### AC-S1-F03-008-02 (negative · BR)

**Given** an approved student, **When** a request names the Student ID or the phone number, names no field, has no reason, or proposes a value that breaks the field's rules (length A-5, allowed values A-4, email format), **Then** it is rejected, each problem is identified, and nothing is stored. The Student ID is corrected only by exceptional handling outside normal workflows. (BR-AUTH-160; DEC §4.11 P-1)

##### AC-S1-F03-008-03 (concurrency · DECISION)

**Given** a student with no open request, **When** two requests are submitted at the same moment, **Then** exactly one is stored as Open and the other is rejected; **and Given** an Open request exists, **When** the student submits another, **Then** it is rejected. (DEC §4.11 P-1 "At most one open request per student")

##### AC-S1-F03-008-04 (security · DECISION)

**Given** a student whose profile is not submitted, PENDING or REJECTED, **When** they submit a correction request, **Then** 403; before approval the student edits the profile directly. (AUTH4 §10.4 BR-AUTH-195)

##### AC-S1-F03-008-05 (positive · DECISION)

**Given** Open requests from several students, **When** a System Administrator opens the request list, **Then** the Open requests are listed oldest first and paginated; any other role gets 403. (DEC §4.11 P-1 step 3)

##### AC-S1-F03-008-06 (positive · DECISION)

**Given** an Open request, **When** a System Administrator approves it, **Then** the proposed values are applied through the administrator correction rules (AC-S1-F03-002-03, 002-05), the request becomes Approved, both the request decision and the profile change are audited, and the student sees the new state. (DEC §4.11 P-1 step 4)

##### AC-S1-F03-008-07 (negative · BR)

**Given** an Open request proposing an email that another account now uses, **When** a System Administrator approves it, **Then** no value of the request is applied, the request stays Open, and the administrator sees why. (BR-AUTH-143, 144, 146; DEC §4.11 P-1 step 4)

##### AC-S1-F03-008-08 (negative · DECISION)

**Given** an Open request, **When** a System Administrator rejects it without a reason, **Then** the rejection is refused; **When** with a reason, **Then** the request becomes Rejected, the student sees the reason, and the student may submit a new request. (DEC §4.11 P-1 step 3, 5)

##### AC-S1-F03-008-09 (security · BR)

**Given** students A and B with requests, **When** A views requests, **Then** A sees only A's requests and no operation available to A takes another student's request identifier; **and** a staff role other than System Administrator that tries to decide a request gets 403. (BR-AUTH-04)

##### AC-S1-F03-008-10 (concurrency · DECISION)

**Given** an Open request, **When** two System Administrators decide it at the same moment, **Then** exactly one decision takes effect and the other is refused as a state conflict.

---

### US-S1-F03-009 - Own change history (Priority: P2)

A student sees what changed in their profile, when, and by which role, without ever learning which staff member made the change.

**Why this priority**: Approved for Sprint 1 (DEC §2.10, P-2 A). Sources: DEC §4.11 P-2; `08-approval-record.md` P-2.

**Independent Test**: Submit, reject, resubmit and approve a profile, correct it as an administrator, update the phone, and file a correction request; read the history and compare it with the audit trail.

**Acceptance Scenarios**:

##### AC-S1-F03-009-01 (positive · DECISION)

**Given** a student whose profile has been submitted, reviewed, corrected and updated, **When** they open their change history, **Then** they see, newest first, every submission, approval or rejection (with its reason), administrator correction, own phone update, correction request and request decision, each with time, field, old and new value, and the role of the person who made it at that time. (DEC §4.11 P-2)

##### AC-S1-F03-009-02 (security · DECISION)

**Given** changes made by staff, **When** the student reads the history, **Then** no staff name, email or account identifier appears; only the role (Student, Housing Manager, System Administrator). (DEC §4.11 P-2 "by role only")

##### AC-S1-F03-009-03 (negative · DECISION)

**Given** the account has failed sign-ins, a lockout, a password change or reset, or session revocations, **When** the student reads the history, **Then** none of these appears. (DEC §4.11 P-2 "credentials and security events are not shown")

##### AC-S1-F03-009-04 (security · BR)

**Given** students A and B, **When** A reads the history, including with B's identifier added as a parameter, **Then** only A's entries appear. (BR-AUTH-04)

##### AC-S1-F03-009-05 (boundary · DECISION)

**Given** a registered student who has not submitted a profile, **When** they open the history, **Then** it is empty, not an error. Students in any profile state may read their own history, as part of viewing their own profile (AUTH4 BR-AUTH-195).

---

### US-S1-F03-010 - Notice of administrator changes (Priority: P3)

A student notices when an administrator has changed their profile.

**Why this priority**: Approved (DEC §2.10, P-3 A). Sprint 1 uses a home notice; real notifications wait for WBS 2.08.

**Acceptance Scenarios**:

##### AC-S1-F03-010-01 (positive · DECISION)

**Given** a System Administrator changed the student's profile (directly or by approving a correction request), **When** the student opens the home, **Then** it shows "Your profile was changed by an administrator on <date>" with the date of the latest such change. (DEC §4.11 P-3)

##### AC-S1-F03-010-02 (positive · DECISION)

**Given** the notice is shown, **When** the student opens their change history, **Then** the notice no longer appears, until a later administrator change. (DEC §4.11 P-3)

##### AC-S1-F03-010-03 (negative · DECISION)

**Given** only the student's own edits and the Housing Manager's approval or rejection, **When** the student opens the home, **Then** no administrator-change notice appears.

##### AC-S1-F03-010-04 (deferred)

**Given** an administrator change, **When** it is saved, **Then** the student receives an in-app notification, and an email once an email service exists. *Deferred:* Sprint 2 (WBS 2.08; DEC §2.10 P-3).

---

### US-S1-F03-007 - Agreed contract and the superseded pending item (Priority: P3)

Holds the contract AC and the item that was pending until the profile processes were approved.

**Acceptance Scenarios**:

##### AC-S1-F03-007-01 (security · DECISION)

**Given** the S1-F03 operations, **When** the frontend integrates them, **Then** their routes and error codes are those approved under SD-07, and their field names are those the frontend lead accepts in the plan's OpenAPI file.

##### AC-S1-F03-007-02 (superseded)

**Given** a student who wants a correction of a field they cannot edit, or wants to see the history of changes to their profile, **When** they ask DMS, **Then** the expected behavior is undefined: no Student Profile Management process exists and BR-AUTH-147–149, 151–153 and 162–174 have no text (BQ-21). *Superseded* by US-S1-F03-008 to 010: the PO approved the team's process proposal (DEC §2.10, `08-approval-record.md`).

---

### US-S1-F03-001 - Provision a student account manually (superseded)

Superseded by self-registration and profile approval (S1-F02 US-S1-F02-010 and 013; AUTH4 §9, §10; BQ-26, BQ-29e). Its ACs are kept as history:

##### AC-S1-F03-001-01 (superseded)

Superseded by AC-S1-F02-010-01 and AC-S1-F02-013-02.

##### AC-S1-F03-001-02 (superseded)

Superseded by AC-S1-F02-010-05 and AC-S1-F02-013-04.

##### AC-S1-F03-001-03 (superseded)

Superseded by AC-S1-F02-013-03.

##### AC-S1-F03-001-04 (superseded)

Superseded by AC-S1-F02-010-02.

##### AC-S1-F03-001-05 (superseded)

Superseded by AC-S1-F02-010-01.

##### AC-S1-F03-001-06 (superseded)

Superseded by AC-S1-F02-013-04.

##### AC-S1-F03-001-07 (superseded)

Superseded by AC-S1-F02-010-01.

---

### Edge Cases

- **Email correction to the student's own email in another case** (`A@x.com` → `a@x.com`): allowed, it is the same account; uniqueness ignores the account itself.
- **Correction payload with no change**: saved as a no-op without an audit event, or rejected; the plan chooses, and the test asserts no spurious audit row.
- **Archive while the Housing Manager is reviewing**: the stale-version rule (AC-S1-F02-013-09) and AC-S1-F03-004-08 apply.
- **Search page beyond the last**: empty page, correct totals.
- **Reactivated account whose email was corrected while Inactive**: signs in with the corrected email.
- **Accent-insensitive search with "Đ"**: "đ" folds to "d" (AC-S1-F03-003-04).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A student MUST be able to read only their own profile; no Student operation may address another student. *(AC-S1-F03-002-01, 006-02)*
- **FR-002**: A System Administrator MUST be able to correct full name and email and update faculty, academic program, enrollment status and gender of an APPROVED profile, and nothing else; every correction MUST be audited with old and new values. *(AC-S1-F03-002-03 to 002-05, 002-08, 002-09)*
- **FR-003**: An email correction MUST respect case-insensitive uniqueness across all accounts, including under concurrency. *(AC-S1-F03-002-06, 002-07, 002-11)*
- **FR-004**: Concurrent edits of one profile MUST NOT lose a change silently. *(AC-S1-F03-002-10)*
- **FR-005**: Staff profile reads MUST return exactly the fields of the matrix for the role, check the role before the lookup, and hide unknown or invisible records behind one 404. *(AC-S1-F03-005-01 to 005-06)*
- **FR-006**: Search MUST support combined filters, accent-insensitive names and pagination, return only student profiles visible to the role, and never accept a filter on a field the role cannot see. *(AC-S1-F03-003-01 to 003-07)*
- **FR-007**: Archive MUST be account deactivation; reactivation MUST restore access; nothing is deleted and reservations of email and Student ID survive. *(AC-S1-F03-004-01 to 004-04, 004-06 to 004-08)*
- **FR-008**: The student home MUST show the own profile and an honest room state ("unassigned" in Sprint 1). *(AC-S1-F03-006-01, 006-02)*
- **FR-009**: Operations without an approved contract (SD-07) MUST NOT be built. *(AC-S1-F03-007-01)*
- **FR-010**: An approved student MUST be able to request corrections of administrator-only fields; a System Administrator MUST decide each request with the same checks as a direct correction, and only one request per student may be open. *(AC-S1-F03-008-01 to 008-10)*
- **FR-011**: A student MUST be able to read the history of their own profile, with the actor's role only and without security events. *(AC-S1-F03-009-01 to 009-05)*
- **FR-012**: The student home MUST show a notice of administrator changes until the student opens the history. *(AC-S1-F03-010-01 to 010-04)*

### Key Entities

- **Student profile** (`student`, owned by the student module): Student ID, full name, optional phone, faculty, academic program, enrollment status, gender, profile state, reviewer data. One per Student account (PK = account).
- **Account** (`user_account`, owned by identity): login email, classification, Active or Inactive state. Read here; email corrected through identity's published API.
- **Audit event** (`audit_event`, platform): the history of corrections, archive and reactivation.
- **Room assignment** (`room_assignment`, read-only in Sprint 1): source of the home's room state.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: **0** responses to a Student ever contain another student's data, across every cross-student scenario.
- **SC-002**: For every staff role, the fields returned by profile reads and search match the matrix in **100%** of checks.
- **SC-003**: **0** successful requests change an approved Student ID or a phone through the administrator path; every rejected request leaves stored data **byte-for-byte unchanged**.
- **SC-004**: In at least 50 repeated runs of the concurrent email correction, exactly one account holds the email **every time**.
- **SC-005**: A staff user finds a student by an accent-free partial name in **under 5 seconds** of interaction.
- **SC-006**: **0** archive operations remove a record; after reactivation **100%** of profile fields are as before.

## Assumptions

- AUTH4 is authoritative. The trace registry keeps citing AUTH3 rule rows whose meaning is unchanged until a human review reference for AUTH4 exists (DEC §2.8); BR-AUTH-142, 158 and 159 follow AUTH4's rewording ("after the profile is approved").
- The S1-F02 profile model (states, versioning, Housing Manager review) is the base; S1-F03 adds no new state.
- Gender handling follows DEC §4.3 (BA-delegated design), because AUTH4 §10.5 does not list gender.
- Room state uses the S1-F01 business calendar.
- The team's proposals (002-08, 002-11, 004-08, 005-06, matrix "proposal" cells) were approved by the PO (D-1b to D-1e).

## Non-goals

- Creating student accounts or profiles (S1-F02); bulk import (removed).
- Staff account management, role changes (Sprint 2).
- In-app and email notifications of profile changes (Sprint 2, AC-S1-F03-010-04).
- Showing room details when an assignment exists (AC-S1-F05-002-04, Sprint 2).
- Linked Google identity display (Sprint 2).

## Dependencies

- S1-F01 (implemented): envelope, pagination, security baseline, audit, business calendar, ArchUnit rules.
- S1-F02 (ready): accounts, sessions, profile states, Housing Manager review, deactivation-related session revocation and last-administrator protection.
- Decisions: all answered (D-1 to D-6, SD-07).
- Schema: P-1 needs a correction-request table, P-2 the actor's role at the time of each audited profile change, P-3 a per-student "history last opened" time. ERD v1 must be revised and re-checked (G6) before their changesets.

## Owner decisions

All answered on 2026-11-21 (`07-approval-record.md`, summarized in DEC §2.9):

| # | Decision | Answer |
| --- | --- | --- |
| D-1 | Approve the US and AC wording and the proposals | **Approved by the PO** (D-1a to D-1f) |
| D-2 | SD-07 contract | **Approved by the PO** (A); field names with the frontend lead at plan time |
| D-3 | No administrator student creation | **Confirmed** (A) |
| D-4 | Student Profile Management processes | **Approved** (P-1 to P-3 A; P-4 B: P-1 also in Sprint 1). DEC §2.10, `08-approval-record.md`. |
| D-6 | Approve the wording of the new ACs AC-S1-F03-008-01 to 010-03 | **Approved by the PO** (D-6a to D-6e A; `09-approval-record.md`) |
| D-5 | Supersede AC-S1-F03-002-02 by AC-S1-F02-013-08 | **Confirmed** (A) |

## Traceability

**Registry.** `docs/traceability/registry.json` holds every US and AC above with the statuses shown. Superseded ACs carry `superseded_by`. Code, test, database and delivery links are empty because no student module exists.

**Source map:**

| Story | WBS | Rules and processes | Other sources | Basis |
| --- | --- | --- | --- | --- |
| US-S1-F03-002 | 1.07, 1.06 | BR-AUTH-04, 142–146, 154, 155, 158, 159, 206 | AUTH4 §10.5; DEC §4.3; APPROVAL item 12 | BR, DECISION |
| US-S1-F03-003 | 1.07 | BR-AUTH-71 | DEC Q-10, BQ-04, §4.3; APISPEC §7 | DECISION |
| US-S1-F03-004 | 1.07 | PR-AUTH-04, 05; BR-AUTH-25–29, 36–40, 68–70, 142, 144 | DEC Q-09, BQ-08 | BR |
| US-S1-F03-005 | 1.07 | BR-AUTH-04, 71 | AUTH4 §10.5; DEC §4.2, §4.3; BQ-04 | BR, DECISION |
| US-S1-F03-006 | 1.06 | BR-AUTH-04 | DEC Q-15; ERD1 §8 | DECISION, BR |
| US-S1-F03-007 | 1.07 | — | AUTH4 GAP-AUTH-07; DEC BQ-21 | DECISION |
| US-S1-F03-008 | 1.07 | BR-AUTH-04, 143, 144, 146, 160 | DEC §2.10, §4.11 P-1 | DECISION, BR |
| US-S1-F03-009 | 1.07 | BR-AUTH-04 | DEC §2.10, §4.11 P-2 | DECISION, BR |
| US-S1-F03-010 | 1.07 | — | DEC §2.10, §4.11 P-3; WBS 2.08 | DECISION |
| US-S1-F03-001 | 1.07 | (retired PR-AUTH-08) | AUTH4 §14.1 | superseded |

No BR ID was invented.
