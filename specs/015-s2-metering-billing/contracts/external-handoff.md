# F15 offered dependency contracts — p08-selected-1

Normative selected refinements: [integration-v1.md](integration-v1.md) and [implementation-resolutions.md](../implementation-resolutions.md). Earlier generic signatures below are contextual shorthand; use integration-v1.md exact shapes. Acceptance and implementation still pending.

**State:** C-owned revised offer after reading merged main,11 pending PRs and D/B designs. [upstream-review.json](../upstream-review.json) pins exact commits. No pending PR code was merged. Substantive decisions in an upstream record are distinguished from a delivered Java implementation and a signed C/D/A interface revision.

## 1 Current dependency DAG and existing reusable ports

finance→identity.contract/platform. accommodation→finance.contract, student.contract, housing.contract/application.contract. housing→finance.contract only for the offered finance/history guard pattern; finance never imports housing/accommodation. notification→finance.contract/identity.contract and its own platform helpers. The StudentLabels display enrichment is A-owned; C's monetary query returns stable studentAccountId, never invents a name or drops debt when a label is unknown.

Use merged `identity.contract.AccountStatusQuery.find/findAll` for classification/active facts, with max1000 IDs per bulk call; inactive billed student is not debt-free. Do not create the former duplicate BillingSubjectFactsPort. Its lock variants supply account state ONLY, not fresh roles/session; `StudentEligibility.eligibleForAccommodation()` is not billing eligibility and must not erase Allocated/no-show/history/debt rules. The merged role/permission HTTP mechanisms remain; fresh re-authorization across contention waits/retries uses the proposed A ActorAuthorizationGuard v1 in P08 Q06, still requiring actual acceptance/delivery, no foreign identity SQL or claim that AccountStatusQuery refreshes roles.

PR53 `AccommodationScope.of` and `lockedOf` belong to housing, not finance. D verifies its own scope; if scope-sensitive writes need a lock it occurs at the early staff_building_assignment tier, never called from C after finance guards. P08 Q04 selects D lockedOf for writes at the early tier and snapshot for reads; D integration remains pending.

## 2 Global lock order — merged constitution §V controls

`role` → `user_account` → `student` → `staff_building_assignment` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` → shared per-student advisory key → D accommodation rows → finance tiers → publication fence → `assignment_outcome_sequence` → notification rows/job locks.

Skip unused tiers and sort keys within a tier. Finance refinement: billing/student guard → meter → room/utility → assignment/tariff → student-month → invoice → receipt/claim → publication fence. The outer idempotency claim is at finance_request AFTER early account/student/scope tiers, not directly after actor lock if another earlier student/scope lock is still needed. Nested ports reuse the outer transaction/context and never acquire an earlier tier later. C does not create a duplicate shared student advisory-lock implementation; coordinate D's offered TransactionKeyLock C-14 when required.

Only writers acquire publication fence FOR UPDATE, last among finance tiers, held to commit. Snapshot query ports below take NO row/advisory locks and allocate NOTHING. A notification transaction may hold its own last-tier position/job locks while reading C; it must never wait for a C fence or invoke a C command/ack callback.

Reuse PR61 `platform.persistence.ContentionRetry` once merged: original+2 attempts after rollback,100/300ms, default DB lock_timeout5000ms/statement_timeout30000ms,409 CONCURRENT_RETRY. No C helper or SET LOCAL25s override. Outer caller-owned transaction cannot be partly retried. PR61 is code on an unmerged PR, so it is not a local implementation dependency until an approved base contains it.

## 3 C ↔ D — stable stay, billing guard, snapshot facts

`stayId` is the stable UUID PK of D's `residency_stay` spanning transfer/continuation; not the initial room_assignment ID. D decision C-2 is recorded on its pinned remote branch, not a table C may clone or modify.

| Offered port / developer owner | Inputs→outputs | Transaction, freshness, failure | Required cross-owner proof |
| --- | --- | --- | --- |
| `FinanceBillingGuard.lock(studentAccountIds)` / C producer,D consumer | sorted complete student UUID set→guard ownership only, no money/profile payload | MANDATORY outer transaction; takes C billing guards AFTER D's shared key/assignment/stay/clearance rows; hold until commit/rollback. D takes guard before applying a residency mutation. C writes use same guards. No D query callback that locks D rows. | late checkout/transfer vs issue; no deadlock; missing producer means dependent integration blocked, not fake |
| `ResidencyFactsPort.readFacts(ids,period,knownRevision)` / C declares,D implements | stable student/stay/room IDs→effective CheckedIn/arrival/departure/transfer/correction facts, recorded times, coverage and stay revision | snapshot-only,no lock/no mutation. C issues under its billing guard then reads fresh D facts. Missing/inconsistent source explicit incomplete; no fabricated empty stay. | midnight/overstay/late correction; revision mismatch; invalid coverage holds batch |
| `FinancialReadinessQuery.evaluate(trustedContext,studentId,stayId)` / C→D | debt-present predicate (nullable if financial source unknown), sourceComplete,finalChargesComplete, three blocking categories, finance reference/revision, stable IDs | D holds early identity/scope/shared student key and D rows before query; query joins caller transaction and takes no earlier D/A locks. Finalize under billing guard/fresh source check; C does not transition D state. | not-yet-due and cross-building debt block; other-invoice credit/Pending claim do not clear; failure→pending |

Three D categories exactly reflect BA-9: `POSITIVE_POSTED_BALANCE`, `UNRESOLVED_FINAL_CHARGES`, `FINANCE_INCOMPLETE`. Detailed Finance diagnostics remain C-owned internal/public Finance API, not D staff data. Core positive debt is still calculated per invoice then summed across all student dormitory invoices; D's projection uses the resulting predicate rather than exposing a money total. Accommodation Staff sees only D clearance state (PENDING/FINAL/VOID), blocking categories and reference time: no amounts, invoice IDs/lines, bank or receipt data. This explicit refinement of two unaccepted F15 draft ACs is logged in upstream-reconciliation.md; no approved historical AC was silently replaced.

## 4 C → A and D feeds — separate gapless public streams

`FinancialOutcomeFeed.readAfter(long position,int limit)` serves A,limit1..200. `FinanceReadinessChangeFeed.readAfter(long position,int limit)` serves D,limit1..100. Both are pure committed snapshot reads: no lock,ack,write,side effect or source callback. Return events ascending and `highestPosition` = last RETURNED position, or input cursor when empty; never the global maximum beyond a limited page. Each stream has its own transactional counter under the publication fence, so filtering notice-only events does not create gaps in D's stream. Never use PostgreSQL sequence for gapless/rollback/commit order.

A event shape mirrors the reviewed substance of OutcomeEvent: `position long,eventId String,kind String,studentAccountId UUID,recordType String,recordRef String,recordedAt Instant,Optional<String> correctsEventId`. It carries no amount,free-text reason,bank/file content or receipt detail. A owns notices and must add Finance NoticeKind/CHECK/wiring when C actually delivers the port; PR60 currently implements B/D notices and explicitly defers Finance/report integration. Proposed mappings: INVOICE_ISSUED and INVOICE_ADJUSTED (C-F15); PAYMENT_CLAIM_CONFIRMED/PAYMENT_CLAIM_REJECTED/PAYMENT_POSTING_CORRECTED (C-F16). No internal no-charge or readiness event automatically becomes a student notice. Publish an event/audit mapping to A for gap detection.

D event shape: `position,eventId,studentAccountId,financeRevision,recordedAt,correctsEventId?`, with kind `FINANCIAL_READINESS_CHANGED` and no money. It includes changes after FINAL. D reads outside its business locks, then handles each event in a separate D transaction in global order, dedup eventId; a pending result can become FINAL when ready; an already FINAL clearance receives ONE review item, never auto-reopened by either side. C outages do not change D state. No source→D synchronous callback or non-durable after-commit event as the only signal.

No feed pruning or acknowledged_at update/producer checkpoint callback in Sprint2. Consumers own cursors. Before future cleanup, retain until every relevant consumer passed, or an explicit CURSOR_EXPIRED result must cause D to re-evaluate every PENDING clearance once and reconstruct checkpoint; do not silently jump. No new deletion workflow is authorized here.

Reuse PR58 platform.scheduling infrastructure when accepted, but D's per-event writes cannot run inside A-style SingleRunJobs transaction holding a last-tier job lock before earlier D tiers. P08 Q04 selects per-event transactions without an outer last-tier job transaction to reconcile D C-16; C does not implement D's scheduler.

## 5 PostedBalanceQuery v1 — no producer locks in consumer reads

Offer `captureReadReference(asOf)→BalanceReference(asOf,ledgerRevision)` as a pure snapshot of the committed publication row; no FOR SHARE/UPDATE or reference insert. Read the cut and rows in one statement (or a fixed pre-captured immutable cut). Financial writes serialize counter allocation and ledger/outcome writes under publication fence held through commit. An in-flight writer is omitted by snapshot rather than awaited; repeated old cut can never gain it later. postedAt remains accepted financial posting time, not an invented physical-commit timestamp. P08 Q07 selects logical-cut interpretation and exact DTOs in integration-v1.md; actual consumer freeze remains required; do not claim a logical cut proves physical wall-clock commit visibility.

`readAt(BalanceReference,filters,afterInvoiceKey,limit)` returns issued-invoice-only stable rows (invoice UUID/reference,studentAccountId,billingMonth,dueDate,original/net-adjusted/adjusted charges,net confirmed receipts,positive outstanding,separate credit), source status/coverage/revision, exact totals on the same cut and optional next key. Internal report bulk may bound15000 rows; public HTTP pagination remains20/max100. Status OUTSTANDING(default)/SETTLED/CREDIT/ALL, consistent inclusive reference and Vietnam overdue boundary. `dueOn(date,reference)` and `firstOverdueOn(date,reference)` supply positive-debt eligibility for A reminders; no Pending claim deduction or current debt used for a historical request.

These read ports touch only C-owned financial data; no locking identity/student label enrichment while A holds notification locks. A enriches display labels via its own StudentLabels adapter in batches<=1000; missing labels cannot erase a monetary row/debt. StudentLabels code exists in the unmerged account stack, not main; unknown/rejected-profile label handling and amount JSON encoding require A handoff review. BigInteger whole-VND internal math preserves precision; C HTTP decimal strings and A's integer-valued report JSON are separate contracts, not an excuse to edit frontend.

C HTTP POST /balance-references may persist an opaque UUID for interactive repeats in its OWN command transaction; it is not callable from A's notification transaction. The internal BalanceReference value is stored with A's own report/cursor, not inserted into C as a consumer-side effect. No REQUIRES_NEW while consumer holds last-tier locks. Incomplete sources yield explicit status/null authoritative totals and partial known amounts; no reconciled zero/default success.

Performance commitment is recorded upstream at F17 record13 C-1: approximately15000 invoices/3000students/5months within3s for C query. This is a target, NOT measured; the concrete reference environment/cold-warm/p95 protocol is selected in P08 Q08 and awaits consumer acceptance, then T141/T142 real PostgreSQL proof. A owns overall report/CSV target and fingerprint/REPORT_CHANGED/REPORT_INCOMPLETE behavior.

## 6 Other producer/consumer contracts and actual delivery state

Housing historic type/rent inputs still require the offered `EffectiveHousingFactsPort` snapshot and generated-obligation guard. D is explicitly assigned housing C-06 RoomCapacityLock/C-17 RoomDirectoryQuery and a future history query in its plan; those do not already implement billed-period rent. Do not ask again who owns accepted C-06/C-17, P08 Q09 proposes D for the historical adapter and fixes the guard/facts offer; actual assignment acceptance/code remains absent. Housing scheduling holds earlier room/type locks before C guard; C never calls a locked housing query after finance tiers.

F16 ReceiptPosting remains same finance module/same outer transaction and sorted student→invoice→receipt→publication, no module cycle. Pending/rejected/withdrawn claims never reduce balances. F16 real integration is not claimed from C-offered interface text.

`FinanceRetentionHolds` is a snapshot source-deletion policy query only; it does not replace feed cursor retention. Reuse platform.audit with Finance context from PR59/60, actor role/effective time/corrects link and metadata-only changes. A owns `/api/audit-history?domain=FINANCE` and gap viewer; C emits audit and resource history, no duplicate generic finance audit viewer. C-owned evidence now BYTEA, independently following PR55's bounded private-file persistence pattern; do not call student ProfileEvidence for Finance files or inherit its Student/B scope.

## 7 Selected resolutions and admission

Use [implementation-resolutions.md](../implementation-resolutions.md) and [integration-v1.md](integration-v1.md) for all11 selected proposals and signatures; [questions-before-implementation.md](../questions-before-implementation.md) preserves original questions with dispositions, not old questions about unsupported S2 IDs, unknown stay identity, whether to auto-reopen FINAL, or S3 credentials. Main already supplies checker/source baseline. PR61 supplies selected catalog/retry but has not merged; PR58/59/60 supply shared features pending review. F15 needs its own accepted AC/G2/G6 and actual producer/consumer revisions. No production fake, no stale-authorization claim, no source-lock command or A/D internals edit. Source review records absent from main are pinned evidence, not files fabricated into backend/docs.

## 8 Proposed producer/audit mapping for A review

All rows are offered mappings, not registered NoticeKind values or delivery claims. AuditContext uses domain FINANCE and existing platform AuditEntry; sensitive reason/evidence content stays in authorized resource history. Event ID and correctsEventId refer to real immutable producer events.

| Producer action | Notice kind / stream | Audit / readiness effect |
| --- | --- | --- |
| Original invoice commit | INVOICE_ISSUED / NOTICE | Metadata-only invoice creation; READINESS change in same transaction |
| Linked adjustment commit | INVOICE_ADJUSTED / NOTICE | Source correction and original invoice references; READINESS change, original immutable |
| Accepted reading/tariff/residency correction invalidates final-charge completeness | No automatic student notice / INTERNAL | Source-correction audit; READINESS event when readiness facts change |
| Whole batch NO_CHARGE result | No student invoice notice / INTERNAL | Result audit and READINESS event if final-charge coverage changes |
| Confirmed/rejected claim (F16) | PAYMENT_CLAIM_CONFIRMED / PAYMENT_CLAIM_REJECTED / NOTICE | F16-owned claim audit; only confirmed posting changes posted debt/readiness |
| Receipt reversal/move/correction (F16) | PAYMENT_POSTING_CORRECTED / NOTICE | Actual posting correction linkage; READINESS for all affected students in same transaction |

Exact AuditEntry action values and A NoticeKind/database checks require A/C review before code; no inference that a free-text mapping is a registered shared enum. Missing producer or event-gap proof blocks the dependent consumer slice.
