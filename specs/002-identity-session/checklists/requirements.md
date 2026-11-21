# Specification Quality Checklist: S1-F02 Registration, password sign-in, profile approval, DMS sessions and minimum administrator provisioning

**Purpose**: Validate specification completeness and quality before proceeding to planning

**Created**: 2026-11-21

**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] No implementation details (languages, frameworks, APIs). *Justified exception, see Notes.*
- [x] Focused on user value and business needs
- [x] Written for non-technical stakeholders. *Partial exception, see Notes.*
- [x] All mandatory sections completed

## Requirement Completeness

- [x] No [NEEDS CLARIFICATION] markers remain. *Open decisions are registered as `blocked` ACs instead, see Notes.*
- [x] Requirements are testable and unambiguous
- [x] Success criteria are measurable
- [x] Success criteria are technology-agnostic (no implementation details)
- [x] All acceptance scenarios are defined
- [x] Edge cases are identified
- [x] Scope is clearly bounded
- [x] Dependencies and assumptions identified

## Feature Readiness

- [x] All functional requirements have clear acceptance criteria
- [x] User scenarios cover primary flows
- [x] Feature meets measurable outcomes defined in Success Criteria
- [x] No implementation details leak into specification. *Same justified exception.*

## Validation run (2026-11-21, iteration 1)

| Item | Result | Evidence |
| --- | --- | --- |
| Mandatory sections | Pass | User Scenarios, Requirements, Success Criteria and Assumptions are present. Source and design gate, ERD challenge, security decisions, route proposals, Non-goals, Dependencies, Owner decisions, Open items and Traceability are added. |
| Clarification markers | Pass | None. The three most important unknowns (BR-AUTH-84 wording, the SD-01 to SD-06 security decisions, Sprint 1 admin recovery) are already with the BA or owner. They are recorded as `blocked` ACs with `blocked_by`, which is stricter than an inline marker. |
| Testable requirements | Pass | FR-001 to FR-018 each cite their ACs. Every AC has an observable result: a status code, a session count, an audit row, or an unchanged account. Race ACs state the interleaving or the repetition count. |
| Brief's mandatory negative cases | Pass | Unknown account (002-02); Inactive account (002-03); wrong issuer (002-11), audience (002-12), signature (002-13), state/nonce/PKCE (002-14, blocked); cancellation (002-15); outage (002-09); wrong `sub` with the same email (002-16); unauthorized role (005-01, 005-03, 005-04, 005-06); current-session-only logout (003-04, 003-09); all-session revoke on role change (007-05, deferred: no Sprint 1 role change exists, guarded by 004-03); 30-minute inactivity with an injectable clock (003-01, 003-02); concurrent last-administrator change (008-02); no password endpoints (002-10); audit without token leaks (009-02); duplicate email in different case (006-04); cross-role grants (006-01); own versus other user's data (005-02). |
| Stateless-JWT logout | Pass | Rejected explicitly. AC-S1-F02-003-09 requires the next request after logout to fail before the credential expires. |
| Measurable success criteria | Pass | SC-001 to SC-007 use counts, 100% targets, repetitions and time. |
| Technology-agnostic success criteria | Pass | The SCs name outcomes (sessions created, requests accepted, leaked values), not tools. |
| Scope bounded | Pass | Non-goals and US-S1-F02-007 (tag SPRINT-2-CANDIDATE) exclude Staff provisioning, role management, bulk import, import history, 90-day retention and the wrong-binding correction. |
| Traceability | Pass | `trace.py --source-prefix backend/docs/ validate` PASSED. Strict mode reports no S1-F02 error; only other features' missing specs and the intentionally absent source lock remain. `matrix --check`: Matrix matches registry. Every new `source_refs` locator was asserted to be a literal substring of its file before writing. |

## Notes

- **Implementation-detail exception.** The feature is a security boundary, and the owner-confirmed decision names the protocol (Google OpenID Connect) and the credential type (DMS-issued JWT). Testable security ACs must therefore name issuer, audience, signature, `state`, `nonce`, PKCE and (`iss`, `sub`). No library, framework class or token algorithm is chosen. Mechanism choices stay in SD-01 to SD-06 as BLOCKED decisions, and route paths are marked PROPOSAL.
- **Audience exception.** The user stories and SCs are written for students, staff and administrators. The source-and-gate section, the ERD challenge and the security decisions are for the architect, BA and security reviewer, because the brief requires them in the spec.
- **Revision 2 (2026-11-21, after BA round 6).** The owner replaced Google-only sign-in with email and password (BQ-25). The spec was rewritten: new stories US-S1-F02-010 to 014; Google ACs `deferred` to Sprint 2; eight ACs `superseded` with `superseded_by`. All IDs are kept. The checklist items above were re-run against revision 2 and still pass. The implementation-detail exception now covers password policy numbers, lockout timing and hashing, which the BA decided explicitly (BQ-27).
- **Revision 2.1 (BA round 7).** BQ-31 to BQ-35 answered; AC-S1-F02-010-06 to 010-08 and 001-07 unblocked and rewritten; 010-10 (deferred) and 010-11 added; 007-03 superseded (import dropped).
- **Round 8 (owner approved SD-03 to SD-06).** AC-S1-F02-003-07, 003-08 and 005-07 unblocked; 003-05 now blocked only by FND-38 (C6).
- **Not ready.** Of 105 ACs, 70 are `draft`, 3 `blocked`, 23 `deferred` and 9 `superseded`. Owner decisions D-1, D-4 and D-12 block `ready`.
- `/speckit-plan` may proceed (gate: spec and plan allowed). No schema or sign-in code may be written until FND-37 and FND-38 pass human review and SD-01 to SD-06 are approved.
