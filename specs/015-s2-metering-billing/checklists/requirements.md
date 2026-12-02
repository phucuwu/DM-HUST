# Specification Quality Checklist: S2-F15 Metering, Monthly Billing and Debt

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
