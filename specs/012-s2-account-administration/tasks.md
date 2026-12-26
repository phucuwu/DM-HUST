# Tasks: S2-F12, slice S1 (student eligibility contract C-01)

**Input:** [plan.md](plan.md), [spec.md](spec.md) revision 5, [research.md](research.md) R-01 to R-06, [data-model.md](data-model.md) section 0, [contracts/student-eligibility.md](contracts/student-eligibility.md) r1.1, [quickstart.md](quickstart.md) "Slice S1".

**Scope:** slice S1 only. It covers AC-S2-F12-009-02 and AC-S2-F12-009-03 under US-S2-F12-009 (label `[US9]`). Both are `ready` (`06-approval-record-s2-f12.md` PO-1). The other slices (S2 to S10) get their own `tasks.md` revision when their entry criteria are met ([plan.md](plan.md) section 8).

**Tests are required.** Constitution §VII and §VIII require executable tests per AC, and §V requires a real concurrent PostgreSQL test. Test tasks come before implementation, and each must fail first.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an unfinished task).
- **[US9]**: user story US-S2-F12-009.

## Path Conventions

Paths are repository-relative. Production code lives under `backend/src/main/java/vn/edu/hust/dmhust/`, and tests under `backend/src/test/java/vn/edu/hust/dmhust/`. The task lines shorten these to `main/…/` and `test/…/`.

---

## Phase 1: Setup and entry gate

**Purpose:** confirm that code may start, and prepare the branch and the shared test helper.

- [x] T001 Confirm that the S1 entry criteria of `specs/012-s2-account-administration/plan.md` section 10 are recorded. Each needs a human decision written in a numbered record under `backend/docs/reviews/sprint2/`:
  - B's and D's review of C-01 r1 (X-1);
  - the lead's review of `AccountStatusQuery`;
  - the repository owner's decision on constitution draft 2.3.0 (§V lock order).

  If any is missing, stop here and report it; do not start T004. Record the outcome in the revision table of `specs/012-s2-account-administration/contracts/student-eligibility.md` section 9.

  **Done 2026-12-06:** all three are recorded in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` (X-1, L-1, O-1) and in the contract's revision table. The architect left G2 PENDING REVIEW/BLOCKED (07 AR-1 (1)), and G6 does not apply to S1 if its diff adds no schema (07 AR-1 (2)). Code starts only once the architect's G2 verdict allows it. **Update:** G2 OPEN and G6 not applicable for S1 (`backend/docs/reviews/sprint2/08-approval-record-s2-f12.md`, AR-2 and AR-3). The PR must show no `db/changelog/**` file, and `ddl-auto: validate` must pass.
- [x] T002 Create branch `feat/s2-f12-eligibility`, from `main` once `docs/s2-f12-spec` is merged, otherwise from `docs/s2-f12-spec`. Check with `git branch --show-current` before every commit. Merge order before the S1 PR opens:
  1. `chore/trace-s2-ids`: the checker accepts Sprint 2 IDs (OPEN-10). Without it, T020 cannot update the registry in the same PR as the code (AGENTS.md rule 6);
  2. `docs/s2-f12-spec`: spec, plan, tasks and the gate register;
  3. `chore/s2-lead-deliveries`: the `lock_timeout` policy that T009, T012 and T013 must respect.

  If `chore/s2-lead-deliveries` is not merged yet, the tests still follow the 5-second rule of Phase 3, so they pass either way.
- [x] T003 [P] Make the latched two-thread helper available to the student tests. Prefer moving `test/…/modules/housing/support/Race.java` to `test/…/support/Race.java` (shared support; the lead agreed, 07 L-4), and update its housing imports. Keep its API `Race.run(Runnable a, Runnable b)`.

---

## Phase 2: Foundational (identity contract, blocks US9)

**Purpose:** give other modules the account status and its share lock without reading `user_account` directly (research R-02, contract section 6).

**⚠️ No US9 implementation task may start before this phase is complete.**

- [x] T004 [P] Create `main/…/modules/identity/contract/AccountStatusQuery.java`, the interface of contract section 6:
  - nested `record AccountStatus(UUID accountId, Classification classification, boolean active)`, using `identity.contract.Classification`;
  - `Optional<AccountStatus> find(UUID accountId)`;
  - `Map<UUID, AccountStatus> findAll(Collection<UUID> accountIds)`;
  - `Optional<AccountStatus> lockForShare(UUID accountId)`;
  - `Map<UUID, AccountStatus> lockAllForShare(Collection<UUID> accountIds)` (contract r1.1).

  Javadoc: never exposes credentials or roles; `lockForShare` takes `user_account FOR SHARE` in the caller's transaction (MANDATORY); `lockAllForShare` takes it for every existing id "in one statement in ascending id order", unknown ids absent, "at most 1000 ids".
- [x] T005 [P] Create `main/…/modules/identity/application/port/read/AccountStatusRow.java`, a record `(UUID id, Classification classification, boolean active)` using `identity.domain.Classification`. Row records of a read port live beside it (`backend/docs/architecture.md`: "Put read-only contracts in `application/port/read` … alongside the `*Row` records they return").
- [x] T006 Add two methods to the read port `main/…/modules/identity/application/port/read/AccountReadRepository.java`. **Not the write repository:** `ResourceNamingRulesTest` forbids a `Read*Handler` to depend on a write repository (`backend/docs/architecture.md`: "Read handlers cannot depend on write repositories"), and a share lock changes no state.
  - `Optional<AccountStatusRow> statusForShare(UUID accountId)`. Javadoc: "Reads the account's classification and status and holds a share lock on the row until the end of the caller's transaction."
  - `List<AccountStatusRow> statusesForShare(Collection<UUID> accountIds)`. Javadoc: "The same for several accounts, locked in one statement in ascending id order; unknown ids are absent."
- [x] T007 Implement both in `main/…/modules/identity/infrastructure/persistence/adapter/AccountReadRepositoryAdapter.java` with a `NamedParameterJdbcTemplate`, in the style of `AccountWriteRepositoryAdapter.lockForSignIn`. Map `classification` to `identity.domain.Classification`.
  - `statusForShare`: `SELECT id, classification, is_active FROM user_account WHERE id = :id FOR SHARE`; empty for no row.
  - `statusesForShare`: `SELECT id, classification, is_active FROM user_account WHERE id IN (:ids) ORDER BY id FOR SHARE`. PostgreSQL sorts before it locks, so the rows are locked in `uuid` order. Never sort the ids in Java and lock them one by one: `UUID.compareTo` orders differently. An empty input returns an empty list without a query.
- [x] T008 Create `main/…/modules/identity/application/account/ReadAccountStatusHandler.java`, annotated `@Service` and implementing `AccountStatusQuery`:
  - `find` and `findAll` are `@Transactional(readOnly = true)` and use the existing `AccountReadRepository.findById` and `findAllById`;
  - `lockForShare` is `@Transactional(propagation = Propagation.MANDATORY)` and calls `accounts.statusForShare`;
  - `lockAllForShare` is `@Transactional(propagation = Propagation.MANDATORY)`. It rejects a `null` collection or element (`NullPointerException`), throws `IllegalArgumentException` above 1000 distinct ids before any query, and calls `accounts.statusesForShare` with the distinct ids;
  - map `identity.domain.Classification` to `identity.contract.Classification` by name;
  - `findAll` and `lockAllForShare` return only existing ids.

  Add `// TRACE: US-S2-F12-009 AC-S2-F12-009-03` on `lockForShare` and `lockAllForShare`.
- [x] T009 Write `test/…/modules/identity/application/AccountStatusQueryIT.java`, extending `support/PostgresIT` and using `support/IdentityFixtures`. Each method is tagged `@Tag("AC-S2-F12-009-03")`. It must prove:
  - (a) `find` of an unknown id is empty; `find` of a student and of a staff account give the right classification and status;
  - (b) `lockForShare` outside a transaction throws `IllegalTransactionStateException`;
  - (c) inside a `TransactionTemplate`, `lockForShare(X)` held open makes a concurrent `AccountLifecycle.deactivate(admin, X)` wait until the first transaction commits. Use `Race.run` and a latch, and assert the deactivation's finish time is after the commit;
  - (d) `lockAllForShare` outside a transaction throws `IllegalTransactionStateException`; inside one, with a student, a staff account and an unknown id, it returns exactly the two existing ids; with 1001 distinct ids it throws `IllegalArgumentException`.

**Checkpoint:** `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=AccountStatusQueryIT` passes, and `./mvnw test -Dtest=ArchitectureRulesTest,ResourceNamingRulesTest,ModuleLayersTest` stays green.

---

## Phase 3: User Story 9, student eligibility for 2.04 and 2.05 (Priority: P1) 🎯 MVP

**Goal:** publish `student.contract.StudentEligibility` (AC-S2-F12-009-02), with a locked variant that serializes with deactivation and enrollment changes (AC-S2-F12-009-03).

**Independent test:** run [quickstart.md](quickstart.md) "Slice S1", scenarios 1 to 14:

```
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=StudentEligibilityFactsIT,StudentEligibilityLockIT,StudentEligibilityEnrollmentRaceIT
```

### Tests for User Story 9 (write first; they must fail before T015 to T017)

**Lock waits and `lock_timeout` (T009, T012, T013).** Once branch `chore/s2-lead-deliveries` is merged, every connection has `lock_timeout=5000` (`DMS_DB_PG_OPTIONS` in `application.yml`), and the integration tests use it too. A test that holds a lock while another transaction waits must release it well within 5 s:

- detect the waiter by polling `pg_stat_activity` for `wait_event_type = 'Lock'`, for at most 2 s, instead of a fixed sleep;
- then release the holder at once.

A waiter that times out fails with SQL state `55P03`, or with `409 CONCURRENT_RETRY` over HTTP. The test treats that as a failure, never as a serial order. Do not raise `lock_timeout` to make a test pass.

- [x] T010 [P] [US9] Write the unit test `test/…/modules/student/application/eligibility/ReadStudentEligibilityHandlerTest.java` for the facts mapping, using test doubles of `AccountStatusQuery` and the student repositories. Each method is tagged `@Tag("AC-S2-F12-009-02")`. Cases:
  - unknown account → `Facts(NOT_A_STUDENT, false, false, empty)`;
  - Staff account → the same;
  - Student, no profile → `STUDENT`, active as given, `profileApproved` false, enrollment empty;
  - profile PENDING or REJECTED → `profileApproved` false;
  - APPROVED with `enrollmentStatus` `"STUDYING"` → `eligibleForAccommodation()` true;
  - `"ON_LEAVE"`, `"GRADUATED"`, `"WITHDRAWN"` and `null` → false, with `enrollment` mapped or empty;
  - Inactive account with an approved STUDYING profile → `accountActive` false and `eligibleForAccommodation()` false.
- [x] T011 [P] [US9] Write `test/…/modules/student/application/eligibility/StudentEligibilityFactsIT.java`, extending `PostgresIT`, using `support/IdentityFixtures`, and `modules/student/StudentFixtures` (`unsubmitted`, `pending`, `approved(prefix, profile)` with `enrollmentStatus` set in the profile map, `rejected`). Each method is tagged `@Tag("AC-S2-F12-009-02")`. It covers quickstart S1 scenarios 1 to 6:
  - every state combination through the real bean;
  - `readAll` with five ids, one unknown and one duplicate, gives exactly four entries;
  - `readAll` with 1001 distinct ids throws `IllegalArgumentException`;
  - the returned `Facts` has exactly the five record components of the contract, checked by reflection on `StudentEligibility.Facts`.
- [x] T012 [P] [US9] Write `test/…/modules/student/application/eligibility/StudentEligibilityLockIT.java`, extending `PostgresIT`. Each method is tagged `@Tag("AC-S2-F12-009-03")`. It covers quickstart S1 scenarios 7 to 10, 13 and 14:
  - (7) `readLocked` without a transaction throws `IllegalTransactionStateException`;
  - (8) T1 runs `readLocked(X)` inside a `TransactionTemplate` and holds it until a latch opens, while `AccountLifecycle.deactivate(admin, X)` runs concurrently. The deactivation completes only after T1 commits, and X's sessions are then revoked;
  - (9) the deactivation holds first. `AccountLifecycle.deactivate` runs in its own transaction and cannot be held, so T2 runs the same row-lock steps as `ManageAccountHandler.deactivateOnce` in a `TransactionTemplate`: `AccountWriteRepository.lockAdministratorRole()`, `lockActive(X)`, then `deactivate(admin, X, now)`. T2 holds until a latch opens. `readLocked(X)` waits, and after T2 commits it returns `accountActive == false`. No production test hook;
  - (10) both start at once through `Race.run`, 20 repetitions. Each run ends with one serial order; assert that no `org.springframework.dao.CannotAcquireLockException` or SQL state `40P01` occurs;
  - (13) `readAllLocked` locks by tier (contract section 3.2). Create two Student accounts P and Q with approved profiles.
    1. T2 takes both `student` rows with `StudentProfileWriteRepository.lock(P)` and `lock(Q)` (`FOR UPDATE`) and holds its transaction.
    2. T1 calls `readAllLocked({Q, P})` in a `TransactionTemplate` on another thread. It blocks on a `student` row.
    3. Poll `pg_stat_activity` until a backend has `wait_event_type = 'Lock'`, for at most 2 s.
    4. For each of P and Q, a separate transaction runs `SELECT 1 FROM user_account WHERE id = :id FOR UPDATE NOWAIT`, and each must fail with SQL state `55P03`. This proves T1 holds both account rows while it waits on the student tier. A per-id loop, in any order, holds only one account row at that point, so one of the two would succeed.
    5. Release T2. T1 then returns two entries, both eligible;
  - (14) `readAllLocked` outside a transaction throws `IllegalTransactionStateException`. Inside one, five ids with one unknown and one duplicate give exactly four entries, and 1001 distinct ids throw `IllegalArgumentException`.
- [x] T013 [P] [US9] Write `test/…/modules/student/application/eligibility/StudentEligibilityEnrollmentRaceIT.java`, extending `PostgresIT` and tagged `@Tag("AC-S2-F12-009-03")`. It covers quickstart S1 scenario 11. An administrator correction changes enrollment from STUDYING to ON_LEAVE through `PATCH /api/students/{accountId}` (`StudentFixtures.call`, administrator session), racing `readLocked(X)` held in T1:
  - when T1 locks first, the correction waits, and T1 read STUDYING;
  - when the correction locks first, T1 waits and reads ON_LEAVE.

  20 repetitions; no deadlock.

### Implementation for User Story 9

- [x] T014 [P] [US9] Create `main/…/modules/student/contract/StudentEligibility.java` exactly as contract section 3:
  - methods `Facts read(UUID)`, `Map<UUID, Facts> readAll(Collection<UUID>)`, `Facts readLocked(UUID)` and `Map<UUID, Facts> readAllLocked(Collection<UUID>)` (contract r1.1);
  - `record Facts(UUID accountId, Subject subject, boolean accountActive, boolean profileApproved, Optional<Enrollment> enrollment)`, with method `eligibleForAccommodation()` returning `subject == Subject.STUDENT && accountActive && profileApproved && enrollment.filter(e -> e == Enrollment.STUDYING).isPresent()`;
  - `enum Subject { STUDENT, NOT_A_STUDENT }`;
  - `enum Enrollment { STUDYING, ON_LEAVE, GRADUATED, WITHDRAWN }`.

  Copy the javadoc of contract sections 3.1 to 3.4, including "Call it before taking any lock of a later tier", "Call it once, with every id the transaction needs", the MANDATORY propagation, and "`readAll` accepts at most 1000 ids".
- [x] T015 [US9] Add three reads to the read port `main/…/modules/student/application/port/read/StudentProfileReadRepository.java`, implemented in `main/…/modules/student/infrastructure/persistence/adapter/StudentProfileReadRepositoryAdapter.java` with `StudentRowMappers.PROFILE_ROW`. The share-lock reads are on the read port, not the write repository, for the reason given in T006. An empty input returns an empty list without a query.
  - `List<ProfileRow> findAll(Collection<UUID> accountIds)`: `SELECT ` + `StudentRowMappers.PROFILE_COLUMNS` + ` FROM student WHERE account_id IN (:ids)`.
  - `Optional<ProfileRow> findForShare(UUID accountId)`: `SELECT ` + `StudentRowMappers.PROFILE_COLUMNS` + ` FROM student WHERE account_id = :id FOR SHARE`, the same statement as the existing `StudentProfileWriteRepository.lockShared`. Javadoc: "Reads the profile and holds a share lock on it until the end of the caller's transaction."
  - `List<ProfileRow> findAllForShare(Collection<UUID> accountIds)`: `SELECT ` + `StudentRowMappers.PROFILE_COLUMNS` + ` FROM student WHERE account_id IN (:ids) ORDER BY account_id FOR SHARE`. Javadoc: "Reads the profiles and holds share locks on them, taken in ascending account id order, until the end of the caller's transaction."
- [x] T016 [US9] Create `main/…/modules/student/application/eligibility/ReadStudentEligibilityHandler.java`, annotated `@Service` and implementing `StudentEligibility`. It depends on `AccountStatusQuery` and `StudentProfileReadRepository` only: a `Read*Handler` never depends on a write repository (`ResourceNamingRulesTest`).
  - **`read`** is `@Transactional(readOnly = true)`: `AccountStatusQuery.find`, then `StudentProfileReadRepository.find`.
  - **`readAll`** is `@Transactional(readOnly = true)`:
    - throw `IllegalArgumentException` above 1000 distinct ids;
    - use `AccountStatusQuery.findAll` and `StudentProfileReadRepository.findAll`;
    - return one entry per distinct id, unknown ones included.
  - **`readLocked`** is `@Transactional(propagation = Propagation.MANDATORY)`:
    1. call `AccountStatusQuery.lockForShare(id)`;
    2. if the account is a Student, call `StudentProfileReadRepository.findForShare(id)`.

    Never take the student lock before the account lock.
  - **`readAllLocked`** is `@Transactional(propagation = Propagation.MANDATORY)`:
    1. reject `null` (`Objects.requireNonNull` on the collection and each element); take the distinct ids; throw `IllegalArgumentException` above 1000, before any lock; return an empty map for none;
    2. call `AccountStatusQuery.lockAllForShare(ids)`: every account row, in one statement;
    3. call `StudentProfileReadRepository.findAllForShare` with the ids whose classification is `STUDENT`: every student row, in one statement;
    4. return one entry per distinct id, unknown ones included.

    Never lock per id in a loop, and never interleave the tiers (constitution §V 2.3.0; contract section 3.2).
  - **Mapping**, in one private method used by all four:
    - `subject = STUDENT` only if the account exists and its classification is `STUDENT`;
    - `accountActive = subject == STUDENT && status.active()`;
    - `profileApproved = profile present && profile.status() == ProfileStatus.APPROVED`;
    - `enrollment = Optional.ofNullable(profile.fields().enrollmentStatus()).map(Enrollment::valueOf)`, empty when there is no profile.
  - **Null id:** `Objects.requireNonNull`.
  - **Markers:** `// TRACE: US-S2-F12-009 AC-S2-F12-009-02` on `read` and `readAll`; `// TRACE: US-S2-F12-009 AC-S2-F12-009-03` on `readLocked` and `readAllLocked`.
- [x] T017 [US9] Run T010 to T013, and the Phase 2 tests, until they pass:

  ```
  ./mvnw test -Dtest=ReadStudentEligibilityHandlerTest
  ./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=AccountStatusQueryIT,StudentEligibilityFactsIT,StudentEligibilityLockIT,StudentEligibilityEnrollmentRaceIT
  ```

  Fix the implementation, not the tests. A test that cannot run (no Docker) is NOT TESTED, never PASS.

**Checkpoint:** US9 works on its own. B and D can switch their contract tests from their test-scope doubles to the real bean.

---

## Phase 4: Polish and cross-cutting

- [x] T018 [P] Run the architecture rules: `./mvnw test -Dtest=ArchitectureRulesTest,StudentModuleBoundaryTest,IdentityStudentBoundaryTest,ResourceNamingRulesTest,ModuleLayersTest`. They prove:
  - student depends only on student, `identity.contract` and platform;
  - no domain-to-contract dependency;
  - every `*Handler` is named `Manage*` or `Read*`;
  - no cycle.
- [x] T019 Run `./mvnw spotless:apply` and then `./mvnw verify` from `backend/` (needs Docker). Fix every failure, including any new SpotBugs findings, without exclusions. Then check the architect's condition for G6 NOT APPLICABLE (`backend/docs/reviews/sprint2/08-approval-record-s2-f12.md` AR-3; `04-design-gate.md`). From the repository root, both commands must print nothing:

  ```
  git diff --name-only origin/main...HEAD -- backend/src/main/resources/db/changelog
  git diff --name-only origin/main...HEAD -- 'backend/src/main/java/**/infrastructure/persistence/entity/**'
  ```

  `verify` runs with `ddl-auto: validate`, so its success is the second half of the condition. Paste both empty outputs and the `verify` result into the PR description. If either command prints a file, stop: S1 then needs a G6 verdict.
- [x] T020 Traceability. The checker change (OPEN-10, delegated to A by 07 L-2) is delivered on branch `chore/trace-s2-ids`. If it is merged (T002 step 1), and the authorized person has reviewed and locked the source records in `docs/traceability/source-lock.json` (PO, `07-approval-record-s2-f12.md` K-1), then in the same PR:
  1. apply the S2-F12 entries of `specs/012-s2-account-administration/registry-delta.json` for US-S2-F12-009, AC-S2-F12-009-02 and AC-S2-F12-009-03 to `docs/traceability/registry.json`;
  2. add `code_links` (`StudentEligibility`, `ReadStudentEligibilityHandler`, `AccountStatusQuery`, `ReadAccountStatusHandler`) and `test_links` (T009 to T013);
  3. run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` and `matrix --source-prefix backend/docs/ --out docs/traceability --check` from the repository root.

  If either condition is not met, do not edit `trace.py`. Leave the registry unchanged, and state in the PR that traceability for these ACs is NOT TESTED until it is. An agent never runs `trace.py lock`.

  **Status 2026-12-06:** not done. Neither condition is met yet: `chore/trace-s2-ids` is not merged, and the source lock (07 K-1) is not recorded. The registry is unchanged; `trace.py validate --strict` passes on this branch, and the S2 tags are ignored by `evidence` until the registry lists them.
  **Done 2026-12-24:** the registry now lists AC-S2-F12-009-02 and 009-03 (record 18 Q8-A-1), status `implemented`, with the code links of the TRACE markers in `ReadStudentEligibilityHandler`, `ReadAccountStatusHandler` and their adapters and the test links of `ReadStudentEligibilityHandlerTest`, `StudentEligibilityFactsIT`, `StudentEligibilityLockIT`, `StudentEligibilityEnrollmentRaceIT` and `AccountStatusQueryIT`; `trace.py validate --strict` passes. No `trace.py lock` was run.

- [x] T021 Update `specs/012-s2-account-administration/contracts/student-eligibility.md` section 9: add a row "r1 implemented" with the commit. Mark AC-S2-F12-009-02 and 009-03 `implemented` in `specs/012-s2-account-administration/spec.md` only after a real CI run records T009 to T013 as passed (constitution §IX); until then they stay `ready`.
- [x] T022 In the PR description, tell B and D that C-01 r1 is merged:
  - the bean is `ReadStudentEligibilityHandler`;
  - the lock order is `user_account`, then `student`, before any later tier;
  - `readLocked` must be called first in their transactions;
  - a transaction that needs several students calls `readAllLocked` once with all the ids, never `readLocked` in a loop (contract r1.1, section 3.5). This notice is the B, D and lead column of the r1.1 row in contract section 9.

  Point them to `specs/012-s2-account-administration/contracts/student-eligibility.md` section 4.

  **Status 2026-12-06:** the PR text is drafted; this task is done when the user opens the PR.

  **Done on main (checked 2026-12-24):** the description of PR #47 (slice S1, merged 2026-12-06) has a "For B and D" section with the bean, the lock order, `readLocked` first, `readAllLocked` once, and the pointer to contract section 4.

---

## Phase 5: Slice S2, student labels (C-04) and the current-room javadoc (C-10)

**Goal:** publish `student.contract.StudentLabels` (AC-S2-F12-009-04) for D's staff views and C's billing subjects, and correct the `CurrentRoomProvider` javadoc to RES §1.4 ([DEC12] A-5).

**Entry criteria:** C and D agreed C-04 for labels only (`07-approval-record-s2-f12.md` X-4). No schema change: the labels read `student.student_id` and `student.full_name` ([data-model.md](data-model.md) section 0), so G6 does not apply, as for S1. G5: this phase and the S2 section of [analysis-report.md](analysis-report.md).

**Branch:** `feat/s2-f12-labels`, from `feat/s2-f12-eligibility` (it reuses `AccountStatusQuery.findAll` and `StudentProfileReadRepository.findAll`).

**Known label.** A label is known only for a Student account whose profile is PENDING or APPROVED. Only those two states keep the Student ID unique (S1 constraint on `student.student_id`); a REJECTED profile may carry an ID that belongs to someone else. Every other id, including a Student without a profile, a REJECTED profile, a Staff account and an unknown id, is labelled unknown. Account status does not matter: C bills former residents.

- [x] T023 [P] [US9] Create `main/…/modules/student/contract/StudentLabels.java`:
  - `Map<UUID, Label> of(Collection<UUID> accountIds)`: one entry per distinct id, at most 1000 ids (`IllegalArgumentException` above, before any query), `NullPointerException` for a `null` collection or element;
  - `sealed interface Label permits Label.Known, Label.Unknown`, with `UUID accountId()`;
  - `record Known(UUID accountId, String studentId, String fullName)` and `record Unknown(UUID accountId)`.

  Javadoc: labels only, never email, study, financial or evidence data (D's answer, X-4); the "known label" rule above.
- [x] T024 [P] [US9] Write the unit test `test/…/modules/student/application/labels/ReadStudentLabelsHandlerTest.java`, tagged `@Tag("AC-S2-F12-009-04")`, with Mockito doubles of `AccountStatusQuery` and `StudentProfileReadRepository`: PENDING and APPROVED give `Known`; REJECTED, no profile, Staff and unknown give `Unknown`; duplicates give one entry; 1001 ids throw; profiles are read only for Student accounts.
- [x] T025 [P] [US9] Write `test/…/modules/student/application/labels/StudentLabelsIT.java`, extending `StudentApiIT`, tagged `@Tag("AC-S2-F12-009-04")`: the same cases through the real bean and schema, an Inactive student still labelled, and `Known` and `Unknown` having exactly the record components above (reflection).
- [x] T026 [US9] Create `main/…/modules/student/application/labels/ReadStudentLabelsHandler.java`, `@Service`, implementing `StudentLabels`. `@Transactional(readOnly = true)`: it joins the caller's transaction or opens a read-only one. It calls `AccountStatusQuery.findAll` for the distinct ids, then `StudentProfileReadRepository.findAll` for the Student accounts only. `// TRACE: US-S2-F12-009 AC-S2-F12-009-04` on `of`.
- [x] T027 [P] Correct the javadoc of `main/…/modules/student/contract/CurrentRoomProvider.java` to RES §1.4 ([DEC12] A-5): an ALLOCATED assignment covering `today`, or a CHECKED_IN assignment not yet checked out or transferred, even after its expected end ("Expected end alone cannot establish departure"). No signature change.
- [x] T028 Run `ReadStudentLabelsHandlerTest`, `StudentLabelsIT` and the architecture rules until they pass, then `./mvnw spotless:apply` and `./mvnw verify`. The G6 checks of T019 must print nothing.
- [x] T029 Update [contracts/dependency-contracts.md](contracts/dependency-contracts.md): C-04 shape as built, AGREED (07 X-4), and C-10 javadoc done. In the PR, tell C and D the bean (`ReadStudentLabelsHandler`) and the known-label rule.

---

## Phase 6: Slice S3, the platform rate limiter (S2-PLAT-RL, US-S2-F12-011)

**Goal:** `platform.ratelimit` decides attempts per policy and key, shared by every instance (AC-S2-F12-011-01 to 011-06). No consumer is wired in S3; the first consumers come with S5.

**Entry criteria:** G2 OPEN and G6 OPEN for `rate_limit_event` (`08-approval-record-s2-f12.md` AR-5, AR-6; `04-design-gate.md`); the lead's conditions on C-06 (`07-approval-record-s2-f12.md` L-5). G5: this phase and the S3 section of [analysis-report.md](analysis-report.md).

**Branch:** `feat/s2-f12-rate-limit`, from `feat/s2-f12-labels` (stacked only to keep `tasks.md` linear; no code dependency).

**Design, from research R-07 and L-5:**

- One public call decides and records: `RateLimiter.acquire(policy, subject)` takes `pg_advisory_xact_lock` on a 64-bit hash of policy and key, deletes that key's events older than the policy horizon, decides, and inserts a consuming event when allowed. A caller cannot skip the record after an allowed decision (L-5). `recordCooldown(policy, subject)` adds an event that starts the cooldown without consuming allowance (AC 011-04). Both need the caller's transaction (MANDATORY); acceptance is that transaction's commit.
- The statements run in a savepoint. Any data-access failure, including a lock wait beyond `lock_timeout`, rolls back to the savepoint and returns `Denied` with reason `UNAVAILABLE`, logged with the policy name and SQL state only (P-04, AC 011-05). The caller's transaction stays usable and gets no side effect.
- Keys are HMAC-SHA-256 of the normalized subject (`email:` lower-cased and trimmed, `address:` canonical IP text, `account:` UUID) with the secret `DMS_RATE_LIMIT_KEY` (Base64, at least 256 bits; 08 AR-6). `RateLimitSubject.toString()` never shows the raw value. **The secret is not required at startup in S3:** without it every attempt is denied (`UNAVAILABLE`) and a warning without data is logged. S5, the first consumer, adds it to `RequiredSettingsCheck`, the deployment notes and CI through the lead.
- Policy: `name` (1 to 40 of `[a-z0-9.-]`), `cooldown` (zero or more), `cap` (one or more), `window` (more than zero). Allowed when `now >= last event + cooldown` and the consuming events with `occurred_at > now - window` are fewer than `cap`. `Denied.retryAt` is the later of the cooldown end and, when the cap is reached, the oldest counted event plus the window. Time comes from the injected `Clock`.
- Lock tier: the advisory lock is the last tier of the identity part (08 AR-5 (2)); a consumer takes it after its own identity rows.

- [x] T030 [P] Create `backend/src/main/resources/db/changelog/platform/004-rate-limit-event.xml`, changeset `platform-004-rate-limit-event`: table `rate_limit_event` exactly as [data-model.md](data-model.md) section 1: `id uuid` PK `pk_rate_limit_event`, `policy varchar(40)`, `key_digest char(64)`, `occurred_at timestamptz`, `consumes_allowance boolean`, all NOT NULL. With a rollback.
- [x] T031 [P] Create `.../platform/005-rate-limit-event-key-index.xml`, changeset `platform-005-rate-limit-event-key-index`: index `ix_rate_limit_event_key` on `(policy, key_digest, occurred_at)`.
- [x] T032 [P] Create `main/…/platform/ratelimit/RateLimitPolicy.java` (record with the validation above), `RateLimitSubject.java` (final class; factories `email`, `address(InetAddress)`, `account(UUID)`; `toString` shows the kind only) and `RateLimitDecision.java` (sealed: `Allowed`, `Denied(Instant retryAt, Reason reason)` with `Reason` `LIMITED` or `UNAVAILABLE`).
- [x] T033 [P] Create the package-private `RateLimitWindow.java`: the pure decision of the rule above over a list of `(occurredAt, consumesAllowance)` events. Unit test `test/…/platform/ratelimit/RateLimitWindowTest.java`, tagged `AC-S2-F12-011-02`: 29.999 s denied and 30.000 s allowed, an event exactly one window old not counted, `retryAt` for cooldown and cap, crossing midnight unchanged.
- [x] T034 Create `main/…/platform/ratelimit/RateLimitKeys.java` (`@Component`): HMAC-SHA-256 with `DMS_RATE_LIMIT_KEY`, lower-case hex, empty when the secret is missing or shorter than 32 bytes. Unit test `RateLimitKeysTest` (`AC-S2-F12-011-06`): 64 hex characters, normalization, a different secret gives a different digest, no raw value in the digest or `toString`.
- [x] T035 Create `main/…/platform/ratelimit/RateLimiter.java` (`@Component`): `acquire` and `recordCooldown` as designed, with `NamedParameterJdbcOperations`, `PlatformTransactionManager` (a NESTED `TransactionTemplate` for the savepoint) and `Clock`. `// TRACE: US-S2-F12-011` with the AC ids.
- [x] T036 Write `test/…/platform/ratelimit/RateLimiterIT.java`, extending `PostgresIT`, one method per AC tag:
  - 011-01: 20 attempts in parallel, each in its own transaction, against a cap of five: exactly five allowed and five rows;
  - 011-02: the boundaries through the real store with `MutableClock`;
  - 011-03: another policy and another key are not affected;
  - 011-04: a rolled-back acquire counts nothing; a denied attempt writes nothing; `recordCooldown` starts the cooldown and leaves the allowance;
  - 011-05: another transaction holds `rate_limit_event` in ACCESS EXCLUSIVE mode, the caller sets `SET LOCAL lock_timeout = '200ms'`: `Denied(UNAVAILABLE)`, no row, the caller's transaction still works, and the captured log has neither the email nor the digest. A missing secret also gives `Denied(UNAVAILABLE)`;
  - 011-06: stored digests are HMACs, never the email;
  - the lead's list (L-5): cleanup of old events on decide, the index exists, a new `RateLimiter` instance sees earlier events (restart), and `acquire` outside a transaction throws `IllegalTransactionStateException`.

  Every held lock is released within the `lock_timeout` rule of phase 3.
- [x] T037 Run the architecture rules (`platformNeverUsesModules` proves the platform half of 011-06), the S3 tests, `./mvnw spotless:apply` and `./mvnw verify`. `ddl-auto: validate` must pass with the new table (no JPA entity is needed). **Status 2026-12-06:** the S3 unit tests, `RateLimiterIT`, `MigrationIT`, `SchemaValidationIT`, `ApplicationContextIT`, `StartupFailureIT`, the architecture rules and SpotBugs (0) pass locally. A temporary mutation without the advisory lock made the 20-attempt test fail (6 allowed instead of 5). The whole integration suite runs in CI, because this machine runs out of memory for it.
- [x] T038 Document `DMS_RATE_LIMIT_KEY` in `backend/README.md` (the policy section) and `backend/.env.example`, without a value.
- [x] T039 Update [contracts/dependency-contracts.md](contracts/dependency-contracts.md) C-06 to the built shape, and `04-design-gate.md` change log: the S3 changesets are written under G6 OPEN (08 AR-6).
- [ ] T040 In the PR, give the lead the items L-5 left for the S3 and S5 contract reviews: the per-address thresholds (K-2: 20 per address per 15 minutes), the stage-to-counter mapping and the public response contract are S5 policies, not set in S3.

  **Status 2026-12-06:** the PR text is drafted; done when the PR is opened.

---

## Phase 7: Slice S4, temporary-password expiry, reasons and credential email (US-S2-F12-001, 003, 012)

**ACs:** 001-04 (one-hour expiry), 003-01 (reason required), 003-02 (reset email), 012-02 (audit without secrets). 001-03 (initial email) needs staff creation and completes in S6 on the mail port built here.

**Entry criteria:** G6-S4 OPEN and the mail choice delegated to A (`09-approval-record-s2-f12.md` AR-1, L-1); HTTP revisions of the Sprint 1 endpoints decided ([DEC12] F-1); the frontend follows after the Sprint 2 backend (09 F-1). **Branch:** `feat/s2-f12-credentials`, from `feat/s2-f12-rate-limit` with `chore/s2-lead-deliveries` merged (09 L-5).

**Design:**

- `user_account.temporary_password_expires_at` (nullable `timestamptz`), with `CHECK (temporary_password_expires_at IS NULL OR must_change_password)`, as two changesets. An administrator reset sets it to issue time + 1 hour; a password change by the owner clears it.
- Sign-in: after the password matches, `open` refuses at or after the expiry with the existing invalid-credentials response, without counting a failure (the account is unchanged). A password change refuses an expired temporary password as the current password (P-01) with the validation code `EXPIRED` on `currentPassword`.
- The administrator endpoints `deactivate`, `reactivate` and `password-reset` require a body `{"reason"}`: missing or blank → 400 `VALIDATION_FAILED` (`reason`, `REQUIRED`) before anything changes; more than 500 characters → `TOO_LONG`. `AccountLifecycle.deactivate` and `reactivate` take the reason. The reset response adds `expiresAt`.
- Audit reason (contract C-11, R-16): `AuditEntry` gets an optional `reason`, written to `audit_event.reason` for SUCCESS rows too.
- Mail (09 L-1): `spring-boot-starter-mail` behind the port `identity.application.port.CredentialMail`; the adapter builds its sender from `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD` and `DMS_MAIL_FROM`, and reports a failure when they are not set. The handler sends after commit (`TransactionSynchronization.afterCommit`); a failure is logged and audited as `CREDENTIAL_MAIL_FAILED` in its own transaction, without the password or the address. Tests replace the port with a recording double.

- [x] T041 [P] Changesets `identity/005-temporary-password-expiry.xml` (add column) and `identity/006-temporary-password-expiry-check.xml` (the CHECK), with rollbacks.
- [x] T042 [P] `AuditEntry` reason (C-11): an eighth component `reason` (at most 500 characters, blank → null), the old seven-argument constructor kept, `withReason(String)`; `AuditEventEntity.success` writes it. Unit test in `AuditEntryTest`.
- [x] T043 Expiry: `AccountWriteRepository.setPassword` gains `Instant temporaryExpiresAt`; `SignInAccount` and `lockForSignIn` carry the expiry; a new `temporaryPasswordExpiresAt(UUID)` read under the password lock. `ManageSessionHandler.open` and `ManageAccountHandler.changePassword` enforce it.
- [x] T044 Reasons: request record `AccountActionRequest(String reason)` in `identity.api.request`; the three endpoints read it; `ManageAccountHandler.resetPassword(target, reason)`, `AccountLifecycle.deactivate/reactivate(actor, target, reason)`; the audit entries carry the reason. Update every caller and test of the old signatures, and the S1 ITs that post to these endpoints.
- [x] T045 Mail: dependency `spring-boot-starter-mail`; port `CredentialMail.sendTemporaryPassword(UUID accountId, String email, String temporaryPassword, Instant expiresAt)`; adapter `SmtpCredentialMail` in `identity.infrastructure.mail`; after-commit sending and the failure audit in `ManageAccountHandler.resetPassword`. Settings in `backend/README.md` and `backend/.env.example`, without values.
- [x] T046 Contracts: revise `specs/002-identity-session/contracts/identity-api.yaml` (password-reset body, `expiresAt`, 400) and `specs/003-student-accounts/contracts/student-api.yaml` (deactivate and reactivate bodies, 400), marked as the S2-F12 S4 revision ([DEC12] F-1); `contracts/http-api.md` rows marked built.
- [x] T047 Tests:
  - `TemporaryPasswordExpiryIT` (001-04): sign-in at T + 59:59.999 opens a session and at exactly T + 1 h is refused with no failure counted; a change with an expired temporary password is refused; the owner's own change clears the expiry.
  - `AccountActionReasonIT` (003-01, 012-02): each endpoint without a body, with a blank reason and with 501 characters → 400 and no change; with a reason → the Sprint 1 outcome and the reason on the audit row.
  - `AdminResetEmailIT` (003-02, 012-02): the reset returns the password once with `expiresAt`, revokes sessions, and the recording mail double receives it after commit only; a failing double leaves the reset in place and writes `CREDENTIAL_MAIL_FAILED` without the password or the address; no audit row or captured log contains the password.
- [x] T048 Run the identity and student ITs touched by the signature changes, `ContractConformanceIT`, `StudentContractConformanceIT`, `OpenApiContentIT`, the architecture rules, SpotBugs and the G6 group check (only the two identity changesets of S4 are new). Frontend handoff: list the three request bodies, `expiresAt` and the `EXPIRED` code in `contracts/http-api.md` section 3.

---

## Phase 8: Slice S5, account recovery (US-S2-F12-003 links, 004, 005)

**ACs:** 003-03, 003-04, 004-01 to 004-06, 005-01 to 005-05. **Entry criteria:** S3 and S4 built; G6-S5 OPEN and the S5 policies approved (`09-approval-record-s2-f12.md` AR-1, L-3, L-4). **Branch:** `feat/s2-f12-recovery`, from `feat/s2-f12-credentials`.

**Design (research R-10, R-11; P-02, P-03, P-04):**

- Table `account_action_link` (data model section 1): purpose `PASSWORD_RESET` or `REPLACEMENT_CONFIRMATION`, the SHA-256 of a 256-bit random secret, `issued_at`, `expires_at` (one hour), `consumed_at`, `invalidated_at`, `invalidation_reason` (`SUPERSEDED`, `DEACTIVATED`, `FLOW_ENDED`); CHECKs; a partial unique index of one open link per account and purpose.
- Policies (09 L-4): `identity.replacement` and `identity.password-reset`, each 30 s apart and 5 per 24 h per account; `identity.recovery-address`, 20 per 15 minutes per source address, shared by the four public endpoints.
- Every public endpoint first takes the address limit in its own short transaction (an advisory lock never precedes `user_account`, 08 AR-5); a denial answers 429 with `Retry-After`. The account work follows in a second transaction: `user_account FOR UPDATE`, then the account policy, then the link rows. A per-account denial or an ineligible account answers the same 202 body and does nothing (P-02).
- Completion and confirmation find the link by digest, lock `user_account`, then the link, and recheck Active, open, unexpired and purpose (R-10), so they serialize with deactivation (003-04).
- New temporary passwords (administrator reset, confirmed replacement) end older confirmation links (P-03); the reset records a cooldown-only event on `identity.replacement` (004-03). An owner's password change and a completed reset end the replacement flow (`FLOW_ENDED`). Deactivation invalidates every open link (`DEACTIVATED`).
- `DMS_RATE_LIMIT_KEY` becomes required at startup (09 L-3): `RequiredSettingsCheck`, `ContainerImageIT`, README. The locked deployment notes need a human re-lock and are left to the authorized person.
- Links are emailed after commit as `${DMS_FRONTEND_BASE_URL}/reset-password?token=…` and `${DMS_FRONTEND_BASE_URL}/temporary-password/confirm?token=…`.

- [x] T049 [P] Changesets `identity/007-account-action-link.xml`, `008-account-action-link-checks.xml` and `009-account-action-link-open-index.xml`.
- [x] T050 [P] Domain `AccountActionLink`, `AccountActionLinkWriteRepository` and its JDBC adapter.
- [x] T051 `ManageRecoveryHandler` (`identity.application.recovery`) with the four flows, `RecoveryPolicies`, the mail port's two link methods, and the S4 hooks (reset, password change, deactivation).
- [x] T052 `RecoveryController` (N-4 to N-7), public endpoints in `IdentitySecurityConfig`, the address resolver shared with registration, the 202 acknowledgement, and the `identity-api.yaml` revision.
- [x] T053 Tests: `ReplacementFlowIT` (004-01 to 004-06), `PasswordResetFlowIT` (005-01 to 005-05), `RecoveryRaceIT` (004-02, 004-03, 005-03, 003-04 with real concurrency), `ActionLinkDeactivationIT` (003-03).
- [x] T054 Required secret, `OpenApiContentIT` and conformance lists, frontend handoff, and CI.

---

## Phase 9: Slice S6, staff accounts, roles and directory (US-S2-F12-001, 002, 007)

**ACs:** 001-01, 001-02, 001-03 (initial email, on the S4 mail port), 002-01 to 002-05, 007-01, 007-02. **Entry criteria:** the operation catalog (`chore/s2-lead-deliveries`, merged under 09 L-5), S4, G6-S6 OPEN (09 AR-1). **Branch:** `feat/s2-f12-staff`, from `feat/s2-f12-recovery`.

**Design:** `user_account.full_name_search` is a stored generated column, `translate(lower(full_name), …)` with the Vietnamese letters folded to ASCII, so every writer keeps it in step and existing rows are filled by the changeset (G6-S6 "backfill"); `identity.domain.NameFolding` folds search text the same way. The revocation-reason CHECK is replaced to add `ROLE_CHANGED` (drop, then add). A role change takes the System Administrator `role` row, then `user_account`, then the role rows, so it serializes with deactivation; losing the last Active System Administrator is refused (409, audited REJECTED). Staff creation sets a one-hour temporary password, emails it after commit and starts the replacement cooldown. The narrow `StaffAccountWriteRepository` keeps the handlers free of mutable dependencies (SpotBugs).

- [x] T055 [P] Changesets `identity/010-full-name-search.xml`, `011-full-name-search-index.xml`, `012-session-revocation-reason-drop.xml`, `013-session-revocation-reason-add.xml`.
- [x] T056 `ManageStaffAccountHandler` (create, change roles), `ReadStaffAccountHandler` (directory), `StaffAccountWriteRepository`, `StaffDirectoryReadRepository` and their adapters, `NameFolding`.
- [x] T057 `StaffAccountController` (N-1 to N-3), the `identity-api.yaml` revision, `OpenApiContentIT`, and `NoAdministratorBackdoorTest` updated to allow exactly the two approved staff-administration routes (BR-AUTH-85 still forbids any provisioning route).
- [x] T058 `StaffAccountsIT`: creation and its email (001-01, 001-03), refusals (001-02), an actual role change ending every session with the reason audited (002-01), refusals and the unchanged set (002-02, 002-03, 002-05), two administrators stepping down together (002-04, 5 runs), the directory with accent-insensitive filters and the 403 for Accommodation Staff (007-01, 007-02).

## Phase 10: Slice S7, building access and the scope contract C-03 (US-S2-F12-008)

**ACs:** 008-01 to 008-07. **Entry criteria:** S6 (the role change that 008-07 hooks into), G6-S7 OPEN (09 AR-1), consumer review X-3 (D and C agreed the shape). **Branch:** `feat/s2-f12-buildings`, from `feat/s2-f12-staff`.

**Design:** housing owns `staff_scope` (revision) and `staff_building_assignment` (history; never deleted). A change takes the target's `user_account` share lock (`AccountStatusQuery.lockForShare`), checks the role through the new `identity.contract.RoleHolders`, then locks `staff_scope` `FOR UPDATE`, ends or opens assignments and advances the revision, so concurrent changes serialize and each audit's previous set is the state it replaced. For 008-07, research R-13 is revised: identity calls the new `identity.contract.RoleRemovalParticipant`, which housing implements, inside the role change, so the assignments end (`ROLE_REMOVED`) in that transaction and the revision moves; identity still never depends on housing. `AccommodationScope.of` reads the buildings and revision in one statement; `lockedOf` holds `staff_scope FOR SHARE` for writes that recheck scope (07 X-3).

- [x] T059 [P] Changesets `housing/004-staff-scope.xml`, `005-staff-building-assignment.xml`, `006-staff-building-assignment-checks.xml`, `007-staff-building-assignment-open-index.xml`, `008-staff-building-assignment-building-index.xml`.
- [x] T060 `identity.contract.RoleHolders` (`ReadRoleHolderHandler`, the directory query's `within` filter and `holdsRole`) and `RoleRemovalParticipant`, called by `ManageStaffAccountHandler.changeRoles` for every removed role.
- [x] T061 `housing.contract.AccommodationScope` (`ReadStaffScopeHandler`), `ManageStaffBuildingAccessHandler` (change; `roleRemoved`), `ReadStaffBuildingAccessHandler` (selector), `StaffScopeWriteRepository`, `StaffScopeReadRepository` and their adapters, `StaffBuildingAccessController` (N-10, N-11), `HousingError.NOT_ACCOMMODATION_STAFF`, and `OpenApiContentIT`.
- [x] T062 `StaffBuildingAccessIT`: the selector with every filter and the 403 for System Administrator and Housing Manager (008-01); a change outside the actor's buildings with roles, sessions and audit (008-02, 008-05); refusals that change nothing (008-03); the next read after commit and the locked read holding off a removal (008-04); two concurrent changes, 5 runs, on an existing scope row (008-06); role removal ending the assignments and a re-grant starting empty (008-07). Mutation checks: without `FOR UPDATE` the race test fails; without `FOR SHARE` the locked-read test fails.

## Phase 11: Slice S8, profile review moves to Accommodation Staff (US-S2-F12-009, 012)

**ACs:** 009-01, 012-01 (both `blocked` by OPEN-01 until this merges; the lead delegated the delivery to A, [DEC13] L-2). **Entry criteria:** S7. **G6-S8 is not open:** 09 AR-1 covers S4, S5, S6, S7, S9 and S10 only, and S8 now adds a column (research R-19). The architect must open G6-S8 before merge. **Branch:** `feat/s2-f12-profile-review`, from `feat/s2-f12-buildings`.

**Design:** `STUDENT_PROFILE_REVIEW` moves from Housing Manager to Accommodation Staff in `OperationPermissions`. The review keeps every Sprint 1 rule. The reviewer's role is now stored, not a constant (research R-19, A's decision of 2026-12-06): `student.reviewed_by_role`, backfilled `HOUSING_MANAGER` for Sprint 1 reviews, and `ACCOMMODATION_STAFF` in the history's `actorRole`. Sprint 1 tests of AC-S1-F02-013-05 to 013-11 keep their method names, which the registry links, and also carry `AC-S2-F12-009-01`. The registry marks those ACs `superseded` in T020.

- [x] T063 [P] Changesets `student/005-reviewed-by-role.xml`, `006-reviewed-by-role-backfill.xml`, `007-reviewed-by-role-check.xml`.
- [x] T064 The grant move, `ProfileAudit.REVIEWER`, `ProfileRow.reviewedByRole` through the mappers, the entity and the review write, and `StudentProfileResult` reading the stored role.
- [x] T065 `identity-api.yaml` (queue summary and 403) and `student-api.yaml` (`reviewedByRole`, `actorRole`) S8 revision; frontend handoff row S8 in `contracts/http-api.md` §4.
- [x] T066 Tests:
  - Accommodation Staff as the fixture reviewer (`StudentFixtures.reviewer`).
  - `ProfileReviewIT`: a Housing Manager refused, and a Sprint 1 review keeping its role.
  - `OperationPermissionsTest`: the grant belongs to Accommodation Staff alone.
  - Sprint 1 review, history, read and audit tests updated to the new reviewer.

## Phase 12: Slice S9, supporting files on the student profile and contract C-02 (US-S2-F12-010)

**ACs:** 010-01, 010-02, 010-03. **Entry criteria:** S8; G6-S9 OPEN (09 AR-1); storage in PostgreSQL ([DEC12] L-3). **Branch:** `feat/s2-f12-evidence`, from `feat/s2-f12-profile-review`.

**Design** (research R-14): immutable versions in `profile_evidence_file`; replace supersedes, remove marks removed, nothing is deleted. The type is detected from the bytes. One student's changes serialize on the `student` row. `ProfileEvidence.asOf` gives 2.04 the versions current at an instant; B checks its own review scope before it calls.

- [x] T067 [P] Changesets `student/008-profile-evidence-file.xml`, `009-profile-evidence-file-checks.xml`, `010-profile-evidence-file-version-unique.xml`, `011-profile-evidence-file-current-unique.xml`.
- [x] T068 `student.contract.ProfileEvidence`, `ReadProfileEvidenceHandler`, `ManageProfileEvidenceHandler`, `EvidenceType`, `ProfileEvidenceWriteRepository`, `ProfileEvidenceReadRepository` and their adapters; multipart limits in `application.yml`.
- [x] T069 `MeProfileEvidenceController` (N-12), the `student-api.yaml` S9 revision, `OpenApiContentIT`, and frontend handoff row S9.
- [x] T070 `ProfileEvidenceIT`: add, replace, remove and re-add with every version kept and audited without bytes (010-01); invalid slot, type, empty and oversized files, a staff caller and a PENDING student all refused, with nothing stored (010-01); as-of reads before, at and between versions and after removal (010-02); another student's file answered exactly like a missing one, administrator 403 and anonymous 401 (010-03).

## Phase 13: Slice S10, Google linking and sign-in (US-S2-F12-006)

**ACs:** 006-01 to 006-04. **Entry criteria:** S9; G6-S10 OPEN (09 AR-1). The Google clients are not set up yet (09 A-1, blank), so the code reads its settings from the environment and is tested without Google; the feature is off without `DMS_GOOGLE_CLIENT_ID`. **Branch:** `feat/s2-f12-google`, from `feat/s2-f12-evidence`.

**Design:** research R-15, "Built in S10". The authorization code flow is hand-built on Nimbus, with a stored state, nonce and browser binding. The ID token is checked for signature, issuer, audience, expiry and nonce. The identity is the issuer and subject, a link is immutable, and sign-in has the eligibility of password sign-in.

- [x] T071 [P] Changesets `identity/014-google-identity.xml`, `015-google-identity-subject-unique.xml`, `016-oauth-authorization-request.xml`, `017-oauth-authorization-request-checks.xml`.
- [x] T072 `GoogleOidc` port and `GoogleOidcClient`; `ManageGoogleIdentityHandler`, `ReadGoogleIdentityHandler`, `GoogleIdentityWriteRepository`, `GoogleLinkReadRepository` and their adapters; `LinkedIdentitySignIn`, implemented by `ManageSessionHandler`; the binding cookie in `AuthCookies`; `GOOGLE_NOT_CONFIGURED` and `GOOGLE_ALREADY_LINKED`.
- [x] T073 `GoogleSignInController` and `MeGoogleIdentityController` (N-8, N-9), the public routes, the `identity-api.yaml` S10 revision, `OpenApiContentIT`, `IdentityErrorCodeTest`, `.env.example` and `README.md`, and frontend handoff row S10.
- [x] T074 `GoogleIdentityIT`, with a local identity provider:
  - 006-01: a link by issuer and subject, where a misleading email claim is ignored, no account is created, and the link is audited.
  - 006-02: a second link refused with 409; an identity linked to an Inactive account refused; no removal route.
  - 006-03: each failure leaves the account and its sessions unchanged. The failures are cancellation, wrong nonce, wrong audience, wrong issuer, expired token, foreign key, token endpoint refusal, another browser and a replayed state.
  - 006-04: sign-in for a linked, Active account. Refused for an unlinked identity, with no email match and no account created, and for an Inactive account. The forced password change gate applies; an expired temporary password is refused.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1:** T001 gates everything. T002 comes after T001. T003 can run alongside T002.
- **Phase 2:** depends on T002. T004 and T005 run in parallel. T006 → T007 → T008 → T009, and T009 also needs T003.
- **Phase 3:** depends on Phase 2.
  - The tests T010 to T013 can be written in parallel once T014 exists to compile against. Write T014 first, or together with the tests.
  - T015 can run beside the tests.
  - T016 depends on T014 and T015.
  - T017 depends on everything before it.
- **Phase 4:** depends on Phase 3. T018 runs alongside T019's preparation. T020 to T022 come last.

### User Story Dependencies

US9 (this slice) depends only on Phase 2. No other S2-F12 story is needed for S1.

### Within User Story 9

The contract interface (T014) comes first, then the tests (T010 to T013, which must fail), then the read port (T015), then the handler (T016), then T017 until green.

### Parallel Opportunities

- T004 and T005 (different files).
- T010, T011, T012 and T013 (four test files), once T014 compiles.
- T014 and T015 (different modules' files).
- T018 alongside the drafting of T020 and T022.

## Parallel Example: User Story 9

```text
After T014:
  T010 ReadStudentEligibilityHandlerTest.java
  T011 StudentEligibilityFactsIT.java
  T012 StudentEligibilityLockIT.java
  T013 StudentEligibilityEnrollmentRaceIT.java
  T015 StudentProfileReadRepository.findAll (+ adapter)
```

## Implementation Strategy

### MVP First (US9 only)

1. Phase 1, with the gate T001.
2. Phase 2: the identity contract.
3. Phase 3: C-01.
4. **Stop and validate:** run quickstart "Slice S1", then hand off to B and D (T022).

### Incremental Delivery

- S1 is the whole of this file.
- S2 (C-04 labels and the C-10 javadoc) reuses `AccountStatusQuery.findAll` and the new `StudentProfileReadRepository.findAll`. Its tasks are added in a later revision of this file.

### Parallel Team Strategy

A single developer can finish S1. If two work on it, one takes Phase 2 and T014 to T015, and the other writes the tests T010 to T013 against the interface.

## Notes

- 48 tasks (T001 to T022 for slice S1, T023 to T029 for S2, T030 to T040 for S3, T041 to T048 for S4). Each task names its file. Constraints are quoted from the contract: the 1000-id cap, MANDATORY propagation, the lock order and the field mapping.
- No schema change, no HTTP change and no new dependency in S1.
- Test data is synthetic: the fixtures above. Never use real student data.
- Commit after each phase on `feat/s2-f12-eligibility`. Stage named paths only.
