# Research: S1-F04 housing catalog

This research records the original feature design. See the [Housing catalog guide](../../backend/docs/housing/catalog.technical.md) for the current implementation.

**Date**: 2026-11-21. **Spec**: [spec.md](spec.md) (approved, 47 Sprint 1 ACs `ready`). **R1–R12 accepted** by the architect (D-4, "A"); R3 step 2 approved as D-3 (`backend/docs/reviews/sprint1/07-approval-record-s1-f04-plan.md`).

Every decision is labelled. `[ENG]` decisions are engineering choices, binding as process but not BA requirements (Constitution I). Each was checked against the S1-F01 code on branch `feat/s1-f01-platform-foundation` (commit `49b4697`), not against older documents (Constitution VII).

## R1. Modules and the reservation SPI `[ENG]`

- **Decision.**
  - `modules.housing` owns `building`, `room_type`, `room_type_capacity_version`, `room_type_rent_price`, `room` and `room_type_association` (ERD1 §2).
  - `modules.accommodation` owns `room_assignment`. In Sprint 1 it holds only the entity, a read repository and one adapter; no use case writes the table (Constitution IV exception; FND-33).
  - Housing needs "does this room have a blocking reservation?" (PR-RM-03). Housing defines an SPI in `housing.api`, `RoomReservationProbe`; accommodation implements it. Housing never imports accommodation.
- **Rationale.** In Sprint 2 accommodation must call housing for capacity and room locks (ARCH §Persistence), so a direct housing → accommodation dependency would create a module cycle that ArchUnit forbids. The SPI keeps the graph acyclic. S1-F02 uses the same pattern (research B6, `StudentAccessGate`).
- **Alternatives rejected.**
  - Housing reads `room_assignment` with its own SQL: breaks table ownership (ARCHOV §3).
  - Put `room_assignment` in housing: contradicts ERD1 §2 and moves Sprint 2 allocation into the wrong module.

## R2. Authorization in the application layer `[ENG]`

- **Decision.**
  - Every housing use case starts with `actor.requireHousingManager()`.
  - `HousingActor` is a port in `housing.application`. Its adapter in `housing.infrastructure` reads the Spring Security context: it passes when the authentication holds the authority `ROLE_HOUSING_MANAGER`, and otherwise throws `AccessDeniedException`.
  - The platform `GlobalExceptionHandler` already maps `AccessDeniedException` to 403 `FORBIDDEN` in the envelope (verified in code).
  - The same port supplies the actor's account id for audit rows and the `*_by` columns.
- **Contract with S1-F02** (dependency DEP-1). S1-F02 must expose, on every authenticated request, the account's DMS roles as `ROLE_<role code>` authorities and the account id (a UUID) as the principal name. Its JWT carries no roles (S1-F02 research SD-03), so the roles come from DMS records per request, which also closes FND-45.
- **Rationale.** APISPEC §10: "Application services enforce permissions and business constraints." The check holds for any caller, not only HTTP, and needs no platform change (method security is not enabled in `PlatformSecurityConfig`).
- **Alternatives rejected.**
  - `@PreAuthorize` on controllers: needs `@EnableMethodSecurity`, which changes the shared platform, and leaves non-HTTP callers unchecked.
  - Request matchers in the platform filter chain: the platform would need to know housing routes, which breaks Constitution IV.
- **Proof.** A parameterised HTTP test runs every housing mutation route once per role (System Administrator, Accommodation Staff, Finance Staff, Maintenance Staff, Student, and none) and expects 403 with no change. A combined System Administrator + Housing Manager principal expects success (AC-S1-F04-006-07). An inventory test fails if a new housing mutation route lacks a case.

## R3. Rejecting capacity, rent and other forbidden fields `[ENG]`

- **Finding.** Spring Boot's default `ObjectMapper` ignores unknown JSON properties, and S1-F01 does not change that (no `fail-on-unknown-properties` in code or configuration). Without action, `{"bedCapacity": 9}` on room creation would be silently ignored, failing AC-S1-F04-006-04.
- **Decision.**
  1. **Named forbidden fields.** Each request DTO declares the fields the BA names as forbidden (room: `bedCapacity`, `capacity`, `monthlyRent`, `rent`; room update: also `buildingId`, `floor`, `roomTypeId`, `status`; type edit: `bedCapacity`, `monthlyRent`) as optional values that must be absent (`@Null`). A present value gives 400 `VALIDATION_FAILED` with a detail `{field, code: "FIELD_NOT_EDITABLE", message}` whose message names the operation to use instead (AC-S1-F04-003-02, 007-02, 007-03).
  2. **Everything else unknown.** Set `spring.jackson.deserialization.fail-on-unknown-properties: true` globally, mapped by the existing 400 handler to `VALIDATION_FAILED`.
- **Cross-feature effect.** Step 2 changes the platform for every module. It also gives S1-F02 the rejection that AC-S1-F02-010-04 needs. It needs architect acceptance (D-3) and a platform test.
- **Alternative rejected.** Only step 1: a misspelled forbidden field (`bed_capacity`) would still be ignored.

## R4. Lock protocol in JPA `[ENG]` (FND-28, FND-29 closed by S4-2)

- **Decision.**
  - Repository finders with `@Lock(PESSIMISTIC_WRITE)` (PostgreSQL `FOR UPDATE`) and `@Lock(PESSIMISTIC_READ)` (Hibernate maps it to `FOR SHARE` on PostgreSQL).
  - The global order is `building` → `room_type` → `room` (ERD1 §11). A use case takes its locks in that order, then re-runs every guarding query.
  - READ COMMITTED, the PostgreSQL default; nothing changes it.
- **Per operation:** [data-model.md §5](data-model.md).
- **Soft-delete interaction.** The platform filter applies to loads by id (`applyToLoadByKey`), so a locked load of a deleted building returns nothing and the use case answers "building not found". No bypass is used in any write path.
- **Proof.** One two-thread test behind a latch per pair, each repeated 20 times (AC-S1-F04-001-06, 004-04, 008-04).

## R5. Inactive guard query `[DEC]` (S4-7, S4-9)

```text
blocks(room, today) =
  exists room_assignment a where a.room_id = room
    and ( a.status = 'CHECKED_IN'
       or (a.status = 'ALLOCATED' and (a.expected_end_date is null or a.expected_end_date >= today)) )
```

- It is evaluated after `room` FOR UPDATE, through `RoomReservationProbe.hasBlockingReservation(roomId, today)`.
- `today` comes from `BusinessCalendar.today()`.
- **Not** the dashboard's "reserved today" (S1-F05).

## R6. Uniqueness errors become 409, not 500 `[ENG]`

- **Finding.** The platform maps `ConflictException` to 409. A `DataIntegrityViolationException` falls into the generic `Exception` handler and becomes **500** (verified in `GlobalExceptionHandler`).
- **Decision.**
  - Each use case pre-checks uniqueness for a friendly message.
  - The repository adapter also catches `DataIntegrityViolationException` and maps it by **constraint name** to a `ConflictException` with the module code. This covers the race where two requests pass the pre-check.

| Constraint | Code |
| --- | --- |
| `uq_building_code_active` | `BUILDING_CODE_TAKEN` |
| `uq_room_type_name` | `ROOM_TYPE_NAME_TAKEN` |
| `uq_room_building_number` | `ROOM_NUMBER_TAKEN` |

- Any other integrity violation stays a 500, because it is a bug, not a user error.

## R7. Audit `[ENG]` (DA-11, S4-6)

- **Successful mutations** record one row through `AuditRecorder` in the same transaction: actor, event type, target, old and new values, and the effective date where relevant.
- **Type deactivation** runs through `AuditedOperations.run`. A rejection for a pending incoming association writes a REJECTED row after the rollback (BR-RT-10; AC-S1-F04-005-02).
- **No-ops** return 200 with message `"No change"` and write nothing.
- **Other rejections** write nothing.
- **Event types:**
  - building: `BUILDING_CREATED`, `BUILDING_UPDATED`, `BUILDING_DEACTIVATED`, `BUILDING_REACTIVATED`, `BUILDING_DELETED`;
  - room type: `ROOM_TYPE_CREATED`, `ROOM_TYPE_UPDATED`, `ROOM_TYPE_CAPACITY_REVISED`, `ROOM_TYPE_DEACTIVATED`, `ROOM_TYPE_REACTIVATED`;
  - room: `ROOM_CREATED`, `ROOM_UPDATED`, `ROOM_STATUS_CHANGED`.
- **Target types:** `BUILDING`, `ROOM_TYPE`, `ROOM`.

## R8. Floors `[DEC]` (BQ-06e, BQ-13)

- The column is text, with a database CHECK `floor ~ '^[1-9][0-9]*$'`, so `"0"`, `"01"` and `"Hầm"` are refused by both the domain and the database.
- The upper bound is checked in the domain against `floor_count`, under the building lock, comparing integers.
- The highest used floor is `max(floor::int)` (FND-40).

## R9. Effective-dated reads `[ENG]`

- **Current association:** for each room, the row with the greatest `effective_from ≤ today` (a `DISTINCT ON (room_id) … ORDER BY effective_from DESC` query).
- **Current rent:** for each type, the row with the greatest `effective_from ≤ today`.
- **Latest capacity version:** the greatest `version_number`.
- **"Type referenced"** (capacity revision): a current association of any room names the type, **or** any association with `effective_from > today` names it.
- **"Pending incoming"** (type deactivation): any association with `effective_from > today` names the type.
- Sprint 1 writes only initial rows dated today. The future-dated cases are proved with fixtures (S4-3).

## R10. Optimistic version on edits `[ENG]`

- Edit requests carry the `version` the client last read. A mismatch gives 409 `VERSION_CONFLICT`.
- This covers single-row edits only (building edit, type edit, room update), as ERD1 §1 states. Cross-row rules rely on R4 locks, never on `version`.

## R11. Test strategy `[ENG]`

| Layer | Tool | Proves |
| --- | --- | --- |
| Domain unit | JUnit 5, injected clock | Status transition table, floor parsing and bounds, no-op detection, type and building invariants |
| Web and security | MockMvc with test principals (`user(<uuid>).roles(...)`) | Status and error codes, forbidden fields, 403 per role, envelope, no DELETE route on rooms or types |
| Integration | Testcontainers PostgreSQL 17 (never H2) | Every constraint, partial index and CHECK; derived values; soft-delete filter on buildings; audit rows; absence of capacity and rent columns (`information_schema`) |
| Fixtures | SQL inserts of `room_assignment` and future `room_type_association` rows | Sprint 1 guards only (S4-3); labelled in test names |
| Concurrency | Two threads behind a latch, 20 repetitions | Capacity revision ∥ room creation; building edit, deactivate, delete ∥ room creation; building deactivate ∥ room status |
| Architecture | ArchUnit | `housing` never imports `accommodation`; `domain` stays pure; `Building` carries `@Filter` (existing rule) |

Every test method carries `@Tag("AC-S1-F04-…")` and its `@Tag("BR-…")` tags (Constitution IX).

## R12. Dependencies on S1-F02 `[ENG]`

- **DEP-1 (authentication).** Roles as authorities and the account id as principal name (R2). Until S1-F02 is implemented, tests use test principals; the packaged service has no way to sign in, so housing routes answer 401.
- **DEP-2 (schema).** The housing changesets reference `user_account(id)` for `created_by`, `updated_by` and `deleted_by`. `room_assignment` references `student(account_id)`.
  - These changesets can be applied only after S1-F02's identity and student changesets exist on the base branch.
  - Until then, the domain, unit and web-slice tasks can proceed.
- **Alternative rejected.** Dropping those foreign keys would weaken integrity that ERD1 §5 draws (`BUILDING.deleted_by FK`) only to work around sequencing.

## Unknowns resolved

| Technical Context item | Resolution |
| --- | --- |
| Where authorization is enforced | R2 |
| Rejecting override fields | R3 (needs D-3) |
| Lock implementation | R4 |
| Inactive guard | R5 |
| Unique-violation mapping | R6 |
| Audit and no-op behavior | R7 |
| Floor checks | R8 |
| Effective-dated queries | R9 |
| Concurrent edits | R10 |
| Schema and auth sequencing | R12 |

No `NEEDS CLARIFICATION` remains. Routes and DTO field names were agreed with the frontend (D-2, "A"; Constitution VI).
