# S2-F15 P07 reconciliation analysis — 2026-12-08

## Current executable evidence

See implementation-progress.md and ledger-green-evidence.json for actual domain code and final unit/static checks. User authorization is real and linked; earlier no-code/no-approval statements are history. Full verify failed for Docker/Testcontainers, not skipped; no original workflow AC is implemented or CI-verified. All consumer/source/shared-code boundaries remain.

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.

## P08 validation scope

P08 selects concrete answers to all11 P07 issues; sources/IDs/AC GWT/statuses and canonical registry remain unchanged. Exact consumer DTOs and transaction failure/lock protocol are documentation-only. Existing142 tasks retain IDs and checkbox states; current assertions point to the selected v1 offers. No source/owner approval, producer delivery or Java/HTTP/PG benchmark evidence is fabricated. P07 reports below remain provenance.

Executed P08 checks: strict canonical trace validation PASS; check_lock empty errors, canonical registry/source-lock/feature delta unchanged; all50 AC GWT match spec/tasks,5draft/45blocked/0ready;142 task IDs/checkbox states unchanged. All11 resolution sections and11 question dispositions present. All JSON parses;263 OpenAPI local refs resolve and regex patterns compile; HTTP paths/components unchanged (version-only API change).97 local Markdown links resolve. Git diff whitespace check PASS. Existing frontend dirty file hash unchanged. These are structural checks, not semantic owner acceptance, a standards OpenAPI lint, JUnit, PostgreSQL race test or measured benchmark; none of those runtime checks was run for this documentation step.


## Result and evidence boundary

Main `065527cdd6cd53da16859b4d9567711ccc41b619` was integrated and pushed as `b5e1bcb6add551385821a44856497f6a36f64842`. All11 pending PR inventories/diffs and relevant published contracts were compared at pinned heads; none was merged into F15. See [upstream-review.json](upstream-review.json) and [upstream-reconciliation.md](upstream-reconciliation.md) for exact sources and counterexamples. This is specification/contract/task reconciliation, not a full security audit of every PR, new diagram rendering or upstream CI execution. Historical visual-review limitations in review-findings.md remain.

Applied corrections cover actual Finance permission names, merged lock order, shared retry/defaults, pure snapshot consumer queries, stable D stay/guard boundaries, no-amount D field scope, post-FINAL review, gapless public feed pagination/retention, A-owned audit/report/notice integration, C-owned BYTEA evidence and the recorded15k-invoice/3s query target. Five original user policy selections are preserved. Old format/base-source-set/S3 blockers are no longer active. Q01–Q11 in [questions-before-implementation.md](questions-before-implementation.md) name the remaining owners and artifacts.

## Executed checks

- Canonical `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`: PASS after actual F15 draft registration. `check_lock` on canonical registry: empty error list. Existing registry records are unchanged; only F15 draft graph appended. Source-lock matches merged main, no lock command or source/tool/constitution/CI edit authored by C.
- Merged checker self-tests:32 PASS with canonical workspace temporary root and escalated filesystem access. Initial sandbox temp attempts failed permissions; default Windows8.3 TEMP caused root-path comparison failures. The unchanged tests pass using the resolved workspace temp root; no test/path check was weakened. The invocation below records the environment correction.
- 10US/50AC retained,5draft/45blocked/0ready. Parents/source refs/BRs/status/blockers preserved. Only blocked draft AC001-04 and009-01 GWT refined explicitly for D BA-9; old/new wording logged and matching spec/tasks/feature-delta/canonical wording verified. Other48GWT unchanged. No approval_ref or code/test/db/runtime evidence link invented.
- 142unique feature-qualified tasks: original T001–T140 preserved plus T141/T142 performance proof. Dependencies acyclic; only completed read-only T003 checked.186 distinct task field citations resolve to data-model.md. All50 RED task assertions match their AC wording.
- All candidate JSON parses. Proposed OpenAPI has29paths/33unique operations,263local refs resolve,33patterns compile; path parameters and unsafe-method required CSRF headers statically checked. Removed draft generic audit endpoint is A-owned. These checks are not standards OpenAPI lint, real HTTP behavior or fresh-authorization proof.
- Existing dirty frontend mock SHA256 remains `26171599d94d5445297303f3a1f1cedec26835ea3d0057dcfa92ec520cb35cca`. No frontend/old-spec status/link or A/D implementation changes authored in this reconciliation. Main history was integrated as reviewed upstream content. DOCX not staged/recreated.

Checker invocation that passed (from repo root, filesystem escalation required on this host):

```powershell
python -c "import tempfile,unittest,sys; from pathlib import Path; root=Path.cwd().resolve(); p=(root/'.tmp-f15-checker').resolve(); assert p.is_relative_to(root); p.mkdir(exist_ok=True); tempfile.tempdir=str(p); suite=unittest.defaultTestLoader.discover('tools/traceability/traceability/tests',pattern='test_*.py'); result=unittest.TextTestRunner(verbosity=1).run(suite); sys.exit(not result.wasSuccessful())"
```

## Gate and limitations

GO for owned refinement/review and draft trace registration. BLOCKED for affected Java/migration implementation until actual F15 accepted slice/G2/G6 and required producer/consumer revisions are available. US001–003 are a proposed independent starting slice, not already admitted. Do not wait cyclically for D adapters before publishing an admitted C contract/guard slice. D administrative state and A report/notice/audit UI remain their owners' deliverables.

No Maven verify, real PostgreSQL F15 migrations/HTTP/race/performance test, standards OpenAPI lint or F15 CI execution was run in this docs-only step.32 checker tests do not prove backend behavior or the3s target. Review questions are integration/approval facts; do not ask the user again to select rounding, atomic issuance, cutoff or cardinality already selected.

## Historical P06/P05 reports — retained provenance, superseded current blocker state

# S2-F15 P06 concrete-resolution analysis — 2026-12-03

## Current result

The user explicitly delegates choosing/applying concrete engineering solutions; engineering-resolutions.md records the real instruction and answers Q01–Q63. C-owned selection gaps in historical R01–R10 are filled; four real external actions E01–E04 remain. No claim that another developer has accepted/delivered a contract, a human source lock exists, the canonical gate is approved, or runtime F15 is implemented. Full API is p06-concrete-1, 34 operations/30 paths/45 schemas; values in validation-limits.json, complete HTTP/typed external handoff and physical model/task citations updated.

## Re-evaluated design findings

| ID | Counterexample / chosen correction | Disposition |
| --- | --- | --- |
| AN01/02/03 | Agent cannot turn direction delegation into delivered producer/code/source/checker approval. Prepared concrete reviews and shared checker recipe, kept canonical assets unchanged. | E01/E02/E03 external, not a missing C technical choice |
| AN04/05 | Early schema tests need future master, early auth needs future workflows. Explicit prefix Liquibase schema tests then T027 full boot; T038 subset then T139 full routes, no fake FinanceAccess resource. | Text addressed, runtime NOT TESTED |
| AN06/07 | Preview opaque; incomplete fields forced false totals. Calculation/source refs and complete-vs-null totals/known partials remain exact; full missing route surface now supplied and histories/row reports SQL-paginated. | Concrete candidate corrected, E03 freeze and HTTP proof pending |
| AN08 | Missing real adapters/global writer participation. Exact v1 port/coverage/locks/failure offers supplied, actual revisions/assignees not fabricated. | E02/E03 external |
| AN09/10 | Undefined bounds/storage/history/retention mechanisms. NUMERIC18,6/money28, file5MiB/CSV50000/manual500/batch250, assignment tariff, typed history/outcome/S3 and dependency holds now chosen. | C design supplied; E03/E04 real acceptance/provisioning pending |
| AN11 | Decimal regex rejected1.5 or lost null while constraining fields. Exact patterns fixed, nullable branches retained and checked; no physical floating point. | Static corrected, no runtime validator claim |
| AN12 | A global UNIQUE correction ID on adjustments prevents one corrected room reading affecting several invoices. | Changed to UNIQUE(invoice_id,source_correction_identity), separate origin identity unique; three-invoice retry example passes; T023/T024 real DB test required |
| AN13 | A timestamp alone does not identify an immutable committed cut; transaction can commit later or share microsecond posting time. | Explicit FinancialReference(asOf,ledgerRevision)+shared fence, original reference repeated by consumers. Not physical commit-wall-clock evidence; exact distinction exposed for E03, never silently claimed equivalent |
| AN14 | Non-null parent current_revision FK would reference child before child exists. | Preallocated UUID plus deferred FK added after both tables; same transaction inserts both. G6/runtime test pending |
| AN15 | 500-row JSON source could bypass bad50000-row file by selecting valid subset; huge history response unbounded. | Manual rows must equal complete staged JSON; CSV parse entire source, summary first100 and paged reports/history. Valid baseline acceptance separate from missing monthly charge coverage |

## Executed P06 checks

- Canonical strict trace validation PASS (structural existing registered set only).
- All10 US and50 AC original IDs, exact GWT/source refs/BR/status/blockers unchanged; 5draft/45blocked/0ready. No invented approval_ref or canonical registry links.
- All63 numbered answers present, 140 unique unchecked tasks and explicit dependency DAG acyclic; all50 RED assertions/applicable method tags retained. 186 exact field labels resolve in model/task citations, six F16 dependency labels intentionally not migrated by F15.
- Candidate JSON parses; 34 operationIds unique, all30 path parameter sets/required CSRF/cookie security verified; all271 internal refs resolve,33 regexes compile. Incomplete Invoice/known amounts retain nullable types, authoritative incomplete branch explicitly null. No503/shared ErrorKind change. These are static checks, NOT a standards OpenAPI lint/runtime HTTP test.
- Independent Python Fraction/UUID design examples:100000 split equal nights gives33334 to smallest unsigned UUID,33333 to others; 10/30*1200000+20/30*1500000=1400000; bounds reject excess scale/range/exponent/backslash; one correction yields three per-invoice effects and retry remains3. These fixtures are synthetic design evidence, NOT JUnit or producer integration.
- In-memory canonical+delta still yields exactly63 ID-format errors (10US/50AC/3BR), zero other validation errors; expanded source-lock check separately reports source path set changed. Do not present baseline PASS as F15 registration approval.
- Markdown links/whitespace checked; canonical registry/source-lock and pre-existing frontend content hashes preserved. DOCX is not required by tracked artifacts, not staged or recreated if the user moves/removes it. No frontend implementation/task/test, no source BA/shared tooling/CI/root-agent edits.

## Actual limits and next execution boundary

No Maven verify/real PostgreSQL migration/HTTP/OpenAPI-lint/race/CI F15 execution is claimed. No Java or SQL migration created while ACs are not actually ready/admitted. E01 reviewer/tooling/source gate, E02 real producer/global participation, E03 consumer/shared catalog/G6/temporal review, E04 real private storage must be completed for affected slices. C has supplied concrete technical answers and handoff rather than asking the user to choose again. D administrative transitions and A report/notification/F16 self-service implementation remain outside C-F15.

## Historical P05 report (retained for provenance; not current missing-choice state)

# S2-F15 P05 refinement analysis (saved report)

## Baseline and decision

Input HEAD `d134b5c968b8c47b094dd2cd6eca313b0664664d`; branch `feat/s2-metering-billing`; client date 2026-12-02. This is a feature-owned refinement after the user's actual confirmation, not new implementation or automatic lead/consumer approval. See [refinement-decisions.md](refinement-decisions.md) for verbatim provenance and all 32 dispositions.

## Findings re-evaluated

| ID | Previous finding / counterexample | P05 correction and remaining outcome |
| --- | --- | --- |
| AN01 | BA approval mistaken for full spec/admission; zero ready ACs | Actual user confirmation recorded precisely; missing concrete/external admission not invented. R01–R10, 5 draft/45 blocked retained. |
| AN02 | Checker rejects assigned S2 formats | No shared checker edit; R10 stays lead-coordinated. Canonical PASS cannot register F15. |
| AN03 | Expanded five-source set absent from lock | Authorized source review/lock remains R10; no lock command or source edits. |
| AN04 | Schema GREEN required before T027 production include | Schema-only Liquibase prefix tests now explicit; T027 uniquely proves real master boot/upgrade/Hibernate. No dependency on future master for prefix GREEN. Addressed in text, runtime NOT TESTED. |
| AN05 | US001 completion needs unbuilt import/issue, while those depend on US001 completion | T038 now a foundational subset checkpoint; T139 full GWT after actual workflows. Original TC/AC IDs retained; added planned supplemental route tests. No fake authorization endpoint. Addressed in text, real HTTP NOT TESTED. |
| AN06 | Opaque Line revision/amount cannot explain required nights/rates/rounding | Refined Line.calculation/sourceReferences with exact rational basis; no floating approximation or private source dump. Fields still need R09 consumer freeze. |
| AN07 | Incomplete invoice requires apparent final numeric totals | Refined Invoice null authoritative totals on incomplete, known partial fields separate, reasons nonempty; complete branch requires real totals. R09 freeze/runtime failure tests pending. |
| AN08 | Cross-owner producer/guard/freshness not real | Selected acyclic direction recorded, but no fabricated adapter/version/lock acceptance; R04–R07/R09 stay. |
| AN09 | Numeric/input refinement contains unspecified values | Five policies/user directions settled; no invented scales/maxima/limits/fallbacks; R01–R03/R05 remain. |
| AN10 | Retained invoices can lose supporting D/A facts | NOT-Q04 policy retained, operational archive/source dependency R08 remains. |
| AN11 | Candidate decimal pattern rejected `1.5` and allowed literal backslash variants | Corrected regex escaping throughout candidate schemas; integer final VND and exact decimal input/rational basis distinguished. Static regression checked, no production validator claim. |

## Coverage and invariant checks

50 original ACs, 10 US, 140 original task IDs and all original TC allocations retained; 5 draft/45 blocked/0 ready. Every AC retains its exact original Given/When/Then, source refs and BR links in proposed delta. P05 adds observable detail consistent with AC005-03/008-04, not a new business rule or historical supersession. All original source refs preserved; canonical registry/source-lock unchanged. Every task remains unchecked. Dependencies must be acyclic and no later reference hidden as a completion prerequisite in foundational auth/schema work. New supplemental T139 route methods are planned/unregistered, not runtime evidence.

## Validation and limitations

Baseline strict trace uses the unchanged canonical registry only. The in-memory F15 delta must still report assigned-S2 ID incompatibility separately from anticipated source-set change. Check candidate JSON refs/decimal regex/complete-versus-incomplete branch, all task dependencies/AC source mappings, and protected hashes. No Maven verify/PostgreSQL/HTTP/OpenAPI-lint/CI executed for F15; JSON schema structure alone does not prove financial invariants or consumer agreement. No frontend implementation or modifications; local DOCX and its Word lock remain unstaged per the user's instruction. Source diagram review limitations remain as recorded in review-findings.md; this report does not pretend a fresh visual render or canonical gate closure.

## Proposed gate

Executed P05 checks on 2026-12-02: canonical strict validation PASS (structural only); all 10 US/50 AC IDs, exact GWT/source/BR/status/blocker data preserved; 140 sequential unique unchecked task IDs with acyclic explicit dependencies; all 50 RED/implementation pairs and method-tag requirements intact; exact DTO task locators T078/T082 and T112/T117 verified. Candidate JSON parses, 108 local JSON refs resolve, 26 regex patterns compile; decimal `1.5` accepted and literal-backslash variants rejected, whole-VND/rational denominator patterns and complete/incomplete branch structure checked. This was structural Python inspection, not execution by a JSON Schema/OpenAPI validator or financial code.

In-memory canonical+feature delta still has exactly 63 assigned-S2 ID errors (10 US, 50 AC, 3 BR), zero other validator errors; separate expanded-lock check reports source path set changed. Canonical registry/source-lock and pre-existing frontend mock hashes match the preserved baseline. Local Markdown links and whitespace check PASS. No Java/runtime tests run or implied. DOCX itself remains uncommitted.

BLOCKED for implementation of affected ACs until concrete R01–R10 and the required accepted-slice/source/owner/consumer gates are met. GO for owned refinement/review. The user's choice of proposed directions is settled; do not convert residual data/producer absence into another request to repeat Q1–Q5 or into default-success production code.
