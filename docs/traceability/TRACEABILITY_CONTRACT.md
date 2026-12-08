# HUST DMS - Traceability Contract v3

## 1. Why this exists

A failing CI test must lead to: **JUnit testcase -> TC -> AC -> US -> actual original BR/PR/WBS path + exact locator -> impacted use case/DB/API/diagram decision**. Conversely, a BA rule change must identify every affected AC, code unit, migration, test and endpoint. A green build without this evidence is *not* a completed acceptance criterion.

This contract supplements (does not replace) the v2 adversarial diagram/design gate. Original source documents remain exactly where they are under the repository's existing `docs/`, potentially in nested folders. The agent MUST discover them rather than creating a new source folder. It MUST NOT edit original BA or diagrams to make tests pass.

## 2. Canonical ownership and IDs

**Sprint 2 source baseline, 2026-12-02.** `registry.json` also holds an optional
`source_documents` array for reviewed business sources whose implementation stories/ACs have
not yet been derived. Each entry has a unique `id`, nonempty `source_refs` with real path and
literal locator, and status `approved`, `scope_confirmed` or `historical`. The first two require
an `approval_ref` in the form `path.md#heading-anchor` to an existing recorded human decision.
The path is relative to the repository root, and the anchor is the slug of a plain Markdown
`#` heading (lowercase, punctuation removed except hyphens and underscores, spaces replaced
with hyphens). The checker verifies that the file and heading exist. The source lock tracks
the paths in `source_refs`. These entries establish source inventory and drift
detection, not requirement/test coverage. No BR, US, AC or implementation approval is invented
to make an approved source lockable. See `backend/docs/reviews/sprint2/00-source-reconciliation.md`.

| Node | ID convention | Definition lives in | Provenance rule |
| --- | --- | --- | --- |
| Sprint/feature | `S1-F01` ... `S1-F05`, WBS `1.01`...`1.09`; Sprint 2 `S2-F12` ... (folder number), WBS `2.01`...`2.08` | Original sprint CSV; Sprint 2 feature IDs per the lead's assignment | Do not rename older WBS items |
| User Story | `US-S1-F04-001`, `US-S2-F12-009` (sprint `S1` or `S2`) | Active Spec Kit `specs/<feature>/spec.md` | Reference real persona + WBS/source, not guessed BA approval |
| Acceptance Criterion | `AC-S1-F04-001-01`, `AC-S2-F12-009-02` | That US's `spec.md`, Gherkin example | Reference a parent US, actual BR(s) or other explicit source basis |
| Business Rule | Existing `BR-AUTH-...`, `BR-RM-...`, `BR-RT-...`; Sprint 2 BSP rules `BR-S2-ACC-...`, `BR-S2-APP-...`, `BR-S2-PAY-...`, `BR-S2-NOT-...` | Original BA file(s) under `docs/` | Keep **original ID**; do NOT invent/renumber BR IDs |
| BA process | Existing `PR-AUTH-...`, `PR-RM-...`, `PR-RT-...` | Original BA | Link in prose/source locator, never treat PR as BR |
| Decision/design finding | Existing design review IDs and owner decisions | `docs/reviews/sprint1/` | Agent proposal is never an approval |
| Test Case | `TC-S1-F04-001-01` or `TC-S2-F12-009-01` (or `-001` for multiple) | Registry + actual Java test method | One method may prove multiple ACs; name exact method |
| Code/DB/design asset | Stable local IDs `CODE-*`, `DB-*`, `DESIGN-*` | Registry | Point to actual path and symbol/changeset/diagram |

**IDs are stable.** Text edits do not renumber IDs. If requirement meaning changes incompatibly, mark old criterion `superseded`, add new ID, record impact/deprecation and obtain PO/BA confirmation. No deletion of historical links just to make coverage look green.

Source ownership is **not** inverted: original BA retains normative BR wording; Spec Kit owns proposed/approved US & AC; registry holds machine-readable links, not duplicated BR definitions; code contains grep-friendly `TRACE:` comments; test methods have `@Tag` IDs. CI output is **generated** from actual JUnit XML, not manually entered PASS fields.

## 3. Graph and integrity invariants

```text
WBS --supports--> US --contains--> AC --constrained_by--> BR (zero/many when source genuinely has no BR)
                     |                |                    |
                     |                +--> TC -> JUnit XML verdict
                     |                +--> CODE -> Java symbol
                     |                +--> DB -> Liquibase changeset
                     |                +--> DESIGN -> original diagram/decision
                     +----------------> feature spec path
BR <--- inverse edges generated automatically: impacted US/AC/TC/CODE/DB/DESIGN
```

- A US must have at least one AC, and every AC belongs to exactly one US. One BR can constrain many ACs, and one AC can depend on multiple BRs. Do not force artificial 1-to-1 links.
- A BR-driven AC (`basis: BR`) must link to actual BR IDs registered with **source path and exact text locator**. The original BR must exist in that source. No placeholder BR or fabricated approval.
- Infrastructure/technical acceptance can use `basis: WBS|TECHNICAL|DECISION` and `br_ids: []` with evidence, rather than manufacturing a business rule. Explain the basis in the AC. This is an explicit exception to BR linkage, not a way to hide an omitted business rule.
- `status` for AC: `draft` (not ready), `ready` (authorized, agreed testable contract), `in_progress`, `implemented`, `blocked`, `deferred`, `superseded`. `ready/in_progress/implemented` require `approval_ref`. Automated script checks presence of approval_ref **but cannot verify the approver's identity**; reviewer must inspect the linked decision.
- `blocked` requires `blocked_by` (e.g. decision/finding IDs); `deferred` requires `reason`. Neither is counted PASS. A high-risk diagram finding blocks the related feature regardless of registration status.
- `implemented` requires at least one code reference and one executable JUnit test with class + method. For an AC whose basis is not `BR` (a technical, WBS or decision AC implemented by configuration, CI or a migration), a `delivery_links` or `db_links` entry may stand in for the code reference (decision 2026-11-21, `backend/docs/reviews/sprint1/06-approval-record.md` Q6 A). A BR-driven AC always needs code. For all BRs attached to this AC, the test links must jointly account for the BR IDs. Merely listing a test class or adding `@Tag` is not evidence the business assertion is correct.
- Each code link has an actual path, class/method symbol and a nearby discoverable `// TRACE: US-... AC-... BR-...` marker. Each registered test method has exact method-level `@Tag("AC-...")` and applicable `@Tag("BR-...")`; registry `class_name#method` maps to the JUnit XML test case. Do not use class-wide `@Tag` to claim every test covers every AC.
- DB `db_links` point to immutable Liquibase changesets when the criterion is database-enforced; `design_links` connect approved diagram corrections and source diagram paths. `delivery_links` map CI/CD workflows, `Dockerfile`, `render.yaml`, profiles, OpenAPI contracts and smoke scripts to technical ACs. A conceptual ERD attribute is not automatically a physical column. A green JUnit run is not a deployed-service smoke test.
- A `confirmed` BR registered in the feature scope must be mapped to an AC; unresolved/out-of-scope BRs must be recorded explicitly as source scope exclusions, not silently omitted from a claimed 100% requirement coverage.

## 4. Files in the *real backend repo*

```text
docs/                             # already exists: DO NOT duplicate BA/ERD source
  reviews/sprint1/                 # v2 design audit and human approval gate
  traceability/
    registry.json                  # canonical graph links, versioned in git
    source-lock.json               # hashes of actually reviewed original sources
    TRACEABILITY.md                # optional human-readable derived reverse index
specs/<active-feature>/spec.md     # US/AC prose and exact IDs
specs/<active-feature>/plan.md
specs/<active-feature>/tasks.md    # task IDs must mention US/AC/BR
tools/traceability/traceability/trace.py  # provided, stdlib Python
src/main/java/...                 # code with TRACE marker where use cases live
src/test/java/...                 # JUnit @Test + method-level @Tag
src/main/resources/db/changelog/  # append-only migrations
target/surefire-reports/           # actual JUnit XML (not committed)
target/failsafe-reports/
target/traceability/              # generated JUnit trace evidence (.json + .md), CI artifact
.github/workflows/..., Dockerfile, render.yaml # link via delivery_links where relevant
```

Registry JSON fields and required formats are specified in `templates/traceability-registry.schema.json`, with an empty starter file at `templates/registry.template.json`. Before writing approved code, the agent should write one real example per feature from actual docs and complete the graph gradually. No fake business stories in the starter.

## 5. Requirements-to-tests workflow

1. **Source audit**: find actual document, rule ID, source status, owner reconciliation. Record OPEN/CONFLICT instead of guessing. Diagram review and counter-review can create impacted references before US/AC are authored.
2. **Establish baseline** (`00C`): create registry for in-scope actual BRs, draft US and AC, source locator, status, explicit approval or blocker. `draft` entries are not test claims. `source-lock.json` is written only after human-reviewed baseline (`--review-id`).
3. **Specify**: put canonical US and AC text directly in `spec.md` and update registry references together. Gherkin must be observable: initial state, actor, operation, result, forbidden case and boundary. In `spec.md`, list relevant BR IDs and source paths; the full wording remains BA-owned.
4. **Clarify**: get approval for unresolved contract/status/permissions/identity; preserve stable IDs. If a critical AC is OPEN, leave blocked, not implicitly implemented.
5. **Plan**: map each AC/BR to planned use case, controller/DTO, permission, table/constraint, migration and test mechanism; distinguish domain assertion, API assertion, DB constraint and security assertion.
6. **Tasks**: every implementation/test task includes exact `[US-...][AC-...][BR-...]`; technical tasks use `[WBS ...]` with their AC link. Split a task if it references unrelated ACs.
7. **TDD/implement**: write failing meaningful tests first, then correct code. Update registry code/test/db links in the same PR as code. Do not mark `implemented` while only scaffolds/mocks exist.
8. **CI**: parse Surefire/Failsafe XML from a **clean Maven verify**, not stale reports. Report PASS/FAILED/SKIPPED/NOT_RUN per test, AC, US and BR. All `implemented` ACs must have running passing tests. A merely declared test or a skipped test cannot count PASS.
9. **Converge/review**: independently challenge test assertions (positive, negative, IDOR, concurrency, temporal data). The checker verifies structure and execution, not whether the test assertions correctly cover the rule.
10. **Deployment failures**: map failed CD configuration/health probe or migration to a real technical AC via `delivery_links`, WBS/source and a redacted deployment incident report. CD evidence is separate from JUnit XML: `evidence` does not pretend to check Render/Neon deployment state.
11. **Change impact**: on any code/BA/spec/test/diagram change, compute reverse impact graph first. Add or revise AC/BR links and tests deliberately; run focused and full regression; leave an evidence-based change summary in PR.

## 6. Verification commands

From repository root:

```bash
# Test the checker itself (no external Python dependencies)
python3 -m unittest discover -s tools/traceability/traceability/tests -p 'test_*.py'

# Baseline audit before Spec Kit specs and human approval exist
python3 tools/traceability/traceability/trace.py validate

# After PO/BA/source-owner has reviewed the actual source snapshot
python3 tools/traceability/traceability/trace.py lock --review-id 'approved PR / decision reference'

# CI / pre-merge: block dangling links + unreviewed docs changes
python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict

# Actual Maven test execution (postponed until real code/tests exist)
./mvnw -B -ntp clean verify
python3 tools/traceability/traceability/trace.py evidence --source-prefix backend/docs/ --strict --reports target/surefire-reports target/failsafe-reports

# Reverse lookup by BR, AC, US, exact JUnit class#method or file
python3 tools/traceability/traceability/trace.py impact --br BR-RM-03
python3 tools/traceability/traceability/trace.py impact --ac AC-S1-F04-001-01
python3 tools/traceability/traceability/trace.py impact --test 'vn.edu.hust.dmhust.modules.room.RoomServiceIT#duplicateRoomNumberRejected'
python3 tools/traceability/traceability/trace.py impact --file src/main/java/path/to/RoomService.java
```

Generated reports: `target/traceability/trace-evidence.json` and `target/traceability/trace-evidence.md`. Put these in CI artifacts; never make source changes in CI to appease a failed gate. The source lock is a change detector, not a human approval mechanism: an agent must not use `lock` to silently bless modified BA files.

## 7. Pass/fail rules, anti-gaming and limitations

- CI **fails** on broken references, missing locators, missing on-disk code/test links for `implemented` ACs, missing method-level tags, missing reviewed source lock, source drift, failed/skipped/not-run linked tests, and absent/unparseable JUnit evidence.
- A CI success is **not** proof that all Sprint 1 backlog scope was implemented. Count `ready`, `draft`, `blocked`, `deferred` and `superseded` ACs separately. Sprint completion requires an owner-reviewed in-scope baseline and independent missing-requirement review, not just successful tests for the registered subset.
- A JUnit PASS does **not** guarantee meaningful assertions, realistic fixtures, correct concurrency, real Google OIDC, real deployment or adequate coverage; those need code review and environment-specific checks. There is no fake '100% business rule coverage' metric.
- Java source method/tag scanning deliberately supports simple JUnit 5 method annotations; parameterized tests or renamed display cases require exact `junit_case_name` and careful review, and may need a project-specific scanner extension. Never weaken the gate by skipping unreadable cases.
- For image/diagram evidence, the CLI only checks file presence and prints `UNVERIFIED_VISUAL`; actual human/agent visual interpretation and v2 design gate remain mandatory.
- Tool only checks registered source files, including `source_documents` when present. It cannot discover an unregistered document or a BA rule never mapped to an implementation AC. Source-only Sprint 2 entries are not included in the AC reverse matrix or JUnit coverage. `00-preflight-audit.md`, `00A`, `00B`, `00C` and sprint source reconciliation must identify omitted requirements.
- Preserve full source hashes and test results as immutable CI artifacts per commit; do not assert historical CI results using local tests from a different commit.
