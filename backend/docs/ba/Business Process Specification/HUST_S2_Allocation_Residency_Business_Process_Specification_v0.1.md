# Business Process Specification: Room Allocation and Residency

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.2\
**Status:** BA approved for implementation within the recorded scope\
**Date:** 29/11/2026\
**Sprint task:** WBS 2.05

## 1 Overview

### 1.1 Purpose and scope

Assign rooms to ranked, approved applicants within available capacity. Record arrivals, moves, pre-arrival cancellations and departures so students, occupancy reporting and Finance Staff can use the same residency history.

### 1.2 Actors and access

| Actor | Responsibility |
| --- | --- |
| Student | View their own room assignment and cancellation outcome. Submit or withdraw their own pre-arrival cancellation request. Request a transfer or checkout through Accommodation Staff under the approved flow. |
| Accommodation Staff | Match and allocate rooms, review cancellation requests and record check-in, transfers and checkout within authorized building scope. Check a limited finance clearance result when closing a stay under section 2.4. |
| Housing Manager | Maintain rooms, room types, capacity and rent schedules under Room v0.4. |
| Finance Staff | Maintain issued charges and confirmed payments and supply the authorized balance or clearance result through 2.06. |

This specification applies the adopted Accommodation Staff role. Building-assignment authority belongs to the separate 2.03 process. The approved transfer rule requires the acting Accommodation Staff member to be authorized for both rooms. [Role responsibilities](Sprint_2_Role_Responsibilities_Decision.md) · [Permission matrix](../access-control-matrix.md)

### 1.3 Sources and decision status

The charter, Room v0.4 and prior BA decisions establish the state and capacity rules. Sections 5.1 and 5.2 retain the BA's confirmed allocation and cancellation choices. Section 5.3 consolidates the approved walkthrough decisions and their rationale.

- [Sprint plan, WBS 2.05](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter, sections 6.3.1 to 6.3.3](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Room v0.4](HUST_Room_Management_Process_Specification_v0.4.md)
- [Sprint 1 BA decisions, Q-06, BQ-11 and S4-9](../../reviews/sprint1/01-ba-decisions.md)
- [Occupancy specification, effective-time and scope decisions](../../../../specs/005-occupancy-read-access/spec.md)
- [2.04 Accommodation Applications and Priority Ranking](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md)

### 1.4 Assignment states and dates

| State | Capacity and residency |
| --- | --- |
| Allocated | Reserves one capacity unit for its effective period. The student has yet to check in. |
| CheckedIn | Reserves a capacity unit and counts toward physical occupancy until actual checkout or transfer. Expected end alone cannot establish departure. |
| Cancelled | Ends a pre-arrival reservation at its effective cancellation. Historical reservation facts remain available. |
| CheckedOut | Ends residency and releases capacity at effective checkout or transfer. A transfer marks the old assignment as ended and links the new assignment. |

Use effective event time and retain the time the event was recorded. A date-only expected end reserves through that business date and ends at the next local midnight if the student never checks in. This reporting boundary does not automatically cancel the assignment. An open-ended Allocated reservation continues from its start until cancellation or check-in. At a recorded effective end, the ending assignment has released its capacity before a new assignment starts at that same instant. Application date-range overlap checks use the inclusive dates in 2.04.

## 2 Business processes

### 2.1 Match a ranked applicant to a room

| Field | Value |
| --- | --- |
| Process ID | PR-S2-RES-01 |
| Primary actor | Accommodation Staff |
| Trigger | The 2.04 ranked queue is available and allocation is open. |
| Basis | Charter section 6.3.2, 2.04 ranking handoff and BR-RM-01, 40, 52 and 56. Matching follows the approved RES-Q05 decision. |

Use the approved application, queue order, requested stay, preferences, scoped rooms, effective type and capacity. Intakes share eligible room capacity within the acting staff member's building scope. Sprint 2 applies no gender restriction.

1. Use the order produced by 2.04. For the room being assigned, consider the first unallocated candidate in that order who qualifies for it. Accommodation Staff configures an exact allocation closing date and time before intake publication. Show it to students and staff in Vietnam time. Reject allocation confirmation at or after that instant. Existing reservations support check-in during their own valid periods.
2. Check current eligibility, including STUDYING, and the candidate's ownership of the application. Treat optional room preferences as guidance. Staff may allocate a suitable room outside those preferences. Explain this policy before students apply.
3. Identify Available rooms with Active effective room types and enough capacity throughout the requested stay. Check each interval where reservations or the effective capacity version change.
4. If a higher-ranked candidate does not qualify for the specific room, record the reason and leave their rank unchanged. An applicant with no suitable room remains in the ranked queue while it is open. A staff member's building scope limits which rooms they may act on.
5. Review the intended room, stay dates and effective rent basis and pass the selection to PR-S2-RES-02.

If eligibility or capacity data is unavailable, hold the affected match for resolution. Matching reserves no capacity. There is no separate acceptance step.

### 2.2 Confirm immediate allocation

| Field | Value |
| --- | --- |
| Process ID | PR-S2-RES-02 |
| Primary actor | Accommodation Staff |
| Trigger | Staff confirms a room for a matched applicant. |
| Basis | Charter section 6.3.2, the BA decision in section 5.1 and BR-RM-01, 39, 40, 52 and 56. |

1. Recheck role and room scope, the active allocation window, the latest approved application, current STUDYING status and the candidate's position among eligible candidates for the room.
2. Recheck current room and type eligibility, capacity over the whole period, and existing assignments for the student. The same application cannot create two allocations. A blocked or stale attempt leaves the queue and assignments unchanged.
3. Create the Allocated assignment and reserve one unit for the stay in the same operation. Preserve the application, room and effective dates. Use the applicable room-type rent schedule for any rate shown. The student receives the assignment immediately.
4. Remove the applicant from the unallocated queue and lock student edits to the source application. Make the assignment visible to the student and pass its recorded outcome to 2.08.

If two staff members try to assign the last capacity unit, only the first valid allocation can take it. An invalid or failed allocation creates no assignment, reservation or notification of success.

### 2.3 Record check-in or a transfer

| Field | Value |
| --- | --- |
| Process ID | PR-S2-RES-03 |
| Primary actor | Accommodation Staff |
| Trigger | A student arrives or staff records an authorized room move. |
| Basis | Charter section 6.3.3, Room v0.4 and WBS 2.05 atomic transfers. Transfer authorization and arrival handling follow the approved RES-Q02 decision. |

**Check-in**

1. Verify that the student has an Allocated assignment effective for the arrival and that the room is Available. Use the existing approved student identity. A type that became Inactive after allocation does not by itself invalidate that reservation.
2. Check whether a cancellation request is Pending. If so, leave both records unchanged until the student withdraws the request or staff reviews it. Rejection removes this block. Approval cancels the assignment.
3. Record actual arrival and move the existing assignment to CheckedIn with its capacity reservation intact. Record a repeat of the same check-in as already completed. Refer a conflicting time or identity to correction.
4. If the student arrives outside the valid reservation interval or the room is unavailable, refer the case to Accommodation Staff for a valid assignment before check-in. Keep a valid reservation while the room issue is resolved. A change away from STUDYING after allocation prompts scoped staff review. An otherwise valid reservation remains eligible for check-in during that review.

**Transfer**

1. Record the resident, proposed target room, actual move time and reason. Accommodation Staff approves and records a move directly, with access to both source and destination rooms. A transfer begins from a CheckedIn assignment.
2. Validate the target room and its Active effective type, capacity throughout the resulting stay and the student's other assignments. Preserve the planned end unless staff explicitly authorizes a valid revised end as part of the move.
3. At the same effective instant, end the old assignment as CheckedOut with a transfer reason and open a linked CheckedIn assignment in the target room. Confirm both changes together so the resident has one effective room at the move time.
4. Publish the linked move to billing and occupancy. A transfer is a continuation of residence for the clearance process. If any target check fails, keep the original assignment and reservation.

For a late-recorded event, preserve the actual effective time and recorded time. Scoped Accommodation Staff may correct events directly, recording the reason and original/corrected values, checking affected history for conflicts and handing issued charge differences to 2.06. If an overstay conflicts with a future reservation, flag the affected room for resolution before another allocation or arrival. The continuing student's known occupation remains visible.

### 2.4 Cancel before check-in or record checkout

| Field | Value |
| --- | --- |
| Process ID | PR-S2-RES-04 |
| Primary actor | Student for the cancellation request. Accommodation Staff for disposition and departure. |
| Trigger | A student asks to cancel an allocated room or a resident leaves. |
| Basis | BA decisions in section 5.2, charter section 6.3.3 and WBS 2.05. Staff-initiated cancellation and financial clearance follow RES-Q01 and RES-Q03. |

**Student cancellation before check-in**

1. Accept a request against the student's own Allocated assignment before check-in. Require a nonblank reason and allow at most one Pending request per assignment.
2. While Pending, keep the assignment and capacity in place, and block check-in. The student may withdraw the request, leaving the assignment unchanged. Preserve the withdrawn request and prevent a later decision on it.
3. Accommodation Staff reviews the request in the assignment's building scope. Record reviewer and decision. A staff reason is optional for approval or rejection.
4. Approval cancels the assignment and releases capacity at the effective cancellation. Rejection leaves the assignment in place. The student may make a new reasoned request before check-in after rejection.
5. Show the student the decision. Preserve the source application and assignment. Cancellation does not return the old application to the queue. Any new application must meet the open-window and eligibility rules in 2.04.

**Staff-initiated cancellation or no-show**

- When an Allocated stay with a date-only end passes its existing capacity cutoff without check-in, flag it for staff review. The cutoff releases its counted capacity and leaves the record available for review.
- Scoped staff may record cancellation for a documented no-show or unusable assignment, with a reason and the recorded and effective times. Resolve any Pending student request through its existing review first. A room becoming unavailable alone does not cancel an assignment.
- Before the reservation cutoff, permit late check-in when the assignment and room are valid. After the cutoff, require a valid assignment before check-in. Open-ended reservations have no automatic no-show cutoff.
- Sprint 2 charges no separate no-show fee. A reservation without check-in contributes zero billable nights to 2.06.
- A checked-in resident uses checkout. A past planned end alone cannot cancel or end their stay.

**Checkout and financial clearance**

1. For a resident who requests checkout or reaches the planned end, verify the actual departure. Scoped Accommodation Staff records a verified early departure directly with its reason and actual date/time.
2. Record actual departure as CheckedOut at its effective time. Release the occupancy and capacity counts from that instant. Preserve outstanding balances and charge history for Finance Staff.
3. Keep administrative clearance separate from the departure record. Request the 2.06 result for the student's positive posted outstanding balances, including amounts still within their due period, and whether applicable final charges have been resolved. Show authorized Accommodation Staff only the information needed to complete clearance.
4. Finalize administrative clearance only when the finance result is complete and no positive posted balance remains across all the student's dormitory invoices. Pending payment claims do not reduce that balance. Keep clearance pending when debt or incomplete final charges prevent it. Recheck when Finance records a change.
5. A final partial month may await regular month-end billing under 2.06. Keep clearance pending until final charges are reconciled. Credit on another invoice does not offset positive debt, and pending payment claims leave posted debt outstanding.
6. Preserve both the departure and clearance records and their timestamps. Transfer effective residency facts to billing. A checkout event is never evidence of payment.

WBS 2.05 requires debt to block checkout. The charter records departure and handles remaining obligations separately. RES-Q03 resolves the conflict by recording verified departure immediately and holding administrative financial clearance for all positive posted debt and unresolved final charges.

## 3 Business rules

Existing rule IDs retain their source ownership. The approved local decisions in section 5 require derived implementation specifications and traceability.

| Basis | Rule |
| --- | --- |
| Source: BR-RM-01, 40 and 56 | Check simultaneous Allocated and CheckedIn reservations against effective capacity throughout each interval. Available status can coexist with a full room. |
| Source: BR-RM-52 and charter section 6.3.3 | New allocations need an Available room and Active effective type. Check-in requires an Available room and a valid Allocated reservation. |
| Source: BQ-11 and Q-06 / DEC-18 | Prevent overlapping assignments for the same student. One reservation consumes one bed-capacity unit. Room capacity provides the count without individually inventoried beds. |
| Source: WBS 2.05 | A transfer must either record both linked room changes or leave the prior assignment intact. |
| BA decisions: sections 5.1 and 5.2 | Assign the room immediately. A Pending pre-arrival cancellation request preserves the reservation and blocks check-in. |
| BA decision: RES-Q03 | Record verified physical departure and evaluate administrative financial clearance separately. |

## 4 Cross-process handoffs

| Counterpart | Information exchanged |
| --- | --- |
| [2.04 Applications](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md) | Ranked candidates, application revision and approval, preferences, dates and allocation cutoff. Allocation locks the application and removes it from the unallocated queue. |
| [2.06 Billing and debt](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md) | Room and effective assignment events, including corrections and linked transfers. Finance returns the balance basis and final-charge readiness needed for clearance. |
| [Occupancy](../../../../specs/005-occupancy-read-access/spec.md) | Recorded effective reservation and arrival/departure facts. Keep unavailable data distinct from zero. |
| [2.08 Notifications and debt reports](HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md) | Recorded allocation, cancellation and transfer outcomes for 2.08 notices, plus residency events for the source audit trail. |

## 5 BA decisions and approval

### 5.1 Immediate room allocation

On 24/11/2026 the BA confirmed that staff assignment gives the student the room immediately. Allocation creates the reservation, and check-in records actual arrival. Reconcile the earlier WBS wording about expired offers with this decision.

### 5.2 Student request to cancel before arrival

The BA confirmed staff review, a mandatory student reason, an optional staff reason, withdrawal while Pending, resubmission after rejection and one Pending request per assignment. The request blocks check-in until withdrawn or decided. Approval cancels the allocation. After check-in, requests to leave use checkout.

### 5.3 Approved walkthrough decisions

The BA user approved the consolidated walkthrough decisions on 29/11/2026 with the message **"approve"** in this conversation. This section records that human approval and the agreed scope and deferrals.

| ID | Approved decision and rationale |
| --- | --- |
| RES-Q01 | Review no-shows at the existing reservation cutoff. Scoped staff may cancel documented no-shows or unusable assignments with a reason after resolving pending student requests. Valid late arrivals can check in within the reservation interval. Require a valid assignment after expiry. Open-ended reservations have no automatic cutoff. No separate no-show fee applies. This retains existing capacity boundaries. |
| RES-Q02 | Scoped Accommodation Staff directly records verified early departures and reasoned event corrections. Transfers require both room scopes. Retain actual and recorded times and check history conflicts. Post-allocation enrollment changes prompt review while otherwise valid check-in remains available. This supplies timely residency facts to occupancy and billing. |
| RES-Q03 | Record actual departure and release capacity immediately. Hold financial clearance for all the student's positive posted dormitory balances, including amounts within their due period, and unresolved final charges. Await regular month-end final billing where needed. Pending claims and credits on other invoices do not clear debt. |
| RES-Q04 | Reserve one room-capacity unit per allocation under Q-06 / DEC-18. Sprint 2 uses room-level reservations. |
| RES-Q05 | Follow the approved ranked queue per suitable room and record eligibility-based skips. Preferences are advisory. Intakes share eligible rooms within staff building scope. Sprint 2 applies no gender restriction. Publish an exact allocation closing date and time before intake publication and reject confirmation at or after it. This refines the date supplied by approved 2.04. |

## 6 Review scenarios

| Scenario | Expected result |
| --- | --- |
| Two allocation attempts compete for the last place. | At most one reservation succeeds. No second allocation notice is generated. |
| A candidate stops STUDYING before staff allocates. | Do not allocate. Preserve the application for the 2.04 eligibility and queue rules. |
| The room is Available but an assigned period is full or a scheduled capacity change makes part of it full. | Block the new reservation. The room's operational status remains Available. |
| A student submits a second cancellation request, or one with a blank reason. | Reject the attempt. Keep the existing assignment and any Pending request. |
| Staff approves or rejects a cancellation without a staff reason. | Accept the decision. Approval cancels and releases capacity. Rejection preserves the assignment and allows a new request before check-in. |
| The student arrives with a Pending cancellation request. | Block check-in. Withdrawal or rejection removes the request block. After cancellation approval the assignment is ineligible for check-in. |
| A future allocation is viewed before its start. | The assignment view can show it as upcoming. The current-room lookup continues to use the effective reference. The reservation counts only in its period and adds no physical occupant before check-in. |
| The type becomes Inactive after a valid allocation, or the room becomes UnderMaintenance. | Type deactivation alone preserves the reservation. Check-in is blocked while the room is unavailable. |
| A date-only reservation ends on 30 June without check-in. | It stops counting at local midnight starting 1 July. Flag the case for no-show review. |
| A move to another building fails its scope or capacity check. | Preserve the old assignment. A successful move supplies one linked pair of events at the same effective time. |
| A student leaves at 09:00 and staff records it at 11:00 with a balance still due. | Reconstructed occupancy releases at 09:00. Debt holds administrative clearance and remains payable. |
| Allocation confirmation reaches the published cutoff exactly. | Refuse the allocation. Existing reservations retain their own check-in intervals. |
| The highest-ranked eligible candidate prefers a different room or has no recorded gender. | A suitable allocation may proceed within staff scope. Preferences are advisory and gender is not a matching restriction. |

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Expanded matching, immediate allocation, residency changes, cancellation and checkout for BA review. Retained confirmed decisions and identified proposed policies. |
| 0.2 | 29/11/2026 | Consolidated RES-Q01 to RES-Q05 walkthrough decisions and recorded the BA user's explicit approval. |
