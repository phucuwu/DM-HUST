# Specification quality checklist · S2-F16

Created 2026-12-29 for [the backend specification](../spec.md).

- [x] The six stories identify actors, business outcomes and independently observable scenarios.
- [x] Every AC has one parent, a Given/When/Then result, source locators and applicable original rules.
- [x] Ownership, concurrent decisions, rollback, time boundaries, retention and downstream reconciliation have concrete review cases.
- [x] Scope, UI handoff, deferred workflows and existing Sprint 1 impact are explicit.
- [x] Success criteria can be measured without choosing a framework, schema or QR format.
- [x] Technical alternatives and dependencies are identified in the separate design gate.
- [ ] Lead and relevant producers/consumers have reviewed G1–G5 and authorized the affected implementation contracts.
- [x] A human has approved the derived US/AC. No runtime tests or acceptance outcomes are claimed at specification time.

## Lead and contract-owner review before implementation

Review baseline `f8b3dbdd`, 2026-12-29. The earlier markers retain their original meaning. The questions below assess whether the requirements and task handoff are sufficiently precise. A reviewer marks each item and links the reviewed revision and actual decision. Implementation and CI evidence belong to [tasks.md](../tasks.md).

### Authority, scope and HTTP compatibility

- [ ] CHK001 Can each of the 19 ACs be traced to one story, its original BRs, a method-level test and a task that changes the owning backend files? [spec.md; tasks.md]
- [ ] CHK002 Do the requirements distinguish current Finance authority, active approved student ownership after checkout, administrator-only denial and identical responses for missing and foreign references? [001-01/02, 004-01; G1]
- [ ] CHK003 Do all 16 candidate operations define accepted fields, success and error bodies, binary exceptions, replay, operation scope and compatibility with cookie/CSRF/CORS and existing staff invoice reads? [contracts/openapi.proposed.json 0.2.0; contracts/http-handoff.md]
- [ ] CHK004 Are pagination bounds, tie ordering, empty pages and freshness explicit enough for consumer review without adding a client deliverable? [contracts/http-handoff.md §Page and wire examples]

### Instructions, claims and bank verification

- [ ] CHK005 Are the effective boundary, one active account, stable invoice reference and three fallback states testable against one bank-approved example? [002-01/02/03; G2]
- [ ] CHK006 Are file count, byte boundary, accepted types, retention and read permissions defined separately for student evidence and the Finance-only bank extract? [003-01, 006-03; G3]
- [ ] CHK007 Do the criteria distinguish an exact submission retry, an independent installment, a linked resubmission and a transfer already sent before settlement? [003-01/04]
- [ ] CHK008 Are the due-date boundary, no-expiry rule, withdrawal/confirmation race and permitted terminal decisions objectively distinguishable? [003-02/03; plan.md §Transaction boundaries and failure]
- [ ] CHK009 Is the canonical bank identifier scoped to a stable receiving account even across rotation, with explicit behavior when Finance lacks a verified identity, claim or single invoice link? [004-01/02/03; G4]
- [ ] CHK010 Are actual whole VND credit, foreign-currency evidence, partial receipt and excess on the source invoice specified with numerical examples? [004-04; spec.md §Clarifications]

### Corrections, dependencies and delivery evidence

- [ ] CHK011 Do correction criteria specify original history, mandatory reason, eligible move rollback across both invoices, and committed reversal to exceptions when the target is ineligible? [005-01/02/03]
- [ ] CHK012 Are the historical reporting cut, live clearance completeness, permitted event recipients and financial evidence retention each tied to their actual producer and consumer? [006-01/02/03; contracts/dependency-contract.md]
- [ ] CHK013 Does the data model identify FK direction, uniqueness, correction history, the finance include order and preservation of Sprint 1 data across fresh and upgrade paths? [data-model.md §Migration review]
- [ ] CHK014 Do the delivery requirements identify which failures require a full rollback, when the bank or consumer can be unavailable, and which real PostgreSQL race distinguishes both cases? [quickstart.md §Evidence to collect; G4/G5]
- [ ] CHK015 Are real producer revision, reviewer, missing artifact and unblock evidence identifiable for each blocked slice, including C-10 and the F15 receipt posting seam? [plan-gate.md; contracts/dependency-contract.md]
- [ ] CHK016 Do the tasks distinguish a red test commit, a complete slice PR, trace links and a CI run proving the tested revision while preserving original Sprint 1 behavior? [tasks.md; quickstart.md]
