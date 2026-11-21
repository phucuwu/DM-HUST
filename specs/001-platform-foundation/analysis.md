# Specification analysis: S1-F01

**Command**: `/speckit.analyze`, run 2026-11-21 on spec.md (41 ACs `ready`), plan.md and tasks.md (63 tasks at the time), with research.md, data-model.md, the contracts and constitution 2.0.1.

**Purpose**: evidence for constitution gate G5 and for task T001. The analysis was read-only. The remediation was applied afterwards at the user's request.

**Analyst**: AI agent. This is not a human review.

## Findings and resolution

| ID | Category | Severity | Finding | Resolution |
| --- | --- | --- | --- | --- |
| C1 | Coverage / Constitution IX | HIGH | AC-S1-F01-009-01 (clean setup, repeatable) had no automated test, so it could never become `implemented` | **Fixed**: task T025 `CleanSetupIT` boots from the variables of `.env.example` twice |
| C2 | Coverage / Constitution IX | HIGH | AC-S1-F01-010-01 (non-root image) was proven only by a CI job; JUnit only checked the workflow file | **Fixed**: task T057 `ContainerImageIT` builds and runs the Dockerfile with Testcontainers |
| C3 | Evidence | MEDIUM | AC-S1-F01-001-04 (a failing test fails CI) and 001-05 (Docker unavailable fails the build) can only be shown by a CI run; JUnit checks the workflow configuration | **Decided** 2026-11-21: proposal below approved (`backend/docs/reviews/sprint1/06-approval-record.md` Q5). |
| I1 | Wrong reference | MEDIUM | T020 named T029 as the creator of `RepositoryHygieneTest` | **Fixed** (now T021, pointing to T023 after renumbering) |
| I2 | Inconsistency | MEDIUM | The data model claimed every `audit_event` length came from A-5 | **Fixed**: `event_type` 100, `target_type` 50 and `target_id` 100 are labelled `[ENG]`; **to confirm** (below) |
| U1 | Coverage | MEDIUM | The "migration fails halfway" edge case had no test | **Fixed**: a case added to `MigrationIT` (T019) |
| U2 | Test design | MEDIUM | `HealthProbeIT` would pause the shared database container and disturb other tests | **Fixed**: the test uses its own container (T029) |
| U3 | Dependency | MEDIUM | The P1 leak test depended on a P2 fixture task | **Fixed**: the shared fixtures moved to Phase 2 (T012) |
| D1 | Constitution VII | MEDIUM | No saved analysis report for G5 | **Fixed**: this file |
| I3 | Wording | LOW | AC-S1-F01-003-07 still mentions the open list OI-1, now resolved | Open (no effect: T038 asserts that no field is PROVISIONAL) |
| I4 | Weak test | LOW | The leak test used a sentinel for a variable S1-F01 never reads | **Fixed** together with U3: sentinels for `DB_USERNAME` and `DB_PASSWORD` |
| U4 | Weak test | LOW | "Zero tests fails the build" is proven by configuration only | Open (optional: a CI step running a non-existent test name, expecting failure) |
| P1 | Measurement | LOW | The CI duration target (under 15 minutes) is not recorded | Open (record it in T060) |

Task numbers above are those after the remediation (65 tasks).

## Proposal for C3 (approved 2026-11-21, `06-approval-record.md` Q5)

AC-S1-F01-001-04 and 001-05 count as `implemented` when **both** of these exist:

1. the JUnit test `CiWorkflowTest` passed, proving the workflow is configured to fail;
2. a `delivery_links` entry records the URL of a real CI run that shows the failure:
   - for 001-04, the throwaway pull request of T018;
   - for 001-05, the `docker-unavailable` job.

The traceability contract foresees `delivery_links` for CI workflows. A reviewer must accept that this pair replaces a behavioral JUnit test for these two ACs only.

## To confirm

- The `[ENG]` lengths for `audit_event`: `event_type` varchar(100), `target_type` varchar(50), `target_id` varchar(100) (data-model.md).

## Coverage at the time of the analysis

- FR-001 to FR-014 and SC-001 to SC-007 all had at least one task.
- AC-S1-F01-009-01 and 010-01 lacked a behavioral automated test (C1, C2, now fixed).
- No unmapped task; 0 CRITICAL findings.
