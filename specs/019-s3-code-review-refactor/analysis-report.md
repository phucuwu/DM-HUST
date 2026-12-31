# Specification Analysis Report: S3-F19

**Date** 2026-12-30 · **Artifacts** spec.md (revision 1), plan.md, tasks.md, research.md, data-model.md, contracts/review-log-format.md, quickstart.md · **Runs** 2 (`/speckit.analyze` checks only Spec Kit artifacts; it does not replace the Principle II design gate)

## Run 1 findings and fixes

| ID | Category | Severity | Location | Summary | Fix applied |
| --- | --- | --- | --- | --- | --- |
| C1 | Constitution (§IX) | HIGH | spec.md US-002, US-004, AC-001-01..06, 005-02 | 15 of 20 ACs are proved by CI results or review records, not by a JUnit test method; under the trace contract they can never become `implemented` | Added spec section "How each AC is verified"; clarification C-11 (draft) on how they close; plan G8 note; per-AC `notes` in registry.proposed-delta.json |
| C2 | Constitution (§VII, G2) | HIGH | plan.md Constitution Check | §VII requires a design-gate verdict before implementation; the plan declared G2 not applicable on its own authority | Clarification C-12 (draft): A confirms G2 is not applicable and the Sprint 3 approval record says so; plan row updated |
| I1 | Inconsistency | HIGH | spec.md AC-003-02, SC-004 vs code | First draft said "11 digest copies → 1"; the code has SHA-256 hashing in 16 Finance classes with different payload formats, stored as fingerprints | AC-003-02, B-7, SC-004 rewritten: shared primitive only, payloads unchanged, 15 → 1 (incremental `ReadingImportRequestIdentity` excluded); research R-05 |
| U1 | Underspecification | MEDIUM | spec.md AC-001-03 | AC assumes C-7 "yes"; a "no" answer would make it fail by design | Basis note: narrowed to production dependencies if C-7 is "no" |
| F1 | Inconsistency | MEDIUM | plan.md Scale/Scope | "24 ACs" while the spec has 20 | Corrected to 20 ACs in 5 stories |
| F2 | Inconsistency | LOW | research.md R-04 tally | Tally did not add up to 35 | Corrected: 25 / 4 / 5 / 1 |
| A1 | Ambiguity | LOW | quickstart.md §2 | OpenAPI export source not named | Names `backend/target/openapi.json` written by `OpenApiContentIT` |

## Run 2 (after fixes)

| ID | Category | Severity | Location | Summary | Recommendation |
| --- | --- | --- | --- | --- | --- |
| R1 | Dependency | MEDIUM | all | Record S3-01 is on PR #291, not on `main`; S3 IDs are rejected by the checker until it merges | T001 tracks it; no registry edit in this PR |
| R2 | Coverage | MEDIUM | tasks T009, T010 | Commenting on and reviewing other authors' PRs depends on C-2 and C-10 | Kept gated on A's answers |
| R3 | Scope | LOW | spec.md SC-003 | "35 PRs" is a snapshot; PRs may be closed or added | T008 re-lists before deciding |
| R4 | Ambiguity | LOW | research R-03 check 3 | "methods over 60 lines" is a review check without an AC target | Acceptable: findings only, no gate |
| R5 | Consistency | LOW | AC-001-01 "no test is skipped" | CI's main job excludes `ContainerImageIT`, which runs in its own job | Read "skipped" as JUnit SKIPPED; the image job is part of G-1 evidence |

No CRITICAL or HIGH finding remains. 0 constitution conflicts remain open beyond the draft clarifications that A must confirm.

## Coverage summary

| Requirement | Has task? | Task IDs |
| --- | --- | --- |
| FR-001 defect gate | yes | T028, T029, T030 |
| FR-002 coverage of every area | yes | T006 |
| FR-003 finding fields | yes | T007 |
| FR-004 PR decisions | yes | T008, T009, T010 |
| FR-005 behaviour preserved | yes | T013–T024 (each PR), quickstart §2 |
| FR-006 consolidation | yes | T013–T019 |
| FR-007 architecture log | yes | T011, T012 |
| FR-008 no weakening, baseline shrinks | yes | T024, T028 |
| SC-001 … SC-007 | yes | T029/T030, T006, T008, T014/T017/T019, T024, T027, T012 |

Every AC maps to at least one task (AC tags in tasks.md). Unmapped tasks: none (T001–T003, T031, T032 are setup and traceability hygiene).

## Metrics

- Requirements: 8 FR + 7 SC; ACs: 20 in 5 stories
- Tasks: 32
- Coverage: 100% of FR, SC and AC
- Ambiguities open: 2 (LOW); duplications: 0; critical issues: 0

## Next actions

- A answers `ask-s3-f19.md`; record the answers in the next Sprint 3 approval record; then apply registry.proposed-delta.json (T002).
- Phase 2–3 (review log, documentation only) may start before the answers under [S3-01].
