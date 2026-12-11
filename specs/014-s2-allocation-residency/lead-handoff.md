# S2-F14 handoff to the lead: round-2 outcome, open questions and reconciliation proposals

**Feature** S2-F14 (formerly S2-F05), WBS 2.05 (owner D) · **Date** 2026-12-06 · **Revision** 4, round-4 answers applied · **Status** PROPOSAL for review. No implementation, no migration, no approval by an agent.
**Inputs** [spec.md](spec.md) revision 9 · [design-review.md](design-review.md) r8 · [data-model.md](data-model.md) · [plan.md](plan.md) · [DEC2] to [DEC4], answers of 2026-12-05 · [DEC5], answers of 2026-12-06.

This handoff does four things:

1. It separates what is confirmed, proposed, deferred and still unresolved for 2.05 (section 1).
2. It records the round-2 answers against the questions as asked, and asks the questions still open, with options, source evidence, consequences, tests and the deciding owner (section 2).
3. It lists what is still unanswered from round 1 (section 3).
4. It proposes changes to files that D does not own, for their owners to review (section 4).

D has edited none of those files. Every AC affected by an open question stays `blocked` until its owner answers (section 5).

**How answers are recorded.** D copies each answer verbatim, with the answerer's name, role and date when given, into a numbered record under `backend/docs/reviews/sprint2/`. Round 2 is in [DEC3] (`02-approval-record-s2-f14.md`) and round 3 in [DEC4] (`03-approval-record-s2-f14.md`), which also records the PO's sign-off of [DEC2] and [DEC3]. Round 4, the consolidated sheet, is in [DEC5] (`05-approval-record-s2-f14.md`; `04-` is reserved for the gate file). A later round goes into a new numbered record. An authorized human then locks each record. D does not complete a partial answer, and does not treat a recommendation as a decision. An answer without a name, role and date is recorded as "relayed", as in [DEC2] and [DEC3].

## 1 Status of 2.05 behavior

### 1.1 Confirmed

| Behavior | Evidence |
| --- | --- |
| Allocation is immediate. There is no offer, acceptance or expiry. | RES `### 5.1 Immediate room allocation` |
| Allocation follows the queue per suitable room and records skips. Preferences are advisory and there is no gender matching. The closing instant is exact. | RES `\| RES-Q05 \|` |
| Each reservation takes one room-capacity unit. There are no inventoried beds. | RES `\| RES-Q04 \|`; `01-ba-decisions.md` `\| Q-06 \|` |
| Cancellation requests: a student reason is mandatory and a staff reason is optional. A Pending request blocks check-in. One Pending request per assignment. The student may withdraw a request and resubmit after a rejection. | RES `### 5.2 Student request to cancel before arrival` |
| No-show review happens at the cutoff, with no no-show fee. A staff cancellation comes only after any Pending request is resolved. | RES `\| RES-Q01 \|` |
| Staff record corrections directly, with a reason. A transfer needs scope over both rooms. An enrollment change prompts review. | RES `\| RES-Q02 \|` |
| A departure is recorded at once. Clearance is separate and is held by any positive posted balance or unresolved final charge. | RES `\| RES-Q03 \|` |
| 2.05 handles no money. Clearance compares C's whole-VND posted balance with zero, so no rounding question arises in 2.05. | RES `\| RES-Q03 \|`; C `validation-limits.json` money `NUMERIC(28,0)` |
| Business dates use Vietnam time. | RES `### 2.1` ("Vietnam time"); C `validation-limits.json` `businessTimezone` |
| Two intervals per assignment. Continuation check-in. Reversal of a mistaken check-in or checkout. A review item after a final clearance. No allocation to an Inactive account. An overstay blocks a conflicting allocation or arrival. No extra no-show list. Effective times are not in the future. Sprint 1 dispositions. Global lock order, checker patch, catalog change, gate file, dependency rule, cursor feed, effective-start column and `EXCLUDE`. | [DEC2] BA-1 to BA-7, PO-1, PO-2, L-2 to L-8, AR-2. These are relayed answers; no approver name, role or date is recorded. |
| Feature folder and IDs (S2-F14, `specs/014-s2-allocation-residency/`) and 2.08 owned by A. Clearance finalizes automatically and staff see only state, blocking categories and reference time. Skip reasons are system-determined. A transfer may only keep or shorten the stay. Cancellations, transfers and continuations can be reversed. 2.08 serves the accommodation audit review with D's scope check. `application/` before `accommodation/`, `btree_gist` in `platform/`, one timeout and retry policy. | [DEC3] L-1, BA-8 to BA-12, L-9 to L-12. Relayed answers; no approver name, role or date is recorded. |
| A change in a shared module is made by the feature that needs it, under lead review: D writes housing's `RoomCapacityLock`, switches occupancy and adds the scheduler; the first of B and D adds the per-student key. C opens a cursor feed to D, which a scheduled D job reads. The PO approved and signed [DEC2] and [DEC3]. | [DEC4] L-13, C-6; "PO (lead)", 2026-12-05; no name given. |
| The PO accepts six ACs one by one: 004-01 to 004-03, 008-01, 008-02 and 009-03. The architect passes G2 on the design and G6 on `cancellation_request`. Also decided: student endpoints S-1 to S-4 frozen as v1; C-06, C-14, C-16 and C-17 accepted; S1 merges when complete; the full lock order with the `student` tier; DR-39, DM-10 (`REVERSED`), G-1 (staff resolve review items), G-3 and G-4; B-1; C-1 (billing guard) and C-2 (`residency_stay` id); C-3, C-4 and C-6 agreed; A-3 and A-4. | [DEC5]; relayed 2026-12-06, no name given. A-1, A-2, A-5, G-2, C-5, R-18 and B's own r2 are unanswered. |

### 1.2 Proposed by D, open to objection (no question asked)

These are engineering choices that the sources leave open. They block nothing. A reviewer who objects turns a proposal into a question. [DEC3] records no objection to P-02 to P-05 and P-08, which round 2 put to reviewers; that is not an approval. [DEC5] accepts P-10 and P-11 ("không phản đối, đồng ý").

| ID | Proposal | Evidence | Reviewer |
| --- | --- | --- | --- |
| P-01 | Instants are ISO-8601 in UTC and stored as `timestamptz(6)`. Business dates are `yyyy-MM-dd` in `DMS_BUSINESS_TIMEZONE`. All intervals are half-open. | B `http-api.md` ("Times are ISO-8601 instants in UTC"); C `timestampFractionDigits` 6; RES `### 1.4` | Architect |
| P-02 | The effective time is optional on check-in, transfer, checkout and staff cancellation. When omitted, the server clock at recording is used. When given, it must not be later than the recording instant, with no tolerance. This avoids refusals caused by client clock skew. | [DEC2] PO-1 (A-1) | PO, frontend lead (DTO) |
| P-03 | The effective cancellation of an approved request is the decision instant. A decision before the stay starts cancels the whole reservation. | RES `**Student cancellation before check-in**` step 4 | PO |
| P-04 | "Hold the affected match" means refusing the confirmation with a distinct error when eligibility (A) or room facts (housing) are unavailable. Nothing is recorded, the candidate keeps their position, and no "held" state is stored. | RES `### 2.1` last paragraph ("Matching reserves no capacity") | PO |
| P-05 | The student's own view shows: status, room and building labels, stay dates, an "upcoming" marker, the request status, the decision, the decision time and the optional staff reason. It never shows the reviewer's identity, another student, or any amount. | RES `### 1.2`, `### 2.4` step 5 ("Show the student the decision"); B `OwnApplication` shows "latest decision (result, reason, score)" | PO, frontend lead |
| P-06 | Reasons must be nonblank and at most 1000 code points. | C `reasonMaxCodePoints` 1000; RES `### 5.2` | Architect |
| P-07 | Error and paging envelopes follow B and C: page from 0, default size 20, maximum 100. Errors are `AUTH_REQUIRED`, `FORBIDDEN`, `CSRF_INVALID`, `NOT_FOUND`, and 409 business codes. D drafts `contracts/http-api.md` at plan time and freezes the DTOs with the frontend lead before shipping. | B `http-api.md`; `backend/docs/architecture.md` | Lead, frontend lead |
| P-08 | Operations per action (table below). A clearance belongs to the building of the stay's final room. | [MATRIX] rows 29 to 42; RES `### 1.2`; `Operation` javadoc (self-service by ownership) | Lead, A, PO (with L-4) |
| P-09 | An approval writes one `CANCELLATION_DECIDED` outcome that carries the request reference (DR-30). | NOT `### 2.1` | Architect, 2.08 owner |
| P-10 | Only an event that no later residency event of the same stay depends on can be reversed; staff reverse the later event first. A reversed approval leaves the cancellation request with its recorded decision, linked to the reversal. | DR-38; [DEC3] BA-10 | PO, architect |
| P-11 | D's scope check for 2.08 answers "in scope" when at least one room that an audit entry affects is in the staff member's building scope. | The read rule of P-08 ("The assignment's room is in scope"); NOT `### 2.4` ("Accommodation audit history follows its source-process permissions") | A, PO |

P-08 operation map. Operation names are the suggestions decided for one change under [DEC2] L-4.

| Action | Caller | Operation | Scope rule |
| --- | --- | --- | --- |
| Read candidates for a room; allocate | Accommodation Staff | `ROOM_ALLOCATE` | The room is in scope |
| Read assignments | Accommodation Staff | `ASSIGNMENT_READ` | The assignment's room is in scope |
| Check in, including continuation | Accommodation Staff | `CHECK_IN_RECORD` | Every room involved is in scope |
| Transfer | Accommodation Staff | `ROOM_TRANSFER` | Both rooms are in scope |
| Decide a cancellation request | Accommodation Staff | `ASSIGNMENT_CANCELLATION_DECIDE` | The room is in scope |
| Staff cancellation | Accommodation Staff | `ASSIGNMENT_CANCEL` | The room is in scope |
| No-show review list | Accommodation Staff | `NO_SHOW_LIST_READ` | Rooms in scope only |
| Checkout | Accommodation Staff | `CHECK_OUT_RECORD` | The room is in scope |
| Correct or reverse an event | Accommodation Staff | `RESIDENCY_CORRECT` | Every affected room is in scope |
| Read clearance | Accommodation Staff | `CLEARANCE_READ` | The stay's final room is in scope |
| Own assignments; request or withdraw a cancellation | Student | none: self-service by ownership | Own records only; another student's record gives 404 |

### 1.3 Deferred by source

| Item | Evidence |
| --- | --- |
| Bed rows or bed numbers | `\| Q-06 \|`; RES `\| RES-Q04 \|` |
| No-show fee | RES `\| RES-Q01 \|` |
| Refunds, credit reassignment, write-offs | [S2] `### Deferrals and technical refinement` |
| Gender matching | RES `\| RES-Q05 \|` |
| A cross-domain audit viewer and a separate audit export | NOT `### 2.4` last paragraph |
| Retention cleanup and archival. Nothing is deleted in Sprint 2; accommodation history is kept for five years after the stay closes. | NOT `### 2.5` ("Define storage, archive retrieval, eligible cleanup …") |
| Showing a rent rate in the assignment view. It would need a housing rent read for students. | RES `### 2.2` step 3 ("for any rate shown") |

### 1.4 Unresolved

One new question is open: OPEN-24, the operation that lets staff resolve a clearance review item ([DEC5] G-1 left it to the lead). It is urgent, because the L-4 catalog change is due on 2026-12-06. The answers still missing are in section 3.

## 2 Round-2 questions and answers

Every question below comes from a counterexample in [design-review.md](design-review.md) section 4b and keeps its options as asked. "(proposed)" marks D's recommendation at the time. [DEC3] and [DEC4] record the answers; design review sections 4c and 4d apply them.

| Question | Answer ([DEC3]) | Effect in spec revision 6 | Delivery |
| --- | --- | --- | --- |
| C-6 | A ([DEC4]) | OPEN-17 resolved; 006-04 and 006-07 wait only for C's contract (OPEN-03) | C opens the feed to D (R-10); D adds the job |
| BA-8 | A | 006-03 finalizes automatically; OPEN-16 resolved | — |
| L-10 | A | DM-1 decided | Lead (R-05) |
| L-11 | A | DM-2 resolved | Lead (R-05) |
| BA-9 | A | 006-05 lists the fields; OPEN-18 resolved | C confirms the categories (R-10) |
| L-9 | B | 009-06 added; OPEN-22 resolved; OPEN-23 opened for the contract | A (R-19) |
| BA-10 | A | 007-05 to 007-07 added; OPEN-21 resolved; DR-38 found | — |
| BA-12 | A | 001-02 reworded; OPEN-19 resolved | — |
| BA-11 | A | 003-01 reworded; OPEN-20 resolved | — |
| L-12 | A | DR-37 decided | Lead (R-16) |
| L-13 | A ([DEC4]) | OPEN-14 resolved; 001-09 becomes `draft` | D: `RoomCapacityLock` (R-20), occupancy (R-14), scheduler (R-15); lead review |

### C-6 · ANSWERED A ([DEC4]) · P1 · C + D + lead (platform owner for a scheduler) · blocks 006-04, 006-07 · DR-31

**Question.** How does a finance change reach D so that clearance is checked again? C's handoff offers D only a query. A synchronous callback from C would take D's per-student key after C's finance student guard, which the lock order forbids. The backend has no scheduler.

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** C also offers its cursor feed to D: readiness-affecting events, or a dedicated feed. A scheduled job in D polls after commit, deduplicates on C's event id, and checks readiness again under D's locks. | C `FinancialOutcomeFeed v1` (cursor, at-least-once, consumer dedup); [DEC2] L-8 uses the same pattern; `clearance_review_item.finance_event_id` is unique | Durable, and the lock order is kept. Needs a platform scheduler, which 2.08's feed consumer also needs. The recheck lags by one poll interval. | Payment after a pending clearance → FINAL after one poll. A change after FINAL → one review item. Duplicate delivery → one item. C unavailable → stays PENDING. |
| B. No signal. D checks again when a clearance or the pending list is read, and a periodic sweep covers the rest. | `FinancialReadinessQuery v1` alone | No change for C. The sweep of FINAL clearances (BA-4) grows over five years of retention. It still needs a scheduler, or review items appear only when someone looks. | As A, plus: no read and no sweep → no change; sweep cost on a large fixture |
| C. An in-process after-commit event from C, handled by D in a new transaction | Spring `AFTER_COMMIT` listener; the event type lives in `finance.contract` | No scheduler is needed, but the event is not durable: a crash after C's commit loses it, so B's sweep is still needed as a fallback. | Crash between C's commit and D's handler; duplicate event |

### BA-8 · ANSWERED A ([DEC3]) · P2, urgent because L-4 is being merged · BA (process), PO (AC) · blocks 006-03 · DR-32

**Question.** Who finalizes clearance?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** It becomes FINAL automatically when C reports a complete result with no positive posted balance. Staff only read it. | RES `**Checkout and financial clearance**` step 4 ("Finalize … only when"); matrix `\| Receive the limited financial-clearance result for an authorized stay \|` | No new operation is needed. Clearance can finalize at night; staff see FINAL in their work list. | Debt paid → FINAL with no staff action. Incomplete result → PENDING. |
| B. Staff complete clearance after checking a complete, debt-free result. The system refuses completion otherwise. | RES `### 1.2` (staff "Check a limited finance clearance result when closing a stay") | Adds a finalize operation to the L-4 change now, a work list, an actor on the clearance, and one more AC. | Completion with debt → refused. Without debt → FINAL with the actor. |

### L-10 · ANSWERED A ([DEC3]) · P1 · lead + B · blocks the first D migration (DM-1)

**Question.** B's data model includes `application/` after `accommodation/` in the master changelog. D's `room_assignment.application_id` refers to B's table. Which way do we go?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** Include `application/` before `accommodation/`. | `specs/013-s2-applications/data-model.md` line 5; B's tables reference none of D's | One edit to the shared master changelog (lead). B's changesets must never refer to accommodation tables. | Migration on a fresh database; FK violation on an unknown application |
| B. Keep `application_id` without a database foreign key. | Same as D's `allocation_skip.skipped_application_id` | No master change; integrity rests on B's claim and D's handler. | Migration on a fresh database; the handler refuses an unknown id |

### L-11 · ANSWERED A ([DEC3]) · P1 (verification) · lead or operations, architect for option B · DM-2

**Question.** Can `CREATE EXTENSION IF NOT EXISTS btree_gist` run on the hosting database? The repository does not record the hosting provider. [DEC2] AR-2 (2) chose the `EXCLUDE` constraint, which needs this extension.

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** Yes: a `platform/` changeset creates it, coordinated by the lead. | PostgreSQL 13 and later mark `btree_gist` as trusted; tests use PostgreSQL 17 | The per-student rule gets a second guard in the database. | Migration in Testcontainers; deployment smoke on the hosting database |
| B. No: rely on the per-student key alone. | DR-02 | One guard instead of two. The architect revisits AR-2. | Concurrency test of the per-student key only |

### BA-9 · ANSWERED A ([DEC3]) · P2 · BA + PO, with C · blocks 006-05 · DR-35

**Question.** What clearance information may Accommodation Staff see?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** State (PENDING, FINAL, VOID), the blocking categories (positive posted balance, unresolved final charges, finance result incomplete) and the reference time. No amounts or invoice ids. | RES `**Checkout and financial clearance**` step 3; matrix note "only the clearance result needed"; C readiness is "minimal" and a "cross-building aggregate" | Least disclosure. Staff send the student to Finance for amounts. | Staff see categories only. Debt in another building is not itemized. |
| B. As A, plus the total positive amount | C "minimal positive debt" | Shows financial data from buildings outside the staff member's scope. | Amount equals C's aggregate; scope test |
| C. Per-invoice amounts within scope | none; C says the aggregate is "never truncated" | Needs a change to C's contract. | — |

### L-9 · ANSWERED B ([DEC3]) · P2 · lead + A + PO (and B) · no AC yet · DR-34

**Question.** Who serves the matrix row "Review accommodation audit history within source-process scope"? NOT `### 2.5` covers applications, appeals, allocations, cancellations and residency changes, so B's history and D's history are both "accommodation audit history".

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| A. Each module serves its own scoped audit read (new operations), like `ROOM_AUDIT_READ` and `ACCOUNT_AUDIT_READ` do. | `Operation` precedents | B and D each add a US/AC and an endpoint. Staff search in two places. | Scope, existence hiding, filters by record, type, actor and time |
| **B (proposed).** 2.08 serves one audit review over `audit_event`. B and D each implement a scope probe that 2.08 declares in its own `contract` package (L-7). | NOT `### 2.4` is 2.08's process ("WBS 2.08 audit log"); [DEC2] L-7 | One place to search. D adds a probe, not an endpoint. Depends on 2.08's owner (L-1, A-4). | Probe returns in-scope records only; 2.08 hides out-of-scope entries |

### BA-10 · ANSWERED A ([DEC3]) · P2 · BA · may add ACs under US-S2-F14-007 · DR-33

**Question.** Can a mistaken cancellation (an approval or a staff cancellation), transfer or continuation be reversed like a check-in or checkout?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** Yes, with a reason. The previous state is restored only if capacity and the student's other assignments still allow it; otherwise the reversal is refused. The application stays allocated. | RES `\| RES-Q02 \|` ("reasoned event corrections"); [DEC2] BA-3 rule | About three more ACs and new outcome cases. A student whom staff cancelled by mistake keeps their path back. | Reversed approval → Allocated again. Unit taken meanwhile → refused. Reversed transfer → previous room restored. |
| B. No. Only check-in and checkout can be reversed. | [DEC2] BA-3 as asked | Nothing added. A mistaken cancellation needs a new application, which is impossible after the intake closes (RES `### 2.4` step 5). | — |
| C. Cancellations only | — | Fewer ACs than A. | As A for cancellations |

### BA-12 · ANSWERED A ([DEC3]) · P3 · BA · blocks 001-02 · DR-29

**Question.** Are skip reasons only system-determined, or may staff record a documented reason?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** System-determined only, from a closed list: no capacity for the stay, not STUDYING, account Inactive, overlapping assignment. Staff cannot skip a qualifying candidate. 001-02 is reworded accordingly. | RES `### 2.1` steps 1 to 4 (every criterion can be computed); `\| RES-Q05 \|` "eligibility-based skips" | Queue order is enforced strictly. | A qualifies → allocating to B is refused. A lacks capacity → skip row with its code. |
| B. As A, plus a staff text reason that allows skipping an otherwise qualifying candidate | none explicit | Weakens queue order. The BA must say what counts as a valid reason. | Staff reason → allowed and audited; blank → refused |

### BA-11 · ANSWERED A ([DEC3]) · P3 · BA · blocks 003-01 · DR-36

**Question.** Which revised end may a transfer set?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** Only an earlier or equal end that is after the move instant (shortening only). | RES `**Transfer**` step 2; APP `### 2.4` (a longer stay comes through the queue) | No stay is extended outside the queue. | Later end → refused; earlier end → accepted |
| B. Any end within the stay range of the student's intake | APP intake stay range | Extension within the intake, subject to capacity. | End beyond the intake → refused |
| C. Any end, subject to capacity and the student's other assignments | — | Extension without an application. | Capacity and BQ-11 checks over the new range |

### L-12 · ANSWERED A ([DEC3]) · P3 · lead, architect · not a blocker · DR-37

**Question.** Should there be one lock-timeout and retry policy for every module?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** One platform policy written in `architecture.md`: a lock timeout (C uses 5 s), a statement timeout (the platform has 30 s, C 25 s), at most two retries for idempotent commands, and one error code for contention. | `application.yml`; C `validation-limits.json` | Consistent errors for the frontend. Needs a lead decision and a change to the shared configuration. | Contention beyond the timeout → the agreed error and no partial write |
| B. Each module chooses its own | status quo | Different errors for the same contention across B, C and D. | — |

### L-13 · ANSWERED A ([DEC4]) · P1 · lead · blocks every capacity-affecting AC (DR-07), 001-09, 002-07, 003-02, 003-05 and the occupancy part of 009-04 · OPEN-14

**Question.** [DEC3] L-1 assigns the Sprint 2 features but names no owner for three changes outside them, which round-1 L-1 listed: housing's `RoomCapacityLock` and room facts over an interval (C-06; C also needs housing ports), the switch of occupancy from `occupancy_demo` to D's feed and reads (R-14), and the platform pieces (the shared per-student key C-14 and a scheduler, R-15). Who makes them?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** The feature that needs a change makes it in the shared module, and the lead reviews it. D adds `RoomCapacityLock` in housing and switches occupancy. The first of B or D to need the per-student key adds it in `platform/`. The scheduler comes with its first consumer (D for C-6, or A for 2.08). | [DEC3] L-1 lists feature owners only; in Sprint 1, housing and occupancy were built inside features (`specs/004-housing/`, `specs/005-occupancy-read-access/`) | No new owner; each change rides on a planned feature. D's scope grows by the housing lock and the occupancy switch, which needs the lead's agreement and an estimate. | Housing lock: a Housing Manager closes a room during an allocation (DR-07). Occupancy: the report equals an independent residency tally (SC-005). |
| B. The lead names one owner per module: housing, occupancy, platform. | Round-1 L-1 as asked | Clear ownership; one more person's plan to coordinate. | As A |

## 2b Round-4 answers ([DEC5])

The consolidated sheet `ask-s2-f14.md` was answered and relayed on 2026-12-06. [DEC5] holds the verbatim copy, the effect of each item and the facts checked when recording.

| Item | Answer | Effect |
| --- | --- | --- |
| PO-1 (1) | "Đồng ý" ×6 | 004-01, 004-02, 004-03, 008-01, 008-02 and 009-03 are `ready` |
| PO-1 (2) | A | The other ten revision-8 drafts are reviewed with their slices |
| G-4, DM-10 | A, A | `REVERSED` status; the student still sees the row (new 008-04; HTTP v1.1 at S6, DR-40) |
| G-1 | A | Staff resolve a review item with an optional note (new 006-08); the operation is open (OPEN-24, R-23) |
| G-3 | A | A skip record is a snapshot |
| DR-39 | A | A's eligibility read locks `user_account`, then `student`; new `student` tier (R-01, R-21) |
| L-14, L-15, L-16, L-17 | A, Đồng ý, A, Đồng ý | S-1 to S-4 frozen; C-14 and C-17 accepted; S1 merges when complete; C-06, C-16, G-5 and the full lock order accepted |
| L-18 | "trong hôm nay" | L-3, L-4, R-01, L-6, L-10, L-11 and L-12 promised for 2026-12-06; none was on `origin/main` when checked |
| AR-1 | "Đã xem và Đồng ý" ×2 | G6 GO for `cancellation_request`; G2 GO for design review r7, the data model and the plan's contracts. DR-07 and DR-01 close, so 20 ACs become `draft` |
| B-1, B-4, B-5 | A, Xác nhận, Xác nhận | Decided in substance; B's r2 must state them (R-06) |
| C-1, C-2, C-3, C-4, C-6 | A, A, Đồng ý ×3 | Billing guard; `stayId` = `residency_stay` id; contract direction; review item on a change after FINAL; feed to D (R-10) |
| A-3, A-4 | A, A | A extends `StudentHome` (R-08); D drafts the 2.08 interfaces for A's review (R-19) |
| N-1 | "PO (lead), 2026-12-05" | The answerer of [DEC2] to [DEC4] is named by role only |
| K-1 | "PO đã review và khóa nguồn" | The PO's review is recorded; no lock is in `source-lock.json` (R-13) |

## 3 Still unanswered

| Item | Owner | Blocks |
| --- | --- | --- |
| B's own confirmation of B-2, B-3 and B-6, and the date of contract r2 (R-06); R-18 | B | OPEN-01: 001-01 to 001-05, 001-12, 004-05 |
| C-5 (E01 regex); the delivery date of the feed to D; C's handoff revision with the guard port (R-10) | C | OPEN-03, OPEN-15: 006-02 to 006-05, 006-07, 006-08, 007-02 |
| A-1 (eligibility with the locked read), A-2 (scope with revision), A-5 (javadoc), G-2 (student fields in staff views) | A | OPEN-13, OPEN-02: 001-05, 001-12, 002-06, 003-04, 009-02 and every staff endpoint |
| OPEN-24: the operation for resolving a clearance review item (R-23) | Lead, with A and the PO | 006-08 |
| PO acceptance of the ACs unblocked or added in revision 9, slice by slice | PO | each AC becoming `ready` |
| G6 re-check of the S3 to S6 schema groups, including DM-11 | Architect | each group's first changeset |
| Names for the answers in [DEC2] to [DEC5], which carry roles and dates only | Whoever answered | approval references |

## 4 Reconciliation proposals for files D does not own

D has edited none of these files. Each row needs its owner's review. Rows marked "decided" rest on a relayed [DEC2] answer and still need delivery by their owner.

| # | Path and locator | Proposed change | Owner | Status | Affected |
| --- | --- | --- | --- | --- | --- |
| R-01 | `.specify/memory/constitution.md` §V "global order `building` -> `room_type` -> `room` (and `role` -> `user_account`)" | Replace with the L-2 order, adding the `student` tier after `user_account` (DR-39) and D's outcome sequence as the last tier (DM-3) | Lead | Decided ([DEC2] L-2; [DEC5] L-17, DR-39); promised for 2026-12-06 ([DEC5] L-18) | every command |
| R-02 | `.specify/memory/constitution.md` §II step 5, path `backend/docs/reviews/sprint1/04-design-gate.md` | Add the Sprint 2 gate file `backend/docs/reviews/sprint2/04-design-gate.md` | Lead | Decided ([DEC2] L-6); promised for 2026-12-06 ([DEC5] L-18) | gate record |
| R-03 | `tools/traceability/traceability/trace.py` lines 18 to 21 | US, AC and TC accept `S[12]`. BR also accepts `BR-S2-(ACC\|APP\|PAY\|NOT)-\d{2,3}`; the current `^BR-[A-Z]{2,10}-\d{2,3}$` rejects `BR-S2-NOT-01`. Add self-tests. | Lead | Decided ([DEC2] L-3); promised for 2026-12-06 ([DEC5] L-18) | registry; 009-04 BR link |
| R-04 | `backend/src/main/java/vn/edu/hust/dmhust/modules/identity/contract/Operation.java` and `OperationPermissionsTest` | D's seven operations, together with B's and C's, in one change, plus the operation for resolving a clearance review item if OPEN-24 chooses a new one (R-23). No finalize operation ([DEC3] BA-8) and no accommodation audit read ([DEC3] L-9) are needed. Keep AC-S1-F02-005-03, 005-05 and 005-06. | Lead + A + PO | Decided ([DEC2] L-4); promised for 2026-12-06 ([DEC5] L-18) | 009-01, 006-05 |
| R-05 | `backend/src/main/resources/db/changelog/db.changelog-master.xml` | Include `application/` before `accommodation/` (L-10); add a `platform/` changeset for `btree_gist` (L-11) | Lead + B | Decided ([DEC3] L-10, L-11); promised for 2026-12-06 ([DEC5] L-18) | first D migration |
| R-06 | `specs/013-s2-applications/contracts/allocation-queue.md` r1 | r2: §6 becomes `application.contract.AssignmentOverlapProbe` (B-1); `claim` drops `Instant now` (B-2); shared advisory per-student key (B-3); Inactive refusal (B-6); CQ-4 and CQ-5 answers | B + D + lead | Decided in substance ([DEC5] B-1, B-4, B-5); B's r2 and B's own confirmation of B-2, B-3, B-6 pending | OPEN-01 |
| R-07 | `specs/013-s2-applications/data-model.md` line 5 (include order) and line 49 ("D's DR-01") | Order as in L-10; "DR-02" | B | Order decided ([DEC3] L-10); "DR-02" open | — |
| R-08 | `specs/003-student-accounts/contracts/student-api.yaml`, `StudentHome.room.state` enum `[UNASSIGNED]` | Extend through a reviewed change with a frontend handoff (A-3) | A + frontend lead | Decided ([DEC5] A-3); A delivers | 008-03; AC-S1-F03-006-01 |
| R-09 | `backend/src/main/java/vn/edu/hust/dmhust/modules/student/contract/CurrentRoomProvider.java` javadoc (ERD v1 §8 "covering today") | RES §1.4: an overstaying resident still has a room (A-5) | A | Open (A-5 unanswered in [DEC5]) | 008-03 |
| R-10 | C `specs/015-s2-metering-billing/contracts/external-handoff.md` (branch `feat/s2-metering-billing`) | Open the cursor feed of readiness-affecting events to D ([DEC4] C-6; agreed, [DEC5] C-6) and give its date. State: `stayId` is the `residency_stay` id ([DEC5] C-2); the billing guard port that D's residency writes take after D's rows, with the term that C's issuance reads D's facts without row locks once it holds the guard ([DEC5] C-1, DR-21); the BA-9 categories in the readiness result; a readiness change after FINAL on the feed ([DEC5] C-4); before any cleanup, keep feed events until every consumer has read them or answer "cursor expired". Confirm the E01 regex (C-5) | C | Decided in substance ([DEC5] C-1 to C-4, C-6); C's revision pending | 006-02 to 006-07, 007-02 |
| R-11 | `backend/docs/design/erd-v1.md` §1 (date periods), §8 ("Reserved today"), §11.2 (preconditions) | Superseded for 2.05 by spec revision 6 and the data model; correct in ERD v2 | Architect | Open | DR-01, DR-03, DR-05 |
| R-12 | `docs/traceability/registry.json` | Apply `registry-delta.json` after R-03 and R-13. Sprint 1 rows AC-S1-F04-009-03, AC-S1-F05-003-01 to 003-03 and AC-S1-F05-002-04 keep `deferred`, with the note "realized by S2-F14" ([DEC2] PO-2; ID per [DEC3] L-1). | D, after the lead's deliveries | Waiting | registry |
| R-13 | `docs/traceability/source-lock.json` | Review and lock `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`, `02-approval-record-s2-f14.md`, `03-approval-record-s2-f14.md` and `05-approval-record-s2-f14.md`. An agent never runs `trace.py lock`. | Authorized human | The PO reviewed 01 to 03 ([DEC5] K-1); no lock in the repository; 05 not yet reviewed | registry |
| R-14 | `specs/005-occupancy-read-access/` (S1-F05) | Switch the live source from `occupancy_demo` to D's feed and reads (C-11) | D, under lead review | Decided ([DEC4] L-13); the housing inventory contract it needs is D's too ([DEC5] L-17, G-5) | AC-S1-F05-001-01, 002-04 |
| R-15 | Platform (new capability) | A scheduler for polling consumers (D's poll of C's feed; later 2.08's feeds) | D as first consumer, under lead review | Design accepted ([DEC5] L-17); D delivers in S5 | 006-04, 006-07 |
| R-16 | `backend/src/main/resources/application.yml` (`statement_timeout=30000`) and `backend/docs/architecture.md` | One timeout and retry policy (L-12) | Lead | Decided ([DEC3] L-12); promised for 2026-12-06 ([DEC5] L-18) | error behavior |
| R-17 | `backend/docs/ba/access-control-matrix.md` | No change: BA-8 and L-9 add no operation ([DEC3]). It is a locked BA source that D does not edit. | BA + lead | Information | — |
| R-18 | `specs/013-s2-applications/contracts/allocation-queue.md` lines 3, 6 and 104; `specs/013-s2-applications/spec.md` OPEN-11 (line 545) | Consumer "D, S2-F14"; path `specs/014-s2-allocation-residency/spec.md`; "D's AC-S2-F14-004-05"; OPEN-11 is answered by [DEC3] L-1 | B | Open; the content is decided by [DEC3] L-1 | references only |
| R-19 | `specs/017-s2-notifications-reports/` (A; not created yet) | Declare in 2.08's `contract` package the audit scope check that D implements (C-15, P-11) and the consumer side of D's outcome feed (C-11) | A + D + lead | Decided: D drafts both interfaces, A places them and reviews them ([DEC5] A-4); open (OPEN-23) | 009-04, 009-06 |
| R-20 | `backend/src/main/java/vn/edu/hust/dmhust/modules/housing/contract/` | Add `RoomCapacityLock`: lock a room and read its facts over an interval (DR-07, C-06) | D, under lead review; architect at G6 | Design accepted ([DEC5] L-17, AR-1); D delivers in S3 | every capacity-affecting AC |
| R-21 | A's `StudentEligibility` (C-03, not yet offered) | Offer a locked read inside the caller's transaction: `user_account FOR SHARE`, then `student FOR SHARE`; deactivation and enrollment writes take the same rows `FOR UPDATE` (DR-39) | A + lead (order), or BA | Decided ([DEC5] DR-39); A delivers with A-1 (unanswered) | 001-05, 001-12; B's claim |
| R-22 | `backend/docs/reviews/sprint2/04-design-gate.md` (the lead creates it, [DEC2] L-6) | Copy the S2-F14 row from [design-gate.md](design-gate.md) with the verdict recorded in [DEC5] AR-1 | Lead, architect | Verdict recorded ([DEC5] AR-1); file promised for 2026-12-06 | gate record |
| R-23 | `identity.contract.Operation` (with R-04) | Choose the operation for resolving a clearance review item (AC 006-08, endpoint T-19): a new one in the L-4 change, for example `CLEARANCE_REVIEW_RESOLVE`, or an existing one such as `CLEARANCE_READ` | Lead + A + PO | Open (OPEN-24); urgent, because L-4 is due on 2026-12-06 | 006-08 |

## 5 Effect on S2-F14 now

- Spec revision 9 has 58 ACs: 6 `ready`, 31 `draft`, 21 `blocked`. The six `ready` ACs carry the `approval_ref` of [DEC5] PO-1. No other AC has one.
- DR-07 and DR-01 are closed by the architect's G2 ([DEC5] AR-1). The stay identity is decided ([DEC5] C-2). So 20 ACs move from `blocked` to `draft`. 006-08 (blocked) and 008-04 (draft) are new.
- Slice S1 has all its reviews: ACs `ready`, G6 on its table, API frozen, C-14 and C-17 accepted, merge when complete. It still needs G5: `tasks.md` and the analyze report.
- The staff slices still wait for A's building scope (OPEN-02), B's r2 (OPEN-01), A's eligibility with the locked read (OPEN-13), the catalog (OPEN-04) and C's handoff (OPEN-03, OPEN-15).
- Design review r8 adds DM-11: the exclusion constraint and a CHECK must allow `REVERSED` from S3 on; the data model is fixed. It also adds DR-40: HTTP v1.1 adds `REVERSED` at S6, after the frontend lead's review.
- The registry delta is regenerated, but it is not applied. It waits for the checker patch and the lock of [DEC2] to [DEC5].

## 6 Review requested

An agent fills in none of these rows.

| Reviewer | Scope | Name | Role | Date | Decision |
| --- | --- | --- | --- | --- | --- |
| Lead | Deliveries R-01 to R-05 and R-16; R-23 (OPEN-24); copy the gate row (R-22) | | | | |
| Architect | G6 re-check of the S3 to S6 groups, including DM-11; R-11 in ERD v2 | | | | |
| PO | Per-AC acceptance of the revision-9 ACs, slice by slice | | | | |
| Frontend lead | HTTP v1.1 with `REVERSED` (DR-40) before S6; confirm the v1 freeze of S-1 to S-4 if it did not answer L-14 | | | | |
| B | R-06 (r2 with B-1 to B-6), R-07, R-18 | | | | |
| C | R-10 (feed date, guard port, BA-9 categories, C-5) | | | | |
| A | A-1, A-2, A-5, G-2, R-09; review D's drafts for R-19 | | | | |
| Authorized human | R-13: lock [DEC2] to [DEC5] | | | | |

[DEC2]: ../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
[DEC3]: ../../backend/docs/reviews/sprint2/02-approval-record-s2-f14.md
[DEC4]: ../../backend/docs/reviews/sprint2/03-approval-record-s2-f14.md
[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[MATRIX]: ../../backend/docs/ba/access-control-matrix.md
[S2]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md
