# Minimal F16 receipt and posting-action tables v1 (A, for review)

**Status:** PROPOSED for column review. Authority: [record 31](../../../backend/docs/reviews/sprint2/31-approval-record-s2-f15.md) (members' delegation; G6 PASS by the architect through A for "one immutable table of payment actions plus a minimal receipt table to lock"; the columns are reviewed in this PR). Builds on [receipt-posting-handoff-v1.md](receipt-posting-handoff-v1.md) (P-1 to P-7, record 29).
**Scope:** only what F15 needs: the real `ReceiptLock`, an application command that records the action and calls `ReceiptPosting.apply` in one transaction, the P-6 two-way check and the joint tests (§5 of the handoff). No HTTP route, no claim, no bank evidence, no receiving account: F16's student and staff workflow stays with C-F16. The F16 draft PRs (#244 to #281) were read for naming only and are not changed.

## 1 Tables (`finance/023-finance-payment-receipt-action.xml`)

Numbered 023 because 019 to 022 are used by open F16 and F15 branches.

### `finance_payment_receipt` (immutable)

| Column | Type | Rule |
| --- | --- | --- |
| `id` | uuid PK | the canonical receipt; `ReceiptPostingCommand.receiptId` |
| `student_account_id` | uuid NOT NULL FK `student(account_id)` | the student the receipt belongs to; its FK parent is locked first (FC-2) |
| `amount_vnd` | numeric(28,0) NOT NULL | 0 < amount < 10^28; caps the receipt's net confirmations |
| `recorded_by` | uuid NOT NULL FK `user_account(id)` | actor that recorded the receipt |
| `recorded_at` | timestamptz(6) NOT NULL | finite, UTC |

Trigger `immutable_finance_payment_receipt` (`finance_reject_history_change`, SQLSTATE 23514).

**Revision and state are derived, not stored.** The receipt row never changes. Its revision is the number of its posting actions, as a decimal string (`"0"` for a new receipt); every action row is inserted while the receipt row is held `FOR UPDATE`, so a caller holding an older revision sees another count. Its confirmed net is `Σ CONFIRM − Σ REVERSE` of its actions (a MOVE is net zero). Keeping the receipt immutable avoids a mutable revision column under the history trigger.

### `finance_payment_posting_action` (immutable)

| Column | Type | Rule |
| --- | --- | --- |
| `id` | uuid PK | `actionId`; every ledger row of the action carries it as `source_id` |
| `receipt_id` | uuid NOT NULL FK `finance_payment_receipt(id)` | |
| `kind` | varchar(16) NOT NULL | `CONFIRM`, `REVERSE`, `MOVE` |
| `source_invoice_id` | uuid FK `finance_invoice(id)` | REVERSE, MOVE |
| `target_invoice_id` | uuid FK `finance_invoice(id)` | CONFIRM, MOVE |
| `amount_vnd` | numeric(28,0) NOT NULL | 0 < amount < 10^28 |
| `corrects_action_id` | uuid | REVERSE, MOVE; composite FK `(receipt_id, corrects_action_id)` → `(receipt_id, id)`, so a correction stays on its receipt |
| `expected_receipt_revision` | varchar(128) NOT NULL | the revision the caller held, non-blank |
| `actor_id` | uuid NOT NULL FK `user_account(id)` | |
| `ledger_revision` | bigint NOT NULL | ≥ 1; the action's single ledger revision (`PostingResult`) |
| `posted_at` | timestamptz(6) NOT NULL | finite; the ledger posting time |

`UNIQUE (receipt_id, id)`; shape check = the `ReceiptPostingCommand` shapes (CONFIRM: target only; REVERSE: source and correction; MOVE: distinct source and target and a correction; never a self-correction). Partial indexes on `target_invoice_id`, `source_invoice_id` (P-6 per-invoice lookups) and `corrects_action_id` (still-effective amount). Trigger `immutable_finance_payment_posting_action`.

**Difference from the drafts.** The F16 drafts (#281) use `finance_payment_posting_action` with one `invoice_id` and a `claim_id` per row, a MOVE as two rows, and a mutable active-pointer table. The agreed handoff (P-1) makes a MOVE one action with both postings under one `source_id`, so this table has a source and a target column. The names `amount_vnd`, `actor_id`, `posted_at`, `corrects_action_id` follow the drafts; C-F16 can add `claim_id`, `reason` and its bank receipt identity with new changesets.

## 2 Command and lock order

`application/payment/ManagePaymentActionHandler#post(ReceiptPostingCommand) -> PostingResult`, one `TransactionTemplate` (REQUIRED; joins a caller transaction):

1. Unlocked discovery: the receipt's student, the owners of the source/target invoices. Unknown receipt → `CONFLICT RECEIPT_POSTING_CONFLICT`.
2. `user_account` (actor) `FOR KEY SHARE`, then every `student` FK parent `FOR KEY SHARE` in key order (FC-2).
3. `ReceiptPosting.apply(command, lock)`: replay row → billing guard → invoices → `lock` → validation → publication (fence last).
4. `lock` (the real `ReceiptLock`): receipt row `FOR UPDATE`; revision ≠ `expectedReceiptRevision` → `CONFLICT RECEIPT_REVISION_CONFLICT`; a CONFIRM beyond the receipt's amount → `CONFLICT RECEIPT_POSTING_CONFLICT`.
5. After `apply`: insert the action row with the result's `ledger_revision` and `posted_at`. A replay (C returns the original result without calling `lock`) writes nothing and requires the existing action row.

Any refusal or a later rollback of the caller leaves ledger, outcomes, counters, the replay row and the action row unchanged.

## 3 P-6 two-way check

`PostedBalanceSql.basis()` (posted balance, invoice snapshot and adjustment-at reads) marks an invoice row `INCONSISTENT` when, inside the cut:

- a RECEIPT or REVERSAL ledger row has no action with the same id, actor, revision and posting time and the matching invoice and amount (RECEIPT: target, `amount = −signed`; REVERSAL: source, `amount = signed`), or
- an action with `ledger_revision ≤ :revision` and `posted_at ≤ :asOf` lacks its RECEIPT on the target or its REVERSAL on the source.

Same one-cut and JIT-off reads as before; a reference captured earlier still excludes later actions. The still-effective amount (P-3) now finds earlier corrections from the action rows instead of the replay JSON.

## 4 Test fixtures

Fixtures that post synthetic receipts straight to the ledger record the matching action through `finance/support/PaymentActionTestRows` (`mirrorLedger`, `record`), so their balances stay complete. `ReceiptPostingIT` records the action F16 would record after each non-replay `apply`.

## 5 Open

- Column review of §1 by C-F16 and the architect (G6 covers the tables).
- Receipt creation has no production writer here: F16's verification flow creates receipts.
- `PostedBalanceQueryPerformanceIT` (group `performance`) was not rerun; its dataset now mirrors actions.
