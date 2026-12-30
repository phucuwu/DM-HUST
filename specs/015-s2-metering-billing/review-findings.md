# S2-F15 — Review findings and proposed design gate

## F15-IMP-IMP-01 — Staged report versus later duplicate acceptance

Classification: TECHNICAL design gap addressed in the C-owned CSV processor; independent human confirmation remains pending. Sources: BIL section2.1 steps4/6 and BIL-Q01, plus existing immutable import history in finance/012-finance-import-history.xml, function finance_protect_import. Affected criteria: AC-S2-F15-002-02/03/07. Owner: C for implementation, lead for gate confirmation. Severity: MEDIUM attribution risk; canonical duplicate uniqueness is already independently guarded.

Counterexample: two identical observations are staged in separate files before acceptance. Both originally have VALID diagnostics; after one accepts, the other's actual acceptance is DUPLICATE. Changing its original row_report would violate retained history, while retaining only that original report loses the acceptance classification. A further counterexample is a later correction redirecting canonical current_revision: a reading-ID-only acceptance link would not pin the accepted basis.

The fix retains the staged report and records an immutable accepted-row child pointing to the exact reading-revision/owner under the same meter guards. Rejected alternative: editing Finance012 or relabeling old reviews in place. This is not a claim that the canonical duplicate guard was defective. ReadingImportProcessorIT verifies fresh duplicate classification, original canonical attribution, exact revision links, late rollback and concurrent different imports. No original BA source or review approval is fabricated; full HTTP/auth/manual/correction workflows remain separate work.

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 current upstream reconciliation (2026-12-08)

Main at `065527cdd6cd53da16859b4d9567711ccc41b619` is now merged into F15 by `b5e1bcb6add551385821a44856497f6a36f64842`. Current design is **p07-upstream-1**; [upstream-reconciliation.md](upstream-reconciliation.md) and [upstream-review.json](upstream-review.json) distinguish merged source, pending PR code and remote D/B design. P06/P05 directions below are history where superseded. Original money/import policies stay selected. Current contracts remove obsolete format/source-lock blockers, use the merged global lock order, snapshot-only consumer reads, D stable stay/field policy and PostgreSQL finance-owned bounded evidence. Actual F15 review/G6 and missing producer/consumer delivery remain blocked; no pending PR is silently merged or accepted for another owner.


## P06 current concrete resolution baseline

The user explicitly delegates choosing/applying engineering solutions; [engineering-resolutions.md](engineering-resolutions.md) answers all63 remaining questions with concrete limits and protocols. Current contract revision **p06-concrete-1** supersedes P03/P05 draft details. Earlier R01–R10 issue tables and unresolved-value prose are historical input, not the current C-owned choices. Four real external actions E01–E04 remain: authorized source/checker/gate work, actual producers/global adoption, actual consumer/shared review, real storage provisioning. No fake approvals, owner delivery, ready status or implementation is inferred; existing AC IDs/statuses/GWT/source/BR links stay intact.


## P05 current refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**Date**: 2026-12-02

**Status**: Findings of 2026-12-02. Each heading shows its status on 2026-12-31 with the record that settles it. The verdict, gate table and blocker index below describe 2026-12-02.

**Scope**: Backend WBS 2.06; `specs/015-s2-metering-billing`; PR-S2-BIL-01..04 and BIL-Q01..05.

**Baseline**: `main`, HEAD `add93b272a0335ba1fd634bdfb4722e650742929`, merge PR #42, Sprint 2 BSP walkthrough.

## Proposed verdict

**P02 update, 2026-12-02**: Five user-selected proposals and a fresh counter-review of every finding are recorded in [clarification-handoff.md](clarification-handoff.md) and [spec.md, Clarifications](spec.md#clarifications). Selections cover rounding, whole-attempt issuance visibility, meter cutoffs/cardinality and D's minimal clearance payload. Required C/lead/D/A review is not claimed; all original findings remain open and no AC status is promoted. P01 results below are historical evidence, not the current questioning count.

**GO** for draft specification, provenance checks, review and targeted clarification. **BLOCKED** for implementation/migrations until the affected ACs have accepted wording, named dependencies are resolved and the applicable gates pass. This proposal is not a canonical gate approval. It does not modify the constitution's existing gate record at `backend/docs/reviews/sprint1/04-design-gate.md`.

BA approval recorded in the 0.2 BSPs on 2026-11-29 covers business process scope. It does not approve this F15 spec, new API/schema, rounding or contracts. Human review references remain absent. Current strict trace PASS covers registered structural links, not the unregistered F15 additions or semantic correctness.

## Evidence and limitations

- Read root/backend guides, traceability skill/contract/registry/source lock, constitution, architecture/conventions, Sprint 2 BSPs/index/role decision, Room v0.4, relevant Sprint 1 spec/contracts, original WBS, source/migrations/tests and backend CI.
- Actual modules are identity, student, housing, occupancy and accommodation. No finance module/table/controller/behavioral test exists at this baseline. `specs/015-s2-metering-billing` and its IDs are newly proposed here.
- XML migrations confirm assignment FK direction to room and `student(account_id)`, status/period checks, type-based rent history and composite association-to-capacity-version/type FK. The missing Sprint 2 assignment overlap/lifecycle rules are D's work, not C's migration scope.
- Visually inspected all three historical ERD PNGs and both architecture/context PNGs. Read structural Mermaid in ERD v1, software architecture overview and API-spec sign-in sequence. No `.drawio` source is available to reparse. Embedded base64 renders and Mermaid were not visually re-rendered in P00; do not claim complete visual verification.
- Existing assignment schema tests use fixtures. Occupancy's synthetic adapter is restricted to local/test and explicit opt-in; source-unavailable behavior is not a real billing producer. Existing tests were inspected, not executed at this SHA.
- Pre-existing working tree: `frontend/public/mockServiceWorker.js` modified; local untracked Spec Kit skills/scaffold present. These are preserved, not included in C's changes.

## Source locator key

Each alias resolves to an exact original path here; every US/AC in spec.md and registry delta repeats its actual source path/locator.

| Alias | Repository-relative file |
| --- | --- |
| BIL | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` |
| RES | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` |
| PAY | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` |
| NOT | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` |
| ROOM | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` |

## Findings and adversarial checks

### F15-P00-01 — P1 / RESOLVED (records 28, 29 and 31): real residency history contract

**2026-12-31:** D publishes the residency facts (PRs #233 and #272) and the room roster (#284). How a residency correction after issuance reaches the invoice is still missing: see `contracts/current-delivery-gaps.md`. The text below is the original finding.

- **Actual locator**: `backend/src/main/java/vn/edu/hust/dmhust/modules/accommodation/application/roomassignment/ReadRoomAssignmentHandler.java` — `hasBlockingReservation`; `backend/src/main/resources/db/changelog/accommodation/001-room-assignment.xml` — `accommodation-001-room-assignment`.
- **Competing requirement**: BIL `### 2.2 Prepare and reconcile monthly charges`, `| BIL-Q02 |`; RES `### 2.3 Record check-in or a transfer`, `### 2.4 Cancel before check-in or record checkout`.
- **Counterexample**: transfer at 00:00 corrected after preview. A current status/count cannot identify the source room immediately before midnight or prove preview freshness.
- **False-positive check**: assignment persistence is intentionally read-only in Sprint 1; this is a missing Sprint 2 dependency, not proof existing code violates its shipped scope. Synthetic occupancy is explicitly guarded and cannot fill the gap.
- **Proposed correction / owner**: D publishes source-linked effective/recorded residency history, transfer/correction identity, revision/completeness; C+D+lead review freshness and handoff. No C edits to assignment lifecycle.
- **Acceptance evidence needed**: real producer contract test for midnight transfer, late correction, continuing overstay and source failure; exactly one billed night, no fake zero.
- **Affected**: US-S2-F15-004/005/006/009 and reading-correction consumers where tagged; PR-S2-BIL-02; BIL-Q02; exact blocked AC list below.

### F15-P00-02 — P1 / RESOLVED (records 29, 30 and 31): effective housing facts and scheduling delivery

**2026-12-31:** Housing serves the effective room and rent history and calls the obligation guard (PRs #266 and #269). The text below is the original finding.

- **Actual locator**: `specs/004-housing/spec.md` — `### US-S1-F04-009`; `backend/src/main/java/vn/edu/hust/dmhust/modules/housing/infrastructure/persistence/adapter/HousingQuerySupport.java` — `CURRENT_RENT`, `CURRENT_ASSOCIATIONS`; `backend/src/main/java/vn/edu/hust/dmhust/modules/housing/contract/RoomReservationProbe.java`.
- **Competing requirement**: BIL section 2.2; ROOM `| BR-RT-04 |`, `| BR-RT-15 |`, `| BR-RT-16 |`, `| BR-RT-32 |`, `| BR-RM-55 |`.
- **Counterexample**: today's rent is 1500000 but billed-month rent was 1200000; current-only lookup overcharges the old period. Months 3 and 5 already billed cannot permit a new schedule in month 4.
- **False-positive check**: effective rows already exist and must be reused. No claim that current directory queries are wrong for their existing audience. AC-S1-F04-009-01..07 remain deferred.
- **Proposed correction / owner**: lead assigns scheduling engineering owner; owner+C+D agree historical query and generated-obligation guard under a common lock protocol. Housing Manager remains business owner.
- **Evidence**: month/type/rent boundaries, initial creation mid-month, future billed gaps and scheduling-versus-issuance race with preserved original amounts.
- **Affected**: US-S2-F15-004; original US-S1-F04-009 / AC-S1-F04-009-01..07 as impact only; Room BRs cited in spec.

### F15-P00-03 — P1 / RESOLVED (record 31): money precision, rounding and ties

**2026-12-30:** the lead approved the BSP §5.2 rule as coded (`S2-F15-VND-HALFUP-LR-UUID-BYTE-V1`): [record 31](../../backend/docs/reviews/sprint2/31-approval-record-s2-f15.md). The text below is the original finding.

- **Actual locator**: BIL `### 5.2 Deferred case and technical refinement`; `backend/docs/design/erd-v1.md` — `## 1 Conventions`, money row.
- **Competing evidence**: BIL section 2.2 requires reconciliation but explicitly retains half-up/largest remainder as a proposal. Existing whole-VND rent storage does not decide reading/tariff precision.
- **Counterexample**: 100000 shared equally among three residents loses a dong with independent truncation. A mutable Student ID tie-break may change allocation on rerun.
- **False-positive check**: this is not a confirmed defect in a current calculator; none exists. Do not treat illustrative BSP numbers as an approved exact algorithm.
- **Proposed correction / owner**: C proposes and lead reviews units/scale/maxima, exact intermediate arithmetic, rounding stage and stable total ordering for ties before schema/calculation code.
- **Evidence**: equal fractional remainders, multiple rent segments, large values, fractional meter/tariff inputs, sum(shares)=room charge and sum(lines)=invoice total.
- **Affected**: US-S2-F15-003/004/005; PR-S2-BIL-02 / BIL-Q03. Exact monetary outcomes remain blocked.

### F15-P00-04 — P1 / RESOLVED (records 29 and 31): selected-batch issuance and recovery

**2026-12-31:** Batches are immutable, issuance is one transaction and replay is safe; schema G6 in record 31. Code of PR #285, merged with #293. The text below is the original finding.

- **Actual locator**: BIL `### 2.3 Issue monthly invoices and recover a run`; `### 2.4 Adjust issued charges and calculate debt`, no-charge reopening step; `backend/src/main/resources/db/changelog/db.changelog-master.xml` has no finance module.
- **Counterexample**: concurrent overlapping selections both see no original, then create duplicates. Another attempt issues one student before discovering a second is unready. A changed reading after preview makes issuance stale.
- **False-positive check**: whole-selected-batch readiness is approved; exact technical atomic/recovery mechanism is not. Do not incorrectly assert the BSP requires one specific persistence transaction or permits uncontrolled partial publication.
- **Proposed correction / owner**: C+lead review student-month uniqueness, no-charge identity/history, current-input validation, serialization, failure recovery and publication boundary before irreversible choices.
- **Evidence**: overlapping batches, failure during issue, rerun after lost response, no-charge rerun/reopen, input correction during issue, no false success publication on rollback.
- **Affected**: US-S2-F15-006 and AC-S2-F15-007-05; BIL-Q04.

### F15-P00-05 — P1 / RESOLVED for F15 (records 28, 29 and 31): ledger/as-of/clearance consistency

**2026-12-31:** Readiness query (PR #262), receipt posting (#270, #287) and D's clearance on it (#260, #288). F16's claims stay with F16. The text below is the original finding.

- **Actual locator**: BIL `### 2.4 Adjust issued charges and calculate debt`; PAY `### 2.3 Verify receipt and confirm payment`, `### 2.4 Resolve a rejected claim or incorrect posting`; NOT `### 2.3 Generate, reconcile and export a debt report`; RES section 2.4.
- **Counterexample**: invoice A owes 600000 and B has 700000 credit. Student-level netting falsely reports no debt. A December-posted correction for November must not rewrite a November posted-as-of balance. Concurrent receipt/reversal and clearance can accept stale zero.
- **False-positive check**: residency reconstructs effective time after late recording; finance posted-as-of intentionally follows recorded financial events. These are different questions, not a policy contradiction.
- **Proposed correction / owner**: C+lead with D/A approve one authoritative balance and correction/posting contract, atomic receipt/claim effects, reference/freshness/re-evaluation semantics and unavailable markers. D owns clearance transitions; C owns final charges and positive debt.
- **Evidence**: historical references before/at/after posting, partial/overpayment/reversal, no cross-invoice offset, adjustment below-zero rejection, payment/adjustment race against clearance and producer outage.
- **Affected**: US-S2-F15-007/008/009 and related tagged ACs; BIL-Q05, RES-Q03, PAY-Q03/04, NOT-Q03; BR-S2-PAY-02 where cited.

### F15-P00-06 — P1 / RESOLVED (records 29, 31 and 34): acyclic cross-owner contracts

**2026-12-31:** Modules meet only through contract packages, checked by ArchUnit; the audit and outcome contracts are agreed. The text below is the original finding.

- **Actual locator**: `backend/docs/architecture.md` — `## Module layout`, `## Persistence and concurrency`; `backend/src/test/java/vn/edu/hust/dmhust/architecture/ArchitectureRulesTest.java` — `modulesMeetOnlyThroughTheirApi`; housing `RoomReservationProbe` is an existing inversion pattern.
- **Counterexample**: finance imports accommodation for residence while accommodation imports finance for clearance; housing and finance can similarly depend on each other for rent and billed-month guard.
- **False-positive check**: bidirectional business information does not itself require bidirectional Java imports. A single finance module or consumer-owned contract ports may avoid a cycle; neither is approved merely by suggesting it.
- **Proposed correction / owner**: lead+C+D+A and assigned housing owner freeze module ownership, dependency DAG, contract versions, adapters and global lock order before code. No direct foreign repository/table reads or platform->business dependencies.
- **Evidence**: ArchUnit dependency/cycle tests and cross-owner query/event contracts with failure and transaction behavior.
- **Affected**: financial producer/consumer stories, especially US-S2-F15-008/009/010; all contracts in spec's handoff matrix.

### F15-P00-07 — P1 / RESOLVED (record 29, Q-2): executable Finance permission mapping

**2026-12-31:** The Finance operations are granted to Finance Staff only; the route matrix proves it (PR #252). The text below is the original finding.

- **Actual locator**: `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/contract/Operation.java`; `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/application/authorization/OperationPermissions.java` — `GRANTS`.
- **Competing requirement**: BIL `### 1.2 Actors and access`, BIL-Q01/03/04/05; `Sprint_2_Role_Responsibilities_Decision.md` — `## Decision`.
- **Counterexample**: reusing Housing Manager write permission blocks Finance or grants the wrong role finance writes. Reusing a general staff read can expose evidence beyond the billing purpose.
- **False-positive check**: absent Finance writes are not an existing privilege escalation. Finance already has selected read grants; they must not be confused with new finance operations or broad dashboard access.
- **Proposed correction / owner**: A+C+lead coordinate reviewed operation/record/field scopes and regression coverage. No unilateral shared catalog changes in P01.
- **Evidence**: Finance across buildings, admin-only/other-role denial, active-session revocation, CSRF, ownership and evidence privacy.
- **Affected**: US-S2-F15-001 and AC-S2-F15-010-04; BR-AUTH-03/04/49; original US-S1-F02-005 impact only.

### F15-P00-08 — P2 / RESOLVED (record 29, Q-3, Q-5 and Q-6): metering and tariff contract refinements

**2026-12-31:** Limits accepted, room cardinality stays in the application, no non-blocking review note. The text below is the original finding.

- **Actual locator**: BIL section 2.1 and section 5.2; section 2.2 tariff rules.
- **Counterexample**: accepting 99 valid file rows before the 100th invalid row violates whole-file acceptance. A late observation cannot silently substitute for missing cutoff coverage; undocumented rollover cannot become ordinary negative consumption.
- **False-positive check**: validity/duplicate/replacement policies are approved. File shape/limits, numeric scale/maxima, anomaly review thresholds, exact assignment/cutoff and correction mechanisms remain unapproved refinement; no threshold is inferred.
- **Proposed correction / owner**: C+lead agree import response/acceptance contract, cutoffs, evidence, assignment/tariff intervals and exception resolution. Ask BA only if technical refinement changes business meaning.
- **Evidence**: invalid-last-row atomicity, duplicate/conflict across accepted inputs, chronology, replacement segments, rollover limit and tariff first-day boundaries.
- **Affected**: US-S2-F15-002/003/005; PR-S2-BIL-01, BIL-Q01/03.

### F15-P00-09 — P1 / PARTLY RESOLVED (records 29 and 30): F15 review and trace baseline

**2026-12-31:** The stories and ACs are registered. 16 ACs have an accepted wording and one is deferred; 33 still wait. The text below is the original finding.

- **Actual locator**: `docs/traceability/registry.json` — `features`; `docs/traceability/source-lock.json` — `review_ref` and `files`; `.specify/memory/constitution.md` — `### IX. Executable Bidirectional Requirements Traceability` and gate table.
- **Evidence**: canonical registry contains S1-F01..11 and no F15. Lock records `Owner review of a1d08ee on 2026-11-28` and omits Sprint 2 BSPs. P00 strict validation passes the registered set only.
- **Counterexample**: deriving new ACs from unregistered BSPs while calling the existing checker PASS a source/requirement approval hides an unreviewed source-set expansion.
- **False-positive check**: no existing strict failure/source drift is alleged. This step provides a separate append proposal, leaving canonical data and source-lock intact.
- **Proposed correction / owner**: authorized humans review spec, semantic/design gate and source set; later reconcile registry additions and source lock through the existing process. Agent never runs `trace.py lock`, invents approval_ref or promotes historical BRs.
- **Evidence**: exact path/locator and parent integrity checks for this proposal, strict validation after authorized registration, and later real CI JUnit evidence at the implementation SHA.
- **Affected**: every US/AC needs human spec approval; all remain draft/blocked. This cross-cutting gate is additional to individual blocked_by lists, not a declaration that draft ACs are ready.

### F15-P00-10 — P2 / RESOLVED (record 29, RET-1 to RET-3): retention and dependency preservation (P01 refinement)

**2026-12-31:** Direct evidence reads satisfy 010-04; the retention workflow is deferred. The text below is the original finding.

- **Actual locator**: NOT `### 2.5 Retain notices, financial records and accommodation audit history`, `| NOT-Q04 |`; BIL section 2.3 source-basis preservation.
- **Counterexample**: disposing a residency/correction/evidence record after a shorter retention period can make a retained financial invoice or historical balance irreproducible. An unresolved balance/dispute still requires its evidence after nominal age.
- **False-positive check**: ten-year accounting-year-end policy and extensions are recorded BA decisions, not independently verified legal advice. Actual archive/disposal/storage mechanisms remain refinement and are not designed here.
- **Proposed correction / owner**: C+A+D+lead agree source retention dependencies, history coverage and authorized archive retrieval/disposal; no cleanup behavior or copied raw evidence is introduced now.
- **Evidence**: year-end boundary, unresolved-case and longer financial dependency extension; audit view privacy and gap reporting.
- **Affected**: AC-S2-F15-010-03/04; NOT-Q04. Added refinement does not invent a business retention duration.

### F15-P00-11 — P1 / RESOLVED: checker cannot register assigned Sprint 2 IDs (found during P01 validation)

**2026-12-31:** The checker on main accepts the S2 IDs (task T003). The text below is the original finding.

- **Actual locator**: `tools/traceability/traceability/trace.py` — `US_RE`, `AC_RE`, `BR_RE`, `TEST_RE` (lines 18–21 at audited HEAD).
- **Competing requirement**: user assigns `S2-F15`; approved BSPs define original `BR-S2-PAY-02`, `BR-S2-NOT-01/02`. Existing immutable Sprint 1 IDs must remain intact.
- **Reproduction**: import the unchanged checker and run `validate(repo_root, in_memory_canonical_plus_proposed_additions, strict=True)` with source prefix `backend/docs/`. It rejects 10 US-S2 IDs, 50 AC-S2 IDs and 3 real BR-S2 IDs: 63 ID-format errors, no other validation errors. Neither canonical registry nor checker was edited for this exercise. `TEST_RE` also only accepts TC-S1, a future evidence compatibility risk not tested by this no-test-link draft.
- **False-positive check**: canonical strict baseline still passes; this is a confirmed tool-format incompatibility for proposed registration, not evidence that the new source IDs are wrong or that the existing CI failed. No registry merge is performed.
- **Proposed correction / owner**: lead coordinates an explicitly reviewed checker/traceability compatibility change, preserving immutable Sprint 1 formats and all gates, with checker self-tests. C does not patch shared tooling or rename assigned S2 IDs to hide the problem.
- **Evidence needed**: actual checker accepts assigned S2 US/AC/original BR/test formats while retaining malformed-ID rejection and Sprint 1 regressions. Authorized human source-lock review remains a separate requirement afterward.
- **Affected**: all proposed F15 registration and later S2 test links; global prerequisite in addition to each AC's individual blocker list.

## Adjudicated non-defects / deferred cases

| Finding candidate | Evidence and disposition |
| --- | --- |
| ROOM stores its own rent/capacity in legacy PNG | Confirmed historical conflict with BR-RM-39, already absent from actual housing migrations. Retired diagram authority; do not recreate those columns or alter original PNGs. |
| Student business ID should be all financial FKs | Historical PNG key differs from implemented `student(account_id)` and assignment FK. Reuse stable existing identity; no schema rewrite justified. UUID/business-key tie-break semantics still need money-rule review. |
| Missing finance in ERD v1 | Intentional Sprint 1 abstraction; `backend/docs/design/erd-v1.md` section 9 explicitly defers PAYMENT_OBLIGATION. New reviewed finance design is needed, not a correction of applied migrations. |
| Room type Inactive prevents all check-in | `erd-v1.md` section 11.2 has old grouped wording, while RES section 2.3 preserves valid allocated check-in after type deactivation. Confirmed stale design wording for D's reviewed reconciliation; no shipped check-in mutation is present here. |
| Future billing protection contradicts month-end-only issue | No conflict: F15 does not issue new advance invoices, but must preserve existing generated obligations wherever they exist. |
| Effective occupancy history must equal financial as-of | Intentional semantic distinction; F05 reconstructs effective events, BIL-Q05 uses posted-time financial events. |
| Whole vacant month needs automatic zero/dormitory expense | Deferred. Conditional dormitory-cost fallback only if necessary and recorded; no automatic zero or new charge policy. |
| Refund/credit transfer/write-off missing | Explicit BA deferrals, not implementation defects or tasks for C now. |

## Gates, implementation delta and next review

| Gate | F15 state |
| --- | --- |
| G1 sources | Inventory drafted; approval/registration reconciliation outstanding. |
| G2 design | Proposal only; P1 choices unresolved. |
| G3 structural registry | Existing strict baseline PASS; F15 in-memory append has 63 format rejections (F15-P00-11), no other checker validation errors. Not registered. |
| G4 accepted spec | No human approval of these 10 stories/50 ACs; none ready. |
| G5 plan/tasks/analyze | Not produced in P01. |
| G6 schema | No finance schema approved or written. |
| G7/G8 build/evidence | NOT RUN for F15; no Java/migrations generated. |
| G9 human review | Requested, not fabricated. |

Required implementation delta after review: metering/whole-file acceptance and history, utility tariffs, rent/utility previews, invoice/no-charge recovery, linked adjustments, one posted-balance/as-of query, clearance/events, permission mappings, backend API handoff/OpenAPI and meaningful negative/boundary/race/rollback tests. Reuse applied housing/assignment/audit structures; new finance schema needs its own approved design. See spec.md for exact producer/consumer ownership and UI handoff gaps.

Review questions to carry into P02:

1. **Money and input contract (C+lead)**: accept or revise BIL section 5.2's deterministic rounding proposal, define stable tie ordering and numeric/file/cutoff constraints? Consequence: unblocks exact amount and input acceptance scenarios, not automatic schema approval.
2. **Cross-owner contract (C+D+A+lead/housing owner)**: who delivers deferred rent/type scheduling, and which acyclic contract/revision, freshness and failure rules govern residency, billed-month protection, clearance and reports? Consequence: prevents substitutes and stale debt-free results.
3. **Financial state/recovery (C+lead with D/A consumers)**: which reviewed atomic/recoverable selected-batch, no-charge reopening, posting/adjustment lock and publication mechanism satisfies the accepted observable behavior? Consequence: unblocks races/rollback evidence and future schema design.

Review also needs lead coordination for F15-P00-11. Request authorized review of the concrete draft spec and dispositions before implementation. No human approval is claimed. Source-lock, canonical registry, original BA, specs 001..011, code and frontend remain unchanged.

## Exact AC blocker index

Generated from the feature-specific proposal below; all entries remain proposed.

Validation recorded in this P01 step:

- `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`: exit 0, `TRACE VALIDATION PASSED (structural links only; semantic review still required)` for the unchanged canonical registry.
- Unchanged checker `validate` against in-memory canonical registry plus proposal, strict mode and `backend/docs/` source prefix: 63 assigned-S2 ID-format errors (10 US, 50 AC, 3 BR), zero other validation errors. This is a failed proposed-registration compatibility check, not a replacement PASS.
- Draft-only integrity inspection: unique IDs, one parent per AC, every US has ACs, all GWT strings and literal source locators present, referenced BRs exist, blocked criteria name findings, no approval_ref or fake implementation links. Result: 10 US, 50 AC, 5 draft / 45 blocked. This inspection does not change or replace the CI checker.
- Hash comparison confirms canonical registry, source-lock and the pre-existing frontend file content unchanged. No tracked historical spec/code/source edits are introduced; four new feature documentation files remain.
- No extension hooks are registered (`.specify/extensions.yml` absent). No branch change, staging, commit, Java, migration, Maven build or frontend test was performed. Required runtime/CI evidence remains NOT RUN.

- **F15-P00-01**: `AC-S2-F15-004-01`, `AC-S2-F15-004-02`, `AC-S2-F15-004-03`, `AC-S2-F15-004-04`, `AC-S2-F15-004-06`, `AC-S2-F15-005-01`, `AC-S2-F15-005-03`, `AC-S2-F15-005-04`, `AC-S2-F15-006-02`, `AC-S2-F15-009-02`, `AC-S2-F15-009-04`

- **F15-P00-02**: `AC-S2-F15-004-04`, `AC-S2-F15-004-05`

- **F15-P00-03**: `AC-S2-F15-003-02`, `AC-S2-F15-004-04`, `AC-S2-F15-005-01`, `AC-S2-F15-005-02`, `AC-S2-F15-005-03`, `AC-S2-F15-005-04`

- **F15-P00-04**: `AC-S2-F15-002-08`, `AC-S2-F15-006-01`, `AC-S2-F15-006-02`, `AC-S2-F15-006-03`, `AC-S2-F15-006-04`, `AC-S2-F15-006-05`, `AC-S2-F15-006-06`, `AC-S2-F15-007-05`, `AC-S2-F15-009-02`

- **F15-P00-05**: `AC-S2-F15-001-04`, `AC-S2-F15-002-08`, `AC-S2-F15-004-06`, `AC-S2-F15-007-01`, `AC-S2-F15-007-02`, `AC-S2-F15-007-03`, `AC-S2-F15-007-04`, `AC-S2-F15-007-05`, `AC-S2-F15-008-01`, `AC-S2-F15-008-02`, `AC-S2-F15-008-03`, `AC-S2-F15-008-04`, `AC-S2-F15-008-05`, `AC-S2-F15-009-01`, `AC-S2-F15-009-02`, `AC-S2-F15-009-03`

- **F15-P00-06**: `AC-S2-F15-004-05`, `AC-S2-F15-006-06`, `AC-S2-F15-008-05`, `AC-S2-F15-009-01`, `AC-S2-F15-009-03`, `AC-S2-F15-009-04`, `AC-S2-F15-010-01`, `AC-S2-F15-010-02`

- **F15-P00-07**: `AC-S2-F15-001-01`, `AC-S2-F15-001-03`, `AC-S2-F15-001-04`, `AC-S2-F15-001-05`, `AC-S2-F15-010-04`

- **F15-P00-08**: `AC-S2-F15-002-01`, `AC-S2-F15-002-05`, `AC-S2-F15-002-06`, `AC-S2-F15-002-07`, `AC-S2-F15-003-01`, `AC-S2-F15-003-02`, `AC-S2-F15-005-03`

- **F15-P00-09**: Global specification/registration review prerequisite; all proposed ACs, without inventing a ready status.

- **F15-P00-10**: `AC-S2-F15-010-03`, `AC-S2-F15-010-04`

- **F15-P00-11**: Global specification/registration review prerequisite; all proposed ACs, without inventing a ready status.

## F15-IMP-ROL-01 — Verified full rollover with a higher closing register

Classification is confirmed implementation defect. The locator is
`backend/src/main/java/vn/edu/hust/dmhust/modules/finance/domain/MeterReadingPolicy.java`,
`MeterReadingPolicy#consumption`. BIL `### 2.1 Capture, import and validate meter readings`,
step5 requires the documented register limit and observations to establish rollover delta.
Affected criteria are AC-S2-F15-002-06 and AC-S2-F15-005-02.

The reproducible counterexample is opening10, closing20, limit100 with verified evidence
of one full cycle. The prior implementation returned10 by choosing the nondecreasing
branch before inspecting evidence. The supported result is110. Underbilling severity is HIGH.
Rejecting the rollover merely because the closing register is higher would also discard
the supplied factual evidence. With no verified rollover, the same readings still yield10.

The fix tests verified rollover first and retains the ordinary positive-difference path
when no rollover is verified. TC-S2-F15-002-883 first failed with expected110/actual10,
then passed. TC-S2-F15-005-884 covers the room-charge entry point. ReadingBatchPolicy
checks the proof's meter, reference, both observations and configured limit before using it.
Structured evidence loading and the complete coordinator remain separate C work.
This is C's defect review under the recorded user implementation authorization.
Owner reviews and full workflow completion remain pending.
