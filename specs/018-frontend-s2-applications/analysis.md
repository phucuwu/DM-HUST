# Specification Analysis Report: S2-F18

**Date**: 2026-12-20, **before approval and before code** (gate G5). **Inputs**: spec.md (draft, 20 ACs), plan.md, tasks.md, constitution 2.4.0, `specs/013-s2-applications/contracts/http-api.md` (student DTOs frozen 2026-12-19, staff DTOs frozen 2026-12-20), backend on `main` after #142.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| C1 | Constitution | HIGH | Principle X; all routes | The contract file is headed "draft"; Principle X needs `AGREED` | OPEN-FE-1: the lead marks the S1 to S4 routes `AGREED` (T002). **Resolved 2026-12-22** |
| U1 | Underspecification | MEDIUM | AC-S2-F18-005-01 | The IntakeDraft has eight optional fields; the spec does not say which are shown in the list | Plan: list shows name, status, opens, closes and allocation close; the form has every field |
| U2 | Underspecification | MEDIUM | AC-S2-F18-006-01 | The staff list has no search by student | Not in the contract; record as a request to B if the reviewers need it, do not invent a filter |
| U3 | Underspecification | LOW | AC-S2-F18-001-02 | The contract allows only one active application per intake; the page could hide "Apply" when one exists | Plan: show "Đã nộp" with a link when `GET /api/me/applications` has an active one in that intake; the backend still answers `APPLICATION_ACTIVE_EXISTS` |
| I1 | Inconsistency | LOW | AC-S2-F18-002-03 vs backend | `queuePosition` is always null until S2-F13 S5 | The position block stays hidden; tested with a mock value |
| U4 | Underspecification | MEDIUM | AC-S2-F18-006-02, 007-01 | Approve and uphold accept optional `evidenceRefs` (`{fileId, version}`), but no staff DTO lists the student's profile files, and the field waits for S4-H1 | Plan: send no `evidenceRefs` until S4-H1 is decided and a file list exists; do not invent a file picker. **Resolved 2026-12-28**: S2-F13 S7 adds the file routes; AC-S2-F18-006-04 and 006-05, tasks T026 to T028 |
| U5 | Underspecification | LOW | AC-S2-F18-006-01 | The review list returns one page and its total for one status filter; there are no per-status counts. StaffApplication has no enrollment status (the backend refuses with `STUDENT_NOT_STUDYING`) | Plan: status tabs without counts; the total of the current tab only; show the refusal code, not an enrollment field |
| C2 | Coverage | LOW | Evidence upload, appeal files | Out of scope (A's profile; OPEN-07) | No task |

**Constitution alignment**: Principle X blocked only by C1. No credential handling. Principle IX: the ACs go into the registry after G4 (T004); G8 NOT TESTED.

**Coverage**: 19 of 20 ACs map to a test task (T010, T012, T014, T016, T018, T020, T022). FR-001 to FR-003 map to T005 to T009. SC-001 to SC-003 are checked by hand at T024.

**Metrics**: 20 ACs, 3 FRs, 3 SCs; 0 CRITICAL, 1 HIGH, 3 MEDIUM, 4 LOW.
