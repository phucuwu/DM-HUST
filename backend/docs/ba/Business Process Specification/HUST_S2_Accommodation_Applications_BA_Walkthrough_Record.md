# Business Process Specification: Accommodation Applications and Priority Ranking

> Historical walkthrough. The [approved application specification](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md) and later [Sprint 2 approval record](Sprint_2_Business_Process_Specifications.md#approval-record) control current policy. This file is locked as historical evidence; its draft proposals grant no implementation authority.

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.1  
**Status:** Draft for BA review; not approved for implementation  
**Date:** 24/11/2026  
**Sprint task:** WBS 2.04

**Adopted role update:** [Facilities/accommodation responsibilities](Sprint_2_Role_Responsibilities_Decision.md) supersede earlier actor assignments where they conflict. Accommodation Staff is one role, including profile approval, application policy and staff building assignments. Reconcile historical sources and implementation before delivery.

## 1 Overview

### 1.1 Purpose

Let eligible students apply for a defined accommodation period and give Accommodation Staff a reviewable, policy-based priority order.

### 1.2 Scope

Application windows, submission, own-status viewing, evidence review and priority ranking. Room allocation and assignments are handled by WBS 2.05. Approval of an application does not itself reserve capacity.

### 1.3 Actors

Student submits and views their own application. The single Accommodation Staff role owns application windows, eligibility/priority policy and application processing under the adopted role split. Housing Manager owns facilities. Policy details and change/override procedures remain open.

### 1.4 Sources and decision status

Primary references: Charter §§6.3.1–6.3.2; sprint plan WBS 2.04; Auth v0.4 profile gates; current access-control matrix.

“Source” below means a requirement is present in an existing source, not a new approval of this draft. In a source conflict, use the confirmed decisions in the BA source guide and record the remaining conflict for BA resolution. New process IDs, state vocabulary and detailed workflow arrangements in this document are proposals unless explicitly attributed to an existing process. No technical contract, role grant or production readiness is implied.

- [Sprint plan](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter v0.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Auth v0.4](Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md)
- [Room v0.4](HUST_Room_Management_Process_Specification_v0.4.md)
- [Current permission matrix](../access-control-matrix.md)
- [Student profile specification](../../../../specs/003-student-accounts/spec.md)
- [Student profile business guide](../../student/profiles.business.md)
- [Occupancy specification](../../../../specs/005-occupancy-read-access/spec.md)

### 1.5 Definitions and states

Application period identifies an intake. Requested accommodation period identifies the intended stay. They are different concepts. Proposed application states are Submitted, UnderReview, Approved and Rejected. Student withdrawal before room allocation is confirmed in section 5.3; the Withdrawn outcome is distinct from rejection. The ranked queue and formal appeals are confirmed in section 5.7; their detailed lifecycle rules remain under APP-Q04.

## 2 Business processes

### 2.1 Configure application window and policy

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-APP-01 |
| Primary actor | Accommodation Staff |
| Trigger | A new accommodation intake is planned |
| Basis | Charter §6.3.1 supports announced periods; configuration and policy-version workflow is proposed. |

#### Preconditions

Authorized Accommodation Staff and operational dates are agreed before publishing.

#### Required information

Intake reference, opening/closing instants, requested stay dates, eligibility and versioned priority policy.

#### Main flow

1. Define the intake, eligibility criteria, preferences and supporting evidence requirements.
2. Define ranking factors, weights and tie-breaking rules.
3. Review policy and intended room restrictions.
4. Publish the window and the policy applicable to it.

#### Alternative flows

Missing ranking or eligibility decisions: keep the window as an unpublished proposal. Closed windows cannot reopen and policy is frozen after the first submission under section 5.5. Published policy cannot change even before the first submission.

#### Postconditions

Students can identify the application window and applicable policy.

### 2.2 Submit application and view status

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-APP-02 |
| Primary actor | Student |
| Trigger | Student requests accommodation during an open window |
| Basis | Charter §6.3.1 and WBS 2.04. |

#### Preconditions

Active Student account with approved profile and enrollment status STUDYING, as confirmed in section 5.2. Current residents may apply for a future stay that does not overlap their existing assignment, as confirmed in section 5.1. Other eligibility checks await APP-Q01.

#### Required information

Intake, requested accommodation dates, required declarations, optional preferences and priority evidence.

#### Main flow

1. Show the window, requirements and notice that submission does not guarantee accommodation.
2. Student enters required information and submits.
3. Validate eligibility, window, completeness and duplicate/conflicting applications.
4. Record the application with a reference number and submission time.
5. Show the student's own application and current status.
6. While the application window is open and no room has been allocated, allow edits to the student's own submitted application under section 5.4, validating the changed application against the submission checks. An edit to an approved application returns it to UnderReview and blocks room allocation until Accommodation Staff approves it again.
7. Before room allocation, allow the student to withdraw their own application under section 5.3; a withdrawn application cannot proceed to allocation.

#### Alternative flows

Closed window, incomplete information, enrollment status other than STUDYING, or active duplicate for the intake: reject. Requested stay overlaps an existing assignment or an active application for the same student, including across different intakes: reject under section 5.1. Apply the active-state definition in section 5.6. Foreign student's record: deny.

#### Postconditions

One valid submission is recorded; no room or bed is reserved.

### 2.3 Review eligibility and priority evidence

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-APP-03 |
| Primary actor | Accommodation Staff |
| Trigger | A submitted application awaits review |
| Basis | Charter §6.3.2; WBS 2.04. Detailed review and evidence states are proposed. |

#### Preconditions

Staff has application-processing authority and permitted record scope.

#### Required information

Application, profile facts, evidence and decision reason.

#### Main flow

1. Open the application and inspect completeness and eligibility, including current enrollment status. If current enrollment status is ON_LEAVE, GRADUATED, WITHDRAWN or blank, reject the application as ineligible with a reason under section 5.2. STUDYING is required for approval at review.
2. View supporting images/files stored on the student profile while reviewing claimed priority factors. No separate evidence-verification workflow applies; scoring and evidence-use details remain under APP-Q02.
3. Record the application review and resulting priority inputs under the agreed scoring policy; required input detail and evidence references remain under APP-Q02.
4. Approve an eligible application or reject it with a reason under the approved policy.
5. Expose the permitted result to the student.

#### Alternative flows

Unsupported priority claims: treatment remains under APP-Q02; no automatic points rule has been agreed. Concurrent review: proposed behavior is to require reload before overwriting a decision.

#### Postconditions

An application review result exists; no standalone evidence-verification record or room assignment is created.

### 2.4 Rank applications at window close

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-APP-04 |
| Primary actor | Accommodation Staff |
| Trigger | The application window closes |
| Basis | WBS 2.04 requires verified ranking at close and logged overrides; manual overrides are prohibited by the superseding BA decision in section 5.5. |

#### Preconditions

Ranking policy, ties and evidence cut-off rules have been approved.

#### Required information

Eligible applications, verified priority factors, policy version and any authorized input-correction history.

#### Main flow

1. Select the closed intake.
2. Rank eligible applications using verified factors and the agreed tie-breakers.
3. Record the ranking inputs, policy version and result.
4. Reject manual ranking overrides. Correct verified inputs through the authorized review process and recalculate under section 5.5; post-close correction rules remain open.
5. Pass the approved candidate order to the allocation process.

#### Alternative flows

Unresolved evidence, ties or late changes: follow the approved policy; no invented fallback. Manual ranking override: deny.

#### Postconditions

A reproducible ranked candidate list is available for allocation.

## 3 Business rules

Existing BR/PR identifiers retain their original owner and meaning. New BR-S2 identifiers below are proposed and local to this draft; they are not registered as approved requirements.

| Status | Reference | Rule |
| --- | --- | --- |
| Source | Charter §6.3.1 | At most one active application per student for a given application period; submission does not guarantee accommodation. |
| Source | WBS 2.04 | Reject duplicate/conflicting applications, rank verified priorities at window close and log overrides. |
| Proposed | BR-S2-APP-01 | Store the policy and verified factors used for each ranking so the outcome can be explained later. |

## 4 Cross-process handoffs

Use the [Sprint 2 reading guide](Sprint_2_Business_Process_Specifications.md) for upstream and downstream ownership. All consumers must preserve the source record, its effective period and the viewer's permissions. Detailed timing, correction and failure policies remain subject to the decisions below.

## 5 BA decisions and remaining questions

### Allocation terminology

The BA confirmed immediate room allocation without student acceptance. Application approval alone reserves no capacity. Allocation creates the room assignment and reserves capacity under 2.05; the enrollment gate and student-edit lock apply at that event. There is no pending offer or offer expiry. Cancellation of an allocated room follows the request-and-review process in the allocation specification, section 5.2.

### 5.1 Current residents applying for a future stay

On 24/11/2026, the BA confirmed that current residents may apply for a future stay, provided the requested stay does not overlap their existing assignment. Current residency alone does not disqualify a student. Other eligibility requirements still apply. The BA then selected **"1 july"** for an existing stay ending on 30 June. For this eligibility check, the existing stay includes its end date, so a subsequent stay must start after that date. A new stay starting on 30 June conflicts; one starting on 1 July does not. The BA also confirmed that DMS rejects a new application whose requested stay overlaps an existing active application for the same student, even across different intakes. For example, an active August-December application prevents a September-January application. The end-date rule above applies when checking overlap. Active application states are confirmed in section 5.6. This decision does not settle billing proration or physical check-in/check-out times.

### 5.2 Enrollment eligibility

On 24/11/2026, after reviewing the existing optional enrollmentStatus field, the BA confirmed that only students with **STUDYING** status may apply. Reject submission when the status is ON_LEAVE, GRADUATED, WITHDRAWN or blank. This adds an application eligibility requirement without making enrollment status mandatory for all student profiles. The BA also confirmed that, if a student applies while STUDYING but changes to ON_LEAVE before review, Accommodation Staff must reject the application as ineligible and record the reason. Submission-time eligibility does not preserve eligibility in this case. The BA then confirmed the same review rule for every status other than STUDYING: reject when current status is ON_LEAVE, GRADUATED, WITHDRAWN or blank, recording the reason. The BA also confirmed that DMS must block allocating a room if an approved applicant is no longer STUDYING. The enrollment block is lifted when the status returns to STUDYING; all other allocation eligibility checks still apply. This decision does not cancel the approved application or guarantee later allocation. Enrollment changes after room allocation or during residency remain open.

### 5.3 Student withdrawal before room allocation

On 24/11/2026, the BA confirmed that students may withdraw their own application before a room is allocated, including while awaiting review or after approval. Record the outcome as Withdrawn and exclude it from further review, ranking and room allocation. Preserve the application history. The BA also confirmed that, after withdrawal, the student may submit a new application for the same intake while its application window remains open. The withdrawn application is retained as history and does not count as active for duplicate or overlap checks. The new application must pass the current submission checks and receives its own reference and submission time; it does not inherit the withdrawn application's approval. The BA confirmed that a withdrawal reason is optional. Allow withdrawal without a reason; retain any reason the student supplies with the withdrawal history. A new application after withdrawal uses its own submission time, or its latest edit time if later edited, under section 5.4. Withdrawal after room allocation remains subject to the cancellation-request process in the allocation specification.

### 5.4 Editing a submitted application

On 24/11/2026, the BA confirmed that students may edit their own submitted application while the application window is open, without withdrawing and submitting a new application. Edits must still satisfy submission eligibility, required information and duplicate/overlap checks. The BA confirmed that editing an approved application requires Accommodation Staff to review it again before a room may be allocated. The edited application returns to UnderReview, and its previous approval cannot authorize allocation. Accommodation Staff reviews the updated application and priority evidence before recording a new decision. The BA confirmed that ranking uses the latest edit time rather than the original submission time when an application has been edited. Preserve the original submission time and edit history for audit. For an application with no edits, use its submission time. This settles the time value used, not the priority categories, weights or position of time among tie-breakers. Editable fields are confirmed in section 5.6. The BA also confirmed that students are blocked from editing once the application window closes. Reject edits at or after the closing instant and leave the application unchanged. The BA confirmed that allocating a room immediately blocks student edits, even while the application window is still open. For example, a room allocated on 25 August locks student editing although the window closes on 30 August. Whether an application can be reused or edited after its room assignment is cancelled remains open at the 2.04/2.05 boundary. Closed windows cannot reopen, as confirmed in section 5.5.

### 5.5 Window and policy governance

In the grilling round on 24/11/2026, the BA decided that closed application windows cannot reopen. Eligibility and ranking policy may not change after the first application is submitted for the intake. Reject those changes without altering existing applications or policy. The BA subsequently prohibited changes even before the first submission: eligibility and ranking policy are fixed from publication. This supersedes the earlier first-submission freeze boundary; unpublished drafts may still be prepared before publishing.

Manual ranking overrides are prohibited. Correct verified inputs through the authorized review process and recalculate rather than manually moving candidates. This supersedes the WBS 2.04 requirement for logged overrides for this draft; reconcile that scope change in the sprint source before implementation. Rules for corrections after window close remain to be defined.

### 5.6 Editable fields and active applications

The BA confirmed that students may edit requested stay dates, preferences, declarations and evidence before allocation while the window is open. Validate the changed application and apply the existing re-review and latest-edit-time rules. Student profile changes remain a separate process.

Submitted, UnderReview and unallocated Approved applications count as active for duplicate and overlap checks. Rejected and Withdrawn applications do not. After allocation, the assignment itself is checked for conflicting stays. An application's own record is not a duplicate of itself during editing.

### 5.7 Ranked queue and formal appeals

The BA confirmed that approved applicants without an available room remain in the ranked queue for later allocation, using the same ranking rules. Queue duration, student-visible information and removal rules remain open.

Formal appeals of rejected applications are included in Sprint 2 task 2.04. They are not deferred to an informal correction process. Appeal deadlines, grounds, evidence, reviewer, outcomes and effects on ranking remain to be decided. No automatic reversal of rejection or admission to the ranked queue is implied by filing an appeal.

### 5.8 Priority and evidence model

In the next grilling round, the BA adopted documented disability/accessibility needs and documented financial hardship as priority categories. Scoring and supporting-file handling are confirmed in section 5.10; exact qualifying criteria and acceptable documents remain to be finalized. For equal priority scores, earlier application time ranks first; use latest edit time for edited applications and submission time otherwise. A final tie when both score and application time match remains open.

The BA clarified that there is no separate evidence-verification workflow for now. Students save supporting images/files on their student profile, and Accommodation Staff can view them while reviewing applications. Do not introduce separate verified-evidence states or a standalone verification process. How staff records the resulting priority inputs, which profile evidence version a decision uses, and how later profile-evidence changes affect review/ranking remain open. The initial no-points proposal was not adopted as a standalone verification rule. Section 5.10 subsequently confirms that staff assesses whether profile files support each claim during application review, and only supported claims earn points. Profile evidence storage is a cross-document scope addition requiring reconciliation with 2.03 and the student profile specification.

### 5.9 Appeal and queue decisions

The BA adopted a seven-calendar-day appeal period after rejection, even if the application window has closed. The BA clarified that the deadline is rounded by calendar day, not exactly 168 elapsed hours: a rejection recorded at 07:00 on a given date may be appealed through the end of the calendar date seven days later. For example, rejection on 24 November permits appeal through 1 December at 23:59 and the remaining seconds of that day; reject from 2 December at 00:00. The dormitory business timezone and communication trigger remain to be confirmed. Any Accommodation Staff member may review an appeal, including the original reviewer, subject to operational record scope. No different-reviewer requirement applies.

Each intake has a published allocation closing date. The ranked queue expires at that date; detailed effects on pending appeals and applications remain open.

### 5.10 Scoring, evidence changes and appeals

The BA accepted all seven recommendations in the next round:

- Award one point for disability/accessibility needs and one point for financial hardship, added together for a total of zero to two. Neither category grants automatic approval. For equal scores use earlier application time first, using latest edit time where edited.
- Each claimed category requires a supporting file on the student profile. During application review, Accommodation Staff decides whether the file supports the claim; there is no separate evidence-verification workflow. Only supported claims earn the category point.
- Changing supporting profile files after application approval and before allocation returns the application to review. Preserve the evidence used for each review decision. Details of post-close changes and effects across multiple applications remain to be resolved.
- An appeal requires a reason. Additional supporting files are optional.
- A successful appeal approves the application or corrects its priority inputs as appropriate, then recalculates its place in the queue. It guarantees no room and displaces no existing allocation.
- Each rejection permits one appeal; the appeal decision is final for that rejection.
- Initial ranking waits until all applications submitted on time have been reviewed. Window closure stops student application edits and submissions; staff continues review.

These decisions supersede earlier statements that scoring, unsupported-claim treatment, appeal outcomes and unfinished-review handling were wholly open. Exact qualifying documents, final ties and deadline boundaries remain to be finalized.

### 5.11 Remaining questions

These are questions, not selected defaults. A flow that depends on an unanswered question remains incomplete for implementation.

| ID | Decision needed | Affected area |
| --- | --- | --- |
| APP-Q01 | Confirm whether any additional intake eligibility restrictions apply beyond the settled account/profile, STUDYING and non-overlap gates. Distinguish application eligibility from room-matching restrictions owned by 2.05. | Submission and matching |
| APP-Q02 | Disability/accessibility needs and financial hardship are the agreed categories. Define scores, qualifying criteria, acceptable profile evidence and handling of unsupported claims. Staff reads profile evidence during application review, without a separate verification workflow. Equal scores use earlier application time first, based on latest edit time where edited. Define the final tie-breaker and evidence snapshot/change rules. Define handling of applications still awaiting review at window close. | Ranking cannot be finalized |
| APP-Q03 | Closed windows cannot reopen, policy freezes after the first submission and manual ranking overrides are prohibited. Policy is fixed from publication, including before the first submission. Decide corrections to reviewed priority inputs after window closure. Reconcile the override scope change with WBS 2.04. | Authority and fairness |
| APP-Q04 | Editable fields and active states are confirmed in section 5.6. Appeals are allowed within seven calendar days and reviewed by any scoped Accommodation Staff member. Queue duration ends at the published allocation closing date. Define appeal grounds and the deadline timezone/communication trigger, treatment of rejected applications, queue visibility/removal, and reuse of an application after allocation cancellation with 2.05. Clarify edits to rejected applications and applications under appeal. | State transitions and exceptions |

The room-allocation lifecycle, cancellation-request rules, no-shows, enrollment changes after allocation and checkout belong to 2.05. They do not need to be fully specified here, but the handoff must remain consistent.

## 6 Review scenarios

These scenarios are review aids, not approved acceptance criteria. Cases that depend on an open policy need expected outcomes added after the decision.

- A current resident may submit an otherwise eligible application for a future stay that does not overlap their existing assignment. Current residency alone is not a rejection reason.
- For an existing assignment ending on 30 June, a requested stay starting on 30 June conflicts; one starting on 1 July passes this non-overlap check. Other eligibility requirements still apply.
- An active August-December application prevents another September-January application by the same student, even in a different intake.
- A student withdraws their own application before room allocation: record Withdrawn and exclude it from further review, ranking and allocation. This remains allowed after application approval while no room has been allocated.
- A student withdraws and submits a new application for the same intake while its window is open: allow submission if current checks pass, retain the withdrawn record, and do not carry over its approval. After the window closes, withdrawal does not permit a new submission.
- A student withdraws before room allocation without supplying a reason: allow withdrawal. If a reason is supplied, retain it with the withdrawal history.
- A student edits their own submitted application while the window is open: allow an otherwise valid edit without requiring withdrawal and resubmission. Reject edits that fail submission checks. If the application was approved, return it to UnderReview and require Accommodation Staff approval again before a room can be allocated.
- A student attempts an edit at or after the application window closes: reject the edit and preserve the existing application and review state.
- A room is allocated on 25 August while the window closes on 30 August: student edits are blocked immediately on room allocation.
- A student submits on 1 August and edits on 5 August: ranking uses 5 August as the application time, retaining 1 August as the original submission time in history. Other ranking factors and tie-break order remain subject to APP-Q02.
- A closed window cannot reopen. A policy change after publication, even before the first submission, or a manual ranking override is rejected.
- Submitted, UnderReview and unallocated Approved applications block duplicates/overlaps; Rejected and Withdrawn do not. Existing assignments are checked separately.
- An approved applicant without a matching room remains in the ranked queue under the same ranking rules.
- A rejected applicant has a formal appeal route; filing alone does not reverse the rejection. Detailed appeal expectations await the appeal policy.
- A second active application in the same intake is refused.
- A student with ON_LEAVE, GRADUATED, WITHDRAWN or blank enrollment status cannot submit an application. STUDYING passes the enrollment check but does not bypass other eligibility rules.
- A student submits while STUDYING and has ON_LEAVE, GRADUATED, WITHDRAWN or blank status at review: Accommodation Staff rejects the application as ineligible and records the reason.
- Staff views supporting images/files on the student profile during application review; no standalone evidence-verification flow is required. Priority scoring remains subject to APP-Q02.
- An approved applicant whose current enrollment status is not STUDYING cannot receive a room allocation. Returning to STUDYING removes this enrollment block but does not guarantee allocation.
- An approved application without allocation has no capacity reservation.

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Initial draft and BA walkthrough decisions on enrollment, overlap, withdrawal, resubmission, editing and immediate-allocation handoff. Ranking, window governance and remaining lifecycle decisions are still open. |
