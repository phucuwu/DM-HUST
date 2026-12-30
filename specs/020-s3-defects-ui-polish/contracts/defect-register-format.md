# Format: legacy defect register (Bug resolution list)

**Status**: Accepted by A, 2026-12-30 (record S3-02). Not an HTTP contract; the document format of the WBS 3.02 deliverable.

File: `specs/020-s3-defects-ui-polish/defect-register.md`. Fields and transitions: [data-model.md](../data-model.md).

## Layout

```markdown
# Legacy defect register: S3-F20

Cut-off: `main` at `dd1c2590`, 2026-12-30. Definition: spec.md "Definition of a legacy bug".

## Summary (updated YYYY-MM-DD at <commit>)

| In scope | Fixed | Tracked | Open / in progress | Blocked | Won't fix | Closure |
| --- | --- | --- | --- | --- | --- | --- |
| n | n | n | n | n | n | fixed / (in scope − won't fix) % |

## Defects at the cut-off

| ID | Found | Area | Class | Severity | Defect (one sentence) | Source | Owner | Status | Fix PR | Evidence | Decision |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| DEF-01 | 2026-12-30 | Backend test | test_defect | high | … | `…/DeliveryRetryIT.java:60` | S3-F20 | open | | | |

## Found after the cut-off

(same columns)

## Not defects

(same columns; `Decision` is required)
```

## Rules

- **Evidence for `fixed`**: `TestClass#method` with `@Tag("AC-S3-F20-…")` for backend, or the Vitest name starting with the AC ID for frontend, plus the CI run URL; or a UI log row ID (`RUN-NN-NNN`).
- **`Decision`**: the person (A or lead) and where they said it. An agent never fills this column with its own decision.
- **Severity meanings**: `high` = wrong result, hang, red CI or a privacy leak; `medium` = misleading UI or degraded background work; `low` = a generic message or wording.
