# Specification analysis report: S3-F23

> **Superseded in part (2026-12-31, record S3-03, `backend/docs/reviews/sprint3/03-approval-record-s3.md`):** staging is the Heroku app `dm-hust`. Everything below about Render, Neon, GHCR, `render.yaml` and `staging-deploy.yml` is history. Current: `contracts/deployment-pipeline.md`, `contracts/deployment-configuration.md` and `deploy/staging/README.md`.

Date 2026-12-30. Artifacts: `spec.md` (rev. 2), `plan.md`, `tasks.md`, `research.md`, `data-model.md`, `contracts/`. Constitution 2.4.0.

## Pass 1 findings

| ID | Category | Severity | Location | Summary | Action |
| --- | --- | --- | --- | --- | --- |
| H1 | Inconsistency (ordering) | HIGH | tasks.md T006 (Phase 2) | Foundational provisioning depended on `render.yaml` (a US2 task) and on the first image push (a US1 task): Phase 2 could never finish before the stories it blocks. | **Fixed**: T006 now covers only image-independent accounts; `render.yaml` moved to Phase 2 (T007); new manual task T014 creates the Render service after the first push; tasks renumbered T001–T035. |
| H2 | Inconsistency | HIGH | spec FR-009, AC-004-01 vs research R10 | Spec said "every 10 minutes"; research proposes 5-minute monitor checks. | **Fixed**: spec now says "at least every 10 minutes". |
| H3 | Coverage gap (security) | HIGH | AC-001-04 / FR-004 | No task verified HTTPS redirect, certificate and `Secure` cookie on the deployed site. | **Fixed**: T015 records the `quickstart.md` §7 checks (names only, never cookie values). |
| H4 | Conflict | HIGH | FR-013 (Q-05) vs research R8 / render.yaml (Q-07) | "Same settings as `main`" contradicted the staging-only trusted proxy and registration limit. | **Fixed**: FR-013 lists the Q-07 settings and pool size as environment-specific exceptions (DRAFT). |
| M1 | Underspecification | MEDIUM | AC-003-01 vs data-model billing row | AC required every Sprint 2 flow while the data model allows skipping Finance when its routes are off. | **Fixed**: AC-003-01 covers flows whose routes are enabled; skipped flows are reported, never faked. |
| M2 | Coverage | MEDIUM | SC-001 (9 of 10 merges in 20 min) | No task aggregates release durations. | Open: measure from run history during T035; acceptable for a draft. |
| M3 | Traceability | MEDIUM | T010 `@Tag("AC-S3-F23-001-02")` on `ContainerImageIT` | The JUnit test proves only the image part of a deployed-smoke AC. | Open, tied to Q-12 (how CD evidence counts under §IX). |
| M4 | Process | MEDIUM | T010, T021 edit `.github/workflows/backend-ci.yml` | Shared CI changes; additive only, but need the lead (A) to agree. | Open: stated in the tasks; no gate removed. |
| L1 | Wording | LOW | tasks T013 | "Lint both new workflows" before the seed workflow exists. | **Fixed**. |
| L2 | Unverified fact | LOW | plan Storage | PostgreSQL version was "Neon default". | **Fixed**: pick 17, the tested major version. |

Constitution alignment: no violation. No AC is `ready`, no `approval_ref` invented (§IX); no new bootstrap path or default credential (§III); no locked source edited (I, AGENTS rule 5); no CI gate weakened (Trivy gate added, not removed).

## Pass 2 (after fixes)

| Metric | Value |
| --- | --- |
| Functional requirements | 13 (FR-001–FR-013) |
| Success criteria needing work | 6 |
| ACs | 19, all `draft` |
| Tasks | 35 |
| Requirements with ≥ 1 task | 13 / 13 (100%) |
| ACs with ≥ 1 task | 19 / 19 |
| CRITICAL / HIGH | 0 / 0 |
| MEDIUM open | 3 (M2, M3, M4) |
| Ambiguities open | 0 (drafts pending A are listed in the ask sheet, not ambiguities) |

Coverage: FR-001 T012 · FR-002 T008–T012 · FR-003 T012 · FR-004 T007, T015 · FR-005 T007, T012, T033 · FR-006 T016, T017 · FR-007 T016 · FR-008 T018–T024 · FR-009 T025, T027 · FR-010 T026, T027 · FR-011 T028, T029 · FR-012 T030, T031 · FR-013 T007.

Next: implementation waits for A's answers (`ask-s3-f23.md`); early technical tasks are marked in `tasks.md`.
