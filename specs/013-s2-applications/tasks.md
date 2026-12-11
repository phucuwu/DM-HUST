# Tasks: S2-F13, slices S0 to S2 (schema, intake, domain rules)

**Input:** [plan.md](plan.md), [spec.md](spec.md) revision 2, [data-model.md](data-model.md), [research.md](research.md) R-01 to R-12, [contracts/http-api.md](contracts/http-api.md), [contracts/allocation-queue.md](contracts/allocation-queue.md) r2, [quickstart.md](quickstart.md).

**Status:** DRAFT. No task may start before T001 passes. The ACs in scope are `draft` until the PO accepts them (Q1).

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

- [ ] T001 Confirm that each entry criterion below is recorded as a human decision, in [approval-record.md](approval-record.md) or a numbered record under `backend/docs/reviews/sprint2/`. If any is missing, stop and report it.
  - ~~The PO accepts the ACs in scope (Q1, PO-F13-01 to PO-F13-05)~~ **Done 2026-12-08:** [approval-record.md](approval-record.md) PO-F13-01 to 05; each AC carries its `approval_ref` in the spec.
  - ~~**Hold from the BA (F13-BA-04, 2026-12-08):**~~ **Lifted by the BA 2026-12-09 (F13-BA-16).** Was: the intake is not coded until the BA's refined documents arrive (spec OPEN-13). Until then: no `001-intake.xml`, no intake entity (T006 001, T007), and no Phase 4 (T014 to T023). S0 waits with them, because every other table refers to `intake`. The pure domain rules of S2 (T009, T010, T012, T013 without `StayRange.within`) can start.
  - **2026-12-09:** the BA answered F13-BA-07 to 15; the intake ACs are rewritten as revision 4 (`draft`). The hold stays until the BA lifts it and the PO accepts revision 4 (spec Q9, Q10). Phase 4 tasks then change: review deadline (001-05), one intake at a time (001-06), cancellation (001-07), and new tasks for the automatic rejection job (005-08) and the first-ranking trigger (006-02). The two new `intake` columns need the architect's G6 re-check first. **2026-12-09:** PO accepted revision 4 (PO-F13-06 to 08); G6 OPEN for the columns (AR-F13-09); the EXCLUDE constraint is dropped (AR-F13-10).
  - **2026-12-09, later:** go-ahead from B ("Bắt đầu được rồi", [approval-record.md](approval-record.md) last section; BA to confirm in Q10). S0 starts on `feat/s2-applications-s0`, stacked on `chore/s2-lead-deliveries` for the L-10 master include, with the G6-approved tables only.
  - ~~The architect records G2 and G6~~ **Done 2026-12-07:** G2 and G6 OPEN (`backend/docs/reviews/sprint2/14-approval-record-s2-f13.md`; `04-design-gate.md`).
  - `chore/s2-lead-deliveries` is on `main`: L-4 operation catalog, L-10 changelog order, L-11 `btree_gist`, L-12 `ContentionRetry`.
  - D's `TransactionKeyLock` (C-14) is on `main`, or S0 to S2 do not use it. S0 to S2 do not take the per-student key; S3 does.
- [ ] T002 Create branch `feat/s2-applications` from `main` once `docs/s2-f13-r2` is merged. Check `git branch --show-current` before every commit. Stage only `application` module files, `changelog/application/**`, `specs/013-s2-applications/**` and B's rows in `docs/traceability/registry.json`.
- [ ] T003 Apply the S0 to S2 part of [registry-delta.json](registry-delta.json) to `docs/traceability/registry.json`: US-S2-F13-001 and 009, and their ACs with the PO's `approval_ref`. Run `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`. Never run `trace.py lock`. **Partly done 2026-12-08:** feature S2-F13, US-S2-F13-004, 006 and 008, and the five ACs that S2 links (004-02, 004-04, 006-01, 006-05, 008-01).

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
- [ ] T008 [P] Create the domain enums in `main/…/modules/application/domain/`: `ApplicationStatus` (SUBMITTED, UNDER_REVIEW, APPROVED, REJECTED, WITHDRAWN), `ReviewResult`, `AppealStatus`, `QueueTrigger`, `PriorityCategory` (DISABILITY, FINANCIAL_HARDSHIP), and `ApplicationError` with the codes of [contracts/http-api.md](contracts/http-api.md) "Error codes". **Partly done 2026-12-08:** `ApplicationStatus` and `ReviewResult`; the others come with their first use.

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

  The role-grant AC 009-01 stays `blocked` until the catalog is on `main`. When it is, add its tag here.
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

- [ ] T024 Update `docs/traceability/registry.json` for the tests of T009 to T018 in the same PR (AGENTS.md rule 6). Then run `trace.py validate --source-prefix backend/docs/ --strict` and the traceability self-tests if `tools/traceability/` changed.
- [ ] T025 Run `./mvnw spotless:apply`, then `./mvnw verify`. Paste the counts into the PR, together with:
  - `git diff --name-only origin/main -- backend/src/main/resources/db/changelog/`, which must list only `application/**`;
  - the G6 record that allowed it.
- [ ] T026 Update [plan.md](plan.md) "Delivery slices" and the spec's "Gate status" with what S0 to S2 delivered. Change no AC status that S3 to S5 still need to prove.

## Dependencies

- T001 blocks everything; T002 and T003 come before code.
- S0 (T004 to T008) blocks S1 and S2.
- S2 (T009 to T013) and S1 (T014 to T023) are independent after S0 and can run in parallel.
- T024 to T026 come last.
