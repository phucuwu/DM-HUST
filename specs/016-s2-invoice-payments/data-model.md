# Invoice payments · proposed ERD delta

C owns the candidate records below in Finance. Table names describe a design for consumer review. No migration number or production data is reserved by this plan. Lead approval of the behavior is recorded in [the design review](design-review.md#lead-review-record).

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
| Posting actions and active pointer (004, 005) | Immutable action UUID, receipt FK, invoice FK, claim FK, actual amount, actor, posted time, optional original action FK and mandatory correction reason for reversal/repost. Composite FK enforces claim/invoice match. Each action references exactly one ledger event, with matching source/action, invoice and kind. Reversal refers to the currently active positive receipt effect on the same receipt, checked under lock; prevent a second reversal of the same original. Corrections may form a chain. Pointer PK = receipt ID, with unique action FK constrained to that receipt. Delete pointer on reversal; insert target on eligible repost. A move uses distinct source and target actions under the same committed correction and publication revision. |
| Evidence, audit and events (003, 006) | Reuse private `finance_evidence` content, digest and length checks and immutable history from 016. Candidate changeset replaces the media constraint in 000 with kind-specific rules preserving existing meter kinds. Student upload is one JPEG, PNG or readable unencrypted PDF up to 5,242,880 bytes. Bank-extract format/size need separate review. Qualify evidence by purpose and owning claim/receipt/exception, with a unique attachment binding. Keep bytes out of logs, notices, email, audit and general invoice reads. Reuse platform `audit_event` and correction links through AuditRecorder plus Finance outcome streams. Coordinate audit event UUID linkage with A. |

The query derives adjusted charges, net receipts, due, credit and overdue from Finance's posted reference. Keep balance and display state out of claim and receipt tables. Assess the due date through an injected Clock in Asia/Ho_Chi_Minh. Store recorded/posted instants in UTC at ledger precision. Keep the bank-reported date separate. Retain financial evidence and linked audit at least ten years from accounting year-end, extended for unresolved balances, disputes and dependencies. No deletion by upload age.

## Migration review

1. Coordinate the next free Finance prefix on integration HEAD. Add independent entities in FK order, then indexes, constraints and append-only protections with one schema change per new changeset. Keep existing applied checksums. Use the existing master Finance include and validate order against notification. Serialize the canonical key via database uniqueness; reject conflicting concurrent writes even when both requests initially see no existing receipt.
2. Test empty PostgreSQL through the production master. Test an actual pinned S1 master with representative account, profile, room assignment and audit rows, then upgrade through the *entire* current master. Also test pre-F16 data with issued invoices, adjustments and meter evidence. Compare original IDs, invoice references, balances, source content, audit links and Liquibase checksums before and after. Existing ledger rows must not acquire fabricated claim or receipt identities.
3. Run Liquibase validation, Hibernate schema validation and a second application start without new changes. Compare actual PK, FK, unique, check, index and trigger definitions across upgrade and fresh databases. Reuse D's room_assignment and residency_stay and platform audit tables. F16 requires no new assignment table or backfill of bank credentials. Build JPA entity mappings only under Finance infrastructure after contract freeze.
