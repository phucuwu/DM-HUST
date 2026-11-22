# Dormitory catalog: buildings, room types and rooms

Feature S1-F04. Specification: [specs/004-housing/spec.md](../../../specs/004-housing/spec.md). Room v0.4 processes PR-RT-02 to 05 and PR-RM-01 to 03, with the BA decisions recorded in [01-ba-decisions.md](../reviews/sprint1/01-ba-decisions.md) §2.9 to §2.11.

## Who may do what

Only a **Housing Manager** creates or changes buildings, room types and rooms. Every other role is refused, including the System Administrator, unless that person also holds the Housing Manager role. Maintenance Staff cannot change a room's status in Sprint 1.

## Buildings

- A building has a code, an address and a number of floors. The code is unique, ignoring upper and lower case, among buildings that are not deleted.
- The number of floors can be reduced, but never below the highest floor a room uses.
- A building is deactivated only when every room in it is Inactive. Reactivating it does not change its rooms; each room stays Inactive until it is changed on its own.
- A building that has, or ever had, a room cannot be deleted. Deletion hides the building for good; its code can then be reused.

## Room types

- A room type has a name, an optional description, a bed capacity and a monthly rent. Names are unique, ignoring case, among all types, Active or Inactive.
- Creating a type records capacity version 1 and an initial rent effective on the creation date.
- Editing a type changes only its name and description. Capacity and rent are never edited in place.
- Capacity is revised by adding a new version, and only while no room uses the type now or is due to use it. Rent scheduling comes in Sprint 2.
- Deactivating a type stops new rooms from using it. Existing rooms, their type and their reservations are unchanged. Deactivation is refused while a pending reassignment targets the type, and that refusal is recorded in the audit log.
- Room types are never deleted.

## Rooms

- A room belongs to an Active building, on a floor between 1 and the building's number of floors. It uses an Active room type and starts Available.
- Room numbers are unique within a building, ignoring case. The same number may exist in another building.
- A room stores no capacity and no rent: both come from its room type. A request that tries to set them is refused, never silently ignored.
- After creation, only the room number can change. Building, floor, type and status change only through their own operations.
- Rooms are never deleted. Inactive replaces deletion, and the room's history stays readable.

## Room status

| From | To | Outcome |
| --- | --- | --- |
| Available | Under maintenance | Always allowed |
| Available or Under maintenance | Inactive | Refused while a current or future reservation exists. A checked-in student who has not checked out still counts, even after the expected end date (S4-9). A past no-show does not count (S4-7). |
| Inactive | Under maintenance | Only while the building is Active |
| Under maintenance or Inactive | Available | Refused in Sprint 1: a room becomes Available only by completing maintenance, which comes later |
| Any status | The same status | "No change"; nothing is recorded |

A full room stays Available. Status describes the room's condition, not its occupancy.

## Outcomes

- Every successful change writes one audit record with who acted, when, and the old and new values.
- A request that changes nothing answers "No change" and writes no record.
- Two people editing the same record: the second one, working from an old copy, is refused and asked to reload.
- Maximum lengths: building code, room number and floor 20 characters; type name 200; address 500. Leading and trailing spaces are ignored.
