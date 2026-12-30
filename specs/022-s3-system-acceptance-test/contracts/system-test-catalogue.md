# Contract: system test catalogue (AGREED)

**Status** AGREED by A (record S3-02). IDs are reserved, not registered. Owning-feature ACs are cited for the expected result; S3-F22 never restates their rules. "Needs" names the route or merge the case depends on on `dd1c2590`.

## Part (a): system cases, counted in the pass rate

All are critical. A case BLOCKED by a dependency makes its dependants BLOCKED.

| ID | Step | S3-F22 AC | Expected result comes from | Depends on | Needs |
| --- | --- | --- | --- | --- | --- |
| TC-S3-F22-001-01 | J1.1 register, sign in, submit profile with evidence | 001-01 | S1-F02 registration and sign-in ACs; S1-F03 profile ACs | — | on `main` |
| TC-S3-F22-001-02 | J1.2 Accommodation Staff approves the profile | 001-01 | S1-F03 / S2-F12 profile approval | 001-01 | on `main` |
| TC-S3-F22-001-03 | J1.3 publish intake; student submits an application | 001-01 | S2-F13 intake and application | 001-02 | on `main` |
| TC-S3-F22-001-04 | J1.4 approve; ranking job; allocation under the cutoff | 001-01 | S2-F13 review and queue; S2-F14 allocation | 001-03 | on `main` (ranking job entry point) |
| TC-S3-F22-001-05 | J1.5 check-in | 001-01 | S2-F14 check-in | 001-04 | on `main` |
| TC-S3-F22-001-06 | J1.6 readings, month-end prepare and issue; one invoice | 001-01 | S2-F15 billing | 001-05 | billing routes on `main`; utility sources unavailable by default (OPEN-7) |
| TC-S3-F22-001-07 | J1.7 student reads own invoice, submits a claim | 001-01 | S2-F16 | 001-06 | S2-F16 routes (OPEN-2) |
| TC-S3-F22-001-08 | J1.8 Finance confirms receipt; posted balance 0 | 001-01 | S2-F16, S2-F15 posted balance | 001-07 | OPEN-2 |
| TC-S3-F22-001-11 | J2.1 invoice issued; checkout; capacity released | 001-02 | S2-F14 checkout; S2-F15 | 001-05 | OPEN-7 |
| TC-S3-F22-001-12 | J2.2 clearance not cleared with positive debt and a pending claim | 001-02 | S2-F14 clearance | 001-11 | OPEN-2 |
| TC-S3-F22-001-13 | J2.3 cleared after confirmed receipt | 001-02 | S2-F14 clearance; S2-F16 | 001-12 | OPEN-2 |
| TC-S3-F22-001-21 | One notice per in-scope outcome for S; none for T | 001-03 | S2-F17 US-001 | 001-03 … 001-13 that ran | on `main` (feed adapter #293) |
| TC-S3-F22-001-22 | T refused on S's records at each step | 001-04 | each owner's existence-hiding ACs | each step that ran | on `main` |
| TC-S3-F22-001-23 | Invoice total equals the hand-computed table; balance 0 after receipt | 001-05 | S2-F15 billing; S2-F16 | 001-06, 001-08 | OPEN-2, OPEN-7 |
| TC-S3-F22-001-24 | Two concurrent allocations for the last bed: one assignment | 001-06 | S2-F14 allocation concurrency | — | on `main` |

Case 001-21 and 001-22 assert only the steps that ran; the steps that did not run are listed in the step log and keep their own BLOCKED outcome.

## Part (b): AC-level cases, counted in the pass rate

Generated, not listed: one per AC in the release scope at the freeze commit (default rule in [research.md](../research.md) R-06; Q-3). Critical when the AC kind is `security`.

## Cases that check S3-F22's own tooling (not counted in the pass rate)

| ID | Checks | AC |
| --- | --- | --- |
| TC-S3-F22-001-25 | A journey step with a missing route is SKIPPED in JUnit, logged BLOCKED with its dependants, never PASS | 001-07 |
| TC-S3-F22-002-01 | The report header carries commit, environment, commands, XML hashes | 002-01 |
| TC-S3-F22-002-02 | Pass-rate arithmetic: denominators, outcome mapping, strict `> 95%`, critical rule (fixtures at 95.0%, 95.1%, one critical FAIL at 99%) | 002-02 |
| TC-S3-F22-002-03 | CI precondition absent or red makes the acceptance "not met" | 002-03 |
| TC-S3-F22-002-04 | A FAIL without a defect link stops the report | 002-04 |
| TC-S3-F22-002-05 | Benchmarks listed with figure or NOT TESTED | 002-05 |
| TC-S3-F22-003-05 | Seed is identical for the same seed value; refuses a non-`_load` database | 003-05 |

TC-S3-F22-001-25 is a JUnit test. TC-S3-F22-002-xx and 003-05 are Python `unittest` tests of `qa/report/` and `qa/seed/`; `trace.py` does not read them (OPEN-8).

## Load and UAT checks (manual, recorded)

| ID | Check | AC |
| --- | --- | --- |
| TC-S3-F22-003-01 | k6 thresholds of the 1,000-VU hold | 003-01 |
| TC-S3-F22-003-02 | k6 thresholds of the 3,000-VU hold | 003-02 |
| TC-S3-F22-003-03 | Post-run integrity queries and log scan | 003-03 |
| TC-S3-F22-003-04 | Load report environment section complete | 003-04 |
| TC-S3-F22-003-06 | Load configuration diff shows no lowered security setting | 003-06 |
| `UAT-<ROLE>-NN` | UAT scenarios, see `reports/uat-script.md` | 004-01 to 004-05 |
