# S2-F05 design review and proposed design gate

**Feature** S2-F05, WBS 2.05 (owner D) · **Spec** [spec.md](spec.md) revision 2 · **Date** 2026-12-02 · **Status** PROPOSAL by an AI reviewer. Nothing here is a human approval or a gate verdict until an authorized reviewer records one (constitution §II, condition C6).

## 1 Baseline

| Item | Value |
| --- | --- |
| Repository state | `origin/main` at `add93b2`, whose tree equals PR #42 head `e5671a5`; backend CI on that head succeeded on 2026-11-28, including `validate --strict` and `evidence --strict` |
| Strict trace checks today | `validate --strict` PASS; `check-lock` PASS. Sprint 2 sources are neither registered nor locked |
| Existing 2.05-related code | `room_assignment` (Sprint 1, read only, changeset `accommodation-001-room-assignment`); `RoomReservationProbeAdapter` (Inactive guard, S1-F04 implemented); `Operation.ROOM_ALLOCATE`, `CHECK_IN_RECORD`, `CHECK_OUT_RECORD` granted to Accommodation Staff but unused; `student.contract.CurrentRoomProvider` SPI with no implementation; occupancy reads only the synthetic `occupancy_demo` schema |
| Absent | Any 2.05 write path or endpoint; the 2.04 application module; billing; production building scope; any outbox or event mechanism; ERD v2 (WBS 2.02) |

## 2 Diagrams inspected

| Diagram | How | Result |
| --- | --- | --- |
| `backend/docs/ba/ERD/erd_dormitory_hust.png` (D-05 family) | Visual only; no structural source exists | Chen m:n `assignment` with start/end/status only; `STUDENT.gender`; `ACCOUNT.sso_identity`. Historical (FND-15 to 17) |
| `backend/docs/ba/ERD/ERD_room_management.png` (D-04) | Visual only | `ROOM.capacity`, `ROOM.rent_price`; `ROOM_ASSIGNMENT` without status. Historical (FND-01 to 03) |
| `backend/docs/ba/Diagram/system architecture diagram.png` | Visual only | Modules connect only to the database; no inter-module flow, no mail or notification component; HUST SSO, superseded by BQ-25 |
| `backend/docs/design/erd-v1.md` §3, §5 | Mermaid parsed | Basis for the findings below |
| `backend/docs/ba/software-architecture-overview.md` | Mermaid parsed | Only sequence diagram is Google sign-in; no allocation sequence exists |
| `ERD_account_management.png`, `system context diagram.png` | Not inspected in detail | Outside the 2.05 area |

No draw.io or XML source exists for any PNG. Historical diagrams are not used as authority. `STUDENT.gender` does not imply a matching restriction (RES-Q05).

## 3 Findings

Severity P0 to P3 as in `backend/docs/reviews/sprint1/01-diagram-audit.md`. Class: CONFIRMED CONTRADICTION, HIGH-RISK DESIGN GAP, OPEN (needs a human decision), INFO.

### DR-01 · P1 · CONFIRMED CONTRADICTION · ERD v1 §11.2 applies allocation preconditions to check-in and checkout

- **Locator:** `backend/docs/design/erd-v1.md` `### 11.2 Sprint 2 operations`, row "Allocation, check-in, checkout": checks "the room is Available and its current type Active" for all three.
- **Competing source:** Room v0.4 `| BR-RM-52 |` (existing allocations stay valid after type deactivation); RES `**Check-in**` step 1 and scenario "The type becomes Inactive after a valid allocation…"; RES `**Checkout and financial clearance**` (no room-status precondition).
- **Counterexample:** (a) Type T is deactivated after an allocation; the student arrives; the ERD rule refuses check-in, the BA requires it. (b) A room becomes UnderMaintenance while a resident is CheckedIn; the resident leaves; the ERD rule refuses checkout, so capacity is never released and billing keeps counting nights.
- **Fix:** ERD v2 states preconditions per command: allocation = Available room, Active effective type, capacity; check-in = Available room, valid Allocated interval, no Pending request; checkout = no room-status condition.
- **Test:** integration tests for (a) and (b).
- **Affects:** AC-S2-F05-002-04, 006-01.

### DR-02 · P1 · HIGH-RISK DESIGN GAP · Per-student non-overlap (BQ-11) is not serialized

- **Locator:** ERD v1 `### 11.2 Sprint 2 operations` locks only `room`; `software-architecture-overview.md` §7 names the room row as the only synchronization point; ERD v1 `## 7 Constraints the diagrams cannot show` plans a `btree_gist` exclusion on date periods.
- **Competing source:** `01-ba-decisions.md` `| BQ-11 |`; charter §6.3.2.
- **Counterexample:** Student S is being moved R1 → R2 (locks R1, R2). Concurrently staff allocates S's overlapping next-intake application to R3 (locks R3). Neither transaction sees the other's row; both commit; S holds two overlapping reservations. The planned date-based exclusion constraint would also reject every same-day transfer (DR-03).
- **Fix:** an exclusion constraint over a half-open `tstzrange` of the effective interval (extension creation needs lead coordination in the migration master), or a per-student lock placed in the global lock order.
- **Test:** concurrent PostgreSQL test with two latched threads.
- **Affects:** 001-09, 003-02, 003-05.

### DR-03 · P1 · CONFIRMED CONTRADICTION · Assignment periods are dates; residency events are instants

- **Locator:** `backend/src/main/resources/db/changelog/accommodation/001-room-assignment.xml` (`start_date date`); ERD v1 `## 1 Conventions` ("assignment periods … are `date`").
- **Competing source:** RES `**Transfer**` ("at the same effective instant"); RES scenario "A student leaves at 09:00…"; `BIL-Q02` night attribution; the occupancy read model already uses `stay.starts_at timestamptz` (`backend/dev/occupancy/fixture.sql`).
- **Counterexample:** R2 has capacity 1. X checks out of R2 at 10:00 on day D; Y transfers into R2 at 14:00 on D. Y's new row has `start_date = D`, so it counts from 00:00 and overlaps X until 10:00; the transfer is falsely refused. A date-based BQ-11 constraint rejects Y's own R1/R2 pair on day D.
- **Fix:** add an effective start instant through a new changeset (applied changesets are never edited); use half-open intervals everywhere; keep `start_date` for application-derived stays.
- **Test:** the scenario above plus the 09:00/11:00 scenario.
- **Affects:** 001-07, 001-09, 003-01, 006-01; contracts C-09 and the occupancy source.

### DR-04 · P1 · OPEN (BA) · Reservation horizon of a CheckedIn assignment

- **Locator:** RES `### 1.4 Assignment states and dates` ("counts … until actual checkout or transfer. Expected end alone cannot establish departure"); `01-ba-decisions.md` `| S4-9 |`.
- **Competing source:** RES `### 2.3 Record check-in or a transfer`, last paragraph: "If an overstay conflicts with a future reservation, flag the affected room", which presupposes that a future reservation after a resident's expected end can be accepted.
- **Counterexample:** R has capacity 1; X is CheckedIn with expected end 30 June. On 1 May staff allocates Y from 1 July. Reading A (until actual checkout) refuses Y, and also refuses X's own next-intake allocation under BQ-11. Reading B (through the expected end for future intervals, flag on overstay) accepts Y.
- **Fix:** BA decision (OPEN-10), then one shared definition used by allocation, the per-student check, the Inactive guard and occupancy.
- **Affects:** 001-11, 007-03, 009-05.

### DR-05 · P2 · CONFIRMED CONTRADICTION · "Reserved today" drops overstaying residents

- **Locator:** ERD v1 `## 8 Derived values`, "Reserved today": `expected_end_date` null or `≥ today`; cited by the javadoc of `student.contract.CurrentRoomProvider`.
- **Competing source:** `| S4-9 |`; RES `### 1.4 Assignment states and dates`; S1-F05 FR-002.
- **Counterexample:** X is CheckedIn, expected end 30 June, today 2 July, no checkout. The Inactive guard treats X as present; a provider following §8 reports X as having no room, and the home shows UNASSIGNED.
- **Fix:** ERD v2 replaces the §8 definition with RES §1.4; A updates the javadoc.
- **Affects:** 008-03; AC-S1-F03-006-01 wording.

### DR-06 · P2 · CONFIRMED CONTRADICTION · Enabling the current-room provider breaks an agreed contract

- **Locator:** `specs/003-student-accounts/contracts/student-api.yaml` `StudentHome.room.state` enum `[UNASSIGNED]` ("only value in Sprint 1"); `backend/src/main/java/vn/edu/hust/dmhust/modules/student/application/home/ReadHomeHandler.java` returns `"ASSIGNED"` as soon as any `CurrentRoomProvider` bean exists; the frontend type is the literal `'UNASSIGNED'`.
- **Counterexample:** D registers the provider; a student with an assignment receives `ASSIGNED`, outside the published enum. No crash (an attempt to disprove the finding succeeded only that far), but a contract violation.
- **Fix:** A extends the contract with a reviewed change and a frontend handoff (OPEN-11); D enables the bean only afterwards.
- **Affects:** 008-03.

### DR-07 · P1 · HIGH-RISK DESIGN GAP · No housing contract to lock rooms and read room facts

- **Locator:** `backend/docs/architecture.md` `## Persistence and concurrency` and ERD v1 §11.2 make housing's `room` row the synchronization point; `housing.contract` publishes only `RoomReservationProbe`, called by housing into accommodation.
- **Competing source:** constitution §IV: a module reaches another only through its published contract.
- **Counterexample:** D reads room status without the lock while a Housing Manager sets UnderMaintenance (PR-RM-03 locks `building` then `room`); the allocation commits into a room that has just closed.
- **Fix:** housing publishes `RoomCapacityLock`: lock the given rooms FOR UPDATE in ascending id order inside the caller's transaction and return status, building, and effective type, type status and capacity version per interval.
- **Affects:** every capacity-affecting write (001-01, 001-06 to 001-08, 002-01, 002-04, 003-02, 003-05). Housing has no owner in the A to D split.

### DR-08 · P1 · OPEN · ERD v2 (WBS 2.02) does not exist

- **Locator:** ERD v1 `## 9 Deliberately not in ERD v1` defers APPLICATION and other Sprint 2 entities to ERD v2; the sprint plan row `2,2.02,` assigns it to Architecture.
- **Impact:** application link, cancellation request, skip record, correction, clearance and outcome record have no reviewed model; G6 cannot pass.
- **Affects:** all schema; 001-01.

### DR-09 · P2 · OPEN · No lock order across modules

- **Locator:** ERD v1 `## 11 Concurrency and transaction protocol` orders identity and housing only.
- **Need:** allocation locks B's application row (C-02), housing rooms and a per-student key. Proposed order: application → building → room_type → rooms (ascending id) → student key. No concrete deadlock found today; the order must be fixed before C-02 exists.
- **Affects:** 003-05; contract C-02.

### DR-10 · P2 · OPEN (possible intentional abstraction) · Recorded time and correction history

- **Locator:** `room_assignment` has one timestamp per event (`checked_in_at`, `checked_out_at`, `cancelled_at`) and no correction history.
- **Competing source:** RES `### 1.4 Assignment states and dates` ("retain the time the event was recorded"); RES-Q02 (original and corrected values); `BIL-Q05` (historical reports use events posted by the reference time).
- **Options:** rely on `audit_event` (`occurred_at`, old and new values), or add a D-owned event/correction table that billing can query through C-09. Reading audit JSON as a financial source is fragile.
- **Affects:** 002-01, 007-01, 009-03.

### DR-11 · P3 · HIGH-RISK DESIGN GAP · One allocation per application versus transfer rows

- `UNIQUE (application_id)` expresses "one application, one allocation" (a cancelled allocation never returns to the queue). A transfer-created row carrying the same application id would break it.
- **Fix:** only the origin row carries `application_id`; transfers link through the previous-assignment reference.
- **Affects:** 001-05, 003-01.

### DR-12 · P2 · HIGH-RISK DESIGN GAP · Missing operations in the permission catalog

- **Locator:** `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/contract/Operation.java` has only `ROOM_ALLOCATE`, `CHECK_IN_RECORD`, `CHECK_OUT_RECORD` for 2.05; `access-control-matrix.md` lists only those three rows.
- **Missing:** transfer, cancellation decision, staff cancellation, correction, no-show list, clearance read, staff assignment read. Student self-service operations follow ownership, as the enum's javadoc states.
- **Affects:** 009-01; S1 tests AC-S1-F02-005-03, 005-05, 005-06 must be extended, not changed.

### DR-13 · P2 · OPEN · No production building scope

- Only `occupancy_demo.staff_building` (synthetic) exists. 2.03 `### 2.7 Assign or remove Accommodation Staff building access` is not implemented. Scope changes apply per request (`### 5.14 …`).
- **Affects:** 003-04, 009-02 (contract C-04).

### DR-14 · P2 · OPEN · No mechanism for outcomes consumed downstream

- No outbox or event support exists in `platform`, and the architecture diagram shows no inter-module flow.
- **Proposal:** pull-based D-owned contracts (C-09 residency history, C-11 outcome records written in the command's transaction). Needs no platform change.
- **Affects:** 007-02, 009-04.

### DR-15 · P3 · INFO · Historical PNGs

- The issues in D-04 and D-05 are already FND-01 to 03 and FND-15 to 17. No new action.

### DR-16 · P2 · HIGH-RISK DESIGN GAP (tooling) · The checker rejects Sprint 2 IDs

- **Locator:** `tools/traceability/traceability/trace.py` lines 18, 19 and 21: `US_RE`, `AC_RE` and `TEST_RE` accept only `S1`.
- **Impact:** `registry-delta.json` cannot be applied, and no S2 test can be registered, until the lead changes the shared checker (and its self-tests) and fixes the Sprint 2 ID convention (OPEN-12). Constitution §IX and the traceability contract name only `S1` IDs.
- **Evidence:** a dry run with the patterns widened in memory only passes `validate --strict` for the merged registry.

### DR-17 · P2 · OPEN (process) · Sprint 2 sources are not locked

- **Locator:** `docs/traceability/source-lock.json` holds no Sprint 2 file. Registering any of the seven Sprint 2 files cited by this feature changes the locked source set, so `check-lock` fails with "Source path set changed".
- **Fix:** an authorized human reviews those files and runs `trace.py lock --review-id …`. An agent never runs `lock`.

### DR-18 · P3 · INFO · Two reused BRs are `draft` in the registry

- `BR-RM-05` and `BR-RM-56` have registry status `draft`. `trace.py` refuses `ready`, `in_progress` or `implemented` for an AC linked to a draft BR.
- **Affects:** 001-06, 001-07, 003-02 until the BR owner confirms them.

### Candidates checked and rejected

| Candidate | Why it is not a finding |
| --- | --- |
| Type deactivation racing allocation without a `room_type` lock | A serial order ("allocate, then deactivate") exists and BR-RM-52 allows it; same reasoning as ERD v1's "Not a race" note |
| Enrollment change racing allocation | "Allocate, then change" is allowed; RES `**Check-in**` step 4 prompts review |
| Building-scope change during a command | 2.03 §5.14 applies changes to subsequent requests |
| Opposite-direction transfers deadlocking | Ascending-id room locks remove the cycle |
| Transfer racing a room status change | PR-RM-03 locks `building` then `room`; a transfer locks rooms only; no cycle |
| Last unit in one room | `room` FOR UPDATE plus a fresh recheck is sufficient |
| Capacity change during a stay | PR-RT-04 is refused while any room references the type; PR-RM-05 locks the room, so it serializes with allocation |

## 4 Proposed gate for S2-F05

| Area | Proposed verdict | Condition to lift |
| --- | --- | --- |
| Specification and plan documents | OPEN WITH CONDITIONS | Spec Q1; plan must adopt DR-01 to DR-11 resolutions |
| Schema and migrations | BLOCKED | DR-02, DR-03, DR-08, DR-10, DR-11; G6 entry by the architect |
| Capacity-affecting commands | BLOCKED | DR-01, DR-02, DR-07 |
| Ranked allocation | BLOCKED | OPEN-01 (C-01, C-02), DR-04 |
| Clearance | BLOCKED | OPEN-03 (C-10) |
| Scope and permissions | BLOCKED | OPEN-02, OPEN-04 |
| Current-room provider | BLOCKED | OPEN-11, DR-05 |
| Registry application | BLOCKED | OPEN-12 (DR-16), DR-17 |

**GO now (no schema, no production code, constitution §VII):** revising `spec.md` after review; drafting `plan.md` and `research.md`; drafting contract proposals C-01 to C-12 for their owners; drafting an ERD v2 proposal for the 2.05 area; designing tests. Domain code is also implementation and waits for G4 and G5.

## 5 Implementation delta after the gates

- **accommodation (D):** domain types for reservation intervals, assignment states, cancellation requests and clearance; `Manage…Handler` and `Read…Handler` per resource; one controller per resource and audience (staff, student); write repositories and adapters; implementation of `CurrentRoomProvider` (after OPEN-11); published contracts `ResidencyHistory` and `AssignmentOutcomes`.
- **Migrations (D, new changesets only):** effective start instant, application link, previous-assignment link; exclusion constraint (with `btree_gist`, lead coordination); tables for cancellation requests, skip records, corrections, clearance and outcome records.
- **Other owners:** identity operations (A); building scope and eligibility contracts (A); queue and mark-allocated contracts (B); clearance contract (C); `RoomCapacityLock` (housing); checker ID patterns and source lock (lead and authorized human).
- **Tests:** unit tests for interval arithmetic and state machines; PostgreSQL integration tests for constraints and queries; concurrent tests for every locked path; HTTP security tests including CSRF and cross-scope access; ArchUnit; `OpenApiContentIT`.

## 6 Decisions needed

| Decision | Who |
| --- | --- |
| DR-04 (OPEN-10), OPEN-06, OPEN-07 | BA |
| Spec acceptance (Q1), OPEN-09 | PO |
| DR-01 to DR-03, DR-08 to DR-11; G2 and G6 entries | Architect |
| Owners for housing, occupancy, 2.08 and platform; OPEN-04, OPEN-08, OPEN-12 | Lead |
| C-01, C-02 | B |
| C-03, C-04, C-05, C-07, C-08 | A (C-08 with the frontend lead) |
| C-09, C-10 | C |
| Source review and `trace.py lock` | Authorized human |
