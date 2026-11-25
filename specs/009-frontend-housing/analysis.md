# Specification Analysis Report: S1-F09

**Date**: 2026-11-25, **before implementation** (gate G5). **Inputs**: spec.md (approved, 20 ACs),
plan.md, tasks.md, constitution 2.1.0, `housing-api.md` (incl. directory addendum),
`occupancy-api.yaml`, backend on `main` at `db593ef`. Passes A–F of `/speckit-analyze`.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| U1 | Underspecification | MEDIUM | AC-S1-F09-002-02, 003-02, 004-02 | The contract returns 200 with `"message": "No change"` for a no-op edit. The ACs do not say what the user sees. | Plan: send nothing when no field changed and say "Chưa có thay đổi nào."; a server no-op shows the same text. |
| U2 | Underspecification | LOW | AC-S1-F09-005-01 | `readOccupancy` takes `building` as free text; the delivered handler compares it with the building label in the snapshot. | Plan: the building filter offers the labels present in the current snapshot, so no free text is typed. |
| I1 | Inconsistency | LOW | AC-S1-F09-002-02 vs S1-F08 | Housing uses `VERSION_CONFLICT`, profiles use `PROFILE_VERSION_CONFLICT`. | Map both codes; add `VERSION_CONFLICT` and the housing codes to `errors.ts`. |
| I2 | Inconsistency | LOW | FR-003 | Two status vocabularies (`AVAILABLE` vs `Available`). | Two label maps to the same Vietnamese words (plan §6). |
| C1 | Coverage | LOW | Edge "two Housing Managers" | Covered by the `VERSION_CONFLICT` tests of 002-02 and 004-02. | No change. |

**Constitution alignment**: Principle X: every operation used is `AGREED` (directory addendum and
occupancy contract since 2026-11-25). No credential handling. Principle IX: 20 ACs in the registry
with `approval_ref` (19-approval-record FE-11); G8 NOT TESTED.

**Coverage**: 20 of 20 ACs map to a test task (T008, T010, T012, T014, T016). FR-001 to FR-005 map
to T004–T007 and the page tasks; SC-002 is checked by hand (OPEN-F09-3).

**Metrics**: 20 ACs, 5 FRs, 2 SCs; 0 CRITICAL, 0 HIGH, 1 MEDIUM, 4 LOW. No AC wording changed;
U1 and U2 are implementation choices inside the approved ACs.
