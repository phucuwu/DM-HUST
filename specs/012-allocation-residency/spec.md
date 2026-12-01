# S2-F05 — Room allocation and residency lifecycle (backend)

**Feature branch** `docs/s2-f05-spec` · **Created** 2026-12-01 · **Status** Draft. No AC is approved. · **Feature directory** `specs/012-allocation-residency/`

**Input**: WBS 2.05, "Implement room approval, bed allocation and residency changes", as refined by the BA-approved Allocation and Residency BSP v0.2 (29/11/2026). The assignment covers the **backend only**.

Accommodation Staff allocates a room to the next eligible applicant in the ranked queue from 2.04. The allocation reserves one unit of room capacity at once. Staff then records arrival, moves, pre-arrival cancellations and departures. Administrative financial clearance stays separate from the departure. Students, occupancy reporting, billing and notifications all read the same effective residency history. [Allocation and Residency BSP, §1.1, §5.3][RES] · [Sprint plan, WBS 2.05][WBS] · [Sprint 2 overview, Approval record][S2]

**Assignment scope: backend only.** This specification covers observable server behavior: commands, queries, authorization, record scope, persistence invariants, concurrency, audit and handoff records. It owns no screen, frontend test, mock or frontend AC. UI-dependent needs are listed in [Handoff and gap list](#handoff-and-gap-list-outside-this-assignment). Existing agreed HTTP contracts stay compatible. Any change to one needs review under the constitution before it ships.

## Source status

| Source | Category | Use in this spec |
| --- | --- | --- |
| [Allocation and Residency BSP v0.2][RES] | AUTHORITATIVE for PR-S2-RES-01 to 04. Approval of RES-Q01 to RES-Q05 is a CONFIRMED DECISION (BA "approve", 29/11/2026). | Primary source |
| [Sprint 2 overview][S2], [Role responsibilities][ROLES] | CONFIRMED DECISION | Role split, handoffs, deferrals |
| [Room v0.4][ROOM] BR-RM-01, 39, 40, 52, 56; §1; §2.7 | AUTHORITATIVE | Capacity, eligibility and effective-dated rules |
| [Charter v0.4][CHARTER] §6.3.2, §6.3.3 | AUTHORITATIVE (charter) | Allocation, check-in and checkout baseline |
| [BA decisions][DEC] Q-06/DEC-18, BQ-11, BQ-29g, Q-15, S4-9 | CONFIRMED DECISION | One unit per reservation; no student overlap; no identity check at check-in |
| [Permission matrix][MATRIX] | CONFIRMED DECISION (owner) | Allocate, check-in and checkout grants. Other 2.05 operations are not listed (OPEN-04). |
| [ERD v1 §11.2][ERD] | PROPOSAL (delegated design) | Lock order. Gaps are recorded under OPEN-05. |
| [2.04 Applications BSP][APP], [2.03 Accounts BSP §2.7][ACC], [2.06 Billing BSP][BIL], [2.08 Notifications BSP][NOT] | Handoff counterparts. Their delivery is owned by other assignments. | Inputs and outputs only |
| [S1-F05 occupancy spec][F05] | Sprint 1 spec; its US-S1-F05-003 and AC-S1-F05-002-04 are `deferred` to WBS 2.05 | Linked, not rewritten (OPEN-09) |
| [room_assignment changeset][CL] | Applied Sprint 1 changeset, append-only | Existing table. Its comment defers the per-student exclusion (BQ-11) to Sprint 2. |

## User Scenarios & Testing

### US-S2-F05-001 — Allocate a room to the next eligible ranked applicant (P1)

Accommodation Staff needs to place approved applicants in suitable rooms in queue order, so that the reservation counts against capacity at once and the student receives the assignment without an acceptance step. [RES, §2.1 PR-S2-RES-01, §2.2 PR-S2-RES-02, §5.1, §5.3 RES-Q04, RES-Q05][RES] · [Charter v0.4, §6.3.2][CHARTER] · [Sprint plan, WBS 2.05][WBS]

**Independent test**: With one Available room, one Active type of capacity 2 and three ranked approved applicants, allocate twice and try a third time. The first two succeed in queue order. The third is refused for capacity. The queue, the assignments and the handoff records reconcile.

#### AC-S2-F05-001-01 · Allocate immediately and reserve one unit · `blocked`

Given an in-scope Accommodation Staff member, an open allocation period, the latest approved application of a STUDYING student and a suitable room, when staff confirms the allocation, then exactly one Allocated assignment is created. It reserves one capacity unit for the requested stay and keeps references to the application, room and stay dates. In the same operation, the application is locked against student edits and leaves the unallocated queue. The student can read the assignment at once. There is no offer, acceptance step or expiry.

Blocked by OPEN-01 (2.04 application, queue and intake contract). [RES, §2.2 steps 3–4, §5.1][RES] · [DEC, Q-06/DEC-18][DEC] · [RES, §5.3 RES-Q04][RES] · [APP, §2.4 steps 7–8][APP] · BR-RM-40

#### AC-S2-F05-001-02 · Follow queue order per room and record eligibility skips · `blocked`

Given ranked candidates A (higher) and B, and a room for which A does not qualify, when staff allocates that room to B, then the allocation is accepted only with a recorded reason for skipping A, and A keeps their queue position. Allocating to B while A qualifies for that room is refused. A candidate with no suitable room stays in the queue while it is open.

Blocked by OPEN-01. [RES, §2.1 steps 1, 4; §5.3 RES-Q05][RES] · [APP, §2.4 step 5][APP]

#### AC-S2-F05-001-03 · Treat preferences as advisory and apply no gender restriction · `blocked`

Given the highest-ranked qualifying candidate who prefers another room or has no recorded gender, when staff allocates a suitable in-scope room, then the allocation is accepted. Neither the preference nor the absence of gender data blocks it.

Blocked by OPEN-01. [RES, §2.1 step 2; §5.3 RES-Q05; §6 last scenario][RES]

#### AC-S2-F05-001-04 · Refuse confirmation at or after the published allocation cutoff · `blocked`

Given an intake whose exact allocation closing instant is T (configured in Vietnam time), when staff confirms an allocation at T − 1 second, then it can succeed. At exactly T or later, it is refused and nothing changes. Existing reservations keep their own check-in intervals after T.

Blocked by OPEN-01, because the cutoff belongs to the 2.04 intake. [RES, §2.1 step 1; §5.3 RES-Q05; §6 "Allocation confirmation reaches the published cutoff exactly"][RES] · [APP, §1.4][APP]

#### AC-S2-F05-001-05 · Recheck enrollment and application currency before allocating · `blocked`

Given a candidate whose enrollment is no longer STUDYING, or whose application was edited back to review, withdrawn or already allocated, when staff confirms an allocation, then it is refused with no assignment, queue change or success record. The application is preserved for the 2.04 rules. One application can never produce two allocations.

Blocked by OPEN-01. [RES, §2.2 steps 1–2; §6 "A candidate stops STUDYING"][RES] · [APP, §2.4 step 6][APP]

#### AC-S2-F05-001-06 · Require an Available room with an Active effective type · `draft`

Given a room that is UnderMaintenance or Inactive, or an Available room whose currently effective type is Inactive, when staff tries a new allocation, then it is refused and nothing is recorded. An Available room with an Active type remains eligible even when it is fully reserved at other times.

[ROOM, BR-RM-52; §1 Room statuses][ROOM] · [Charter v0.4, §6.3.2 Business rules][CHARTER]

#### AC-S2-F05-001-07 · Check capacity across every interval of the stay · `draft`

Given a room whose reservations or effective capacity version change during the requested stay, when staff allocates, then capacity is checked separately in each interval where either changes. The allocation is refused if any interval would exceed the effective capacity, while the room's operational status stays Available. A stay ending at the instant another starts does not overlap it.

[ROOM, BR-RM-01, BR-RM-40, BR-RM-56; §1 Assignment and occupancy definitions; §2.7][ROOM] · [RES, §2.1 step 3; §6 "The room is Available but an assigned period is full"][RES]

#### AC-S2-F05-001-08 · Let only one competing allocation take the last unit · `draft`

Given two staff members confirming otherwise valid allocations for the last capacity unit over overlapping periods at the same time, when both commit, then exactly one succeeds and the other is refused after rechecking. Afterwards, no interval exceeds capacity and only one success handoff record exists. A real concurrent database test proves this, not a single-threaded test.

Realizes the conditions recorded in AC-S1-F05-003-02 and AC-S1-F05-003-03 (see OPEN-09). [RES, §2.2 last paragraph; §6 first scenario][RES] · [ROOM, BR-RM-01][ROOM] · [ERD v1, §11.2][ERD] · [Constitution, §V Capacity and concurrency][CONST]

#### AC-S2-F05-001-09 · Prevent overlapping assignments for one student · `draft`

Given a student who already holds an Allocated or CheckedIn assignment overlapping the requested stay, when staff tries to allocate any room for that stay, including through a second concurrent request, then it is refused and the existing assignment is unchanged.

[DEC, BQ-11][DEC] · [Charter v0.4, §6.3.2 Business rules][CHARTER] · [RES, §3 "BQ-11 and Q-06 / DEC-18"][RES] · [CL, header comment][CL]

#### AC-S2-F05-001-10 · Leave no trace of a failed allocation · `draft`

Given any refused, stale or failed allocation attempt, when it ends, then there is no assignment, no capacity reservation, no queue or application change and no success handoff record. Only the audit of the refused attempt remains, where audit policy requires one.

[RES, §2.2 step 2 and last paragraph][RES]

---

### US-S2-F05-002 — Record a student's check-in (P1)

When a student arrives, Accommodation Staff needs to turn the reservation into residence without losing the reserved unit. Check-in must stay blocked when the stay or the room is not usable. [RES, §2.3 Check-in][RES] · [Charter v0.4, §6.3.3 Check-in][CHARTER]

**Independent test**: Seed an Allocated assignment. Check in once, then repeat the same check-in. The status is CheckedIn once, the reservation count is unchanged and the repeat reports "already completed".

#### AC-S2-F05-002-01 · Move a valid Allocated assignment to CheckedIn · `draft`

Given an Allocated assignment whose reservation interval contains the actual arrival time, and an Available room, when staff records the check-in, then the same assignment becomes CheckedIn and keeps its capacity reservation. It stores both the actual arrival time and the time the event was recorded. No identity re-verification is required beyond the approved student profile.

[RES, §2.3 Check-in steps 1, 3][RES] · [Charter v0.4, §6.3.3 Check-in][CHARTER] · [DEC, BQ-29g][DEC] · BR-RM-40

#### AC-S2-F05-002-02 · Treat a repeated check-in as already completed · `draft`

Given an assignment already CheckedIn at time t, when the same check-in at t is recorded again, then the response reports it as already completed and nothing changes. A repeat with a different arrival time, or for another student, is refused as a conflict and referred to correction.

[RES, §2.3 Check-in step 3][RES]

#### AC-S2-F05-002-03 · Block check-in while a cancellation request is Pending · `draft`

Given an Allocated assignment with a Pending student cancellation request, when staff records check-in, then it is refused and both records are unchanged. After the student withdraws or staff rejects the request, check-in can succeed. After approval, the assignment is Cancelled and cannot be checked in.

[RES, §2.3 Check-in step 2; §5.2; §6 "The student arrives with a Pending cancellation request"][RES]

#### AC-S2-F05-002-04 · Block check-in to an unavailable room without cancelling the stay · `draft`

Given a valid Allocated assignment whose room is UnderMaintenance or Inactive, when staff records check-in, then it is refused and the assignment and its reservation remain. Given instead that only the room's type became Inactive after allocation, check-in succeeds.

[RES, §2.3 Check-in steps 1, 4; §6 "The type becomes Inactive after a valid allocation"][RES] · [ROOM, BR-RM-52][ROOM] · [Charter v0.4, §6.3.3 Business rules][CHARTER]

#### AC-S2-F05-002-05 · Refuse arrival outside the reservation interval · `draft`

Given an Allocated assignment, when staff records an arrival before its start, or after the date-only reservation cutoff (local midnight after the expected end), then check-in is refused and the assignment is unchanged. A late arrival before the cutoff is accepted. An open-ended reservation has no cutoff.

[RES, §1.4; §2.3 Check-in step 4; §2.4 Staff-initiated cancellation; §5.3 RES-Q01][RES] · [F05, Clarifications 2026-11-21][F05]

#### AC-S2-F05-002-06 · Keep check-in available after a post-allocation enrollment change · `draft`

Given an otherwise valid Allocated assignment whose student changed away from STUDYING after allocation, when staff records check-in, then it succeeds and the assignment is listed for scoped staff review. How the review is surfaced is OPEN-06.

[RES, §2.3 Check-in step 4; §5.3 RES-Q02][RES]

---

### US-S2-F05-003 — Transfer a resident between rooms atomically (P2)

Accommodation Staff records an authorized move so that the resident has exactly one effective room at every instant, and billing and occupancy see one linked pair of events. [RES, §2.3 Transfer][RES] · [Sprint plan, WBS 2.05 "atomic transfers"][WBS]

**Independent test**: Move a CheckedIn resident from room R1 to R2 at instant t. Exactly one CheckedOut (reason: transfer) ends at t and one linked CheckedIn starts at t. A failed variant into a full room leaves R1 unchanged.

#### AC-S2-F05-003-01 · Record both sides of a move at one instant · `draft`

Given a CheckedIn assignment in R1 and a valid target R2, when staff records a transfer with actual move time t and a reason, then in one operation the R1 assignment becomes CheckedOut at t with a transfer reason, and a new CheckedIn assignment in R2 starts at t linked to it. The planned end carries over unless staff explicitly gives a valid revised end. At no instant does the student hold zero or two effective rooms.

[RES, §2.3 Transfer steps 1–3; §3 "WBS 2.05"][RES] · [ROOM, §1 Assignment and occupancy definitions][ROOM]

#### AC-S2-F05-003-02 · Validate the target before changing anything · `draft`

Given a target room that is not Available, has an Inactive effective type, lacks capacity anywhere in the resulting stay, or would overlap another assignment of the same student, when staff records the transfer, then it is refused and the original assignment and reservation are unchanged.

[RES, §2.3 Transfer steps 2, 4; §6 "A move to another building fails"][RES] · [ROOM, BR-RM-01, BR-RM-52, BR-RM-56][ROOM] · [DEC, BQ-11][DEC]

#### AC-S2-F05-003-03 · Transfer only from CheckedIn · `draft`

Given an Allocated, Cancelled or CheckedOut assignment, when staff requests a transfer from it, then the request is refused and nothing changes.

[RES, §2.3 Transfer step 1][RES]

#### AC-S2-F05-003-04 · Require authority over both rooms · `blocked`

Given a staff member whose building scope covers R1 but not R2, or R2 but not R1, when they record a transfer, then it is refused without revealing the out-of-scope room, and nothing changes.

Blocked by OPEN-02 (production building-assignment scope from 2.03). [RES, §1.2; §2.3 Transfer step 1; §5.3 RES-Q02][RES] · [ACC, §2.7][ACC]

#### AC-S2-F05-003-05 · Serialize moves and allocations that compete for capacity · `draft`

Given two moves in opposite directions between the same rooms, or a move and an allocation competing for the last unit, when they run concurrently, then both rooms are locked in one deterministic order, each operation rechecks after locking, and committed state never exceeds capacity. A failed operation leaves no partial change. Proven by a real concurrent database test.

[ERD v1, §11.2][ERD] · [F05, AC-S1-F05-003-02, AC-S1-F05-003-03][F05] · [Constitution, §V Capacity and concurrency][CONST]

---

### US-S2-F05-004 — Request, withdraw and decide a pre-arrival cancellation (P1)

A student who no longer wants an allocated room asks to cancel before arrival. The reservation holds until staff decides, and nothing is lost if the student changes their mind. [RES, §2.4 Student cancellation before check-in; §5.2][RES]

**Independent test**: A student files a reasoned request, a second request is refused, the student withdraws, files again, staff rejects without a reason, the student files again and staff approves. Exactly one Cancelled assignment results and capacity is released at the effective cancellation.

#### AC-S2-F05-004-01 · Accept one reasoned Pending request per assignment · `draft`

Given a student's own Allocated assignment with no Pending request, when the student submits a cancellation request with a nonblank reason, then one Pending request is recorded and the assignment and its reservation are unchanged. A blank reason, or a second request while one is Pending, is refused and the existing records are unchanged.

[RES, §2.4 Student cancellation steps 1–2; §6 "A student submits a second cancellation request"][RES]

#### AC-S2-F05-004-02 · Accept requests only against the student's own pre-arrival assignment · `draft`

Given another student's assignment, when a student submits or withdraws a request against it, then the response does not reveal that the assignment exists. Given the student's own CheckedIn, Cancelled or CheckedOut assignment, the request is refused. A resident who wants to leave uses checkout.

[RES, §2.4 Student cancellation step 1; §5.2][RES] · [Constitution, §III Every write and every sensitive read][CONST]

#### AC-S2-F05-004-03 · Let the student withdraw a Pending request · `draft`

Given a Pending request, when the student withdraws it, then it becomes Withdrawn and is preserved, the assignment is unchanged, and any later staff decision on it is refused.

[RES, §2.4 Student cancellation step 2][RES]

#### AC-S2-F05-004-04 · Decide a request with an optional staff reason · `draft`

Given a Pending request on an assignment in the reviewer's scope, when staff approves it with or without a reason, then the request records reviewer, decision and time, and the assignment becomes Cancelled and releases capacity at the effective cancellation. When staff rejects it with or without a reason, the assignment stays Allocated, the check-in block is lifted and the student may submit a new reasoned request before check-in.

[RES, §2.4 Student cancellation steps 3–4; §5.2; §6 "Staff approves or rejects a cancellation without a staff reason"][RES] · BR-RM-40

#### AC-S2-F05-004-05 · Do not return a cancelled allocation's application to the queue · `draft`

Given an approved cancellation, when it completes, then the source application and assignment are preserved and the application does not re-enter the unallocated queue.

[RES, §2.4 Student cancellation step 5][RES] · [APP, §2.4 step 10][APP]

---

### US-S2-F05-005 — Handle no-shows and staff cancellations (P2)

Accommodation Staff needs reservations that were never used to stop holding capacity at the agreed boundary, and needs to close them with a documented reason. [RES, §2.4 Staff-initiated cancellation or no-show; §5.3 RES-Q01][RES]

**Independent test**: An Allocated stay ending 30 June without check-in stops counting at 00:00 on 1 July (Vietnam time) and appears for no-show review, still Allocated. Staff then cancels it with a reason.

#### AC-S2-F05-005-01 · Release a date-only no-show at its cutoff and list it for review · `draft`

Given an Allocated assignment with expected end date D and no check-in, when the clock reaches local midnight starting D + 1, then the assignment stops counting against capacity from that instant, keeps status Allocated and appears in the scoped no-show review list. An open-ended Allocated reservation has no automatic cutoff.

[RES, §1.4; §2.4 Staff-initiated cancellation; §6 "A date-only reservation ends on 30 June"][RES] · [F05, Clarifications 2026-11-21][F05]

#### AC-S2-F05-005-02 · Cancel a documented no-show or unusable assignment · `draft`

Given an Allocated assignment in scope, when staff records a cancellation with a nonblank reason and an effective time, then the assignment becomes Cancelled and stores both the effective and the recorded time. If a student request is Pending, the staff cancellation is refused until that request is decided.

[RES, §2.4 Staff-initiated cancellation; §5.3 RES-Q01][RES]

#### AC-S2-F05-005-03 · Keep unavailability, fees and past ends from closing stays implicitly · `draft`

Given a room that becomes UnderMaintenance, the assignment is not cancelled. A cancelled or no-show reservation records no fee and contributes zero billable nights to the 2.06 handoff. Given a CheckedIn assignment past its planned end, the stay is not ended or cancelled, and staff cancellation of a CheckedIn assignment is refused.

[RES, §2.4 Staff-initiated cancellation bullets 2, 4, 5][RES] · [DEC, S4-9][DEC] · [BIL, §5.1 BIL-Q02][BIL]

---

### US-S2-F05-006 — Record checkout and keep financial clearance separate (P1)

Accommodation Staff records departure as it actually happens. Capacity is released then, while administrative clearance waits for Finance results and is never inferred from the departure. [RES, §2.4 Checkout and financial clearance; §5.3 RES-Q03][RES] · [Charter v0.4, §6.3.3 Checkout][CHARTER]

**Independent test**: A resident leaves at 09:00 and staff records it at 11:00 while a balance is due. The departure is recorded at 09:00, capacity is released from 09:00, and clearance stays pending.

#### AC-S2-F05-006-01 · Record actual departure and release capacity at its effective time · `draft`

Given a CheckedIn assignment in scope, when staff records a verified checkout, whether early (with reason) or at the planned end, with actual departure time t, then the assignment becomes CheckedOut at t, stores the recorded time separately and stops reserving capacity from t. This holds even when t is earlier than the recording time and the student owes money.

[RES, §2.4 Checkout steps 1–2; §6 "A student leaves at 09:00"][RES] · [Charter v0.4, §6.3.3 Checkout][CHARTER] · BR-RM-40

#### AC-S2-F05-006-02 · Open administrative clearance as pending on departure · `blocked`

Given a recorded checkout, when the finance result is incomplete, a positive posted balance remains on any of the student's dormitory invoices, or final charges are unresolved, then a clearance record exists in a pending state, linked to the departure. The departure record itself is unaffected.

Blocked by OPEN-03 (2.06 clearance result contract). [RES, §2.4 Checkout steps 3–5; §5.3 RES-Q03][RES] · [BIL, §2.4 step 7; §4][BIL]

#### AC-S2-F05-006-03 · Finalize clearance only on a complete, debt-free finance result · `blocked`

Given a pending clearance, when Finance reports a complete final-charge result and no positive posted balance across all the student's dormitory invoices, then clearance finalizes. Pending payment claims do not reduce the balance, and a credit on another invoice does not offset positive debt.

Blocked by OPEN-03. [RES, §2.4 Checkout steps 4–5; §5.3 RES-Q03][RES] · [BIL, §5.1 BIL-Q05][BIL]

#### AC-S2-F05-006-04 · Re-evaluate clearance when Finance records a change · `blocked`

Given a pending clearance, when Finance records a change to the student's posted balances or final charges, then clearance is evaluated again with the new result. A finalized clearance and the departure keep their timestamps.

Blocked by OPEN-03. [RES, §2.4 Checkout steps 4, 6][RES]

#### AC-S2-F05-006-05 · Show Accommodation Staff only the clearance information they need · `blocked`

Given an Accommodation Staff member closing a stay in scope, when they read its clearance, then they see the clearance state and whether debt or final charges block it, without invoice line, payment or other students' financial details.

Blocked by OPEN-03 and OPEN-04. [RES, §1.2; §2.4 Checkout step 3][RES] · [BIL, §1.2][BIL]

#### AC-S2-F05-006-06 · Never treat checkout as payment · `draft`

Given any checkout, when it is recorded, then no balance, invoice or payment record changes, and later financial records cannot be derived from the departure alone.

[RES, §2.4 Checkout step 6][RES] · [Charter v0.4, §6.3.3 Business rules][CHARTER]

---

### US-S2-F05-007 — Correct residency events with a preserved history (P3)

Scoped staff need to fix a wrongly recorded arrival, move or departure without losing what was originally recorded, so that billing can reconcile the difference. [RES, §2.3 last paragraph; §5.3 RES-Q02][RES]

#### AC-S2-F05-007-01 · Correct an event with reason and original values kept · `draft`

Given a recorded check-in, transfer or checkout in scope, when staff corrects its effective time with a nonblank reason, then the original and corrected values, reason, actor and time are preserved and the effective history uses the corrected value. A correction that would exceed capacity in any interval, or overlap another assignment of the student, is refused with no change.

[RES, §2.3 last paragraph; §5.3 RES-Q02][RES] · [ROOM, BR-RM-01][ROOM] · [DEC, BQ-11][DEC]

#### AC-S2-F05-007-02 · Hand a correction affecting issued charges to billing · `blocked`

Given a correction that changes nights in a month with issued charges, when it is recorded, then exactly one handoff record identifies the corrected residency fact for 2.06. No charge is changed by 2.05.

Blocked by OPEN-08 (handoff record contract). [RES, §2.3 last paragraph; §4 2.06 row][RES] · [BIL, §4][BIL]

#### AC-S2-F05-007-03 · Flag an overstay that conflicts with a future reservation · `blocked`

Given a CheckedIn resident past their planned end and a later reservation in the same room that the overstay would push over capacity, when the conflict exists, then the room is flagged for resolution before another allocation or arrival there. The continuing resident stays visible as present.

Blocked by OPEN-07. [RES, §2.3 last paragraph][RES] · [DEC, S4-9][DEC]

---

### US-S2-F05-008 — Let a student read their own assignments (P2)

A student needs to see their upcoming, current and past assignments and the outcome of their cancellation requests, and nobody else's. [RES, §1.2 Student; §2.2 step 4; §6 "A future allocation is viewed before its start"][RES]

#### AC-S2-F05-008-01 · Return only the signed-in student's assignments and requests · `draft`

Given a signed-in student with an upcoming Allocated assignment and a past one, when they request their assignments, then both are returned with status, room, stay dates and any cancellation request outcome. The upcoming one is marked as upcoming and contributes no physical occupancy before check-in. No other student's data appears.

[RES, §1.2; §6 "A future allocation is viewed before its start"][RES] · [F05, AC-S1-F05-002-04][F05]

#### AC-S2-F05-008-02 · Hide other students' assignments · `draft`

Given student S2's assignment identifier, when student S1 requests it, then the response reveals nothing about it, as if it did not exist. Staff roles do not use the student read.

[Constitution, §III; §VI existence-hiding][CONST] · [RES, §1.2][RES]

---

### US-S2-F05-009 — Authorize, scope, audit and hand off every operation (P1)

Every 2.05 write and sensitive read must be authorized by operation and record scope, audited, and published once to its consumers. [Constitution, §III Accounts and roles][CONST] · [MATRIX][MATRIX] · [NOT, §2.4][NOT]

#### AC-S2-F05-009-01 · Grant each operation only to its role · `blocked`

Given a System Administrator, Housing Manager, Finance Staff or Maintenance Staff account without the Accommodation Staff role, when it calls any staff 2.05 command, then it is denied. A Student can call only its own cancellation request, withdrawal and assignment read. An account holding Accommodation Staff, including one with other roles as well, is permitted. An unauthenticated call is refused before any business check. Unsafe calls without a valid CSRF token are refused.

Blocked by OPEN-04 for operations missing from the matrix (transfer, cancellation request and decision, staff cancellation, correction, clearance read, no-show list, own-assignment read). [MATRIX, rows "Allocate a room to a student", "Record student check-in", "Record student checkout"][MATRIX] · [ROLES, Decision][ROLES] · [Constitution, §III Sessions token model][CONST]

#### AC-S2-F05-009-02 · Restrict Accommodation Staff to assigned buildings without revealing others · `blocked`

Given Accommodation Staff assigned only to building A, when they act on or read an assignment, room, request or clearance in building B, then the response reveals nothing about the B record and nothing changes. A change to their building assignments applies to the next request without signing them out.

Blocked by OPEN-02. [RES, §1.2; §2.1 step 4][RES] · [ACC, §2.7; §5.12; §5.14][ACC] · [ROLES, Building-assignment authority and record scope][ROLES]

#### AC-S2-F05-009-03 · Audit every write · `draft`

Given any successful 2.05 write (allocation, skip record, check-in, transfer, cancellation request, withdrawal or decision, staff cancellation, checkout, correction, clearance change), when it commits, then one audit entry records actor, action, affected records, before and after values, reason when given, and effective and recorded times, in the same transaction. A refused write changes no business record.

[NOT, §2.4 steps 1, 3][NOT] · [RES, §2.4 Student cancellation step 3][RES] · [Constitution, §V][CONST]

#### AC-S2-F05-009-04 · Publish each recorded outcome exactly once for downstream consumers · `blocked`

Given a committed allocation, cancellation decision, staff cancellation, transfer, check-in, checkout or correction, when it commits, then exactly one handoff record with the outcome, references and effective time is stored in the same transaction for 2.06, 2.08 and occupancy. A refused or rolled-back command stores none. 2.05 does not deliver notifications.

Blocked by OPEN-08. [RES, §4][RES] · [NOT, §2.1 table row "Room allocated, transferred or cancelled"][NOT] · [BIL, §4][BIL] · [S2, Shared handoffs][S2]

---

### Edge Cases

- **Shared boundary.** A stay that ends at instant t has released its unit before another stay starts at t, so the two never overlap. [RES, §1.4][RES] · [ROOM, §1][ROOM]
- **Capacity version change mid-stay.** Split the check at the association change even if the set of reservations is constant. [ROOM, BR-RM-56; §2.7][ROOM] · [F05, Edge Cases][F05]
- **Date-only versus open-ended end.** A date-only expected end reserves through that business date. An open-ended Allocated reservation continues until cancellation or check-in. CheckedIn continues until actual checkout. [RES, §1.4][RES]
- **Late recording.** A departure at 09:00 recorded at 11:00 counts as released from 09:00 on reconstruction. [RES, §6][RES] · [F05, Clarifications 2026-11-22][F05]
- **Type deactivated after allocation.** The reservation stays valid and check-in is allowed when the room is Available. [ROOM, BR-RM-52][ROOM]
- **Room unavailable at arrival.** Check-in is blocked and the reservation kept. [RES, §2.3 Check-in step 4][RES]
- **Rejected then resubmitted cancellation.** Allowed before check-in. A withdrawn request can never be decided. [RES, §5.2][RES]
- **Pending request at no-show review.** Staff cancellation waits for the student request's decision. [RES, §5.3 RES-Q01][RES]
- **Retry of a committed command.** A repeated check-in with the same facts is reported as already completed. Other repeats are refused rather than duplicated. [RES, §2.3 Check-in step 3][RES]

## Requirements

### Functional Requirements

| Requirement | Business interpretation | AC suffixes |
| --- | --- | --- |
| FR-001 · Ranked allocation | Allocate in 2.04 queue order per room, record eligibility skips, ignore preference and gender as restrictions, refuse at or after the published cutoff, and recheck enrollment and application currency. | 001-01 to 001-05 |
| FR-002 · Room and capacity | Require an Available room with an Active effective type. Check simultaneous Allocated and CheckedIn reservations in every interval against the effective capacity version. One reservation is one unit. | 001-06, 001-07, 003-02 |
| FR-003 · Student overlap | A student never holds overlapping Allocated or CheckedIn assignments. | 001-09, 003-02, 007-01 |
| FR-004 · Concurrency | Each capacity-affecting command runs in one transaction, locks in the agreed order, rechecks after locking and leaves no partial state on failure. | 001-08, 001-10, 003-05 |
| FR-005 · Check-in | Allocated to CheckedIn within the reservation interval in an Available room, no Pending request, idempotent repeat. | 002-01 to 002-06 |
| FR-006 · Transfer | Atomic linked CheckedOut/CheckedIn pair at one instant, from CheckedIn only, both scopes required. | 003-01 to 003-05 |
| FR-007 · Cancellation | Student request lifecycle (Pending, Withdrawn, Approved, Rejected) and staff no-show/unusable cancellation, with the RES-Q01 cutoff. | 004-01 to 004-05, 005-01 to 005-03 |
| FR-008 · Checkout and clearance | Departure at its effective time releases capacity. Clearance is a separate pending record driven by the 2.06 result. | 006-01 to 006-06 |
| FR-009 · Time model | Store each event's effective time and recorded time. Business dates use Vietnam time (`Asia/Ho_Chi_Minh` default). | 002-01, 005-01, 006-01, 007-01 |
| FR-010 · Corrections | Reasoned corrections preserve original values and are re-validated against history. | 007-01 to 007-03 |
| FR-011 · Student read | A student reads only their own assignments and requests. | 008-01, 008-02 |
| FR-012 · Access, audit, handoff | Operation grant plus building scope, existence hiding, audit of every write, one handoff record per outcome. | 009-01 to 009-04 |

### Key Entities

- **Room assignment.** One student's reservation in one room for a stay. States Allocated, CheckedIn, CheckedOut, Cancelled. Carries the source application, the stay start and the expected end (date-only or open-ended), actual arrival and departure, cancellation, and for a transfer the link to the other side. The Sprint 1 `room_assignment` table exists. Its extension is OPEN-05.
- **Cancellation request.** A student's reasoned request against one Allocated assignment. States Pending, Withdrawn, Approved, Rejected. At most one Pending per assignment.
- **Allocation skip record.** The reason a higher-ranked candidate was not chosen for a specific room.
- **Residency event correction.** The original and corrected values, reason, actor and time of a correction.
- **Clearance record.** The administrative financial clearance of a closed stay. Pending or final, with the finance result it was based on.
- **Handoff record.** One durable record per committed outcome for billing, notifications and occupancy.
- **Inputs owned elsewhere.** Application, queue and intake (2.04). Student enrollment status (student module). Rooms, types and capacity versions (housing). Building assignments (2.03). Balance and final-charge result (2.06).

## Success Criteria

### Measurable Outcomes

1. **SC-001** In repeated contention runs of two or more simultaneous valid requests for one last unit, exactly one allocation succeeds every time. No interval ever exceeds capacity.
2. **SC-002** Every backend-observable review scenario in BSP §6 (12 of 13; the gender case is backend-observable as "not a restriction") reproduces its expected result.
3. **SC-003** Cross-student and cross-building cases disclose zero records outside the caller's ownership or scope.
4. **SC-004** Each committed write produces exactly one audit entry. Each committed outcome produces exactly one handoff record. Refused commands produce zero handoff records and zero business changes.
5. **SC-005** After any sequence of allocations, check-ins, transfers, cancellations and checkouts, an independent tally of reservations per interval matches the recorded counts and never exceeds the effective capacity.
6. **SC-006** A departure is recorded in every case regardless of debt, and clearance is never final while a positive posted balance or unresolved final charge exists.

## Assumptions

- **Effective time not in the future.** Arrival, move and departure record events that already happened. An effective time later than the recording time is refused. (Engineering reading of "record actual arrival/departure"; confirm in Q1.)
- **Reservation interval.** A stay reserves from 00:00 local time on its start date. A date-only expected end D reserves until 00:00 on D + 1. This follows the S1-F05 clarification of 2026-11-21 and RES §1.4.
- **One room per reservation.** Room-level reservations only. There are no individually inventoried beds (Q-06/DEC-18, RES-Q04).
- **Notifications.** 2.05 stores outcomes and handoff records. 2.08 owns delivery, email and failure queues.
- **Occupancy.** Occupancy reads the same assignment facts. Switching S1-F05 from its synthetic source to the live 2.05 source is the occupancy owner's change and is not part of this assignment.

## Open items and blockers

| ID | Question | Owner | Blocks |
| --- | --- | --- | --- |
| OPEN-01 | What contract does 2.04 publish for approved candidates in queue order, the application revision, the allocation closing instant, and "lock application and remove from queue"? Can 2.05 build against an agreed contract interface before 2.04 ships? | 2.04 owner + lead | 001-01 to 001-05 |
| OPEN-02 | When will 2.03 deliver Accommodation Staff building assignments as a production source? Today only the synthetic occupancy scope exists. | 2.03 owner | 003-04, 009-02 |
| OPEN-03 | What does 2.06 return for clearance (posted positive balance across invoices, final-charge completeness), and how does it signal a change? | 2.06 owner | 006-02 to 006-05 |
| OPEN-04 | Permission catalog entries for operations not in the matrix: transfer, student cancellation request and withdrawal, cancellation decision, staff cancellation, correction, no-show list, clearance read, own-assignment read. | Lead + PO | 009-01, 006-05 |
| OPEN-05 | Design gate (G2/G6) for the 2.05 schema: instants versus the current `start_date`/`expected_end_date` dates (a transfer starts at an instant); `application_id` and transfer link columns; a database guard for BQ-11; cancellation request, skip, correction, clearance and handoff tables. ERD v1 §11.2 lists only `room` FOR UPDATE for allocation, check-in and checkout. It needs a two-room order for transfers and a per-student serialization for BQ-11. Its "room is Available" check must not apply to checkout. | Architect | All schema and code |
| OPEN-06 | How is a post-allocation enrollment change surfaced for staff review (list, flag, notification)? | BA/PO | 002-06 (surfacing only) |
| OPEN-07 | What does "flag the room for resolution" do: block new allocations into the conflicting interval, block the later arrival, or only list it? | BA/PO | 007-03 |
| OPEN-08 | Handoff record format and delivery guarantee that 2.06, 2.08 and occupancy consume. | Lead + 2.06/2.08 owners | 007-02, 009-04 |
| OPEN-09 | Disposition of S1-F05 `deferred` ACs AC-S1-F05-003-01 to 003-03 and AC-S1-F05-002-04: keep them deferred and link them to these ACs, or supersede them. This spec does not change their status. | PO | Registry links only |

## Approval checklist (for PO, BA and lead)

An AI cannot approve these. Record the approver, role and date for each.

- [ ] **Q1** Approve the AC set above, or list ACs to change. Includes the "effective time not in the future" assumption.
- [ ] **Q2** Resolve OPEN-01 with the 2.04 owner. Allow 2.05 to proceed against an agreed contract before 2.04 ships?
- [ ] **Q3** Resolve OPEN-02 (2.03), OPEN-03 (2.06) and OPEN-08 (handoff contract) with their owners.
- [ ] **Q4** Lead: add the OPEN-04 operations to the permission catalog.
- [ ] **Q5** Architect: open the design-gate entry in `backend/docs/reviews/sprint1/04-design-gate.md` (or a Sprint 2 equivalent) for OPEN-05.
- [ ] **Q6** BA/PO: answer OPEN-06 and OPEN-07.
- [ ] **Q7** PO: decide OPEN-09.
- [ ] **Q8** Lead: register `HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` and its handoff BSPs in the registry and source lock. Only an authorized human runs `trace.py lock`.

## Source-scope exclusions

| Excluded | Reason |
| --- | --- |
| Individual bed rows or bed numbers | Q-06/DEC-18, RES-Q04 |
| Offer acceptance, offer expiry and expired-offer reassignment from the WBS wording | Superseded by §5.1 immediate allocation |
| Gender-based matching | RES-Q05 |
| No-show fee | RES-Q01 |
| Refunds, credit reassignment, write-offs | Deferred in the Sprint 2 approval record |
| Billing calculation, charge corrections, payment confirmation | 2.06 and 2.07 |
| Notification delivery, email, reminders, failure queues | 2.08 |
| Application submission, review, ranking, appeals, intake configuration | 2.04 |
| Building-assignment administration | 2.03 §2.7 |
| Debt blocking checkout (WBS wording) | Replaced by RES-Q03: record departure, hold clearance |

## Handoff and gap list (outside this assignment)

These depend on screens or other assignments. Their source requirements stay as written and nothing here marks them implemented.

| Need | Source | Owner |
| --- | --- | --- |
| Show the allocation closing instant to students and staff in Vietnam time | RES §2.1 step 1 | Frontend |
| Explain before application that preferences are advisory | RES §2.1 step 2 | 2.04 intake text / frontend |
| Student assignment view, upcoming marker, cancellation request form and outcome display | RES §1.2, §6 | Frontend |
| Staff work lists (matching, cancellation review, no-show review, clearance) as screens | RES §2.1–2.4 | Frontend |
| Student notices for allocation, transfer and cancellation outcomes | NOT §2.1 | 2.08 |
| Live occupancy source replacing the synthetic one | F05 AC-S1-F05-001-01 | Occupancy owner |
| Own-room lookup with current rent | F05 AC-S1-F05-002-04 | Occupancy owner, using the 2.05 source |

## Gate status for this feature

| Gate | Status |
| --- | --- |
| G1 Source inventory | NOT TESTED. Sprint 2 sources are not yet in the source inventory or registry (Q8). |
| G2 Design gate | BLOCKED by OPEN-05 |
| G3 Registry validates | NOT TESTED. No registry entries yet. |
| G4 Spec accepted | BLOCKED. Awaiting Q1. |
| G5 Plan, checklist, tasks, analyze | NOT TESTED. Not started. |
| G6 Schema re-check | BLOCKED by OPEN-05 |
| G7–G9 | NOT TESTED. No code. |

| Source key | Repository-relative path |
| --- | --- |
| [RES] | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` |
| [S2] | `backend/docs/ba/Business Process Specification/Sprint_2_Business_Process_Specifications.md` |
| [ROLES] | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` |
| [APP] | `backend/docs/ba/Business Process Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md` |
| [ACC] | `backend/docs/ba/Business Process Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md` |
| [BIL] | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` |
| [NOT] | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` |
| [ROOM] | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` |
| [CHARTER] | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [DEC] | `backend/docs/reviews/sprint1/01-ba-decisions.md` |
| [ERD] | `backend/docs/design/erd-v1.md` |
| [F05] | `specs/005-occupancy-read-access/spec.md` |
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
[CHARTER]: ../../backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md
[WBS]: ../../backend/docs/DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv
[MATRIX]: ../../backend/docs/ba/access-control-matrix.md
[DEC]: ../../backend/docs/reviews/sprint1/01-ba-decisions.md
[ERD]: ../../backend/docs/design/erd-v1.md
[F05]: ../005-occupancy-read-access/spec.md
[CL]: ../../backend/src/main/resources/db/changelog/accommodation/001-room-assignment.xml
[CONST]: ../../.specify/memory/constitution.md
