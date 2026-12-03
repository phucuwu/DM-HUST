# Business Process Specification: Accommodation Applications and Priority Ranking

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.1  
**Status:** Decisions consolidated; approved for implementation  
**Date:** 24/11/2026  
**Sprint task:** WBS 2.04

## 1 Overview

### 1.1 Purpose and scope

Eligible students apply during an announced intake window. Accommodation Staff reviews applications and profile evidence, and DMS produces a reproducible ranked queue for room allocation. This specification includes student editing, withdrawal, resubmission and formal appeals.

Application approval does not reserve capacity. Task 2.05 owns immediate room allocation, capacity, cancellation requests, check-in, transfers and checkout. There is no separate room offer awaiting acceptance or offer expiry.

### 1.2 Actors and authority

Students act on their own applications and supporting profile files. The single Accommodation Staff role owns intake windows and policy, reviews applications and appeals, and processes accommodation within permitted operational record scope. Any scoped Accommodation Staff member may review an appeal, including the original reviewer. System Administrator status alone grants no accommodation authority. Housing Manager owns facilities and room configuration.

The [role responsibilities decision](Sprint_2_Role_Responsibilities_Decision.md) supersedes historical actor assignments. Profile-file storage is a scope addition to reconcile with 2.03 and the student profile specification; existing code is not evidence of delivery.

### 1.3 Sources and decision status

This version 0.1 records approved business scope, as stated in its header and revision history and confirmed by the later Sprint 2 index. Process IDs remain stable. Source registration and locking now cover this document; derived implementation ACs, contracts and delivery evidence remain subsequent work.

- [Sprint plan](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter v0.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Auth v0.4](Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md)
- [Room v0.4](HUST_Room_Management_Process_Specification_v0.4.md)
- [Current permission matrix](../access-control-matrix.md)
- [Student profile specification](../../../../specs/003-student-accounts/spec.md)
- [Student profile business guide](../../student/profiles.business.md)
- [Occupancy specification](../../../../specs/005-occupancy-read-access/spec.md)

The [walkthrough record](HUST_S2_Accommodation_Applications_BA_Walkthrough_Record.md) preserves the earlier draft and decision history. Superseded proposals and open questions in that record are not current policy.

### 1.4 Definitions and dates

- An intake identifies an application period. Its application window has opening and closing instants and a separate published allocation closing date.
- A requested stay is the accommodation date range. Both start and end dates count for overlap checks. If an existing stay ends on 30 June, the next stay may begin on 1 July, not 30 June. Billing and physical arrival/departure time rules are separate.
- Application states are Submitted, UnderReview, Approved, Rejected and Withdrawn. Submitted, UnderReview and unallocated Approved applications are active for duplicate/overlap checks. Rejected and Withdrawn are not. Allocated stays are checked through their assignments.
- The ranked queue contains approved, unallocated applicants. Approval and a queue position do not guarantee a room.
- Application time is the latest edit time for an edited application, otherwise its submission time. Preserve the original submission time and edit history. A new application after withdrawal or rejection has its own application time.
- Deadlines use Vietnam time, Asia/Ho_Chi_Minh. Student edits and submissions stop at the application closing instant. Appeals use the calendar-day rule in section 2.5.

## 2 Business processes

### 2.1 Configure and publish an intake

**Process ID:** PR-S2-APP-01  
**Actor:** Accommodation Staff

1. Prepare an unpublished intake with its opening/closing instants, requested stay dates, allocation closing date, eligibility rules, evidence requirements and ranking policy.
2. List the qualifying documents for each priority category in the policy before publication. These are intake configuration, not a separate evidence-verification workflow.
3. Publish the window and policy so students can read the requirements before applying.
4. Keep the published eligibility and ranking policy fixed, even before the first submission. Reject changes after publication.
5. Close submissions and student application edits at the closing instant. A closed window cannot reopen.

Do not publish an intake with missing required dates, qualifying-document rules or ranking configuration. No additional Sprint 2 application eligibility restrictions apply beyond section 2.2; room-specific restrictions belong to 2.05 matching.

### 2.2 Submit, view, edit or withdraw an application

**Process ID:** PR-S2-APP-02  
**Actor:** Student

**Submission requirements**

- Active Student account, approved profile and current enrollment status STUDYING. ON_LEAVE, GRADUATED, WITHDRAWN and blank enrollment status are ineligible.
- Open application window, complete intake-required information and valid requested stay dates.
- No other active application for the same intake and no overlapping active application across intakes.
- No overlapping existing room assignment. Current residents may apply for a non-overlapping future stay.

**Flow**

1. Show intake requirements, policy, requested stay dates, optional preferences and the notice that submission does not guarantee accommodation.
2. Student enters dates, preferences, declarations and priority claims. Supporting images/files are saved on the student profile. Each claimed priority category requires supporting profile evidence.
3. Validate the requirements and record a Submitted application, unique reference and submission time. Submission creates no reservation.
4. Student may view their own application, score, review reasons, appeal result and queue position when available. Explain that position may change. Do not disclose other applicants' identities or evidence.
5. While the window is open and before allocation, allow edits to requested stay dates, preferences, declarations and evidence, subject to the same submission checks. Exclude the application's own record from duplicate checks. Profile data corrections follow the separate profile process.
6. An edit to an Approved application returns it to UnderReview and removes its authority for allocation until approved again. Use latest edit time for ranking and retain history. Reject edits after window closure or room allocation without changing the application.
7. Before allocation, allow withdrawal, including after approval and after window closure. A reason is optional. Record Withdrawn, retain history and remove it from review, ranking and allocation.
8. After withdrawal, allow a new application for the same intake only while its window is open and current checks pass. Do not inherit the previous application's approval or time.
9. A rejected student may submit a corrected new application while the window is open instead of appealing. Block a new application while an appeal for that intake is pending. Preserve the rejected record.

Reject unauthorized access, invalid edits, duplicate/conflicting stays and submissions outside the window. Withdrawal after allocation uses the 2.05 cancellation-request process instead.

### 2.3 Review eligibility and profile evidence

**Process ID:** PR-S2-APP-03  
**Actor:** Accommodation Staff within permitted record scope

1. Open a Submitted or UnderReview application and check completeness, current eligibility and profile evidence. STUDYING is required at review; reject other or blank enrollment status with a reason.
2. Review claimed priority categories against the intake's published qualifying-document rules. Decide whether the profile files support each claim during this application review. There is no standalone evidence-verification workflow or separate verified-evidence state.
3. Award one point for supported disability/accessibility needs and one point for supported financial hardship. Add the points for a total of zero to two; unsupported claims earn no category point. Priority does not bypass eligibility or guarantee approval.
4. Approve an eligible application or reject with a reason. Retain the reviewer, result, priority inputs and the evidence used for the decision. Expose the permitted result to the student.
5. Before application closure, a change to supporting profile files after approval and before allocation requires another application review. Preserve the previous evidence and decision; apply the latest-edit-time rule to the affected application.
6. After application closure, students may still change their profile evidence, but normal intake review uses evidence saved before closure. Later evidence can affect that intake only through a formal appeal. This qualifies the earlier general evidence-change re-review decision.

Staff may continue reviewing timely applications after closure. An unsupported priority claim alone contributes zero points; it does not reject an otherwise eligible application. Missing basic eligibility information still prevents approval.

### 2.4 Rank and maintain the allocation queue

**Process ID:** PR-S2-APP-04  
**Actor:** Accommodation Staff; DMS calculates order

1. After the application window closes, finish reviewing all applications submitted on time before producing the initial ranking.
2. Rank approved, unallocated candidates by total priority score descending, then application time ascending, then application reference number ascending for an exact tie.
3. Retain ranking inputs, policy, evidence references and calculation history so the result can be reproduced.
4. Prohibit manual ranking overrides. Correct reviewed inputs through application review or a successful appeal and recalculate; do not manually move candidates ahead of others.
5. Keep approved candidates without an available room in the ranked queue under the same rules until the published allocation closing date. Show students their own current position with a change notice.
6. Pass candidate order and eligibility/evidence references to 2.05. Before allocation, recheck STUDYING status. A non-STUDYING status blocks allocation until restored; it does not automatically cancel application approval.
7. Room matching remains subject to 2.05 restrictions and availability. Staff allocation immediately creates Allocated, reserves capacity and locks student application edits. Application approval alone does none of these.
8. Remove withdrawn or allocated candidates from the unallocated queue. Successful appeals can recalculate positions without displacing existing allocations.
9. At the allocation closing date, expire the queue. Timely appeals may still be reviewed and records corrected, but cannot reopen allocation or guarantee accommodation.
10. Cancellation of an allocation does not automatically return its application to the queue. A new application requires an open submission window and must pass current checks; preserve the earlier history.

### 2.5 Submit and review a formal appeal

**Process ID:** PR-S2-APP-05, stable local identifier
**Actors:** Student and Accommodation Staff

1. Make the rejection and its reason visible in DMS. The appeal period starts from that calendar date in Vietnam time.
2. Accept one appeal per rejection through the end of the date seven calendar days later, even after the application window closes. For rejection on 24 November at 07:00, accept through the end of 1 December; reject from 2 December at 00:00. This is not a 168-hour timer.
3. Require a nonblank appeal reason; additional supporting files are optional. Preserve the rejected application and the appeal submission. Filing does not reverse rejection or place the student in the approved queue.
4. Any Accommodation Staff member with permitted scope may review, including the original reviewer. Review the reason and relevant evidence against the fixed intake policy and eligibility rules.
5. If successful, approve the application or correct priority inputs as appropriate, retaining the original decision and appeal outcome. Recalculate its queue position while allocation remains open. If unsuccessful, retain rejection and expose the outcome.
6. The appeal decision is final for that rejection; do not accept a repeat appeal against it. A timely appeal reviewed after allocation closes may correct records but does not reopen allocation or displace residents.

## 3 Business rules and source reconciliation

Existing BR/PR identifiers retain their owner and meaning. BR-S2-APP-01 below belongs to the approved business scope. Document-level source registration does not establish implementation ACs or test coverage for these local identifiers.

| Reference | Current rule or reconciliation |
| --- | --- |
| Charter section 6.3.1 | One active application per student per intake; complete information; submission does not guarantee accommodation. |
| BR-S2-APP-01 | Retain ranking inputs, policy and reviewed evidence references to explain and reproduce results. |
| WBS 2.04 | Duplicate/conflict checks and ranking remain. Profile evidence replaces an application-specific upload/verification interpretation; no separate verification workflow is introduced. |
| WBS 2.04 scope change | The BA prohibits manual ranking overrides, superseding the sprint requirement for logged overrides. Reconcile the planning source explicitly. |
| Auth/profile sources | STUDYING gates application submission, review and allocation; it remains optional for profiles generally. Profile evidence storage/review access needs reconciliation with 2.03 and the student profile contract. |
| Role decision | Accommodation Staff owns windows, policy and review; historical Housing Manager responsibilities require source reconciliation. |
| WBS 2.05 boundary | Immediate allocation supersedes expired-offer terminology. Cancellation requests, arrival and checkout remain in 2.05. |

## 4 Handoffs and remaining delivery refinement

- **2.03 to 2.04:** account status, approved profile, current enrollment status and scoped access to supporting files. Preserve evidence used in decisions without treating later profile changes as historical changes.
- **2.04 to 2.05:** approved candidate order, policy, requested stay, preferences, current eligibility, evidence/decision history and allocation closing date. Recheck capacity, room restrictions and enrollment before allocation.
- **2.08:** consume recorded review, appeal and allocation outcomes under its separately refined notification and access rules. A notification failure must not silently rewrite the recorded decision date.
- Technical refinement covers upload limits/types, storage/version references, access enforcement, concurrency, deterministic reference ordering and API/UI contracts. These do not authorize new business policies.
- Each intake must supply its actual dates and qualifying-document lists before publication. These are operational policy configuration under this specification, not missing global priority categories or weights.

### BA decision register

| Review ID | Resolution |
| --- | --- |
| APP-Q01 | Application gates and stay boundaries settled; no additional Sprint 2 submission restrictions. Room matching is owned by 2.05. |
| APP-Q02 | Two additive one-point categories; profile evidence assessed during review; higher score, earlier application time, reference ascending. Review/evidence cut-off rules settled. |
| APP-Q03 | No reopening, policy fixed from publication, no manual overrides. WBS reconciliation remains required. |
| APP-Q04 | Active states, edits, withdrawals, corrected applications, ranked queue and formal appeals settled in section 2. |

The recorded BA approval covers this consolidated version 0.1. Source reconciliation and document registration are recorded in the linked report. Implementation specifications, acceptance contracts and executable delivery remain subsequent work.

## 5 Review scenarios

1. A current resident ending 30 June may request a stay starting 1 July. A 30 June start conflicts. An overlapping active application conflicts even in another intake.
2. Non-STUDYING or blank enrollment blocks submission and approval at review. A later change away from STUDYING blocks allocation until restored.
3. Valid edits before closure/allocation use latest edit time; editing an Approved application requires another review. Closure or allocation rejects student edits.
4. Withdrawal requires no reason, preserves history and releases the active-application block. A new submission during the open window has its own time and review.
5. A pending appeal blocks a new application for that intake. Rejected and Withdrawn records otherwise do not count as active applications.
6. Supported claims in both categories score two, one category scores one, neither scores zero. Staff reads profile files during application review without a separate verification flow.
7. Equal scores use earlier application time; identical times use reference ascending. Manual reordering is refused.
8. A profile-evidence change before closure invalidates affected pre-allocation approval for re-review. After closure, later evidence affects the intake only through appeal; retain earlier evidence.
9. Initial ranking waits for all timely applications to be reviewed. Approved candidates without rooms remain queued until the published allocation closing date.
10. A rejection visible on 24 November at 07:00 permits appeal late on 1 December, but not at 00:00 on 2 December, in Vietnam time.
11. An appeal needs a reason; extra files are optional. Any scoped Accommodation Staff member may decide it, including the original reviewer. A repeat appeal for the same rejection is refused.
12. A successful appeal changes the record and queue as applicable, without taking an existing allocation from another student. After allocation closes, it corrects records without reopening allocation.
13. A published policy cannot change even with zero applications; a closed window cannot reopen. An unpublished intake missing its document rules cannot publish.
14. Students see their own result, score, reasons, appeal outcome and queue position, with no other applicant's identity or evidence exposed.
15. Cancelling a room allocation does not automatically restore the old application to the queue; any new submission must satisfy the open-window and eligibility checks.

## 6 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | BA decisions consolidated and approved for implementation. Version remains 0.1. |
