# Data model: S3-F19 code review and refactoring

3.01 adds **no database table, column, index or changeset**, and no HTTP field. The "data" are three Markdown records kept in this folder. Their exact format is in [contracts/review-log-format.md](contracts/review-log-format.md).

## Finding (`review-log.md`)

| Field | Rule |
| --- | --- |
| `id` | `RF-NN`, unique, never reused |
| `area` | backend module, `platform`, frontend feature folder, `ci` or `deps` |
| `check` | one of the ten checks of [research R-03](research.md#r-03-review-checklist) |
| `location` | repo-relative path with line or symbol |
| `severity` | Critical, High, Medium, Low ([research R-02](research.md#r-02-severity-scale)) |
| `disposition` | `fixed` (PR), `routed` (item 3.02/3.04/3.05 or a feature), `accepted` (reason, who) |
| `state` | `open` → `fixed` \| `routed` \| `accepted`; `routed` closes for 3.01 only when the target item records it |

A Critical or High finding cannot be `accepted` (AC-S3-F19-001-06).

## Module coverage row (`review-log.md`)

One row per backend module, `platform` and frontend feature folder; one column per check; each cell PASS, `RF-NN` or NOT TESTED with a reason (AC-S3-F19-002-01).

## PR decision (`review-log.md`)

| Field | Rule |
| --- | --- |
| `pr` | open PR number from B-12 |
| `decision` | `3.01-merge`, `3.01-conditional`, `route-3.02`, `route-3.04`, `route-3.05`, `close` |
| `reason` | one line; schema or visible change always named |
| `reviewer` | the human who reviewed, or empty while pending |

## Architecture log entry (`architecture-update-log.md`)

| Field | Rule |
| --- | --- |
| `date` | ISO date of merge |
| `pr` | merged PR, or `review` for a drift entry |
| `kind` | `added`, `moved`, `merged`, `removed`, `rule`, `drift` |
| `change` | one sentence |
| `enforced_by` | ArchUnit rule or test name, or `none: <reason>` |
| `reason` | finding ID or AC |

## Class-size allow-list (test resource)

`backend/src/test/resources/architecture/large-classes.txt`: lines `<fully.qualified.ClassName> <maxLines>`. Entries may be removed or lowered, never added or raised (AC-S3-F19-005-01).
