# Feature Specification: Invoice payments

**Feature** S2-F16 · WBS 2.07 · Backend Finance (C) · `feat/s2-invoice-payments` · 2026-12-29 · **Implemented; contract and migration review open**

The invoice-payment BSP (filename v0.1, internal v0.2) records BA approval of PAY-Q01–04 on 29 November. The WBS row establishes planning scope. On 2026-12-29 the requester confirmed lead approval of the six stories, 19 criteria and G1–G5 as presented after clarification. See the [review record](design-review.md#lead-review-record) for provenance and outstanding evidence.

## Clarifications

### Session 2026-12-29

- Q: Nếu mã giao dịch trên sao kê và trên chi tiết giao dịch khác nhau về chữ hoa, dấu phân cách hoặc số 0 đầu, Finance được dùng quy tắc nào để xác nhận cùng một khoản tiền? (G4) → A (requester, verbatim): “A — Một trường mã chuẩn; chưa xác định thì giữ ngoại lệ”

- Q: Khi Finance đối soát, DMS cần lưu bằng chứng nào để người có quyền kiểm tra lại giao dịch mà vẫn bảo vệ thông tin của người chuyển khác? (G3) → A (requester, verbatim): “A — Lưu bản trích riêng của giao dịch trong DMS”

- Q: Với chứng từ sinh viên gửi cho một claim, backend nên chấp nhận tệp nào và giới hạn bao nhiêu? (G3) → A (requester, verbatim): “A — Một tệp JPEG, PNG hoặc PDF, tối đa 5 MiB”

- Q: DMS nên tự tạo QR cho từng hóa đơn hay nhận QR từ dịch vụ do trường phê duyệt? (G2) → A (requester, verbatim): “A — Backend tạo QR theo quy cách ngân hàng nhận xác nhận”

- Q: Nếu sinh viên gửi 10 USD và ngân hàng xác nhận tài khoản KTX thực nhận 249.000 VND, Finance xử lý thế nào? (G4) → A (requester, verbatim): “chốt A”

For AC-S2-F16-004-02/04, use the whole VND amount that the receiving bank confirms it credited. Given a transfer sent as USD 10 and credited as VND 249,000, once Finance verifies the receipt, claim and single invoice link, post VND 249,000 exactly once. If the statement shows only USD 10 or gives a fractional VND credit, hold the receipt in Finance exceptions with no posting. DMS performs no currency conversion or rounding. See the lead review record for G4.

The [approved static MB Bank QR](plan-gate.md#static-mb-bank-qr-confirmation) is shared across invoices. The backend validates and serves the effective account version's QR. The amount due and invoice reference are separate readable fields. Use readable fallback whenever no verified QR is available.

For AC-S2-F16-003-01 the approved student input is exactly one JPEG, PNG or PDF up to and including 5,242,880 bytes. JPEG and PNG also have an [approved decoded size limit of 20,000,000 pixels](plan-gate.md#student-image-decoding-bound). Reject a second file, excess length, password-protected PDF or mismatched content type without creating a claim. This choice applies to student uploads; Finance proof has a separate access and retention policy.

For AC-S2-F16-004-03 and the linked corrections in story 005, the requester selected one Finance-verified canonical bank field per receiving account. Preserve its identifier exactly. If that field cannot be established, keep the receipt in exceptions without posting. Finance must identify the actual field and C/lead must review its representation before implementation.

For AC-S2-F16-004-01 and 006-03, retain the verified fields and a Finance-only extract of the individual transaction in DMS. Exclude unrelated statement rows. Test that Finance can retrieve past proof under NOT-Q04 and that a student cannot retrieve the extract through an invoice, claim or notice. Evidence formats and operational controls remain subject to owner review.

## User Scenarios & Testing

Each scenario belongs to the story heading above it. Source keys resolve to repository paths and literal search strings in the source table. Story priorities indicate review order. Scenarios can be exercised independently with the stated starting facts. The [review request](review-request.md) lists what still needs an owner. Blocked items also require the named decisions in [the gate](design-review.md).

### US-S2-F16-001 — Read my issued invoices (P1, draft)

**Student.** See what I owe and what Finance has recorded, including after checkout. Sources: P1 A S, W. Rules: BR-AUTH-03, BR-AUTH-04, BR-AUTH-195, BR-S2-PAY-02.

- **AC-S2-F16-001-03 · Owned invoice collection** (implemented). Given an active student with an approved profile, including after their stay, when they request the invoice collection, then return a stably ordered page of their issued invoice summaries at one complete posted cut. Deny other subjects and return 503 for unavailable authoritative balance data. Sources: A, P1 and the [student read contract confirmation](plan-gate.md#student-invoice-read-contract-confirmation). Rules: BR-AUTH-03, BR-AUTH-04, BR-AUTH-195, BR-S2-PAY-02.

- **AC-S2-F16-001-01 · Owned history** (implemented). Given an Active student with an approved profile and issued invoices across past and current stays, when they list invoices or open their own detail, then return only their issued records with issue and due dates, original charges, adjustments, confirmed transactions, claim outcomes, outstanding and separate credit, including after their stay ends. Sources: A P1. Rules: BR-AUTH-03, BR-AUTH-04, BR-AUTH-195, BR-S2-PAY-02.

- **AC-S2-F16-001-02 · Protected references** (implemented). Given another student's invoice, claim or evidence reference and an unknown reference, when a student requests either directly or follows a notice link, then both denials conceal existence and contents. Deny inactive accounts and students awaiting profile approval on all payment operations. Sources: P1 A. Rules: BR-AUTH-03, BR-AUTH-04, BR-AUTH-195, BR-S2-NOT-02.

- **AC-S2-F16-001-04 Download own claim evidence** (implemented). Given an active approved student and a retained claim attachment, when the student requests it, then return only their own file with private headers and return identical 404 responses for foreign and absent claim IDs. Sources: P2, Q1 and [Pending claim confirmation](plan-gate.md#pending-claim-contract-confirmation). Rules: BR-AUTH-03, BR-AUTH-04, BR-AUTH-195, BR-S2-NOT-02.

### US-S2-F16-002 — Obtain current transfer instructions (P1, draft)

**Student and Active Finance Staff.** Use the authorized destination and one stable reference for each invoice. Sources: P1 Q2, W. Rules: BR-S2-PAY-02, BR-AUTH-03, BR-AUTH-04.

- **AC-S2-F16-002-01 · Historical account changes** (implemented). Given one effective dormitory receiving account, when Finance changes destination with an effective time and reason, including concurrent changes, then expose only one active account at a time and retain the earlier instructions and reason for verification at the transfer time. Sources: P1 Q2. Rules: BR-AUTH-03, BR-AUTH-04.

- **AC-S2-F16-002-02 · One coherent instruction set** (implemented). Given an owned invoice with a positive posted balance and an effective receiving account with a verified static MB Bank QR, when the owner requests instructions before and after a posted installment, then return the same destination QR, the exact readable destination, the current outstanding VND and the stable invoice reference. The student enters the suggested amount and invoice reference separately. Two invoices share the QR and retain distinct references. Sources: P1 Q2 and [static MB Bank QR confirmation](plan-gate.md#static-mb-bank-qr-confirmation). Rules: BR-S2-PAY-02.

- **AC-S2-F16-002-03 · Fallback and settlement** (implemented). Given an owned invoice with a missing verified QR, a missing effective receiving account or a settled posted balance, when the owner requests instructions, then return TEXT_ONLY with readable fields, DESTINATION_UNAVAILABLE or SETTLED respectively. Reading instructions changes neither claims nor posted balances. Sources: P1 Q1 and [static MB Bank QR confirmation](plan-gate.md#static-mb-bank-qr-confirmation). Rules: BR-S2-PAY-02.

### US-S2-F16-003 — Report and withdraw my transfer (P1, draft)

**Student.** Record a transfer for review and follow its outcome without changing posted debt. Sources: P2 Q1, W. Rules: BR-S2-PAY-02, BR-AUTH-03, BR-AUTH-04, BR-AUTH-195.

- **AC-S2-F16-003-01 · Submit and retry** (implemented). Given an owned issued invoice and readable evidence with reported date, amount and bank reference, when the owner submits, retries the exact submission or reports a second distinct transfer, then create one Pending claim per distinct submission with its own reference, invoice, evidence and submission time. Return the existing claim on exact replay. Queue each new claim for Finance. Invalid data, disallowed evidence or failed ownership creates none. Sources: P2 Q1. Rules: BR-S2-PAY-02.

- **AC-S2-F16-003-02 · Pending across due date** (implemented). Given an undecided claim and positive posted debt, when the Vietnam due date ends and the next day begins, then keep the claim Pending without automatic expiry or financial effect. Mark the outstanding balance overdue only after the due date ends. Sources: P2 S. Rules: BR-S2-PAY-02.

- **AC-S2-F16-003-03 · Withdraw or race a decision** (implemented). Given an owner withdrawal and Finance decision targeting the same Pending claim, when both attempt to complete concurrently, then allow only one transition. Withdrawal retains the history, removes the claim from pending review and posts nothing. A completed decision survives a later withdrawal. Deny another student's withdrawal. Sources: P2 P3 Q1. Rules: BR-S2-PAY-02, BR-AUTH-03, BR-AUTH-04.

- **AC-S2-F16-003-05 Withdraw an owned Pending claim** (implemented). Given an owned Pending claim, when the owner withdraws it, then retain one irreversible Withdrawn decision and unchanged posted debt. Replaying the exact command returns the same decision. Sources: P2, Q1 and [Pending claim confirmation](plan-gate.md#pending-claim-contract-confirmation). Rules: BR-S2-PAY-02, BR-AUTH-03, BR-AUTH-04.

- **AC-S2-F16-003-04 · Resubmit or report after settlement** (implemented). Given a rejected or withdrawn claim, or a distinct transfer sent before the invoice became settled, when the owner reports corrected information or the already-sent transfer, then link a fresh submission to the prior claim for corrections on that same invoice, retain original outcomes and reasons, and allow a distinct already-sent transfer to enter ordinary verification after settlement. Sources: P2 P4 Q1. Rules: BR-S2-PAY-01, BR-S2-PAY-02.

- **AC-S2-F16-003-06 Submit again after withdrawal or settlement** (implemented). Given a withdrawn or rejected predecessor on the same owned invoice, or a distinct transfer already sent for a settled invoice, when the owner submits, then accept a new Pending claim and preserve the old outcome and posted balances. Sources: P2, Q1 and [Pending claim confirmation](plan-gate.md#pending-claim-contract-confirmation). Rules: BR-S2-PAY-01, BR-S2-PAY-02.

### US-S2-F16-004 — Verify actual bank receipts (P1, draft)

**Active Finance Staff.** Post independently verified funds once, even when reviewers act concurrently. Sources: P3 Q2 Q4, W. Rules: BR-S2-PAY-01, BR-AUTH-03, BR-AUTH-04, BR-AUTH-49.

- **AC-S2-F16-004-01 · Finance authority and verification** (implemented). Given an Active Finance member reviewing a claim from any building, when they compare it with independently accessed receiving-bank evidence, then permit direct confirmation only after verifying actual amount and currency, bank identity, received date, destination effective at that time and a valid single obligation. Record actor, receipt identity and confirmation time. Deny inactive Finance and an administrator holding only the administrator role. Sources: P3 Q4. Rules: BR-S2-PAY-01, BR-AUTH-03, BR-AUTH-04, BR-AUTH-49.

- **AC-S2-F16-004-02 · Unverified and exception cases** (implemented). Given a screenshot alone, verified unclaimed funds, ambiguous destination linkage or a split transfer, when Finance reviews the item, then keep an unverified claim Pending or reject it with a reason. Hold unclaimed, unidentified or split receipts in Finance exceptions until a valid single-invoice link and required claim are verified. None affects posted balances. Sources: P3 Q4. Rules: BR-S2-PAY-01, BR-S2-PAY-02.

- **AC-S2-F16-004-03 · Concurrent duplicates** (implemented). Given two confirmations of one bank transaction in its receiving account, on the same or different invoices, when requests race or replay, then commit at most one active posting and matching claim decision and balance. Leave a competing cross-invoice claim unresolved for Finance without disclosing the credited invoice to its claimant. Sources: P3 Q2 Q4. Rules: BR-S2-PAY-01.

- **AC-S2-F16-004-04 · Distinct receipts and actual amounts** (implemented). Given a 1,000,000 VND adjusted charge and two verified receipts with distinct bank identities but the same submitted reference, when Finance confirms actual amounts of 400,000 and 700,000 VND against their respective claims, then leave 600,000 outstanding after the first and 100,000 credit on this invoice after the second. Preserve positive debt on other invoices. Sources: P3 Q3 B. Rules: BR-S2-PAY-01, BR-S2-PAY-02.

- **AC-S2-F16-004-05 — Finance reads pending submissions and student evidence** (implemented). Given a current active Finance Staff member, when they list claims or open a retained student attachment, then return only Pending claims in a stable page across all buildings and privately return the requested submitted file. Deny unauthorized actors. A missing attachment returns not found. Reads do not change any posted balance. Sources: A, P2, P3 and [Finance claim reads confirmation](plan-gate.md#finance-claim-reads-contract-confirmation). Rules: BR-AUTH-03, BR-AUTH-04, BR-AUTH-49, BR-S2-PAY-02.

- **AC-S2-F16-004-06 — Finance rejects an unverified claim** (implemented). Given an active Finance Staff member and a Pending claim, when Finance submits a rejection with a reason, then commit one terminal rejection and one owner-scoped outcome without writing a posting. Remove the claim from the pending queue and preserve posted balances. Exact replay returns the retained decision. A competing withdrawal and rejection can create only one terminal decision. Sources: A, P3, P4, Q1 and [Finance rejection confirmation](plan-gate.md#finance-claim-rejection-confirmation). Rules: BR-AUTH-03, BR-AUTH-04, BR-S2-PAY-02, BR-S2-NOT-02.

### US-S2-F16-005 — Correct an erroneous posting (P1, draft)

**Active Finance Staff.** Restore the correct balances while preserving what was originally confirmed. Sources: P4 Q3 B, W. Rules: BR-S2-PAY-01, BR-AUTH-03, BR-AUTH-04.

- **AC-S2-F16-005-01 · Reverse with an explanation** (implemented). Given an erroneous posting with its original evidence and bank record available, when Finance verifies the error and reverses it, then require a reason and time, link the reversal to the original identity and posting, preserve prior actor and decision, and expose only the permitted correction to affected owners. An unexplained reversal has no effect. Sources: P4 Q3. Rules: BR-S2-PAY-01, BR-AUTH-03, BR-AUTH-04.

- **AC-S2-F16-005-02 · Eligible move or rollback** (implemented). Given a wrong-invoice posting and a verified correct obligation and its required claim, when Finance moves the receipt, including an attempt that fails between the two changes, then commit linked reversal and corrected posting under one receipt identity with both balances, or retain the entire pre-attempt state. Retry yields at most one active effect. Sources: P4 Q3. Rules: BR-S2-PAY-01.

- **AC-S2-F16-005-03 · Ineligible target** (implemented). Given a verified wrong-invoice error whose target claim or single link is missing, when Finance reverses the error, then recompute the source balance, retain the receipt in Finance exceptions with its history and zero active postings, and allow linked reposting only after both prerequisites hold. Sources: P4 Q3 Q4. Rules: BR-S2-PAY-01.

### US-S2-F16-006 — Reconcile downstream financial facts (P2, draft)

**Finance Staff, checkout reviewer and authorized report consumer.** Use the same posted balance, permitted decisions and historical evidence across services. Sources: H B N, W. Rules: BR-S2-PAY-02, BR-S2-NOT-01, BR-S2-NOT-02.

- **AC-S2-F16-006-01 · Clearance and historical reporting** (implemented). Given partial, fully paid and zero-adjusted invoices, a later adjustment or reversal, and a selected report time, when Finance supplies balance facts for checkout and reporting, then derive Unpaid, Partially Paid, Paid or Settled by adjustment from adjusted charges and net posted receipts. Keep credit and overdue separate. Use original due date, only events posted by the selected time, and preserve service period. Clearance needs all positive debts settled and final charges complete. Sources: H B S. Rules: BR-S2-PAY-02.

- **AC-S2-F16-006-02 · Scoped decision events** (implemented). Given a confirmed or rejected claim or permitted posting correction, when the outcome becomes available to notifications, then supply A with recorded time, outcome, invoice reference and allowed recipient context, excluding private bank evidence. A correction preserves the prior decision. Notice delivery or read status never changes settlement. Sources: H P3 P4. Rules: BR-S2-NOT-01, BR-S2-NOT-02.

- **AC-S2-F16-006-03 · Financial evidence and audit** (implemented). Given financial evidence and its linked audit trail, including a correction or unresolved case, when authorized Finance reviews history or a record reaches its retention boundary, then retain evidence and linked audit for at least ten years from accounting year-end and longer for applicable dependencies or unresolved cases. Preserve actor, time, reason and links. Deny unauthorized evidence access and keep raw attachments out of general audit and notice payloads. Sources: N P4. Rules: BR-AUTH-04, BR-S2-NOT-02.

### Edge cases

Compare foreign and nonexistent references, old and current receiving instructions, concurrent withdrawals and confirmations, equal reported references with distinct bank identities, and two different invoices competing for one receipt. For a correction, verify both balances before, during failure and after replay.

## Requirements

The acceptance criteria above define the backend read, command and producer contracts. Finance owns the invoice balance at every reference time. A claim belongs to one issued invoice. Several claims and distinct receipts may refer to the invoice. An actual receipt can exist without a claim in the exception list and has at most one active financial effect. Corrections link earlier and later postings. A receiving account has dated instruction history. Account identity must survive a change of instruction version.

**UI handoff** (P1, P2, P4, Q1, Q2). Consumers present readable fields and QR, labels, explanations, upload controls and permitted history. The backend supplies the corresponding facts, enforces ownership on every request, and returns instruction availability. Bank transfers and bank-record access occur externally. Automatic bank integration, refunds, credit transfer, write-off and a dedicated external dispute workflow are excluded (P3, P4, B).

## Success Criteria

One receipt produces at most one active invoice effect under replay or contention. Pending claims produce zero change in posted debt. Both sides of an eligible correction reconcile in the same committed outcome. The installment example in story 004 reconciles exactly at both report cuts. Each owner can retrieve their own allowed history after checkout and learns nothing about another owner's records. The [registry](../../docs/traceability/registry.json) links each criterion to its tests.

## Assumptions and source references

C consumes issued obligations, authenticated identity and approved-profile facts. Cross-owner dependencies, original Sprint 1 IDs and open decisions are recorded in the gate. No endpoint paths, file limits, QR encoding or database protocol are assumed approved. The source table uses the original BR IDs wherever a BR applies. W is WBS planning evidence. P, Q, A, S, B, H and N are DECISION sources for details such as deadlines, instruction history and retention that the BR text alone does not specify.

| Key | Repository path | Literal locator |
| --- | --- | --- |
| BR-S2-PAY-01 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `BR-S2-PAY-01` |
| BR-S2-PAY-02 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `BR-S2-PAY-02` |
| P1 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `PR-S2-PAY-01` |
| P2 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `PR-S2-PAY-02` |
| P3 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `PR-S2-PAY-03` |
| P4 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `PR-S2-PAY-04` |
| A | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `### 1.2 Actors and access` |
| S | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `### 1.4 Payment and settlement states` |
| H | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `## 4 Cross-process handoffs` |
| Q1 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `\| PAY-Q01 \|` |
| Q2 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `\| PAY-Q02 \|` |
| Q3 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `\| PAY-Q03 \|` |
| Q4 | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `\| PAY-Q04 \|` |
| B | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` | `\| BIL-Q05 \|` |
| N | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` | `\| NOT-Q04 \|` |
| W | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` | `2,2.07,` |
| BR-AUTH-03 | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` | `BR-AUTH-03` |
| BR-AUTH-04 | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` | `BR-AUTH-04` |
| BR-AUTH-195 | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` | `BR-AUTH-195` |
| BR-AUTH-49 | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` | `BR-AUTH-49` |
| BR-S2-NOT-01 | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` | `BR-S2-NOT-01` |
| BR-S2-NOT-02 | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` | `BR-S2-NOT-02` |
