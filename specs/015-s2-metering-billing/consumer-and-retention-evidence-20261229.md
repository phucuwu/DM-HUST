# S2-F15 consumer and retention evidence (2026-12-29)

Scope: `F15-remaining-tasks.md` section 1.4, items 2 and 3, done by A for C under the delegation in record 27 (`backend/docs/reviews/sprint2/27-approval-record-s2-f15.md`). Base: `main` at `f9bf06ca` (measured there), later rebased onto `cb3991f0`, which adds documentation commits only and no `backend/src` change. Branch: `test/s2-f15-benchmark-consumers`.

This is an evidence inventory. It changes no production code, no task checkbox in `tasks.md` and no AC status in the registry. Every AC named here stays `blocked`. Where this document proposes a tick, a reviewer or the lead makes the decision. No approval or review ID is invented.

## 1. Outcome-consumer evidence (T090, T096, T130, T134, T137)

### 1.1 What C publishes today

| C command | Ledger effect | Notice stream (`FinancialOutcomeFeed`, read by A) | Readiness stream (`FinanceReadinessChangeFeed`, read by D) | Source |
| --- | --- | --- | --- | --- |
| Issue positive result | `ORIGINAL` posting at revision R | `INVOICE_ISSUED`, record `INVOICE`/invoice ID, recipient = student | `FINANCIAL_READINESS_CHANGED` | `BillingIssueWriteRepositoryAdapter.issue` |
| Issue complete NO_CHARGE result | `NO_CHARGE_RESULT`, amount 0, no invoice | **none** | `FINANCIAL_READINESS_CHANGED` (record `MONTH_RESULT`) | same |
| Posted adjustment | `ADJUSTMENT` posting; `finance_adjustment` row | `CHARGE_ADJUSTED`, record `ADJUSTMENT`/adjustment ID | `FINANCIAL_READINESS_CHANGED` | `ManageAdjustmentHandler` |
| Preview save/reopen | `RESULT_STATE_CHANGED`, amount 0 | **none** | `FINANCIAL_READINESS_CHANGED` | `MonthResultWriteRepositoryAdapter` |
| F16 receipt/claim | not delivered | `PAYMENT_*` kinds are mapped by A but not produced by C | not delivered | none: F16 dependency |

Each publication is one transaction under the fence row lock. Postings, outcomes, stream positions and the fence revision commit or roll back together. Outcome rows are immutable (trigger `immutable_finance_outcome`) and deduplicated by `uq_finance_outcome_recipient` / `uq_finance_outcome_no_recipient` on (source, source revision, type, audience[, recipient]).

### 1.2 Evidence table

| Guarantee (AC) | Evidence on `main` (A or C test) | New in this branch | Gap left open |
| --- | --- | --- | --- |
| Stable event ID and position per outcome; gapless ordered positions per stream (006-06, 010-02) | C: `ChargeHistorySchemaIT#concurrentPublishersWaitForCommitAndAllocateGaplessStreamPositions` (TC-S2-F15-006-863), `#outcomeStreamsHaveSeparatePositionsAndNullRecipientIsDeduplicated` (860), `OutcomeFeedReadRepositoryAdapterTest` (867, 868) | `FinanceOutcomeDeliveryReplayIT` re-reads the notice feed of a **real** issuance and adjustment: same IDs, positions and order each time; reading after position N returns exactly the later event | none for C's feed |
| Publication is atomic; a failed publication leaves no outcome (006-06) | C: `ChargeHistorySchemaIT#publicationRollsBackLedgerCountersAndOutcomesTogether` (862), `BillingIssueWriteRepositoryIT#callerFailureRollsBackAllNewResultsLinesLedgerAndFence`, `#serverCalculatedIssueRollsBackReplaysAndSerializesDuplicateRequests` (810) | none | none for the writer; the real batch issue route is not delivered (section 2.2 of the task list) |
| Retried issuance or adjustment creates no second logical outcome (006-06) | C: `BillingIssueWriteRepositoryIT#positiveAndZeroResultsPostAtomicallyAndRerunCannotRewriteTheOriginal` (973), `#linkedAdjustmentCommandReplaysRollsBackAndPreservesHistoricalBalance` | `FinanceOutcomeDeliveryReplayIT`: a replayed adjustment request leaves every C row (fence, ledger, outcome, invoice, adjustment, results) byte-for-byte unchanged | none |
| Duplicate delivery gives one notice (010-02, BR-S2-NOT-01) | A: `FinanceNoticeCreationIT#everyFinanceKindGivesOneNoticeForItsOwnerOnly` (polls twice, synthetic outcomes); `ReminderPostedBalanceIT#twoRunsOnCsLedgerGiveOneNoticePerOccurrence` | `FinanceOutcomeDeliveryReplayIT`: on C's real outcomes, A's consumer position is rewound after the successful poll, so both events are delivered again. A re-reads both, and the notice and delivery counts stay unchanged. Each notice keys on C's event ID | none |
| Failed delivery leaves posting and balances intact (010-02) | none before this branch: A's tests did not fail a delivery against C's real ledger | `FinanceOutcomeDeliveryReplayIT`: A's poll fails after writing notices (delivery store failure). A rolls back to zero notices and keeps its position. C's state digest and posted balance are unchanged, and the retry delivers exactly the two notices | delayed delivery is covered only as "unread feed rows stay"; no timing SLA exists |
| Read state does not alter invoice or balance (010-02) | A's notice tests cover read state only inside 2.08 | `FinanceOutcomeDeliveryReplayIT`: `markRead` in A leaves C's digest, the balance page at the pinned reference and the feed unchanged | none |
| NO_CHARGE and readiness changes produce no student invoice notice (006-06, 010-02) | A: `FinanceNoticeCreationIT` ignores the READINESS and INTERNAL streams on synthetic outcomes. C: `PublicationWriteRepositoryAdapterTest#internalResultPublicationNeverReferencesAnInvoiceOrCarriesMoney` (995) | `FinanceOutcomeDeliveryReplayIT`: a real NO_CHARGE result in the same issuance gets readiness events but no notice-feed event and no notice row | none |
| Report and reminder consumers read one cut (008-05, A's F17-006) | A: `DebtReportPostedBalanceIT`, `ReminderPostedBalanceIT` on C's real `PostedBalanceQuery` | `PostedBalanceQueryPerformanceIT` (performance group, not CI): at 15,000 invoices, A's `ReadDebtReportHandler` makes one capture call and one report call (two SQL statements) and reconciles exactly | the 3 s budget; see the benchmark document |
| Real F16 receipt outcomes (`PAYMENT_*`), production batch issue | none | none | wait for F16 and section 2.2 of the task list |

New test: `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/acceptance/FinanceOutcomeDeliveryReplayIT.java#failedRepeatedAndReadDeliveriesLeaveIssuanceAdjustmentAndBalancesIntact`. Method tags: `AC-S2-F15-010-02`, `AC-S2-F15-006-06`, `BR-S2-NOT-01`. Registry: `TC-S2-F15-010-141`. The brief asked for IDs 1401–1499, but `trace.py` accepts at most three digits (`TEST_RE`), so this uses 141. It runs in the default `verify` (about 40 s).

Missing C-side guarantee this closes: before this branch, nothing tested a consumer failure against C's **real** issuance and adjustment writers to show that C's ledger, outcomes and balances stay unchanged. The other new assertions only strengthen existing coverage, which used synthetic outcomes.

### 1.3 Finding for the lead (no code change)

- **CON-1 (low).** `ManageNoticeHandler.toNotice` logs and skips an outcome of unknown kind, then advances the position past it. A kind C adds later is lost for notices unless A ships the mapping first. This is A's documented behaviour (`FinanceNoticeCreationIT` covers `INVOICE_VOIDED`), not a C defect. The order of release matters: A's `NoticeKind` must ship before any new C notice kind.

## 2. Evidence dependency inventory (T131, T132, T135, T136, T137)

### 2.1 Retained records and their links

| Record | Table(s) | Immutable in the database | Links it depends on (FK = enforced; soft = value only) | Retrieval path and purpose |
| --- | --- | --- | --- | --- |
| Private evidence bytes | `finance_evidence` | yes: `immutable_finance_evidence` blocks UPDATE of facts and DELETE (016); `retention_held` stays mutable | FK actor → `user_account` | `GET /api/finance/evidence/{id}` (metadata) and `/content` (bytes), Finance actor only, digest-verified, `no-store`, `nosniff`, attachment; purpose = `kind` |
| Import file and staging | `finance_import`, `finance_import_accepted_row` | accepted rows: trigger. `finance_import` head: no trigger (state moves STAGED→ACCEPTED/INVALID; application-level immutability, `ImportRepositoryIT`) | FK `source_reference` → evidence; FK `parent_import_id` (resubmission); FK accepted row → reading revision | import read routes (Finance) |
| Readings | `finance_reading` (head), `finance_reading_revision` | revisions: trigger; head pointer mutable by design | FK revision → evidence, → source correction; FK reading → import | reading read routes; correction snapshot reader checks purpose `READING_SOURCE` |
| Meters, assignments, tariffs | `finance_meter`, `finance_meter_assignment(_revision)`, `finance_tariff(_revision)` | revisions: triggers; heads mutable | FK → evidence (meter, assignment), → source correction (assignment revision, tariff revision) | meter/assignment/tariff read routes |
| Correction origin | `finance_source_correction` | yes: trigger | FK evidence must be `CORRECTION` kind and not later than the correction (adapter check); `source_id` is soft (the corrected reading/tariff/assignment ID) | via adjustment history and correction reads |
| Result and invoice basis | `finance_month_result(_revision)`, `finance_invoice`, `finance_invoice_line` | revisions, invoice, lines: triggers; result identity trigger (015) | FK invoice → basis revision and result; FK line → `room`, `room_type`. **Soft**: line `assignment_revision`, `rent_revision`, `reading_revision`, `tariff_revision`, `basis_refs_json`, revision `basis_json` | invoice list/detail (decoded v1 line basis; unsupported formats fail safe), billing-result detail/history |
| Postings | `finance_ledger_event`, `finance_adjustment` | yes: triggers | FK ledger → invoice, actor; FK adjustment → invoice, source correction. **Soft**: ledger `source_id` (cross-checked against the adjustment in both directions by the balance SQL; the receipt source belongs to F16 and has no table yet) | `PostedBalanceQuery`, adjustment history |
| Outcomes | `finance_outcome` | yes: trigger | FK owner/recipient → `user_account`, `corrects_event_id` → outcome. **Soft**: `source_id`, `record_ref` | `FinancialOutcomeFeed` and `FinanceReadinessChangeFeed`: IDs, kind, record type/ref, time; no amounts or bytes |
| Financial reference | `finance_financial_reference` | yes: trigger | none beyond the revision/as-of values | balance-reference route |
| Request replay | `finance_request` | response immutable, DELETE rejected | FK actor | internal replay |
| Audit | platform `audit_event` | platform rules | **No Finance mutation emits audit yet** (T129/T133 open, waiting on A and the lead). A's debt-report export audit records reference, filters, row and student counts and the fingerprint only | A's audit-history viewer |

### 2.2 No raw bytes in projections

| Projection | Fields | Bytes or private payload? | Evidence |
| --- | --- | --- | --- |
| Notice feed `OutcomeEvent` → A `notice` row | event ID, kind, student, record type/ref, time, corrects | none | `OutcomeEvent` record shape; `FinanceNoticeCreationIT`; `FinanceOutcomeDeliveryReplayIT` |
| Readiness feed `ReadinessEvent` | event ID, student, revision, time | none (no amounts, no invoice IDs) | `ReadinessEvent` record shape |
| `BalanceRow` / A's debt report and CSV | invoice ref, student, month, due date, amounts | amounts only, no evidence or basis | `PostedBalanceQueryIT`, `DebtReportPostedBalanceIT` |
| A's debt-report export audit | reference, filters, counts, fingerprint | none | `ManageDebtReportExportHandler.values` |
| Invoice detail | decoded line basis | unsupported or private retained basis is withheld (fails safe) | `FinanceInvoiceReadHttpIT#unsupportedPrivateRetainedBasisFailsSafelyAndOpenApiPublishesBothReadRoutes` |
| Evidence metadata | ID, kind, MIME, size, SHA-256, actor, time | no bytes; bytes only from `/content` | `FinanceEvidenceHttpIT#privateMetadataAndVerifiedDownloadRemainAvailableAcrossFinanceActors` |

### 2.3 Retention dependency checklist (for review)

Mark each item as a reviewer. "Evidence" names the test or constraint that holds today; "Open" names what must happen before the AC can close.

- [x] Evidence bytes and facts cannot be rewritten or deleted (trigger 016; `EvidenceHistorySchemaIT`).
- [x] Source corrections, reading/assignment/tariff revisions, result revisions, invoices, lines, ledger, adjustments, outcomes, financial references and request responses are append-only (triggers; `ChargeHistorySchemaIT`, `MeteringHistorySchemaIT`, `InvoiceSchemaIT`, `SourceCorrectionRepositoryIT`, `FinancialReferenceSchemaIT`, `RequestRepositoryIT`).
- [x] Deleting a referenced evidence row, invoice, room or room type is blocked by FKs with the default NO ACTION rule, in addition to the triggers.
- [x] A historical reference reproduces its original balances after later postings (`PostedBalanceQueryIT`; `DebtReportPostedBalanceIT`; the 15k benchmark at revision 75 against 94).
- [x] Consumer projections carry no evidence bytes (section 2.2).
- [x] Evidence retrieval checks the Finance actor and verifies the digest; corrupt or missing evidence never returns bytes (`FinanceEvidenceHttpIT#missingAndCorruptEvidenceNeverBecomeSuccessfulMetadataOrBytes`).
- [ ] **RET-1 Open (decision).** AC-S2-F15-010-04 says to "retrieve evidence only through its authorized owner record". Today any active Finance actor can fetch any evidence UUID directly. There is no check that the caller reached it through the owning reading, correction or import. The lead and A must decide whether a direct UUID read by Finance staff satisfies the AC.
- [ ] **RET-2 Open (decision).** Soft links have no FK: invoice-line revision strings and `basis_refs_json`, `finance_source_correction.source_id`, ledger `source_id`, outcome `source_id`/`record_ref`. Today the immutability of both ends keeps them resolvable. A future archive or disposal job must treat them as hard dependencies, or an FK/registry must be agreed (needs G6 and a changeset).
- [ ] **RET-3 Open (decision, F15-P00-10).** No retention clock exists: nothing records "ten years from accounting year-end" or extensions for unresolved balances or disputes. Only `finance_evidence.retention_held` exists, and no permission or workflow sets it. Archive and disposal are out of scope here.
- [ ] **RET-4 Open (dependency).** Receipt, claim and dispute links wait for F16 records.
- [ ] **RET-5 Open (dependency).** Finance mutation audit (T129/T133) and the source-to-original audit UUID link wait on A and the lead's catalog (task list 2.6).
- [ ] **RET-6 Open (note).** A purges notices after 12 months (S2-F17 AC-009). That deletes only `notice`/`notice_delivery`. `finance_outcome` stays, so C's outcome is not lost when the notice expires. Reviewers should confirm that the notice copy is not a retained financial record.
- [ ] **RET-7 Open (note).** Mutable head tables (`finance_import` state, `finance_reading`/`finance_meter`/`finance_meter_assignment`/`finance_tariff` current pointers, `finance_month_result` state) have no DELETE trigger. FKs from their immutable revisions or children block deletion in practice, but no test asserts it.

## 3. Proposed task ticks (for the reviewer; not applied)

| Task | Proposal | Reason |
| --- | --- | --- |
| T090 | **Keep open** | Needs real HTTP and the production batch issue route; the writer-level evidence above is partial |
| T096 | **Keep open** | Vertical slice depends on 2.1/2.2 sources and the batch route |
| T130 | **Partly evidenced; keep open** | `FinanceOutcomeDeliveryReplayIT` proves the PostgreSQL failure/replay/read-state scenario on C's real writers. The task also asks for real HTTP permission/CSRF cases and an F16 receipt outcome, which do not exist yet |
| T134 | **Keep open** | No production change was needed for the tested scenario; the slice still depends on T097/T108/T119 |
| T131 | **Keep open** | RET-3 (retention clock) and RET-4 are undecided |
| T132 | **Keep open** | RET-1 decision; audit (RET-5) absent |
| T135, T136 | **Keep open** | Depend on T131/T132 and the decisions above |
| T137 | **Keep open** | Reconciliation needs the G2/G4/G6/G9 reviews; this document is its input for US-010 |

Every AC stays `blocked`: AC-S2-F15-006-06, 010-02, 010-03 and 010-04. The registry gains one test link only.

## 4. How to rerun

From `backend/`:

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=FinanceOutcomeDeliveryReplayIT,FinanceNoticeCreationIT,DebtReportPostedBalanceIT,ReminderPostedBalanceIT,ChargeHistorySchemaIT,EvidenceHistorySchemaIT
```
