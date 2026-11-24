# Specification Analysis Report: S1-F08

**Date**: 2026-11-24. **Inputs**: spec.md (approved, 16 ACs), plan.md, tasks.md, constitution 2.1.0,
the backend on `main` after PR #11 (`OperationPermissions`, `ProfileVisibility`). Passes A–F of
`/speckit-analyze`.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| P1 | Constitution | HIGH | tasks.md T003; constitution G5 | The analyze report was written after the code, while G5 asks for it before implementation. | Recorded; the PR states the deviation for G9 review. |
| F1 | Inconsistency | MEDIUM | `StudentPage.tsx` correction form | A 400 `VALIDATION_FAILED` showed "Không được để trống." for every listed field, which is wrong for a length or format error (AC-S1-F08-003-02). | Fixed: the field shows the generic invalid-value text. |
| F2 | Inconsistency | MEDIUM | mock `profileHandlers.ts` vs `ProfileVisibility` | The mock gave `version` to `HOUSING_MANAGER`; the backend gives it only to `SYSTEM_ADMINISTRATOR`. | Fixed in commit f44c227. |
| C1 | Coverage | LOW | tasks.md | Test files named per component; the real file is `students.test.tsx`. | tasks.md updated. |
| U1 | Underspecification | LOW | AC-S1-F08-002-01 | A present `null` shows "Chưa cập nhật", so an approved profile shows "Lý do từ chối: Chưa cập nhật". Correct per the AC, but noisy. | Kept; propose hiding empty review fields in a later round. |
| U2 | Underspecification | LOW | AC-S1-F08-005-02 | A System Administrator is a Staff account, which the student pages never open, so the "own account" case cannot occur in Sprint 1; the 403 text is still tested. | No change. |

**Constitution alignment**: Principle X holds; the temporary password lives only in dialog state
(AC-S1-F08-005-01 test checks storage and URL). Principle IX: 16 ACs registered and tested; G8 NOT
TESTED.

**Backend cross-check**: role grants match `OperationPermissions` (`STUDENT_SEARCH` and
`STUDENT_PROFILE_READ` for all staff; `STUDENT_PROFILE_CORRECT`, `ACCOUNT_DEACTIVATE`,
`ACCOUNT_REACTIVATE`, `PASSWORD_RESET` for `SYSTEM_ADMINISTRATOR` only); field visibility matches
`ProfileVisibility`.

**Metrics**: 16 ACs, 4 FRs, 1 SC; 0 CRITICAL, 1 HIGH (process), 2 MEDIUM (fixed), 3 LOW.
