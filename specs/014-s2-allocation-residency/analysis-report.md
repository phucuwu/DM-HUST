# S2-F14 analysis report, P0 and slice S1 (gate G5)

**Command:** `/speckit-analyze`, run 2026-12-09 by an AI agent for D, on branch `docs/s2-f14-tasks` at `be7b7b4` (`origin/main` merged at `9e68fde`). **Inputs:** [spec.md](spec.md) revision 10, [plan.md](plan.md), [tasks.md](tasks.md) (41 tasks), [data-model.md](data-model.md), [contracts/](contracts/), [design-gate.md](design-gate.md), constitution 2.4.0, records [DEC5] and [DEC6], the source on this branch, and the open PRs #53, #59, #61 and #63.

**Scope:** P0 (`TransactionKeyLock`) and slice S1 (AC-S2-F14-004-01 to 004-03, 008-01, 008-02; 009-03 for the S1 writes). The analysis was read-only. The fixes were made afterwards, on 2026-12-10: at D's request for H2, M1 to M4 and L1 to L3, and after the relayed answer [DEC7] Q-R6-1 for H1. See [section 5](#5-resolution-2026-12-10).

**This report is evidence for G5, not an approval.** Only a human reviewer closes a P0 or P1 finding (constitution §II).

## 1 Findings

| ID | Category | Severity | Location | Finding | Proposed correction | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| H1 | Contract defect | HIGH | `contracts/accommodation-api.yaml` `RoomLabel`; `contracts/http-api.md` §3 and its example; `contracts/dependency-contracts.md` C-17 "Building id and name" | The frozen v1 `RoomLabel` has `buildingName` and `floor: integer`. The `building` table has no name column, only `code` (`changelog/housing/001-building.xml`), and `room.floor` is `varchar(20)`. The existing housing API exposes them as `buildingCode` and a string `floor` (`housing/api/response/RoomResponse`), and the frontend reads `buildingCode` (`frontend/src/api/types.ts:212`, read-only check). As written, S-1 and S-2 cannot be served: a field has no source, and a non-numeric floor cannot be an integer. Renaming a field or changing its type is not backward compatible (http-api.md §5) | Q-R6-1 to the lead and the frontend lead: correct v1 before anything ships to `{roomId, buildingId, buildingCode, floor: string, roomNumber}`. Nothing has shipped and the frontend does not use S-1 or S-2 yet ([DEC6] Q-FE-1). The tasks already gate T030 to T032 on it | Lead, frontend lead |
| H2 | Contract compliance | HIGH | T024 step 2; T008; T020 | http-api.md §2 fixes the order of checks: body validation (400) comes before lookup (404) and business rules (409). T024 validates the reason inside `CancellationRequest.submit`, after `findOwn` and the status check. A blank reason on another student's assignment would answer 404 instead of 400, and on an own CHECKED_IN assignment 409 instead of 400. T020 tests only 401 and 403 before 400 | T024: validate the reason (trim, nonblank, at most 1000 code points) before `AuditedOperations.run`, with the same static rule T008 tests. T020: add "foreign assignment with a blank reason → 400" and "own CHECKED_IN assignment with a blank reason → 400" | D |
| M1 | Architecture rule | MEDIUM | T029; plan §4 | T029 gives `ReadRoomAssignmentHandler.listOwn(PageQuery)`. `PageQuery` is in `platform.web`, and `ModuleLayersTest.applicationUsesContracts` forbids `..modules.*.application..` to depend on `..platform.web..`. `housing/application/room/ReadRoomHandler.rooms(…, Pageable)` takes a `Pageable`, and the controller calls `page.pageable()` | T029: `listOwn(Pageable)`; T031 passes `page.pageable()`. State that the sort keys `startDate` and `createdAt` map to `start_date` and `created_at` in the JDBC read | D |
| M2 | Architecture rule | MEDIUM | T015, T008, T010; plan §4 "application/AccommodationError" | `HousingError` lives in `housing/domain/`, not in `application/`. The domain class of T010 raises `CANCELLATION_REQUEST_STATE_CONFLICT`. If `AccommodationError` is in `application`, the domain depends on application, which `ModuleLayersTest.domainStaysInside` forbids | T015: create `main/…/modules/accommodation/domain/AccommodationError.java`. Fix the plan §4 line to match | D |
| M3 | Underspecification | MEDIUM | T023, T024, T017 (b) and (c) | A refused submit has no request id, but T023 gives one target type, `CANCELLATION_REQUEST`. The target of the REJECTED row is undefined. 2.08's audit scope check (`AccommodationAuditScope.inScope`) resolves building scope from the target, so the choice matters later | T023: SUCCESS rows target `CANCELLATION_REQUEST` and the request id. A REJECTED submit targets `ROOM_ASSIGNMENT` and the assignment id, and a REJECTED withdraw targets the request. T017 asserts both. Send the targets to A with Q-A-1 (T041) | D (A confirms) |
| M4 | Ambiguity | MEDIUM | AC 009-03 "A refused write … leaves only its REJECTED audit entry"; T017 (d), T024 step 3 | The tasks write REJECTED rows only for the three 409 refusals. 400, 401, 403 and 404 write none, as `ManageRoomTypeHandler` does. The AC does not say which refusals count. Writing a REJECTED row for a 404 on another student's record would put that record's id in the audit trail with the caller as actor | Keep the tasks' reading: a "refused write" is a business-rule refusal of an authorized, valid, existing target. Record it in the PR. Escalate to the PO only if a reviewer disagrees | D |
| L1 | Changelog rule | LOW | T011 | `db/changelog/README.md`: "One change per changeset." T011 puts the table, its CHECKs and the partial unique index in one changeset. Precedent `student/003-profile-correction-request.xml` does the same, and research R-15 allows inline constraints for a new table. The index is still a separate change | Put the partial unique index in its own changeset `accommodation-003-cancellation-request-pending-index`. G6 covered the index, so no new review is needed | D |
| L2 | Task format | LOW | T018 | T018 is marked `[P]`, but it edits `CancellationRequestIT`, the file of T017 | Remove `[P]` from T018 | D |
| L3 | Coverage | LOW | AC 008-01 "adds no physical occupancy before check-in"; T027 | No task asserts it. S1 writes no `room_assignment` row, and occupancy still reads the profile-gated synthetic adapter (research R-17), so the clause holds by construction in S1 | T027: assert that `upcoming` does not change `room_assignment` or any occupancy figure, or record "by construction in S1; proven with the occupancy switch (S7)" in the PR | D |
| L4 | Stale text | LOW | plan §2 Scope table, OPEN-04 and OPEN-02 rows; spec "Open items" Q5 | They still say "promised for 2026-12-06". On 2026-12-09 the deliveries are in open PRs #61 and #53. No effect on S1 | Refresh the status cells when those PRs merge | D |

No CRITICAL finding: no conflict with a constitution MUST was found.

- §V: lock order per-student key → request row; a real concurrent PostgreSQL test (T019).
- §VI: HTTP, OpenAPI and the order of checks, except H2.
- §VII and §VIII: tests come first, and nothing claims a skipped test as PASS.
- §IX: the registry depends on the lock (T038), and no AC is marked `implemented` without CI evidence.
- §II: G2 and G6 are recorded in [DEC5].

## 2 Coverage of P0 and S1

| Requirement | Tasks | Note |
| --- | --- | --- |
| C-14 `TransactionKeyLock` (TECHNICAL, [DEC5] L-15, [DEC6] Q-LD-3) | T003 to T006 | No AC; serves 004-01 (T019) and B's S3 ([DEC6] Q-B-1) |
| AC-S2-F14-004-01, one reasoned Pending request | T007, T008, T010 to T012, T017 (a, b, h), T019, T020, T024 to T026 | Order of checks: H2 |
| AC-S2-F14-004-02, own pre-arrival assignment only | T017 (c, d, g), T020, T021, T022, T024 | — |
| AC-S2-F14-004-03, withdraw | T007, T008, T017 (e, f), T020, T024 | — |
| AC-S2-F14-008-01, own list with labels, dates, requests, Inactive room | T009, T014, T027, T028, T029 to T031 | T030 and T031 gated by H1; L3 |
| AC-S2-F14-008-02, hide other students' records | T027, T028, T029 | — |
| AC-S2-F14-009-03, audit of the S1 writes | T017, T018, T023, T024 | Stays `in_progress` ([DEC6] Q-BA-3); M3, M4; T018 waits for PR #59 |
| HTTP v1 S-1 to S-4, OpenAPI | T020, T025, T026, T028, T030 to T034 | H1, H2 |
| Student-only access, pre-approval gate ([DEC6] Q-BA-1) | T016, T020, T028 | 009-01 stays `blocked`; its tests run without its tag |
| Architecture rules | T006, T035, checkpoints | M1, M2 |
| Traceability | T038, T039 | Gated by [DEC6] Q-BA-2, fallback Q-LD-6 |

Every task maps to a requirement, a contract item or a gate step; no task is unmapped. No task touches `frontend/`, another owner's module internals, `db.changelog-master.xml`, `source-lock.json`, the permission catalog or the constitution.

## 3 Metrics

| Metric | Value |
| --- | --- |
| Requirements in scope (6 ACs, C-14, HTTP v1 S-1 to S-4, access gate, architecture, traceability) | 11 |
| Requirements with at least one task | 11 (100 %) |
| Tasks | 41 (P0: 4; foundation: 10; US4: 10; US8: 5; cross-cutting: 10; gate: 2) |
| CRITICAL / HIGH / MEDIUM / LOW | 0 / 2 / 4 / 4 |
| Ambiguities | 1 (M4) |
| Duplications | 0 |

## 4 Gate verdict proposed for G5

- **P0: ready.** No finding touches T003 to T006. Code may start once the lead reviews this report.
- **S1 US4 (cancellation requests): ready after D applies H2, M1 to M3, L1 and L2 to `tasks.md`.** These are wording fixes within D's own tasks; no human decision is needed.
- **S1 US8 (own reads): BLOCKED by H1 (Q-R6-1)** for T030 to T032. T027 to T029 may proceed.
- **The S1 PR stays draft** until PR #59 is merged (T018), A confirms Q-A-1 (with M3's targets), and H1 is answered.

## 5 Resolution (2026-12-10)

| ID | Resolution |
| --- | --- |
| H1 | **Fixed** after [DEC7] Q-R6-1 "A" (relayed, no name): `RoomLabel` is `{roomId, buildingId, buildingCode, floor: string, roomNumber}` in the YAML, http-api.md (row in section 6) and C-17. T032 is done; T030 and T031 are no longer gated. The S1 PR names the frontend lead as reviewer of the corrected v1 |
| H2 | **Fixed:** the static rule `CancellationRequest.validReason` (T008, T010) runs in T024 before any lookup; T017 (i) and T020 test 400 before 404 and before 409 |
| M1 | **Fixed:** T029 takes `Pageable`, maps the sort keys to columns; T031 passes `page.pageable()` |
| M2 | **Fixed:** T015 places `AccommodationError` in `domain`; plan §4 moved it there |
| M3 | **Fixed:** T023 defines the targets (REJECTED submit → `ROOM_ASSIGNMENT`); T017 (b), (c), (f) assert them; they go to A with Q-A-1 (T041) |
| M4 | **Recorded:** the reading of "refused write" is written in T017 and goes into the PR. Escalate to the PO only if a reviewer disagrees |
| L1 | **Fixed:** T011 now creates two changesets, `002` (table) and `003` (partial unique index) |
| L2 | **Fixed:** `[P]` removed from T018 |
| L3 | **Fixed:** T027 asserts that the reads change nothing; the occupancy proof stays with S7 |
| L4 | **Fixed** after merging `main` on 2026-12-10. PR #69 re-applied #61: the operations, changelog order, `btree_gist` and timeout policy are on `main`, and plan, spec, tasks, http-api.md and the design gate say so. PR #68 reverted #53, so A's `AccommodationScope` (OPEN-02) is not on `main`; S2 and the staff slices still wait for it, and S1 does not use it |

Proposed G5 verdict after the fixes: **P0 and S1 ready for the lead's review.** The S1 PR stays draft until PR #59 is merged (T018) and A confirms Q-A-1.


## 6 S3 analysis (2026-12-21, for G5)

Read-only cross-check of spec revision 12, plan, data-model, the S3 schema draft (PR #121), http-api.md (S3 shapes), dependency-contracts.md and tasks.md Phase 8. Checked against `main` at `82cfd3d1`. `trace.py validate --strict` passes. **Update (2026-12-28):** S3-H1 is resolved by PRs #194 and #195, and T065 ran on them (PR #202); the row is kept as found. Nothing here is decided by the analysis: every fix is a proposal for its owner.

| ID | Severity | Finding | Affected | Proposed fix | Owner |
| --- | --- | --- | --- | --- | --- |
| S3-H1 | HIGH | B's `AllocationQueue` and `AllocationClaim` are interfaces only on `main` (PR #123). Plan §8 says a slice merges only when its producers are real, and r2 §7 rows 1 to 7 and 9 need B's code | 001-01 to 001-05, 001-09, 001-10, 001-12; T065 | Build T062 to T067 on test-scope doubles; keep T065 NOT RUN, and keep the PR in draft until B merges | B |
| S3-H2 | HIGH | 001-06 and 001-07 are `blocked` on draft BRs (Q9-BA-1). An allocation cannot ship without its room and capacity checks, so S3 cannot claim the other ten ACs as complete without them | 001-06, 001-07; the S3 merge | Ask the BA to answer Q9-BA-1 before the S3 PR leaves draft; T075 links the two ACs only after that | BA |
| S3-M1 | MEDIUM | `housing.contract.RoomCapacityLock` (C-06) is not on `main`. D writes it in housing ([DEC5] L-17), so the lead must review housing code inside an accommodation slice | T056, T057 | Keep C-06 in the same PR, but in its own commits, and name the lead as reviewer of those files | D, lead |
| S3-M2 | MEDIUM | The T-1 and T-2 shapes are PROPOSED, not frozen; [DEC10] holds only D's default on Q11-FE-0 to 3 | T070, T072 | T051 waits for the frontend lead's answer | Frontend lead |
| S3-M3 | MEDIUM | G6 for S3 is not given: [DEC10] Q10-AR-1 is D's default, pending the architect | T052 to T055 | T051 waits for the architect's answer | Architect |
| S3-M4 | MEDIUM | The order of skip reasons when several apply is D's proposal; neither the spec nor BA-12 (`02-approval-record-s2-f14.md`) orders them | 001-02; T059 | Keep the order of http-api.md, and state it in the PR for the BA. Escalate only if a reviewer disagrees | D |
| S3-L1 | LOW | The `AuditContext` of a staff allocation (actor role `ACCOMMODATION_STAFF`, effective at recording) is not yet confirmed by A; Q11-A-1 covers only S1's values | 009-03 for allocation writes; T068 | Ask A in the S3 PR, together with Q11-A-1 | A |
| S3-L2 | LOW | In S3, CHECKED_IN rows can only be legacy rows, since check-in ships with S4. The overstay rule (007-03) belongs to S6 | 001-11 | T062 (h) uses fixture rows; no overstay test in S3 | — |
| S3-L3 | LOW | AC 001-11 is `in_progress` since T050, and T055 changes its query | 001-11 | Rerun `AssignmentOverlapProbeIT` in T055, and keep the registry at `in_progress` until T075 | D |

**Coverage.** Every S3 AC has at least one test task: 001-01 to 001-12 (T053, T058, T059, T062 to T067), 009-01 and 009-02 (T071). No task touches `frontend/`, another module's internals or `source-lock.json`. No orphan task: T052 to T057 and T061 serve the schema and contract needs of the ACs above.

**Proposed G5 verdict:** the S3 tasks are ready for the lead's review. Code waits for T051. The S3 PR stays draft until S3-H1 and S3-H2 are resolved.

## 7 S5 analysis (2026-12-30, for G5)

Read-only cross-check of the S5 ACs, plan, data-model, http-api.md and tasks.md Phase 14 against the code on `main` at `4d01dd21`. Every fix is a proposal for its owner.

| ID | Severity | Finding | Affected | Proposed fix | Owner |
| --- | --- | --- | --- | --- | --- |
| S5-H1 | HIGH | `FinancialReadinessQuery` is an interface without an implementation | 006-02 to 006-05, 006-07; T139 | Build on a test-scope double; the jobs stay off and the PR stays draft until C delivers | C |
| S5-H2 | HIGH | A month with only a held place needs `NO_CHARGE` ([DEC16] R-2). If billing never prepares it, the clearance stays PENDING for good | 006-03 | Q17-C-2 | C |
| S5-M1 | MEDIUM | `clearance.finance_reference_id` is a uuid and C's reference is a time and a revision. The reference time that 006-05 shows has no column | 006-05 | New columns in `accommodation-018` (S5-D1) | Architect |
| S5-M2 | MEDIUM | Debt is per student, so the invoices of a later stay raise items on an earlier FINAL clearance | 006-07 | Q17-BA-1 | BA |
| S5-M3 | MEDIUM | With the feed alone, a clearance whose finance results were complete before the checkout is never evaluated | 006-03 | The sweep of S5-D4 | D |
| S5-M4 | MEDIUM | The five ACs have no PO acceptance; T-17 to T-19 have no agreed DTO | all | Q17-PO-1, Q17-FE-1 | PO, frontend lead |
| S5-L1 | LOW | The plan adds a scheduler that already exists | T131 | Reuse it (S5-D3) | D |

**Coverage.** 006-02 and 006-03: T127 to T129, T139. 006-04: T130 to T132. 006-05: T134, T135. 006-07: T130, T134. 006-08: T127, T134, T135. 009-01 and 009-02: T133, T134. 009-03: T128, T136. No task touches `frontend/`, a finance file or `source-lock.json`.

**Proposed G5 verdict:** ready for the lead's review. Code may start on the double in a draft PR; the merge waits for T123.

[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
[DEC7]: ../../backend/docs/reviews/sprint2/16-approval-record-s2-f14.md
[DEC9]: ../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
[DEC10]: ../../backend/docs/reviews/sprint2/20-approval-record-s2-f14.md
[DEC16]: ../../backend/docs/reviews/sprint2/28-approval-record-s2-f14.md
