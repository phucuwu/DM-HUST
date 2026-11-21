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
| **S1-F01** Platform foundation ([spec](../../../../specs/001-platform-foundation/spec.md), [plan](../../../../specs/001-platform-foundation/plan.md)) | **OPEN** | Conditions met: (a) A-5 confirmed (BQ-22e); (b) explicit `@Filter` plus an ArchUnit rule planned; (c) FND-32 and FND-39 designed as ERD1 states. G6 for `audit_event`: ERD v1 revision 3 reviewed by the PO (`05-approval-record.md` item 3). All 41 ACs `ready` (item 9). Before code: `tasks.md` and `/speckit.analyze` (Constitution VII). | Everything in the spec |
| **S1-F02** Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning ([spec](../../../../specs/002-identity-session/spec.md), [plan](../../../../specs/002-identity-session/plan.md)) | **OPEN** | FND-37, FND-38 and ERD v1 revision 3 reviewed and accepted by the PO (`05-approval-record.md` item 3); sign-in sequence approved (item 4, C4); SD-03 to SD-06 approved (DEC §2.6); constitution 2.0.1 approved (item 1); all 73 ACs `ready` (item 10). Still depends on S1-F01 being implemented (task T003). **Dependency from S1-F04 (DEP-1, `specs/004-housing/analysis.md` H1):** authentication must expose the account's DMS roles as `ROLE_<code>` authorities and the account UUID as the principal name; housing authorization relies on it (S1-F04 task T071 tests it). **Agreed** 2026-11-21 ("A", `08-approval-record-s1-f04-analyze.md` A-3); the S1-F02 plan and tasks should state it when they are next revised. | Everything in the spec |
| **S1-F03** Student accounts and profiles | **OPEN WITH CONDITIONS** for deactivation and reactivation; **BLOCKED** for profile-edit rules | US-S1-F03-001 (administrator creation) is superseded by self-registration and profile approval in S1-F02 (BQ-26, BQ-29). Missing texts BR-AUTH-147–149, 151–153, 162–174 (BQ-21). | Spec and plan |
| **S1-F04** Buildings, room types, rooms ([spec](../../../../specs/004-housing/spec.md), approved) | **OPEN** | FND-28 and FND-29 closed by PO review 2026-11-21 (`06-approval-record-s1-f04.md` S4-2). 53 Sprint 1 ACs `ready` (S4-1, S4-8, S4-9; analysis follow-up A-1 in `08-approval-record-s1-f04-analyze.md`). S4-7 "B": the Inactive guard follows BR-RM-06 (ERD v1 revision 3.1 §8). Plan, tasks and `/speckit.analyze` done; contract addendum agreed (A-2). Before code: a G6 entry before each housing changeset. DEP-2 is met: S1-F02's identity and student changesets are on the base branch (`feat/s1-f04-housing` starts from `feat/s1-f02-identity-session`). | Everything in the spec |
| **S1-F05** Occupancy dashboard and read access | **OPEN WITH CONDITIONS** | Depends on the S1-F04 schema. FND-33 (P2): `room_assignment` exists in Sprint 1 only for reads (the constitution's Principle IV exception). FND-30 (P2) defines "reserved". | Spec and plan |

## 3 P0 and P1 register

No P0 finding has been raised. P1 findings:

| Finding | Area | Feature | State | Closes when |
| --- | --- | --- | --- | --- |
| FND-01, 02, 03 | Legacy room ERD D-04: capacity and rent on ROOM, no types, stateless assignment | S1-F04, S1-F05 | **Addressed.** The legacy PNGs are not a schema source (Principle II; DEC §4.6); ERD v1 replaces them. | The owner merges the constitution (condition C3) |
| FND-15 | Legacy ERD D-05: no type history or capacity version | S1-F04 | Addressed, as above | As above |
| FND-06 | Legacy ERD D-03: Google subject not unique | S1-F02 | Addressed by ERD v1 (`account_identity` partial unique index on `iss`, `sub`) | Human review of ERD v1 §4 (C6) |
| FND-28 | Capacity revision racing room creation | S1-F04 | **Closed** 2026-11-21: human review by the PO (`06-approval-record-s1-f04.md` S4-2; also confirmed in `06-approval-record.md` Q9); previously addressed in text (ERD v1 §11, re-check F1) | Human review (C6) |
| FND-29 | Building delete, deactivate and `floor_count` racing room creation; PR-RM-03 building check | S1-F04 | **Closed** 2026-11-21: human review by the PO (`06-approval-record-s1-f04.md` S4-2; also confirmed in `06-approval-record.md` Q9); OQ-1 answered (BQ-18 A); ERD1 revision 2.2 checks the building under its lock | Human review (C6) |
| FND-37 | Session created for an account deactivated during sign-in | S1-F02 | **Closed** 2026-11-21: human review by the PO (`05-approval-record.md` item 3); previously addressed in text (DEC §4.1, ERD v1 §11; re-check F4) | Human review (C6) |
| FND-38 | Optimistic `version` on session and token tables | S1-F02 | **Closed** 2026-11-21: human review by the PO (`05-approval-record.md` item 3); previously addressed in text (re-check F5, N4) | Human review (C6) |

### 3.1 Findings raised after the audit

Raised by the ERD challenge in the S1-F02 spec (2026-11-21, AI review, not approved). They extend AUDIT's FND numbering.

| Finding | Severity | Subject | Feature | State |
| --- | --- | --- | --- | --- |
| FND-44 | P3 | ERD1 `account_role` keeps no assignment history; a revocation deletes the row, and "who held a role on date X" needs audit replay. D-03 USER_ROLE kept `revoked_at` but had no uniqueness rule, so a forgotten `revoked_at IS NULL` filter would keep a revoked role effective. | S1-F02 (Sprint 2 role management) | Open. ERD1's choice is kept; BR-AUTH-35 audit must hold previous and new roles. Blocks nothing in Sprint 1 (no role changes). |
| FND-45 | P2 | Neither D-03 (PERMISSION, ROLE_PERMISSION) nor ERD1 states where authorization reads roles from. If a DMS credential carries role claims, a revoked role stays usable until the credential expires. | S1-F02 | Open. Requirement written as AC-S1-F02-002-17; the claim content is part of SD-03. |

## 4 Audit conditions C1–C6

| Condition | State |
| --- | --- |
| C1 Amend ERD v1 and DEC §4.1 | Addressed in text, except the parts waiting on OQ-1 and OQ-3 ([01-diagram-audit §11](01-diagram-audit.md)) |
| C2 Team or BA confirms assumptions A-1 to A-6 | **Closed for A-1, A-2, A-4, A-5, A-6** (BQ-22, 2026-11-21). **A-3 rejected**: the account shows the person's full name, never a nickname; the identity tables are revised after CF-21. |
| C3 Mark legacy PNG ERDs as historical | Stated in Constitution Principle II; effective when the owner merges it |
| C4 PR-AUTH-01 feature sequence; BR-AUTH-84 wording | **Closed** 2026-11-21: BR-AUTH-84 superseded by BQ-25; the S1-F02 sign-in sequence approved (`05-approval-record.md` item 4). FND-25 closed. |
| C5 Decide the registry location | **Closed.** TRC-LAYOUT option B was chosen by the user on 2026-11-21. |
| C6 Human review of FND-28–43 | **Partly closed** 2026-11-21: FND-37, FND-38 and ERD v1 revision 3 reviewed by the PO (`05-approval-record.md` item 3); FND-28 and FND-29 reviewed by the PO (`06-approval-record.md` Q9; `06-approval-record-s1-f04.md` S4-2). **Still open:** the P2/P3 findings FND-30–36, 39–45. |

## 5 Open questions that feed this gate

| ID | Question | Blocks |
| --- | --- | --- |
| OQ-1 | May a room in an Inactive building leave Inactive? | **Answered (BQ-18 A): no.** |
| OQ-2 | Rent for a partial creation month | Sprint 2 billing; nothing in Sprint 1 |
| OQ-3 | Sprint 1 recovery if the single bootstrap administrator is wrongly bound | **Answered (BQ-19 A): accepted risk AR-5; runbook before any shared deployment.** |
| CF-21 | Sign-in method (BQ-20) | **Resolved (BQ-25, owner, 2026-11-21).** Follow-ups BQ-31–BQ-35 answered (round 7). |

### 5.1 Security decisions that block sign-in (S1-F02)

**Update 2026-11-21 (DEC §2.6): SD-03 to SD-06 are APPROVED by the owner (SD-06 also by the frontend lead). SD-01 and SD-02 stay open for Sprint 2 (Google).** Original text: the owner confirmed Google OpenID Connect and DMS-issued JWTs, and deferred everything below (`ba/README.md`). DEC §3–§4.1 holds BA-delegated proposals. All were BLOCKED, not approved. Full text: S1-F02 spec, §Security decisions.

| ID | Decision | Blocks |
| --- | --- | --- |
| SD-01 | Callback route and response mode; `state`, `nonce`, PKCE | Google sign-in and linking (Sprint 2); AC-S1-F02-002-14 |
| SD-02 | Post-login redirect policy for the Google flow | AC-S1-F02-002-19 (Sprint 2) |
| SD-03 | DMS credential algorithm, keys, claims, lifetime; refresh credential and rotation (FND-24) | AC-S1-F02-003-05; `refresh_token` changeset; credential-issuing code, including password sign-in |
| SD-04 | Server-side session model for 30-minute inactivity and immediate revocation; background-request marking | Session code for US-S1-F02-003 |
| SD-05 | Browser credential transport and storage; CSRF, including sign-in and registration; CORS allowlist | AC-S1-F02-003-07, 003-08 |
| SD-06 | API and frontend contract: routes, DTOs, error codes, 401/403 bodies | AC-S1-F02-005-07 |

## 6 Change log

| Date | Change |
| --- | --- |
| 2026-11-21 | Register created with Constitution 1.0.0, seeded from 01-diagram-audit (findings, C1–C6, §11) and the candidate baseline. |
| 2026-11-21 | S1-F01 specified (`specs/001-platform-foundation/spec.md`). Verdict unchanged: OPEN WITH CONDITIONS. The context and architecture diagrams were re-checked for S1-F01; no new finding (FND-18, 19, 21, 22 restated). |
| 2026-11-21 | S1-F02 specified (`specs/002-identity-session/spec.md`). Verdict unchanged: BLOCKED for schema and sign-in code. ERD challenge of D-03 (N-/E- IDs assigned in the spec) added FND-44 (P3) and FND-45 (P2). Security decisions SD-01 to SD-06 registered as BLOCKED. AC-S1-F02-002-08 and 003-06 set to `blocked` (FND-37, FND-38 not human-reviewed). |
| 2026-11-21 | BA round 5 (`ask3.md`) applied. OQ-1 and OQ-3 answered; C2 closed except A-3 (rejected). S1-F04 moved to OPEN WITH CONDITIONS. New conflict CF-21 (BQ-20 reverses the Google-only sign-in): S1-F02 sign-in ACs and S1-F03 creation ACs blocked; not applied pending owner confirmation. |
| 2026-11-21 | BA round 6 (`ask4.md`) applied. Owner confirmed BQ-25: CF-21 resolved (email and password sign-in, self-registration, Housing Manager profile approval, Google linking in Sprint 2). S1-F02 spec revision 2; ERD1 revision 3; constitution 2.0.0 drafted. US-S1-F03-001 and AC-S1-F03-004-05 superseded. S1-F03 moved to OPEN WITH CONDITIONS for deactivation and reactivation. |
| 2026-11-21 | BA round 7 (`ask5.md`) applied: open registration (BQ-31), AR-6 email squatting recovery (BQ-32), bootstrap password from the environment (BQ-33), student import dropped (BQ-34), plain duplicate-email message with a rate limit (BQ-35, AR-7). |
| 2026-11-21 | S1-F02 plan written (`specs/002-identity-session/plan.md`, research, data model, OpenAPI proposal, quickstart). SD-03 to SD-06 proposed for owner approval (`ask6.md`). Verdict unchanged: BLOCKED for schema and sign-in code. Justified deviations recorded: Constitution 1.0.0 III (pending 2.0.0), HTTP 429, unthrottled session touch. |
| 2026-11-21 | Owner approved SD-03 to SD-06 (`ask6.md`, DEC §2.6); FND-24 closed by the SD-03 approval. Owner accepted constitution 2.0.0, formal PR approval at the end. S1-F02 still BLOCKED for schema and dependent code on C6 (FND-37, FND-38, ERD1 revisions 2.1 to 3). |
| 2026-11-21 | S1-F02 `tasks.md` generated (93 tasks, tests first). Entry tasks T001–T003 enforce C6, per-AC `ready` and S1-F01 before any code. Verdict unchanged. |
| 2026-11-21 | `/speckit.analyze` on S1-F02: CRITICAL D1–D3 and HIGH I1, A1 fixed. Constitution 2.0.1 drafted (bootstrap listed as a staff-creation path; existence-hiding exceptions AR-7 and submitted-value conflicts). Three concurrency test tasks added (96 tasks). Refresh tasks made mandatory: a 10-minute access JWT without refresh would break BR-AUTH-16. Lockout counting rule fixed (research B4). |
| 2026-11-21 | S1-F02 MEDIUM and LOW analysis findings resolved; report saved as `specs/002-identity-session/analysis.md` (G5 evidence). |
| 2026-11-21 | S1-F01 plan written (`specs/001-platform-foundation/plan.md`, research R1–R16, data model, contracts, quickstart). Verdict unchanged: OPEN WITH CONDITIONS; condition (a) met by BQ-22e; G6 entry for `audit_event` required before the changeset. |
| 2026-11-21 | Approvals recorded (`05-approval-record.md`): constitution 2.0.1 and adaptations; C6 for FND-37, FND-38 and ERD v1 revision 3; C4; D-4, D-5 (S1-F01), B1–B12 (S1-F02); `error.details` and pagination names; all 41 S1-F01 and 73 S1-F02 ACs `ready`; source set confirmed (ref 211126). S1-F01 and S1-F02 moved to OPEN. FND-28 and FND-29 remain open for S1-F04. |
| 2026-11-21 | Auth v0.4 written under BA delegation (01-ba-decisions §2.8); v0.3 kept. Registry and source lock stay on v0.3 until a human review reference for v0.4 is given. |
| 2026-11-21 | BA README (dated update section; superseded items marked, not deleted; reading order now points to Auth v0.4) and Project Charter (identity and sign-in update) amended at the user's request. Both are in the source lock, so they also need the pending human review reference. |
| 2026-11-21 | S1-F01 `tasks.md` generated (63 tasks, tests first; T001 gates on OPEN, ready ACs and the analyze report). |
| 2026-11-21 | S1-F01 `/speckit.analyze`: 0 CRITICAL; HIGH C1, C2 and MEDIUM I1, I2, U1, U2, U3, D1 fixed (65 tasks); report `specs/001-platform-foundation/analysis.md`. C3 (CI-run evidence for AC-S1-F01-001-04, 001-05) and the `[ENG]` audit column lengths await a human decision. |
| 2026-11-21 | **G6 re-check of `audit_event`, recorded late.** The changeset `platform-001-audit-event` was written before this entry, which G6 requires the other way round (process deviation). Result of the check against ERD v1 §6 and §7: the 11 columns and their types match; the CHECK `(actor_type = 'USER') = (actor_account_id IS NOT NULL)`, both indexes, the absence of any FK, append-only writes and REJECTED rows in an independent transaction match. Added beyond the diagram: CHECKs enforcing the value lists the diagram gives as comments (`actor_type`, `outcome`), and NOT NULL as in data-model.md. Lengths of `event_type`, `target_type` and `target_id` remain `[ENG]` awaiting confirmation. No mismatch found. |
| 2026-11-21 | S1-F04 specified (`specs/004-housing/spec.md`, draft, branch `docs/s1-f04-spec`). D-04 and D-05 re-inspected visually (raster, no structural parse possible); D-14 §5 parsed. ERD challenge C1–C7 recorded in the spec with local element IDs D04-N1–N7, D04-E1–E6, D05-N1–N6, D05-R1–R7. No new FND: D-05 draws FLOOR as a strong entity (covered by FND-05 and FND-17); the "latest version" and building-bound guarantees remain FND-28 and FND-29. Registry: 20 AC texts sharpened (IDs unchanged), AC-S1-F04-001-06, 004-04, 008-04 set to `blocked` (FND-28/29, C6), 12 ACs added (8 Sprint 1 draft, 4 Sprint 2 deferred) for missing per-operation security, persisted-override absence, Available-when-full, invalid status value and Sprint 2 temporal counterexamples. Verdict: spec and plan OPEN WITH CONDITIONS; schema and code BLOCKED. |
| 2026-11-21 | S1-F01 implemented on branch `feat/s1-f01-platform-foundation` (T001–T059, T061, T062). Local `./mvnw -B verify`: 43 unit and 59 integration tests passed; `trace.py evidence` reports all 99 S1-F01 test links PASSED against local JUnit XML. **No CI run yet**, so no CI run URL and **no AC moved to `implemented`** (T018 blocked on a pull request; C3 open). Verdict unchanged until CI evidence exists. |
| 2026-11-21 | Decisions after the S1-F01 implementation recorded verbatim in `06-approval-record.md` (`ask7.md`): `DB_USERNAME` is not a secret (Q1 A); AC-S1-F01-003-05 reworded to allow 403 `CSRF_INVALID` (Q2); `audit_event` lengths 100/50/100 confirmed (Q3); review reference 211126 given for the Charter, the BA README, `01-ba-decisions.md` and Auth v0.4, and the source lock rewritten with it (Q4a); edits allowed to `architecture.md` and `development.md`, which then need their own review reference (Q4b); C3 evidence rule approved (Q5); delivery and db links accepted in place of code links for configuration-implemented ACs (Q6 A); readiness timeout deferred to deployment (Q7); seven engineering rules confirmed, including acceptance of the late G6 entry (Q8); FND-28 and FND-29 reviewed and confirmed by the PO (Q9). Registry moved to Auth v0.4 where v0.4 keeps the cited text: 314 references moved, 59 rules marked retired per v0.4 §14.1, 43 references of S1-F02 and S1-F03 kept on v0.3 until those specs are re-mapped. |
| 2026-11-21 | **S1-F01 CI evidence.** Run https://github.com/phucuwu/DM-HUST/actions/runs/44882132281 on PR #2 (commit `f18ac2e`) succeeded: `verify`, `docker-unavailable`, `image-smoke`; all 99 S1-F01 test links PASSED in its JUnit XML. T018 proof on PR #3: https://github.com/phucuwu/DM-HUST/actions/runs/44881074365 (verify failed naming the deliberate test, no `app-` artifact). The 41 non-deferred S1-F01 ACs moved to `implemented` (C3 rule for AC-S1-F01-001-04 and 001-05). AC-S1-F01-010-02 stays deferred. |
| 2026-11-21 | **G6 re-check for the S1-F02 tables, before any changeset.** `specs/002-identity-session/data-model.md` checked against ERD v1 revision 3 §1, §4 and §7 (reviewed by the PO, `05-approval-record.md` item 3) for `user_account`, `role`, `account_role`, `dms_session`, `refresh_token`, `system_bootstrap` and `student`. No mismatch in meaning. Where data-model.md is silent, ERD1 is followed: `role.name`; the §7 CHECKs that `reviewed_at` and `reviewed_by` are set exactly when a profile is APPROVED or REJECTED, and that `deactivated_at` is set exactly when an account is Inactive; FKs from `assigned_by` and `reviewed_by` to `user_account`; no `version` on `dms_session` and `refresh_token` (§1, §11). Engineering lengths `[ENG]` within A-5 (codes 20, names 200): enumeration columns varchar(20), `role.code` varchar(20) (longest `SYSTEM_ADMINISTRATOR`, 20), `role.name` varchar(200), `password_hash` varchar(255). Reference and append-only tables (`role`, `account_role`, `system_bootstrap`, `refresh_token`) carry their own timestamps instead of the full common columns, as ERD1 §1 allows for rows that are never updated. `account_identity` is Sprint 2 and not created. |
| 2026-11-21 | **Strict traceability gate on PR #2.** CI gained `validate --strict` and `evidence --strict` (commit `cb5f02c`), which failed on two causes, resolved as the owner decided: the registry's 15 stories and 68 draft, deferred or superseded ACs of S1-F03, S1-F04 and S1-F05 were removed (their specs are not on the branch; each feature brings its own entries), with the 22 Room rules that only those ACs mapped; `architecture.md` and `conventions/development.md` (Q4b corrections) were relocked under review 211126, and the Project Charter v0.4 left the lock set (only removed S1-F04 entries cited it). Commit `0ce5b1d`; run https://github.com/phucuwu/DM-HUST/actions/runs/44908475868 green. PR #2 merged into `main`. |
| 2026-11-21 | **S1-F02 implemented, with CI evidence.** Branch `feat/s1-f02-identity-session`, PR #4 into `main`. Run https://github.com/phucuwu/DM-HUST/actions/runs/44909791369 on commit `915352a` (PR merge commit `66f8a49`) succeeded: `verify` (with both strict traceability steps), `docker-unavailable`, `image-smoke`. Against that run's JUnit XML, `evidence --strict` reports every test linked to the S1-F02 ACs PASSED; 71 of the 73 `ready` S1-F02 ACs moved to `implemented` (T092). AC-S1-F02-005-02 and 010-07 stay `ready`: their tests need S1-F03, S1-F04 and S1-F05 endpoints (T076, T089). SC-004 measured on the development machine only (sign-in p95 409–530 ms against 500 ms); a measurement on the target hardware is still due. |
| 2026-11-21 | S1-F04 approved (`06-approval-record-s1-f04.md`, DEC §2.9): S4-1 and S4-8 make 46 Sprint 1 ACs `ready`; S4-2 closes FND-28 and FND-29 (C6). S4-7 "B" rejects the stricter Inactive guard: ERD v1 revision 3.1 §8 follows BR-RM-06; AC-S1-F04-008-02 reworded, AC-S1-F04-008-10 added (`ready`), AC-S1-F04-008-11 added (`draft`, overstay interpretation). 24 BR-RM/BR-RT rules cited by the approved ACs set to `confirmed`, as for S1-F01/F02. Verdict: S1-F04 OPEN. |
| 2026-11-21 | S1-F04 plan written (`specs/004-housing/plan.md`, research R1–R12, data model, contract proposal, quickstart). Verdict unchanged: OPEN. Before code: `tasks.md`, `/speckit.analyze`, decisions D-2 (routes with the frontend), D-3 (global unknown-field rejection), D-4 (research and module split), a G6 entry per housing changeset, and S1-F02's identity and student changesets (DEP-2). Finding while planning: a unique-index violation currently becomes HTTP 500 through the platform's generic handler; housing maps it to 409 by constraint name (R6). |
| 2026-11-21 | S1-F04 plan decisions recorded (`07-approval-record-s1-f04-plan.md`, DEC §2.10): D-2 contract agreed, D-3 global unknown-field rejection approved (also applies to S1-F02), D-4 research R1–R12 and the module split approved, foreign keys to `user_account` and `student` kept. The answers carry no approver name or date; recorded against the roles they were addressed to. Verdict unchanged: OPEN. Remaining before code: `tasks.md`, `/speckit.analyze`, a G6 entry per changeset, DEP-2. |
| 2026-11-21 | S1-F04 `tasks.md` generated (72 tasks, tests first; T001 gates on OPEN, 47 ready ACs and the analyze report; T003 marks the `[DB]` tasks BLOCKED until S1-F02's identity and student changesets exist, DEP-2). Every ready AC and every BR it cites has a test task; the 7 deferred ACs have none. Verdict unchanged: OPEN; next `/speckit.analyze`. |
| 2026-11-21 | S1-F04 `/speckit.analyze` (`specs/004-housing/analysis.md`): 1 CRITICAL (API-layer field lengths missing, so overlong input would give 500), 1 HIGH (DEP-1 not stated by S1-F02), 4 MEDIUM, 4 LOW, all fixed in the artifacts. Six `draft` ACs added (AC-S1-F04-001-07, 001-08, 002-05, 003-04, 006-09, 007-05) awaiting approval; contract addendum on PATCH `null` semantics awaiting frontend agreement; DEP-1 added to the S1-F02 row; D-3 effect on S1-F02 noted (M4). 73 tasks. Verdict unchanged: OPEN. |
| 2026-11-21 | S1-F04 analysis follow-up recorded (`08-approval-record-s1-f04-analyze.md`, DEC §2.11): A-1 approves the six ACs (53 Sprint 1 ACs `ready`); A-2 agrees the contract addendum on PATCH `null` semantics and field lengths; A-3 agrees DEP-1 for S1-F02. The answers carry no approver name or date; recorded against the roles addressed. Verdict unchanged: OPEN. Remaining before code: a G6 entry per changeset, DEP-2. |
| 2026-11-21 | **G6 re-check for the S1-F04 tables, before any changeset** (task T008; AI check, not a human review). `specs/004-housing/data-model.md` §2 checked against ERD v1 revision 3.1 §1, §5, §7, §8 and §11, Room v0.4 and DEC §2.9–§2.11, one entry per planned changeset. **`housing-001-building`** (`building`): the columns of ERD1 §5, the partial unique index on `lower(code)` WHERE `is_deleted = false`, `floor_count > 0` and `NOT is_deleted OR deleted_at IS NOT NULL` (§7) match; `deleted_by` references `user_account` (§5 "FK"). **`housing-002-room-type`** (`room_type`, `room_type_capacity_version`, `room_type_rent_price`): unique `lower(name)` over all rows; `UNIQUE (room_type_id, version_number)`, `UNIQUE (id, room_type_id)`, `bed_capacity > 0`; `UNIQUE (room_type_id, effective_from)`, `monthly_rent > 0` as `bigint` whole VND (§1, §7) match; the history tables carry only `created_at` and `created_by` (§1). **`housing-003-room`** (`room`, `room_type_association`): the floor CHECK `^[1-9][0-9]*$`, unique (`building_id`, `lower(room_number)`), the composite FK (`capacity_version_id`, `room_type_id`) and `UNIQUE (room_id, effective_from)` match; `room` has no capacity, bed-count or rent column (§5; BR-RM-39). `room_type_association.room_type_id` gets no separate FK to `room_type`: the composite FK already reaches it through the capacity version, as data-model.md states. **`accommodation-001-room-assignment`** (`room_assignment`): the §5 columns, the status list and `expected_end_date IS NULL OR expected_end_date >= start_date` (§7) match; FKs to `room` and `student(account_id)`; the Sprint 2 exclusion constraint is not created. Lengths `[ENG]` within A-5 (BQ-22e): codes, room numbers and floors 20, names 200, address 500; enumerations `varchar(10)` or `varchar(20)`. Status CHECK lists follow ERD1 §1 ("varchar with a CHECK"). No mismatch found. |
