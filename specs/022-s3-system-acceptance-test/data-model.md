# Data model: S3-F22 test artefacts

S3-F22 adds **no table, column or changeset** to the application. The entities below are files produced by the tests and the Tester. Their exact fields are in [contracts/reports.md](contracts/reports.md); the case list is in [contracts/system-test-catalogue.md](contracts/system-test-catalogue.md).

## Outcome

One of `PASS`, `FAIL`, `BLOCKED`, `SKIPPED`, `NOT RUN` ([CONST] §VIII). Only `PASS` counts as passed.

| From | Mapped to |
| --- | --- |
| JUnit `testcase` with no child element | PASS |
| JUnit `failure` or `error` | FAIL |
| JUnit `skipped` and a step-log entry `BLOCKED` with the missing item | BLOCKED |
| JUnit `skipped` without a step-log entry | SKIPPED |
| Case in the catalogue, absent from every XML | NOT RUN |
| Manual result (load, UAT) | as recorded, with executor and date |

## System test case

| Field | Rule |
| --- | --- |
| `id` | `TC-S3-F22-NNN-NN`, unique, immutable once published |
| `journey`, `step` | J1.1 to J1.9, J2.1 to J2.3, or `RACE`, `ISO`, `NOTE`, `RECON` |
| `ac_ids` | at least one `AC-S3-F22-…`; owning feature ACs listed for reference |
| `critical` | true for every J1 and J2 step |
| `depends_on` | earlier case IDs; a BLOCKED dependency makes this case BLOCKED |
| `junit` | `class#method` once implemented |

## AC-level case

| Field | Rule |
| --- | --- |
| `ac_id` | an AC in the release scope |
| `tests` | registry `test_links` for the AC (backend) or Vitest names starting with the AC ID (frontend) |
| `outcome` | PASS if ≥ 1 linked test and all passed; FAIL if any failed; NOT RUN if none linked or none ran; BLOCKED if the AC is `blocked` and in scope |
| `critical` | true if the AC kind is `security` |

## Execution report

Commit SHA, freeze date, environment, commands, XML file list with hashes, release-scope list (or the rule used), counts by outcome for each part, pass rate to one decimal, CI precondition result, list of FAIL/BLOCKED cases with defect links, benchmark table, 2.09 evidence note. State: `draft` → `final` (Tester) → reviewed (a human, named).

## Load run

Commit, image digest, machine and limits, generator location, non-default settings, seed and dataset counts, script version, start/end UTC, k6 summary (raw JSON), threshold table with PASS/FAIL, Docker stats peak, integrity check results (AC-003-03), log error count. A run on a loaded machine is marked `discarded` with the reason and kept.

## UAT scenario, outcome and sign-off

- Scenario: `UAT-<ROLE>-NN` (`STU`, `ACC`, `HSG`, `FIN`, `ADM`), role, preconditions, data, steps, expected result, AC IDs, critical, `expected_blocked` reason if a screen is missing.
- Outcome: scenario, participant name and role, date, outcome, note, defect ID. Written by the participant only.
- Sign-off: signer name and role, date, commit tested, environment URL, decision (`accepted`, `accepted with conditions`, `refused`), conditions, signature. Written by the signer only.

## Defect entry

ID (S3-F20's numbering), source (`system`, `load`, `uat`), case or scenario ID, severity (`Critical`, `High`, `Medium`, `Low`), owner, status. Kept in S3-F20's list; S3-F22 links to it.
