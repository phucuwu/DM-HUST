# Tasks: S2-F14, P0 (platform key lock) and slice S1 (student cancellation requests and own reads)

**Input:** [plan.md](plan.md) sections 4, 5, 8 and 9; [spec.md](spec.md) revision 10; [research.md](research.md) R-04, R-08, R-11 to R-13, R-15 to R-18; [data-model.md](data-model.md) section 3 `cancellation_request` and section 7; [contracts/http-api.md](contracts/http-api.md) v1 (clarified 2026-12-09) and [contracts/accommodation-api.yaml](contracts/accommodation-api.yaml); [contracts/dependency-contracts.md](contracts/dependency-contracts.md) C-14 and C-17; [quickstart.md](quickstart.md) "S1"; decision records [DEC5] (`05-approval-record-s2-f14.md`), [DEC6] (`15-approval-record-s2-f14.md`) and [DEC7] (`16-approval-record-s2-f14.md`); [analysis-report.md](analysis-report.md), whose findings H2, M1 to M4 and L1 to L3 are applied below (2026-12-10).

**Scope:**

- **P0:** `platform.persistence.lock.TransactionKeyLock` (C-14), in its own platform PR reviewed by the lead ([DEC6] Q-LD-3). B calls it as well ([DEC6] Q-B-1).
- **S1:** AC-S2-F14-004-01, 004-02, 004-03 (US-S2-F14-004, label `[US4]`); AC-S2-F14-008-01, 008-02 (US-S2-F14-008, label `[US8]`); AC-S2-F14-009-03 for the two S1 writes only (US-S2-F14-009). All six are `ready` ([DEC5] PO-1 (1)). AC 009-03 stays `in_progress` after S1, because later slices add writes it covers ([DEC6] Q-BA-3).
- **Not in scope:** slices S3 to S7 (see [Blocked slices](#blocked-slices-s3-to-s7-no-implementation-tasks)), every frontend file, and the 401/403/CSRF part of AC 009-01, which stays `blocked` (OPEN-04). The S1 HTTP tests still assert 401, 403 and `CSRF_INVALID`, without that AC's tag.

**Tests are required.** Constitution §VII and §VIII require executable tests per AC, and §V requires a real concurrent PostgreSQL test for the one-Pending rule. Every test task comes before its implementation task and must fail first.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an unfinished task).
- **[US4]**: US-S2-F14-004. **[US8]**: US-S2-F14-008. Tasks without a story label are setup, foundational or cross-cutting.

## Path conventions

Production code lives under `backend/src/main/java/vn/edu/hust/dmhust/`, tests under `backend/src/test/java/vn/edu/hust/dmhust/`, and changesets under `backend/src/main/resources/db/changelog/`. The task lines shorten them to `main/…/`, `test/…/` and `changelog/…`.

## Rules that apply to every task

- **Tags and markers.** Each test method carries `@Tag("AC-S2-F14-…")` for every AC its assertions prove, and `@Tag("BR-…")` where the AC lists a BR (004-02 and 008-02: `BR-AUTH-04`; 008-01: `BR-AUTH-04`, `BR-RM-15`, `BR-RM-40`). Each use-case method carries `// TRACE: US-… AC-… BR-…`. A test name alone is not evidence.
- **Lock waits.** Every connection runs with `lock_timeout=5000` on `main` since PR #69 (2026-12-10, re-applying #61) (`backend/README.md`, "Lock contention, timeouts and retries"). A test that holds a lock detects the waiter with `support/LockWaits.awaitWaiters(jdbc, 1)` (at most 2 s), then releases the holder at once. A waiter that fails with SQL state `55P03`, or with `409 CONCURRENT_RETRY` over HTTP, is a test failure, never a serial order. Never raise `lock_timeout`.
- **No retry wrapper.** `AuditedOperations.run` owns the command transaction, and `ContentionRetry` refuses to run inside one, so S1 commands do not use `ContentionRetry`. Contention surfaces as `409 CONCURRENT_RETRY` through `GlobalExceptionHandler` (on `main` since PR #69 (2026-12-10, re-applying #61)). Nothing is partly written.
- **Time.** Use the injected `Clock` and `platform/time/BusinessCalendar`. Tests that move time use a `Clock.fixed` bean per test class, as `modules/housing/support/HousingWebIT` does (research R-11).
- **Data.** Synthetic only: `support/IdentityFixtures`, `support/TestSessions`, `modules/student/StudentFixtures`, `modules/housing/support/HousingFixtures` and the new `AccommodationFixtures` (T013).
- **Scope check before each commit:** `git diff --cached --name-only -- frontend/ .github/workflows/frontend-ci.yml` is empty, and no file outside this task's list is staged. Never `git add .`.

---

## Phase 1: Entry gate

**Purpose:** confirm that code may start, and fix the branch order.

- [X] T001 Confirm the entry criteria, each recorded in a numbered record under `backend/docs/reviews/sprint2/`:
  - G2 OPEN for the design and G6 OPEN for `cancellation_request`: [DEC5] AR-1 (1) and (2); row copied into `04-design-gate.md` (2026-12-09);
  - the six ACs `ready`: [DEC5] PO-1 (1);
  - HTTP v1 frozen ([DEC5] L-14) and clarified ([DEC6] Q-FE-1, Q-FE-2);
  - designs of C-14 and C-17 accepted: [DEC5] L-15;
  - G5: this file and `analysis-report.md` reviewed by the lead.

  Open items that gate single tasks, not the whole slice:
  - **Q-R6-1, answered:** the frozen `RoomLabel` declared `buildingName` and `floor: integer`, but `building` has only `code` and `room.floor` is `varchar(20)`. [DEC7] Q-R6-1 "A" corrected v1 before release to `{roomId, buildingId, buildingCode, floor: string, roomNumber}` (T032, done).
  - Q-A-1 (A's confirmation of the audit event types and `AuditContext` values) and PR #59 (`AuditContext`): gate T024 step 3 and the S1 merge, not the coding.
  - Q-BA-2 (lock of [DEC2] to [DEC7]): gates T038 only.

  If a slice-wide criterion is missing, stop and report it. Record the outcome here.

  **Outcome, recorded 2026-12-13 (T046):** every slice-wide criterion is met except G5, so T001 stays open.
  - G2 and G6 OPEN, the six ACs `ready`, HTTP v1 frozen and clarified, C-14 and C-17 accepted: in the records named above. The corrected v1 ([DEC7]) was reviewed by the frontend lead ([DEC8] Q7-FE-1).
  - G5: no numbered record shows the lead's review of this file and `analysis-report.md`. Both reached `main` through PR #67, merged on 2026-12-11 with no GitHub review. [DEC8] Q7-LD-1 accepts the merge of the S1 code, but it does not state a G5 review. Still needed: the lead's G5 review, in a numbered record.
  - Q-A-1: the event types and targets are confirmed by [DEC8] Q7-A-2; `AuditContext` waits for T043. Q-BA-2: the lock is still to be done ([DEC8] Q7-BA-1); T042 registered the ACs under [DEC8] Q7-LD-2 instead.

  **Outcome, recorded 2026-12-16:** G5 passed. The lead confirms the G5 review of this file and `analysis-report.md` ([DEC9] Q8-LD-3 "A"), so every slice-wide criterion is met and T001 is complete. S3 gets its own G5 through a separate tasks and analysis PR.
- [X] T002 Branches, in merge order:
  1. `docs/s2-f14-tasks` (spec revision 10, this file, the analysis report) → `main`, through the PR of [DEC6] Q-LD-2;
  2. **P0:** `feat/s2-f14-key-lock` from `main`; its own PR, lead review ([DEC6] Q-LD-3). Tell B when it merges;
  3. **S1:** `feat/s2-allocation-residency` from `main` after 1 and 2 have merged; rebase on PR #59 before the S1 PR leaves draft ([DEC6] Q-LD-4).

  Check `git branch --show-current` before every commit.

---

## Phase 2: P0, the shared per-student key (blocks S1 and B's S3)

**Goal:** a transaction-scoped advisory lock on `(namespace, UUID)` that B and D share (C-14, research R-04). Basis: TECHNICAL, [DEC5] L-15 and [DEC6] Q-LD-3. No AC is claimed; the concurrency AC it serves is proven in T019.

**Independent test:** `./mvnw test -Dtest=TransactionKeyLockTest` and `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=TransactionKeyLockIT`.

- [X] T003 [P] Write the unit test `test/…/platform/persistence/lock/TransactionKeyLockTest.java` for the key derivation, as a package-private static method `long key(String namespace, UUID id)`:
  - the same inputs give the same key;
  - the namespaces `student-residency` and `other` with one UUID give different keys;
  - two UUIDs in one namespace give different keys;
  - a fixed vector (namespace `student-residency`, UUID `00000000-0000-0000-0000-000000000001`) equals a constant written in the test, so that a change of hash breaks the build;
  - `null` namespace or UUID → `NullPointerException`; blank namespace → `IllegalArgumentException`.
- [X] T004 [P] Write `test/…/platform/persistence/lock/TransactionKeyLockIT.java`, extending `support/PostgresIT`:
  - (a) `lock` with no active transaction → `IllegalTransactionStateException`;
  - (b) T1 locks `("student-residency", X)` in a `TransactionTemplate` and holds until a latch opens. T2 locks the same pair on another thread. `LockWaits.awaitWaiters(jdbc, 1)` sees T2 waiting; T1 commits; T2 then completes;
  - (c) the same as (b) with a different UUID, and with a different namespace and the same UUID: T2 completes while T1 still holds;
  - (d) after T1 **rolls back**, T2 acquires at once;
  - (e) after T1 commits, a third transaction acquires with `pg_try_advisory_xact_lock(key)` returning `true`;
  - (f) 20 repetitions of `support/Race.run` on one pair: no `CannotAcquireLockException`, no SQL state `40P01`.
- [X] T005 Create `main/…/platform/persistence/lock/TransactionKeyLock.java` and `package-info.java`:
  - `@Component`; method `void lock(String namespace, UUID key)` annotated `@Transactional(propagation = Propagation.MANDATORY)`;
  - runs `SELECT pg_advisory_xact_lock(?)` through `JdbcTemplate` with `key(namespace, id)`: the first 8 bytes, big-endian, of SHA-256 over the UTF-8 namespace, a `0x00` separator and the 16 UUID bytes;
  - javadoc: "Serializes transactions on one (namespace, key) until commit or rollback. Takes the per-student tier of the global lock order (constitution §V): after `room`, before accommodation rows. A hash collision only serializes two keys; it never breaks correctness. Namespace `student-residency` is shared by 2.04 and 2.05";
  - imports no business module (the ArchUnit rule "platform never uses modules").

  `// TRACE:` is not used: there is no AC. The PR description cites C-14, [DEC5] L-15 and [DEC6] Q-LD-3.
- [X] T006 P0 checkpoint, in `backend/`: `./mvnw spotless:apply`, then `./mvnw -B clean verify` (Docker running). Then:
  - `ArchitectureRulesTest`, `ModuleLayersTest` and `ResourceNamingRulesTest` are green;
  - the diff holds only the three files of T003 to T005;
  - the PR description lists C-14, the test evidence (JUnit XML of T003 and T004) and "B calls it from 2.04 S3".

**Checkpoint:** P0 merged. S1 may now start.

---

## Phase 3: S1 foundation (blocks US4 and US8)

**Purpose:** schema, domain, ports, the room directory contract, errors, student authorization and fixtures.

### Tests first

- [X] T007 [P] Write `test/…/modules/accommodation/infrastructure/persistence/CancellationRequestSchemaIT.java`, extending `PostgresIT`. Insert rows with `JdbcTemplate` on a real assignment from `HousingFixtures.assignment(...)` and assert:
  - a reason of only spaces → `23514` (CHECK `length(btrim(reason)) > 0`);
  - a reason of 1000 code points `😀` is accepted, and 1001 is refused (`varchar(1000)` counts characters);
  - `status` outside `PENDING`, `WITHDRAWN`, `APPROVED`, `REJECTED` → `23514`;
  - WITHDRAWN without `withdrawn_at`, or PENDING with `withdrawn_at` → `23514`;
  - APPROVED or REJECTED without `decided_at` and `decided_by`, or PENDING with them → `23514`;
  - a second PENDING row for one assignment → `23505`; a second row while the first is WITHDRAWN → accepted;
  - an unknown `assignment_id` → `23503`;
  - a row cannot be deleted by the application: covered by the missing delete port (T011). No test of a database privilege.

  Tag `@Tag("AC-S2-F14-004-01")` on the PENDING-uniqueness and reason methods, and `@Tag("AC-S2-F14-004-03")` on the WITHDRAWN method.
- [X] T008 [P] Write the unit test `test/…/modules/accommodation/domain/CancellationRequestTest.java` for the pure domain class of T010:
  - the static rule `CancellationRequest.validReason(String raw)` returns the trimmed reason; `null` or blank → `DomainException` kind VALIDATION, field `reason`, code `REQUIRED`; more than 1000 code points after trimming → VALIDATION, code `TOO_LONG` (count with `String.codePointCount`, not `length()`). The handler calls it before any lookup (T024, analysis H2);
  - `submit(assignmentId, reason, now)` applies the same rule;
  - `withdraw(now)` from PENDING → WITHDRAWN with `withdrawnAt = now`; from WITHDRAWN, APPROVED or REJECTED → `DomainException.conflict("CANCELLATION_REQUEST_STATE_CONFLICT", …)`.

  Tags: `AC-S2-F14-004-01` (submit methods), `AC-S2-F14-004-03` (withdraw methods).
- [X] T009 [P] Write `test/…/modules/housing/application/RoomDirectoryQueryIT.java`, extending `PostgresIT`, using `HousingFixtures`:
  - `labels({r1, r2, unknown})` returns exactly r1 and r2, with building id, building code, floor (string), room number and room status;
  - an INACTIVE room still has its label (AC 008-01, "also when the room has since become Inactive");
  - an empty set returns an empty map without a query;
  - it takes no row lock: with `labels` running in an open `TransactionTemplate`, another transaction's `SELECT 1 FROM room WHERE id = ? FOR UPDATE NOWAIT` succeeds.

  Tag `@Tag("AC-S2-F14-008-01")` on the Inactive-room method.

### Implementation

- [X] T010 Create the domain in `main/…/modules/accommodation/domain/`:
  - `CancellationRequestStatus` enum `PENDING, WITHDRAWN, APPROVED, REJECTED`;
  - `CancellationRequest`, a pure class with `id`, `assignmentId`, `reason`, `status`, `submittedAt`, `withdrawnAt`, `decidedAt`, `decidedBy`, `decisionReason`, the static rule `validReason`, the factory `submit` and the transition `withdraw` of T008. No Spring or JPA import (`ModuleLayersTest`).
- [X] T011 Create two changesets, author `dms-accommodation`, one change each (`db/changelog/README.md`: "One change per changeset"; analysis L1):
  - `changelog/accommodation/002-cancellation-request.xml`, changeSet `accommodation-002-cancellation-request`: the new table with its inline constraints (research R-15 allows inline constraints for a new table);
  - `changelog/accommodation/003-cancellation-request-pending-index.xml`, changeSet `accommodation-003-cancellation-request-pending-index`: only the partial unique index.

  Comment header of both: `TRACE: US-S2-F14-004 AC-S2-F14-004-01 AC-S2-F14-004-03`, G6 [DEC5] AR-1 (1), append-only. Columns exactly as data-model section 3:
  - `id uuid` PK `pk_cancellation_request`;
  - `assignment_id uuid NOT NULL` FK `fk_cancellation_request_assignment` → `room_assignment(id)`;
  - `reason varchar(1000) NOT NULL`, `CHECK (length(btrim(reason)) > 0)`;
  - `status varchar(10) NOT NULL`, `CHECK (status IN ('PENDING','WITHDRAWN','APPROVED','REJECTED'))`;
  - `submitted_at timestamptz NOT NULL`;
  - `withdrawn_at timestamptz`, `CHECK ((status = 'WITHDRAWN') = (withdrawn_at IS NOT NULL))`;
  - `decided_at timestamptz`, `decided_by uuid` FK → `user_account(id)`, `CHECK ((status IN ('APPROVED','REJECTED')) = (decided_at IS NOT NULL AND decided_by IS NOT NULL))`;
  - `decision_reason varchar(1000)`;
  - in `003-…`: `CREATE UNIQUE INDEX ux_cancellation_request_pending ON cancellation_request (assignment_id) WHERE status = 'PENDING'`.

  No other index: the data model adds none, and G6 covered exactly this table. No change to `db.changelog-master.xml` (`includeAll` of `accommodation/`).
- [X] T012 Create persistence for the request:
  - `main/…/modules/accommodation/infrastructure/persistence/entity/CancellationRequestEntity.java` (mutable; `created`, `apply`, `toDomain`, as the housing entities do);
  - `…/persistence/jpa/CancellationRequestJpaRepository.java`, with `findForUpdate(UUID id)` (`@Lock(PESSIMISTIC_WRITE)`);
  - the write port `main/…/modules/accommodation/domain/repository/write/CancellationRequestWriteRepository.java`: `create(CancellationRequest)`, `lockById(UUID)`, `update(CancellationRequest)`; `create` and `update` return the stored request. No delete method. The name `create` (not `insert`) follows housing’s write ports; SpotBugs treats a field typed with an `insert…` method as mutable (EI_EXPOSE_REP2);
  - its adapter in `…/persistence/adapter/`.

  `ddl-auto: validate` must pass.
- [X] T013 [P] Create the test fixture `test/…/modules/accommodation/support/AccommodationFixtures.java` (JDBC only, no production writer): `assignment(UUID roomId, UUID studentAccountId, String status, LocalDate start, LocalDate expectedEnd)`, which sets `checked_in_at`, `checked_out_at` or `cancelled_at` to fixed instants for CHECKED_IN, CHECKED_OUT and CANCELLED; `request(UUID assignmentId, String status, Instant submittedAt)`; `count(String table)`; `auditRows(String eventType, Object targetId, String outcome)`.
- [X] T014 Create the housing contract `main/…/modules/housing/contract/RoomDirectoryQuery.java` (C-17, written by D under [DEC4] L-13, reviewed by the lead):
  - `Map<UUID, RoomLabel> labels(Set<UUID> roomIds)`;
  - `record RoomLabel(UUID roomId, UUID buildingId, String buildingCode, String floor, String roomNumber, String status)`. The contract carries housing's own names; the HTTP mapping is decided in T030;
  - javadoc: read-only, takes no lock, joins the caller's transaction, returns Inactive rooms too, unknown ids absent, no capacity or rent.

  Implement it with `main/…/modules/housing/application/room/ReadRoomDirectoryHandler.java` (`@Service`, `@Transactional(readOnly = true)`) over a new read method `labels(Collection<UUID>)` on `application/port/read/RoomReadRepository.java`, implemented in `infrastructure/persistence/adapter/RoomReadRepositoryAdapter.java` with one `SELECT … FROM room JOIN building …` and no `FOR` clause. Check the class name against `ResourceNamingRulesTest` (research R-03, "must fit `ResourceNamingRulesTest`"). `// TRACE: US-S2-F14-008 AC-S2-F14-008-01` on `labels`.
- [X] T015 [P] Create `main/…/modules/accommodation/domain/AccommodationError.java` in the style of `housing/domain/HousingError` (in `domain`, because the domain class of T010 raises `CANCELLATION_REQUEST_STATE_CONFLICT` and `ModuleLayersTest.domainStaysInside` forbids domain → application; analysis M2): `CANCELLATION_REQUEST_PENDING`, `ASSIGNMENT_STATE_CONFLICT`, `CANCELLATION_REQUEST_STATE_CONFLICT`, each raising `DomainException.conflict(code, message)` (409). The messages say nothing about other students.
- [X] T016 Create the student-caller check of research R-13, inside accommodation (the student module's `@RequireStudent` and its interceptor are internal and must not be imported):
  - `main/…/modules/accommodation/api/StudentSelfService.java`, an annotation for type or method;
  - `main/…/modules/accommodation/infrastructure/web/AccommodationAuthorizationInterceptor.java` and its `WebMvcConfigurer` registration. It runs before body deserialization and uses `identity.contract.IdentityQueries.current()`: empty → 401 `AUTH_REQUIRED`; not `isStudent()` → 403 `FORBIDDEN`.

  The pre-approval allowlist is not changed: S-1 to S-4 stay refused with `403 PROFILE_NOT_APPROVED` for a student whose profile is not APPROVED ([DEC6] Q-BA-1). Adjust names if `ResourceNamingRulesTest` requires.

**Checkpoint:** T007 to T009 pass; `./mvnw test -Dtest=ArchitectureRulesTest,ResourceNamingRulesTest,ModuleLayersTest` is green.

---

## Phase 4: User story 4, request and withdraw a pre-arrival cancellation (P1) 🎯 MVP

**Goal:** a student files one reasoned request on their own ALLOCATED assignment, or withdraws a Pending one. The reservation is unchanged and every write is audited (004-01, 004-02, 004-03, 009-03 for these writes).

**Independent test:** quickstart S1 scenarios 3 to 10:

```
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=CancellationRequestIT,CancellationRequestDuplicateRaceIT,MeCancellationRequestApiIT
```

### Tests for user story 4 (write first; they must fail before T024 to T026)

- [X] T017 [P] [US4] Write `test/…/modules/accommodation/application/CancellationRequestIT.java`, extending `PostgresIT`, through the handler of T024 with a signed-in student context:
  - (a) submit with reason " family moved " on own ALLOCATED → one PENDING row with the trimmed reason and `submittedAt` = clock. The `room_assignment` row is byte-for-byte unchanged (all columns, including `version` and `updated_at`). Exactly one audit row `CANCELLATION_REQUEST_SUBMITTED`, outcome SUCCESS, actor = the student, target = the request, `new_values` with `assignmentId`, `status`, `reason`. Tags `AC-S2-F14-004-01`, `AC-S2-F14-009-03`;
  - (b) a second submit while PENDING → 409 `CANCELLATION_REQUEST_PENDING`; still one request row; exactly one REJECTED audit row `CANCELLATION_REQUEST_SUBMITTED` for the attempt, with target type `ROOM_ASSIGNMENT` and the assignment id (analysis M3). Tags `004-01`, `009-03`;
  - (c) own CHECKED_IN, CANCELLED and CHECKED_OUT assignments → 409 `ASSIGNMENT_STATE_CONFLICT`; no request row; one REJECTED audit row each, targeting the assignment as in (b). Tags `004-02`, `009-03`, `BR-AUTH-04`;
  - (d) another student's assignment, and a random id → the same `NOT_FOUND`; no request row and no audit row. Tags `004-02`, `BR-AUTH-04`;
  - (e) withdraw own PENDING → WITHDRAWN with `withdrawnAt` = clock, row kept; assignment unchanged; one audit row `CANCELLATION_REQUEST_WITHDRAWN`, SUCCESS, with old and new status. Tags `004-03`, `009-03`;
  - (f) withdraw again → 409 `CANCELLATION_REQUEST_STATE_CONFLICT`; one REJECTED audit row `CANCELLATION_REQUEST_WITHDRAWN` with target type `CANCELLATION_REQUEST` and the request id. Tags `004-03`, `009-03`;
  - (g) withdraw another student's request, and a random id → `NOT_FOUND`, nothing written. Tags `004-02`, `BR-AUTH-04`;
  - (h) after withdrawal, a new submit is accepted (one PENDING, one WITHDRAWN). Tag `004-01`;
  - (i) a blank reason on another student's assignment, and on an own CHECKED_IN assignment → VALIDATION (400), not NOT_FOUND or 409; nothing written, no audit row (http-api.md §2 order of checks; analysis H2). Tag `004-01`.

  Reading of AC 009-03 used here (analysis M4): a "refused write" is a business-rule refusal (409) of an authenticated student's valid request on an existing own record. 400, 401, 403 and 404 write no audit row, as `ManageRoomTypeHandler` does, so no other student's record id enters the trail. State this reading in the PR.
- [X] T018 [US4] Add a method `auditCarriesResidencyContext` to `test/…/modules/accommodation/application/CancellationRequestIT.java` once PR #59 is on the branch, tagged `AC-S2-F14-009-03`: the SUCCESS and REJECTED rows of (a), (b) and (e) have `domain = 'RESIDENCY'`, `actor_role = 'STUDENT'` and `effective_at` = the recording instant ([DEC6] Q-A-1, pending A). Until then mark this method `@Disabled("PR #59 not merged")`. The S1 PR may not leave draft while it is disabled (T040).
  - **Open (2026-12-13):** BLOCKED, with T043. PR #59 was closed unmerged on 2026-12-11, and `main` has no `AuditContext` ([DEC8] Q7-A-1).
  - **Done (2026-12-18):** `AuditContext` reached `main` in PR #125 (`platform.audit`), so the method is enabled and passes. It checks the SUCCESS and REJECTED rows of a submit, a refused second submit, a withdrawal and a refused second withdrawal, each at a later instant. Q-A-1 (A's confirmation of the event types and targets) stays open under T041.
- [X] T019 [P] [US4] Write `test/…/modules/accommodation/application/CancellationRequestDuplicateRaceIT.java`, extending `PostgresIT`, tagged `AC-S2-F14-004-01`:
  - two concurrent submits on one assignment through `Race.run`, 20 repetitions: each repetition ends with exactly one PENDING row, one success and one 409 `CANCELLATION_REQUEST_PENDING`; never a `DataIntegrityViolationException` reaching the caller; no `40P01`;
  - proof that the key serializes: T1 holds `TransactionKeyLock.lock("student-residency", student)` in an open transaction; a submit on another thread waits (`LockWaits.awaitWaiters(jdbc, 1)`); after T1 commits, the submit completes.
- [X] T020 [P] [US4] Write `test/…/modules/accommodation/api/MeCancellationRequestApiIT.java`, an HTTP test in the style of `HousingWebIT` (MockMvc with `csrf()`, sessions from `StudentFixtures.approved` and `TestSessions.staff`):
  - S-3 `POST /api/me/room-assignments/{assignmentId}/cancellation-requests` `{"reason":"Family moved"}` → 201 with exactly the `OwnCancellationRequest` fields of http-api.md (`id`, `assignmentId`, `status` PENDING, `reason`, `submittedAt`, `withdrawnAt` null, `decidedAt` null, `decisionReason` null). Tag `004-01`;
  - `reason` missing, blank, or 1001 code points → 400 `VALIDATION_FAILED` with detail field `reason`; 1000 code points → 201. An unknown field → 400 with detail code `UNKNOWN_FIELD`. A malformed UUID → 400. Tag `004-01`;
  - 409 bodies carry the codes of T017 (b) and (c). Tags `004-01`, `004-02`;
  - S-3 and S-4 on another student's records → 404 with the same body as for a random id. Tags `004-02`, `BR-AUTH-04`;
  - S-4 `POST /api/me/cancellation-requests/{requestId}/withdraw` (no body) → 200 WITHDRAWN; again → 409 `CANCELLATION_REQUEST_STATE_CONFLICT`. Tag `004-03`;
  - no AC tag (009-01 is `blocked`): anonymous → 401 `AUTH_REQUIRED`; a staff session (Accommodation Staff, then System Administrator) → 403 `FORBIDDEN`; no CSRF token → 403 `CSRF_INVALID`; a student with a PENDING profile → 403 `PROFILE_NOT_APPROVED`. Each refusal leaves no request row;
  - the order of checks (http-api.md §2): an anonymous call with an invalid body gives 401; a staff call with an invalid body gives 403, not 400; a blank reason on another student's assignment gives 400, not 404; a blank reason on an own CHECKED_IN assignment gives 400, not 409.

### Implementation for user story 4

- [X] T021 [US4] Add the ownership read to `main/…/modules/accommodation/application/port/read/RoomAssignmentReadRepository.java`: `Optional<OwnAssignmentRow> findOwn(UUID assignmentId, UUID studentAccountId)`, with `OwnAssignmentRow(UUID id, UUID roomId, String status, LocalDate startDate, LocalDate expectedEndDate, Instant checkedInAt, Instant checkedOutAt, Instant cancelledAt)` in its own file. Implement it in `infrastructure/persistence/adapter/RoomAssignmentReadRepositoryAdapter.java` (`WHERE id = ? AND student_account_id = ?`). `RoomAssignmentEntity` stays `@Immutable` ([DEC6] Q-LD-8).
- [X] T022 [US4] Add `Optional<CancellationRequestRow> findOwnRequest(UUID requestId, UUID studentAccountId)` (join to `room_assignment` on the owner) and `boolean hasPending(UUID assignmentId)` to a new read port `main/…/modules/accommodation/application/port/read/CancellationRequestReadRepository.java`, with its adapter.
- [X] T023 [P] [US4] Create `main/…/modules/accommodation/application/AccommodationAudit.java` with the event type constants `CANCELLATION_REQUEST_SUBMITTED` and `CANCELLATION_REQUEST_WITHDRAWN` and builders for the SUCCESS and REJECTED entries. Targets (analysis M3):
  - SUCCESS of either command → target type `CANCELLATION_REQUEST`, the request id; `new_values` include `assignmentId`;
  - REJECTED submit → target type `ROOM_ASSIGNMENT`, the assignment id, because no request exists;
  - REJECTED withdraw → target type `CANCELLATION_REQUEST`, the request id.

  The names and targets are D's proposal ([DEC6] Q-A-1); send A the list (T041).
- [X] T024 [US4] Create `main/…/modules/accommodation/application/cancellationrequest/ManageCancellationRequestHandler.java` with `submit(UUID assignmentId, String reason)` and `withdraw(UUID requestId)`:
  1. outside any transaction: the student id from `IdentityQueries.current()` (the interceptor of T016 has already refused non-students). For submit, `CancellationRequest.validReason(reason)` runs here, before any lookup, so a bad reason gives 400 whatever the target (http-api.md §2; analysis H2);
  2. `AuditedOperations.run(...)`, whose operation transaction does, in the constitution §V order:
     - **submit:** `TransactionKeyLock.lock("student-residency", student)` → `findOwn` (absent → `DomainException.notFound()`) → status must be `ALLOCATED`, else `ASSIGNMENT_STATE_CONFLICT` → `hasPending`, else `CANCELLATION_REQUEST_PENDING` → `CancellationRequest.submit` with the validated reason → `insert` → `AuditRecorder.record(SUBMITTED)`. A unique violation on `ux_cancellation_request_pending` that still reaches here is mapped to `CANCELLATION_REQUEST_PENDING` (second guard);
     - **withdraw:** key → `findOwnRequest` (absent → not found) → `lockById` (`FOR UPDATE`) → `withdraw` → `update` → `record(WITHDRAWN)`;
  3. the rejection mapper returns a REJECTED entry only for the three 409 codes of T015. Validation errors and NOT_FOUND write no audit row, as in `ManageRoomTypeHandler`;
  4. once PR #59 is on the branch, attach `AuditContext("RESIDENCY", "STUDENT", clock.instant(), null)` with `withContext`.

  `// TRACE: US-S2-F14-004 AC-S2-F14-004-01 AC-S2-F14-004-02 AC-S2-F14-009-03 BR-AUTH-04` on `submit`; `// TRACE: US-S2-F14-004 AC-S2-F14-004-03 AC-S2-F14-004-02 AC-S2-F14-009-03 BR-AUTH-04` on `withdraw`.
- [X] T025 [US4] Create request and response records: `main/…/modules/accommodation/api/request/CancellationRequestBody.java` (`String reason`); `main/…/modules/accommodation/api/response/OwnCancellationRequestResponse.java` with exactly the eight fields of http-api.md `OwnCancellationRequest`. Never return a JPA entity, and never return the reviewer's identity.
- [X] T026 [US4] Create `main/…/modules/accommodation/api/MeCancellationRequestController.java`, annotated `@StudentSelfService`, with operation ids `submitOwnCancellationRequest` (S-3, 201) and `withdrawOwnCancellationRequest` (S-4, 200), and `@ApiResponse` entries for 400, 401, 403 (`FORBIDDEN`, `PROFILE_NOT_APPROVED`, `CSRF_INVALID`), 404 and 409 (the codes of T015 and `CONCURRENT_RETRY`), as the YAML says. The controller injects the handler directly.

**Checkpoint:** T017, T019 and T020 pass, and T018 passes or is disabled for the reason stated.

---

## Phase 5: User story 8, the student's own assignments (P2)

**Goal:** S-1 and S-2 return only the caller's assignments, with room labels, dates, `upcoming` and request outcomes (008-01, 008-02).

**Independent test:** quickstart S1 scenarios 1 and 2:

```
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=OwnRoomAssignmentReadIT,MeRoomAssignmentApiIT
```

### Tests for user story 8 (write first)

- [X] T027 [P] [US8] Write `test/…/modules/accommodation/application/OwnRoomAssignmentReadIT.java`, extending `PostgresIT`, with a `Clock.fixed` bean at 2027-01-10T05:00:00Z (12:00 in `Asia/Ho_Chi_Minh`):
  - `upcoming` (the [DEC6] Q-FE-1 rule): ALLOCATED with `expectedEndDate` 2027-01-10 → true; 2027-01-09 → false; null → true; CHECKED_IN, CHECKED_OUT and CANCELLED → false. Tag `008-01`, `BR-RM-40`;
  - a boundary case with the clock at 2027-01-10T16:59:59.999999Z (23:59:59.999999 local) → true for `expectedEndDate` 2027-01-10, and at 2027-01-10T17:00:00Z → false. Tag `008-01`;
  - a student with one ALLOCATED and one CHECKED_OUT assignment, the second in a room since made INACTIVE, gets both, with labels, and each with its requests newest first (`submittedAt` desc, then `id`). Tags `008-01`, `BR-RM-15`;
  - another student's assignment never appears in the list, and its id is not found. Tags `008-02`, `BR-AUTH-04`;
  - reading changes nothing: `room_assignment` and `cancellation_request` are identical before and after both reads (008-01, "adds no physical occupancy before check-in": S1 writes no assignment, and occupancy still reads its profile-gated synthetic adapter; the occupancy proof comes with S7; analysis L3). Tag `008-01`.
- [X] T028 [P] [US8] Write `test/…/modules/accommodation/api/MeRoomAssignmentApiIT.java`, an HTTP test like T020:
  - S-1 `GET /api/me/room-assignments` → `PageResponse` with `items`, `page`, `size`, `totalElements`, `totalPages`; default sort `startDate,desc` with `id` as tie-breaker; `sort=createdAt,asc` accepted; `sort=status` → 400 `VALIDATION_FAILED`; `size=101` → 400. Tag `008-01`;
  - S-2 `GET /api/me/room-assignments/{id}` → the `OwnRoomAssignment` fields of http-api.md, with `room.buildingCode` and a string `room.floor` ([DEC7] Q-R6-1); another student's id → 404 with the same body as a random id. Tags `008-01`, `008-02`, `BR-AUTH-04`;
  - no AC tag: 401 anonymous, 403 staff, 403 `PROFILE_NOT_APPROVED`.

### Implementation for user story 8

- [X] T029 [US8] Extend `main/…/modules/accommodation/application/roomassignment/ReadRoomAssignmentHandler.java` (it exists for C-12) with `listOwn(Pageable)` and `readOwn(UUID)` (`Pageable`, not `PageQuery`: `ModuleLayersTest.applicationUsesContracts` forbids application → `platform.web`, and `housing/application/room/ReadRoomHandler.rooms` takes a `Pageable`; analysis M1), both `@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)`:
  - add `Page<OwnAssignmentRow> pageOwn(UUID student, Pageable)` to the read port of T021; its adapter maps the sort keys `startDate` and `createdAt` to `start_date` and `created_at`, and `id` to `id`; and `List<CancellationRequestRow> requestsOf(Collection<UUID> assignmentIds)` to the port of T022 (one query per page, no N+1);
  - labels come from `housing.contract.RoomDirectoryQuery.labels` (one call per page);
  - `upcoming = status == ALLOCATED && (expectedEndDate == null || !calendar.today().isAfter(expectedEndDate))`, which equals `now < reserved_until` for ALLOCATED rows ([DEC6] Q-FE-1);
  - `readOwn` of an absent or foreign id → `DomainException.notFound()`.

  `// TRACE: US-S2-F14-008 AC-S2-F14-008-01 AC-S2-F14-008-02 BR-AUTH-04 BR-RM-15 BR-RM-40` on both methods. Keep `hasBlockingReservation` (C-12) unchanged.
- [X] T030 [US8] Create `main/…/modules/accommodation/api/response/OwnRoomAssignmentResponse.java` with exactly the fields of http-api.md `OwnRoomAssignment`, and its nested room record `{roomId, buildingId, buildingCode, floor (String), roomNumber}` ([DEC7] Q-R6-1), mapped from `RoomDirectoryQuery.RoomLabel`.
- [X] T031 [US8] Create `main/…/modules/accommodation/api/MeRoomAssignmentController.java`, annotated `@StudentSelfService`, with operation ids `listOwnRoomAssignments` (S-1) and `getOwnRoomAssignment` (S-2). It uses `@Sortable(value = {"startDate", "createdAt"}) PageQuery`, with default `startDate,desc` and `PageResponse.of`.

**Checkpoint:** T027 and T028 pass.

---

## Phase 6: Contract, regression, traceability and pre-PR

- [x] T032 [P] Correct `RoomLabel` in `contracts/accommodation-api.yaml`, the field table and example of `contracts/http-api.md` (with a row in its section 6) and C-17 in `contracts/dependency-contracts.md`. **Done 2026-12-10** in the spec PR ([DEC7] Q-R6-1).
- [X] T033 Write `test/…/modules/accommodation/api/AccommodationContractConformanceIT.java`, following `modules/occupancy/api/OccupancyContractConformanceIT` and `support/OpenApiContractSupport`. It compares the paths, parameters, status codes and required response fields of S-1 to S-4 in the springdoc document with `accommodation-api.yaml`, and ignores operations marked `x-status: BLOCKED`.
- [X] T034 Add the four operation ids to `OpenApiContentIT.IMPLEMENTED_OPERATIONS` in `test/…/platform/web/OpenApiContentIT.java`.
- [X] T035 [P] Add ArchUnit rules to `test/…/architecture/ArchitectureRulesTest.java` (dependency-contracts section 1, "Forbidden edges"): no class outside `accommodation` depends on `accommodation` except through `accommodation.contract`; `accommodation` never depends on `occupancy`. The existing `housingNeverUsesAccommodation` stays.
- [X] T036 Regression: `RoomReservationProbeIT`, `RoomAssignmentSchemaIT` and the housing Inactive-guard tests stay green with the new FK into `room_assignment`. Run `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='RoomReservationProbeIT,RoomAssignmentSchemaIT,*Housing*IT'`.
- [X] T037 Full check in `backend/`: `./mvnw spotless:apply`, then `./mvnw -B clean verify` with Docker running. Inspect `target/surefire-reports` and `target/failsafe-reports`: every test named above ran, and none was skipped except T018 if it is still disabled.
- [ ] T038 Registry, **gated by Q-BA-2**:
  - if the authorized person has locked [DEC2] to [DEC7] in `docs/traceability/source-lock.json`, apply the S1 entries of `registry-delta.json` to `docs/traceability/registry.json` with the exact symbols, test methods (`Class#method`), changesets `accommodation-002-cancellation-request` and `accommodation-003-cancellation-request-pending-index`, and the [DEC5] PO-1 approval_ref. 004-01 to 004-03, 008-01 and 008-02 stay `ready` until CI evidence exists for the PR SHA (constitution §IX); 009-03 stays `in_progress` ([DEC6] Q-BA-3);
  - otherwise leave the registry unchanged and state "traceability NOT TESTED for S2-F14 S1" in the PR ([DEC6] Q-LD-6, as S2-F12 T020).

  Never run `trace.py lock`.

  **Open (2026-12-13):** the S2-F14 decision records (01, 02, 03, 05, 15, 16 and 17, [DEC8] Q7-BA-1) are not yet in `source-lock.json`; the lock is the authorized person's to commit (Q-BA-2). The S1 entries were applied without it, under [DEC8] Q7-LD-2 (T042).

  **2026-12-31:** the question is answered, the lock is not done. Q-BA-2 and Q12-BA-3 ([DEC12]) say "A": the authorized person locks the records in a separate pull request. `source-lock.json` holds none of the S2-F14 records yet, so this task waits for that person.
- [X] T039 From the repository root: `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`; then `trace.py evidence --source-prefix backend/docs/ --strict --reports backend/target/surefire-reports backend/target/failsafe-reports --out backend/target/traceability` with the reports of T037 only; `trace.py impact --file` for each changed file.
- [X] T040 Pre-PR (P07): the scope checks of the member guide against the merge base, with an empty frontend diff. The PR description lists:
  - **2026-12-28:** met by [DEC15]: the S1 `AuditContext` values are confirmed (Q11-A-1), the last open condition.
  - WBS 2.05, the spec path, the US, AC and BR IDs;
  - [DEC5] and [DEC6];
  - the changeset, the HTTP contract version and the tested SHA;
  - backend COMPLETE / PARTIAL / BLOCKED / NOT TESTED per AC.

  The PR stays draft while T018 is disabled or Q-A-1 is unconfirmed. The PR names the frontend lead as reviewer of the corrected v1 ([DEC7]). Do not merge.

  **Open (2026-12-13):** PR #79 merged on 2026-12-11 before these conditions were met; [DEC8] Q7-LD-1 accepts that. T018 is still disabled (T043). The Phase 7 follow-up PR runs the scope checks and lists the items above, and it states that T018 is disabled.
  **Update (2026-12-21):** T018 is enabled and T043 is on `main` (PR #131, which carried the commits of PR #130; #130 was closed as landed). Of the two draft conditions, only Q-A-1 remains: it waits for A's confirmation of the `AuditContext` values (T041). This task closes when A answers and the S1 items above are listed in the PR that records the answer.
- [X] T041 (still open 2026-12-26: Q11-A-1 has no answer from A; [DEC12]) Send A the S1 audit event types and `AuditContext` values for Q-A-1, and update the corresponding row of [DEC6] only with A's recorded answer.
  - **2026-12-28:** met by [DEC15]: A confirms the values (Q11-A-1).
  - **Open (2026-12-13):** A's answer on the event types and targets is recorded in [DEC8] Q7-A-2, so no name changes. The `AuditContext` values wait for the replacement of PR #59 (T043). The [DEC6] row is left unchanged as the history of the question; [DEC8] holds the answer.
  - **Asked (2026-12-21):** the values now on `main` (`AccommodationAudit`) are put to A as question Q11-A-1 (round 11; D's default "A" in [DEC10], pending A): domain `RESIDENCY`; actor role `STUDENT` (the `role` table name); `effective_at` = the recording instant (the request's `submittedAt` or `withdrawnAt` on a success, the refusal's time on a rejection), since a student's own request takes effect when recorded; `corrects_event_id` null. Still open until A's answer is recorded.

---

## Blocked slices S3 to S7 (no implementation tasks)

| Slice | ACs | Blocked by (producer) | Unblocks when |
| --- | --- | --- | --- |
| S2 catalog and scope | 009-01, 009-02, 003-04 | None left for 009-01 and 009-02: both `ready` ([DEC9] Q8-BA-1); operations on `main` (PR #69); A's `AccommodationScope` on `main` (PR #82), its use confirmed ([DEC9] Q8-A-2). 003-04 (transfer authority) was not in Q8-BA-1: its blocker OPEN-02 is delivered, and it waits for the PO's acceptance with S4 | D adds no code of its own; the two ACs are proved by the staff endpoints of S3 onwards |
| S3 allocation | 001-01 to 001-12 | B (r2 text approved by the lead and D, [DEC9] Q8-LD-1, Q8-D-1; interfaces on `main` since PR #123, 2026-12-18, so 001-01 to 001-05 and 001-12 are `ready` in spec revision 12; B's implementations on `main` since 2026-12-28 (PR #194 for the queue, PR #195 for the claim)); architect (G6 of the S3 schema in a schema-only PR, Q8-LD-2); frontend lead (S3 HTTP shapes, Q8-FE-1); lead (G5 of the S3 tasks, Q8-LD-3). PO acceptance done (Q8-BA-1); A's eligibility and scope delivered | G6 passed, the HTTP shapes frozen and the S3 tasks reviewed; end-to-end proof once B's implementations are on `main`. Tasks: Phase 8 (T051 to T076), draft for G5 |
| S4 arrival, moves, departure, cancellations | 002-*, 003-*, 004-04, 004-05, 005-*, 006-01, 006-02, 006-06, 009-05 | S3; C (billing guard port, OPEN-15: on `main` since PR #62, not agreed; finance schema in the master since PR #169, so FC-1 is resolved; `student` tier lock first, FC-2); PO acceptance | S3 merged; FC-2 resolved; C's revision agreed |
| S5 clearance | 006-03 to 006-05, 006-07, 006-08 | C (readiness query C-10, OPEN-03, FC-3; the feed is on `main` since PR #62); lead (OPEN-24 operation); G6 | C's readiness query delivered and agreed. 2026-12-30: interface on `main` (PR #253), D's answers given ([DEC16]); later that day agreed (records 29 and 31) and implemented on `main`. Approved by [DEC18]. Tasks: Phase 14 |
| S6 corrections and reversals | 007-*, 008-04 | C (OPEN-15; `REVERSED` segments in C-09, FC-5); G6; frontend lead review of HTTP v1.1 | All recorded |
| S7 consumers | 009-04, 009-06, 008-03, occupancy switch | PO (009-04 and 009-06; the code of 009-06 is on `main`, PR #168); A (OPEN-23, the 2.08 feed, delegated to A by [DEC11] D-2: mapping of outcome kinds, [DEC6] Q-A-2; OPEN-11 `StudentHome`); C (the map keys of `ReadMonthlyRentHandler`, FC-5; C-09 itself is implemented); lead (owner of `EffectiveHousingFactsPort`, FC-6) | Each part separately |

Each slice gets its own revision of this file when its entry criteria are met. No production fake, stub endpoint or `501` placeholder is written for any of them (research R-16).

---

## Dependencies and execution order

```text
T001 → T002 → P0 (T003, T004 in parallel → T005 → T006, merged)
                 ↓
S1 foundation: T007, T008, T009, T013 in parallel → T010 → T011 → T012; T014; T015; T016
                 ↓
US4: T017, T019, T020 in parallel (fail first) → T021 → T022 → T023 → T024 → T025 → T026 → T018 (after #59)
US8: T027, T028 in parallel (fail first) → T029 → T030 → T031
                 ↓
T033, T034, T035 in parallel → T036 → T037 → T038 → T039 → T040; T041 any time after T023
```

- US4 and US8 share only the foundation. After Phase 3 they can proceed in parallel, but on one branch, so commit them one after the other.
- Never edit `db.changelog-master.xml`, `registry.json` (except T038), `source-lock.json`, the permission catalog or the constitution in this slice.

## Parallel examples

```text
P0:   T003 TransactionKeyLockTest  |  T004 TransactionKeyLockIT
S1:   T007 CancellationRequestSchemaIT  |  T008 CancellationRequestTest  |  T009 RoomDirectoryQueryIT  |  T013 AccommodationFixtures
US4:  T017 CancellationRequestIT  |  T019 CancellationRequestDuplicateRaceIT  |  T020 MeCancellationRequestApiIT
US8:  T027 OwnRoomAssignmentReadIT  |  T028 MeRoomAssignmentApiIT
```

## Implementation strategy

1. **P0 first.** It is small, it unblocks B, and it has no schema.
2. **MVP = US4.** Cancellation requests with audit and the race proof.
3. **US8** follows on the same branch.
4. **One S1 PR**, kept as a draft until #59 is merged and Q-A-1 is confirmed. An AC moves to `implemented` only with CI JUnit evidence for the PR SHA (constitution §IX). Local PASS alone is not `implemented`.

[DEC3]: ../../backend/docs/reviews/sprint2/02-approval-record-s2-f14.md
[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
[DEC7]: ../../backend/docs/reviews/sprint2/16-approval-record-s2-f14.md
[DEC8]: ../../backend/docs/reviews/sprint2/17-approval-record-s2-f14.md
[DEC9]: ../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
[DEC10]: ../../backend/docs/reviews/sprint2/20-approval-record-s2-f14.md
[DEC12]: ../../backend/docs/reviews/sprint2/23-approval-record-s2-f14.md
[DEC13]: ../../backend/docs/reviews/sprint2/24-approval-record-s2-f14.md
[DEC14]: ../../backend/docs/reviews/sprint2/25-approval-record-s2-f14.md
[DEC15]: ../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md
[DEC16]: ../../backend/docs/reviews/sprint2/28-approval-record-s2-f14.md
[DEC17]: ../../backend/docs/reviews/sprint2/32-approval-record-s2-f14.md
[DEC18]: ../../backend/docs/reviews/sprint2/33-approval-record-s2-f14.md
[DEC36]: ../../backend/docs/reviews/sprint2/36-approval-record-s2-closing.md
[DEC11]: ../../backend/docs/reviews/sprint2/22-approval-record-s2-f17.md

---

## Phase 7: Convergence

Appended by `/speckit-converge` on 2026-12-13 (member guide P07), assessed on `main` at `ed78f2c`, after PR #67, #77 and #79 were merged on 2026-12-11. Earlier tasks are unchanged; this section only adds work. Human questions are in `G:\Questions\S2-F14_P07_cau-hoi_theo-vai-tro_2026-12-13.docx` (Q7-…), which is outside the repository.

- [X] T042 CRITICAL: register the six S1 ACs in `docs/traceability/registry.json`, because no S2-F14 AC is in the registry and `trace.py impact --file` links none of the 52 S1 files. The chain must be complete:
  - the S1 entries of `registry-delta.json` (features, stories, ACs with the [DEC5] PO-1 `approval_ref`);
  - `code_links` for `ManageCancellationRequestHandler#submit` and `#withdraw`, `ReadRoomAssignmentHandler#listOwn` and `#readOwn`, `ReadRoomDirectoryHandler#labels`;
  - `test_links` with new stable IDs `TC-S2-F14-<story>-<NN>`, one per tagged test method of T007 to T009, T017, T019, T020, T027 and T028 (`class_name`, `method`, `ac_ids`, `br_ids` as the method tags say);
  - `db_links` for `accommodation-002-cancellation-request` and `accommodation-003-cancellation-request-pending-index`.

  Statuses: 004-01 to 004-03, 008-01 and 008-02 `ready` until the follow-up PR's CI run passes, then `implemented` with that run as evidence (Q7-LD-3); 009-03 `in_progress` ([DEC6] Q-BA-3). **Gated** by Q7-BA-1 (the lock) or Q7-LD-2 (register now, as S2-F12 and S2-F13 did). Until one is answered, keep "traceability NOT TESTED for S2-F14 S1". Never run `trace.py lock`. Per Constitution IX, T038 (missing)
- [X] T043 HIGH: once a replacement for closed PR #59 puts `AuditContext` on `main` (Q7-A-1; A expects it around 2026-12-18, PR number not given, [DEC9] Q8-A-3), attach `AuditContext("RESIDENCY", "STUDENT", now, null)` with `withContext` to the SUCCESS and REJECTED entries in `ManageCancellationRequestHandler`, remove `@Disabled` from `CancellationRequestIT#auditCarriesResidencyContext` and make it pass. BLOCKED until then: main has no `AuditContext`, and AC 009-03's effective time is not stored. Per AC-S2-F14-009-03, T018, T024 step 4 (partial)
  - **Done (2026-12-18):** `AccommodationAudit` attaches `AuditContext("RESIDENCY", "STUDENT", effectiveAt, null)` to all four entries. `effectiveAt` is the request's `submittedAt` or `withdrawnAt` on a success, and the handler's recording instant on a refusal. `CancellationRequestIT#auditCarriesResidencyContext` (TC-S2-F14-009-01) fails without the change and passes with it. Registry: `CODE-S2-F14-006` and the test link added; AC 009-03 stays `in_progress`, because later slices add the other 2.05 writes.
- [X] T044 MEDIUM: add a contention test, in `MeCancellationRequestApiIT` or a new `CancellationRequestContentionIT`. A transaction holds `TransactionKeyLock.lock("student-residency", student)` beyond the platform `lock_timeout` (5000 ms, never changed). Meanwhile S-3, and S-4 on a PENDING request, each return `409 CONCURRENT_RETRY`. No request row is written or changed, and no SUCCESS audit row exists. Assert the actual REJECTED-row behaviour and state it in the PR. Tag `AC-S2-F14-004-01` and `AC-S2-F14-004-03`. No S1 test proves the `CONCURRENT_RETRY` row of the student error table today. Per http-api.md §3 "Errors (student)", Spec FR-004 (partial)
- [X] T045 MEDIUM: record A's answer to Q7-A-2 (event types `CANCELLATION_REQUEST_SUBMITTED` and `CANCELLATION_REQUEST_WITHDRAWN`, and the targets of T023) in a new numbered approval record under `backend/docs/reviews/sprint2/`. If A renames anything, change `AccommodationAudit` and the assertions of T017 in the same PR. Per T041, [DEC6] Q-A-1 (missing)
- [X] T046 MEDIUM: in the follow-up PR, mark `[x]` the tasks that the code on `main` satisfies (T002 to T017, T019 to T037), citing the CI run id and SHA of that PR, and record T001's entry-gate outcome under T001. T018, T038, T040 and T041 stay open with their blockers named. Converge found the code for these tasks, but none of them is ticked: tasks.md still has 1 of 41 marked. Per T001, T037, T040, Constitution IX (partial)
- [X] T047 LOW: if Q7-LD-5 is answered "A", update `contracts/http-api.md` and `contracts/accommodation-api.yaml`, with no shape change and one row in http-api.md section 6:
  - the status lines: S-1 to S-4 are implemented, and `AccommodationContractConformanceIT` reads the YAML;
  - the `CONCURRENT_RETRY` row: the error is answered without a retry, because `AuditedOperations` owns the transaction.

  Per http-api.md header and §3 "Errors (student)" (contradicts)
- [X] T048 LOW: record the lead's answer to Q7-LD-4 on the four places where the code follows a reason other than the task text:
  - T005 `JdbcOperations`, not `JdbcTemplate` (SpotBugs);
  - T016 `StudentSelfService` in `application.authorization` (ArchUnit);
  - T024 step 2 `create`, not `insert` (SpotBugs; T012 already says `create`);
  - T031 operation id `readOwnRoomAssignment`, as the frozen YAML says.

  If the lead rejects one, change the code. Per T005, T016, T024, T031 (contradicts)
- [X] T049 LOW: get the lead's and the owners' acknowledgment (Q7-LD-6) of the S1 change to two tests outside the task list. `modules/identity/infrastructure/web/ContractConformanceIT` (`OTHER_FEATURE_PREFIXES`) and `modules/student/infrastructure/web/StudentContractConformanceIT` (`ACCOMMODATION_PREFIXES`) now skip `/api/me/room-assignments` and `/api/me/cancellation-requests`. Per member guide P06 "notify lead before touching another owner's files" (unrequested)
  - **2026-12-28:** met by [DEC15]: A accepts the change (Q11-A-2).
  - **Open (2026-12-13):** the lead answered [DEC8] Q7-LD-6 "A": the change stays. The relay does not show an acknowledgment from the owners of the two tests (identity and student modules). Still needed: theirs, in a numbered record or on the PR.
  - **Asked (2026-12-21):** Q11-A-2; D's default "A" (keep the change) in [DEC10], pending A.

**Evidence used by this assessment** (local, Docker, `main` at `ed78f2c`):

- `./mvnw -B clean verify -Dit.test='*IT,!ContainerImageIT'`: 378 unit tests passed. 507 integration tests ran: 1 skipped (T018) and 1 failed.
  - The failure is `modules/identity/application/AccountStatusQueryIT#aHeldShareLockMakesAConcurrentDeactivationWaitUntilTheHolderCommits`: "expected 1 session(s) waiting for a lock within PT2S".
  - The test is outside S1 and belongs to the identity module. Run alone, it passed 3 times out of 3. Classified as a timing flake under load, reported to its owner, and not fixed here.
- Every S1 and regression class passed in the full run, with counts:
  - S1 schema, domain and housing contract: `CancellationRequestSchemaIT` 8, `CancellationRequestTest` 7, `RoomDirectoryQueryIT` 4;
  - US4: `CancellationRequestIT` 9 + 1 disabled, `CancellationRequestDuplicateRaceIT` 2, `MeCancellationRequestApiIT` 7;
  - US8: `OwnRoomAssignmentReadIT` 5, `MeRoomAssignmentApiIT` 3, `AccommodationContractConformanceIT` 4;
  - P0: `TransactionKeyLockTest` 6, `TransactionKeyLockIT` 6;
  - regression: `RoomReservationProbeIT` 4, `RoomAssignmentSchemaIT` 3, `OpenApiContentIT` 4, `ContractConformanceIT` 5, `StudentContractConformanceIT` 5, `ArchitectureRulesTest` 29.
- `./mvnw -B -DskipTests verify`: Spotless passes; SpotBugs 0.
- `trace.py validate --strict` passes, and the checker self-tests pass (32).
- `trace.py evidence --strict` fails only on AC-S1-F01-010-01. Its test `ContainerImageIT` is excluded locally, as in CI, where the `image-smoke` job runs it. S2-F14 has no registry entries, so evidence for S1 is NOT TESTED (T042).
- No frontend or workflow file is in the S1 merge.

---

## Implement pass of Phase 7, 2026-12-13

Run by `/speckit-implement` on branch `docs/s2-f14-s1-converge`, from `main` at `0997f03` plus this branch's changes, with the answers of [DEC8] (round 7, all "A", relayed 2026-12-13, no name).

- **Done:** T042 (registry), T044 (`CancellationRequestContentionIT`), T045 and T048 (recorded in [DEC8] Q7-A-2 and Q7-LD-4), T046 (this tick pass), T047 (contract wording, one row in http-api.md section 6).
- **T042 statuses:** 004-01, 004-02, 008-01 and 008-02 `implemented`; their evidence is the CI run of the PR that sets them ([DEC8] Q7-LD-3), whose run id and SHA the PR description gives. 004-03 stays `in_progress`: "any later decision on it is refused" needs AC-S2-F14-004-04 (S4, `draft`). 009-03 stays `in_progress` (T043). US-S2-F14-009 cites only locked sources until [DEC8] Q7-BA-1 is carried out.
- **T044:** both tests passed on their first run. The behaviour already existed (`lock_timeout` 5000 ms, `GlobalExceptionHandler` → `409 CONCURRENT_RETRY`); the test adds the missing proof. A request that times out writes no request row and no audit row of its event type, SUCCESS or REJECTED, because the whole `AuditedOperations` transaction rolls back.
- **Ticks of T046:** T002 to T017, T019 to T037 are satisfied by the code merged in PR #77 and #79 (CI of #79 green on `bc60e38`). Notes: T002's merge order and the rebase on PR #59 did not happen as written (#67, #77 and #79 merged together on 2026-12-11; #59 closed), accepted by [DEC8] Q7-LD-1. T006: the P0 diff has four files, because T005 creates two. T024 step 4 moves to T043.
- **Still open:** T001 (G5 review not recorded), T018 and T043 (`AuditContext`), T038 (lock), T040 (T018 disabled), T041 (`AuditContext` values), T049 (owners' acknowledgment). Each one names its blocker above.

**Evidence** (local, Docker, Windows):

- `./mvnw -B clean verify -Dit.test='*IT,!ContainerImageIT'`: BUILD SUCCESS. 536 unit tests, 0 failures. 602 integration tests, 0 failures, 1 skipped (T018). `CancellationRequestContentionIT` 2/2. Spotless passes; SpotBugs 0 (`BugInstance size is 0`). The `AccountStatusQueryIT` flake of the converge run did not recur.
- `trace.py validate --strict` passes; the checker self-tests pass (32).
- `trace.py evidence --strict` with these reports: 1138 JUnit cases, no integrity error. AC-S2-F14-004-01, 004-02, 008-01 and 008-02 PASSED; 004-03 and 009-03 IN_PROGRESS. The gate fails only on AC-S1-F01-010-01 (NOT_RUN): `ContainerImageIT` is excluded locally, as in CI's main job, and the `image-smoke` job runs it.
- `trace.py impact --file` now links every S1 file that carries a `// TRACE:` marker or an S2-F14 test tag.
- No file under `frontend/` or `.github/` differs from `origin/main`.

## Contract C-13 ahead of S3, 2026-12-18

B's interface-only PR (#123) declares `application.contract.AssignmentOverlapProbe`, and the lead's order is "B merges the interfaces first, D then implements the probe (C-13)" ([DEC9] Q8-B-1). B's S3 submission cannot merge without a production probe (B's T027 merge gate; contract r2 §6 allows no production fake), so the probe goes ahead of the rest of S3. It needs no S3 schema.

- [X] T050 [US1] Implement `AssignmentOverlapProbe` in `accommodation.infrastructure.application.AssignmentOverlapProbeAdapter`, through `ReadRoomAssignmentHandler#hasOverlappingAssignment` and `RoomAssignmentReadRepository#overlapsStay`. Semantics of r2 §6: ALLOCATED and CHECKED_IN only, both ranges inclusive by business day, a CHECKED_IN row counts through its expected end and no further ([DEC2] BA-1), an unknown expected end overlaps every later day, no lock (B holds the per-student key), joins the caller's transaction. Until S3, the days come from `start_date` and `expected_end_date`; S3 switches the query to the reservation interval columns.
  - Tests: `AssignmentOverlapProbeIT`, 7 methods, TC-S2-F14-001-01 to 001-07, tagged `AC-S2-F14-001-11`, the D AC that D chose for the "Probe" row of r2 §7. They cover the 30 June end and 1 July start case, a CheckedIn resident past the expected end, Cancelled and CheckedOut rows, another student's row, an uncommitted row of the caller's transaction, and a reversed range. Changing `>=` to `>` in the query makes 2 of them fail.
  - Not here: B's submission wiring and its AC-S2-F13-002-06, which B proves against this implementation once both are on `main` (r2 §7, "Probe" row). The real cross-feature race of B's submit against D's allocation (r2 §7, AC 001-09) comes with S3.
  - Registry: CODE-S2-F14-007, CODE-S2-F14-008. AC 001-11 moves from `ready` to `in_progress`.

## Phase 8: S3, allocation (user story 1), draft for G5, 2026-12-21

**Status: on `main` since 2026-12-27 (PRs #172 to #174); the lead's G5 review is still not recorded** ([DEC9] Q8-LD-3: "S3 gets its G5 through its own tasks and analysis PR"). The lead merged before T051 was met. The analysis is in [analysis-report.md](analysis-report.md) section 6.

**ACs:** AC-S2-F14-001-01 to 001-12, plus 009-01 and 009-02 for the two staff endpoints (S2 row of the blocked slices table). 001-06 and 001-07 are `blocked` on BR-RM-05, BR-RM-53 and BR-RM-56 (Q9-BA-1). The allocation cannot ship without the room and capacity checks they describe, so S3 merges only after the BA confirms those BRs (analysis S3-H2).

**Decisions used:** [DEC9] (r2, G6 path, DTO review); [DEC10] D's defaults on Q10-AR-1 to 7, Q11-FE-0 to 3 and Q11-LD-1 and 2, each **pending** its addressee. A default that the addressee changes changes the tasks below in a new revision.

### Entry gate

- [X] T051 Confirm the S3 entry criteria, each by a numbered record or a merged PR:
  - **2026-12-28:** met by [DEC15]: G6 (Q10-AR-1), the DTO freeze (Q11-FE-0) and G5 (Q12-LD-1), after the merge. The BA confirms the three housing rules (Q9-BA-1); their registry status is their owner's to change.
  - G6 GO for the S3 group from the architect (Q10-AR-1). PR #121 merged the drafts on 2026-12-23, but no G6 verdict is recorded;
  - the T-1 and T-2 DTOs frozen by the frontend lead (Q11-FE-0);
  - this phase and analysis section 6 reviewed by the lead (G5);
  - B's implementations of `AllocationQueue` and `AllocationClaim` on `main` (needed for T065 and for the merge; tests before then use test-scope doubles, research R-16);
  - the BA's confirmation of BR-RM-05, BR-RM-53 and BR-RM-56 (Q9-BA-1), needed for the merge.

  Already met: L-10 (`application/` before `accommodation/` in the master) and L-11 (`platform/003-btree-gist-extension.xml`), both checked on `main` at `82cfd3d1`; `ROOM_ALLOCATE` granted to `ACCOMMODATION_STAFF` (`OperationPermissions`); `AccommodationScope` (PR #82); `StudentLabels` (S2-F12 C-04); C-13 (PR #131).

  **Outcome, recorded 2026-12-26 ([DEC12]):** not met, so T051 stays open. The user, member D, asked for the implementation on the recommendations, so D works on a **draft** branch, `feat/s2-f14-s3-allocation`, and the merge waits for every line above.
  - G6, the DTO freeze and G5: D's defaults, pending the architect, the frontend lead and the lead.
  - B's implementations: not on `main`. T065 is NOT RUN.
  - BR-RM-05, BR-RM-53 and BR-RM-56: the confirmation is relayed ([DEC12] Q9-BA-1). They are still `draft` in the registry until the owner of housing and room updates them.

  **Update (2026-12-27):** the lead merged S3 (#172), S4 (#173) and S6 (#174) together. The user reports that the lead approved them; no written answer to G5, G6, the DTO review or the PO questions has been given to D, so none is recorded and T051, T089 and T101 stay open. The merge deployed `accommodation-004` to `017`: a change that an answer asks for now needs a new changeset.

  **Update (2026-12-28):** B's implementations are on `main` (PRs #194 and #195) and T065 ran on them (PR #202), so that line is met. The others are not, and T051 stays open.

### Implementation notes, 2026-12-26

A ticked task below means that its code and tests exist on `main`. It does not mean that a gate passed or that an AC is `implemented`. Where the code differs from the task text:

- **T061:** `RoomAssignmentEntity` gains `created` only. S3 inserts assignments and never changes one, so `apply` and `toDomain` come with S4, which does.
- **T062 to T064, T066:** the cases are in `AllocateRoomIT` (one allocation at a time) and `AllocationRaceIT` (last unit, student overlap, deactivation, enrollment, room status, building scope), not one class per race. The claim's code mapping is in `ApplicationAllocationsTest`.
- **T067, T071:** `AllocationApiIT` covers T-1 and T-2 over HTTP, including the whole-queue `firstQualifyingApplicationId`. The 409 codes are proved by code in `AllocateRoomIT`; over HTTP one refusal of each endpoint is checked, because `GlobalExceptionHandler` maps them all the same way.
- **T068, lock scope:** only the target student's eligibility is locked. Higher-ranked candidates are read fresh after the locks, without a lock: a change that commits later is ordered after this allocation. The queue is read again after the locks and compared in B's published order.
- **T068, contention:** a lock timeout is `409 CONCURRENT_RETRY` with no audit row, as in S1. A candidate that enters the queue between the first read and the claim is answered the same way.
- **T068, residents:** a CHECKED_IN resident who is still there after the expected end keeps counting against capacity for other students. It does not block their own next stay.
- **T072:** `x-status` is `PROPOSED`, not `FROZEN`, because the frontend lead has not answered.
- **T075:** 001-06 and 001-07 are implemented and tagged in the tests, but not in the registry, as the task says.

### Schema (after G6)

- [X] T052 Move the drafts `schema-draft/s3/004` to `014` into `backend/src/main/resources/db/changelog/accommodation/`, with the changes the G6 answer asks for, numbered in merge order. Pass `DMS_BUSINESS_TIMEZONE` to the changelog parameter `dms.businessTimezone` through `spring.liquibase.parameters` (schema-draft README, "Business zone"). Delete `schema-draft/s3/` in the same PR.
- [X] T053 [P] Write `test/…/modules/accommodation/infrastructure/persistence/AccommodationMigrationIT.java` from `schema-draft/verification/S3SchemaDraftIT.java`, now against the master: the 11 methods of the README table, plus one run with a non-default business zone. Tag `AC-S2-F14-001-09` (exclusion constraint) and `AC-S2-F14-001-07` (intervals).
- [X] T054 Update the direct inserts that break once the columns are `NOT NULL` (README, "Effect on existing tests"): `AccommodationFixtures#assignment`, `RoomAssignmentSchemaIT`, and `housing/…/HousingFixtures#assignment` (housing; changed under [DEC4] L-13, the lead reviews). The 38 affected tests stay green, with unchanged assertions.
- [X] T055 Switch `RoomAssignmentReadRepository#overlapsStay` (C-13, T050) to the reservation interval columns. `AssignmentOverlapProbeIT` stays green with unchanged assertions.

### Housing contract C-06 (D writes in housing, lead reviews, [DEC5] L-17)

- [X] T056 [P] Write `test/…/modules/housing/application/RoomCapacityLockIT.java`, extending `PostgresIT`: lock order (buildings `FOR SHARE`, types `FOR SHARE`, rooms `FOR NO KEY UPDATE` (R-03), ascending id); the facts over `[from, until)` (status, building, type segments, capacity segments); an allocation racing a change to UnderMaintenance (DR-07); an allocation racing a capacity revision; two rooms of one building locked concurrently without waiting.
- [X] T057 Create `main/…/modules/housing/contract/RoomCapacityLock.java` (`RoomCapacityFacts lock(Set<UUID> roomIds, Instant from, Instant until)`, `MANDATORY`) and its housing implementation, as dependency-contracts.md C-06. No callback into accommodation.

### Domain (tests first)

- [X] T058 [P] [US1] Write `test/…/modules/accommodation/domain/ReservationIntervalTest.java`: 00:00 business time on `start_date`; the end at 00:00 after `expected_end_date`; an open-ended interval; half-open touching intervals do not overlap; a CHECKED_IN row counts until 00:00 on E + 1 (001-07, 001-11).
- [X] T059 [P] [US1] Write `test/…/modules/accommodation/domain/AllocationRulesTest.java`:
  - capacity checked in every interval where reservations or capacity change (001-07);
  - the skip reason of a higher-ranked candidate, first in the order `NOT_STUDYING`, `ACCOUNT_INACTIVE`, `OVERLAPPING_ASSIGNMENT`, `NO_CAPACITY_FOR_STAY` (001-02);
  - a qualifying higher-ranked candidate refuses the allocation with `CANDIDATE_OUT_OF_ORDER` (001-02);
  - preferences and missing gender never block (001-03).
- [X] T060 [US1] Create in `main/…/modules/accommodation/domain/`: `ReservationInterval`, `SkipReason`, `AllocationRules`, the allocation transition of `RoomAssignment`, and the new codes in `AccommodationError` (http-api.md staff error table).

### Persistence

- [X] T061 [US1] Make `RoomAssignmentEntity` writable (`created`, `apply`, `toDomain`; [DEC6] Q-LD-8). Add the entities and write repositories for `residency_event`, `allocation_skip` and `assignment_outcome`. Add the outcome sequence writer with the upsert of DM-16, called last in the transaction.

### Tests for user story 1 (write first; they fail before T068 to T070)

- [X] T062 [P] [US1] Write `test/…/modules/accommodation/application/AllocateRoomIT.java`, extending `PostgresIT`, through the handler, with a test-scope `AllocationQueue` and `AllocationClaim` until B's are on `main`, and a fixed `Clock`. One method per case, each tagged with its AC:
  - (a) success writes one ALLOCATED assignment, its skips, one `residency_event`, one audit entry and one outcome (001-01);
  - (b) a lower-ranked candidate is allocated after skips are recorded, and a qualifying higher-ranked one refuses it with nothing written (001-02);
  - (c) a preference for another room and a missing gender do not block (001-03);
  - (d) the cutoff: one second before it succeeds; exactly at it, and after a lock wait that crosses it, is refused (001-04);
  - (e) not STUDYING, revision changed and already allocated are each refused (001-05);
  - (f) a room that is not Available, or whose effective type is not Active, is refused (001-06);
  - (g) capacity is checked in every interval of the stay (001-07);
  - (h) a resident's row counts only until E + 1 (001-11);
  - (i) an Inactive account is refused, and after reactivation the allocation succeeds (001-12);
  - (j) every refusal leaves only the REJECTED audit (001-10).
- [X] T063 [P] [US1] Write `AllocationLastUnitRaceIT`: two allocations for the last unit, 20 repetitions; exactly one commits; an independent count never exceeds capacity (001-08).
- [X] T064 [P] [US1] Write `StudentOverlapRaceIT`: two allocations for one student over overlapping stays, at most one commits (001-09).
- [X] T065 [US1] Write the cross-owner rows of r2 §7 against B's real implementations: a failure after the claim leaves the application unallocated with the same revision (row 5); B's submit racing D's allocation on the shared key (001-09).
  - `RealQueueAllocationIT`, on the base `RealQueueIT` that `CancelledAllocationQueueIT` (T100) also uses. It also covers the claim's refusals, the cutoff, two allocations of one application, and a withdrawal racing an allocation.
  - **2026-12-28:** four tests added after a check of each S3 AC against its tests: the student's edit and withdrawal after the allocation (001-01), an arrival after the cutoff (001-04), and an allocation racing a move and a continuation of the same student (001-09). 001-01 to 001-05, 001-08 to 001-10 and 001-12 move to `implemented` in the registry; 001-11 follows with C-09 (Phase 13).
- [X] T066 [P] [US1] Write `AllocationVsDeactivationRaceIT` (DR-39) and `AllocationVsRoomStatusRaceIT` (DR-07).
- [X] T067 [P] [US1] Write `test/…/modules/accommodation/application/AllocationCandidateReadIT.java`:
  - B's order kept;
  - the skip reasons of T059;
  - `firstQualifyingApplicationId` taken over the whole queue when the candidate is on a later page;
  - labels only, through `StudentLabels`;
  - no row locked and nothing written (001-02, 001-03).

### Implementation for user story 1

- [X] T068 [US1] Add `allocate` to `ManageRoomAssignmentHandler`. It follows plan.md "Lock order per command", row Allocate: eligibility rows; `AccommodationScope.lockedOf`; B's claim; `RoomCapacityLock`; the per-student key. Then it runs fresh checks, reads the clock after the locks, and writes everything in one `TransactionTemplate` transaction through `AuditedOperations`. B's codes are mapped as research R-14 says. The audit context is domain `RESIDENCY`, actor role `ACCOMMODATION_STAFF`, effective at recording; confirm this with A in the PR (analysis S3-L1).
- [X] T069 [US1] Create `ReadAllocationCandidateHandler` (T-1): B's unlocked queue, D's evaluation per candidate for one room, labels through `StudentLabels`, the common page and `firstQualifyingApplicationId`.
- [X] T070 [US1] Create the controllers and records:
  - `api/AllocationCandidateController` (T-1) and `api/RoomAssignmentController` (T-2, POST only in S3);
  - `api/request/AllocateRoomBody`;
  - `api/response/AllocationCandidateResponse`, `AllocationCandidatePageResponse`, `RoomAssignmentResponse`, `StudentLabelResponse`, `AllocationSkipResponse`.

  The fields are exactly those of http-api.md, as frozen in T051.

### HTTP, contract and regression

- [X] T071 [P] Write `AllocationCandidateApiIT` and `AllocateRoomApiIT`:
  - 401; 403 for System Administrator, Housing Manager, Finance, Maintenance and Student (009-01);
  - 404 for a room outside the caller's scope, the same as for a missing room (009-02);
  - `CSRF_INVALID`; 400 for an unknown field and a malformed id;
  - each 409 code once; 201 with `Location`.
- [X] T072 Set `x-status: FROZEN` on T-1 and T-2 in `accommodation-api.yaml`, with the freeze in http-api.md section 6. Add both operation ids to `OpenApiContentIT.IMPLEMENTED_OPERATIONS`. `AccommodationContractConformanceIT` then checks them.
- [X] T073 Add ArchUnit rules: accommodation reaches application, student and housing only through their `contract` packages; no class outside housing depends on `RoomCapacityLock`'s implementation.
- [X] T074 Regression: `RoomReservationProbeIT`, the housing Inactive-guard tests, S1's ITs and `MigrationIT` stay green.
- [X] T075 Registry: code, test and db links for 001-01 to 001-12, 009-01 and 009-02, with the exact symbols, methods and changesets. 001-06 and 001-07 are linked only once the BA's confirmation makes them `ready`. Never run `trace.py lock`.
- [X] T076 Full check: `./mvnw spotless:apply`, `./mvnw -B clean verify` with Docker running; `trace.py validate --strict`, `evidence` with these reports only, and `impact --file` per changed file; an empty frontend diff. The PR description follows P07 and lists COMPLETE, PARTIAL, BLOCKED or NOT TESTED per AC. It stays draft until T051 is fully met. Do not merge.
  - **2026-12-27:** done by the CI of #172 (`cd6ebc2d`), #173 (`8a09b13d`) and #174 (`65c98056`), all green. The lead merged them before T051 was met.

---

## Phase 9: 2.08 handoffs ahead of S7 (009-06, then 009-04), draft for G5, 2026-12-23

A declared both 2.08 contracts on `main` in PR #119: `notification.contract.AccommodationAuditScope` (C-15), which 2.08's audit history (`ReadAuditHistoryHandler`) and failure queues (`NoticeFailureAccess`) already call, and `notification.contract.AccommodationOutcomeFeed` (C-11), which `ManageNoticeHandler#poll` reads through an `ObjectProvider` and skips while no bean exists. `notification` does not depend on `accommodation`, so D implementing both interfaces adds the edge `accommodation → notification.contract` and no cycle.

- **009-06 needs no S3 schema.** S1 already writes RESIDENCY audit entries (`AccommodationAudit`: targets `CANCELLATION_REQUEST` and `ROOM_ASSIGNMENT`), so the scope check can ship ahead of S3, the way C-13 did (Phase "Contract C-13 ahead of S3"). It is a read: it takes no lock and joins no D transaction.
- **009-04 ships with S3.** `assignment_outcome` has a foreign key to `residency_stay` (PR #121, `s3/014-assignment-outcome.xml`), and T061 already writes the ALLOCATED outcome. This phase adds only the feed's read side; S4 to S6 add their own outcome writes.

**Update (2026-12-26).** D delegated the implementation of both interfaces to A ([DEC11] D-2, 2026-12-25), and A's scope check merged in PR #168 the same day, ahead of T077. What that leaves:

- **009-06:** T081, T082 and T083 are done by A's code, T078 and T079 in part by `ResidencyAuditScopeIT`. D writes no second adapter: two `RESIDENCY` beans would break 2.08. T080, the gaps named under T078 and the registry links of T084 remain.
- **009-04:** A implements the feed (T085 to T088) over D's `assignment_outcome`, so it still follows D's S3 schema and T061. D reviews it.

Both ACs are `blocked` and have no `approval_ref`. **No remaining code task of this phase starts before T077 is met** (constitution §IX, G4 and G5).

**Design of the scope check (proposal P-11, "at least one affected room"):**

1. `inScope(staff, ids)`: read each id's target through the platform lookup of OPEN-25 (domain `RESIDENCY` only); map `CANCELLATION_REQUEST` → its assignment → room and `ROOM_ASSIGNMENT` → room through D's own read repository; map rooms to buildings through `housing.contract.RoomDirectoryQuery#labels`; keep the ids with at least one room in `AccommodationScope#of(staff)`. One query per step for the whole batch, not one per id.
2. `recordInScope(staff, recordType, recordRef)`: the same mapping for one record reference, with the record types of Q13-A-3.
3. Anything unknown answers "not in scope", with no exception and no detail: an id of another domain, an unknown id, an unknown record type, a reference that is not a UUID, or a staff account with an empty scope (no Accommodation Staff role).
4. A target type added by a later slice (stay, event, clearance) extends the mapping in that slice's PR, with its own test. A transfer's entry affects both rooms; that case comes with S4.

### Entry gate

- [X] T077 Entry gate for this phase. All of the following, each with a recorded human answer from the question sheet of 2026-12-23, filed as the next S2-F14 approval record:
  - **2026-12-28:** met by [DEC15]: Q13-PO-1, Q13-PO-2, Q13-A-2, Q13-A-3 and Q13-LD-2.
  - the PO accepts 009-06 (Q13-PO-1) and 009-04 (Q13-PO-2), which gives each AC its `approval_ref`;
  - A confirms that PR #119 closes C-11 and C-15 (Q13-A-1) and answers the kind mapping (Q13-A-2) and the record references (Q13-A-3);
  - the lead accepts the platform lookup (Q13-LD-1, OPEN-25) and this phase's G5 and delivery order (Q13-LD-2).
  If 009-06 is accepted and 009-04 is not, T078 to T084 go ahead alone. Record the outcome here.
  - **Update (2026-12-26):** PR #168 delivers the platform lookup, so Q13-LD-1 needs no answer, and implements C-15 as A declared it, which settles that half of Q13-A-1. Still needed: Q13-PO-1, Q13-PO-2, Q13-A-2, Q13-A-3 (the feed's half) and Q13-LD-2 for the tasks that remain.

  - **Update (2026-12-27):** D wrote the remaining tests of 009-06 (T078 to T080) and the links of T084 before this gate was met. They change no behaviour. The gate itself stays open: 009-06 stays `blocked`, without an `approval_ref`, until Q13-PO-1 is answered.

### 009-06, tests first

- [X] T078 [P] [US9] `test/…/modules/accommodation/infrastructure/notification/AccommodationAuditScopeIT` (real PostgreSQL, fixtures of T013, audit rows written by the real S1 handlers). TC-S2-F14-009-02 onwards, method-level tags `AC-S2-F14-009-06` and `BR-AUTH-04`:
  - (a) staff of building A; a submitted request on a room of A → its entry is in scope; the same for a room of B → not in scope;
  - (b) a refused submit (target `ROOM_ASSIGNMENT`) is in scope by the assignment's room;
  - (c) a withdrawal entry is in scope by the request's assignment's room;
  - (d) a mixed batch of A, B, unknown and APPLICATION-domain ids returns exactly the A ids;
  - (e) a staff account without the Accommodation Staff role, and one with no building, get an empty set;
  - (f) after the staff member's buildings change, the next call answers with the new scope (009-02's "next request" rule);
  - (g) `domain()` is `RESIDENCY`.
  Mutation check: answering "in scope" for every id must fail (a), (d) and (e).
  - **Partly done (PR #168, 2026-12-25):** A's `ResidencyAuditScopeIT` covers (a), (b), (c), (d), (f), (g) and the empty-scope half of (e), with entries written by the real S1 handler. Open: a staff account without the Accommodation Staff role in (e), the mutation check, and the tags `AC-S2-F14-009-06` and `BR-AUTH-04`.
  - **2026-12-27:** (e) is `anAccountWithoutTheAccommodationStaffRoleSeesNone` (a Finance Staff account, and a member whose role is removed); the tags are added. All 8 tests of the class pass. Mutation check: with every id and record answered "in scope", 7 of the 8 fail, (a), (d) and (e) among them; the eighth expects every entry in scope.
- [X] T079 [P] [US9] Same class: `recordInScope` for `ROOM_ASSIGNMENT` and `CANCELLATION_REQUEST` in and out of scope; an unknown record type, a reference that is not a UUID and an unknown UUID each answer `false` without an exception.
  - **Partly done (PR #168):** every case is in `ResidencyAuditScopeIT`, which also accepts the notice record type `ASSIGNMENT`. Open: the tag `AC-S2-F14-009-06`.
  - **2026-12-27:** the tag is added and the tests pass.
- [X] T080 [US9] Consumer test through 2.08's real audit-history endpoint (A's `ReadAuditHistoryHandler`, called over HTTP, A's files unchanged): Accommodation Staff of building A see D's entry for a room of A and not the entry for B, and the response reveals nothing about the B entry. Tag `AC-S2-F14-009-06`. If A prefers to own this test in its module, A says so in Q13-A-1 and the task moves to A.
  - **2026-12-27:** written as `accommodation.api.ResidencyAuditHistoryIT`, on entries of the real 2.05 commands; it also covers a move between two buildings and a building change within one session. All 4 tests pass, and all 4 fail under the mutation of T078. Requiring every room of a move in scope, instead of at least one, fails the move test.

### 009-06, implementation

- [X] T081 (done by A, PR #168) Platform lookup of OPEN-25, as the lead answers Q13-LD-1: `AuditQuery#targetsOf(String domain, Collection<UUID> ids)` → `Map<UUID, AuditTarget>` (target type, target id), one query, ids of other domains left out; with its own platform test. The lead reviews it as the owner of `platform.audit`; no change to `audit_event`.
- [X] T082 [US9] (done by A, PR #168: `ReadAuditScopeHandler`, `roomsOf` on both read repositories) D's read side: `ReadRoomAssignmentHandler` (or a focused read handler) answers the room ids of a set of assignment ids and of request ids, through `RoomAssignmentReadRepository` and `CancellationRequestReadRepository`, one query each.
- [X] T083 [US9] (done by A, PR #168, as `ResidencyAuditScopeAdapter`; its TRACE comments name the S2-F17 ACs, and T084 adds this one) `accommodation.infrastructure.notification.AccommodationAuditScopeAdapter implements AccommodationAuditScope` with the design above; `// TRACE: US-S2-F14-009 AC-S2-F14-009-06 BR-AUTH-04` on both methods. Takes no lock, opens no transaction of its own.
- [X] T084 [US9] ArchUnit: accommodation reaches `notification` only through `notification.contract`; `notification` still does not depend on `accommodation`. Registry: CODE and TC links for 009-06, which moves to `in_progress`, then `implemented` only on the CI JUnit evidence of the merging PR. Full check as in T076, in a PR of its own from `main`.
  - **2026-12-28:** met by [DEC15]: 009-06 is accepted and `implemented`.
  - **2026-12-27:** both ArchUnit rules already exist in `NotificationModuleBoundaryTest` (A), so none is added. The CODE and TC links are in the registry. The status stays `blocked`, not `in_progress`, until T077 is met.

### 009-04, with S3 (after T061), implemented by A ([DEC11] D-2)

- [X] T085 [P] [US9] `AccommodationOutcomeFeedIT` (real PostgreSQL), tag `AC-S2-F14-009-04`: `readAfter(position, limit)` returns at most `limit` events above `position`, ascending; `highestPosition` lets a consumer advance past outcome types that are not sent to 2.08 (Q13-A-2); a rolled-back allocation leaves no event; each event carries the kind, student, record type and reference of Q13-A-2 and Q13-A-3 and no reason or personal data; a read while another transaction holds the outcome-sequence lock returns at once (snapshot, no lock).
- [X] T086 [US9] Race test: two allocations commit in the opposite order of the reads of a polling consumer; the consumer never skips a committed event (DM-3, the commit-order sequence of DM-16).
- [X] T087 [US9] `accommodation.infrastructure.notification.AccommodationOutcomeFeedAdapter implements AccommodationOutcomeFeed`, reading `assignment_outcome` through a focused read repository and mapping `outcome_type` to 2.08's kinds as Q13-A-2 decides; `// TRACE: US-S2-F14-009 AC-S2-F14-009-04`.
- [X] T088 [US9] Consumer test: `ManageNoticeHandler#poll(RESIDENCY, …)` on a committed allocation creates one ROOM_ALLOCATED notice for the student, and a second poll creates none (event id deduplication). Registry: CODE and TC links for 009-04, `in_progress` until S4 to S6 write their outcomes; `implemented` only once every outcome the AC lists is written and proved.
  - **2026-12-30:** T085 to T088 done by A (record 22 D-2) on `feat/s2-f17-real-producer-acceptance`: `AccommodationOutcomeFeedAdapter`, `AssignmentOutcomeReadRepositoryAdapter`, and `AccommodationOutcomeFeedIT` (contract, skipped types, rollback, no lock either way, concurrent commits never show a reader a hole, and 2.08's poller: one notice per outcome and owner, none on a re-read). 009-04 is not in the registry yet, so its links wait for that entry; D reviews the feed.
- [X] T142 [US9] 009-04, the whole write side: `AccommodationOutcomeFeedIT#everyCommandStoresOneOutcomeInItsTransactionAndNoneWhenRefusedOrRolledBack` runs each of the nine commands rolled back at commit, committed and refused; `#aFailingNoticeNeverBlocksOrUndoesACommandAndIsDeliveredLater` proves the consumer half. Registry links added.
- [X] T143 [US3] 003-02: `TransferAndCheckoutIT#aTargetThatLosesABedLaterInTheStayIsRefused` and `#aStudentStillLivingInAThirdRoomIsNotMoved`, the two refusals without a test. BR-RM-56 is confirmed ([DEC36] D36-2), so the AC is `implemented`.
- [X] T144 [US9] 009-04: C-09 and C-18 satisfy the criterion for 2.06 and occupancy; only 2.08 reads the cursor feed ([DEC36] D36-1). The AC is `implemented`.
- [X] T145 Registry and spec after record 36: BR-RM-56 confirmed; 001-07 registered with its links; 007-03 reworded ([DEC36] D36-3), with a refused allocation during the conflict added to `CheckInIT#anOverstayRefusesNewAllocationsAndEndsWhenTheLaterStayIsCancelled`.

---

## Phase 10: S4, arrival, moves, departure and cancellations, 2026-12-27

**Status: on `main` since 2026-12-27 (PR #173).** A ticked task means that its code and tests exist there. It does not mean that a gate passed: T089 is open, and the lead merged before it was met.

**ACs:** 002-01 to 002-08, 003-01 to 003-05, 004-04, 004-05, 005-01 to 005-03, 006-01, 006-02 (opening only), 006-06, 007-03 (derived from the same presence rules) and 009-05; 009-01 to 009-03 for the new endpoints.

- [X] T089 Entry gate, each by a numbered record or a merged PR: S3 merged; the PO's acceptance of the S4 ACs (Q12-BA-1); G6 for `accommodation-015` and `016` (Q14-AR-1, Q14-AR-2); the frontend lead's review of T-3 to T-14 (Q14-FE-1 to 3); this phase reviewed by the lead (G5); the BA's answers to Q14-BA-1 to 5 ([DEC13]).
  - **2026-12-28:** met by [DEC15]: G4, G5, G6, the DTO freeze and the BA's answers, except Q14-BA-1, which stays D's default.
- [X] T090 Schema `accommodation-015` and `016`, with fresh, upgrade, constraint and rollback cases in `AccommodationMigrationIT`.
- [X] T091 Housing contract `BuildingRoomsQuery` for the scoped lists, in its own commit (Q14-LD-1), with `RoomDirectoryQueryIT`.
- [X] T092 Domain: `RoomAssignment` transitions, `ResidencyStay`, `Clearance`, `CancellationRequest#decide`; `RoomAssignmentTest`.
- [X] T093 Check-in, repeat and continuation (002-*, 007-03): `ManageResidencyHandler#checkIn`; `CheckInIT`.
- [X] T094 Transfer and checkout (003-*, 006-01, 006-02, 006-06, 009-05): `TransferAndCheckoutIT`.
- [X] T095 Staff cancellation and decisions (004-04, 004-05, 005-*): `ManageAssignmentCancellationHandler`; `AssignmentCancellationIT`.
- [X] T096 Races on a real PostgreSQL (002-02, 002-03, 003-05, 004-04, 009-02): `ResidencyRaceIT`.
- [X] T097 Endpoints T-3 to T-14 and their contract: `ResidencyApiIT`, `AccommodationContractConformanceIT`, `OpenApiContentIT`.
- [X] T098 Audit of a move visible to staff of both buildings (extends A's scope check, Q14-A-1): `TransferAndCheckoutIT`.
- [X] T099 Registry: the S4 ACs with their spec status, and their code, test and db links.
- [X] T100 004-05 through B's real `AllocationQueue`: `CancelledAllocationQueueIT`.
  - **2026-12-27:** written on top of B's PR #194, so it merges after that PR. The claim is still the test double, which sets the same `allocated_at` marker; the real claim is T065. The AC stays `blocked`.
  - **2026-12-28:** merged in PR #202 and runs on the real queue and the real claim. The AC is `draft`: it waits for the PO (Q12-BA-1).
- [X] T111 004-03: a withdrawn request can no longer be approved or rejected (`AssignmentCancellationIT#aWithdrawnRequestCanNoLongerBeDecided`). It was the last part of 004-03 without a proof, so the AC moves to `implemented` in the registry.

---

## Phase 11: S6, corrections and reversals, 2026-12-27

**Status: on `main` since 2026-12-27 (PR #174).** A ticked task means that its code and tests exist there; T101 is open, and the lead merged before it was met.

**ACs:** 007-01, 007-02 (D's side), 007-04 to 007-07 and 008-04; 009-01 to 009-03 for the two endpoints.

- [X] T101 Entry gate, each by a numbered record or a merged PR: S4 merged; the PO's acceptance of the S6 ACs; G6 for `accommodation-017` (Q15-AR-1); the frontend lead's review of T-15, T-16 and HTTP v1.1 (Q15-FE-1 to 3); this phase reviewed by the lead (G5); the BA's answers to Q15-BA-1 to 5 ([DEC14]).
  - **2026-12-28:** met by [DEC15]: G4, G5, G6, the DTO freeze and the BA's answers.
- [X] T102 Schema `accommodation-017`, with its constraint and rollback cases in `AccommodationMigrationIT`.
- [X] T103 Domain: corrected times and undone changes of `RoomAssignment`, `ResidencyStay`, `Clearance`; `RoomAssignmentTest`.
- [X] T104 Corrections (007-01, 007-02): `ManageResidencyEventHandler#correct`; `ResidencyCorrectionIT`.
- [X] T105 Reversals of an arrival, departure, cancellation, transfer and continuation (007-04 to 007-07): `ManageResidencyEventHandler#reverse`; `ResidencyCorrectionIT`.
- [X] T106 Races on a real PostgreSQL: two reversals of one event; a reversed cancellation against a move into the last bed: `ResidencyRaceIT`.
- [X] T107 The student sees a reversed transfer as `REVERSED` (008-04): `ResidencyCorrectionIT`.
- [X] T108 Endpoints T-15 and T-16 and their contract: `ResidencyApiIT`, `AccommodationContractConformanceIT`, `OpenApiContentIT`.
- [X] T109 Registry: the S6 ACs with their spec status, and their code, test and db links.
- [ ] T110 007-02 with C's reader of the outcome: NOT RUN: C's reader does not exist yet. C-09 is agreed and implemented (Phase 13).
  - **2026-12-30:** checked again on `main`: no finance code reads `assignment_outcome`. Billing refuses a stay revision that a correction has changed, but nothing tells it to reopen an issued month. Asked on PR #272.
  - **2026-12-31:** checked on `main` at `ab76fa93`, with PRs #262, #279, #284, #288 and #318: still open. Finance recalculates from `ResidencyFactsPort` and refuses a changed stay revision, but `specs/015-s2-metering-billing/contracts/current-delivery-gaps.md` lists "a residency correction after issuance has no Finance origin". A Finance route for it is in work on `fix/s2-f15-correction-gaps`; it is started by Finance Staff and does not read `assignment_outcome`. Record 36 D36-4 accepts that route ([DEC36]). Once it is on `main`, this task needs one PostgreSQL test over both real modules: an issued month; a real 2.05 correction and a real reversal, each leaving one `CORRECTED` or `REVERSED` outcome with the stay's new revision; then `POST /api/finance/residency-corrections`, which reads that same revision through C-09 and posts the exact difference once, a repeat posting nothing more. 2.05 itself must change no charge.

---

## Phase 12: S7, the occupancy dashboard on real data (C-18), 2026-12-27

**Status: on `main` since 2026-12-28 (PR #191).** A ticked task means that its code and tests exist there; T118 is the frontend's.

**ACs:** none of S2-F14. It gives the S1-F05 dashboard its live source: 001-01, 001-05, 001-06, 001-08, 001-09, 002-02, 002-03 and 002-05. No AC changes status. (T111 is in PR #175.)

- [X] T112 Entry gate: the lead's review of the two contracts (`RoomInventoryQuery` in housing, `ResidencyOccupancyQuery`), the frontend lead's review of the value `LIVE` of `source`, and the acceptance of the `draft` and `blocked` S1-F05 ACs above.
  - **2026-12-28:** met by [DEC15]: Q16-LD-1 and Q16-FE-1. The acceptance of the S1-F05 ACs is not part of it and stays with their owner.
- [X] T113 Housing contract `RoomInventoryQuery`, in its own commit: `RoomInventoryQueryIT`.
- [X] T114 `accommodation.contract.ResidencyOccupancyQuery` and its read side.
- [X] T115 `LiveOccupancyReadRepositoryAdapter`, `source=LIVE` and `roomId`; the synthetic source stays opt-in for development: `OccupancySourceProfileTest`.
- [X] T116 The dashboard over real 2.05 commands, against a tally of the stored statuses: future, present, cancelled, departed, moved, reversed, overstay, no-show, type change, scope and histories: `LiveOccupancyIT`.
- [X] T117 `occupancy-api.yaml`, the S1-F05 plan and quickstart, and the registry links.
- [X] T118 Frontend: add `'LIVE'` to the two `source` types in `frontend/src/api/types.ts` (frontend lead). Nothing breaks without it: the pages only test for the two old values.

---

## Phase 13: C-09, the residency facts for billing, 2026-12-28

**ACs:** 001-11 (its billing part). The terms are FC-5 in `contracts/dependency-contracts.md`, agreed by [DEC15] Q9-C-3.

- [X] T119 [US1] `ReadResidencyFactsHandler` implements `finance.contract.ResidencyFactsPort` over one read-only statement, without locks.
- [X] T120 [US1] `ResidencyFactsIT`: overstay, held bed, move at midnight, late correction and revision mismatch, reversed move and arrival, a running and a future period, unknown stays. The nights are counted with C's `BillableNightPolicy`.
- [X] T121 Registry: 001-11 `implemented`; contract and plan updated.
- [X] T122 A whole month's rent through C's `ReadMonthlyRentHandler`. Proved by C's `MonthlyChargeAdmissionIT` (PR #279) on D's real C-09 and the real housing facts: a midnight transfer and a checkout priced per night and issued, a held-only month as `NO_CHARGE`, an overstay. C keys revisions by stay since PR #272.

---

## Phase 14: S5, clearance and its review items, 2026-12-30

**Status: on `main` since 2026-12-30 (PR #260).** The questions Q17-* below are answered ([DEC18]).

**ACs:** 006-03, 006-04, 006-05, 006-07 and 006-08; 009-01 to 009-03 for the new endpoints and writes. It also proves the finance part of 006-02. It adds no route to finalize or hold a clearance ([DEC3] BA-8).

**What can start:** T124 to T138 on a test-scope double of `FinancialReadinessQuery`, in a draft PR, as S3 did with B's queue. T139 needs C's implementation.

### Design, where the code on `main` differs from the plan

| # | Earlier design | On `main` | S5 does |
| --- | --- | --- | --- |
| S5-D1 | Clearance keeps `finance_reference_id` (uuid) | C's `BalanceReference` is a time and a ledger revision; it has no uuid | `accommodation-018` adds `finance_reference_at`, `finance_ledger_revision`, `finance_student_revision`, `blocking_categories` and `evaluated_at`. The two old columns stay unused (Q17-AR-1) |
| S5-D2 | `finance_feed_checkpoint.cursor` is text | `readAfter(long position, int limit)` | `position bigint not null default 0`, no seeded row (Q17-AR-1) |
| S5-D3 | D adds `SchedulingConfig` (C-16) and advances the checkpoint in a second transaction | `platform.scheduling.SchedulingConfig` and `SingleRunJobs` exist | Reuse both. One event is one `runOnce` transaction: effect and checkpoint commit together, checkpoint last |
| S5-D4 | Evaluation by the poller "or first read" | Not built | Jobs only: a GET writes nothing. A sweep evaluates PENDING clearances, oldest `evaluated_at` first, so a clearance with no later finance event is still evaluated |
| S5-D5 | Locks: key → stay → clearance → C | FC-2 is agreed: `student` before C's guard | `StudentEligibility.readLocked` → per-student key → the student's stays, ascending id → their clearances → `FinanceBillingGuard` → capture the reference → `evaluate` ([DEC16] R-3) |

### Gate and foundation

- [x] T123 Entry gate, before the S5 PR leaves draft, each by a numbered record or a merged PR: C's agreement to [DEC16] and its implementation (Q17-C-1, Q17-C-2); the lead on this phase (G5, Q17-LD-1) and R-5 (Q17-LD-2); G6 for `accommodation-018` to `020` (Q17-AR-1); the PO's acceptance of the five ACs (Q17-PO-1); the BA on Q17-BA-1 and Q17-BA-2; the DTOs of T-17 to T-19 (Q17-FE-1); A on the new operation and the audit events (Q17-A-1, Q17-A-2).
  - **2026-12-30:** met for C (Q17-C-1 and Q17-C-2: record 29, C-R0 to C-R2) and for R-5 (Q17-LD-2: record 31). Open: Q17-LD-1, Q17-AR-1, Q17-PO-1, Q17-BA-1, Q17-BA-2, Q17-FE-1, Q17-A-1 and Q17-A-2. Record 31 also moves the integration of #260 to A; D did it on the user's instruction, so A reviews it.
  - **2026-12-30 (later):** met for the others by [DEC18], relayed by the user. The jobs are switched on with it.
- [x] T124 Bring `data-model.md` (sections 3, 4 and 7), `plan.md` (lock order, files) and `research.md` R-07 in line with S5-D1 to S5-D5. Propose the DTOs of T-17 to T-19 in `http-api.md` and `accommodation-api.yaml` as `PROPOSED`.
- [x] T125 Schema, with fresh, upgrade, constraint and rollback cases in `AccommodationMigrationIT`. New files only; `accommodation-016` is applied and is never edited.
  - `accommodation-018`: the columns of S5-D1, all null or all set; no category on a FINAL clearance.
  - `accommodation-019`: `clearance_review_item` (`clearance_id`, `raised_at`, `finance_event_id`, `blocking_categories`, `resolved_at`, `resolved_by`, `resolution_note` up to 1000), `UNIQUE (clearance_id, finance_event_id)`, resolved time and actor set together, a note only when resolved, an index for the open list.
  - `accommodation-020`: `finance_feed_checkpoint` (S5-D2).
- [x] T126 [P] Test support: `FinancialReadinessDouble` in `src/test` only. It answers ready, each blocking category, a stay-revision mismatch and a failure. No production class answers readiness without C.

### 006-03 and 006-02, evaluate and finalize

- [x] T127 [US6] Domain test, then code: `Clearance#evaluated` (PENDING only; FINAL when nothing blocks; FINAL and VOID refuse; `openedAt` never changes) and `ClearanceReviewItem#resolve`. Both in `ClearanceTest`.
- [x] T128 [US6] `ClearanceEvaluationIT` (real PostgreSQL):
  - each blocking category keeps the clearance PENDING and stores the category and reference time;
  - ready for the current stay revision → FINAL with `finalized_at` and one audit entry; ready for another revision → PENDING;
  - a failing query rolls back, and neither the clearance nor the departure changes;
  - a student with two stays: each clearance is evaluated on its own stay;
  - no finance row is created or changed.
- [x] T129 [US6] `ManageClearanceHandler#evaluate(student)` with the locks of S5-D5. It finalizes only on `readyFor(stay revision)`. The actor is `SYSTEM`. No row is written to `assignment_outcome`: 009-04 lists no clearance outcome.

### 006-04 and 006-07, finance changes

- [x] T130 [US6] `FinanceFeedIT`:
  - a payment event turns PENDING into FINAL after one poll; the same event again changes nothing;
  - after FINAL, a change that leaves a block raises one item and keeps the state and `finalized_at`; a change that leaves none raises nothing;
  - an event of a student without a clearance only advances the position;
  - a failure leaves the position where it was, and the next poll retries.
- [x] T131 [US6] `ClearanceJobs` with `SingleRunJobs`: the feed poll and the sweep of S5-D4. Both are off unless `dms.accommodation.clearance.enabled=true`; the default stays `false` until T139, because every push to `main` deploys. A failure is logged without student or finance data.
- [x] T132 [US6] `ClearanceRaceIT`: a poll against a reversal of the checkout (VOID wins or follows, never a FINAL clearance on an open stay); a poll against a residency correction (no FINAL on an old revision); two pollers, one effect; evaluation against a holder of C's guard, with no deadlock.

### 006-05, 006-07 and 006-08, staff endpoints

- [x] T133 [US6] Operation `CLEARANCE_REVIEW_RESOLVE` for Accommodation Staff ([DEC15] Q12-LD-3) in `Operation`, `OperationPermissions` and `OperationPermissionsTest`, in its own commit for A's review. The access matrix is a locked BA source and is not edited.
- [x] T134 [US6] `ClearanceApiIT` (and the concurrent resolve in `ClearanceRaceIT`):
  - T-17 shows the state, the categories and the reference time, and a response-field check finds no amount, invoice id or payment, also when the debt belongs to another building;
  - scope is the building of the stay's last room; another building's record answers 404 and never appears in a list; a changed building assignment applies to the next request;
  - other staff roles, students and signed-out callers are refused;
  - T-18 lists open items only; T-19 resolves with and without a note; a note of 1001 code points → 400; a second resolve, also a concurrent one → `409 CLEARANCE_REVIEW_ITEM_RESOLVED` with nothing changed.
- [x] T135 [US6] `ReadClearanceHandler`, `ManageClearanceReviewItemHandler#resolve` and `ClearanceController` for T-17 to T-19.
- [x] T136 [US9] Audit `CLEARANCE_FINALIZED` and `CLEARANCE_REVIEW_ITEM_RAISED` (actor `SYSTEM`) and `CLEARANCE_REVIEW_ITEM_RESOLVED` (staff), target `CLEARANCE`. `ReadAuditScopeHandler` resolves that target to the stay's last room, with the case in `ClearanceApiIT`. An evaluation that leaves the clearance PENDING writes no audit entry.

### Closing

- [x] T137 `AccommodationContractConformanceIT`, `OpenApiContentIT` and the architecture tests cover the three endpoints. Registry: code, test and db links; an AC becomes `implemented` only after T123 and T139.
- [x] T138 Full check: `./mvnw spotless:apply`, `./mvnw -B clean verify` with Docker, and `trace.py validate --strict`.
  - **2026-12-30:** passed in CI on `761c99f4`: 770 unit tests, 1,251 integration tests, SpotBugs with 0 findings.
- [x] T139 `RealReadinessClearanceIT` on C's implementation, with no double: an unpaid invoice, its payment, FINAL, then a later charge that raises one item; a month with only a held place ends as `NO_CHARGE` and does not block ([DEC16] R-2). The setting `dms.accommodation.clearance.enabled=true` waits for T123, because a merge deploys.
  - **2026-12-30, A under record 31 (branch `feat/s2-f14-clearance-real-readiness`, after #260 merged):** `RealReadinessClearanceIT` also proves, on the real query, ledger and feed: not-yet-due debt blocks and another invoice's credit does not clear it; an inconsistent finance source blocks; a reference captured before a receipt is never read as clear; a receipt posted through C's `ReceiptPosting` (#270) or a charge issued while the evaluation waits on the billing guard is seen by it; FC-2 (the evaluation waits on the `student` row before it takes the per-student key or the guard); a replayed feed raises no second item; staff see only the categories and the reference time. A refusal of the query (C-10 v1 §2) now counts as `FINANCE_INCOMPLETE` and the feed moves on (`FinanceFeedIT`); `ManageClearanceHandler` takes the query bean directly, and `ClearanceJobsWiringIT` starts the application with the jobs on and the real query bean. Tests TC-S2-F14-006-800 to 809.
  - The finance rows of the test are synthetic, but posted and published by C's own writer. C's preparation of `NO_CHARGE` for a held month is C's to prove.
  - D passes the window of the stay (`ClearanceReadRepository#startOf` to `closedAt`). A stay that ended the moment it began has no residency and C refuses it (R-2), so D does not ask: the clearance stays PENDING as `FINANCE_INCOMPLETE` and the feed goes on. Staff can only reverse such a departure.

**Not test-first:** T127 to T136 were written code first, then tests, in one draft PR; the tests were not seen failing before the code.

**Order:** T124 to T126, then T127 to T129, T130 to T132, T133 to T136, T137 and T138. T133 and T126 depend on nothing else in the phase.

### Open questions, with D's default

The user confirmed these defaults for D on 2026-12-30 ([DEC17]). Later that day the user relayed that every addressee agrees ([DEC18]).

| ID | To | Question | D's default |
| --- | --- | --- | --- |
| Q17-C-1 | C (A) | Does C agree to [DEC16], and when does the implementation of `FinancialReadinessQuery` arrive? Where do `from` and `to` come from under option B? | D adds the stay's bounds to the call if C wants them |
| Q17-C-2 | C (A) | Does billing record `NO_CHARGE` for a month with only a held place? | Yes, as R-2 needs |
| Q17-LD-1 | Lead | G5 for this phase | Build in a draft PR |
| Q17-LD-2 | Lead | R-5: no actor parameter on C's query | Agreed |
| Q17-LD-3 | Lead | Is S5 in Sprint 2 or Sprint 3 ([DEC15] Q11-LD-1)? | Sprint 3 if C does not deliver in time |
| Q17-AR-1 | Architect | G6 for `accommodation-018` to `020`, with S5-D1 and S5-D2 | As written |
| Q17-PO-1 | PO | Accept 006-03, 006-04, 006-05, 006-07 and 006-08 as worded | As worded |
| Q17-BA-1 | BA | Debt is counted per student. A student with a FINAL clearance who lives here again gets a new invoice each month: may each one raise an item on the old stay? | At most one open item per clearance; a new one may be raised after it is resolved |
| Q17-BA-2 | BA | What happens to an open item when its clearance becomes VOID? | It leaves the open list and is kept |
| Q17-FE-1 | Frontend lead | The DTOs of T-17 to T-19 | As T124 proposes |
| Q17-A-1 | A | The operation `CLEARANCE_REVIEW_RESOLVE` in A's catalog | D adds it in its own commit, A reviews |
| Q17-A-2 | A | The three audit events, their target `CLEARANCE` and the scope rule | As in T136 |

---

## Phase 15: 008-03, the current room for the student home, 2026-12-30

**ACs:** 008-03. It stays `blocked`: the PO has not accepted it, and A has not changed the `StudentHome` response (OPEN-11).

- [X] T140 [US8] `CurrentRoomProviderAdapter` implements `student.contract.CurrentRoomProvider` (C-07): the room of a CHECKED_IN assignment, also past its expected end, else of an ALLOCATED one whose dates include today. It is off by default (`dms.accommodation.current-room.enabled`), so `GET /api/me/home` still answers `UNASSIGNED` ([DEC5] A-3): `CurrentRoomProviderAdapterIT`.
- [X] T141 A turns the adapter on in the change that adds the new `StudentHome.room` values, with a test of `GET /api/me/home` on a real assignment. `StudentHomeRoomApiIT`. Still open: registry entry of 008-03 with its links, once the PO accepts it.
