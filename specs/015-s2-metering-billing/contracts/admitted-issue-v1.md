# Server-admitted original issuance, internal candidate v1

This C-only command has no HTTP binding or production default calculation adapter. It supersedes the unsafe input pattern in the untracked ManageBillingBatchHandler draft for original issuance; the draft is not shipped by this slice. Original HTTP contracts, frontend artifacts, requirement statuses and human approval references remain unchanged.

Source: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.3 Issue monthly invoices and recover a run`, steps 1–6 and `| BIL-Q04 |`; notification independence also uses `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md`, literal `### 2.2 Create, read and recover notices` and `| BA decision: BR-S2-NOT-01 |`. Existing US-S2-F15-006/009 and applicable AC006-01..06/009-03 apply. BR-RT-03/BR-RM-55 are reused through the existing issuance policy. Fingerprint, exact arithmetic, bounded scope and lock sequencing have TECHNICAL basis in the current schema and published contracts, not new BA rules.

## Command and source boundary

`ManageBillingIssueHandler.issue(actor, requestId, month, dueDate, expectedBatchRevision, selectedBasisRevisions)` accepts only trusted actor context, selected student IDs and expected preview revision IDs, one month/due date and a batch revision. It accepts **no amount, line, tariff, observation or completeness flag from a request**. Selection size is 1..250, month is its first day, sorting uses canonical unsigned UUID order. Caller must authorize using the real Finance/identity contracts and hold required early identity/student locks before the request claim. The command joins an existing write transaction with MANDATORY propagation and does not start/retry an independent transaction.

`MonthlyChargeAdmission.admit(month, selectedStudents, pendingStudents)` is a required internal C calculation capability. It must stabilize the complete room roster through reviewed early source locking, acquire the complete sorted billing-guard set including unselected co-residents, then acquire remaining Finance source locks in the agreed order. It calculates exactly the pending subset, under all guards through outer commit. Source discovery that expands beyond caller-held early subject scope must fail/retry the outer attempt; it must never acquire an earlier tier late. A selected-student guard alone cannot stabilize a whole-room utility denominator, and a pre-discovered resident list alone cannot prevent a new arrival. The reviewed D roster/stability protocol is still missing. No successful default or production fake is supplied.

The command reads identities before admission to distinguish completed obligations, invokes guarded source admission before it could take an earlier selected billing lock, then re-acquires the already-held selected subset and re-reads all Finance identities. Any changed batch, scope, result revision, prior original invoice, missing/foreign/duplicate calculation, incomplete source or stale source fingerprint prevents issuance. Completed invoices/no-charge results are preserved without requesting unavailable source recalculation. A reopened preview with an original invoice requires adjustments, not another original invoice.

The calculation producer is C; D supplies facts/stability, not amounts. C may compose the persisted room utility reader and rent/night policies only after actual full-room residency and effective housing sources are admitted. This producer is absent, so runtime wiring of the new issuer remains blocked. The component tests mock this C calculation capability and exercise real C persistence/guards; they do not establish real D integration.

## Exact retained basis and time

`MonthlyChargeBasis.evaluate` derives the unsigned NUMERIC(28,0) total from exact immutable line amounts. Its versioned fingerprint binds student/month, canonical source JSON, explicit source coverage and every monetary/provenance line field, independent of JSON field order, equivalent decimal spellings, line order and newly generated effect IDs. Decimal JSON is parsed exactly; a change beyond binary-float precision changes the fingerprint. Duplicate JSON keys, inconsistent typed source reasons, missing completeness and overflow fail. Absent optional reasons remain compatible with held/ready internal draft coverage; where supplied, reasons follow the existing Coverage.SourceProblem invariant. The retained preview uses `F15-SOURCE-ADMISSION-v1` and sourceFingerprint. Line IDs in this draft preview are provisional; actual immutable invoice-line IDs come from issuance, and are deliberately excluded from source freshness.

Both fingerprint and separately retained coverage must match fresh server calculation. Legacy unshipped preview JSON without this version requires re-preparation, never mutation of an issued invoice. No original Sprint 1 or published HTTP data format is changed by this internal candidate. `batchRevision` is internal `F15-ADMITTED-BATCH:v1`, not an approved HTTP version.

Request creation time is separate from financial issuance time. After waiting for source admission, the issuer captures a fresh Clock value, rejects future/pre-month-end calculations or regressed time, and validates month-end and due date at that issuance cut in Vietnam. A wait crossing Vietnam midnight cannot keep yesterday's due-date eligibility. Persistence also checks the forecast actual publication timestamp. Posted-balance historical as-of semantics remain the existing financial event contract.

## Atomic durable outcomes

The existing BillingIssueWriteRepository signature is unchanged. Its adapter now publishes these metadata outcomes with invoice/result changes and ledger entries under the **same** publication revision and caller transaction:

| Source | Stream/type | Source revision and payload |
| --- | --- | --- |
| Positive original invoice | NOTICE / INVOICE_ISSUED | Invoice ID, actual issued ledger revision, student recipient, record type INVOICE and invoice reference; no money, bank details or source bytes |
| Positive original invoice | READINESS / FINANCIAL_READINESS_CHANGED | Same immutable invoice source; D's existing feed strips invoice reference and exposes only the minimal existing readiness event |
| Completed no-charge result | READINESS / FINANCIAL_READINESS_CHANGED | Month-result ID and new retained result-revision UUID; no invoice and no student invoice notice |

All newly selected outcomes, invoices, exact lines, result revisions, publication counters and request response roll back together. Concurrent duplicate requests and lost-response replays reuse the original result and emit no duplicate notice/readiness event. A forecast conflict rolls back this issuer's outcomes while retaining a different committed publisher. Delivery/read state is owned by A and never changes invoice/payment status; actual notice/email delivery is NOT TESTED by these source-producer tests.

## Producer/consumer dependency matrix and gate

| Producer → consumer | Revision / state | Required handoff |
| --- | --- | --- |
| C MonthlyChargeAdmission → C issuer | Internal candidate v1; required, no implementation | Real guarded calculation; exact scope, complete sources, capturedAt and retained versioned fingerprint. No public contract approval inferred. |
| D residency/full-room stability and housing facts → C calculator | Existing offered integration-v1/p08-selected-1 plus unresolved full-room stability protocol | D+C+lead agree actual guard/roster version, early subject expansion/retry and concurrency tests. C declares consumer ports; D implements facts/guards. Do not create C→D internal/table dependencies or a C↔housing module cycle. |
| C immutable issue persistence → C command | Existing method/schema; extended atomic metadata outcomes | Same transaction and publication cut; no migration or shared lock tier added. |
| C FinancialOutcomeFeed → A notifications | Existing v1 shape; offered INVOICE_ISSUED kind | A reviews/wires Finance kinds, authorized invoice links and delivery recovery. No A enum/schema or frontend changes here. |
| C FinanceReadinessChangeFeed → D clearance | Existing v1 minimal payload | D owns deduplication, re-evaluation and FINAL review behavior; C does not transition D state. |
| C posted balance → A reports / C-F16 | Existing query unchanged | Actual report/receipt integration and cross-owner concurrency remain separate. |

GO for this isolated C command/persistence candidate under implementation-authorization.md, subject to its actual local/CI evidence. BLOCKED for production source admission, HTTP rollout and whole-feature acceptance until the listed real contracts, consumer review and lead-coordinated Finance migration activation exist. No lead/BA/consumer approval or original AC lifecycle promotion is invented.

## Production admission, first slice (branch `feat/s2-f15-monthly-charge-admission`)

A acting for C (record 27) and for housing (record 30). Supersedes "no implementation" above for rent; no AC status changes, no route, no changeset.

- **Bean.** `finance.infrastructure.config.FinanceBillingAdmissionConfiguration` wires `ManageMonthlyChargeAdmissionHandler` as the `MonthlyChargeAdmission`, and the existing `ManageBillingPrepareHandler` / `ManageBillingIssueHandler` over it. No HTTP route: the billing-batch routes wait for the B-1 tables (G6).
- **Guards, then sources.** `admit` locks the billing guards of every selected student (ascending) before any read. D takes the same guard before changing residency, so the residency read is stable until commit. Nothing earlier is taken afterwards.
- **Rent.** `ReadMonthlyRentHandler#detail` over C-09 (revisions by stay, FC-5) and FC-6, unpinned. The basis keeps stay and room revisions and the residency segments, so a late correction or housing change makes the preview stale. Held (`Allocated`) nights are never billed. A held-only, no-show or same-day month is a complete basis without lines, which issues as `NO_CHARGE` (record 29 C-R2).
- **Utility: fail-closed.** Neither C-09 (scoped to students) nor C-18 (names no student) can list every resident of a room, unselected co-residents included. Production therefore uses `FULL_ROOM_ROSTER_UNAVAILABLE`. Every room with a billed night adds a gap (`UNAVAILABLE`, `FULL_ROOM_CONTRIBUTORS`) per utility. The basis is incomplete and cannot issue. There is never a partial denominator or a zero. A room-scoped roster from D, with its guard protocol, is still required.
- **Rounding.** The BSP §5.2 proposal already coded in `BillableNightPolicy` (F15-P00-03 still open): rule `S2-F15-VND-HALFUP-LR-UUID-BYTE-V1`. RENT lines use the retained v1 line-basis format and decode with `InvoiceLineBasisDecoder`.
- **Incomplete sources.** A `ReadMonthlyRentHandler.SourceUnavailable` (incomplete or stale coverage, an unknown state, a night without rent) becomes an incomplete basis with its typed reasons.
- **G-3 (a).** `MonthlyChargeAdmission#recheck` (the default does nothing; production overrides it) re-reads the FC-6 revisions the calculations rest on. `ManageBillingIssueHandler` calls it under its guards, after its last read and before it writes. A window remains between the recheck and commit, as G-3 accepted.
- **Evidence.** `MonthlyChargeAdmissionIT` (real D flows and housing rows, 8 methods) and `ManageMonthlyChargeAdmissionHandlerTest` (5 methods). `ManageBillingIssueHandlerTest#housingRecheckRunsUnderTheGuardsAfterTheLastReadAndAFailureWritesNothing` covers the recheck order.
