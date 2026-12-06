# S2-F12 analysis report, slice S1 (gate G5)

**Command:** `/speckit-analyze`, run 2026-12-06 by an AI agent for A, on branch `docs/s2-f12-spec` at `a6d3ae5`. **Inputs:** [spec.md](spec.md) revision 4, [plan.md](plan.md), [tasks.md](tasks.md), [contracts/student-eligibility.md](contracts/student-eligibility.md) r1, constitution 2.3.0, records 07 and 08 in `backend/docs/reviews/sprint2/`.

**Scope:** slice S1 (contract C-01; AC-S2-F12-009-02 and 009-03). The analysis is read-only. The fixes were made afterwards at A's request, in spec revision 5 and contract r1.1.

**This report is evidence for G5, not an approval.** Only a human reviewer closes a P0 or P1 finding (constitution §II).

## 1 Findings

| ID | Category | Severity | Location | Finding | Resolution |
| --- | --- | --- | --- | --- | --- |
| C1 | Constitution | CRITICAL | contract §3.5, third clarification; T016 | The contract told consumers to call `readLocked` per student in ascending account id order. That interleaves the tiers (`user_account`, `student`, `user_account`, …), which constitution §V 2.3.0 forbids ("never takes an earlier tier after a later one"). D's verbatim answer in 07 X-1 also ruled it out: "khóa theo tầng … không lặp readLocked một cách làm đảo thứ tự khóa". No task gave a tier-ordered way to lock several accounts | **Fixed.** Contract r1.1 adds `readAllLocked` and `AccountStatusQuery.lockAllForShare`. Every account row is locked in one `ORDER BY id FOR SHARE` statement, then every student row the same way. Section 3.5 now follows D's wording. Tasks T004, T006 to T009, T012 (scenario 13 proves the tier order), T014 to T016 and T022 follow. Additive under contract section 7 |
| H1 | Inconsistency | HIGH | `backend/docs/reviews/sprint2/04-design-gate.md` | Two branches each created this file, with different content: `docs/s2-f12-spec`, following record 08, and `chore/s2-lead-deliveries`, following record 07. Merging the branches gives an add/add conflict | **Fixed.** The register on `docs/s2-f12-spec` is the only one. It took the other copy's rows (S2-F13, S2-F15 to S2-F17, the platform `btree_gist` changeset), and `chore/s2-lead-deliveries` dropped its copy |
| M1 | Coverage gap | MEDIUM | T019; 08 AR-3 | G6 is NOT APPLICABLE to S1 only if the code PR shows no `db/changelog/**` file and `ddl-auto: validate` passes. No task checked the first condition | **Fixed.** T019 runs two `git diff --name-only` checks, for changesets and for JPA entities, and pastes the empty output into the PR |
| M2 | Inconsistency | MEDIUM | plan §4; T005, T008 | The plan listed `AccountReadRepository.findStatuses` and its adapter. The tasks reuse `findById` and `findAllById` and add `identity/domain/AccountState.java`, which the plan did not list | **Fixed.** The plan's file list now matches the tasks |
| M3 | Underspecification | MEDIUM | T009, T012, T013 | Branch `chore/s2-lead-deliveries` sets `lock_timeout=5000` for every connection, tests included. A test that holds a lock for 5 s or more fails with `55P03`. T012 (9) also allowed "a held `deactivate` through a test hook" | **Fixed.** A rule before T010: detect the waiter through `pg_stat_activity`, release at once, and treat a timeout as a failure. T012 (9) uses `deactivateOnce`'s own row-lock steps in a held transaction; no hook |
| M4 | Dependency | MEDIUM | T002, T020; AGENTS.md rule 6 | The registry must change in the PR that adds the code, but the checker accepts S2 IDs only once `chore/trace-s2-ids` is merged | **Fixed.** T002 gives the merge order. T020 also names the PO's source-lock condition (07 K-1), found while fixing M4 |
| L1 | Stale text | LOW | spec, basis note of AC-S2-F12-009-03 | Said the `student` tier must be added first (OPEN-13), though 07 O-1 resolved it | **Fixed** in revision 5. The AC statement is unchanged |
| L2 | Stale text | LOW | plan §10, "Catalog change" | Said "not delivered", though it is on `chore/s2-lead-deliveries`, except the `STUDENT_PROFILE_REVIEW` move left for S8. No effect on S1 | **Fixed** |
| L3 | Gate evidence | LOW | spec, G5 row | The analysis existed only in chat | **Fixed:** this file |

## 2 Coverage of slice S1

| Requirement | Tasks | Note |
| --- | --- | --- |
| AC-S2-F12-009-02, four facts | T004 to T008, T010, T011, T014 to T016 | — |
| AC-S2-F12-009-03, locked read | T006 to T009, T012, T013, T016 | Several students: `readAllLocked`, T012 (13) and (14) |
| FR-011, the C-01 part | T014 to T016 | — |
| Contract §3.4, failures | T008, T010, T011, T012 (14), T016 | — |
| Contract §3.5, several students | T012 (13), T016 | Was missing (C1) |
| Contract §6, `AccountStatusQuery` | T004 to T009 | — |
| G6 condition, 08 AR-3 | T019 | Was partial (M1) |
| Traceability | T020 | Conditional (M4) |

No task is unmapped. There are 22 tasks, and T001 is done.

## 3 Metrics

| Metric | At analysis | After the fixes |
| --- | --- | --- |
| S1 requirements with at least one task | 6 of 8 fully, 1 partly | 8 of 8 |
| Ambiguities | 1 (T012 "test hook") | 0 |
| Duplications | 0 | 0 |
| CRITICAL / HIGH / MEDIUM / LOW | 1 / 1 / 4 / 3 | 0 open |

## 4 Found while fixing, outside S1

- **The `btree_gist` changeset has no G6 verdict.** `platform/003-btree-gist-extension.xml` on `chore/s2-lead-deliveries` is a changeset, and constitution G6 requires a schema re-check before the first changeset of an area. The register now lists it as NOT RECORDED. That branch needs the architect's verdict, or the changeset moved to a later branch, before it merges.

## 5 Found during implementation

- **A1 (HIGH, inconsistency with an enforced rule).** T006 to T008 and T015 to T016 had `ReadAccountStatusHandler` and `ReadStudentEligibilityHandler` call share-lock methods on the write repositories. `ResourceNamingRulesTest` fails a `Read*Handler` that depends on a write repository (`backend/docs/architecture.md`: "Read handlers cannot depend on write repositories"), and this analysis did not check that rule. **Fixed** before any code: the share-lock reads moved to the read ports (`AccountReadRepository.statusForShare` and `statusesForShare`, with a new `AccountStatusRow`; `StudentProfileReadRepository.findForShare` and `findAllForShare`). A share lock changes no state. The contract interface and the handler names are unchanged; contract section 6, research, plan and tasks follow.

## 6 Slice S2 (run 2026-12-06, before the S2 code)

**Inputs:** spec revision 5 (AC-S2-F12-009-04), plan section 8, `tasks.md` phase 5 (T023 to T029), `contracts/dependency-contracts.md` (C-04, C-10), records 06 A-5 and 07 X-4.

| ID | Category | Severity | Finding | Resolution |
| --- | --- | --- | --- | --- |
| S2-1 | Underspecification | MEDIUM | The agreed C-04 text says "each known student account" but not which profile states count. A REJECTED profile may hold a Student ID that another student owns, because the S1 uniqueness constraint covers only PENDING and APPROVED | `tasks.md` phase 5 fixes the rule: known only for a Student with a PENDING or APPROVED profile. It is a producer-side reading of X-4, so T029 tells C and D in the PR |
| S2-2 | Coverage | LOW | C-10 is a javadoc change without an AC | T027; no test needed, the signature does not change |

**Coverage:** AC-S2-F12-009-04 → T023 to T026, T028. C-10 → T027. Contract record → T029.

**Constitution:** no schema change (G6 not applicable, checked by T028); `student.contract` stays independent of application and infrastructure; the handler is a `Read*Handler` with read ports only. No CRITICAL or HIGH finding.

## 7 Slice S3 (run 2026-12-06, before the S3 code)

**Inputs:** spec revision 5 (US-S2-F12-011, AC 011-01 to 011-06), research R-07, data model section 1, `tasks.md` phase 6 (T030 to T040), records 07 L-5 and 08 AR-5, AR-6.

| ID | Category | Severity | Finding | Resolution |
| --- | --- | --- | --- | --- |
| S3-1 | Constitution (fail closed) | HIGH | In PostgreSQL a failed statement aborts the whole transaction, so a limiter that catches the error and returns `Denied` would leave the caller's transaction unusable, and AC 011-05 asks for "no business side effect" with a clean denial | The limiter's statements run in a savepoint (NESTED); a failure rolls back to it and returns `Denied(UNAVAILABLE)`. T036 proves the caller's transaction still works |
| S3-2 | Inconsistency | MEDIUM | Research R-07 says "SHA-256 digests"; the lead (L-5) and the architect (08 AR-6) require HMAC-SHA-256 with a secret | HMAC-SHA-256 with `DMS_RATE_LIMIT_KEY` (T034) |
| S3-3 | Dependency | MEDIUM | Making the new secret required at startup would fail CI's image smoke test and needs the locked deployment notes changed, both lead-owned, while S3 has no consumer yet | Not required in S3: without it the limiter fails closed (`UNAVAILABLE`). S5 makes it required through the lead (tasks phase 6) |
| S3-4 | Underspecification | MEDIUM | L-5 leaves the per-address thresholds, the stage-to-counter mapping and the public response to the S3 and S5 contract reviews | S3 ships the mechanism only; policies belong to S5 consumers (T040 asks the lead) |
| S3-5 | Inconsistency | LOW | Branch `chore/s2-lead-deliveries` already uses changeset number `003` in `db/changelog/platform/` | The S3 changesets are `004` and `005`; Liquibase runs both orders safely because they are independent |

**Coverage:** 011-01 → T035, T036; 011-02 → T033, T036; 011-03 → T036; 011-04 → T035, T036; 011-05 → T035, T036; 011-06 → T034, T036, T037. The lead's test list (L-5) → T036. Documentation → T038 to T040.

**Constitution:** the two changesets follow G6 OPEN (08 AR-6), one change each, with rollback; the platform depends on no module (ArchUnit); no new dependency. No CRITICAL finding is left open.
