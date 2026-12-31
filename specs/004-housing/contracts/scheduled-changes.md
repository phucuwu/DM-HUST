# Scheduled rent and room-type changes (US-S1-F04-009)

Processes PR-RT-01 and PR-RM-05 of the Room specification v0.4. Scope and direction approved by Toàn on 2026-12-31 (G4 and G5), including the screens. No schema change: a scheduled change is a future row of `room_type_rent_price` or `room_type_association`.

## Routes

| Route | Operation | Success |
| --- | --- | --- |
| `GET /api/room-types/{roomTypeId}/rent-changes` | `ROOM_TYPE_SCHEDULE_RENT` | 200, every price and the next possible date |
| `POST /api/room-types/{roomTypeId}/rent-changes` `{monthlyRent, effectiveFrom}` | `ROOM_TYPE_SCHEDULE_RENT` | 201; 200 without a change when the rent equals the current one |
| `GET /api/rooms/{roomId}/type-changes` | `ROOM_SCHEDULE_TYPE_REASSIGNMENT` | 200, every type of the room and the next possible date |
| `POST /api/rooms/{roomId}/type-changes` `{roomTypeId, effectiveFrom}` | `ROOM_SCHEDULE_TYPE_REASSIGNMENT` | 201; 200 without a change when the type equals the current one |

Both operations belong to the Housing Manager only (BR-RT-01, BR-RM-42). There is no route to edit, replace or cancel a scheduled change.

Each entry has a `status`: `PAST`, `CURRENT` or `PENDING`. `nextEffectiveFrom` is null while a change is pending. `latestBilledMonth` (`YYYY-MM`) is set when billed months moved the date. The room answer also has `reservedBeds`, the most beds reserved at one time from `nextEffectiveFrom` on.

## Effective date

The first day of the next calendar month, or of the month after the latest month already billed for the type (rent) or the room (type), whichever is later. Paid and unpaid invoices and NO_CHARGE results count, also behind an unbilled gap.

A scheduled change is final, so the caller sends the date it was shown. When that date is no longer the computed one, nothing is written.

## Refusals

| Status | Code | When |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | Rent missing, not whole or not positive; unknown target type (`REFERENCE_NOT_FOUND`) |
| 401, 403 | | Not signed in; not a Housing Manager; no CSRF token |
| 404 | `NOT_FOUND` | Unknown type or room |
| 409 | `RENT_CHANGE_PENDING`, `ROOM_TYPE_CHANGE_PENDING` | A change is pending, also when the request equals the current value |
| 409 | `ROOM_TYPE_INACTIVE` | The type (rent) or the target type (room) is Inactive |
| 409 | `ROOM_CAPACITY_EXCEEDED` | Reservations from the date on need more beds than the target's latest capacity version has |
| 409 | `EFFECTIVE_DATE_CHANGED` | The date sent is not the computed one |

## Order and locks

- Rent: `room_type` `FOR UPDATE`, then the checks: pending, Inactive, equal, date.
- Room: target `room_type` `FOR SHARE`, `room` `FOR UPDATE`, then the checks: pending, equal, Inactive, date, capacity. Allocation, check-in and transfer lock the room, so no reservation is added between the check and the commit. The type lock keeps the target from being deactivated or revised meanwhile.
- The target's capacity version is fixed when the change is scheduled.
- Audit: `ROOM_TYPE_RENT_SCHEDULED` and `ROOM_TYPE_CHANGE_SCHEDULED`, with actor, time, old and new value and effective date.

## Not included

- Residents are not notified of a scheduled price or type.
- AC-S1-F04-009-03 (allocation, check-in, checkout) belongs to S2-F14.
