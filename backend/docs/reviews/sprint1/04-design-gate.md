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
| **S1-F02** Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning ([spec](../../../../specs/002-identity-session/spec.md), [plan](../../../../specs/002-identity-session/plan.md)) | **OPEN** | FND-37, FND-38 and ERD v1 revision 3 reviewed and accepted by the PO (`05-approval-record.md` item 3); sign-in sequence approved (item 4, C4); SD-03 to SD-06 approved (DEC §2.6); constitution 2.0.1 approved (item 1); all 73 ACs `ready` (item 10). Still depends on S1-F01 being implemented (task T003). | Everything in the spec |
| **S1-F03** Student profile viewing, corrections, search and archive ([spec](../../../../specs/003-student-accounts/spec.md), [plan](../../../../specs/003-student-accounts/plan.md)) | **OPEN** | No P0/P1 finding on this area. Spec, proposals and SD-07 approved (`07-approval-record.md`); profile processes and their ACs approved (`08-`, `09-approval-record.md`); plan items approved (`10-approval-record.md`): ERD v1 revision 4 passed G6 (K-1), `account_directory` exception approved (K-2), new routes and field names agreed (K-3, K-4). 51 ACs `ready`. Implementation depends on S1-F02 code, including S1-F02 tasks T097–T099 (K-5). | Everything in the spec |
| **S1-F04** Buildings, room types, rooms | **OPEN WITH CONDITIONS** | OQ-1 answered (BQ-18 A). FND-28 and FND-29 (P1) reviewed and confirmed by the PO (`06-approval-record.md` Q9). A-2 confirmed. FND-27, 30 and 40 (P2) addressed in text. No spec yet. | Spec and plan |
| **S1-F05** Occupancy dashboard and read access | **OPEN WITH CONDITIONS** | Depends on the S1-F04 schema. FND-33 (P2): `room_assignment` exists in Sprint 1 only for reads (the constitution's Principle IV exception). FND-30 (P2) defines "reserved". | Spec and plan |

## 3 P0 and P1 register

No P0 finding has been raised. P1 findings:

| Finding | Area | Feature | State | Closes when |
| --- | --- | --- | --- | --- |
| FND-01, 02, 03 | Legacy room ERD D-04: capacity and rent on ROOM, no types, stateless assignment | S1-F04, S1-F05 | **Addressed.** The legacy PNGs are not a schema source (Principle II; DEC §4.6); ERD v1 replaces them. | The owner merges the constitution (condition C3) |
| FND-15 | Legacy ERD D-05: no type history or capacity version | S1-F04 | Addressed, as above | As above |
| FND-06 | Legacy ERD D-03: Google subject not unique | S1-F02 | Addressed by ERD v1 (`account_identity` partial unique index on `iss`, `sub`) | Human review of ERD v1 §4 (C6) |
| FND-28 | Capacity revision racing room creation | S1-F04 | **Closed** 2026-11-21: reviewed and confirmed by the PO (`06-approval-record.md` Q9); previously addressed in text (ERD v1 §11, re-check F1) | Human review (C6) |
| FND-29 | Building delete, deactivate and `floor_count` racing room creation; PR-RM-03 building check | S1-F04 | **Closed** 2026-11-21: reviewed and confirmed by the PO (`06-approval-record.md` Q9); previously addressed in text. OQ-1 answered (BQ-18 A); ERD1 revision 2.2 checks the building under its lock. | Human review (C6) |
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
| C6 Human review of FND-28–43 | **Partly closed** 2026-11-21: FND-37, FND-38 and ERD v1 revision 3 reviewed by the PO (`05-approval-record.md` item 3). FND-28 and FND-29 (P1) reviewed and confirmed by the PO on 2026-11-21 (`06-approval-record.md` Q9). **Still open:** the P2/P3 findings FND-30–36, 39–45. Previously: Revision 2.1 of ERD v1 has not been re-checked independently either. |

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
| 2026-11-21 | S1-F01 implemented on branch `feat/s1-f01-platform-foundation` (T001–T059, T061, T062). Local `./mvnw -B verify`: 43 unit and 59 integration tests passed; `trace.py evidence` reports all 99 S1-F01 test links PASSED against local JUnit XML. **No CI run yet**, so no CI run URL and **no AC moved to `implemented`** (T018 blocked on a pull request; C3 open). Verdict unchanged until CI evidence exists. |
| 2026-11-21 | Decisions after the S1-F01 implementation recorded verbatim in `06-approval-record.md` (`ask7.md`): `DB_USERNAME` is not a secret (Q1 A); AC-S1-F01-003-05 reworded to allow 403 `CSRF_INVALID` (Q2); `audit_event` lengths 100/50/100 confirmed (Q3); review reference 211126 given for the Charter, the BA README, `01-ba-decisions.md` and Auth v0.4, and the source lock rewritten with it (Q4a); edits allowed to `architecture.md` and `development.md`, which then need their own review reference (Q4b); C3 evidence rule approved (Q5); delivery and db links accepted in place of code links for configuration-implemented ACs (Q6 A); readiness timeout deferred to deployment (Q7); seven engineering rules confirmed, including acceptance of the late G6 entry (Q8); FND-28 and FND-29 reviewed and confirmed by the PO (Q9). Registry moved to Auth v0.4 where v0.4 keeps the cited text: 314 references moved, 59 rules marked retired per v0.4 §14.1, 43 references of S1-F02 and S1-F03 kept on v0.3 until those specs are re-mapped. |
| 2026-11-21 | **S1-F01 CI evidence.** Run https://github.com/phucuwu/DM-HUST/actions/runs/44882132281 on PR #2 (commit `f18ac2e`) succeeded: `verify`, `docker-unavailable`, `image-smoke`; all 99 S1-F01 test links PASSED in its JUnit XML. T018 proof on PR #3: https://github.com/phucuwu/DM-HUST/actions/runs/44881074365 (verify failed naming the deliberate test, no `app-` artifact). The 41 non-deferred S1-F01 ACs moved to `implemented` (C3 rule for AC-S1-F01-001-04 and 001-05). AC-S1-F01-010-02 stays deferred. |
| 2026-11-21 | **G6 re-check for the S1-F02 tables, before any changeset.** `specs/002-identity-session/data-model.md` checked against ERD v1 revision 3 §1, §4 and §7 (reviewed by the PO, `05-approval-record.md` item 3) for `user_account`, `role`, `account_role`, `dms_session`, `refresh_token`, `system_bootstrap` and `student`. No mismatch in meaning. Where data-model.md is silent, ERD1 is followed: `role.name`; the §7 CHECKs that `reviewed_at` and `reviewed_by` are set exactly when a profile is APPROVED or REJECTED, and that `deactivated_at` is set exactly when an account is Inactive; FKs from `assigned_by` and `reviewed_by` to `user_account`; no `version` on `dms_session` and `refresh_token` (§1, §11). Engineering lengths `[ENG]` within A-5 (codes 20, names 200): enumeration columns varchar(20), `role.code` varchar(20) (longest `SYSTEM_ADMINISTRATOR`, 20), `role.name` varchar(200), `password_hash` varchar(255). Reference and append-only tables (`role`, `account_role`, `system_bootstrap`, `refresh_token`) carry their own timestamps instead of the full common columns, as ERD1 §1 allows for rows that are never updated. `account_identity` is Sprint 2 and not created. |
| 2026-11-21 | **Strict traceability gate on PR #2.** CI gained `validate --strict` and `evidence --strict` (commit `cb5f02c`), which failed on two causes, resolved as the owner decided: the registry's 15 stories and 68 draft, deferred or superseded ACs of S1-F03, S1-F04 and S1-F05 were removed (their specs are not on the branch; each feature brings its own entries), with the 22 Room rules that only those ACs mapped; `architecture.md` and `conventions/development.md` (Q4b corrections) were relocked under review 211126, and the Project Charter v0.4 left the lock set (only removed S1-F04 entries cited it). Commit `0ce5b1d`; run https://github.com/phucuwu/DM-HUST/actions/runs/44908475868 green. PR #2 merged into `main`. |
| 2026-11-21 | **S1-F02 implemented, with CI evidence.** Branch `feat/s1-f02-identity-session`, PR #4 into `main`. Run https://github.com/phucuwu/DM-HUST/actions/runs/44909791369 on commit `915352a` (PR merge commit `66f8a49`) succeeded: `verify` (with both strict traceability steps), `docker-unavailable`, `image-smoke`. Against that run's JUnit XML, `evidence --strict` reports every test linked to the S1-F02 ACs PASSED; 71 of the 73 `ready` S1-F02 ACs moved to `implemented` (T092). AC-S1-F02-005-02 and 010-07 stay `ready`: their tests need S1-F03, S1-F04 and S1-F05 endpoints (T076, T089). SC-004 measured on the development machine only (sign-in p95 409–530 ms against 500 ms); a measurement on the target hardware is still due. |
| 2026-11-21 | S1-F03 specified (`specs/003-student-accounts/spec.md`) against Auth v0.4 §10.5: field-level matrix, IDOR rules, archive = deactivation, unassigned room state. ERD challenge STUDENT↔USER_ACCOUNT: no new finding (FND-07, 09, 13 restated). New pending decision SD-07. Verdict OPEN WITH CONDITIONS. |
| 2026-11-21 | Decisions after the S1-F01 implementation recorded verbatim in `06-approval-record.md` (`ask7.md`): `DB_USERNAME` is not a secret (Q1 A); AC-S1-F01-003-05 reworded to allow 403 `CSRF_INVALID` (Q2); `audit_event` lengths 100/50/100 confirmed (Q3); review reference 211126 given for the Charter, the BA README, `01-ba-decisions.md` and Auth v0.4, and the source lock rewritten with it (Q4a); edits allowed to `architecture.md` and `development.md`, which then need their own review reference (Q4b); C3 evidence rule approved (Q5); delivery and db links accepted in place of code links for configuration-implemented ACs (Q6 A); readiness timeout deferred to deployment (Q7); seven engineering rules confirmed, including acceptance of the late G6 entry (Q8); FND-28 and FND-29 reviewed and confirmed by the PO (Q9). Registry moved to Auth v0.4 where v0.4 keeps the cited text: 326 references moved, 59 rules marked retired per v0.4 §14.1, 43 references of S1-F02 and S1-F03 kept on v0.3 until those specs are re-mapped. |
| 2026-11-21 | S1-F03 approved (`07-approval-record.md`, from `ask8.md`): field matrix and the four proposals (D-1a–e), all ACs (D-1f, PO), SD-07 routes and error codes (D-2, PO; field names with the frontend lead at plan time), no administrator student creation confirmed (D-3), AC-S1-F03-002-02 supersession confirmed (D-5). D-4: the BA asked the team to propose the Student Profile Management processes (DEC §4.11). 33 ACs `ready`; the 13 BRs they cite that were still draft set to confirmed. Verdict OPEN. |
| 2026-11-21 | Student Profile Management processes approved (`08-approval-record.md`, from `ask9.md`): P-1 correction request, P-2 own change history, P-3 home notice; P-4 B puts P-1 in Sprint 1 too. S1-F03 spec revised with US-S1-F03-008 to 010 (18 draft ACs, 1 deferred); AC-S1-F03-007-02 superseded. Verdict OPEN WITH CONDITIONS until the ERD revision for the new data passes G6. |
| 2026-11-21 | Wording of the 18 new S1-F03 ACs approved by the PO (`09-approval-record.md`, from `ask10.md`, D-6a–e A): AC-S1-F03-008-01 to 010-03 `ready`. Verdict unchanged: OPEN WITH CONDITIONS until the ERD revision for the new data passes G6. |
| 2026-11-21 | S1-F03 plan written (`specs/003-student-accounts/plan.md`, research R1–R12, data model, `contracts/student-api.yaml`, quickstart). ERD v1 revision 4 proposed (correction-request table, history-last-viewed column, `account_directory` view, profile audit shape) with an AI G6 re-check; human approval needed before those changesets. New routes for P-1 to P-3 and the `account_directory` exception submitted for approval. Verdict unchanged: OPEN WITH CONDITIONS. |
| 2026-11-21 | S1-F03 plan approved (`10-approval-record.md`, from `ask11.md`, K-1 to K-5 A, PO): ERD v1 revision 4 approved and G6 passed for its structures; `account_directory` view approved as a documented Constitution IV exception; the P-1 to P-3 routes, notice field and two error codes agreed; SD-07 field names accepted; S1-F02 tasks T097–T099 added. Verdict OPEN. |
| 2026-11-21 | S1-F03 task list generated (`specs/003-student-accounts/tasks.md`, 63 tasks, tests first). Entry gate T002 requires S1-F02 code including T097-T099. Next: `/speckit.analyze` (Constitution VII). Verdict unchanged: OPEN. |
| 2026-11-21 | S1-F03 analysis recorded (`specs/003-student-accounts/analysis.md`); findings fixed, and R-1 to R-3 decided by the PO (`11-approval-record.md`, from `ask12.md`): AC-S1-F02-013-01 reworded to include one's own profile history (meaning unchanged) with S1-F02 task T100; BR-AUTH-29 not applicable to AC-S1-F03-004-01 in Sprint 1; duplicate ACs kept. G5 complete for S1-F03. Verdict unchanged: OPEN. |
| 2026-11-21 | **S1-F03 implemented, with CI evidence.** Branch `feat/s1-f03-student-profiles`, PR #7 into `main`. Run https://github.com/phucuwu/DM-HUST/actions/runs/44921350860 on commit `030542b` (PR merge commit `f0f41ff`) succeeded: `verify` (with both strict traceability steps), `docker-unavailable`, `image-smoke`. Sources relocked first under PO review 211126 (`12-approval-record.md` L-1). Against that run's JUnit XML, `evidence --strict` reports every test linked to the S1-F03 ACs PASSED; all 51 `ready` S1-F03 ACs moved to `implemented` (`12-approval-record.md` L-2; T063). S1-F02 T097–T100 were done on this branch as prerequisites. Search p95 measured on the development machine only: 537 ms against 500 ms (NOT MET); read 44 ms and correction 191 ms against 200 ms. Verdict for S1-F03: implemented; the search target stays open. |
