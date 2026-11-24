# Specification Analysis Report: S1-F06

**Date**: 2026-11-24. **Inputs**: spec.md (approved, 30 ACs), plan.md, tasks.md, constitution 2.1.0.
**Method**: `/speckit-analyze` passes A–F. Read-only pass first; the fixes below were then applied
to plan.md and tasks.md. No AC wording changed.

| ID | Category | Severity | Location | Summary | Fix |
| --- | --- | --- | --- | --- | --- |
| F1 | Inconsistency | MEDIUM | plan.md structure; tasks.md T012 | Plan put every text in `shared/messages.ts` (FR-003), T012 still had `features/auth/messages.ts`. | T012 and the structure use `src/shared/messages.ts`. |
| C1 | Coverage | MEDIUM | spec FR-002; tasks.md | No test checked that browser storage stays free of credentials, while the plan writes a refresh timestamp to `localStorage`. | T009 checks storage holds only the timestamp after sign-in and sign-out. |
| C2 | Underspecification | MEDIUM | tasks.md T008 | Types missing for the paginated page (counts in AC-004-06, 004-07) and occupancy totals (004-08). | Added to T008. |
| I1 | Inconsistency | LOW | plan.md Constitution Check | Rows for IX, G3, G4, G5 still said "waits on approval". | Updated to the 2026-11-24 state. |
| U1 | Underspecification | LOW | tasks.md T028 | Staff block hooks had no file. | `features/home/api.ts`. |
| C3 | Coverage | LOW | spec SC-002 | "Register to profile-status page in under 2 minutes" has no automated test. | Checked by hand in T032. |

**Constitution alignment**: no conflict. Principle X: only `AGREED` operations, except
`readOccupancy`, whose contract lacks `x-status`; AC-S1-F06-004-08 is `blocked` for that reason
(OPEN-F06-5), so no task calls it before it is agreed. Principle IX: every AC is in the registry;
G8 stays NOT TESTED (OPEN-F06-2).

**Coverage**: 30 of 30 ACs map to a test task (tasks.md "AC coverage"). FR-001 to FR-005 map to
T009–T016. SC-001 → T033, SC-003 → T029.

**Metrics**: 30 ACs, 5 FRs, 3 SCs, 34 tasks; 0 CRITICAL, 0 HIGH, 3 MEDIUM, 3 LOW, all fixed.
