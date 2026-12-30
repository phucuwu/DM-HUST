# Contract: reports and forms (AGREED)

**Status** AGREED by A (record S3-02). Templates are created by the tasks under `reports/` in this folder; only humans fill outcomes and signatures.

## Execution report (`reports/execution-report-<date>.md`)

1. **Run**: commit SHA, freeze date (UTC), environment, commands, XML files with SHA-256.
2. **CI precondition**: `./mvnw verify`, frontend lint/build/tests, `trace.py validate --strict` on that commit, each PASS / FAIL with run link.
3. **Release scope**: the rule or list used; known gaps (ACs outside scope) with count by status.
4. **Counts**: part (a) system cases and part (b) AC-level cases, by outcome; pass rate = PASS ÷ all, one decimal; critical cases not PASS (list).
5. **Verdict**: "3.04 pass-rate criterion met" only if CI is PASS, rate > 95% and no critical case is other than PASS; otherwise "not met" with the reason.
6. **Failures and blocks**: each FAIL/BLOCKED case with defect ID or missing item.
7. **Benchmarks**: each `performance` benchmark, figure, target, PASS / NOT MET / NOT TESTED.
8. **2.09 evidence**: outcomes of TC-001-01 … 001-08, 001-23, 001-24.
9. **Prepared by / reviewed by**: names; the reviewer is a human other than the preparer.

## Load report (`reports/load-report-<date>.md`)

Run section (commit, image digest, environment table of [load-profile.md](load-profile.md), seed, dataset counts), the raw k6 summary JSON next to it, threshold table PASS/FAIL per stage and class, Docker stats peak, integrity results, discarded runs with reasons, verdict for AC-003-01 and 003-02, staging smoke result in its own section.

## UAT script (`reports/uat-script.md`)

Per role (`STU`, `ACC`, `HSG`, `FIN`, `ADM`): scenario ID, title, preconditions, test account (synthetic), numbered steps, expected result, AC IDs, critical, `expected_blocked` reason when a screen is missing on the commit under test.

## UAT outcome sheet (`reports/uat-outcomes.md`)

Blank table: scenario ID, participant (name, role), date, outcome (PASS / FAIL / BLOCKED / NOT RUN), note, defect ID. Filled by participants.

## UAT sign-off (`reports/uat-signoff.md`)

Blank form: commit tested, environment URL, summary counts (copied from the outcome sheet by the Tester), open Critical/High defects, decision (accepted / accepted with conditions / refused), conditions, signer name and role, date, signature. Filled by the signer. An agent never writes in the decision, name, date or signature fields.
