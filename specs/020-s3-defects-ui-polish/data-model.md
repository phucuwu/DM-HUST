# Data model: S3-F20 Legacy defect fixing and UI polish

No database table, column, route or stored data changes. The two "entities" below are documents kept in this feature directory. Their formats are in [contracts/](./contracts/).

## Defect record (`defect-register.md`, one table row per defect)

| Field | Rule |
| --- | --- |
| `id` | `DEF-NN`, two digits, never reused. DEF-01 to DEF-17 are fixed by the spec's inventory |
| `found` | Date found. Items after 2026-12-30 are post-cut-off |
| `source` | Repo-relative path and line, PR number, or test name |
| `area` | Backend test, backend jobs, backend domain, frontend client, frontend errors, housing UI, profile UI, accessibility, spec, contract |
| `class` | `defect`, `test_defect`, `doc_defect`, `contract_defect`, `candidate`, `not_a_defect` |
| `severity` | `high` (wrong result, hang, red CI, privacy), `medium` (misleading UI, degraded jobs), `low` (generic message, wording) |
| `owner` | Member letter or "S3-F20" |
| `status` | See transitions below |
| `fix_pr` | PR number once opened |
| `evidence` | Test name with its AC tag, or UI log row ID; CI run link for `fixed` |
| `decision_ref` | Required for `not_a_defect` and `wont_fix`: the person (A or lead) and where they said it (ask-sheet answer, record, PR comment) |

**Transitions**

```text
candidate ──(A decides)──► defect | not_a_defect
open ──► in_progress ──► fixed            (merged PR + passing regression evidence)
open ──► tracked ──► fixed                (other feature's PR merged, its tests pass)
open | in_progress ──► wont_fix           (decision_ref required)
open ──► blocked ──► open                 (waiting for a contract owner, e.g. DEF-11)
```

`not_a_defect` and `wont_fix` are terminal and stay in the table. Nothing is deleted.

## UI test run and row (`ui-test-log.md`)

**Run header**: run ID (`RUN-NN`), commit SHA, date, tester, backend mode, browser name and version per browser, real device model.

**Row**: row ID (`RUN-NN-NNN`), route, role, viewport, browser, one result per checklist item (`PASS`, `FAIL`, `BLOCKED`, `NOT TESTED`), axe serious/critical count (browser layer), register IDs for FAIL items, screenshot path for FAIL rows, note (reason for BLOCKED / NOT TESTED, "mocks" when not on the real backend).

**Validation**: a row with any FAIL needs a register ID and a screenshot. A row is complete when every checklist item has a result. A re-run row references the row it re-runs.
