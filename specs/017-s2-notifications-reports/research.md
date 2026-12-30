# S2-F17 research (Phase 0 of the plan)

Each item resolves an unknown of the plan's Technical Context. Decisions taken in a record are cited; the rest are A's design choices for the architect's G2 review. Source keys are those of [spec.md](spec.md#source-keys).

## R-01 Module placement

- **Decision:** a new business module `modules.notification` holds all of 2.08: notices, reminders, deliveries and the failure queue, the debt report and CSV, and the audit-history review. Its published interfaces live in `notification.contract`.
- **Rationale:** [DEC2] L-7 puts 2.08 in its own module. WBS 2.08 is one work item, approved for Sprint 2, so the module is allowed under constitution §IV ("Modules and tables MUST NOT be created for behavior that is not approved for the current sprint").
- **Alternatives:** inside `identity` or `student` (a cycle: accommodation already depends on both, [DEC2] L-7 discussion); two modules, one for notices and one for reports (one WBS item, one owner; no boundary gained).

## R-02 How outcomes reach 2.08

- **Decision:** pull, cursor-based feeds ([DEC2] L-8).
  - B and D implement `ApplicationOutcomeFeed` and `AccommodationOutcomeFeed`, declared in `notification.contract` ([DEC17] X-1, X-2; [DEC5] A-4).
  - C publishes `FinancialOutcomeFeed` v1 in `finance.contract`, and 2.08 imports it ([BILLC] Q23; [DEC17] X-3). Finance does not depend on notification, so the consumer-declares rule of L-7 is not needed there.
  - A scheduled poller per producer reads a batch after its stored position and, in one transaction, inserts the notices and advances the position.
- **Rationale:** each feed position is a gapless counter taken last in the producer's transaction (D's R-06, accepted in [DEC5]), so a reader that advances only after committing its notices misses nothing (AC-S2-F17-001-06). Delivery is at least once; a unique key `(source, source_event_id, recipient)` makes the notice exactly once (001-02).
- **Alternatives:** Spring application events (lost on rollback or restart; would make producers depend on 2.08); a shared outbox in `platform` (rejected by [DEC2] L-8: "No platform change").

## R-03 Recipient facts

- **Decision:** the recipient is the student account id carried by the event. The email address comes from `identity.contract.AccountDirectory.emailsOf`, which exists. The Active state comes from `identity.contract.AccountStatusQuery` (S2-F12 C-01 §6, PR #47).
- **Rationale:** no new identity contract is needed; proposal P-02 (no email to an Inactive account) reads the status at send time.

## R-04 Opening a notice and rechecking access

- **Decision:** opening a notice marks it Read and returns only its link target: record type and record reference. The record itself is read through the producer's own endpoint, which already applies the owner and access checks and hides existence. 2.08 adds the account check (Active) before returning the target.
- **Rationale:** AC-S2-F17-002-04 requires "DMS checks again"; each producer endpoint is that check, and a second access rule in 2.08 could drift from the producer's. The notice discloses nothing beyond the reference.
- **Alternatives:** an access probe per producer (one more contract per producer for no extra protection).

## R-05 Notice text

- **Decision:** a notice stores a kind code and the record reference, never free text. The frontend renders the in-app text from the kind (feature 011 languages). Emails use server templates in Vietnamese, with one template per kind: action, reference, and next step ("open DMS").
- **Rationale:** AC-S2-F17-001-05 limits the text; stored codes cannot leak a detail by accident.

## R-06 Debt report and CSV

- **Decision:**
  - The report is computed on each request from C's `PostedBalanceQuery` at the reference; 2.08 stores no balance.
  - The response carries a `resultFingerprint`: a SHA-256 of the reference, the filters, the source revision and the ordered rows.
  - The CSV request repeats the reference, the filters and the fingerprint. The server recomputes; a different fingerprint gives `409 REPORT_CHANGED` (AC-S2-F17-007-02), an incomplete result `409 REPORT_INCOMPLETE` (006-06, 007-03).
  - Cells that start with `=`, `+`, `-` or `@` are prefixed with `'` (CSV formula injection).
  - The CSV is UTF-8 with a BOM, so spreadsheet tools show Vietnamese names correctly.
- **Rationale:** a report at a fixed past reference changes only when a posting is recorded later with an earlier posting time, or the grant is lost; the fingerprint detects both without storing the report. Since record 34 the report also shows each student's ID and name, so the fingerprint covers those labels too: a correction after the view gives `409 REPORT_CHANGED`.
- **Alternatives:** store each viewed report (storage and retention for a derived view); no check (violates 007-02).

## R-07 Audit history

- **Decision:**
  - Read through `platform.audit`, extended with a search method: by record type and reference, event type, actor and time range, newest first, paged.
  - `audit_event` gains four nullable columns: `domain` (`APPLICATION`, `RESIDENCY`, `FINANCE`; null for earlier rows), `actor_role`, `effective_at` and `corrects_event_id`. Producers set them through `AuditEntry` ([DEC17] X-5).
  - Finance Staff search `domain = FINANCE` across the dormitory. Accommodation Staff search `APPLICATION` and `RESIDENCY`, filtered by a batch scope check that B and D implement (`AccommodationAuditScope`, [DEC3] L-9; [DEC17] X-2, X-4). The search over-fetches pages until the page is full, at most five rounds.
  - A gap (P-08) is shown when a record has a feed outcome whose producer-declared audit event type has no entry for that record.
- **Rationale:** the platform table is shared; adding columns is additive and keeps one audit store. The domain column makes the Finance-wide rule a filter, not a scan.
- **Alternatives:** JSON keys inside `new_values` (no index, no constraint); a 2.08 copy of audit rows (two stores, retention drift).
- **Needs:** the lead's review (platform change) and G6 (gap G-3 in the plan).

## R-08 Scheduler

- **Decision:** `platform.scheduling`. Jobs run on a fixed delay, and each run takes `pg_try_advisory_xact_lock` on the job's key, so at most one instance runs a job at a time ([DEC17] L-3). Jobs: one feed poller per producer every 30 seconds (P-01), delivery attempts every minute, reminders hourly from 08:00 to 23:00 Vietnam time (P-03), notice cleanup daily.
- **Rationale:** decided in [DEC17] L-3; no new dependency.
- **Alternatives:** a scheduling library with its own lock table (a new dependency and table for the same effect).

## R-09 Email transport

- **Decision:** one mail port in `platform.mail`, used by identity's credential mail (S2-F12 slice S4) and by 2.08 ([DEC17] L-2). Business emails are sent after commit by the delivery job, never inside the producer's or the poller's transaction.
- **Rationale:** a module may not use another module's infrastructure. The slice S4 work in progress places mail in `identity.infrastructure.mail` (gap G-1).

## R-10 Delivery and retry

- **Decision:**
  - One delivery row per notice and channel (`EMAIL`), statuses `PENDING`, `SENT`, `SUPPRESSED` and `FAILED`.
  - Attempts at 0, 5 and 30 minutes (P-04). The delivery job claims due rows with `FOR UPDATE SKIP LOCKED`.
  - After the third failure the row becomes `FAILED`, and it is the failure-queue entry for the owning team: `ACCOMMODATION` for APPLICATION and RESIDENCY sources, `FINANCE` for FINANCE and reminders.
  - A staff retry makes one more attempt on the same row. Two concurrent retries serialize on the row lock (AC-S2-F17-005-04).
- **Rationale:** one row is both the tracking and the queue, so no state can split.

## R-11 Reminders

- **Decision:**
  - The reminder job asks C for invoices with a positive posted balance whose due date is the Vietnam date plus three days, or that date minus one day (the 2.06 boundary, [DEC17] X-3 (c), (d)).
  - A reminder is a notice of source `REMINDER` with event id `invoiceId:BEFORE_DUE` or `invoiceId:FIRST_OVERDUE`. The unique key makes it once per occurrence (004-04).
  - Incomplete facts are skipped and retried by the next hourly run the same day only (P-03).
- **Rationale:** the facts and the due-date rule stay in 2.06; 2.08 only dates the occurrence.

## R-12 Retention

- **Decision:** a daily job deletes notices whose creation is more than 12 calendar months before the current Vietnam date, with their deliveries. It touches no other table (AC-S2-F17-009-02).

## R-13 Locks and transactions

- **Decision:** a 2.08 transaction locks only 2.08 rows (feed position, notice, delivery, preference) and never takes another module's lock. Producer reads are snapshot reads without locks.
- **Needs:** constitution §V lists every tier; the 2.08 rows are not in it. The proposal, to place them last, needs the repository owner (gap G-2).

## R-14 Time

- **Decision:** the injected `Clock` everywhere. Calendar dates use `ZoneId.of("Asia/Ho_Chi_Minh")`; stored instants are `timestamptz` in UTC.

## R-15 Waves ([DEC17] L-4)

| Wave | User stories | Needs from others |
| --- | --- | --- |
| 1 | US-001, 002, 006, 007, 008, 010 | Producer feeds (N-01 to N-03), `PostedBalanceQuery` (N-04), scope checks (N-05), the catalog operations (OPEN-01), the platform audit change (G-3) |
| 2 | US-003, 004, 005, 009 | Email transport (OPEN-02, G-1), reminder facts from C |

Until a producer delivers, its feed exists only as a test-scope double; no production fake is registered (constitution: no production fakes).

## R-16 Wave 2 status of the decisions (2026-12-18)

R-08 to R-12 are the wave 2 decisions; this section records what is sourced, what exists on `main`, and what is still a question. Nothing here is an approval.

| Topic | Decision | Source | State on `main` |
| --- | --- | --- | --- |
| Delivery tracking | One `notice_delivery` row per notice and channel; the `FAILED` row is the failure entry (R-10; data model §1.3, §1.5) | [DEC19] AR-5, AR-7 (direction); G6 N2 PASS (record 19) | Not built |
| Retry spacing | Attempts immediately, after 5 minutes and after 30 minutes; three in total (R-10) | P-04, accepted by the PO ([DEC18] PO-2); AC 005-01 | Not built |
| Job cadence | Delivery every minute; reminders hourly from 08:00 to 23:00 Vietnam time; cleanup daily (R-08) | [DEC19] AR-6 | `platform.scheduling.SingleRunJobs` exists (PR #100); the wave 2 jobs do not |
| Reminder dates | Vietnam calendar date D: due date D + 3 and D − 1, under the 2.06 boundary (R-11) | AC 004-01, 004-02; [DEC17] X-3 | Waits for C's reminder facts ((c), (d)) |
| Retention | Notices older than 12 calendar months by Vietnam date, with their deliveries (R-12) | AC 009-01, 009-02 | The `(created_at)` index exists (wave 1 changeset 006) |
| Email transport | One mail port in `platform.mail`, shared with identity's credential mail; business mail sent after commit by the delivery job (R-09) | [DEC17] L-2; [DEC19] L-7, L-8 | **Not moved yet:** `modules/identity/infrastructure/mail/SmtpCredentialMail.java` still builds its own `JavaMailSenderImpl` from `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD` and `DMS_MAIL_FROM` |

**Transport settings.** The `platform.mail` adapter reads the same `DMS_MAIL_*` settings that `SmtpCredentialMail` reads today (one channel and one sender, [DEC17] L-2), not a new property name. The values come from the environment, never from the repository. Which provider and account sit behind them is OPEN-02.

## Wave 2 open questions

These were questions, asked in [wave2-questions.md](wave2-questions.md); all ten are now answered in `backend/docs/reviews/sprint2/19-approval-record-s2-f17.md` (last column). Each shapes a task in [tasks-wave2.md](tasks-wave2.md). The code reads each answered value from a named setting whose default is that answer, and the tests set it explicitly.

| ID | Question | Owner | Affects | Answer (record 19, 2026-12-19) |
| --- | --- | --- | --- | --- |
| WQ-01 | G6 verdict for group N2: `notice_delivery`, `business_email_preference`, their indexes, and the drop-and-add of `ck_notice_kind` with the two reminder kinds | Architect | Every N2 changeset (T110, T111) and everything after them | **Answered:** PASS (architect) |
| WQ-02 | Email provider, sender address and secret holder for business email (OPEN-02; [DEC17] L-2 answered only "same channel and sender as 2.03") | Lead, operations | Real email in a deployed environment; tests use `RecordingMailPort` | **Answered:** personal Gmail SMTP through the existing `DMS_MAIL_*` settings (lead, operations) |
| WQ-03 | The provider's daily sending limit, and what DMS does when it is reached: count the refusal as a failed attempt (so it can reach the failure queue), or hold the delivery without spending an attempt until the next day | Lead, operations; PO for the behavior | T118, T125; AC 005-01 | **Answered:** limit 100 emails a day (lead, operations); a limit refusal counts as a failed attempt (PO, option A) |
| WQ-04 | How long a claimed delivery stays leased before another run may claim it again after a crash (T118 proposes a lease; no value is sourced) | Architect | T118 | **Answered:** lease of 5 minutes (architect, clarified in chat) |
| WQ-05 | The Vietnam hour of the daily cleanup, and its batch size ([DEC19] AR-6 says "daily" only) | Architect | T135, T136 | **Answered:** daily at 12:00 Vietnam time, 300 notices per batch (architect, clarified in chat) |
| WQ-06 | A student account with no email address, or an Inactive one (P-02): `SUPPRESSED` with no attempt and no queue entry, or a failure entry for the team | PO | T118; AC 003-01, 005-02 | **Answered:** `SUPPRESSED`, no attempt and no queue entry (PO, option A) |
| WQ-07 | A `FAILED` entry whose notice reaches 12 months is deleted with it (cascade). Acceptable, or must a failure entry outlive its notice | PO | T135; AC 009-01, 005-02 | **Answered:** acceptable, deleted with its notice (PO) |
| WQ-08 | A staff retry that fails again: one more attempt per retry with no further automatic attempts (tasks-wave2 T126), or a new cycle of three | PO | T125, T126; AC 005-01, 005-04 | **Answered:** one attempt per staff retry, no further automatic attempts (PO, option A) |
| WQ-09 | The reminder email and in-app text for `REMINDER_BEFORE_DUE` and `REMINDER_FIRST_OVERDUE`: may it name the due date (no amount, as for every notice) | PO | T114, T115 | **Answered:** yes, the reminder may name the due date, still no amount (PO) |
| WQ-10 | Delivery date of C's reminder facts ((c), (d) of `PostedBalanceQuery` v1) | C | US4 (T130 to T132) | **Answered:** "tomorrow", that is 2026-12-20 (C) |
