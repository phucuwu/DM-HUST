# Implementation Plan: S1-F04 Dormitory room and room-type catalog

This plan records the original feature design. See the [Housing catalog guide](../../backend/docs/housing/catalog.technical.md) for the current implementation.

**Branch**: `docs/s1-f04-spec` (the setup script reported `004-housing`, the spec directory name; no branch was created) | **Date**: 2026-11-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/004-housing/spec.md` (approved: 53 Sprint 1 ACs `ready`, 7 `deferred`)

**Status: plan accepted.** D-2, D-3 and D-4 were answered "A" on 2026-11-21 (`backend/docs/reviews/sprint1/07-approval-record-s1-f04-plan.md`; DEC §2.10). `tasks.md` and `/speckit.analyze` are done, and the analysis follow-up was answered "A" on 2026-11-21 (`08-approval-record-s1-f04-analyze.md`; DEC §2.11). Code still waits for a G6 entry before each changeset and for S1-F02's identity and student schema (DEP-2).

## Summary

S1-F04 adds the housing catalog on top of the S1-F01 platform:

- **Buildings.** Create, edit, deactivate, reactivate and soft delete, with a floor count.
- **Room types.** Immutable capacity versions and an initial effective-dated rent.
- **Rooms.** Derived capacity and rent; a guarded status workflow.

Only a Housing Manager may change any of them.

Technical approach:

- **Module `housing`.** Owns the six catalog tables.
- **Module `accommodation`.** Owns the read-only `room_assignment` table. It answers housing's Inactive check through an SPI, so there is no module cycle (research R1).
- **Authorization.** Checked in each use case through a port backed by the Spring Security context (R2).
- **Forbidden override fields.** Rejected explicitly. Global unknown-field rejection is added (R3).
- **Cross-row rules.** Use the ERD1 §11 row locks, proven by race tests (R4).
- **Uniqueness races.** Mapped to 409, not 500 (R6).

Rent scheduling, reassignment, allocation, check-in and checkout stay Sprint 2.

## Technical Context

**Language/Version**: Java 21 (Constitution IV)

**Primary Dependencies**: Spring Boot 3.5 (Web, Security, Data JPA, Validation), Hibernate 6.6, Liquibase, PostgreSQL JDBC, springdoc. All are inherited from S1-F01; no new library.

**Storage**: PostgreSQL 17. Six housing tables and one accommodation table ([data-model.md](data-model.md)).

**Testing**: JUnit 5; MockMvc with test principals; Testcontainers PostgreSQL (never H2); latch-based concurrency tests; ArchUnit ([research.md R11](research.md)).

**Target Platform**: Linux container and developer machines; localhost only in Sprint 1 (BQ-14).

**Project Type**: Web service (REST JSON API), modular monolith.

**Performance Goals**: No throughput target in the sources. Planning target: each mutation completes in one database transaction with at most three row locks.

**Constraints**:

- No capacity or rent stored on rooms.
- No hard delete of rooms or room types.
- Every guarding check runs after its locks.
- No Sprint 2 behavior.
- Applied changesets are immutable.

**Scale/Scope**:

- 9 stories and 60 ACs (53 `ready`, including the 6 added by the analysis remediation; 7 `deferred`); 73 tasks.
- 13 mutation routes.
- 4 changesets.
- 2 modules.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution 2.0.1.

### Gates G1–G9

| Gate | Result | Evidence or blocker |
| --- | --- | --- |
| G1 Source inventory and conflicts | **PASS** | `00-source-inventory.md`; DEC rounds 1–11 |
| G2 Design gate | **PASS (OPEN)** | `04-design-gate.md` S1-F04: FND-28 and FND-29 closed by the PO (S4-2); no open P0 or P1 |
| G3 Registry validates | **PASS** | `trace.py validate --source-prefix backend/docs/` on 2026-11-21 |
| G4 ACs `ready` with `approval_ref` | **PASS** | 53 Sprint 1 ACs (S4-1, S4-7, S4-8, S4-9; analysis follow-up A-1) |
| G5 Plan, checklist, tasks, analyze | **PASS** | Plan, checklist, `tasks.md` (73 tasks) and [analysis.md](analysis.md) exist; every finding is fixed in the artifacts; the three follow-up items were answered "A" (`08-approval-record-s1-f04-analyze.md`). |
| G6 Schema re-check before each changeset | **NOT YET** | A gate entry per changeset of [data-model.md §1](data-model.md), citing ERD1 revision 3.1 |
| G7 Build and tests green | **NOT TESTED** | No code |
| G8 Strict trace evidence | **NOT TESTED** | — |
| G9 Human review | **NOT TESTED** | — |

### Principles

| Principle | Check | Result |
| --- | --- | --- |
| I Provenance | Research decisions labelled `[ENG]` or `[DEC]`; no invented enum, table or grant beyond ERD1, MATRIX and DEC | PASS |
| II Diagram skepticism | Schema from ERD1 revision 3.1 only; the PNG ERDs are evidence (spec ERD challenge) | PASS |
| III Security | Housing Manager only, checked in every use case; System Administrator gets no implicit housing right; tests run per role, including a combined role | PASS |
| IV Modular monolith | `housing` and `accommodation`; SPI `RoomReservationProbe` keeps the graph acyclic; `platform` imports neither; `room_assignment` is the sanctioned read-only table | PASS |
| V Data integrity | Liquibase only; DB CHECK, unique and composite FKs as in ERD1 §7; lock order `building` → `room_type` → `room`; initial rows dated by `BusinessCalendar` | PASS |
| VI HTTP | `/api`; envelope; 400, 403, 404, 409 per APISPEC §5; no DELETE on rooms or types. Routes, fields and codes **agreed** with the frontend (D-2, "A"). | PASS |
| VII Quality | Every required test layer planned; real race tests; Testcontainers | PASS |
| VIII Scope | PR-RT-01, PR-RM-05, allocation and check-in stay `deferred`; no rent route | PASS |
| IX Traceability | Method-level `@Tag`; `// TRACE:` markers on use cases; registry links added in the same PR as code | PASS |

**Gate decision:** the plan may proceed to `/speckit.tasks`.

### Post-design re-check (after Phase 1)

- [data-model.md](data-model.md) adds exactly the ERD1 §5 housing tables and `room_assignment`. No column beyond ERD1, apart from `[ENG]` lengths from A-5 and one index on `room_assignment (room_id, status)`.
- [contracts/housing-api.md](contracts/housing-api.md) has no read, delete-room, delete-type or rent route.
- The global unknown-field rejection (R3) is the only platform change. It was listed as decision D-3 and approved ("A"), not applied silently.
- No new violation.

## Project Structure

### Documentation (this feature)

```text
specs/004-housing/
├── spec.md
├── plan.md                    # this file
├── research.md                # Phase 0: R1–R12
├── data-model.md              # Phase 1: tables, changesets, state machines, locks
├── quickstart.md              # Phase 1: validation guide (not runnable yet)
├── contracts/housing-api.md   # Phase 1: routes and error codes (AGREED, D-2 and A-2)
├── checklists/requirements.md
├── tasks.md                   # Phase 2 (/speckit.tasks)
└── analysis.md                # /speckit.analyze report
```

### Source Code (repository root)

```text
backend/src/main/java/vn/edu/hust/dmhust/modules/
├── housing/
│   ├── api/                      # RoomReservationProbe (SPI); read APIs come with S1-F05
│   ├── application/              # use cases per process; HousingActor port; repository ports
│   ├── domain/                   # Building, RoomType, CapacityVersion, RentPrice, Room, TypeAssociation,
│   │                             # RoomStatus transitions, Floor value object, HousingErrors
│   └── infrastructure/
│       ├── persistence/          # JPA entities (Building extends SoftDeletableEntity, @Filter), repositories
│       │                         # with @Lock finders, constraint-name → ConflictException mapping
│       ├── security/             # SpringSecurityHousingActor
│       └── web/                  # BuildingController, RoomTypeController, RoomController, request/response DTOs
└── accommodation/
    ├── domain/                   # AssignmentStatus
    └── infrastructure/
        ├── persistence/          # RoomAssignmentEntity, read repository (Sprint 1: no writes)
        └── housing/              # RoomReservationProbe implementation
backend/src/main/resources/
├── application.yml               # + spring.jackson.deserialization.fail-on-unknown-properties: true (D-3)
└── db/changelog/housing/001-003, accommodation/001
backend/src/test/java/vn/edu/hust/dmhust/modules/
├── housing/                      # domain unit, web/security, *IT, race *IT, fixtures for room_assignment
└── accommodation/                # probe *IT
backend/src/test/java/vn/edu/hust/dmhust/architecture/   # + housing must not import accommodation
```

**Structure Decision.** Both modules live in the existing single Maven project under `vn.edu.hust.dmhust.modules`, following ERD1 §2 and Constitution IV.

## Dependencies

| ID | Needs | From | Effect until available |
| --- | --- | --- | --- |
| DEP-1 | Roles as `ROLE_<code>` authorities and the account id as the principal name, on every request | S1-F02 implementation | Tests use test principals; the packaged service answers 401. **Agreed** for S1-F02 on 2026-11-21 ("A", addressed to the S1-F02 implementer or architect; `08-approval-record-s1-f04-analyze.md` A-3). The S1-F02 artifacts do not state it yet; it is recorded in the S1-F02 gate row, and task T071 proves it against the real sign-in. |
| DEP-2 | `user_account` and `student` tables | S1-F02 changesets on the base branch | Housing changesets wait; domain and web-slice tasks proceed |
| DEP-3 | Platform audit, soft delete, business calendar and envelope | S1-F01 (implemented, branch `feat/s1-f01-platform-foundation`) | None |

## Decisions requested

| ID | Decision | Owner | Status |
| --- | --- | --- | --- |
| D-1 | AC approval | PO | **Done** (S4-1, S4-8, S4-9) |
| D-2 | Agree the housing routes, DTO field names and error codes ([contract](contracts/housing-api.md)) | Frontend and backend leads | **Done** ("A", 07-approval-record item D-2) |
| D-3 | Enable global rejection of unknown JSON fields (research R3, step 2); this also affects S1-F02 | Architect | **Done** ("A", item D-3) |
| D-4 | Accept research R1–R12, including the `accommodation` module with its SPI and the [data-model.md](data-model.md) changeset split | Architect | **Done** ("A", item D-4; foreign keys kept) |

The answers carry no approver name or date; they are recorded against the roles they were addressed to (07-approval-record header).

## Complexity Tracking

| Violation | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| A second module (`accommodation`) in Sprint 1 with no write use case | ERD1 §2 assigns `room_assignment` to it, and PR-RM-03 must read it (Constitution IV exception, FND-33) | Putting the table in `housing` would move Sprint 2 allocation into the wrong module and create a module cycle later |
| Platform-wide Jackson setting changed by a feature | AC-S1-F04-006-04 cannot pass while unknown fields are ignored (R3) | Per-DTO checks alone miss misspelled forbidden fields; approved (D-3) |
