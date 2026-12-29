# Tasks: S2-F13, slices S0 to S3 (schema, intake, domain rules, submission)

**Input:** [plan.md](plan.md), [spec.md](spec.md) revision 2, [data-model.md](data-model.md), [research.md](research.md) R-01 to R-12, [contracts/http-api.md](contracts/http-api.md), [contracts/allocation-queue.md](contracts/allocation-queue.md) r2, [quickstart.md](quickstart.md).

**Status:** S0 to S2 are merged on `main` (#63, #66, #74, #73). Slice S3 (T027 onwards) is DRAFT: no S3 task may start before T027 passes.

**Scope:** slices S0, S1 and S2 of [plan.md](plan.md) "Delivery slices".

| Story | ACs in scope | Slice |
| --- | --- | --- |
| US-S2-F13-001 `[US1]` | 001-01, 001-02, 001-03, 001-04 | S1 |
| US-S2-F13-009 `[US9]` | 009-02 (intake read part), 009-03 (intake writes) | S1 |
| Domain rules, no other module | Unit evidence for 002-04, 006-01, 006-04, 006-05, 008-01 | S2 |

S2 tests are partial evidence only. Those ACs change status when their handler tests land in S3 to S5. Slices S3 to S6 get their own `tasks.md` revision once their entry criteria are met.

**Tests are required.** Constitution §VII and §VIII require executable tests per AC. Test tasks come before implementation, and each must fail first.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an unfinished task).
- Paths are repository-relative. `main/…/` is `backend/src/main/java/vn/edu/hust/dmhust/`, `test/…/` is `backend/src/test/java/vn/edu/hust/dmhust/`, and `changelog/` is `backend/src/main/resources/db/changelog/`.

---

## Phase 1: Entry gate and setup

- [x] T001 Confirm that each entry criterion below is recorded as a human decision, in [approval-record.md](approval-record.md) or a numbered record under `backend/docs/reviews/sprint2/`. If any is missing, stop and report it.
  - ~~The PO accepts the ACs in scope (Q1, PO-F13-01 to PO-F13-05)~~ **Done 2026-12-08:** [approval-record.md](approval-record.md) PO-F13-01 to 05; each AC carries its `approval_ref` in the spec.
  - ~~**Hold from the BA (F13-BA-04, 2026-12-08):**~~ **Lifted by the BA 2026-12-09 (F13-BA-16).** Was: the intake is not coded until the BA's refined documents arrive (spec OPEN-13). Until then: no `001-intake.xml`, no intake entity (T006 001, T007), and no Phase 4 (T014 to T023). S0 waits with them, because every other table refers to `intake`. The pure domain rules of S2 (T009, T010, T012, T013 without `StayRange.within`) can start.
  - **2026-12-09:** the BA answered F13-BA-07 to 15; the intake ACs are rewritten as revision 4 (`draft`). The hold stays until the BA lifts it and the PO accepts revision 4 (spec Q9, Q10). Phase 4 tasks then change: review deadline (001-05), one intake at a time (001-06), cancellation (001-07), and new tasks for the automatic rejection job (005-08) and the first-ranking trigger (006-02). The two new `intake` columns need the architect's G6 re-check first. **2026-12-09:** PO accepted revision 4 (PO-F13-06 to 08); G6 OPEN for the columns (AR-F13-09); the EXCLUDE constraint is dropped (AR-F13-10).
  - **2026-12-09, later:** go-ahead from B ("Bắt đầu được rồi", [approval-record.md](approval-record.md) last section; BA to confirm in Q10). S0 starts on `feat/s2-applications-s0`, stacked on `chore/s2-lead-deliveries` for the L-10 master include, with the G6-approved tables only.
  - ~~The architect records G2 and G6~~ **Done 2026-12-07:** G2 and G6 OPEN (`backend/docs/reviews/sprint2/14-approval-record-s2-f13.md`; `04-design-gate.md`).
  - `chore/s2-lead-deliveries` is on `main`: L-4 operation catalog, L-10 changelog order, L-11 `btree_gist`, L-12 `ContentionRetry`.
  - D's `TransactionKeyLock` (C-14) is on `main`, or S0 to S2 do not use it. S0 to S2 do not take the per-student key; S3 does.
- [x] T002 Create branch `feat/s2-applications` from `main` once `docs/s2-f13-r2` is merged. Check `git branch --show-current` before every commit. Stage only `application` module files, `changelog/application/**`, `specs/013-s2-applications/**` and B's rows in `docs/traceability/registry.json`.
- [x] T003 Apply the S0 to S2 part of [registry-delta.json](registry-delta.json) to `docs/traceability/registry.json`: US-S2-F13-001 and 009, and their ACs with the PO's `approval_ref`. Run `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`. Never run `trace.py lock`. **Done** with S1 (#73): US-S2-F13-001 and 009 with their ACs.

---

## Phase 2: Slice S0, schema and module skeleton (blocks S1 and S2)

**Purpose:** create module `application` and its tables, as approved at G6.

**⚠️ No changeset is written before the architect's G6 verdict (T001).**

- [x] T004 [P] Create the module skeleton with `package-info.java` in `main/…/modules/application/{contract,api,application,domain,infrastructure}`, following `modules/housing`. Then check that `ArchitectureRulesTest`, `ModuleLayersTest` and `ResourceNamingRulesTest` see the module. If a rule lists modules by name, the change goes to the lead. **Done 2026-12-08** (`feat/s2-applications`).
- [x] T005 Write `test/…/modules/application/infrastructure/persistence/ApplicationSchemaIT.java`, extending `support/PostgresIT`. It must fail first and then prove: **Done 2026-12-09** on `feat/s2-applications-s0`, (a) to (e) plus the status, stay, allocation, points and trigger checks; (f) waits for the G6 re-check of revision 4.
  - (a) Liquibase runs from empty and from the Sprint 1 schema;
  - (b) `ddl-auto: validate` passes;
  - (c) the partial unique index refuses a second active application in one intake, and allows one after withdrawal (backstop for AC-S2-F13-002-05, used in S3);
  - (d) `application_reference_seq` issues ascending numbers;
  - (e) `application_appeal.rejection_review_id` is unique;
  - (f) the exclusion constraint (14 AR-4) refuses two active applications of one student with overlapping inclusive date ranges.
- [x] T006 Write the changesets in `changelog/application/`, one change per changeset and append-only. **Done 2026-12-09** for the G6-approved columns; the revision 4 columns and the EXCLUDE constraint wait for the G6 re-check. Use the table and column names of [data-model.md](data-model.md) as approved at G6:
  - `001-intake.xml`;
  - `002-application.xml`: sequence, table and indexes;
  - `003-application-revision.xml`;
  - `004-application-review.xml`;
  - `005-application-appeal.xml`;
  - `006-queue-calculation.xml`.

  The master file already includes `application/` before `accommodation/` (L-10); do not edit it. Keep the student foreign key (14 AR-3). The EXCLUDE constraint goes in its own changeset, written once the platform `btree_gist` changeset is on `main` with its G6.
- [x] T007 [P] Create the JPA entities and Spring Data repositories **Partly done 2026-12-09:** `IntakeEntity` (validated by `ddl-auto`); the repository comes with the S1 handlers. in `main/…/modules/application/infrastructure/persistence/{entity,jpa}` for `intake` (T006 001), in the style of `modules/housing`. The other tables get entities in the slice that writes them.
- [x] T008 [P] Create the domain enums in `main/…/modules/application/domain/`: `ApplicationStatus` (SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED, WITHDRAWN), `ReviewResult`, `AppealStatus`, `QueueTrigger`, `PriorityCategory` (DISABILITY, FINANCIAL_HARDSHIP), and `ApplicationError` with the codes of [contracts/http-api.md](contracts/http-api.md) "Error codes". **Partly done 2026-12-08:** `ApplicationStatus` and `ReviewResult`; the others come with their first use. `PriorityCategory` and `ApplicationError` are on `main`; `AppealStatus` moves to T034 (S3), `QueueTrigger` to S5. All six are on `main` since 2026-12-28.

**Checkpoint:** `ApplicationSchemaIT` passes; `./mvnw test -Dtest=ArchitectureRulesTest,ModuleLayersTest,ResourceNamingRulesTest` stays green.

---

## Phase 3: Slice S2, domain rules without other modules

**Purpose:** pure rules with unit tests. No Spring context, no database.

- [x] T009 [P] Write `test/…/modules/application/domain/QueueOrderTest.java`, tagged `AC-S2-F13-006-01` and `AC-S2-F13-006-05`. Cases: **Done 2026-12-08.**
  - score descending;
  - equal scores give application time ascending;
  - equal times give reference ascending;
  - a shuffled input sorts the same every time;
  - sorting the retained entries of a calculation reproduces its order.
- [x] T010 [P] Write `test/…/modules/application/domain/AppealDeadlineTest.java`, tagged `AC-S2-F13-008-01`. Cases: **Done 2026-12-08.**
  - rejected 24 November 07:00 Vietnam time: open until 2 December 00:00 Vietnam time;
  - 23:59:59 on 1 December is inside; 00:00 on 2 December is outside;
  - a rejection at 23:59 is still counted from that date;
  - month end (rejected 28 February) and year end (rejected 27 December);
  - the result is the same `Instant` whatever the JVM default zone.
- [x] T011 [P] Write `test/…/modules/application/domain/StayRangeTest.java`, tagged `AC-S2-F13-002-04`. **Held:** 002-04 waits for OPEN-13; the `overlaps` cases may be written now without the tag. Cases: **Done 2026-12-09:** `overlaps`, the start/end check and `within`; the tag is added when 002-04 is `ready`.
  - inside, equal to and shorter than the intake range are accepted (F13-BA-02 "A");
  - one day before or after is refused;
  - start after end is refused;
  - inclusive overlap: 30 June end and 1 July start do not overlap, while 30 June and 30 June do.
- [x] T012 [P] Write `test/…/modules/application/domain/ApplicationStateTest.java` for the transitions of [data-model.md](data-model.md) "States": **Done 2026-12-08:** 004-02 and 004-04 tagged on the domain part; the handler tests in S3 close them.
  - reviewable states are SUBMITTED and UNDER_REVIEW;
  - an edit of APPROVED goes to UNDER_REVIEW;
  - REJECTED and WITHDRAWN are final;
  - withdrawal is refused once allocated.

  Tag it with no AC yet. The ACs (004-02, 004-04, 005-01) close with their handler tests in S3 and S4.
- [x] T013 Implement, in `main/…/modules/application/domain/`: **Done 2026-12-08**, without `StayRange.within`. `ApplicationError` holds the three codes used so far.
  - `QueueOrder`: a comparator over `(score, applicationTime, reference)`, with no other ordering and no position setter (006-04);
  - `AppealDeadline.openUntil(Instant rejectedAt, BusinessCalendar calendar)`, using `platform.time.BusinessCalendar`;
  - `StayRange`: a record with `within` and `overlaps`, both inclusive;
  - `ApplicationState`: the transition checks.

  Add `// TRACE:` comments with the AC IDs of T009 to T011.

**Checkpoint:** `./mvnw test -Dtest='QueueOrderTest,AppealDeadlineTest,StayRangeTest,ApplicationStateTest'` passes.

---

## Phase 4: Slice S1, intake (US-S2-F13-001)

~~**Held (F13-BA-04)**~~ Lifted 2026-12-09 (F13-BA-16). **Done 2026-12-09** on `feat/s2-applications-s1`, with the revision 4 rules: review deadline (001-05), one intake at a time (001-06) and cancellation (001-07). The domain cases of T014 live in `domain/IntakeTest`; the handler is covered by `IntakeApiIT` and `IntakeAuditIT`.

**Purpose:** staff create, edit and publish an intake; students list published intakes.

### Tests first

- [x] T014 [P] [US1] Write `test/…/modules/application/application/intake/ManageIntakeHandlerTest.java` (unit, with a fixed `Clock`). Cases:
  - publishing without each required field is refused with `INTAKE_INCOMPLETE`, and the intake stays unpublished (001-01);
  - every field present publishes;
  - a change to a published intake is refused with `INTAKE_PUBLISHED`, including window, stay dates, allocation close, document rules and policy (001-02);
  - a stale `version` is refused;
  - assumption A-1 is enforced: `opensAt < closesAt` and `stayStart <= stayEnd`.
- [x] T015 [P] [US1] Write `test/…/modules/application/application/intake/IntakeWindowTest.java`, tagged `AC-S2-F13-001-03`:
  - the window is open at `opensAt`;
  - the window is closed at exactly `closesAt` and after;
  - no command reopens or extends a published window.

  The submission side of 001-03 is tested again in S3.
- [x] T016 [US1] Write `test/…/modules/application/api/IntakeApiIT.java` (HTTP, PostgreSQL), tagged `AC-S2-F13-001-01`, `-001-02` and `-001-04`. Use the endpoints of [contracts/http-api.md](contracts/http-api.md) and cover:
  - create, patch and publish as Accommodation Staff;
  - student `GET /api/me/intakes` returns published intakes only, with window, stay dates, allocation close, document rules, policy and the "no guarantee" notice field (001-04);
  - paginated envelope: `page` from 0, `size` 20, maximum 100, stable tie-breaker.
- [x] T017 [US9] Write `test/…/modules/application/api/IntakeAuthorizationIT.java`, tagged `AC-S2-F13-009-02`:
  - every staff intake endpoint is refused (403) for System Administrator, Housing Manager, Finance Staff and a Student;
  - unsafe methods without `X-XSRF-TOKEN` are refused (403);
  - no session gives 401;
  - `GET /api/me/intakes` is refused for staff.

  The role-grant AC 009-01 waited for the catalog. **Done:** the catalog is on `main`; the tag is added, with the queue routes and the union of roles (BR-AUTH-49) in `ReviewAuthorizationIT`.
- [x] T018 [US9] Write `test/…/modules/application/application/intake/IntakeAuditIT.java`, tagged `AC-S2-F13-009-03`:
  - one audit entry per successful create, edit and publish, with actor, time, target and previous and new values;
  - a refused publish changes no business row.

### Implementation

- [x] T019 [US1] Create `main/…/modules/application/application/ApplicationActor.java`, in the style of `housing/application/HousingActor`: `require(Operation)` first, then resolve the account id.
- [x] T020 [US1] Create `main/…/modules/application/domain/Intake.java` with:
  - publish completeness (001-01);
  - immutability after publish (001-02);
  - window checks against an `Instant` (001-03).
- [x] T021 [US1] Create the intake ports and adapters:
  - `application/port/read/IntakeReadRepository` with `IntakeRow`;
  - `domain/repository/write/IntakeWriteRepository`;
  - their adapters in `infrastructure/persistence/adapter`.

  Read handlers never depend on a write repository (`ResourceNamingRulesTest`).
- [x] T022 [US1] Create `application/intake/ManageIntakeHandler` (create, edit, publish) and `ReadIntakeHandler` (staff list and detail, student published list).
  - Commands run in a `TransactionTemplate` and lock `intake` FOR UPDATE on publish and edit ([plan.md](plan.md) "Transactions and locks").
  - Every write is audited through `platform.audit.AuditRecorder`, or `AuditedOperations` where a rejection must leave a row.
  - Operation `ACCOMMODATION_INTAKE_MANAGE` for staff. The student list requires classification STUDENT.
- [x] T023 [US1] Create `api/IntakeController` and `api/MeIntakeController`, with request and response DTOs under `api/request` and `api/response`, matching [contracts/http-api.md](contracts/http-api.md) and the existing envelope. Add the routes to the OpenAPI contract test (`support/OpenApiContractSupport`).

**Checkpoint:** T014 to T018 pass, and `./mvnw verify` passes with Docker running.

---

## Phase 5: Close-out

- [x] T024 Update `docs/traceability/registry.json` for the tests of T009 to T018 in the same PR (AGENTS.md rule 6). Then run `trace.py validate --source-prefix backend/docs/ --strict` and the traceability self-tests if `tools/traceability/` changed.
- [x] T025 Run `./mvnw spotless:apply`, then `./mvnw verify`. Paste the counts into the PR, together with:
  - `git diff --name-only origin/main -- backend/src/main/resources/db/changelog/`, which must list only `application/**`;
  - the G6 record that allowed it.
- [x] T026 Update [plan.md](plan.md) "Delivery slices" and the spec's "Gate status" with what S0 to S2 delivered. Change no AC status that S3 to S5 still need to prove. **Done** with T051.

## Dependencies

- T001 blocks everything; T002 and T003 come before code.
- S0 (T004 to T008) blocks S1 and S2.
- S2 (T009 to T013) and S1 (T014 to T023) are independent after S0 and can run in parallel.
- T024 to T026 come last.

---

# Slice S3: submission, edit, withdraw, own reads (US-S2-F13-002 to 004)

**Input:** [plan.md](plan.md) "Transactions and locks" rows Submit, Edit and Withdraw; [contracts/http-api.md](contracts/http-api.md) "Student"; [contracts/allocation-queue.md](contracts/allocation-queue.md) r2 §5 and §6; [data-model.md](data-model.md) `accommodation_application` and `application_revision`.

**Scope:**

| Story | ACs that S3 proves | Partly, or later |
| --- | --- | --- |
| US-S2-F13-002 `[US2]` | 002-01, 002-02, 002-03, 002-04, 002-05, 002-07, 002-09 | 002-06 (`blocked`, D's probe); 002-08 (`blocked`, OPEN-02, see T027) |
| US-S2-F13-003 `[US3]` | 003-02 | 003-01 without the queue position, which comes with S5 |
| US-S2-F13-004 `[US4]` | 004-01, 004-02, 004-04, 004-06 | 004-03 closure part only; 004-03 allocation part, 004-05 and 004-07 wait for the claim (S5) |
| US-S2-F13-009 `[US9]` | 009-02 and 009-03 for application endpoints | — |

**No new table.** S3 uses the changesets already on `main` (`002-application.xml`, `003-application-revision.xml`). If a task finds that a column is missing, stop: a new changeset needs the architect's G6 first.

## Phase 6: Entry gate

- [x] T027 Confirm each entry criterion below and record the evidence in the PR. If any is missing, stop and report it. **Done:** #131 (probe) merged before #139.
  - G5 for S3: a human reviewer accepts this revision of `tasks.md` and the S3 part of [analysis-report.md](analysis-report.md) (Q8-LD-3: S3 gets its G5 through its own tasks and analysis PR). **Done 2026-12-19** ([approval-record.md](approval-record.md), "G5 for slice S3 accepted").
  - #122 (r2 agreement) and #123 (`application.contract` interfaces) are merged. #122 merged 2026-12-19.
  - D's `TransactionKeyLock` is on `main` (`platform.persistence.lock`, namespace `student-residency`). **Checked 2026-12-17: on `main`.**
  - **Merge gate, not a start gate:** D's `AssignmentOverlapProbe` implementation is on `main` before the S3 PR merges. Contract r2 §6 allows no production fake, so the submission handler has no bean to run with until then. Code and tests can be written before it, with a test-scope double.
  - OPEN-02: A's `ProfileEvidence` (C-02) is now on `main` (`student.contract.ProfileEvidence`). Ask the lead whether 002-08 moves into S3 or stays with S4. Until then 002-08 stays out of scope.
  - Frontend lead: the student DTOs (`OwnApplication`, `OwnApplicationPage`, the submit and edit bodies) are frozen before the endpoints ship (constitution §VI). Record the freeze in [approval-record.md](approval-record.md). **Done 2026-12-19:** frozen as in http-api "Student DTOs (S3)".
- [x] T028 Create branch `feat/s2-applications-s3` from `main`. Stage only `application` module files, `specs/013-s2-applications/**` and B's rows in `docs/traceability/registry.json`. **Done** (stacked on #131, then main merged in).
- [x] T029 Apply the US-S2-F13-002 and 003 part of [registry-delta.json](registry-delta.json) to `docs/traceability/registry.json`, with each AC's `approval_ref` from the spec. Run `trace.py validate --source-prefix backend/docs/ --strict`. Never run `trace.py lock`. **Done** in #139.

## Phase 7: Persistence and domain

### Tests first

- [x] T030 [P] [US2] Write `test/…/modules/application/domain/ApplicationTest.java` (unit, no Spring):
  - a new application is SUBMITTED, with `submittedAt == applicationTime` and revision 1;
  - `stayStart > stayEnd` is refused (`VALIDATION_FAILED`), and dates outside the intake give `STAY_OUTSIDE_INTAKE` (002-04);
  - an edit keeps `submittedAt`, sets `applicationTime` to the edit time and increments the revision (004-01);
  - an edit of APPROVED goes to UNDER_REVIEW (004-02);
  - withdrawal of SUBMITTED, UNDER_REVIEW or unallocated APPROVED gives WITHDRAWN with an optional reason (004-04); withdrawal of REJECTED or WITHDRAWN gives `APPLICATION_STATE_CONFLICT`;
  - an edit or withdrawal with `allocatedAt` set gives `APPLICATION_ALLOCATED` (domain part of 004-03 and 004-05).
- [x] T031 [P] Extend `ApplicationSchemaIT` only if T032 needs a mapping the schema test does not yet prove. Do not change any changeset. **Not needed:** JDBC adapters, no new mapping.

### Implementation

- [x] T032 [P] Create `ApplicationEntity` and `ApplicationRevisionEntity` with their Spring Data repositories in `infrastructure/persistence/{entity,jpa}`, mapped to the existing tables. `ddl-auto: validate` must pass. The reference comes from `application_reference_seq` as `APP-{yyyy}-{000000}`. **Changed:** done with JDBC adapters (`ApplicationWriteRepositoryAdapter`, `ApplicationReadRepositoryAdapter`), as in housing; no JPA entity.
- [x] T033 Create `domain/Application.java` with the rules of T030, reusing `ApplicationState` and `StayRange`. Add `// TRACE:` comments with the AC IDs.
- [x] T034 [P] Add `AppealStatus` (PENDING, UPHELD, DISMISSED) to `domain/`, and the S3 codes to `ApplicationError`: `INTAKE_NOT_OPEN`, `STUDENT_NOT_ELIGIBLE`, `STAY_OUTSIDE_INTAKE`, `APPLICATION_ACTIVE_EXISTS`, `ASSIGNMENT_STAY_OVERLAP`, `APPEAL_PENDING`, `APPLICATION_REVISION_CHANGED` (`APPLICATION_STATE_CONFLICT` and `APPLICATION_ALLOCATED` are already there). `APPLICATION_STAY_OVERLAP` is not used: AR-F13-10 dropped the cross-intake check.
- [x] T035 Create the ports and adapters: `application/port/read/ApplicationReadRepository` with `OwnApplicationRow`; `domain/repository/write/ApplicationWriteRepository` (insert, lock FOR UPDATE by id, update, insert revision, "active application of the student in the intake", "pending appeal of the student in the intake"). Read handlers never depend on a write repository.

**Checkpoint:** `ApplicationTest` and `ApplicationSchemaIT` pass.

## Phase 8: Submission (US-S2-F13-002)

### Tests first

- [x] T036 [US2] Write `test/…/modules/application/api/ApplicationSubmitIT.java` (HTTP, PostgreSQL), tagged `AC-S2-F13-002-01` to `-05` and `-002-09`. Each refusal checks that no application, revision or audit row is written. Cases:
  - a valid submission gives 201 with reference, `submittedAt`, claims and preferences; no `room_assignment` row exists (002-01);
  - Inactive account, profile not approved, and each of ON_LEAVE, GRADUATED, WITHDRAWN and blank enrollment give `STUDENT_NOT_ELIGIBLE` with the failed gate in `details` (002-02);
  - unpublished, cancelled, not yet open, at exactly `closesAt` and after give `INTAKE_NOT_OPEN`; one instant before `closesAt` is accepted, using a fixed `Clock` (002-03, and the submission side of 001-03);
  - dates equal to, inside and one day outside the intake's stay range (002-04);
  - a second active application in the intake gives `APPLICATION_ACTIVE_EXISTS`; after withdrawal or rejection a new one is accepted (002-05);
  - a pending appeal in the intake gives `APPEAL_PENDING` (002-09; the appeal row is inserted by the test, appeals are filed in S4).
- [x] T037 [US2] Write `test/…/modules/application/api/ApplicationSubmitRaceIT.java`, tagged `AC-S2-F13-002-07`: two threads behind a latch submit for the same student and intake; exactly one 201 and one `APPLICATION_ACTIVE_EXISTS` (or `CONCURRENT_RETRY`), and one row.
- [x] T038 [US2] Write the probe wiring test with a test-scope `AssignmentOverlapProbe` double: when the double answers `true`, the submission gives `ASSIGNMENT_STAY_OVERLAP` and writes nothing. Do not tag 002-06; it stays `blocked` until it runs against D's implementation. **Changed:** #131 was on `main` first, so the tests (`ApplicationSubmitIT`) run against D's real probe and carry the 002-06 tag: both ends, CHECKED_IN, ended assignments and an edit.

### Implementation

- [x] T039 [US2] Create `application/application/ManageApplicationHandler.submit` in a `TransactionTemplate`, with the locks of plan "Transactions and locks" row Submit, in this order:
  1. `StudentEligibility.readLocked(accountId)`; refuse unless `eligibleForAccommodation()`;
  2. read the intake (published intakes do not change, Q8-B-2); check the window against the `Clock` and the stay range;
  3. `TransactionKeyLock.lock("student-residency", accountId)`;
  4. fresh queries after the lock: no active application in the intake, no pending appeal in the intake, `AssignmentOverlapProbe.hasOverlappingAssignment` is `false`;
  5. insert the application and revision 1, and audit through `AuditRecorder`.
- [x] T040 [US2] Create `api/MeApplicationController` `POST /api/me/applications` with request and response DTOs under `api/request` and `api/response`, as frozen in T027. Requires classification STUDENT. Add the route to `support/OpenApiContractSupport`.

**Checkpoint:** T036 to T038 pass.

## Phase 9: Own reads (US-S2-F13-003)

- [x] T041 [US3] Write `test/…/modules/application/api/ApplicationReadIT.java`, tagged `AC-S2-F13-003-02`, and `AC-S2-F13-003-01` only for the fields S3 has:
  - the list and detail show reference, intake, status, dates, preferences, claims, `submittedAt`, `applicationTime` and `revision`; score, decision and appeal are empty until S4;
  - `queuePosition` is `null` and `positionMayChange` is `true` until S5. 003-01 stays partly proven; note it in the PR;
  - another student's id gives the same 404 as a missing id; no response holds another applicant's identity, evidence or score;
  - paginated envelope: `page` from 0, `size` 20, maximum 100, newest `submittedAt` first, then `reference`.
- [x] T042 [US3] Create `application/application/ReadApplicationHandler` and `GET /api/me/applications`, `GET /api/me/applications/{applicationId}` on `MeApplicationController`, filtered by the caller's account id in the query, not after it.

## Phase 10: Edit, withdraw, reapply (US-S2-F13-004)

### Tests first

- [x] T043 [US4] Write `test/…/modules/application/api/ApplicationEditIT.java`, tagged `AC-S2-F13-004-01` and `-004-02`:
  - an edit before `closesAt` passes the submission checks, excluding itself from the duplicate check; `applicationTime` changes, `submittedAt` stays and a revision row is added;
  - an edit of an APPROVED application gives UNDER_REVIEW (004-02; the approval is set by the test, reviews come in S4);
  - a stale `revision` gives `APPLICATION_REVISION_CHANGED` and changes nothing;
  - an edit at or after `closesAt` gives `INTAKE_NOT_OPEN` and changes nothing (closure part of 004-03; do not tag 004-03 yet).
- [x] T044 [US4] Write `test/…/modules/application/api/ApplicationWithdrawIT.java`, tagged `AC-S2-F13-004-04` and `-004-06`:
  - withdrawal with and without a reason, also after `closesAt` and after approval; history is kept;
  - a withdrawn or rejected application cannot be withdrawn again (`APPLICATION_STATE_CONFLICT`);
  - after withdrawal, a new submission to the same open intake gets its own reference and time and inherits nothing (004-06).

### Implementation

- [x] T045 [US4] Add `edit` and `withdraw` to `ManageApplicationHandler`, with the locks of plan rows Edit (`readLocked` → `intake` FOR SHARE → `application` FOR UPDATE → per-student key) and Withdraw (`application` FOR UPDATE only). Check ownership after the lock and answer 404 for a foreign id. Audit each success.
- [x] T046 [US4] Add `PATCH /api/me/applications/{applicationId}` and `POST /api/me/applications/{applicationId}/withdraw` to `MeApplicationController` and to the OpenAPI contract test.

## Phase 11: Authorization and audit (US-S2-F13-009)

- [x] T047 [US9] Extend the authorization tests with every `/api/me/applications` endpoint, tagged `AC-S2-F13-009-02`: staff accounts get 403, no session gives 401, unsafe methods without `X-XSRF-TOKEN` give 403.
- [x] T048 [US9] Write `test/…/modules/application/application/ApplicationAuditIT.java`, tagged `AC-S2-F13-009-03`: one audit entry per successful submit, edit and withdraw with actor, time, target and old and new values; a refused command writes no business row. **Done** as `api/ApplicationAuditIT.java`.

## Phase 12: Close-out

- [x] T049 Update `docs/traceability/registry.json` with the S3 tests in the same PR, and change to `ready` only the ACs whose every clause S3 proves. Run `trace.py validate --source-prefix backend/docs/ --strict`. **Done:** US-002 and 003 added; 003-01 is linked but its queue position waits for S5.
- [x] T050 Run `./mvnw spotless:apply`, then `./mvnw verify`. Paste the counts into the PR, together with `git diff --name-only origin/main -- backend/src/main/resources/db/changelog/`, which must be empty. **Done:** 630 unit + 795 IT, SpotBugs 0 (#139).
- [x] T051 Update [plan.md](plan.md) "Delivery slices" and the spec's "Gate status" (G3, G5, G7 to G9) with what S0 to S3 delivered. This also closes T026. **Done** in this PR.

## Dependencies (S3)

- T027 blocks every S3 task; T028 and T029 come before code.
- Phase 7 blocks Phases 8 to 10. Phases 9 and 10 can run in parallel after Phase 8's handler (T039) exists.
- The S3 PR merges only after D's probe is on `main` (T027).
- T049 to T051 come last.

---

# Slice S4: review and appeal decisions

**Goal:** Accommodation Staff list, read, approve and reject applications; the system rejects what is left unreviewed at the review deadline; students appeal a rejection once and staff decide it finally.

**Scope:**

| Story | ACs that S4 proves | Partly, or later |
| --- | --- | --- |
| US-S2-F13-005 `[US5]` | 005-02, 005-06, 005-07, 005-08 | 005-01, 005-03, 005-05 only if OPEN-02 is closed for them at T052; 005-04 stays `blocked` (needs a change notice from A, S4-H2) |
| US-S2-F13-008 `[US8]` | 008-01, 008-03, 008-04, 008-07 | 008-05 and 008-06: record part only, the queue part comes with S5; 008-02 stays `blocked` (OPEN-07) |
| US-S2-F13-004 `[US4]` | — | 004-07: the review side (stale `revision`); the claim side waits for S5 |
| US-S2-F13-009 `[US9]` | 009-02 and 009-03 for review and appeal endpoints | — |

**No new table.** S4 uses `004-application-review.xml`, `005-application-appeal.xml` and `009-system-rejection.xml`. Appeal files (008-02) need a new table and the architect's G6 (OPEN-07); they are not in S4.

## Phase 13: Entry gate (S4)

- [X] T052 Confirm each entry criterion below and record the evidence in the PR. If any is missing, stop and report it. **Done 2026-12-20:** G5 and the DTO freeze recorded in [approval-record.md](approval-record.md); #140 and #141 merged; `ProfileEvidence` is on `main` but S4-H1 is still open, so `evidence_refs` is stored only as staff send it and 005-01, 005-03, 005-05 stay untagged; S4-H3 (architect) is still open: the uphold uses the plan order and the PR asks the architect.
  - G5 for S4: a human reviewer accepts this part of `tasks.md` and the S4 part of [analysis-report.md](analysis-report.md).
  - #140 (S3 close-out) is merged.
  - OPEN-02: A's `ProfileEvidence` (C-02) is on `main`. The lead confirms which of 002-08, 005-01, 005-03, 005-05 and 008-05 (record part) leave `blocked` (S4-H1). Until then S4 records `evidence_refs` as an empty list and those ACs stay untagged.
  - Architect: the uphold lock order (`readLocked` before `application` FOR UPDATE, plan "Decide appeal") replaces the table of 14 AR-6 (S4-H3).
  - Frontend lead: the staff DTOs and the appeal request of [contracts/http-api.md](contracts/http-api.md) "Staff DTOs (S4)" are frozen before the endpoints ship (constitution §VI).
- [X] T053 Create branch `feat/s2-applications-s4` from `main`. Stage only `application` module files, `specs/013-s2-applications/**` and B's rows in `docs/traceability/registry.json`.
- [X] T054 Add US-S2-F13-005 and 008 and their linked ACs to `docs/traceability/registry.json` with each AC's `approval_ref`. Run `trace.py validate --source-prefix backend/docs/ --strict`. Never run `trace.py lock`. **Done:** US-S2-F13-005 added; 005-02, 005-06, 005-07, 005-08, 008-03, 008-04, 008-07 added (`ready`, PO-F13-01, 06 or 08).

## Phase 14: Domain

### Tests first

- [X] T055 [P] [US5] Write `test/…/domain/ReviewDecisionTest.java` (unit):
  - approval needs status SUBMITTED or UNDER_REVIEW, gives APPROVED, score = `disabilityPoint + hardshipPoint` (0 to 2); a point for a category the application does not claim is refused (400);
  - rejection needs a nonblank reason (at most 1000 characters) and sets `appealOpenUntil` with `AppealDeadline` (008-01);
  - any other status gives `APPLICATION_STATE_CONFLICT`; a stale `revision` gives `APPLICATION_REVISION_CHANGED` (005-07);
  - the automatic rejection has no reviewer, the reason "Quá hạn xét duyệt", `decidedAt` = review deadline (005-08).
- [X] T056 [P] [US8] Write `test/…/domain/AppealTest.java` (unit): one appeal per rejection; refused at or after `appealOpenUntil` (`APPEAL_WINDOW_CLOSED`, with the 24 Nov 07:00 → 2 Dec 00:00 example); blank reason refused; a decided appeal cannot be decided again (`APPEAL_DECIDED`); uphold after the intake's allocation closing instant still corrects the record (008-06 record part).

### Implementation

- [X] T057 Create `domain/ReviewDecision.java` and `domain/Appeal.java` with the rules of T055 and T056; extend `Application` with `approve`, `reject`, `rejectAtDeadline` and `applyUpheldAppeal`. Add `// TRACE:` comments. **Done with other names:** `Application.decide(ReviewResult)` and `applyUpheldAppeal()`; `ReviewDecision.approve`, `reject` and `rejectAtDeadline`. Every decision raises the revision (data-model.md), so a student command on the reviewed content is refused.
- [X] T058 [P] Add the S4 codes to `ApplicationError`: `STUDENT_NOT_STUDYING`, `REVIEW_CLOSED` (005-06, new, see http-api), `APPEAL_WINDOW_CLOSED`, `APPEAL_EXISTS`, `APPEAL_DECIDED`.
- [X] T059 Extend `ApplicationWriteRepository` and its JDBC adapter: insert a review row; latest review of an application; lock an appeal FOR UPDATE; insert and update an appeal; "unreviewed applications of intakes whose review deadline has passed", locked FOR UPDATE SKIP LOCKED in batches. Read ports for staff live in `application/port/read` (read handlers never depend on a write repository). Reviews are ordered by `application_revision`, so decisions taken at the same instant stay in order.

## Phase 15: Staff review (US-S2-F13-005)

### Tests first

- [X] T060 [US5] Write `test/…/api/ApplicationReviewIT.java`, tagged `AC-S2-F13-005-02`, `-005-06`, `-005-07` and `AC-S2-F13-004-07` only if its claim part is split out (else untagged):
  - approve with points gives APPROVED with the score; reject with a reason gives REJECTED with `appealOpenUntil`; the student's `OwnApplication.decision` shows the result (003-01 decision part);
  - approval of a non-STUDYING student gives `STUDENT_NOT_STUDYING`; rejecting the same application is accepted (005-02);
  - a review after `closesAt` and before `reviewDeadline` is accepted; at and after `reviewDeadline` it gives `REVIEW_CLOSED` (005-06);
  - a decision with the `revision` the student has since edited or withdrawn gives `APPLICATION_REVISION_CHANGED` and writes nothing (005-07);
  - a decision on APPROVED, REJECTED or WITHDRAWN gives `APPLICATION_STATE_CONFLICT`.
- [X] T061 [US5] Write `test/…/api/ApplicationReviewRaceIT.java`: a student edit and a staff approval of the same revision run together; exactly one commits (005-07, 004-07 review side).
- [X] T062 [US5] Write `test/…/application/ReviewDeadlineJobIT.java`, tagged `AC-S2-F13-005-08`: at the deadline every SUBMITTED and UNDER_REVIEW application of the intake becomes REJECTED with the reason, no reviewer, `decidedAt` = deadline and `appealOpenUntil` from the deadline's date; APPROVED, REJECTED and WITHDRAWN are unchanged; a second run changes nothing; other intakes are untouched.
- [X] T063 [US5] Write `test/…/api/StaffApplicationReadIT.java` for `GET /api/applications` and `GET /api/applications/{id}`: filters `intakeId`, `status`; default sort `submittedAt,asc` then `reference`; the detail shows revisions, reviews (with reviewer) and the appeal.

### Implementation

- [X] T064 [US5] Create `application/review/ManageReviewHandler` (`approve`: `readLocked` → `application` FOR UPDATE; `reject`: `application` FOR UPDATE; plan "Approve / reject"), `ReadStaffApplicationHandler`, and `api/ApplicationReviewController` with the routes of http-api. Operation `ACCOMMODATION_APPLICATION_REVIEW`. Audit each decision.
- [X] T065 [US5] Create `application/review/ReviewDeadlineJob`: `@Scheduled(fixedDelay)` through `SingleRunJobs`, batches in their own transactions, the `Clock` for "now", audit through `AuditEntry.withoutAccount`.

## Phase 16: Appeals (US-S2-F13-008)

### Tests first

- [X] T066 [US8] Write `test/…/api/AppealFileIT.java`, tagged `AC-S2-F13-008-01` and `-008-03`: the student appeals with a reason before `appealOpenUntil`, even after `closesAt` → 201, one PENDING appeal, the application stays REJECTED and out of the queue; at `appealOpenUntil` → `APPEAL_WINDOW_CLOSED`; blank reason → 400; second appeal → `APPEAL_EXISTS`; another student's application → 404; an appeal against the automatic rejection works the same way (005-08).
- [X] T067 [US8] Write `test/…/api/AppealDecisionIT.java`, tagged `AC-S2-F13-008-04` and `-008-07`:
  - any Accommodation Staff member, including the original reviewer, upholds or dismisses; the decision records reviewer and time; a second decision gives `APPEAL_DECIDED` (008-04);
  - uphold writes a new review row with `via_appeal_id`, keeps the rejection and the appeal, and makes the application APPROVED (008-05 record part, untagged);
  - uphold after `allocationClosesAt` corrects the record and reopens nothing (008-06 record part, untagged; the queue part is proven in S5);
  - uphold of a non-STUDYING student gives `STUDENT_NOT_STUDYING` and changes nothing; dismissal is accepted (008-07);
  - `GET /api/appeals` filters by `status`, default sort `filedAt,asc` then `id`.

### Implementation

- [X] T068 [US8] Add `POST /api/me/applications/{id}/appeals` to `MeApplicationController` and `ManageAppealHandler.file` (`application` FOR UPDATE; plan "File appeal").
- [X] T069 [US8] Create `ManageAppealHandler.uphold` and `dismiss` (plan "Decide appeal": on uphold `readLocked` first, S4-H3), `ReadAppealHandler`, and `api/AppealController`. Operation `ACCOMMODATION_APPEAL_REVIEW`. Audit each decision. `ReadAppealHandler` is part of `ReadStaffApplicationHandler`.

## Phase 17: Authorization and audit (US-S2-F13-009)

- [X] T070 [US9] Write `test/…/api/ReviewAuthorizationIT.java`, tagged `AC-S2-F13-009-02`: every staff route refuses students and other staff roles (403), no session gives 401, unsafe methods without CSRF give 403; the appeal route refuses staff.
- [X] T071 [US9] Write `test/…/api/ReviewAuditIT.java`, tagged `AC-S2-F13-009-03`: one audit entry per approve, reject, automatic rejection, appeal filed, upheld and dismissed, with actor (none for the system), time, target and old and new values; a refused command writes no business row.

## Phase 18: Close-out (S4)

- [X] T072 Update the registry with the S4 tests in the same PR; change to `ready` only ACs whose every clause S4 proves. Run `trace.py validate --source-prefix backend/docs/ --strict`. **Done:** 008-06 and 004-07 stay untagged (queue and claim parts come with S5).
- [X] T073 Add the staff routes to `OpenApiContentIT` and to the exclusion lists of the older contract conformance tests. Run `./mvnw spotless:apply`, then `./mvnw verify`; paste the counts and an empty `git diff --name-only origin/main -- backend/src/main/resources/db/changelog/` into the PR.
- [X] T074 Update [plan.md](plan.md) "Delivery slices" and the spec's "Gate status" with what S4 delivered.

## Dependencies (S4)

- T052 blocks every S4 task; T053 and T054 come before code.
- Phase 14 blocks Phases 15 and 16. Phases 15 and 16 can run in parallel once T057 to T059 exist; T069 needs T064's review row writer.
- T072 to T074 come last.

---

# Slice S5: ranked queue and allocation claim

**Goal:** Accommodation Staff read one shared ranked queue; students see their position; 2.05 claims a candidate inside its own transaction through `AllocationClaim`; every ranking is kept so it can be reproduced.

**Scope:**

| Story | ACs that S5 proves | Partly, or later |
| --- | --- | --- |
| US-S2-F13-006 `[US6]` | 006-01 to 006-06 | 006-07 only if the lead closes OPEN-04 at T075 |
| US-S2-F13-007 `[US7]` | 007-01 to 007-04 if the lead closes OPEN-04 at T075 | Otherwise the claim ships with tests and the ACs stay untagged |
| US-S2-F13-003 `[US3]` | 003-01 (queue position) | — |
| US-S2-F13-004 `[US4]` | 004-03, 004-05, 004-07 (claim side) if OPEN-04 closes | — |
| US-S2-F13-008 `[US8]` | 008-06 (queue part) | 008-05 stays `blocked` (OPEN-02) |
| US-S2-F13-009 `[US9]` | 009-02 and 009-03 for the queue endpoint | — |

**Membership is derived on read** (R-05). After an intake's window closes, no timely application can return to SUBMITTED or UNDER_REVIEW: edits are refused (004-03) and 005-04 is `blocked`. So "every timely application has a result" can only become true and stay true, and the queue does not need a stored "ranked" flag (S5-M2). The history row needs the intake, which `queue_calculation` lacks (S5-H1).

## Phase 19: Entry gate (S5)

- [X] T075 Confirm each entry criterion and record the evidence in the PR. **Done 2026-12-22:** G5 and the queue DTO freeze (2026-12-20), S5-H1 and OPEN-04 (2026-12-22) in [approval-record.md](approval-record.md); #142 merged. If one is missing, stop and report it.
  - G5 for S5: a human reviewer accepts this part of `tasks.md` and the S5 part of [analysis-report.md](analysis-report.md).
  - The S4 PR is merged.
  - Frontend lead: `QueueEntry` and `QueueEntryPage` of [contracts/http-api.md](contracts/http-api.md) "Queue DTOs (S5)" are frozen (S5-M1, constitution §VI).
  - Architect: `queue_calculation.intake_id` (S5-H1) is accepted, or the alternative recorded there is chosen.
  - Lead: OPEN-04 is closed (contract r2 agreed, interfaces and `TransactionKeyLock` on `main`), so 004-03, 004-05, 004-07, 006-07 and 007-01 to 007-04 can leave `blocked` (S5-H2). Without it those ACs stay untagged.
- [X] T076 Create branch `feat/s2-applications-s5` from `main`. **Done** as small PRs: `feat/s2-applications-s5-queue` (queue read), then the claim, then the history. Stage only `application` module files, `specs/013-s2-applications/**` and B's rows in `docs/traceability/registry.json`.
- [X] T077 Add US-S2-F13-006 and 007 and the ACs that T075 allows to `docs/traceability/registry.json`. Run `trace.py validate --source-prefix backend/docs/ --strict`. Never run `trace.py lock`. **Done** in the queue and claim PRs.

## Phase 20: Queue read (US-S2-F13-006)

### Tests first

- [X] T078 [P] [US6] Extend `test/…/domain/QueueOrderTest.java` (unit) if a case is missing: equal scores order by `applicationTime`, then `reference`; positions are 1-based and contiguous; a recalculation from stored entries gives the same order (006-05). **Already covered** by the S0 cases; contiguous positions are checked in T079.
- [X] T079 [P] [US6] Write `test/…/api/AllocationQueueIT.java` (PostgreSQL):
  - one list ordered by score, time and reference (006-01);
  - an intake whose window is closed, with an unreviewed timely application before its review deadline, is not listed; it is listed once the last one is decided, or at the review deadline (006-02);
  - withdrawn, UNDER_REVIEW, rejected and allocated applications are not listed; the others keep their relative order (006-03);
  - candidates leave at `allocationClosesAt`, exactly at the instant (006-06);
  - a candidate no longer STUDYING or Inactive stays with `blocked` set (contract §2);
  - no route changes a position: PUT, PATCH and POST on `/api/allocation-queue` give 405 or 404 (006-04).
- [X] T080 [P] [US6] Write `test/…/application/QueueCalculationIT.java`: the first ranking writes one `INITIAL_RANKING` row with the intake, the policy and the ordered entries, once; an approval or an upheld appeal while allocation is open writes a `REVIEW_DECISION` or `APPEAL_UPHELD` row; recomputing any row's entries with `QueueOrder` gives the stored order (006-05); the `INTAKE_RANKED` audit row is written once (notification-producer r1).
- [X] T081 [P] [US3] Extend `test/…/api/ApplicationReadIT.java`: `queuePosition` is the position in the shared queue while the application is in it, otherwise `null` (003-01).

### Implementation

- [X] T082 [US6] Add the queue query to a read port `application/port/read/AllocationQueueReadRepository` and its adapter: one ordered query over `accommodation_application` joined to `intake` with the membership rule of contract r2 §2 and T079; it uses index `ix_application_queue` and takes no lock. Read `blocked` through `StudentEligibility.readAll`.
- [X] T083 [US6] Create `application/allocationqueue/ReadAllocationQueueHandler.java` implementing `AllocationQueue` (`rankedCandidates(at)`) and the paged staff read (`ACCOMMODATION_APPLICATION_REVIEW`); `@Transactional(readOnly = true)`.
- [X] T084 [US6] Create `api/AllocationQueueController.java`: GET `/api/allocation-queue` with `PageQuery`, no `@Sortable` (the order is fixed), responses `QueueEntryResponse` per file. Add the route to `OpenApiContentIT` and the conformance exclusions as for S4.
- [X] T085 [US6] Add the history writer: a new changeset `010-queue-calculation-intake.xml` (only if T075 accepts S5-H1), `QueueCalculation` in the write repository, and the writes of T080. The first ranking is written by a job `application/allocationqueue/InitialRankingJob.java` (`SingleRunJobs`, `fixedDelay` as `ReviewDeadlineJob`, off in tests), which also writes `INTAKE_RANKED` with actor SYSTEM. Recalculation rows are written in the approving or upholding transaction after the decision.
- [X] T086 [US3] Fill `queuePosition` in `backend/src/main/java/vn/edu/hust/dmhust/modules/application/api/response/OwnApplicationResponse.java` from the queue read (003-01).

## Phase 21: Claim (US-S2-F13-007)

### Tests first

- [X] T087 [P] [US7] Write `test/…/application/AllocationClaimIT.java` (PostgreSQL), one test per row of contract r2 §7 that is B's:
  - a claim inside a transaction sets `allocated_at`, raises the revision and returns the claimed facts; edits and withdrawal are then refused with `APPLICATION_ALLOCATED` (007-01, 004-03, 004-05);
  - each failure code changes nothing: not found, revision, not approved, allocated, closed, Inactive, not STUDYING (007-02);
  - the clock exactly at `allocationClosesAt` after the lock is refused (007-02);
  - a claim without a transaction fails and changes nothing (007-01);
  - the caller's transaction rolls back after a claim: unallocated, same revision, in the queue (007-04);
  - a cancelled or allocated application does not return to the queue (006-07).
- [X] T088 [P] [US7] Write `test/…/application/AllocationClaimRaceIT.java`: two concurrent claims, one succeeds (007-03); a claim that waits for a competing claim past `allocationClosesAt` is refused (007-02); a student edit or withdrawal racing a claim gives one serial order and never an edited allocated application (004-07).

### Implementation

- [X] T089 [US7] Create `application/allocationqueue/ManageAllocationClaimHandler.java` implementing `AllocationClaim` as contract r2 §3: fail at once without an active transaction (`TransactionSynchronizationManager.isActualTransactionActive()`), `findForUpdate`, read the injected `Clock` after the lock, `StudentEligibility.read` (never `readLocked`), then `Application.claim(now)`; no transaction of its own. Add `APPLICATION_NOT_APPROVED`, `APPLICATION_ALREADY_ALLOCATED`, `ALLOCATION_CLOSED` and `ACCOUNT_INACTIVE` to `ApplicationError` if missing.
- [X] T090 [US7] Add `Application.claim(Instant now)` in `backend/src/main/java/vn/edu/hust/dmhust/modules/application/domain/Application.java` (state check, `allocatedAt`, revision++) with a unit test in `backend/src/test/java/vn/edu/hust/dmhust/modules/application/domain/ApplicationTest.java`. Write the `APPLICATION_CLAIMED` audit row in the caller's transaction (notification-producer r1).

## Phase 22: Upheld appeal and the queue (US-S2-F13-008)

- [X] T091 [US8] Extend `backend/src/test/java/vn/edu/hust/dmhust/modules/application/api/AppealDecisionIT.java`: an appeal upheld while allocation is open puts the application in the queue at its recalculated position; upheld after `allocationClosesAt`, the record is corrected and the application is not listed (008-06).

## Phase 23: Authorization (US-S2-F13-009)

- [X] T092 [P] [US9] Extend `backend/src/test/java/vn/edu/hust/dmhust/modules/application/api/ReviewAuthorizationIT.java`: the queue endpoint needs `ACCOMMODATION_APPLICATION_REVIEW` (403 otherwise) and returns no profile data (009-02, 009-03).

## Phase 24: Close-out (S5)

- [X] T093 Update `docs/traceability/registry.json` code and test links for S5. Run `trace.py validate --source-prefix backend/docs/ --strict`.
- [X] T094 Run `./mvnw spotless:apply`, then `./mvnw verify` with Docker; record the counts in the PR. Report each check as PASS, BLOCKED or NOT TESTED.
- [X] T095 Update `spec.md` (G7 to G9 rows, OPEN-04 if closed) and `plan.md` (S5 row).

## Dependencies (S5)

- T075 blocks every S5 task; T076 and T077 come before code.
- Phase 20 (queue read) comes before Phase 21's rollback test (it checks the queue) and Phase 22.
- T085's changeset waits for S5-H1. Without it, T080 and T085 move to a later PR and the rest of S5 goes ahead.
- T093 to T095 come last.

---

# Slice S6: outcomes and audit scope for 2.08

**Goal:** 2.08 reads each 2.04 review and appeal outcome exactly once through `ApplicationOutcomeFeed`, and filters 2.04 audit entries through `AccommodationAuditScope`, as [contracts/notification-producer.md](contracts/notification-producer.md) r1 sets out.

**Scope:**

| Story | ACs that S6 proves | Partly, or later |
| --- | --- | --- |
| US-S2-F13-009 `[US9]` | 009-04 if A accepts r1 and the lead closes OPEN-09 at T096 | Otherwise the feed ships with tests and 009-04 stays untagged |

A's interfaces are on `main` (`notification.contract.ApplicationOutcomeFeed`, `AccommodationAuditScope`, `OutcomeEvent`, `OutcomePage`). 2.08 looks them up through `ObjectProvider`, so nothing breaks while B's implementation is missing.

## Phase 25: Entry gate (S6)

- [X] T096 Confirm each entry criterion and record the evidence in the PR. If one is missing, stop and report it.
  - G5 for S6: a human reviewer accepts this part of `tasks.md` and the S6 part of [analysis-report.md](analysis-report.md).
  - S4 is merged (#142).
  - A accepts notification-producer r1, or names the changes (S6-H2).
  - Architect: the outcome table and the place of its position lock in the global order (S6-H1).
- [X] T097 Create branch `feat/s2-applications-s6` from `main` (as built: `-s6-audit`, then `-s6-outcomes`, stacked on the S5 PRs). Stage only `application` module files, `specs/013-s2-applications/**` and B's rows in `docs/traceability/registry.json`.

## Phase 26: Audit context (US-S2-F13-009)

- [X] T098 [P] [US9] Extend `backend/src/test/java/vn/edu/hust/dmhust/modules/application/api/ReviewAuditIT.java` and the S3 audit tests: every 2.04 audit row has domain `APPLICATION` and the role the actor used (`ACCOMMODATION_STAFF`, `STUDENT`, or `SYSTEM` for the job); `APPEAL_UPHELD` has `corrects_event_id` = the `APPLICATION_REJECTED` row it overturns (r1 §2).
- [X] T099 [US9] Add `application/ApplicationAudit.java`, as 2.05's `AccommodationAudit`, and write every 2.04 audit row through it with `AuditContext("APPLICATION", role, null, corrects)`.

## Phase 27: Audit scope (US-S2-F13-009)

- [X] T100 [P] [US9] Write `test/…/application/ApplicationAuditScopeIT.java`: `domain()` is `APPLICATION`; `inScope` returns exactly the ids of `APPLICATION` rows for any Active Accommodation Staff member (rule "all", F13-BA-01); `recordInScope` is true for an existing `APPLICATION`, `APPEAL` or `INTAKE` and false otherwise.
- [X] T101 [US9] Implement `infrastructure/notification/ApplicationAuditScopeAdapter.java` (`AccommodationAuditScope`), read only, no lock.

## Phase 28: Outcome feed (US-S2-F13-009)

- [X] T102 [P] [US9] Write `test/…/application/ApplicationOutcomeFeedIT.java`:
  - an approval, a rejection, the automatic rejection and an appeal decision each write one event in their own transaction, with `recordedAt` = the decision time (009-04);
  - the kinds are exactly those of the producer contract (`specs/017-s2-notifications-reports/contracts/producer-contracts.md`, [DEC17] X-1): `APPLICATION_APPROVED`, `APPLICATION_REJECTED` (also for the automatic rejection) and `APPEAL_DECIDED` (uphold or dismiss); `studentAccountId` is the owner, `recordType` and `recordRef` point at the application or appeal, and no event carries a reason or score;
  - a refused or rolled-back command writes none;
  - `readAfter` returns events above a position, ascending, at most `limit`, and `highestPosition` as the contract says;
  - positions are gapless under concurrent decisions (two threads, many rounds).
- [X] T103 [US9] Add the outcome table in a new changeset (only after S6-H1), the writer in `backend/src/main/java/vn/edu/hust/dmhust/modules/application/domain/repository/write/ApplicationWriteRepository.java` and its adapter, and the calls in `ManageReviewHandler` and `ManageAppealHandler` as the last write of each transaction.
- [X] T104 [US9] Implement `infrastructure/notification/ApplicationOutcomeFeedAdapter.java` (`ApplicationOutcomeFeed`): a snapshot read, no lock.

## Phase 29: Close-out (S6)

- [X] T105 Update the registry, run `trace.py validate --source-prefix backend/docs/ --strict`, `./mvnw spotless:apply` and `./mvnw verify`; record the counts in the PR. Update `spec.md` (OPEN-09) and `plan.md` (S6 row).

## Dependencies (S6)

- T096 blocks every S6 task. Phase 26 and Phase 27 need no schema change and can ship before Phase 28 if S6-H1 is late.
- T105 comes last.

---

# Tasks, slice S7: profile evidence (002-08, 005-01, 005-03, 005-05, 008-05)

**G5 PASS 2026-12-27**, with the recommended answers to S7-H1 to S7-H3 ([approval-record.md](approval-record.md)). T106 passed 2026-12-28.

| Story | ACs that S7 proves | Partly, or later |
| --- | --- | --- |
| US-S2-F13-002 `[US2]` | 002-08 | — |
| US-S2-F13-005 `[US5]` | 005-01, 005-03, 005-05 | 005-04 stays `blocked` (S4-H2, a change notice from A) |
| US-S2-F13-008 `[US8]` | 008-05 | 008-02 stays `blocked` (OPEN-07, appeal files) |

**No new table.** `application_review.evidence_refs` exists. Files are read only through A's `student.contract.ProfileEvidence`.

## Phase 30: Entry gate (S7)

- [X] T106 Confirm each entry criterion and record the evidence in the PR. If one is missing, stop and report it. **Done 2026-12-28** ([approval-record.md](approval-record.md)).
  - G5 for S7: a human reviewer accepts this part of `tasks.md` and the S7 part of [analysis-report.md](analysis-report.md).
  - Lead: the five ACs leave `blocked` (S4-H1) and the evidence rule for a point (S7-H2).
  - Lead and frontend lead: the category of a file (S7-H1) and the two staff evidence routes (S7-H3) are frozen in [contracts/http-api.md](contracts/http-api.md).
  - ~~The S5 and S6 PRs are merged.~~ Changed 2026-12-28 by the reviewer: they are open with green CI and S7 is stacked on them (#194 to #199).
- [X] T107 Add 002-08, 005-01, 005-03, 005-05 and 008-05 to `docs/traceability/registry.json` as `ready` with their `approval_ref`; run `trace.py validate --source-prefix backend/docs/ --strict`.

## Phase 31: Evidence at submission (US-S2-F13-002)

- [X] T108 [P] [US2] Extend `backend/src/test/java/vn/edu/hust/dmhust/modules/application/api/ApplicationSubmitIT.java` and `ApplicationEditIT.java`: each claimed category needs a current file; a missing one gives the frozen error and writes nothing; a removed file does not count; no claim needs no file (002-08).
- [X] T109 [US2] Check `ProfileEvidence.asOf(student, now)` in `ManageApplicationHandler.submit` and `edit`, right after `readLocked`, so the student row stays the first lock. As built: the files are read there and compared with the claims after the window and stay checks (`ApplicationEvidence`).

## Phase 32: Evidence in decisions (US-S2-F13-005, US-S2-F13-008)

- [X] T110 [P] [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/application/api/ReviewEvidenceIT.java`:
  - the review keeps the file references and versions used, and still names them after the student replaces the files (005-01);
  - each supported category gives one point, an unsupported claim gives zero and does not reject by itself (005-03);
  - after the window closes only versions current at the closing instant are accepted; before it, versions current now (005-05);
  - a reference of another student, or not current at the cutoff, is refused and writes nothing.
- [X] T111 [P] [US8] Extend `AppealDecisionIT.java`: an uphold may use files saved after the window closed; the first decision and its references are kept, the position is recalculated and no allocation changes (008-05).
- [X] T112 [US5] Check references against `asOf(student, cutoff)` in `ManageReviewHandler.approve` (cutoff = the earlier of now and `closes_at`) and `ManageAppealHandler.uphold` (cutoff = now), after `readLocked`.

## Phase 33: Staff read of the files (US-S2-F13-005)

- [X] T113 [P] [US5] Write `ReviewEvidenceReadIT.java`: staff list and open the files of an application they review; other roles get 403; a file of another student gives 404; the content is sent as an attachment with its stored type and `nosniff`.
- [X] T114 [US5] Add the two routes of S7-H3 to the staff controller, over a `ReadApplicationEvidenceHandler`.

## Phase 34: Close-out (S7)

- [X] T115 Update the registry, `spec.md` (OPEN-02), `plan.md` and `data-model.md` (`evidence_refs`); run `trace.py validate --source-prefix backend/docs/ --strict`, `./mvnw spotless:apply` and `./mvnw verify`; record the counts in the PR.

## Dependencies (S7)

- T106 blocks every S7 task. Phases 31 and 32 are independent; Phase 33 needs only S7-H3. T115 comes last.

---

# Tasks: S2-F13 slice S8 (2026-12-28)

| Story | ACs that S8 proves |
| --- | --- |
| US-S2-F13-005 `[US5]` | 005-04 |
| US-S2-F13-008 `[US8]` | 008-02 |

## Phase 35: Entry gate (S8)

- [X] T116 Record A's answer (S4-H2), the architect's G6 and the reviewer's word in [approval-record.md](approval-record.md); add 005-04 and 008-02 to `docs/traceability/registry.json` as `ready`.

## Phase 36: Review again after a file changes (US-S2-F13-005)

- [X] T117 [P] [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/modules/application/api/EvidenceChangeIT.java`, through the profile routes: an upload, a replacement and a removal in a claimed category send an Approved, unallocated application of an open window back to UnderReview with a new application time and revision; the review and its references stay; an unclaimed category, another status, an allocated application and a closed window change nothing; a refused upload changes nothing.
- [X] T118 [US5] Add `student.contract.ProfileEvidenceChanged` and call it from `ManageProfileEvidenceHandler.upload` and `withdraw`.
- [X] T119 [US5] Implement it in `application` (`ManageEvidenceChangeHandler`), with the `APPLICATION_RETURNED_TO_REVIEW` audit row of [contracts/notification-producer.md](contracts/notification-producer.md).

## Phase 37: Files with an appeal (US-S2-F13-008)

- [X] T120 Changeset `backend/src/main/resources/db/changelog/application/012-appeal-file.xml`.
- [X] T121 [P] [US8] Write `AppealAttachmentIT.java`: with and without files; count, size, type and empty file refused with nothing stored; staff list and open them; other roles 403; a file of another appeal 404.
- [X] T122 [US8] Store the files in `ManageAppealHandler.file`; the multipart form of the student route.
- [X] T123 [US8] The two staff routes over a `ReadAppealFileHandler`.
- [X] T124 Raise `spring.servlet.multipart.max-request-size` to hold 5 files; the size of one file stays.

## Phase 38: Close-out (S8)

- [x] T125 Registry, `spec.md`, `plan.md`; `trace.py validate --source-prefix backend/docs/ --strict`, `./mvnw spotless:apply` and `./mvnw verify`.

## Dependencies (S8)

- T116 blocks every S8 task. Phases 36 and 37 are independent, one PR each.
