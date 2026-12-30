# ReceiptPosting handoff v1 (C-F15 side) — AGREED

**Status:** AGREED on 2026-12-30 by C-F16 (P-1 to P-7), with C (A acting for C): [record 29](../../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md). Proposed by A acting for C (record 27, PR #242, merged). Document only; **no interface or adapter is added** — the production adapter waits for C-F16's authoritative claim/receipt records.
**Scope:** F15-remaining-tasks §1.3 item 3; T109–T119 (posted balance), T244 (F16 integration).
**Builds on:** [integration-v1.md](integration-v1.md) (`ReceiptPosting / C-F15 → C-F16`, `ReceiptPostingCommand`, `PostingResult`, receipt command constraints), [posted-balance-v1.md](posted-balance-v1.md), [external-handoff.md](external-handoff.md) §6, `PublicationWriteRepository` (Finance010/011).

## 1 What the ledger already guarantees (pinned against `main`)

| Invariant | Where enforced today |
| --- | --- |
| `RECEIPT` is signed **negative** (reduces debt), `REVERSAL` **positive**; zero amounts refused | `PublicationWriteRepository.Posting` constructor; Finance011 sign check |
| One ledger event per `(kind, source_id)` | `uq_finance_ledger_event_source` (Finance010) |
| Gapless `ledger_revision` and nondecreasing `posted_at`, allocated under the publication fence held to commit | `PublicationWriteRepositoryAdapter.publish` (fence `FOR UPDATE`, last finance tier) |
| Ledger, outcomes (NOTICE/READINESS/INTERNAL) and counters commit or roll back together | single `publish(postings, outcomes, at)` call |
| Ledger and outcomes immutable | `finance_reject_history_change` triggers |
| Per invoice: `netReceipts = −Σ RECEIPT − Σ REVERSAL`; `positiveOutstanding = max(charges − netReceipts, 0)`, `credit = max(netReceipts − charges, 0)`; negative net receipts → row `INCONSISTENT` | `PostedBalanceSql` / `PostedBalancePolicy` |
| A reference `(asOf, ledgerRevision)` never gains a later posting, whatever its service month | `PostedBalanceQuery`, `PostedBalanceQueryIT` |
| Credit on one invoice never pays another | per-invoice calculation, totals summed separately |

Not guaranteed today (receipts are synthetic in tests): the ledger cannot tell a real F16 receipt from an orphan `RECEIPT` row, because no F16 table exists for a two-way check (contrast adjustments, which `PostedBalanceSql` reconciles both ways). Decision P-6.

## 2 Finance-side contract

```java
package vn.edu.hust.dmhust.modules.finance.contract;

/** MANDATORY caller transaction; called only from C-F16 application code, never from HTTP. */
public interface ReceiptPosting {
  /** C locks guard and invoices, then calls {@code lockReceipt} once (P-2 = A), then validates and publishes. */
  PostingResult apply(ReceiptPostingCommand command, ReceiptLock lockReceipt);
}

/** Supplied by C-F16. Takes only F16's receipt/claim tier and re-checks expectedReceiptRevision; throws to roll back. */
@FunctionalInterface
interface ReceiptLock { void lockAndRecheck(UUID receiptId, String expectedReceiptRevision); }

record ReceiptPostingCommand(
    UUID actionId,                 // F16's immutable posting-action id: the idempotency key
    UUID receiptId,                // F16's canonical receipt, validated by F16 before the call
    Action action,                 // CONFIRM | REVERSE | MOVE
    Optional<UUID> sourceInvoiceId, Optional<UUID> targetInvoiceId,
    BigInteger amountVnd,          // > 0, whole VND, < 10^28
    String expectedReceiptRevision,
    Optional<UUID> correctsActionId,
    TrustedActor actor)            // accountId + checkedAt from F16's fresh FinanceActorGuard/ActorAuthorizationGuard receipt
record PostingResult(UUID actionId, UUID receiptId, long ledgerRevision, Instant postedAt,
    BalanceReference reference,    // the cut that first includes this action
    List<UUID> postingIds, Set<UUID> affectedInvoiceIds, Set<UUID> affectedStudentIds)
```

### Shapes (integration-v1, unchanged)

| Action | Requires | Ledger effect (source_id = `actionId`) |
| --- | --- | --- |
| CONFIRM | `targetInvoiceId`; no source, no `correctsActionId` | `RECEIPT −amount` on target |
| REVERSE | `sourceInvoiceId`, `correctsActionId`; no target | `REVERSAL +amount` on source |
| MOVE | distinct source and target, `correctsActionId` | `REVERSAL +amount` on source **and** `RECEIPT −amount` on target, one publication, one atomic correction |

`source_id = actionId` (not `receiptId`): a receipt can be confirmed, moved and moved back; the unique `(kind, source_id)` then stays satisfiable and every effect traces to exactly one action.

### Amount and correction rules

- **Partial reversal is allowed (P-3).** A REVERSE or MOVE amount is > 0 and at most the still-effective amount of the corrected action on its source invoice (the action's amount minus earlier reversals and moves that correct it). Over-reversal, wrong receipt, wrong source invoice or a fully superseded action → refused before any effect (409 mapping in F16's HTTP layer).
- Target invoice must be issued (exists in `finance_invoice`). **It may belong to a student other than the receipt's student, and its result may be reopened (`PREVIEW`) (P-4, both allowed).** `affectedStudentIds` then contains every invoice owner touched by the action, and each of them gets the outcomes of §4.
- Pending, rejected or withdrawn claims never reach this port.

### Replay and request identity

- Same `actionId` + same payload → the original `PostingResult` (from a Finance request row in namespace `RECEIPT_POSTING_V1`), no second ledger row.
- The fingerprint covers the stable action inputs and the actor identity: `actionId`, `receiptId`, `action`, `sourceInvoiceId`, `targetInvoiceId`, `amountVnd`, `expectedReceiptRevision`, `correctsActionId` and `actor.accountId`. It **excludes `actor.checkedAt`**: that timestamp comes from a fresh authorization receipt and changes on every invocation, so including it would turn a retry after reauthorization into a conflict instead of returning the original result. A retry still needs a fresh authorization; C checks it on every call and does not store it in the fingerprint.
- Same `actionId` + different payload → conflict, no effect.
- `expectedReceiptRevision` is compared by F16 under F16's receipt lock; C stores it in the fingerprint only.

## 3 Transaction participation and lock order

One `finance` module, one outer transaction owned by C-F16; no `REQUIRES_NEW`, no HTTP. **C locks first and calls back once (P-2 = A).**

1. F16 resolves actor (`user_account`), then `student` FK parents (FC-2 pattern), then claims its Finance request (`finance_request`).
2. F16 reads the receipt **unlocked** to learn student(s) and invoices, then calls `apply`. C takes `FinanceBillingGuard.lock(students)` for every invoice owner involved → invoice rows `FOR UPDATE` (sorted) — tiers `billing/student guard → invoice`.
3. Still inside `apply`, C calls `lockReceipt.lockAndRecheck(...)`: F16 locks its receipt/claim row(s) (tier `receipt/claim`, after invoice) and re-checks `expectedReceiptRevision`; a mismatch throws and rolls back.
4. C validates shapes/amounts against the locked ledger, then calls `publish` once (fence last) with the postings and outcomes below, and returns `PostingResult`.

## 4 Publication-cut invariants

- All postings of one action share one `ledger_revision`; a MOVE's reversal and new receipt are never visible separately.
- Outcomes in the same `publish`: `PAYMENT_CLAIM_CONFIRMED` / `PAYMENT_POSTING_CORRECTED` (NOTICE, owner student, record type/ref per A's catalog — P-5) and **one `FINANCIAL_READINESS_CHANGED` (READINESS) per affected student** (needed by D's feed and by the readiness query's freshness rule, [financial-readiness-query-v1.md](financial-readiness-query-v1.md) R-9).
- A reference captured before the action never includes it; `PostingResult.reference` is the first that does.
- Concurrent adjustment on the same invoice serializes on the invoice lock; balances at each cut stay reconciled.

## 5 Joint tests once F16 delivers (T244)

Confirm/reverse/move with real F16 records; replay and changed-payload conflict; over-reversal and wrong-invoice move refused with no rows; rollback after publish leaves ledger/outcomes/counters unchanged; receipt racing adjustment, reference capture and readiness finalization; pending claim never reduces debt; old references reproduce old balances; orphan-receipt two-way reconciliation (P-6).

## 6 Decisions needed

Answered on 2026-12-30 by C-F16, relayed by the user: [record 29](../../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md). The rules above already follow these answers.

| # | Question | Owner | Answer |
| --- | --- | --- | --- |
| P-1 | Accept `ReceiptPosting.apply` shape, `source_id = actionId`, and `PostingResult` additions (`postedAt`, `affectedStudentIds`) | C-F16 + lead | Accepted. |
| P-2 | Lock split: does C take guard+invoice locks then call back for the receipt lock, or does F16 sequence the tiers around two C calls? | C-F16 + architect | A: C locks guard and invoices, then calls back for the receipt lock. |
| P-3 | Partial reversal allowed, or only full reversal of an action? | C-F16 (BA/PO if rule unclear) | Partial reversal allowed. |
| P-4 | May a receipt post to an invoice whose result is reopened (`PREVIEW`), or to an invoice of another student? | C-F16 + C | Both allowed. |
| P-5 | NOTICE types and record type/ref for receipts, and their audit declarations | A + C-F16 | Agreed to this proposal. |
| P-6 | Add a two-way check ledger `RECEIPT/REVERSAL` ↔ F16 action rows to `PostedBalanceSql` (C reads an F16-owned Finance table in the same module) | C + C-F16 + architect | Yes. |
| P-7 | Request namespace and retention of the replay row for receipt actions | C-F16 + C | Agreed (one readiness outcome per affected student). |
