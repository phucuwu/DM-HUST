# S2-F15 P03 proposed design gate

**2026-12-02: BLOCKED for implementation and Phase 1 freeze.** This feature-local proposal is not approval or modification of the canonical historical gate. The user requests concrete artifacts with blocked items isolated; generic skill instructions to resolve research unknowns cannot manufacture human decisions.

All 11 findings in review-findings.md remain open. Single finance ownership and consumer-owned input ports are candidates, not closure of findings 01/02/05/06/07. Q1..Q4 remain selected proposals under 03/04/08; retention 10, trace/governance 09 and S2 checker 11 still require owner action. Zero ACs ready; no approval_ref/source-lock/canonical registry changes.

| Package | Admission / reviewer |
| --- | --- |
| plan/research | Confirmed requirements distinguished from candidate design; Phase 0 incomplete due explicit NEEDS CLARIFICATION |
| data-model | ERD/constraints/upgrade proposal, G6 blocked; C/lead plus D/housing/F16 owners |
| HTTP/OpenAPI proposal | Exact candidate routes/DTOs only, not runtime OpenAPI or agreed API; lead and affected consumer/frontend reviewers must freeze before code |
| dependency contract | Candidate p03-draft-1, ownership/locks/freshness unaccepted; A/D/C/housing/lead |
| quickstart | Future evidence guide; no working F15 endpoint or test result claimed |

Adversarial cases: concurrent inserts both see absent invoice; producer changes after preview; two receipt moves lock opposite invoices; debit arrives between debt check and D commit; current price differs from billed month; posted timestamp predates visibility of a committed event; tariff/meter overlap invalidates accepted import assumptions; delivery fails after source commit. Contracts/test protocol must resolve each; prose alone is not proof.

Before implementation: accepted spec and ready ACs, approved numeric/input/cardinality rules, API/producer/consumer/DAG/global locks, source/checker compatibility via lead, approved G6 schema, then tasks/analyze and required reviews. No executable tasks.md now. Independent accepted slices may later proceed without D only when their own gates pass.

## P03 validation evidence

Canonical `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` passed structurally on 2026-12-02; it does not register or approve F15. Static inspection confirmed eight review artifacts, local Markdown links/fences, whitespace and all schema references for 13 candidate operations. Auth cookie name was checked against actual AuthCookies.ACCESS; unsafe operations document CSRF. This is not OpenAPI lint, HTTP execution, schema migration execution or semantic contract approval. Full backend/CI evidence remains NOT RUN. Original spec/ACs, canonical registry/source-lock, Java/migrations and pre-existing frontend contents were not edited in P03. No extension hooks registered. Commit/push of documentation follows the user's standing authorization; no merge/deploy.

## P04 task/checklist handoff

On 2026-12-02, tasks.md adds 140 conditional tasks with exact feature-qualified IDs, dependencies, planned files and evidence, including 50 AC-specific RED-test/implementation pairs. Seven isolated pure-domain test-authoring tasks have conditional [P]; shared catalogs/master/registry are serialized. checklists/requirements.md preserves all old markers and appends 24 unchecked reviewer-owned quality questions at the user-requested destination. data-model.md adds candidate Entity.field locator anchors for migration task citations without approving schema. Existing G2/G4/G6/G9 and F15-P00 blockers remain; G5 analysis/acceptance is still missing. Lead review of the concrete task/contract/schema/requirements package is requested before implementation. No task completed or new test executed by generation.
