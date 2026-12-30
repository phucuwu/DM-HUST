# Approval record: members delegate the work blocking A's S2-F15 to A; lead and architect decisions, 2026-12-30

**Type:** a delegation and decisions relayed by the user (A) in chat on 2026-12-30. No question sheet was used.

**The delegation**, verbatim:

> "tôi đã xin ý kiến, các thành viên đều ủy quyền cho tôi làm những việc chặn việc của tôi, hãy chia subagent tiến hành công việc để hoàn thành sớm nhất có thể"

("I asked; the members all delegated to me the work that blocks my work; split it across subagents and get it done as soon as possible"). It is recorded as a delegation by the members whose work blocks A's S2-F15 work (D, the lead, the architect, C-F16 and the frontend lead), relayed by the user. It extends records 27 and 30. Nothing here is an AI agent's approval.

**Decisions.** The agent put each open decision to the user in chat, with a recommended option. The user's answers, verbatim:

| Question | Answer |
| --- | --- |
| Lead: which money-rounding rule (F15-P00-03)? The code applies the BSP §5.2 proposal: whole-VND half-up totals; shares floored, then the remainder by largest fraction; ties by earlier rent segment, then account UUID. | "Duyệt BSP §5.2 (Recommended)" |
| Architect: a G6 verdict for which schema? B-1, the immutable pair `finance_billing_batch` / `finance_billing_batch_case` (`billing-batch-read-prerequisites.md`); R-8, an index on `finance_outcome(owner, stream)` and indexes for the guard's room-type, student and NO_CHARGE paths. | "Cả hai (Recommended)" |
| Lead: R-5 (no actor parameter on the readiness query); dropping the guard's `finance_student_guard` lock step (§5 step 2), since the guard only reads; ROLL-1 including a replacement proof, as built in #265; FC-2 (lock the `student` FK parent at its own earlier tier, before D's per-student key and the Finance guard); switching Finance route opt-in properties on once their tests are complete. | "Đồng ý cả 5 (Recommended)" |
| F16: how to get the real `ReceiptLock`, the action table and the P-6 check, given the eight F16 draft PRs (#244–#257)? | "Làm tối thiểu riêng (Recommended)": A builds the minimal F16 part F15 needs in a separate PR, without editing the draft PRs. The rest of F16 stays with its author. |

A follow-up question in chat the same day, and the user's answer, verbatim:

| Question | Answer |
| --- | --- |
| Architect (through A): a G6 verdict for F16's minimal action table? It is one immutable table of payment actions (CONFIRM/REVERSE/MOVE: action id, receipt id, invoice, amount, corrected action, receipt revision, actor, time), plus a minimal receipt table to lock. The real `ReceiptLock` and the P-6 two-way check use both. The agent proposes the columns in the PR for review. | "Cấp G6 (Recommended)" |

**Numbering:** `31-` follows `30-approval-record-s2-f15.md`, the highest number on any remote branch on 2026-12-30.

## Effect

| Item | Effect |
| --- | --- |
| F15-P00-03 | Resolved: the BSP §5.2 rule (`S2-F15-VND-HALFUP-LR-UUID-BYTE-V1`) is the approved rounding rule. Amounts computed with it are no longer provisional. |
| G6 | PASS, by the architect through A, for B-1 (batch tables as designed) and R-8 (the outcome index and the guard path indexes). Each changeset is still written as a new changeset and reviewed in its PR. The minimal F16 action and receipt tables have their own G6 (follow-up answer above); any other new table needs its own verdict. |
| R-5 | Agreed by the lead: `FinancialReadinessQuery` takes no actor parameter. The readiness contract is now fully agreed. |
| Guard §5 step 2 | Dropped: `GeneratedObligationGuard` is a pure read and takes no `finance_student_guard` lock. |
| ROLL-1 | The replacement-proof path of #265 is within the decision. |
| FC-2 | Decided: the `student` FK parent row is locked at its own tier, before D's per-student key and the Finance guard. A caller must not take a late `student` lock after a Finance tier; co-residents who are not selected are rechecked by roster revision instead. |
| Route activation | Finance route opt-in properties are switched on once each route's tests are complete. |
| D's open items | The room-scoped resident discovery for utility (FC-5 full-room scope), the clearance integration (#260) and FC-2 move to A under this delegation. |
| F16 | A builds the minimal F16 part: an action table and a minimal receipt table, the real `ReceiptLock`, the P-6 two-way check and the joint tests. G6 PASS for those two tables (follow-up answer above); the columns are reviewed in their PR. |
| Frontend | A maps the new housing error codes `GENERATED_OBLIGATIONS_EXIST` and `BILLED_MONTH`. |

No acceptance criterion changes status in this record. ACs move when their evidence is reconciled.
