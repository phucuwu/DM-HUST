# Approval record: acceptance of the remaining S2-F15 acceptance criteria, and two business rules, 2026-12-31

**Type:** decisions given by the user (A) in chat on 2026-12-31. A acts for the BA under record 30. The question put to A named the PO's delegation, and A answered it in that capacity.

The agent prepared the sheet `ask-s2-f15-r2.md` (repository root, not committed), which copies the full text of each criterion from `docs/traceability/registry.json`. It then asked in chat. The user's answers, verbatim:

| Question | Answer |
| --- | --- |
| PO, through A: accept the wording of the 33 F15 acceptance criteria that are still `blocked`? | "Chấp nhận cả 33" ("accept all 33") |
| BA, through A: confirm BR-RT-04 and BR-S2-PAY-02? | "Xác nhận cả 2" ("confirm both") |

Nothing here is an AI agent's approval.

**Numbering:** `35-` follows `34-approval-record-s2-f17.md`, the highest number on any remote branch on 2026-12-31.

## PO acceptance of the S2-F15 acceptance criteria

The PO, through A, accepts these criteria as worded in the registry. Records 28 to 34 settled their findings (F15-P00-01 to 08).

- **Evidence complete (25):** 001-04, 002-08, 003-02, 004-01, 004-02, 004-03, 004-04, 005-01, 005-02, 005-03, 005-04, 006-01, 006-02, 006-03, 006-04, 006-05, 006-06, 007-01, 007-05, 008-02, 008-03, 008-04, 009-02, 009-03, 009-04. They become `implemented`.
- **Evidence incomplete (8):** 004-05, 004-06, 007-02, 007-03, 007-04, 008-01, 008-05, 009-01. They become `in_progress`; `specs/015-s2-metering-billing/contracts/current-delivery-gaps.md` and `tasks.md` say what is missing.

Acceptance of the wording is not evidence. The split above comes from the evidence reconciliation, not from the PO.

## BA confirmation of two business rules

| BR | Wording (source) |
| --- | --- |
| BR-RT-04 | "Billing must use the effective room type and its effective-dated rent price for the billed calendar month, including already scheduled price and type changes, regardless of when bills are generated." (`HUST_Room_Management_Process_Specification_v0.4.md`) |
| BR-S2-PAY-02 | "Bank instructions and student evidence have no effect on settlement. Settlement follows posted balances from 2.06." (`HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`) |

The BR wording stays owned by the BA files.
