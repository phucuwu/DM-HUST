# Contract: review log and architecture update log format

**Status** PROPOSED (draft, pending A). 3.01 exposes no new HTTP endpoint, event or Java contract. Its only "interface" is the two Markdown records that maintainers, 3.02, 3.04 and 3.05 read. This file fixes their shape so other items can rely on it.

## `review-log.md`

```markdown
# Review log: S3-F19

Review commit: `<sha>` · Reviewer: <name> · Updated: <date>

## Coverage
| Area | 1 Auto | 2 Dup | 3 Size | 4 Dead | 5 Markers | 6 Excl | 7 Time | 8 Errors | 9 Deps | 10 Drift |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| backend/finance | PASS | RF-03 | RF-11 | PASS | PASS | PASS | RF-05 | PASS | PASS | PASS |

## Findings
| ID | Area | Check | Location | Severity | State | Disposition |
| --- | --- | --- | --- | --- | --- | --- |
| RF-03 | backend/finance | 2 | `modules/finance/application/tariff/ManageTariffHandler.java#digest` | Medium | fixed | PR #NNN |

## Open PR decisions
| PR | Decision | Reason | Reviewer |
| --- | --- | --- | --- |
| #234 | route-3.04 | adds changeset `finance/020-…` (G6) | |

## Defect gate at the release candidate
| Row | Result | Evidence |
| --- | --- | --- |
| G-1 | PASS/BLOCKED/NOT TESTED | CI run URL |
```

Rules:

- Results are PASS, BLOCKED or NOT TESTED only (constitution §VIII); a skip is never PASS.
- Routed findings name the target item and are copied into that item's own list by its owner.
- No approval or review ID is written by an agent; the `Reviewer` column is filled by the human.

## `architecture-update-log.md`

```markdown
| Date | PR | Kind | Change | Enforced by | Reason |
| --- | --- | --- | --- | --- | --- |
| 2027-01-05 | #NNN | rule | Literal zones banned outside `platform.time` | `ArchitectureRulesTest#productionModulesUseTheBusinessZone` | RF-05, AC-S3-F19-003-04 |
| review | review | drift | `architecture.md` says X; code does Y | none: documented only | AC-S3-F19-004-02 |
```
