# Approval record: decisions that close Sprint 2 (S2-F14, S2-F15, S2-F27), 2026-12-31

**Type:** decisions given by the user (A) in chat on 2026-12-31, through multiple-choice questions prepared by an AI agent. Nothing here is an AI agent's approval.

**Capacity.** Before the questions, the user stated, verbatim:

> "tất cả những việc còn lại, tôi đã được ủy quyền để làm, hãy để tôi làm trong phiên này luôn"

("all the remaining work has been delegated to me; let me do it in this session"). Each question named the capacity it addressed, and the user answered in it. The delegation is relayed by the user, as in records 22, 27 and 30.

**Numbering:** `36-` follows `35-approval-record-s2-f15.md`, the highest number on any remote branch on 2026-12-31.

## Decisions

| ID | Capacity | Question (summary) | Answer, verbatim | Effect |
| --- | --- | --- | --- | --- |
| D36-1 | PO, C and lead | AC-S2-F14-009-04 names 2.06 and occupancy as readers of the cursor feed. They read live facts through C-09 and C-18 instead. Is that enough? | "C-09, C-18 là đủ" | C-09 and C-18 satisfy the criterion for 2.06 and occupancy. Only 2.08 reads the cursor feed. |
| D36-2 | BA and housing owner | Confirm BR-RM-56 as quoted below? | "Xác nhận" | BR-RM-56 is confirmed. AC-S2-F14-003-02 is no longer blocked by it. |
| D36-3 | BA | AC-S2-F14-007-03 allows "transferring the later student", which AC-S2-F14-003-03 forbids before check-in. | "Bỏ cách chuyển phòng" | The phrase is removed. Staff resolve the conflict by checking X out or cancelling the later reservation. This is the rewording awaited under Q14-BA-3. |
| D36-4 | Lead | Accept the contract `residency-correction-v1` and switch on `POST /api/finance/residency-corrections`? | "Chấp nhận và bật" | The contract is accepted and the route may be switched on. Finance chooses the room and month; the system does not list affected room-months, and staff tell Finance. |
| D36-5 | PO and BA | AC-S2-F15-004-05 cites BR-RT-17 and BR-RM-54, whose scheduling commands are deferred. | "Chuyển sang AC hoãn" | The two rules leave AC-S2-F15-004-05 and belong to the deferred scheduling criteria of US-S1-F04-009. |
| D36-6 | PO and Finance | How is a utility tariff corrected once it is in force (`409 TARIFF_CONFLICT`)? | "Hoãn sang sau SP2" | Deferred until after Sprint 2 and recorded as a known limit. Future tariffs can still be amended. |
| D36-7 | PO and frontend lead | US-S2-F27-013 (AC-S2-F27-013-01 to 013-04) was left out as a draft. Do it in Sprint 2? | "Duyệt và làm luôn" | The four criteria are accepted as worded in `specs/027-frontend-s2-billing/spec.md` and are in this delivery. This answers OPEN-FE-3. |

## The rule confirmed in D36-2

> BR-RM-56: "For each effective interval, room capacity checks use the applicable historical room-type capacity version. The configured capacity of a room cannot be changed directly."

The wording stays owned by the BA source. Acceptance of wording is not evidence: each criterion becomes `implemented` only when its tests cover it.
