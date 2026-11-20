# Sprint 1: design gate register

**Type:** Living gate register required by Constitution Principle II (`.specify/memory/constitution.md`). First written 2026-11-21 by an AI agent. **Not owner approval.** A verdict here records the evidence state; a human reviewer confirms or overrides it.

**How to maintain.**

- Before `/speckit.plan` for a feature, add or update that feature's row in §2 and its findings in §3.
- A P0 or P1 finding counts as **closed** only after a human review. "Addressed in text" by AI self-review or same-family review keeps it open (audit condition C6).
- Record every change in §6. Never delete a row; mark it RETIRED instead.

**Inputs.**

| Input | Path |
| --- | --- |
| Adversarial diagram audit (FND-01–43, conditions C1–C6) | [01-diagram-audit.md](01-diagram-audit.md) |
| Independent re-check, C1 resolution (fills the role of the absent `02-independent-counter-review.md`) | [01-diagram-audit.md §5, §11](01-diagram-audit.md) |
| BA decisions and delegated designs (fills the role of the absent `03-design-decisions.md`) | [01-ba-decisions.md](01-ba-decisions.md) |
| ERD v1, revision 2.1 (proposal) | [../../design/erd-v1.md](../../design/erd-v1.md) |
| Invariants and schema risks | [01-design-invariants.md](01-design-invariants.md), [01-diagram-to-schema-risks.md](01-diagram-to-schema-risks.md) |
| Candidate AC baseline and blocked ACs | [docs/traceability/00-coverage-baseline.md](../../../../docs/traceability/00-coverage-baseline.md) |

## 1 Verdict scale

| Verdict | Meaning |
| --- | --- |
| **OPEN** | Spec and plan may proceed; schema and code for the area may proceed once gates G4–G6 pass. |
| **OPEN WITH CONDITIONS** | As OPEN, but the listed conditions must be met before the named schema or code step. |
| **BLOCKED** | No schema, migration or code for the named area. Unaffected tasks of the same feature may proceed and are listed. |

## 2 Gate per feature (as of 2026-11-21)

Feature IDs follow the candidate baseline. No AC is `ready` yet, so constitution gate G4 blocks implementation of **every** feature independently of this register.

| Feature | Design-gate verdict | Blocking items | May proceed now |
| --- | --- | --- | --- |
| **S1-F01** Platform foundation (skeleton, module rules, HTTP conventions, soft-delete filter, audit, business calendar) | **OPEN WITH CONDITIONS** | (a) The `audit_event` changeset needs condition C2 (assumption A-5, column lengths). (b) Whether `@Filter` inherits from a `@MappedSuperclass` is UNVERIFIED (DEC §4.8); the plan must keep the explicit per-entity annotation plus the ArchUnit check. (c) FND-32 and FND-39 (P2) are addressed in text only. | `/speckit.specify`, `/speckit.plan`; Maven skeleton, CI, ArchUnit rules, HTTP envelope and error handling, `Clock`. None of these need a business table. |
| **S1-F02** Identity, sign-in, sessions | **BLOCKED** for the session, token and identity schema and the sign-in code | FND-37 and FND-38 (P1) need human review (C6). FND-35 (P2) blocks the ACs that depend on BR-AUTH-42/84/92 wording. FND-25 (P2) needs the PR-AUTH-01 feature sequence (C4). FND-31 (P2), with OQ-3, affects the last-administrator paths. | Spec and plan; the PR-AUTH-01 sequence diagram as a new design artifact |
| **S1-F03** Student accounts and profiles | **BLOCKED** for student search fields and profile-edit rules; **OPEN WITH CONDITIONS** for manual creation | Missing texts BR-AUTH-147–149, 151–153, 162–174. C2 assumptions A-1 and A-4. FND-35 for AC-S1-F03-001-07. | Spec and plan for creation, deactivation and reactivation |
| **S1-F04** Buildings, room types, rooms | **BLOCKED** for the room-status change (PR-RM-03) building check; **OPEN WITH CONDITIONS** elsewhere | FND-29 (P1) is partial, waiting on OQ-1. FND-28 (P1) needs human review (C6). C2 assumption A-2. FND-27, 30 and 40 (P2) are addressed in text. | Spec and plan; building create, edit and soft delete once C2 and C6 are met |
| **S1-F05** Occupancy dashboard and read access | **OPEN WITH CONDITIONS** | Depends on the S1-F04 schema. FND-33 (P2): `room_assignment` exists in Sprint 1 only for reads (the constitution's Principle IV exception). FND-30 (P2) defines "reserved". | Spec and plan |

## 3 P0 and P1 register

No P0 finding has been raised. P1 findings:

| Finding | Area | Feature | State | Closes when |
| --- | --- | --- | --- | --- |
| FND-01, 02, 03 | Legacy room ERD D-04: capacity and rent on ROOM, no types, stateless assignment | S1-F04, S1-F05 | **Addressed.** The legacy PNGs are not a schema source (Principle II; DEC §4.6); ERD v1 replaces them. | The owner merges the constitution (condition C3) |
| FND-15 | Legacy ERD D-05: no type history or capacity version | S1-F04 | Addressed, as above | As above |
| FND-06 | Legacy ERD D-03: Google subject not unique | S1-F02 | Addressed by ERD v1 (`account_identity` partial unique index on `iss`, `sub`) | Human review of ERD v1 §4 (C6) |
| FND-28 | Capacity revision racing room creation | S1-F04 | Addressed in text (ERD v1 §11, re-check F1) | Human review (C6) |
| FND-29 | Building delete, deactivate and `floor_count` racing room creation; PR-RM-03 building check | S1-F04 | **Partial.** The PR-RM-03 check waits on OQ-1. | BA answers OQ-1; human review (C6) |
| FND-37 | Session created for an account deactivated during sign-in | S1-F02 | Addressed in text (DEC §4.1, ERD v1 §11; re-check F4) | Human review (C6) |
| FND-38 | Optimistic `version` on session and token tables | S1-F02 | Addressed in text (re-check F5, N4) | Human review (C6) |

## 4 Audit conditions C1–C6

| Condition | State |
| --- | --- |
| C1 Amend ERD v1 and DEC §4.1 | Addressed in text, except the parts waiting on OQ-1 and OQ-3 ([01-diagram-audit §11](01-diagram-audit.md)) |
| C2 Team or BA confirms assumptions A-1 to A-6 | **Open.** Blocks the first business changeset. |
| C3 Mark legacy PNG ERDs as historical | Stated in Constitution Principle II; effective when the owner merges it |
| C4 PR-AUTH-01 feature sequence; BR-AUTH-84 wording | **Open.** Blocks sign-in work. |
| C5 Decide the registry location | **Closed.** TRC-LAYOUT option B was chosen by the user on 2026-11-21. |
| C6 Human review of FND-28–43 | **Open.** Revision 2.1 of ERD v1 has not been re-checked independently either. |

## 5 Open questions that feed this gate

| ID | Question | Blocks |
| --- | --- | --- |
| OQ-1 | May a room in an Inactive building leave Inactive? | PR-RM-03 building check (S1-F04) |
| OQ-2 | Rent for a partial creation month | Sprint 2 billing; nothing in Sprint 1 |
| OQ-3 | Sprint 1 recovery if the single bootstrap administrator is wrongly bound | Last-administrator and bootstrap paths (S1-F02) |

## 6 Change log

| Date | Change |
| --- | --- |
| 2026-11-21 | Register created with Constitution 1.0.0, seeded from 01-diagram-audit (findings, C1–C6, §11) and the candidate baseline. |
| 2026-11-21 | S1-F01 specified (`specs/001-platform-foundation/spec.md`). Verdict unchanged: OPEN WITH CONDITIONS. The context and architecture diagrams were re-checked for S1-F01; no new finding (FND-18, 19, 21, 22 restated). |
