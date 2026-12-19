# S2-F17 data model (Phase 1 of the plan)

**Status:** DRAFT for the architect's G2 review ([DEC18] AR-1). No changeset is written for a group before its G6 verdict.

**Conventions** (as in S2-F12 and the ERD v1 conventions):

- `uuid` keys made by the application;
- `timestamptz` in UTC from the injected `Clock`;
- enumerations as `varchar` with a `CHECK`;
- one change per changeset; applied changesets are never edited.

Source keys are those of [spec.md](spec.md#source-keys).

## 1 Tables of module `notification`

### 1.1 `notification_feed_position` (wave 1, G6 group N1)

| Column | Type | Rule |
| --- | --- | --- |
| `source` | varchar(20) PK | `APPLICATION`, `RESIDENCY`, `FINANCE` (CHECK) |
| `last_position` | bigint NOT NULL | The producer's gapless position of the last outcome processed; 0 at start |
| `updated_at` | timestamptz NOT NULL | — |

Updated in the same transaction as the notices it covers (research R-02).

### 1.2 `notice` (wave 1, G6 group N1)

| Column | Type | Rule |
| --- | --- | --- |
| `id` | uuid PK | — |
| `recipient_account_id` | uuid NOT NULL | The student who owns the record. No foreign key to `user_account`: identity's table, reached only through `identity.contract` |
| `source` | varchar(20) NOT NULL | `APPLICATION`, `RESIDENCY`, `FINANCE`, `REMINDER` (CHECK) |
| `source_event_id` | varchar(100) NOT NULL | The producer's event id; for reminders `<invoiceId>:BEFORE_DUE` or `<invoiceId>:FIRST_OVERDUE` |
| `kind` | varchar(50) NOT NULL | Outcome kind code (spec AC-S2-F17-001-01), CHECK on the agreed list |
| `record_type` | varchar(40) NOT NULL | Link target type, for example `APPLICATION`, `ASSIGNMENT`, `INVOICE` |
| `record_ref` | varchar(100) NOT NULL | Link target reference |
| `corrects_event_id` | varchar(100) | Set for a correction; the earlier notice stays (001-04) |
| `owning_team` | varchar(20) NOT NULL | `ACCOMMODATION` or `FINANCE` (CHECK), from `source` |
| `outcome_recorded_at` | timestamptz NOT NULL | The producer's recorded time; never changed by 2.08 (001-03) |
| `created_at` | timestamptz NOT NULL | — |
| `read_at` | timestamptz | Null while Unread |

Constraints and indexes:

- `UNIQUE (source, source_event_id, recipient_account_id)`: one logical notice (001-02, 004-04);
- index `(recipient_account_id, created_at DESC, id)` for the inbox;
- partial index `(recipient_account_id) WHERE read_at IS NULL` for the Unread count;
- index `(created_at)` for cleanup (009-01).

### Wave 2 tables (group N2): PROPOSED, awaiting G6 N2

> **PROPOSED, awaiting G6 N2.** §1.3 to §1.6, the N2 row of §6 and the change of `ck_notice_kind` below are a design that passed G2 as a direction only ([DEC19] AR-7). No changeset of group N2 may be written before the architect's G6 verdict for N2 is recorded (tasks-wave2 T103; questions in [wave2-questions.md](wave2-questions.md) §1). Items that are not decided are listed as questions in research.md "Wave 2 open questions" (WQ-xx), not as values.

### 1.3 `notice_delivery` (wave 2, G6 group N2, PROPOSED)

| Column | Type | Rule |
| --- | --- | --- |
| `id` | uuid PK | — |
| `notice_id` | uuid NOT NULL FK `notice(id)` ON DELETE CASCADE | — |
| `channel` | varchar(10) NOT NULL | `EMAIL` (CHECK) |
| `status` | varchar(12) NOT NULL | `PENDING`, `SENT`, `SUPPRESSED`, `FAILED` (CHECK) |
| `attempts` | smallint NOT NULL | 0 to 3 for scheduled attempts; a staff retry adds one |
| `next_attempt_at` | timestamptz | Set while `PENDING` |
| `last_error_class` | varchar(40) | A class name only, never a message with an address |
| `sent_at` | timestamptz | — |
| `updated_at` | timestamptz NOT NULL | — |
| `version` | bigint NOT NULL | — |

- `UNIQUE (notice_id, channel)`;
- partial index `(next_attempt_at) WHERE status = 'PENDING'` for the delivery job;
- partial index `(status, notice_id) WHERE status = 'FAILED'`: the failure queue (005-02).

The owning team and the scope reference of a failure come from its notice.

### 1.4 `business_email_preference` (wave 2, G6 group N2, PROPOSED)

| Column | Type | Rule |
| --- | --- | --- |
| `account_id` | uuid PK | The student; no foreign key (identity's table) |
| `emails_enabled` | boolean NOT NULL | — |
| `updated_at` | timestamptz NOT NULL | — |
| `version` | bigint NOT NULL | — |

No row means enabled, the BSP default (AC-S2-F17-003-01).

- written only by the student's own `PUT` (003-03); a staff role has no write path;
- an opt-out applies to deliveries created after it; an opt-in applies to later notices only (P-05), so an existing `SUPPRESSED` row is never re-queued.

### 1.5 Failure entries (wave 2, no table of their own, PROPOSED)

A failure-queue entry is a `notice_delivery` row with `status = 'FAILED'` (research R-10). It is not copied anywhere, so the tracking and the queue cannot disagree.

| Entry field | Read from |
| --- | --- |
| entry id | `notice_delivery.id` |
| owning team | `notice.owning_team`: `ACCOMMODATION` for `APPLICATION` and `RESIDENCY` sources, `FINANCE` for `FINANCE` and `REMINDER` (005-02) |
| scope reference | `notice.source`, `notice.record_type`, `notice.record_ref`, checked through `AccommodationAuditScope` for the accommodation team (P-06; 005-03 `blocked` on OPEN-11) |
| attempts, last error class | `notice_delivery.attempts`, `notice_delivery.last_error_class` |
| failed at | `notice_delivery.updated_at` of the transition to `FAILED` |

- An entry never holds the email address (read from identity at send time) or the message text.
- A staff retry changes the same row (005-04); a success makes it `SENT` and so leaves the queue. No new notice and no new delivery row is created.
- A `SUPPRESSED` row is never an entry (005-05).

### 1.6 Retention (wave 2, no new table, PROPOSED)

- The cleanup deletes `notice` rows whose `created_at` is more than 12 calendar months before the current Vietnam date (R-12, 009-01), using the wave 1 index `(created_at)`.
- Their `notice_delivery` rows go with them through `ON DELETE CASCADE` (§1.3), including `FAILED` ones: a failure entry older than 12 months disappears with its notice. Whether that is acceptable is question WQ-07.
- `business_email_preference`, `notification_feed_position`, `audit_event` and every producer table are never deleted or changed by the cleanup (009-02).

## 2 Change to a platform table (wave 1, G6 group P1, lead review)

`audit_event` gains four nullable columns (research R-07). Earlier rows keep null, and no row is rewritten.

| Column | Type | Rule |
| --- | --- | --- |
| `domain` | varchar(20) | `APPLICATION`, `RESIDENCY`, `FINANCE` (CHECK), or null |
| `actor_role` | varchar(40) | The role the actor used |
| `effective_at` | timestamptz | Where the source process has an effective time |
| `corrects_event_id` | uuid | The audit entry this one corrects |

Index `(domain, occurred_at DESC)` for the Finance-wide and accommodation searches.

## 3 Not stored

- The debt report and its totals: computed from C's `PostedBalanceQuery` on each request (R-06).
- Reminder occurrences without a notice: recomputed each run (R-11).
- Email addresses: read from identity at send time (R-03).

## 4 State transitions

**Notice:** created Unread, then Read on open or mark. Never edited otherwise, and deleted at 12 months.

**Delivery (wave 2, PROPOSED, awaiting G6 N2):**

- `PENDING` → `SENT`;
- `PENDING` → `PENDING`, with `attempts + 1` and the next time, after a failure while attempts < 3;
- `PENDING` → `FAILED`, after the third failure;
- `FAILED` → `SENT` or `FAILED`, on a staff retry;
- created as `SUPPRESSED` when the preference is off. A suppressed delivery is never attempted and is no failure (005-05).

## 5 Lock tiers

| Command | Locks |
| --- | --- |
| Feed poll | `notification_feed_position` row of the source (update), then the inserted notices |
| Mark read | the notice (update) |
| Delivery attempt | the delivery row (`FOR UPDATE SKIP LOCKED`), released before the email is sent. The result is written in a second short transaction |
| Staff retry | the delivery row (update) |
| Preference change | the preference row (upsert) |
| Cleanup | notices older than 12 months, in batches |

No 2.08 transaction takes another module's lock (R-13; gap G-2 for the constitution).

## 6 Migration plan

| Group | Changesets | Folder | Needs |
| --- | --- | --- | --- |
| N1 (wave 1) | create `notification_feed_position`; create `notice`; its unique key; its three indexes | `db/changelog/notification/`, a new `includeAll` entry, last in the master changelog after every producer folder (`application/`, `accommodation/`, `finance/`) | G6 N1 |
| P1 (wave 1) | four columns on `audit_event`, one changeset each; the domain CHECK; the index | `db/changelog/platform/` | G6 P1, lead review |
| N2 (wave 2, PROPOSED) | create `notice_delivery`, its constraints and indexes; create `business_email_preference`; drop and re-add `ck_notice_kind` with `REMINDER_BEFORE_DUE` and `REMINDER_FIRST_OVERDUE` added (a new changeset pair; the applied `002-notice.xml` is never edited) | `db/changelog/notification/` | G6 N2 (not recorded yet) |

Each group is tested from an empty database and from the current head; `ddl-auto: validate` must pass. Test data is synthetic.
