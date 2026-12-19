# Approval record: S2-F17 wave 2 questions (G6 group N2 and wave-2 values), 2026-12-19

**Type:** a verbatim copy of `ask-s2-f17-wave2.md`, A's question sheet for the architect, the lead and operations, the PO and C. The sheet sits at the repository root and is not committed; its text is that of `specs/017-s2-notifications-reports/wave2-questions.md`. The user relayed the answers on 2026-12-19 with the message "đã chốt file wave2". The copy is in the section "Answered sheet".

**Reading the answers.** The answers carry no name or date. Each stands in the part of the sheet addressed to one role, and is recorded as that role's answer, relayed by the user:
- Q-1 to Q-3 are the architect's;
- Q-4 to Q-6 are the lead's and operations';
- Q-7 to Q-11 are the PO's;
- Q-12 is C's.

Nothing here is an AI agent's approval.

**Two answers clarified in chat.** The user clarified two answers in chat on 2026-12-19, by choosing among options A offered. These are recorded as relayed, next to the sheet's own words, which stay unchanged below:
- **Q-2.** The sheet says "AGENT RECOMMEND AND DECIDE FOR BEST OPTION". An agent may not set a threshold (record 07 L-5, constitution §IX). A recommended 5 minutes, and the user chose **"Chốt 5 phút"**.
- **Q-3.** The sheet says "12-hour, 3 notices". The user chose **"12:00 trưa, lô 300"**: the cleanup runs daily at 12:00 Vietnam time, in batches of 300 notices.

**Documents reviewed:** `main` at commit `924c064` (after PR #133), folder `specs/017-s2-notifications-reports/`: data model §1.3 to §1.6 and §6; research R-08 to R-12, R-16 and "Wave 2 open questions"; contracts/http-api.md §1 and §4; tasks-wave2.md.

**Numbering:** `19-` follows `18-approval-record-s2-f14.md`, the highest number on any remote branch on 2026-12-19.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| Q-1 (WQ-01) | Architect: "PASS" | **G6 PASS** for group N2: `notice_delivery`, `business_email_preference`, their constraints and indexes, and the drop-and-add of `ck_notice_kind` with `REMINDER_BEFORE_DUE` and `REMINDER_FIRST_OVERDUE`, as in data model §1.3 to §1.6 and §6. The N2 changesets (T110 to T112) may be written |
| Q-2 (WQ-04) | Sheet: "AGENT RECOMMEND AND DECIDE FOR BEST OPTION"; chat: "Chốt 5 phút" | A claimed delivery is leased for **5 minutes**: a claim moves `next_attempt_at` 5 minutes ahead, and after a crash another run may claim it again then (one duplicate email possible, as AR-5 accepted) (T118) |
| Q-3 (WQ-05) | Sheet: "12-hour, 3 notices"; chat: "12:00 trưa, lô 300" | The notice cleanup runs **daily at 12:00 Vietnam time** and deletes **300 notices per batch**, repeating until none is left (T135, T136) |
| Q-4 (WQ-02) | Lead and operations: "I will using SMTP của gmail cá nhân" | Business email uses the same personal Gmail SMTP account as identity's credential mail, through the existing `DMS_MAIL_*` settings. The sender is `DMS_MAIL_FROM`; the secret stays with whoever set it in the environment. No value goes into the repository |
| Q-5 (WQ-03) | Lead and operations: "100" | The daily sending limit is **100 emails** |
| Q-6 | Lead and operations: "let A reviews" | A reviews the `platform.mail` PR (T104). This replaces "the lead reviews" of record 13 L-8 for that PR only |
| Q-7 (WQ-03) | PO: "A" | A refusal because the daily limit is reached **counts as a failed attempt**: after three, the delivery reaches the owning team's failure queue (AC 005-01, 005-02) |
| Q-8 (WQ-06) | PO: "A" | No email address, or an Inactive account: the delivery is **`SUPPRESSED`**, with no attempt and no queue entry |
| Q-9 (WQ-07) | PO: "Yes" | Acceptable: a `FAILED` entry is deleted with its notice at 12 months (cascade, AC 009-01) |
| Q-10 (WQ-08) | PO: "A" | A staff retry makes **one attempt**; if it fails, the entry stays in the queue with no further automatic attempts (T126) |
| Q-11 (WQ-09) | PO: "Ok" | The two reminder texts may **name the due date** (still no amount, AC 001-05) |
| Q-12 (WQ-10) | C: "tomorrow" | C states that (c) and (d) of `PostedBalanceQuery` v1 will be on `main` on 2026-12-20. US-004 (T130 to T132) waits for them |

## Answered sheet

# S2-F17 wave 2: questions for the architect, the lead, operations, the PO and C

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

==> PASS

### Q-2 (WQ-04). Lease of a claimed delivery

The delivery job claims due rows with `FOR UPDATE SKIP LOCKED`, commits, sends outside the transaction, then records the result ([DEC19] AR-5). To survive a crash between claim and record, a claim pushes `next_attempt_at` forward by a lease, after which another run may claim the row again (one duplicate email is possible, as AR-5 accepted).

**Question.** How long is the lease? Or should a crashed claim be handled another way?

==> AGENT RECOMMEND AND DECIDE FOR BEST OPTION

### Q-3 (WQ-05). Cleanup time and batch size

[DEC19] AR-6 says the notice cleanup runs "daily". It deletes notices older than 12 calendar months (by Vietnam date) in batches.

**Question.** At what Vietnam hour should it run, and how many notices per batch?

==> 12-hour, 3 notices

---

## 2. Lead and operations

### Q-4 (WQ-02). Email provider, sender and secret holder (OPEN-02)

[DEC17] L-2 decided that business emails share the 2.03 channel and sender. The `platform.mail` port will read the existing `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD` and `DMS_MAIL_FROM` settings (research R-16). No value goes into the repository.

**Question.** Which provider and account is behind these settings in the deployed environment, what is the sender address, and who holds the secret?

==> I will using SMTP của gmail cá nhân

### Q-5 (WQ-03). Daily sending limit

Every notice and every reminder may send one email (AC 003-01), so a burst (for example reminders for a whole billing month) can reach a provider's daily limit.

**Question.** What is the provider's daily limit? (Question for the PO in Q-6.)

==> 100

### Q-6. Review of the `platform.mail` PR (L-7, L-8)

The mail port moves from `identity.infrastructure.mail` to `platform.mail` in its own PR (tasks-wave2 T104), before 2.08 uses it. Identity's credential mail keeps its behavior.

**Question.** Who reviews it, and is anything required beyond L-8 ("A sends a separate PR for each part; the lead reviews before `notification` uses it")?

==> let A reviews

---

## 3. PO

### Q-7 (WQ-03). Reaching the daily limit

**Question.** When the provider refuses because the daily limit is reached, should DMS:

- **A.** count it as a failed attempt, so that after three such attempts it reaches the owning team's failure queue (AC 005-01, 005-02); or
- **B.** hold the delivery without spending an attempt, and try again the next day?

==> A

### Q-8 (WQ-06). No address or Inactive account

P-02 says no email goes to an Inactive account. A student account may also have no email address.

**Question.** For both cases, is the delivery **A.** `SUPPRESSED` (no attempt, no queue entry), or **B.** a failure entry for the owning team?

==>A

### Q-9 (WQ-07). A failure entry reaching 12 months

A failure entry is the delivery of a notice. When the notice is deleted at 12 months (AC 009-01, "the notice and its delivery records are deleted"), its failure entry goes too.

**Question.** Is that acceptable, or must an unresolved failure entry outlive its notice?

==>Yes

### Q-10 (WQ-08). A staff retry that fails

AC 005-04 says a retry attempts the same delivery. The plan proposes one more attempt per staff retry; if it fails, the entry stays in the queue with no further automatic attempts.

**Question.** **A.** One attempt per staff retry (the proposal), or **B.** a new cycle of three attempts at 0, 5 and 30 minutes?

==>A

### Q-11 (WQ-09). Reminder text

Notice texts name the action, the record reference and the next step, with no amount or reason (AC 001-05).

**Question.** May the two reminder texts (three days before the due date, first overdue day) also name the due date?

==>Ok

---

## 4. C (2.06 and 2.07)

### Q-12 (WQ-10). Reminder facts

The reminders (US-004) need (c) and (d) of `PostedBalanceQuery` v1 ([DEC17] X-3): invoices with a positive posted balance due on a given Vietnam date under the 2.06 due-date boundary, with completeness. Until then US-004 waits (tasks-wave2 Phase 5, ⏳C).

**Question.** When will (c) and (d) be on `main`?

==> tomorrow
