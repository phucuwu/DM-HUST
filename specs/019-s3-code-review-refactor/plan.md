# Implementation Plan: S3-F19 code review and behaviour-preserving refactoring

**Branch** `docs/s3-f19-code-review-refactor` | **Date** 2026-12-30 | **Spec** [spec.md](spec.md) revision 1 (all ACs `draft`) | **Owner** A ([S3-01])

**Input**: the spec, its review baseline (B-1 to B-12 on `main` `dd1c2590`) and draft clarifications C-1 to C-12, all pending A's confirmation.

## Summary

3.01 runs in four slices, each a small PR:

- **S0 Review log.** Write `review-log.md` and `architecture-update-log.md` from the baseline: coverage of every module, the 12 seeded findings (research R-07), the 35 PR decisions (R-04) and the drift entries. Documentation only.
- **S1 Backend refactors.** Fingerprint hashing helper, Finance identifier parser, business-zone constant plus ArchUnit rule, dead code, `RoomStatus` marker, defensive copies with ≥ 8 SpotBugs exclusions removed. One PR per refactor, each proven behaviour-preserving (AC-003-01).
- **S2 Guardrails and dependencies.** Class-size ratchet test; frontend development-dependency upgrade (`vitest`, `jsdom`); a CI proposal for the lead (not applied).
- **S3 Release-candidate gate.** Run the defect gate on the commit 3.05 deploys, fill the gate table, close or route every finding.

Design choices are in [research.md](research.md); record formats in [data-model.md](data-model.md) and [contracts/review-log-format.md](contracts/review-log-format.md); the run guide in [quickstart.md](quickstart.md).

## Technical Context

| Item | Value |
| --- | --- |
| **Language/Version** | Java 21, Spring Boot 4 (backend); TypeScript strict, React, Vite (frontend). Existing |
| **Primary Dependencies** | Existing only. Frontend development dependencies move to fixed major versions (`vitest` 5.x, `jsdom` 29.x) under C-7; no new backend dependency |
| **Storage** | none touched: no changeset, table, column or index |
| **Testing** | JUnit 5, ArchUnit (new zone rule), one new ratchet test, golden-value unit tests for fingerprints, existing MockMvc and Testcontainers suites; Vitest |
| **Target Platform** | unchanged container image |
| **Project Type** | web application (backend + frontend), maintenance item |
| **Performance Goals** | none of its own; must not regress (load targets belong to 3.04) |
| **Constraints** | zero behaviour change; no gate weakened; no edit under `backend/docs/`, `docs/traceability/registry.json` (this PR) or `tools/`; 2 story points, weeks 14–15 |
| **Scale/Scope** | 1,103 production Java files, 143 frontend source files; 35 open PRs; 20 ACs in 5 stories |

## Constitution Check

Pre-design and post-design results are the same.

| Principle or gate | Result |
| --- | --- |
| I Source provenance | PASS: ACs cite the WBS row, [S3-01], the constitution and AGENTS files by literal locator; no API, field or state invented |
| II Diagram skepticism | NOT APPLICABLE: no diagram-derived behaviour; refactors keep behaviour |
| III Security | PASS by design: no change to authentication or authorization; #238 (auth filter) is held for a security review before any merge (R-04) |
| IV Modular monolith | PASS: helpers stay inside their module (`finance.domain`, `finance.api`); a new ArchUnit rule is added; no rule relaxed |
| V Data integrity | PASS: no schema change; stored fingerprints stay byte-identical (golden tests, R-05) |
| VI HTTP and contracts | PASS: OpenAPI export must be byte-identical (AC-003-01); error envelope kept (AC-003-03) |
| VII Quality | PASS: every refactor runs the full suite; no test skipped; ArchUnit kept |
| VIII Scope control | PASS: behaviour changes routed to 3.02/3.04/3.05 or the owning feature (spec Routing) |
| IX Traceability | PASS with note: S3 IDs need the checker change of PR #291; proposed entries are in [registry.proposed-delta.json](registry.proposed-delta.json); no `approval_ref` invented; all ACs `draft` |
| X Frontend | PASS: frontend change limited to development dependencies and reviewed `t3/` PRs; no new endpoint or field |
| G1 Source inventory | PASS: WBS row and [S3-01] cited; no new BA source |
| G2 Design gate | NOT APPLICABLE (no new design, no diagram-derived behaviour), pending A's confirmation in C-12 and its statement in the Sprint 3 approval record |
| G3 Registry validates | PASS on `main`; this PR does not touch the registry |
| G4 Spec accepted | **BLOCKED**: pending A's answers (ask sheet) and a Sprint 3 approval record |
| G5 Plan, checklist, tasks, analyze | PASS once this set is committed |
| G6 Schema re-check | NOT APPLICABLE to 3.01 (no changeset); the five index PRs route to 3.04 for G6 |
| G7 Build and tests | NOT TESTED (no code yet); per refactor PR |
| G8 Strict trace evidence | NOT TESTED; needs PR #291 and the registry entries. Only 5 ACs have JUnit evidence; the other 15 close per C-11 |
| G9 Human review | required per PR; A reviews, owner merges (C-10) |

[S3-01] allows "purely technical parts that change no business behaviour" to proceed before the ask sheet is answered. S0 qualifies. S1 and S2 wait for C-2, C-4, C-6 and C-7 because they decide what is changed.

## Project Structure

### Documentation (this feature)

```text
specs/019-s3-code-review-refactor/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/review-log-format.md
├── checklists/requirements.md
├── tasks.md
├── analysis-report.md
├── registry.proposed-delta.json
├── review-log.md                  # S0 (created by T00x, not in this PR)
└── architecture-update-log.md     # S0 (created by T00x, not in this PR)
```

### Source code touched by later slices

```text
backend/src/main/java/vn/edu/hust/dmhust/
├── modules/finance/domain/          # new fingerprint helper (R-05)
├── modules/finance/api/             # new identifier helper; 11 controllers use it
├── modules/finance/**, modules/notification/domain/ReminderOccurrence.java   # zone constant
├── modules/identity/infrastructure/persistence/jpa/SystemBootstrapJpaRepository.java   # removed
├── modules/identity/api/response/MeResponse.java, …/AccountViewResult.java,
│   modules/student/domain/CorrectionRequestRules.java, platform/audit/AuditEntry.java, AuditQuery.java   # defensive copies
├── modules/housing/domain/RoomStatus.java   # marker
└── platform/time/BusinessCalendar.java      # zone constant exposed
backend/src/test/java/vn/edu/hust/dmhust/architecture/   # zone rule, ClassSizeRatchetTest
backend/src/test/resources/architecture/large-classes.txt
backend/spotbugs-exclude.xml                 # entries removed only
frontend/package.json, package-lock.json     # vitest, jsdom
```

**Structure Decision**: existing modular monolith and frontend; no new module or package outside those listed.

## Risks

| Risk | Mitigation |
| --- | --- |
| A fingerprint byte changes and replays look new | golden tests written and green on `main` before the helper is introduced |
| Error body of a Finance route changes | compare each controller's `invalid` first; keep outliers local; HTTP tests |
| `vitest` 5 changes test semantics | upgrade alone in one PR; no test assertion edited; CI green |
| `t3/` PRs conflict with S1 refactors (#237 touches evidence hashing) | merge or fold #237 before RF-03 work; note in the review log |
| Concurrent Sprint 2 PRs move the same Finance files (#285, #287) | do S1 Finance PRs after those land, or rebase; no refactor under an open feature PR |

## Complexity Tracking

No constitution violation to justify.

[S3-01]: ../../backend/docs/reviews/sprint3/01-approval-record-s3.md
