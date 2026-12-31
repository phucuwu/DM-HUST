# Feature Specification: S1-F04 Dormitory room and room-type catalog with correct capacity, status and historical invariants

> Sprint 2 source update, 2026-12-02: Room v0.4 immutable rent/type schedules remain authoritative. Approved 2.05 adds room-capacity reservations and scoped residency writes; 2.06 supplies real issued obligations and billing history for schedule protection. Derive contracts and recheck the design gate before implementing deferred scheduling/allocation work. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Feature Branch**: `docs/s1-f04-spec` (spec directory `specs/004-housing`; the registry's `spec_path` already points here)

**Created**: 2026-11-21

**Status**: **Approved** by the PO on 2026-11-21 (`backend/docs/reviews/sprint1/06-approval-record-s1-f04.md`, items S4-1 to S4-8; DEC §2.9). 53 Sprint 1 ACs are `ready` (AC-S1-F04-008-11 confirmed by the BA, DEC S4-9; the six ACs added by the `/speckit.analyze` remediation, 001-07, 001-08, 002-05, 003-04, 006-09 and 007-05, approved on 2026-11-21, `backend/docs/reviews/sprint1/08-approval-record-s1-f04-analyze.md` item A-1, DEC §2.11); the 7 Sprint 2 ACs are `deferred`. Item S4-7 ("B") changed the Inactive guard: see AC-S1-F04-008-02, 008-10, 008-11 and DA-9.

**Input**: User description: "Specify feature S1-F04, Dormitory room and room-type catalog with correct capacity, status, and historical invariants. Primary sources: full Room Management v0.4, reconciled access-control-matrix.md, charter, API spec, WBS 1.04/1.08. Reconciled Room BA and current permission matrix OVERRIDE the older combined-role workbook and early sprint wording." The full brief also set a source and design gate, a Scope A / Scope B split, non-goals, an ERD challenge and Traceability V3 rules; each is answered in the sections below.

**Governing documents**:

- Constitution: `.specify/memory/constitution.md`, version 2.0.1.
- Design gate: `backend/docs/reviews/sprint1/04-design-gate.md` (S1-F04 row; §3 FND-28, FND-29).
- Trace registry: `docs/traceability/registry.json`. It owns the links; this spec owns the US and AC wording; the BA files own BR wording, cited here by ID only.

**Abbreviations used for sources** (all paths repository-relative):

| Short name | Path |
| --- | --- |
| ROOM | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` (v0.4, "Draft for stakeholder review") |
| MATRIX | `backend/docs/ba/access-control-matrix.md` (owner-approved) |
| BAREADME | `backend/docs/ba/README.md` §Confirmed decisions (owner) |
| CHARTER | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| APISPEC | `backend/docs/conventions/api-specification.md` |
| ARCH | `backend/docs/architecture.md` |
| DEC | `backend/docs/reviews/sprint1/01-ba-decisions.md` (rounds 1–10) |
| AUDIT | `backend/docs/reviews/sprint1/01-diagram-audit.md` |
| INV | `backend/docs/reviews/sprint1/01-design-invariants.md` |
| GATE | `backend/docs/reviews/sprint1/04-design-gate.md` |
| ERD1 | `backend/docs/design/erd-v1.md` (revision 3; accepted by the PO except FND-28, FND-29) |
| CSV | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |

## Source and design gate

**Source discovery.** The brief said "under docs/". The repository's original sources are under `backend/docs/`, located through `backend/docs/reviews/sprint1/00-source-inventory.md` (SRC-03, SRC-05, SRC-07, SRC-08). Repository-root `docs/` holds traceability only (TRC-LAYOUT option B). There is no `docs/spec-kit-inputs/`. WBS rows come from the committed CSV: `2,1.04,` and `2,1.08,`.

**Repository state.** `backend/` contains the S1-F01 platform (audit, soft-delete filter, business calendar, HTTP envelope) on branch `feat/s1-f01-platform-foundation`. There is **no** housing module, table or endpoint. This spec claims none.

**Required gate inputs.**

| Input | State |
| --- | --- |
| AUDIT | Present. FND-01–05, 15–17, 27–30, 33, 34, 36, 39–42 concern this feature. |
| `02-independent-counter-review.md` | **Absent.** Its role is filled by AUDIT §5 and §11 (Constitution §Quality Gates; GATE inputs table). |
| `03-design-decisions.md` | **Absent.** Its role is filled by DEC. |
| GATE verdict for S1-F04 | **OPEN WITH CONDITIONS:** spec and plan may proceed. |

**P0 and P1 findings.** No P0 exists. Legacy-ERD P1 findings FND-01, 02, 03 and 15 are addressed: the PNG ERDs are not a schema source (Constitution II). **FND-28 and FND-29 (P1) were closed by human review on 2026-11-21** (S4-2, "A": the PO approved the ERD1 §11 lock protocol). Before that, they blocked the housing schema and code, and AC-S1-F04-001-06, 004-04 and 008-04 were `blocked`.

**What may proceed now:** clarification, `plan.md`, `tasks.md` and `/speckit.analyze`; then the housing changesets after a G6 re-check entry per area in GATE, and code for the `ready` ACs (gates G4–G6 per Constitution VII).

### How the brief's scope maps to the sources

The brief's Scope A and Scope B were written before some BA rounds. Where they differ, the higher-precedence source wins (Constitution §Source Authority), and the difference is recorded here, not hidden.

| ID | Brief says | Source says | Handling |
| --- | --- | --- | --- |
| CF-F04-1 | Building and floor management endpoints are OPEN/PROPOSAL; a labelled reference seed is acceptable for the Sprint 1 demo | DEC Q-08: "Làm luôn API phần này, không seed"; BQ-06a–e, BQ-12, BQ-13, BQ-18 define the rules | **Follow DEC** (a recorded BA decision ranks above the brief). Building management is US-S1-F04-001, basis DECISION, `draft`. No building seed. |
| CF-F04-2 | Edit room-type information, capacity revision and type status (PR-RT-03, 04, 05) are Scope B, "implement only after sprint contract approval" | DEC §7: "Room types (PR-RT-02, 03, 04, 05) — **IN**" | **Sprint 1, like Scope A.** All their ACs are `draft`; nothing is built before `ready`, which is the sprint contract approval the brief asks for. |
| CF-F04-3 | "Floor belonging to Building" | DEC §4.4, BQ-06e, BQ-13: no floor entity; a floor is an integer label from 1 to the building's floor count | Floor ownership means "the label is valid for **this** building's floor count" (AC-S1-F04-006-06). |
| CF-F04-4 | Housing Manager can "view relevant details" | Read grants are S1-F05 (US-S1-F05-002, DEC §4.2) | The [directory addendum](contracts/housing-api.md#directory-reads-dep-f09-1-dep-f09-2-dep-f09-3) defines the list and detail reads. S1-F05 covers history. Mutation responses return the created or changed record. |
| CF-F04-5 | Rent schedule and type reassignment: Scope B, defer until billing and reservation interfaces exist | DEC Q-11: Sprint 2 | Deferred in Sprint 1; **delivered after Sprint 2** as US-S1-F04-009 (approved 2026-12-31). |

### Adversarial check of the housing ERDs (the brief's ERD challenge)

**Diagrams re-inspected on 2026-11-21.**

| ID | File | Structural parse | Visual inspection |
| --- | --- | --- | --- |
| D-04 | `backend/docs/ba/ERD/ERD_room_management.png` (crow's foot) | Not possible: raster with no source | **Done**, full view |
| D-05 | `backend/docs/ba/ERD/erd_dormitory_hust.png` (Chen) | Not possible: raster with no source | **Done**, full view |
| D-14 | ERD1 §5 (Mermaid `erDiagram`) | **Done** (text) | Rendered in an earlier session (AUDIT §2); not re-rendered for this spec |
| D-07, D-08 | Deleted `.drawio` files | Historical parse only | **Not possible** (files deleted; AUDIT §2) |

Raster diagrams have no element IDs, so this spec assigns local IDs. They are cited in §Design Assumptions.

**D-04 elements.**

| ID | Element as drawn |
| --- | --- |
| D04-N1 | BUILDING: `building_id` PK, `building_code` UK, `building_name`, `description` |
| D04-N2 | FLOOR: `floor_id` PK, `building_id` FK, `floor_number` |
| D04-N3 | ROOM: `room_id` PK, `floor_id` FK, `room_number`, **`capacity` int**, **`rent_price` decimal**, `status`, `created_at`, `updated_at` |
| D04-N4 | STUDENT: `student_id` PK |
| D04-N5 | USER_ACCOUNT: `account_id` PK |
| D04-N6 | ROOM_ASSIGNMENT: `assignment_id` PK, `room_id` FK, `student_id` FK, `assigned_at`, `ended_at` (no status) |
| D04-N7 | ROOM_STATUS_HISTORY: `history_id` PK, `room_id` FK, `changed_by` FK, `previous_status`, `new_status`, `reason`, `changed_at` |
| D04-E1 | BUILDING "contains" FLOOR: one to one-or-many |
| D04-E2 | FLOOR "contains" ROOM: one to zero-or-many |
| D04-E3 | STUDENT "receives" ROOM_ASSIGNMENT; D04-E4 ROOM "has" ROOM_ASSIGNMENT: each one to zero-or-many |
| D04-E5 | ROOM "records" ROOM_STATUS_HISTORY; D04-E6 USER_ACCOUNT "changes" ROOM_STATUS_HISTORY: each one to zero-or-many |

**D-05 elements** (title "SƠ ĐỒ THỰC THỂ LIÊN KẾT (ERD) - HỆ THỐNG QUẢN LÝ KÝ TÚC XÁ HUST"; the subtitle says keys are underlined, but they are drawn bold, FND-17).

| ID | Element as drawn |
| --- | --- |
| D05-N1 | BUILDING: `building_id`, `name`, `total_floors` |
| D05-N2 | FLOOR: `floor_id`, `floor_number`. Drawn as an ordinary (strong) entity: single rectangle, no partial key. |
| D05-N3 | ROOM: `room_id`, `room_number`, `status` (no capacity, no rent) |
| D05-N4 | ROOM_TYPE: `room_type_id`, `name`, `description`, `status` |
| D05-N5 | CAPACITY_VERSION: `version_id`, `version_num`, `bed_capacity` |
| D05-N6 | RENT_SCHEDULE: `price_id`, `monthly_rent`, `effective_date` |
| D05-R1 | `has_floor`: BUILDING 1 : FLOOR n (single diamond, not identifying) |
| D05-R2 | `has_room`: FLOOR 1 : ROOM n |
| D05-R3 | `reassign_type`: ROOM n : ROOM_TYPE 1, attributes `effective_date`, `status` |
| D05-R4 | `has_capacity`: ROOM_TYPE 1 : CAPACITY_VERSION n |
| D05-R5 | `has_rent`: ROOM_TYPE 1 : RENT_SCHEDULE n |
| D05-R7 | `assignment`: ROOM n : STUDENT m, attributes `start_date`, `end_date`, `status` |

**D-14** is cited by table name (ERD1 §5): `building`, `room`, `room_type`, `room_type_capacity_version`, `room_type_rent_price`, `room_type_association`, `room_assignment`.

**Diagram notes examined before reporting.** D-04 and D-05 carry no notes beyond D-05's legend subtitle. ERD1's notes are its §7 (constraints), §8 (derived values), §11 (locks) and §12 (application-only invariants); each verdict below reads them. The D-08 notes cell no longer exists; its lesson is FND-36.

**Conceptual notation is not physical schema.** An entity box, a "UK" label or a diamond does not by itself fix a column, an index, a lock or a weak key. Only ERD1 §7 and §11 state physical rules, and they are a draft until C6.

| # | Challenge from the brief | Diagram walk | Counterexample | ERD1 physical mapping | Verdict |
| --- | --- | --- | --- | --- | --- |
| C1 | Weak FLOOR keys scoped to BUILDING | D04-N2 has a surrogate `floor_id` and no unique (`building_id`, `floor_number`), FND-05. D05-N2 is drawn **strong**, and D05-R1 is not identifying, so `floor_number` is not scoped by building in D-05 either (FND-17 notation). A weak FLOOR appeared only in the deleted D-08. Room numbers in D-04 are reachable only through D04-E2, so no building-scoped uniqueness is possible (FND-04). | Two "floor 3" rows in one building; room A101 on floors 1 and 2 of one building both accepted. | No FLOOR table (ERD1 §9). `room.building_id` and the text `floor` checked `^[1-9][0-9]*$`, compared as an integer against that building's `floor_count` under the building lock (§11). Unique (`building_id`, lower(`room_number`)). | **D-04 fails; D-05 ambiguous; ERD1 passes on paper.** The upper-bound check depends on the building lock, so it is **blocked by FND-29**. AC-S1-F04-006-02, 006-03, 006-06, 001-06. |
| C2 | ROOM and ROOM_TYPE not collapsed | D04-N3 carries capacity and rent and there is no type (FND-01, 02). D05-N3 and D05-N4 are separate. | Rooms of one type billed differently (BR-RT-14). | Separate `room` and `room_type`; association table. | **D-04 fails; D-05 and ERD1 pass.** AC-S1-F04-006-08. |
| C3 | Derived capacity and rent never persisted as overrides | D04-N3 `capacity`, `rent_price` are plain columns (FND-01). D05-N3 has neither. | A101's rent edited to 1.2M while its type is 1.0M. | No capacity or rent column on `room`; derived (ERD1 §8). | **D-04 fails; D-05 and ERD1 pass.** AC-S1-F04-006-04, 006-08, 007-03. |
| C4 | TYPE_ASSOCIATION and CAPACITY_VERSION historical identities coherent | D05-R3 is n:1 with one `effective_date`, so a room has one type and no capacity version (FND-15). D05-R4 has versions, but nothing links a room to one. | A101 moves from T1 to T2 next month: the current and pending associations cannot coexist, and last month's capacity is unknowable. | `room_type_association` (`room_id`, `room_type_id`, `capacity_version_id`, `effective_from`), unique (`room_id`, `effective_from`), composite FK (`capacity_version_id`, `room_type_id`), rows never updated. **The schema cannot prove the version was the latest when inserted:** that needs the `room_type` lock and re-read (FND-28). | **D-05 fails (FND-15). ERD1 passes on paper for identity; the "latest version" guarantee is blocked by FND-28.** AC-S1-F04-004-04, 006-01, 009-06. |
| C5 | Initial rent and association dates differ from immutable future changes | D05-N6 `effective_date` and D05-R3 `effective_date` are single attributes with no rule. | An implementer applies "first day of next month" to the initial row; a room created on 15 March has no type, capacity or rent until 1 April (FND-27). | ERD1 §5 comments, §8, §12: initial rows effective on the creation business date; later rows on day 1 of a billing month (Sprint 2). | **ERD1 passes on paper** (FND-27 addressed). AC-S1-F04-002-01, 006-01. |
| C6 | Previously billed future months protected even with gaps | No diagram has a payment obligation linked to type or room history. | Months 3 and 5 are billed, month 4 is not; a change dated month 4 would contradict the month-5 bill (ROOM §2.7). | ERD1 has **no** `payment_obligation` (Sprint 2, ERD v2). | **Not verifiable in Sprint 1.** Kept as `deferred` AC-S1-F04-009-04 and 009-05 with their rules; nothing is claimed. |
| C7 | Role-specific room mutations exclude System Administrator by default | No ERD models permissions. D-01 gives room configuration to Accommodation Staff and has no Housing Manager (FND-19). | A System Administrator without the Housing Manager role creates a room. | Not a schema matter: MATRIX grants every room and type mutation to Housing Manager only; "System Administrator does not automatically inherit housing … privileges". | **Diagram D-01 fails (FND-19); MATRIX governs.** Security ACs in every story. |

**New gaps found by this spec** (recorded in GATE; they are AC-coverage gaps, not diagram findings, so they take no FND number):

- The candidate baseline had security ACs only for buildings, type creation and room status. Room creation, room update, type edit, capacity revision and type status had none. Added: AC-S1-F04-003-03, 004-05, 005-06, 006-07, 007-04.
- No AC proved the **absence** of persisted capacity and rent, only DTO rejection. Added: AC-S1-F04-006-08.
- No AC covered "a room remains Available even when every bed is reserved". Added: AC-S1-F04-008-08.
- No AC covered an unknown status value. Added: AC-S1-F04-008-09.
- Temporal counterexamples for Sprint 2 (gaps in billed months, pending immutability, historical capacity) were folded into two broad deferred ACs. Added as separate `deferred` ACs: AC-S1-F04-009-04 to 009-07.

### Design Assumptions

Each assumption cites the diagram elements it rests on. All are PROPOSAL or DELEGATED unless marked otherwise.

| ID | Assumption | Diagram elements | Source |
| --- | --- | --- | --- |
| DA-1 | The physical model is ERD1 §5 and §7; the PNG ERDs are historical evidence only. | D04-N1–N7, D05-N1–N6, D-14 | Constitution II `[DEC]`; DEC §4.6 |
| DA-2 | There is no FLOOR table. A floor is a canonical integer label `1`…`floor_count` of the room's own building. | D04-N2, D04-E1, D04-E2, D05-N2, D05-R1, D05-R2; `room.floor`, `building.floor_count` | DEC §4.4, BQ-06e, BQ-13 `[DEC]` |
| DA-3 | Room-number uniqueness is per building and case-insensitive. | D04-N3 (no key), D04-E2; `room` unique (`building_id`, lower(`room_number`)) | BR-RM-03 `[BA]`; A-2 confirmed (BQ-22b) |
| DA-4 | Capacity and rent are derived from the room's effective association and its type's effective rent; neither is stored on the room. | D04-N3 `capacity`, `rent_price` (rejected); D05-N3; `room`, `room_type_association`, `room_type_rent_price` | BR-RM-39, BR-RT-09, 11 `[BA]`; BAREADME `[OWNER]` |
| DA-5 | A room's type history is a set of dated associations, each naming the type and one of its capacity versions. | D05-R3 (rejected, FND-15), D05-R4; `room_type_association` composite FK | ROOM §Definitions; BR-RT-19, BR-RM-56 `[BA]` |
| DA-6 | Initial rows (first capacity version, first rent, first association) are effective on the creation business date; scheduled changes are Sprint 2 and start on day 1 of a billing month. | D05-N6 `effective_date`, D05-R3 `effective_date`; ERD1 §5 comments | FND-27, FND-36; BR-RT-06, 07 `[BA]` |
| DA-7 | Every guard that depends on another row (latest version, building status, floor bound, reservations) runs after the ERD1 §11 locks, in the order `building` → `room_type` → `room`, under READ COMMITTED. | Not drawable; D-14 §11 | ARCH §Persistence `[BA]`; FND-28, FND-29 (open) |
| DA-8 | `room_assignment` exists in Sprint 1 only to be **read** (Inactive guard). Sprint 1 has no operation that writes it; tests insert fixture rows directly. | D04-N6 (rejected, FND-03), D05-R7 (rejected, FND-16); `room_assignment` | Constitution IV exception; FND-33 |
| DA-9 | "Blocks Inactive" follows BR-RM-06: an ALLOCATED row blocks only while current or future (`expected_end_date` null or ≥ today); a CHECKED_IN row blocks until checkout is recorded (*interpretation, AC-S1-F04-008-11, confirmed by the BA in S4-9*). The earlier stricter proposal ("any row, whatever its dates") was **rejected** by S4-7 ("B"). | `room_assignment`; ERD1 §8 revision 3.1 | BR-RM-06 `[BA]`; DEC S4-7 `[DEC]`; CHARTER §6.3.3; FND-30 |
| DA-10 | Building deletion is a soft delete through the S1-F01 platform filter, only for a building no room has ever referenced. | D04-N1, D05-N1; `building.is_deleted` | DEC BQ-12, BQ-17, PLAT-1 `[DEC]` |
| DA-11 | A no-op (the record already has the requested value) changes nothing and writes **no** audit row. Rejected operations write a REJECTED audit row only where a rule requires it (BR-RT-10 deactivation with a pending incoming reassignment). | `audit_event` (ERD1 §6) | ROOM §1.3 and §2.5 alternative flows; BR-RM-38, BR-RT-10. **Confirmed** (S4-6). |

## User Scenarios & Testing *(mandatory)*

Personas: **Housing Manager**; **Accommodation Staff**; **System Administrator**; **Finance Staff**; **Maintenance Staff**; **Student**. Every security case names the denied roles explicitly. An account that holds the Housing Manager role **together with** another staff role is allowed, because effective permissions are the union of assigned roles (BR-AUTH-49; Constitution III). All dates use the S1-F01 business calendar (`Asia/Ho_Chi_Minh` by default) and the injectable clock.

**Fixture rule.** Some Sprint 1 guards read data that no Sprint 1 operation can create: `room_assignment` rows and pending (future-dated) `room_type_association` rows. Tests insert such rows directly. A fixture-based test proves the **Sprint 1 guard**, never Sprint 2 behavior (allocation, reassignment), and is labelled as such. Accepted by the PO (S4-3).

### US-S1-F04-001 - Manage buildings (Priority: P1)

A Housing Manager registers and maintains the dormitory buildings that rooms belong to.

**Why this priority**: A room cannot exist without a building (ROOM §1.1 precondition; BR-RM-02). Sources: DEC Q-08, BQ-06a–e, BQ-12, BQ-13, BQ-17, BQ-18, §4.4, PLAT-1; CSV `2,1.08,`.

**Independent Test**: Create, edit, deactivate, reactivate and delete buildings with and without rooms; repeat each as a non-Housing-Manager; race room creation against each building change.

**Acceptance Scenarios**:

##### AC-S1-F04-001-01 (positive · DECISION)

**Given** a Housing Manager, **When** a building is created with a code, an address and a floor count greater than 0, **Then** it is Active and the creation is audited. **When** the code equals a non-deleted building's code ignoring case, or the address is missing, or the floor count is 0 or less, **Then** it is rejected and nothing is created. (DEC Q-08, BQ-06d)

##### AC-S1-F04-001-02 (boundary · DECISION)

**Given** a building with rooms on floors 9 and 10, **When** its floor count is reduced to 9, **Then** it is rejected; **When** reduced to 10, **Then** it is saved and audited. Floors are compared as integers, so `9 < 10` (FND-40). (DEC §4.4)

##### AC-S1-F04-001-03 (positive · DECISION)

**Given** a building, **When** it is deactivated while any of its rooms is not Inactive, **Then** it is rejected; **When** all its rooms are Inactive, **Then** it becomes Inactive. **When** an Inactive building is reactivated, **Then** it becomes Active and its rooms stay Inactive. (DEC BQ-06b, BQ-06c, BQ-18)

##### AC-S1-F04-001-04 (positive · DECISION)

**Given** a building that never had a room, **When** it is deleted, **Then** it is soft-deleted, disappears from every query including load by id, its code can be reused, and it cannot be restored. **Given** a building that has any room, **When** deletion is requested, **Then** it is rejected. (DEC BQ-12, PLAT-1)

##### AC-S1-F04-001-05 (security · DECISION)

**Given** a System Administrator, an Accommodation Staff, a Finance Staff, a Maintenance Staff or a Student account, none holding the Housing Manager role, **When** it creates, edits, deactivates, reactivates or deletes a building, **Then** the response is 403 and nothing changes. (DEC Q-08; MATRIX "System Administrator does not automatically inherit housing or accommodation privileges")

##### AC-S1-F04-001-06 (concurrency · DECISION)

**Given** a room being created in a building, **When** the building is concurrently deleted, deactivated or has its floor count reduced, **Then** no room ends up in a deleted or Inactive building or above the floor count. Proven by a two-thread PostgreSQL test behind a latch for each pair. (ERD1 §11; FND-29)

##### AC-S1-F04-001-07 (boundary · DECISION)

**Given** building creation or edit, **When** the trimmed code has 21 characters or the address 501, **Then** 400 `VALIDATION_FAILED` naming the field, and nothing is stored; 20 and 500 characters are accepted. A code with surrounding spaces is trimmed, so `" b1 "` conflicts with an existing `"B1"`. (ERD1 §10 A-5, confirmed by DEC BQ-22e; APISPEC TD-018) *Added by the `/speckit.analyze` remediation (analysis.md C1); approved 2026-11-21 (08-approval-record A-1).*

##### AC-S1-F04-001-08 (negative · DECISION)

**Given** a building edit, **When** the `version` is stale, **Then** 409 `VERSION_CONFLICT` and nothing changes. **When** a field is omitted, **Then** it stays unchanged. **When** `code`, `address` or `floorCount` is explicitly `null`, **Then** 400 and nothing changes. (DEC D-2; ERD1 §1 optimistic `version`; APISPEC §6 open item on omitted versus explicit null) *Added by the `/speckit.analyze` remediation (analysis.md M1, M2); approved 2026-11-21 (08-approval-record A-1, A-2).*

---

### US-S1-F04-002 - Create a room type (Priority: P1)

A Housing Manager defines an accommodation type that supplies bed capacity and monthly rent to rooms.

**Why this priority**: Rooms derive capacity and rent only from a type (BR-RM-39), so no room can be created before a type exists. Sources: ROOM §2.1 PR-RT-02; BR-RT-02, 05, 07, 10, 11, 19, 21, 25, 26; MATRIX "Create a room type".

**Independent Test**: Create types with valid, duplicate and invalid values as a Housing Manager and as other roles; inspect the type, its versions, its rent history and the audit trail.

**Acceptance Scenarios**:

##### AC-S1-F04-002-01 (positive · BR)

**Given** a Housing Manager, **When** a room type is created with a unique name, a positive integer capacity and a positive integer rent, **Then** it is Active with a system-generated stable id, capacity version 1 and an initial rent effective on the creation business date, and the creation is audited. The capacity version and the rent row are separate records. (BR-RT-02, 05, 07, 10, 11, 19, 21, 26; FND-27)

##### AC-S1-F04-002-02 (negative · BR)

**Given** a type named "Standard" exists, Active **or Inactive**, **When** a type named "standard" is created, **Then** it is rejected. (BR-RT-25)

##### AC-S1-F04-002-03 (boundary · BR)

**Given** a creation request, **When** the capacity or the rent is 0, negative, non-integer (for example 4.5) or missing, or the name is missing, **Then** it is rejected and nothing is created. (BR-RT-02, 11, 26)

##### AC-S1-F04-002-04 (security · DECISION)

**Given** a System Administrator or an Accommodation Staff account (and likewise Finance, Maintenance, Student) without the Housing Manager role, **When** it creates a room type, **Then** the response is 403 and nothing is created. (MATRIX "Create a room type")

##### AC-S1-F04-002-05 (boundary · DECISION)

**Given** room-type creation, **When** the trimmed name has 201 characters, **Then** 400 `VALIDATION_FAILED` and nothing is created; 200 characters are accepted. A name with surrounding spaces is trimmed before the case-insensitive uniqueness check. (ERD1 §10 A-5; DEC BQ-22e; APISPEC TD-018) *Added by the `/speckit.analyze` remediation (analysis.md C1); approved 2026-11-21 (08-approval-record A-1).*

---

### US-S1-F04-003 - Edit room-type information (Priority: P2)

A Housing Manager corrects a type's name or description without touching capacity or billing.

**Why this priority**: Display corrections are needed but no other story depends on them. Sources: ROOM §2.2 PR-RT-03; BR-RT-10, 25, 28, 31; MATRIX "Edit room-type name or description".

**Independent Test**: Edit Active and Inactive types; try to change capacity or rent through this operation; repeat as other roles.

**Acceptance Scenarios**:

##### AC-S1-F04-003-01 (positive · BR)

**Given** an Active or Inactive type, **When** its name or description is edited, **Then** it is saved without a new capacity version or rent change, and the old and new values are audited. (BR-RT-10, 25, 28, 31)

##### AC-S1-F04-003-02 (negative · BR)

**Given** the edit-information operation, **When** the request includes capacity or rent, **Then** it is rejected (not silently ignored) and the user is directed to capacity revision or rent scheduling. (BR-RT-28; FND-42)

##### AC-S1-F04-003-03 (security · DECISION)

**Given** a System Administrator or an Accommodation Staff account (and likewise Finance, Maintenance, Student) without the Housing Manager role, **When** it edits a type's name or description, **Then** the response is 403 and nothing changes. (MATRIX "Edit room-type name or description"; ROOM §2 "Only Housing Managers may perform the following room-type management processes")

##### AC-S1-F04-003-04 (negative · DECISION)

**Given** a room-type edit, **When** the `version` is stale, **Then** 409 `VERSION_CONFLICT`. **When** a field is omitted, **Then** it stays unchanged. **When** `name` is explicitly `null`, **Then** 400. **When** `description` is explicitly `null`, **Then** the description is cleared, because it is optional. (DEC D-2; ERD1 §1; APISPEC §6) *Added by the `/speckit.analyze` remediation (analysis.md M1, M2); approved 2026-11-21 (08-approval-record A-1, A-2).*

---

### US-S1-F04-004 - Revise room-type capacity (Priority: P2)

A Housing Manager creates a new immutable capacity version for a type that no room uses.

**Why this priority**: Needed when a type was defined wrongly before use; versioning keeps history intact. Sources: ROOM §2.3 PR-RT-04; BR-RT-18, 19, 29, 30; MATRIX "Revise room-type capacity when eligible".

**Independent Test**: Revise an unreferenced type, a referenced type and an unchanged value; race a revision against room creation.

**Acceptance Scenarios**:

##### AC-S1-F04-004-01 (positive · BR)

**Given** a type not referenced by any current or pending room association, **When** its capacity is revised to a new positive value, **Then** the next immutable version is created immediately, earlier versions are unchanged, and an Inactive type stays Inactive. (BR-RT-18, 19, 29, 30)

##### AC-S1-F04-004-02 (negative · BR)

**Given** a type referenced by any room, **When** its capacity revision is requested, **Then** it is rejected. (BR-RT-18)

##### AC-S1-F04-004-03 (boundary · BR)

**Given** a type with capacity 4, **When** a revision to 4 is requested, **Then** no new version is created. (BR-RT-18; ROOM §2.3 "Requested capacity unchanged")

##### AC-S1-F04-004-04 (concurrency · BR)

**Given** a type with version 1 and no rooms, **When** a capacity revision and a room creation using the type run concurrently, **Then** either the revision is rejected or the new room uses version 2; never a room on a superseded version. Proven by a two-thread PostgreSQL test behind a latch. (BR-RT-18, 19; ERD1 §11; FND-28)

##### AC-S1-F04-004-05 (security · DECISION)

**Given** a System Administrator or an Accommodation Staff account (and likewise Finance, Maintenance, Student) without the Housing Manager role, **When** it revises a type's capacity, **Then** the response is 403 and no version is created. (MATRIX "Revise room-type capacity when eligible")

---

### US-S1-F04-005 - Deactivate or reactivate a room type (Priority: P2)

A Housing Manager stops or resumes a type's use for new rooms and allocations without deleting history.

**Why this priority**: Controls eligibility of new rooms; existing data must survive. Sources: ROOM §2.5 PR-RT-05; BR-RT-10, 21, 22, 23, 27, 34; MATRIX "Deactivate or reactivate a room type".

**Independent Test**: Deactivate types with rooms and fixture reservations, with a fixture pending incoming association, and with no references; reactivate; repeat as other roles.

**Acceptance Scenarios**:

##### AC-S1-F04-005-01 (positive · BR)

**Given** an Active type used by a room that has an ALLOCATED fixture reservation, **When** the type is deactivated, **Then** the room keeps its association and status, the reservation row is unchanged, and the type can no longer be chosen for a new room. (BR-RT-21, 22, 34) *Fixture rule applies.*

##### AC-S1-F04-005-02 (negative · BR)

**Given** a type that is the target of a pending incoming association (a fixture `room_type_association` row with a future `effective_from`), **When** deactivation is requested, **Then** it is rejected and the rejection is audited, even though the transaction rolls back. (BR-RT-23, 10; FND-39) *Fixture rule applies.*

##### AC-S1-F04-005-03 (positive · BR)

**Given** an Inactive type, **When** it is reactivated, **Then** it becomes Active without a separate approval step. (BR-RT-21)

##### AC-S1-F04-005-04 (boundary · BR)

**Given** a type already in the requested status, **When** the same status is requested, **Then** nothing changes. (BR-RT-21; ROOM §2.5 "Room already in requested type status")

##### AC-S1-F04-005-05 (negative · BR)

**Given** the API, **When** it is inspected, **Then** no operation deletes a room type, even an unused one. (BR-RT-27)

##### AC-S1-F04-005-06 (security · BR)

**Given** a System Administrator or an Accommodation Staff account (and likewise Finance, Maintenance, Student) without the Housing Manager role, **When** it deactivates or reactivates a type, **Then** the response is 403 and nothing changes. (BR-RT-21; MATRIX "Deactivate or reactivate a room type")

---

### US-S1-F04-006 - Create a room (Priority: P1)

A Housing Manager registers a physical room in a building, linked to an Active room type.

**Why this priority**: Rooms are the core of WBS 1.08. Sources: ROOM §1.1 PR-RM-01; BR-RM-02, 03, 38, 39, 47, 52; BR-RT-09, 11, 19, 34; MATRIX "Create a room"; DEC BQ-13.

**Independent Test**: Create rooms with valid data, duplicates in the same and another building, invalid floors, Inactive types and buildings, and capacity or rent in the payload; inspect the stored schema; repeat as other roles.

**Acceptance Scenarios**:

##### AC-S1-F04-006-01 (positive · BR)

**Given** an Active building with floor count 5 and an Active room type, **When** a room is created on floor "3" with a new room number, **Then**:

- the room is Available;
- it is associated with the type's **latest** capacity version, effective on the creation business date;
- its capacity and its rent are resolvable today from that version and from the type's applicable rent;
- the creation is audited.

(BR-RM-02, 03, 38, 39; BR-RT-19; FND-27)

##### AC-S1-F04-006-02 (negative · BR)

**Given** room A101 exists in building B1, **When** A101 is created again in B1, **Then** it is rejected; **When** A101 is created in B2, **Then** it is accepted. (BR-RM-03)

##### AC-S1-F04-006-03 (negative · DECISION)

**Given** room A101 exists in building B1, **When** "a101" is created in B1, **Then** it is rejected (case-insensitive uniqueness). (BR-RM-03; ERD1 A-2, confirmed by DEC BQ-22b)

##### AC-S1-F04-006-04 (negative · BR)

**Given** a room creation or update payload that includes a capacity, bed-count or rent value, **When** it is submitted, **Then** it is rejected with 400 and nothing is stored. (BR-RM-39, 47; BR-RT-09, 11)

##### AC-S1-F04-006-05 (negative · BR)

**Given** an Inactive or nonexistent room type, **When** a room is created with it, **Then** it is rejected. (BR-RM-52; BR-RT-34)

##### AC-S1-F04-006-06 (negative · DECISION)

**Given** building B1 with floor count 3 and building B2 with floor count 10, **When** a room is created in B1 on floor "8" (valid only for B2), "0", "4", "01" or "Hầm", or in an Inactive or deleted building, **Then** it is rejected. (BR-RM-02; DEC BQ-13, §4.4; FND-40)

##### AC-S1-F04-006-07 (security · DECISION)

**Given** a System Administrator or an Accommodation Staff account (and likewise Finance, Maintenance, Student) without the Housing Manager role, **When** it creates a room, **Then** the response is 403 and nothing is created. **Given** an account holding both System Administrator and Housing Manager, **When** it creates a valid room, **Then** it succeeds. (MATRIX "Create a room"; BR-AUTH-49)

##### AC-S1-F04-006-08 (negative · BR)

**Given** the migrated database, **When** the `room` table is inspected, **Then** it has no capacity, bed-count or rent column; **and given** a room of type T, **When** its capacity and rent are read, **Then** they equal T's current capacity version and T's applicable rent. (BR-RM-39; BR-RT-09, 11; FND-01)

##### AC-S1-F04-006-09 (boundary · DECISION)

**Given** room creation, **When** the trimmed room number has 21 characters or the floor text 21, **Then** 400 `VALIDATION_FAILED` and nothing is created; a 20-character room number is accepted. A room number with surrounding spaces is trimmed, so `" a101 "` conflicts with an existing `"A101"` in the same building. (ERD1 §10 A-5; DEC BQ-22e; APISPEC TD-018) *Added by the `/speckit.analyze` remediation (analysis.md C1); approved 2026-11-21 (08-approval-record A-1).*

---

### US-S1-F04-007 - Update room information (Priority: P2)

A Housing Manager corrects a room's number without touching its location, type, capacity, rent or status.

**Why this priority**: Corrections are routine; the immutability rules protect history. Sources: ROOM §1.2 PR-RM-02; BR-RM-03, 35, 38, 39, 42; MATRIX "Update room physical metadata".

**Independent Test**: Change the number to a free and to a used value; try to change building, floor, type, capacity, rent or status through this operation; repeat as other roles.

**Acceptance Scenarios**:

##### AC-S1-F04-007-01 (positive · BR)

**Given** a room, **When** its room number is changed to one unused in its building, **Then** it is saved and the old and new values are audited. (BR-RM-03, 38)

##### AC-S1-F04-007-02 (negative · BR)

**Given** a room, **When** a request changes its building or floor, **Then** the request is rejected (not silently ignored) and nothing changes. (BR-RM-35; FND-42)

##### AC-S1-F04-007-03 (negative · BR)

**Given** a room, **When** a metadata update tries to set capacity, rent, room type or operational status, **Then** it is rejected; type changes are Sprint 2 reassignment and status changes use the status operation. (BR-RM-39, 42; ROOM §1.2 "Editable information")

##### AC-S1-F04-007-04 (security · DECISION)

**Given** a System Administrator or an Accommodation Staff account (and likewise Finance, Maintenance, Student) without the Housing Manager role, **When** it updates a room's information, **Then** the response is 403 and nothing changes. (MATRIX "Update room physical metadata")

##### AC-S1-F04-007-05 (negative · DECISION)

**Given** a room update, **When** the `version` is stale, **Then** 409 `VERSION_CONFLICT` and nothing changes. **When** `roomNumber` is explicitly `null` or longer than 20 characters after trimming, **Then** 400. (DEC D-2; ERD1 §1; ERD1 §10 A-5; APISPEC §6) *Added by the `/speckit.analyze` remediation (analysis.md M1, M2); approved 2026-11-21 (08-approval-record A-1, A-2).*

---

### US-S1-F04-008 - Change room status (Priority: P1)

A Housing Manager moves a room between Available, UnderMaintenance and Inactive without losing residents or history.

**Why this priority**: Operational status gates every later allocation. Sources: ROOM §1.3 PR-RM-03; BR-RM-05, 06, 08, 09, 13, 15, 23, 38, 49, 50, 51; DEC BQ-05 (AR-2), BQ-18; MATRIX "Change room operational status".

**Independent Test**: Drive every transition of the ROOM §1.3 table, with and without fixture reservations, in Active and Inactive buildings; request the current status; send unknown values; repeat as other roles.

**Acceptance Scenarios**:

##### AC-S1-F04-008-01 (positive · BR)

**Given** an Available room with a CHECKED_IN fixture reservation, **When** it is set to UnderMaintenance, **Then** the change is saved and audited and the reservation is unchanged. (BR-RM-08, 09, 38) *Fixture rule applies.*

##### AC-S1-F04-008-02 (negative · BR)

**Given** each of these fixtures:

- an Available room whose only reservation is ALLOCATED starting next semester (future only);
- an UnderMaintenance room with a current CHECKED_IN reservation;

**When** the room is set to Inactive, **Then** it is rejected. **Given** a room, Available or UnderMaintenance, with no current or future ALLOCATED or CHECKED_IN reservation, **When** it is set to Inactive, **Then** it succeeds. The guard follows BR-RM-06 (DA-9), never the dashboard's "reserved today". (BR-RM-06, 49; FND-30; DEC S4-7) *Fixture rule applies.*

##### AC-S1-F04-008-03 (negative · BR)

**Given** an UnderMaintenance or Inactive room, **When** it is set to Available in Sprint 1, **Then** it is rejected, because no maintenance-completion data exists yet. (BR-RM-50, 51; DEC BQ-05, accepted risk AR-2)

##### AC-S1-F04-008-04 (positive · BR)

**Given** an Inactive room in an Active building, **When** it is set to UnderMaintenance, **Then** the change is saved. **Given** an Inactive room in an Inactive building, **When** any transition out of Inactive is requested, **Then** it is rejected and the room stays Inactive. The building check runs under the building lock. (BR-RM-38; DEC BQ-18; ROOM §1.3 "Inactive | UnderMaintenance | Yes | None.")

##### AC-S1-F04-008-05 (boundary · BR)

**Given** a room already in the requested status, **When** the same status is requested, **Then** the user is informed, nothing changes and no audit row is written (DA-11). (BR-RM-38; ROOM §1.3 "Room already has the requested status")

##### AC-S1-F04-008-06 (security · BR)

**Given** a Maintenance Staff, a System Administrator or an Accommodation Staff account (and likewise Finance, Student) without the Housing Manager role, **When** it changes a room's status, **Then** the response is 403 and nothing changes. (BR-RM-23; MATRIX "Change room operational status")

##### AC-S1-F04-008-07 (negative · BR)

**Given** the API, **When** it is inspected, **Then** no operation permanently deletes a room (no `DELETE` on rooms), and an Inactive room and its history stay readable. (BR-RM-13, 15)

##### AC-S1-F04-008-08 (positive · BR)

**Given** an Available room of capacity 2 with two ALLOCATED or CHECKED_IN fixture reservations covering today, **When** its status is read or any Sprint 1 operation runs, **Then** it stays Available; full reservation never changes the operational status. (BR-RM-01, 40; ROOM §1 "Room statuses" Available row; MATRIX "Room status is distinct from occupancy") *Fixture rule applies.*

##### AC-S1-F04-008-09 (negative · TECHNICAL)

**Given** a status change request, **When** the target value is not one of Available, UnderMaintenance or Inactive, **Then** it is rejected with 400 and nothing changes. Basis TECHNICAL: input validation (APISPEC TD-018); no BR covers malformed input. (ROOM §1.3 status list)

##### AC-S1-F04-008-10 (boundary · BR)

**Given** an Available room whose only reservation is an ALLOCATED fixture row with an expected end date before today (a no-show, never checked in), **When** it is set to Inactive, **Then** it succeeds: a reservation that is neither current nor future does not block. (BR-RM-06, 49; DEC S4-7 "B") *Fixture rule applies.*

##### AC-S1-F04-008-11 (boundary · BR)

**Given** a room with a CHECKED_IN fixture row whose expected end date is before today and which was never checked out, **When** the room is set to Inactive, **Then** it is rejected: the student remains a current resident until checkout is recorded. Confirmed by the BA (DEC S4-9). (BR-RM-06, 49; CHARTER §6.3.3 "Checkout must be recorded before the assignment is considered terminated."; DEC S4-7) *Fixture rule applies.*

---

### US-S1-F04-009 - Scheduled rent and room-type changes (Priority: P3)

A Housing Manager schedules one new rent for a type, or one new type for a room, from a later month. A scheduled change is final. Deferred from Sprint 1 until payment obligations and reservations existed; approved for code on 2026-12-31 ("Duyệt, viết spec rồi code luôn đi", Toàn, who has taken the project over). Routes, order of checks and locks: [contracts/scheduled-changes.md](contracts/scheduled-changes.md). Allocation, check-in and checkout (009-03) are delivered by S2-F14. 009-01, 009-02 and 009-05 are built and tested but stay `blocked` in the registry until BR-RT-06, 20, 24, 33 and BR-RM-44, 46, 53 are confirmed: they are still draft in the BA specification.

**Why this priority**: Out of Sprint 1 by decision; needed by billing (AC-S2-F15-004-05). Sources: DEC Q-11, Q-15, BQ-11; ROOM §1.4, §2.4, §2.7.

**Independent Test**: Schedule a change over HTTP, then read the effective history, the room capacity and the generated obligations (ScheduledChangeApiIT, PostedBalanceConsumersIT).

**Acceptance Scenarios**:

##### AC-S1-F04-009-01 (positive · BR)

**Given** an Active type, **When** a rent change is scheduled, **Then** PR-RT-01 applies: one immutable pending change, effective after the latest billed month, generated obligations untouched. (BR-RT-01, 03, 04, 06, 14, 15, 16, 17, 20, 24, 32, 33)

##### AC-S1-F04-009-02 (positive · BR)

**Given** a room, **When** a reassignment to another type is scheduled, **Then** PR-RM-05 applies: one immutable pending reassignment, capacity validated for all overlapping reservations, billing protected. (BR-RM-42–47, 53–56)

##### AC-S1-F04-009-03 (deferred)

**Given** an approved application, **When** a student is allocated, checked in or checked out, **Then** capacity over overlapping periods, room and type eligibility (including "UnderMaintenance accepts no new allocation") and the per-student non-overlap rule apply. *Deferred:* Sprint 2 (DEC Q-15, BQ-11). (BR-RM-01, 05, 40, 52)

##### AC-S1-F04-009-04 (temporal · BR)

**Given** type T with generated obligations for months 3 and 5 but not month 4, **When** a rent change is requested in month 2, **Then** it takes effect on day 1 of month 6, never month 3 or 4, and the paid and unpaid month-3 and month-5 obligations are unchanged. (BR-RT-03, 15, 16, 32; ROOM §2.7 "A gap in generated months cannot be used to make the change earlier than a later already-billed month.")

##### AC-S1-F04-009-05 (temporal · BR)

**Given** room R with generated obligations for months 3 and 5 but not month 4, **When** a reassignment to another type is requested in month 2, **Then** it takes effect on day 1 of month 6, even if both types have equal rents. (BR-RM-44, 45, 46, 55)

##### AC-S1-F04-009-06 (temporal · BR)

**Given** room R associated with type T version 1 until a reassignment took effect, **When** R's capacity at a date before the reassignment is computed, **Then** the historical version is used and the earlier association is unchanged. (BR-RM-56; BR-RT-19)

##### AC-S1-F04-009-07 (negative · BR)

**Given** a pending rent change for type T (or a pending reassignment for room R), **When** a second change for T (or R) is submitted, including one equal to the current value, **Then** it is rejected; the pending schedule cannot be edited, replaced or cancelled. (BR-RT-17; BR-RM-54; BAREADME §Approved reconciliation example)

---

### Edge Cases

- A building's floor count reduced to exactly the highest used floor (allowed) versus one below it (rejected); text comparison would get `"9" > "10"` wrong (AC-S1-F04-001-02).
- A room number that differs only in case in the same building (rejected) and in another building (accepted) (AC-S1-F04-006-02, 006-03).
- A floor valid for another building but not for the room's own building (AC-S1-F04-006-06).
- A type deactivated while rooms and reservations use it: nothing existing changes (AC-S1-F04-005-01).
- A room whose only reservation is in the future cannot become Inactive (AC-S1-F04-008-02); one whose only reservation is a past no-show can (AC-S1-F04-008-10).
- An Inactive room in an Inactive building cannot leave Inactive (AC-S1-F04-008-04).
- A fully reserved room stays Available (AC-S1-F04-008-08).
- Repeating the current status or the current type status is a no-op (AC-S1-F04-005-04, 008-05).
- Every concurrent pair in ERD1 §11 "Proof obligations" for housing: capacity revision with room creation; building edit, deactivate or delete with room creation; building deactivate with room status change (AC-S1-F04-004-04, 001-06, 008-04).
- A deleted building's code reused by a new building; the old building is not restorable (AC-S1-F04-001-04).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Only an account holding the Housing Manager role MAY create, edit, deactivate, reactivate or soft-delete a building, or create or change a room type or a room. Every other role, including System Administrator and Accommodation Staff, is refused with 403. Effective permissions are the union of the account's roles. (AC-S1-F04-001-05, 002-04, 003-03, 004-05, 005-06, 006-07, 007-04, 008-06)
- **FR-002**: A building MUST have a code unique case-insensitively among non-deleted buildings, a required address and a positive floor count, and follows the activation, deactivation and soft-delete rules of DEC §4.4. (AC-S1-F04-001-01 to 001-04)
- **FR-003**: A room type MUST be created Active with a stable generated id, capacity version 1 and an initial rent effective on the creation business date; its name is unique case-insensitively across Active and Inactive types; capacity and rent are positive integers. (AC-S1-F04-002-01 to 002-03)
- **FR-004**: Editing a type's name or description MUST NOT create a capacity version or change rent history. (AC-S1-F04-003-01, 003-02)
- **FR-005**: A capacity revision MUST create the next immutable version only when no current or pending association references the type, and MUST NOT change any earlier version. (AC-S1-F04-004-01 to 004-04)
- **FR-006**: Type deactivation MUST preserve existing associations and reservations, block the type for new rooms, and be refused (and audited) while a pending incoming association targets the type. No room type is ever deleted. (AC-S1-F04-005-01 to 005-05)
- **FR-007**: A room MUST be created Available in an Active, non-deleted building, on a floor from 1 to that building's floor count, with a room number unique case-insensitively within the building, associated with an Active type's latest capacity version from the creation business date. (AC-S1-F04-006-01 to 006-03, 006-05, 006-06)
- **FR-008**: The system MUST NOT store or accept a room-level capacity, bed count or rent. (AC-S1-F04-006-04, 006-08, 007-03)
- **FR-009**: A room's building and floor MUST never change; a request that tries is rejected, not ignored. Metadata update MUST NOT change type, capacity, rent or status. (AC-S1-F04-007-01 to 007-03)
- **FR-010**: Room status changes MUST follow ROOM §1.3, with these Sprint 1 rules: Inactive is refused while a current or future ALLOCATED reservation or a not-checked-out CHECKED_IN row exists (BR-RM-06; DA-9); Available is refused from UnderMaintenance and Inactive (AR-2); leaving Inactive requires an Active building; a repeated status is a no-op; full reservation never changes status. (AC-S1-F04-008-01 to 008-05, 008-08, 008-09)
- **FR-011**: No room is ever permanently deleted, and an Inactive room's history stays readable. (AC-S1-F04-008-07)
- **FR-012**: Every successful mutation of a building, room type or room MUST be audited with actor, time, and old and new values (and effective date where relevant). The rejected type deactivation of FR-006 MUST be audited as REJECTED. No-ops write nothing (DA-11). (BR-RM-38, BR-RT-10)
- **FR-013**: Every guard that depends on another row MUST run after the ERD1 §11 locks and be proven by a real concurrent PostgreSQL test. (AC-S1-F04-001-06, 004-04, 008-04)
- **FR-014**: Rent schedules, type reassignment, allocation, check-in and checkout MUST NOT be built in Sprint 1. The first two are built after Sprint 2 (US-S1-F04-009), the others by S2-F14.

### Key Entities

- **Building**: code, address, floor count, Active or Inactive, soft-delete marker. Owns rooms. No floor entity.
- **Room**: building, floor label, room number, operational status (Available, UnderMaintenance, Inactive). No capacity or rent.
- **Room type**: stable id, name, description, Active or Inactive.
- **Capacity version**: a type's numbered, immutable bed capacity.
- **Rent price**: a type's effective-dated monthly rent; history separate from capacity versions.
- **Room-type association**: a room's dated link to a type and one of its capacity versions; the history of what the room was.
- **Room assignment** (read-only in Sprint 1): a student's reservation of capacity in a room, with status and period.
- **Audit record** (from S1-F01): who changed what, when, from which value to which.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In acceptance tests, 100% of attempts by roles other than Housing Manager to change buildings, room types or rooms are refused and leave no change.
- **SC-002**: 100% of duplicate room numbers within one building are refused, and 100% of the same numbers in another building are accepted.
- **SC-003**: No stored room carries its own capacity or rent: for every test room, the displayed capacity and rent equal its type's current values.
- **SC-004**: No room with a current or future reservation can be made Inactive in any test case, including future-only and UnderMaintenance cases.
- **SC-005**: Every successful housing change produces exactly one audit record naming the actor, the old value and the new value.
- **SC-006**: Under every concurrent pair listed in the edge cases, repeated runs never produce a room on a superseded capacity version, in a deleted or Inactive building, or above its building's floor count.
- **SC-007**: A Housing Manager can set up a building, a room type and a room from nothing in three operations, each completing without staff assistance.
- **SC-008**: Zero Sprint 2 ACs are reported as passed in Sprint 1.

## Assumptions

- DA-1 to DA-11 above.
- The [housing contract](contracts/housing-api.md) covers directory lists and details. The [S1-F05 contract](../005-occupancy-read-access/contracts/occupancy-api.yaml) covers rent and capacity history.
- The S1-F01 platform (audit, soft-delete filter, business calendar, HTTP envelope and error codes) is available; S1-F02 provides authentication and roles. Until S1-F02 is implemented, tests use test-time principals.
- Route names, DTO field names and error codes are agreed with the frontend at plan time (Constitution VI); none is fixed here.
- Rent values are whole VND; capacity is a whole number of beds.

## Approval checklist (human decisions needed before any AC becomes `ready`)

**Answered 2026-11-21** by the PO (`06-approval-record-s1-f04.md`; DEC §2.9): items 1–6 and 8 "A" or approved; **item 7 "B"** (follow BR-RM-06, the stricter guard is rejected). The answers are numbered S4-1 to S4-8 there, in the order of the exported questions, which follows the table below. AC-S1-F04-008-11 confirmed by the BA (S4-9).

| # | Decision | Affects |
| --- | --- | --- |
| 1 | Accept this spec's wording for the 40 published ACs (sharpened, IDs unchanged) and the 12 new ACs (003-03, 004-05, 005-06, 006-07, 006-08, 007-04, 008-08, 008-09, 009-04 to 009-07) | All |
| 2 | **C6:** human review of FND-28 and FND-29 (ERD1 §11 lock protocol for capacity revision and building races) | Unblocks AC-S1-F04-001-06, 004-04, 008-04 and the whole housing schema |
| 3 | Accept the fixture rule: directly inserted `room_assignment` and pending association rows prove the Sprint 1 guards only | AC-S1-F04-005-01, 005-02, 008-01, 008-02, 008-08 |
| 4 | Accept CF-F04-1: buildings are managed through operations (DEC Q-08), not seeded | US-S1-F04-001 |
| 5 | Accept CF-F04-2: PR-RT-03, 04, 05 are Sprint 1 (DEC §7) | US-S1-F04-003, 004, 005 |
| 6 | Accept DA-11: no audit row for a no-op; REJECTED audit only where a rule requires it | FR-012; AC-S1-F04-005-04, 008-05 |
| 7 | Accept DA-9: the Inactive guard is stricter than BR-RM-06 (no-show ALLOCATED rows block until Sprint 2) | AC-S1-F04-008-02 |
| 8 | Set each AC to be built to `ready` with an `approval_ref` (Constitution IX; gate G4) | All Sprint 1 ACs |
| 9 | **Answered** "A. Duyệt cả 6" (`08-approval-record-s1-f04-analyze.md` A-1, relayed 2026-11-21; no name or date given, recorded against PO / BA). Approve the six ACs added by the analysis remediation (lengths and trimming; stale `version`; omitted versus explicit `null` in edits) | AC-S1-F04-001-07, 001-08, 002-05, 003-04, 006-09, 007-05 |

## Source-to-test traceability

**Where the links live.** The machine-readable links are in `docs/traceability/registry.json`: each AC there carries its story, BR IDs, source locators, design findings and status, and `DESIGN-S1-001` (ERD1) links every AC below. Run `trace.py impact --ac <id>` or `--br <id>` for the reverse view. **Code, test and changeset links are not registered yet**, because the files do not exist and the contract forbids links to missing files. The planned IDs below become registry `test_links`, `db_links` and `code_links` in the same PR as the code (contract §5 step 7).

**Planned names** follow [data-model.md §1](data-model.md) (four changesets; renamed after analysis finding M3).

| AC | BR / basis | Source locator | Planned test (TC) and kind | Planned DB changeset |
| --- | --- | --- | --- | --- |
| AC-S1-F04-001-01 | DECISION | DEC `\| Q-08 \|`, `\| BQ-06d \|` | TC-S1-F04-001-01 HTTP + IT | `housing-001-building` (partial unique index on lower(`code`) where not deleted) |
| AC-S1-F04-001-02 | DECISION | DEC §4.4 | TC-S1-F04-001-02 IT | — |
| AC-S1-F04-001-03 | DECISION | DEC `\| BQ-06b \|`, `\| BQ-06c \|`, `\| BQ-18 \|` | TC-S1-F04-001-03 IT | — |
| AC-S1-F04-001-04 | DECISION | DEC `\| BQ-12 \|`, `\| PLAT-1 \|` | TC-S1-F04-001-04 IT (platform filter, load by id) | `housing-001-building` |
| AC-S1-F04-001-05 | DECISION | DEC `\| Q-08 \|`; MATRIX | TC-S1-F04-001-05 HTTP security, one case per role | — |
| AC-S1-F04-001-06 | DECISION (blocked FND-29) | ERD1 §11 | TC-S1-F04-001-06 concurrency IT, 3 pairs | — |
| AC-S1-F04-001-07 | DECISION | ERD1 §10 A-5; DEC `\| BQ-22e \|` | TC-S1-F04-001-07 HTTP 400 boundary | `housing-001-building` |
| AC-S1-F04-001-08 | DECISION | DEC `\| D-2 \|`; ERD1 §1 | TC-S1-F04-001-08 IT | — |
| AC-S1-F04-002-01 | BR-RT-02, 05, 07, 10, 11, 19, 21, 26 | ROOM §2.1, §2.6 | TC-S1-F04-002-01 unit + IT + audit assertion | `housing-002-room-type` (three tables) |
| AC-S1-F04-002-02 | BR-RT-25 | ROOM `\| BR-RT-25 \|` | TC-S1-F04-002-02 IT (DB index also refuses a direct insert) | `housing-002-room-type` |
| AC-S1-F04-002-03 | BR-RT-02, 11, 26 | ROOM §2.6 | TC-S1-F04-002-03 HTTP 400 + DB CHECK | `housing-002-room-type` |
| AC-S1-F04-002-04 | DECISION | MATRIX `\| Create a room type \|` | TC-S1-F04-002-04 HTTP security | — |
| AC-S1-F04-002-05 | DECISION | ERD1 §10 A-5 | TC-S1-F04-002-05 HTTP 400 boundary | `housing-002-room-type` |
| AC-S1-F04-003-01 | BR-RT-10, 25, 28, 31 | ROOM §2.2 | TC-S1-F04-003-01 IT + audit | — |
| AC-S1-F04-003-02 | BR-RT-28 | ROOM §2.2 alternative flows | TC-S1-F04-003-02 HTTP 400 | — |
| AC-S1-F04-003-03 | DECISION | MATRIX `\| Edit room-type name or description \|` | TC-S1-F04-003-03 HTTP security | — |
| AC-S1-F04-003-04 | DECISION | DEC `\| D-2 \|`; ERD1 §1 | TC-S1-F04-003-04 IT | — |
| AC-S1-F04-004-01 | BR-RT-18, 19, 29, 30 | ROOM §2.3 | TC-S1-F04-004-01 IT | `housing-002-room-type` (unique type + version number) |
| AC-S1-F04-004-02 | BR-RT-18 | ROOM `\| BR-RT-18 \|` | TC-S1-F04-004-02 IT | — |
| AC-S1-F04-004-03 | BR-RT-18 | ROOM §2.3 "Requested capacity unchanged" | TC-S1-F04-004-03 unit | — |
| AC-S1-F04-004-04 | BR-RT-18, 19 (blocked FND-28) | ERD1 §11 | TC-S1-F04-004-04 concurrency IT | — |
| AC-S1-F04-004-05 | DECISION | MATRIX `\| Revise room-type capacity when eligible \|` | TC-S1-F04-004-05 HTTP security | — |
| AC-S1-F04-005-01 | BR-RT-21, 22, 34 | ROOM §2.5 | TC-S1-F04-005-01 IT (fixture) | — |
| AC-S1-F04-005-02 | BR-RT-23, 10 | ROOM §2.5 | TC-S1-F04-005-02 IT (fixture; REJECTED audit after rollback) | `housing-003-room` |
| AC-S1-F04-005-03 | BR-RT-21 | ROOM `\| BR-RT-21 \|` | TC-S1-F04-005-03 IT | — |
| AC-S1-F04-005-04 | BR-RT-21 | ROOM §2.5 alternative flows | TC-S1-F04-005-04 unit | — |
| AC-S1-F04-005-05 | BR-RT-27 | ROOM `\| BR-RT-27 \|` | TC-S1-F04-005-05 API inventory test (no DELETE route) | — |
| AC-S1-F04-005-06 | BR-RT-21 | MATRIX `\| Deactivate or reactivate a room type \|` | TC-S1-F04-005-06 HTTP security | — |
| AC-S1-F04-006-01 | BR-RM-02, 03, 38, 39; BR-RT-19 | ROOM §1.1 | TC-S1-F04-006-01 IT + audit | `housing-003-room` |
| AC-S1-F04-006-02 | BR-RM-03 | ROOM `\| BR-RM-03 \|` | TC-S1-F04-006-02 IT, two buildings | `housing-003-room` (unique `building_id`, lower(`room_number`)) |
| AC-S1-F04-006-03 | BR-RM-03; DECISION | ERD1 §10 A-2; DEC `\| BQ-22b \|` | TC-S1-F04-006-03 IT | `housing-003-room` |
| AC-S1-F04-006-04 | BR-RM-39, 47; BR-RT-09, 11 | ROOM `\| BR-RM-39 \|` | TC-S1-F04-006-04 HTTP 400 (unknown-field rejection) | — |
| AC-S1-F04-006-05 | BR-RM-52; BR-RT-34 | ROOM §1.1 | TC-S1-F04-006-05 IT | — |
| AC-S1-F04-006-06 | BR-RM-02; DECISION | DEC `\| BQ-13 \|` | TC-S1-F04-006-06 IT (floor CHECK + bound) | `housing-003-room` (CHECK `^[1-9][0-9]*$`) |
| AC-S1-F04-006-07 | DECISION | MATRIX `\| Create a room \|` | TC-S1-F04-006-07 HTTP security incl. multi-role | — |
| AC-S1-F04-006-08 | BR-RM-39; BR-RT-09, 11 | ROOM `\| BR-RM-39 \|` | TC-S1-F04-006-08 schema IT (information_schema) + derived-value IT | `housing-003-room` |
| AC-S1-F04-006-09 | DECISION | ERD1 §10 A-5 | TC-S1-F04-006-09 HTTP 400 boundary | `housing-003-room` |
| AC-S1-F04-007-01 | BR-RM-03, 38 | ROOM §1.2 | TC-S1-F04-007-01 IT + audit | — |
| AC-S1-F04-007-02 | BR-RM-35 | ROOM §1.2 alternative flows | TC-S1-F04-007-02 HTTP 400 | — |
| AC-S1-F04-007-03 | BR-RM-39, 42 | ROOM §1.2 "Editable information" | TC-S1-F04-007-03 HTTP 400 | — |
| AC-S1-F04-007-04 | DECISION | MATRIX `\| Update room physical metadata \|` | TC-S1-F04-007-04 HTTP security | — |
| AC-S1-F04-007-05 | DECISION | DEC `\| D-2 \|`; ERD1 §1 | TC-S1-F04-007-05 IT | — |
| AC-S1-F04-008-01 | BR-RM-08, 09, 38 | ROOM §1.3 | TC-S1-F04-008-01 IT (fixture) | `accommodation-001-room-assignment` |
| AC-S1-F04-008-02 | BR-RM-06, 49 | ROOM §1.3; ERD1 §8 | TC-S1-F04-008-02 IT (fixture, future-only and UnderMaintenance cases) | `accommodation-001-room-assignment` |
| AC-S1-F04-008-03 | BR-RM-50, 51 | DEC `\| BQ-05 \|` | TC-S1-F04-008-03 unit | — |
| AC-S1-F04-008-04 | BR-RM-38 (blocked FND-29) | ROOM §1.3; DEC `\| BQ-18 \|` | TC-S1-F04-008-04 IT + concurrency IT | — |
| AC-S1-F04-008-05 | BR-RM-38 | ROOM §1.3 alternative flows | TC-S1-F04-008-05 unit + audit-absence IT | — |
| AC-S1-F04-008-06 | BR-RM-23 | ROOM `\| BR-RM-23 \|` | TC-S1-F04-008-06 HTTP security | — |
| AC-S1-F04-008-07 | BR-RM-13, 15 | ROOM §1.3 | TC-S1-F04-008-07 API inventory test | — |
| AC-S1-F04-008-08 | BR-RM-01, 40 | ROOM §1 "Room statuses"; MATRIX | TC-S1-F04-008-08 IT (fixture) | — |
| AC-S1-F04-008-09 | TECHNICAL | APISPEC TD-018 | TC-S1-F04-008-09 HTTP 400 | — |
| AC-S1-F04-008-10 | BR-RM-06, 49 | ROOM `\| BR-RM-06 \|`; DEC `\| S4-7 \|` | TC-S1-F04-008-10 IT (past no-show fixture) | — |
| AC-S1-F04-008-11 | BR-RM-06, 49 | CHARTER §6.3.3; DEC `\| S4-7 \|` | TC-S1-F04-008-11 IT (overstay fixture) | — |
| AC-S1-F04-009-01 to 009-07 | see each AC | ROOM §1.4, §2.4, §2.7 | None in Sprint 1; `ScheduledChangeApiIT` after Sprint 2 (009-03: S2-F14) | contracts/scheduled-changes.md |
