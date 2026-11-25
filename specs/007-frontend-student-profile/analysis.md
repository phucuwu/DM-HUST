# Specification Analysis Report: S1-F07

**Date**: 2026-11-24. **Inputs**: spec.md (approved, 21 ACs), plan.md, tasks.md, constitution 2.1.0,
the backend on `main` after PR #11 (`OperationPermissions`, `ProfileVisibility`,
`ForcedPasswordChangeFilter`, `PreApprovalAllowlistFilter`). Passes A–F of `/speckit-analyze`.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| P1 | Constitution | HIGH | tasks.md T003; constitution G5 | The analyze report was written after the code, while G5 asks for it before implementation. No AC wording was affected. | Recorded here; the PR states the deviation for G9 review. |
| I1 | Inconsistency | MEDIUM | AC-S1-F06-002-07 vs `PreApprovalAllowlistFilter` | Before approval the backend also allows `GET /api/me/student-profile/history`; the client allows `/ho-so/lich-su` and links it from the profile page, while the S1-F06 AC lists only the profile page, change password and sign out. AC-S1-F02-013-01 counts history as part of viewing the own profile. | Kept (matches AC-S1-F02-013-01). Propose clearer wording of AC-S1-F06-002-07 in the next approval round. |
| I2 | Inconsistency | MEDIUM | OPEN-F07-3 | BA moved profile approval to `ACCOMMODATION_STAFF`; contract and backend still grant `STUDENT_PROFILE_REVIEW` to `HOUSING_MANAGER`. | Client follows the contract via `PROFILE_REVIEWER` (user decision 2026-11-24). |
| C1 | Coverage | LOW | tasks.md | Test files named per page, real files are `profile.test.tsx` and `queues.test.tsx`. | tasks.md updated. |
| U1 | Underspecification | LOW | plan.md §6 | Plan said "Xem thêm"; the page uses previous/next buttons, which still meets AC-S1-F07-004-01. | plan.md updated. |

**Constitution alignment**: Principle X holds: only `AGREED` operations, CSRF and cookies through
the shared client, no credential in storage. Principle IX: 21 ACs in the registry, each with a
Vitest test named by its ID; G8 stays NOT TESTED (OPEN-F06-2).

**Coverage**: 21 of 21 ACs have a test (`target/junit.xml`). FR-001 to FR-004 are covered by the
client, `messages.ts`, the busy guards in both queues and the loading, empty and error states.

**Metrics**: 21 ACs, 4 FRs, 2 SCs; 0 CRITICAL, 1 HIGH (process), 2 MEDIUM, 2 LOW.
