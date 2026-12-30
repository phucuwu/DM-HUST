# Approval record: BA, housing and F16 work delegated to A; BA confirms three BRs, 2026-12-30

**Type:** a delegation and decisions relayed by the user (A) in chat on 2026-12-30. No question sheet was used.

**The delegation**, verbatim:

> "BA, Housing, F16 đã được ủy quyền để tôi làm"

("the BA, Housing and F16 [work] has been delegated to me"). It is recorded as a delegation by those owners, relayed by the user, in the same way as records 07 L-2, 22, and 27. Nothing here is an AI agent's approval.

**Scope.** The agent asked about the scope in chat, and the user chose, verbatim:

| Question | Answer |
| --- | --- |
| What does the F16 delegation cover? | "Chỉ phần F15 cần" ("only the part F15 needs"). A does the Finance side of the F15↔F16 handoff (`ReceiptPosting`, reversal, move). F16's own claim and receipt workflow, its tables and routes, and the open F16 pull requests (#244–#249, #255, #257) stay with their author. |
| What does the housing delegation cover? | "Guard và lịch sử giá" ("the guard and price history"). A wires `GeneratedObligationGuard` into housing changes (G-1) and delivers the effective room, room-type and rent history (FC-6, `EffectiveHousingFactsPort`). |
| As BA, do you confirm BR-RT-01, BR-S2-NOT-01 and BR-S2-NOT-02? | "Xác nhận cả 3" ("confirm all three"). |

**Numbering:** `30-` follows `29-approval-record-s2-f15.md`, the highest number on any remote branch on 2026-12-30.

## BA confirmation of three business rules

The BR wording stays owned by the BA files; this record confirms it for the ACs that cite it.

| BR | Wording (source) | Confirmed by |
| --- | --- | --- |
| BR-RT-01 | "Only Housing Managers can schedule room-type rent changes." (`HUST_Room_Management_Process_Specification_v0.4.md`, `\| BR-RT-01 \|`) | BA, through A by the delegation above |
| BR-S2-NOT-01 | "Delivery and read status are independent of application, assignment, invoice and payment status." (`HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md`) | BA, through A |
| BR-S2-NOT-02 | "Notice links, reports and exports enforce current operation and record permissions." (same file) | BA, through A |

## Effect on acceptance criteria

Record 29 approved the wording of these three ACs and settled their findings; each waited only for its BR.

| AC | From | To |
| --- | --- | --- |
| AC-S2-F15-003-03 | `blocked` (BR-RT-01) | `ready` |
| AC-S2-F15-010-02 | `blocked` (BR-S2-NOT-01) | `ready` |
| AC-S2-F15-010-04 | `blocked` (BR-S2-NOT-02) | `ready` |

## Effect on other decisions

- **G-1 (record 29).** As the housing owner, A confirms the working list: rent-rate or room-type price schedule changes, a room's room-type change, and capacity changes call `GeneratedObligationGuard`.
- **FC-6.** A, as the housing owner, is the producer of the historical room, room-type and rent facts. A new changeset for it would still need the architect's G6.
- **P-6 (record 29).** The two-way check between ledger receipts and F16 action records needs F16's table, which stays with F16's author. It waits for that table.
- No changeset is approved by this record.
