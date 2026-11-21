# Specification analysis: S1-F04

**Command**: `/speckit.analyze`, run 2026-11-21 on `spec.md` (54 ACs at the time: 47 `ready`, 7 `deferred`), `plan.md` and `tasks.md` (72 tasks at the time), with `research.md`, `data-model.md`, `contracts/housing-api.md` and constitution 2.0.1.

**Purpose**: evidence for constitution gate G5 and for task T001. The analysis was read-only. The remediation was applied afterwards at the user's request ("có, sửa hết rồi lưu analysis.md", 2026-11-21).

**Analyst**: AI agent. This is not a human review. The three items for humans below were answered "A" on 2026-11-21 (`backend/docs/reviews/sprint1/08-approval-record-s1-f04-analyze.md`).

## Findings and resolution

| ID | Category | Severity | Finding | Resolution |
| --- | --- | --- | --- | --- |
| C1 | Constitution VI | CRITICAL | data-model.md fixes lengths (`code`, `room_number` and `floor` 20; `name` 200; `address` 500), but no task added API-layer size validation or a boundary test. An overlong value reached the database, and the platform's generic handler turned the error into **500**, against "invalid input is 400". | **Fixed in the artifacts.** `@Size` after trimming in T030, T036, T043, T055, T065; boundary tests in T026, T032, T038, T063; ACs AC-S1-F04-001-07, 002-05 and 006-09 added (`draft`); lengths in the contract addendum. |
| H1 | Cross-feature dependency | HIGH | Housing authorization relies on S1-F02 supplying roles as `ROLE_<code>` authorities and the account UUID as the principal name (DEP-1). The S1-F02 plan, tasks and data model do not state this. | **Fixed for S1-F04, flagged for S1-F02.** Task T071 proves the contract against the real S1-F02 sign-in. DEP-1 is noted in the S1-F02 row of `04-design-gate.md` and in plan.md. Agreed for S1-F02 (A-3); T071 still proves it once S1-F02 is built. |
| M1 | Traceability (Constitution IX) | MEDIUM | `VERSION_CONFLICT` (409) was tested but no AC covered it | **Fixed.** AC-S1-F04-001-08, 003-04 and 007-05 added (`draft`); T026, T053 and T063 tag them once `ready` |
| M2 | Ambiguity | MEDIUM | PATCH did not define an omitted field versus an explicit `null` (APISPEC §6 leaves it open) | **Fixed as a proposal.** Contract addendum "Edits and field lengths": omitted means unchanged; `null` on a required field gives 400; `null` on `description` clears it. Same three ACs; needs the frontend agreement. |
| M3 | Inconsistency | MEDIUM | The spec's traceability table used seven planned changeset names; data-model.md and tasks.md use four | **Fixed.** Spec table renamed to `housing-001-building`, `housing-002-room-type`, `housing-003-room` and `accommodation-001-room-assignment` |
| M4 | Cross-feature effect | MEDIUM | D-3 (reject unknown JSON fields everywhere) changes S1-F02 behavior; S1-F02 tasks do not know it | **Fixed for S1-F04.** T007 runs any S1-F02 tests present and records new 400 responses in the PR and the gate; the gate change log mentions it |
| L1 | Coverage | LOW | Plan listed `HousingQueries` (for S1-F05) and `AssignmentStatus` with no task | **Fixed.** `HousingQueries` removed from the plan; `AssignmentStatus` added to T019 |
| L2 | Coverage | LOW | Trimming of `code` and `room_number` had no task or test | **Fixed.** T025, T026 and T038, under AC-S1-F04-001-07 and 006-09 |
| L3 | Traceability | LOW | Test-link IDs were not specified | **Fixed.** T070 uses `TC-S1-F04-<story>-<seq>`, as S1-F01 does |
| L4 | Underspecification | LOW | `AuditedOperations.run` refuses to run inside an open transaction; T062 did not say so | **Fixed.** T062 forbids `@Transactional` on the deactivation use case |

Task numbers above are those after the remediation (73 tasks; T071 is new, and the former T071 and T072 are now T072 and T073).

## Confirmed by humans

Answers relayed by the user on 2026-11-21 (`08-approval-record-s1-f04-analyze.md`). They carry no name or date and are recorded against the roles addressed.

| # | Item | Who | Answer |
| --- | --- | --- | --- |
| 1 | Approve AC-S1-F04-001-07, 001-08, 002-05, 003-04, 006-09, 007-05 (spec approval checklist item 9) | PO / BA | "A. Duyệt cả 6": the six ACs are `ready` |
| 2 | Agree the contract addendum "Edits and field lengths" (PATCH `null` semantics) | Frontend and backend leads | "A. Đồng ý": addendum AGREED |
| 3 | Ensure S1-F02 exposes roles as `ROLE_<code>` authorities and the account UUID as the principal name (DEP-1) | S1-F02 implementer / architect | "A": S1-F02 will meet both points |

## Coverage at the time of the remediation

| Measure | Value |
| --- | --- |
| Functional requirements with at least one task | 14 of 14 (FR-014 is a negative requirement) |
| Buildable success criteria with tasks | 7 of 7 (SC-007 is a usability measure) |
| `ready` ACs with a test task | 47 of 47 |
| `draft` ACs with a test task (built only once `ready`) | 6 of 6 |
| `deferred` ACs with a task | 0 of 7, by design |
| Tasks | 73 |
| Open CRITICAL or HIGH findings in the artifacts | 0. H1 still needs coordination outside S1-F04. |

`trace.py validate --source-prefix backend/docs/` passed after the remediation.
