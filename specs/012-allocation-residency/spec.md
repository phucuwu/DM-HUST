# S2-F05 — Room allocation and residency lifecycle (backend)

**Feature branch** `docs/s2-f05-spec` · **Created** 2026-12-01 · **Revised** 2026-12-02 (revision 2) · **Feature directory** `specs/012-allocation-residency/`

**Input**: WBS 2.05, "Implement room approval, bed allocation and residency changes", as refined by the Allocation and Residency BSP v0.2. This assignment covers the backend only.

Accommodation Staff allocates a room to the next eligible applicant in the 2.04 ranked queue. The allocation reserves one unit of room capacity at once. Staff then records arrival, moves, pre-arrival cancellations and departures. Administrative financial clearance stays separate from departure. Students, occupancy reporting, billing and notifications all read the same effective residency history.

## Approval status

Two approvals are distinct. Only the first exists.

| Approval | Status | Evidence |
| --- | --- | --- |
| **BA approval of the business process** (BSP v0.2, RES-Q01 to RES-Q05) | CONFIRMED DECISION, 29/11/2026 | [RES] `### 5.3 Approved walkthrough decisions`; [S2] `## Approval record` |
| **Approval of this implementation specification** (US/AC wording, scope, contracts) | **None.** All 47 ACs are `draft` (18) or `blocked` (29). No `approval_ref` exists and none is invented. | Requires the human approvals in [Approval checklist](#approval-checklist) |

BA approval of the process does not make an AC `ready`. Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification.

## Assignment scope (backend only)

In scope: observable server behavior. That means commands, queries, authorization and record scope, persistence invariants, concurrency, time boundaries, audit and outcome records for downstream consumers, verified through backend tests and OpenAPI.

Out of scope: screens, frontend code, mocks, frontend tests and frontend ACs. [Handoff and gap list](#handoff-and-gap-list-outside-this-assignment) records UI-dependent needs with their sources. Existing agreed HTTP contracts stay compatible. A needed change is listed under [Integration contracts](#integration-contracts) with its owner and is not made here.

**Personas.** Accommodation Staff (allocation, residency events, cancellation decisions, corrections), Student (own cancellation request and own reads), and, as denied callers, System Administrator, Housing Manager, Finance Staff and Maintenance Staff without the Accommodation Staff role. [RES] `### 1.2 Actors and access` · [ROLES] `## Decision`

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [RES] Allocation and Residency BSP v0.2 | AUTHORITATIVE for PR-S2-RES-01 to 04; RES-Q01 to Q05 are CONFIRMED DECISIONS | Primary source |
| [S2] Sprint 2 overview, [ROLES] role decision | CONFIRMED DECISION | Role split, handoffs, deferrals |
| [ROOM] Room v0.4: BR-RM-01, 05, 06, 40, 49, 52, 56 | AUTHORITATIVE; registered BRs (BR-RM-05 and BR-RM-56 have registry status `draft`) | Capacity, eligibility, effective dating |
| [AUTH4] Auth v0.4: BR-AUTH-04, BR-AUTH-49 | AUTHORITATIVE; registered BRs | Role and restriction checks |
| [CHARTER] §6.3.2, §6.3.3 | AUTHORITATIVE (charter) | Allocation, check-in, checkout baseline |
| [DEC] Q-06, BQ-11, BQ-29g, Q-15, S4-9 | CONFIRMED DECISION | One unit per reservation, no student overlap, no identity check at check-in, overstay semantics |
| [MATRIX] access-control matrix | CONFIRMED DECISION (owner) | Allocate, check-in and checkout grants only |
| [ERD] ERD v1 §1, §7, §8, §11.2 | PROPOSAL (delegated design); conflicts recorded in [design-review.md](design-review.md) | Lock order, conventions |
| [APP], [ACC], [BIL], [NOT] | Handoff counterparts owned by other assignments | Inputs and outputs only |
| [F05], [F03C], [CL] | Sprint 1 artifacts | Impact analysis only; never rewritten here |

The RES BSP defines no `BR-S2-RES-*` IDs. Its rules table cites existing BR-RM IDs and BA decisions. ACs therefore use those BR IDs where they apply, and basis `DECISION` or `WBS` otherwise. No BR is invented.

## User Scenarios & Testing

Each AC lists its basis, BR IDs, kind, blockers, related design findings ([design-review.md](design-review.md)) and sources. A source is cited as `[KEY] literal locator`. The key resolves to a repository path in [Source keys](#source-keys), and the locator occurs verbatim in that file.

### US-S2-F05-001 — Allocate a room to the next eligible ranked applicant (P1)

Accommodation Staff places approved applicants in suitable rooms in queue order. The reservation counts against capacity at once and the student receives the assignment without an acceptance step.

- **Persona:** Accommodation Staff
- **Preconditions:** An intake with a published allocation closing instant (2.04); an approved, unallocated application in the ranked queue; a STUDYING student; the acting staff member holds the allocation grant and scope over the room.
- **Postconditions:** Success: one Allocated assignment reserving one capacity unit, the application locked and out of the unallocated queue, one outcome record and one audit entry. Failure: no assignment, reservation, queue change or outcome record.
- **Independent test:** One Available room, one Active type of capacity 2, three ranked approved applicants. Allocate twice, then try a third time. The first two succeed in queue order and the third is refused for capacity.
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `### 2.2 Confirm immediate allocation` · [RES] `### 5.1 Immediate room allocation` · [RES] `| RES-Q04 |` · [RES] `| RES-Q05 |` · [CHARTER] `#### 6.3.2 Application review and room allocation` · [WBS] `2,2.05,` · [MATRIX] `| Allocate a room to a student |`

#### AC-S2-F05-001-01 · Allocate immediately and reserve one unit · `blocked`

Given an in-scope Accommodation Staff member, an intake whose allocation closing instant has not passed, the latest approved and unallocated application of a STUDYING student, and a room that satisfies AC-S2-F05-001-06 and 001-07 for the requested stay, when staff confirms the allocation, then in one transaction exactly one Allocated assignment is created for the requested stay. It reserves one capacity unit and references the application, room and stay dates. The application is locked against student edits and leaves the unallocated queue, and one outcome record and one audit entry are written. There is no offer, acceptance step or expiry.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** functional
- **Blocked by:** OPEN-01, DR-07, DR-08
- **Design findings:** DR-07, DR-08
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [RES] `### 5.1 Immediate room allocation` · [RES] `| RES-Q04 |` · [DEC] `| Q-06 |` · [ROOM] `| BR-RM-40 |` · [APP] `### 2.4 Rank and maintain the allocation queue` · [WBS] `2,2.05,`

#### AC-S2-F05-001-02 · Follow queue order per room and record eligibility skips · `blocked`

Given candidates A then B in queue order and a room for which A does not qualify, when staff allocates that room to B with a recorded reason for skipping A, then the allocation succeeds and A keeps their queue position. Without a recorded skip reason, or when A qualifies for that room, the allocation to B is refused and nothing changes. A candidate with no suitable room stays queued until the allocation closing instant.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Blocked by:** OPEN-01
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `| RES-Q05 |` · [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F05-001-03 · Treat preferences as advisory and apply no gender restriction · `blocked`

Given the highest-ranked qualifying candidate, who prefers another room or has no recorded gender, when staff allocates a suitable in-scope room, then the allocation is accepted. Neither the preference nor missing gender data blocks it.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Blocked by:** OPEN-01
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `| RES-Q05 |` · [RES] `| The highest-ranked eligible candidate prefers a different room or has no recorded gender. |`

#### AC-S2-F05-001-04 · Refuse confirmation at or after the published allocation cutoff · `blocked`

Given an intake whose allocation closing instant is T, when staff confirms an otherwise valid allocation one second before T, then it can succeed. At T or later it is refused and nothing changes. Assignments created before T keep their own check-in intervals after T. T is compared as an instant against the server clock.

- **Basis:** DECISION · **BR:** none · **Kind:** temporal
- **Blocked by:** OPEN-01
- **Sources:** [RES] `### 2.1 Match a ranked applicant to a room` · [RES] `| RES-Q05 |` · [RES] `| Allocation confirmation reaches the published cutoff exactly. |` · [APP] `### 1.4 Definitions and dates`

#### AC-S2-F05-001-05 · Recheck enrollment and application currency before allocating · `blocked`

Given a candidate whose enrollment status is not STUDYING, or whose application has since been edited back to review, withdrawn or allocated, when staff confirms an allocation, then it is refused, no assignment or queue change is made and the application is preserved for the 2.04 rules. Two confirmations of the same application never produce two assignments.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Blocked by:** OPEN-01, OPEN-13
- **Design findings:** DR-11
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [RES] `| A candidate stops STUDYING before staff allocates. |` · [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F05-001-06 · Require an Available room with an Active effective type · `blocked`

Given a room that is UnderMaintenance or Inactive, or an Available room whose currently effective type is Inactive, when staff confirms a new allocation into it, then it is refused and nothing is recorded. An Available room with an Active effective type stays eligible even when other periods are fully reserved.

- **Basis:** BR · **BR:** BR-RM-05, BR-RM-52 · **Kind:** negative
- **Blocked by:** DR-07
- **Design findings:** DR-07, DR-18
- **Sources:** [ROOM] `| BR-RM-05 |` · [ROOM] `| BR-RM-52 |` · [ROOM] `#### Room statuses` · [CHARTER] `#### 6.3.2 Application review and room allocation`

#### AC-S2-F05-001-07 · Check capacity across every interval of the stay · `blocked`

Given a requested stay during which existing reservations or the room's effective capacity version change, when staff confirms the allocation, then simultaneous Allocated and CheckedIn reservations are compared with the effective capacity separately in every interval where either changes. The allocation is refused if any interval would exceed it, and the room stays Available. Intervals are half-open: a stay ending at instant t does not overlap one starting at t.

- **Basis:** BR · **BR:** BR-RM-01, BR-RM-40, BR-RM-56 · **Kind:** temporal
- **Blocked by:** DR-07, DR-03
- **Design findings:** DR-03, DR-07, DR-18
- **Sources:** [ROOM] `| BR-RM-01 |` · [ROOM] `| BR-RM-40 |` · [ROOM] `| BR-RM-56 |` · [ROOM] `#### Assignment and occupancy definitions` · [ROOM] `### 2.7 Effective-dated interpretation` · [RES] `### 1.4 Assignment states and dates` · [RES] `| The room is Available but an assigned period is full or a scheduled capacity change makes part of it full. |`

#### AC-S2-F05-001-08 · Let only one competing allocation take the last unit · `blocked`

Given two staff members confirming otherwise valid allocations for the last capacity unit over overlapping periods at the same time, when both commit, then exactly one succeeds and the other is refused after rechecking under the room lock. No interval then exceeds capacity and only one success outcome record exists. A real concurrent PostgreSQL test proves it.

- **Basis:** BR · **BR:** BR-RM-01 · **Kind:** concurrency
- **Blocked by:** DR-07
- **Design findings:** DR-07
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [RES] `| Two allocation attempts compete for the last place. |` · [ROOM] `| BR-RM-01 |` · [ERD] `### 11.2 Sprint 2 operations` · [ARCH] `## Persistence and concurrency`

#### AC-S2-F05-001-09 · Prevent overlapping assignments for one student · `blocked`

Given a student who holds an Allocated or CheckedIn assignment overlapping the requested stay, when staff confirms any allocation for that student, including concurrently with a transfer or another allocation for the same student, then at most one of the overlapping assignments commits and the existing assignment is unchanged.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Blocked by:** DR-02, DR-03
- **Design findings:** DR-02, DR-03
- **Sources:** [DEC] `| BQ-11 |` · [CHARTER] `#### 6.3.2 Application review and room allocation` · [RES] `## 3 Business rules` · [ERD] `## 7 Constraints the diagrams cannot show`

#### AC-S2-F05-001-10 · Leave no trace of a failed allocation · `draft`

Given any refused, stale or failed allocation attempt, when it ends, then there is no assignment, no capacity reservation, no queue or application change and no success outcome record. Only the REJECTED audit entry written after rollback remains.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [RES] `### 2.2 Confirm immediate allocation` · [ERD] `## 1 Conventions`

#### AC-S2-F05-001-11 · Count a CheckedIn reservation over the decided horizon · `blocked`

Given a room whose CheckedIn resident has expected end E and no recorded checkout, when staff confirms a new allocation for a stay starting after E, or for the resident's own next application, then the resident's reservation is counted over the horizon the BA chooses under OPEN-10: either until actual checkout, or through E for future intervals with any overstay flagged under AC-S2-F05-007-03.

- **Basis:** BR · **BR:** BR-RM-01, BR-RM-40 · **Kind:** temporal
- **Blocked by:** OPEN-10
- **Design findings:** DR-04
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `### 2.3 Record check-in or a transfer` · [DEC] `| S4-9 |` · [ROOM] `| BR-RM-40 |`

---

### US-S2-F05-002 — Record a student's check-in (P1)

When a student arrives, Accommodation Staff turns the reservation into residence without losing the reserved unit. Check-in stays blocked when the stay or the room is not usable.

- **Persona:** Accommodation Staff
- **Preconditions:** An Allocated assignment in the staff member's scope; the staff member holds the check-in grant.
- **Postconditions:** Success: the same assignment is CheckedIn with actual arrival and recording times; its reservation is unchanged. Failure: the assignment and any cancellation request are unchanged.
- **Independent test:** Seed an Allocated assignment. Check in, then repeat the same check-in. The status is CheckedIn once, the reservation count is unchanged and the repeat reports already completed.
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `**Check-in**` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [WBS] `2,2.05,` · [MATRIX] `| Record student check-in |`

#### AC-S2-F05-002-01 · Move a valid Allocated assignment to CheckedIn · `blocked`

Given an in-scope Allocated assignment whose reservation interval contains actual arrival time t, with t not later than the recording time, no Pending cancellation request and an Available room, when staff records check-in, then the same assignment becomes CheckedIn, keeps its capacity reservation and stores t and the recording time separately. No identity check beyond the approved student profile is required.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** functional
- **Blocked by:** DR-07
- **Design findings:** DR-07, DR-10
- **Sources:** [RES] `**Check-in**` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [DEC] `| BQ-29g |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F05-002-02 · Treat a repeated check-in as already completed · `draft`

Given an assignment already CheckedIn at time t, when the same check-in at t is recorded again, then the response reports it as already completed and nothing changes. A repeat with a different arrival time is refused as a conflict and referred to correction (US-S2-F05-007).

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Sources:** [RES] `**Check-in**`

#### AC-S2-F05-002-03 · Block check-in while a cancellation request is Pending · `draft`

Given an Allocated assignment with a Pending student cancellation request, when staff records check-in, then it is refused and both records are unchanged. After the student withdraws or staff rejects the request, check-in can succeed. After approval the assignment is Cancelled and cannot be checked in.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [RES] `**Check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [RES] `| The student arrives with a Pending cancellation request. |`

#### AC-S2-F05-002-04 · Block check-in to an unavailable room without cancelling the stay · `blocked`

Given a valid Allocated assignment whose room is UnderMaintenance or Inactive, when staff records check-in, then it is refused and the assignment and its reservation remain. Given instead that only the room's effective type became Inactive after allocation, check-in succeeds.

- **Basis:** BR · **BR:** BR-RM-52 · **Kind:** negative
- **Blocked by:** DR-01, DR-07
- **Design findings:** DR-01, DR-07
- **Sources:** [RES] `**Check-in**` · [RES] `| The type becomes Inactive after a valid allocation, or the room becomes UnderMaintenance. |` · [ROOM] `| BR-RM-52 |` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [ERD] `### 11.2 Sprint 2 operations`

#### AC-S2-F05-002-05 · Refuse arrival outside the reservation interval · `draft`

Given an Allocated assignment, when staff records an arrival before its start, or at or after the date-only cutoff (00:00 business time on the day after the expected end), then check-in is refused and the assignment is unchanged. A late arrival before the cutoff is accepted. An open-ended reservation has no cutoff.

- **Basis:** DECISION · **BR:** none · **Kind:** temporal
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `**Check-in**` · [RES] `| RES-Q01 |`

#### AC-S2-F05-002-06 · Keep check-in available after a post-allocation enrollment change · `blocked`

Given an otherwise valid Allocated assignment whose student changed away from STUDYING after allocation, when staff records check-in, then it succeeds and the assignment is surfaced for scoped staff review in the way decided under OPEN-06.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Blocked by:** OPEN-06, OPEN-13
- **Sources:** [RES] `**Check-in**` · [RES] `| RES-Q02 |`

---

### US-S2-F05-003 — Transfer a resident between rooms atomically (P2)

Accommodation Staff records an authorized move so that the resident has exactly one effective room at every instant, and billing and occupancy see one linked pair of events.

- **Persona:** Accommodation Staff
- **Preconditions:** A CheckedIn assignment; the staff member holds the transfer grant and scope over both rooms.
- **Postconditions:** Success: a CheckedOut source assignment and a linked CheckedIn target assignment at the same instant. Failure: the source assignment and reservation are unchanged.
- **Independent test:** Move a CheckedIn resident from R1 to R2 at instant t. One CheckedOut (transfer) ends at t and one linked CheckedIn starts at t. A variant into a full room leaves R1 unchanged.
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `**Transfer**` · [RES] `| RES-Q02 |` · [WBS] `2,2.05,`

#### AC-S2-F05-003-01 · Record both sides of a move at one instant · `blocked`

Given an in-scope CheckedIn assignment in R1 and a valid target R2, when staff records a transfer with actual move time t and a nonblank reason, then in one transaction the R1 assignment becomes CheckedOut at t with reason transfer and a new CheckedIn assignment in R2 starting exactly at t is created and linked to it. The planned end carries over unless staff gives a valid revised end. The student never holds zero or two effective rooms, and R2 counts the resident from t, not from the start of t's day.

- **Basis:** WBS · **BR:** none · **Kind:** functional
- **Blocked by:** DR-03
- **Design findings:** DR-03, DR-11
- **Sources:** [RES] `**Transfer**` · [RES] `## 3 Business rules` · [ROOM] `#### Assignment and occupancy definitions` · [WBS] `2,2.05,`

#### AC-S2-F05-003-02 · Validate the target before changing anything · `blocked`

Given a target room that is not Available, has an Inactive effective type, lacks capacity anywhere in the resulting stay, or would overlap another assignment of the same student, when staff records the transfer, then it is refused and the source assignment and reservation are unchanged.

- **Basis:** BR · **BR:** BR-RM-01, BR-RM-52, BR-RM-56 · **Kind:** negative
- **Blocked by:** DR-07, DR-02
- **Design findings:** DR-02, DR-07, DR-18
- **Sources:** [RES] `**Transfer**` · [RES] `| A move to another building fails its scope or capacity check. |` · [ROOM] `| BR-RM-01 |` · [ROOM] `| BR-RM-52 |` · [ROOM] `| BR-RM-56 |` · [DEC] `| BQ-11 |`

#### AC-S2-F05-003-03 · Transfer only from CheckedIn · `draft`

Given an Allocated, Cancelled or CheckedOut assignment, when staff requests a transfer from it, then the request is refused and nothing changes.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [RES] `**Transfer**`

#### AC-S2-F05-003-04 · Require authority over both rooms · `blocked`

Given a staff member whose building scope covers only one of R1 and R2, when they record a transfer, then it is refused without revealing the out-of-scope room and nothing changes.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Blocked by:** OPEN-02
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `**Transfer**` · [RES] `| RES-Q02 |` · [ACC] `### 2.7 Assign or remove Accommodation Staff building access` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F05-003-05 · Serialize moves and allocations that compete for capacity · `blocked`

Given two moves in opposite directions between the same rooms, or a move and an allocation competing for the last unit, when they run concurrently, then the rooms are locked in ascending id order, each operation rechecks after locking, committed state never exceeds capacity and a failed operation leaves no partial change. A real concurrent PostgreSQL test proves it.

- **Basis:** BR · **BR:** BR-RM-01 · **Kind:** concurrency
- **Blocked by:** DR-07, DR-02
- **Design findings:** DR-02, DR-07, DR-09
- **Sources:** [ERD] `### 11.2 Sprint 2 operations` · [ARCH] `## Persistence and concurrency` · [ROOM] `| BR-RM-01 |` · [WBS] `2,2.05,`

---

### US-S2-F05-004 — Request, withdraw and decide a pre-arrival cancellation (P1)

A student who no longer wants an allocated room asks to cancel before arrival. The reservation holds until staff decides, and nothing is lost if the student withdraws.

- **Persona:** Student; Accommodation Staff
- **Preconditions:** The student's own Allocated assignment before check-in; for the decision, a reviewer with the decision grant and scope over the assignment's room.
- **Postconditions:** Approval: the assignment is Cancelled and releases capacity at the effective cancellation. Rejection or withdrawal: the assignment is unchanged. Every request is preserved.
- **Independent test:** File a reasoned request; a second is refused; withdraw; file again; staff rejects without reason; file again; staff approves. Exactly one Cancelled assignment results.
- **Sources:** [RES] `### 2.4 Cancel before check-in or record checkout` · [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [WBS] `2,2.05,`

#### AC-S2-F05-004-01 · Accept one reasoned Pending request per assignment · `draft`

Given a student's own Allocated assignment with no Pending request, when the student submits a cancellation request with a nonblank reason, then one Pending request is recorded and the assignment and its reservation are unchanged. A blank reason, or a second request while one is Pending, is refused and the existing records are unchanged.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [RES] `| A student submits a second cancellation request, or one with a blank reason. |`

#### AC-S2-F05-004-02 · Accept requests only against the student's own pre-arrival assignment · `draft`

Given another student's assignment, when a student submits or withdraws a request against it, then the response does not reveal that the assignment exists. Given the student's own CheckedIn, Cancelled or CheckedOut assignment, the request is refused; a resident who wants to leave uses checkout.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F05-004-03 · Let the student withdraw a Pending request · `draft`

Given a Pending request, when the student withdraws it, then it becomes Withdrawn and is preserved, the assignment is unchanged and any later decision on it is refused.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival`

#### AC-S2-F05-004-04 · Decide a request with an optional staff reason · `draft`

Given a Pending request on an assignment in the reviewer's scope, when staff approves it with or without a reason, then the request records reviewer, decision and time, and the assignment becomes Cancelled and stops reserving capacity from the effective cancellation. When staff rejects it with or without a reason, the assignment stays Allocated, the check-in block is lifted and the student may submit a new reasoned request before check-in.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** functional
- **Sources:** [RES] `**Student cancellation before check-in**` · [RES] `### 5.2 Student request to cancel before arrival` · [RES] `| Staff approves or rejects a cancellation without a staff reason. |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F05-004-05 · Do not return a cancelled allocation's application to the queue · `blocked`

Given an approved cancellation, when it completes, then the source application and assignment are preserved and the application does not re-enter the unallocated queue.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Blocked by:** OPEN-01
- **Sources:** [RES] `**Student cancellation before check-in**` · [APP] `### 2.4 Rank and maintain the allocation queue`

---

### US-S2-F05-005 — Handle no-shows and staff cancellations (P2)

Reservations that were never used stop holding capacity at the agreed boundary, and staff close them with a documented reason.

- **Persona:** Accommodation Staff
- **Preconditions:** An Allocated assignment without check-in, in the staff member's scope.
- **Postconditions:** At the cutoff the reservation stops counting and is listed for review; a staff cancellation records reason, effective and recorded times.
- **Independent test:** An Allocated stay ending 30 June without check-in stops counting at 00:00 on 1 July (Vietnam time) and is listed for review while still Allocated. Staff then cancels it with a reason.
- **Sources:** [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| RES-Q01 |` · [RES] `### 1.4 Assignment states and dates`

#### AC-S2-F05-005-01 · Release a date-only no-show at its cutoff and list it for review · `draft`

Given an Allocated assignment with expected end date D and no check-in, when the clock reaches 00:00 business time on D + 1, then the assignment stops counting against capacity from that instant, keeps status Allocated and appears in the scoped no-show review list. An open-ended Allocated reservation has no automatic cutoff.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** temporal
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| A date-only reservation ends on 30 June without check-in. |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F05-005-02 · Cancel a documented no-show or unusable assignment · `draft`

Given an Allocated assignment in scope, when staff records a cancellation with a nonblank reason and an effective time, then the assignment becomes Cancelled and stores the effective and recorded times. If a student request is Pending, the staff cancellation is refused until that request is decided.

- **Basis:** DECISION · **BR:** none · **Kind:** functional
- **Sources:** [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| RES-Q01 |`

#### AC-S2-F05-005-03 · Keep unavailability, fees and past ends from closing stays implicitly · `draft`

Given a room that becomes UnderMaintenance, its assignments are not cancelled. A cancelled or no-show reservation records no fee. Given a CheckedIn assignment past its planned end, the stay is neither ended nor cancelled, and a staff cancellation of a CheckedIn assignment is refused.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [RES] `**Staff-initiated cancellation or no-show**` · [RES] `| RES-Q01 |` · [DEC] `| S4-9 |` · [BIL] `| BIL-Q02 |`

---

### US-S2-F05-006 — Record checkout and keep financial clearance separate (P1)

Accommodation Staff records departure as it actually happens. Capacity is released then, and administrative clearance waits for Finance results and is never inferred from the departure.

- **Persona:** Accommodation Staff
- **Preconditions:** A CheckedIn assignment in the staff member's scope; the staff member holds the checkout grant.
- **Postconditions:** A CheckedOut assignment at the actual departure time, a separate clearance record (pending or final), unchanged financial records.
- **Independent test:** A resident leaves at 09:00 and staff records it at 11:00 while a balance is due. Departure is at 09:00, capacity is released from 09:00 and clearance stays pending.
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [MATRIX] `| Record student checkout |` · [WBS] `2,2.05,`

#### AC-S2-F05-006-01 · Record actual departure and release capacity at its effective time · `blocked`

Given an in-scope CheckedIn assignment, whatever the room's current operational status, when staff records a verified checkout (early with a reason, or at the planned end) with actual departure time t not later than the recording time, then the assignment becomes CheckedOut at t, stores the recording time separately and stops reserving capacity from t, even when t is earlier than the recording time and the student owes money.

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** temporal
- **Blocked by:** DR-01
- **Design findings:** DR-01, DR-03
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| A student leaves at 09:00 and staff records it at 11:00 with a balance still due. |` · [CHARTER] `#### 6.3.3 Student check-in and checkout` · [ROOM] `| BR-RM-40 |` · [ERD] `### 11.2 Sprint 2 operations`

#### AC-S2-F05-006-02 · Open administrative clearance as pending on departure · `blocked`

Given a recorded checkout, when the finance result is incomplete, a positive posted balance remains on any of the student's dormitory invoices or final charges are unresolved, then a clearance record linked to the departure exists in a pending state. The departure record is unaffected.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Blocked by:** OPEN-03
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [BIL] `### 2.4 Adjust issued charges and calculate debt` · [BIL] `## 4 Cross-process handoffs`

#### AC-S2-F05-006-03 · Finalize clearance only on a complete, debt-free finance result · `blocked`

Given a pending clearance, when Finance reports a complete final-charge result and no positive posted balance across all the student's dormitory invoices, then clearance finalizes. Pending payment claims do not reduce the balance and a credit on another invoice does not offset positive debt.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Blocked by:** OPEN-03
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |` · [BIL] `| BIL-Q05 |`

#### AC-S2-F05-006-04 · Re-evaluate clearance when Finance records a change · `blocked`

Given a pending clearance, when Finance records a change to the student's posted balances or final charges, then clearance is evaluated again with the new result. A finalized clearance and the departure keep their timestamps.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Blocked by:** OPEN-03
- **Sources:** [RES] `**Checkout and financial clearance**` · [RES] `| RES-Q03 |`

#### AC-S2-F05-006-05 · Show Accommodation Staff only the clearance information they need · `blocked`

Given an Accommodation Staff member closing a stay in scope, when they read its clearance, then they see the clearance state and whether debt or final charges block it, without invoice lines, payments or other students' financial data.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Blocked by:** OPEN-03, OPEN-04
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `**Checkout and financial clearance**` · [BIL] `### 1.2 Actors and access` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F05-006-06 · Never treat checkout as payment · `draft`

Given any checkout, when it is recorded, then no balance, invoice or payment record is created or changed by 2.05.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [RES] `**Checkout and financial clearance**` · [CHARTER] `#### 6.3.3 Student check-in and checkout`

---

### US-S2-F05-007 — Correct residency events with a preserved history (P3)

Scoped staff fix a wrongly recorded arrival, move or departure without losing what was recorded first, so that billing can reconcile the difference.

- **Persona:** Accommodation Staff
- **Preconditions:** A recorded check-in, transfer or checkout in the staff member's scope.
- **Postconditions:** The corrected value is effective; the original value, reason, actor and time are preserved; any issued-charge impact is handed to 2.06.
- **Independent test:** Correct a checkout from 11:00 to 09:00 with a reason. The history shows both values; a correction that would overfill a room is refused.
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `| RES-Q02 |`

#### AC-S2-F05-007-01 · Correct an event with reason and original values kept · `draft`

Given a recorded check-in, transfer or checkout in scope, when staff corrects its effective time with a nonblank reason, then the original and corrected values, reason, actor and time are preserved and the effective history uses the corrected value. A correction that would exceed capacity in any interval, or overlap another assignment of the student, is refused with no change.

- **Basis:** BR · **BR:** BR-RM-01 · **Kind:** audit
- **Design findings:** DR-10
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `| RES-Q02 |` · [ROOM] `| BR-RM-01 |` · [DEC] `| BQ-11 |`

#### AC-S2-F05-007-02 · Hand a correction affecting issued charges to billing · `blocked`

Given a correction that changes nights in a month with issued charges, when it is recorded, then exactly one outcome record identifies the corrected residency fact for 2.06. 2.05 changes no charge.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Blocked by:** OPEN-08
- **Design findings:** DR-14
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [RES] `## 4 Cross-process handoffs` · [BIL] `## 4 Cross-process handoffs`

#### AC-S2-F05-007-03 · Flag an overstay that conflicts with a future reservation · `blocked`

Given a CheckedIn resident past their planned end and a later reservation in the same room that the overstay would push over capacity, when the conflict exists, then the room is flagged for resolution with the effect decided under OPEN-07. The continuing resident stays visible as present.

- **Basis:** DECISION · **BR:** none · **Kind:** temporal
- **Blocked by:** OPEN-07, OPEN-10
- **Design findings:** DR-04
- **Sources:** [RES] `### 2.3 Record check-in or a transfer` · [DEC] `| S4-9 |`

---

### US-S2-F05-008 — Let a student read their own assignments (P2)

A student sees their upcoming, current and past assignments and the outcome of their cancellation requests, and nobody else's.

- **Persona:** Student
- **Preconditions:** A signed-in Student account with an approved profile.
- **Postconditions:** Read only; no record changes.
- **Independent test:** A student with one upcoming and one past assignment sees both; another student's assignment is not revealed.
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `| A future allocation is viewed before its start. |` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F05-008-01 · Return only the signed-in student's assignments and requests · `draft`

Given a signed-in student with an upcoming Allocated assignment and a past one, when they request their assignments, then both are returned with status, room, stay dates and any cancellation request outcome. The upcoming one is marked upcoming and adds no physical occupancy before check-in. No other student's data appears.

- **Basis:** BR · **BR:** BR-AUTH-04, BR-RM-40 · **Kind:** security
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `| A future allocation is viewed before its start. |` · [AUTH4] `| BR-AUTH-04 |` · [ROOM] `| BR-RM-40 |`

#### AC-S2-F05-008-02 · Hide other students' assignments · `draft`

Given student S2's assignment identifier, when student S1 requests it, then the response reveals nothing about it, as if it did not exist.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Sources:** [RES] `### 1.2 Actors and access` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F05-008-03 · Supply the student's current room with the RES residency definition · `blocked`

Given a student who is CheckedIn past their expected end without a recorded checkout, or who holds an Allocated assignment effective today, when the student-home use case asks accommodation for the student's current room, then accommodation returns the room the student holds under RES §1.4: an overstaying CheckedIn resident still has their room. The home response changes only after the StudentHome contract owner approves the new room state (OPEN-11).

- **Basis:** BR · **BR:** BR-RM-40 · **Kind:** integration
- **Blocked by:** OPEN-11
- **Design findings:** DR-05, DR-06
- **Sources:** [RES] `### 1.4 Assignment states and dates` · [DEC] `| S4-9 |` · [ERD] `## 8 Derived values` · [ROOM] `| BR-RM-40 |`

---

### US-S2-F05-009 — Authorize, scope, audit and hand off every operation (P1)

Every 2.05 write and sensitive read is authorized by operation and record scope, audited, and published once to its consumers, without changing Sprint 1 behavior that already ships.

- **Persona:** Accommodation Staff; Student; other staff roles
- **Preconditions:** Any 2.05 request.
- **Postconditions:** Authorized writes are audited and produce one outcome record; refused requests change no business record.
- **Independent test:** Call each command as each role, in and out of building scope, and compare audit and outcome records with the committed changes.
- **Sources:** [MATRIX] `| Allocate a room to a student |` · [ROLES] `## Building-assignment authority and record scope` · [NOT] `### 2.4 Review the trail of sensitive changes` · [AUTH4] `| BR-AUTH-04 |` · [AUTH4] `| BR-AUTH-49 |`

#### AC-S2-F05-009-01 · Grant each operation only to its role · `blocked`

Given an account without the Accommodation Staff role (System Administrator, Housing Manager, Finance Staff or Maintenance Staff alone), when it calls any staff 2.05 command, then it is denied with 403. A Student reaches only its own cancellation request, withdrawal and assignment reads. An account holding Accommodation Staff, alone or with other roles, is permitted. An unauthenticated call gets 401 before any business check, and an unsafe call without a valid CSRF token gets 403 CSRF_INVALID.

- **Basis:** BR · **BR:** BR-AUTH-04, BR-AUTH-49 · **Kind:** security
- **Blocked by:** OPEN-04
- **Design findings:** DR-12
- **Sources:** [MATRIX] `| Allocate a room to a student |` · [MATRIX] `| Record student check-in |` · [MATRIX] `| Record student checkout |` · [ROLES] `## Decision` · [AUTH4] `| BR-AUTH-04 |` · [AUTH4] `| BR-AUTH-49 |` · [ARCH] `## HTTP and security`

#### AC-S2-F05-009-02 · Restrict Accommodation Staff to assigned buildings without revealing others · `blocked`

Given Accommodation Staff assigned only to building A, when they act on or read an assignment, room, request or clearance in building B, then the response reveals nothing about the B record and nothing changes. A change to their building assignments applies from the next request without signing them out.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Kind:** security
- **Blocked by:** OPEN-02
- **Design findings:** DR-13
- **Sources:** [RES] `### 1.2 Actors and access` · [RES] `### 2.1 Match a ranked applicant to a room` · [ACC] `### 2.7 Assign or remove Accommodation Staff building access` · [ACC] `### 5.14 Confirmed session behavior for building-scope changes` · [ROLES] `## Building-assignment authority and record scope` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F05-009-03 · Audit every write · `draft`

Given any successful 2.05 write (allocation, skip record, check-in, transfer, cancellation request, withdrawal or decision, staff cancellation, checkout, correction, clearance change), when it commits, then one audit entry in the same transaction records actor, action, affected records, old and new values, reason when given, and effective and recorded times. A refused write changes no business record and leaves only its REJECTED audit entry.

- **Basis:** DECISION · **BR:** none · **Kind:** audit
- **Design findings:** DR-10
- **Sources:** [NOT] `### 2.4 Review the trail of sensitive changes` · [RES] `**Student cancellation before check-in**` · [ERD] `## 1 Conventions`

#### AC-S2-F05-009-04 · Publish each recorded outcome exactly once for downstream consumers · `blocked`

Given a committed allocation, cancellation decision, staff cancellation, transfer, check-in, checkout or correction, when it commits, then exactly one outcome record with outcome, references and effective time is stored in the same transaction for 2.06, 2.08 and occupancy to consume. A refused or rolled-back command stores none. 2.05 delivers no notification.

- **Basis:** DECISION · **BR:** none · **Kind:** integration
- **Blocked by:** OPEN-08
- **Design findings:** DR-14
- **Sources:** [RES] `## 4 Cross-process handoffs` · [NOT] `| Room allocated, transferred or cancelled, or cancellation request decided |` · [BIL] `## 4 Cross-process handoffs` · [S2] `## Shared handoffs`

#### AC-S2-F05-009-05 · Keep the Sprint 1 Inactive guard correct with real assignment rows · `draft`

Given assignment rows written by 2.05 commands instead of Sprint 1 fixtures, when a Housing Manager sets a room Inactive, then the guard gives the results of AC-S1-F04-008-02, 008-10 and 008-11: current or future Allocated rows and every CheckedIn row block; an Allocated no-show past its date-only cutoff, and Cancelled or CheckedOut rows, do not.

- **Basis:** BR · **BR:** BR-RM-06, BR-RM-49 · **Kind:** integration
- **Design findings:** DR-04
- **Sources:** [ROOM] `| BR-RM-06 |` · [ROOM] `| BR-RM-49 |` · [DEC] `| S4-9 |` · [ERD] `## 8 Derived values`

---


### Edge Cases

- **Shared boundary.** A stay ending at instant t releases its unit before another stay starts at t. Intervals are half-open. [RES] `### 1.4 Assignment states and dates`
- **Capacity version change mid-stay.** Split the check at the association change even if the reservations are constant. [ROOM] `| BR-RM-56 |`
- **Date-only versus open-ended end.** A date-only expected end reserves through that business date and stops at 00:00 the next day. An open-ended Allocated reservation continues until cancellation or check-in. CheckedIn continues until actual checkout, subject to OPEN-10 for future intervals. [RES] `### 1.4 Assignment states and dates`
- **Late recording.** A departure at 09:00 recorded at 11:00 releases capacity from 09:00. [RES] `| A student leaves at 09:00 and staff records it at 11:00 with a balance still due. |`
- **Same-day transfer.** Capacity in the target room counts from the move instant, not from 00:00 of that day (DR-03).
- **Type deactivated after allocation.** The reservation stays valid; check-in is allowed while the room is Available. [ROOM] `| BR-RM-52 |`
- **Pending request at no-show review.** A staff cancellation waits for the student request's decision. [RES] `| RES-Q01 |`
- **Retry of a committed command.** A repeated check-in with identical facts reports already completed; other repeats are refused, never duplicated. [RES] `**Check-in**`
- **Future effective time.** Arrival, move and departure record past or present events. An effective time later than the recording time is refused (Assumption A-1).

## Requirements

### Functional Requirements

| Requirement | Interpretation | AC suffixes |
| --- | --- | --- |
| FR-001 · Ranked allocation | Queue order per room, recorded skips, advisory preferences, no gender restriction, exact cutoff, enrollment and application recheck | 001-01 to 001-05 |
| FR-002 · Room and capacity | Available room with Active effective type; every interval checked against the effective capacity version; one unit per reservation; CheckedIn horizon per OPEN-10 | 001-06, 001-07, 001-11, 003-02 |
| FR-003 · Student overlap | No overlapping Allocated or CheckedIn assignments per student, also under concurrency | 001-09, 003-02, 007-01 |
| FR-004 · Concurrency and atomicity | One transaction per command, agreed lock order, recheck after locking, no partial state | 001-08, 001-10, 003-05 |
| FR-005 · Check-in | Allocated to CheckedIn within the reservation interval, Available room, no Pending request, idempotent repeat | 002-01 to 002-06 |
| FR-006 · Transfer | Linked CheckedOut/CheckedIn pair at one instant, from CheckedIn only, both scopes | 003-01 to 003-05 |
| FR-007 · Cancellation | Student request lifecycle and staff no-show or unusable cancellation with the RES-Q01 cutoff | 004-01 to 004-05, 005-01 to 005-03 |
| FR-008 · Checkout and clearance | Departure at its effective time regardless of room status or debt; separate clearance driven by the 2.06 result | 006-01 to 006-06 |
| FR-009 · Time model | Effective and recorded times kept per event; instants in UTC; business dates in `Asia/Ho_Chi_Minh` by default | 001-04, 002-01, 005-01, 006-01, 007-01 |
| FR-010 · Corrections | Reasoned corrections keep original values and are revalidated | 007-01 to 007-03 |
| FR-011 · Student reads and current room | Own assignments only; current room per RES §1.4 | 008-01 to 008-03 |
| FR-012 · Access, audit, outcomes, regression | Operation grant plus building scope, existence hiding, audit of every write, one outcome record per committed outcome, Sprint 1 Inactive guard unchanged | 009-01 to 009-05 |

### Key Entities

- **Room assignment** (accommodation, D). One student's reservation in one room. States Allocated, CheckedIn, CheckedOut, Cancelled. Carries the source application (origin rows only), stay start and expected end, effective start instant, actual arrival and departure, cancellation, and a link to the previous assignment for a transfer. The Sprint 1 table `room_assignment` exists ([CL]); its extension needs the design gate (OPEN-05).
- **Cancellation request** (D). Student request on one Allocated assignment: Pending, Withdrawn, Approved, Rejected; at most one Pending per assignment.
- **Allocation skip record** (D). Why a higher-ranked candidate was not chosen for a specific room.
- **Residency event correction** (D). Original and corrected values, reason, actor and time.
- **Clearance record** (D). Pending or final, with the finance result it relied on.
- **Outcome record** (D). One per committed outcome, read by consumers (OPEN-08).
- **Owned elsewhere.** Application, queue and intake (B, 2.04). Student enrollment and profile (A). Building assignments (A, 2.03). Rooms, types and capacity versions (housing). Balances and final charges (C, 2.06).

## Integration contracts

Producer and consumer use the assignment's owner letters: A account/profile and supporting services, B 2.04 application/queue, C billing/payment, D 2.05 assignment/residency (this feature). Cross-owner changes go through a reviewed handoff, never through edits to another owner's internals. All proposed contracts are drafts until their owners approve them.

| ID | Contract | Producer → consumer | Existing | Proposed | Approval needed |
| --- | --- | --- | --- | --- | --- |
| C-01 | Candidates in queue order, application revision, allocation closing instant | B → D | none | `AllocationQueue` read contract | B + lead |
| C-02 | Mark application allocated and lock edits in the allocating transaction | B → D | none | `markAllocated(applicationId, expectedRevision)` | B + architect (lock order, DR-09) |
| C-03 | Student eligibility (enrollment, approved profile, active account) | A → D | none | `StudentEligibility` | A |
| C-04 | Accommodation Staff building scope | A → D | synthetic only | `AccommodationScope.buildingsFor(accountId)` per request | A + lead |
| C-05 | Operation grants | A → D | `identity.contract.Operation` has ROOM_ALLOCATE, CHECK_IN_RECORD, CHECK_OUT_RECORD | seven added operations (OPEN-04) | A + lead + PO |
| C-06 | Room lock and room facts over an interval | housing → D | `housing.contract.RoomReservationProbe` (opposite direction) | `RoomCapacityLock` (DR-07) | housing owner (unassigned) + architect |
| C-07 | Current room for the student home | D implements, A owns `student.contract.CurrentRoomProvider` | SPI, no implementation | implement with RES §1.4 semantics (DR-05) | A + D |
| C-08 | HTTP `StudentHome.room` | A → frontend | [F03C] `StudentHome`, AGREED enum `[UNASSIGNED]` | extend (OPEN-11) | A + frontend lead |
| C-09 | Residency history (effective intervals, transfers, corrections) | D → C, occupancy | none | `ResidencyHistory` read contract | C + occupancy owner + lead |
| C-10 | Clearance result and change signal | C → D | none | `ClearanceStatus` | C + lead |
| C-11 | Outcome records for notices and audit history | D → 2.08 | none | `AssignmentOutcomes` pull contract (DR-14) | 2.08 owner (unassigned) + lead |
| C-12 | Inactive guard semantics | D → housing | `RoomReservationProbe`, implemented in S1-F04 | unchanged; recheck after OPEN-10 | housing owner |

## Sprint 1 impact

No Sprint 1 ID, status or wording is changed by this specification. Superseding any of them needs an authorized decision.

| Sprint 1 ID | Current status | Impact | Proposed handling |
| --- | --- | --- | --- |
| AC-S1-F04-009-03 | deferred | Its allocation, check-in and checkout rules are realized by 001-06, 001-07, 001-09, 002-01 and 006-01 | Keep `deferred`; link as realized by S2-F05 after PO decision (OPEN-09) |
| AC-S1-F05-003-01 to 003-03 | deferred | Production writers and the last-bed race are realized by US-001 to US-003, US-006, 001-08 and 003-05 | Same (OPEN-09) |
| AC-S1-F05-002-04 | deferred | The own-room lookup needs the 2.05 source (008-03, C-07) | Same (OPEN-09); delivery stays with the occupancy owner |
| AC-S1-F05-001-01 | blocked | The live report needs C-09 | No change here; the occupancy owner unblocks it |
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

- **A-1 Effective time not in the future.** Arrival, move and departure record events that happened. An effective time later than the recording time is refused. Engineering reading of "record actual arrival/departure"; confirm in Q1.
- **A-2 Reservation interval.** An allocation reserves from 00:00 business time on its start date. A date-only expected end D reserves until 00:00 on D + 1. A transfer-created assignment starts at the move instant. [RES] `### 1.4 Assignment states and dates`
- **A-3 One room per reservation.** Room-level reservations only; no inventoried beds. [DEC] `| Q-06 |` · [RES] `| RES-Q04 |`
- **A-4 Notifications.** 2.05 stores outcomes. 2.08 delivers notices, emails and failure queues.
- **A-5 Occupancy.** Switching S1-F05 from its synthetic source to C-09 is the occupancy owner's change.

## Open items and blockers

| ID | Question | Owner | Blocks (AC suffixes) |
| --- | --- | --- | --- |
| OPEN-01 | 2.04 contract: approved candidates in queue order, application revision, allocation closing instant, and mark-allocated with edit lock in the allocating transaction. | B (2.04) + lead | 001-01, 001-02, 001-03, 001-04, 001-05, 004-05 |
| OPEN-02 | Production Accommodation Staff building assignments (2.03 §2.7). Only the synthetic occupancy_demo.staff_building exists. | A (2.03) | 003-04, 009-02 |
| OPEN-03 | 2.06 clearance result: positive posted balance across invoices, final-charge completeness, and a change signal. | C (2.06) | 006-02, 006-03, 006-04, 006-05 |
| OPEN-04 | Permission catalog: add transfer, cancellation decision, staff cancellation, correction, no-show list, clearance read and staff assignment read to identity.contract.Operation. | A (identity) + lead + PO | 006-05, 009-01 |
| OPEN-05 | Design gate G2/G6 for the 2.05 schema; see design-review.md DR-01 to DR-11. | Architect | — |
| OPEN-06 | How a post-allocation enrollment change is surfaced for staff review (list, flag or notice). | BA/PO | 002-06 |
| OPEN-07 | Effect of an overstay flag: block new allocations into the conflicting interval, block the later arrival, or list only. | BA/PO | 007-03 |
| OPEN-08 | Outcome-record contract consumed by 2.06, 2.08 and occupancy (pull read contract proposed, DR-14). | Lead + C + 2.08 owner | 007-02, 009-04 |
| OPEN-09 | Disposition of S1 deferred ACs realized by this feature (AC-S1-F04-009-03, AC-S1-F05-003-01 to 003-03, AC-S1-F05-002-04). | PO | — |
| OPEN-10 | Reservation horizon of a CheckedIn assignment for future capacity and per-student checks (DR-04). | BA | 001-11, 007-03 |
| OPEN-11 | StudentHome.room contract change (agreed enum [UNASSIGNED]) before accommodation supplies a current room (DR-06). | A + frontend lead | 008-03 |
| OPEN-12 | Sprint 2 ID convention and trace.py ID patterns (US_RE/AC_RE/TEST_RE accept only S1). Blocks registering this feature, not its ACs (DR-16). | Lead | — |
| OPEN-13 | Student eligibility contract (enrollment status, approved profile, active account) published by the student module. | A | 001-05, 002-06 |

Design findings DR-01 to DR-18, the proposed design gate and the implementation delta are in [design-review.md](design-review.md).

## Approval checklist

An AI cannot approve these. Record approver, role and date for each.

- [ ] **Q1** PO/BA: accept the US/AC set of this specification (revision 2), including assumption A-1.
- [ ] **Q2** B + lead: OPEN-01 and contracts C-01, C-02.
- [ ] **Q3** A: OPEN-02, OPEN-13, OPEN-11 and contracts C-03, C-04, C-07, C-08.
- [ ] **Q4** C: OPEN-03 and contracts C-09, C-10.
- [ ] **Q5** Lead: OPEN-04, OPEN-08, OPEN-12; owners for housing, occupancy, 2.08 and platform.
- [ ] **Q6** Architect: OPEN-05 and the design-review findings DR-01 to DR-11.
- [ ] **Q7** BA: OPEN-06, OPEN-07 and OPEN-10.
- [ ] **Q8** PO: OPEN-09.
- [ ] **Q9** Authorized human: review the new Sprint 2 source files and run `trace.py lock`. Only then can [registry-delta.json](registry-delta.json) be applied.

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
| Student assignment view, upcoming marker, cancellation form and outcome display | [RES] `### 1.2 Actors and access` | Frontend |
| Staff work lists for matching, cancellation review, no-show review and clearance | [RES] `### 2.4 Cancel before check-in or record checkout` | Frontend |
| Student notices for allocation, transfer and cancellation outcomes | [NOT] `| Room allocated, transferred or cancelled, or cancellation request decided |` | 2.08 |
| Home page room display beyond `UNASSIGNED` | [F03C] `StudentHome:` | A + frontend (OPEN-11) |
| Live occupancy source | [F05] `#### AC-S1-F05-001-01` | Occupancy owner |

## Gate status

| Gate | Status |
| --- | --- |
| G1 Source inventory | BLOCKED: Sprint 2 sources are not registered or locked (Q9, DR-17) |
| G2 Design gate | BLOCKED: proposal in [design-review.md](design-review.md), awaiting Q6 |
| G3 Registry validates | NOT TESTED for this feature: the delta is not applied (OPEN-12, DR-16); main registry PASSES unchanged |
| G4 Spec accepted | BLOCKED: awaiting Q1 |
| G5 Plan, checklist, tasks, analyze | NOT TESTED: not started |
| G6 Schema re-check | BLOCKED: OPEN-05 |
| G7 to G9 | NOT TESTED: no code |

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
