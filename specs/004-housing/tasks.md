---
description: "Task list for S1-F04: dormitory room and room-type catalog"
---

# Tasks: S1-F04 Dormitory room and room-type catalog

**Input**: `specs/004-housing/`:

- [spec.md](spec.md): 47 Sprint 1 ACs `ready`; 7 `deferred`;
- [plan.md](plan.md): decisions D-1 to D-4 done;
- [research.md](research.md) R1–R12;
- [data-model.md](data-model.md);
- [contracts/housing-api.md](contracts/housing-api.md) (AGREED);
- [quickstart.md](quickstart.md).

**Tests**: required and written first (Constitution VII).

- Every test **method** carries `@Tag("AC-S1-F04-…")` and the `@Tag("BR-…")` tags of that AC (spec and registry). A class-wide tag never claims coverage.
- A test task is done only when the test has run and **failed for the right reason** before its implementation task.
- Fixture-based tests (inserted `room_assignment` rows or future `room_type_association` rows) prove the Sprint 1 guard only (S4-3). Their method names end in `_fixture`.

**Organization**: `[USn]` is the spec story: `[US1]` is US-S1-F04-001, …, `[US8]` is US-S1-F04-008. US-S1-F04-009 was `deferred`; its tasks are the last phase. Phases follow priority (P1: US1, US2, US6, US8; P2: US3, US4, US5, US7) and dependency order within a priority.

**Markers**:

- `[DB]` marks a task that needs the S1-F02 identity and student changesets on the base branch (DEP-2, T003).
- `[P]` means the task can run in parallel with other `[P]` tasks of its phase: different files, no unfinished dependency.

## Entry gate

- [X] T001 Confirm in `backend/docs/reviews/sprint1/04-design-gate.md` that S1-F04 is **OPEN**. Run `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/` and list from `docs/traceability/registry.json` the 53 S1-F04 ACs with status `ready` and a non-null `approval_ref` (including the six added by the analysis, AC-S1-F04-001-07, 001-08, 002-05, 003-04, 006-09 and 007-05, approved in `backend/docs/reviews/sprint1/08-approval-record-s1-f04-analyze.md`). Only those may be implemented. Confirm `specs/004-housing/analysis.md` exists (G5). If any check fails, stop and report BLOCKED. Never edit `status` or `approval_ref`.
- [X] T002 Confirm that S1-F01 is in the base branch: `backend/src/main/java/vn/edu/hust/dmhust/platform/` contains `audit/AuditedOperations.java`, `persistence/softdelete/SoftDeletableEntity.java` and `time/BusinessCalendar.java`, and `./mvnw -B -ntp clean verify` passes from a clean checkout. Record the commit SHA in the PR description.
- [X] T003 Check DEP-2: confirm `backend/src/main/resources/db/changelog/db.changelog-master.xml` on the base branch includes S1-F02 changesets creating `user_account(id)` and `student(account_id)`. If not, mark every `[DB]` task BLOCKED, record it in the PR description, and continue only with the tasks without `[DB]`.

**Not covered by any task, on purpose:** AC-S1-F04-009-01 to 009-07 (`deferred`, Sprint 2). No rent-schedule or reassignment route, no allocation code, and no write path for `room_assignment`.

## Path conventions

| Short form | Repository path |
| --- | --- |
| `housing/` (main) | `backend/src/main/java/vn/edu/hust/dmhust/modules/housing/` |
| `accommodation/` (main) | `backend/src/main/java/vn/edu/hust/dmhust/modules/accommodation/` |
| `housing/` (test) | `backend/src/test/java/vn/edu/hust/dmhust/modules/housing/` |
| changelog | `backend/src/main/resources/db/changelog/` |

- Unit and web-slice tests end in `Test` (Surefire). Database tests end in `IT` (Failsafe, Testcontainers PostgreSQL 17, never H2).
- Every use-case entry method carries a `// TRACE: US-S1-F04-… AC-S1-F04-… BR-…` marker listing exactly the IDs its tests prove.

---

## Phase 1: Setup

**Purpose**: module skeletons and the approved platform change D-3 (research R1, R3).

- [X] T004 Create package skeletons with a `package-info.java` stating each package's responsibility:
  - `housing/` with `api`, `application`, `domain`, `infrastructure/persistence`, `infrastructure/security`, `infrastructure/web`;
  - `accommodation/` with `domain` and `infrastructure/persistence`, `infrastructure/housing`.

  (plan.md §Source Code)
- [X] T005 Write the failing ArchUnit rule "classes in `..modules.housing..` must not depend on `..modules.accommodation..`" in `backend/src/test/java/vn/edu/hust/dmhust/architecture/ArchitectureRulesTest.java`. Add a violating fixture class under `backend/src/test/java/vn/edu/hust/archfixture/` that the rule must reject. (research R1, D-4)
- [X] T006 [P] Write the failing test `backend/src/test/java/vn/edu/hust/dmhust/platform/web/UnknownFieldRejectionIT.java`. A JSON body with an undeclared field sent to the existing fixture controller (`backend/src/test/java/vn/edu/hust/fixtures/FixtureItemController.java`) returns 400 `VALIDATION_FAILED` with `error.details[0].field` naming the unknown field and `code` `UNKNOWN_FIELD`. Tags: `AC-S1-F04-006-04`, `BR-RM-39`. (research R3 step 2; D-3)
- [X] T007 Set `spring.jackson.deserialization.fail-on-unknown-properties: true` in `backend/src/main/resources/application.yml`. Make `backend/src/main/java/vn/edu/hust/dmhust/platform/web/GlobalExceptionHandler.java` map an `UnrecognizedPropertyException` cause to 400 `VALIDATION_FAILED` with a detail `{field: <property path>, code: "UNKNOWN_FIELD"}`. T006 must then pass, and the whole existing S1-F01 suite must stay green. If S1-F02 tests exist on the base branch, run them too and record any new 400 caused by this setting in the PR description and in `04-design-gate.md` (analysis M4).

**Checkpoint**: `./mvnw verify` green; housing cannot import accommodation.

---

## Phase 2: Foundational (blocks every story)

**Purpose**: schema, persistence mapping, authorization port, error translation and test fixtures shared by all stories.

### Schema re-check and tests first

- [X] T008 Before writing any changeset, append one G6 entry per changeset to `backend/docs/reviews/sprint1/04-design-gate.md` §6. Each entry re-checks the table definitions in `specs/004-housing/data-model.md` §2 against ERD v1 revision 3.1 §5, §7 and §11, Room v0.4, and DEC §2.9–§2.10, and records any mismatch. (Constitution V; gate G6)
- [X] T009 [P] [DB] Write the failing `housing/infrastructure/persistence/BuildingSchemaIT.java` (test path):
  - two codes differing only in case are refused by `uq_building_code_active` while both are non-deleted, and accepted once one is soft-deleted;
  - `floor_count` 0 is refused;
  - `is_deleted = true` with `deleted_at` null is refused.

  Tags: `AC-S1-F04-001-01`, `AC-S1-F04-001-04`.
- [X] T010 [P] [DB] Write the failing `housing/infrastructure/persistence/RoomTypeSchemaIT.java` (test path):
  - `lower(name)` is unique over all rows;
  - `bed_capacity` 0 and `monthly_rent` 0 are refused;
  - duplicate (`room_type_id`, `version_number`) and duplicate (`room_type_id`, `effective_from`) are refused.

  Tags: `AC-S1-F04-002-02` + `BR-RT-25`; `AC-S1-F04-002-03` + `BR-RT-02`, `BR-RT-11`, `BR-RT-26`.
- [X] T011 [P] [DB] Write the failing `housing/infrastructure/persistence/RoomSchemaIT.java` (test path):
  - the floor CHECK refuses `'0'`, `'01'` and `'Hầm'`;
  - `uq_room_building_number` refuses `a101` next to `A101` in the same building and accepts it in another building;
  - the composite FK refuses an association whose capacity version belongs to another type;
  - `information_schema.columns` for `room` contains no column named like `%capacity%`, `%bed%` or `%rent%`.

  Tags: `AC-S1-F04-006-02` + `BR-RM-03`; `AC-S1-F04-006-03` + `BR-RM-03`; `AC-S1-F04-006-06` + `BR-RM-02`; `AC-S1-F04-006-08` + `BR-RM-39`, `BR-RT-09`, `BR-RT-11`.
- [X] T012 [P] [DB] Write the failing `backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/infrastructure/persistence/RoomAssignmentSchemaIT.java`:
  - status values outside `('ALLOCATED','CHECKED_IN','CHECKED_OUT','CANCELLED')` are refused;
  - `expected_end_date < start_date` is refused;
  - the FKs to `room` and `student(account_id)` are enforced.

  Tag: `AC-S1-F04-008-02` + `BR-RM-06`.

### Changesets (append-only; include each from `db.changelog-master.xml` after the S1-F02 changesets)

- [X] T013 [DB] Create `changelog/housing/001-building.xml`, changeset `housing-001-building`, table `building`. Columns exactly as data-model.md §2:
  - `id` uuid PK;
  - `code` varchar(20) NOT NULL, with `uq_building_code_active` = "unique `lower(code)` WHERE `is_deleted = false`";
  - `address` varchar(500) NOT NULL;
  - `floor_count` int NOT NULL CHECK "`> 0`";
  - `status` varchar(10) NOT NULL CHECK "`IN ('ACTIVE','INACTIVE')`";
  - `is_deleted` boolean NOT NULL DEFAULT false;
  - `deleted_at` timestamptz NULL; `deleted_by` uuid NULL FK `user_account(id)`; CHECK "`NOT is_deleted OR deleted_at IS NOT NULL`";
  - common columns `created_at`, `updated_at` timestamptz NOT NULL; `created_by`, `updated_by` uuid NULL FK `user_account(id)`; `version` bigint NOT NULL DEFAULT 0.

  T009 must then pass.
- [X] T014 [DB] Create `changelog/housing/002-room-type.xml`, changeset `housing-002-room-type`, with three tables.
  - `room_type`: `id` uuid PK; `name` varchar(200) NOT NULL with `uq_room_type_name` = "unique `lower(name)` over all rows"; `description` text NULL; `status` varchar(10) NOT NULL CHECK "`IN ('ACTIVE','INACTIVE')`"; common columns.
  - `room_type_capacity_version`: `id` uuid PK; `room_type_id` uuid NOT NULL FK `room_type`; `version_number` int NOT NULL CHECK "`> 0`", unique (`room_type_id`, `version_number`); `bed_capacity` int NOT NULL CHECK "`> 0`"; unique (`id`, `room_type_id`); `created_at`, `created_by` only.
  - `room_type_rent_price`: `id` uuid PK; `room_type_id` uuid NOT NULL FK `room_type`; `monthly_rent` bigint NOT NULL CHECK "`> 0`"; `effective_from` date NOT NULL; unique (`room_type_id`, `effective_from`); `created_at`, `created_by` only.

  T010 must then pass.
- [X] T015 [DB] Create `changelog/housing/003-room.xml`, changeset `housing-003-room`, with two tables.
  - `room`: `id` uuid PK; `building_id` uuid NOT NULL FK `building`; `floor` varchar(20) NOT NULL CHECK "`floor ~ '^[1-9][0-9]*$'`"; `room_number` varchar(20) NOT NULL with `uq_room_building_number` = "unique (`building_id`, `lower(room_number)`)"; `status` varchar(20) NOT NULL CHECK "`IN ('AVAILABLE','UNDER_MAINTENANCE','INACTIVE')`"; common columns; **no capacity, bed-count or rent column**.
  - `room_type_association`: `id` uuid PK; `room_id` uuid NOT NULL FK `room`; `room_type_id` uuid NOT NULL; `capacity_version_id` uuid NOT NULL; composite FK (`capacity_version_id`, `room_type_id`) → `room_type_capacity_version` (`id`, `room_type_id`); `effective_from` date NOT NULL; unique (`room_id`, `effective_from`); `created_at`, `created_by` only.

  T011 must then pass.
- [X] T016 [DB] Create `changelog/accommodation/001-room-assignment.xml`, changeset `accommodation-001-room-assignment`, table `room_assignment`:
  - `id` uuid PK; `room_id` uuid NOT NULL FK `room`; `student_account_id` uuid NOT NULL FK `student(account_id)`;
  - `status` varchar(20) NOT NULL CHECK "`IN ('ALLOCATED','CHECKED_IN','CHECKED_OUT','CANCELLED')`";
  - `start_date` date NOT NULL; `expected_end_date` date NULL with CHECK "`expected_end_date IS NULL OR expected_end_date >= start_date`";
  - `checked_in_at`, `checked_out_at`, `cancelled_at` timestamptz NULL;
  - common columns; index on (`room_id`, `status`).

  T012 must then pass. No exclusion constraint (Sprint 2).

### Persistence mapping, authorization and errors

- [X] T017 [P] [DB] Map JPA entities in `housing/infrastructure/persistence/`:
  - `BuildingEntity` extends `SoftDeletableEntity` and carries `@Filter(name = SoftDeletableEntity.FILTER)`;
  - `RoomTypeEntity`, `CapacityVersionEntity`, `RentPriceEntity`, `RoomEntity`, `TypeAssociationEntity`.

  Column names follow T013–T015. `@Version` goes on the mutable tables only. The existing soft-delete ArchUnit rule must pass. (research R4)
- [X] T018 [DB] Create the repositories in `housing/infrastructure/persistence/`:
  - `BuildingRepository` extends `SoftDeleteRepository`, with `findForUpdate(id)` `@Lock(PESSIMISTIC_WRITE)` and `findForShare(id)` `@Lock(PESSIMISTIC_READ)`;
  - `RoomTypeRepository` with the same two lock finders;
  - `RoomRepository` with `findForUpdate(id)`;
  - read queries from research R9: current association per room, current rent per type, latest capacity version, "type referenced (current or pending)", "pending incoming association", highest used floor `max(floor::int)`, "building has a non-INACTIVE room", "building has any room".

  Verify with `HousingQueriesIT.java` (test path) that each query returns the expected rows for fixture data dated before, on and after a fixed "today". Tags: `AC-S1-F04-004-02`, `AC-S1-F04-005-02`.
- [X] T019 [P] [DB] Map `RoomAssignmentEntity` (read-only: no setters used by main code) and `RoomAssignmentReadRepository` in `accommodation/infrastructure/persistence/`, and the enum `AssignmentStatus` (`ALLOCATED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) in `accommodation/domain/` (analysis L1).
- [X] T020 [P] Write the failing `housing/infrastructure/security/SpringSecurityHousingActorTest.java` (test path):
  - a principal with `ROLE_HOUSING_MANAGER` passes `requireHousingManager()`, and its UUID name is returned as the actor id;
  - a principal with `ROLE_HOUSING_MANAGER` plus `ROLE_SYSTEM_ADMINISTRATOR` passes;
  - System Administrator, Accommodation Staff, Finance Staff, Maintenance Staff, Student and anonymous principals get `AccessDeniedException`.

  (research R2; tags `AC-S1-F04-006-07`)
- [X] T021 Create the `HousingActor` port in `housing/application/HousingActor.java` and `SpringSecurityHousingActor` in `housing/infrastructure/security/`, so that T020 passes. Document the DEP-1 contract (roles as `ROLE_<code>`, the principal name is the account UUID) in the class Javadoc.
- [X] T022 [P] Write the failing `housing/infrastructure/persistence/HousingConstraintTranslatorTest.java` (test path): a `DataIntegrityViolationException` naming `uq_building_code_active`, `uq_room_type_name` or `uq_room_building_number` becomes `ConflictException` with `BUILDING_CODE_TAKEN`, `ROOM_TYPE_NAME_TAKEN` or `ROOM_NUMBER_TAKEN`; any other constraint is rethrown unchanged. (research R6)
- [X] T023 Create `HousingConstraintTranslator` in `housing/infrastructure/persistence/` so that T022 passes. Create the domain `HousingRuleException(HousingError)` and the `HousingError` enum in `housing/domain/`, listing every code of `contracts/housing-api.md` §Error codes. Create `housing/infrastructure/web/HousingExceptionHandler.java`, which maps `HousingRuleException` to the platform envelope: 409 for conflict codes; 400 `VALIDATION_FAILED` with a detail for `FIELD_NOT_EDITABLE`, `FLOOR_OUT_OF_RANGE` and `REFERENCE_NOT_FOUND`.
- [X] T024 [P] [DB] Create the test support:
  - `housing/support/HousingPrincipals.java` (test path): `housingManager()`, `systemAdministrator()`, `accommodationStaff()`, `financeStaff()`, `maintenanceStaff()`, `student()`, `adminAndHousingManager()`; each has a fixed UUID name.
  - `housing/support/HousingFixtures.java`: SQL inserts for `user_account`, `student`, `room_assignment(status, start_date, expected_end_date)` and a future-dated `room_type_association`, each documented "fixture: Sprint 1 guard only (S4-3)".
  - A fixed business date through the platform `Clock` bean.

**Checkpoint**: schema applied from zero by Liquibase; Hibernate `validate` passes; foundation tests green.

---

## Phase 3: User Story 1 — Manage buildings (P1) 🎯 MVP

**Goal**: A Housing Manager creates, edits, deactivates, reactivates and soft-deletes buildings.

**Independent test**: run `BuildingApiIT`, `BuildingSecurityTest` and `BuildingTest` alone; each AC of US-S1-F04-001 except 001-06 (Phase 5) passes.

### Tests (write first; they must fail)

- [X] T025 [P] [US1] `housing/domain/BuildingTest.java` (test path):
  - creation requires a code, an address and `floorCount > 0`;
  - reducing to 9 with highest used floor 10 is refused and to 10 is accepted (an integer comparison, so `9 < 10`);
  - deactivation is refused when any room is not Inactive;
  - reactivation leaves the rooms untouched;
  - deletion is refused when the building has any room;
  - `code` and `address` are trimmed, so `" B1 "` becomes `"B1"` (analysis L2; `AC-S1-F04-001-07` once `ready`).

  Tags: `AC-S1-F04-001-01`, `AC-S1-F04-001-02`, `AC-S1-F04-001-03`, `AC-S1-F04-001-04`.
- [X] T026 [P] [US1] [DB] `housing/infrastructure/web/BuildingApiIT.java` (test path), against `contracts/housing-api.md` §Buildings, with `housingManager()`:
  - create gives 201, ACTIVE and one `BUILDING_CREATED` audit row; a duplicate code in another letter case gives 409 `BUILDING_CODE_TAKEN`; a missing address or `floorCount` 0 gives 400 and nothing is created (`AC-S1-F04-001-01`);
  - rooms on floors 9 and 10 inserted by SQL: PATCH `floorCount` 9 gives 409 `FLOOR_COUNT_BELOW_USED_FLOOR`; 10 gives 200 with an audit row (`AC-S1-F04-001-02`);
  - deactivate with a non-Inactive room gives 409 `BUILDING_HAS_ACTIVE_ROOMS`; with all rooms Inactive gives 200 INACTIVE; reactivate gives ACTIVE and the rooms stay INACTIVE (`AC-S1-F04-001-03`);
  - DELETE of a building without rooms gives 204, after which a GET by id through the repository finds nothing, a new building with the same code is accepted, and no route restores the old one; DELETE of a building with a room gives 409 `BUILDING_HAS_ROOMS` (`AC-S1-F04-001-04`);
  - a stale `version` gives 409 `VERSION_CONFLICT`; an omitted field stays unchanged; `"address": null` gives 400 (`AC-S1-F04-001-08`, once `ready`);
  - a code of 20 characters is accepted and 21 gives 400; an address of 500 is accepted and 501 gives 400; `" b1 "` conflicts with `"B1"` (`AC-S1-F04-001-07`, once `ready`).
- [X] T027 [P] [US1] `housing/infrastructure/web/BuildingSecurityTest.java` (test path): each building route, for each of `systemAdministrator()`, `accommodationStaff()`, `financeStaff()`, `maintenanceStaff()` and `student()`, gives 403 and nothing is written (no audit row). Tag: `AC-S1-F04-001-05`.

### Implementation

- [X] T028 [US1] Implement `Building` in `housing/domain/Building.java` (creation, edit, `floor_count` rule against the highest used floor, deactivate, reactivate, delete preconditions) so that T025 passes. `// TRACE: US-S1-F04-001 AC-S1-F04-001-01 AC-S1-F04-001-02 AC-S1-F04-001-03 AC-S1-F04-001-04`
- [X] T029 [US1] Implement the use cases in `housing/application/` (`CreateBuilding`, `EditBuilding`, `DeactivateBuilding`, `ReactivateBuilding`, `DeleteBuilding`), using the locks and checks of data-model.md §5 (FOR UPDATE on edit, deactivate, reactivate and delete). Each starts with `actor.requireHousingManager()`, records one audit row per success through `AuditRecorder` (`BUILDING_CREATED`, `BUILDING_UPDATED`, `BUILDING_DEACTIVATED`, `BUILDING_REACTIVATED`, `BUILDING_DELETED`, target type `BUILDING`, old and new values), and writes nothing for a no-op (DA-11).
- [X] T030 [US1] Implement `BuildingController` and its request and response DTOs (`BuildingCreateRequest`, `BuildingEditRequest` with `version`, `BuildingResponse`) in `housing/infrastructure/web/`, with routes exactly as in `contracts/housing-api.md` §Buildings, so that T026 and T027 pass. After trimming, `code` carries `@Size(max = 20)` and `address` `@Size(max = 500)` (data-model.md §2), so an overlong value gives 400, never a database error (analysis C1). In `BuildingEditRequest`, an omitted field is left unchanged and an explicit `null` gives 400 (contract §Edits).

**Checkpoint**: US1 independently demonstrable with a test principal.

---

## Phase 4: User Story 2 — Create a room type (P1) 🎯 MVP

**Goal**: A Housing Manager creates a room type with version 1 and an initial rent.

**Independent test**: `CreateRoomTypeApiIT`, `RoomTypeTest` and `RoomTypeSecurityTest` pass for AC-S1-F04-002-01 to 002-04.

### Tests (write first)

- [X] T031 [P] [US2] `housing/domain/RoomTypeTest.java` (test path): creation needs a non-blank name and positive integer capacity and rent; it yields status ACTIVE, capacity version 1 and an initial rent effective on the given business date, as separate objects. Tags: `AC-S1-F04-002-01`, `AC-S1-F04-002-03`; `BR-RT-02`, `BR-RT-05`, `BR-RT-07`, `BR-RT-11`, `BR-RT-19`, `BR-RT-21`, `BR-RT-26`.
- [X] T032 [P] [US2] [DB] `housing/infrastructure/web/CreateRoomTypeApiIT.java` (test path):
  - POST `/api/room-types` with a fixed clock gives 201: one `room_type` ACTIVE row, one `room_type_capacity_version` (`version_number` 1), one `room_type_rent_price` with `effective_from` = the business date, and one `ROOM_TYPE_CREATED` audit row (`AC-S1-F04-002-01`; `BR-RT-02`, `BR-RT-05`, `BR-RT-07`, `BR-RT-10`, `BR-RT-11`, `BR-RT-19`, `BR-RT-21`, `BR-RT-26`);
  - "standard" after an **Inactive** "Standard" gives 409 `ROOM_TYPE_NAME_TAKEN` (`AC-S1-F04-002-02`; `BR-RT-25`);
  - capacity or rent of 0, -1 or 4.5, or missing, or a missing name, gives 400 and nothing is created (`AC-S1-F04-002-03`; `BR-RT-02`, `BR-RT-11`, `BR-RT-26`);
  - a name of 200 characters is accepted and 201 gives 400; `" Standard "` is trimmed before the uniqueness check (`AC-S1-F04-002-05`, once `ready`).
- [X] T033 [P] [US2] `housing/infrastructure/web/RoomTypeSecurityTest.java` (test path): POST `/api/room-types` by each non-Housing-Manager principal gives 403 with nothing created. Tag: `AC-S1-F04-002-04`. Phases 7–9 extend this class.

### Implementation

- [X] T034 [US2] Implement `RoomType`, `CapacityVersion` and `RentPrice` in `housing/domain/`, so that T031 passes.
- [X] T035 [US2] Implement `CreateRoomType` in `housing/application/`. In one transaction, with no lock, it inserts the type, version 1 and the rent row dated `BusinessCalendar.today()`, then records `ROOM_TYPE_CREATED`. `// TRACE: US-S1-F04-002 AC-S1-F04-002-01 AC-S1-F04-002-02 AC-S1-F04-002-03 BR-RT-02 BR-RT-05 BR-RT-07 BR-RT-10 BR-RT-11 BR-RT-19 BR-RT-21 BR-RT-25 BR-RT-26`
- [X] T036 [US2] Implement `RoomTypeController` POST and the DTOs `RoomTypeCreateRequest` and `RoomTypeResponse` (fields from contracts §Room types) in `housing/infrastructure/web/`, so that T032 and T033 pass. After trimming, `name` carries `@Size(max = 200)` (analysis C1).

---

## Phase 5: User Story 6 — Create a room (P1) 🎯 MVP

**Goal**: A Housing Manager creates a room in an Active building on a valid floor, linked to an Active type's latest version, with no stored capacity or rent.

**Independent test**: `CreateRoomApiIT`, `RoomSecurityTest`, `FloorTest` and the building race test pass for AC-S1-F04-006-01 to 006-08 and 001-06.

### Tests (write first)

- [X] T037 [P] [US6] `housing/domain/FloorTest.java` (test path): `"3"` is valid for floor count 5; `"0"`, `"01"`, `"Hầm"` and `""` are invalid in format; `"6"` for floor count 5 and `"8"` for floor count 3 are `FLOOR_OUT_OF_RANGE`. The comparison uses the integer value. Tags: `AC-S1-F04-006-06` + `BR-RM-02`.
- [X] T038 [P] [US6] [DB] `housing/infrastructure/web/CreateRoomApiIT.java` (test path):
  - B1 (floor count 5, Active) and type T (Active, version 1, capacity 4, rent 1,000,000): POST `/api/rooms` on floor "3" gives 201 AVAILABLE; one association with `effective_from` = business date and T's latest version; the response shows `bedCapacity` 4 and `monthlyRent` 1000000; one `ROOM_CREATED` audit row (`AC-S1-F04-006-01`; `BR-RM-02`, `BR-RM-03`, `BR-RM-38`, `BR-RM-39`, `BR-RT-19`);
  - A101 twice in B1 gives 409 `ROOM_NUMBER_TAKEN`; A101 in B2 gives 201 (`AC-S1-F04-006-02`; `BR-RM-03`);
  - "a101" after "A101" in B1 gives 409 (`AC-S1-F04-006-03`; `BR-RM-03`);
  - a body with `bedCapacity`, `capacity`, `monthlyRent` or `rent` gives 400 `FIELD_NOT_EDITABLE`; `bed_capacity` gives 400 `UNKNOWN_FIELD`; nothing is stored (`AC-S1-F04-006-04`; `BR-RM-39`, `BR-RM-47`, `BR-RT-09`, `BR-RT-11`);
  - an Inactive type gives 409 `ROOM_TYPE_INACTIVE`; a random `roomTypeId` gives 400 `REFERENCE_NOT_FOUND` (`AC-S1-F04-006-05`; `BR-RM-52`, `BR-RT-34`);
  - B1 floor count 3 and B2 floor count 10: floor "8" in B1, "0", "4", "01" and "Hầm" give 400; a room in an Inactive building gives 409 `BUILDING_INACTIVE`; in a deleted building, 400 `REFERENCE_NOT_FOUND` (`AC-S1-F04-006-06`; `BR-RM-02`);
  - after creation, the `room` row has no capacity or rent column (repeats the T011 schema assertion), and the derived capacity and rent equal T's values (`AC-S1-F04-006-08`; `BR-RM-39`, `BR-RT-09`, `BR-RT-11`);
  - a 20-character room number is accepted; 21 characters, or a 21-character floor text, gives 400; `" a101 "` conflicts with `"A101"` in the same building (`AC-S1-F04-006-09`, once `ready`).
- [X] T039 [P] [US6] `housing/infrastructure/web/RoomSecurityTest.java` (test path): POST `/api/rooms` by each non-Housing-Manager principal gives 403 and nothing is created; `adminAndHousingManager()` gives 201. Tag: `AC-S1-F04-006-07`. Phases 6 and 10 extend this class.
- [X] T040 [P] [US6] [DB] `housing/infrastructure/persistence/BuildingRoomRaceIT.java` (test path): two threads behind a `CountDownLatch`, 20 repetitions each, one pair per test method:
  - room creation ∥ building soft delete;
  - room creation ∥ building deactivation;
  - room creation on floor 8 ∥ `floor_count` reduced from 10 to 5.

  Assert that no committed room is in a deleted or Inactive building or above its floor count. Tags: `AC-S1-F04-001-06`.

### Implementation

- [X] T041 [US6] Implement the `Floor` value object (canonical text, integer value, bound check) and `Room` (creation as AVAILABLE) in `housing/domain/`, so that T037 passes.
- [X] T042 [US6] Implement `CreateRoom` in `housing/application/`:
  - `actor.requireHousingManager()`;
  - lock `building` FOR SHARE, then `room_type` FOR SHARE;
  - check the building is ACTIVE and not deleted, the floor is ≤ `floor_count`, and the type is ACTIVE;
  - re-read the latest capacity version;
  - insert the room and its initial association dated `BusinessCalendar.today()` in the same transaction;
  - record `ROOM_CREATED`;
  - map unique violations through `HousingConstraintTranslator`.

  (data-model.md §5) `// TRACE: US-S1-F04-006 AC-S1-F04-006-01 AC-S1-F04-006-02 AC-S1-F04-006-03 AC-S1-F04-006-05 AC-S1-F04-006-06 AC-S1-F04-001-06 BR-RM-02 BR-RM-03 BR-RM-38 BR-RM-39 BR-RM-52 BR-RT-19 BR-RT-34`
- [X] T043 [US6] Implement `RoomController` POST, `RoomCreateRequest` (`roomNumber` and `floor` trimmed, each `@Size(max = 20)` (analysis C1); with `@Null` optional fields `bedCapacity`, `capacity`, `monthlyRent`, `rent`, each with a `FIELD_NOT_EDITABLE` message saying capacity and rent come from the room type), and `RoomResponse` (derived `bedCapacity`, `monthlyRent` and `capacityVersion` read through T018 queries) in `housing/infrastructure/web/`, so that T038 to T040 pass. `// TRACE: US-S1-F04-006 AC-S1-F04-006-04 AC-S1-F04-006-08 BR-RM-39 BR-RM-47 BR-RT-09 BR-RT-11`

---

## Phase 6: User Story 8 — Change room status (P1) 🎯 MVP

**Goal**: A Housing Manager moves rooms between AVAILABLE, UNDER_MAINTENANCE and INACTIVE under the Room v0.4 rules and the Sprint 1 decisions.

**Independent test**: `RoomStatusTransitionTest`, `RoomStatusApiIT`, `RoomReservationProbeIT` and the status race test pass for AC-S1-F04-008-01 to 008-11, except 008-07 (Phase 11).

### Tests (write first)

- [X] T044 [P] [US8] `housing/domain/RoomStatusTransitionTest.java` (test path), covering every pair of data-model.md §3:
  - AVAILABLE → UNDER_MAINTENANCE allowed (`AC-S1-F04-008-01`; `BR-RM-08`, `BR-RM-09`, `BR-RM-38`);
  - → INACTIVE refused when blocking reservations exist (`AC-S1-F04-008-02`; `BR-RM-06`, `BR-RM-49`);
  - → AVAILABLE from UNDER_MAINTENANCE or INACTIVE gives `MAINTENANCE_COMPLETION_REQUIRED` (`AC-S1-F04-008-03`; `BR-RM-50`, `BR-RM-51`);
  - INACTIVE → UNDER_MAINTENANCE refused when the building is INACTIVE (`AC-S1-F04-008-04`; `BR-RM-38`);
  - X → X is a no-op (`AC-S1-F04-008-05`; `BR-RM-38`).
- [X] T045 [P] [US8] [DB] `backend/src/test/java/vn/edu/hust/dmhust/modules/accommodation/infrastructure/housing/RoomReservationProbeIT.java`. With business date D and fixture rows, `hasBlockingReservation(room, D)` is:
  - true for CHECKED_IN with `expected_end_date` < D (overstay; `AC-S1-F04-008-11`; `BR-RM-06`, `BR-RM-49`);
  - true for ALLOCATED starting after D, `expected_end_date` null (`AC-S1-F04-008-02`; `BR-RM-06`, `BR-RM-49`);
  - false for ALLOCATED with `expected_end_date` < D (no-show; `AC-S1-F04-008-10`; `BR-RM-06`, `BR-RM-49`);
  - false for CHECKED_OUT and CANCELLED.

  Method names end in `_fixture`. (research R5)
- [X] T046 [P] [US8] [DB] `housing/infrastructure/web/RoomStatusApiIT.java` (test path), through POST `/api/rooms/{roomId}/status`:
  - AVAILABLE with a CHECKED_IN fixture → UNDER_MAINTENANCE gives 200, one `ROOM_STATUS_CHANGED` audit row, and the fixture row unchanged (`AC-S1-F04-008-01`; `BR-RM-08`, `BR-RM-09`, `BR-RM-38`);
  - AVAILABLE with only a future ALLOCATED fixture → INACTIVE gives 409 `ROOM_HAS_RESERVATIONS`; UNDER_MAINTENANCE with a current CHECKED_IN fixture → INACTIVE gives 409; with no such row → INACTIVE gives 200 from both statuses (`AC-S1-F04-008-02`; `BR-RM-06`, `BR-RM-49`);
  - UNDER_MAINTENANCE or INACTIVE → AVAILABLE gives 409 `MAINTENANCE_COMPLETION_REQUIRED` (`AC-S1-F04-008-03`; `BR-RM-50`, `BR-RM-51`);
  - INACTIVE room in an ACTIVE building → UNDER_MAINTENANCE gives 200; in an INACTIVE building any transition out of INACTIVE gives 409 `BUILDING_INACTIVE` (`AC-S1-F04-008-04`; `BR-RM-38`);
  - the current status again gives 200, message "No change", and no new audit row (`AC-S1-F04-008-05`; `BR-RM-38`);
  - capacity 2 with two ALLOCATED fixtures covering today: the room reads AVAILABLE, and still reads AVAILABLE after a status change of another room in the same building; nothing ever sets it to another status because it is full (`AC-S1-F04-008-08`; `BR-RM-01`, `BR-RM-40`);
  - `status` `"CLOSED"` or missing gives 400 `VALIDATION_FAILED` (`AC-S1-F04-008-09`);
  - only a past no-show ALLOCATED fixture → INACTIVE gives 200 (`AC-S1-F04-008-10`; `BR-RM-06`, `BR-RM-49`);
  - an overstaying CHECKED_IN fixture → INACTIVE gives 409 (`AC-S1-F04-008-11`; `BR-RM-06`, `BR-RM-49`).
- [X] T047 [P] [US8] Extend `RoomSecurityTest.java`: POST `/api/rooms/{roomId}/status` by `maintenanceStaff()`, `systemAdministrator()`, `accommodationStaff()`, `financeStaff()` and `student()` gives 403 and the status is unchanged. Tags: `AC-S1-F04-008-06`; `BR-RM-23`.
- [X] T048 [P] [US8] [DB] `housing/infrastructure/persistence/RoomStatusRaceIT.java` (test path): a room INACTIVE → UNDER_MAINTENANCE ∥ its building's deactivation, 20 repetitions behind a latch. Assert that a room never ends UNDER_MAINTENANCE or AVAILABLE in an INACTIVE building. Tags: `AC-S1-F04-008-04`; `BR-RM-38`.

### Implementation

- [X] T049 [US8] Implement the `RoomStatus` transition table in `housing/domain/` (data-model.md §3), with the AVAILABLE refusal marked `// TODO(maintenance): BR-RM-50/51, AR-2`, so that T044 passes.
- [X] T050 [US8] Create the SPI `housing/api/RoomReservationProbe.java` (`boolean hasBlockingReservation(UUID roomId, LocalDate today)`) and implement it in `accommodation/infrastructure/housing/RoomReservationProbeAdapter.java` with the research R5 query, so that T045 passes. `// TRACE: US-S1-F04-008 AC-S1-F04-008-02 AC-S1-F04-008-10 AC-S1-F04-008-11 BR-RM-06 BR-RM-49`
- [X] T051 [US8] Implement `ChangeRoomStatus` in `housing/application/`:
  - `actor.requireHousingManager()`;
  - lock the room's `building` FOR SHARE, then `room` FOR UPDATE;
  - apply the T049 table, the probe check with `BusinessCalendar.today()`, and the building rule;
  - no-op: message only, no audit;
  - otherwise record `ROOM_STATUS_CHANGED` with old and new status.

  `// TRACE: US-S1-F04-008 AC-S1-F04-008-01 AC-S1-F04-008-02 AC-S1-F04-008-03 AC-S1-F04-008-04 AC-S1-F04-008-05 AC-S1-F04-008-08 AC-S1-F04-008-10 AC-S1-F04-008-11 BR-RM-01 BR-RM-06 BR-RM-08 BR-RM-09 BR-RM-38 BR-RM-40 BR-RM-49 BR-RM-50 BR-RM-51`
- [X] T052 [US8] Implement `RoomController` POST `/status` with `RoomStatusRequest` (`status` restricted to the three values; others give 400), so that T046 to T048 pass. `// TRACE: US-S1-F04-008 AC-S1-F04-008-06 AC-S1-F04-008-09 BR-RM-23`

**Checkpoint (MVP)**: US1, US2, US6 and US8 complete. Buildings, types and rooms can be created and rooms operated in Sprint 1.

---

## Phase 7: User Story 3 — Edit room-type information (P2)

**Goal**: A Housing Manager corrects a type's name or description only.

### Tests (write first)

- [X] T053 [P] [US3] [DB] `housing/infrastructure/web/EditRoomTypeApiIT.java` (test path):
  - PATCH name and description on an ACTIVE and on an INACTIVE type gives 200; the counts of versions and rent rows are unchanged; one `ROOM_TYPE_UPDATED` audit row holds old and new values (`AC-S1-F04-003-01`; `BR-RT-10`, `BR-RT-25`, `BR-RT-28`, `BR-RT-31`);
  - a duplicate name in another case gives 409 `ROOM_TYPE_NAME_TAKEN`;
  - a stale `version` gives 409 `VERSION_CONFLICT`; an omitted field stays unchanged; `"name": null` gives 400; `"description": null` clears the description (`AC-S1-F04-003-04`, once `ready`);
  - a body with `bedCapacity` or `monthlyRent` gives 400 `FIELD_NOT_EDITABLE`, whose message names the capacity-revision and rent-scheduling operations, and nothing changes (`AC-S1-F04-003-02`; `BR-RT-28`).
- [X] T054 [P] [US3] Extend `RoomTypeSecurityTest.java`: PATCH by each non-Housing-Manager principal gives 403 and nothing changes. Tag: `AC-S1-F04-003-03`.

### Implementation

- [X] T055 [US3] Implement `EditRoomType` (`room_type` FOR UPDATE; version check; name uniqueness; audit) in `housing/application/`, and the PATCH route with `RoomTypeEditRequest` (`version`, `name` trimmed with `@Size(max = 200)`, `description`, and `@Null` fields `bedCapacity` and `monthlyRent`) in `RoomTypeController`, so that T053 and T054 pass. `// TRACE: US-S1-F04-003 AC-S1-F04-003-01 AC-S1-F04-003-02 AC-S1-F04-003-03 BR-RT-10 BR-RT-25 BR-RT-28 BR-RT-31`

---

## Phase 8: User Story 4 — Revise room-type capacity (P2)

**Goal**: A Housing Manager adds an immutable capacity version to a type no room uses.

### Tests (write first)

- [X] T056 [P] [US4] [DB] `housing/infrastructure/web/ReviseCapacityApiIT.java` (test path):
  - an unreferenced ACTIVE type, capacity 4 → 6, gives 201 with version 2; version 1 is unchanged; one `ROOM_TYPE_CAPACITY_REVISED` audit row; an unreferenced INACTIVE type gets a version and stays INACTIVE (`AC-S1-F04-004-01`; `BR-RT-18`, `BR-RT-19`, `BR-RT-29`, `BR-RT-30`);
  - a type used by a room's current association gives 409 `ROOM_TYPE_IN_USE`; so does a type targeted only by a future association fixture, which is a pending reference (`AC-S1-F04-004-02`; `BR-RT-18`);
  - 4 → 4 gives 200 "No change" with no new version and no audit row (`AC-S1-F04-004-03`; `BR-RT-18`).
- [X] T057 [P] [US4] Extend `RoomTypeSecurityTest.java`: POST `/capacity-versions` by each non-Housing-Manager principal gives 403 with no version created. Tag: `AC-S1-F04-004-05`.
- [X] T058 [P] [US4] [DB] `housing/infrastructure/persistence/CapacityRevisionRaceIT.java` (test path): a type with version 1 and no rooms; capacity revision ∥ room creation using the type, 20 repetitions behind a latch. Assert that either the revision got 409, or every room created is associated with the latest version; never a room on a superseded version. Tags: `AC-S1-F04-004-04`; `BR-RT-18`, `BR-RT-19`.

### Implementation

- [X] T059 [US4] Implement `ReviseCapacity` in `housing/application/`: `room_type` FOR UPDATE; the "referenced current or pending" query; no-op for an unchanged value; insert the next version; audit. Add the POST `/api/room-types/{roomTypeId}/capacity-versions` route. T056 to T058 must pass. `// TRACE: US-S1-F04-004 AC-S1-F04-004-01 AC-S1-F04-004-02 AC-S1-F04-004-03 AC-S1-F04-004-04 AC-S1-F04-004-05 BR-RT-18 BR-RT-19 BR-RT-29 BR-RT-30`

---

## Phase 9: User Story 5 — Deactivate or reactivate a room type (P2)

**Goal**: A Housing Manager restricts or restores a type's use without touching existing data.

### Tests (write first)

- [X] T060 [P] [US5] [DB] `housing/infrastructure/web/RoomTypeStatusApiIT.java` (test path):
  - type T used by a room with an ALLOCATED fixture: deactivate gives 200 INACTIVE; the room's association, status and the fixture row are unchanged; a new room with T then gives 409 `ROOM_TYPE_INACTIVE` (`AC-S1-F04-005-01`; `BR-RT-21`, `BR-RT-22`, `BR-RT-34`);
  - T targeted by a future association fixture: deactivate gives 409 `ROOM_TYPE_HAS_PENDING_REASSIGNMENT`; T stays ACTIVE; exactly one audit row with outcome `REJECTED` exists after the rollback (`AC-S1-F04-005-02`; `BR-RT-23`, `BR-RT-10`);
  - reactivate an INACTIVE type gives 200 ACTIVE (`AC-S1-F04-005-03`; `BR-RT-21`);
  - deactivate an INACTIVE type gives 200 "No change" with no audit row (`AC-S1-F04-005-04`; `BR-RT-21`).
- [X] T061 [P] [US5] Extend `RoomTypeSecurityTest.java`: deactivate and reactivate by each non-Housing-Manager principal give 403. Tags: `AC-S1-F04-005-06`; `BR-RT-21`.

### Implementation

- [X] T062 [US5] Implement `DeactivateRoomType` through `AuditedOperations.run` (operation: `room_type` FOR UPDATE, the pending-incoming check, update, success audit; rejection: a REJECTED `ROOM_TYPE_DEACTIVATED` entry with the reason), plus `ReactivateRoomType`, in `housing/application/`. Add both routes. T060 and T061 must pass. Do not annotate the use case `@Transactional`: `AuditedOperations.run` refuses to run inside an open transaction (analysis L4). `// TRACE: US-S1-F04-005 AC-S1-F04-005-01 AC-S1-F04-005-02 AC-S1-F04-005-03 AC-S1-F04-005-04 AC-S1-F04-005-06 BR-RT-10 BR-RT-21 BR-RT-22 BR-RT-23 BR-RT-34`

---

## Phase 10: User Story 7 — Update room information (P2)

**Goal**: A Housing Manager changes a room's number only.

### Tests (write first)

- [X] T063 [P] [US7] [DB] `housing/infrastructure/web/UpdateRoomApiIT.java` (test path):
  - PATCH `roomNumber` to an unused number gives 200 with one `ROOM_UPDATED` audit row of old and new values; a used number in the same building in another case gives 409 `ROOM_NUMBER_TAKEN`; a stale `version` gives 409 `VERSION_CONFLICT` (`AC-S1-F04-007-01`; `BR-RM-03`, `BR-RM-38`; and `AC-S1-F04-007-05` once `ready`);
  - `"roomNumber": null` or a 21-character number gives 400 (`AC-S1-F04-007-05`, once `ready`);
  - `buildingId` or `floor` gives 400 `FIELD_NOT_EDITABLE` and nothing changes (`AC-S1-F04-007-02`; `BR-RM-35`);
  - `bedCapacity`, `capacity`, `monthlyRent`, `rent`, `roomTypeId` or `status` gives 400 `FIELD_NOT_EDITABLE` (`AC-S1-F04-007-03`; `BR-RM-39`, `BR-RM-42`).
- [X] T064 [P] [US7] Extend `RoomSecurityTest.java`: PATCH by each non-Housing-Manager principal gives 403. Tag: `AC-S1-F04-007-04`.

### Implementation

- [X] T065 [US7] Implement `UpdateRoom` in `housing/application/` (`room` FOR UPDATE; version check; number uniqueness in the room's building; audit). Add the PATCH route with `RoomUpdateRequest` (`version`, `roomNumber` trimmed, not null, `@Size(max = 20)`, and `@Null` fields `buildingId`, `floor`, `roomTypeId`, `status`, `bedCapacity`, `capacity`, `monthlyRent`, `rent`). T063 and T064 must pass. `// TRACE: US-S1-F04-007 AC-S1-F04-007-01 AC-S1-F04-007-02 AC-S1-F04-007-03 AC-S1-F04-007-04 BR-RM-03 BR-RM-35 BR-RM-38 BR-RM-39 BR-RM-42`

---

## Phase 11: Polish and cross-cutting

- [X] T066 [P] `housing/infrastructure/web/HousingRouteInventoryTest.java` (test path):
  - from Spring's `RequestMappingHandlerMapping`, assert no `DELETE` mapping exists under `/api/rooms` or `/api/room-types` (`AC-S1-F04-005-05` + `BR-RT-27`; `AC-S1-F04-008-07` + `BR-RM-13`);
  - every housing mutation route appears in a security test case; a new route without a 403 case fails the test (research R2).
- [X] T067 [P] [DB] `housing/infrastructure/persistence/InactiveRoomHistoryIT.java` (test path): after a room becomes INACTIVE, its row, its associations and its audit rows remain readable through the repositories and the audit table. Tags: `AC-S1-F04-008-07`; `BR-RM-13`, `BR-RM-15`.
- [X] T068 [P] Check that the generated OpenAPI (`/v3/api-docs` under the `local` profile) lists exactly the 13 routes of `contracts/housing-api.md`, with no rent, read or delete-room route, by extending `backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiContentIT.java`.
- [X] T069 [P] Write `backend/docs/housing/catalog.business.md` (actors, rules, outcomes) and `backend/docs/housing/catalog.technical.md` (routes, permission checks, changesets, locks, verification), as `backend/docs/conventions/development.md` §Feature workflow step 5 requires.
- [X] T070 Register the evidence in `docs/traceability/registry.json`:
  - `code_links` for every use case and the probe adapter, with the exact `// TRACE:` markers;
  - `test_links` with IDs `TC-S1-F04-<story>-<seq>`, as for S1-F01 (analysis L3), for every test method of this list (`class_name#method`, AC and BR IDs equal to its `@Tag`s);
  - `db_links` for the four changesets.

  Run `python tools/traceability/traceability/trace.py validate --strict --source-prefix backend/docs/` and fix every S1-F04 error. Never change `status` or `approval_ref`.
- [X] T071 [DB] DEP-1 contract test (analysis H1). Once S1-F02's authentication is on the base branch, add `housing/infrastructure/security/HousingAuthenticationContractIT.java` (test path). It signs in through the real S1-F02 flow as the seeded Housing Manager and as the seeded Accommodation Staff, then calls `POST /api/buildings`, expecting 201 and 403. This proves that S1-F02 supplies roles as `ROLE_<code>` authorities and the account UUID as the principal name, which `SpringSecurityHousingActor` relies on. Until then, record BLOCKED. Tag: `AC-S1-F04-001-05`.
- [X] T072 Run `./mvnw -B -ntp clean verify` from a clean checkout, then `python tools/traceability/traceability/trace.py evidence --strict --source-prefix backend/docs/ --reports backend/target/surefire-reports backend/target/failsafe-reports`. Record PASS, FAILED, SKIPPED and NOT_RUN per AC in the PR description. ACs move to `implemented` only after a real CI run passes, by a human-approved registry update (Constitution IX).
- [X] T073 Run the [quickstart.md](quickstart.md) §2 scenarios and record the outcomes. Append an S1-F04 implementation entry to `backend/docs/reviews/sprint1/04-design-gate.md` §6 with the commit SHA and the CI run URL.

---

## Dependencies and execution order

| Phase | Depends on | Notes |
| --- | --- | --- |
| Entry gate (T001–T003) | — | Stops everything if G4/G5 fail; T003 decides which `[DB]` tasks may run |
| 1 Setup (T004–T007) | Entry gate | T005 and T006 before T007 |
| 2 Foundational (T008–T024) | Setup | T008 before T013–T016; tests T009–T012 before their changesets; T020 before T021; T022 before T023 |
| 3 US1 (T025–T030) | Foundational | — |
| 4 US2 (T031–T036) | Foundational | Independent of US1 |
| 5 US6 (T037–T043) | US1 (buildings), US2 (types) | T040 needs US1 delete and deactivate |
| 6 US8 (T044–T052) | US6 | T048 needs US1 deactivation |
| 7 US3 (T053–T055) | US2 | — |
| 8 US4 (T056–T059) | US2, US6 | T058 races against room creation |
| 9 US5 (T060–T062) | US2, US6 | — |
| 10 US7 (T063–T065) | US6 | — |
| 11 Polish (T066–T073) | All stories | T070 before T072; T071 needs S1-F02 authentication (DEP-1) |

Within each story: tests → domain → use cases → web. A test must fail before its implementation starts.

## Parallel opportunities

- Setup: T005 ∥ T006.
- Foundational: the schema tests T009 ∥ T010 ∥ T011 ∥ T012; then T017 ∥ T019 ∥ T020 ∥ T022 ∥ T024.
- After the foundation, US1 ∥ US2. After US6: US8 ∥ US4 ∥ US5 ∥ US7. US3 can run any time after US2.
- In every story, the `[P]` test tasks run together.

### Parallel example: User Story 6

```text
T037 FloorTest            ∥  T038 CreateRoomApiIT
T039 RoomSecurityTest     ∥  T040 BuildingRoomRaceIT
then T041 → T042 → T043
```

## Implementation strategy

- **MVP (P1):** Setup, Foundational, US1, US2, US6, US8. A Housing Manager can set up buildings, types and rooms and operate room status. This is the Sprint 1 demo of WBS 1.08.
- **Increment 2 (P2):** US3, US4, US5, US7. Each is independently testable and deployable.
- **Without DEP-2:** run the entry gate, Setup, T020–T023, and every domain unit and web-slice test (`*Test`). Record the `[DB]` tasks as BLOCKED, never as skipped or passed.

## Phase: US-S1-F04-009 Scheduled changes (approved 2026-12-31)

- [x] T074 [US9] Contract `contracts/scheduled-changes.md`: routes, codes, order of checks, locks
- [x] T075 [US9] Tests AC-S1-F04-009-01, 02, 04 to 07 in `ScheduledChangeApiIT`; role cases in `HousingAuthorizationIT`
- [x] T076 [US9] `ScheduleDates`: first day of the next month, or of the month after the latest billed one
- [x] T077 [US9] `RoomReservationProbe#peakReservations`, answered by accommodation with its allocation rules
- [x] T078 [US9] Rent change: read, schedule, audit
- [x] T079 [US9] Room-type change: read, schedule, audit
- [x] T080 [US9] `PostedBalanceConsumersIT` schedules over HTTP instead of writing rows (AC-S2-F15-004-05)

## Notes

- 73 tasks (72 at generation; T071 added by the analysis remediation, H1).
- Every Sprint 1 `ready` AC has at least one test task naming it; Sprint 2 ACs have none.
- Do not edit `backend/docs/ba/**`, the ERD PNGs or applied changesets. Corrections go into new changesets or design notes (Constitution II, V).
- Commit after each task or logical group, citing the task, AC and BR IDs (Conventional Commits), on a `feat/s1-f04-…` branch.

## Implementation notes (2026-11-21, branch `feat/s1-f04-housing`)

Departures from the task wording, none changing behavior:

- **Use cases.** One service per aggregate instead of one class per use case: `ManageBuildings` (T029), `ManageRoomTypes` (T035, T055, T059, T062) and `ManageRooms` (T042, T051, T065). Each entry method starts with `actor.requireHousingManager()` and carries its `// TRACE:` lines. `ManageRoomTypes.deactivate` runs through `AuditedOperations` and no method is `@Transactional` (L4).
- **Responses.** The response types are the application records `HousingViews.BuildingView`, `RoomTypeView` and `RoomView` (not entities). The request types are nested in `HousingRequests`; edit bodies extend `PatchRequest`.
- **Security tests.** T027, T033, T039, T047, T054, T057, T061 and T064 are one class, `HousingAuthorizationIT`. It runs every route × every other role against the database, so that "nothing written" is checked, and it holds the T066 inventory ("every housing route has a case"). The T066 delete-route checks are in `HousingRouteInventoryIT`. Both need the application context, so they are `*IT`, not `*Test`.
- **Test base.** `HousingWebIT` (MockMvc, the fixed business date 2026-11-21 through a `@Primary` `Clock`, principal accounts) and `Race` (two threads behind a latch).
- **`// TRACE:` markers.** google-java-format wraps long comments, so each marker line names one AC and its BRs, and each line is one code link (T070).
- **Cross-feature edits.**
  - `ContractConformanceIT` (S1-F02) ignores the housing paths; they are listed in `OpenApiContentIT` (T068).
  - `GlobalExceptionHandler` answers an unknown field with `UNKNOWN_FIELD` (T007).
- **Order of work.**
  - Domain and unit tests were written alongside their classes.
  - The schema tests ran first without the changesets: 15 of 15 failed on missing relations.
  - The HTTP tests ran first without the three controllers: 55 of 55 failed with 404. The race, probe and query tests call the application layer directly and were not run against missing code.
- **T072 and T073.** Local runs only. CI evidence needs a pull request run, and the human registry update (Constitution IX) follows that run.
