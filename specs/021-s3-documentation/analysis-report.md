# Specification analysis report: S3-F21

**Run 1** 2026-12-30 on spec revision 1, plan and tasks as first drafted. **Run 2** the same day after the fixes below. Analysis by an AI agent (`/speckit.analyze`); it checks Spec Kit artifacts only and is not a human review (constitution §VII).

## Run 1 findings

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| C1 | Constitution | HIGH | plan.md Constitution Check; spec D-02 | Deliverables in root `docs/` conflict with the constitution scope paragraph ("repository-root `docs/` holds traceability only", TRC-LAYOUT option B) | Kept as a recorded deviation pending the owner (Q-2); T003 gates every write under `docs/`; T004 now starts "After T003"; fallback `documentation/` stated. Not silently adopted |
| H1 | Inconsistency | HIGH | spec AC-003-03 vs tasks T001 | AC said every file under `backend/docs/` stays byte-identical, while T001 adds the decision record there | AC reworded: files that existed before stay identical; new records are new files only |
| H2 | Ambiguity (security) | HIGH | spec AC-002-02 | An anonymous unsafe request without a CSRF token can be refused for CSRF, not authentication, so "401" was not reliably testable | AC and T025 now require a valid CSRF token on the anonymous call |
| H3 | Ambiguity | HIGH | spec AC-001-02, plan D1.3, tasks T011 | "Every error status the operation can return" had no checkable rule | Rule written into the AC, plan and T011 (401 protected, 403 permission-gated, 400 input, 404 path variable, 409/429 when handler or filter returns them; others listed for the owner) |
| M1 | Underspecification | MEDIUM | spec AC-002-01 | "Asserts its success response" cannot be observed by the recorder | Reworded to "receives a 2xx or 3xx response" in a passing test |
| M2 | Inconsistency | MEDIUM | plan Technical Context | Screen counts (13/14) disagreed with the inventory (11/13) | Plan now cites the inventory numbers |
| M3 | Constitution (G8) | MEDIUM | spec D-14, tasks T047 | AC-003-03 is proved by the source-lock check and a PR diff, not a JUnit test, but D-14 named only the guide ACs as outside G8 | D-14 and T047 now name 003-03 as outside G8 |
| M4 | Scope | MEDIUM | spec Out of scope vs plan D1.2/T010/T012 | Spec excluded code changes while the plan adds documentation-only code to `src/main` | Spec now allows documentation-only metadata subject to P-02 |
| L1 | Underspecification | LOW | tasks T009 | Conformance ITs named without paths | Paths added |

## Run 2

No CRITICAL finding. One HIGH remains open by design:

| ID | Severity | Status |
| --- | --- | --- |
| C1 | HIGH | Open, waiting for the owner (Q-2). Mitigated: no task writes under `docs/` before T003, and the fallback layout is defined |

Remaining LOW observations, no action: SC-005 ("without outside help") relies on the walkthrough record's judgment; the baseline numbers will move while Sprint 2 is open (handled by T055 and FR-009).

## Coverage

| Requirement | Tasks |
| --- | --- |
| FR-001 | T007, T008, T010, T013, T016 |
| FR-002 | T011, T012 |
| FR-003 | T017–T033 |
| FR-004 | T044–T046 |
| FR-005 | T047 |
| FR-006 | T048–T050 |
| FR-007 | T034–T043 |
| FR-008 | T051–T054 |
| FR-009 | T004, T055 |

Every AC maps to at least one task (table at the end of `tasks.md`). Unmapped tasks: none (setup and polish tasks serve all stories).

## Metrics

- Functional requirements 9; success criteria 6; user stories 7; ACs 25 (all `draft`)
- Tasks 58
- Requirement coverage 100% (9 of 9)
- Ambiguities found 3 (fixed 3); duplications 0; critical issues 0; open HIGH 1 (owner decision)

## Next actions

1. A answers `ask-s3-f21.md`; record the answers (T001).
2. The owner decides the `docs/` layout (Q-2) before any deliverable is written.
3. The lead applies `registry.proposed-delta.json` after `chore/s3-kickoff` merges.
