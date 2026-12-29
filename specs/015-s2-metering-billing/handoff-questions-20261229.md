# S2-F15 handoff questions (2026-12-29): contracts C must publish

A acts for C (record 27, PR #242, merged). Each question carries a code that points to its proposal document in `specs/015-s2-metering-billing/contracts/`:
R = `financial-readiness-query-v1.md`, G = `generated-obligation-guard-v1.md`, P = `receipt-posting-handoff-v1.md`, AU = `finance-audit-catalog-proposal.md`, B = `billing-batch-read-prerequisites.md`.
Write the answer after `==>`. While a question is unanswered, its contract stays PROPOSED.

## D (2.05, residency)

Answered by D on 2026-12-30: `backend/docs/reviews/sprint2/28-approval-record-s2-f14.md`.

**R-1.** Stay scope for the financial readiness query (C-10): (A) D passes `stayId`, the revision and the charge period; or (B, proposed) C reads `ResidencyFactsPort` (#233) itself, with the stay revision D expects, to verify the revision and derive the months?
==> B. C reads `ResidencyFactsPort` with the stay revision D expects, verifies the revision and derives the months.

**R-2.** Must a month that is only "reserved" (an `Allocated` segment, before check-in) have an ISSUED/NO_CHARGE result? A stay with no segment at all (no-show, cancelled before check-in): treat it as having no months (debt check only), or refuse?
==> Yes, a month that is only reserved needs a final result, and `NO_CHARGE` satisfies it. A held place is never billed (record 26, Q9-C-3), so C must record `NO_CHARGE` for such a month; otherwise the clearance stays PENDING. A stay with no segment: refuse. A clearance opens only at a recorded checkout, so such a stay never reaches the query.

**R-3.** Does D agree to the rule: any financial change for the student after the reference point → `FINANCE_INCOMPLETE`; and when finalizing FINAL, D takes the reference point **after** acquiring the student's `FinanceBillingGuard`?
==> Agreed, both parts.

**R-4.** Accept `hasPositivePostedDebt` as `Optional<Boolean>` and the method `readyFor(expectedStayRevision)`?
==> Agreed.

**R-5.** The query takes no actor parameter (D checks authorization itself before calling), unlike D's C-10 line, which says "trusted actor". Agreed?
==> Agreed by D: D authorizes before the call. The lead's answer is still needed.

**R-6.** May D (or the staff UI) see the list of unfinalized months, or only the `UNRESOLVED_FINAL_CHARGES` block group?
==> Only the `UNRESOLVED_FINAL_CHARGES` category (AC-S2-F14-006-05).

**G-4.** D's room transfers and allocation corrections use `FinanceBillingGuard` plus the adjustment flow and do not call `GeneratedObligationGuard`. Agreed?
==> Agreed.

## Housing owner

**G-1.** Who calls `GeneratedObligationGuard` (housing, or D per FC-6 / Q9-LD-3), and which housing changes must call it (rent, room type, capacity)?
==>

**G-2.** Accept the proposed signature (adding `roomTypeIds`, the conflicting rooms/types, and `financeRevision`)?
==>

**G-6.** Is the effective time an instant or a business date, and is it mapped to months in Vietnam time?
==>

**G-7.** Does housing need the list of conflicting invoices, or only `allowed` and the blocked months?
==>

## Lead / architect

**G-3.** Race protocol between housing changes and invoice issue: (a)+(c) as proposed, or (b) add a room lock row on the Finance side (needs a changeset, G6)?
==>

**G-5.** A NO_CHARGE month can become positive after a price change: block the change, or only flag it for recalculation?
==>

**R-7.** How is a month marked "unfinalized" when a source correction has been accepted but has not yet reopened the result?
==>

**R-8 / G-8.** Agree to add indexes (`finance_outcome(owner, stream)`, the room-type/student path of invoice lines) through an approved changeset if measurements show it is slow?
==>

**B-1.** Store preparation batches in a dedicated pair of immutable tables `finance_billing_batch` / `finance_billing_batch_case`, with the changeset reviewed under G6?
==>

**B-2.** `batchId` stays the same when the same request is replayed; a new preparation for the same month is a new batch. Agreed?
==>

**B-5.** After issue or reopen, does GET batch show the state at preparation time (with a `stale` flag) or the current results?
==>

**B-6.** Is batch retention the same as for financial records (at least 10 years)?
==>

## A (2.08, audit), with the lead

**AU-1.** Approve the event names, `target_type` and payloads in §2 (`READING_IMPORT_ACCEPTED`, `TARIFF_SCHEDULED`, `TARIFF_AMENDED`, `TARIFF_CANCELLED`, `INVOICE_ISSUED`, `MONTH_RESULT_NO_CHARGE`, `CHARGE_ADJUSTED`)?
==>

**AU-2.** Bring meter events (`METER_CREATED/ASSIGNED/REPLACED`) and reading corrections (`READING_CORRECTED`, `MONTH_RESULT_REOPENED`) into Sprint 2?
==>

**AU-3.** `actorRole` = `FINANCE_STAFF`, taken from the most recent authorization check?
==>

**AU-4.** Rejected or failed Finance commands: write no audit entry (proposed), or is a REJECTED-recording mechanism needed that works inside the caller's transaction?
==>

**AU-5.** `AuditEntry` trims leading and trailing whitespace from the reason; Finance stores it verbatim. Accept this difference?
==>

**AU-6.** Linking to the UUID of the original audit event: L-a (the recorder returns the UUID; needs a platform change and a changeset), L-b (A provides a lookup contract), or L-c (proposed: do not use `correctsEventId`; link through the target and origin id)?
==>

**AU-7.** Declare `INVOICE_ISSUED` / `CHARGE_ADJUSTED` in `AuditDeclarations` in the same PR as C's audit emission?
==>

**B-3.** Who may read a batch: every active Finance Staff member (proposed), or only the person who prepared it?
==>

## C-F16 (payments)

**P-1.** Accept `ReceiptPosting.apply`, `source_id = actionId`, and the extra `PostingResult` fields (`postedAt`, `affectedStudentIds`)?
==>

**P-2.** Lock order: C locks the guard and invoices and then calls back so F16 locks the receipt, or F16 orders the layers around two calls to C?
==>

**P-3.** Allow partial reversal, or only reversal of a whole action?
==>

**P-4.** May a payment be posted to an invoice whose result is currently reopened (PREVIEW), or to another student's invoice?
==>

**P-5 / AU-8.** Notification type, record type/ref and audit declarations for payment events?
==>

**P-6.** Add a two-way check between `RECEIPT/REVERSAL` ledger rows and F16's action records to `PostedBalanceSql`?
==>

**P-7 / R-9.** Replay namespace and retention for payment actions; each action publishes one `FINANCIAL_READINESS_CHANGED` event per affected student. Agreed?
==>

## Frontend lead (with the lead)

**B-4.** Extend the `Batch` DTO with `billingMonth`, `preparedAt`, `stale` and a per-case `state`?
==>
