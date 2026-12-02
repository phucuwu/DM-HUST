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
