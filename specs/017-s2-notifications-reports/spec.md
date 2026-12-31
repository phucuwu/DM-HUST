# S2-F17 — Application and invoice notifications with debt reports (backend)

**Feature branch** `docs/s2-f17-spec` · **Created** 2026-12-06 · **Revised** 2026-12-31 (revision 10: 001-01 and 001-05 closed by tasks T142 to T145; revision 9: real producer feeds and record 34; 001-02 to 001-04, 001-06, 005-03, 006-01 and 008-04 closed by tasks T130 to T141) · **Feature directory** `specs/017-s2-notifications-reports/` · **Status** ACCEPTED by the PO; per the registry on 2026-12-31: 39 ACs `implemented` and 2 `in_progress` (002-04, 008-06); record 34 resolved OPEN-11, allowed `notification → student.contract` and linked a move's notice to its transfer event. Wave 1's 16 ACs passed in CI on PRs #119, #125 to #127 and #132

**Input**: WBS 2.08, "Implement application and invoice notifications with debt reports", as refined by the Notifications and Debt Reports BSP v0.2. This assignment covers the backend only.

**Owner** A. The lead's Sprint 2 assignment gives A WBS 2.08 as S2-F17 in this folder, estimated at 2 points for week 13 ([DEC3] L-1, on branch `docs/s2-f05-spec`, cited by path only).

Students learn about recorded outcomes of their applications, room assignments, invoices and payments without checking each record. Finance Staff reconcile outstanding debt and export it. Authorized staff review the trail of sensitive changes. In detail:

- in-app notices for the outcomes of 2.04, 2.05, 2.06 and 2.07, addressed to the owner of each record;
- business emails for the same notices, enabled by default, which the student may switch off;
- payment reminders three days before an invoice's due date and on its first overdue day;
- tracked delivery, three attempts, then a failure queue for the owning team;
- a dormitory-wide debt report for Finance Staff at a chosen reference time, with a CSV export of the same rows;
- review of financial and accommodation audit history;
- retention of notices for 12 months.

2.08 records no business outcome of its own. It reads the outcomes that 2.04 to 2.07 record, and never changes them.

## Approval status

| Approval | Status | Evidence |
| --- | --- | --- |
| **BA approval of the business process** (BSP v0.2, NOT-Q01 to NOT-Q04) | CONFIRMED DECISION, 29/11/2026 | [NOT] `## 5 BA decisions and approval`; [S2] `## Approval record` |
| **Assignment of 2.08 to A** as S2-F17 | RELAYED DECISION ("đã chốt") | [DEC3] `| L-1 |` |
| **Module placement and contract direction** (2.08 in its own module; the consumer declares the interface) | RELAYED DECISION | [DEC2] `| L-7 |` |
| **Outcome hand-off mechanism** (pull, cursor-based feed with event ids, consumer-side deduplication) | RELAYED DECISION | [DEC2] `| L-8 |` |
| **Accommodation audit review served by 2.08**, with scope checks supplied by B and D | RELAYED DECISION | [DEC3] `| L-9 |`; [DEC5] `| A-4 |` |
| **Answers to the S2-F17 question sheet** (X-1 to X-5, L-1 to L-6) | RELAYED by the user on 2026-12-06 with "đã chốt". L-1 by the lead and the PO; L-3 by the lead and the architect; X-3 by C; X-5 by B, C and D; the answers "A" choose the proposal and name no answerer. AR-1, PO-1 and PO-2 are unanswered | [DEC17] `## Effect` |
| **Architect's answer on the gate process** (AR-1) | RELAYED by the user ("đã xin xong"): plan first for G2, then G6 per table group; no further requirement. Not yet a verdict | [DEC18] `## Effect` |
| **Architect's design gate** (AR-2 to AR-8), with the lead (L-7, L-8), the repository owner (O-1) and C (C-1) | RELAYED by the user ("đã chốt"), no names. G2 PASS for wave 1 and the direction of wave 2; G6 PASS for groups N1 and P1; no P0/P1 finding | [DEC19] `## Effect`; `backend/docs/reviews/sprint2/04-design-gate.md` |
| **Approval of this implementation specification** (US/AC wording, scope, contracts) | **Accepted by the PO**: all 41 ACs of revision 2 ([DEC18] PO-1, "tất cả"), and proposals P-01 to P-08 ([DEC18] PO-2). 39 ACs are `ready`; 005-03 and 008-04 stay `blocked` on 2.04's scope rule (OPEN-11) | [DEC18] `### PO-1 accepted acceptance criteria` |

BA approval of the process does not make an AC `ready`. Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification; here that decision is [DEC18] PO-1.

## Assignment scope (backend only)

In scope: observable server behavior. That means notice creation from producer outcomes, notice queries and read state, email delivery and its tracking, reminders, failure queues, the debt report and CSV, audit-history queries, retention cleanup, authorization, and the contracts that 2.08 declares for its producers. All of it is verified through backend tests and OpenAPI.

Out of scope:

- screens, frontend code, mocks and frontend tests. [Handoff and gap list](#handoff-and-gap-list-outside-this-assignment) records the UI-dependent needs;
- recording the business outcomes and their audit entries, which belong to their owning processes (2.04 B, 2.05 D, 2.06 and 2.07 C);
- staff work lists for pending reviews, which each owning workflow provides ([NOT] `Use each staff workflow's scoped work list for pending reviews.`);
- credential and recovery emails, which follow 2.03 (S2-F12);
- building subtotals, aging bands, a cross-domain audit viewer and audit-history export ([NOT] `| NOT-Q03 |`, `| NOT-Q04 |`);
- archival and disposal of financial records and audit history at the end of their retention (OPEN-10).

**Personas:**

- Student: reads own notices, opens their links, sets own business-email preference.
- Finance Staff (every Active member): debt report and CSV, financial audit history, failed financial deliveries.
- Accommodation Staff: accommodation audit history and failed accommodation deliveries, within the source process's scope.
- DMS: creates notices and reminders, delivers and retries.
- Denied callers: every role without the granting operation.

[NOT] `### 1.2 Actors and access` · [MATRIX] `| Read own notices and manage own business-email preference |`

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [NOT] Notifications and Debt Reports BSP v0.2 | AUTHORITATIVE for PR-S2-NOT-01 to 04 and section 2.5; NOT-Q01 to NOT-Q04 are CONFIRMED DECISIONS | Primary source |
| [S2] Sprint 2 overview, [ROLES] role decision | CONFIRMED DECISION | Hand-offs, Finance-wide grants |
| [MATRIX] access-control matrix (Sprint 2 update) | CONFIRMED DECISION (owner) | Operation grants |
| [RECON] Sprint 2 source reconciliation | CONFIRMED (lead) | Notices, reports, audit and retention rows |
| [WBS] Sprint plan | CONFIRMED | Deliverable, acceptance and estimate |
| [APPS] B's 2.04 specification (S2-F13) | PROPOSAL (B) | C-06, AC-S2-F13-009-04 |
| [ALLOC] D's 2.05 specification (S2-F14), branch `docs/s2-f05-spec` | PROPOSAL (D) | C-11, C-15, AC-S2-F14-009-04, 009-06 |
| [BILLC] C's 2.06 engineering resolutions, branch `feat/s2-metering-billing` | PROPOSAL (C) | Q23: `FinancialOutcomeFeed` v1, `PostedBalanceQuery` v1 |
| [DEC2], [DEC3], [DEC5] D's decision records, branch `docs/s2-f05-spec` | RELAYED DECISIONS | L-1, L-7, L-8, L-9, A-4 |
| [DEC17] S2-F17 decision record, 2026-12-06 | RELAYED DECISIONS; roles as stated per answer | X-1 to X-5, L-1 to L-6 |
| [DEC18] S2-F17 decision record, 2026-12-06 | RELAYED DECISIONS (architect, PO), no name | AR-1, PO-1, PO-2 |
| [DEC19] S2-F17 design-gate record, 2026-12-06 | RELAYED DECISIONS (architect, lead, repository owner, C), no name | AR-2 to AR-8, L-7, L-8, O-1, C-1 |

The BSP defines BR-S2-NOT-01 and BR-S2-NOT-02. They are not registered, so ACs cite them by literal locator, with basis `DECISION` and a basis note (OPEN-07).

## User Scenarios & Testing

Each AC lists its basis, BR IDs, kind, blockers and sources. A source is cited as `[KEY] literal locator`; the key resolves to a path in [Source keys](#source-keys). Kinds follow the registry: `positive`, `negative`, `security`, `boundary`, `concurrency`. Every AC is accepted ([DEC18] PO-1). "Depends on" names agreed work that must be delivered before the AC can pass; "Blocked by" names an unresolved issue.

### US-S2-F17-001 — Create one notice per recorded outcome for the record's owner (P1)

When 2.04 to 2.07 record an outcome for a student's record, that student sees one notice about it, and nobody else does.

- **Persona:** DMS, for the student who owns the record
- **Preconditions:** A producer has recorded an in-scope outcome.
- **Postconditions:** One Unread notice for the owner, linked to the source record; the source outcome is unchanged.
- **Independent test:** Record an application rejection and an invoice issuance; read each producer's outcome twice. The owner has exactly one notice per outcome; another student has none.
- **Sources:** [NOT] `### 2.1 Select events, recipients and content` · [NOT] `| NOT-Q01 |` · [WBS] `2,2.08,`

#### AC-S2-F17-001-01 · Notify the owner of each in-scope outcome · `in_progress`

Given a recorded outcome of one of these kinds, when 2.08 reads it from its producer, then one notice is created for the student who owns the related record, carrying the outcome, the reference and a link to the student's own record:

- application approved or rejected; appeal decided (2.04);
- room allocated, transferred or cancelled; cancellation request decided (2.05). An approved cancellation request gives one notice covering both the decision and the cancelled assignment;
- invoice issued; a posted adjustment changes the amount owed (2.06);
- payment claim confirmed or rejected; a confirmed posting corrected (2.07).

No other account receives the notice, and any other outcome creates none.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** NOT-Q01 fixes the event list. The "one notice for an approved cancellation request" rule is in §2.1.
- **Depends on:** OPEN-03
- **Sources:** [NOT] `| Recorded outcome | Source | Content and destination |` · [NOT] `An approved cancellation request produces one student notice covering the decision and cancelled assignment.` · [NOT] `| NOT-Q01 |`

#### AC-S2-F17-001-02 · Keep one logical notice per event and recipient · `in_progress`

Given an outcome that 2.08 reads more than once, because of a retry, a restart or two concurrent readers, when the notices are created, then exactly one notice exists for that event and recipient, and its read state is kept.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03
- **Sources:** [NOT] `1. Resolve the owner from the recorded source event. Create one logical notice per event and recipient.` · [NOT] `| The same invoice-issued event is delivered twice. |` · [DEC2] `| L-8 |`

#### AC-S2-F17-001-03 · Never change or block the source outcome · `in_progress`

Given any notice creation, delivery attempt, failure or read, when it happens, then the source outcome, its recorded time and its effects are unchanged. A late notice or a failed delivery does not move the appeal period of 2.04, which starts when the rejection is visible in DMS. A producer command never waits for, or fails because of, 2.08.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** BR-S2-NOT-01, cited by locator (OPEN-07).
- **Sources:** [NOT] `| BA decision: BR-S2-NOT-01 |` · [NOT] `| An application rejection creates a notice late or its delivery fails. |` · [NOT] `Publication, delivery attempt and read state leave the source outcome unchanged.`

#### AC-S2-F17-001-04 · Treat a correction as a new notice · `in_progress`

Given an earlier outcome with a notice, when its producer records a correction, then a new notice links to the current record, and the earlier notice stays in the student's history until its retention ends.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03
- **Sources:** [NOT] `5. A later correction is a new source event.` · [NOT] `| A verified posting is later reversed. |`

#### AC-S2-F17-001-05 · Limit notice text to action, reference and next step · `in_progress`

Given any notice, in-app or by email, when it is created, then its text names only the action, the record reference and the next step. Amounts, reasons, other students' data and any detail of the record are reachable only through the authorized source record.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `Keep message text limited to action, reference and next step, with details accessible through the authorized source record.`

#### AC-S2-F17-001-06 · Miss no committed outcome · `in_progress`

Given producers that keep committing outcomes while 2.08 is stopped, slow or restarted, when 2.08 resumes, then it creates a notice for every outcome committed in the meantime, in each producer's order, and none twice.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** The cursor-based feed of [DEC2] L-8. D's proposal R-06 (a gapless counter taken last in the producer's transaction) is accepted without objection in [DEC5].
- **Depends on:** OPEN-03
- **Sources:** [DEC2] `| L-8 |` · [ALLOC] `#### AC-S2-F14-009-04 · Publish each recorded outcome exactly once for downstream consumers`

### US-S2-F17-002 — Read own notices and open their links safely (P1)

A student sees their notices, newest first, and opens the record a notice points to, if they may still see it.

- **Persona:** Student
- **Preconditions:** A signed-in student with notices.
- **Postconditions:** Read state recorded; nothing disclosed beyond the student's own access.
- **Independent test:** Two students with notices; each lists only their own. Open a notice whose record was since withdrawn from the student's access: a generic result.
- **Sources:** [NOT] `### 2.2 Create, read and recover notices` · [MATRIX] `| Read own notices and manage own business-email preference |`

#### AC-S2-F17-002-01 · List own notices, newest first · `implemented`

Given a signed-in student, when they list their notices, then they get only their own notices, newest first, each with its time, reference, summary and Unread or Read state, and the count of Unread notices.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01
- **Sources:** [NOT] `2. Make the in-app notice available Unread with time, reference and summary.`

#### AC-S2-F17-002-02 · Record Read when the student opens or marks a notice · `implemented`

Given an Unread notice of the student, when the student opens it or marks it read, then it becomes Read, and doing it again changes nothing. Read state is independent of email delivery and of the source record.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `Record Read when the student opens or marks it read. Track email delivery separately, honoring the business-email preference.`

#### AC-S2-F17-002-03 · Hide other students' notices · `implemented`

Given a notice of student X, when student Y or any staff member reads or marks it, then the answer is the same as for a notice that does not exist, and nothing changes.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** BR-S2-NOT-02, cited by locator (OPEN-07).
- **Sources:** [NOT] `| BA decision: BR-S2-NOT-02 |` · [NOT] `### 1.2 Actors and access`

#### AC-S2-F17-002-04 · Recheck access when a notice's link is opened · `in_progress`

Given a notice whose link points to a record, when the student opens the link, then DMS checks again that the account is Active and that the student may see that record now. If not, the student gets a generic result that discloses no detail of the record, and the notice itself is unchanged.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** BR-S2-NOT-02, cited by locator (OPEN-07).
- **Depends on:** OPEN-03
- **Sources:** [NOT] `3. On opening a notice or its link, recheck the recipient's account and current access to the underlying record.` · [NOT] `| A student opens another student's record through a notice link. |`

### US-S2-F17-003 — Email notices by default, and let the student opt out (P2)

Students also get notices by email unless they switch business emails off; switching off never hides an in-app notice.

- **Persona:** Student; DMS
- **Preconditions:** A notice for a student; an email transport (OPEN-02).
- **Postconditions:** An email per notice while the preference allows it; delivery tracked.
- **Independent test:** With the default preference a notice sends one email; after opting out, the next notice and reminder send none, and both stay in the inbox.
- **Sources:** [NOT] `| NOT-Q02 |` · [NOT] `Business emails are enabled by default.`

#### AC-S2-F17-003-01 · Email each notice while business emails are enabled · `implemented`

Given a student whose business-email preference is enabled, which is the default, when a notice or reminder is created for them, then one email with the same limited text is sent to the account's email address, and its delivery is tracked separately from the in-app notice.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-02
- **Sources:** [NOT] `Deliver student outcome notices in DMS and by email unless the student opts out of business emails.` · [NOT] `Each reminder produces an in-app notice and, when enabled, an email.`

#### AC-S2-F17-003-02 · Stop business emails after an opt-out, and keep every in-app notice · `implemented`

Given a student who has opted out of business emails, when a notice or reminder is created for them, then no email is sent and the in-app notice is created as usual. Opting back in applies to later notices only.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** "Later notices only" is proposal P-05.
- **Sources:** [NOT] `Students may opt out of these emails while retaining all in-app notices.` · [NOT] `| A student opts out of business emails before an eligible reminder. |`

#### AC-S2-F17-003-03 · Let only the student change their own preference · `implemented`

Given a signed-in student, when they read or change their business-email preference, then only their own preference is read or changed. Nobody else can change it. Credential and recovery emails of 2.03 are sent whatever the preference.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01
- **Sources:** [MATRIX] `| Read own notices and manage own business-email preference |` · [NOT] `Credential and recovery emails follow the required 2.03 workflows.`

### US-S2-F17-004 — Remind students before and after an invoice falls due (P2)

Students with a positive posted balance on an invoice are reminded three days before it falls due and on its first overdue day.

- **Persona:** DMS, for the invoice's student
- **Preconditions:** Issued invoices with due dates (2.06); posted balances (2.06, 2.07).
- **Postconditions:** At most one reminder per invoice and occurrence.
- **Independent test:** Invoices due in 3 days, due yesterday and fully paid. Run the reminder step twice on the same Vietnam calendar day: one reminder each for the first two, none for the third.
- **Sources:** [NOT] `Send payment reminders three days before the invoice due date and on the first overdue day, using Vietnam calendar dates.` · [NOT] `| NOT-Q01 |`

#### AC-S2-F17-004-01 · Remind three days before the due date · `implemented`

Given an issued invoice with a positive posted outstanding balance, when the Vietnam calendar date is three days before its due date, then the student gets one reminder for that invoice and occurrence. Two days or four days before gives none.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03, OPEN-04
- **Sources:** [NOT] `Send payment reminders three days before the invoice due date and on the first overdue day, using Vietnam calendar dates.`

#### AC-S2-F17-004-02 · Remind on the first overdue day · `implemented`

Given an issued invoice with a positive posted outstanding balance, when the Vietnam calendar date is the first day after its due date under the 2.06 due-date boundary, then the student gets one reminder for that invoice and occurrence. Later overdue days give no further reminder.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03, OPEN-04
- **Sources:** [NOT] `Send payment reminders three days before the invoice due date and on the first overdue day, using Vietnam calendar dates.` · [NOT] `| NOT-Q01 |`

#### AC-S2-F17-004-03 · Use only the posted balance to decide a reminder · `implemented`

Given a reminder occurrence, when DMS checks the invoice, then it reminds only if the posted outstanding balance is positive at that moment. A Pending payment claim does not count: an invoice with a Pending claim and a positive posted balance is reminded. A zero balance or a credit gives no reminder. When the balance is incomplete or unavailable, DMS sends nothing on those facts and checks again later the same day.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** "Checks again later the same day" is proposal P-03.
- **Depends on:** OPEN-03
- **Sources:** [NOT] `Recheck for a positive posted outstanding balance. A Pending payment claim leaves that balance and reminder eligibility unchanged until Finance confirms receipt.` · [NOT] `| A payment claim is still Pending on the first overdue day. |`

#### AC-S2-F17-004-04 · Send each reminder occurrence once · `implemented`

Given a reminder occurrence identified by its invoice and occurrence, when the reminder step runs more than once, or two instances run at the same time, then exactly one reminder notice exists for that occurrence.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-04
- **Sources:** [NOT] `Identify each due-date reminder by its invoice and reminder occurrence. Retries and page loads reuse the logical notice.`

### US-S2-F17-005 — Retry failed deliveries and hand the rest to the owning team (P2)

A delivery that keeps failing does not disappear: the team that owns the outcome sees it and can retry.

- **Persona:** DMS; Accommodation Staff; Finance Staff
- **Preconditions:** An email delivery that fails.
- **Postconditions:** At most three attempts, then a queue entry for the owning team.
- **Independent test:** A mail server that refuses: three attempts, then one entry in the Finance queue for an invoice notice; a Finance Staff retry after the fix sends the same notice once.
- **Sources:** [NOT] `4. Track failures separately from the owning outcome and retain completed channel deliveries.` · [NOT] `| NOT-Q02 |`

#### AC-S2-F17-005-01 · Make at most three attempts per failed delivery · `implemented`

Given an email delivery that fails, when DMS retries it, then it makes at most three attempts in total, and a successful attempt ends the retries. The in-app notice is available throughout.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** The spacing of the attempts is proposal P-04.
- **Depends on:** OPEN-02, OPEN-04
- **Sources:** [NOT] `Use up to three total delivery attempts for a failed delivery.` · [NOT] `| An enabled channel exhausts three delivery attempts. |`

#### AC-S2-F17-005-02 · Queue an exhausted delivery for the owning team · `implemented`

Given a delivery whose three attempts failed, when the last attempt fails, then one failure entry appears in the owning team's queue: Accommodation Staff for 2.04 and 2.05 outcomes, Finance Staff for 2.06 and 2.07 outcomes and reminders.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01, OPEN-02
- **Sources:** [NOT] `After retries are exhausted, put the failure in the authorized Accommodation or Finance team's queue for review and retry after the cause is resolved.` · [MATRIX] `| Handle failed business-notice delivery for the owning team's records |`

#### AC-S2-F17-005-03 · Show each queue only within the owning team's scope · `blocked`

Given failure entries, when staff list or retry them, then every Active Finance Staff member sees the financial entries, an Accommodation Staff member sees an accommodation entry only when the source process's scope check says the record is in their scope, and nobody else sees any. An out-of-scope entry is answered like a missing one.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** The accommodation scope uses the scope checks of [DEC3] L-9 (proposal P-06).
- **Blocked by:** OPEN-11, resolved by record 34 ("all") on 2026-12-30 (also depends on OPEN-01, OPEN-03)
- **Sources:** [MATRIX] `| Handle failed business-notice delivery for the owning team's records |` · [MATRIX] `Historical record access and notice links recheck current permissions; owning-team queues preserve the source process's scope.`

#### AC-S2-F17-005-04 · Retry the same delivery, never a new notice · `implemented`

Given a failure entry, when an authorized staff member retries it, then DMS attempts the same delivery of the same logical notice. Two concurrent retries send at most one email, and success clears the entry.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-02
- **Sources:** [NOT] `A retry targets the same logical notice and failed delivery.`

#### AC-S2-F17-005-05 · Treat a suppressed email as no failure · `implemented`

Given a student who opted out, when a notice is created, then no delivery is attempted and no failure entry appears.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `An email suppressed by preference follows the selected preference.`

### US-S2-F17-006 — Reconcile outstanding debt at a reference time (P1)

Finance Staff see each issued invoice's position at a chosen time, with totals that match 2.06's balances.

- **Persona:** Finance Staff
- **Preconditions:** Issued invoices, adjustments and postings (2.06, 2.07).
- **Postconditions:** Nothing changes; the report is a read.
- **Independent test:** The BSP's review example (1,000,000 + 50,000 − 400,000 = 650,000 VND outstanding; a Pending 200,000 VND claim has no effect; a 20,000 VND credit on another invoice stays separate).
- **Sources:** [NOT] `### 2.3 Generate, reconcile and export a debt report` · [NOT] `| NOT-Q03 |` · [MATRIX] `| View/export dormitory-wide debt reports as CSV |`

#### AC-S2-F17-006-01 · Show one row per issued invoice at the reference · `in_progress`

Given a Finance Staff member and a report reference, which defaults to now, when they request the report, then it has one row per invoice issued at or before the reference, with invoice reference, student ID and name, billing month, due date, original charges, net adjustments, adjusted charges, net confirmed receipts, outstanding and separate credit, and is labelled with the reference, its coverage and the filters applied.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01, OPEN-03
- **Sources:** [NOT] `3. Show one detail row per invoice with an invoice reference, permitted student ID/name, billing month, due date, original charges, net adjustments, adjusted charges, net confirmed receipts, outstanding and separate credit.` · [NOT] `5. Label the report with the reference, coverage and applied filters.`

#### AC-S2-F17-006-02 · Count only postings made at or before the reference · `implemented`

Given charges, adjustments and receipt postings around the reference, when the report is computed, then only those posted at or before the reference count. A receipt posted later still belongs to the invoice's original billing month. Pending, rejected and withdrawn claims count for nothing. A report at an earlier reference ignores a later reversal.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03
- **Sources:** [NOT] `Use events posted at or before the reference. Link billing periods to the invoice's original month, even when a receipt is posted later. Exclude Pending, rejected and withdrawn claims from posted amounts.` · [NOT] `**Review example.**` · [NOT] `| A verified posting is later reversed. |`

#### AC-S2-F17-006-03 · Keep credit apart from positive outstanding · `implemented`

Given a student with one invoice outstanding and another in credit, when the report is computed, then the student's total is the sum of their positive outstanding amounts only, the credit is shown separately, and the outstanding and overdue totals use the 2.06 due-date boundary.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03
- **Sources:** [NOT] `A student's total is the sum of that student's visible positive outstanding amounts.` · [NOT] `| A debt report includes two invoices for a student, one outstanding and one in credit. |`

#### AC-S2-F17-006-04 · Filter by student, billing month and balance status · `implemented`

Given the report, when Finance Staff filter by student, billing month or balance status, then only matching rows are shown and summed. Without a status filter, only positive outstanding invoices are shown; settled invoices and credits can be included for reconciliation.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `Default to positive outstanding invoices and allow settled invoices and credits to be included for reconciliation.` · [NOT] `| NOT-Q03 |`

#### AC-S2-F17-006-05 · Reconcile the totals to 2.06 · `implemented`

Given any report, when it is computed, then the totals equal the sum of the detail rows under the same scope, filters and reference, and each invoice's outstanding and credit equal the 2.06 balance at that reference.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03
- **Sources:** [NOT] `4. Sum the detail rows under the same scope, filters and reference. Reconcile to the 2.06 balances.` · [WBS] `debt totals reconcile`

#### AC-S2-F17-006-06 · Flag an incomplete balance and withhold its total · `implemented`

Given a balance that is incomplete or fails reconciliation, when the report is computed, then the affected result is flagged, no final reconciled total is given for it, and its CSV is withheld. A zero total appears only when the complete set confirms zero.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-03
- **Sources:** [NOT] `If a needed balance is incomplete or fails reconciliation, flag the affected result and withhold a final reconciled total and CSV for that result.` · [NOT] `| Report inputs are incomplete. |`

### US-S2-F17-007 — Export the reconciled report as CSV (P1)

Finance Staff download exactly what they reviewed, and the export leaves a trace.

- **Persona:** Finance Staff
- **Preconditions:** A complete report the staff member has viewed.
- **Postconditions:** A CSV identical to the reviewed rows; an audit entry.
- **Independent test:** View a report, export it: same rows and columns, reference on each row, one audit entry. Post a receipt in between: the export asks for a refreshed report.
- **Sources:** [NOT] `6. For CSV, recheck finance export authority and scope.` · [NOT] `| NOT-Q03 |`

#### AC-S2-F17-007-01 · Export the same rows, columns and reference · `implemented`

Given a report the Finance Staff member viewed, when they export it, then the CSV holds exactly the detail rows and columns of that report, each row carrying the report reference.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01
- **Sources:** [NOT] `Export the same detail rows, columns and reference that the reviewer saw, including the report reference on each row.`

#### AC-S2-F17-007-02 · Reauthorize at export and refuse a stale result · `implemented`

Given a report viewed earlier, when its viewer exports it, then the export authority and scope are checked again. A viewer who lost the grant is refused. If the permitted result changed since it was viewed, the export is refused with a request to refresh the report, and nothing is exported.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** BR-S2-NOT-02, cited by locator (OPEN-07).
- **Depends on:** OPEN-01
- **Sources:** [NOT] `Ask for a refreshed report if the permitted result changed before export.` · [NOT] `| Staff loses report scope after opening a report. |`

#### AC-S2-F17-007-03 · Withhold the CSV of an incomplete result · `implemented`

Given a report with a flagged incomplete or unreconciled result, when its CSV is requested, then that result is not exported.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `If a needed balance is incomplete or fails reconciliation, flag the affected result and withhold a final reconciled total and CSV for that result.`

#### AC-S2-F17-007-04 · Audit every export · `implemented`

Given a successful export, when it completes, then one audit entry records the exporter, the reference, the filters and the row counts, without the exported amounts.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** "Without the exported amounts" is proposal P-07.
- **Sources:** [NOT] `Record the exporter, reference, permitted filters and counts for audit.`

### US-S2-F17-008 — Review the trail of sensitive changes (P2)

Authorized staff investigate a decision, discrepancy or correction by reading its audit history, within their permissions.

- **Persona:** Finance Staff; Accommodation Staff
- **Preconditions:** Audit entries recorded by the owning processes.
- **Postconditions:** Nothing changes.
- **Independent test:** A Finance Staff member finds a reversed posting by invoice reference and sees the original and the correction. An Accommodation Staff member sees an allocation entry in their building and nothing of another building.
- **Sources:** [NOT] `### 2.4 Review the trail of sensitive changes` · [NOT] `| NOT-Q04 |`

#### AC-S2-F17-008-01 · Find audit entries by record, type, actor and time · `implemented`

Given an authorized staff member, when they search audit history by record reference, event type, actor and time range, then they get the matching entries they may see, newest first.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01
- **Sources:** [NOT] `2. Find events by authorized record reference, event type, actor and time range.`

#### AC-S2-F17-008-02 · Show each entry with its originals and corrections · `implemented`

Given an audit entry, when it is shown, then it gives the operation, the actor and their role, the recorded time, the effective time where there is one, the source record, the changed business values and any reason required by the source process. An original entry and its correcting entries are both shown and linked.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `Show the operation, actor and role, recorded time, effective time where applicable, source record, changed business values and any reason required by the originating process.` · [NOT] `3. Preserve original and linked correcting entries.`

#### AC-S2-F17-008-03 · Give Finance Staff the financial history across the dormitory · `implemented`

Given an Active Finance Staff member, when they review audit history, then they see every financial entry of the dormitory, and no accommodation or account entry.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01
- **Sources:** [MATRIX] `| Review dormitory-wide financial audit history |` · [NOT] `Every Active Finance Staff member may review financial audit history across the dormitory.`

#### AC-S2-F17-008-04 · Limit accommodation history to the source process's scope · `blocked`

Given an Accommodation Staff member, when they review accommodation audit history, then they see an entry of 2.04 or 2.05 only when that process's scope check says it is within their current scope. An out-of-scope entry is answered like a missing one, and no financial entry is shown.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Blocked by:** OPEN-11, resolved by record 34 ("all") on 2026-12-30 (also depends on OPEN-01, OPEN-03)
- **Sources:** [MATRIX] `| Review accommodation audit history within source-process scope |` · [DEC3] `| L-9 |` · [ALLOC] `#### AC-S2-F14-009-06 · Answer 2.08's scope check for accommodation audit entries`

#### AC-S2-F17-008-05 · Keep credentials, receipts and profile files out of the audit view · `implemented`

Given any audit entry, when it is shown, then it contains no credential, no copy of a raw receipt and no supporting profile file. Evidence is reached only through its authorized source record.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Sources:** [NOT] `Keep credentials, copies of raw receipts and supporting profile files out of the audit view.`

#### AC-S2-F17-008-06 · Show a gap instead of hiding it · `in_progress`

Given a record whose expected history entry is unavailable, when its history is reviewed, then the review marks the gap instead of showing an apparently complete history.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** How a gap is detected depends on what each producer records (OPEN-03); proposal P-08.
- **Sources:** [NOT] `5. If an expected history entry is unavailable, identify the gap in review.`

### US-S2-F17-009 — Keep notices for 12 months, and delete nothing else (P3)

Notices disappear after a year; the records they point to, and every financial and audit record, stay.

- **Persona:** DMS
- **Preconditions:** Notices of various ages.
- **Postconditions:** Notices older than 12 months are gone; nothing else is.
- **Independent test:** Notices created 12 months minus one day and 12 months plus one day ago: only the older is deleted; its source record and audit entries remain.
- **Sources:** [NOT] `### 2.5 Retain notices, financial records and accommodation audit history`

#### AC-S2-F17-009-01 · Delete notices 12 months after creation · `implemented`

Given a notice, when 12 months have passed since its creation, then the notice and its delivery records are deleted. A younger notice is kept. The source record is not touched.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-04
- **Sources:** [NOT] `| In-app notices | Retain for 12 months after creation, then delete notice records.` · [NOT] `| An in-app notice reaches 12 months of age. |`

#### AC-S2-F17-009-02 · Delete no financial record or audit history · `implemented`

Given financial records and accommodation or financial audit history, when any 2.08 cleanup runs, then none of them is deleted or changed. Their own retention (at least 10 years and five years) is enforced by a separate archival process.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Basis note:** Archival and disposal are out of scope (OPEN-10).
- **Sources:** [NOT] `| NOT-Q04 |` · [NOT] `| An accommodation audit entry supports a financial record with a longer retention period. |`

### US-S2-F17-010 — Authorize every 2.08 operation (P1)

Each operation is open to its role only, with existence hidden from everyone else.

- **Persona:** every role
- **Preconditions:** The catalog change (OPEN-01).
- **Postconditions:** —
- **Independent test:** Call every 2.08 endpoint as each role: only the granted role succeeds.
- **Sources:** [MATRIX] `## Reconciled operation grants`

#### AC-S2-F17-010-01 · Grant each operation only to its role · `implemented`

Given the 2.08 operations, when each role calls them, then:

- only the student reads their notices and changes their business-email preference;
- only Finance Staff view and export the debt report and review financial audit history;
- only Accommodation Staff review accommodation audit history, within scope;
- Accommodation Staff and Finance Staff handle the failure queue of their own team only.

Every other caller is refused, and refusals of record-level access hide existence.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC18] `### PO-1 accepted acceptance criteria`
- **Depends on:** OPEN-01
- **Sources:** [MATRIX] `| View/export dormitory-wide debt reports as CSV |` · [MATRIX] `| Review dormitory-wide financial audit history |` · [MATRIX] `| Review accommodation audit history within source-process scope |` · [MATRIX] `| Handle failed business-notice delivery for the owning team's records |` · [MATRIX] `| Read own notices and manage own business-email preference |`

### Edge Cases

- **A student deactivated after an outcome.** The notice is still created; it is read only after reactivation. No email goes to an Inactive account (proposal P-02).
- **A record that changes owner.** Notices go to the owner recorded in the source event, not to a later owner.
- **Two outcomes of one record in quick succession.** Each gets its own notice, in the producer's order.
- **A reminder day missed because DMS was down.** The occurrence is sent later the same Vietnam calendar day only; a missed day is not sent late (proposal P-03).
- **Due date on a month end, or across midnight in Vietnam time.** Occurrence dates are Vietnam calendar dates, not UTC dates.
- **An invoice paid between the reminder check and sending.** The reminder may still be sent; the next occurrence checks again.
- **Report reference in the past.** Only postings at or before it count; later corrections are ignored.
- **A Finance Staff member deactivated mid-export.** Their export is refused at the recheck.
- **A producer that is not yet delivered.** No notice of its kind exists; nothing is faked (constitution: no production fakes).

## Requirements

### Functional Requirements

- **FR-001** DMS creates one in-app notice per in-scope outcome and recipient, for the owner of the record, from the outcomes 2.04 to 2.07 publish, and misses none (US-001).
- **FR-002** Notices never change, delay or block their source outcome (US-001).
- **FR-003** Students list, open and mark their own notices only; a notice link rechecks access before disclosing anything (US-002).
- **FR-004** Business emails are sent by default and stop when the student opts out; in-app notices never stop (US-003).
- **FR-005** Reminders go three days before the due date and on the first overdue day, by Vietnam calendar date, only for a positive posted balance, once per invoice and occurrence (US-004).
- **FR-006** A failed delivery is attempted at most three times, then queued for the owning team, which can retry the same delivery (US-005).
- **FR-007** Finance Staff get a debt report at a reference time, with invoice rows, student totals, outstanding, overdue and separate credit, filtered by student, billing month and status, reconciled to 2.06 (US-006).
- **FR-008** The CSV holds exactly the reviewed rows and reference, is reauthorized at export, withheld for incomplete results, and audited (US-007).
- **FR-009** Authorized staff search and read audit history within their permissions; Finance dormitory-wide, Accommodation within source scope (US-008).
- **FR-010** Notices are deleted 12 months after creation; 2.08 deletes nothing else (US-009).
- **FR-011** Every operation is granted to its role only (US-010).

### Key Entities

- **Notice:** one per source event and recipient. Recipient, source event id, kind, reference, link target, summary, created time, Read state and time.
- **Reminder occurrence:** an invoice and an occurrence (three days before, first overdue day) with its Vietnam date; at most one notice.
- **Delivery:** one per notice and channel. Status, attempts, last error class, and whether the preference suppressed it.
- **Failure queue entry:** an exhausted delivery, its owning team and its source record for scope.
- **Business-email preference:** per student account; enabled by default.
- **Feed position:** per producer, the last outcome 2.08 has processed.
- **Debt report:** a computed read at a reference, never stored, except the export's audit entry.

## Integration contracts

Under [DEC2] L-7, 2.08 lives in its own module and declares each interface it consumes in its own `contract` package; the producer implements it. 2.08 never imports a producer's application or infrastructure code.

| ID | Contract | Direction | Proposed by | Status |
| --- | --- | --- | --- | --- |
| N-01 | Review and appeal outcomes (B's C-06) | B → 2.08 | B: pull read contract (F13-D-03) | AGREED: cursor feed, kinds `APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_DECIDED` ([DEC17] X-1); B's delivery date open |
| N-02 | Accommodation outcome feed (D's C-11) | D → 2.08 | D drafts, A reviews ([DEC5] A-4) | AGREED in substance: one event for an approved cancellation request ([DEC17] X-2); D's draft date open |
| N-03 | Financial outcome feed: invoices, adjustments, payment outcomes, corrections | C → 2.08 | C: `FinancialOutcomeFeed` v1 ([BILLC] Q23) | AGREED by C, delivery announced for 2026-12-07 ([DEC17] X-3) |
| N-04 | Posted balances at a reference, with completeness | C → 2.08 | C: `PostedBalanceQuery` v1 ([BILLC] Q23, Q24) | AGREED by C, with the balance at a reference and the invoices due on a date ([DEC17] X-3) |
| N-05 | Scope checks for accommodation audit entries and failure-queue entries | B and D → 2.08 | D's C-15 and B's equivalent ([DEC3] L-9) | AGREED shape: entry id and staff account in, yes or no out; D's rule "at least one affected room in scope" ([DEC17] X-2, X-4). 2.04's scope rule open |
| N-06 | Account status and email address of a recipient | identity → 2.08 | `identity.contract.AccountStatusQuery` (S2-F12 C-01 §6) plus an email lookup | Reuse; email lookup to agree |
| N-07 | Email transport | platform or identity → 2.08 | Shared with S2-F12 OPEN-02 | AGREED: the 2.03 channel and sender ([DEC17] L-2); provider details open |
| N-08 | Audit entries of the owning processes | producers → 2.08 | Existing `platform.audit`, per-domain filters | AGREED by B, C and D; event-type lists announced for 2026-12-07 ([DEC17] X-5) |

Every feed is pull-based, cursor-ordered, with event ids, written in the producer's command transaction, and deduplicated by 2.08 ([DEC2] L-8).

## Sprint 1 impact

No Sprint 1 ID, status or wording changes. US-S1-F03-010 (notice of administrator changes) stays as specified in Sprint 1; it is a basis named by [RECON] for this area, not part of this feature.

## Success Criteria

### Measurable Outcomes

- **SC-001** In a test run covering every outcome kind of US-001, each outcome yields exactly one notice for the owner and none for anyone else (100%).
- **SC-002** Replaying any outcome up to ten times, including concurrently, still yields one notice.
- **SC-003** A notice is available to its student within one minute of the outcome being recorded in at least 95% of cases (proposal P-01).
- **SC-004** For every test dataset, including the BSP's review example, the report's totals equal the sum of its rows and the 2.06 balances to the đồng, and the CSV matches the report row for row.
- **SC-005** Across a calendar test spanning month ends and the Vietnam midnight boundary, no reminder is sent on a wrong date and none twice.
- **SC-006** Security tests find no notice, link, queue entry, audit entry or CSV disclosing a record to a viewer without access.
- **SC-007** Every delivery that fails three times appears in its owning team's queue.

## Assumptions

- Each producer publishes its outcomes and audit entries itself; 2.08 only reads them.
- Business emails use the 2.03 email channel and sender ([DEC17] L-2).
- One scheduler in `platform` serves reminders, delivery retries and cleanup, each job run by one instance under a PostgreSQL advisory lock; A builds it and the lead reviews it ([DEC17] L-3).
- Delivery comes in two waves ([DEC17] L-4): wave 1 is US-001, 002, 006, 007, 008, 010 (in-app notices, debt report and CSV, audit review); wave 2 is US-003, 004, 005, 009 (email, reminders, retries and failure queues, cleanup).
- Money values come from 2.06 and 2.07 in VND without rounding by 2.08.
- The current time is the injected clock; calendar dates use Asia/Ho_Chi_Minh.

### Proposals (all accepted in [DEC18] PO-2)

- **P-01** A notice is available within one minute of its outcome.
- **P-02** No email is sent to an Inactive account; its in-app notices are kept.
- **P-03** A reminder occurrence is checked again later the same Vietnam day when facts are incomplete or DMS was down, and is never sent on a later day.
- **P-04** The three attempts are made immediately, after 5 minutes and after 30 minutes.
- **P-05** Opting back in to business emails applies to later notices only.
- **P-06** Accommodation failure-queue entries use the same scope checks as accommodation audit entries.
- **P-07** The export's audit entry holds counts, not amounts.
- **P-08** A gap is shown when a record's history lacks the entry its producer declares for an outcome that exists.

## Open items and blockers

| ID | Item | Owner | Status | Blocks |
| --- | --- | --- | --- | --- |
| OPEN-01 | Permission catalog: operations for own notices and preference, debt report view and export, accommodation audit review, and both failure queues. Of these, the lead's catalog change holds only `FINANCE_AUDIT_READ` | Lead + A + PO | DECIDED: five operations agreed by the lead, grant confirmed by the PO; student access by role plus ownership ([DEC17] L-1). DELIVERED: the five operations and their grants are in the catalog with wave 1 (the notices re-apply after PR #60), next to the lead's `FINANCE_AUDIT_READ` | 002-01, 003-03, 005-02, 005-03, 006-01, 007-01, 007-02, 008-01, 008-03, 008-04, 010-01 |
| OPEN-02 | Email transport: provider, sender, secret holder (shared with S2-F12 OPEN-02) | Lead, operations | PARTLY DECIDED: the 2.03 channel and sender ([DEC17] L-2); provider, sender address, secret holder and daily limit open | 003-01, 005-01, 005-02, 005-04 |
| OPEN-03 | Producer contracts N-01 to N-05 and N-08: shapes, owners, delivery dates. 2.08 can be completed only after B, C and D publish them | A + B + C + D + lead | AGREED in shape ([DEC17] X-1 to X-5). **Update 2026-12-30:** delivered on `main` for B (`ApplicationOutcomeFeedAdapter`), C (`FinancialOutcomeFeedAdapter`, issuance, adjustments, receipt postings) and D (`AccommodationOutcomeFeedAdapter`, written by A under record 22 D-2). **Update 2026-12-31:** C-F16 delivers `PAYMENT_CLAIM_REJECTED` and student endpoints for invoices, payment actions and claims. Still open: a student endpoint for `ADJUSTMENT` and `RESIDENCY_EVENT` (002-04), and the audit domain of the rejection entry (008-06) | US-001, 002-04, 004-01 to 004-03, 005-03, 006-01 to 006-03, 006-05, 006-06, 008-04 |
| OPEN-04 | Scheduler for reminders, retries and cleanup: placement, single-run guarantee across instances | Lead, architect | DECIDED: platform scheduler under an advisory lock, built by A ([DEC17] L-3); not delivered | 004-01, 004-02, 004-04, 005-01, 009-01 |
| OPEN-05 | Estimate and timing: 2 points in week 13 for this scope, after B, C and D publish their outcomes | Lead | PARTLY DECIDED: two waves ([DEC17] L-4); the new estimate is open | — |
| OPEN-06 | Design gate G2 and G6 for notices, deliveries, preferences, failure entries and feed positions | Architect | RESOLVED for wave 1: G2 PASS, G6 PASS for N1 and P1 ([DEC19] AR-2 to AR-4). Wave 2: direction PASS (AR-7); G6 for N2 before its first changeset | all schema |
| OPEN-07 | Register BR-S2-NOT-01 and 02; the checker accepts S2 IDs once PR #45 merges | BR owner, lead | DECIDED: A registers them as `draft` after PR #45, the BR owner confirms ([DEC17] L-6) | — |
| OPEN-08 | Frontend handoff for the inbox, preference, report, CSV, audit review and failure queues | Frontend lead | DECIDED: one frontend developer, after the whole Sprint 2 backend ([DEC17] L-5) | — |
| OPEN-09 | Acceptance of this specification and its ACs, and of proposals P-01 to P-08 | PO | RESOLVED: all accepted ([DEC18] PO-1, PO-2) | — |
| OPEN-11 | 2.04's scope rule for accommodation audit entries and failure-queue entries: by the application's building, by intake, or all ([DEC17] X-4) | B | RESOLVED 2026-12-30 by record 34 (`backend/docs/reviews/sprint2/34-approval-record-s2-f17.md`): "all". Every Accommodation Staff member sees every 2.04 entry of an existing record, as B's `ApplicationAuditScopeAdapter` does (F13-BA-01); record 22 B-2's building rule is superseded | 005-03, 008-04 |
| OPEN-10 | Archival and disposal of financial records and audit history after their retention | Lead, BA | Out of Sprint 2 ([NOT] §2.5 defers it to technical refinement) | — |

## Handoff and gap list (outside this assignment)

| Need | Owner |
| --- | --- |
| Student inbox with Unread count, open and mark read | One frontend developer, after the whole Sprint 2 backend is complete ([DEC17] L-5); the same for every screen below |
| Business-email preference toggle | Frontend |
| Debt report screen with reference, filters, flags and CSV download | Frontend |
| Audit-history search screens for Finance and Accommodation Staff | Frontend |
| Failure-queue screens with retry | Frontend |
| Publishing outcomes and audit entries | B (2.04), C (2.06, 2.07), D (2.05) |
| Staff work lists for pending reviews | Each owning workflow |

## Gate status

| Gate | Status |
| --- | --- |
| G1 Sources | PASS: BSP v0.2 approved by the BA; matrix and reconciliation confirmed |
| G2 Design gate | PASS for wave 1 and the direction of wave 2; no P0/P1 ([DEC19] AR-2, AR-7, AR-8) |
| G3 Registry validates | NOT TESTED: no registry delta; S2 IDs wait for PR #45 |
| G4 Spec accepted | PASS for 39 ACs `ready`; 005-03 and 008-04 accepted but `blocked` (OPEN-11) |
| G5 Plan, checklist, tasks, analyze | IN PROGRESS: plan, research, data model, contracts, quickstart and [tasks.md](tasks.md) for wave 1 written 2026-12-06; [analysis-report.md](analysis-report.md) 2026-12-07, its HIGH and MEDIUM findings fixed. MET for wave 1 |
| G6 Schema re-check | PASS for N1 and P1 ([DEC19] AR-3, AR-4); N2 (wave 2) pending |

## Source keys

| Key | Path |
| --- | --- |
| [NOT] | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` |
| [S2] | `backend/docs/ba/Business Process Specification/Sprint_2_Business_Process_Specifications.md` |
| [ROLES] | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` |
| [MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [RECON] | `backend/docs/reviews/sprint2/00-source-reconciliation.md` |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [APPS] | `specs/013-s2-applications/spec.md` |
| [ALLOC] | `specs/014-s2-allocation-residency/spec.md` (branch `docs/s2-f05-spec`) |
| [BILLC] | `specs/015-s2-metering-billing/engineering-resolutions.md` (branch `feat/s2-metering-billing`) |
| [DEC2] | `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md` (branch `docs/s2-f05-spec`) |
| [DEC3] | `backend/docs/reviews/sprint2/02-approval-record-s2-f14.md` (branch `docs/s2-f05-spec`) |
| [DEC5] | `backend/docs/reviews/sprint2/05-approval-record-s2-f14.md` (branch `docs/s2-f05-spec`) |
| [DEC17] | `backend/docs/reviews/sprint2/11-approval-record-s2-f17.md` |
| [DEC18] | `backend/docs/reviews/sprint2/12-approval-record-s2-f17.md` |
| [DEC19] | `backend/docs/reviews/sprint2/13-approval-record-s2-f17.md` |
