# S2-F13 analysis report, slices S0 to S2 (gate G5)

**Command:** `/speckit-analyze`, run 2026-12-07 by an AI agent for B on the local branch `docs/s2-f13-tasks` (based on `docs/s2-f13-r2` at `9f53d0d`). **Inputs:** [spec.md](spec.md) revision 2, [plan.md](plan.md), [tasks.md](tasks.md), [data-model.md](data-model.md), contract r2, constitution 2.3.0 and `origin/main` at `4a72fb3`.

**Scope:** slices S0 to S2. The analysis is read-only. M1 to M4 were fixed afterwards at B's request on 2026-12-07; the other findings are open.

**This report is evidence for G5, not an approval.** Only a human reviewer closes a P0 or P1 finding (constitution §II).

## 1 Findings

| ID | Category | Severity | Location | Finding | Proposed resolution |
| --- | --- | --- | --- | --- | --- |
| C1 | Gate | CRITICAL | spec "Approval checklist" Q1; `04-design-gate.md` S2-F13 row | No AC in scope is accepted by the PO, and G2 and G6 are NOT RECORDED. Constitution §II and the gate register forbid schema and code until then | **Partly fixed** 2026-12-07: G2 and G6 OPEN (`backend/docs/reviews/sprint2/14-approval-record-s2-f13.md`). Q1 is still open, so T001 still stops the work |
| H1 | Dependency | HIGH | T001; plan S0 | S1 needs `ACCOMMODATION_INTAKE_MANAGE`, and S0 needs the L-10 changelog order. Both are only on `chore/s2-lead-deliveries`, which is not merged. Its `btree_gist` changeset also has no G6 verdict yet (S2-F12 analysis §4) | Wait for the merge. Without the catalog, S1 cannot authorize; a local enum value would be a cross-owner edit |
| H2 | Underspecification | HIGH | plan "Transactions and locks", row "Decide appeal"; AC-S2-F13-008-04, 008-05; 005-02 | An upheld appeal creates an APPROVED review, but the lock table takes no `readLocked` and checks no STUDYING. AC-S2-F13-005-02 requires STUDYING "at review", and data-model says an appeal decision is a review row. The sources do not say whether an upheld appeal must check STUDYING | **Resolved 2026-12-08:** F13-BA-06 "A, bác kháng nghị": an upheld appeal requires STUDYING; otherwise staff dismisses the appeal. New AC-S2-F13-008-07 (`draft`, waits for PO Q8). The S4 lock table adds `readLocked` to "Decide appeal" |
| M1 | Stale text | MEDIUM | spec "Gate status" G1 and Q6; plan Constitution Check IX and G1 | The spec says G1 is BLOCKED and the registry delta cannot be applied. Sprint 2 sources are locked (#43), and `trace.py` accepts S2 IDs on `main` (#45). The plan says the same about IX | **Fixed** 2026-12-07: spec G1, G3, G5, Q6, OPEN-10; plan IX |
| M2 | Stale text | MEDIUM | spec C-01 and OPEN-01; plan "Critical path"; design-review DR-01; contract r2 CQ-6 | They say C-01 is proposed and waits for review. It is agreed (`07-approval-record-s2-f12.md` X-1, answered as Developer B) and its code is on `main` (#47). B's X-1 and X-2 answers are not yet in [approval-record.md](approval-record.md) | **Fixed** 2026-12-07: answers copied into [approval-record.md](approval-record.md); spec C-01, C-02, OPEN-01, OPEN-02, OPEN-07; plan critical path; CQ-6 resolved. DR-01 and DR-02 closure asked of the architect (AR-7) |
| M3 | Stale text | MEDIUM | contract r2 §1 and §5; plan "Transactions and locks"; CQ-2 | They say the owner of the per-student lock helper is open (L-1). The lead accepted D's `platform.persistence.lock.TransactionKeyLock.lock(namespace, key)` as C-14 (`05-approval-record-s2-f14.md` L-15) | **Fixed** 2026-12-07: contract r2 §1, §5, CQ-2; plan; spec OPEN-04 |
| M4 | Inconsistency | MEDIUM | plan Constitution Check II | It says the lead reviews G2. The register gives G2 and G6 to the architect | **Fixed** 2026-12-07 |
| M5 | Design question | MEDIUM | data-model `accommodation_application.student_account_id` | It is a foreign key into A's `student` table. `accommodation/001-room-assignment.xml` already does the same, but no rule says whether a database foreign key across modules is allowed | **Resolved:** keep the foreign key (14 AR-3) |
| M6 | Design question | MEDIUM | data-model indexes; research R-04 | The second guard (exclusion constraint on active applications' date ranges) is "proposed for the architect" with no decision | **Resolved:** add it (14 AR-4); waits for the `btree_gist` changeset's G6 |
| L1 | Stale text | LOW | data-model `application_review.evidence_refs`; "Appeal files" | Both wait for OPEN-02 and OPEN-07. C-02 and appeal-file storage are agreed (07 X-2), and C-02 is on `feat/s2-f12-evidence`, not on `main` | Update in the S4 revision once C-02 merges. No effect on S0 to S2 |
| L2 | Underspecification | LOW | http-api `GET /api/me/intakes`; AC-S2-F13-001-04 | `PublishedIntakePage` has no field list. The AC requires a notice that applying does not guarantee accommodation | Add the DTO fields before T016; freeze them with the frontend lead (constitution §VI) |
| L3 | Coverage note | LOW | tasks T012 | State transitions have unit tests in S2, but their ACs (004-02, 004-04, 005-01) need handler tests in S3 and S4 | Intended; recorded in tasks.md scope |
| L4 | Audit design | LOW | 009-03; contract r2 §3 | The claim runs inside D's transaction, while `AuditedOperations` refuses to run inside one. Claim audit must use `AuditRecorder` in D's transaction | Note for the S5 tasks |

## 2 Coverage of slices S0 to S2

| Requirement | Tasks | Note |
| --- | --- | --- |
| AC-S2-F13-001-01, complete intake | T014, T016, T020, T022 | — |
| AC-S2-F13-001-02, fixed policy | T014, T016, T020, T022 | — |
| AC-S2-F13-001-03, window | T015, T020 | Submission side in S3 |
| AC-S2-F13-001-04, student list | T016, T022, T023 | L2 |
| AC-S2-F13-009-02, own scope (intake reads) | T017 | Applications in S3 |
| AC-S2-F13-009-03, audit (intake writes) | T018, T022 | Other writes in later slices |
| AC-S2-F13-002-04, stay range (rule) | T011, T013 | Handler in S3 |
| AC-S2-F13-006-01, 006-04, 006-05 (rule) | T009, T013 | Handlers and history in S5 |
| AC-S2-F13-008-01, deadline (rule) | T010, T013 | Handler in S4 |
| Data model, all tables | T005, T006 | After G6 |
| Traceability | T003, T024 | Checker accepts S2 IDs (#45) |

Every in-scope requirement has at least one task, and no task is unmapped. There are 26 tasks; none is done.

## 3 Metrics

| Metric | Value |
| --- | --- |
| ACs in scope (full or rule part) | 11 of 50 |
| Ambiguities | 1 (H2, outside S0 to S2) |
| Duplications | 0 |
| CRITICAL / HIGH / MEDIUM / LOW | 1 / 2 / 6 / 4 |

## 4 What is needed before code

1. The PO accepts Q1 (C1).
2. The architect gives G2 and G6 (C1, M5, M6).
3. `chore/s2-lead-deliveries` merges (H1).
4. A human confirms the M1 to M4 text fixes; an agent applies them in one revision.
