# Specification analysis report: S3-F22

**Date** 2026-12-30 · **Artefacts** spec.md revision 1, plan.md, tasks.md (T001 to T037), research.md, data-model.md, contracts/, constitution v2.4.0 · **Analyst** an AI agent (same family as the author: findings are "addressed in text", not closed, until a human confirms them, constitution §II / C6).

Two passes were run. Pass 1 found one CRITICAL and three HIGH findings; they were fixed in text. Pass 2 found no CRITICAL or HIGH finding.

## Pass 1 findings (fixed)

| ID | Category | Severity | Location | Summary | Fix applied |
| --- | --- | --- | --- | --- | --- |
| C1 | Constitution | CRITICAL | spec AC-003-05; research R-07; plan §III | Seeding 3,000 Student accounts and 20 staff by SQL could read as a new account-creation/bootstrap path, which §III forbids ("Student accounts are created only by self-registration"; "No other bootstrap path … may exist in any profile") | AC-003-05, R-07 and the plan now state the seed is fixture data in a throwaway `*_load` database, as `IdentityFixtures` does in the integration tests, in no deployed profile, never against staging or production. A confirms this reading (Q-8) |
| I1 | Inconsistency | HIGH | spec AC-001-03 vs catalogue TC-001-21 | The AC required J1 and J2 "completed", impossible while OPEN-2/OPEN-7 block later steps; the catalogue asserts only steps that ran | AC reworded to "the journey steps that ran"; blocked steps keep their own outcome |
| U1 | Underspecification | HIGH | spec AC-002-02 | "case marked critical" undefined in the spec (only in research R-06) | Critical set defined in the AC: all J1/J2 system cases and every in-scope `security` AC |
| I2 | Inconsistency | HIGH | spec AC-002-02 vs data-model "AC-level case" | Spec said PASS if every linked test passed (vacuously true with no test); data model required at least one | Spec now requires ≥ 1 linked test; none → NOT RUN |
| A1 | Ambiguity | MEDIUM | spec "Relation to WBS 2.09" | "has no owner in the records" unverified | Reworded to the checked fact: the CSV names "QA + team" and no Sprint 2 record mentions 2.09 |
| L1 | Inconsistency | LOW | spec AC-001-07 | "screen" in a system (HTTP) test AC | Reduced to "route or job"; screens are AC-004-04 |
| L2 | Ordering | LOW | tasks T020/T021 | T020 uses T021's figures | Note added: T021 may run first |

## Pass 2 findings (open, MEDIUM/LOW)

| ID | Category | Severity | Location | Summary | Recommendation |
| --- | --- | --- | --- | --- | --- |
| M1 | Traceability | MEDIUM | spec OPEN-8; tasks T034 | ACs of US-002 to US-004 are shown by Python tool tests, k6 output and human forms; `implemented` needs JUnit in CI, so these ACs have no path past `in_progress` | A / lead decide (Q-16): `delivery_links` to the report files, a JUnit wrapper, or record them as NOT TESTED like frontend ACs |
| M2 | Gate | MEDIUM | plan G2 | G2 marked not applicable by the author | A confirms (Q-13) |
| M3 | Dependency | MEDIUM | spec OPEN-2, OPEN-7 | On `dd1c2590`, J1.6 onward is BLOCKED; with the critical rule, 3.04's pass-rate criterion cannot be met until S2-F15 billing routes and S2-F16 merge | Intended and honest; A schedules the release candidate after those merges (Q-7, Q-15) |
| M4 | Traceability | MEDIUM | registry delta | S3 IDs fail `trace.py` on `main` (`US_RE = ^US-S[12]-…`); accepted only on `chore/s3-kickoff` | Merge the kickoff branch before applying the delta (Q-13) |
| L3 | Terminology | LOW | spec journey J1.9 vs catalogue | J1.9 (notices) is catalogued as TC-001-21, not 001-09 | Acceptable; the catalogue maps it explicitly |
| L4 | Content quality | LOW | spec Assumptions | Names MockMvc / Testcontainers / k6 | Kept: WBS names k6; the others are assumptions for A, not requirements |

## Coverage

| Requirement | Tasks | Note |
| --- | --- | --- |
| FR-001 journeys over HTTP | T004, T006 to T015 | |
| FR-002 owning-AC outcomes, no DB writes between steps | T007 to T010 | |
| FR-003 race and reconciliation | T011, T015 | |
| FR-004 BLOCKED counted as not passed | T004, T005, T017 | |
| FR-005 report and pass rate | T017, T019, T020 | |
| FR-006 CI precondition, defect links | T018, T020 | |
| FR-007 load profile and thresholds | T024, T025, T028, T029 | |
| FR-008 integrity, security on | T024 to T026, T029 | |
| FR-009 synthetic data | T022, T023, T031 | |
| FR-010 UAT forms, human sign-off | T002, T030 to T033 | |
| FR-011 no behaviour change | — | Constraint; checked in review, no task |

All 23 ACs map to at least one task. No task is unmapped (setup T001 to T003 and polish T034 to T037 are cross-cutting).

## Metrics

- Functional requirements: 11; success criteria needing build work: 5 (SC-001 to SC-005)
- ACs: 23 (all `draft`); user stories: 4; tasks: 37
- Requirement coverage: 10 of 11 FR (91%); FR-011 is a negative constraint
- Ambiguity findings: 1 (fixed); duplication: 0
- CRITICAL: 1 found, 1 fixed in text, 0 open; HIGH: 3 found, 3 fixed, 0 open

## Next actions

- No CRITICAL or HIGH remains. Implementation still waits for A's answers to the ask sheet (record S3-01) and for an approval of this spec; no AC is `ready`.
- After A answers: update the spec and contracts, re-run this analysis, then start Phase 1.
