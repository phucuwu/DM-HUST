# Approval record: answers to the S2-F15 question sheet, 2026-12-30

**Type:** answers relayed by the user (A, who does C's S2-F15 work under record 27) on 2026-12-30, by filling the `==>` slots of the untracked question sheet `ask-s2-f15.md` at the repository root and then saying in chat:

> "đã chốt @ask-s2-f15.md full câu hỏi, hãy tiếp tục"

("all questions in ask-s2-f15.md are settled, continue").

**Who answered.** Asked in chat who gave the answers, the user chose: "Đúng vai từng mục" ("the role named in each section"). Each answer below is therefore recorded as the answer of the role that heads its section of the sheet, relayed by the user. The role letters are the identities the lead assigned (record 07). Nothing here is an AI agent's approval.

**Clarifications given in chat on 2026-12-30**, verbatim, for answers that did not pick one option:

| Question | Sheet answer | Clarification in chat |
| --- | --- | --- |
| P-2 | "Đồng ý" | "A: C khoá trước" (C locks first) |
| P-4 | "Có" | "Cả hai" (both: a reopened PREVIEW result, and another student's invoice) |
| Q-1, R-7 | "Agent đề xuất" | "Duyệt luôn đề xuất" (approve the agent's proposal). The proposals are the agent's wording, written out in [Q-1](#q-1-acceptance-criteria-that-become-ready) and [R-7](#r-7-a-correction-that-has-not-reopened-its-results) and shown to the user in chat on 2026-12-30. A later record can revise them. |

**Questions and sources:** the sheet's questions restate `specs/015-s2-metering-billing/remaining-evidence-review-metering-20261229.md` §1.4 (Q-1 to Q-11), `handoff-questions-20261229.md` (R, G, P, AU, B), `benchmark-15k-procedure-and-results-20261229.md` §B-1 (JIT-1), `consumer-and-retention-evidence-20261229.md` (RET-1 to RET-3, CON-1), `correction-building-blocks-20261229.md` "Still open for Section 2.3" (ROLL-1) and record 28 (C-R0 to C-R3). All are on `main` at `50192d3e`.

**Numbering:** `29-` follows `28-approval-record-s2-f14.md`, the highest number on any remote branch on 2026-12-30.

## Answers

### Lead / PO

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| Q-1 Which F15 ACs become `ready`; which G2/G4/G6/G9 verdicts apply | "Agent đề xuất", then "Duyệt luôn đề xuất" | The proposal in [Q-1](#q-1-acceptance-criteria-that-become-ready) is approved. |
| Q-3 Technical limits in `validation-limits.json` (5 MiB JSON, 50,000 CSV rows, 500 manual rows, 128/1000 code points) | "Có" | Accepted. |
| Q-5 Make one-electricity/one-water-meter-per-room a database constraint | "Không" | No. The application check (`MeterAssignmentPolicy`) stays the enforcement. No changeset. |
| Q-6 Non-blocking anomaly review note (AC-S2-F15-002-07, Q18) | "B" | Blocking exceptions plus a corrected resubmission are enough. No review-note field is built. |
| ROLL-1 Allow correcting the closing observation of a retained rollover | "A" | Build it in Sprint 2. A schema change, if needed, still needs a G6 verdict. |
| CORS-1 `DMS_CORS_ALLOWED_ORIGINS` set in every deploy environment | "Đúng" | Confirmed. |

### Lead + A: performance (AC-S2-F15-008-05)

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| Q-11 / Q08 Reference environment (4 vCPU / 8 GiB, 5 warm-ups, 20 samples, p95 ≤ 3 s): which machine, who measures | "Máy A, A đo" | A's machine; A measures. |
| JIT-1 How to remove the JIT cost | "A" | `SET LOCAL jit = off` in the posted-balance read transaction. |
| R-8 / G-8 Add indexes by a reviewed changeset if measurement shows a need | "Có" | Yes. Each changeset still needs G6. |

### Lead + A + frontend: Finance HTTP

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| Q-2 Accept the Finance wire contracts (DTOs, error codes, limits) and the opt-in properties | "Có" | Accepted. The sheet answer names no environment or date for switching properties on, so rollout timing stays with the lead. |
| B-4 Extend the `Batch` DTO with `billingMonth`, `preparedAt`, `stale` and per-case `state` | "Có" | Yes. |
| Q-4 F15-TR-01 (cancelled versus zero tariff) | "Đóng" | Closed. |

### Lead + A: retention and evidence

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| RET-1 Direct evidence read by UUID for active Finance staff satisfies AC-S2-F15-010-04 | "A" | It satisfies the AC. |
| RET-2 Soft links without FK | "A" | A future archive or disposal job treats them as hard dependencies. No FK or registry is added. |
| RET-3 Retention clock and `retention_held` workflow in Sprint 2 | "Không cần" | Not needed in Sprint 2. |
| CON-1 A ships a new `NoticeKind` before C publishes a new outcome kind | "Đồng ý" | Agreed release order. |

### C (A acting for C, record 27): D's answers on the readiness query

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| C-R0 C agrees to D's answers in record 28 (R-1 to R-6, G-4) | "Có" | C agrees. The readiness contract is agreed by C and D, except R-5, which still needs the lead. |
| C-R1 Where option B gets the stay bounds `from`/`to` | "A" | They are added to the query signature, and D passes them. |
| C-R2 Billing preparation must produce `NO_CHARGE` for a month with only an `Allocated` (held) segment | "Chấp nhận" | Accepted, for Section 2.2. |
| C-R3 R-5 (no actor parameter) waits for the lead | (blank) | Still open. |

### Housing owner: `GeneratedObligationGuard`

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| G-1 Who calls the guard | "housing" | Housing calls it. Which housing changes must call it is not stated; the proposal's list (rent, room type, capacity) is the working assumption until housing confirms. |
| G-2 Proposed signature (adds `roomTypeIds`, conflicting rooms/types, `financeRevision`) | "Có" | Accepted. |
| G-6 Effective time | "instant, quy ra giờ VN" | An instant, mapped to months in Vietnam time. |
| G-7 Conflicting invoices or only `allowed` and blocked months | "cần danh sách hóa đơn xung đột" | Housing needs the list of conflicting invoices. |

### Lead / architect

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| G-3 Race protocol between housing changes and invoice issue | "như đề xuất" | (a)+(c) as proposed. No Finance room-lock row. |
| G-5 A NO_CHARGE month would become positive after a price change | "chặn thay đổi" | Block the change. |
| R-7 How a month is marked unfinalized after an accepted correction that has not reopened its results | "agent đề xuất", then "Duyệt luôn đề xuất" | The proposal in [R-7](#r-7-a-correction-that-has-not-reopened-its-results) is approved. |
| B-1 Dedicated immutable tables `finance_billing_batch` / `finance_billing_batch_case` | "Đống ỳ" (read as "Đồng ý") | Agreed. The changeset still needs G6. |
| B-2 Replay keeps `batchId`; a new preparation is a new batch | "Đồng ý" | Agreed. |
| B-5 GET batch after issue or reopen | "kết quả hiện tại" | Shows the current results, not the state at preparation. |
| B-6 Batch retention equal to financial records (at least 10 years) | "Không" | No. |

### A (2.08, audit) + lead

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| AU-1 Event names, `target_type`, payloads (`READING_IMPORT_ACCEPTED`, `TARIFF_SCHEDULED`, `TARIFF_AMENDED`, `TARIFF_CANCELLED`, `INVOICE_ISSUED`, `MONTH_RESULT_NO_CHARGE`, `CHARGE_ADJUSTED`) | "đồng ý" | Approved. |
| AU-2 Meter events and reading-correction events in Sprint 2 | "có" | Yes. |
| AU-3 `actorRole` = `FINANCE_STAFF` from the latest authorization check | "đồng ý" | Agreed. |
| AU-4 Rejected or failed Finance commands | "A" | No audit entry. |
| AU-5 `AuditEntry` trims the reason; Finance stores it verbatim | "có" | Accepted. |
| AU-6 Link to the original audit event | "L-c" | No `correctsEventId`; link through target and origin id. |
| AU-7 Declare `INVOICE_ISSUED` / `CHARGE_ADJUSTED` in `AuditDeclarations` in C's emission PR | "đồng ý" | Agreed. |
| B-3 Who may read a batch | "A" | Every active Finance Staff member. |

### C-F16 (payments): `ReceiptPosting`

| Question | Answer (verbatim) | Meaning |
| --- | --- | --- |
| P-1 `ReceiptPosting.apply`, `source_id = actionId`, extra `PostingResult` fields | "Có" | Accepted. |
| P-2 Lock order | "Đồng ý"; in chat "A: C khoá trước" | C locks the guard and invoices first, then calls back so F16 locks the receipt. |
| P-3 Partial reversal | "Đảo ngược 1 phần" | Partial reversal is allowed. |
| P-4 Post to an invoice whose result is reopened (PREVIEW), or to another student's invoice | "Có"; in chat "Cả hai" | Both are allowed. |
| P-5 / AU-8 Notification type, record type/ref and audit declarations for payment events | "Đồng ý" | Agreed to the proposal in `receipt-posting-handoff-v1.md`. |
| P-6 Two-way check between `RECEIPT/REVERSAL` ledger rows and F16 action records in `PostedBalanceSql` | "Có" | Yes. |
| P-7 / R-9 Replay namespace, retention, one `FINANCIAL_READINESS_CHANGED` per affected student per action | "Đồng ý" | Agreed. |

## Q-1 acceptance criteria that become ready

Agent's proposal, approved by the Lead/PO answer above. It moves an AC to `ready` only where every finding in its `blocked_by` list is settled by this record or by an earlier recorded decision, or where the AC was `draft` only for want of wording approval. It does not mark any AC `implemented`; that needs the evidence reconciliation of task list §1.1 and real CI results.

| AC | From | To | Why |
| --- | --- | --- | --- |
| AC-S2-F15-001-02, 002-02, 002-03, 002-04 | `draft` | `ready` | Their only blocker was the missing approval of the derived wording. |
| AC-S2-F15-001-01, 001-03, 001-05 | `blocked` (F15-P00-07) | `ready` | The Finance operations exist and the route matrix of PR #252 covers them; Q-2 accepts the wire and permission contracts. |
| AC-S2-F15-002-01, 002-05, 002-06, 003-01 | `blocked` (F15-P00-08) | `ready` | Q-3 accepts the limits and Q-5 keeps the room/utility cardinality in the application; the cutoff choice (spec Q3) was already selected. |
| AC-S2-F15-002-07 | `blocked` (F15-P00-08) | `ready` | Q-6 = B: the review is the blocking exception and the corrected resubmission, with the acceptance trail kept. No non-blocking note. |
| AC-S2-F15-010-01 | `blocked` (F15-P00-06) | `ready` | AU-1 to AU-7 agree the Finance audit catalog and its linkage. |
| AC-S2-F15-010-03 | `blocked` (F15-P00-10) | `deferred` | RET-3: no retention clock or `retention_held` workflow in Sprint 2. |

Three ACs whose findings this record settles still cannot be `ready`, because each cites a BR that is a draft in the registry, and the checker refuses an AC on a draft BR without the BA's confirmation. Their wording is approved here; they wait only for the BA:

| AC | From | To | Waits for |
| --- | --- | --- | --- |
| AC-S2-F15-003-03 | `draft` | `blocked` | BA confirmation of BR-RT-01 |
| AC-S2-F15-010-02 | `blocked` (F15-P00-06) | `blocked` | BA confirmation of BR-S2-NOT-01 (CON-1 and the replay evidence of PR #254 settle F15-P00-06 for it) |
| AC-S2-F15-010-04 | `blocked` (F15-P00-07, F15-P00-10) | `blocked` | BA confirmation of BR-S2-NOT-02 (RET-1 = A and the route matrix settle the findings) |

So 13 ACs become `ready` and one `deferred`; 36 are `blocked`. Besides the three above, they wait on residency and housing producers (F15-P00-01, F15-P00-02), the rounding review (F15-P00-03), batch issuance (F15-P00-04) or ledger, F16 and clearance work (F15-P00-05, F15-P00-06). The contracts this record agrees (readiness, obligation guard, receipt posting, batch) unblock their design, not the ACs themselves.

**Gate verdicts.** G4 (accepted specification) passes for the 13 ACs listed as `ready` above. This record gives no G2, G6 or G9 verdict: a new Finance changeset (B-1 batch tables, R-8 indexes, ROLL-1 lineage if it needs one) still needs the architect's G6, and G9 needs the human reviewers of each PR.

## R-7 a correction that has not reopened its results

Agent's proposal, approved by the Lead/architect answer above.

- **No intermediate state.** The correction workflow (task list §2.3) accepts a source correction and reopens or invalidates every affected result in the same guarded transaction. So no committed state exists where a correction is accepted and its results are not yet reopened.
- **What readiness sees.** A reopened result is a `PREVIEW` result. `FinancialReadinessQuery` reports a month whose required result is `PREVIEW` as `UNRESOLVED_FINAL_CHARGES`. No separate "unfinalized" flag or table is added.
- **Until the workflow exists.** The public correction route stays disabled, and the internal command of PR #250 has no caller. So the case cannot arise on `main`.

## Effect

- The readiness query contract (`financial-readiness-query-v1.md`) is agreed by C and D, except R-5 (lead). C implements it with the stay bounds in the signature (C-R1).
- The obligation guard (`generated-obligation-guard-v1.md`), receipt posting (`receipt-posting-handoff-v1.md`), batch read prerequisites (`billing-batch-read-prerequisites.md`) and audit catalog (`finance-audit-catalog-proposal.md`) are agreed as answered above.
- G-1 names housing as the caller but not the list of housing changes; R-5 is open.
- No changeset is approved by this record.
