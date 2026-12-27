# Decision record: S2-F14 slice S6 on D's defaults, 2026-12-27

**Type:** instruction of member D (WBS 2.05), who is the user of this repository's agent. It answers no question addressed to anybody else.

On 2026-12-27 the user wrote: "làm S6 luôn đi" ("go ahead and do S6"), after the instruction recorded in [DEC13].

**Scope of effect:**

- D implements slice S6 (corrections and reversals) on the branch `feat/s2-f14-s6-corrections` and a **draft** pull request, stacked on the S4 draft.
- No gate (G4, G5, G6, DTO freeze) is passed by this record. No AC becomes `ready`: the S6 ACs keep the status `draft` or `blocked`, without an `approval_ref`.

## D's defaults, pending the addressee

| Item | Addressee | Question | D's default, as implemented |
| --- | --- | --- | --- |
| Q15-AR-1 | Architect | A reversed transfer leaves a REVERSED row that still names the assignment it followed, so `uq_room_assignment_previous` would forbid moving that resident again | `accommodation-017` allows the status `REVERSED` (DM-10) and replaces the unique constraint with a unique index over the rows that are not REVERSED |
| Q15-BA-1 | BA | Which events can be corrected? | Check-in, transfer, continuation and checkout, as in 007-01. An allocation cannot. A cancellation can be reversed (007-05), not corrected |
| Q15-BA-2 | BA | May an event be corrected when a later one exists? | Yes, between the events before and after it. DR-38 blocks reversals only |
| Q15-BA-3 | BA | Can a correction or reversal be undone? | Not by reversing it. A correction is corrected again; a reversed event is recorded again |
| Q15-BA-4 | BA | A reversed checkout puts back a resident whose planned end has passed, while the bed is reserved for someone later | Refused with `ROOM_CAPACITY_EXCEEDED`, because the resident counts until they leave (007-04) |
| Q15-BA-5 | BA | The clearance of a reversed checkout was already FINAL (possible from S5 on) | It becomes VOID, as a PENDING one does |
| Q15-FE-1 | Frontend lead | The shapes of T-15 and T-16 | As in `accommodation-api.yaml`, `x-status: PROPOSED`: `201` with the new event, which has the values before and after |
| Q15-FE-2 | Frontend lead | Codes that were not in the proposed list | `RESIDENCY_EVENT_NOT_CORRECTABLE` (its kind cannot be changed, or it was already reversed) and `CORRECTION_UNCHANGED` (the stated time is the current one), both `409` |
| Q15-FE-3 | Frontend lead | HTTP v1.1: `REVERSED` in the student's `OwnRoomAssignment.status` (DR-40, 008-04) | Implemented on the draft branch only |
| Q15-A-1 | A | The audit entry of a correction or reversal | Events `RESIDENCY_EVENT_CORRECTED` and `RESIDENCY_EVENT_REVERSED`, target `RESIDENCY_EVENT` (the new event). `corrects_event_id` of the audit context stays null: it names an audit entry, and D has no lookup from a residency event to one. The values contain `targetEventId` instead |
| Q15-C-1 | C | What tells billing about the change (007-02)? | One outcome, `CORRECTED` or `REVERSED`, with the stay's new revision and, in `corrects_event_id`, the event it is about. The write takes C's billing guard |

## What stays open

- The merge waits for S3 and S4 ([DEC12], [DEC13]), the PO's acceptance of the S6 ACs, G6, the frontend lead's review and G5.
- 007-02 is delivered on D's side only. How 2.06 reads the outcome waits for C's agreement on C-09 (OPEN-15, FC-5): NOT RUN against C's code.

## What replaces a default

As in [DEC12]: a new numbered record copies the addressee's answer verbatim. If it differs, D changes the affected artifacts, and this record stays as history.

[DEC12]: 23-approval-record-s2-f14.md
[DEC13]: 24-approval-record-s2-f14.md
