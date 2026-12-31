# Tasks: S2-F17, wave 1 (notices, debt report and CSV, audit history)

**Input:**
- [plan.md](plan.md), slices W1-A, W1-B and W1-C;
- [spec.md](spec.md) revision 4;
- [research.md](research.md) R-01 to R-08, R-13 to R-15;
- [data-model.md](data-model.md) §1.1, §1.2, §2, §5 and §6, groups N1 and P1;
- [contracts/http-api.md](contracts/http-api.md) §1 to §3 and §5;
- [contracts/producer-contracts.md](contracts/producer-contracts.md);
- [quickstart.md](quickstart.md) "Wave 1".

**Scope:** wave 1 only ([DEC17] L-4). The ACs are those of the user stories below; wave 2 (US-003, 004, 005, 009) has its own file, [tasks-wave2.md](tasks-wave2.md), with IDs T101 to T141 so that they never clash with T001 to T049 here.

| Label | User story | Spec priority |
| --- | --- | --- |
| `[US1]` | US-S2-F17-001 | P1 |
| `[US2]` | US-S2-F17-002 | P1 |
| `[US6]` | US-S2-F17-006 | P1 |
| `[US7]` | US-S2-F17-007 | P1 |
| `[US8]` | US-S2-F17-008 | P2 |
| `[US10]` | US-S2-F17-010 | P1 |

The labels keep the spec's numbers so that tasks map one-to-one to AC IDs.

**Gates:** G2 PASS for wave 1; G6 PASS for groups N1 and P1 (`backend/docs/reviews/sprint2/13-approval-record-s2-f17.md` AR-2 to AR-4). Every changeset of this file belongs to N1 or P1; any other schema change needs a new G6.

**Tests are required.** Constitution §VII and §VIII require executable tests per AC, and §V requires a real concurrent PostgreSQL test. Test tasks come before implementation, and each must fail first.

**External dependencies:**

| Need | Owner | Blocks | Until delivered |
| --- | --- | --- | --- |
| C's `finance.contract` with `FinancialOutcomeFeed` v1 and `PostedBalanceQuery` v1, extended with (b) | C (announced for 2026-12-07, record 11 X-3) | The finance part of US1; all of US6 and US7 | Do not create `finance.contract` yourself. Those tasks wait, marked ⏳C |
| B's and D's feed and scope implementations | B, D | Their cross-owner proofs | 2.08's own tests use test-scope doubles of the interfaces 2.08 declares; cross-owner checks are reported NOT RUN |
| 2.04's scope rule (OPEN-11) | B | AC 008-04 stays `blocked` | Implement the generic scope filter; prove it with D's double only |
| Event-type lists of B, C, D (record 11 X-5) | B, C, D | The gap marking of AC 008-06 | Delegated to A (record 22 X-6); derived in `contracts/audit-event-catalog.md`; T043 done |

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an unfinished task).
- Paths are repository-relative. Production code lives under `backend/src/main/java/vn/edu/hust/dmhust/`, tests under `backend/src/test/java/vn/edu/hust/dmhust/`, changesets under `backend/src/main/resources/db/changelog/`. The task lines shorten these to `main/…/`, `test/…/` and `changelog/…`.
- `notification/` means `main/…/modules/notification/`.

---

## Phase 1: Setup

- [x] T001 Create branch `feat/s2-f17-wave1` from `main` after PR #57 (`docs/s2-f17-spec`) is merged; otherwise from `docs/s2-f17-spec`. Check with `git branch --show-current` before every commit. Stage named paths only.
- [x] T002 Create the module skeleton with a `package-info.java` in each of `notification/`, `notification/api/`, `notification/contract/`, `notification/application/`, `notification/domain/` and `notification/infrastructure/`. The javadoc of `notification/package-info.java` reads: "WBS 2.08 (S2-F17): reads outcomes recorded by 2.04 to 2.07 and never changes them."
- [x] T003 [P] Add the boundary rule (done as its own class `test/…/architecture/NotificationModuleBoundaryTest.java`, the pattern of `StudentModuleBoundaryTest`) to `test/…/architecture/ArchitectureRulesTest.java`: classes in `..modules.notification..` depend only on `..modules.notification..`, `..modules.finance.contract..`, `..modules.identity.contract..`, `..platform..` and the JDK and Spring packages already allowed for other modules. Add a second rule: no class outside `notification` depends on `..modules.notification..` except on `..modules.notification.contract..`.
- [x] T004 [P] Add `<includeAll path="notification/" relativeToChangelogFile="true" errorIfMissingOrEmpty="true"/>` as the **last** `includeAll` of `changelog/db.changelog-master.xml`, after every producer folder (data model §6). Document the folder in `changelog/README.md`.

---

## Phase 2: Foundational (blocks every user story)

**Purpose:** the operations, the scheduler and the contract interfaces that every story uses.

**⚠️ No user story task may start before this phase is complete.**

- [x] T005 Add the five operations of record 11 L-1 to `main/…/modules/identity/contract/Operation.java`: `FINANCE_DEBT_REPORT_READ`, `FINANCE_DEBT_REPORT_EXPORT`, `FINANCE_NOTICE_FAILURE_MANAGE`, `ACCOMMODATION_AUDIT_READ`, `ACCOMMODATION_NOTICE_FAILURE_MANAGE`. Also add `FINANCE_AUDIT_READ` if the lead's catalog branch `chore/s2-lead-deliveries` is not merged by then, and rebase onto it once it is.
  - Grant them in `main/…/modules/identity/application/authorization/OperationPermissions.java`: the three `FINANCE_*` to Finance Staff, the two `ACCOMMODATION_*` to Accommodation Staff.
  - The two `*_NOTICE_FAILURE_MANAGE` operations are used only in wave 2; declaring them now keeps one catalog change.
- [x] T006 [P] Extend `test/…/modules/identity/application/authorization/OperationPermissionsTest.java`: each new operation is granted to exactly its role, and System Administrator receives none of them (AC-S1-F02-005-03 stays true).
- [x] T007 **Platform PR `feat/platform-scheduling`** (record 13 L-8: its own PR, the lead reviews it before `notification` uses it). Create `main/…/platform/scheduling/SingleRunJobs.java`, a `@Component`:
  - `boolean runOnce(String jobKey, Runnable job)` opens a transaction, calls `SELECT pg_try_advisory_xact_lock(hashtext(:jobKey))`, runs `job` only when the lock is taken, and returns whether it ran (research R-08);
  - enable scheduling once in `main/…/platform/scheduling/SchedulingConfig.java` (`@EnableScheduling`). Jobs use `fixedDelay`, never `fixedRate`;
  - the platform imports no module.
- [x] T008 [P] Write `test/…/platform/scheduling/SingleRunJobsIT.java` (extends `support/PostgresIT`): two threads call `runOnce` with the same key while the first job blocks on a latch, and only one job runs; with different keys both run. Release the latch within 2 s (see `support/LockWaits`).
- [x] T009 [P] Create the contract types in `notification/contract/`, exactly as [contracts/producer-contracts.md](contracts/producer-contracts.md) §2:
  - `OutcomeEvent` (record: `long position`, `String eventId`, `String kind`, `UUID studentAccountId`, `String recordType`, `String recordRef`, `Instant recordedAt`, `Optional<String> correctsEventId`);
  - `OutcomePage` (record: `List<OutcomeEvent> events`, `long highestPosition`);
  - `ApplicationOutcomeFeed` and `AccommodationOutcomeFeed`, each with `OutcomePage readAfter(long position, int limit)`;
  - `AccommodationAuditScope`, with `String domain()`, `Set<UUID> inScope(UUID staffAccountId, Collection<UUID> auditEventIds)` and `boolean recordInScope(UUID staffAccountId, String recordType, String recordRef)`.

  Copy the contract's rules into the javadoc: snapshot read, no lock, ascending positions, written in the producer's transaction.
- [x] T010 [P] Create test-scope doubles in `test/…/modules/notification/support/`. They are `@TestConfiguration` beans, never in `main/`:
  - `FakeApplicationOutcomeFeed` and `FakeAccommodationOutcomeFeed`: an in-memory, append-only list with gapless positions, `publish(kind, student, recordType, recordRef)` and `publishCorrection(...)`;
  - `FakeAccommodationAuditScope`: domain and allowed ids set by the test.

**Checkpoint:** `./mvnw test -Dtest=ArchitectureRulesTest,OperationPermissionsTest` passes, and `SingleRunJobsIT` passes.

---

## Phase 3: User Story 1, one notice per recorded outcome (P1) 🎯 MVP

**Goal:** every outcome of B's and D's feeds becomes exactly one notice for the record's owner (W1-A). C's outcomes join when `finance.contract` arrives (T024).

**Independent test:** [quickstart.md](quickstart.md) scenarios 1 to 6.

### Tests for User Story 1 (write first; they must fail)

- [x] T011 [P] [US1] Write `test/…/modules/notification/application/notice/NoticeCreationIT.java` (extends `PostgresIT`, uses the doubles of T010). Each method is tagged with its AC:
  - (a) `@Tag("AC-S2-F17-001-01")`: one outcome of each B and D kind (`APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_DECIDED`, `ROOM_ALLOCATED`, `ROOM_TRANSFERRED`, `ASSIGNMENT_CANCELLED`, `CANCELLATION_REQUEST_DECIDED`) gives one notice for its student and none for another student. A kind outside the list gives none;
  - (b) `@Tag("AC-S2-F17-001-03")`: the notice keeps the event's `recordedAt` as `outcome_recorded_at`, and the double's data is unchanged after polling;
  - (c) `@Tag("AC-S2-F17-001-04")`: a correction event gives a second notice with `corrects_event_id` set, and the first stays.
- [x] T012 [P] [US1] Write `test/…/modules/notification/application/notice/NoticeConcurrencyIT.java`:
  - (a) `@Tag("AC-S2-F17-001-02")`: the same event polled three times, and two pollers started together through `support/Race.run`, 20 repetitions, give one notice;
  - (b) `@Tag("AC-S2-F17-001-06")`: 50 events published while no poll runs, then a poll interrupted after its first batch (limit 20) and run again twice, give 50 notices in position order, none twice. Assert no `40P01`.
- [x] T013 [P] [US1] Write `test/…/modules/notification/domain/NoticeContentTest.java` with `@Tag("AC-S2-F17-001-05")`: a notice built from an event holds only `kind`, `recordType`, `recordRef` and times. The `Notice` domain type has no field for an amount, a reason or free text (checked by reflection on its record components).

### Implementation for User Story 1

- [x] T014 [US1] Write the group N1 changesets in `changelog/notification/` (G6 N1 PASS), one change each, with rollbacks, author `dms-notification`:
  - `001-notification-feed-position.xml`: table `notification_feed_position` with `source` varchar(20) PK, CHECK in (`APPLICATION`, `RESIDENCY`, `FINANCE`); `last_position` bigint NOT NULL; `updated_at` timestamptz NOT NULL;
  - `002-notice.xml`: table `notice` with:
    - `id` uuid PK;
    - `recipient_account_id` uuid NOT NULL, **no foreign key** (identity's table);
    - `source` varchar(20) NOT NULL, CHECK in (`APPLICATION`, `RESIDENCY`, `FINANCE`, `REMINDER`);
    - `source_event_id` varchar(100) NOT NULL;
    - `kind` varchar(50) NOT NULL, CHECK in (`APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_DECIDED`, `ROOM_ALLOCATED`, `ROOM_TRANSFERRED`, `ASSIGNMENT_CANCELLED`, `CANCELLATION_REQUEST_DECIDED`), as data model §1.2 and the G6 N1 verdict require;
    - `record_type` varchar(40) NOT NULL;
    - `record_ref` varchar(100) NOT NULL;
    - `corrects_event_id` varchar(100) NULL;
    - `owning_team` varchar(20) NOT NULL, CHECK in (`ACCOMMODATION`, `FINANCE`);
    - `outcome_recorded_at`, `created_at` timestamptz NOT NULL;
    - `read_at` timestamptz NULL;
  - `003-notice-unique-event.xml`: `UNIQUE (source, source_event_id, recipient_account_id)`;
  - `004-notice-inbox-index.xml`: `(recipient_account_id, created_at DESC, id)`;
  - `005-notice-unread-index.xml`: partial `(recipient_account_id) WHERE read_at IS NULL`;
  - `006-notice-created-index.xml`: `(created_at)`.

  The `kind` CHECK lists B's and D's kinds only. C's kinds (T024) and wave 2's reminder kinds are added later by a drop-and-add pair of changesets each time (analysis H1: follow the schema the G6 verdict approved).
- [x] T015 [P] [US1] Create the domain types in `notification/domain/`, pure Java with no Spring or JPA:
  - `NoticeSource` enum (`APPLICATION`, `RESIDENCY`, `FINANCE`, `REMINDER`);
  - `OwningTeam` enum (`ACCOMMODATION`, `FINANCE`), with `static OwningTeam of(NoticeSource)`: APPLICATION and RESIDENCY give ACCOMMODATION, FINANCE and REMINDER give FINANCE;
  - `NoticeKind` enum with the seven B and D kinds of T011 (a);
  - record `Notice(UUID id, UUID recipientAccountId, NoticeSource source, String sourceEventId, NoticeKind kind, String recordType, String recordRef, Optional<String> correctsEventId, OwningTeam owningTeam, Instant outcomeRecordedAt, Instant createdAt, Optional<Instant> readAt)`.
- [x] T016 [US1] Create `notification/domain/repository/write/NoticeWriteRepository.java`:
  - `long lockPosition(NoticeSource source)`: inserts the row with 0 when missing, then `SELECT … FOR UPDATE`;
  - `int createIfAbsent(List<Notice> notices)`: `INSERT … ON CONFLICT (source, source_event_id, recipient_account_id) DO NOTHING`, returns the inserted count;
  - `void advancePosition(NoticeSource source, long position, Instant now)`;
  - `boolean markRead(UUID noticeId, UUID recipient, Instant now)`: sets `read_at` only when null and the recipient matches; returns whether a row matched the recipient.

  Implement it in `notification/infrastructure/persistence/adapter/NoticeWriteRepositoryAdapter.java` with `NamedParameterJdbcOperations` (the interface, as `AccountReadRepositoryAdapter` does, so no SpotBugs exclusion is needed).
- [x] T017 [US1] Create `notification/application/notice/ManageNoticeHandler.java` (`@Service`), method `int poll(NoticeSource source)`. In one `TransactionTemplate` transaction:
  1. `lockPosition`;
  2. read the feed after that position with `readAfter(position, 200)`; the feed comes from an `ObjectProvider`, and an absent feed polls nothing;
  3. map the events with a known kind to `Notice` (unknown kinds are skipped and logged at WARN with the event id only);
  4. `createIfAbsent`;
  5. `advancePosition` to the highest position read.

  The transaction takes no lock of another module (constitution 2.4.0 §V). Add `// TRACE: US-S2-F17-001 AC-S2-F17-001-01 AC-S2-F17-001-02 AC-S2-F17-001-06`.
- [x] T018 [US1] Create `notification/application/notice/NoticeFeedJobs.java` (`@Component`): one `@Scheduled(fixedDelay = 30_000)` method per source that calls `SingleRunJobs.runOnce("notification.poll." + source, () -> handler.poll(source))`, looping while a batch was full (P-01). Disable it under the `test` profile with a property `dms.notification.polling.enabled=false`; tests call `poll` directly.
- [x] T019 [US1] Run T011 to T013 until they pass: `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=NoticeCreationIT,NoticeConcurrencyIT` and `./mvnw test -Dtest=NoticeContentTest`.

**Checkpoint:** B's and D's outcomes become notices. The finance part of AC 001-01 waits for T024.

---

## Phase 4: User Story 2, read own notices and open their links (P1)

**Goal:** the student inbox (contract http-api §1, without the preference).

**Independent test:** [quickstart.md](quickstart.md) scenario 7.

- [x] T020 [P] [US2] Write `test/…/modules/notification/api/NoticeApiIT.java` (extends `PostgresIT` with `@AutoConfigureMockMvc`; sessions from `support/TestSessions`; notices created through the doubles and `poll`):
  - `@Tag("AC-S2-F17-002-01")`: `GET /api/me/notices` lists only the caller's notices, newest first, with `unreadCount`;
  - `@Tag("AC-S2-F17-002-02")`: `POST …/{id}/read` gives 204 and sets Read; repeating it changes nothing;
  - `@Tag("AC-S2-F17-002-03")`: another student's id, and a staff caller, give 404 on read and open, with nothing changed;
  - `@Tag("AC-S2-F17-002-04")`: `POST …/{id}/open` gives `{recordType, recordRef}` and marks Read. After the account is deactivated, its session is revoked and `open` answers 401 (analysis M1); the handler's Active check stays as defense in depth.
- [x] T021 [US2] Create `notification/application/port/read/NoticeReadRepository.java` with its `NoticeRow` record (own file), implemented in `notification/infrastructure/persistence/adapter/NoticeReadRepositoryAdapter.java`:
  - `List<NoticeRow> inbox(UUID recipient, int page, int size)`: ordered by `created_at DESC, id`;
  - `long unreadCount(UUID recipient)`;
  - `Optional<NoticeRow> find(UUID id, UUID recipient)`: empty unless the notice is the recipient's.
- [x] T022 [US2] Create `notification/application/notice/ReadNoticeHandler.java` (`@Transactional(readOnly = true)`), and add `markRead` and `open` to `ManageNoticeHandler`. Rules:
  - the caller comes from `identity.contract.IdentityQueries.current()` and must be a Student (classification), else 404 for record access;
  - `open` also checks `AccountStatusQuery.find(caller).active()`;
  - add `// TRACE:` markers for 002-01 to 002-04.
- [x] T023 [US2] Create `notification/api/NoticeController.java` with the three endpoints of http-api §1, and the response DTOs in `notification/api/response/`. Run T020 until it passes; check that `OpenApiContentIT` passes and the exported schema lists the new paths.

**Checkpoint:** students read their notices.

---

## Phase 5: Finance outcomes for User Story 1 ⏳C

- [x] T024 [US1] ⏳C After C's `finance.contract` is on `main`:
  - add `FINANCE` polling of `FinancialOutcomeFeed` v1 to `ManageNoticeHandler` and `NoticeFeedJobs`;
  - add C's kind names to `NoticeKind` (invoice issued, posted adjustment changing the amount owed, payment claim confirmed or rejected, confirmed posting corrected);
  - extend `NoticeCreationIT` (a) with a test-scope double of C's feed, tagged `AC-S2-F17-001-01`.

  If C's names differ from the HTTP or notice codes agreed in the spec, use C's and note it in the PR.

  Done: C's kinds are `INVOICE_ISSUED`, `CHARGE_ADJUSTED` (C's name in code; the S2-F15 handoff proposed `INVOICE_ADJUSTED`), `PAYMENT_CLAIM_CONFIRMED`, `PAYMENT_CLAIM_REJECTED`, `PAYMENT_POSTING_CORRECTED`, added to the `kind` CHECK by `notification/007-notice-kind-check-drop.xml` and `008-notice-kind-check-add.xml`. Instead of a double, `FinanceNoticeCreationIT` drives C's real publication writer and `FinancialOutcomeFeedAdapter` on a database built from the master plus C's `finance/` changesets: those are not in the production master yet (S2-F15 T027), so the `FINANCE` poll job stays off until `dms.notification.polling.finance-enabled=true`.

---

## Phase 6: User Story 6, debt report at a reference (P1) ⏳C

**Goal:** the Finance debt report (W1-B), computed from C's `PostedBalanceQuery` at a reference.

**Independent test:** [quickstart.md](quickstart.md) scenarios 8 to 10.

- [x] T025 [P] [US6] ⏳C Create a test-scope double of C's `PostedBalanceQuery` in `test/…/modules/notification/support/FakePostedBalanceQuery.java`. It loads synthetic invoices with charges, adjustments and receipt postings with posting times, and returns completeness per Q24.
- [x] T026 [P] [US6] ⏳C Write `test/…/modules/notification/api/DebtReportIT.java` as Finance Staff:
  - `@Tag("AC-S2-F17-006-01")`: one row per invoice issued at or before the reference, with the columns of http-api §2, labelled with reference, coverage and filters;
  - `@Tag("AC-S2-F17-006-02")`: the BSP review example (1,000,000 + 50,000 − 400,000 = 650,000 VND; the Pending 200,000 VND claim ignored); a later-posted receipt stays in the original billing month; a report at an earlier reference ignores a later reversal;
  - `@Tag("AC-S2-F17-006-03")`: one student with one outstanding invoice and one in credit; the student total counts only the positive amount, the credit is separate, and the overdue total uses the due date;
  - `@Tag("AC-S2-F17-006-04")`: filters by student, billing month and status; the default is `OUTSTANDING`;
  - `@Tag("AC-S2-F17-006-05")`: the totals equal the row sums and the double's balances;
  - `@Tag("AC-S2-F17-006-06")`: an `AVAILABLE_INCOMPLETE` result is flagged and gets no final total; a complete empty set gives zero.
- [x] T027 [P] [US6] Write `test/…/modules/notification/application/debtreport/DebtReportFingerprintTest.java`: the same inputs give the same SHA-256; any change of reference, filter, source revision or row changes it.
- [x] T028 [US6] ⏳C Create `notification/application/debtreport/ReadDebtReportHandler.java` (`@Transactional(readOnly = true)`):
  - require `FINANCE_DEBT_REPORT_READ` through `Permissions.require`;
  - read `PostedBalanceQuery` at the reference (default `clock.instant()`), then build the rows, the student totals and the totals (outstanding, overdue under the 2.06 boundary, credit separately);
  - flag incomplete or unreconciled results;
  - compute `resultFingerprint` in `notification/domain/DebtReportFingerprint.java`, pure Java.

  Amounts are whole VND as `long`. Add `// TRACE:` markers for 006-01 to 006-06.
- [x] T029 [US6] ⏳C Create `notification/api/DebtReportController.java`, `GET /api/finance/debt-report`, with DTOs in `notification/api/response/`. Run T026 and T027 until they pass. Done: C's real `PostedBalanceQuery` is also exercised by `application/debtreport/DebtReportPostedBalanceIT.java` on a fresh database with the Finance changelogs (they are not in the master yet); T027's test is `domain/DebtReportFingerprintTest.java`. Rows carry the student's account id; the Student ID and name wait for an architect decision on `student.contract.StudentLabels` (AC 006-01 stays in progress).

---

## Phase 7: User Story 7, CSV export (P1) ⏳C

**Goal:** the CSV holds exactly the reviewed rows, is reauthorized, and is audited.

**Independent test:** [quickstart.md](quickstart.md) scenarios 10 to 12.

- [x] T030 [P] [US7] Write `test/…/modules/notification/domain/CsvWriterTest.java`:
  - a UTF-8 BOM and a header row;
  - every cell starting with `=`, `+`, `-` or `@` is prefixed with `'`;
  - quotes and commas are escaped;
  - Vietnamese names keep their diacritics;
  - the reference is on every row.
- [x] T031 [P] [US7] ⏳C Write `test/…/modules/notification/api/DebtReportExportIT.java`:
  - `@Tag("AC-S2-F17-007-01")`: the CSV rows equal the report rows for the same reference, filters and fingerprint;
  - `@Tag("AC-S2-F17-007-02")`: a receipt posted with a posting time before the reference after viewing gives `409 REPORT_CHANGED` and no body; a Finance Staff account deactivated after viewing gets 401 or 403;
  - `@Tag("AC-S2-F17-007-03")`: a flagged result gives `409 REPORT_INCOMPLETE`;
  - `@Tag("AC-S2-F17-007-04")`: one audit entry with exporter, reference, filters and row counts, and no amount (P-07).
- [x] T032 [US7] Create `notification/domain/CsvWriter.java` (pure Java) for T030.
- [x] T033 [US7] ⏳C Add `export` to a new `notification/application/debtreport/ManageDebtReportExportHandler.java`:
  - require `FINANCE_DEBT_REPORT_EXPORT`;
  - recompute through `ReadDebtReportHandler`; a different fingerprint gives `REPORT_CHANGED`, a flag `REPORT_INCOMPLETE`;
  - stream the CSV;
  - record the audit entry through `platform.audit.AuditRecorder`, event `DEBT_REPORT_EXPORTED`, with the counts and filters in `new_values`.

  Add the two codes to the notification error code enum, mapped to 409. Add `// TRACE:` for 007-01 to 007-04.
- [x] T034 [US7] ⏳C Add `GET /api/finance/debt-report.csv` to `DebtReportController`. Run T030 and T031 until they pass.

---

## Phase 8: User Story 8, audit history (P2)

**Goal:** Finance and Accommodation Staff search audit history within their permissions (W1-C).

**Independent test:** [quickstart.md](quickstart.md) scenarios 13 to 16.

### Platform part (PR `feat/platform-audit-search`, record 13 L-8)

- [x] T035 Write the group P1 changesets in `changelog/platform/` (G6 P1 PASS), one change each, with rollbacks, author `dms-platform`:
  - `006-audit-event-domain.xml`: column `domain` varchar(20) NULL;
  - `007-audit-event-domain-check.xml`: CHECK `domain IS NULL OR domain IN ('APPLICATION','RESIDENCY','FINANCE')`;
  - `008-audit-event-actor-role.xml`: `actor_role` varchar(40) NULL;
  - `009-audit-event-effective-at.xml`: `effective_at` timestamptz NULL;
  - `010-audit-event-corrects.xml`: `corrects_event_id` uuid NULL;
  - `011-audit-event-domain-index.xml`: index `(domain, occurred_at DESC)`.

  Before writing, check the next free numbers in `changelog/platform/` on `main` and on the lead's branch (`003-btree-gist-extension.xml` exists there), and renumber if needed. Done: S2-F12 took `004` and `005` (rate limit), so the group is `006` to `011`. No existing row is rewritten.
- [x] T036 Extend `main/…/platform/audit/AuditEntry.java` and `AuditEventEntity.java` with the four optional fields. Branch `feat/s2-f12-credentials` also changes these two files (analysis M2): build on whichever merges first, and rebase. Add a builder method `AuditEntry.inDomain(String domain, String actorRole, Instant effectiveAt, UUID correctsEventId)`, or an equivalent that keeps every existing call compiling unchanged. The domain values stay strings: platform imports no module.
- [x] T037 Add `Page<AuditSearchView> search(AuditSearch criteria)` to `main/…/platform/audit/AuditQuery.java`:
  - filters `domains` (set), `targetType`, `targetId`, `eventType`, `actorAccountId`, `from`, `to`, plus `page` and `size`;
  - newest first; SUCCESS rows only;
  - `AuditSearchView` adds `id`, `domain`, `actorAccountId`, `actorRole`, `effectiveAt`, `targetType`, `targetId`, `reason`, `correctsEventId`.

  `forTarget` stays unchanged.
- [x] T038 [P] Write `test/…/platform/audit/AuditSearchIT.java`:
  - each filter, alone and combined;
  - newest first;
  - rows written without the new fields still found, with nulls;
  - the Sprint 1 tests of `AuditQuery.forTarget` still pass.

### Notification part

- [x] T039 [P] [US8] Write `test/…/modules/notification/api/AuditHistoryIT.java` (audit rows written through `AuditRecorder` with `domain = FINANCE`, plus a reversal linked by `corrects_event_id`):
  - `@Tag("AC-S2-F17-008-01")`: search by record, type, actor and time, newest first;
  - `@Tag("AC-S2-F17-008-02")`: an item shows operation, actor, role, recorded and effective time, record, changes and reason; the original lists its correction in `correctedBy` and the correction its `correctsId`;
  - `@Tag("AC-S2-F17-008-03")`: Finance Staff see every FINANCE entry and no APPLICATION, RESIDENCY or account entry;
  - `@Tag("AC-S2-F17-008-05")`: values under keys `password`, `passwordHash`, `temporaryPassword`, `secret`, `receiptFile`, `evidenceFile` or `fileContent` are never returned.
- [x] T040 [P] [US8] Write `test/…/modules/notification/api/AuditHistoryScopeIT.java`, tagged `@Tag("AC-S2-F17-008-04")`, with `FakeAccommodationAuditScope` as domain `RESIDENCY`. Accommodation Staff see only the entries the double allows; another entry's id gives 404, and no FINANCE entry is shown. Over-fetching fills a page when most candidates are out of scope, within five rounds. AC 008-04 stays `blocked` until OPEN-11 settles 2.04's rule, and its `APPLICATION` half is reported NOT RUN.
- [x] T041 [US8] Create `notification/application/audithistory/ReadAuditHistoryHandler.java` (`@Transactional(readOnly = true)`):
  - `domain = FINANCE` requires `FINANCE_AUDIT_READ` and searches `FINANCE`;
  - `domain = ACCOMMODATION` requires `ACCOMMODATION_AUDIT_READ`, searches `APPLICATION` and `RESIDENCY`, and filters each page through every `AccommodationAuditScope` bean of the entry's domain (no bean means not in scope), over-fetching at most five rounds;
  - strip the forbidden value keys of T039;
  - add `correctedBy` with a second search by `corrects_event_id`;
  - add `// TRACE:` for 008-01 to 008-05.
- [x] T042 [US8] Create `notification/api/AuditHistoryController.java`, `GET /api/audit-history` (http-api §3). Run T039 and T040 until they pass.

  Done with cursor paging instead of page numbers (http-api §3 updated): the Codex review of PR #60 found that a page filled early made the next page skip entries, and that `correctedBy` and `correctsId` named out-of-scope entries. §3 has no read-by-id route, so T040's "another entry's id gives 404" is not tested yet; `gaps[]` waits for T043.
- [x] T043 [US8] Implement the gap marking of AC 008-06 (P-08). X-5 is answered by the X-6 delegation (record 22): A derived the lists from `main` at c81aafdf in [contracts/audit-event-catalog.md](contracts/audit-event-catalog.md):
  - a declaration map in `notification/application/audithistory/AuditDeclarations.java`, from each outcome kind to the audit event type its owner declared in the record 11 X-5 lists;
  - for a searched record that has a notice with such a kind but no audit entry of the declared type, return a `gaps[]` item;
  - test it in `AuditHistoryIT` with `@Tag("AC-S2-F17-008-06")`.

  As built: `AuditDeclarations` declares only the 2.04 kinds (`APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_DECIDED` → `APPEAL_UPHELD` or `APPEAL_DISMISSED`); no 2.05 or 2.06 outcome has an audit entry on `main`, so those make no gap (catalog §4). Outcomes are read from the notices through `RecordOutcomeReadRepository`. Gaps are filled only when the search names `recordType` and `recordRef`, only in the outcome's domain, and for `ACCOMMODATION` only when the source's `recordInScope` accepts the record (http-api §3). AC 008-06 stays `in_progress`: B's entries carry no domain and B's feed is not built (catalog §5 G-1 to G-3).

---

## Phase 9: User Story 10 and polish

- [x] T044 [US10] Write `test/…/modules/notification/api/NotificationAuthorizationIT.java`, tagged `@Tag("AC-S2-F17-010-01")`. Call every wave-1 endpoint as Student, Accommodation Staff, Finance Staff, Housing Manager, Maintenance Staff, System Administrator and anonymous. Only the granted role succeeds; the others get 401, 403 or, for record-level access, 404. Endpoints whose phase waits for C (⏳C) join the test when they exist.
- [x] T045 [P] Run the architecture rules: `./mvnw test -Dtest=ArchitectureRulesTest,ResourceNamingRulesTest,ModuleLayersTest`. Every handler is named `Manage*` or `Read*`; no `Read*Handler` depends on a write repository; `platform` imports no module.
- [x] T046 Run `./mvnw spotless:apply` and `./mvnw verify` from `backend/` (Docker). Fix every failure, including SpotBugs findings, without exclusions. Then check that the diff adds only changesets of groups N1 and P1:

  ```
  git diff --name-only origin/main...HEAD -- backend/src/main/resources/db/changelog
  ```

  must list only `notification/001` to `006`, the platform `audit-event` changesets of T035, the master changelog and the changelog README. Paste the output into the PR.
- [x] T047 Traceability, in the same PR as the code (AGENTS.md rule 6). The checker accepts S2 IDs (PR #45 is merged). Once the authorized person has locked the source records 11 to 13:
  1. register US-S2-F17-001, 002, 006, 007, 008 and 010 with their ACs (`approval_ref` to record 12, `### PO-1 accepted acceptance criteria`);
  2. register BR-S2-NOT-01 and 02 as `draft` (record 11 L-6);
  3. add `code_links` and `test_links`;
  4. run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` from the repository root.

  If the lock is not recorded, leave the registry unchanged and state in the PR that traceability is NOT TESTED. An agent never runs `trace.py lock`.
- [x] T048 Mark an AC `implemented` in `specs/017-s2-notifications-reports/spec.md` only after a real CI run records its tests as passed (constitution §IX). The ⏳C and ⏳X-5 ACs stay `ready`, and 008-04 stays `blocked`, until their dependencies arrive.
- [x] T049 In the PR description:
  - list the platform PRs (T007, T035 to T038) for the lead's review;
  - state which producers are real and which are test doubles (NOT RUN);
  - tell B and D the interfaces they implement (`notification/contract/`), with a link to [contracts/producer-contracts.md](contracts/producer-contracts.md).

---

## Phase 10: Real producer acceptance (2026-12-30)

B's, C's and D's feeds are on `main`; D's was written by A under record 22 D-2 (S2-F14 T085 to T088), with the mapping of S2-F14 record 26 Q13-A-2 and Q13-A-3. These tasks replace the doubles where an AC needs the real producer. Branch `feat/s2-f17-real-producer-acceptance`.

- [x] T130 `accommodation/infrastructure/notification/AccommodationOutcomeFeedAdapter` over `assignment_outcome` through `AssignmentOutcomeReadRepository`: ALLOCATED, TRANSFERRED, CANCELLED and CANCELLATION_DECIDED become the four RESIDENCY kinds, the other types are read and skipped; links `ROOM_ASSIGNMENT` / assignment id (a move: the new assignment) and `CANCELLATION_REQUEST` / request id. Javadoc "gapless" becomes "ascending in commit order" (Q13-A-2). Evidence: `AccommodationOutcomeFeedIT` (7 tests).
- [x] T131 `ManageNoticeHandler#poll` moves the position past a page whose last outcomes the producer does not send, and reports the outcomes read, so `NoticeFeedJobs` keeps draining. Without it a page ending with D's CHECKED_IN stalled the RESIDENCY feed. Evidence: `AccommodationOutcomeFeedIT#thePollerNotifiesEachOwnerOnceInFeedOrderAfterAStopAndAReread` (polls one outcome at a time across a skipped CHECKED_IN).
- [x] T132 B's real feed: `ApplicationNoticeIT` (B's review and appeal commands over HTTP): owner-only notices in B's order after a stop (001-01, 001-06), the appeal decision as a new notice with the rejection's notice kept (001-04), re-reads and two concurrent pollers keep one notice and its read state (001-02), and the rejection, its appeal period and the appeal itself are unchanged by the notice and three failed deliveries; B's command commits while 2.08 holds its position (001-03).
- [x] T133 C's real issuance and receipt postings: `ReceiptPostingIT#issuedConfirmedAndCorrectedPostingsReachTheirOwnersOnceInC2sOrder` (INVOICE_ISSUED, PAYMENT_CLAIM_CONFIRMED, PAYMENT_POSTING_CORRECTED for a reversal and a move to another student; order, re-read, corrections as new notices).
- [x] T134 D's real commands: `AccommodationOutcomeFeedIT` (owner-only notices in D's order, one notice for an approved cancellation request, re-read with the read state kept, D's records unchanged, no wait in either direction, readers never see a hole while commands commit concurrently).
- [x] T135 Gap marking for D's outcomes (008-06, X-6 delegation): `AuditDeclarations` declares ROOM_ALLOCATED, ASSIGNMENT_CANCELLED and CANCELLATION_REQUEST_DECIDED; the catalog records §2.2.1, closes G-1 to G-3 and adds G-5 (ROOM_TRANSFERRED's entry targets the move's event). Evidence: `AccommodationOutcomeFeedIT#d2sRealEntriesDocumentItsOutcomesAndAnUnavailableEntryIsMarkedAsAGap`, `AuditHistoryIT`.
- [x] T136 `DeliveryRetryIT` sets its run clock after the test's deliveries exist (`dueNow`), so a sign-up slower than one second no longer leaves the first attempt not yet due; every assertion is kept.
- [x] T137 Registry: test links TC-S2-F17-001-901 to 908 and TC-S2-F17-008-901, code links CODE-S2-F17-901 and 902 (renumbered from 114 and 115, which another branch uses); 001-02, 001-03, 001-04 and 001-06 move to `implemented`.

### Record 34 (2026-12-30)

Record 34 (`backend/docs/reviews/sprint2/34-approval-record-s2-f17.md`) decides OPEN-11 as "all", lets `notification` depend on `student.contract`, and links a move's notice to its transfer event (G-5).

- [x] T138 OPEN-11 "all": 005-03 and 008-04 on the real scope checks of B and D. `api/RealScopeAccessIT` (no doubles): every Accommodation Staff member, of any building, sees and retries the 2.04 failure entry and sees the 2.04 audit entry; a 2.05 entry only for the room's building; an out-of-scope entry answers like a missing one and is not retried; Finance Staff see only FINANCE entries; other roles get 403; no FINANCE entry in the accommodation history. No code change: B's check already answers "all".
- [x] T139 006-01: `ReadDebtReportHandler` reads `student.contract.StudentLabels` in batches of 1000 and the rows carry `studentId` and `studentName` (null without a known label), in JSON and CSV (007-01: same columns). `NotificationModuleBoundaryTest` allows `student.contract`. Evidence: `DebtReportIT#rowsNameTheStudentsIdAndNameAndTheReferenceDefaultsToNow`, `DebtReportExportIT`.
- [x] T140 G-5: `AccommodationOutcomeFeedAdapter` links ROOM_TRANSFERRED to `RESIDENCY_EVENT` / the transfer event id, the target of D's `ROOM_TRANSFERRED` entry; `AuditDeclarations` declares it. Evidence: `AccommodationOutcomeFeedIT` (link and no gap on the real entry).
- [x] T141 Registry: 005-03, 006-01 and 008-04 move to `implemented`; new links TC-S2-F17-005-901, TC-S2-F17-006-901, TC-S2-F17-008-902 and CODE-S2-F17-903 to 905.

### Finance claim decisions (2026-12-31)

- [x] T142 001-01: rejection and confirmation through the Finance routes and C's real feed give one notice each, for the owner only; a withdrawn claim gives none. Evidence: `ReceiptVerificationIT#aRejectedAndAConfirmedClaimEachNotifyOnlyTheirOwnerOnce`.
- [x] T143 001-05: the in-app text of every kind, in both languages. Evidence: `frontend/src/features/notices/noticeText.test.tsx`.
- [x] T144 002-04 for `INVOICE`, `PAYMENT_ACTION` and `PAYMENT_CLAIM`. Evidence: `ReceiptVerificationIT#financeLinksRecheckTheOwnerAndTheAccountAndLeaveTheNoticeUnchanged`.
- [x] T145 Registry: 001-01 and 001-05 move to `implemented`; new links TC-S2-F17-001-909 and TC-S2-F17-002-901.
- [x] T146 002-04 for `ADJUSTMENT` and `RESIDENCY_EVENT`: `GET /api/me/adjustments/{adjustmentId}/invoice` and `GET /api/me/residency-events/{eventId}/room-assignment`; the notices page follows them. Evidence: `PaymentOwnerIT#anAdjustmentLinkLeadsOnlyItsOwnerToTheInvoice`, `ResidencyAuditHistoryIT#theLinkOfAMoveShowsOnlyTheStudentsOwnAssignment`.
- [x] T147 008-06: the payment commands write their entries in the `FINANCE` domain and `PAYMENT_CLAIM_REJECTED` is declared. Evidence: `ReceiptVerificationIT#paymentCommandsAppearInTheFinanceHistoryWithoutAGap`, `AuditHistoryIT#aRejectedClaimIsAGapUntilItsEntryExists`.
- [x] T148 Registry: 002-04 and 008-06 move to `implemented`; every AC of S2-F17 is implemented.

Still open after this phase:

- AC-S2-F14-009-04 (D's spec) is not in the registry, so the D feed tests carry its tag without a registry link.

## Dependencies & Execution Order

### Phase dependencies

- **Phase 1:** T001 first; T002 to T004 after it.
- **Phase 2:** depends on Phase 1.
  - T005 → T006.
  - T007 → T008. T007 is merged as its own PR before Phase 3 uses it.
  - T009 and T010 can run in parallel.
- **Phase 3 (US1):** depends on Phase 2. The tests T011 to T013 run beside T014 and T015; then T016 → T017 → T018 → T019.
- **Phase 4 (US2):** depends on T014 to T017.
- **Phase 5:** waits for C (⏳C); depends on Phase 3.
- **Phases 6 and 7 (US6, US7):** wait for C (⏳C). T027, T030 and T032 can be done before C delivers.
- **Phase 8 (US8):** T035 → T036 → T037 → T038, as their own PR. Then T039 to T042; T043 waits for the X-5 lists.
- **Phase 9:** after the phases it covers.

### User story dependencies

- US1 (W1-A) needs nothing from the other stories.
- US2 needs US1's notices.
- US6 and US7 (W1-B) need only C's port and Phase 2.
- US8 (W1-C) needs only the platform audit part and Phase 2.

US1 and US2, US6 and US7, and US8 can each be built in parallel by different people.

### Parallel opportunities

- T003, T004 (Phase 1).
- T006, T008, T009, T010 (Phase 2).
- T011, T012, T013, T014, T015 (US1).
- T027, T030, T032 now; T025, T026, T031 after C.
- T038, T039, T040 (US8), after T037.

## Parallel example: User Story 1

```text
After Phase 2:
  T011 NoticeCreationIT.java
  T012 NoticeConcurrencyIT.java
  T013 NoticeContentTest.java
  T014 changelog/notification/001 to 006
  T015 domain enums and Notice record
Then: T016 → T017 → T018 → T019
```

## Implementation Strategy

### MVP first (US1 and US2)

1. Phases 1 and 2, including the scheduler PR.
2. Phase 3: notices from B's and D's feeds.
3. Phase 4: the student inbox.
4. **Stop and validate:** quickstart scenarios 1 to 7, with the doubles; cross-owner checks NOT RUN until B and D deliver.

### Incremental delivery

1. US8 (audit history), after the platform audit PR; AC 008-06 when the X-5 lists arrive.
2. US6 and US7 (report and CSV) once C's `finance.contract` is on `main`; the finance part of US1 (T024) at the same time.
3. Wave 2 (US3, 4, 5, 9) in the next revision of this file, after G6 N2.

## Notes

- 49 tasks. Each task names its file and quotes the data model's constraints and the contract's shapes.
- No production fake: every producer double lives in `test/`.
- Test data is synthetic. Never use real student or financial data.
- Commit after each task or logical group on `feat/s2-f17-wave1`; the platform parts go on their own branches (record 13 L-8).
