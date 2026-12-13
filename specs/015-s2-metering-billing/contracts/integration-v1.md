# Finance integration v1 — selected offer P08

Revision p08-selected-1 is a proposed integration contract. C has published the declarations listed below with explicit delivery state. Consumer review and delivery are tracked separately. A owns the proposed ActorAuthorizationGuard in identity.contract. The Finance contracts use immutable DTOs, BigInteger for whole VND, BigDecimal for quantities and BigInteger numerator/denominator pairs for exact fractions. See [implementation-resolutions.md](../implementation-resolutions.md) for Q01–Q11 and review ownership.

## Types and method offers

The C-owned Java declarations for `FinanceBillingGuard`, `ResidencyFactsPort`,
`EffectiveHousingFactsPort`, `FinancialOutcomeFeed` and `FinanceReadinessChangeFeed`
now exist under `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/contract/`.
Both snapshot methods take trusted IDs, a half-open period and any expected revisions.
The producer returns bounded effective segments, explicit per-ID coverage and source revisions.
The rent reader rejects missing, stale or unexpected scope and unsupported states. The four factual
state labels follow RES §1.4. D still owns delivery and review of the actual snapshot adapters.
Other entries below retain their proposed status until their own delivery is recorded.

`PostedBalanceQuery` now also has a C-owned Java producer candidate. It reads immutable Finance
invoice/line/adjustment/ledger data and the committed fence in one lock-free SQL snapshot per page.
Whole-filter totals, strict empty student scope, incomplete diagnostics and historical posting cuts
are specified in [posted-balance-v1.md](posted-balance-v1.md). The internal consumer must retain its
filter/reference with the three-field key; membership validation does not cryptographically bind
the cursor. A/F16 consumer review, real receipt integration and protected HTTP remain separate.

The two feed adapters read their own committed stream through one SQL snapshot containing
the fence and page. They acquire no row/advisory lock, create no transaction and write no
acknowledgment or reference. The cursor is the last returned position and an empty terminal
page retains its input cursor. The notice limit is 200 and readiness limit is 100.
Future cursors fail validation. A gap or inconsistent source revision fails as an incomplete
producer instead of advancing the cursor. A/D still own purpose authorization, consumption,
deduplication and their workflows. The readiness event contains student/revision/event
metadata. Notice events add their record type/reference.

These signatures are documentation notation, not generated Java or new HTTP endpoints. All query inputs are trusted module values, not client-supplied authorization. Consumers still enforce purpose/actor/row scope at entry; C does not accept a user-supplied boolean isAuthorized.

| Port / producer → consumer | Exact proposed method and data |
| --- | --- |
| ActorAuthorizationGuard / A → C | `require(actorAccountId:UUID, sessionId:UUID, operation:Operation, accountLockSet:Set<UUID>) -> AuthorizedActor(accountId, sessionId, checkedAt:Instant)`; MANDATORY, receipt usable only in current transaction/attempt; locks/re-read as Q06, no roles/tokens leaked |
| FinanceBillingGuard / C → D and C commands | `lock(studentAccountIds:Set<UUID>) -> void`; MANDATORY, sorted guard rows, hold to commit; no successful missing-guard fallback |
| ResidencyFactsPort / D adapter → C declared port | `readFacts(studentIds:Set<UUID>, from:Instant, toExclusive:Instant, expectedRevisions:Map<UUID,String>) -> ResidencyFactsBatch(facts:List<ResidencySegment>, coverage:Map<UUID,Coverage>, revisions:Map<UUID,String>)` |
| EffectiveHousingFactsPort / proposed D adapter → C declared port | `readFacts(roomIds:Set<UUID>, from:Instant, toExclusive:Instant, expectedRevisions:Map<UUID,String>) -> HousingFactsBatch(segments:List<RentSegment>, coverage:Map<UUID,Coverage>, revisions:Map<UUID,String>)` |
| GeneratedObligationGuard / C → housing | `checkChange(studentIds:Set<UUID>, roomIds:Set<UUID>, from:Instant, toExclusive:Optional<Instant>) -> ObligationCheck(allowed:boolean, conflicts:List<ObligationConflict>)`; MANDATORY after callers' housing locks, takes C billing guard; full protected-basis test not latest-month-only |
| PostedBalanceQuery / C → A,F16 | `captureReadReference(asOf:Instant) -> BalanceReference`; `readAt(reference:BalanceReference, filter:BalanceFilter, after:Optional<InvoiceKey>, limit:int) -> BalancePage`; `readReportAt(reference:BalanceReference, filter:BalanceFilter, after:Optional<InvoiceKey>, limit:int) -> BalancePage` (trusted report purpose, max15000); `dueOn(date:LocalDate, reference:BalanceReference, after:Optional<InvoiceKey>, limit:int) -> BalancePage`; `firstOverdueOn(...) -> BalancePage` with same parameters as dueOn |
| FinancialReadinessQuery / C → D | `evaluate(studentId:UUID, stayId:UUID, expectedStayRevision:String, reference:BalanceReference) -> FinancialReadiness`; pure snapshot; D holds billing guard for finalize, fresh reference after guard; no source callback/foreign locks |
| FinancialOutcomeFeed / C → A | `readAfter(position:long, limit:int) -> OutcomePage(events:List<OutcomeEvent>, highestPosition:long)`; max200 |
| FinanceReadinessChangeFeed / C → D | `readAfter(position:long, limit:int) -> ReadinessPage(events:List<ReadinessEvent>, highestPosition:long)`; max100 |
| ReceiptPosting / C-F15 → C-F16 | `apply(command:ReceiptPostingCommand) -> PostingResult`; MANDATORY caller tx, trusted receipt source and actor from validated context, no HTTP/controller invocation |

## DTO field inventory

| Type | Fields / invariant |
| --- | --- |
| BalanceReference | `asOf:Instant`, `ledgerRevision:long>=0`, `contractVersion:String="v1"`; committed logical cut, immutable reuse |
| Coverage | `complete:boolean`, `reasons:Set<SourceProblem>`, `from:Instant`, `toExclusive:Instant`; complete requires no gaps; no inferred synthetic interval |
| SourceProblem | `UNAVAILABLE`, `MISSING`, `REVISION_MISMATCH`, `INCONSISTENT`; technical proposed contract codes, not invented BRs or shared HTTP ErrorKind |
| ResidencySegment | `studentId`, `stayId`, `roomId`:UUID; `from`, `toExclusive`:Instant; `status`:D-approved factual status; `heldPlace:boolean`, `recordedAt:Instant`, `revision:String`, `sourceRef:String`; source status retains existing D semantics, not a C-owned replacement enum |
| RentSegment | `roomId`, `roomTypeId`:UUID; `from`, `toExclusive`:Instant; `monthlyRentVnd:BigInteger>=0`, `recordedAt:Instant`, `revision:String`, `sourceRef:String`; sorted roomId/from, no overlap; no current-rate substitution |
| ObligationConflict | `invoiceId:UUID`, `studentId:UUID`, `billingMonth:LocalDate`, `basisRevision:String`; authorized housing diagnostic only, not D clearance payload |
| FinancialReadiness | `studentId`, `stayId`:UUID; `hasPositivePostedDebt:Boolean` nullable on incomplete debt basis, `sourceComplete:boolean`, `finalChargesComplete:boolean`, `blockingCategories:Set<ReadinessBlock>`, `reference:BalanceReference`, `financeRevision:long`, `coveredStayRevision:Optional<String>`; no amount/invoice/payment/evidence data; unknown completeness blocks |
| ReadinessBlock | exactly `POSITIVE_POSTED_BALANCE`, `UNRESOLVED_FINAL_CHARGES`, `FINANCE_INCOMPLETE`; D public UI remains out of C scope |
| InvoiceKey | `billingMonth:LocalDate`, `studentAccountId:UUID`, `invoiceId:UUID`; ascending DB UUID order, same comparison in SQL and cursor; cursor bound to filter/reference |
| BalanceFilter | `studentIds:Set<UUID>` optional, `billingMonthFrom/To:Optional<LocalDate>`, `status:OUTSTANDING/SETTLED/CREDIT/ALL`; OUTSTANDING default; A building filter resolves through its reviewed contract, not C foreign SQL |
| BalanceRow | invoice UUID/reference, student UUID, billing month, due date; `originalTotal`, `netAdjustments`, `adjustedCharges`, `netReceipts`, `positiveOutstanding`, `credit`:BigInteger (authoritative derived fields nullable when incomplete), known partials separate; per-row coverage/reasons and reference |
| BalancePage | rows, exact same-cut totals over the entire filtered set (not page-only)/known partials, complete/reasons, reference, nextKey optional; ordinary limit1..100, explicit readReportAt limit1..15000; snapshot only, read never writes reference/cursor |
| OutcomeEvent | `position:long`, `eventId:String`, `kind:String`, `studentAccountId:UUID`, `recordType:String`, `recordRef:String`, `recordedAt:Instant`, `correctsEventId:Optional<String>`; match A reviewed envelope, no money/reason/files |
| ReadinessEvent | `position:long`, `eventId:String`, `kind="FINANCIAL_READINESS_CHANGED"`, `studentAccountId:UUID`, `financeRevision:long`, `recordedAt:Instant`, `correctsEventId:Optional<String>`; no D state transition |
| ReceiptPostingCommand | `actionId:UUID`, `receiptId:UUID`, `action:CONFIRM/REVERSE/MOVE`, `sourceInvoiceId:Optional<UUID>`, `targetInvoiceId:Optional<UUID>`, `amountVnd:BigInteger>0`, `expectedReceiptRevision:String`, `correctsActionId:Optional<UUID>`, trusted actor/session context; canonical F16 receipt validated, no arbitrary client receipt UUID used as authority |
| PostingResult | `actionId`, `receiptId`, `ledgerRevision`, reference, immutable affected posting IDs; same action+payload repeats same result, amount/target change conflicts |

## Limits, failures and transaction compatibility

Bulk snapshot port calls max1000 distinct IDs; callers partition sorted source snapshots within their validated input scope and recheck revision/coverage before effect. Guard locks take the complete sorted affected set, not independently unordered chunks; no1000 guard cap invented to split an atomic write. Invoice report bulk max15000, other read limit100; A feed200,D feed100. Every page returns last event delivered as highestPosition; empty page retains input. Feed positions nonnegative, limit invalid → IllegalArgumentException before DB. Future cursor beyond committed stream head is invalid, never silently advance. No pruning Sprint2; CURSOR_EXPIRED is reserved for reviewed future cleanup and explicit rebuild.

No transaction or missing required guard for a MANDATORY command is a programming/integration error, not success/incomplete. Source read unavailability/revision mismatch is typed incomplete; billing issue rejects409 through existing HTTP mapping. Genuine DB failure throws existing infrastructure exception; HTTP500 remains, not fabricated200zero or new503. Actor failure uses existing401/403, missing resource404, stale/idempotency/negative-adjusted-charge409 as existing proposed HTTP contract. Internal technical result codes are not added unilaterally to shared ErrorKind.

Receipt command constraints: CONFIRM requires targetInvoiceId, no sourceInvoiceId/correctsActionId; REVERSE requires sourceInvoiceId and correctsActionId, no targetInvoiceId; MOVE requires distinct source/targetInvoiceIds and correctsActionId. Amount/receipt must match the actual confirmed posting being reversed/moved; forbid over-reversal, unmatched receipt or correction of a different receipt. Payload mismatch and invalid action shape fail before effect; stale revision or already superseded posting409. Within one move command, reversal and replacement are one atomic correction, not separately retryable public actions.

READ_COMMITTED global order remains constitution§V. Pure read/feed ports take zero row/advisory locks and mutate nothing even inside A last-tier transaction; no REQUIRES_NEW callback, no producer ack. Writer fence held through commit makes ledger/counters/outcomes atomic; D writers must use guard protocol to validate revision. Financial finalization checks live coverage and positive per-invoice debt (not overdue-only or net credit). Snapshot fact/status, pending claim, empty/missing producer cannot authorize clearance.

Readiness is financially ready only if sourceComplete=true, finalChargesComplete=true, hasPositivePostedDebt=false, blockingCategories empty, and coveredStayRevision equals D's expected revision. A true debt predicate requires POSITIVE_POSTED_BALANCE; unknown source requires FINANCE_INCOMPLETE even if the known partial sum is zero. D still owns every administrative precondition and transition; this predicate alone does not execute FINAL or replace a D command's permission checks.

## Versioning and ownership

v1 remains offered until owner review. C publishes admitted contracts first, then actual D/A/F16 implementations are integrated and tested; interfaces alone do not create a runnable application with unavailable beans. No production default adapter. Renaming existing consumer symbols/DTO fields requires an explicit compatibility adapter or reviewed coordinated migration; do not overwrite A/D existing contracts because this draft chose a name. No new HTTP routes are introduced by these Java-only offers; cookie/CSRF/CORS/session and proposed F15 HTTP payloads remain unchanged.

Tests to extend: T004–T006 (contract/security), T063–T074 (facts), T085–T108 (issue/correction), T109–T127 (balance/clearance), T138–T142 (integration/HTTP/performance). Original per-method AC/BR tags and stable TC allocations apply. No runtime contract test was executed by writing this file.
