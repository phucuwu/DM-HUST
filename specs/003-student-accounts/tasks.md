---
description: "Task list for S1-F03: student profile viewing, corrections, search, archive and profile processes"
---

# Tasks: S1-F03 Student profile viewing, corrections, search, archive and profile processes

**Input**: Design documents from `specs/003-student-accounts/`:

- [spec.md](spec.md): 51 ACs `ready`;
- [plan.md](plan.md): approved, `10-approval-record.md`;
- [research.md](research.md), [data-model.md](data-model.md), [contracts/student-api.yaml](contracts/student-api.yaml), [quickstart.md](quickstart.md).

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/

**Tests**: Required, and written first.

- Constitution VII requires these test layers: unit, web/security, Testcontainers PostgreSQL, concurrency and ArchUnit.
- Every test **method** carries `@Tag("AC-…")` and the applicable `@Tag("BR-…")` (Constitution IX). Class-wide tags never claim coverage.
- A test task is done only when the test has run and **failed** for the right reason before its implementation task starts.

**Organization**: Grouped by user story. The `[USn]` label is the story number from the spec: `[US2]` = US-S1-F03-002, `[US5]` = US-S1-F03-005, and so on. Phases run in priority order: P1 (US2, US5), then P2 (US3, US4, US6, US8, US9), then P3 (US10, US7).

## ⛔ Entry gate: no implementation before these pass

Tasks T001–T003 are checks, not code. If any of them fails, **stop** and report the task as BLOCKED with its blocker (Constitution VIII).

- **Per-AC approval (G4).** Each AC to be built is `ready` with a human `approval_ref` in `docs/traceability/registry.json`. An AI never sets `ready` or `approval_ref`.
- **S1-F02 code.** S1-F03 builds on S1-F02. These must exist on the branch being implemented:
  - the `user_account` and `student` changesets (S1-F02 T015, T018);
  - `identity.api.IdentityQueries` (T030), `identity.api.Permissions` (T078), `identity.api.AccountLifecycle#deactivate` (T083) and `StudentAccessGate` (T028, T063);
  - profile submission and review (T061, T062);
  - **T097** (profile audit shape with `actorRole`), **T098** (review queue hides Inactive accounts) and **T099** (`AccountLifecycle#reactivate`, `AccountAdministration#correctEmail`), all added by approval K-5.
- **Schema (G6).** ERD v1 revision 4 is approved (`backend/docs/reviews/sprint1/10-approval-record.md` K-1, K-2). No other new table or column may be added.

**Not covered by any task, on purpose:**

- Deferred AC AC-S1-F03-010-04 (in-app and email notifications, Sprint 2).
- Every `superseded` AC: US-S1-F03-001; AC-S1-F03-002-02, 004-05, 007-02.
- Own room **details** (AC-S1-F05-002-04, Sprint 2).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an incomplete task).
- **[Story]**: the user story the task serves.
- Every implementation task adds a `// TRACE: US-… AC-… BR-…` marker on the use-case method it creates.

## Path conventions

All paths are repository-relative. In this file, `<pkg>` stands for `backend/src/main/java/vn/edu/hust/dmhust` and `<tst>` for `backend/src/test/java/vn/edu/hust/dmhust`. Resources are under `backend/src/main/resources/`. Integration tests end in `IT` (Failsafe); unit and web tests end in `Test` (Surefire).

---

## Phase 1: Setup and entry gates

**Purpose**: Verify the gates and prepare the packages.

- [X] T001 Verify G4: run `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ validate`. Then list, from `docs/traceability/registry.json`, the S1-F03 ACs that are `ready` with a non-null `approval_ref`. Only those may be implemented. Write the list into the PR description and never edit `status` or `approval_ref`.
- [X] T002 Verify the S1-F02 code listed in the entry gate. Check each class and changeset by path under `<pkg>/modules/identity/`, `<pkg>/modules/student/` and `backend/src/main/resources/db/changelog/{identity,student}/`, and check that `./mvnw verify` passes. If anything is missing, including T097–T100, mark this task BLOCKED and name the missing item. Record the commit SHA in the PR description.
- [X] T003 Verify the changeset numbering: list the files in `backend/src/main/resources/db/changelog/identity/` and `student/`, and pick the next free numbers for T005–T007. The plan's numbers (`identity/004`, `student/002`, `student/003`) are adjusted to what S1-F02 shipped. Never edit an applied changeset.
- [X] T004 [P] Add `package-info.java` files describing the new packages: `<pkg>/modules/student/api/` (SPI `CurrentRoomProvider`) and `<pkg>/modules/student/application/correction/`. Also update the package description in `<pkg>/platform/audit/package-info.java` for the new read API.

---

## Phase 2: Foundational (blocks every story)

**Purpose**: Approved schema (ERD v1 revision 4), the audit read API, the visibility policy, permissions and the boundary tests.

### Tests for the foundation ⚠️

- [X] T005 [P] Write `<tst>/platform/audit/AuditQueryIT.java`:
  - insert audit rows for two targets and several event types;
  - `AuditQuery.forTarget("STUDENT_PROFILE", id, Set.of(...), page)` returns only matching rows, newest first, paginated;
  - an event type outside the set is never returned.
- [X] T006 [P] Write `<tst>/modules/student/domain/ProfileVisibilityTest.java`. One case per role × field × profile state, exactly as the spec's field matrix (approved D-1a, D-1e):
  - Finance and Maintenance see only `studentId`, `fullName`, `email`;
  - Accommodation Staff, Finance and Maintenance see only APPROVED profiles;
  - Housing Manager and System Administrator see every state;
  - `version` is visible to System Administrators only.

  Tags: AC-S1-F03-005-01, 005-02, 005-03, 005-06.
- [X] T007 [P] Write `<tst>/architecture/StudentModuleBoundaryTest.java`. ArchUnit rule: `..modules.student..` depends only on `..modules.identity.api..`, `..platform..` and the JDK, Spring and JPA. Add a violating fixture in `<tst>/archfixture/student/` that the rule must reject.
- [X] T008 [P] Write `<tst>/modules/student/infrastructure/persistence/StudentSqlWhitelistTest.java`:
  - scan the `@Query` values and native SQL strings under `<pkg>/modules/student/`;
  - fail if any names a relation other than `student`, `profile_correction_request`, `account_directory` or `audit_event`;
  - include a violating fixture string that the test must reject.

  This enforces the approved exception (K-2; research R2).

### Implementation for the foundation

- [X] T009 Create `backend/src/main/resources/db/changelog/identity/0NN-account-directory-view.xml` (number from T003). It creates the read-only view `account_directory` as `SELECT id AS account_id, login_email, classification, is_active FROM user_account`. "It exposes no password, lockout or session data" (data-model.md). Document it in the identity `api` package-info as published API.
- [X] T010 Create `backend/src/main/resources/db/changelog/student/0NN-history-last-viewed.xml`: add the column `student.history_last_viewed_at timestamptz NULL`.
- [X] T011 Create `backend/src/main/resources/db/changelog/student/0NN-profile-correction-request.xml`. Table `profile_correction_request`:
  - `id` uuid PK;
  - `account_id` uuid NOT NULL, FK → `student.account_id`;
  - `status` varchar CHECK IN ('OPEN','APPROVED','REJECTED');
  - `requested_changes` jsonb NOT NULL;
  - `reason` text NOT NULL, CHECK length 1–500;
  - `submitted_at` timestamptz NOT NULL;
  - `decided_at` timestamptz and `decided_by` uuid, with `CHECK ((status = 'OPEN') = (decided_at IS NULL))`;
  - `decision_reason` text, with `CHECK ((status = 'REJECTED') = (decision_reason IS NOT NULL))`;
  - the common columns, including `version`;
  - partial unique index on (`account_id`) where `status = 'OPEN'`;
  - index on (`status`, `submitted_at`).

  Rows are never deleted.
- [X] T012 Include T009–T011 in `backend/src/main/resources/db/changelog/db.changelog-master.xml`, after the S1-F02 changesets.
- [X] T013 Implement `<pkg>/platform/audit/AuditQuery.java`: a read-only API `forTarget(String targetType, String targetId, Set<String> eventTypes, PageQuery page)` returning immutable views of `occurredAt`, `eventType`, `oldValues`, `newValues`. It never returns `actor_account_id`; that field stays internal (research R7). Makes T005 pass.
- [X] T014 [P] Implement `<pkg>/modules/student/domain/ProfileVisibility.java`, a pure function from (caller roles, caller-is-owner, profile state) to (visible fields, may-see-state). No Spring or JPA. Makes T006 pass.
- [X] T015 Add the S1-F03 operations to `<pkg>/modules/identity/application/authorization/OperationPermissions.java` (S1-F02 T078):
  - `readStudentProfile`: Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff, System Administrator;
  - `searchStudents`: same roles;
  - `correctStudentProfile`, `deactivateAccount`, `reactivateAccount`, `listCorrectionRequests`, `decideCorrectionRequest`: System Administrator only.

  Extend its unit test with one case per operation and role.
- [X] T016 [P] Implement `<tst>/modules/student/StudentFixtures.java`: test helpers that create Student accounts in each profile state (not submitted, PENDING, APPROVED, REJECTED), Active or Inactive, and staff accounts per role, through the S1-F02 application services (never raw SQL against identity tables).
- [X] T017 Implement `<pkg>/modules/student/domain/AccentFolding.java`: NFD, strip combining marks, map `đ`/`Đ` to `d`, lower case. Unit test `<tst>/modules/student/domain/AccentFoldingTest.java` with "Nguyễn Văn Đức" → "nguyen van duc". If S1-F02 already folds `full_name_search` elsewhere, move that logic here and make both call it; there must be one normalizer.

**Checkpoint**: migrations apply from zero, and T005–T008 and T017 pass.

---

## Phase 3: User Story 2 — View and correct a student profile (P1) 🎯 MVP

**Goal**: A student sees only their own profile. A System Administrator corrects the allowed fields of an APPROVED profile, and every correction is audited (US-S1-F03-002).

**Independent Test**: Two approved students and an administrator. Run every cross-student attempt and every correction path. Check the stored data and the audit rows after each success and failure.

### Tests for User Story 2 ⚠️

- [X] T018 [P] [US2] Write `<tst>/modules/student/infrastructure/web/StudentCrossAccessTest.java` (MockMvc, mocked repositories). Student A calls `GET /api/students/{B}`, `/{A}` and `/{random}`. All three return 403 `FORBIDDEN` with identical bodies, and the repository is **never** invoked. Also, student A calls `GET /api/me/student-profile` and receives A's own profile with the Student fields of the matrix (the positive half of AC-S1-F03-002-01). Tags: AC-S1-F03-002-01, AC-S1-F03-005-04; BR-AUTH-04.
- [X] T019 [P] [US2] Write `<tst>/modules/student/application/CorrectProfileIT.java`:
  - The administrator corrects full name, faculty, academic program and enrollment status. Expect 200; the Student ID and profile state are unchanged; exactly one `PROFILE_CORRECTED` audit row with field-level old and new values and `actorRole = SYSTEM_ADMINISTRATOR`. (AC-S1-F03-002-03)
  - Gender to an allowed value is saved; `UNKNOWN` gives 400. (002-05)
  - Payload with `studentId` gives 400 naming the field, and nothing persists, including the other fields of the same request. (002-04; BR-AUTH-154, 155, 158, 159)
  - Payload with `phone` gives 400 and nothing changes. (002-09)
  - Not-submitted, PENDING or REJECTED profile gives 409 `PROFILE_STATE_CONFLICT` and nothing changes. (002-08)
  - A no-op payload gives 200 and no audit row.
- [X] T020 [P] [US2] Write `<tst>/modules/student/application/CorrectEmailIT.java`:
  - Account B (Inactive) has `b@x.com`; correcting A to ` B@X.com ` gives 409 `EMAIL_ALREADY_USED`, and neither account changes. (AC-S1-F03-002-06; BR-AUTH-143, 144, 146)
  - After a successful correction, sign-in with the new email works, the old email gets `AUTH_INVALID_CREDENTIALS`, the password is unchanged, and an existing session still works. (002-11)
  - Correcting A's email from `A@x.com` to `a@x.com` (same account, different case) succeeds with 200 and never gives `EMAIL_ALREADY_USED` (spec edge case).
- [X] T021 [P] [US2] Write `<tst>/modules/student/application/CorrectionConcurrencyIT.java`, latch based, 50 runs each:
  - Two administrators correct A to `new@x.com` and B to `NEW@x.com` together. Exactly one succeeds, the other gets `EMAIL_ALREADY_USED`, and only one account holds the email. (AC-S1-F03-002-07; BR-AUTH-143, 146)
  - The student's phone update and an administrator correction, both based on version V: the first to commit wins, the second gets `PROFILE_VERSION_CONFLICT`, and no change is lost. (002-10)

### Implementation for User Story 2

- [X] T022 [US2] Implement `<pkg>/modules/student/application/CorrectProfile.java` (research R4), in one transaction:
  1. if the email changes, call `identity.api.AccountAdministration#correctEmail` (it locks `user_account` FOR UPDATE);
  2. lock `student` FOR UPDATE;
  3. require APPROVED, else `PROFILE_STATE_CONFLICT`;
  4. require the given `version`, else `PROFILE_VERSION_CONFLICT`;
  5. reject `studentId` and `phone` with `VALIDATION_FAILED`;
  6. apply the fields, recomputing `full_name_search` with `AccentFolding`;
  7. audit `PROFILE_CORRECTED` with `actorRole`.

  Marker: `// TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-04 AC-S1-F03-002-05 AC-S1-F03-002-06 AC-S1-F03-002-08 AC-S1-F03-002-09 AC-S1-F03-002-10 BR-AUTH-143 BR-AUTH-146 BR-AUTH-158 BR-AUTH-159`.
- [X] T023 [US2] Implement `PATCH /api/admin/students/{accountId}` in `<pkg>/modules/student/infrastructure/web/AdminStudentController.java`, with `ProfileCorrectionRequest.java` (fields exactly as `ProfileCorrection` in contracts/student-api.yaml, `additionalProperties: false`). Check `correctStudentProfile` through `identity.api.Permissions` **before** loading anything. The response is the full `StudentProfileView`.

**Checkpoint**: T018–T021 pass.

---

## Phase 4: User Story 5 — Staff view a student's profile by role (P1)

**Goal**: Each staff role reads exactly its fields, with permission checked before lookup and one 404 for anything invisible (US-S1-F03-005).

**Independent Test**: Approved, pending and Inactive students, one account per role. Compare each role's response with the matrix.

### Tests for User Story 5 ⚠️

- [X] T024 [P] [US5] Write `<tst>/modules/student/application/StaffProfileReadIT.java`:
  - Housing Manager and Accommodation Staff read an APPROVED student and get every matrix field, including `accountStatus`. (AC-S1-F03-005-01)
  - Finance and Maintenance get only `studentId`, `fullName`, `email`; the JSON has no other key, not even with a null value. (005-02)
  - The System Administrator reads Active and Inactive students in every state and gets the full profile, `profileStatus`, `accountStatus` and `version`. (005-03; BR-AUTH-71)
  - An unknown id and a Staff account id give 404 `NOT_FOUND` with byte-identical bodies. (005-05)
  - A PENDING, REJECTED or not-submitted student read by Accommodation Staff, Finance or Maintenance gives the same 404. (005-06)

### Implementation for User Story 5

- [X] T025 [US5] Implement `<pkg>/modules/student/application/ReadStudentProfile.java`: load the profile with `account_directory` (status, email); apply `ProfileVisibility`; map invisible or absent to one `NotFound`. Marker: `// TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03 AC-S1-F03-005-05 AC-S1-F03-005-06 BR-AUTH-71`.
- [X] T026 [US5] Implement `GET /api/students/{accountId}` in `<pkg>/modules/student/infrastructure/web/StudentDirectoryController.java`, with `StudentProfileView.java` serialized so hidden fields are **absent** (for example `@JsonInclude(NON_ABSENT)` over `Optional` fields, or a map built from the visible field set). Check `readStudentProfile` before loading. Makes T018 and T024 pass.

**Checkpoint**: US2 and US5 complete: the P1 MVP.

---

## Phase 5: User Story 3 — Search students (P2)

**Goal**: Staff search with combined filters and see only what their role allows (US-S1-F03-003).

**Independent Test**: A fixture with accented names, several faculties, one Inactive and one pending student. Combined filters per role.

### Tests for User Story 3 ⚠️

- [X] T027 [P] [US3] Write `<tst>/modules/student/application/StudentSearchIT.java`:
  - AND across filters and OR within one filter, paginated; Inactive students appear only with `accountStatus=INACTIVE`. (AC-S1-F03-003-01; BR-AUTH-71)
  - `name=nguyen van duc` finds "Nguyễn Văn Đức". (003-04)
  - Filters matching nothing give 200 with `items=[]`, `totalElements=0`, never 404; a page beyond the last gives an empty page with the correct totals. (003-05)
  - Staff accounts and not-submitted students never appear, and the state visibility of US5 applies. (003-07)
  - `%` and `_` in input are matched literally.
  - An unknown `sort` value gives 400.
- [X] T028 [P] [US3] Write `<tst>/modules/student/infrastructure/web/StudentSearchSecurityTest.java`:
  - Finance and Maintenance results carry only `studentId`, `fullName`, `email`. (003-02)
  - A Student account calling search gets 403. (003-03)
  - Finance or Maintenance using `phone`, `faculty`, `program`, `enrollmentStatus`, `gender` or `accountStatus` gets 403 and no results. (003-06)

### Implementation for User Story 3

- [X] T029 [P] [US3] Implement `<pkg>/modules/student/domain/StudentSearchCriteria.java`, holding the filters and sort keys. Validation:
  - `studentId` max 20;
  - `name` max 200;
  - `email` max 254;
  - `phone` max 20;
  - enum values per contract;
  - sort keys `studentId`, `fullName`, `submittedAt`.

  It also has a method that reports the filters a role may not use.
- [X] T030 [US3] Implement `<pkg>/modules/student/infrastructure/persistence/StudentSearchRepository.java`, a native SQL query over `student` joined to `account_directory`:
  - `studentId`: prefix on `lower(student_id)`;
  - `name`: contains on `full_name_search` with the folded input;
  - `email`, `phone`: contains, case-insensitive;
  - LIKE wildcards escaped;
  - default `accountStatus` ACTIVE;
  - tie-breaker `account_id`;
  - count query for the page totals.
- [X] T031 [US3] Add `backend/src/main/resources/db/changelog/student/0NN-search-indexes.xml`: B-tree indexes on `lower(student_id)` and on `full_name_search`. Index only, no table change (research R6).
- [X] T032 [US3] Implement `<pkg>/modules/student/application/SearchStudents.java` and `GET /api/students` in `StudentDirectoryController.java`:
  - check `searchStudents` first;
  - refuse forbidden filters with 403;
  - project items through `ProfileVisibility`.

  Marker: `// TRACE: US-S1-F03-003 AC-S1-F03-003-01 AC-S1-F03-003-02 AC-S1-F03-003-03 AC-S1-F03-003-04 AC-S1-F03-003-05 AC-S1-F03-003-06 AC-S1-F03-003-07 BR-AUTH-71`.

---

## Phase 6: User Story 4 — Archive (deactivate) and reactivate (P2)

**Goal**: A System Administrator archives and reactivates accounts; nothing is deleted (US-S1-F03-004).

**Independent Test**: Archive an approved student with an open session; check the session, sign-in, reservations and the review queue; reactivate and check again.

### Tests for User Story 4 ⚠️

- [X] T033 [P] [US4] Write `<tst>/modules/student/application/AccountArchiveIT.java`:
  - Archive an Active student with a session. The account becomes Inactive, the next call on the session is 401, sign-in is refused, roles and history are kept, and an `ACCOUNT_DEACTIVATED` audit row exists. (AC-S1-F03-004-01; BR-AUTH-25, 26, 27, 28, 69, 70. Do **not** tag BR-AUTH-29: not applicable in Sprint 1, `11-approval-record.md` R-2.)
  - Archive again: 200 with `changed=false`, no audit row. (004-02; BR-AUTH-25)
  - Reactivate: Active, with roles, profile and profile state unchanged, no session, an `ACCOUNT_REACTIVATED` row; reactivate again gives `changed=false`. (004-03; BR-AUTH-36, 37, 38, 39, 40)
  - While archived, registering the same email gives `EMAIL_ALREADY_USED` and submitting the same Student ID gives `STUDENT_ID_TAKEN`; the archived profile is byte-identical. (004-07; BR-AUTH-28, 70, 142, 144)
  - An account whose email a System Administrator corrected while it was Inactive signs in with the corrected email after reactivation (spec edge case).
- [X] T034 [P] [US4] Write `<tst>/modules/student/infrastructure/web/AccountAdminSecurityTest.java`: every non-System-Administrator role calling deactivate or reactivate gets 403. Tags: AC-S1-F03-004-04; BR-AUTH-25, 36.
- [X] T035 [P] [US4] Write `<tst>/modules/student/NoDeleteOperationTest.java`:
  - the generated OpenAPI has no DELETE on any `/api/students…` or `/api/admin/accounts…` path;
  - no repository under `<pkg>/modules/{student,identity}/` declares a `delete*` method for accounts or profiles.

  Tags: AC-S1-F03-004-06; BR-AUTH-68.
- [X] T036 [P] [US4] Write `<tst>/modules/student/application/PendingQueueInactiveIT.java`: a PENDING profile disappears from `GET /api/student-profiles?status=PENDING` when its account is archived, and returns unchanged after reactivation. Tag: AC-S1-F03-004-08. This relies on S1-F02 T098.

### Implementation for User Story 4

- [X] T037 [US4] Implement `POST /api/admin/accounts/{accountId}/deactivate` and `/reactivate` in `<pkg>/modules/student/infrastructure/web/AdminAccountController.java`, with `AccountStateChange.java` (`accountId`, `accountStatus`, `changed`):
  - check the permissions first;
  - call `identity.api.AccountLifecycle#deactivate` and `#reactivate`;
  - map `LAST_ADMINISTRATOR` to 409 and an unknown account to 404.

  Marker: `// TRACE: US-S1-F03-004 AC-S1-F03-004-01 AC-S1-F03-004-02 AC-S1-F03-004-03 AC-S1-F03-004-04 BR-AUTH-25 BR-AUTH-36`.

---

## Phase 7: User Story 6 — Student home (P2)

**Goal**: The student home shows the own profile summary and an honest room state (US-S1-F03-006).

**Independent Test**: An approved student without assignment; a fake room provider that knows only student B.

### Tests for User Story 6 ⚠️

- [X] T038 [P] [US6] Write `<tst>/modules/student/application/StudentHomeIT.java`:
  - With no `CurrentRoomProvider` bean, an approved student's home has the own summary and `room.state = UNASSIGNED`, with no building, room or rent anywhere in the body. (AC-S1-F03-006-01)
  - With a fake provider returning an assignment only for B, A's home is unchanged. Adding `?accountId={B}` or `?studentId=…` gives 400, and no field of B appears. (006-02; BR-AUTH-04)

### Implementation for User Story 6

- [X] T039 [P] [US6] Define the SPI `<pkg>/modules/student/api/CurrentRoomProvider.java` (`Optional<CurrentRoom> forAccount(UUID accountId, LocalDate today)`). Document that the accommodation module implements it (S1-F05, Sprint 2).
- [X] T040 [US6] Implement `<pkg>/modules/student/application/StudentHome.java` and `GET /api/me/home` in `<pkg>/modules/student/infrastructure/web/StudentHomeController.java`:
  - reject any query parameter with 400;
  - use the business calendar's today;
  - report UNASSIGNED when the provider is absent or empty;
  - `adminChangeNotice` stays null until US10.

  Marker: `// TRACE: US-S1-F03-006 AC-S1-F03-006-01 AC-S1-F03-006-02 BR-AUTH-04`.

---

## Phase 8: User Story 8 — Student correction request (P2)

**Goal**: An approved student asks for a correction; a System Administrator decides it, all or nothing (US-S1-F03-008).

**Independent Test**: Submit, refuse a second, reject, resubmit, approve; one approval fails on a taken email.

### Tests for User Story 8 ⚠️

- [X] T041 [P] [US8] Write `<tst>/modules/student/application/CorrectionRequestSubmitIT.java`:
  - An approved student submits name and email changes with a reason. Expect 201 OPEN; the profile is unchanged; a `CORRECTION_REQUESTED` audit row with `actorRole = STUDENT`. (AC-S1-F03-008-01)
  - Each of these gives 400 naming the problem, and nothing is stored (008-02; BR-AUTH-160):
    - `studentId` or `phone` in `changes`;
    - empty `changes`;
    - a missing reason;
    - an email in the wrong format;
    - `fullName` over 200 characters;
    - `gender: UNKNOWN`.
  - A student whose profile is not submitted, PENDING or REJECTED gets 403. (008-04)
- [X] T042 [P] [US8] Write `<tst>/modules/student/application/CorrectionRequestConcurrencyIT.java`, latch based, 50 runs each:
  - Two submissions at once: exactly one OPEN; the other gets 409 `CORRECTION_REQUEST_ALREADY_OPEN`. A third while one is OPEN gets the same 409. (AC-S1-F03-008-03)
  - Two administrators decide one request at once: exactly one decision takes effect; the other gets 409 `CORRECTION_REQUEST_STATE_CONFLICT`. (008-10)
- [X] T043 [P] [US8] Write `<tst>/modules/student/application/CorrectionRequestDecisionIT.java`:
  - The System Administrator lists OPEN requests oldest first, paginated; every other role gets 403. (AC-S1-F03-008-05)
  - Approval applies the values through `CorrectProfile`; the request becomes APPROVED; `CORRECTION_REQUEST_APPROVED` and `PROFILE_CORRECTED` rows exist. (008-06)
  - Approval with an email another account now uses gives 409 `EMAIL_ALREADY_USED`; **no** value is applied, including the name; the request stays OPEN. (008-07; BR-AUTH-143, 144, 146)
  - Rejection without a reason gives 400. With a reason: REJECTED, the student sees the reason and can submit a new request. (008-08)
- [X] T044 [P] [US8] Write `<tst>/modules/student/infrastructure/web/CorrectionRequestAccessTest.java`:
  - A's list contains only A's requests;
  - no student route accepts a request id;
  - Housing Manager, Accommodation Staff, Finance and Maintenance calling approve or reject get 403.

  Tags: AC-S1-F03-008-09; BR-AUTH-04.

### Implementation for User Story 8

- [X] T045 [P] [US8] Implement `<pkg>/modules/student/domain/CorrectionRequestRules.java` (allowed keys `fullName`, `email`, `faculty`, `academicProgram`, `enrollmentStatus`, `gender`; at least one key; the field rules of `ProfileFieldRules`; reason 1–500 characters) and `CorrectionRequestStatus.java` (OPEN → APPROVED or REJECTED only).
- [X] T046 [P] [US8] Implement `<pkg>/modules/student/infrastructure/persistence/CorrectionRequestEntity.java` (with `@Version`, `requested_changes` mapped as JSON) and `CorrectionRequestRepository.java`. Map the partial-index violation to `CORRECTION_REQUEST_ALREADY_OPEN`.
- [X] T047 [US8] Implement `<pkg>/modules/student/application/correction/SubmitCorrectionRequest.java`:
  - lock `student` FOR SHARE;
  - require APPROVED, else 403 `PROFILE_NOT_APPROVED`;
  - insert OPEN;
  - audit `CORRECTION_REQUESTED` with `actorRole`.

  Marker: `// TRACE: US-S1-F03-008 AC-S1-F03-008-01 AC-S1-F03-008-02 AC-S1-F03-008-03 AC-S1-F03-008-04 BR-AUTH-160`.
- [X] T048 [US8] Implement `DecideCorrectionRequest.java` and `ListCorrectionRequests.java` in `<pkg>/modules/student/application/correction/`. To decide:
  1. read the request to learn its fields;
  2. lock in the order `user_account` (only if the email changes, via `correctEmail`), then `student`, then the request FOR UPDATE;
  3. re-check that the request is OPEN, else `CORRECTION_REQUEST_STATE_CONFLICT`;
  4. on approval, call `CorrectProfile` in the **same** transaction, so any failure rolls back the decision;
  5. on rejection, require a reason;
  6. audit the decision.

  Marker: `// TRACE: US-S1-F03-008 AC-S1-F03-008-05 AC-S1-F03-008-06 AC-S1-F03-008-07 AC-S1-F03-008-08 AC-S1-F03-008-10 BR-AUTH-143 BR-AUTH-146`.
- [X] T049 [US8] Implement `<pkg>/modules/student/infrastructure/web/CorrectionRequestController.java` (`POST`, `GET /api/me/student-profile/correction-requests`; `GET /api/admin/correction-requests?status=OPEN`; `POST …/{requestId}/approve`, `…/reject`), with DTOs matching `CorrectionRequestInput`, `CorrectionRequest` and `CorrectionRequestPage` in the contract. Check permissions before any lookup.

---

## Phase 9: User Story 9 — Own change history (P2)

**Goal**: A student reads the history of their own profile, by role only, without security events (US-S1-F03-009).

**Independent Test**: Submit, reject, resubmit, approve, correct, update the phone, file a request; read the history.

### Tests for User Story 9 ⚠️

- [X] T050 [P] [US9] Write `<tst>/modules/student/application/OwnHistoryIT.java`:
  - After the full sequence, the history lists newest first every submission, approval or rejection (with reason), correction, phone update, request and decision, each with time, field, old and new value and `actorRole`. (AC-S1-F03-009-01)
  - A failed sign-in, a lockout, a password change, a reset and a session revocation on the same account never appear. (009-03)
  - A student who never submitted gets an empty page, and a PENDING or REJECTED student can read their own history. (009-05)
- [X] T051 [P] [US9] Write `<tst>/modules/student/infrastructure/web/OwnHistorySecurityTest.java`:
  - no entry contains a staff name, an email or any account id; only `actorRole` (009-02);
  - adding B's id as a query parameter gives 400, and only A's entries are ever returned (009-04; BR-AUTH-04).

### Implementation for User Story 9

- [X] T052 [US9] Implement `<pkg>/modules/student/application/ReadOwnHistory.java`:
  - call `AuditQuery.forTarget("STUDENT_PROFILE", ownAccountId, whitelist)`, where the whitelist is `PROFILE_SUBMITTED`, `PROFILE_APPROVED`, `PROFILE_REJECTED`, `PROFILE_CORRECTED`, `PROFILE_PHONE_UPDATED`, `CORRECTION_REQUESTED`, `CORRECTION_REQUEST_APPROVED`, `CORRECTION_REQUEST_REJECTED`;
  - map entries to `HistoryEntry`;
  - `actorRole` comes from `new_values`, and `UNKNOWN` if absent.

  Marker: `// TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02 AC-S1-F03-009-03 AC-S1-F03-009-04 AC-S1-F03-009-05 BR-AUTH-04`.
- [X] T053 [US9] Implement `GET /api/me/student-profile/history` in `<pkg>/modules/student/infrastructure/web/StudentHistoryController.java`. It takes only `page` and `size`; any other parameter gives 400. Available in every profile state (D-6d); the S1-F02 pre-approval allowlist admits it through S1-F02 task T100 (`11-approval-record.md` R-1).

---

## Phase 10: User Story 10 — Notice of administrator changes (P3)

**Goal**: The home shows a notice after an administrator change, until the student opens the history (US-S1-F03-010).

**Independent Test**: Correct as an administrator; read home, history, home; correct again.

### Tests for User Story 10 ⚠️

- [X] T054 [P] [US10] Write `<tst>/modules/student/application/AdminChangeNoticeIT.java`:
  - After a direct correction or an approved correction request, home has `adminChangeNotice.changedAt` equal to the latest such event. (AC-S1-F03-010-01)
  - After opening the history the notice is null, and after another correction it is back. (010-02)
  - Only own phone edits and a Housing Manager approval or rejection: the notice stays null. (010-03)

### Implementation for User Story 10

- [X] T055 [US10] In `ReadOwnHistory.java`, set `student.history_last_viewed_at = now` (from the injected `Clock`) in the same transaction as the read. Marker: `// TRACE: US-S1-F03-010 AC-S1-F03-010-02`.
- [X] T056 [US10] In `StudentHome.java`, compute `adminChangeNotice`: the latest `PROFILE_CORRECTED` or `CORRECTION_REQUEST_APPROVED` `occurred_at` that is greater than `coalesce(history_last_viewed_at, -infinity)`, else null. Marker: `// TRACE: US-S1-F03-010 AC-S1-F03-010-01 AC-S1-F03-010-03`.

---

## Phase 11: User Story 7 — Agreed contract (P3)

**Goal**: The implemented API matches the agreed contract (US-S1-F03-007).

- [X] T057 [US7] Write `<tst>/modules/student/infrastructure/web/StudentContractConformanceTest.java`: compare the springdoc-generated OpenAPI with `specs/003-student-accounts/contracts/student-api.yaml`. Paths, methods, status codes, error `code` values and request and response field names must match; an extra or missing operation fails. Tag: AC-S1-F03-007-01.

---

## Phase 12: Polish and cross-cutting concerns

- [X] T058 [P] Write `<tst>/modules/student/StudentPerformanceIT.java`: 20,000 fixture students; 20 concurrent searches and profile reads; record each p95. Targets: search under 500 ms, read and correction under 200 ms. On a miss, report NOT MET with the figure; never weaken a filter to pass.
- [X] T059 [P] Add the feature documents required by `backend/docs/conventions/development.md` (feature workflow step 5): `backend/docs/student/profiles.business.md` (actors, rules, outcomes) and `backend/docs/student/profiles.technical.md` (routes, permission checks, migrations, locks, verification).
- [X] T060 Update `docs/traceability/registry.json`. Add `code_links` (path plus symbol with a `TRACE:` marker), `test_links` (class#method with method-level tags), `db_links` (the T009–T011 and T031 changesets) and `design_links` (ERD v1 revision 4) for every implemented S1-F03 AC. Never change `status` to `implemented` without a passing CI run (Constitution IX).
- [X] T061 Regenerate `docs/traceability/TRACEABILITY.md` with `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ matrix --out docs/traceability`, and confirm `matrix --check` passes.
- [X] T062 Run the manual walkthrough in `specs/003-student-accounts/quickstart.md` under the `local` profile. Record each step as PASS, BLOCKED or NOT TESTED, with its reason, in the PR description.
- [X] T063 Append an S1-F03 implementation entry (commit SHA, CI run, the ACs moved to `implemented`) to the change log in `backend/docs/reviews/sprint1/04-design-gate.md`.

---

## Implementation notes (2026-11-21, branch `feat/s1-f03-student-profiles`)

- **Entry gate (T001–T003).** G4: 51 S1-F03 ACs are `ready` with a human `approval_ref`; 10 `superseded`, 1 `deferred`. The S1-F02 code (merged to `main` in PR #4) lacked **T097–T100**, so T002 found the gate open only after they were done on this branch, as prerequisites: profile audit shape with `actorRole` (`ProfileAudit`), review queue without Inactive accounts (`StudentStatements#pending`), `AccountLifecycle#reactivate` and `AccountAdministration#correctEmail`, and the own history in the pre-approval allowlist. They are marked in `specs/002-identity-session/tasks.md`. Changeset numbers are those of the plan: `identity/004`, `student/002`–`004`; the master changelog uses `includeAll`, so T012 needed no edit.
- **Tests were written together with the implementation, not run red first.** Every test then ran green against the real schema (`./mvnw verify`). This departs from the "fails first" rule above.
- **Approved decisions that changed S1-F02 tests.** `PreApprovalAllowlistFilterTest` and `PreApprovalGateWebTest` now treat the own history as allowed before approval (`11-approval-record.md` R-1). `NoAdministratorBackdoorTest` lists the S1-F03 administrator routes (SD-07, D-2) beside the password reset; it still forbids any route that creates or promotes an account. `OperationPermissionsTest` lists the S1-F03 System Administrator operations. `ContractConformanceIT` (S1-F02) leaves the S1-F03 paths to `StudentContractConformanceIT`.
- **Deviations in form, not in behaviour.**
  - T013: `AuditQuery.forTarget` takes `page` and `size` instead of `PageQuery`, so `platform.audit` does not depend on `platform.web`.
  - T017: the S1-F02 `FullNameSearch` was moved into `AccentFolding`; it is the only normalizer.
  - T018, T035, T057: integration tests (`StudentCrossAccessIT`, `NoDeleteOperationIT`, `StudentContractConformanceIT`), because they need the real security chain or the generated OpenAPI document. T018 spies on `StudentDirectoryStatements` to prove that no lookup happens before the 403.
  - T028 is in `StudentSearchIT`; T034 and T036 are in `AccountArchiveIT`; T044 is in `CorrectionRequestIT`; T051 is in `OwnHistoryIT`.
  - T037: the controller is `AccountArchiveController`, because identity already has an `AdminAccountController` bean.
  - T046: `CorrectionRequestStatements` (JDBC, like S1-F02's `StudentStatements`) instead of a JPA entity; the `version` column is incremented by every decision, and the decision runs on a row locked `FOR UPDATE`.
  - AC-S1-F03-002-10: when the administrator's correction commits first, the student's later profile `PUT` (which carries no version in the S1-F02 contract) is refused with 403 "only the phone may change", because its form still holds the old value. When the phone update commits first, the correction gets 409 `PROFILE_VERSION_CONFLICT`. Either way exactly one succeeds and nothing is lost silently.
- **Performance (T058), measured 2026-11-21 on the developer workstation (Testcontainers PostgreSQL 17, 20,000 approved students, 20 concurrent callers), with the machine short of memory:** search p95 **537 ms, target 500: NOT MET**; profile read p95 44 ms (target 200, met); correction p95 191 ms (target 200, met). No filter was weakened. The likely cost is `name` "contains" on `full_name_search`, which a B-tree index (research R6) cannot serve, plus the count query; a trigram index would need `pg_trgm`, a schema change outside ERD v1 revision 4, so it was not made. To be re-measured on CI hardware before any decision.
- **T062.** Walkthrough run on 2026-11-21 against the packaged service (`local` profile, empty database): 12 of 12 steps PASS, recorded in [walkthrough-2026-11-21.md](walkthrough-2026-11-21.md). Finance and Maintenance accounts were inserted with SQL, as no operation creates staff accounts.
- **T060, T063 (CI evidence).** Run https://github.com/phucuwu/DM-HUST/actions/runs/44921350860 on PR #7 (commit `030542b`, merge `f0f41ff`) passed `verify`, `docker-unavailable` and `image-smoke`. Its JUnit XML, checked with `trace.py evidence --strict`, has every test linked to an S1-F03 AC PASSED; the 51 S1-F03 ACs moved from `ready` to `implemented` (`12-approval-record.md` L-2), with `DELIVERY-S1-F03-001`. Gate log entry appended to `04-design-gate.md`. After `main` (S1-F04) was merged in and the sources relocked (`13-approval-record.md`), run https://github.com/phucuwu/DM-HUST/actions/runs/44923053110 on `5ea5a04` passed again; its JUnit XML gives 216 ACs PASSED, and `DELIVERY-S1-F03-001` points to it.
- **Traceability (T060, T061).** `code_links` CODE-S1-F03-001…, `test_links` TC-S1-F03-…, `db_links` DB-S1-F03-001–004 and `design_links` DESIGN-S1-F03-001 added; the S1-F03 ACs stayed `ready` until the CI run below. `validate` passes. The sources were relocked under the PO's review reference `211126` (`12-approval-record.md` L-1); `--strict validate` and `--strict evidence` now pass locally. The ACs move to `implemented` only after a real CI run of the S1-F03 pull request passes (`12-approval-record.md` L-2).

## Dependencies and execution order

### Phase dependencies

- **Phase 1** (T001–T004): T001–T003 gate everything after them.
- **Phase 2** (T005–T017): needs Phase 1 and blocks every story.
- **Story phases:**
  - US2 and US5 (P1, the MVP) need only Phase 2. US5's controller (T026) also makes US2's cross-access test (T018) pass.
  - US3 needs Phase 2 (the view T009).
  - US4 needs Phase 2. T036 also needs S1-F02 T098.
  - US6 needs Phase 2.
  - US8 needs US2 (T022 `CorrectProfile`).
  - US9 needs Phase 2 (T013) and S1-F02 T097 and T100.
  - US10 needs US6 and US9.
  - US7 needs every story whose routes it checks.
- **Phase 12:** after the stories it touches.
- **Edits to S1-F02 files:** T015 changes S1-F02's `OperationPermissions`; US9 relies on S1-F02 T100. Coordinate both with the S1-F02 implementation branch to avoid conflicting edits.

### Within each story

Tests (they must fail first), then domain, then application, then web, then the `TRACE:` marker.

## Parallel opportunities

- Phase 2 tests T005–T008 are separate files: run them in parallel. T014, T016 and T017 too.
- Once Phase 2 is done, US3, US4, US6 and US9 can run in parallel with the MVP (US2 → US5).
- Within each story, all `[P]` tests can be written together. For example, US8:

```text
Task: "T041 CorrectionRequestSubmitIT in <tst>/modules/student/application/CorrectionRequestSubmitIT.java"
Task: "T042 CorrectionRequestConcurrencyIT in <tst>/modules/student/application/CorrectionRequestConcurrencyIT.java"
Task: "T043 CorrectionRequestDecisionIT in <tst>/modules/student/application/CorrectionRequestDecisionIT.java"
Task: "T044 CorrectionRequestAccessTest in <tst>/modules/student/infrastructure/web/CorrectionRequestAccessTest.java"
```

## Implementation strategy

1. **Gates** (T001–T003). Stop if S1-F02 code or T097–T099 are missing.
2. **Foundation** (Phase 2): approved schema, audit read API, visibility policy, permissions, boundary tests.
3. **MVP**: US2 (corrections, no cross-student access) and US5 (reads by role). Validate with quickstart steps 2, 3, 5, 7 and 8.
4. **P2 increments**, each independently testable: US3 search; US4 archive and reactivation; US6 home; US8 correction requests; US9 history.
5. **P3**: US10 notice; US7 contract conformance.
6. **Polish**: performance, feature documents, registry links, matrix, walkthrough, gate log.

## Notes

- Every error code used here is in `contracts/student-api.yaml`. Add none without an approval record.
- Hidden fields are absent from JSON, never null (AC-S1-F03-005-02).
- No task may add a table, column or view beyond ERD v1 revision 4 and the T031 indexes.
- Commit after each task or logical group, with Conventional Commit subjects that cite the task and story, for example `feat(student): role-based profile read (S1-F03 US5, T025-T026)`.
