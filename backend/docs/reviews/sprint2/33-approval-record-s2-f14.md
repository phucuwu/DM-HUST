# Approval record: S2-F14 slice S5, the answers of round 17, 2026-12-30

**Type:** the answers to `S2-F14_vong-17_S5-clearance_cau-hoi_theo-vai-tro_2026-12-30.docx`, relayed by the user, member D, in chat. The sheet itself was not returned and is kept outside the repository.

**Approver as stated:** the sheet addresses its questions by role: the lead, the architect, the PO, the BA, the frontend lead and member A. The agent told the user that record 32 holds D's defaults only and that the addressees' own answers were still needed. The user then wrote, verbatim, on 2026-12-30:

> "mọi người đã xác nhận là làm theo suggest nhé"

("everyone has confirmed: follow the suggestions"). The answers are therefore recorded as relayed decisions, as in [DEC15]: option A, the recommendation, for every question that was still open. The relay gives no name, date or wording of any addressee. Nothing here is an AI agent's approval.

**Scope of effect:** these answers replace D's defaults of [DEC17] on the same questions. Each is what the code already does, so no code or schema changes because of them, except that the clearance jobs are switched on.

## PO acceptance of the S5 acceptance criteria

The PO accepts these criteria as worded in spec revision 22:

- Q17-PO-1 "A": 006-03, 006-04, 006-05, 006-07 and 006-08.

## Effect

| Item | Addressee | Effect |
| --- | --- | --- |
| Q17-LD-1 | Lead | **G5 passed** for Phase 14 |
| Q17-LD-3 | Lead | S5 is built now; it moves to Sprint 3 only if C does not deliver in time, and C has delivered |
| Q17-AR-1 | Architect | **G6 GO** for `accommodation-018` to `020`, with S5-D1 and S5-D2 |
| Q17-PO-1 | PO | **PO acceptance (G4)**, see above |
| Q17-BA-1 | BA | An invoice of a later stay may raise a review item on an earlier `FINAL` clearance, with at most one open item per clearance |
| Q17-BA-2 | BA | An open item whose clearance becomes `VOID` leaves the open list and is kept |
| Q17-FE-1 | Frontend lead | T-17 to T-19 are **frozen** as in `accommodation-api.yaml` |
| Q17-A-1 | A | D adds `CLEARANCE_REVIEW_RESOLVE` in its own commit |
| Q17-A-2 | A | The events `CLEARANCE_FINALIZED`, `CLEARANCE_REVIEW_ITEM_RAISED` and `CLEARANCE_REVIEW_ITEM_RESOLVED`, their target `CLEARANCE` and its scope rule are agreed |

Q17-C-1 and Q17-C-2 were answered in record 29, and Q17-LD-2 in record 31.

[DEC15]: 26-approval-record-s2-f14.md
[DEC17]: 32-approval-record-s2-f14.md
