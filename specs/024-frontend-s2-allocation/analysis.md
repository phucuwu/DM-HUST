# Specification Analysis Report: S2-F24

**Date**: 2026-12-31, **before code** (gate G5). **Inputs**: spec.md (G4, 41 ACs), plan.md, tasks.md, constitution 2.4.0, `specs/014-s2-allocation-residency/contracts/`, `specs/004-housing/contracts/housing-api.md`, frontend and backend on `main` at 684d020f.

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| C1 | Constitution | HIGH | Principle X; T-1 to T-19 | The staff routes are FROZEN by relayed answers without a name | T004: the frontend lead confirms in writing before staff code (OPEN-FE-1). **Resolved 2026-12-31** |
| D1 | Dependency | HIGH | Home page | `StudentHome.room` is always `UNASSIGNED`, so the home page contradicts "Phòng của tôi" | T005 blocks the merge of Phase 6 (OPEN-FE-3) |
| D2 | Dependency | HIGH | All staff pages | No page assigns buildings to staff; without one every staff list is empty | T006, the lead decides (OPEN-FE-2). Does not block code, but blocks a useful release |
| I1 | Inconsistency | MEDIUM | spec "Delivery order"; tasks.md | The spec puts the student pages first; the tasks put them in Phase 6, because D1 would hold back everything after them | **Accepted with G5, 2026-12-31**: tasks.md is the order to follow; the stories do not change |
| I2 | Inconsistency | MEDIUM | `Dialog.tsx` | The shared dialog limits a reason to 500 characters; the contract allows 1000 code points | T009 |
| I3 | Inconsistency | MEDIUM | AC-S2-F24-003-05; `messages.vi.ts` | The text of `STUDENT_NOT_STUDYING` speaks of approving an application | T007: a neutral text that fits approval and allocation, in both languages |
| U1 | Underspecification | MEDIUM | AC-S2-F24-003-03 | The contract does not say which page holds the first qualifying candidate | Plan decision 8: say that it is on another page, not which one |
| U2 | Underspecification | LOW | AC-S2-F24-001-01 | Two current assignments are possible (a stay and an upcoming one); the chosen layout shows one first | Plan decision 10 |
| U3 | Underspecification | LOW | Effective time | The field is precise to the minute, recorded instants are not; a time in the same minute as the previous event can be refused | "Now" is the default; the refusal message explains the order (AC-S2-F24-005-04) |
| U4 | Underspecification | LOW | AC-S2-F24-003-01 | `GET /api/rooms` gives no free places | The page shows none; the candidates' results tell whether there is room |
| R1 | Risk | LOW | PR #298 | It changes the same dialog and message files | The later one updates its branch (plan.md Risks) |

**Constitution alignment**: Principle X passes since C1 is resolved. No credential handling. Principle IX: the ACs are in the registry; G8 NOT TESTED.

**Coverage**: 41 of 41 ACs map to a test task (T010, T013, T016, T017, T020, T022, T023, T026, T028, T029, T032). FR-001 to FR-005 map to T007 to T009 and the page tasks. SC-001 to SC-005 and the edge cases are checked at T035.

**Metrics**: 41 ACs, 5 FRs, 5 SCs, 35 tasks; 0 CRITICAL, 3 HIGH, 4 MEDIUM, 4 LOW.
