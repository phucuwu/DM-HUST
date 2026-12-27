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

---

# S2-F13 analysis report, slice S3 (gate G5)

**Run:** 2026-12-17 by an AI agent for B on branch `docs/s2-f13-s3-tasks`, against `origin/main`. **Inputs:** [spec.md](spec.md), [plan.md](plan.md), [tasks.md](tasks.md) T027 to T051, [data-model.md](data-model.md), [contracts/http-api.md](contracts/http-api.md), contract r2 (agreed, Q8-LD-1 and Q8-D-1).

**This report is evidence for G5, not an approval.** A human reviewer accepts it (Q8-LD-3).

## 1 Findings

| ID | Category | Severity | Location | Finding | Proposed resolution |
| --- | --- | --- | --- | --- | --- |
| S3-H1 | Dependency | HIGH | contract r2 §6; plan S3 | The submission needs an `AssignmentOverlapProbe` bean, and no production fake is allowed. Until D's implementation is on `main`, the S3 PR cannot merge | Merge gate in T027; code and tests proceed with a test-scope double (T038) |
| S3-M1 | Stale text | MEDIUM | http-api "Error codes" `APPLICATION_STAY_OVERLAP`; plan "Transactions and locks" row Submit | AR-F13-10 dropped the cross-intake overlap check, but http-api still lists the code and the plan row still names the check | **Fixed** 2026-12-17: code removed from http-api, plan row corrected; T034 does not add the code |
| S3-M2 | Scope question | MEDIUM | spec OPEN-02; 002-08 | A's `ProfileEvidence` (C-02) is now on `main`, so 002-08 may no longer be blocked | Lead decides whether 002-08 joins S3 or S4 (T027) |
| S3-M3 | Partial AC | MEDIUM | 003-01; 004-03 | 003-01 needs the queue position (S5) and 004-03 the allocated marker (S5). S3 proves only part of each | Tag only the parts proved; keep both ACs open until S5 (T041, T043, T049) |
| S3-L1 | Contract | LOW | http-api status DRAFT | The student DTOs are not frozen with the frontend lead | **Fixed** 2026-12-19: frozen by the frontend lead ([approval-record.md](approval-record.md)) |
| S3-L2 | Lock order | LOW | plan row Edit | Edit takes `intake` FOR SHARE, but a published intake cannot change (Q8-B-2), so the share lock guards nothing | Keep it as planned; harmless and in the global order. Remove only with the lead's agreement |

## 2 Coverage of slice S3

| Requirement | Tasks | Note |
| --- | --- | --- |
| 002-01, valid submission | T036, T039, T040 | — |
| 002-02, ineligible students | T036, T039 | Through `StudentEligibility.readLocked` |
| 002-03, window | T036, T039 | Also the submission side of 001-03 |
| 002-04, stay range | T030, T036 | — |
| 002-05, one active application | T036, T039 | Partial unique index as backstop (T005) |
| 002-06, assignment overlap | T038 | Stays `blocked` until D's probe |
| 002-07, concurrent submissions | T037 | — |
| 002-09, pending appeal | T036, T039 | Appeal row inserted by the test |
| 003-01, own applications | T041, T042 | Without queue position (S5) |
| 003-02, hide others | T041, T042 | — |
| 004-01, 004-02, edit | T030, T043, T045 | — |
| 004-03, refuse edit | T043 | Closure part only |
| 004-04, 004-06, withdraw and reapply | T030, T044, T045 | — |
| 009-02, 009-03 for applications | T047, T048 | — |

Every in-scope AC has at least one task; no task is unmapped. There are 25 S3 tasks; none is done.

---

# S2-F13 analysis report, slice S4 (gate G5)

**Run:** 2026-12-19 by an AI agent for B on branch `docs/s2-f13-s4-tasks`, against `origin/main` after #139. **Inputs:** [spec.md](spec.md) US-005 and US-008, [plan.md](plan.md) "Transactions and locks", [tasks.md](tasks.md) T052 to T074, [data-model.md](data-model.md), [contracts/http-api.md](contracts/http-api.md), `student.contract.ProfileEvidence` on `main`.

**This report is evidence for G5, not an approval.** A human reviewer accepts it.

## 1 Findings

| ID | Category | Severity | Location | Summary | Recommendation |
| --- | --- | --- | --- | --- | --- |
| S4-H1 | Dependency | HIGH | spec OPEN-02; 002-08, 005-01, 005-03, 005-05, 008-05 | A's `ProfileEvidence` (C-02) is on `main`, but the spec still lists these ACs as `blocked` on OPEN-02. `evidence_refs` has no agreed shape (data-model) | Lead decides which leave `blocked`. Proposed shape: a list of `{fileId, version}` taken from `ProfileEvidence.asOf(student, min(now, closesAt))`; a ref not in that list is refused (005-05). Until decided, S4 stores `[]` and leaves these ACs untagged (T052) |
| S4-H2 | Dependency | HIGH | 005-04 | Returning an Approved application to UnderReview when the student changes evidence needs a notice from the student module. C-02 has reads only | Keep 005-04 `blocked`. Ask A for a change notice in C-02 (event or a "changed since" read); new OPEN item |
| S4-H3 | Lock order | HIGH | plan row "Decide appeal"; 14 AR-6 | Uphold takes `readLocked` before `application` FOR UPDATE, which changes the table the architect accepted | Architect confirms before T069 (T052) |
| S4-M1 | Contract | MEDIUM | http-api staff routes | `StaffApplication`, `ApplicationSummaryPage`, `AppealPage`, `Appeal` and the request bodies have no field list | Closed: frozen 2026-12-20 |
| S4-M2 | Contract | MEDIUM | 005-06; http-api error codes | No code exists for a review at or after `reviewDeadline` | Closed: `REVIEW_CLOSED` (409) frozen 2026-12-20 |
| S4-M3 | Partial AC | MEDIUM | 008-05, 008-06, 004-07 | Their queue or claim parts need S5 | Tag only after S5; S4 tests the record parts untagged (T061, T067) |
| S4-M4 | Rule gap | MEDIUM | 005-03 | The spec does not say whether a point of 1 needs at least one evidence ref | Ask the lead together with S4-H1; S4 refuses only a point for an unclaimed category |
| S4-L1 | Operations | LOW | spec OPEN-05; 009-01 | `ACCOMMODATION_APPLICATION_REVIEW` and `ACCOMMODATION_APPEAL_REVIEW` are already granted to Accommodation Staff on `main` (`OperationPermissions`) | Ask the lead whether OPEN-05 is closed, then 009-01 can leave `blocked` |
| S4-L2 | Job | LOW | 005-08 | The automatic rejection runs on a schedule, so it lands shortly after the deadline, recorded at the deadline | Accept; `decidedAt` is the deadline, the job runs with `fixedDelay` through `SingleRunJobs` (T065) |

## 2 Coverage of slice S4

| Requirement | Tasks | Note |
| --- | --- | --- |
| 005-01, recorded decision | T055, T060, T063, T064 | Without evidence refs until S4-H1 |
| 005-02, STUDYING at approval | T060, T064 | Through `StudentEligibility.readLocked` |
| 005-03, points | T055, T060 | Partly; evidence part waits for S4-H1 |
| 005-04, re-review on evidence change | — | `blocked` (S4-H2) |
| 005-05, pre-closure evidence | — | Waits for S4-H1 |
| 005-06, review until deadline | T060 | — |
| 005-07, stale review | T060, T061 | — |
| 005-08, automatic rejection | T055, T062, T065 | — |
| 008-01, file an appeal | T056, T066, T068 | — |
| 008-02, appeal files | — | `blocked` (OPEN-07, needs G6) |
| 008-03, rejection stays | T066 | — |
| 008-04, final decision | T056, T067, T069 | — |
| 008-05, 008-06, upheld appeal | T067 | Record part only; queue part in S5 |
| 008-07, STUDYING at uphold | T067, T069 | — |
| 009-02, 009-03 for review and appeals | T070, T071 | — |

Every S4 AC that is not `blocked` has at least one task. 23 tasks; none is done. No schema change.

---

# S2-F13 analysis report, slice S5 (gate G5)

**Scope:** tasks T075 to T095 in [tasks.md](tasks.md), checked against spec.md, plan.md, data-model.md, contracts/allocation-queue.md r2, contracts/http-api.md, contracts/notification-producer.md r1 and constitution 2.4.0. Written 2026-12-20.

## 1 Findings

| ID | Category | Severity | Location | Summary | Recommendation |
| --- | --- | --- | --- | --- | --- |
| S5-H1 | Schema | HIGH | data-model `queue_calculation`; 006-02, 006-05 | A history row has no intake. An `INITIAL_RANKING` row with no approved candidate has empty `entries`, so the job cannot tell whether an intake's first ranking was already recorded | Architect: add nullable `intake_id uuid` (FK `intake`) and a unique partial index on `(intake_id) WHERE trigger = 'INITIAL_RANKING'` in a new changeset. Alternative: use the `INTAKE_RANKED` audit row as the marker (rejected here: audit is not domain state). **Resolved 2026-12-22:** the architect accepted `intake_id` and the partial index |
| S5-H2 | Dependency | HIGH | spec OPEN-04; 004-03, 004-05, 004-07, 006-07, 007-01 to 007-04 | OPEN-04 says it waits for B's interfaces and `TransactionKeyLock` on `main`. Both are on `main` | Lead closes OPEN-04 at T075; otherwise S5 ships the claim with tests and leaves these ACs untagged. **Resolved 2026-12-22:** the lead closed OPEN-04 |
| S5-M1 | Contract | MEDIUM | http-api GET `/api/allocation-queue` | `QueueEntryPage` has no field list | Proposed `QueueEntry`: `position`, `applicationId`, `reference`, `revision`, `intakeId`, `score`, `applicationTime`, `stayStart`, `stayEnd`, `preferences`, `allocationClosesAt`, `blocked` (`NOT_STUDYING`, `ACCOUNT_INACTIVE` or null). No student name or code (contract §2 privacy). Frontend lead freezes it at T075 |
| S5-M2 | Rule | MEDIUM | 006-02; contract §2 Members | Membership is derived, not stored. It stays correct only while nothing returns a timely application to review after closing. 005-04 (evidence re-review) would break that | Accept for S5. When 005-04 leaves `blocked`, revisit: re-review after closing would need a stored marker |
| S5-M3 | Latency | MEDIUM | 006-02, notification-producer `INTAKE_RANKED` | The queue lists an intake as soon as the condition holds (derived), but the history row and `INTAKE_RANKED` come from a job, up to a minute later, always with actor SYSTEM. r1 also allows the staff member whose review completes it | Accept: taking `intake` after `application` in the review transaction would break the global lock order. Tell A (2.08) the actor is always SYSTEM |
| S5-L1 | Audit | LOW | notification-producer `APPLICATION_CLAIMED` | The claim's audit row is written in D's transaction, with D's actor | Needs the actor from D's call; take it from the security context in the caller's transaction |

## 2 Coverage of slice S5

| Requirement | Tasks | Note |
| --- | --- | --- |
| 003-01, position | T081, T086 | — |
| 004-03, 004-05, refused after allocation | T087, T090 | Tag only if OPEN-04 closes |
| 004-07, claim side | T088 | Tag only if OPEN-04 closes |
| 006-01, order | T078, T079, T082 | — |
| 006-02, first ranking | T079, T080, T085 | History part waits for S5-H1 |
| 006-03, membership | T079, T082 | — |
| 006-04, no reordering | T079, T084 | — |
| 006-05, reproduction | T078, T080, T085 | Waits for S5-H1 |
| 006-06, expiry | T079, T082 | — |
| 006-07, no requeue | T087 | `blocked` until OPEN-04 closes |
| 007-01 to 007-04, claim | T087 to T090 | `blocked` until OPEN-04 closes |
| 008-06, queue part | T091 | — |
| 009-02, 009-03, queue endpoint | T092 | — |

21 tasks; none is done. One possible schema change (S5-H1), which needs the architect.

---

# S2-F13 analysis report, slice S6 (gate G5)

**Scope:** tasks T096 to T105, checked against spec.md (009-04, OPEN-09), contracts/notification-producer.md r1, A's `notification.contract` on `main` and constitution 2.4.0. Written 2026-12-20.

## 1 Findings

| ID | Category | Severity | Location | Summary | Recommendation |
| --- | --- | --- | --- | --- | --- |
| S6-H1 | Schema, locks | HIGH | r1 §3; constitution §V lock order | Gapless positions need a table and a counter row locked last in the decision transaction. The global order names `assignment_outcome_sequence` for D but no tier for 2.04's counter | Architect: accept table `application_outcome` (`position` bigint PK, `event_id` uuid unique, `kind`, `student_account_id`, `record_type`, `record_ref`, `recorded_at`) and a one-row counter `application_outcome_sequence`, taken FOR UPDATE as the last lock, after every other 2.04 lock. **Resolved 2026-12-22:** the architect accepted both tables and the last-lock rule |
| S6-H2 | Dependency | HIGH | OPEN-09; r1 §4 | A has not accepted r1 | Ask A to accept r1 (event types, scope rule "all", outcome kinds); 009-04 stays untagged until then. **Resolved 2026-12-22:** A accepted r1 |
| S6-M1 | Gap in S3 and S4 | MEDIUM | r1 §2; `ManageReviewHandler`, `ManageAppealHandler`, S3 handlers | 2.04 audit rows are written without `AuditContext`, so they have no domain `APPLICATION`, no actor role and no `corrects_event_id`. 2.08's audit history cannot see them as 2.04 entries | T098 and T099 fix it; no schema change |
| S6-L1 | Contention | LOW | S6-H1 | The counter row serializes every 2.04 decision for the length of the transaction's tail | Accept: decisions are short and few (one dormitory); D uses the same pattern |

## 2 Coverage of slice S6

| Requirement | Tasks | Note |
| --- | --- | --- |
| 009-04, outcomes once | T102 to T104 | Waits for S6-H1, S6-H2 |
| r1 §1, scope "all" | T100, T101 | — |
| r1 §2, audit context | T098, T099 | — |

10 tasks; none is done. One schema change (S6-H1), which needs the architect.


---

# S2-F13 analysis report, slice S7 (gate G5)

**Scope:** tasks T106 to T115, checked against spec.md (002-08, 005-01, 005-03, 005-05, 008-05, OPEN-02), A's `student.contract.ProfileEvidence` on `main`, contracts/http-api.md and constitution 2.4.0. Written 2026-12-27, **before approval and before code**.

## 1 Findings

| ID | Category | Severity | Location | Summary | Recommendation |
| --- | --- | --- | --- | --- | --- |
| S7-H1 | Contract gap | HIGH | 002-08; `EvidenceFile.slot` | A file has a free slot name (letters, digits, `_`, `-`), not a category. Nothing says which file supports disability and which supports hardship | Lead and A agree on two reserved slot prefixes, `disability` and `hardship`. No schema or DTO change; the profile page must use them. Alternative: the student sends file references with the application, which changes a frozen DTO |
| S7-H2 | Rule gap | HIGH | 005-03; S4-H1, S4-M4 | Not decided whether a point of 1 needs a reference | Yes: a point of 1 needs at least one accepted reference of that category; a point of 0 needs none |
| S7-H3 | Contract gap | HIGH | 005-03, 005-05; http-api.md | Staff have no route to see a student's files, so they cannot judge a claim or fill `evidenceRefs`. C-02 leaves the access check to 2.04 | Add `GET /api/applications/{id}/evidence` (metadata at the cutoff) and `GET /api/applications/{id}/evidence/{fileId}`, both `ACCOMMODATION_APPLICATION_REVIEW`; the frontend lead freezes them |
| S7-M1 | Interpretation | MEDIUM | 005-05, 008-05 | "Saved before the closing instant" against `asOf`, which includes a file saved exactly at it | Pass `closes_at` minus one microsecond (the database precision) as the cutoff, so the instant itself is out |
| S7-M2 | Compatibility | MEDIUM | 002-08 | Applications submitted before S7 may claim a category without a file | No data change: the rule applies to the next submit or edit; a review gives zero for an unsupported claim |
| S7-M3 | Dependency | MEDIUM | 005-04; S4-H2 | C-02 still has no notice that a file changed | 005-04 stays `blocked`; ask A |

Locks: `asOf` takes the student row `FOR SHARE`, which `readLocked` already holds at that point, so the global order does not change.

## 2 Coverage of slice S7

| Requirement | Tasks | Note |
| --- | --- | --- |
| 002-08, evidence per claim | T108, T109 | Waits for S7-H1 |
| 005-01, recorded references | T110, T112 | — |
| 005-03, points | T110, T112 | Waits for S7-H2; staff need S7-H3 |
| 005-05, cutoff | T110, T112 | — |
| 008-05, appeal | T111, T112 | — |
| 009-02, access to the files | T113, T114 | Waits for S7-H3 |

10 tasks; none is done. No schema change.


---

# S2-F13 analysis report, slice S8

**Scope:** tasks T116 to T125, checked against spec.md (005-04, 008-02), BPS §2.3 steps 5 and 6, §2.5 step 3, C-02 and constitution 2.4.0. Written 2026-12-28, **before code**.

| ID | Category | Severity | Location | Summary | Resolution |
| --- | --- | --- | --- | --- | --- |
| S8-M1 | Interpretation | MEDIUM | 005-04; BPS §2.3 step 5 | "Supporting profile files" and "the affected application": a profile may hold files of a category the application does not claim | Only a slot of a claimed category (S7-H1 prefixes) sends the application back |
| S8-M2 | Interpretation | MEDIUM | 005-04 | A Submitted or UnderReview application is not named by the AC; it is reviewed later anyway, with the files current then | It does not change, and keeps its application time |
| S8-M3 | Interpretation | MEDIUM | 008-02, 008-05; S7-H2 | Whether a file of an appeal can support a priority point | No: a point still needs a profile file. BPS §2.2 step 2 keeps supporting files on the profile. The appeal file informs the reviewer. **BA may confirm** |
| S8-M4 | Platform | MEDIUM | `application.yml` | One request may hold 7 MB; 5 files of 5 MB need more | `max-request-size` 31 MB (5 files at the 6 MB file limit, and the text). Applies to every multipart route; the file limit does not change |
| S8-L1 | Locks | LOW | 005-04 | The notice runs after `student` FOR UPDATE and then locks `application` | Same order as edit and approve; no `intake` lock, a published window does not change (001-02) |
| S8-L2 | Contract | LOW | 005-04 | `student` may not call `application` | The interface is in `student.contract`; `application` implements it, as housing does for `RoleRemovalParticipant` |

Both ACs are covered: 005-04 by T117 to T119, 008-02 by T120 to T123.
