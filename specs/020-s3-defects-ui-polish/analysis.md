# Specification Analysis Report: S3-F20

**Date**: 2026-12-30, **before approval and before code** (gate G5). **Inputs**: spec.md (draft, 6 stories, 27 ACs, 1 `blocked`), plan.md, tasks.md (39 tasks), research.md, data-model.md, contracts/, constitution 2.4.0, `main` at `dd1c2590`. Run by an agent; not an approval.

## Run 1

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| K1 | Constitution | CRITICAL | Principle VII; tasks.md (old T038) | Principle VII requires registry entries before implementation starts, but the tasks moved the S3-F20 entries into `registry.json` only at the end | **Fixed**: new T002 puts the entries in the registry after OPEN-F20-4 and G4, and blocks every code task (T016 to T035). T039 now only adds links. Plan G3 row updated |
| K2 | Constitution | HIGH | Principle X; AC-S3-F20-005-04 | A frontend AC without a Vitest test named with its ID (touch size cannot be measured in jsdom) | **Fixed**: the AC now names a component-level test of the 44 px minimum-height class; T035 writes `AC-S3-F20-005-04`; overlap stays in the UI log (C8) |
| I1 | Inconsistency | HIGH | spec "Definition", AC-S3-F20-001-05, SC-001, US6 | Defects found by the first UI run are after the cut-off; it was unclear whether they count toward "100% legacy bugs fixed" | **Fixed**: the 100% figure is over cut-off items only; post-cut-off items get their own closure line (spec, SC-001, T037) |
| I2 | Inconsistency | MEDIUM | spec inventory "Class" vs data-model `class` enum | The inventory uses prose classes ("Test defect (flaky)", "Gap in evidence"); the register enum is `defect`, `test_defect`, … | T007 maps them when filling the register; DEF-17 (evidence gap) is not in scope for the closure figure |
| U1 | Underspecification | MEDIUM | AC-S3-F20-003-01 | 15 s / 10 s limits come from PR #188, not from an approved source | Kept as draft values; A confirms at G4 (they are client limits, not business rules) |
| U2 | Underspecification | MEDIUM | AC-S3-F20-001-03 | "A test that failed before the fix" is not deterministic for a flaky test | Research R-2 / T017: the proof for flaky tests is the forced-delay run plus repeated runs |
| R1 | Risk | MEDIUM | T016 | Making the `MutableClock` the `Clock` bean in the shared `NotificationTestConfig` could change other notification tests | T016 allows a configuration scoped to `DeliveryRetryIT`; the full check (T019) must pass |
| C1 | Coverage | LOW | Principle VII design gate | No `04-design-gate.md` entry | G2 does not apply: no schema, frontend and test-only backend changes (plan) |
| O1 | Ordering | LOW | T006 depends on T027 | A Foundational task waits for a US4 task for DEF-14/15 | Stated in T006 and Dependencies; DEF-14/15 stay `candidate` until then |
| A1 | Ambiguity | LOW | Contract format "—" | `—` (not applicable) is a fifth marker beside PASS / FAIL / BLOCKED / NOT TESTED | It means "item does not apply to the page", with the reason; not a result |

## Run 2 (after the fixes)

No CRITICAL or HIGH finding. Every AC (27) appears in tasks.md and in the AC coverage table; AC-S3-F20-004-04 stays `blocked` on OPEN-F20-1. Tasks are numbered T001 to T039 without gaps; external task IDs (S2-F14 T018, S2-F15 T232) kept their original numbers. I2, U1, U2, R1, C1, O1 and A1 remain as accepted MEDIUM/LOW items.

**Constitution alignment**: I (no invented code or route: `ROOM_TYPE_INVALID` waits for its contract), III (no credential handling change beyond fewer forced sign-outs), VII (no skipped or retried tests; registry before code), VIII (results are PASS/FAIL/BLOCKED/NOT TESTED), IX (all ACs `draft` or `blocked`, no approval reference, registry delta only), X (one Vitest test per frontend AC).

**Coverage**: FR-001 to FR-003 → T003, T007, T008, T037; FR-004 → T030, review in every PR; FR-005 → T019; FR-006 → T021, T023; FR-007 → T029; FR-008 → T032, T036; FR-009 → T012 to T015. SC-001 → T037; SC-002 → T019; SC-003 → T021; SC-004 → T012, T036; SC-005 → T036.

**Metrics**: 27 ACs, 9 FRs, 5 SCs, 39 tasks; requirement coverage 100%. Run 1: 1 CRITICAL, 2 HIGH, 4 MEDIUM, 3 LOW. Run 2: 0 CRITICAL, 0 HIGH, 4 MEDIUM, 3 LOW.
