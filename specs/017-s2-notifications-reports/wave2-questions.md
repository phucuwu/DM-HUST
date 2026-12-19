# S2-F17 wave 2: questions for the architect, the lead, operations, the PO and C

> **Answered.** The answers are recorded in `backend/docs/reviews/sprint2/19-approval-record-s2-f17.md` (2026-12-19). This file keeps the questions as asked.

**Purpose.** Wave 2 of 2.08 (US-S2-F17-003, 004, 005, 009) cannot write its first changeset before the architect's G6 verdict for group N2 ([DEC19] AR-7), and several values in [tasks-wave2.md](tasks-wave2.md) have no source yet. This sheet asks for them. Nothing in it is an approval; an AI agent never answers it.

**How to answer.** Write the answer on the `==>` line under each question. Answers are recorded verbatim in the next free numbered record under `backend/docs/reviews/sprint2/`, with the role that answered. Until a question is answered, the code uses no invented value: the tests set it explicitly.

Background: [data-model.md](data-model.md) §1.3 to §1.6 and §6; [research.md](research.md) R-08 to R-12, R-16 and "Wave 2 open questions"; [contracts/http-api.md](contracts/http-api.md) §1 and §4.

---

## 1. Architect

### Q-1 (WQ-01). G6 for group N2

Group N2 adds, in `db/changelog/notification/`, after wave 1's `006`:

- table `notice_delivery` (data model §1.3): one row per notice and channel `EMAIL`; status `PENDING`, `SENT`, `SUPPRESSED` or `FAILED` (CHECK); `attempts`; `next_attempt_at`; `last_error_class` (a class name, never an address); `sent_at`; `updated_at`; `version`; FK to `notice(id)` `ON DELETE CASCADE`;
- `UNIQUE (notice_id, channel)`; partial index `(next_attempt_at) WHERE status = 'PENDING'` for the delivery job; partial index `(status, notice_id) WHERE status = 'FAILED'` for the failure queues;
- table `business_email_preference` (data model §1.4): `account_id` PK with no FK to identity's table; `emails_enabled`; `updated_at`; `version`. No row means enabled;
- a new changeset pair that drops and re-adds `ck_notice_kind` with `REMINDER_BEFORE_DUE` and `REMINDER_FIRST_OVERDUE` added. The applied `002-notice.xml` is not edited.

The failure-queue entry is the `FAILED` delivery row itself (data model §1.5); there is no separate table.

**Question.** G6 for group N2: **PASS**, **PASS with conditions** (which), or **BLOCKED** (why)?

==>

### Q-2 (WQ-04). Lease of a claimed delivery

The delivery job claims due rows with `FOR UPDATE SKIP LOCKED`, commits, sends outside the transaction, then records the result ([DEC19] AR-5). To survive a crash between claim and record, a claim pushes `next_attempt_at` forward by a lease, after which another run may claim the row again (one duplicate email is possible, as AR-5 accepted).

**Question.** How long is the lease? Or should a crashed claim be handled another way?

==>

### Q-3 (WQ-05). Cleanup time and batch size

[DEC19] AR-6 says the notice cleanup runs "daily". It deletes notices older than 12 calendar months (by Vietnam date) in batches.

**Question.** At what Vietnam hour should it run, and how many notices per batch?

==>

---

## 2. Lead and operations

### Q-4 (WQ-02). Email provider, sender and secret holder (OPEN-02)

[DEC17] L-2 decided that business emails share the 2.03 channel and sender. The `platform.mail` port will read the existing `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD` and `DMS_MAIL_FROM` settings (research R-16). No value goes into the repository.

**Question.** Which provider and account is behind these settings in the deployed environment, what is the sender address, and who holds the secret?

==>

### Q-5 (WQ-03). Daily sending limit

Every notice and every reminder may send one email (AC 003-01), so a burst (for example reminders for a whole billing month) can reach a provider's daily limit.

**Question.** What is the provider's daily limit? (Question for the PO in Q-6.)

==>

### Q-6. Review of the `platform.mail` PR (L-7, L-8)

The mail port moves from `identity.infrastructure.mail` to `platform.mail` in its own PR (tasks-wave2 T104), before 2.08 uses it. Identity's credential mail keeps its behavior.

**Question.** Who reviews it, and is anything required beyond L-8 ("A sends a separate PR for each part; the lead reviews before `notification` uses it")?

==>

---

## 3. PO

### Q-7 (WQ-03). Reaching the daily limit

**Question.** When the provider refuses because the daily limit is reached, should DMS:

- **A.** count it as a failed attempt, so that after three such attempts it reaches the owning team's failure queue (AC 005-01, 005-02); or
- **B.** hold the delivery without spending an attempt, and try again the next day?

==>

### Q-8 (WQ-06). No address or Inactive account

P-02 says no email goes to an Inactive account. A student account may also have no email address.

**Question.** For both cases, is the delivery **A.** `SUPPRESSED` (no attempt, no queue entry), or **B.** a failure entry for the owning team?

==>

### Q-9 (WQ-07). A failure entry reaching 12 months

A failure entry is the delivery of a notice. When the notice is deleted at 12 months (AC 009-01, "the notice and its delivery records are deleted"), its failure entry goes too.

**Question.** Is that acceptable, or must an unresolved failure entry outlive its notice?

==>

### Q-10 (WQ-08). A staff retry that fails

AC 005-04 says a retry attempts the same delivery. The plan proposes one more attempt per staff retry; if it fails, the entry stays in the queue with no further automatic attempts.

**Question.** **A.** One attempt per staff retry (the proposal), or **B.** a new cycle of three attempts at 0, 5 and 30 minutes?

==>

### Q-11 (WQ-09). Reminder text

Notice texts name the action, the record reference and the next step, with no amount or reason (AC 001-05).

**Question.** May the two reminder texts (three days before the due date, first overdue day) also name the due date?

==>

---

## 4. C (2.06 and 2.07)

### Q-12 (WQ-10). Reminder facts

The reminders (US-004) need (c) and (d) of `PostedBalanceQuery` v1 ([DEC17] X-3): invoices with a positive posted balance due on a given Vietnam date under the 2.06 due-date boundary, with completeness. Until then US-004 waits (tasks-wave2 Phase 5, ⏳C).

**Question.** When will (c) and (d) be on `main`?

==>
