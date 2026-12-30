# Decision record: S2-F14 slice S5 on D's defaults, 2026-12-30

**Type:** instruction of member D (WBS 2.05), who is the user of this repository's agent. It answers no question addressed to anybody else.

On 2026-12-30 the user wrote: "file vòng 17 làm theo suggest của bạn đi nhé và hoàn thành nốt những nhiệm vụ còn lại giúp t luôn đi" ("follow your suggestions for the round 17 sheet, and finish the remaining tasks for me as well").

**Scope of effect:**

- S5 is built on the recommendation of every open question of round 17, as the table shows.
- No gate (G4, G5, G6, DTO freeze) is passed by this record. No AC becomes `ready`: 006-03, 006-04, 006-05, 006-07 and 006-08 stay `draft`, without an `approval_ref`.
- PR #260 stays a draft and `dms.accommodation.clearance.enabled` stays `false` until the addressees answer (T123).

## D's defaults, pending the addressee

| Item | Addressee | Question | D's default, as implemented |
| --- | --- | --- | --- |
| Q17-LD-1 | Lead | G5 of Phase 14 | The phase is built as written, in a draft PR |
| Q17-LD-3 | Lead | Is S5 in Sprint 2 or Sprint 3? | Built now. The condition for moving it, C not delivering in time, did not occur |
| Q17-AR-1 | Architect | G6 for `accommodation-018` to `020` | As written |
| Q17-PO-1 | PO | Accept 006-03, 006-04, 006-05, 006-07 and 006-08 | As worded |
| Q17-BA-1 | BA | May invoices of a later stay raise review items on an earlier `FINAL` clearance? | Yes, with at most one open item per clearance. A new one may be raised once it is resolved |
| Q17-BA-2 | BA | An open item whose clearance becomes `VOID` | It leaves the open list and is kept |
| Q17-FE-1 | Frontend lead | The DTOs of T-17 to T-19 | As proposed in `http-api.md`, "S5 shapes" |
| Q17-A-1 | A | The operation `CLEARANCE_REVIEW_RESOLVE` | D added it in its own commit; A reviews it |
| Q17-A-2 | A | The three audit events, their target `CLEARANCE` and the scope rule | As in task T136 |

Already answered elsewhere: Q17-C-1 and Q17-C-2 (record 29, C-R0 to C-R2) and Q17-LD-2 (record 31, R-5).

## D's answers to C (PR #272, "For D")

These two questions are D's own.

| Question | D's answer |
| --- | --- |
| With pinned stays, an unexpected stay causes a refusal rather than being ignored. Is that intended? | Yes. C-09 returns every stay of the student in the period, so another stay means that the scope changed after it was pinned. Ignoring it would leave its nights unbilled |
| An expected stay with no segment in the month, returned with the same revision, is accepted with zero nights. Is that right? | Yes. C-09 returns the revision of every known expected stay, also without a room in the period. With complete coverage this means no night there |

## What replaces a default

A new numbered record copies the addressee's answer verbatim. If it differs, D changes the affected artifacts, and this record stays as history.
