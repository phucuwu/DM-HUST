# Tasks: S2-F17, wave 2 (email, retries and failure queues, reminders, cleanup)

**Input:**
- [plan.md](plan.md), slices W2-A, W2-B, W2-C and W2-D;
- [spec.md](spec.md) revision 4;
- [research.md](research.md) R-08 to R-12;
- [data-model.md](data-model.md) §1.3, §1.4, §4, §5 and §6, group N2;
- [contracts/http-api.md](contracts/http-api.md) §1 (preference) and §4 (failure queues);
- [contracts/producer-contracts.md](contracts/producer-contracts.md) §3 (c), (d);
- [quickstart.md](quickstart.md) "Wave 2", scenarios 18 to 23.

**Scope:** wave 2 ([DEC17] L-4), the user stories below. Wave 1 is [tasks.md](tasks.md). The IDs start at T101 so that they never clash with wave 1's T001 to T049.

| Label | User story | Slice |
| --- | --- | --- |
| `[US3]` | US-S2-F17-003, email by default with an opt-out | W2-A |
| `[US5]` | US-S2-F17-005, three attempts and the failure queues | W2-B |
| `[US4]` | US-S2-F17-004, payment reminders | W2-C |
| `[US9]` | US-S2-F17-009, notice cleanup at 12 months | W2-D |
| `[US10]` | US-S2-F17-010, authorization of the wave 2 endpoints | all |

**Gates:**
- G2 for the design direction of wave 2: PASS (`backend/docs/reviews/sprint2/13-approval-record-s2-f17.md` AR-7).
- **G6 for group N2: PASS** (`backend/docs/reviews/sprint2/19-approval-record-s2-f17.md` Q-1). It covers `notice_delivery`, `business_email_preference`, and the change of the `notice.kind` CHECK for the reminder kinds (T103).

**Tests are required.** Constitution §VII and §VIII require executable tests per AC, and §V requires a real concurrent PostgreSQL test. Test tasks come before implementation, and each must fail first.

**External dependencies:**

| Need | Owner | Blocks | Until delivered |
| --- | --- | --- | --- |
| G6 verdict for group N2 | Architect | Every changeset (T110, T111, T112) | Nothing schema-related; the pure tasks (T107, T108, T121, T133) can run |
| SMTP provider, sender address, secret holder, daily limit (OPEN-02; record 11 L-2) | Lead, operations | Real email in a deployed environment | Tests use a test-scope mail double; the adapter is unit-tested with a mocked `JavaMailSender` |
| PR #50 (`feat/s2-f12-credentials`), which brings `spring-boot-starter-mail` and `SmtpCredentialMail` | A (S2-F12 slice S4) | T104 | Delivered: merged; `SmtpCredentialMail` is on `main` (revision 2026-12-18) |
| Answers WQ-02 to WQ-09 ([wave2-questions.md](wave2-questions.md)) | Lead, operations, architect, PO | The values named in the revision note | Named settings with no invented default; tests set them |
| C's `PostedBalanceQuery` v1 (c) and (d): invoices with a positive posted balance due on a Vietnam date, under the 2.06 due-date boundary | C (record 11 X-3) | US4 (W2-C) | Those tasks wait, marked ⏳C |
| 2.04's scope rule (OPEN-11) | B | AC 005-03 stays `blocked` | Implement with `AccommodationAuditScope.recordInScope`; prove the RESIDENCY half with D's double; report the APPLICATION half NOT RUN |

## Revision 2026-12-18 (state of `main` and open values)

This revision changes no task's scope. It records what has changed on `main` since the tasks were written, and which values are still questions.

- **Base.** Wave 1 is on `main` again through the re-apply PRs (scheduling #100, notices #119); "PR #60" below means that wave 1 base. T101 branches from `main`.
- **PR #50 is merged:** `SmtpCredentialMail` is on `main`, so the ⏳#50 marks on T104 and T105 are cleared. The mail port has **not** moved to `platform.mail` yet ([DEC19] L-7), so T104 is still needed.
- **Settings.** T104's `SmtpMailPort` reads the existing `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD` and `DMS_MAIL_FROM` settings that `SmtpCredentialMail` reads (research R-16), not a new `dms.mail.from` property.
- **G6 N2 was not yet recorded at this revision** (it is now: see the 2026-12-19 revision). T103's question sheet is [wave2-questions.md](wave2-questions.md) §1. Data model §1.3 to §1.6 and http-api §1 (preference) and §4 are marked PROPOSED until then.
- **Unsourced values are questions, not decisions** (research "Wave 2 open questions"):
  - T118's lease length: WQ-04;
  - T136's cleanup hour and T135's batch size: WQ-05;
  - the daily sending limit and what a limit refusal does (T118, T125): WQ-03;
  - no address or an Inactive account (T118): WQ-06;
  - a `FAILED` entry reaching 12 months (T135): WQ-07;
  - a failed staff retry (T125, T126): WQ-08;
  - the reminder text (T114, T115): WQ-09.

  Until an answer arrives, each such value is a named setting with no production default invented by the agent; tests set it explicitly. Sourced values stay as written: attempts at 0, 5 and 30 minutes (P-04), delivery every minute and reminders hourly from 08:00 to 23:00 Vietnam time ([DEC19] AR-6).

## Revision 2026-12-19 (answers recorded)

The question sheet was answered and recorded in `backend/docs/reviews/sprint2/19-approval-record-s2-f17.md`. This revision changes no task's scope; it replaces the open values of the 2026-12-18 revision with the answers.

- **G6 N2: PASS** (Q-1). T103 is done; the N2 changesets T110 to T112 may be written. Data model §1.3 to §1.6 and http-api §1 (preference) and §4 are no longer marked PROPOSED.
- **Values now sourced.** Each stays a named setting whose default is the answer, and the tests set it explicitly:
  - T118 lease of a claimed delivery: **5 minutes** (Q-2);
  - T136 cleanup: **daily at 12:00 Vietnam time**; T135 batch: **300 notices** (Q-3);
  - daily sending limit: **100 emails** (Q-5); a limit refusal **counts as a failed attempt** (Q-7, option A; T118, T125);
  - no email address or an Inactive account: **`SUPPRESSED`**, no attempt, no queue entry (Q-8; T118);
  - a `FAILED` entry is deleted with its notice at 12 months (Q-9; T135);
  - a staff retry makes **one attempt**, with no further automatic attempts if it fails (Q-10; T125, T126);
  - the reminder texts **may name the due date**, still no amount (Q-11; T114, T115).
- **Transport.** Personal Gmail SMTP through the existing `DMS_MAIL_*` settings (Q-4). No value goes into the repository.
- **Review of T104.** A reviews the `platform.mail` PR (Q-6), in place of the lead for that PR.
- **US-004 (⏳C).** C announced (c) and (d) of `PostedBalanceQuery` v1 for 2026-12-20 (Q-12). T130 to T132 still wait for them on `main`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an unfinished task).
- Paths are repository-relative. The task lines shorten them:
  - `main/…/` is `backend/src/main/java/vn/edu/hust/dmhust/`;
  - `test/…/` is `backend/src/test/java/vn/edu/hust/dmhust/`;
  - `changelog/…` is `backend/src/main/resources/db/changelog/…`;
  - `notification/` is `main/…/modules/notification/`.
- Wave 1 (PR #60) is the base: the `notification` module, `platform.scheduling` (#58) and the six operations already exist.

---

## Phase 1: Setup and entry gate

- [x] T101 Create branch `feat/s2-f17-wave2` from `main` once PR #60 is merged; otherwise from `feat/s2-f17-wave1`. Check with `git branch --show-current` before every commit. Stage named paths only.
- [x] T102 [P] Before any new endpoint exists, extend the HTTP conformance checks (lesson of PR #60):
  - add `"/api/me/notification-preference"` and `"/api/notice-failures"` to the exclusion lists of `test/…/modules/identity/infrastructure/web/ContractConformanceIT.java` (`OTHER_FEATURE_PREFIXES`) and `test/…/modules/student/infrastructure/web/StudentContractConformanceIT.java` (`HOUSING_PREFIXES`);
  - add the four operations of http-api §1 and §4 to `IMPLEMENTED_OPERATIONS` of `test/…/platform/web/OpenApiContentIT.java` in the task that adds each endpoint (T117, T128).

  Done for the two exclusion lists (branch `feat/s2-f17-wave2-foundation`); the `OpenApiContentIT` part stays with T117 and T128.
- [x] T103 Ask the architect for the G6 verdict of group N2: the tables of data model §1.3 and §1.4, the indexes of data model §6, and the drop-and-add of `ck_notice_kind` adding `REMINDER_BEFORE_DUE` and `REMINDER_FIRST_OVERDUE`. Send the question sheet [wave2-questions.md](wave2-questions.md) §1. Record the answer verbatim in the next free numbered record under `backend/docs/reviews/sprint2/` (check every remote branch first), then add the verdict row to `backend/docs/reviews/sprint2/04-design-gate.md`. **Stop the schema tasks until it is PASS.**

---

## Phase 2: Foundational (blocks every wave 2 story)

**Purpose:** the mail port, the N2 schema, and the delivery rows created with each notice.

**⚠️ No user story task may start before this phase is complete.**

- [x] T104 **Platform PR `feat/platform-mail`** (record 13 L-7 and L-8: its own PR, reviewed by the lead).
  - Create `main/…/platform/mail/MailPort.java`, an interface with `void send(OutgoingMail mail)`, and the record `main/…/platform/mail/OutgoingMail.java` with `String to`, `String subject`, `String body`.
  - Create `main/…/platform/mail/MailDeliveryException.java`, a `RuntimeException` that carries a short class of failure (for example `CONNECT`, `REJECTED`, `TIMEOUT`) and never the address.
  - Create `main/…/platform/mail/SmtpMailPort.java`, implementing `MailPort` with Spring's `JavaMailSender`, configured from the existing `DMS_MAIL_*` settings (host, port, username, password, and `DMS_MAIL_FROM` as the sender), as `SmtpCredentialMail` is today.
  - Move `modules/identity/infrastructure/mail/SmtpCredentialMail.java` onto `MailPort`: it builds the subject and body and calls `send`.
  - The platform imports no module.
- [x] T105 [P] Write `test/…/platform/mail/SmtpMailPortTest.java` with a mocked `JavaMailSender`:
  - a message has the configured sender, the recipient, the subject and a UTF-8 body;
  - a `MailException` becomes a `MailDeliveryException` whose message contains no address.

  No test mail server is added; that would be a new dependency needing a CVE review (OPEN-02).
- [x] T106 [P] Create the test-scope `test/…/modules/notification/support/RecordingMailPort.java`, a `@Primary` bean in `NotificationTestConfig`:
  - it records every `OutgoingMail`;
  - `failNext(int n)` makes the next `n` sends throw `MailDeliveryException(Failure.CONNECT)`;
  - `reset()` clears it.
- [x] T107 [P] Add to `notification/domain/`, pure Java:
  - `DeliveryStatus` enum (`PENDING`, `SENT`, `SUPPRESSED`, `FAILED`);
  - `DeliveryChannel` enum (`EMAIL`);
  - `RetrySchedule`, with `static Optional<Duration> after(int failedAttempts)`: the next attempt comes 5 minutes after the first failure and 30 minutes after the second; after the third there is none (proposal P-04).
- [x] T108 [P] Write `test/…/modules/notification/domain/RetryScheduleTest.java`, tagged `@Tag("AC-S2-F17-005-01")`: `after(1)` is 5 minutes, `after(2)` is 30 minutes, `after(3)` is empty.
- [x] T109 [P] Add `REMINDER_BEFORE_DUE` and `REMINDER_FIRST_OVERDUE` to `notification/domain/NoticeKind.java`, each with source `NoticeSource.REMINDER`.
- [x] T110 After T103 is PASS, write the group N2 changesets in `changelog/notification/`. Each changeset holds one change, has a rollback, and has author `dms-notification`. Continue the numbering after wave 1's `006` and `T024`'s pair (`007`, `008`, already on `main`), so group N2 starts at `009`.
  - `009-notice-delivery.xml`: table `notice_delivery` with:
    - `id` uuid PK;
    - `notice_id` uuid NOT NULL FK `notice(id)` ON DELETE CASCADE;
    - `channel` varchar(10) NOT NULL, CHECK in (`EMAIL`);
    - `status` varchar(12) NOT NULL, CHECK in (`PENDING`, `SENT`, `SUPPRESSED`, `FAILED`);
    - `attempts` smallint NOT NULL;
    - `next_attempt_at` timestamptz NULL;
    - `last_error_class` varchar(40) NULL, "a class name only, never a message with an address";
    - `sent_at` timestamptz NULL;
    - `updated_at` timestamptz NOT NULL;
    - `version` bigint NOT NULL;
  - `010-notice-delivery-unique.xml`: `UNIQUE (notice_id, channel)`;
  - `011-notice-delivery-pending-index.xml`: partial `(next_attempt_at) WHERE status = 'PENDING'`;
  - `012-notice-delivery-failed-index.xml`: partial `(status, notice_id) WHERE status = 'FAILED'`;
  - `013-business-email-preference.xml`: table `business_email_preference` with `account_id` uuid PK, **no foreign key** (identity's table); `emails_enabled` boolean NOT NULL; `updated_at` timestamptz NOT NULL; `version` bigint NOT NULL.
- [x] T111 After T103 is PASS, write the drop-and-add pair for the `notice.kind` CHECK, as two changesets in `changelog/notification/`:
  - `014-notice-kind-check-drop.xml`: drop `ck_notice_kind`;
  - `015-notice-kind-check-reminders.xml`: add `ck_notice_kind` with the seven kinds of wave 1, C's five kinds of T024, and the two reminder kinds.

  The domain enum `NoticeKind` and the CHECK must list the same values; `NoticeDeliveryRowsIT` asserts it against `pg_constraint` (a database test, since `NoticeContentTest` has no database), and `NoticeContentTest` asserts the reminder kinds' source.
- [x] T112 Extend `notification/domain/repository/write/NoticeWriteRepository.java` and its adapter (`NamedParameterJdbcOperations`; no `insert*`, `add*` or `set*` method names, which SpotBugs reads as mutators):
  - `int createDeliveries(List<UUID> noticeIds, Instant now)`: for each new notice, one `EMAIL` row, `SUPPRESSED` when `business_email_preference.emails_enabled` is false for the recipient, else `PENDING` with `attempts = 0` and `next_attempt_at = now`, using `ON CONFLICT (notice_id, channel) DO NOTHING`;
  - `ManageNoticeHandler.poll` calls it in the same transaction, for the notices it created.

  `createIfAbsent` returns the ids it inserted, through `RETURNING id`. `test/…/modules/notification/application/notice/NoticeDeliveryRowsIT.java` proves the rows: `PENDING` by default, `SUPPRESSED` after an opt-out, none for an event read again, and deleted with their notice.

**Checkpoint:** `./mvnw test -Dtest=RetryScheduleTest,NoticeContentTest,ArchitectureRulesTest,NotificationModuleBoundaryTest` passes, and wave 1's integration tests still pass with delivery rows created.

---

## Phase 3: User Story 3, email by default with an opt-out (W2-A)

**Goal:** each notice is emailed while the preference allows it; an opt-out stops emails and keeps every in-app notice.

**Independent test:** [quickstart.md](quickstart.md) scenarios 18 and 22.

### Tests (write first; they must fail)

- [x] T113 [P] [US3] Write `test/…/modules/notification/api/NoticeEmailIT.java` (extends `NotificationIT`, uses `RecordingMailPort` and the feed doubles):
  - `@Tag("AC-S2-F17-003-01")`: with no preference row, a notice gives one email to the account's address after one delivery run, with the limited text; the delivery row is `SENT`;
  - `@Tag("AC-S2-F17-003-02")`:
    1. after `PUT /api/me/notification-preference {"businessEmails":false}`, the next notice gives no email, its delivery is `SUPPRESSED`, and the in-app notice is listed;
    2. after opting back in, only later notices are emailed (P-05);
  - `@Tag("AC-S2-F17-003-03")`: a student reads and changes only their own preference; a staff caller gets 403;
  - `@Tag("AC-S2-F17-005-05")`: a suppressed delivery is never attempted and never appears in a failure queue; an Inactive account or an account without an address is `SUPPRESSED` with no attempt (record 19 Q-8).

  Done: `NoticeEmailIT` also emails a reminder notice written as US-004 will write it; `test/…/modules/notification/application/delivery/DeliveryDailyLimitIT.java` proves the 5-minute lease and the daily limit (record 19 Q-2, Q-5, Q-7).
- [x] T114 [P] [US3] Write `test/…/modules/notification/infrastructure/mail/NoticeEmailTemplatesTest.java`, tagged `@Tag("AC-S2-F17-001-05")`. Every kind has a Vietnamese subject and body naming the action, the reference and the next step ("Mở DMS để xem chi tiết"). No template contains an amount, a reason or a placeholder for one.

### Implementation

- [x] T115 [P] [US3] Create `notification/infrastructure/mail/NoticeEmailTemplates.java`, a map from `NoticeKind` to subject and body, with the record reference as the only variable. The two reminder kinds may also name the due date (record 19 Q-11). It implements the application port `notification/application/delivery/port/NoticeEmailText.java`, since application code may not use infrastructure.
- [x] T116 [US3] Create `notification/application/preference/ManagePreferenceHandler.java` and `ReadPreferenceHandler.java`, with `PreferenceWriteRepository` in `notification/domain/repository/write/`, `PreferenceReadRepository` in `notification/application/port/read/`, and their adapters. The caller is `StudentCaller.require()`. A missing row means enabled. The upsert updates `version` and `updated_at`.
- [x] T117 [US3] Create `notification/api/NotificationPreferenceController.java` with `GET` and `PUT /api/me/notification-preference`. The body is `{"businessEmails": boolean}`; a missing or non-boolean value gives `400 VALIDATION_FAILED`. Add both operations to `OpenApiContentIT`, each with an `@Operation` summary.
- [x] T118 [US3] Create `notification/application/delivery/ManageDeliveryHandler.java`, method `int deliverDue(int limit)`:
  1. in a short transaction, claim up to `limit` `PENDING` rows with `next_attempt_at <= now`, `FOR UPDATE SKIP LOCKED`, and lease them by setting `next_attempt_at = now + 5 minutes` (record 19 Q-2);
  2. outside any transaction, for each row, read the address with `AccountDirectory.emailsOf` and the status with `AccountStatusQuery.findAll`;
     - an Inactive account, an unknown account or one without an address becomes `SUPPRESSED`, with no attempt (P-02; record 19 Q-8);
     - once `dms.notification.delivery.daily-limit` (100, record 19 Q-5) deliveries were sent on the current Vietnam date, the send is refused as a failed attempt of class `DAILY_LIMIT` (Q-7);
     - otherwise send through `MailPort`;
  3. record each result in its own short transaction: `SENT` with `sent_at`, or a failure per T125.

  Add `// TRACE: US-S2-F17-003 AC-S2-F17-003-01` and `AC-S2-F17-005-01`.
- [x] T119 [US3] Create `notification/application/delivery/DeliveryJobs.java`: `@Scheduled(fixedDelay = 60_000)` through `SingleRunJobs.runOnce("notification.deliver", …)`. Disable it under the property `dms.notification.polling.enabled=false`, as `NoticeFeedJobs` is; tests call `deliverDue` directly.
- [x] T120 [US3] Run T113 to T114 until they pass.

---

## Phase 4: User Story 5, three attempts and the failure queues (W2-B)

**Goal:** a failing delivery is tried three times, then queued for its owning team, which can retry the same delivery.

**Independent test:** [quickstart.md](quickstart.md) scenarios 20 and 21.

### Tests (write first)

- [x] T121 [P] [US5] Write `test/…/modules/notification/application/delivery/DeliveryRetryIT.java`, using `support/MutableClock` and `RecordingMailPort.failNext`:
  - `@Tag("AC-S2-F17-005-01")`: a failing delivery is attempted at 0, then again only after 5 minutes, then only after 30 more minutes; a success at the second attempt ends it as `SENT`;
  - `@Tag("AC-S2-F17-005-02")`: after the third failure the row is `FAILED`, and it appears once in the FINANCE queue for an invoice notice and once in the ACCOMMODATION queue for an allocation notice;
  - `@Tag("AC-S2-F17-005-04")`: two staff retries started together through `support/Race.run` send at most one email; success removes the entry from the queue; no new notice is created.
- [x] T122 [P] [US5] Write `test/…/modules/notification/api/NoticeFailureApiIT.java`, tagged `@Tag("AC-S2-F17-005-03")`:
  - Finance Staff list and retry only FINANCE entries;
  - Accommodation Staff see an ACCOMMODATION entry only when `FakeAccommodationAuditScope.recordInScope` accepts it, and an out-of-scope id gives 404;
  - no response contains an email address.

  AC 005-03 stays `blocked` until OPEN-11; its APPLICATION half is NOT RUN.

### Implementation

- [x] T123 [US5] Extend `FakeAccommodationAuditScope` in `test/…/modules/notification/support/NotificationTestConfig.java` with a settable `recordInScope` set.
- [x] T124 [US5] Create `notification/application/port/read/DeliveryReadRepository.java`, with `FailureRow (deliveryId, noticeKind, recordType, recordRef, source, attempts, lastErrorClass, failedAt)`, and its adapter: `failures(OwningTeam team, int page, int size)` and `failure(UUID deliveryId)`.
- [x] T125 [US5] Add the failure path to `ManageDeliveryHandler`:
  - a failure increments `attempts` and records `last_error_class` (the `MailDeliveryException` class only);
  - while `RetrySchedule.after(attempts)` is present, it sets `next_attempt_at`;
  - otherwise it sets `status = FAILED`.

  Written with T118 (`ManageDeliveryHandler#record`, `DeliveryWriteRepository#markFailed`), since a failed send must be recorded somehow; T121 still has to prove the spacing and the `FAILED` transition.
- [x] T126 [US5] Add `retry(UUID deliveryId)` to `ManageDeliveryHandler`:
  - lock the row `FOR UPDATE`; only `FAILED` becomes `PENDING` with `next_attempt_at = now`, and any other status is left as it is and answered with its current status;
  - the delivery job then sends it, and its result follows T125, with one more attempt allowed.

  Authorization by team:
  - **FINANCE** needs `FINANCE_NOTICE_FAILURE_MANAGE`;
  - **ACCOMMODATION** needs `ACCOMMODATION_NOTICE_FAILURE_MANAGE` plus `AccommodationAuditScope.recordInScope` of the notice's source domain (P-06). No scope bean means not in scope. An out-of-scope id answers 404.
- [x] T127 [US5] Create `notification/application/delivery/ReadDeliveryHandler.java` for the queue list, applying the same authorization and scope rules.
- [x] T128 [US5] Create `notification/api/NoticeFailureController.java` with `GET /api/notice-failures?team&page&size` and `POST /api/notice-failures/{deliveryId}/retry` (http-api §4). Add both to `OpenApiContentIT`, each with a summary. Run T121 and T122 until they pass.


**As built (W2-B).** The retry and the queue list live in `notification/application/failure/` as `ManageNoticeFailureHandler#retry` and `ReadNoticeFailureHandler#failures`, named after the resource `NoticeFailureController` serves; `NoticeFailureAccess` holds the authorization and scope rules both apply. `DeliveryReadRepository` has `failures(team, offset, limit)`, `countFailures(team)` and `find(deliveryId)` (any status, so a retry of an entry no longer `FAILED` answers its current status). `DeliveryWriteRepository#requeueIfFailed` takes the row lock. An ACCOMMODATION listing filters by the scope check before paging, so its totals count only the caller's entries.

---

## Phase 5: User Story 4, payment reminders (W2-C) ⏳C

**Goal:** a reminder three days before the due date and on the first overdue day, by Vietnam calendar date, once per invoice and occurrence, only for a positive posted balance.

**Independent test:** [quickstart.md](quickstart.md) scenario 19.

- [x] T129 [P] [US4] Write `test/…/modules/notification/domain/ReminderOccurrenceTest.java`, tagged `@Tag("AC-S2-F17-004-01")` and `@Tag("AC-S2-F17-004-02")`, with `notification/domain/ReminderOccurrence.java` as pure Java:
  - for the Vietnam date D, the due dates that call for a reminder are D + 3 days and D − 1 day;
  - the test covers month and year ends;
  - 23:30 and 00:30 Vietnam time fall on the right dates, from UTC instants.
- [x] T130 [P] [US4] ⏳C Extend `test/…/modules/notification/support/FakePostedBalanceQuery.java` (wave 1 T025) with the reminder facts of (c) and (d): due date, posted balance, Pending claims, and completeness.
- [x] T131 [P] [US4] ⏳C Write `test/…/modules/notification/application/reminder/ReminderIT.java`:
  - `@Tag("AC-S2-F17-004-01")` and `@Tag("AC-S2-F17-004-02")`: invoices due in 2, 3 and 4 days and 1 and 2 days ago get reminders only at 3 days and 1 day ago;
  - `@Tag("AC-S2-F17-004-03")`: a zero balance or a credit gets none; a Pending claim with a positive posted balance gets one; an incomplete fact gets none at 08:00 and one at 09:00 once it is complete, and never on a later day (P-03);
  - `@Tag("AC-S2-F17-004-04")`: two runs, and two concurrent runs through `Race.run`, give one notice per occurrence.
- [x] T132 [US4] ⏳C Create `notification/application/reminder/ManageReminderHandler.java`, method `int remind(LocalDate vietnamDate)`:
  - ask C's port for the invoices of both occurrences;
  - skip incomplete facts;
  - create `REMINDER` notices with event id `<invoiceId>:BEFORE_DUE` or `<invoiceId>:FIRST_OVERDUE`, record type `INVOICE`, owning team `FINANCE`, through `createIfAbsent` and `createDeliveries`.
- [x] T133 [US4] Create `notification/application/reminder/ReminderJobs.java`: `@Scheduled(cron = "0 0 8-23 * * *", zone = "Asia/Ho_Chi_Minh")` through `SingleRunJobs`, calling `remind` with today's Vietnam date from the injected `Clock`. Disabled by the same test property. Run T129 and T131 until they pass.


**As built (W2-C).** C's (c) and (d) are on `main` as `PostedBalanceQuery#dueOn` and `#firstOverdueOn`. Both return the invoices due on the date with a positive posted balance, and also the incomplete ones. `ManageReminderHandler#remind` asks `dueOn(today + 3)` and `firstOverdueOn(today)`, so C applies the 2.06 due-date boundary. It skips incomplete rows, which the next hourly run of the same day checks again (P-03).

A Pending payment claim is not a posting in C's ledger, so the double models it as no receipt. `FakePostedBalanceQuery` reads (c) and (d) the way C's adapter does, and gains `markComplete`.

`ReminderJobs` stays off unless `dms.notification.reminders.enabled=true` (default false). C's `finance/` changesets are not yet in the production master changelog, the same reason the finance feed and the debt report are off. The run of `ReminderIT` against C's real adapter is NOT RUN.

---

## Phase 6: User Story 9, notice cleanup at 12 months (W2-D)

**Goal:** notices are deleted 12 months after creation; nothing else is.

**Independent test:** [quickstart.md](quickstart.md) scenario 23.

- [x] T134 [P] [US9] Write `test/…/modules/notification/application/notice/NoticeCleanupIT.java`, using `MutableClock`:
  - `@Tag("AC-S2-F17-009-01")`: notices created 12 months minus one day and plus one day before the Vietnam date of the run; only the older is deleted, with its delivery rows;
  - `@Tag("AC-S2-F17-009-02")`: the audit rows, the feed positions and the producer doubles' data are unchanged, compared by count before and after.
- [x] T135 [US9] Add `int purgeCreatedBefore(Instant cutoff, int batch)` to `NoticeWriteRepository` and its adapter: `DELETE … WHERE id IN (SELECT id FROM notice WHERE created_at < :cutoff ORDER BY created_at LIMIT :batch)`. (Named `purge…`, not `remove…`: SpotBugs reads `remove*` as a mutator.) Add `cleanupBatch(LocalDate, int batch)` and `cleanup(LocalDate, int batch)` to `ManageNoticeHandler`: the cutoff is the start of the Vietnam day 12 calendar months before the given Vietnam date; `cleanup` deletes batch after batch, each in its own transaction, until a batch is short. Add `// TRACE: US-S2-F17-009 AC-S2-F17-009-01`. The `FAILED` deliveries go with their notice by the cascade (record 19 Q-9).
- [x] T136 [US9] Create `notification/application/notice/NoticeCleanupJobs.java`: `@Scheduled(cron = "${dms.notification.cleanup.cron:0 0 12 * * *}", zone = "Asia/Ho_Chi_Minh")` and batches of `${dms.notification.cleanup.batch:300}` (record 19 Q-3: daily at 12:00, batches of 300). Each batch runs under `SingleRunJobs.runOnce("notification.cleanup", …)`, so the advisory lock is held one batch at a time; disabled by the test property. `NoticeCleanupIT` (T134) calls the handler directly with the date; `NoticeCleanupJobsTest` checks the Vietnam date and the batch loop.

---

## Phase 7: Authorization and polish

- [x] T137 [US10] Extend `test/…/modules/notification/api/NotificationAuthorizationIT.java` (wave 1) with:
  - the preference endpoints, Student only;
  - `GET /api/notice-failures?team=FINANCE`, Finance Staff only;
  - `GET /api/notice-failures?team=ACCOMMODATION`, Accommodation Staff only.

  Every other role gets 403, anonymous 401. Tag `@Tag("AC-S2-F17-010-01")`.
- [x] T138 [P] Run `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='*ConformanceIT,OpenApiContentIT,MigrationIT,SchemaValidationIT'` (Docker running) before every push, and the architecture rules with `./mvnw test -Dtest=ArchitectureRulesTest,NotificationModuleBoundaryTest,ResourceNamingRulesTest,ModuleLayersTest`.
- [x] T139 Run `./mvnw spotless:apply` and `./mvnw verify` from `backend/`. Fix every failure and SpotBugs finding without exclusions. Then check that the changeset diff holds only group N2:

  ```
  git diff --name-only origin/main...HEAD -- backend/src/main/resources/db/changelog
  ```

  must list only `notification/009` to `015`. If the local run cannot finish, read the CI JUnit artifact.
- [x] T140 Traceability, in the same PR as the code: register US-S2-F17-003, 004, 005 and 009 with their ACs once the source records 11 to 13 are locked (wave 1 T047). An agent never runs `trace.py lock`. Mark an AC `implemented` only after a real CI run records its tests as passed.
- [x] T141 In the PR description:
  - list `feat/platform-mail` (T104) for the lead's review;
  - state that real email needs OPEN-02's SMTP details, and that tests use `RecordingMailPort`;
  - say which tasks wait for C (⏳C);
  - say that AC 005-03 stays `blocked` on OPEN-11.


**Wave 2 closed (2026-12-23).** Wave 2 shipped as one PR per slice:
- `platform.mail`, #137;
- W2-D cleanup, #149;
- W2-A email, #150;
- W2-B failure queues, #152;
- W2-C reminders, #153;
- a Tomcat CVE patch, #151, that unblocked the image scan.

Each PR had a green CI run, including the full `verify`, and a clean Codex review on the merged head. No changeset was added after group N2.

The ACs move as follows:
- **`implemented`:** 005-01, 005-02, 005-04, 009-01, 009-02 and 010-01. 003-01 to 003-03 and 005-05 were already `implemented` with W2-A.
- **`in_progress`:**
  - 004-01 to 004-04 wait for the run against C's real adapter, and `ReminderJobs` is off until C's `finance/` changesets are in the production master changelog;
  - 001-05's in-app half is rendered by the frontend.
- **`blocked`:** 005-03 and 008-04 on OPEN-11.

---

## Dependencies & Execution Order

### Phase dependencies

- **Phase 1:**
  - T101 first.
  - T102 and T103 run in parallel. **T103's PASS gates T110 and T111.**
- **Phase 2:**
  - T104 → T105; T104 merges as its own PR before T118 uses `MailPort`.
  - T106 to T109 can run in parallel now.
  - T110 and T111 come after T103; then T112.
- **Phase 3 (US3):** after Phase 2. T113 to T115 run in parallel; then T116 → T117 and T118 → T119 → T120.
- **Phase 4 (US5):** after US3's delivery path (T118).
- **Phase 5 (US4):** T129 and T133 can be done now; T130 to T132 wait for C.
- **Phase 6 (US9):** after T110 (cascade on deliveries); independent of US3 to US5.
- **Phase 7:** after the phases it covers.

### User story dependencies

| Story | Needs |
| --- | --- |
| US3 (W2-A) | Phase 2 |
| US5 (W2-B) | US3's delivery job |
| US4 (W2-C) | Phase 2 and C's port |
| US9 (W2-D) | Phase 2 only |

### Parallel opportunities

- T102, T103 (Phase 1).
- T106, T107, T108, T109 (Phase 2), now, before G6 N2.
- T113, T114, T115 (US3).
- T121, T122 (US5).
- T129, T133 (US4), now.
- T134 (US9) beside US3 to US5.

## Parallel example: before G6 N2 arrives

```text
T106 RecordingMailPort
T107 DeliveryStatus, DeliveryChannel, RetrySchedule
T108 RetryScheduleTest
T109 NoticeKind reminder kinds
T114 + T115 email templates and their test
T129 ReminderOccurrence and its test
```

## Implementation Strategy

### First increment: US9 and US3

1. Phase 1, with the G6 N2 sheet sent at once (T103).
2. The pure tasks of the parallel example, while waiting for G6 N2.
3. Phase 2 once G6 N2 is PASS and the `platform.mail` PR (T104) is reviewed by the lead.
4. **US9 (cleanup):** the smallest slice, with no external dependency.
5. **US3 (email and preference)**, then **US5 (retries and queues)** on its delivery job.
6. **Stop and validate:** quickstart scenarios 18, 20 to 23.

### Then

- **US4 (reminders)** when C's reminder facts arrive.
- Real email in an environment once OPEN-02 names the SMTP provider, sender and secret holder.

## Notes

- 41 tasks (T101 to T141). Each names its file and quotes the data model's constraints.
- No production fake: `RecordingMailPort` and every producer double live in `test/`.
- No new library: the SMTP adapter is unit-tested with a mocked `JavaMailSender` (T105).
- Test data is synthetic, and email addresses use `@example.test`.
