# S1-F05 — Read-only room occupancy/free-capacity reporting and future-safe reservation integration

> Sprint 2 source update, 2026-12-02: Approved 2.05 supplies immediate allocation, scoped atomic transfers, effective/recorded residency events and verified departure separate from financial clearance. Existing occupancy interval rules remain inputs; deferred own-room and accommodation writes require their own implementation evidence. See the [source reconciliation](../../backend/docs/reviews/sprint2/00-source-reconciliation.md).

**Created** 2026-11-21 · **Status** Read slices implemented on live data, except AC-S1-F05-001-07 · **Feature directory** `specs/005-occupancy-read-access/`

Sprint 1 will report total beds, reserved beds, physical occupants, free capacity and eligibility for a new allocation. A fully reserved room can still have operational status Available. A maintenance room can have free beds while remaining ineligible. Production allocation, transfers, check-in and checkout belong principally to Sprint 2 WBS 2.05. [Sprint plan, WBS 1.04, 1.08 and 2.05][WBS] · [BA decisions, Q-06, Q-07, BQ-07 and Q-15][DEC]

**User-approved read slice, 2026-11-22.** Synthetic PostgreSQL dashboard and production source-unavailable response released. Housing Manager sees all buildings. Accommodation Staff sees assigned buildings only. Live housing/assignment sources and the separate directory are outstanding. [User decisions](../../backend/docs/reviews/sprint1/03-design-decisions.md)

**Closure, 2026-12-31.** The dashboard and the histories read the live S1-F04 housing and S2-F14 assignment data, so the missing-source blockers no longer apply. Toàn had the finished criteria closed ("Làm luôn"); this is not a BA acceptance. AC-S1-F05-001-07 is built and tested but stays `draft` until BR-RM-05 is confirmed. The deferred criteria are unchanged.

## Clarifications

### Session 2026-11-21

- Q: If an Allocated reservation has an expected end date of 21 November, no end time, and no check-in or cancellation, when should it stop counting as reserved on the staff dashboard? → A: At 00:00 on 22 November in the configured business timezone (option A). The reservation counts throughout 21 November.

### Session 2026-11-22

The user approved items 1?3 and 5?6, amending item 4. Count each event at its effective time after it is recorded. A departure at 09:00 entered at 11:00 contributes zero at 10:00 on reconstruction. Unknown precision affects the measure and its dependent outputs. Open-ended allocations reserve until cancellation or check-in. CheckedIn continues until actual checkout. Housing Manager has campus scope. Accommodation Staff has assigned buildings only. Defer the shared directory. Release a SYNTHETIC + DEV-ONLY data source.

## User Scenarios & Testing

### US-S1-F05-001 — Occupancy dashboard (P1)

A Housing Manager or Accommodation Staff member with the dashboard grant needs to see how many beds are reserved and how many residents are present. A four-bed room with one present resident and one arrival tomorrow is an independent check of the distinction. [Sprint plan, WBS 1.04, WBS 1.08][WBS] · [BA decisions, §4.7 Occupancy dashboard][DEC] · [Charter v0.4, §5.1 Accommodation management][CHARTER] · [Room v0.4, §1 Assignment and occupancy definitions, §2.7 Effective-dated interpretation][ROOM]

#### AC-S1-F05-001-01 · Open or refresh a scoped snapshot · `implemented`

Given accessible rooms in two buildings, when an authorized reader opens or refreshes the report, then each room shows its building, floor, number, operational status, effective type and type status, total beds, reserved beds, physical occupants, free capacity and allocation eligibility at the same stated reference. Building and room-status filters narrow the visible rooms and their building totals. Each total sums the visible rooms’ corresponding counts, including each room’s clamped free capacity. Refresh reads the latest effective facts.

Read-slice disposition and remaining live dependencies are recorded in the [user decision](../../backend/docs/reviews/sprint1/03-design-decisions.md). [Sprint plan, WBS 1.08][WBS] · [BA decisions, §4.7 Occupancy dashboard, Q-07, Q-17, BQ-07][DEC] · [Room v0.4, §1 Assignment and occupancy definitions, §2.7 Effective-dated interpretation, BR-RM-40, BR-RM-52, BR-RM-56][ROOM]

#### AC-S1-F05-001-02 · Count a future reservation only when effective · `implemented`

Given four beds, one continuing CheckedIn stay, an Allocated stay starting tomorrow, a completed checkout and an effective cancellation, when evaluated now, then reserved = 1, physical = 1 and freeCapacity = 3. Tomorrow while both continuing stays are effective and the second is still Allocated, the same measures are 2, 1 and 2.

[Room v0.4, §1 Assignment and occupancy definitions, BR-RM-40][ROOM] · [Charter v0.4, §6.3.3 Student check-in and checkout][CHARTER] · [BA decisions, §4.7 Occupancy dashboard][DEC]

#### AC-S1-F05-001-03 · Deny the staff dashboard without a read grant · `implemented`

Given a signed-in account holding only Finance Staff, Maintenance Staff, System Administrator or Student, when it requests the staff dashboard without the dashboard read grant, then it receives 403 and sees no room data or aggregate counts.

[Permission matrix, Reconciled operation grants][MATRIX] · [BA decisions, §4.2 Occupancy dashboard][DEC] · [API specification, §2 Authorization, TD-023][API] · [Auth v0.4, BR-AUTH-04, BR-AUTH-49][AUTH]

#### AC-S1-F05-001-04 · Distinguish an empty room from a fully reserved Available room · `implemented`

Given a two-bed Available room with an Active type and a complete source, when no reservations are effective, then reserved / physical / free are 0 / 0 / 2 and allocatableNow is true. With one overlapping Allocated stay and one CheckedIn stay the counts are 2 / 1 / 0, the room remains Available and allocatableNow is false. A deliberately inconsistent three-reservation input reports all three and freeCapacity = 0.

The clamp is the requested descriptive rule for inconsistent input. [Room v0.4, §1 Room statuses, §1 Assignment and occupancy definitions, BR-RM-01, BR-RM-40, BR-RM-52, BR-RM-56][ROOM] · [Sprint plan, WBS 1.08][WBS]

#### AC-S1-F05-001-05 · Count reservations and physical presence at effective boundaries · `implemented`

Given an Allocated stay A with a date-only expected end of 21 November, no check-in and no cancellation, and a replacement stay B starting at 00:00 on 22 November in the business timezone, when the report is evaluated just before midnight, then A alone reserves. At midnight B alone reserves. A period touching both stays counts each only while it is effective. Given one Allocated stay that checks in and later checks out, its reserved/physical counts are 1/0 before arrival, 1/1 from check-in and 0/0 from effective checkout. A pre-arrival cancellation releases its reservation at effective cancellation and adds no physical occupant. Reading an earlier reference reproduces the state then effective when the source supports that history.

Read-slice disposition and remaining live dependencies are recorded in the [user decision](../../backend/docs/reviews/sprint1/03-design-decisions.md). [Clarification, option A](#session-2026-11-21) · [Room v0.4, §1 Assignment and occupancy definitions, §4 Outstanding process details, BR-RM-01, BR-RM-40][ROOM] · [Charter v0.4, §6.3.2 Application review and room allocation, §6.3.3 Student check-in and checkout][CHARTER] · [ERD v1, §8 Derived values][ERD] · [BA decisions, BQ-22f][DEC]

#### AC-S1-F05-001-06 · Use the historical capacity version on each side of a type change · `implemented`

Given two continuing reservations and a room changing from a three-bed type version to a four-bed type version at B, when evaluated immediately before B, at B and after B, then total/free are 3/1, 4/2 and 4/2. A period spanning B uses the applicable version on each side. A later version of either type cannot change the earlier result.

Read-slice disposition and remaining live dependencies are recorded in the [user decision](../../backend/docs/reviews/sprint1/03-design-decisions.md). [Sprint plan, WBS 1.04][WBS] · [Room v0.4, §1 Room type and pricing definitions, §1.4 Schedule Room Type Reassignment, §2.7 Effective-dated interpretation, BR-RM-01, BR-RM-39, BR-RM-43, BR-RM-56, BR-RT-11, BR-RT-19][ROOM]

#### AC-S1-F05-001-07 · Show spare beds in a room that cannot take a new allocation · `draft`

Given four beds and one CheckedIn stay in an UnderMaintenance room, when read, then freeCapacity = 3, physical = 1 and allocatableNow is false. An Inactive room with only completed stays shows four free beds, keeps its history and is ineligible. An Available room using an Inactive type is also ineligible, even with a future switch to an Active type pending. Reservations made before type deactivation persist, including future ones.

[Room v0.4, §1 Room statuses, §2.5 Deactivate or Reactivate Room Type, §2.7 Effective-dated interpretation, BR-RM-05, BR-RM-09, BR-RM-15, BR-RM-40, BR-RM-52, BR-RM-53, BR-RT-22][ROOM] · [Permission matrix, Business constraints on granted operations][MATRIX]

#### AC-S1-F05-001-08 · Reconcile read-only counts to PostgreSQL records · `implemented`

Given isolated SYNTHETIC + DEV-ONLY PostgreSQL fixture records with explicit effective facts, when the report is opened and refreshed, then each room count and filtered building total equals an independent tally of those records at the same reference and scope. Cover zero, full, overlapping, mixed-status, future and type-switch cases. Both reads leave the housing, association and assignment records unchanged.

The independent record comparison comes from WBS 1.08. [Sprint plan, WBS 1.04, WBS 1.08][WBS] · [BA decisions, §4.7 Occupancy dashboard][DEC] · [Room v0.4, §1 Assignment and occupancy definitions, §2.7 Effective-dated interpretation, BR-RM-40, BR-RM-56][ROOM]

#### AC-S1-F05-001-09 · Distinguish a known zero from a missing source · `implemented`

Given a room and reference covered by the production source, when the source confirms there are no effective reservations or occupants, then both counts are zero. If a needed source or historical fact is unavailable, the affected measure and dependent totals or eligibility are unavailable. A live report never substitutes demonstration records.

Read-slice disposition and remaining live dependencies are recorded in the [user decision](../../backend/docs/reviews/sprint1/03-design-decisions.md). [Sprint plan, WBS 1.08][WBS] · [BA decisions, §4.7 Occupancy dashboard][DEC] · [Room v0.4, §1 Assignment and occupancy definitions, §2.7 Effective-dated interpretation, BR-RM-40, BR-RM-56][ROOM]

### US-S1-F05-002 — Read access to buildings, rooms and room types (P1)

A staff reader needs only the rooms covered by their assigned operation. When student accommodation self-service is delivered, a student needs to find their own assignment without exposing another resident. Exercise these boundaries with two buildings, two student accounts, and staff principals with different grants. [Sprint plan, WBS 1.03, WBS 1.06, WBS 1.08][WBS] · [Permission matrix, Reconciled operation grants, Permissions still outside this reconciliation][MATRIX] · [BA decisions, §4.2 Building and room directory][DEC] · [Charter v0.4, §5.1 Student services][CHARTER]

#### AC-S1-F05-002-01 · Apply a separate directory grant · `implemented`

Given the delegated room/building directory proposal for Housing Manager, Accommodation Staff, Finance Staff and Maintenance Staff, when a user requests the list, then a caller with an approved directory grant receives only the records in that grant’s scope. A caller without it is denied. System Administrator or Student alone receives no list. The owner released the directory on 2026-11-25; see `backend/docs/reviews/sprint1/18-fe-housing-read-delivery.md`. Existing DEC section 4.2 grants apply to housing metadata across buildings; occupancy keeps its assigned-building scope.

Read-slice disposition and remaining live dependencies are recorded in the [user decision](../../backend/docs/reviews/sprint1/03-design-decisions.md). [Sprint plan, WBS 1.03][WBS] · [Permission matrix, Permissions still outside this reconciliation][MATRIX] · [BA decisions, Q-13, §4.2 Building and room directory][DEC] · [API specification, §2 Authorization, TD-023][API] · [Auth v0.4, BR-AUTH-04, BR-AUTH-49][AUTH]

#### AC-S1-F05-002-02 · Keep rent history behind its own grant · `implemented`

Given a Housing Manager or Accommodation Staff account with the room-specific read grant, when it requests rent history and pending rent schedules, then return all applicable history for rooms campus-wide for Housing Manager and only rooms in currently assigned buildings for Accommodation Staff. Filtering cannot widen that scope. Other roles alone are denied.

[User decision, T014 room history approval](../../backend/docs/reviews/sprint1/03-design-decisions.md#t014-room-history-approval). [BA decisions, §4.2 Rent history and pending schedules][DEC] · [Permission matrix, Permissions still outside this reconciliation][MATRIX] · [Auth v0.4, BR-AUTH-04, BR-AUTH-49][AUTH]

#### AC-S1-F05-002-03 · Keep capacity-version history behind its own grant · `implemented`

Given a Housing Manager or Accommodation Staff account with the room-specific read grant, when it requests capacity-version history, then return all applicable history for rooms campus-wide for Housing Manager and only rooms in currently assigned buildings for Accommodation Staff. Filtering cannot widen that scope. Other roles alone are denied.

[User decision, T014 room history approval](../../backend/docs/reviews/sprint1/03-design-decisions.md#t014-room-history-approval). [BA decisions, §4.2 Capacity-version history][DEC] · [Permission matrix, Permissions still outside this reconciliation][MATRIX] · [Auth v0.4, BR-AUTH-04, BR-AUTH-49][AUTH]

#### AC-S1-F05-002-04 · Look up the signed-in student’s own room · `deferred`

Given a signed-in student whose account has one approved student profile and a valid assignment effective at the lookup reference, when the student views their room, then the lookup follows that account to its profile and that profile to its assignment. Only the assigned room and its applicable current rent are returned.

DEC §4.2 places own-room details in Sprint 2. Requires the accommodation assignment source. [Sprint plan, WBS 1.06][WBS] · [Charter v0.4, §5.1 Student services, §6.2 Room assignment][CHARTER] · [BA decisions, §4.2 Building and room directory, §4.2 Current rent of a room type, Q-15, BQ-22a][DEC] · [Auth v0.4, BR-AUTH-04, BR-AUTH-195][AUTH] · [Room v0.4, BR-RM-40, BR-RT-09][ROOM]

#### AC-S1-F05-002-05 · Scope every staff read before calculating totals · `implemented`

Given Accommodation Staff with the dashboard grant and assigned only building A, when the reader opens, refreshes or filters the report, then only permitted rooms in A contribute to detail and totals. Selecting B reveals none of B’s data or existence. Housing Manager has campus-wide scope. Other roles add only their actual grants. A room-management or allocation grant alone gives no dashboard access. An unauthenticated request returns no report.

Read-slice disposition and remaining live dependencies are recorded in the [user decision](../../backend/docs/reviews/sprint1/03-design-decisions.md). [Permission matrix, Reconciled operation grants, Permissions still outside this reconciliation][MATRIX] · [BA decisions, §4.7 Occupancy dashboard, §4.2 Occupancy dashboard][DEC] · [API specification, §2 Authorization, TD-023][API] · [Auth v0.4, BR-AUTH-04, BR-AUTH-49][AUTH]

#### AC-S1-F05-002-06 · Reject foreign, missing or ambiguous ownership · `deferred`

Given students A and B, when A supplies B’s student, assignment or room identifier, then A receives no information about B or the existence of B’s assignment. A missing, unapproved or ambiguous profile, or multiple conflicting assignments, reveals no current room. For an authorized student with no effective assignment, including a future-only, cancelled or completed stay, the result is unassigned.

Requires Sprint 2 own-room service and agreed assignment validity at the lookup reference. [Sprint plan, WBS 1.06][WBS] · [Charter v0.4, §5.1 Student services, §6.2 Room assignment][CHARTER] · [BA decisions, §4.2 Building and room directory][DEC] · [API specification, §2 Authorization, TD-023][API] · [Room v0.4, §1 Assignment and occupancy definitions, BR-RM-40][ROOM] · [Auth v0.4, BR-AUTH-04, BR-AUTH-195][AUTH]

### US-S1-F05-003 — Preserve reservations when accommodation writes arrive (P2, Sprint 2)

Accommodation Staff will need a proposed stay or move to respect reservations made before arrival. The independent test requires two real commands competing for the last bed. This story records the conditions for later approval under WBS 2.05. [Sprint plan, WBS 1.04, WBS 1.08, WBS 2.05][WBS] · [BA decisions, Q-15][DEC] · [Charter v0.4, §6.3.2 Application review and room allocation, §6.3.3 Student check-in and checkout][CHARTER] · [Architecture, Persistence and concurrency][ARCH]

#### AC-S1-F05-003-01 · Keep production accommodation commands in WBS 2.05 · `deferred`

Given a report showing free capacity, when staff need to allocate, move, check in or check out a student, then the Sprint 1 report offers only a read. Sprint 2 owns production commands and their lifecycle. Bed count is a unit of type capacity. The CSV provides no physical BED, numbered-bed interface, active-bed index, assignment creation contract or payment model.

Production accommodation belongs to WBS 2.05. The BED proposal was rejected by Q-06. [Sprint plan, WBS 1.04, WBS 1.08, WBS 2.05][WBS] · [BA decisions, Q-06, Q-15, §4.6 ERD v1][DEC] · [Room v0.4, §4 Outstanding process details, BR-RM-39, BR-RM-40, BR-RT-11][ROOM] · [Charter v0.4, §6.3.2 Application review and room allocation][CHARTER]

#### AC-S1-F05-003-02 · Serialize every capacity-affecting command · `deferred`

Given approved future writers, when an assignment, check-in, move, checkout or scheduling command affects capacity, then it executes in one transaction and locks the affected ROOM row before checking every overlapping Allocated and CheckedIn reservation. A move locks both rooms in the same deterministic order across callers. With all locks held, re-read the facts, apply the command-specific preconditions and check each effective capacity interval before committing. A failed command leaves the prior state intact.

Requires approved Sprint 2 writers and their command-specific lifecycle and effective-time rules. [Sprint plan, WBS 2.05][WBS] · [Architecture, Persistence and concurrency][ARCH] · [ERD v1, §11 Concurrency and transaction protocol, §11.2 Sprint 2 operations][ERD] · [Room v0.4, §2.7 Effective-dated interpretation, BR-RM-01, BR-RM-40, BR-RM-43, BR-RM-52, BR-RM-56][ROOM] · [Charter v0.4, §6.3.2 Application review and room allocation, §6.3.3 Student check-in and checkout][CHARTER]

#### AC-S1-F05-003-03 · Prove last-bed contention with real writers · `deferred`

Given real PostgreSQL and two independently transacting, otherwise valid allocation commands competing for the same last bed over the same period, when they contend, then exactly one commits and the other is refused after rechecking. Verify final committed reservations in each affected interval. Exercise opposite-direction moves, checkout against allocation and a type schedule against an overlapping reservation, checking that failed operations leave no partial updates.

Requires real Sprint 2 writing paths and contention tests. Read fixtures provide no concurrency evidence. [Sprint plan, WBS 1.08, WBS 2.05][WBS] · [Architecture, Persistence and concurrency][ARCH] · [Room v0.4, §2.7 Effective-dated interpretation, BR-RM-01, BR-RM-40, BR-RM-56][ROOM]

### Edge Cases

A period can intersect two stays that never coincide. Use the simultaneous count within each part of the period. At an effective end shared with a new start, the ending stay has already released its bed. Split the capacity comparison again when a room's effective type association changes, even if the reservation set stays constant. The expected end of a CheckedIn stay alone cannot establish a physical departure. [Room v0.4, §1 Assignment and occupancy definitions and §2.7][ROOM] · [Charter, §6.3.3][CHARTER]

## Requirements

### Functional Requirements

| Requirement | Business interpretation | AC suffixes |
| --- | --- | --- |
| FR-001 · Total beds | Use the bed count of the immutable capacity version selected by the room’s type association effective at the reference. The room has no independent bed count. | 001-01, 001-06 |
| FR-002 · Reservations and occupancy | At a point, count one reserved bed per effective Allocated or CheckedIn assignment. Count one physical occupant per student effectively CheckedIn. Allocation before arrival contributes zero physical occupants. An Allocated stay with a date-only expected end and no check-in or cancellation reserves through that business date. Its contribution ends at 00:00 on the following calendar day in the business timezone. CheckedOut and Cancelled stop reserving at effective checkout or cancellation. For a query period, count each intersecting stay only where it is effective. | 001-02, 001-04, 001-05 |
| FR-003 · Free capacity and eligibility | `freeCapacity = max(0, totalBeds − reserved)`. With complete facts, `allocatableNow` is true exactly when freeCapacity > 0, the room is Available and its currently effective type is Active. This indicator describes room capacity and status now. A proposed stay still needs eligibility and capacity checks across its full period. | 001-04, 001-06, 001-07, 003-02 |
| FR-004 · Read consistency | On open and refresh, use one business reference for detail and totals. Restrict rows to the caller’s scope before calculating building totals. Keep unknown values distinguishable from zero. | 001-01, 001-08, 001-09, 002-05 |
| FR-005 · Access | Staff need the explicit read operation and its record scope. Student lookup starts from the authenticated account and follows exactly one approved profile to a valid assignment. Check ownership on every lookup. | 001-03, 002-01 through 002-06 |
| FR-006 · Integration boundary | Reporting only reads housing and accommodation facts. A future writer owns its transaction, shares the room-row locking protocol and applies the preconditions appropriate to its command. | 001-08, 003-01 through 003-03 |

### Key Entities

- **Room, room type and capacity version.** A room has an operational status. Its effective association selects a logical type and one immutable capacity version. Logical type status governs eligibility for a new allocation. Total beds, reserved beds, physical occupants and free beds are derived figures.
- **Room assignment.** One student's effective reservation in a room can precede physical arrival. A conceptual relationship permits the reporting vocabulary. A production source must establish the applicable status and boundaries for each supported reference.
- **Account and student profile.** An authenticated student reaches only their own assignment through their profile. For staff, the combination of authorized operation and resource scope determines which rooms enter the result.

## Success Criteria

### Measurable Outcomes

1. **SC-001** All known-answer cases in 001-02 and 001-04 through 001-07 reproduce the expected counts and eligibility. Adjacent stays double-count zero beds. The example type change preserves the earlier result.
2. **SC-002** Every room and building count in 001-01/08 matches an independent tally at the same reference and scope. Opening or refreshing changes zero housing or assignment records.
3. **SC-003** Authorized in-scope reads return the expected room set. The role, ownership, cross-scope and aggregate cases disclose zero out-of-scope records. Student self-service is measured when delivered.
4. **SC-004** For the deferred writer, two otherwise valid last-bed requests for the same period produce one successful allocation. This target remains untested until real write paths and contention tests exist.

## Assumptions

**Reporting reference.** The current dashboard reads business today on open/refresh. Q-17 settles the configurable timezone, default `Asia/Ho_Chi_Minh`. For the date-only Allocated case, the accepted reporting cutoff is local midnight at the start of the day after the expected end date (clarification of 21 November, consistent with ERD v1 §8). This reporting cutoff does not change assignment status. Room §1 explicitly mentions an end *before* a new start. This feature defines equality for actual effective boundaries. The 22 November decision fixes these reporting semantics. The live source must establish effective times and historical coverage. Period examples exercise the rule without adding a historical-query UI or choosing a physical date/range representation. [Room v0.4, §§1, 2.7 and 4][ROOM] · [ERD v1, §§8 and 10 A-6][ERD] · [BA decisions, Q-17 and BQ-22f][DEC]

**Read data.** The interface requires room status, effective association and type version, type status, and the effective reservation/presence facts for the reference. S1-F04 supplies housing facts. The accommodation owner must supply a production interpretation of assignment records, dependent on the Sprint 2 lifecycle. A7 permits an assignment table for Sprint 1 reads. F04's existing deactivation guard answers a different question. A demo or test may use isolated **SYNTHETIC + DEV-ONLY** PostgreSQL records carrying explicit effective facts. The approved demo fixture is installed explicitly from `backend/dev/occupancy/fixture.sql`. Production has a separate unavailable response until real sources exist. [BA decisions, §§4.6–4.7][DEC] · [PO record, item 2 A7](../../backend/docs/reviews/sprint1/05-approval-record.md)

**Verification after approval.** Unit scenarios cover counts, eligibility, end/start equality, status transitions and association boundaries. PostgreSQL integration covers independent record reconciliation. Access integration uses single-role and multi-role readers, missing grants, foreign buildings, building totals, two student accounts, and absent or ambiguous links. For the deferred writer, acquire any needed building and room-type locks before room locks in the established housing order. A move consistently orders both room locks. The rule barring new allocations does not by itself bar an otherwise valid checkout. Evaluate fresh facts after locking, including for allocation competing with checkout or scheduling. A read fixture can establish arithmetic only. [Architecture, Persistence and concurrency][ARCH] · [ERD v1, §§11–11.2][ERD]

**Evidence and identifiers.** The seven candidate ACs already issued under stories 001 and 002 retain their subjects, including the two separate history grants and own-room rent. This file owns the US/AC wording. The registry records many-to-many links, exact paths and locators, including the historical D-04/D-05 dependencies, partial ERD v1 and gate findings. Add implementation symbols, migrations, method-level test identities and actual CI results when those artifacts exist. [Registry](../../docs/traceability/registry.json) · [Traceability contract §§2–5](../../docs/traceability/TRACEABILITY_CONTRACT.md)

| Source key used in AC links | Repository-relative path |
| --- | --- |
| [Room v0.4][ROOM] | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` |
| [Auth v0.4][AUTH] | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` |
| [Sprint plan][WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [Charter v0.4][CHARTER] | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| [Permission matrix][MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [Architecture][ARCH] | `backend/docs/architecture.md` |
| [API specification][API] | `backend/docs/conventions/api-specification.md` |
| [BA decisions][DEC] | `backend/docs/reviews/sprint1/01-ba-decisions.md` |
| [ERD v1][ERD] | `backend/docs/design/erd-v1.md` |

[ROOM]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_Room_Management_Process_Specification_v0.4.md
[AUTH]: ../../backend/docs/ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md
[WBS]: ../../backend/docs/DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv
[CHARTER]: ../../backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md
[MATRIX]: ../../backend/docs/ba/access-control-matrix.md
[ARCH]: ../../backend/docs/architecture.md
[API]: ../../backend/docs/conventions/api-specification.md
[DEC]: ../../backend/docs/reviews/sprint1/01-ba-decisions.md
[ERD]: ../../backend/docs/design/erd-v1.md
