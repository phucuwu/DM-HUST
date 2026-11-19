# Dormitory Management for HUST

**Business Process Specification: Room Management**

Group 6  

Version 0.4 | Draft (Room Type decisions RT-01–RT-27 reconciled 09/11/2026)  

Created 05/11/2026

## Document information
| Field | Value |
| --- | --- |
| Project name | Dormitory Management for HUST |
| Version | 0.4 |
| Document | Business Process Specification – Room Management |
| Status | Draft |
| Group number | 6 |
| Created date | 05/11/2026 |

## Table of contents

- 1 Room management
  - Definitions and general rules
  - 1.1 Create Room
  - 1.2 Update Room Information
  - 1.3 Change Room Status
  - 1.4 Schedule Room Type Reassignment
- 2 Room type management
  - 2.1 Create Room Type
  - 2.2 Edit Room Type Information
  - 2.3 Revise Room Type Capacity
  - 2.4 Schedule Room Type Rent Price Change
  - 2.5 Deactivate or Reactivate Room Type
  - 2.6 Cross-process business rules
- 3 Reconciliation and retired identifiers
- 4 Outstanding process details

**Version 0.4 reconciliation (09/11/2026):** Implements DMS Decisions 1–8 and Room Type decisions RT-01–RT-27. Room types are the sole source of bed capacity and rent. Capacity edits create immutable versions and are permitted only when no rooms currently reference the type and no incoming reassignment is pending. Rent has separate effective-dated history. Active/Inactive status controls eligibility for new rooms and allocations. Scheduled rent changes and room-type reassignments are immutable. Billing uses applicable scheduled changes and protects all previously generated obligations. RT-06 supersedes the earlier lifetime ban on capacity revisions. See the decision register for confirmed versus assistant-resolved choices.

## 1 Room management

### Definitions and general rules

#### Room statuses

| Status | Meaning |
| --- | --- |
| Available | The room is operational and may receive new student assignments (BR-RM-05), if it has unreserved bed capacity for the requested period. A room remains Available even when every bed is reserved. |
| UnderMaintenance | The room is under maintenance. Existing student assignments are kept, but no new assignments are allowed (BR-RM-05, BR-RM-08, BR-RM-09). |
| Inactive | The room is out of service and cannot receive new assignments. Entry to Inactive requires no outstanding capacity-reserving assignments, including future Allocated reservations. Historical records remain accessible (BR-RM-05, BR-RM-06, BR-RM-15). |

**Room type status is independent of room operational status.** A room marked Available cannot receive a new allocation while its effective room type is Inactive. A room using an Active type cannot receive new allocations unless the room itself is Available.

#### Assignment and occupancy definitions

- **Allocated:** A room assignment has been confirmed for a student, and one bed is reserved for its assignment period. The student has not checked in yet.
- **CheckedIn:** The student has checked in; the assignment still reserves one bed and the student counts toward physical occupancy.
- **CheckedOut:** The student has checked out; the assignment no longer reserves capacity for periods after checkout.
- **Cancelled:** The assignment was cancelled before check-in; it no longer reserves capacity.
- **Capacity-reserving assignments:** Allocated and CheckedIn assignments for their effective periods, including future reservations. They both count against the assigned room type’s fixed capacity when their periods overlap. Physical occupancy counts CheckedIn assignments only.
- Before creating an assignment, the system must confirm that at every point within the proposed period, fewer reservations exist than the effective room type’s fixed capacity. After allocation, the reservation count may equal capacity but never exceed it. A reservation ending before the new assignment starts does not overlap.

#### Room type and pricing definitions

- Every room references exactly one existing room type and capacity version at any given time. Its effective capacity version determines bed capacity; the logical room type’s effective-dated rent price determines monthly rent per student. Individual rooms have no bed-count or rent-price overrides.
- Bed capacity is immutable within each room-type version. A new capacity version may be created immediately only when no room currently references the logical type and no pending reassignment targets it. New room associations select the latest capacity version; historical associations preserve their original version.
- A room type’s price can change for all rooms and residents using that type from an eligible future billing month; effective-dated historical prices are preserved separately from capacity versions. New rent schedules are allowed only while the room type is Active.
- Room type reassignment is future-effective, uses the latest capacity version of an Active target type, preserves historical associations, and must not invalidate existing or future reservations or previously generated payment obligations. Once scheduled, it cannot be changed or cancelled.
- A billing month is a calendar month, from its first day to its last day.

#### General business rules

| ID | Business rule |
| --- | --- |
| BR-RM-38 | The system must record an audit entry for every room creation, room information update, and room status change, including who performed the operation, when it occurred, and the previous and new values. Room-type pricing changes are audited separately under BR-RT-10. |
| BR-RM-39 | Every room must reference exactly one existing room type for each effective period and must not store independent bed capacity, rent price, or overrides of either. |
| BR-RM-40 | An Allocated assignment reserves bed capacity before check-in; Allocated and CheckedIn assignments both count against the effective room type capacity when their assignment periods overlap. Cancelled or CheckedOut assignments release capacity according to their effective end dates. |
| BR-RM-49 | A room may transition directly from UnderMaintenance to Inactive only when no capacity-reserving assignments remain, including future reservations. Maintenance completion is not required to deactivate the room. |
| BR-RM-50 | An Inactive room may transition to Available only after all blocking maintenance issues have been resolved, as well as Housing Manager authorization. |
| BR-RM-51 | UnderMaintenance may transition directly to Available only after Maintenance Staff have reported completion of the blocking maintenance work. |
| BR-RM-52 | A room can receive a new student allocation only if both the ROOM operational status is Available and its currently effective ROOM_TYPE status is Active. Existing allocations made before type deactivation remain valid, including future reservations, subject to room check-in rules. |
| BR-RM-53 | A future reassignment out of an Inactive room type does not restore allocation eligibility before the reassignment becomes effective. The pending outgoing reassignment itself remains valid. |
| BR-RM-54 | A room may have at most one pending future room-type reassignment. Once scheduled, it cannot be cancelled, replaced, or modified. Another may be requested only after the pending change takes effect. |
| BR-RM-55 | Reassignment cannot take effect in or before the latest future billing month for which a payment obligation for that room was already generated before scheduling. This protects future bills even when unbilled gaps exist. |
| BR-RM-56 | For each effective interval, room capacity checks use the applicable historical room-type capacity version. The configured capacity of a room cannot be changed directly. |

Business rule IDs are stable. A rule is defined once, in the process it belongs to, and every other process refers to it by its original ID. IDs of removed rules are not reused.

### 1.1 Create Room

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RM-01 |
| Process name | Create Room |
| Purpose | Allow Housing Managers to register new rooms in the dormitory system. |
| Primary actor | Housing Manager |
| Trigger | A new physical room needs to be registered in the system. |

#### Preconditions

- The Housing Manager is authenticated and authorized.
- The target building, floor, and room type already exist, and the room type is Active with a valid latest capacity version and positive monthly rent.

#### Required information

| Field | Requirement |
| --- | --- |
| Building | Required. Must reference an existing building (BR-RM-02). |
| Floor | Required. Must belong to the selected building (BR-RM-02). |
| Room number | Required. Must be unique within the building (BR-RM-03). |
| Room type | Required. Must reference an Active room type and its latest capacity version (BR-RM-39, BR-RM-52, BR-RT-19). The system derives bed capacity and monthly rent; no individual bed count or rent is entered. |

#### Main flow

1. Housing Manager opens Room Management.
2. Housing Manager selects Create Room.
3. System displays the room creation form.
4. Housing Manager enters the required room information.
5. Housing Manager submits the form.
6. System validates the building and floor references.
7. System checks whether the room number already exists in that building.
8. System validates that the selected room type is Active and uses its latest capacity version and applicable rent.
9. System creates the room with Available status, linked to the chosen logical room type and latest capacity version, without independent bed capacity or rent.
10. System confirms successful creation.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Building does not exist | Reject submission and display an error. |
| Floor does not belong to the selected building | Reject submission. |
| Room number already exists | Reject submission and identify the duplicate. |
| Room type is missing, not Active, nonexistent, or invalid | Reject submission. |
| User lacks permission | Deny the operation. |

#### Business rules

| ID | Business rule |
| --- | --- |
| BR-RM-01 | The number of simultaneous capacity-reserving (Allocated or CheckedIn) assignments in a room must never exceed the bed capacity of its effective room type at any point in time. |
| BR-RM-02 | Every room must belong to an existing building and an existing floor within that building. |
| BR-RM-03 | Room numbers must be unique within the same building. |

Also applies: BR-RM-38, BR-RM-39, BR-RM-40, BR-RM-52, BR-RT-11, BR-RT-19.

#### Postconditions

- A new room record exists.
- Its operational status is Available.
- It references an Active room type and the latest capacity version, which determine capacity and rent without room-level overrides (BR-RM-39).
- Its physical information is recorded.
- An audit entry is recorded (BR-RM-38).

### 1.2 Update Room Information

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RM-02 |
| Process name | Update Room Information |
| Purpose | Allow Housing Managers to update a room's physical information while preserving data integrity and existing room assignments. |
| Primary actor | Housing Manager |
| Trigger | A Housing Manager needs to correct or update a room's information. |

#### Preconditions

- The Housing Manager is authenticated and authorized.
- The room exists and has not been deactivated.

#### Editable information

| Attribute | Update policy |
| --- | --- |
| Building | Not editable (BR-RM-35). |
| Floor | Not editable (BR-RM-35). |
| Room number | Editable. Must remain unique within its building (BR-RM-03). |
| Bed capacity | Not editable on a room. Determined by its effective room type (BR-RM-39). |
| Room type | Changed only through Schedule Room Type Reassignment (1.4), subject to capacity and billing validation. |
| Rent price | Not editable on a room. Derived from the effective room type (2.4). |
| Operational status | Handled separately through Change Room Status (1.3). |

#### Main flow

1. Housing Manager opens Room Management.
2. Housing Manager searches for and selects a room.
3. System displays the room's current information.
4. Housing Manager selects Edit.
5. Housing Manager modifies the required fields.
6. Housing Manager submits the changes.
7. System validates the updated information.
8. System checks applicable business rules.
9. System saves the changes.
10. System confirms successful modification.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Room does not exist | Reject the operation. |
| New room number already exists in the building | Reject the update. |
| Housing Manager attempts to change the building or floor | Reject the update. |
| Housing Manager attempts to set a room-level bed capacity or rent | Reject the update; neither is an editable room attribute. |
| Housing Manager attempts to change the room type in this process | Direct the request to Schedule Room Type Reassignment (1.4). |
| User lacks permission | Deny the operation. |

#### Business rules

| ID | Business rule |
| --- | --- |
| BR-RM-35 | A room's building and floor cannot be changed after the room is created. |

Also applies: BR-RM-03, BR-RM-38, BR-RM-39. Room type changes are governed by Section 1.4.

#### Postconditions

- The room information is updated.
- Existing assignments remain unchanged.
- Historical records remain associated with the room.
- An audit entry is recorded (BR-RM-38).

### 1.3 Change Room Status

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RM-03 |
| Process name | Change Room Status |
| Purpose | Allow Housing Managers to change a room’s operational state without losing assigned residents or bypassing unresolved blocking maintenance. |
| Primary actor | Housing Manager |
| Supporting actor | Maintenance Staff |
| Trigger | A room needs to enter or leave maintenance, or be taken out of service. |

**Scope note**

Temporary student relocation during room maintenance is handled manually by Accommodation Staff and is outside the system's scope.

#### Preconditions

- The Housing Manager is authenticated and authorized.
- The room exists.

#### Status transitions

| Current status | New status | Allowed? | Conditions |
| --- | --- | --- | --- |
| Available | UnderMaintenance | Yes | None. |
| Available | Inactive | Yes | No capacity-reserving assignments remain, including future Allocated reservations. |
| UnderMaintenance | Available | Yes | Maintenance Staff report completion of all blocking maintenance work. |
| UnderMaintenance | Inactive | Yes | No capacity-reserving assignments remain, including future Allocated reservations; repairs need not be completed. |
| Inactive | Available | Yes | Housing Manager authorizes reactivation and all blocking maintenance issues are resolved. |
| Inactive | UnderMaintenance | Yes | None. |

#### Main flow

1. Housing Manager opens Room Management.
2. Housing Manager selects a room.
3. Housing Manager views the room's current status.
4. Housing Manager selects the desired status.
5. System validates the requested status transition.
6. System checks applicable business rules.
7. System updates the room status.
8. System confirms the change.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Room does not exist | Reject the operation. |
| Room already has the requested status | Inform the Housing Manager; no update is necessary. |
| Room has current or future Allocated / CheckedIn reservations and Housing Manager selects Inactive | Reject the operation until all capacity-reserving assignments have been completed, ended, or cancelled under the applicable assignment rules. |
| Housing Manager requests UnderMaintenance → Inactive with no capacity-reserving assignments | Allow the change, retaining unresolved maintenance history. |
| Housing Manager selects Available while blocking maintenance is incomplete | Reject the operation, regardless of whether the current status is UnderMaintenance or Inactive. |
| User is not a Housing Manager | Deny the operation. |

#### Business rules

| ID | Business rule |
| --- | --- |
| BR-RM-05 | A room must have operational status Available to receive new student assignments; its effective room type must also be Active (BR-RM-52). |
| BR-RM-06 | A room cannot be marked Inactive while any current or future capacity-reserving (Allocated or CheckedIn) assignment remains in effect. |
| BR-RM-08 | A room can be marked UnderMaintenance even when it has active student assignments. |
| BR-RM-09 | Changing a room's status to UnderMaintenance must not automatically terminate or modify its existing student assignments. |
| BR-RM-13 | Housing Managers must deactivate rooms by changing their status to Inactive instead of permanently deleting them. |
| BR-RM-15 | Historical student assignments, payment records, and maintenance records associated with a room must remain accessible after the room becomes Inactive. |
| BR-RM-23 | Only Housing Managers can change room status. Maintenance Staff can report maintenance progress but cannot change room status. |

Also applies: BR-RM-38, BR-RM-40, BR-RM-49, BR-RM-50, BR-RM-51.

#### Postconditions

- The room's status is updated if validation succeeds.
- Existing student assignments remain unchanged.
- Historical room records remain accessible.
- The room's availability for new assignments reflects its new operational status and the status of its effective room type.
- An audit entry is recorded (BR-RM-38).

### 1.4 Schedule Room Type Reassignment

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RM-05 |
| Process name | Schedule Room Type Reassignment |
| Purpose | Change a room’s authoritative capacity and rent by assigning a different existing room type, while protecting allocations and generated bills. |
| Primary actor | Housing Manager |
| Trigger | The Housing Manager needs a room to use another room type. |

#### Preconditions

- The Housing Manager is authenticated and authorized.
- The room and target room type exist.
- The target type is Active, and its latest capacity version and rent price are valid.
- The room has no already-pending future reassignment.

#### Main flow

1. Housing Manager selects an existing room and a different, Active room type; the system selects the latest capacity version.
2. System shows both room types’ capacity and applicable monthly rent, existing and future capacity reservations, and any generated billing obligations for the room.
3. System proposes the first day of the next billing month as the effective date.
4. If existing generated obligations for this room cover the proposed month or any later month, the system moves the effective date to the first billing month after the latest already-generated affected month (BR-RM-44, BR-RM-55). This applies even if the old and new types have equal prices.
5. System validates that the new type’s latest capacity version accommodates all overlapping Allocated and CheckedIn reservations from its effective date onward (BR-RM-43). Prior periods use the original type version.
6. If validation succeeds, the system records one immutable scheduled change, fixing the target logical type, target capacity version, and effective date. Capacity and monthly rent continue to come from the original type until that date.
7. On the effective date, the room uses the new capacity version and that logical type’s then-applicable rent. Historical room-type associations and generated payment obligations remain unchanged.
8. System records an audit entry and confirms the schedule.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Room or target room type does not exist | Reject the operation. |
| Target room type is the same as the current type | Inform the Housing Manager; no change is necessary. |
| Target type is Inactive | Reject the operation. |
| Another reassignment is pending for this room | Reject the operation; the existing schedule is immutable. |
| New type’s capacity would be exceeded by any existing or future overlapping reservation after the effective date | Reject the proposed reassignment until those assignments are resolved. |
| Already-generated obligations exist for the proposed month or later months | Defer beyond the latest previously billed affected month, then revalidate capacity. |
| User is not a Housing Manager | Deny the operation. |

#### Business rules

| ID | Business rule |
| --- | --- |
| BR-RM-42 | Only Housing Managers may schedule a room’s reassignment to a different existing room type. Direct editing of room-level bed capacity or rent is prohibited. |
| BR-RM-43 | From its effective date, a reassigned room must satisfy the new room type’s selected latest capacity version for every overlapping Allocated and CheckedIn reservation period, including future reservations. |
| BR-RM-44 | If payment obligations have already been generated for a room for a proposed reassignment month, reassignment cannot take effect that month, even if both types have equal rents. Also apply BR-RM-55 for later already-generated obligations. |
| BR-RM-45 | A room type reassignment takes effect on the first day of the next eligible billing month, not immediately or retroactively. The system must preserve historical room-type associations and their effective dates. |
| BR-RM-46 | Room type reassignment must not change previously generated payment obligations, whether paid or unpaid. From the effective date, new obligations use the applicable rent price of the new room type. |
| BR-RM-47 | Changing a room’s capacity requires assigning a different room type with the desired capacity; no individual room capacity override is permitted. |

Also applies: BR-RM-01, BR-RM-38, BR-RM-39, BR-RM-40, BR-RM-54, BR-RM-55, BR-RT-11, BR-RT-19, BR-RT-23.

#### Postconditions

- A validated, immutable room type reassignment is scheduled with its target capacity version and effective date.
- The room derives capacity and rent from its original type until the effective date and from the new type afterward.
- Existing and future overlapping reservations remain within the effective type capacity.
- Previously generated payment obligations and historical room-type associations remain unchanged.
- The operation is audited.

## 2 Room type management

`ROOM_TYPE` is a logical type identified by a stable `room_type_id`. Bed capacity belongs to a version of that type; monthly rent belongs to its separate effective-dated price history. A room association identifies both the logical type and the capacity version that applied. Only Housing Managers may perform the following room-type management processes.

### 2.1 Create Room Type

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RT-02 |
| Process name | Create Room Type |
| Purpose | Register an accommodation type that supplies bed capacity and monthly rent to rooms. |
| Primary actor | Housing Manager |
| Trigger | A new logical accommodation type is needed. |

#### Required information

| Field | Requirement |
| --- | --- |
| `room_type_id` | Generated by DMS; never entered by the user. |
| Name | Required; unique across Active and Inactive types, ignoring letter case. |
| Bed capacity | Required; positive integer. |
| Monthly rent per student | Required; positive integer. |
| Description | Optional. |

#### Main flow

1. Housing Manager selects Create Room Type.
2. System displays the required fields.
3. Manager enters the name, bed capacity, monthly rent, and optional description.
4. System checks required values and case-insensitive name uniqueness against all types.
5. System creates a stable `room_type_id`, capacity version `v1`, initial rent effective on creation, and status `Active`.
6. System records the operation in the audit log and confirms creation.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Name missing or already used by an Active or Inactive type | Reject the operation. |
| Capacity or monthly rent not a positive integer | Reject the operation. |
| User not authorized | Deny the operation. |

#### Postconditions

- An Active logical room type with initial capacity version and price history exists.
- It is immediately available for new room associations.

### 2.2 Edit Room Type Information

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RT-03 |
| Process name | Edit Room Type Information |
| Purpose | Correct a type's display information without modifying capacity or billing. |
| Primary actor | Housing Manager |
| Trigger | A room type name or description needs correction. |

#### Main flow

1. Housing Manager selects an existing room type, whether Active or Inactive.
2. Manager edits the name and/or description.
3. System checks case-insensitive name uniqueness across all types, excluding the record being edited.
4. System saves the updated information without creating a capacity version or changing price history.
5. System records the previous and new values in the audit log.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Duplicate name or empty required name | Reject. |
| Attempt to edit capacity or rent in this process | Direct to PR-RT-04 or PR-RT-01 respectively. |
| Unauthorized actor | Deny. |

#### Postconditions

- The stable `room_type_id` and all past room associations remain unchanged.
- Historical capacity versions and rent history are preserved.

### 2.3 Revise Room Type Capacity

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RT-04 |
| Process name | Revise Room Type Capacity |
| Purpose | Create a new capacity version without altering historical room records. |
| Primary actor | Housing Manager |
| Trigger | A room type's bed capacity definition needs revision. |

#### Preconditions

- The room type exists. It may be Active or Inactive.
- No room currently references the logical type, irrespective of capacity version.
- No pending room-type reassignment targets the logical type.

#### Main flow

1. Housing Manager selects the type and views its latest capacity version and all current/pending room references.
2. Manager enters a new positive integer capacity.
3. System confirms that no current room associations or pending incoming reassignments target this logical type.
4. System rejects an unchanged capacity value as a no-op.
5. System creates the next sequential capacity version immediately, preserving all earlier versions and room associations.
6. The type retains its previous status, name, description, rent history, and any already scheduled rent change.
7. System records the new and previous values in the audit log.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Any room currently references the type | Reject capacity revision. |
| Any pending reassignment targets the type | Reject capacity revision. |
| Capacity not a positive integer | Reject revision. |
| Requested capacity unchanged | No new version. |
| Type is Inactive but otherwise eligible | Allow revision; preserve Inactive status. |
| A rent change is already scheduled | Allow revision; preserve the rent schedule. |

#### Postconditions

- A new immutable capacity version exists, effective immediately for newly created associations.
- Historical associations still reference their original version.
- No existing room receives an automatic capacity change.

### 2.4 Schedule Room Type Rent Price Change

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RT-01 |
| Process name | Schedule Room Type Rent Price Change |
| Purpose | Change the sole authoritative rent price of a logical room type prospectively, without changing already-generated obligations. |
| Primary actor | Housing Manager |
| Trigger | Housing Manager requests a different monthly rent per student. |

#### Preconditions

- Housing Manager is authenticated and authorized.
- The room type exists and is `Active` when the new change is requested.
- There is no other pending rent change for that logical type.

#### Main flow

1. Housing Manager selects an Active logical room type and views its present price, effective-dated price history, pending schedule, and already-generated obligations using the type.
2. Manager enters a new positive integer rent price different from the currently applicable rate.
3. System proposes the first day of the next calendar billing month.
4. To protect all already-generated obligations, system selects the first day of the month **after the latest affected month** already billed before scheduling, if that is later than the proposed date. Paid and unpaid obligations both count.
5. System creates one immutable scheduled price change, keeping its effective date on the logical `room_type_id`, independent of capacity versions.
6. When that date arrives, the rate applies to all rooms/residents then using the type. Historical prices remain available; previously generated obligations are never recalculated.
7. System records the price, effective date, and actor in the audit trail.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Room type Inactive | Reject new price change; reactivate first. |
| Rent is zero or negative, non-integer, or missing | Reject request. |
| Requested rent equals current rate, with no pending change | No-op; do not schedule. |
| Any rent change is pending for this type | Reject the new request; the pending schedule cannot be cancelled, edited, or replaced, including by submitting the current price. |
| Previously generated obligations exist for the proposed month or later months | Defer beyond the latest already-generated affected billing month. |
| Room type deactivates after scheduling | Preserve pending price change; it takes effect on its original date. |

#### Postconditions

- Exactly one pending rate change exists until its effective date, after which another may be scheduled.
- Rate history is effective-dated on the stable logical room type, and capacity versions are unchanged.
- The new rate applies equally to all residents using the type during each applicable billed period.

### 2.5 Deactivate or Reactivate Room Type

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-RT-05 |
| Process name | Change Room Type Status |
| Purpose | Restrict or restore use of a logical room type without deleting its history. |
| Primary actor | Housing Manager |
| Trigger | A room type should stop or resume receiving new room associations and allocations. |

#### Main flow

1. Housing Manager selects an existing type and requests `Active → Inactive` or `Inactive → Active`.
2. To deactivate, system verifies that no not-yet-effective room-type reassignment **targets** the type. Current rooms and outgoing reassignment schedules do not block deactivation.
3. System updates logical type status without changing any room's operational status or cancelling existing reservations, type associations, or pending rent-price changes.
4. Reactivation is permitted directly without a separate approval step. A room using the reactivated type may receive new allocations only when its own status is Available and its overlapping capacity permits it.
5. System records status transitions and rejected deactivation attempts in the audit trail.

#### Alternative flows

| Condition | System behavior |
| --- | --- |
| Pending incoming reassignment targets the type | Reject deactivation; wait until it has taken effect. |
| Current room associations or previously confirmed future allocations exist | Allow deactivation; preserve these records. |
| An immutable rent change is pending | Allow deactivation; scheduled rent change remains effective. |
| Room already in requested type status | No-op. |
| Unauthorized actor | Deny. |

#### Postconditions

- An Inactive type cannot be chosen by new rooms or new room-type reassignments; rooms still using it cannot receive **new** student allocations.
- Allocations created before type deactivation remain valid, including future reservations, with check-in still governed by room operational status.
- Existing outgoing reassignment schedules remain valid. Their rooms become eligible for new allocations only after the active target type actually takes effect.
- Reactivation restores eligibility subject to ordinary room and capacity restrictions.
- Room type deletion is never available, even for unused types.

### 2.6 Cross-process business rules

The rule IDs below supersede previous versions where explicitly stated in Section 3. Each rule is defined once here; process text above describes how to apply it.

| ID | Business rule |
| --- | --- |
| BR-RT-01 | Only Housing Managers can schedule room-type rent changes. |
| BR-RT-02 | A room type monthly rent must be a positive integer. |
| BR-RT-03 | Generated payment obligations, whether paid or unpaid, cannot be rewritten by a rent change. |
| BR-RT-04 | Billing must use the effective room type and its effective-dated rent price for the **billed calendar month**, including already scheduled price and type changes, regardless of when bills are generated. |
| BR-RT-05 | Preserve every historical room-type rent price and its effective period. |
| BR-RT-06 | New rent changes take effect on the first day of an eligible future calendar month, normally the next month, subject to generated-obligation protection. |
| BR-RT-07 | A newly created type has an initial rent price effective on its creation date. |
| BR-RT-09 | Each room derives rent exclusively from its logical type's effective-dated rate; no room-level price or override exists. |
| BR-RT-10 | All authorized room-type creation, editing, revision, status, rent, and scheduling operations must be audited with actor, time, old/new values, and effective date where applicable. Rejected deactivations with pending incoming reassignments must also be audited. |
| BR-RT-11 | Each room type capacity version defines a positive integer bed count; rooms derive capacity from their effective associated version, never from a room-level override. |
| BR-RT-14 | Updated type rent applies to all rooms using that type and their residents, including existing residents, beginning with the effective billing month. |
| BR-RT-15 | A new rent change cannot take effect during a month already billed for that type; use the first eligible billing month consistent with BR-RT-32. |
| BR-RT-16 | Both paid and unpaid already-generated obligations count when applying billing protections. |
| BR-RT-17 | Each logical type may have at most one pending rent change; once scheduled, it cannot be modified, replaced, or cancelled. |
| BR-RT-18 | Capacity revision requires no rooms currently associated with the logical type and no pending incoming reassignment targeting it. Eligible revisions create a new immutable capacity version; historical versions are preserved. |
| BR-RT-19 | Each logical type has one stable room_type_id and sequential capacity versions. New room associations use only the latest version; historical associations keep their original version. |
| BR-RT-20 | A new rent change may be requested only while the type is Active. A change scheduled while Active remains valid if the type is later deactivated, including immediately afterward. |
| BR-RT-21 | Only Housing Managers may deactivate or directly reactivate room types. New types start Active. Type status is distinct from ROOM operational status. |
| BR-RT-22 | Deactivation may occur despite existing room associations and existing/future student allocations. Existing allocations are preserved, but no new allocations may be created for rooms while they use an Inactive type. |
| BR-RT-23 | Deactivation is prohibited while any pending incoming reassignment targets the type; already scheduled outgoing reassignments and pending rent changes do not prohibit deactivation. |
| BR-RT-24 | Scheduled rent changes remain in force after type deactivation and affect existing residents as originally scheduled. |
| BR-RT-25 | Room type names are required, editable, and case-insensitively unique across Active and Inactive records. Every logical type has a system-generated stable ID. |
| BR-RT-26 | Type creation requires a positive integer capacity, positive integer rent, and required unique name; description is optional. No category or approval step is required. |
| BR-RT-27 | ROOM_TYPE records cannot be permanently deleted through normal DMS operations, including never-used types. Deactivate instead and retain history. |
| BR-RT-28 | Name and description can be edited while Active or Inactive without creating capacity versions or rewriting rent history. |
| BR-RT-29 | An eligible capacity revision may occur while Inactive, remains Inactive, and does not affect independently scheduled rent changes. |
| BR-RT-30 | Capacity revisions take effect immediately and never modify previous versions. No future capacity-revision scheduling is supported. |
| BR-RT-31 | No rent price change creates a capacity version; renames and description updates do not create capacity versions. Rent history is attached to the stable logical ID. |
| BR-RT-32 | To prevent contradictions with future bills already issued before scheduling, a new rent change must take effect after the **latest future billing month** already billed for the type. Reassignment of an individual room follows the equivalent BR-RM-55. |
| BR-RT-33 | Billing generated in advance uses the scheduled effective type and effective rent applicable in the billed month, even when those changes have not yet become active. |
| BR-RT-34 | A deactivated type cannot be selected for new room creation or new room-type reassignment. Existing outgoing schedules remain valid and cannot be cancelled. |

### 2.7 Effective-dated interpretation

- Room-to-room-type associations preserve their effective intervals and capacity version. Capacity checks use the correct version in each interval, including every overlapping reserved assignment.
- Capacity version changes are independent of pricing history. Scheduling a rent change while a type is Active does not prevent an eligible capacity revision.
- A capacity revision while no rooms currently or prospectively reference the type affects new associations only, and does not rewrite past associations.
- A scheduled room reassignment identifies the target type and its latest capacity version at the time of scheduling. RT-14 and RT-18 prevent target deactivation or revision before it takes effect.
- Rent changes and room reassignments are scheduled independently; billing selects the effective associated type and that type's applicable rate for the billed month.
- New allocations are rejected while the room's currently effective type is Inactive, even when a future outgoing reassignment to an Active type is pending. Existing allocations created before deactivation are preserved.
- For rate/type change scheduling, all already-generated **future** obligations at or beyond a proposed effective month must be protected. A gap in generated months cannot be used to make the change earlier than a later already-billed month.

## 3 Reconciliation and retired identifiers

The following old rule/process IDs were retired in earlier revisions and are not reused.

| Retired ID | Replacement | Reason |
| --- | --- | --- |
| PR-RM-04 | PR-RT-01 | Rent belongs to room types, not individual rooms. |
| BR-RM-16 through BR-RM-21 | BR-RT-01 through BR-RT-06 | Old per-room price requirements superseded. |
| BR-RM-36 | BR-RT-07 | Initial price is a room-type attribute. |
| BR-RM-37 | BR-RT-17 | Old per-room schedule replacement policy is retired. |
| BR-RM-04 | BR-RT-11 | Bed capacity belongs to room type versions, not room records. |
| BR-RM-07 | BR-RM-43, BR-RM-56 | Room-level bed-count edits are prohibited. |
| BR-RM-41 (provisional v0.2) | BR-RM-49 through BR-RM-51 | Former maintenance-to-inactive ban superseded by DMS Decision 1. |
| BR-RT-08 (v0.3) | BR-RT-17 | Replacement of scheduled prices conflicts with confirmed RT-11. Schedules are now immutable. |
| BR-RT-12 (v0.3) | BR-RT-18, BR-RT-19 | Lifetime capacity immutability superseded by RT-06 through RT-08. New versions can be created when unreferenced. |
| BR-RT-13 (v0.3) | BR-RT-18, BR-RT-19 | Capacity revision can use a new version of the same logical type; it does not require a new logical type. |

**Document hierarchy:** RT-06 supersedes DMS Decision 4's lifetime capacity-immutability interpretation. The earlier restriction on changing capacity while a type is used remains, now extended to pending incoming reassignments. RT-11 supersedes earlier replacement behavior for scheduled rent changes. RT-20–RT-27 in the decision register are assistant-resolved under the instruction to favor simple policies consistent with RT-01–RT-19.

## 4 Outstanding process details

The ROOM_TYPE lifecycle, capacity versioning, Active/Inactive policy, scheduling, and interaction with already generated billing obligations are specified by Sections 1–3. No additional Room Type Management business decision is required for this baseline.

Unresolved requirements outside this room-type scope remain:

- The complete role-permission matrix, beyond the named Housing Manager authority.
- Fine-grained accommodation allocation, cancellation, no-show and open-ended assignment-period behavior.
- Detailed Finance workflows for partial months, non-standard fee adjustments, refunds, and checkout.
- Operational authentication and identity-provisioning issues tracked in the separate Authentication specification.

**Status:** Draft for stakeholder review. These rules are a coherent BA baseline, not a claim that every system workflow or external requirement is finalized.
