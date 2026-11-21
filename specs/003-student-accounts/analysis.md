# Specification analysis: S1-F03

**Command**: `/speckit.analyze`, run 2026-11-21 on spec.md (51 ACs `ready`), plan.md and tasks.md (63 tasks), with research.md, data-model.md, the contract and constitution 2.0.1.

**Purpose**: evidence for constitution gate G5 (Principle VII). The analysis was read-only; remediation was applied afterwards at the user's request and, where it touched approved items, after the PO's answers in `backend/docs/reviews/sprint1/11-approval-record.md`.

**Analyst**: AI agent. This is not a human review.

## Findings and resolution

| ID | Category | Severity | Finding | Resolution |
| --- | --- | --- | --- | --- |
| I1 | Inconsistency | HIGH | T053 lets unapproved students read their history (D-6d), but AC-S1-F02-013-01 listed the pre-approval operations exhaustively without it | **Decided** (R-1 A): history is part of viewing one's own profile; AC-S1-F02-013-01 reworded, meaning unchanged; S1-F02 task T100 added; T053 points to it |
| C1 | Coverage | MEDIUM | The positive half of AC-S1-F03-002-01 (own profile read) had no test | **Fixed**: T018 also reads the own profile |
| C2 | Evidence (Constitution IX) | MEDIUM | T033 tagged BR-AUTH-29 without any assertion; Google linking is Sprint 2 | **Decided** (R-2 A): BR-AUTH-29 not applicable in Sprint 1; removed from the AC's `br_ids` (recorded under `br_not_applicable`) and from T033's tags |
| I2 | Inconsistency | MEDIUM | plan.md listed identity reactivation and email-correction classes as S1-F03 code, but K-5 moved them to S1-F02 T099 | **Fixed**: the plan marks them as provided by S1-F02 |
| D1 | Duplication | MEDIUM | AC-S1-F03-002-01 (second half) and 005-04 describe the same 403 | **Decided** (R-3 A): both kept; one test covers both |
| U1 | Coverage | MEDIUM | Edge case "correct to the same email in another case" untested | **Fixed**: case added to T020 |
| U2 | Coverage | LOW | Edge cases "page beyond the last" and "email corrected while Inactive" untested | **Fixed**: cases added to T027 and T033 |
| A1 | Ambiguity | LOW | SC-005 ("under 5 seconds of interaction") is not measurable automatically; T058 measures API latency | **Open, accepted**: measured by hand in the quickstart walkthrough |
| I3 | Stale wording | LOW | spec.md still said "Proposal on file", "field names pending" and "decisions still pending" | **Fixed** (wording only) |
| I4 | Cross-feature edit | LOW | T015 edits S1-F02's `OperationPermissions` | **Fixed**: noted in the tasks' dependencies, with T100 |

## Coverage

All 12 functional requirements and 6 success criteria map to at least one task; every `ready` AC is referenced by a tagged test task. No constitution violation: the `account_directory` exception is approved (K-2) and G6 passed (K-1).

## Metrics

- Requirements: 18 (12 FR, 6 SC). Tasks: 63.
- Coverage: 100% (SC-005 partly manual).
- Critical: 0. High: 1 (resolved). Duplication: 1 (kept by decision).
