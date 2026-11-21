# Specification analysis: S1-F02

**Command**: `/speckit.analyze`, run 2026-11-21 on spec.md (revision 2.1), plan.md and tasks.md (93 tasks at the time), with research.md, data-model.md, the contract and constitution 2.0.0.

**Purpose**: evidence for constitution gate G5 ("Plan, checklist, tasks, analyze report"). The analysis itself was read-only. The remediation was applied afterwards at the user's request, in commits `e089c8c` (CRITICAL and HIGH) and the commit that adds this file (MEDIUM and LOW).

**Analyst**: AI agent. This is not a human review and does not satisfy G9 or C6.

## Findings and resolution

| ID | Category | Severity | Finding | Resolution |
| --- | --- | --- | --- | --- |
| D1 | Constitution | CRITICAL | Principle III said staff accounts come "only" from an administrator or the seed; the bootstrap (PR-AUTH-07) also creates one | **Fixed** in constitution 2.0.1 (draft; owner approval in the PR) |
| D2 | Constitution | CRITICAL | Principle VI existence-hiding conflicted with AR-7 (duplicate email at registration) and Student-ID conflicts | **Fixed** in constitution 2.0.1: the two exceptions are named; sign-in still hides existence |
| D3 | Constitution | CRITICAL | No concurrency tests for three locked paths: password change, administrator reset, profile submission | **Fixed**: tasks T059, T067, T068 |
| I1 | Inconsistency | HIGH | The refresh changeset was conditional, but the entity, cookie and tests were not, so startup could fail | **Fixed**: refresh is mandatory, because a 10-minute access JWT without refresh breaks BR-AUTH-16 |
| A1 | Ambiguity | HIGH | The lockout concurrency test asserted an exact count that depends on interleaving | **Fixed**: rule defined in research B4; tests assert the lock and the refusal, not the count |
| I2 | Inconsistency | MEDIUM | AC-S1-F02-013-01 omitted `GET /api/me` and the CSRF token from the pre-approval allowlist | **Fixed** in the AC text |
| I3 | Inconsistency | MEDIUM | `DMS_BOOTSTRAP_ADMIN_FULL_NAME` was required by the tasks but absent from the spec | **Fixed** in AC-S1-F02-001-07; listed for confirmation at AC approval |
| U1 | Underspecification | MEDIUM | Administrator resetting their own password was undecided | **Fixed**: refused with 403 (AC-S1-F02-012-05, T066, T070, contract) |
| U2 | Underspecification | MEDIUM | Several ACs embed team proposals that the BA never confirmed | **Fixed**: spec §"Items to confirm when approving the ACs (D-1)" lists them |
| D4 | Constitution | MEDIUM | 403 `ACCOUNT_NOT_ELIGIBLE` before authentication was not recorded as a deviation | **Fixed**: added to plan Complexity Tracking (approved under SD-06) |
| D5 | Constitution | MEDIUM | No analysis report was linked for G5 | **Fixed**: this file |
| C1 | Coverage | MEDIUM | SC-001 (register to submitted profile in under 3 minutes) had no task | **Fixed**: timed in quickstart and task T095 |
| T1 | Tooling | MEDIUM | `.specify/feature.json` pointed at S1-F01, so the prerequisite script failed | **Fixed** locally (the file is untracked): now `specs/002-identity-session` |
| I4 | Terminology | LOW | "PROVISIONAL until SD-03", "not approved" and "2.0.0 draft" remained after the approvals | **Fixed** in spec, plan and data-model |
| I5 | Inconsistency | LOW | `phone` length only in the contract | **Fixed**: varchar(20); faculty and program varchar(200) (A-5) in data-model and T018 |
| I6 | Organization | LOW | AC-S1-F02-002-18 (Sprint 1) sits in the deferred Google story | **Kept**, IDs being immutable; a note was added to the AC |
| I7 | Inconsistency | LOW | D-12 was listed as blocking, but no Sprint 1 S1-F02 AC cites a disputed BR | **Fixed** in spec D-12 and plan G4 |
| P1 | Coverage | LOW | The 200 ms goal for the other endpoints was not measured | **Fixed**: T091 also measures `GET /api/me` and profile submission |
| A2 | Duplication | LOW | AC-S1-F02-006-04 and 010-02 both test case-insensitive email, on different paths | **Kept** (intentional) |

## Coverage at the time of the analysis

- Functional requirements in scope: FR-001 to FR-019, all with tasks. FR-020 lists deferred work and has no tasks by design.
- Buildable success criteria: SC-002 to SC-008 had tasks; SC-001 had none (C1, now fixed).
- All 73 active ACs (70 `draft`, 3 `blocked`) had at least one task.

## Still open after remediation

- Owner approval of constitution 2.0.0 and 2.0.1 in the PR.
- C6 human review of FND-37, FND-38 and ERD1 revisions 2.1 to 3 (gates G2 and G6).
- Per-AC approval with `approval_ref`, including the items in the spec's D-1 list (gate G4).
- S1-F01 implementation (entry task T003).
