# Dormitory catalog: technical guide

Feature S1-F04. Design: [plan.md](../../../specs/004-housing/plan.md), [research.md](../../../specs/004-housing/research.md) R1–R12, [data-model.md](../../../specs/004-housing/data-model.md), [contract](../../../specs/004-housing/contracts/housing-api.md). Business rules: [catalog.business.md](catalog.business.md).

## Modules

| Package | Holds |
| --- | --- |
| `modules.housing.domain` | `Building`, `RoomType`, `CapacityVersion`, `RentPrice`, `Room`, `TypeAssociation`, `Floor`, `RoomStatus` (transition table), `RecordStatus`, `Changes`, `Versioned`, `HousingError`. No framework types. |
| `modules.housing.domain.repository.write` | `BuildingWriteRepository`, `RoomTypeWriteRepository`, `RoomWriteRepository`. They own state changes and the database checks that guard them. |
| `modules.housing.application.building`, `.roomtype`, `.room` | Each resource has a `Manage<Resource>Handler`, a `Read<Resource>Handler`, and a result record. Shared types include `HousingActor`, `HousingVersions`, and `Outcome`. |
| `modules.housing.application.port.read` | `BuildingReadRepository`, `RoomTypeReadRepository`, `RoomReadRepository`, and their row records. |
| `modules.housing.contract` | `RoomReservationProbe`, implemented by accommodation. |
| `modules.housing.api` | `BuildingController`, `RoomTypeController`, and `RoomController` serve reads and writes. DTOs live in `api.request` and `api.response`. |
| `modules.housing.infrastructure.persistence` | JPA entities in `entity`, Spring Data interfaces in `jpa`, and per-resource read and write implementations in `adapter`. `HousingConstraintTranslator` maps database constraint failures. |
| `modules.accommodation` | `RoomReservationProbeAdapter` delegates to `ReadRoomAssignmentHandler`, which reads `room_assignment` via `RoomAssignmentReadRepository`. `RoomAssignmentEntity` is immutable. |

Housing never depends on accommodation (ArchUnit rule `housingNeverUsesAccommodation`).

## Routes

The 13 mutation routes require Housing Manager permission and CSRF. See the [housing contract](../../../specs/004-housing/contracts/housing-api.md) for request bodies and error codes.

| Mutation routes | Handler |
| --- | --- |
| `POST /api/buildings`, `PATCH /api/buildings/{buildingId}`, `POST …/deactivate`, `POST …/reactivate`, `DELETE /api/buildings/{buildingId}` | `ManageBuildingHandler` |
| `POST /api/room-types`, `PATCH /api/room-types/{roomTypeId}`, `POST …/capacity-versions`, `POST …/deactivate`, `POST …/reactivate` | `ManageRoomTypeHandler` |
| `POST /api/rooms`, `PATCH /api/rooms/{roomId}`, `POST /api/rooms/{roomId}/status` | `ManageRoomHandler` |

Each resource also exposes list and detail GET endpoints under the same resource path. The [directory contract](../../../specs/004-housing/contracts/housing-api.md#directory-reads-dep-f09-1-dep-f09-2-dep-f09-3) defines the read permissions and rent redaction. Rent and capacity history live in the [occupancy API](../../../specs/005-occupancy-read-access/contracts/occupancy-api.yaml).

## Permission checks

Every mutation starts with `HousingActor.require(Operation)`. The directory read handlers apply their own read permissions. `HousingActor` delegates role checks to `identity.contract.Permissions` and resolves the caller's account id through `identity.contract.IdentityQueries`. This is dependency DEP-1, which S1-F02's `DmsAuthentication` meets (`HousingAuthenticationContractIT`). A refusal throws `AccessDeniedException`, which `GlobalExceptionHandler` answers with 403, or 401 for an anonymous caller. All domain and application errors use `platform.error.DomainException` and flow through `GlobalExceptionHandler`.

## Input rules

- **Unknown JSON fields.** Refused globally with 400 and detail code `UNKNOWN_FIELD` (`spring.jackson.deserialization.fail-on-unknown-properties`, decision D-3).
- **Forbidden fields.** Fields the BA names as forbidden carry `@FieldNotEditable`, which gives the detail code `FIELD_NOT_EDITABLE`.
- **Text.** Trimmed before `@Size`.
- **Whole numbers.** Read as decimals with `@Digits(fraction = 0)`, so `4.5` is refused.
- **Edits.** Requests extend `PatchRequest`, which tells an omitted field (unchanged) from an explicit `null`: 400 on a required field, while a null `description` clears it.

## Concurrency

The isolation level is READ COMMITTED. Locks are taken in the order building, room type, room, and every guard is a fresh query after them (ERD v1 §11).

| Operation | Locks |
| --- | --- |
| Building edit, deactivate, reactivate, delete | `building` FOR UPDATE |
| Room-type edit, capacity revision, deactivate, reactivate | `room_type` FOR UPDATE |
| Room creation | `building` FOR SHARE, then `room_type` FOR SHARE; the latest capacity version is re-read under the lock |
| Room update | `room` FOR UPDATE |
| Room status | `building` FOR SHARE, then `room` FOR UPDATE; then `RoomReservationProbe` |

Single-row edits also carry `version` (409 `VERSION_CONFLICT`). A unique violation that slips past a pre-check is mapped by constraint name to its 409 code. Type deactivation runs through `AuditedOperations`, which writes the REJECTED audit row after the rollback in a separate transaction.

## Migrations

Changesets are append only and included after the S1-F02 identity and student changesets:

- `housing-001-building`: `building`;
- `housing-002-room-type`: `room_type`, `room_type_capacity_version`, `room_type_rent_price`;
- `housing-003-room`: `room`, `room_type_association`;
- `accommodation-001-room-assignment`: `room_assignment`.

The G6 re-check is in [04-design-gate.md](../reviews/sprint1/04-design-gate.md).

## Verification

| Layer | Tests |
| --- | --- |
| Domain | `BuildingTest`, `RoomTypeTest`, `FloorTest`, `RoomStatusTransitionTest` |
| Unit | `HousingActorTest`, `HousingConstraintTranslatorTest`, `PatchRequestValidationTest`, `ManageRoomHandlerTest` |
| Schema | `BuildingSchemaIT`, `RoomTypeSchemaIT`, `RoomSchemaIT`, `RoomAssignmentSchemaIT` |
| API | `BuildingApiIT`, `CreateRoomTypeApiIT`, `EditRoomTypeApiIT`, `ReviseCapacityApiIT`, `RoomTypeStatusApiIT`, `CreateRoomApiIT`, `UpdateRoomApiIT`, `RoomStatusApiIT` |
| Authorization | `HousingAuthorizationIT`: every route × every other role, plus a route inventory; `HousingAuthenticationContractIT` uses the real sign-in |
| Reads and probe | `HousingQueriesIT`, `RoomReservationProbeIT`, `InactiveRoomHistoryIT`, `HousingRouteInventoryIT` |
| Races (20 repetitions each) | `BuildingRoomRaceIT`, `RoomStatusRaceIT`, `CapacityRevisionRaceIT` |

Rows that no Sprint 1 operation can create, such as reservations and future-dated associations, are SQL fixtures. They prove a guard only (S4-3), and their test names end in `_fixture`.

Run them with `./mvnw -B -ntp verify` (Docker is required for Testcontainers).
