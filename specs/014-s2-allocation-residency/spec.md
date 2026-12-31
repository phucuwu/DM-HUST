# S2-F14 — Room allocation and residency lifecycle (backend)

**Feature branch** `docs/s2-f05-spec` · **Created** 2026-12-01 · **Revised** 2026-12-31 (revision 27) · **Feature directory** `specs/014-s2-allocation-residency/`

**Input**: WBS 2.05, "Implement room approval, bed allocation and residency changes", as refined by the Allocation and Residency BSP v0.2. This assignment covers the backend only.

**Renumbered in revision 6.** The lead's assignment ([DEC3] `### L-1. Chỉ định`) names this feature S2-F14 in `specs/014-s2-allocation-residency/`. Revisions 1 to 5 used S2-F05 in `specs/012-allocation-residency/`, a folder number that now belongs to 2.03. Every US and AC keeps its suffix: AC-S2-F05-001-02 is now AC-S2-F14-001-02. [DEC2], the branch name and earlier commits keep the old ID. No S2-F05 ID was ever registered.

Accommodation Staff allocates a room to the next eligible applicant in the 2.04 ranked queue. The allocation reserves one unit of room capacity at once. Staff then records arrival, moves, pre-arrival cancellations and departures. Administrative financial clearance stays separate from departure. Students, occupancy reporting, billing and notifications all read the same effective residency history.

## Approval status

The records below are distinct.

| Approval | Status | Evidence |
| --- | --- | --- |
| **BA approval of the business process** (BSP v0.2, RES-Q01 to RES-Q05) | CONFIRMED DECISION, 29/11/2026 | [RES] `### 5.3 Approved walkthrough decisions`; [S2] `## Approval record` |
| **Answers to the round-1 questions** (BA-1 to D-1, filed under the former ID S2-F05) | RELAYED by the user on 2026-12-05. The PO approved and signed the record on 2026-12-05 ([DEC4]); no name is given. Several items addressed to A, B, C and the lead are unanswered. | [DEC2] `## Effect` |
| **Answers to the round-2 questions and L-1** (BA-8 to BA-12, L-9 to L-12, L-1) | RELAYED by the user on 2026-12-05 with the message "đã chốt L1 và lead-handoff". The PO approved and signed the record on 2026-12-05 ([DEC4]); no name is given. C-6 was answered in round 3. | [DEC3] `## Effect` |
| **Round-3 answers and the PO's sign-off** (L-13, C-6; records [DEC2] and [DEC3]) | RELAYED by the user on 2026-12-05. L-13 and C-6 answered by "PO (lead)" on 2026-12-05; records [DEC2] and [DEC3] approved by the PO, signed 2026-12-05. No name is given; the signed copy is not in the repository. | [DEC4] `## Effect` |
| **Round-4 answers** (the consolidated sheet: PO-1, G-1, G-3, G-4, DR-39, DM-10, L-14 to L-18, AR-1, A-3, A-4, B-1, B-4, B-5, C-1 to C-4, C-6, N-1, K-1) | RELAYED by the user on 2026-12-06 with the message "đã chốt". No answer carries a name; N-1 names the earlier answerer as "PO (lead)". A-1, A-2, A-5, G-2, C-5, R-18 and B's own confirmation of its contract r2 are unanswered. | [DEC5] `## Effect` |
| **Round-5 answers** (questions by role before S1: Q-BA-1 to Q-BA-3, Q-LD-1 to Q-LD-8, Q-A-1, Q-A-2, Q-B-1, Q-FE-1, Q-FE-2) | RELAYED by the user on 2026-12-09. Q-B-1 is signed "B (2.04)"; Q-FE-1 and Q-FE-2 "Frontend lead"; the others carry no name. Q-LD-4 to Q-LD-8, Q-A-1 and Q-A-2 were not answered: D applies the agent's recommendation as its default, pending the addressee. No AC changes status | [DEC6] `## Effect` |
| **Round-6 answer** (Q-R6-1, the room label of HTTP v1) | RELAYED by the user on 2026-12-10; addressed to the lead and the frontend lead; no name given. No AC changes status | [DEC7] `## Effect` |
| **Round-8 answers** (P00 continuation for S2 and S3: Q8-BA-1, Q8-LD-1 to Q8-LD-3, Q8-A-1 to Q8-A-3, Q8-B-1, Q8-B-2, Q8-FE-1, Q8-D-1) | RELAYED by the user on 2026-12-16; every answer "A" or "a"; no name given. The PO accepts the fourteen ACs of S2 and S3 (Q8-BA-1); the lead and D agree to the text of B's r2 (Q8-LD-1, Q8-D-1) | [DEC9] `## Effect` |
| **Rounds 9 to 11** (Q9-*, Q10-*, Q11-*) | D answered its own question (Q9-D-1 "A") and, for every other question, told the agent on 2026-12-21 to apply the recommendation. Those are D's **defaults, pending** the BA, lead, architect, frontend lead, A and C. No AC changes status and no gate passes | [DEC10] `## D's defaults, pending the addressee` |
| **Consolidated sheet** (rounds 9 to 12) | RELAYED by the user on 2026-12-26. Q9-BA-1, Q12-BA-2 and Q12-BA-3 are answered "A", with no name or date. Every other question is blank: D works on the recommendation, **pending** the addressee. S3 was implemented on a draft branch (merged on 2026-12-27). No AC becomes `ready` and no gate passes | [DEC12] |
| **Slice S4 on D's defaults** | INSTRUCTION of the user, member D, on 2026-12-26, to carry out the parts of S4 to S7 that wait for nobody. S4 was implemented on a draft branch (merged on 2026-12-27), on D's defaults Q14-*, each **pending** its addressee. The S4 ACs stay `draft` or `blocked`; no gate passes | [DEC13] |
| **Slice S6 on D's defaults** | INSTRUCTION of the user, member D, on 2026-12-27. S6 was implemented on a draft branch (merged on 2026-12-27), on D's defaults Q15-*, each **pending** its addressee. The S6 ACs stay `draft` or `blocked`; no gate passes | [DEC14] |
| **Consolidated sheet after S6** (rounds 9 to 16) | RELAYED by the user on 2026-12-28; every answer "A", no name or date; the user states that each addressee answered. G5 and G6 pass for S3, S4 and S6, the DTOs of T-1 to T-16 are frozen, and the PO accepts the ACs of S4 and S6, 009-04 and 009-06. Q14-BA-1, Q13-A-1 and the source lock are not answered | [DEC15] |
| **D's answers on C-10** (R-1 to R-6, G-4) | ANSWERED by the user, member D, on 2026-12-30, for D only. C's and the lead's agreement is pending. No AC changes status and no gate passes | [DEC16] |
| **C's and the lead's answers on C-10** | C accepts D's answers, adds the stay's bounds to the query and records `NO_CHARGE` for a month with only a held place (record 29); the lead agrees to R-5 (record 31). OPEN-03 is resolved. Revision 22: 006-02, already accepted ([DEC15]), becomes `ready`; the five ACs of S5 become `draft` and wait for the PO | `backend/docs/reviews/sprint2/29-approval-record-s2-f15.md`, `31-approval-record-s2-f15.md` |
| **Slice S5 on D's defaults** | INSTRUCTION of the user, member D, on 2026-12-30: S5 follows the recommendations of round 17 (Q17-*), each **pending** its addressee. No gate passes | [DEC17] |
| **Round 17** (Q17-*) | RELAYED by the user on 2026-12-30: every addressee confirmed the recommendation; no name or date. G5 and G6 pass for S5, T-17 to T-19 are frozen, and the PO accepts 006-03, 006-04, 006-05, 006-07 and 006-08. Revision 23: these five and 006-02 are `implemented` with PR #260. Revision 24: 009-03 is `implemented`; a linked test now covers every write it names. Revision 25: 004-01 to 004-03, 008-01, 008-02, 009-01 and 009-02 take the `implemented` status they already have in the registry, and 009-04 is registered as `ready`. Revision 26: 009-04 is `in_progress`; its writes, its refusals and the 2.08 feed are proved, but no contract offers the feed to 2.06 or occupancy | [DEC18] |
| **Record 36** (D36-1 to D36-3) | DECIDED by the user (A) on 2026-12-31 as PO, C, lead, BA and housing owner, under a delegation the user relays. Revision 27: 009-04 is satisfied for 2.06 and occupancy by C-09 and C-18; BR-RM-56 is confirmed, which releases 001-07 and 003-02; 007-03 no longer names a transfer of the later student. These four are `implemented`. 001-06 stays `blocked`: record 36 does not cover BR-RM-05 and BR-RM-53 | [DEC36] |
| **Approval of this implementation specification** (US/AC wording, scope, contracts) | **Partial.** Six ACs are `ready` by the PO's per-AC acceptance ([DEC5] PO-1 (1)): 004-01, 004-02, 004-03, 008-01, 008-02 and 009-03. The other ten ACs that were `draft` in revision 8 are reviewed with their slices ([DEC5] PO-1 (2)). The ACs unblocked or added in revision 9 have no acceptance yet, except those of S2 and S3. In revision 11 the PO accepts 001-01 to 001-12, 009-01 and 009-02 ([DEC9] Q8-BA-1). Six of them become `ready`: 001-08 to 001-11, 009-01 and 009-02. 001-01 to 001-05 and 001-12 stayed `blocked` until B's interfaces were on `main`; they are `ready` in revision 12, since PR #123 merged them on 2026-12-18, with the same approval ([DEC9] Q8-BA-1 needs no other round). 001-06 and 001-07 stay `blocked` until the BA confirms BR-RM-05, BR-RM-53 and BR-RM-56. Revision 12 has 58 ACs: 18 `ready` (spec status; `docs/traceability/registry.json` tracks the delivered ones as `in_progress` or `implemented`), 25 `draft`, 15 `blocked`. Revision 13 changes no status: it records that A declared the 2.08 contracts on `main` (PR #119) and names what 009-04 and 009-06 still wait for (OPEN-23, OPEN-25, the PO's acceptance in Q13-PO-1 and Q13-PO-2). Revision 14 changes no status either: it records that D delegated both 2.08 interfaces to A ([DEC11] D-2), that A's scope check for 009-06 is on `main` (PR #168), and that the finance schema is in the master changelog (PR #169). Revision 18 changes no spec status: it records that S3, S4 and S6 are on `main` (PRs #172 to #174). Revision 19 records that B's implementations are on `main` (PRs #194 and #195), which resolves OPEN-01. 001-01 to 001-05, 001-08 to 001-10 and 001-12 become `implemented` on their existing approval ([DEC9] Q8-BA-1); 001-11 stays `in_progress` for its billing part (OPEN-15). 004-05 moves from `blocked` to `draft`: nothing blocks it, but the PO has not accepted it (Q12-BA-1) Revision 20 records [DEC15]: 28 ACs of S4, S6 and the 2.08 scope check become `implemented`, 007-03 `in_progress` and 009-04 `ready`. 003-02 waits for BR-RM-56 and 006-02 for OPEN-03 | [DEC5] `### PO-1 accepted acceptance criteria`; [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria` |

Neither BA approval of the process nor the relayed answers to questions make an AC `ready`. Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification; for the six ACs above that decision is [DEC5] PO-1 (1), and for the six of S2 and S3 it is [DEC9] Q8-BA-1.

## Assignment scope (backend only)

In scope: observable server behavior. That means commands, queries, authorization and record scope, persistence invariants, concurrency, time boundaries, audit and outcome records for downstream consumers, verified through backend tests and OpenAPI.

Out of scope: screens, frontend code, mocks, frontend tests and frontend ACs. [Handoff and gap list](#handoff-and-gap-list-outside-this-assignment) records UI-dependent needs with their sources. Existing agreed HTTP contracts stay compatible. A needed change is listed under [Integration contracts](#integration-contracts) with its owner and is not made here.

**Personas.** Accommodation Staff (allocation, residency events, cancellation decisions, corrections), Student (own cancellation request and own reads), and, as denied callers, System Administrator, Housing Manager, Finance Staff and Maintenance Staff without the Accommodation Staff role. [RES] `### 1.2 Actors and access` · [ROLES] `## Decision`

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [RES] Allocation and Residency BSP v0.2 | AUTHORITATIVE for PR-S2-RES-01 to 04; RES-Q01 to Q05 are CONFIRMED DECISIONS | Primary source |
| [S2] Sprint 2 overview, [ROLES] role decision | CONFIRMED DECISION | Role split, handoffs, deferrals |
| [ROOM] Room v0.4: BR-RM-01, 05, 06, 09, 15, 40, 49, 52, 53, 56; BR-RT-11, 22 | AUTHORITATIVE; registered BRs (BR-RM-05 and BR-RM-53 have registry status `draft`; BR-RM-56 is confirmed, [DEC36] D36-2) | Capacity, eligibility, effective dating |
| [AUTH4] Auth v0.4: BR-AUTH-04, BR-AUTH-49 | AUTHORITATIVE; registered BRs | Role and restriction checks |
| [CHARTER] §6.3.2, §6.3.3 | AUTHORITATIVE (charter) | Allocation, check-in, checkout baseline |
| [DEC] Q-06, BQ-11, BQ-29g, Q-15, S4-9 | CONFIRMED DECISION | One unit per reservation, no student overlap, no identity check at check-in, overstay semantics |
| [MATRIX] access-control matrix (Sprint 2 update, 2026-12-02) | CONFIRMED DECISION (owner) | Allocation, check-in, transfer, checkout, limited clearance result, accommodation audit history, student's own assignment and cancellation request |
| [DEC2] round-1 decision record (former ID S2-F05), 2026-12-05 | RELAYED DECISIONS; approved by the PO on 2026-12-05 ([DEC4]), name not given | BA-1 to BA-7, PO-1, PO-2, L-2 to L-8, AR-2; relayed positions on B-2, B-3, B-6 |
| [DEC3] round-2 decision record, 2026-12-05 | RELAYED DECISIONS; approved by the PO on 2026-12-05 ([DEC4]), name not given | L-1 (assignment and feature IDs), BA-8 to BA-12, L-9 to L-12; no objection written to P-02 to P-05 and P-08; C-6 unanswered |
| [DEC4] round-3 decision record, 2026-12-05 | RELAYED DECISIONS; "PO (lead)", 2026-12-05, name not given | L-13, C-6; the PO's sign-off of [DEC2] and [DEC3] |
| [DEC7] round-6 decision record, 2026-12-10 | RELAYED DECISION; no name given | HTTP v1 `room`: `buildingCode`, string `floor`, corrected before release |
| [DEC6] round-5 decision record, 2026-12-09 | RELAYED DECISIONS; B and the frontend lead signed by role; D's defaults marked pending | S1 delivery order (P0 platform lock first), audit context, HTTP v1 clarifications, registry lock timing |
| [DEC5] round-4 decision record, 2026-12-06 | RELAYED DECISIONS; no name given. Contains the PO's per-AC acceptance of six ACs (PO-1) and the architect's G2/G6 verdict (AR-1) | PO-1, G-1, G-3, G-4, DR-39, DM-10, L-14 to L-18, AR-1, A-3, A-4, B-1, B-4, B-5, C-1 to C-4, C-6; the PO's review of [DEC2] to [DEC4] (K-1) |
| [RECON] Sprint 2 source reconciliation | CONFIRMED (lead, PR #43) | Source precedence; the ten Sprint 2 sources are registered and locked |
| [ERD] ERD v1 §1, §7, §8, §11.2 | PROPOSAL (delegated design); conflicts recorded in [design-review.md](design-review.md). Its date-based periods and §11 lock order are superseded for 2.05 by [DEC2] AR-2 and L-2. | Conventions |
| [APPC] B's queue and claim contract r1 | PROPOSAL (B), not agreed | Input to OPEN-01 |
| [APP], [ACC], [BIL], [NOT] | Handoff counterparts owned by other assignments | Inputs and outputs only |
| [F05], [F03C], [CL] | Sprint 1 artifacts | Impact analysis only; never rewritten here |

The RES BSP defines no `BR-S2-RES-*` IDs. Its rules table cites existing BR-RM IDs and BA decisions. ACs therefore use those BR IDs where they apply, and basis `DECISION` or `WBS` otherwise, with a **Basis note** that names the decision and says why no BR applies. No BR is invented.

Sprint 2 BR IDs were checked against 2.05. BR-S2-NOT-01 (delivery and read status are independent of assignment status) applies to AC-S2-F14-009-04. It is `confirmed` in the registry since 2026-12-30, and 009-04 lists it. The others state no 2.05 behavior: BR-S2-NOT-02 covers notice links, reports and exports (2.08); BR-S2-PAY-01 and 02 cover bank receipts and settlement (2.07); BR-S2-APP-01 covers ranking inputs (2.04); BR-S2-ACC-01 to 07 cover temporary passwords and reasons for account changes (2.03).

## User Scenarios & Testing

Each AC lists its basis, BR IDs, kind, blockers, related design findings ([design-review.md](design-review.md)) and sources. A source is cited as `[KEY] literal locator`. The key resolves to a repository path in [Source keys](#source-keys), and the locator occurs verbatim in that file.

### US-S2-F14-001 — Allocate a room to the next eligible ranked applicant (P1)

Accommodation Staff places approved applicants in suitable rooms in queue order. The reservation counts against capacity at once and the student receives the assignment without an acceptance step.

- **Persona:** Accommodation Staff
- **Preconditions:** An intake with a published allocation closing instant (2.04); an approved, unallocated application in the ranked queue; a STUDYING student; the acting staff member holds the allocation grant and scope over the room.
- **Postconditions:** Success: one Allocated assignment reserving one capacity unit, the application locked and out of the unallocated queue, one outcome record and one audit entry. Failure: no assignment, reservation, queue change or outcome record.
- **Independent test:** One Available room, one Active type of capacity 2, three ranked approved applicants. Allocate twice, then try a third time. The first two succeed in queue order and the third is refused for capacity.
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `### 2.2 Confirm immediate allocation` · [RES] `### 5.1 Immediate room allocation` · [RES] `| RES-Q04 |` · [RES] `| RES-Q05 |` · [CHARTER] `#### 6.3.2 Application review and room allocation` · [WBS] `2,2.05,` · [MATRIX] `| Allocate a room to a student |`

#### AC-S2-F14-001-01 · Allocate immediately and reserve one unit · `implemented`

Given an in-scope Accommodation Staff member, an intake whose allocation closing instant has not passed, the latest approved and unallocated application of a STUDYING student, and a room that satisfies AC-S2-F14-001-06 and 001-07 for the requested stay, when staff confirms the allocation, then in one transaction exactly one Allocated assignment is created for the requested stay. It reserves one capacity unit and references the application, room and stay dates. The application is locked against student edits and leaves the unallocated queue, and one outcome record and one audit entry are written. There is no offer, acceptance step or expiry.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** functional
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. `ready` since B's `application.contract` interfaces merged to `main` (PR #123, 2026-12-18), the condition of Q8-BA-1
- **Design findings:** DR-07, DR-08
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [RES] `### 5.1 Immediate room allocation` · [RES] `| RES-Q04 |` · [DEC] `| Q-06 |` · [ROOM] `| BR-RM-40 |` · [APP] `### 2.4 Rank and maintain the allocation queue` · [WBS] `2,2.05,`

#### AC-S2-F14-001-02 · Follow queue order per room and record eligibility skips · `implemented`

Given candidates A then B in queue order and a room R, when staff allocates R to B, then the allocation succeeds only if A does not qualify for R for a reason the server determines from a closed list: no capacity in R over A's stay, A is not STUDYING, A's account is Inactive, or A holds an overlapping assignment. The server records that reason as a skip of A for R, and A keeps their queue position. When A qualifies for R, the allocation to B is refused and nothing changes; staff cannot enter a reason of their own to skip A. A candidate with no suitable room stays queued until the allocation closing instant.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Basis note:** BA decision RES-Q05: the ranked queue is followed per suitable room and eligibility skips are recorded; relayed answer [DEC3] BA-12 makes skip reasons system-determined from a closed list. RES assigns its section 5 decisions no BR ID, and no Room or Auth BR covers queue order.
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. `ready` since B's `application.contract` interfaces merged to `main` (PR #123, 2026-12-18), the condition of Q8-BA-1
- **Design findings:** DR-29
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `| RES-Q05 |` · [APP] `### 2.4 Rank and maintain the allocation queue` · [DEC3] `## BA-12.`

#### AC-S2-F14-001-03 · Treat preferences as advisory and apply no gender restriction · `implemented`

Given the highest-ranked qualifying candidate, who prefers another room or has no recorded gender, when staff allocates a suitable in-scope room, then the allocation is accepted. Neither the preference nor missing gender data blocks it.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Basis note:** BA decision RES-Q05: preferences are advisory and Sprint 2 applies no gender restriction. RES assigns its section 5 decisions no BR ID.
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. `ready` since B's `application.contract` interfaces merged to `main` (PR #123, 2026-12-18), the condition of Q8-BA-1
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `| RES-Q05 |` · [RES] `| The highest-ranked eligible candidate prefers a different room or has no recorded gender. |`

#### AC-S2-F14-001-04 · Refuse confirmation at or after the published allocation cutoff · `implemented`

Given an intake whose allocation closing instant is T, when staff confirms an otherwise valid allocation one second before T, then it can succeed. At T or later it is refused and nothing changes. Assignments created before T keep their own check-in intervals after T. T is compared with the server clock read after the application and room locks are held, so a lock wait cannot carry a confirmation past T.

- **Basis:** DECISION · **BR:** none · **Kind:** temporal
- **Basis note:** BA decision RES-Q05: confirmation is rejected at or after the published closing instant. RES assigns its section 5 decisions no BR ID. Reading the clock after the locks comes from design finding DR-23 ([DEC2] B-2).
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. `ready` since B's `application.contract` interfaces merged to `main` (PR #123, 2026-12-18), the condition of Q8-BA-1
- **Design findings:** DR-23
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `| RES-Q05 |` · [RES] `| Allocation confirmation reaches the published cutoff exactly. |` · [APP] `### 1.4 Definitions and dates`

#### AC-S2-F14-001-05 · Recheck enrollment and application currency before allocating · `implemented`

Given a candidate whose enrollment status is not STUDYING, or whose application has since been edited back to review, withdrawn or allocated, when staff confirms an allocation, then it is refused, no assignment or queue change is made and the application is preserved for the 2.04 rules. Two confirmations of the same application never produce two assignments.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Basis note:** RES §2.2 confirmation step and its review scenario for a candidate who stops STUDYING. No BR covers enrollment or application currency at allocation.
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. `ready` since B's `application.contract` interfaces merged to `main` (PR #123, 2026-12-18), the condition of Q8-BA-1
- **Design findings:** DR-11, DR-39
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [RES] `| A candidate stops STUDYING before staff allocates. |` · [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F14-001-06 · Require an Available room with an Active effective type · `blocked`

Given a room that is UnderMaintenance or Inactive, or an Available room whose currently effective type is Inactive, when staff confirms a new allocation into it, then it is refused and nothing is recorded. A scheduled reassignment to an Active type does not make the room eligible before the reassignment takes effect. An Available room with an Active effective type stays eligible even when other periods are fully reserved.

- **Basis:** BR · **BR:** BR-RM-05, BR-RM-52, BR-RM-53, BR-RT-22 · **Kind:** negative
- **Blocked by:** BR-RM-05 and BR-RM-53: `draft` in `docs/traceability/registry.json`, so the checker refuses a `ready` AC that relies on them. Confirmation relayed on 2026-12-26 ([DEC12] Q9-BA-1); the owner of housing and room still updates their status. Accepted by the PO as worded ([DEC9] Q8-BA-1); `ready` once they are confirmed
- **Design findings:** DR-07, DR-18
- **Sources:** [ROOM] `| BR-RM-05 |` · [ROOM] `| BR-RM-52 |` · [ROOM] `| BR-RM-53 |` · [ROOM] `| BR-RT-22 |` · [ROOM] `#### Room statuses` · [CHARTER] `#### 6.3.2 Application review and room allocation`

#### AC-S2-F14-001-07 · Check capacity across every interval of the stay · `implemented`

Given a requested stay during which existing reservations or the room's effective capacity version change, when staff confirms the allocation, then simultaneous Allocated and CheckedIn reservations are compared with the effective capacity separately in every interval where either changes. The allocation is refused if any interval would exceed it, and the room stays Available. Intervals are half-open: a stay ending at instant t does not overlap one starting at t.

- **Basis:** BR · **BR:** BR-RM-01, BR-RM-40, BR-RM-56, BR-RT-11 · **Kind:** temporal
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. BR-RM-56 is confirmed ([DEC36] D36-2)
- **Design findings:** DR-03, DR-07, DR-18, DR-19
- **Sources:** [ROOM] `| BR-RM-01 |` · [ROOM] `| BR-RM-40 |` · [ROOM] `| BR-RM-56 |` · [ROOM] `| BR-RT-11 |` · [ROOM] `#### Assignment and occupancy definitions` · [ROOM] `### 2.7 Effective-dated interpretation` · [RES] `### 1.4 Assignment states and dates` · [RES] `| The room is Available but an assigned period is full or a scheduled capacity change makes part of it full. |`

#### AC-S2-F14-001-08 · Let only one competing allocation take the last unit · `implemented`

Given two staff members confirming otherwise valid allocations for the last capacity unit over overlapping periods at the same time, when both commit, then exactly one succeeds and the other is refused after rechecking under the room lock. No interval then exceeds capacity and only one success outcome record exists. A real concurrent PostgreSQL test proves it.

- **Basis:** BR · **BR:** BR-RM-01 · **Kind:** concurrency
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`
- **Design findings:** DR-07, DR-22
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [RES] `| Two allocation attempts compete for the last place. |` · [ROOM] `| BR-RM-01 |` · [ERD] `### 11.2 Sprint 2 operations` · [ARCH] `## Persistence and concurrency`

#### AC-S2-F14-001-09 · Prevent overlapping assignments for one student · `implemented`

Given a student who holds an Allocated or CheckedIn assignment whose reservation interval (AC-S2-F14-001-11) overlaps the requested stay, when staff confirms any allocation for that student, including concurrently with a transfer, a continuation or another allocation for the same student, then at most one of the overlapping assignments commits and the existing assignment is unchanged.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`
- **Basis note:** Charter §6.3.2 rule against overlapping assignments per student, confirmed for Sprint 2 by BA decision BQ-11 and restated in RES `## 3 Business rules` with that decision as its basis. No BR ID was assigned.
- **Design findings:** DR-02, DR-03, DR-19, DR-22
- **Sources:** [DEC] `| BQ-11 |` · [CHARTER] `#### 6.3.2 Application review and room allocation` · [RES] `## 3 Business rules` · [ERD] `## 7 Constraints the diagrams cannot show` · [DEC2] `### AR-2.` · [DEC4] `| L-13 |`

#### AC-S2-F14-001-10 · Leave no trace of a failed allocation · `implemented`

Given any refused, stale or failed allocation attempt, when it ends, then there is no assignment, no capacity reservation, no queue or application change and no success outcome record. Only the REJECTED audit entry written after rollback remains.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`
- **Basis note:** Atomicity of the RES §2.2 confirmation and the audit convention of ERD §1. No BR covers what a refused attempt leaves behind.
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [ERD] `## 1 Conventions`

#### AC-S2-F14-001-11 · Count a CheckedIn reservation over the decided horizon · `implemented`

Given a CheckedIn resident X in room R with expected end date E and no recorded checkout, when staff confirms a new allocation into R for a stay starting on E + 1 or later, or allocates X's own next stay starting on E + 1 or later, then X's assignment is counted only until 00:00 business time on E + 1, and the allocation can succeed if capacity allows. If X is still CheckedIn after that instant, X keeps counting as present for occupancy, billing, the current room and the Inactive guard, and the overstay is handled by AC-S2-F14-007-03.

- **Basis:** BR · **BR:** BR-RM-01, BR-RM-40 · **Kind:** temporal
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`
- **Design findings:** DR-04, DR-19
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `### 2.3 Record check-in or a transfer` · [DEC] `| S4-9 |` · [ROOM] `| BR-RM-40 |` · [DEC2] `### BA-1.` · [APP] `Current residents may apply for a non-overlapping future stay.`

#### AC-S2-F14-001-12 · Refuse allocation while the student's account is Inactive · `implemented`

Given the latest approved, unallocated application of a STUDYING student whose account is Inactive, when staff confirms an allocation, then it is refused and nothing changes; the application keeps its queue position. After the account is reactivated, and before the allocation closing instant, the allocation can succeed.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Basis note:** Relayed BA answer [DEC2] BA-5. No BR applies: BR-AUTH-27 stops an Inactive account from starting a session and says nothing about allocation.
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`. `ready` since B's `application.contract` interfaces merged to `main` (PR #123, 2026-12-18), the condition of Q8-BA-1
- **Design findings:** DR-27, DR-39
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [DEC2] `### BA-5.` · [APP] `### 2.2 Submit, view, edit or withdraw an application`

---

### US-S2-F14-002 — Record a student's check-in (P1)

When a student arrives, Accommodation Staff turns the reservation into residence without losing the reserved unit. Check-in stays blocked when the stay or the room is not usable.

- **Persona:** Accommodation Staff
- **Preconditions:** An Allocated assignment in the staff member's scope; the staff member holds the check-in grant.
- **Postconditions:** Success: the same assignment is CheckedIn with actual arrival and recording times; its reservation is unchanged. Failure: the assignment and any cancellation request are unchanged.
- **Independent test:** Seed an Allocated assignment. Check in, then repeat the same check-in. The status is CheckedIn once, the reservation count is unchanged and the repeat reports already completed. A continuing resident's next stay checks in as one move.
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `**Check-in**` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [WBS] `2,2.05,` · [MATRIX] `| Record student check-in |` · [DEC2] `### BA-2.`

#### AC-S2-F14-002-01 · Move a valid Allocated assignment to CheckedIn · `implemented`

Given an in-scope Allocated assignment whose reservation interval contains actual arrival time t, with t not later than the recording time, no Pending cancellation request and an Available room, when staff records check-in, then the same assignment becomes CheckedIn, keeps its capacity reservation and stores t and the recording time separately. No identity check beyond the approved student profile is required.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-07, DR-10
- **Sources:** [RES] `**Check-in**` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [DEC] `| BQ-29g |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F14-002-02 · Treat a repeated check-in as already completed · `implemented`

Given an assignment already CheckedIn at time t, when the same check-in at t is recorded again, then the response reports it as already completed and nothing changes. A repeat with a different arrival time is refused as a conflict and referred to correction (US-S2-F14-007).

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Retry handling in the RES check-in rule. No BR covers repeated commands.
- **Sources:** [RES] `**Check-in**`

#### AC-S2-F14-002-03 · Block check-in while a cancellation request is Pending · `implemented`

Given an Allocated assignment with a Pending student cancellation request, when staff records check-in, then it is refused and both records are unchanged. After the student withdraws or staff rejects the request, check-in can succeed. After approval the assignment is Cancelled and cannot be checked in.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** BA decision of RES §5.2, listed in RES `## 3 Business rules` under the BA decisions of sections 5.1 and 5.2 without a BR ID.
- **Sources:** [RES] `**Check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [RES] `| The student arrives with a Pending cancellation request. |`

#### AC-S2-F14-002-04 · Block check-in to an unavailable room without cancelling the stay · `implemented`

Given a valid Allocated assignment whose room is UnderMaintenance or Inactive, when staff records check-in, then it is refused and the assignment and its reservation remain. Given instead that only the room's effective type became Inactive after allocation, check-in succeeds.

- **Basis:** BR · **BR:** BR-RM-09, BR-RM-52, BR-RT-22 · **Kind:** negative
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-01, DR-07
- **Sources:** [RES] `**Check-in**` · [RES] `| The type becomes Inactive after a valid allocation, or the room becomes UnderMaintenance. |` · [ROOM] `| BR-RM-09 |` · [ROOM] `| BR-RM-52 |` · [ROOM] `| BR-RT-22 |` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [ERD] `### 11.2 Sprint 2 operations`

#### AC-S2-F14-002-05 · Refuse arrival outside the reservation interval · `implemented`

Given an Allocated assignment, when staff records an arrival before its start, or at or after the date-only cutoff (00:00 business time on the day after the expected end), then check-in is refused and the assignment is unchanged. A late arrival before the cutoff is accepted. An open-ended reservation has no cutoff.

- **Basis:** DECISION · **BR:** none · **Kind:** temporal
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** RES §1.4 reservation dates and BA decision RES-Q01: valid late arrivals check in within the reservation interval. RES assigns its section 5 decisions no BR ID.
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `**Check-in**` · [RES] `| RES-Q01 |`

#### AC-S2-F14-002-06 · Keep check-in available after a post-allocation enrollment change · `implemented`

Given an otherwise valid Allocated assignment whose student changed away from STUDYING after allocation, when staff records check-in, then it succeeds. While the student is not STUDYING, the assignment is listed in the scoped Accommodation Staff work list of assignments to review.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** BA decision RES-Q02: a post-allocation enrollment change prompts review while an otherwise valid check-in stays available; the work list follows NOT §2.1 (OPEN-06). RES assigns its section 5 decisions no BR ID.
- **Sources:** [RES] `**Check-in**` · [RES] `| RES-Q02 |` · [NOT] `Use each staff workflow's scoped work list for pending reviews.`

#### AC-S2-F14-002-07 · Check in a continuing resident's next stay as one move · `implemented`

Given student X CheckedIn in assignment P and holding an Allocated assignment N whose reservation interval contains actual arrival time t, with N otherwise valid for check-in (AC-S2-F14-002-01), when staff records the check-in of N at t, then in one transaction P becomes CheckedOut at t with reason continuation, and N becomes CheckedIn at t and records P as its previous assignment. X never holds two overlapping reservation intervals and no interval exceeds capacity. When N is in another room, the staff member needs scope over both rooms, as for a transfer. If any check fails, P and N are unchanged.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC2] BA-2 (1), which applies the RES transfer rule and BQ-11 to a continuing resident. No BR ID exists.
- **Design findings:** DR-19, DR-24
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `**Transfer**` · [DEC2] `### BA-2.` · [APP] `Current residents may apply for a non-overlapping future stay.` · [DEC] `| BQ-11 |`

#### AC-S2-F14-002-08 · Keep one stay across a continuation · `implemented`

Given a committed continuation (AC-S2-F14-002-07), when it commits, then N belongs to the same stay as P, no clearance record is opened for P, and the stay's clearance opens only when the student finally checks out (AC-S2-F14-006-02).

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC2] BA-2 (2): a continuation keeps one stay for clearance. No BR ID exists.
- **Design findings:** DR-24
- **Sources:** [DEC2] `### BA-2.` · [RES] `**Transfer**` · [RES] `**Checkout and financial clearance**`

---

### US-S2-F14-003 — Transfer a resident between rooms atomically (P2)

Accommodation Staff records an authorized move so that the resident has exactly one effective room at every instant, and billing and occupancy see one linked pair of events.

- **Persona:** Accommodation Staff
- **Preconditions:** A CheckedIn assignment; the staff member holds the transfer grant and scope over both rooms.
- **Postconditions:** Success: a CheckedOut source assignment and a linked CheckedIn target assignment at the same instant. Failure: the source assignment and reservation are unchanged.
- **Independent test:** Move a CheckedIn resident from R1 to R2 at instant t. One CheckedOut (transfer) ends at t and one linked CheckedIn starts at t. A variant into a full room leaves R1 unchanged.
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `**Transfer**` · [RES] `| RES-Q02 |` · [WBS] `2,2.05,` · [MATRIX] `| Transfer a resident between authorized rooms |`

#### AC-S2-F14-003-01 · Record both sides of a move at one instant · `implemented`

Given an in-scope CheckedIn assignment in R1 and a valid target R2, when staff records a transfer with actual move time t and a nonblank reason, then in one transaction the R1 assignment becomes CheckedOut at t with reason transfer and a new CheckedIn assignment in R2 starting exactly at t is created and linked to it. The expected end date carries over unless staff gives a revised end date that is not later than the current one and not earlier than the business date of t; any other revised end is refused and nothing changes. The student never holds zero or two effective rooms, and R2 counts the resident from t, not from the start of t's day.

- **Basis:** WBS · **BR:** none · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** WBS 2.05: a transfer records both linked room changes or leaves the prior assignment intact, restated in RES `## 3 Business rules` with WBS 2.05 as its basis. No BR ID exists. The limit on a revised end is relayed answer [DEC3] BA-11 (shortening only).
- **Design findings:** DR-03, DR-11, DR-24, DR-36
- **Sources:** [RES] `**Transfer**` · [RES] `## 3 Business rules` · [ROOM] `#### Assignment and occupancy definitions` · [WBS] `2,2.05,` · [DEC3] `## BA-11.`

#### AC-S2-F14-003-02 · Validate the target before changing anything · `implemented`

Given a target room that is not Available, has an Inactive effective type, lacks capacity anywhere in the resulting stay, or would overlap another assignment of the same student, when staff records the transfer, then it is refused and the source assignment and reservation are unchanged.

- **Basis:** BR · **BR:** BR-RM-01, BR-RM-52, BR-RM-56, BR-RT-11, BR-RT-22 · **Kind:** negative
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`. BR-RM-56 is confirmed ([DEC36] D36-2)
- **Design findings:** DR-02, DR-07, DR-18
- **Sources:** [RES] `**Transfer**` · [RES] `| A move to another building fails its scope or capacity check. |` · [ROOM] `| BR-RM-01 |` · [ROOM] `| BR-RM-52 |` · [ROOM] `| BR-RM-56 |` · [ROOM] `| BR-RT-11 |` · [ROOM] `| BR-RT-22 |` · [DEC] `| BQ-11 |`

#### AC-S2-F14-003-03 · Transfer only from CheckedIn · `implemented`

Given an Allocated, Cancelled or CheckedOut assignment, when staff requests a transfer from it, then the request is refused and nothing changes.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** RES transfer rule. No BR covers the state an assignment must be in before a transfer.
- **Sources:** [RES] `**Transfer**`

#### AC-S2-F14-003-04 · Require authority over both rooms · `implemented`

Given a staff member whose building scope covers only one of R1 and R2, when they record a transfer, then it is refused without revealing the out-of-scope room and nothing changes.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `**Transfer**` · [RES] `| RES-Q02 |` · [ACC] `### 2.7 Assign or remove Accommodation Staff building access` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F14-003-05 · Serialize moves and allocations that compete for capacity · `implemented`

Given two moves in opposite directions between the same rooms, or a move and an allocation competing for the last unit, when they run concurrently, then the locks are taken in the global order of [DEC2] L-2 (rooms in ascending id order), each operation rechecks after locking, committed state never exceeds capacity and a failed operation leaves no partial change. A real concurrent PostgreSQL test proves it.

- **Basis:** BR · **BR:** BR-RM-01 · **Kind:** concurrency
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-02, DR-07, DR-22
- **Sources:** [ERD] `### 11.2 Sprint 2 operations` · [ARCH] `## Persistence and concurrency` · [ROOM] `| BR-RM-01 |` · [WBS] `2,2.05,` · [DEC2] `### L-2.`

---

### US-S2-F14-004 — Request, withdraw and decide a pre-arrival cancellation (P1)

A student who no longer wants an allocated room asks to cancel before arrival. The reservation holds until staff decides, and nothing is lost if the student withdraws.

- **Persona:** Student; Accommodation Staff
- **Preconditions:** The student's own Allocated assignment before check-in; for the decision, a reviewer with the decision grant and scope over the assignment's room.
- **Postconditions:** Approval: the assignment is Cancelled and releases capacity at the effective cancellation. Rejection or withdrawal: the assignment is unchanged. Every request is preserved.
- **Independent test:** File a reasoned request; a second is refused; withdraw; file again; staff rejects without reason; file again; staff approves. Exactly one Cancelled assignment results.
- **Sources:** [RES] `### 2.4 Cancel before check-in or record checkout` · [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [WBS] `2,2.05,`

#### AC-S2-F14-004-01 · Accept one reasoned Pending request per assignment · `implemented`

Given a student's own Allocated assignment with no Pending request, when the student submits a cancellation request with a nonblank reason, then one Pending request is recorded and the assignment and its reservation are unchanged. A blank reason, or a second request while one is Pending, is refused and the existing records are unchanged.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC5] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of RES §5.2 on student cancellation requests. RES assigns its section 5 decisions no BR ID.
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [RES] `| A student submits a second cancellation request, or one with a blank reason. |`

#### AC-S2-F14-004-02 · Accept requests only against the student's own pre-arrival assignment · `implemented`

Given another student's assignment, when a student submits or withdraws a request against it, then the response does not reveal that the assignment exists. Given the student's own CheckedIn, Cancelled or CheckedOut assignment, the request is refused; a resident who wants to leave uses checkout.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Approval:** [DEC5] `### PO-1 accepted acceptance criteria`
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F14-004-03 · Let the student withdraw a Pending request · `implemented`

Given a Pending request, when the student withdraws it, then it becomes Withdrawn and is preserved, the assignment is unchanged and any later decision on it is refused.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC5] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of RES §5.2: a student may withdraw a Pending request. RES assigns its section 5 decisions no BR ID.
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival`

#### AC-S2-F14-004-04 · Decide a request with an optional staff reason · `implemented`

Given a Pending request on an assignment in the reviewer's scope, when staff approves it with or without a reason, then the request records reviewer, decision and time, and the assignment becomes Cancelled and stops reserving capacity from the effective cancellation. When staff rejects it with or without a reason, the assignment stays Allocated, the check-in block is lifted and the student may submit a new reasoned request before check-in.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-07
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [RES] `| Staff approves or rejects a cancellation without a staff reason. |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F14-004-05 · Do not return a cancelled allocation's application to the queue · `implemented`

Given an approved cancellation, when it completes, then the source application and assignment are preserved and the application does not re-enter the unallocated queue.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** RES student cancellation rule together with the 2.04 queue rules of APP §2.4. No BR covers the queue after a cancellation.
- **Sources:** [RES] `**Student cancellation before check-in**` · [APP] `### 2.4 Rank and maintain the allocation queue`

---

### US-S2-F14-005 — Handle no-shows and staff cancellations (P2)

Reservations that were never used stop holding capacity at the agreed boundary, and staff close them with a documented reason.

- **Persona:** Accommodation Staff
- **Preconditions:** An Allocated assignment without check-in, in the staff member's scope.
- **Postconditions:** At the cutoff the reservation stops counting and is listed for review; a staff cancellation records reason, effective and recorded times.
- **Independent test:** An Allocated stay ending 30 June without check-in stops counting at 00:00 on 1 July (Vietnam time) and is listed for review while still Allocated. Staff then cancels it with a reason.
- **Sources:** [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| RES-Q01 |` · [RES] `### 1.4 Assignment states and dates`

#### AC-S2-F14-005-01 · Release a date-only no-show at its cutoff and list it for review · `implemented`

Given an Allocated assignment with expected end date D and no check-in, when the clock reaches 00:00 business time on D + 1, then the assignment stops counting against capacity from that instant, keeps status Allocated and appears in the scoped no-show review list. An open-ended Allocated reservation has no automatic cutoff.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** temporal
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| A date-only reservation ends on 30 June without check-in. |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F14-005-02 · Cancel a documented no-show or unusable assignment · `implemented`

Given an Allocated assignment in scope, when staff records a cancellation with a nonblank reason and an effective time, then the assignment becomes Cancelled and stores the effective and recorded times. If a student request is Pending, the staff cancellation is refused until that request is decided.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** BA decision RES-Q01: scoped staff cancel documented no-shows or unusable assignments with a reason after pending requests are resolved. RES assigns its section 5 decisions no BR ID.
- **Design findings:** DR-07
- **Sources:** [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| RES-Q01 |`

#### AC-S2-F14-005-03 · Keep unavailability, fees and past ends from closing stays implicitly · `implemented`

Given a room that becomes UnderMaintenance, its assignments are not cancelled. A cancelled or no-show reservation records no fee. Given a CheckedIn assignment past its planned end, the stay is neither ended nor cancelled, and a staff cancellation of a CheckedIn assignment is refused.

- **Basis:** BR · **BR:** BR-RM-09 · **Kind:** negative
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** BR-RM-09 covers the UnderMaintenance clause. The other clauses come from BA decisions without a BR ID: RES-Q01 (no no-show fee), S4-9 (an overstaying CheckedIn row stays current) and BIL-Q02 (only CheckedIn nights are billed).
- **Sources:** [RES] `**Staff-initiated cancellation or no-show**` · [ROOM] `| BR-RM-09 |` · [RES] `| RES-Q01 |` · [DEC] `| S4-9 |` · [BIL] `| BIL-Q02 |`

---

### US-S2-F14-006 — Record checkout and keep financial clearance separate (P1)

Accommodation Staff records departure as it actually happens. Capacity is released then, and administrative clearance waits for Finance results and is never inferred from the departure.

- **Persona:** Accommodation Staff
- **Preconditions:** A CheckedIn assignment in the staff member's scope; the staff member holds the checkout grant.
- **Postconditions:** A CheckedOut assignment at the actual departure time, a separate clearance record (pending or final), unchanged financial records.
- **Independent test:** A resident leaves at 09:00 and staff records it at 11:00 while a balance is due. Departure is at 09:00, capacity is released from 09:00 and clearance stays pending.
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [MATRIX] `| Record student checkout |` · [WBS] `2,2.05,` · [DEC2] `### BA-4.`

#### AC-S2-F14-006-01 · Record actual departure and release capacity at its effective time · `implemented`

Given an in-scope CheckedIn assignment, whatever the room's current operational status, when staff records a verified checkout (early with a reason, or at the planned end) with actual departure time t not later than the recording time, then the assignment becomes CheckedOut at t, stores the recording time separately and stops reserving capacity from t, even when t is earlier than the recording time and the student owes money.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** temporal
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-01, DR-03, DR-07
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| A student leaves at 09:00 and staff records it at 11:00 with a balance still due. |` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [ROOM] `| BR-RM-40 |` · [ERD] `### 11.2 Sprint 2 operations`

#### AC-S2-F14-006-02 · Open administrative clearance as pending on departure · `implemented`

Given a recorded checkout, when the finance result is incomplete, a positive posted balance remains on any of the student's dormitory invoices or final charges are unresolved, then a clearance record linked to the departure exists in a pending state. The departure record is unaffected.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** BA decision RES-Q03: departure is recorded at once and financial clearance is evaluated separately. RES assigns its section 5 decisions no BR ID.
- **Design findings:** DR-24
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [BIL] `### 2.4 Adjust issued charges and calculate debt` · [BIL] `## 4 Cross-process handoffs`

#### AC-S2-F14-006-03 · Finalize clearance only on a complete, debt-free finance result · `implemented`

Given a pending clearance, when Finance reports a complete final-charge result and no positive posted balance across all the student's dormitory invoices, then clearance finalizes automatically, with no staff action. Accommodation Staff can read the result but have no command to finalize or hold it. Pending payment claims do not reduce the balance and a credit on another invoice does not offset positive debt.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC18] `## PO acceptance of the S5 acceptance criteria`
- **Basis note:** BA decision RES-Q03 on what holds clearance, with BIL-Q05 for linked finance corrections; relayed answer [DEC3] BA-8 makes finalization automatic. None has a BR ID.
- **Design findings:** DR-32
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [BIL] `| BIL-Q05 |` · [DEC3] `## BA-8.`

#### AC-S2-F14-006-04 · Re-evaluate clearance when Finance records a change · `implemented`

Given a pending clearance, when Finance records a change to the student's posted balances or final charges, then D reads the change from C's cursor feed and evaluates clearance again with the new result; reading the same finance event again changes nothing. A finalized clearance and the departure keep their timestamps.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC18] `## PO acceptance of the S5 acceptance criteria`
- **Basis note:** BA decision RES-Q03: clearance follows the current finance result. Relayed decision [DEC4] C-6 delivers the change through C's cursor feed, read by a scheduled D job. RES assigns its section 5 decisions no BR ID.
- **Design findings:** DR-31
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [DEC4] `| C-6 |`

#### AC-S2-F14-006-05 · Show Accommodation Staff only the clearance information they need · `implemented`

Given an Accommodation Staff member closing a stay in scope, when they read its clearance, then they see only the clearance state (PENDING, FINAL or VOID), the blocking categories (positive posted balance, unresolved final charges, finance result incomplete) and the reference time of the finance result. They see no amount, invoice id, invoice line, payment or other student's financial data, also when the blocking debt belongs to a building outside their scope.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Approval:** [DEC18] `## PO acceptance of the S5 acceptance criteria`
- **Basis note:** BR-AUTH-04 limits the read to the role and scope; the field list is relayed answer [DEC3] BA-9.
- **Design findings:** DR-35
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `**Checkout and financial clearance**` · [BIL] `### 1.2 Actors and access` · [AUTH4] `| BR-AUTH-04 |` · [DEC3] `## BA-9.`

#### AC-S2-F14-006-06 · Never treat checkout as payment · `implemented`

Given any checkout, when it is recorded, then no balance, invoice or payment record is created or changed by 2.05.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** RES checkout and clearance rule and charter §6.3.3; RES-Q03 replaces the WBS wording that debt blocks checkout. No BR ID exists.
- **Sources:** [RES] `**Checkout and financial clearance**` · [CHARTER] `#### 6.3.3 Student check-in and checkout`

#### AC-S2-F14-006-07 · Open a review item when Finance changes a final clearance · `implemented`

Given a final clearance, when Finance reports a change that leaves a positive posted balance or incomplete final charges for the student, then the clearance keeps its final state and timestamps, a review item for the stay appears in the scoped Accommodation Staff work list, and nothing reopens automatically. One finance event raises at most one review item, also when it is read twice.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC18] `## PO acceptance of the S5 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC2] BA-4; the change arrives through C's cursor feed ([DEC4] C-6). No BR ID exists.
- **Design findings:** DR-25, DR-31
- **Sources:** [DEC2] `### BA-4.` · [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [DEC4] `| C-6 |`

#### AC-S2-F14-006-08 · Let staff resolve a clearance review item · `implemented`

Given an open clearance review item for a stay in the staff member's scope, when staff mark it reviewed with an optional note of at most 1000 characters, then the item is resolved with the actor, the time and the note, leaves the open work list and is preserved. The clearance keeps its final state. Resolving an item that is already resolved is refused and changes nothing.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC18] `## PO acceptance of the S5 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC5] G-1 (option A), which says how the review item of [DEC2] BA-4 is closed. No BR ID exists.
- **Design findings:** DR-25
- **Sources:** [DEC5] `### G-1. Nhân viên đóng "mục cần xem lại" sau clearance thế nào?` · [DEC2] `### BA-4.` · [RES] `**Checkout and financial clearance**`

---

### US-S2-F14-007 — Correct residency events with a preserved history (P3)

Scoped staff fix or reverse a wrongly recorded arrival, move, continuation, departure or cancellation without losing what was recorded first, so that billing can reconcile the difference.

- **Persona:** Accommodation Staff
- **Preconditions:** A recorded check-in, transfer, continuation, checkout or cancellation in the staff member's scope.
- **Postconditions:** The corrected value is effective; the original value, reason, actor and time are preserved; any issued-charge impact is handed to 2.06.
- **Independent test:** Correct a checkout from 11:00 to 09:00 with a reason. The history shows both values; a correction that would overfill a room is refused.
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `| RES-Q02 |` · [DEC2] `### BA-3.` · [DEC2] `### BA-6.` · [DEC3] `## BA-10.`

#### AC-S2-F14-007-01 · Correct an event with reason and original values kept · `implemented`

Given a recorded check-in, transfer or checkout in scope, when staff corrects its effective time with a nonblank reason, then the original and corrected values, reason, actor and time are preserved and the effective history uses the corrected value. A correction that would exceed capacity in any interval, or overlap another assignment of the student, is refused with no change.

- **Basis:** BR · **BR:** BR-RM-01 · **Kind:** audit
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-07, DR-10
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `| RES-Q02 |` · [ROOM] `| BR-RM-01 |` · [DEC] `| BQ-11 |`

#### AC-S2-F14-007-02 · Hand a correction affecting issued charges to billing · `implemented`

Given a committed correction or reversal of a residency event, when it commits, then exactly one outcome record identifies the corrected residency fact and its new revision for 2.06. 2.05 changes no charge and does not decide whether issued charges are affected; 2.06 does.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** RES §2.3 and the handoffs in RES and BIL `## 4 Cross-process handoffs`: 2.06 decides the billing effect of a correction. No BR ID exists.
- **Design findings:** DR-14, DR-21
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `## 4 Cross-process handoffs` · [BIL] `## 4 Cross-process handoffs`

#### AC-S2-F14-007-03 · Flag an overstay that conflicts with a future reservation · `implemented`

Given a CheckedIn resident X in room R past the end of X's reservation (AC-S2-F14-001-11), and a later reservation of another student in R that X's continued presence would push over capacity, when the conflict exists, then R is flagged for resolution, new allocations into the conflicting interval are refused and check-in of the conflicting reservation is refused until staff resolve it by checking X out or cancelling the later reservation. X stays visible as present. X's own next reservation is not a conflict; AC-S2-F14-002-07 handles it.

- **Basis:** DECISION · **BR:** none · **Kind:** temporal
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`. Reworded by the BA ([DEC36] D36-3), as Q14-BA-3 promised: staff no longer "transfer the later student", which 003-03 forbids
- **Basis note:** RES §2.3 overstay flag, BA decision S4-9 and relayed BA answer [DEC2] BA-6. No BR ID exists.
- **Design findings:** DR-04, DR-19
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [DEC] `| S4-9 |` · [DEC2] `### BA-6.`

#### AC-S2-F14-007-04 · Reverse a check-in or checkout recorded by mistake · `implemented`

Given a check-in or checkout in scope that was recorded by mistake (wrong student, or the student never arrived or never left), when staff reverse it with a nonblank reason, then the assignment returns to its previous state, the history keeps the original event and the reversal with actor, reason and times, and one outcome record is written. A reversal that would exceed capacity in any interval or overlap another assignment of the student, for example because the released unit was allocated again, is refused with no change; staff then use a transfer or a cancellation. A reversal of an event that a later residency event of the same stay depends on is refused; the later event is reversed first (DR-38). A clearance opened by a reversed checkout is closed as void and kept in history.

- **Basis:** DECISION · **BR:** none · **Kind:** audit
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC2] BA-3, which extends BA decision RES-Q02 on reasoned corrections. No BR ID exists.
- **Design findings:** DR-10, DR-25, DR-38
- **Sources:** [RES] `**Check-in**` · [RES] `| RES-Q02 |` · [DEC2] `### BA-3.` · [DEC] `| BQ-11 |`

#### AC-S2-F14-007-05 · Reverse a cancellation recorded by mistake · `implemented`

Given an assignment in scope that was Cancelled by mistake, through an approved student request or a staff cancellation, when staff reverse the cancellation with a nonblank reason, then the assignment returns to Allocated with its original reservation interval and the application stays allocated. The history keeps the cancellation, the request with its recorded decision, and the reversal with actor, reason and times, and one outcome record is written. A reversal that would exceed capacity in any interval of the restored reservation, or overlap another assignment of the student, is refused with no change.

- **Basis:** DECISION · **BR:** none · **Kind:** audit
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC3] BA-10, which extends [DEC2] BA-3 and BA decision RES-Q02 on reasoned corrections to cancellations. That the request keeps its recorded decision is proposal P-10. No BR ID exists.
- **Design findings:** DR-10, DR-33, DR-38
- **Sources:** [DEC3] `## BA-10.` · [RES] `| RES-Q02 |` · [RES] `**Student cancellation before check-in**` · [DEC] `| BQ-11 |`

#### AC-S2-F14-007-06 · Reverse a transfer recorded by mistake · `implemented`

Given a transfer in scope from R1 to R2 at t that was recorded by mistake, when staff with scope over both rooms reverse it with a nonblank reason, then in one transaction the R1 assignment returns to CheckedIn with its previous expected end, the R2 assignment created by the transfer stops being effective and is kept in history as reversed, and one outcome record is written. The reversal is refused with no change when the R1 assignment would exceed capacity in any interval from t, or when a later residency event of the stay depends on the transfer (DR-38).

- **Basis:** DECISION · **BR:** none · **Kind:** audit
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC3] BA-10, which extends [DEC2] BA-3 and BA decision RES-Q02 to transfers; RES-Q02 also requires scope over both rooms for a transfer. No BR ID exists.
- **Design findings:** DR-10, DR-24, DR-33, DR-38, DM-11
- **Sources:** [DEC3] `## BA-10.` · [RES] `**Transfer**` · [RES] `| RES-Q02 |` · [ROOM] `| BR-RM-01 |`

#### AC-S2-F14-007-07 · Reverse a continuation recorded by mistake · `implemented`

Given a continuation check-in in scope at t that ended assignment P and checked in the next assignment N (AC-S2-F14-002-07) by mistake, when staff reverse it with a nonblank reason, then in one transaction P returns to CheckedIn with its previous expected end, N returns to Allocated, the two assignments no longer share a stay (AC-S2-F14-002-08), the history keeps both records, and one outcome record is written. The reversal is refused with no change when restoring P would exceed capacity in any interval or overlap another assignment of the student, or when a later residency event depends on the continuation (DR-38).

- **Basis:** DECISION · **BR:** none · **Kind:** audit
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed BA answer [DEC3] BA-10 applied to the continuation check-in of [DEC2] BA-2. No BR ID exists.
- **Design findings:** DR-19, DR-24, DR-33, DR-38
- **Sources:** [DEC3] `## BA-10.` · [DEC2] `### BA-2.` · [RES] `| RES-Q02 |` · [DEC] `| BQ-11 |`

---

### US-S2-F14-008 — Let a student read their own assignments (P2)

A student sees their upcoming, current and past assignments and the outcome of their cancellation requests, and nobody else's.

- **Persona:** Student
- **Preconditions:** A signed-in Student account with an approved profile.
- **Postconditions:** Read only; no record changes.
- **Independent test:** A student with one upcoming and one past assignment sees both; another student's assignment is not revealed.
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `| A future allocation is viewed before its start. |` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F14-008-01 · Return only the signed-in student's assignments and requests · `implemented`

Given a signed-in student with an upcoming Allocated assignment and a past one, when they request their assignments, then both are returned with status, room, stay dates and any cancellation request outcome, also when the room has since become Inactive. The upcoming one is marked upcoming and adds no physical occupancy before check-in. No other student's data appears.

- **Basis:** BR · **BR:** BR-AUTH-04, BR-RM-15, BR-RM-40 · **Kind:** security
- **Approval:** [DEC5] `### PO-1 accepted acceptance criteria`
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `| A future allocation is viewed before its start. |` · [AUTH4] `| BR-AUTH-04 |` · [ROOM] `| BR-RM-15 |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F14-008-02 · Hide other students' assignments · `implemented`

Given student S2's assignment identifier, when student S1 requests it, then the response reveals nothing about it, as if it did not exist.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Approval:** [DEC5] `### PO-1 accepted acceptance criteria`
- **Sources:** [RES] `### 1.2 Actors and access` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F14-008-03 · Supply the student's current room with the RES residency definition · `blocked`

Given a student who is CheckedIn past their expected end without a recorded checkout, or who holds an Allocated assignment effective today, when the student-home use case asks accommodation for the student's current room, then accommodation returns the room the student holds under RES §1.4: an overstaying CheckedIn resident still has their room. The home response changes only after the StudentHome contract owner approves the new room state (OPEN-11).

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** integration
- **Blocked by:** OPEN-11
- **Design findings:** DR-05, DR-06
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [DEC] `| S4-9 |` · [ERD] `## 8 Derived values` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F14-008-04 · Show a reversed transfer to the student as reversed · `implemented`

Given a student whose transfer from R1 to R2 was reversed (AC-S2-F14-007-06), when the student lists their assignments, then the R2 assignment is still returned with a reversed status and is never marked upcoming or treated as current, and the R1 assignment is returned as CheckedIn again. No other student's data appears.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed PO answer [DEC5] G-4 (option A), using the reversed state decided by [DEC5] DM-10. No BR ID exists.
- **Design findings:** DR-38, DR-40
- **Sources:** [DEC5] `### G-4. Sinh viên có thấy chỗ ở đã bị hủy bỏ do ghi nhầm không?` · [DEC5] `### DM-10. Cách ghi một chỗ ở bị hủy bỏ do ghi nhầm` · [RES] `### 1.2 Actors and access`

---

### US-S2-F14-009 — Authorize, scope, audit and hand off every operation (P1)

Every 2.05 write and sensitive read is authorized by operation and record scope, audited, and published once to its consumers, without changing Sprint 1 behavior that already ships.

- **Persona:** Accommodation Staff; Student; other staff roles
- **Preconditions:** Any 2.05 request.
- **Postconditions:** Authorized writes are audited and produce one outcome record; refused requests change no business record.
- **Independent test:** Call each command as each role, in and out of building scope, and compare audit and outcome records with the committed changes.
- **Sources:** [MATRIX] `| Allocate a room to a student |` · [ROLES] `## Building-assignment authority and record scope` · [NOT] `### 2.4 Review the trail of sensitive changes` · [AUTH4] `| BR-AUTH-04 |` · [AUTH4] `| BR-AUTH-49 |` · [DEC3] `## L-9.`

#### AC-S2-F14-009-01 · Grant each operation only to its role · `implemented`

Given an account without the Accommodation Staff role (System Administrator, Housing Manager, Finance Staff or Maintenance Staff alone), when it calls any staff 2.05 command, then it is denied with 403. A Student reaches only its own cancellation request, withdrawal and assignment reads. An account holding Accommodation Staff, alone or with other roles, is permitted. An unauthenticated call gets 401 before any business check, and an unsafe call without a valid CSRF token gets 403 CSRF_INVALID.

- **Basis:** BR · **BR:** BR-AUTH-04, BR-AUTH-49 · **Kind:** security
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`
- **Design findings:** DR-12
- **Sources:** [MATRIX] `| Allocate a room to a student |` · [MATRIX] `| Record student check-in |` · [MATRIX] `| Record student checkout |` · [ROLES] `## Decision` · [AUTH4] `| BR-AUTH-04 |` · [AUTH4] `| BR-AUTH-49 |` · [ARCH] `## HTTP and security`

#### AC-S2-F14-009-02 · Restrict Accommodation Staff to assigned buildings without revealing others · `implemented`

Given Accommodation Staff assigned only to building A, when they act on or read an assignment, room, request or clearance in building B, then the response reveals nothing about the B record and nothing changes. A change to their building assignments applies from the next request without signing them out.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Approval:** [DEC9] `## PO acceptance of the S2 and S3 acceptance criteria`
- **Design findings:** DR-13
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `### 2.1 Match a ranked applicant to a room` · [ACC] `### 2.7 Assign or remove Accommodation Staff building access` · [ACC] `### 5.14 Confirmed session behavior for building-scope changes` · [ROLES] `## Building-assignment authority and record scope` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F14-009-03 · Audit every write · `implemented`

Given any successful 2.05 write (allocation, skip record, check-in, transfer, cancellation request, withdrawal or decision, staff cancellation, checkout, correction, clearance change), when it commits, then one audit entry in the same transaction records actor, action, affected records, old and new values, reason when given, and effective and recorded times. A refused write changes no business record and leaves only its REJECTED audit entry.

- **Basis:** DECISION · **BR:** none · **Kind:** audit
- **Approval:** [DEC5] `### PO-1 accepted acceptance criteria`
- **Basis note:** Audit trail of NOT §2.4 and the ERD §1 convention. No BR covers 2.05 audit: BR-AUTH-205 and BR-RM-38 cover account and room operations only.
- **Design findings:** DR-10
- **Sources:** [NOT] `### 2.4 Review the trail of sensitive changes` · [RES] `**Student cancellation before check-in**` · [ERD] `## 1 Conventions`

#### AC-S2-F14-009-04 · Publish each recorded outcome exactly once for downstream consumers · `implemented`

Given a committed allocation, cancellation decision, staff cancellation, transfer, continuation, check-in, checkout, correction or reversal, when it commits, then exactly one outcome record with an event id, outcome, references, revision and effective time is stored in the same transaction, readable through a cursor-based feed by 2.06, 2.08 and occupancy ([DEC2] L-8). A refused or rolled-back command stores none. 2.05 delivers no notification, and a failed notice or a consumer that has not read the feed never blocks or rolls back a 2.05 command.

- **Basis:** DECISION · **BR:** BR-S2-NOT-01 · **Kind:** integration
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Handoffs in RES, BIL and the Sprint 2 overview, delivered through the cursor feed of relayed decision [DEC2] L-8. BR-S2-NOT-01 applies to the last sentence.
- **Readers:** 2.08 reads the cursor feed (C-11). For 2.06 and occupancy, `ResidencyFactsPort` (C-09) and `ResidencyOccupancyQuery` (C-18) satisfy this criterion ([DEC36] D36-1).
- **Design findings:** DR-14, DR-21, DR-30
- **Sources:** [RES] `## 4 Cross-process handoffs` · [NOT] `| Room allocated, transferred or cancelled, or cancellation request decided |` · [BIL] `## 4 Cross-process handoffs` · [S2] `## Shared handoffs` · [DEC2] `### L-8.` · [NOT] `| BA decision: BR-S2-NOT-01 |`

#### AC-S2-F14-009-05 · Keep the Sprint 1 Inactive guard correct with real assignment rows · `implemented`

Given assignment rows written by 2.05 commands instead of Sprint 1 fixtures, when a Housing Manager sets a room Inactive, then the guard gives the results of AC-S1-F04-008-02, 008-10 and 008-11: current or future Allocated rows and every CheckedIn row block; an Allocated no-show past its date-only cutoff, and Cancelled or CheckedOut rows, do not.

- **Basis:** BR · **BR:** BR-RM-06, BR-RM-49 · **Kind:** integration
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Design findings:** DR-04
- **Sources:** [ROOM] `| BR-RM-06 |` · [ROOM] `| BR-RM-49 |` · [DEC] `| S4-9 |` · [ERD] `## 8 Derived values`

#### AC-S2-F14-009-06 · Answer 2.08's scope check for accommodation audit entries · `implemented`

Given an audit entry written by a 2.05 command and an Accommodation Staff member, when 2.08 asks whether the entry is within that staff member's source-process scope, then the answer is yes only when at least one room the entry affects is in the staff member's current building scope, and no otherwise. The answer reveals nothing else about an out-of-scope entry. 2.05 serves no audit-history endpoint of its own.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Approval:** [DEC15] `## PO acceptance of the S4, S6 and 2.08 acceptance criteria`
- **Basis note:** Relayed answer [DEC3] L-9: 2.08 serves the accommodation audit review, and B and D each supply a scope check that 2.08 declares. NOT §2.4 makes accommodation audit history follow source-process permissions. "At least one affected room" is proposal P-11.
- **Design findings:** DR-34
- **Sources:** [MATRIX] `| Review accommodation audit history within source-process scope |` · [NOT] `### 2.4 Review the trail of sensitive changes` · [DEC3] `## L-9.` · [AUTH4] `| BR-AUTH-04 |`

---


### Edge Cases

- **Shared boundary.** A stay ending at instant t releases its unit before another stay starts at t. Intervals are half-open. [RES] `### 1.4 Assignment states and dates`
- **Capacity version change mid-stay.** Split the check at the association change even if the reservations are constant. [ROOM] `| BR-RM-56 |`
- **Date-only versus open-ended end.** A date-only expected end reserves through that business date and stops at 00:00 the next day. An open-ended Allocated reservation continues until cancellation or check-in. A CheckedIn assignment reserves through its expected end date for new allocations and the per-student rule, and the resident stays present until actual checkout ([DEC2] BA-1). Every 2.05 command writes an expected end date; open-ended rows exist only from earlier data (DR-26). [RES] `### 1.4 Assignment states and dates`
- **Continuing resident.** A resident's next stay starts with a continuation check-in that ends the old stay at the same instant ([DEC2] BA-2). The resident's own next reservation is never an overstay conflict.
- **Mistaken event.** A check-in, checkout, cancellation, transfer or continuation recorded by mistake is reversed with a reason, not deleted ([DEC2] BA-3, [DEC3] BA-10). Only an event that no later event of the stay depends on can be reversed (DR-38).
- **Late recording.** A departure at 09:00 recorded at 11:00 releases capacity from 09:00. [RES] `| A student leaves at 09:00 and staff records it at 11:00 with a balance still due. |`
- **Same-day transfer.** Capacity in the target room counts from the move instant, not from 00:00 of that day (DR-03).
- **Type deactivated after allocation.** The reservation stays valid; check-in is allowed while the room is Available. [ROOM] `| BR-RM-52 |` · [ROOM] `| BR-RT-22 |`
- **Pending request at no-show review.** A staff cancellation waits for the student request's decision. [RES] `| RES-Q01 |`
- **Retry of a committed command.** A repeated check-in with identical facts reports already completed; other repeats are refused, never duplicated. [RES] `**Check-in**`
- **Future effective time.** Arrival, move and departure record past or present events. An effective time later than the recording time is refused (Assumption A-1).

## Requirements

### Functional Requirements

| Requirement | Interpretation | AC suffixes |
| --- | --- | --- |
| FR-001 · Ranked allocation | Queue order per room, system-determined skip reasons from a closed list ([DEC3] BA-12), advisory preferences, no gender restriction, exact cutoff checked after the locks, enrollment, account and application recheck | 001-01 to 001-05, 001-12 |
| FR-002 · Room and capacity | Available room with Active effective type; every interval checked against the effective capacity version; one unit per reservation; CheckedIn reserves through its expected end date ([DEC2] BA-1) | 001-06, 001-07, 001-11, 003-02 |
| FR-003 · Student overlap | No overlapping Allocated or CheckedIn assignments per student, also under concurrency | 001-09, 003-02, 007-01 |
| FR-004 · Concurrency and atomicity | One transaction per command, agreed lock order, recheck after locking, no partial state | 001-08, 001-10, 003-05 |
| FR-005 · Check-in | Allocated to CheckedIn within the reservation interval, Available room, no Pending request, idempotent repeat; continuation of a resident's next stay as one move that keeps one stay | 002-01 to 002-08 |
| FR-006 · Transfer | Linked CheckedOut/CheckedIn pair at one instant, from CheckedIn only, both scopes; a revised end may only shorten the stay ([DEC3] BA-11) | 003-01 to 003-05 |
| FR-007 · Cancellation | Student request lifecycle and staff no-show or unusable cancellation with the RES-Q01 cutoff | 004-01 to 004-05, 005-01 to 005-03 |
| FR-008 · Checkout and clearance | Departure at its effective time regardless of room status or debt; separate clearance driven by the 2.06 result and finalized automatically ([DEC3] BA-8); staff see state, blocking categories and reference time only ([DEC3] BA-9); a later finance change after a final clearance opens a review item | 006-01 to 006-07 |
| FR-009 · Time model | Effective and recorded times kept per event; instants in UTC; business dates in `Asia/Ho_Chi_Minh` by default | 001-04, 002-01, 005-01, 006-01, 007-01 |
| FR-010 · Corrections | Reasoned corrections and reversals of check-in, checkout, cancellation, transfer and continuation keep original values and are revalidated; overstay conflicts block the conflicting allocation and arrival | 007-01 to 007-07 |
| FR-011 · Student reads and current room | Own assignments only; current room per RES §1.4 | 008-01 to 008-03 |
| FR-012 · Access, audit, outcomes, regression | Operation grant plus building scope, existence hiding, audit of every write, one outcome record per committed outcome, Sprint 1 Inactive guard unchanged, a scope check for 2.08's audit review | 009-01 to 009-06 |

### Key Entities

- **Room assignment** (accommodation, D). One student's reservation in one room. States Allocated, CheckedIn, CheckedOut, Cancelled. Carries the source application (origin rows only), stay start and expected end, an effective start instant ([DEC2] AR-2), actual arrival and departure, cancellation, the stay it belongs to, and a link to the previous assignment for a transfer or continuation. The Sprint 1 table `room_assignment` exists ([CL]); its extension needs the design gate (OPEN-05).
- **Stay** (D). The chain of assignments joined by transfers and continuations, from first arrival to final departure. Clearance is per stay (DR-24).
- **Reservation interval and residence interval** (derived). Reservation: from the effective start to the earlier of the effective end and 00:00 after the expected end date; used for capacity of new allocations and the per-student rule. Residence: from actual arrival to actual departure; used for occupancy, billing, the current room and the Inactive guard.
- **Cancellation request** (D). Student request on one Allocated assignment: Pending, Withdrawn, Approved, Rejected; at most one Pending per assignment.
- **Allocation skip record** (D). Why a higher-ranked candidate was not chosen for a specific room, as a code from a closed, system-determined list ([DEC3] BA-12).
- **Residency event and correction** (D). Each recorded event, correction and reversal (also of cancellations, transfers and continuations, [DEC3] BA-10) with original and corrected values, reason, actor, effective and recorded times and a revision, readable by 2.06 (DR-10).
- **Clearance record** (D). One per stay; pending, final or void, finalized automatically ([DEC3] BA-8), with the finance result it relied on, and review items raised after it is final.
- **Outcome record** (D). One per committed outcome, read by consumers (OPEN-08).
- **Owned elsewhere.** Application, queue and intake (B, 2.04). Student enrollment and profile (A). Building assignments (A, 2.03). Rooms, types and capacity versions (housing; D adds the room lock under [DEC4] L-13). Balances and final charges (C, 2.06). The accommodation audit review and notices (A, 2.08, [DEC3] L-1 and L-9).

## Integration contracts

Producer and consumer use the assignment's owner letters ([DEC3] L-1): A 2.03 account administration and S2-PLAT-RL (S2-F12) and 2.08 notifications and reports (S2-F17); B 2.04 applications (S2-F13); C 2.06 metering and billing (S2-F15) and 2.07 invoices and payments (S2-F16); D 2.05 allocation and residency (S2-F14, this feature). Cross-owner changes go through a reviewed handoff, never through edits to another owner's internals. All proposed contracts are drafts until their owners approve them. Under [DEC2] L-7, when the producer already depends on the consumer, the consumer declares the interface in its own `contract` package and the producer implements it.

| ID | Contract | Producer → consumer | Existing | Proposed | Approval needed |
| --- | --- | --- | --- | --- | --- |
| C-01 | Candidates in queue order, application revision, allocation closing instant | B → D | none | `AllocationQueue` in [APPC] r1 | B + D + lead (OPEN-01): r2 text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); interfaces on `main` (PR #123, 2026-12-18, [DEC9] Q8-B-1); B's implementation on `main` (PR #194, 2026-12-28) |
| C-02 | Claim the application in the allocating transaction | B → D | none | `AllocationClaim` in [APPC] r1; D asks for the clock read after the lock and an Inactive-account refusal ([DEC2] B-2, B-6) | B + D + lead (OPEN-01): r2 text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); interfaces on `main` (PR #123, 2026-12-18, [DEC9] Q8-B-1); B's implementation on `main` (PR #195, 2026-12-28) |
| C-03 | Student eligibility: Active account, approved profile, enrollment | A → B, D | none | `StudentEligibility`, shared with B, read with locks: `user_account` then `student` `FOR SHARE` ([DEC5] DR-39) | A (OPEN-13) |
| C-04 | Accommodation Staff building scope with a scope revision | A → D | synthetic only | `AccommodationScope`, read per request | A + lead (OPEN-02) |
| C-05 | Operation grants | lead and A → all | `identity.contract.Operation` has ROOM_ALLOCATE, CHECK_IN_RECORD, CHECK_OUT_RECORD | seven added operations in one change with B's and C's ([DEC2] L-4) | lead + A + PO (OPEN-04) |
| C-06 | Room lock and room facts over an interval | housing → D | `housing.contract.RoomReservationProbe` (opposite direction) | `RoomCapacityLock` (DR-07), written by D in housing ([DEC4] L-13) | design accepted ([DEC5] L-17, AR-1); lead reviews the code |
| C-07 | Current room for the student home | D implements, A owns `student.contract.CurrentRoomProvider` | SPI, no implementation | implement with the residence interval (DR-05) | A + D |
| C-08 | HTTP `StudentHome.room` | A → frontend | [F03C] `StudentHome`, AGREED enum `[UNASSIGNED]` | extend (OPEN-11; decided by [DEC5] A-3) | A + frontend lead |
| C-09 | Residency facts for billing, with a billing guard or revisions | D implements `finance.contract.ResidencyFactsPort` → C | interface on `main` (PR #62), declared by C, implemented by `ReadResidencyFactsHandler`; `FinanceBillingGuard` on `main` with its adapter | C's p06 v1 offer; replaces D's earlier `ResidencyHistory` for 2.06 ([DEC2] L-7). D's writes that change billing facts take C's billing guard ([DEC5] C-1) | C + D + lead (OPEN-15, decided); C publishes the guard port |
| C-10 | Financial readiness for clearance and its change signal | C → D (`finance.contract`) | `FinanceReadinessChangeFeed` on `main` (PR #62); `FinancialReadinessQuery` on `main`, agreed and implemented by C (records 29 and 31) | C's `FinancialReadinessQuery` v1 offer; changes reach D through C's cursor feed, read by a scheduled D job ([DEC4] C-6) | C + D + lead (OPEN-03); agreed: [DEC16], records 29 and 31 |
| C-11 | Outcome feed for notices, audit history and occupancy | D → 2.08 (A) and occupancy | none | cursor-based feed with event ids ([DEC2] L-8); declared on `main` as `notification.contract.AccommodationOutcomeFeed` (PR #119); implementation delegated to A ([DEC11] D-2), not delivered | A (OPEN-23) + lead: D drafts the shape, A reviews it ([DEC5] A-4); D reads it for occupancy itself ([DEC4] L-13) |
| C-12 | Inactive guard semantics | D → housing | `RoomReservationProbe`, implemented in S1-F04 | unchanged: a CheckedIn row blocks whatever its dates (residence interval) | housing owner |
| C-13 | Overlap of a student's assignments with an application | D implements → B | none | `AssignmentOverlapProbe` in `application.contract`, replacing [APPC] §6 ([DEC2] L-7) | B + D + lead (OPEN-01): r2 text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); interfaces on `main` (PR #123, 2026-12-18, [DEC9] Q8-B-1); D's implementation on `main` (PR #131, T050) |
| C-14 | Shared per-student lock | platform → B, D | none | advisory transaction lock on a namespace and the student id, after `room` ([DEC2] B-3, AR-2, L-2) | the first of B and D to need it ([DEC4] L-13); design accepted ([DEC5] L-15) |
| C-15 | Scope check for accommodation audit entries | D implements → 2.08 (A) declares it in its own `contract` package ([DEC2] L-7) | none | answers whether a 2.05 audit entry is in a staff member's scope ([DEC3] L-9; proposal P-11); declared on `main` as `notification.contract.AccommodationAuditScope` (PR #119); implemented on `main` by A for D ([DEC11] D-2, PR #168) | A + D + lead (OPEN-23): D drafts, A reviews ([DEC5] A-4) |
| C-17 | Room labels for reads, also of Inactive rooms (008-01) | housing → D | none | `housing.contract.RoomDirectoryQuery`, written by D ([DEC4] L-13; plan research R-18) | design accepted ([DEC5] L-15) |
| C-18 | Residency facts for occupancy | D → occupancy (`accommodation.contract`) | the synthetic source of S1-F05 | `ResidencyOccupancyQuery`, with housing's `RoomInventoryQuery`, both written by D ([DEC5] L-17, plan G-5) | lead review; frontend lead for `source=LIVE` |
| C-16 | Scheduler for polling consumers | platform → D, later 2.08 | none: no `@Scheduled` or `@EnableScheduling` in the backend | added by D as its first consumer ([DEC4] L-13, C-6) | design accepted ([DEC5] L-17) |

## Sprint 1 impact

No Sprint 1 ID, status or wording is changed by this specification. Superseding any of them needs an authorized decision.

| Sprint 1 ID | Current status | Impact | Proposed handling |
| --- | --- | --- | --- |
| AC-S1-F04-009-03 | deferred | Its allocation, check-in and checkout rules are realized by 001-06, 001-07, 001-09, 002-01 and 006-01 | Keep `deferred` with the note "realized by S2-F14" ([DEC2] PO-2; ID per [DEC3] L-1) |
| AC-S1-F05-003-01 to 003-03 | deferred | Production writers and the last-bed race are realized by US-001 to US-003, US-006, 001-08 and 003-05 | Same ([DEC2] PO-2) |
| AC-S1-F05-002-04 | deferred | The own-room lookup needs the 2.05 source (008-03, C-07) | Same ([DEC2] PO-2); D delivers it ([DEC4] L-13) |
| AC-S1-F05-001-01 | blocked | The live report needs C-11 | No change here. D unblocks it by switching the occupancy source ([DEC4] L-13); its status changes only in that PR's registry update |
| AC-S1-F03-006-01 | implemented | Worded on ERD v1 §8 "covering today". Once accommodation supplies a current room, the home returns a state outside the agreed enum (DR-06) | A revises the contract under OPEN-11 before D enables C-07 |
| AC-S1-F03-006-02 | implemented | Must keep holding with real assignment rows | Regression test kept by A; no change |
| AC-S1-F04-005-01, 008-01, 008-02, 008-08, 008-10, 008-11 | implemented | Fixture-based; real rows must give the same results | 009-05 adds the regression; no change to these ACs |
| AC-S1-F02-005-03, 005-05, 005-06 | implemented | New operations (C-05) must keep System Administrator without accommodation grants and keep union semantics | A extends `OperationPermissionsTest` with the new operations |

## Success Criteria

### Measurable Outcomes

1. **SC-001** In repeated contention runs of two or more simultaneous valid requests for one last unit, exactly one allocation succeeds every time and no interval exceeds capacity.
2. **SC-002** Every backend-observable review scenario in [RES] `## 6 Review scenarios` reproduces its expected result.
3. **SC-003** Cross-student and cross-building cases disclose zero records outside the caller's ownership or scope.
4. **SC-004** Each committed write produces exactly one audit entry and each committed outcome exactly one outcome record; refused commands produce no business change and no outcome record.
5. **SC-005** After any sequence of commands, an independent tally of reservations per interval equals the recorded counts and never exceeds the effective capacity.
6. **SC-006** A departure is recorded in every case regardless of debt or room status, and clearance is never final while a positive posted balance or unresolved final charge exists.

## Assumptions

- **A-1 Effective time not in the future.** Arrival, move and departure record events that happened. An effective time later than the recording time is refused. Confirmed ([DEC2] PO-1, answer "A").
- **A-2 Reservation interval.** An allocation reserves from 00:00 business time on its start date. A date-only expected end D reserves until 00:00 on D + 1, also for a CheckedIn assignment ([DEC2] BA-1). A transfer- or continuation-created assignment starts at the move instant. [RES] `### 1.4 Assignment states and dates`
- **A-3 One room per reservation.** Room-level reservations only; no inventoried beds. [DEC] `| Q-06 |` · [RES] `| RES-Q04 |`
- **A-4 Notifications.** 2.05 stores outcomes in a cursor-based feed ([DEC2] L-8). 2.08 (A, [DEC3] L-1) delivers notices, emails and failure queues.
- **A-5 Occupancy.** Switching S1-F05 from its synthetic source to the outcome feed and residency reads is D's change under [DEC4] L-13, reviewed by the lead.

## Open items and blockers

| ID | Question | Owner | Status | Blocks (AC suffixes) |
| --- | --- | --- | --- | --- |
| OPEN-01 | 2.04 contract: queue, claim with edit lock, overlap probe direction. [APPC] r1 exists; B-1 (invert §6), B-4 and B-5 unanswered; D's positions on B-2, B-3 and B-6 relayed. | B + D + lead | DELIVERED 2026-12-28. The lead approves r2 (`specs/013-s2-applications/contracts/allocation-queue.md`, PR #63) with Q8-B-2 ([DEC9] Q8-LD-1), and D agrees ([DEC9] Q8-D-1). `allocationClosesAt` does not change after publication, so the claim does not lock `intake` ([DEC9] Q8-B-2). Interfaces delivered: PR #123, 2026-12-18 ([DEC9] Q8-B-1); D's C-13 on `main` (PR #131). B's implementations of C-01 and C-02 are on `main` since 2026-12-28 (PR #194 for the queue, PR #195 for the claim); `RealQueueAllocationIT` and `CancelledAllocationQueueIT` prove D's side on them | 001-01 to 001-05, 001-12, 004-05 |
| OPEN-02 | Production Accommodation Staff building assignments with a scope revision (2.03 §2.7). | A | DELIVERED on `main` by PR #82 (2026-12-12): `housing.contract.AccommodationScope` with `of` and `lockedOf`, agreed at `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-3. The ACs keep their status until the PO accepts them | 003-04, 009-02 |
| OPEN-03 | 2.06 readiness for clearance, its change signal and the stay identity. | C + D + lead | RESOLVED 2026-12-30: C's query is agreed (records 29 and 31), implemented on `main` and used by S5 (T139). History: agreed in substance ([DEC4] C-6; [DEC5] C-2 to C-4 and C-6); open until C publishes its handoff with the feed to D and the BA-9 categories. On 2026-12-16 the feed is on `main` (PR #62, `FinanceReadinessChangeFeed`), but C's readiness query (C-10) is still not (contracts/dependency-contracts.md §3.1, FC-3). On 2026-12-29 its interface is on `main` (PR #253), PROPOSED and not implemented; D answered its questions ([DEC16]). The stay identity is decided ([DEC5] C-2), so 002-08 no longer waits | 006-02 to 006-05, 006-07, 006-08 |
| OPEN-04 | Permission catalog: seven added operations. | lead + A + PO | DECIDED as one change ([DEC2] L-4); DELIVERED on `main` by PR #69 (2026-12-10, re-applying #61). The ACs keep their status | 006-05, 009-01 |
| OPEN-05 | Design gate G2/G6 for the 2.05 schema. | Architect | RESOLVED: G2 passed for the design and G6 for `cancellation_request` ([DEC5] AR-1). The per-group G6 re-checks for S3 to S6 remain ([design-gate.md](design-gate.md)) | — |
| OPEN-06 | How an enrollment change after allocation is surfaced. | — | RESOLVED: scoped work list ([NOT] §2.1; [DEC2] "Đã tự giải quyết") | — |
| OPEN-07 | Effect of an overstay flag. | — | RESOLVED ([DEC2] BA-6) | — |
| OPEN-08 | Outcome mechanism. | — | RESOLVED: cursor-based feed ([DEC2] L-8); consumer shapes agreed under C-09 and C-11 | — |
| OPEN-09 | Disposition of Sprint 1 deferred ACs realized here. | — | RESOLVED ([DEC2] PO-2) | — |
| OPEN-10 | Reservation horizon of a CheckedIn assignment. | — | RESOLVED ([DEC2] BA-1) | — |
| OPEN-11 | `StudentHome.room` contract change before accommodation supplies a current room. | A + frontend lead | DECIDED ([DEC5] A-3): A adds the values through a reviewed change with a frontend handoff; delivery pending. D's side is implemented and off by default (tasks T140) | 008-03 |
| OPEN-12 | Sprint 2 ID patterns in `trace.py`; afterwards the owner of BR-S2-NOT-01 registers it so 009-04 can list it. | Lead (2.08 owner for the registration) | Checker patch DELIVERED on `main` (PR #45); BR-S2-NOT-01 is registered and `confirmed` (2026-12-30) | registry application; BR link of 009-04 |
| OPEN-13 | Student eligibility contract (Active account, approved profile, enrollment). | A | DELIVERED on `main` by PR #47: `student.contract.StudentEligibility` (A's C-01 r1.1) with the locked read of [DEC5] DR-39, agreed at `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1. The ACs keep their status until the PO accepts them | 001-05, 001-12, 002-06 |
| OPEN-14 | Owners for the housing, occupancy and platform changes that 2.05 needs. | — | RESOLVED: the feature that needs a change makes it under lead review. D does the room lock, the occupancy switch and the scheduler; the first of B and D adds the per-student key ([DEC3] L-1, [DEC4] L-13) | — |
| OPEN-15 | Billing consistency: residency writes take C's billing guard, or C records fact revisions per invoice (DR-21). | C + D + lead | AGREED ([DEC15] Q12-C-1, Q9-C-3, Q15-C-1, Q9-LD-2): `FinanceBillingGuard` v1 is the agreed version, D locks `student` before it, C-09 keys revisions by stay and coverage by student, and C reads one outcome per correction. `ResidencyFactsPort` is implemented. Pending: C's reader, and the map keys of `ReadMonthlyRentHandler` | 007-02 |
| OPEN-16 | Who finalizes clearance (DR-32). | — | RESOLVED: automatically; staff only read ([DEC3] BA-8) | — |
| OPEN-17 | How a finance change reaches D for the clearance recheck (DR-31). | — | RESOLVED: C's cursor feed opened to D and read by a scheduled D job ([DEC4] C-6); C's delivery is tracked under OPEN-03 | — |
| OPEN-18 | Which clearance fields Accommodation Staff may see (DR-35). | — | RESOLVED: state, blocking categories and reference time; no amounts or invoice ids ([DEC3] BA-9) | — |
| OPEN-19 | Whether skip reasons are only system-determined (DR-29). | — | RESOLVED: closed, system-determined list ([DEC3] BA-12) | — |
| OPEN-20 | Which revised end a transfer may set (DR-36). | — | RESOLVED: shortening only ([DEC3] BA-11) | — |
| OPEN-21 | Whether a mistaken cancellation, transfer or continuation can be reversed (DR-33). | — | RESOLVED: yes, with a reason, under the capacity and overlap rule ([DEC3] BA-10); 007-05 to 007-07 added | — |
| OPEN-22 | Who serves the accommodation audit-history review (DR-34). | — | RESOLVED: 2.08 (A) serves it; D supplies a scope check ([DEC3] L-9); 009-06 added | — |
| OPEN-23 | 2.08's contracts with D: the outcome feed's shape for notices and audit history (C-11) and the audit scope check (C-15), declared by A in 2.08's `contract` package. [DEC2] A-4 is unanswered. | A + D + lead | AGREED ([DEC15] Q13-A-2, Q13-A-3): the kind mapping and the record references. C-15 is implemented on `main` (PR #168). C-11 is implemented (T085 to T088) | 009-04 |
| OPEN-24 | Operation for resolving a clearance review item (006-08): a new operation in the L-4 catalog change, or an existing one. [DEC5] G-1 chose the staff action but left this choice to the lead. | Lead (with A and the PO for the catalog) | DECIDED ([DEC15] Q12-LD-3): a new operation `CLEARANCE_REVIEW_RESOLVE` for Accommodation Staff, delivered with S5 | 006-08 |
| OPEN-25 | `AccommodationAuditScope#inScope` receives audit entry ids only, and `platform.audit` had no read by id (`AuditQuery` read by target or by search criteria). D needs each entry's target to find the rooms it affects. | Lead (owner of `platform.audit`) | RESOLVED: `AuditQuery#targetsOf(String domain, Collection<UUID> ids)`, as D proposed, is on `main` (PR #168, 2026-12-25). It returns the target type and id of each entry of that domain; an id of another domain or an unknown id is left out. Q13-LD-1 needs no answer | — |

**Lead actions decided in [DEC5] L-18, all on `main` when checked on 2026-12-23:** constitution §V lock order ([DEC2] L-2), Sprint 2 gate file ([DEC2] L-6), checker patterns (OPEN-12), catalog change (OPEN-04), master changelog with `application/` before `accommodation/` ([DEC3] L-10), a `platform/` changeset creating `btree_gist` ([DEC2] AR-2, [DEC3] L-11), one lock-timeout and retry policy with one contention error code ([DEC3] L-12); review of D's changes in housing, occupancy and platform ([DEC4] L-13). Where each one is: lock order in constitution §V (2.3.0 and 2.4.0, with `assignment_outcome_sequence` last); gate file `backend/docs/reviews/sprint2/04-design-gate.md` with the S2-F14 rows; checker patterns in `trace.py` (PR #45); catalog operations such as `ROOM_ALLOCATE` and `CHECK_IN_RECORD` in `identity.contract.Operation` (PR #69); master changelog with `application/` before `accommodation/`; `platform/003-btree-gist-extension.xml`; `lock_timeout=5000` with `409 CONCURRENT_RETRY` (PR #69). The review of D's housing code (L-13) is done per PR.

Design findings DR-01 to DR-40 (with the data-model points DM-1 to DM-11), their re-evaluation, the design gate and the implementation delta are in [design-review.md](design-review.md); section 4f applies the round-4 answers. The round-2 answers, the questions still open and the reconciliation proposals for other owners' files are in [lead-handoff.md](lead-handoff.md).

## Approval checklist

An AI cannot approve these. Record approver, role and date for each.

- [ ] **Q1** PO: per-AC acceptance. Done for six ACs, relayed 2026-12-06 with no name ([DEC5] PO-1 (1)). The ten ACs that were `draft` in revision 8 are reviewed with their slices ([DEC5] PO-1 (2)). S2 and S3 accepted: 001-01 to 001-12, 009-01 and 009-02 ([DEC9] Q8-BA-1). S4, S6, 009-04 and 009-06 accepted ([DEC15]). S5 accepted ([DEC18]). Still to accept: 008-03.
- [x] **Q2** B + lead: OPEN-01, contracts C-01, C-02, C-13. B-1, B-4 and B-5 answered ([DEC5]). r2 text approved by the lead and D ([DEC9] Q8-LD-1, Q8-D-1); B's interface-only PR merged (#123, 2026-12-18); B's implementations merged (#194 and #195, 2026-12-28).
- [ ] **Q3** A: OPEN-02, OPEN-11, OPEN-13, OPEN-23 and contracts C-03, C-04, C-07, C-08, C-11, C-15. A-3 and A-4 answered ([DEC5]). OPEN-02 and OPEN-13 delivered; A confirms that C-01 r1.1 is final and how D uses the scope ([DEC9] Q8-A-1, Q8-A-2). C-11 and C-15 agreed ([DEC15]). A-5 and G-2 unanswered.
- [ ] **Q4** C: OPEN-03 and contract C-10; OPEN-15 and C-09 agreed ([DEC15]). C-1 to C-4 and C-6 answered ([DEC5]); C-5 pending. C's handoff for C-10 is on `main` (PR #253) and D answered it ([DEC16]); C agreed (record 29) and its implementation is on `main`.
- [X] **Q5** Lead: deliver OPEN-04, OPEN-12, the lock order, the gate file, the changelog order, the `btree_gist` changeset and the timeout policy, promised for 2026-12-06 ([DEC5] L-18); decide OPEN-24. On 2026-12-10, OPEN-04, the changelog order, `btree_gist` and the timeout policy are on `main` by PR #69 (2026-12-10, re-applying #61); OPEN-24 is still open. D's designs in housing and platform are accepted ([DEC5] L-15, L-17). On 2026-12-23 every delivery of this item is on `main`; OPEN-24 stays open as its own row, so the item is ticked.
- [x] **Q6** Architect: G2 for the design review, data model and plan contracts, and G6 for `cancellation_request`, relayed 2026-12-06 ([DEC5] AR-1); no name given. G6 GO for S3, S4 and S6 ([DEC15]) and for S5 ([DEC18]).
- [x] **Q7** BA: OPEN-06, OPEN-07, OPEN-10 and the new questions BA-1 to BA-7, relayed 2026-12-05 ([DEC2]); record approved by the PO, signed 2026-12-05 ([DEC4]); no name given.
- [x] **Q8** PO: OPEN-09, relayed 2026-12-05 ([DEC2] PO-2); record approved by the PO, signed 2026-12-05 ([DEC4]); no name given.
- [x] **Q10** Round 2: BA-8 to BA-12 and L-9 to L-12, and L-1, relayed 2026-12-05 ([DEC3]); record approved by the PO, signed 2026-12-05 ([DEC4]); no name given.
- [x] **Q11** Lead: L-13 and C-6, answered by "PO (lead)" on 2026-12-05 ([DEC4]); no name given.
- [x] **Q12** Round 4: G-1, G-3, G-4, DR-39, DM-10, L-14 to L-18, P-10 and P-11, relayed 2026-12-06 ([DEC5]); no name given.
- [ ] **Q9** Sprint 2 sources locked by PR #43 ([RECON]). The PO reviewed [DEC2] to [DEC4] ([DEC5] K-1), but no lock is in `source-lock.json`. [DEC2] to [DEC5] need an authorized human lock before the registry delta is applied.

## Source-scope exclusions

| Excluded | Reason |
| --- | --- |
| Individual bed rows or bed numbers | [DEC] `| Q-06 |`; [RES] `| RES-Q04 |` |
| Offer acceptance, offer expiry, expired-offer reassignment from the WBS wording | [RES] `### 5.1 Immediate room allocation` |
| Gender-based matching | [RES] `| RES-Q05 |` |
| No-show fee | [RES] `| RES-Q01 |` |
| Refunds, credit reassignment, write-offs | [S2] `### Deferrals and technical refinement` |
| Billing calculation, charge corrections, payment confirmation | 2.06 and 2.07 |
| Notification delivery, email, reminders, failure queues | 2.08, [NOT] `### 2.1 Select events, recipients and content` |
| Application submission, review, ranking, appeals, intake configuration | 2.04 |
| Building-assignment administration | [ACC] `### 2.7 Assign or remove Accommodation Staff building access` |
| "Debt blocks checkout" (WBS wording) | Replaced by [RES] `| RES-Q03 |` |

## Handoff and gap list (outside this assignment)

UI-only expectations. Their source requirements stay as written; nothing here is marked implemented and no task is created for them.

| Need | Source | Owner |
| --- | --- | --- |
| Show the allocation closing instant to students and staff in Vietnam time | [RES] `### 2.1 Match a ranked applicant to a room` | Frontend |
| Explain before application that preferences are advisory | [RES] `### 2.1 Match a ranked applicant to a room` | 2.04 intake text, frontend |
| Student assignment view, upcoming marker, cancellation form and outcome display. HTTP S-1 to S-4 are frozen as v1 ([DEC5] L-14); a reversed status follows in a later revision ([DEC5] G-4) | [RES] `### 1.2 Actors and access` | Frontend |
| Staff work lists for matching, cancellation review, no-show review and clearance | [RES] `### 2.4 Cancel before check-in or record checkout` | Frontend |
| Student notices for allocation, transfer and cancellation outcomes | [NOT] `| Room allocated, transferred or cancelled, or cancellation request decided |` | 2.08 |
| Home page room display beyond `UNASSIGNED` | [F03C] `StudentHome:` | A + frontend (OPEN-11) |
| Staff action to resolve a clearance review item (006-08) | [DEC5] `### G-1. Nhân viên đóng "mục cần xem lại" sau clearance thế nào?` | Frontend |
| Accommodation audit-history screen | [MATRIX] `| Review accommodation audit history within source-process scope |` | 2.08 (A) + frontend |

## Gate status

| Gate | Status |
| --- | --- |
| G1 Source inventory | PASS on `main` (PR #43, [RECON]). [DEC2] to [DEC5] are new source paths awaiting a human lock; the PO reviewed [DEC2] to [DEC4] ([DEC5] K-1) |
| G2 Design gate | PASS, relayed ([DEC5] AR-1 (2)): [design-review.md](design-review.md) r7, `data-model.md` and the plan's contracts. D copies the row into `backend/docs/reviews/sprint2/04-design-gate.md` ([DEC6] Q-LD-7) |
| G3 Registry validates | PASS (structural): the S1 and S2 entries are applied without the lock ([DEC8] Q7-LD-2) and `trace.py validate --strict` passes. The human lock of the S2-F14 records is still open (Q-BA-2, T038) |
| G4 Spec accepted | PARTIAL: S1, S3, S4, S6, 009-04 and 009-06 accepted ([DEC5] PO-1, [DEC9] Q8-BA-1, [DEC15]). 001-06 waits for the status of BR-RM-05 and BR-RM-53. S5 accepted ([DEC18]). 008-03 is not accepted |
| G5 Plan, checklist, tasks, analyze | PASS for S1 ([DEC9] Q8-LD-3, T001), and for S3, S4, S6 and the 2.08 handoffs ([DEC15] Q12-LD-1, Q14-LD-2, Q13-LD-2), after their merge. PASS for S5 ([DEC18] Q17-LD-1) |
| G6 Schema re-check | PASS for `cancellation_request` ([DEC5] AR-1 (1)) and for `accommodation-004` to `017` ([DEC15] Q10-AR-1 to 7, Q14-AR-1, Q14-AR-2, Q15-AR-1), after their merge. A change needs a new changeset. PASS for `accommodation-018` to `020` ([DEC18] Q17-AR-1) |
| G7 to G9 | S1 and C-13 are on `main` with green CI (PRs #79, #95, #131); per-AC status is in the registry. The scope check of 009-06 is on `main` too (PR #168, by A). S3, S4 and S6 are on `main` with green CI since 2026-12-27 (PRs #172 to #174). They merged ahead of the recorded G5, G6 and DTO review ([DEC15]), and of 2.04's implementations, which followed on 2026-12-28 (PRs #194 and #195). S5 follows in PR #260 |

## Source keys

| Key | Repository path |
| --- | --- |
| [RES] | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` |
| [S2] | `backend/docs/ba/Business Process Specification/Sprint_2_Business_Process_Specifications.md` |
| [ROLES] | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` |
| [APP] | `backend/docs/ba/Business Process Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md` |
| [ACC] | `backend/docs/ba/Business Process Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md` |
| [BIL] | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` |
| [NOT] | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` |
| [ROOM] | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` |
| [AUTH4] | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` |
| [CHARTER] | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [DEC] | `backend/docs/reviews/sprint1/01-ba-decisions.md` |
| [ERD] | `backend/docs/design/erd-v1.md` |
| [ARCH] | `backend/docs/architecture.md` |
| [F05] | `specs/005-occupancy-read-access/spec.md` |
| [F03C] | `specs/003-student-accounts/contracts/student-api.yaml` |
| [CL] | `backend/src/main/resources/db/changelog/accommodation/001-room-assignment.xml` |
| [CONST] | `.specify/memory/constitution.md` |
| [DEC2] | `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md` |
| [DEC3] | `backend/docs/reviews/sprint2/02-approval-record-s2-f14.md` |
| [DEC4] | `backend/docs/reviews/sprint2/03-approval-record-s2-f14.md` |
| [DEC5] | `backend/docs/reviews/sprint2/05-approval-record-s2-f14.md` |
| [DEC6] | `backend/docs/reviews/sprint2/15-approval-record-s2-f14.md` |
| [DEC7] | `backend/docs/reviews/sprint2/16-approval-record-s2-f14.md` |
| [RECON] | `backend/docs/reviews/sprint2/00-source-reconciliation.md` |
| [APPC] | `specs/013-s2-applications/contracts/allocation-queue.md` |

[RES]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md
[S2]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md
[ROLES]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Role_Responsibilities_Decision.md
[APP]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md
[ACC]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md
[BIL]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md
[NOT]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md
[ROOM]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_Room_Management_Process_Specification_v0.4.md
[AUTH4]: ../../backend/docs/ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md
[CHARTER]: ../../backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md
[WBS]: ../../backend/docs/DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv
[MATRIX]: ../../backend/docs/ba/access-control-matrix.md
[DEC]: ../../backend/docs/reviews/sprint1/01-ba-decisions.md
[ERD]: ../../backend/docs/design/erd-v1.md
[ARCH]: ../../backend/docs/architecture.md
[F05]: ../005-occupancy-read-access/spec.md
[F03C]: ../003-student-accounts/contracts/student-api.yaml
[CL]: ../../backend/src/main/resources/db/changelog/accommodation/001-room-assignment.xml
[CONST]: ../../.specify/memory/constitution.md
[DEC2]: ../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
[DEC3]: ../../backend/docs/reviews/sprint2/02-approval-record-s2-f14.md
[DEC4]: ../../backend/docs/reviews/sprint2/03-approval-record-s2-f14.md
[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
[DEC7]: ../../backend/docs/reviews/sprint2/16-approval-record-s2-f14.md
[DEC8]: ../../backend/docs/reviews/sprint2/17-approval-record-s2-f14.md
[DEC9]: ../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
[DEC10]: ../../backend/docs/reviews/sprint2/20-approval-record-s2-f14.md
[DEC12]: ../../backend/docs/reviews/sprint2/23-approval-record-s2-f14.md
[DEC13]: ../../backend/docs/reviews/sprint2/24-approval-record-s2-f14.md
[DEC14]: ../../backend/docs/reviews/sprint2/25-approval-record-s2-f14.md
[DEC15]: ../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md
[DEC16]: ../../backend/docs/reviews/sprint2/28-approval-record-s2-f14.md
[DEC17]: ../../backend/docs/reviews/sprint2/32-approval-record-s2-f14.md
[DEC18]: ../../backend/docs/reviews/sprint2/33-approval-record-s2-f14.md
[DEC36]: ../../backend/docs/reviews/sprint2/36-approval-record-s2-closing.md
[DEC11]: ../../backend/docs/reviews/sprint2/22-approval-record-s2-f17.md
[RECON]: ../../backend/docs/reviews/sprint2/00-source-reconciliation.md
[APPC]: ../013-s2-applications/contracts/allocation-queue.md
