# S2-F15 — P02 clarification and lead handoff

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 current upstream reconciliation (2026-12-08)

Main at `065527cdd6cd53da16859b4d9567711ccc41b619` is now merged into F15 by `b5e1bcb6add551385821a44856497f6a36f64842`. Current design is **p07-upstream-1**; [upstream-reconciliation.md](upstream-reconciliation.md) and [upstream-review.json](upstream-review.json) distinguish merged source, pending PR code and remote D/B design. P06/P05 directions below are history where superseded. Original money/import policies stay selected. Current contracts remove obsolete format/source-lock blockers, use the merged global lock order, snapshot-only consumer reads, D stable stay/field policy and PostgreSQL finance-owned bounded evidence. Actual F15 review/G6 and missing producer/consumer delivery remain blocked; no pending PR is silently merged or accepted for another owner.


## P06 current concrete resolution baseline

The user explicitly delegates choosing/applying engineering solutions; [engineering-resolutions.md](engineering-resolutions.md) answers all63 remaining questions with concrete limits and protocols. Current contract revision **p06-concrete-1** supersedes P03/P05 draft details. Earlier R01–R10 issue tables and unresolved-value prose are historical input, not the current C-owned choices. Four real external actions E01–E04 remain: authorized source/checker/gate work, actual producers/global adoption, actual consumer/shared review, real storage provisioning. No fake approvals, owner delivery, ready status or implementation is inferred; existing AC IDs/statuses/GWT/source/BR links stay intact.


## P05 current refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**Session date**: 2026-12-02, Asia/Saigon.

**Reviewed implementation baseline**: `add93b272a0335ba1fd634bdfb4722e650742929`. **P01 input commit**: `a1a61fdc3c7281c4445bf48487aee1143477f736`. **Actual Git branch**: `feat/s2-metering-billing`.

**Disposition**: Five questions asked and five answered, all choosing the proposed A option. Verbatim human answers and dates are in [spec.md, Clarifications](spec.md#clarifications), mirrored in the feature-specific registry proposal. The user selected proposals for owner review, not lead/BA approvals. No approver name/role or approval_ref is invented. All 50 ACs retain their P01 status: **5 draft, 45 blocked, zero ready**.

**Proposed gate**: GO for review, clarification and preparation of contract proposals; BLOCKED for affected implementation/schema and for planning blocked choices as accepted. No original source, historical spec, permission catalog, checker, source lock, migration or frontend change is made.

## Evidence and authority

The full billing BSP and residency/payment/notification counterparts were read again against the existing spec, all 11 design findings, source refs and actual baseline contracts/code. The exact primary paths below own the business wording; this handoff is a proposal, not a BA source replacement.

| Source | Exact repository-relative path | Relevant literal locators |
| --- | --- | --- |
| BIL | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` | `### 1.4 Definitions`; `### 2.1 Capture, import and validate meter readings`; `### 2.2 Prepare and reconcile monthly charges`; `### 2.3 Issue monthly invoices and recover a run`; `### 2.4 Adjust issued charges and calculate debt`; `### 5.2 Deferred case and technical refinement` |
| RES | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` | `### 2.3 Record check-in or a transfer`; `### 2.4 Cancel before check-in or record checkout`; `| RES-Q03 |` |
| PAY | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | `### 2.3 Verify receipt and confirm payment`; `### 2.4 Resolve a rejected claim or incorrect posting`; `| PAY-Q03 |`; `| PAY-Q04 |` |
| NOT | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` | `### 2.2 Create, read and recover notices`; `### 2.3 Generate, reconcile and export a debt report`; `### 2.5 Retain notices, financial records and accommodation audit history`; `| NOT-Q04 |` |
| ROOM | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` | `### 2.4 Schedule Room Type Rent Price Change`; `### 2.7 Effective-dated interpretation`; `| BR-RM-39 |`; `| BR-RT-32 |`; `| BR-RM-55 |` |
| Role split | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` | `## Decision`; `## Reconciliation required before implementation` |

### Confirmed business policy — do not reopen without an authorized source change

- BIL-Q01/03/04/05: Active Finance acts across buildings; direct action by one Finance member is permitted, second review optional. Housing Manager owns rent/type schedules. Finance's purpose-scoped input access is not unrestricted profile/evidence access.
- BIL-Q02: inspect CheckedIn state immediately before day-ending Vietnam midnight, actual days in month, at most one room per night, no nights for same-day arrival/departure before that reference or allocation/no-show; temporary absence holding the place stays billable.
- BIL-Q04: post-month-end actual-data issuance, one original student-month invoice, no-charge result for reconciled zero, due date at/after issuance, all selected cases ready, no duplicate on retry.
- BIL-Q05/PAY-Q03/04: preserve originals and linked corrections, original due date, positive debt separate from source-invoice credit, verified postings only, historical posted time distinct from service period.
- RES-Q03: actual departure releases capacity independently; administrative clearance waits for all positive posted student debt, including not-yet-due debt, and final-charge completion. D owns clearance transitions.
- NOT-Q04: financial retention at least ten years from relevant accounting year-end, with unresolved-case/dependency extensions. This is recorded DMS policy, not a new legal determination by this review.

### Selected proposals — human choice recorded, owner acceptance still absent

| Question | Selected proposal and consequence | Alternative considered / why not selected | Tests suggested, not executed | Required owner review |
| --- | --- | --- | --- | --- |
| Q1 / F15-P00-03 | Whole-VND half-up totals; floor segment/share allocations then descending fractional remainder; earlier rent segment and stable account UUID for ties. Refines BIL section 5.2 rather than changing prorated-night policy. | B: leave the algorithm unselected and present it to lead first. Also source-compliant because section 5.2 is not a final algorithm, but postpones exact amount assertions; the user chose A as the review proposal. | 100000 VND split across three equal residents; multiple rent segments; half ties; business Student ID correction does not alter remainder recipient. UUID comparator and indistinguishable-segment tie fallback still need precise review. | C + lead; no approval claimed. |
| Q2 / F15-P00-04 | No partial newly created financial results from an issuance attempt: new invoice/no-charge/source outcomes commit together or roll back together. Preserve already committed originals; actual delivery retries after commit. BIL section 2.3 and NOT section 2.2 support the underlying invariants. | B: after full prevalidation, commit each case progressively and resume. BIL's recovery wording alone does not settle partial visibility; would need lead/BA confirmation and more interleaving semantics. User chose A; B is not retained as an accepted recovery option. | Failure on second case leaves no new first invoice/no-charge/outcome; lost response rerun; overlapping batches; failed post-commit delivery leaves committed obligations intact. | C + lead, with A/D consumer review. |
| Q3 / F15-P00-08 | Opening coverage at 00:00 first day, closing at 00:00 first day of next month, Vietnam time; retain actual observation instant, no automatic interpolation/zero on missing endpoint evidence. Refines BIL sections 1.4/2.1. | B: defer exact cutoff until Finance/BA supplies operational reading schedule. Source only requires agreed cutoffs; practical evidence collection still needs owner confirmation even with A selected. | Exact boundary versus one minute late, late recording of genuine boundary evidence, missing opening, replacement/rollover coverage. | C + lead; Finance/BA if real operation changes the billing-period meaning. |
| Q4 / F15-P00-08 | At most one effective meter per room/utility at a reference, preserving sequential replacement segments. This is an additional reverse cardinality constraint, not a rule already granted by BIL section 2.1. | B: multiple simultaneous same-utility meters per room, summing independent streams. Not explicitly forbidden by the source's meter-to-room rule, but not approved either; would require Finance/BA and different uniqueness/reconciliation contracts. User chose A for review. | Same-room/same-utility temporal overlap rejection; one meter assigned to two rooms rejection; replacement at a shared boundary counts both supported segments exactly once. | C + lead; Finance/BA if real metering contradicts this limit. |
| Q5 / F15-P00-05/06/07 | D gets only authorized student/stay, aggregate positive debt, source/final-charge completeness, blocking reasons, reference and revision; no invoice/bank/evidence detail. BIL section 2.4 step 7 and RES section 2.4 motivate the projection. | B: wait for D to supply its precise data needs. Existing sources already settle minimal purpose and no false zero, but not DTO/freshness details. User chose A to give D a concrete proposal, not to approve D's side of the contract. | Cross-building positive debt, not-yet-due debt, other-invoice credit, source failure, receipt/correction versus clearance reevaluation, inaccessible stay denial. | C + D + lead. |

No proposal changes an original BA source or promotes an AC. Numeric scales/maxima, enum/error names, temporal uniqueness implementation and transaction/locking design remain unapproved.

### Deferred business scope — not newly approved by this session

Wholly vacant-month utility handling remains deferred; dormitory-cost fallback only if necessary and recorded. Refunds, credit reassignment and write-offs remain deferred. New advance invoice issuance, frontend rendering/interactions, automatic bank integration, a cross-domain audit viewer and independent report balance logic are outside F15 delivery. A user's selection of one meter or a cutoff does not activate any of these workflows.

## Counter-review of every P00 finding

This table challenges each finding with a competing explanation and a fresh interleaving/edge case. Original file/symbol locators remain in [review-findings.md](review-findings.md); affected IDs are the existing named-blocker ACs plus the Q mappings in spec.md. No original finding is marked closed by this agent.

| Finding | Recheck / counterexample and false-positive challenge | Disposition and affected requirement |
| --- | --- | --- |
| F15-P00-01 | A reservation guard returns true both before and after a late correction; it cannot supply who occupied which room just before midnight. Conversely a missing producer is a dependency, not a defect in a Sprint 1 read-only table. | OPEN dependency. US-S2-F15-004/005/009, AC-S2-F15-006-02. D+C history revision and coverage still needed. |
| F15-P00-02 | Existing effective rent rows could answer an internal historical SQL query, so do not claim all history is missing. But C reading a foreign repository bypasses contract ownership, and checking current price still fails a prior-month bill and billed-future-month gap. | OPEN integration/delivery. US-S2-F15-004 and preserved AC-S1-F04-009-01..07; no authorization to build scheduling unilaterally. |
| F15-P00-03 | Rent stored as integer VND does not mean exact intermediate shares may be integers. Q1 chooses an algorithm for lead review, but a UUID signed/unsigned or text comparator mismatch can still choose different winners for equal remainders. | Selected proposal, still OPEN. AC-S2-F15-005-02 and dependent calculation ACs stay blocked. |
| F15-P00-04 | BIL recovery can mean preserving outputs committed by an earlier successful attempt; it does not force partial new issuance. Q2 removes that proposed ambiguity. A stale producer revision just after readiness check still exposes an isolation gap until common locking/revalidation is designed. | Selected all-or-nothing proposal, still OPEN. US-S2-F15-006, AC-S2-F15-007-05/009-02. |
| F15-P00-05 | Paid/credit displayed currently does not prove source completeness or permit netting other invoices. Financial events posted later can share an old service period. Q5 adds a minimal projection, but neither the invoice ledger nor stale-clearance race protocol is approved. | OPEN contract/consistency. US-S2-F15-007/008/009, AC-S2-F15-001-04. |
| F15-P00-06 | C consuming D facts and D consuming C balances are business directions, not automatically a Java dependency cycle: the existing consumer-owned RoomReservationProbe demonstrates inversion. Direct imports both ways would still fail module-cycle constraints. | OPEN design choice; do not treat conceptual two-way arrows as an existing code defect. US-S2-F15-008/009/010 and housing handoff. |
| F15-P00-07 | Sources already grant Finance-wide operations, so asking whether Finance may bill would reopen a settled decision. Missing executable operations and exact field-scoped contracts still block real endpoints; Q5 does not grant an occupancy dashboard or raw evidence access. | Confirmed business scope + OPEN executable mapping. US-S2-F15-001; AC-S2-F15-010-04. A+C+lead must review catalog changes. |
| F15-P00-08 | Monthly boundary coverage alone does not prove a late observed reading is a boundary reading; no timestamp relabeling allowed. Q3/Q4 select cutoff/cardinality proposals, but files with mixed assignment revisions, missing replacement evidence or undefined numeric scale remain unresolved. | Selected proposals, still OPEN. US-S2-F15-002/003 and AC-S2-F15-005-03. |
| F15-P00-09 | Existing strict PASS is correct for registered sources; it is not evidence of a bug or approval of new sources. Answers from an unidentified user role cannot be converted into a lead signature/source-lock review reference. | OPEN governance. All F15 ACs remain draft/blocked; canonical registry and lock untouched. |
| F15-P00-10 | Keeping invoices ten years but deleting supporting residency after five can break reproduction. Conversely no cleanup implementation exists, so do not report actual deletion loss. Financial dependency retention and operational archive/retrieval need A/D/C review. | OPEN contract/retention. AC-S2-F15-010-03/04; no new retention duration. |
| F15-P00-11 | Re-exercising the unchanged checker on the in-memory append still yields exactly 63 S2 ID-format errors and zero other validation errors. TEST_RE also remains S1-only; there are no new test links to validate yet. | Confirmed tooling incompatibility; OPEN remediation owned by lead coordination. All F15 registration remains blocked; no ID renaming or gate bypass. |

Rejected finding candidates remain non-defects: historical PNG room rent/capacity and mutable Student ID key are not actual migration columns/keys; no finance in ERD v1 is intentional Sprint 1 scope; effective occupancy time and posted financial time answer different questions; preserving pre-existing future obligations does not permit new advance invoices. The old grouped Active-type check-in wording in ERD v1 section 11.2 still conflicts with RES section 2.3's valid reservation rule; propose a D-owned design reconciliation, not a C edit of source diagrams or assignments.

## Candidate clearance projection and authorization — Q5 handoff

The following names are **candidate contract fields for C+D+lead review**, not user-approved DTO names or an implemented endpoint. This is a published intermodule query/event boundary; it does not require inventing an HTTP endpoint for D. A later HTTP handoff must separately freeze method/path, field encoding, error/status behavior and cookie/CSRF.

| Candidate field / input | Meaning and constraint | Privacy / failure behavior |
| --- | --- | --- |
| Request studentAccountId, stayId, authorized caller context | Identify the student/stay and the D-side source authorization. Validate that the stay belongs to that student; do not trust a browser-supplied role or building alone. | Unauthorized callers/targets get existing safe denial semantics, no financial data/existence disclosure. Exact auth context shape needs owner review. |
| studentAccountId, stayId | Return only the authorized target, not other residents or unrelated stays. | Stable identity; no student profile attachment or new identity field. |
| reference, revision | One finance reference and revision covering the result. Exact encoding and revision invalidation must be agreed. | A stale result cannot serve as a fresh debt-free clearance proof. |
| positiveOutstandingVnd | The authorized aggregate of positive posted outstanding across all student dormitory invoices, only authoritative as a full total when sourceComplete is true. Include not-yet-due debt; do not subtract credit on another invoice. | If incomplete, do not present an apparent full zero. Whether this field is absent/null and how known partial amounts are named must be frozen with D. |
| knownPositiveOutstandingVnd (only if needed) | Candidate separate field for known partial amounts when the complete total cannot be established. | It never certifies zero across unavailable sources; no implicit clearance grant. |
| sourceComplete | Whether the finance sources needed for the aggregate and readiness result are complete. | Failures remain explicit incomplete/error; do not coerce unavailable inputs to zero. |
| finalChargesComplete | Whether all applicable stay student-months have reconciled invoice/no-charge results with known corrections resolved. | Awaiting regular month-end billing remains incomplete even after departure. Unknown cannot be coerced to true. |
| blockingReasons | Minimum reasons needed to explain pending finance readiness. Exact values are unapproved; do not create an enum from prose without review. | No invoice list, bank account, raw receipt or individual payment details. |

D-side stay/building authorization determines who may request the result, but does not restrict the positive-debt sum to invoices in one building: RES-Q03 requires all student dormitory invoices. Do not return a financially incomplete sum as zero merely because another building is outside the actor's operational view. No new grant for those detailed records is implied.

C emits/supplies changed financial results; D performs any administrative transition. C+D must agree atomic revalidation before finalization, correction after prior clearance, event retry/dedup and producer failure. A revision field alone does not solve a concurrent debit between check and D's commit. Current absence of a completed-clearance reopening rule must stay open, not be guessed.

## Lead action and reviewed reconciliation proposal

| Owner | Concrete decision / review material | Completion evidence needed |
| --- | --- | --- |
| C + lead | Accept/revise Q1 money algorithm and exact input amount/reading/tariff scale, maxima and stable comparators; review Q3 operational cutoff evidence and Q4 cardinality. | Recorded authorized decision, deterministic numeric examples and input boundary/temporal overlap scenarios. No migration until approved. |
| C + lead, A/D consumers | Accept/revise Q2 all-or-nothing new-result visibility, no-charge correction/reopen identity, lock order, current-input validation and durable event boundary. | Transaction/recovery contract plus race/rollback assertions; notifications remain independent after posting. |
| C + D + lead | Accept/revise Q5 field projection, authorization, history revision, stale result checks, change/re-evaluation and producer failure. | Producer/consumer contract revision and accepted exact fields/errors/transaction behavior; clarify already-completed clearance correction handling with BA if required. |
| Lead + assigned housing owner + C/D | Assign deferred rent/type scheduling delivery and review historical prices and generated-obligation guards. | Explicit assignee, ownership/DAG and contract revision; no C edits to D or housing internals without handoff. |
| C + A + lead | Financial event/as-of query and snapshot consistency, report/export coverage and evidence retention dependencies. | Common posted-reference contract, dependency retention/coverage and consumer acceptance. A does not compute an independent balance. |
| A + C + lead | Finance-specific operation mapping, permitted billing input/profile fields and new HTTP contract boundaries. | Permission/row/field matrix, agreed methods/paths/status/CSRF and backend security/OpenAPI cases; no broadened frontend or dashboard grants. |
| Lead / authorized source reviewer | Checker S2 format compatibility and registry/source-set review, separately from business-spec acceptance. | Reviewed shared-tool change with self-tests preserving existing gates; human-controlled source lock. Neither is performed in P02. |

Historical changes are proposals only: preserve US-S1-F04-009 / AC-S1-F04-009-01..07 as deferred until their actual owner delivers; preserve F05 denials and time semantics; A owns profile-review actor reconciliation. Fixing the F15 impact table's locator from the student-search story to the existing role-based profile-view story is a reference correction in F15, not a supersession of either historical story. No source/spec 001..011 content/status is altered.

## Coverage after five answers

| Taxonomy category | Status | Explanation / owner |
| --- | --- | --- |
| Functional scope and behavior | Clear | Approved goals, actors and exclusions are explicit; Q2 narrows a proposed recovery outcome. |
| Domain/data model | Resolved at proposal level; Deferred for acceptance | Q1/Q3/Q4 select rounding, boundaries and temporal meter cardinality. Scales, maxima and implementation/schema acceptance remain C/lead work. |
| Interaction/UX | Clear for backend scope | Server outcomes and UI handoff gaps exist. No UI flow is brought into assignment. |
| Nonfunctional qualities | Deferred | Source retention known; exact resource limits, archive/cleanup and recovery mechanism require reviewed technical contracts. No invented SLO. |
| Integration/dependencies | Deferred | Q5 selects the payload purpose; actual D/A/housing versions, freshness, callbacks and transaction semantics remain cross-owner review. |
| Edge cases/failure handling | Resolved at proposal level; Deferred for acceptance | Q1–Q4 now specify proposed tie/cutoff/overlap/rollback outcomes. Producer/clearance race protocol still open. |
| Constraints/tradeoffs | Clear for policy; Deferred for design | Backend-only and no production fakes/cycles/gate weakening are settled. Exact dependency DAG and storage choices are not approved. |
| Terminology/consistency | Clear | Observation versus recording, effective occupancy versus posted financial reference, departure versus clearance and claim versus settlement remain distinct. |
| Completion signals | Clear | Five raw answer records are not five approvals; zero ready ACs. G2/G4/G5/G6/G9 remain incomplete, S2 registration blocked. |
| Miscellaneous/placeholders | Deferred | Unknowns are explicitly named; no silent defaults, invented approval_ref or fake contract versions. Further behavior questions require another clarification session after owner input; do not exceed five here. |

## Validation and delivery record

- P02 documentation only. No Java, migration, frontend, source BA, source-lock, shared checker or canonical registry mutation.
- Revalidated checklist states remain **18/24 -> 18/24**: no newly passing items and no regressions. Still unchecked: exact money/input limits accepted; contracts/recovery/concurrency accepted; S2 checker compatibility; authorized spec/design review; source-set registration/lock review; future plan/tasks/analyze/schema/implementation evidence. A selected review proposal does not satisfy these acceptance checkboxes.
- Canonical strict trace baseline passes structurally. In-memory proposed append still has 63 assigned-S2 ID-format errors (10 US, 50 AC, 3 BR), no other checker validation errors. Neither result is semantic approval or runtime evidence.
- Runtime HTTP/OpenAPI/concurrency/integration tests and CI evidence are NOT RUN; no implementation exists for them. Suggested tests above are future acceptance evidence, not reported PASS.
- No extension hooks are registered; prerequisite selection used explicit feature-directory/no-persist environment. The script's feature-derived BRANCH label does not change actual Git branch `feat/s2-metering-billing`.
- Per-step documentation commit is required by the user's standing instruction. Record/verify the commit in the user-facing completion report; do not write an anticipated commit hash into the approval trail.

Recommended next action: lead/owner reviews this concrete handoff; use `$speckit-plan` only for accepted slices and isolate the remaining blockers. Do not start implementation from this selection record. After owner decisions, another `$speckit-clarify` session can settle the remaining high-impact details without inventing answers.
