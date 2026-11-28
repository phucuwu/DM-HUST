# Specification Analysis Report: S1-F10

**Date**: 2026-11-26, before implementation (G5). Inputs: spec.md (approved, 5 ACs), plan.md,
tasks.md, `occupancy-api.yaml`, `RoomHistoryController` on `main` at `0299712`.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| U1 | Underspecification | LOW | AC-S1-F10-001-01 | `effectiveFrom` is an instant; "after today" compares with the current time. | Compare with `Date.now()`; format the date in the business timezone. |
| U2 | Underspecification | LOW | AC-S1-F10-001-03 | A blank `building` gives 400 since PR #28. | Send `building` only when chosen. |
| I1 | Inconsistency | LOW | Contract vs controller | The contract names `monthlyRentVnd` and `beds`; the controller matches. | None. |

Constitution: Principle X holds (two `AGREED` reads). IX: 5 ACs registered, approval_ref FE-12.
Coverage: 5 of 5 ACs map to T005. Metrics: 0 CRITICAL, 0 HIGH, 0 MEDIUM, 3 LOW.
