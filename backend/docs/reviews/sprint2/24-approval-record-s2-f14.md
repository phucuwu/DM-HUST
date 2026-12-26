# Decision record: S2-F14 slice S4 on D's defaults, 2026-12-26

**Type:** instruction of member D (WBS 2.05), who is the user of this repository's agent. It answers no question addressed to anybody else.

On 2026-12-26 the user wrote: "phải hoàn thành s4 đến s7 luôn đấy. Có phần nào không cần chờ người khác thì hoàn thành nốt giúp t luôn đi" ("S4 to S7 must be completed too. If any part does not have to wait for others, please finish it for me as well.")

**Scope of effect:**

- D implements slice S4 on the branch `feat/s2-f14-s4-residency` and a **draft** pull request, stacked on the S3 draft. The same instruction covers the parts of S5 to S7 that wait for nobody; they follow separately.
- It replaces D's default on Q11-LD-1 ("D's Sprint 2 is S1 and S3") in [DEC10] and [DEC12] as D's own reading of the scope. The lead's confirmation is still open.
- No gate (G4, G5, G6, DTO freeze) is passed by this record. No AC becomes `ready`: the S4 ACs keep the status `draft` or `blocked`, without an `approval_ref`. The one relayed answer about them, Q12-BA-2 on 003-04 ([DEC12]), depends on the acceptance of the other S4 ACs, which nobody has given (Q12-BA-1).

## D's defaults, pending the addressee

| Item | Addressee | Question | D's default, as implemented |
| --- | --- | --- | --- |
| Q14-AR-1 | Architect | A continuation row comes from an application **and** has a previous assignment (002-07), which `ck_room_assignment_origin` of `accommodation-008` forbids | `accommodation-015` replaces the check: both columns may be set once the row is CHECKED_IN or CHECKED_OUT |
| Q14-AR-2 | Architect | The `clearance` table was planned with S5, but a checkout must open the clearance (006-02) | `accommodation-016` creates it in S4, with the finance columns that S5 fills |
| Q14-BA-1 | BA | 002-02: is a repeated check-in that states no arrival time the same check-in? | Yes: it answers `alreadyCompleted: true` and writes nothing. A repeat with another time is refused |
| Q14-BA-2 | BA | Can a resident past the planned end be transferred? 003-01 lets staff shorten the end only, and the end cannot be before the move | No: `REVISED_END_INVALID`. Staff check the resident out |
| Q14-BA-3 | BA | 007-03 names "transferring the later student" as a way to resolve an overstay conflict, but that student is only Allocated, and 003-03 allows a transfer from CheckedIn only | 003-03 holds. The conflict is resolved by checking the overstaying resident out or by cancelling the later reservation. The AC's wording needs the BA |
| Q14-BA-4 | BA | From when may a staff cancellation take effect? | Not before the allocation was recorded, and not in the future |
| Q14-BA-5 | BA | Does a move recorded with a past time count residents who have since left? | Yes: whoever was in the room at that time counts until they left |
| Q14-FE-1 | Frontend lead | The shapes of T-3 to T-14 | As in `accommodation-api.yaml`, `x-status: PROPOSED` |
| Q14-FE-2 | Frontend lead | Two codes that were not in the proposed list | `CHECKOUT_REASON_REQUIRED` (an early departure without a reason) and `EFFECTIVE_TIME_OUT_OF_ORDER` (an effective time before the event it follows), both `409` |
| Q14-FE-3 | Frontend lead | A transfer whose target room is outside the caller's scope | `404 NOT_FOUND`, the same as for a missing room (003-04) |
| Q14-A-1 | A | The audit target of a move, which affects two rooms | `RESIDENCY_EVENT`, the arriving side's event. A's scope check (`ReadAuditScopeHandler`) resolves it to both rooms, so staff of either building see the entry |
| Q14-LD-1 | Lead | A list of assignments in the caller's buildings needs the rooms of those buildings | A new housing contract, `BuildingRoomsQuery`, in its own commit |

## What stays open

- The merge waits for everything S3 waits for ([DEC12]), and for the PO's acceptance of the S4 ACs, the architect's G6, the frontend lead's review and the lead's G5.
- 006-02 is delivered in part: the clearance opens `PENDING`. Its evaluation needs C's readiness query (C-10) and is S5.
- 004-05: that a cancelled allocation's application does not return to the queue is tested against the application row. The proof through B's real queue needs B's `AllocationQueue` implementation: NOT RUN.

## What replaces a default

As in [DEC12]: a new numbered record copies the addressee's answer verbatim. If it differs, D changes the affected artifacts, and this record stays as history.

[DEC10]: 20-approval-record-s2-f14.md
[DEC12]: 23-approval-record-s2-f14.md
