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
| **S1-F02** Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning ([spec](../../../../specs/002-identity-session/spec.md), revision 2.1; [plan](../../../../specs/002-identity-session/plan.md)) | **BLOCKED** for the identity and session schema and the code that depends on it | FND-37 and FND-38 (P1) and ERD1 revisions 2.1 to 3 need human review (C6). SD-03 to SD-06 **approved** by the owner (DEC §2.6). Constitution 2.0.0 accepted by the owner; formal PR approval at the end. No AC is `ready` yet (G4). FND-44, FND-45 (§3.1). | Spec, plan, tasks |
| **S1-F03** Student accounts and profiles | **OPEN WITH CONDITIONS** for deactivation and reactivation; **BLOCKED** for profile-edit rules | US-S1-F03-001 (administrator creation) is superseded by self-registration and profile approval in S1-F02 (BQ-26, BQ-29). Missing texts BR-AUTH-147–149, 151–153, 162–174 (BQ-21). | Spec and plan |
| **S1-F04** Buildings, room types, rooms | **OPEN WITH CONDITIONS** | OQ-1 answered (BQ-18 A): a room in an Inactive building stays Inactive; ERD1 §11 fixed. FND-28 and FND-29 (P1) are addressed in text and need human review (C6). A-2 confirmed (BQ-22b). FND-27, 30 and 40 (P2) are addressed in text. | Spec and plan; schema and code once C6 is met |
| **S1-F05** Occupancy dashboard and read access | **OPEN WITH CONDITIONS** | Depends on the S1-F04 schema. FND-33 (P2): `room_assignment` exists in Sprint 1 only for reads (the constitution's Principle IV exception). FND-30 (P2) defines "reserved". | Spec and plan |

## 3 P0 and P1 register

No P0 finding has been raised. P1 findings:

| Finding | Area | Feature | State | Closes when |
| --- | --- | --- | --- | --- |
| FND-01, 02, 03 | Legacy room ERD D-04: capacity and rent on ROOM, no types, stateless assignment | S1-F04, S1-F05 | **Addressed.** The legacy PNGs are not a schema source (Principle II; DEC §4.6); ERD v1 replaces them. | The owner merges the constitution (condition C3) |
| FND-15 | Legacy ERD D-05: no type history or capacity version | S1-F04 | Addressed, as above | As above |
| FND-06 | Legacy ERD D-03: Google subject not unique | S1-F02 | Addressed by ERD v1 (`account_identity` partial unique index on `iss`, `sub`) | Human review of ERD v1 §4 (C6) |
| FND-28 | Capacity revision racing room creation | S1-F04 | Addressed in text (ERD v1 §11, re-check F1) | Human review (C6) |
| FND-29 | Building delete, deactivate and `floor_count` racing room creation; PR-RM-03 building check | S1-F04 | Addressed in text. OQ-1 answered (BQ-18 A); ERD1 revision 2.2 checks the building under its lock. | Human review (C6) |
| FND-37 | Session created for an account deactivated during sign-in | S1-F02 | Addressed in text (DEC §4.1, ERD v1 §11; re-check F4) | Human review (C6) |
| FND-38 | Optimistic `version` on session and token tables | S1-F02 | Addressed in text (re-check F5, N4) | Human review (C6) |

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
| C4 PR-AUTH-01 feature sequence; BR-AUTH-84 wording | **Open.** Blocks sign-in work. |
| C5 Decide the registry location | **Closed.** TRC-LAYOUT option B was chosen by the user on 2026-11-21. |
| C6 Human review of FND-28–43 | **Open.** Revision 2.1 of ERD v1 has not been re-checked independently either. |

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
