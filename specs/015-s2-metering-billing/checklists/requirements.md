# Specification Quality Checklist: S2-F15 Metering, Monthly Billing and Debt

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](../implementation-resolutions.md) selects all11; [contracts/integration-v1.md](../contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 review context

Upstream-reconciliation.md supplies real merged/pending provenance and current no-amount D/snapshot/query/storage/guard/catalog fixes. Source-format/base-lock issues resolved by actual verification,not another unchecked proposal. Evaluate exact remaining owner questions and F15 G2/G4/G6 separately; old checkbox markers unchanged.

## P06 reviewer context

Concrete choices now supplied in [engineering-resolutions.md](../engineering-resolutions.md), not another request for63 answers. Re-evaluate existing unchecked quality items against p06 contracts/model/tasks; preserve every old checkbox. E01–E04 are real external actions, no forged readiness.

## P05 review context

The user confirmed the proposed directions and P02 Q1–Q5; [refinement-decisions.md](../refinement-decisions.md) distinguishes selected design from concrete residual R01–R10. Historical checklist markers below are retained, not newly approved. AN04/05/06/07 now have text/schema corrections; runtime proof and affected-owner/consumer acceptance remain pending. Evaluate the unchecked questions against this current baseline; do not treat the DOCX confirmation as fabricated A/D/lead signatures.

**Purpose**: Review the backend specification and explicitly distinguish document quality from implementation readiness.

**Created**: 2026-12-02

**Feature**: [spec.md](../spec.md)

**Review**: [findings and proposed design gate](../review-findings.md)

**Status**: Draft complete for human review and targeted clarification; not ready for implementation.

## Content Quality

- [x] Mandatory template sections completed in order: scenarios/testing, requirements, success criteria, assumptions.
- [x] Personas, business value, pre/postconditions and observable outcomes stated for all 10 stories.
- [x] 50 criteria have Given/When/Then behavior; each has one parent and each story has criteria.
- [x] All story/AC provenance includes an existing repository-relative path and literal locator; every linked BR points to its original source.
- [x] No fabricated BR, approval reference, stakeholder sign-off, performance limit, API route or storage schema.
- [x] Backend-only scope, UI/consumer gap handoff and financial deferrals stated explicitly.
- [x] Generic template preference for avoiding implementation details is applied to business behavior; the user's requested security/API/integration boundaries are retained in dedicated sections. No concrete implementation is generated.

## Requirement Completeness

- [x] PR-S2-BIL-01..04 and BIL-Q01..05 represented by source-grounded stories and scenarios.
- [x] Whole-file validity, duplicates/conflicts, meter replacement/rollover, tariff history, billable nights, selected-batch readiness, no-charge correction, adjustments and as-of debt covered.
- [x] Security, privacy, audit, temporal boundaries, race/failure and transaction-observable outcomes identified.
- [x] Leap/month length, exact midnight transfer, temporary absence, zero nights, stale preview and producer failure are explicit.
- [x] Existing Sprint 1 impacts identify original IDs; no supersession or status change is performed.
- [x] UI requirements retain sources and are not silently deleted, marked implemented or turned into frontend tasks.
- [x] Missing decisions are named blockers, not silently filled with industry defaults. No unresolved placeholder is disguised as approved behavior.
- [ ] Exact input/file/cutoff constraints and deterministic money/tie rules have human-reviewed concrete values (F15-P00-03/08).
- [ ] Contracts, batch recovery, no-charge reopening and correction concurrency have accepted precise semantics (F15-P00-01/02/04/05/06/07/10).

## Feature Readiness

- [x] Functional requirements map to story/AC groups with explicit sources and observable success targets.
- [x] Feature-specific registry append proposal parses and preserves canonical registry/BR statuses; no implementation links or approval_ref are fabricated.
- [x] Local integrity inspection confirms unique IDs, source locators, parent nesting and named blockers; this is not an alternate CI gate.
- [x] Current canonical strict trace validation passes; record its limited registered scope.
- [ ] Checker accepts the assigned S2 US/AC/BR formats. Actual in-memory checker validation returns 63 format errors, zero other validation errors (F15-P00-11).
- [ ] Authorized human reviews implementation spec and design gate, and accepts affected AC wording. Currently 5 draft, 45 blocked, none ready.
- [ ] Authorized source-set review and canonical registry/source-lock reconciliation are complete (F15-P00-09). Agent never writes source-lock.
- [ ] Plan, checklist/tasks/analyze, schema gate and implementation evidence exist. These are future phases, not P01 outputs.

## Notes

- This checklist is an agent document-quality inspection, not independent human approval or a passing implementation test.
- Numeric/file limits, rounding/tie outcomes and concrete endpoints remain undefined; affected criteria are blocked. They cannot be treated as executable complete contracts until clarified.
- Existing unchanged `trace.py` was exercised against an in-memory append only. Its S1-only regexes reject 10 proposed stories, 50 criteria and 3 original BR-S2 IDs. This limitation must be coordinated with lead; do not rename IDs, weaken the gate or patch tooling in this feature draft.
- Full backend build, HTTP/OpenAPI execution and CI evidence are NOT RUN; no Java/migration change needs such a claim in P01. No frontend checks are run or claimed.
- Proceed to `$speckit-clarify` after the user reviews this draft. Plan only accepted behavior, isolate blockers, and do not implement until the required review/gates exist.

## P04 reviewer-owned requirements-quality review (2026-12-02)

Appended here at the user's explicit requested destination; existing P01/P02 checklist text/markers above are preserved. New CHK items are reviewer-owned and unchecked, not implementation tests or approval. Audience: lead/PR reviewer before implementation; depth: financial integrity/security/dependency review. `$speckit-implement` reads these states and must not mark them complete.

- [ ] CHK001 Are every US/AC and its original source/BR references mapped to a test-first task and explicit expected evidence? [Completeness; tasks.md; Spec User Scenarios]
- [ ] CHK002 Are selected P02 money/cutoff/cardinality choices distinguished from accepted rules, with exact remaining numeric and tie decisions named? [Clarity; Spec Clarifications; research.md]
- [ ] CHK003 Are immutable invoice history, linked corrections and original due-date requirements consistent across schema, API and task assertions? [Consistency; Spec US007; data-model.md]
- [ ] CHK004 Are all import exception/duplicate/replacement/rollover and whole-file acceptance requirements explicit, including missing cutoff evidence? [Completeness; Spec US002; contracts/http-api.md]
- [ ] CHK005 Are exact line/share/total reconciliation and all-resident denominator criteria specified independently of implementation? [Measurability; Spec US004/005; Success Criteria]
- [ ] CHK006 Are leap/month length, midnight transfer/check-in, absence/no-show and zero-night distinctions documented without reopening approved policy? [Coverage; Spec US004/005]
- [ ] CHK007 Is the difference between interrupted issuance, lost response, rerun and controlled no-charge correction unambiguous? [Clarity; Spec US006/007; Q2; plan.md]
- [ ] CHK008 Are atomic posting/claim/adjustment and both-invoice correction/rollback requirements expressed with distinct receipt identity? [Coverage; Spec US007/008; dependency-contract.md C F16]
- [ ] CHK009 Are effective residency time, service period, posted time and committed report snapshot/reference separated consistently? [Consistency; Spec US008; plan.md As-of]
- [ ] CHK010 Are exact operation, row and field scopes documented for Finance, Admin-only denial, student ownership and D clearance without new inheritance? [Security; Spec US001/009; contracts/http-api.md]
- [ ] CHK011 Are cookie/session/CSRF, permission-before-disclosure and private evidence/reference restrictions complete for the agreed backend surface? [Security; contracts/http-api.md; Spec US001/010]
- [ ] CHK012 Are history/tariff/evidence reads, upload/file limits and error mappings absent from the P03 candidate explicitly resolved or blocked before claiming full AC coverage? [Completeness; contracts/http-api.md Version and handoff acceptance; Gap]
- [ ] CHK013 Does each C-D/A/housing/F16 handoff identify actual accepted revision, owner, transaction, global locks, freshness, failure and cross-owner evidence? [Dependency; contracts/dependency-contract.md; Gap]
- [ ] CHK014 Are final-charge incompleteness, not-yet-due debt, cross-invoice credit and correction after already-completed clearance requirements explicit? [Coverage; Spec US009; clarification-handoff.md; Gap]
- [ ] CHK015 Are proposed FK/unique/temporal constraints and every Entity.field citation aligned with the candidate data model, with unresolved constraints still blocked? [Consistency; data-model.md Candidate field locator index; tasks.md Phase 2]
- [ ] CHK016 Are fresh/upgrade/failed migration and retained source dependencies specified without editing applied changesets or cloning assignment/audit structures? [Coverage; data-model.md migration sequence; plan.md]
- [ ] CHK017 Are retention/accounting-year-end/extensions, private archive retrieval and unavailable-history expectations documented without invented legal approval? [Completeness; Spec US010; NOT-Q04; research.md]
- [ ] CHK018 Are UI-only expectations and deferred vacant utilities/refund/credit-transfer/write-off excluded without deleting existing IDs or statuses? [Scope; Spec Scope/exclusions and UI handoff]
- [ ] CHK019 Are planned TC names/tags and real CI evidence distinguished from registered/implemented acceptance and tool compatibility? [Traceability; tasks.md Format and evidence rules; F15-P00-11]
- [ ] CHK020 Are concurrency and rollback requirements supported by ownership-safe task dependencies, without parallel edits of shared catalogs/master/registry/source-lock? [Consistency; tasks.md dependency graph; plan.md locks]
- [ ] CHK021 Are draft/blocked status and actual approval prerequisites stated so no generated task implies the plan was accepted? [Clarity; tasks.md admission; design-gate.md]
- [ ] CHK022 Are performance/resource limits either source-backed and quantified or explicitly unresolved instead of invented targets? [Measurability; plan.md Technical Context; Gap]
- [ ] CHK023 Does the delivery definition include existing Sprint 1 regressions, backend HTTP/OpenAPI contract proof and actual same-SHA CI evidence without claiming frontend verification? [Completeness; tasks.md Final Phase; quickstart.md]
- [ ] CHK024 Is the lead/consumer review and source/checker compatibility action clearly assigned without an agent manufacturing approval_ref or source-lock review? [Dependency; review-findings.md F15-P00-09/11; tasks.md Phase 1]

P04 notes: these 24 additional items require reviewer evaluation; no generated [x]. Historical built-in 18/24 result remains historical, not a count for this appended review or proof of readiness.
