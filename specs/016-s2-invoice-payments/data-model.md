# Invoice payments · proposed ERD delta

C owns the candidate records below in Finance. Table names describe a design for consumer review. The delivered tables and changelog numbers are in [Applied order](#applied-order). Lead approval of the behavior is recorded in [the design review](design-review.md#lead-review-record).

## Existing schema

The Finance Liquibase prefix at the planning baseline ends at 018. Changeset 007 already gives an issued invoice a unique immutable reference and one month result. Its owner comes from that result. Use that reference on every installment. Finance 010 makes ledger events immutable and unique by (kind, source_id) and (ledger_revision, event_ordinal). Finance 011 assigns negative signs to receipts and positive signs to reversals. This ledger uniqueness identifies a posting action. The bank identity needs its own constraint.

```mermaid
erDiagram
    FINANCE_MONTH_RESULT ||--o| FINANCE_INVOICE : issues
    FINANCE_INVOICE ||--o{ PAYMENT_CLAIM : receives
    PAYMENT_CLAIM ||--|{ CLAIM_EVENT : records
    FINANCE_EVIDENCE ||--o| PAYMENT_CLAIM : supports
    RECEIVING_ACCOUNT ||--o{ INSTRUCTION_VERSION : identifies
    RECEIVING_ACCOUNT ||--o{ BANK_RECEIPT : receives
    BANK_RECEIPT ||--o{ POSTING_ACTION : authorizes
    PAYMENT_CLAIM ||--o{ POSTING_ACTION : substantiates
    POSTING_ACTION ||--|| FINANCE_LEDGER_EVENT : publishes
    BANK_RECEIPT ||--o| ACTIVE_POSTING : applies
    POSTING_ACTION ||--o| ACTIVE_POSTING : points_to
    BANK_RECEIPT o|--o{ RECEIPT_EXCEPTION : investigates
```

The posting-action relationship covers receipt and reversal ledger events. Other ledger kinds keep their original sources. Many historical actions may refer to one receipt. One active pointer per receipt describes the current effect.

## Candidate records and constraints

| Record | Identity, links and integrity |
| --- | --- |
| Receiving account and effective instructions (002) | Stable UUID for one bank destination, independent of beneficiary changes and instruction versions. Agree bank/account identity mapping with Finance before schema freeze. A version stores bank, beneficiary, destination, effective instant, reason, actor and recording time. Serialize rotation using one dormitory-wide Finance guard. Represent the timeline as append-only starts unique across the dormitory, with each interval ending at the next start. Resolve the old version just before the boundary and the new version at the boundary. Permit an empty timeline before authorized setup. No synthetic account on upgrade. |
| Claim and claim event (001, 003) | UUID, required FK to issued invoice, immutable submitted date, positive reported amount, student-reported reference, one private attachment FK, session-derived submitter, UTC submission time and optional parent claim FK. Enforce same invoice for resubmission via composite parent FK; check prior outcome under lock. Many distinct claims per invoice. Record initial Pending and at most one terminal decision with actor, time, reason on rejection. Withdrawn, Rejected and Confirmed remain terminal. No expiry column or background timeout. Race through a conditional Pending update and unique terminal event. |
| Receipt and verified proof (004) | UUID, required stable receiving-account FK and exact bank canonical text with unique composite key. Preserve case, separators and leading zeros with deterministic exact comparison. Neither submitted reference, file hash nor invoice belongs in the key. Record bank date/precision, verified credited currency/amount, verifier, verified time and private single-transaction extract. Use exact positive whole VND below 10^28 for posting, validate before binding NUMERIC(28,0) to prevent implicit rounding. Source currency alone and ambiguous account/date remain unposted. Support an observation without a canonical ID in the exception list. |
| Exception (004, 005) | UUID, scoped Finance-only proof, reason, recorded time/actor, optional receipt FK, optional proposed invoice/claim. Preserve opening and resolution history. Unclaimed verified receipt can have no claim or invoice. Ambiguous/split observations cannot create posted actions. Verify real evidence and a single matching Pending claim under lock before resolving to a posting. |
| Posting actions and active pointer (004, 005) | Immutable action UUID, receipt FK, invoice FK, claim FK, actual amount, actor, posted time, optional original action FK and mandatory correction reason for reversal/repost. Composite FK enforces claim/invoice match. A confirmation or reversal requires one matching ledger row. F15 ReceiptPosting v1 publishes both legs of a MOVE under one immutable action ID and revision. The reversal leg refers to the previous invoice and the receipt leg to the target invoice. Both must match action, kind, amount, actor and posting time. Reversal refers to the currently active positive receipt effect on the same receipt, checked under lock; prevent a second reversal of the same original. Corrections may form a chain. Pointer PK = receipt ID, with unique action FK constrained to that receipt. Delete pointer on reversal; insert target on eligible repost. A move returns distinct source and target ledger IDs for the shared action and publication revision. |
| Evidence, audit and events (003, 006) | Reuse private `finance_evidence` content, digest and length checks and immutable history from 016. Candidate changeset replaces the media constraint in 000 with kind-specific rules preserving existing meter kinds. Student upload is one JPEG, PNG or readable unencrypted PDF up to 5,242,880 bytes. Bank-extract format/size need separate review. Qualify evidence by purpose and owning claim/receipt/exception, with a unique attachment binding. Keep bytes out of logs, notices, email, audit and general invoice reads. Reuse platform `audit_event` and correction links through AuditRecorder plus Finance outcome streams. Coordinate audit event UUID linkage with A. |

The query derives adjusted charges, net receipts, due, credit and overdue from Finance's posted reference. Keep balance and display state out of claim and receipt tables. Assess the due date through an injected Clock in Asia/Ho_Chi_Minh. Store recorded/posted instants in UTC at ledger precision. Keep the bank-reported date separate. Retain financial evidence and linked audit at least ten years from accounting year-end, extended for unresolved balances, disputes and dependencies. No deletion by upload age.

## Migration review

1. Coordinate the next free Finance prefix on integration HEAD. Add independent entities in FK order, then indexes, constraints and append-only protections with one schema change per new changeset. Keep existing applied checksums. Use the existing master Finance include and validate order against notification. Serialize the canonical key via database uniqueness; reject conflicting concurrent writes even when both requests initially see no existing receipt.
2. Test empty PostgreSQL through the production master. Test an actual pinned S1 master with representative account, profile, room assignment and audit rows, then upgrade through the *entire* current master. Also test pre-F16 data with issued invoices, adjustments and meter evidence. Compare original IDs, invoice references, balances, source content, audit links and Liquibase checksums before and after. Existing ledger rows must not acquire fabricated claim or receipt identities.
3. Run Liquibase validation, Hibernate schema validation and a second application start without new changes. Compare actual PK, FK, unique, check, index and trigger definitions across upgrade and fresh databases. Reuse D's room_assignment and residency_stay and platform audit tables. F16 requires no new assignment table or backfill of bank credentials. Build JPA entity mappings only under Finance infrastructure after contract freeze.


### Applied order

F15 reached `main` first with `023-finance-payment-receipt-action.xml`, which creates `finance_payment_receipt` and `finance_payment_posting_action` ([payment-action-minimal-v1](../015-s2-metering-billing/contracts/payment-action-minimal-v1.md)). F16's changelogs had never run on `main`, so they are renumbered after it, and F16 extends the shared action table instead of creating its own.

| Changelog | Adds | Needs |
| --- | --- | --- |
| `024-finance-payment-claims.xml` | claim, claim evidence, claim decision | `finance_invoice` |
| `025-finance-receiving-instructions.xml` | receiving account, instruction versions | |
| `026-finance-receiving-qr.xml` | static QR per instruction version | 025 |
| `027-finance-bank-receipt-verification.xml` | bank receipt, exception, resolution; `claim_id`, `reason` and the derived `invoice_id` on `finance_payment_posting_action`; the active pointer | 023, 024, 025 |
| `028-finance-posting-corrections.xml` | one successor per claim posting; a correction reason with visible text | 027 |

| Shared record | How F16 uses it |
| --- | --- |
| `finance_payment_receipt` | Same ID as its `finance_bank_receipt`. An unclaimed bank receipt has no student, so this row is written at the first confirmation, with the student of that claim. It is immutable: after a move or a new confirmation for someone else it still names the first student. Ownership is read from the invoices, never from this column. |
| `finance_payment_posting_action` | CONFIRM fills the target invoice, REVERSE the source, MOVE both. `invoice_id` is generated from them (target, else source), so the composite foreign key still proves that the claim belongs to the invoice. |
| `claim_id`, `reason` | Null on an action that has no claim, so the rows F15 may already hold stay valid. With a claim, REVERSE and MOVE need a reason and CONFIRM has none. |
| `expected_receipt_revision` | `UNPOSTED_V1` for a confirmation, the ID of the active action for a correction. F15's own caller counts actions instead. No receipt is posted through both. |
| Rows without a bank receipt | Student payment history needs a bank receipt for every action. No route on `main` writes an F15 action without one, so none is expected. Before the merge, check that `finance_payment_posting_action` is empty in production. If it is not, the history of those students answers 503 until the rows are handled. |
| `uq_finance_posting_correction_successor` | Covers actions with a claim only. The F15 posting contract allows several partial reversals of one action; F16 always corrects the whole amount. |

### Lock schedule

Every payment command takes its locks in this order and skips the steps it does not need.

| Step | Lock | Taken by |
| --- | --- | --- |
| 1 | Actor account, with the permission checked again | all writes |
| 2 | The student's account, then the student row, both shared; several students in key order | claim, withdrawal, confirmation, rejection, correction, exception with a claim |
| 3 | `finance_request` replay row of the F16 command | all writes |
| 4 | F15 replay row, billing guard, then invoices, in key order | confirmation, correction |
| 5 | Receiving instruction rotation | confirmation, exception with a complete proof, instruction change |
| 6 | Open exception | confirmation from an exception |
| 7 | Bank receipt and posting receipt; a correction also locks the active pointer | confirmation of a kept receipt, correction |
| 8 | Claim, with Pending checked again | claim that follows an earlier one, withdrawal, rejection, confirmation, move |
| 9 | Publication fence | confirmation, rejection, correction |

Step 2 comes before step 9 because every notice references the student's account. A command that first reached that account under the publication fence would hold up all Finance publication while the account is being changed.

A claim submission locks its invoice at step 4 without the F15 steps. An exception that names a claim takes a foreign key lock on that claim. A reversal does the same on the original claim, after step 9; that claim is already Confirmed, so no other command waits for a later lock while it holds it. A new bank receipt is serialized by its unique account and bank code. The action row is inserted last, under the locks on the receipt and its invoices.

## Constraint mapping for migration review

The student Pending claim slice uses Finance migration `024-finance-payment-claims.xml`. It separates the private attachment, submitted claim and terminal decision into `finance_payment_claim_evidence`, `finance_payment_claim` and `finance_payment_claim_decision`. Each claim references exactly one attachment by its ID. The predecessor FK binds both IDs to the same invoice. An absent decision represents Pending; a decision row has a unique claim key. All three records are append-only under the existing Finance history trigger. This preserves the applied metering evidence checks and existing rows. The JDBC adapter uses the caller transaction and rereads the claim after acquiring its lock to observe a concurrent terminal decision.

| Task | Canonical fields and proposed constraint |
| --- | --- |
| T012 | `ReceivingAccount.id` is stable across versions. `InstructionVersion.effectiveAt` is globally unique and gives the inclusive start; the next start is the exclusive end. Serialize increases on the rotation guard. |
| T018 | `PaymentClaim.invoiceId` references an issued invoice. `PaymentClaim.parentClaimId` is nullable and, when present, the composite FK proves equal invoice and the handler verifies an eligible terminal predecessor. `ClaimEvent.status` has one initial Pending event and at most one terminal event. `Evidence.kind` selects the accepted media profile, and `Evidence.sizeBytes` equals retained bytes. A student upload is exactly one attachment up to 5,242,880 bytes. Replace the old media check with an appended kind-specific constraint while preserving meter kinds. |
| T024 | `BankReceipt.receivingAccountId` is a required stable-account FK. Together with exact `BankReceipt.canonicalBankId` it forms a unique key. `BankReceipt.creditedAmountVnd` is a positive integer below 10^28 before JDBC binding. `BankReceipt.receivedDate` preserves the Vietnam date. Nullable `BankReceipt.receivedAt` stores only a bank-evidenced instant consistent with that date. `ReceiptException.receiptId` may be null for a provisional observation. `PostingAction.claimId` and `PostingAction.invoiceId` match by composite FK. `ActivePosting.receiptId` is the primary key and references the canonical receipt. |
| T029 | `PostingAction.correctsActionId` links a correction to the original action on the same receipt. `PostingAction.reason` is required for a correction. `ActivePosting.actionId` is unique and belongs to the same receipt. A closed exception preserves the original evidence and resolution history. |

Under the reviewed lock order, reserve the command replay key in the early finance_request tier. Serialize exact claim lookup and insertion using the invoice row. Serialize absent receipt identity creation with a unique composite insertion at the receipt tier. On a competing insert, restart or use a conflict-safe acquisition and re-read before any effect. The F15 posting seam receives the reserved action context and must not reserve an earlier request lock again. Pin the final SQL order with F15 and the lead before migration.
