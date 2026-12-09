# S2-F13 — Accommodation applications, ranking and appeals (backend)

**Feature branch** `docs/s2-f13-spec`, revised on `docs/s2-f13-r2` · **Created** 2026-12-02 · **Revised** 2026-12-08 (revision 3: PO acceptance Q1 and BA answers F13-BA-04 to 06 recorded; AC statuses set, AC-S2-F13-008-07 added, no other AC text changed) and 2026-12-09 (revision 4: BA answers F13-BA-07 to 15 on the application window; 001-01, 001-02, 001-04, 002-05, 002-07, 005-06 and 006-02 rewritten, 001-05 to 001-07 and 005-08 added, all `draft` until the PO accepts them) · **Feature directory** `specs/013-s2-applications/`

**Input**: WBS 2.04, "Implement room applications and policy-based priority ranking", as refined by the Accommodation Applications BSP v0.1 (approved for implementation) and the answers F13-BA-01 to F13-BA-15. This assignment covers the backend only.

Accommodation Staff publishes an intake (the BA's "application window") with fixed rules; only one runs at a time. Eligible students apply, edit or withdraw their own application. Staff reviews each application against profile evidence and awards up to two priority points. DMS keeps one reproducible ranked queue of approved, unallocated candidates for 2.05. Rejected students may file one formal appeal.

## Approval status

| Approval | Status | Evidence |
| --- | --- | --- |
| **BA approval of the business process** (BSP v0.1, APP-Q01 to APP-Q04) | CONFIRMED DECISION, 24/11/2026 | [APP] `**Status:** Decisions consolidated; approved for implementation` |
| **BA answers to this feature's questions** (F13-BA-01 to F13-BA-03) | CONFIRMED DECISION, relayed 2026-12-02 | [F13R] `| F13-BA-01 |` · [F13R] `| F13-BA-02 |` · [F13R] `| F13-BA-03 |` |
| **BA answers F13-BA-04 to F13-BA-06** | CONFIRMED DECISION, relayed 2026-12-08. F13-BA-04 gives a new intake direction that the BA is still refining (OPEN-13) | [F13R] `| F13-BA-04 |` · [F13R] `| F13-BA-05 |` · [F13R] `| F13-BA-06 |` |
| **BA answers F13-BA-07 to F13-BA-15** (application window) | CONFIRMED DECISION, relayed 2026-12-09. They settle the intake rules; B's reading of the default review deadline and the BA's go-ahead to code the intake are still open (OPEN-13) | [F13R] `| F13-BA-07 |` to [F13R] `| F13-BA-15 |` |
| **Approval of this implementation specification** (US/AC wording, scope, contracts) | CONFIRMED DECISION, relayed 2026-12-08: the PO accepts all 50 ACs of revision 1 and assumptions A-1 to A-3 (PO-F13-01 to 04) and the UnderReview reading (PO-F13-05). Each of those ACs carries this `approval_ref`. An AC is `ready` when nothing blocks it, otherwise `blocked`. AC-S2-F13-008-07 (from F13-BA-06) and the revision 4 ACs (from F13-BA-07 to 15) are `draft` until the PO accepts them (Q8, Q9) | [F13R] `| PO-F13-01 |` · [F13R] `| PO-F13-05 |` |

BA approval of the process does not make an AC `ready`. Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification.

## Assignment scope (backend only)

In scope: commands, queries, authorization, persistence invariants, concurrency, time boundaries, audit and the published contract for 2.05, verified through backend tests and OpenAPI.

Out of scope: screens, frontend code, mocks, frontend tests and frontend ACs. [Handoff and gap list](#handoff-and-gap-list-outside-this-assignment) records UI-dependent needs. Room matching, reservation, capacity and residency belong to 2.05 (D). Profile evidence storage belongs to the profile owner (A).

**Personas.** Accommodation Staff (intake, review, appeal decisions), Student (own applications and appeals), and, as denied callers, System Administrator, Housing Manager, Finance Staff and Maintenance Staff without the Accommodation Staff role. [APP] `### 1.2 Actors and authority` · [ROLES] `## Decision`

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [APP] Accommodation Applications BSP v0.1 | AUTHORITATIVE for PR-S2-APP-01 to 05; APP-Q01 to APP-Q04 are CONFIRMED DECISIONS | Primary source |
| [F13R] Approval record F13-BA-01 to 15, PO-F13-01 to 05 | CONFIRMED DECISION | Record scope before allocation, stay dates, shared queue, intake direction, appeal eligibility, application window rules; PO acceptance |
| [RES] Allocation and Residency BSP v0.2, RES-Q05 | CONFIRMED DECISION | Exact allocation closing date and time |
| [S2] Sprint 2 overview, [ROLES] role decision | CONFIRMED DECISION | Role split, handoffs |
| [CHARTER] §6.3.1, §6.3.2 | AUTHORITATIVE (charter) | One active application per period, reference number, no guarantee |
| [AUTH4] BR-AUTH-03, 04, 49 | AUTHORITATIVE; registered BRs | Active account, role and restriction checks |
| [MATRIX] access-control matrix | CONFIRMED DECISION (owner) | Review grant for Accommodation Staff |
| [WBS] row 2.04 | Planning source | Manual overrides superseded by APP-Q03 |
| [ERD] ERD v1 §11 | PROPOSAL (delegated design) | Lock order to extend; see [design-review.md](design-review.md) |
| [ACC], [RES] | Handoff counterparts owned by A and D | Inputs and outputs only |

[APP] defines one local rule, BR-S2-APP-01. It is not registered and its ID does not match the registry BR pattern (OPEN-10). ACs cite it by its literal locator and use basis `DECISION` otherwise. No BR is invented.

## User Scenarios & Testing

Each AC lists its basis, BR IDs, blockers and sources. A source is cited as `[KEY] literal locator`; the key resolves to a path in [Source keys](#source-keys) and the locator occurs verbatim in that file.

### US-S2-F13-001 — Configure and publish an intake (P1)

Accommodation Staff prepares an intake and publishes its fixed rules so students can read them before applying.

- **Persona:** Accommodation Staff
- **Postconditions:** A published intake whose window, stay dates, allocation closing instant, qualifying-document rules and ranking policy no longer change.
- **Independent test:** Create an intake, try to publish it without document rules (refused), complete it, publish, then try to change its policy (refused).
- **Sources:** [APP] `### 2.1 Configure and publish an intake` · [APP] `| APP-Q03 |` · [RES] `| RES-Q05 |`

#### AC-S2-F13-001-01 · Publish only a complete intake with dates in order · `draft`

Given an unpublished intake, when staff publishes it, then publication succeeds only if it has opening and closing instants, a review deadline, an exact allocation closing date and time, stay start and end dates, qualifying-document rules for each priority category and a ranking policy, with opening < closing < review deadline < allocation closing and stay start not after stay end. Otherwise publication is refused and the intake stays unpublished.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.1 Configure and publish an intake` · [RES] `| RES-Q05 |` · [F13R] `| F13-BA-07 |` · [F13R] `| F13-BA-04 |` · [F13R] `| PO-F13-02 |`

#### AC-S2-F13-001-02 · Keep a published policy fixed · `draft`

Given a published intake with zero or more applications, when staff changes its eligibility rules, document rules, ranking policy, window, review deadline, stay dates or allocation closing instant, then the change is refused and the intake is unchanged. Cancellation before opening (001-07) is the only change allowed.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.1 Configure and publish an intake` · [APP] `| APP-Q03 |` · [F13R] `| F13-BA-10 |`

#### AC-S2-F13-001-03 · Close the window at its closing instant and never reopen it · `blocked`

Given a published intake, when the clock reaches its closing instant, then submissions and student edits are refused from that instant. Any request to reopen or extend a closed window is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.1 Configure and publish an intake` · [APP] `### 1.4 Definitions and dates` · [APP] `| APP-Q03 |`

#### AC-S2-F13-001-04 · Let students read published intakes only · `draft`

Given published, cancelled and unpublished intakes, when a student lists intakes, then only published, not cancelled intakes are returned, with their window, review deadline, stay dates, allocation closing instant, document rules, ranking policy and the notice that applying does not guarantee accommodation.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.1 Configure and publish an intake` · [APP] `### 2.2 Submit, view, edit or withdraw an application` · [CHARTER] `#### 6.3.1 Accommodation application` · [F13R] `| F13-BA-15 |`

#### AC-S2-F13-001-05 · Set the review deadline · `draft`

Given an intake being prepared, when staff gives a review deadline with a date and time, then that instant is the deadline; a date without a time means the end of that day (00:00 of the next day, Vietnam time). When staff gives none, the deadline is the end of the seventh day after the closing date. A deadline not after the closing instant is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [F13R] `| F13-BA-04 |` · [F13R] `| F13-BA-09 |` · [F13R] `| F13-BA-07 |`

#### AC-S2-F13-001-06 · Run one intake at a time · `draft`

Given a published, not cancelled intake whose allocation closing instant is T, when staff publishes another intake whose opening instant is at or before T, then publication is refused. An intake that opens after T is accepted.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [F13R] `| F13-BA-04 |` · [F13R] `| F13-BA-08 |`

#### AC-S2-F13-001-07 · Cancel a published intake before it opens · `draft`

Given a published intake, when staff cancels it before its opening instant, then it is cancelled with an audit entry, is no longer listed to students, takes no submission and cannot be restored; staff may publish a new intake instead. A cancellation at or after the opening instant is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [F13R] `| F13-BA-15 |` · [APP] `| APP-Q03 |`

### US-S2-F13-002 — Submit an application (P1)

An eligible student applies to an open intake for a stay inside the intake's dates.

- **Persona:** Student
- **Postconditions:** Success: one Submitted application with a unique reference and submission time; no reservation. Failure: nothing recorded.
- **Independent test:** An eligible student submits once (accepted), submits again for the same intake (refused), and a second student with ON_LEAVE status is refused.
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [CHARTER] `#### 6.3.1 Accommodation application` · [APP] `| APP-Q01 |` · [F13R] `| F13-BA-02 |`

#### AC-S2-F13-002-01 · Record a valid submission without reserving capacity · `ready`

Given an Active Student account with an approved profile and enrollment STUDYING, a published intake whose window is open and valid input, when the student submits, then one Submitted application is recorded with a unique reference, its submission time and the declared priority claims and preferences. No reservation or room assignment is created.

- **Basis:** DECISION · **BR:** BR-AUTH-03 · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [CHARTER] `#### 6.3.1 Accommodation application` · [AUTH4] `| BR-AUTH-03 |`

#### AC-S2-F13-002-02 · Refuse ineligible students · `ready`

Given a student whose account is Inactive, whose profile is not approved, or whose enrollment status is ON_LEAVE, GRADUATED, WITHDRAWN or blank, when the student submits, then the submission is refused and nothing is recorded.

- **Basis:** DECISION · **BR:** BR-AUTH-03 · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `## 5 Review scenarios` · [AUTH4] `| BR-AUTH-03 |`

#### AC-S2-F13-002-03 · Accept submissions only inside the window · `blocked`

Given an intake that is unpublished, not yet open, or whose closing instant has been reached, when a student submits, then the submission is refused. A submission one instant before the closing instant is accepted; one at the closing instant is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `### 1.4 Definitions and dates`

#### AC-S2-F13-002-04 · Require stay dates inside the intake's dates · `blocked`

Given an intake with stay dates S to E, when a student submits or edits with requested dates s to e, then the request is accepted only if S ≤ s ≤ e ≤ E. A shorter stay inside the range is accepted.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [F13R] `| F13-BA-02 |` · [APP] `### 2.2 Submit, view, edit or withdraw an application`

#### AC-S2-F13-002-05 · Refuse a second active application · `draft`

Given a student with a Submitted, UnderReview or unallocated Approved application in an intake whose allocation closing instant has not passed, when the student submits another application, then it is refused. Rejected and Withdrawn applications, and applications of an intake whose allocation has closed, do not count.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [CHARTER] `#### 6.3.1 Accommodation application` · [F13R] `| F13-BA-08 |` · [F13R] `| F13-BA-14 |`

#### AC-S2-F13-002-06 · Refuse a stay that overlaps the student's room assignment · `blocked`

Given a student with an Allocated or CheckedIn assignment, when the student submits or edits with requested dates that overlap it counting both ends, then the request is refused. A non-overlapping future stay is accepted.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-03 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [CHARTER] `#### 6.3.2 Application review and room allocation`

#### AC-S2-F13-002-07 · Let only one of two simultaneous submissions succeed · `draft`

Given one student sending two valid submissions at the same time, when both are processed, then exactly one is recorded and the other is refused. Proven by a concurrent PostgreSQL test.

- **Basis:** TECHNICAL (constitution §VII concurrency tests) · **BR:** — · **Blocked by:** — · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [CONST] `### VII. Quality and Independent Challenge` · [F13R] `| F13-BA-08 |`

#### AC-S2-F13-002-08 · Require profile evidence for each claimed priority category · `blocked`

Given a student claiming disability/accessibility or financial hardship priority, when the student submits or edits, then each claimed category must reference at least one supporting file on the student's profile; otherwise the request is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-02 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `| APP-Q02 |`

#### AC-S2-F13-002-09 · Block a new application while an appeal for the intake is pending · `ready`

Given a student with a pending appeal against a rejection in an intake, when the student submits a new application for that intake, then it is refused. Once the appeal is decided, the normal checks apply.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `## 5 Review scenarios`

### US-S2-F13-003 — Read one's own application (P2)

A student sees the status and outcome of their own applications and nothing about other applicants.

- **Persona:** Student
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F13-003-01 · Return the student's own applications with result and position · `ready`

Given a signed-in student, when they read their applications, then each shows its reference, intake, status, requested dates, score and review reasons when decided, appeal outcome when any, and current queue position when it is in the queue, with an indication that the position may change.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `### 2.4 Rank and maintain the allocation queue` · [CHARTER] `#### 6.3.1 Accommodation application`

#### AC-S2-F13-003-02 · Hide other applicants · `ready`

Given an application owned by another student, when a student requests it by its identifier, then the response is the same as for a non-existent application. No response to a student contains another applicant's identity, evidence or score.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [AUTH4] `| BR-AUTH-04 |` · [CONST] `### III. Security, Data Ownership and Least Privilege`

### US-S2-F13-004 — Edit, withdraw and reapply (P1)

A student corrects or withdraws an application before allocation and may apply again while the window is open.

- **Persona:** Student
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `| APP-Q04 |`

#### AC-S2-F13-004-01 · Accept edits before closure and allocation · `ready`

Given an own Submitted, UnderReview or Approved application in an open window and not allocated, when the student edits requested dates, preferences, declarations or claims, then the edit passes the same checks as a submission (excluding the application itself from duplicate checks), the latest edit time becomes the application time, and the original submission time and edit history are kept.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `### 1.4 Definitions and dates`

#### AC-S2-F13-004-02 · Send an edited Approved application back to review · `ready`

Given an own Approved application, when the student edits it, then it becomes UnderReview, leaves the ranked queue and cannot be allocated until approved again.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-004-03 · Refuse edits after closure or allocation · `blocked`

Given an application whose window has closed or that has been allocated, when the student edits it, then the edit is refused and the application is unchanged.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-04 (allocated marker) · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-004-04 · Withdraw before allocation with an optional reason · `ready`

Given an own Submitted, UnderReview or unallocated Approved application, including after approval and after the window closed, when the student withdraws it with or without a reason, then it becomes Withdrawn, its history is kept and it leaves review, ranking and the queue.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-004-05 · Refuse withdrawal after allocation · `blocked`

Given an allocated application, when the student withdraws it, then the withdrawal is refused and the application is unchanged; the 2.05 cancellation request applies instead.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-04 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application`

#### AC-S2-F13-004-06 · Reapply as a new application · `ready`

Given a Withdrawn or Rejected application with no pending appeal, when the student submits a new application to the same intake while its window is open and current checks pass, then a new application is recorded with its own reference and time, inheriting no approval or time from the earlier one, which is preserved.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-004-07 · Serialize edits and withdrawals with reviews and allocation · `blocked`

Given an application being edited or withdrawn by the student while staff reviews it or 2.05 allocates it, when both commit attempts run concurrently, then the outcome equals one of the serial orders: no review decision applies to content the reviewer did not see, and no allocated application is edited or withdrawn. Proven by concurrent PostgreSQL tests.

- **Basis:** TECHNICAL · **BR:** — · **Blocked by:** OPEN-04 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `## 4 Handoffs and remaining delivery refinement` · [CONST] `### VII. Quality and Independent Challenge`

### US-S2-F13-005 — Review an application (P1)

Accommodation Staff checks eligibility and profile evidence, awards priority points and approves or rejects.

- **Persona:** Accommodation Staff
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [MATRIX] `| Review and process accommodation applications |` · [CHARTER] `#### 6.3.2 Application review and room allocation`

#### AC-S2-F13-005-01 · Approve or reject with a recorded decision · `blocked`

Given a Submitted or UnderReview application, when staff approves it or rejects it with a nonblank reason, then the result, reviewer, time, priority inputs and the evidence references used are recorded and the student can read the result. Rejection without a reason, or a decision on any other status, is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-02 (evidence references) · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [CHARTER] `#### 6.3.2 Application review and room allocation`

#### AC-S2-F13-005-02 · Require STUDYING at review · `ready`

Given an application whose student is not STUDYING at review time (other or blank status), when staff approves it, then approval is refused; staff may reject it with a reason.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-005-03 · Award zero to two priority points · `blocked`

Given claimed categories, when staff decides whether profile files support each claim against the intake's qualifying-document rules, then each supported category scores one point (disability/accessibility, financial hardship) for a total of 0 to 2. An unsupported claim scores zero and does not by itself reject an otherwise eligible application.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-02 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [APP] `| APP-Q02 |` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-005-04 · Re-review after an evidence change before closure · `blocked`

Given an Approved, unallocated application, when the student changes supporting profile files before the window closes, then the application returns to UnderReview, its previous evidence and decision are kept, and the latest-edit-time rule applies.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-02 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-005-05 · Use only pre-closure evidence after closure · `blocked`

Given an intake whose window has closed, when staff reviews one of its applications, then only profile files saved before the closing instant are used. Files changed later affect the intake only through an appeal.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-02 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-005-06 · Review timely applications until the review deadline · `draft`

Given applications submitted before the closing instant, when staff reviews them after closure and before the review deadline, then the review is accepted under the same rules. From the review deadline, ordinary reviews of that intake are refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.3 Review eligibility and profile evidence` · [F13R] `| F13-BA-04 |`

#### AC-S2-F13-005-07 · Refuse a review of content the reviewer did not see · `ready`

Given staff who loaded an application revision, when the student edits or withdraws it before the decision commits, then the decision is refused as stale and nothing is recorded.

- **Basis:** TECHNICAL · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.2 Submit, view, edit or withdraw an application` · [ERD] `### 11.1 Sprint 1 operations`


#### AC-S2-F13-005-08 · Reject unreviewed applications at the review deadline · `draft`

Given an intake whose review deadline is reached, when the deadline passes, then every Submitted and UnderReview application of it is rejected automatically, recorded at the deadline with the reason "Quá hạn xét duyệt" and the system as actor. The rejection can be appealed like any other (008-01), counting from the date of the deadline. Approved, Rejected and Withdrawn applications are unchanged.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [F13R] `| F13-BA-04 |` · [F13R] `| F13-BA-11 |` · [F13R] `| F13-BA-12 |` · [APP] `### 2.5 Submit and review a formal appeal`

### US-S2-F13-006 — Maintain one reproducible ranked queue (P1)

DMS orders approved, unallocated candidates from every intake open for allocation by one rule and keeps the inputs to reproduce it.

- **Persona:** Accommodation Staff (reader); DMS calculates
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [F13R] `| F13-BA-03 |` · [APP] `| BR-S2-APP-01 |`

#### AC-S2-F13-006-01 · Order the shared queue by score, time and reference · `ready`

Given approved, unallocated candidates from every intake whose allocation is open, when the queue is read, then it is one list ordered by total score descending, then application time ascending, then reference ascending.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [F13R] `| F13-BA-03 |` · [APP] `| APP-Q02 |`

#### AC-S2-F13-006-02 · Rank first when every timely application has a result · `draft`

Given an intake whose window has closed, when any timely application of it has no result and its review deadline has not been reached, then no initial ranking is produced. The first ranking is produced as soon as every timely application has a result, or at the review deadline, whichever comes first.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** none yet (PO to accept revision 4, Q9)
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [F13R] `| F13-BA-13 |`

#### AC-S2-F13-006-03 · Keep the queue limited to approved, unallocated candidates · `ready`

Given queue members, when one is withdrawn, edited back to UnderReview or allocated, then it leaves the queue at once; others keep their relative order.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F13-006-04 · Allow no manual reordering · `ready`

Given the queue, when any caller tries to move a candidate or set a position, then no such operation exists or the request is refused; positions change only through review, appeal and the ordering rule.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [APP] `| APP-Q03 |` · [APP] `| WBS 2.04 scope change |`

#### AC-S2-F13-006-05 · Reproduce any ranking from its retained inputs · `ready`

Given a ranking that was produced, when it is recalculated from its retained policy, scores, application times, references and evidence references, then it yields the same order.

- **Basis:** DECISION · **BR:** BR-S2-APP-01 (local, unregistered) · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `| BR-S2-APP-01 |` · [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F13-006-06 · Expire candidates at their intake's allocation closing instant · `blocked`

Given a candidate in the shared queue, when the allocation closing instant of their intake is reached, then they leave the queue and cannot be allocated.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-13 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [RES] `| RES-Q05 |` · [F13R] `| F13-BA-14 |`

#### AC-S2-F13-006-07 · Do not requeue a cancelled allocation · `blocked`

Given an allocated application whose allocation 2.05 cancels, when the cancellation completes, then the application does not re-enter the queue and its history is kept.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-04 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [APP] `## 5 Review scenarios`

### US-S2-F13-007 — Hand candidates to allocation atomically (P1)

2.05 reads the queue and consumes a candidate in the same transaction that creates the reservation.

- **Persona:** 2.05 allocation (system consumer), acting for Accommodation Staff
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [APP] `## 4 Handoffs and remaining delivery refinement` · [RES] `| RES-Q05 |`

#### AC-S2-F13-007-01 · Claim a current candidate inside the allocating transaction · `blocked`

Given an Approved, unallocated application whose revision matches the one 2.05 read, whose intake's allocation closing instant has not passed and whose student is STUDYING, when 2.05 claims it inside its transaction, then the application is marked allocated and locked against student edits in that transaction.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-04, OPEN-13 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [RES] `| RES-Q05 |`

#### AC-S2-F13-007-02 · Refuse a stale or ineligible claim without change · `blocked`

Given an application that is not Approved, already allocated, at a different revision, past its intake's allocation closing instant, or whose student is not STUDYING, when 2.05 claims it, then the claim is refused with a distinct reason and nothing changes. A non-STUDYING student keeps the approval.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-04, OPEN-13 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.4 Rank and maintain the allocation queue` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-007-03 · Never allocate one application twice · `blocked`

Given two concurrent claims for the same application, when both run, then at most one succeeds. Proven by a concurrent PostgreSQL test.

- **Basis:** TECHNICAL · **BR:** — · **Blocked by:** OPEN-04 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `## 4 Handoffs and remaining delivery refinement` · [CONST] `### VII. Quality and Independent Challenge`

#### AC-S2-F13-007-04 · Leave no trace when the allocating transaction rolls back · `blocked`

Given a successful claim inside a 2.05 transaction that later fails, when the transaction rolls back, then the application is unallocated, editable and in the queue as before.

- **Basis:** TECHNICAL · **BR:** — · **Blocked by:** OPEN-04 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `## 4 Handoffs and remaining delivery refinement`

### US-S2-F13-008 — File and decide a formal appeal (P2)

A rejected student appeals once within the deadline; any Accommodation Staff member decides it finally.

- **Persona:** Student, Accommodation Staff
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal` · [F13R] `| F13-BA-01 |`

#### AC-S2-F13-008-01 · Accept one appeal per rejection until the end of the seventh day · `ready`

Given a rejection made visible on date d in Vietnam time, when the student appeals with a nonblank reason before 00:00 of d + 8, then one pending appeal is recorded, even after the window closed. At or after 00:00 of d + 8, a blank reason or a second appeal against the same rejection is refused. Example: rejected 24 November 07:00, accepted at 23:59 on 1 December, refused at 00:00 on 2 December.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-008-02 · Accept optional supporting files with an appeal · `blocked`

Given an appeal, when the student attaches supporting files, then they are stored with the appeal within the agreed limits; an appeal without files is also accepted.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-07 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal`

#### AC-S2-F13-008-03 · Keep the rejection in force while an appeal is pending · `ready`

Given a pending appeal, when it is filed, then the application stays Rejected and out of the queue, and the rejected application and appeal are preserved.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal`

#### AC-S2-F13-008-04 · Let any Accommodation Staff member decide, once and finally · `ready`

Given a pending appeal, when any Accommodation Staff member, including the original reviewer, upholds or dismisses it, then the decision is recorded with reviewer and time and is final. A second decision on the same appeal is refused.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal` · [F13R] `| F13-BA-01 |`

#### AC-S2-F13-008-05 · Apply a successful appeal without displacing allocations · `blocked`

Given an upheld appeal while allocation is open, when staff approves the application or corrects its priority inputs, then the original decision and appeal outcome are kept and the candidate's queue position is recalculated. No existing allocation changes.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-02 (corrected priority inputs) · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal` · [APP] `## 5 Review scenarios`

#### AC-S2-F13-008-06 · Correct records only after allocation closes · `ready`

Given a timely appeal decided after the intake's allocation closing instant, when it is upheld, then the record is corrected but the application does not enter the queue and no allocation reopens.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 2.5 Submit and review a formal appeal` · [APP] `### 2.4 Rank and maintain the allocation queue`

#### AC-S2-F13-008-07 · Require STUDYING to uphold an appeal · `draft`

Given a pending appeal whose student is not STUDYING at decision time (other or blank status), when staff upholds it, then the decision is refused and nothing changes; staff may dismiss the appeal.

- **Basis:** DECISION · **BR:** — · **Blocked by:** — · **Approval:** none yet (PO to accept)
- **Sources:** [F13R] `| F13-BA-06 |` · [APP] `### 2.5 Submit and review a formal appeal`

### US-S2-F13-009 — Authorize and audit every operation (P1)

Only the right role acts; every write is audited; outcomes are available to notifications.

- **Persona:** every caller
- **Sources:** [MATRIX] `| Review and process accommodation applications |` · [ROLES] `## Decision` · [F13R] `| F13-BA-01 |` · [AUTH4] `| BR-AUTH-49 |`

#### AC-S2-F13-009-01 · Grant intake, review and appeal operations to Accommodation Staff only · `blocked`

Given callers with each role, when they call intake, review, queue or appeal-decision operations, then only Active Accommodation Staff succeed, regardless of building assignment before allocation. System Administrator, Housing Manager, Finance Staff and Maintenance Staff without that role are refused. Permissions combine across a person's roles.

- **Basis:** BR · **BR:** BR-AUTH-04, BR-AUTH-49 · **Blocked by:** OPEN-05 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [MATRIX] `| Review and process accommodation applications |` · [F13R] `| F13-BA-01 |` · [AUTH4] `| BR-AUTH-04 |` · [AUTH4] `| BR-AUTH-49 |`

#### AC-S2-F13-009-02 · Restrict student operations to the student's own records · `ready`

Given a signed-in Student, when they submit, edit, withdraw, read or appeal, then they act only on their own applications; staff accounts are refused these student operations.

- **Basis:** BR · **BR:** BR-AUTH-04 · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `### 1.2 Actors and authority` · [AUTH4] `| BR-AUTH-04 |`

#### AC-S2-F13-009-03 · Audit every write · `ready`

Given any successful intake, application, review, ranking or appeal write, when it commits, then one audit entry records actor, time, target and previous and new values. A refused command changes no business data.

- **Basis:** TECHNICAL · **BR:** — · **Blocked by:** — · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `| BR-S2-APP-01 |` · [CONST] `### III. Security, Data Ownership and Least Privilege`

#### AC-S2-F13-009-04 · Publish each review and appeal outcome once for notifications · `blocked`

Given a committed review or appeal decision, when 2.08 reads outcomes, then each appears exactly once with its recorded decision time; a delivery failure never changes that time.

- **Basis:** DECISION · **BR:** — · **Blocked by:** OPEN-09 · **Approval:** [F13R] `| PO-F13-01 |`
- **Sources:** [APP] `## 4 Handoffs and remaining delivery refinement`

### Edge Cases

- **Inclusive dates.** Stay overlap counts both start and end dates (30 June end, 1 July start is allowed). [APP] `### 1.4 Definitions and dates`
- **Closing instant exactly.** At the closing instant submissions and edits are refused; reviews continue until the review deadline. [APP] `### 1.4 Definitions and dates`
- **Review deadline exactly.** At the deadline instant ordinary reviews are refused and the automatic rejection applies (005-06, 005-08). [F13R] `| F13-BA-11 |`
- **Next intake.** A new intake opens only after the previous one's allocation has closed, so two intakes never allocate at the same time (001-06). [F13R] `| F13-BA-08 |`
- **Appeal deadline.** A calendar-day rule in `Asia/Ho_Chi_Minh`, not 168 hours. [APP] `### 2.5 Submit and review a formal appeal`
- **Equal scores and times.** Reference ascending breaks the tie. [APP] `### 2.4 Rank and maintain the allocation queue`
- **Enrollment change after approval.** Blocks allocation (007-02) but does not cancel approval. [APP] `### 2.4 Rank and maintain the allocation queue`
- **Withdrawal after closure.** Allowed before allocation; reapplying is not (window closed). [APP] `### 2.2 Submit, view, edit or withdraw an application`

## Requirements

### Functional Requirements

| Requirement | Interpretation | AC suffixes |
| --- | --- | --- |
| FR-001 · Intake | Complete intake to publish; fixed policy; window closes at its instant and never reopens | 001-01 to 001-04 |
| FR-002 · Submission | Eligibility, window, stay dates within intake, no duplicate or overlap, evidence per claim, appeal block, concurrency | 002-01 to 002-09 |
| FR-003 · Own reads | Own applications only, with score, reasons, appeal and position | 003-01, 003-02 |
| FR-004 · Edit and withdraw | Before closure and allocation; Approved edit returns to review; withdrawal before allocation; reapply | 004-01 to 004-07 |
| FR-005 · Review | Decision with reason, STUDYING gate, 0–2 points, evidence change rules, stale decision refused | 005-01 to 005-07 |
| FR-006 · Queue | One shared queue, ordering rule, membership, no manual override, reproducibility, expiry, no requeue | 006-01 to 006-07 |
| FR-007 · Allocation handoff | Claim in the allocating transaction; refusal reasons; no double allocation; rollback | 007-01 to 007-04 |
| FR-008 · Appeal | One appeal, calendar deadline, optional files, final decision, no displacement | 008-01 to 008-06 |
| FR-009 · Access and audit | Role grants without building scope before allocation, own data, audit, outcomes | 009-01 to 009-04 |

### Key Entities

- **Intake.** Window opening and closing instants, stay start and end dates, allocation closing instant, qualifying-document rules per category, ranking policy, published flag.
- **Application.** Student, intake, unique reference, status (Submitted, UnderReview, Approved, Rejected, Withdrawn), allocated marker, requested dates, preferences, declarations and claims, original submission time, application time, revision and edit history.
- **Review decision.** Result, reason, reviewer, time, per-category points and evidence references used.
- **Ranking record.** Inputs and resulting order kept for reproduction (BR-S2-APP-01).
- **Appeal.** Rejected application, reason, optional files, filing time, decision, reviewer and time.
- **Owned elsewhere.** Account status, profile status, enrollment and profile files (A). Room assignments and reservations (D).

## Integration contracts

| ID | Contract | Producer → consumer | Existing | Proposed | Approval needed |
| --- | --- | --- | --- | --- | --- |
| C-01 | Student eligibility: account Active, profile approved, enrollment status | A → B (also D) | `StudentEligibility` r1.1, agreed (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1) and on `main` (#47) | — | A |
| C-02 | Profile evidence files with immutable versions and upload time; "files as of instant" | A → B | `ProfileEvidence` agreed (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-2); code on `feat/s2-f12-evidence`, not on `main` | A's code on `main` | A |
| C-03 | Student assignment overlap over inclusive dates | B declares, D implements (L-7) | none | `AssignmentOverlapProbe`, [contracts/allocation-queue.md](contracts/allocation-queue.md) r2 §6 | D implements; B owns the interface |
| C-04 | Ranked candidates and claim inside the allocating transaction | B → D | none | `AllocationQueue` and `AllocationClaim`, [contracts/allocation-queue.md](contracts/allocation-queue.md) r2 (F13-D-02; D's C-01 and C-02) | D + lead |
| C-05 | Operation grants | A/lead → B | `ACCOMMODATION_APPLICATION_REVIEW` only | intake and appeal operations in one catalog change for B, C and D (L-4) | lead + A + PO |
| C-06 | Review and appeal outcomes, audit event types and audit scope (2.08 N-01, N-05, N-08) | B → 2.08 | `ApplicationOutcomeFeed`, `AccommodationAuditScope` declared by A (PR #60) | [contracts/notification-producer.md](contracts/notification-producer.md) r1: outcome kinds, event-type list, scope rule "all" (F13-BA-01) | A (2.08 owner) + lead |

## Sprint 1 impact

No Sprint 1 ID, status or wording changes. New operations must keep System Administrator without accommodation grants (AC-S1-F02-005-03, 005-05, 005-06 stay as they are; the permission test is extended by whoever edits the catalog).

## Success Criteria

### Measurable Outcomes

1. **SC-001** Every backend-observable scenario in [APP] `## 5 Review scenarios` reproduces its expected result.
2. **SC-002** In repeated concurrent runs, one student never holds two active applications for one intake or two overlapping active applications, and one application is never allocated twice.
3. **SC-003** Recalculating any retained ranking yields the same order.
4. **SC-004** No student response discloses another applicant's identity, evidence or score.
5. **SC-005** Each committed write produces exactly one audit entry; refused commands change nothing.

## Assumptions

- **A-1 Valid intake dates.** Publication also requires opening before closing and stay start not after stay end. Confirmed: [F13R] `| PO-F13-02 |`; extended to the review deadline and allocation closing by [F13R] `| F13-BA-07 |`.
- **A-2 Application time.** Only student edits change the application time; staff decisions do not. [APP] `### 1.4 Definitions and dates`. Confirmed: [F13R] `| PO-F13-03 |`.
- **A-3 Allocated marker.** The application records that it was allocated through the claim in C-04; 2.04 does not read room assignments for this. Confirmed: [F13R] `| PO-F13-04 |`.
- **A-4 Notifications.** 2.04 stores outcomes; 2.08 delivers notices.
- **A-5 UnderReview.** Opening an application does not change its status; a Submitted application is reviewed directly. Only an edit of an Approved application, or a change of its evidence, moves it to UnderReview and out of the queue. Confirmed: [F13R] `| PO-F13-05 |`.
- **A-6 Default review deadline.** F13-BA-09 says a date without a time means the end of that day. B reads the default "one week after closing" the same way: the end of the seventh day after the closing date (closing 15 July 17:00 → deadline 23 July 00:00). To be confirmed by the BA (Q10).
- **A-7 Appeal period after an automatic rejection.** The rejection is recorded at the deadline instant, and its date in Vietnam time starts the 7-day period, as for any rejection (008-01). For a deadline of 23 July 00:00 the date is 23 July and the appeal is open until 31 July 00:00. To be confirmed by the PO (Q9).

## Open items and blockers

| ID | Question | Owner | Blocks (AC suffixes) |
| --- | --- | --- | --- |
| OPEN-01 | Student eligibility contract (C-01). Resolved: agreed (`backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` X-1) and implemented on `main` (#47) | — | — |
| OPEN-02 | Profile evidence files and versions (C-02). Shape agreed (07 X-2); waits for A's code on `main` | A | 002-08, 005-01, 005-03, 005-04, 005-05, 008-05 |
| OPEN-03 | Assignment overlap probe (C-03). Shape and semantics agreed in contract r2 §6 (B-1, B-4); waits for D's implementation | D | 002-06 |
| OPEN-04 | Claim contract (C-04). Lock order decided (L-2); D owns the transaction; per-student key decided (B-3). The lock helper is D's `platform.persistence.lock.TransactionKeyLock` (C-14, design accepted at L-15 in `05-approval-record-s2-f14.md`). Waits for D's and the lead's agreement to the r2 text and for the helper on `main` | D + lead | 004-03, 004-05, 004-07, 006-07, 007-01 to 007-04 |
| OPEN-05 | New operations in the permission catalog (C-05). Decided as one change (L-4); not delivered | Lead + A + PO | 009-01 |
| OPEN-06 | Module placement. Resolved: module `application`, changelog before `accommodation/` (L-10) | — | — |
| OPEN-07 | Appeal file storage and limits. Decided: PostgreSQL, immutable versions, PDF/JPEG/PNG, at most 5 MB each (07 X-2). The appeal-file table still needs the architect's G6 | Architect | 008-02 |
| OPEN-08 | Shared queue (F13-BA-03) across intakes. Superseded by F13-BA-04 and F13-BA-05: only one intake runs at a time; F13-BA-08 "B" confirms that two intakes never allocate at the same time | — | — |
| OPEN-09 | Outcome records for 2.08 (C-06). Mechanism decided (L-8); B published the kinds, event types and scope rule in [contracts/notification-producer.md](contracts/notification-producer.md) r1 on 2026-12-09; waits for A's acceptance | A (2.08) + lead | 009-04 |
| OPEN-10 | `trace.py` Sprint 2 IDs. Resolved: the checker accepts them on `main` (#45) | — | — |
| OPEN-11 | Feature ID. Resolved: S2-F13 in `specs/013-s2-applications`; 2.05 is S2-F14 (L-1) | — | — |
| OPEN-12 | ERD for the new tables. Resolved as a process: feature-local [data-model.md](data-model.md), reviewed by the architect at G6 (L-5) | Architect | — |
| OPEN-13 | Intake model. Rules answered by F13-BA-04 to F13-BA-15 and written as revision 4 ACs. Still open: the BA's go-ahead to code the intake (the F13-BA-04 hold), B's reading of the default review deadline (A-6), and the PO's acceptance of the revision 4 ACs and A-7 (Q9) | BA + PO | 001-01 to 001-07, 002-03, 002-04, 002-05, 005-06, 005-08, 006-02, 006-06, 007-01, 007-02 |

Design findings are in [design-review.md](design-review.md).

Decision IDs L-1 to L-11, B-1 to B-6, AR-2 and BA-5 are recorded in `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`, `02-approval-record-s2-f14.md` and `03-approval-record-s2-f14.md` on branch `docs/s2-f05-spec`, signed off by the PO on 2026-12-05 and not yet on `main`. B's own answers to B-1, B-4 and B-5 are in [approval-record.md](approval-record.md).

## Approval checklist

An AI cannot approve these. Record approver, role and date for each.

- [x] **Q1** PO/BA: accept the US/AC set of this specification (revision 1), including assumptions A-1 to A-3. PO, 2026-12-08: [F13R] `| PO-F13-01 |`.
- [ ] **Q2** A: OPEN-01, OPEN-02.
- [ ] **Q3** D + lead: OPEN-03, OPEN-04.
- [ ] **Q4** Lead: OPEN-05, OPEN-06, OPEN-07, OPEN-09 to OPEN-12.
- [x] **Q5** BA: OPEN-08. Superseded by F13-BA-04 and F13-BA-05, 2026-12-08; the new direction is OPEN-13.
- [ ] **Q7** BA: refined intake documents (OPEN-13). Answers F13-BA-07 to 15 recorded 2026-12-09; the go-ahead to code is in Q10.
- [ ] **Q8** PO: accept AC-S2-F13-008-07 (F13-BA-06).
- [ ] **Q9** PO: accept the revision 4 ACs 001-01, 001-02, 001-04 to 001-07, 002-05, 002-07, 005-06, 005-08, 006-02, and assumption A-7.
- [ ] **Q10** BA: confirm A-6, and lift the F13-BA-04 hold on coding the intake.
- [x] **Q6** Sprint 2 sources registered and locked (#43); the checker accepts Sprint 2 IDs (#45). [registry-delta.json](registry-delta.json) is applied with the code (tasks T003).

## Source-scope exclusions

| Excluded | Reason |
| --- | --- |
| Room matching, reservation, capacity, check-in, cancellation, checkout | 2.05, [APP] `### 1.1 Purpose and scope` |
| Offer acceptance or expiry | [APP] `### 1.1 Purpose and scope` |
| Manual ranking overrides (WBS wording) | [APP] `| WBS 2.04 scope change |` |
| A separate evidence-verification workflow | [APP] `### 2.3 Review eligibility and profile evidence` |
| Profile evidence upload and storage | A (2.03), [APP] `### 1.2 Actors and authority` |
| Notification delivery | 2.08 |
| Building scope before allocation | [F13R] `| F13-BA-01 |` |

## Handoff and gap list (outside this assignment)

| Need | Source | Owner |
| --- | --- | --- |
| Intake, application, review, queue and appeal screens | [APP] `### 2.2 Submit, view, edit or withdraw an application` | Frontend |
| Text that submission does not guarantee accommodation and that position may change | [APP] `### 2.2 Submit, view, edit or withdraw an application` | Frontend |
| Student notices for review and appeal outcomes | [APP] `## 4 Handoffs and remaining delivery refinement` | 2.08 |

## Gate status

| Gate | Status |
| --- | --- |
| G1 Source inventory | PASS: Sprint 2 sources registered and locked on `main` (#43) |
| G2 Design gate | OPEN for slices S0 to S2; OPEN as design direction for S3 to S6 (`backend/docs/reviews/sprint2/14-approval-record-s2-f13.md` AR-1) |
| G3 Registry validates | NOT TESTED for this feature: the delta is applied with the code; main registry passes unchanged |
| G4 Spec accepted | PASS for the 21 `ready` ACs (PO-F13-01, 2026-12-08). The revision 4 ACs wait for Q9; AC-S2-F13-008-07 waits for Q8 |
| G5 Plan, checklist, tasks, analyze | Slices S0 to S2: [tasks.md](tasks.md) and [analysis-report.md](analysis-report.md); not reviewed |
| G6 Schema re-check | OPEN for the six tables of [data-model.md](data-model.md) (14 AR-2); appeal files pending |
| G7 to G9 | NOT TESTED: no code |

## Source keys

| Key | Repository path |
| --- | --- |
| [APP] | `backend/docs/ba/Business Process Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md` |
| [F13R] | `specs/013-s2-applications/approval-record.md` |
| [RES] | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` |
| [S2] | `backend/docs/ba/Business Process Specification/Sprint_2_Business_Process_Specifications.md` |
| [ROLES] | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` |
| [ACC] | `backend/docs/ba/Business Process Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md` |
| [AUTH4] | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` |
| [CHARTER] | `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [ERD] | `backend/docs/design/erd-v1.md` |
| [CONST] | `.specify/memory/constitution.md` |

[APP]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md
[F13R]: approval-record.md
[RES]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md
[S2]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md
[ROLES]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Role_Responsibilities_Decision.md
[ACC]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md
[AUTH4]: ../../backend/docs/ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md
[CHARTER]: ../../backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md
[WBS]: ../../backend/docs/DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv
[MATRIX]: ../../backend/docs/ba/access-control-matrix.md
[ERD]: ../../backend/docs/design/erd-v1.md
[CONST]: ../../.specify/memory/constitution.md
