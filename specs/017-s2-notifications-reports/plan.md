# Implementation Plan: S2-F17 application and invoice notifications with debt reports (backend)

**Branch** `docs/s2-f17-spec` | **Date** 2026-12-06 | **Spec** [spec.md](spec.md) revision 3 (39 ACs `ready`, 2 `blocked`) | **Owner** A

**Input**: the accepted specification ([DEC18] PO-1), the decisions of records 11 and 12, and D's records L-7, L-8, L-9 and A-4. Source keys are those of [spec.md](spec.md#source-keys).

## Summary

2.08 is a new module, `notification`, that only reads what 2.04 to 2.07 record ([DEC2] L-7):

- it polls each producer's cursor feed and creates one notice per outcome and owner ([DEC2] L-8);
- it serves the student inbox;
- it computes the Finance debt report and its CSV from C's posted balances at a reference;
- it searches the platform audit history, scoped by B's and D's scope checks.

Wave 2 adds business email with an opt-out, reminders, three attempts with a failure queue, and notice cleanup ([DEC17] L-4). The design choices are in [research.md](research.md), the tables in [data-model.md](data-model.md), the endpoints in [contracts/http-api.md](contracts/http-api.md) and the producer interfaces in [contracts/producer-contracts.md](contracts/producer-contracts.md).

## Technical Context

| Item | Value |
| --- | --- |
| **Language/Version** | Java 21, Spring Boot 4 (existing) |
| **Primary Dependencies** | Existing only: Spring Web, Spring Data JPA and JDBC, Spring Security, Liquibase. Wave 2's mail uses the transport chosen for S2-F12 slice S4 (OPEN-02); a test mail server is a new test dependency that needs a CVE review |
| **Storage** | PostgreSQL, one schema. New tables in `db/changelog/notification/`; four nullable columns on `audit_event` |
| **Testing** | JUnit 5; Testcontainers PostgreSQL (`PostgresIT`); MockMvc; `MutableClock` for reminders, retries and cleanup; ArchUnit for the new module |
| **Target Platform** | The existing container image; several instances behind the load balancer, so jobs are single-run per instance group (research R-08) |
| **Project Type** | Backend web service, module of the modular monolith |
| **Performance Goals** | A notice within one minute of its outcome (P-01; poll every 30 s). Debt report for 3,000 students × 5 billing months (about 15,000 rows) in under 5 s; CSV streamed |
| **Constraints** | No 2.08 code in a producer's transaction; a producer never waits for 2.08. Existence hiding on every staff and student endpoint. Vietnam calendar dates; injected `Clock` |
| **Scale/Scope** | 1,000 to 3,000 students; 41 ACs, two waves |

## Constitution Check

Pre-design and post-design results are the same unless marked.

| Principle or gate | Result |
| --- | --- |
| I Source provenance | PASS: every AC cites literal locators (152 checked); decisions cite records 11 and 12 and D's records |
| II Diagram skepticism | PASS: G2 for wave 1 and the direction of wave 2, no diagram audit needed, no P0/P1 ([DEC19] AR-2, AR-7, AR-8) |
| III Security | PASS by design. Notices store codes, not text (R-05). Every staff endpoint needs its operation ([DEC17] L-1), and accommodation reads add the source's scope check. Out-of-scope ids answer 404. The CSV is re-authorized and protected against formula injection (R-06). No email address in responses or failure entries |
| IV Modular monolith | PASS: one new module for an approved Sprint 2 WBS item (§IV). The edges are `application`/`accommodation` → `notification.contract` (implementations), and `notification` → `finance.contract`, `identity.contract` and `platform`. No cycle (producer contracts §1). `platform` gains scheduling, mail and an audit search, and imports no module |
| V Data integrity | PASS. Unique keys make notices and reminders exactly once; the gapless feed positions make them complete; the injected clock is used. Constitution 2.4.0 places the `notification` rows last ([DEC19] O-1; gap G-2 closed) |
| VI HTTP | New endpoints only; no AGREED contract changes. Two new error codes (`REPORT_CHANGED`, `REPORT_INCOMPLETE`). OpenAPI exported and linted |
| VII Quality | Tests per AC in [quickstart.md](quickstart.md), with real PostgreSQL concurrency for 001-02, 001-06, 004-04 and 005-04 |
| VIII Scope | PASS: backend only; frontend after the Sprint 2 backend ([DEC17] L-5) |
| IX Traceability | Registry delta after PR #45 merges; BR-S2-NOT-01 and 02 registered as `draft` by A, then confirmed by the BR owner ([DEC17] L-6). `// TRACE:` markers and `@Tag("AC-S2-F17-…")` per test method |
| X Frontend | Not in scope; HTTP handoff only |
| G1 Sources | PASS: BSP v0.2 and the matrix on `main`; records 11 and 12 on this branch await a human lock |
| G2 Design gate | PASS for wave 1 and the direction of wave 2 ([DEC19] AR-2, AR-7) |
| G3 Registry | NOT TESTED: no delta yet |
| G4 Spec accepted | PASS for 39 ACs; 005-03 and 008-04 `blocked` (OPEN-11) |
| G5 Plan, checklist, tasks, analyze | IN PROGRESS: this plan and `tasks.md` for wave 1; no analyze report |
| G6 Schema re-check | PASS for N1 and P1 ([DEC19] AR-3, AR-4); N2 (wave 2) before its first changeset |
| G7 to G9 | NOT TESTED: no code |

No violation needs justification.

## Project Structure

### Documentation (this feature)

```text
specs/017-s2-notifications-reports/
├── spec.md                      # revision 3, accepted
├── plan.md                      # this file
├── research.md                  # R-01 to R-15
├── data-model.md                # tables, transitions, locks, migration groups
├── quickstart.md                # proofs per wave
├── contracts/
│   ├── http-api.md              # endpoints and error codes
│   └── producer-contracts.md    # N-01 to N-08
├── checklists/requirements.md
└── tasks.md                     # next: /speckit-tasks
```

### Source Code (repository root)

New module, under `backend/src/main/java/vn/edu/hust/dmhust/modules/notification/`:

```text
contract/       OutcomeEvent, OutcomePage, ApplicationOutcomeFeed, AccommodationOutcomeFeed, AccommodationAuditScope
api/            NoticeController (student), DebtReportController (finance), AuditHistoryController,
                NoticeFailureController (wave 2), NotificationPreferenceController (wave 2), request/response DTOs
application/
  notice/       ManageNoticeHandler (poll, mark read, open), ReadNoticeHandler (inbox)
  debtreport/   ReadDebtReportHandler (report, fingerprint, CSV)
  audithistory/ ReadAuditHistoryHandler (search, scope filter, gaps)
  delivery/     ManageDeliveryHandler, ReadDeliveryHandler (wave 2)
  reminder/     ManageReminderHandler (wave 2)
  preference/   ManagePreferenceHandler, ReadPreferenceHandler (wave 2)
  port/read/    NoticeReadRepository, DeliveryReadRepository (+ Row records)
domain/         NoticeKind, NoticeSource, OwningTeam, ReminderOccurrence (pure), repository/write/*WriteRepository
infrastructure/ persistence/adapter/*Adapter, persistence/entity (if JPA is used), mail/ templates (wave 2)
```

Platform additions, under `platform/`:

- `scheduling/`: a single-run job runner with an advisory lock (R-08);
- `mail/`: the mail port shared with identity (G-1, wave 2);
- `audit/`: a search method and the four new columns on `AuditEntry` and `AuditEventEntity` (R-07).

Producers add their implementations in their own modules, B's and D's feeds and scope checks, as their own tasks.

Changesets are in `db/changelog/notification/` (new `includeAll`, last) and `db/changelog/platform/` ([data-model.md](data-model.md) §6).

Tests are under `backend/src/test/java/…/modules/notification/` (the classes named in the quickstart), with test-scope producer doubles in `…/modules/notification/support/`. `ArchitectureRulesTest` gains the rule "notification depends only on its own packages, `finance.contract`, `identity.contract` and platform".

**Structure Decision:** one new business module following `backend/docs/architecture.md`: `Manage*Handler` and `Read*Handler` per resource, read ports in `application/port/read`, write repositories in `domain/repository/write`, adapters in `infrastructure/persistence/adapter`.

## 5 Ownership, transactions and locks

| Area | Owner | Reviewer |
| --- | --- | --- |
| `modules.notification`, its tables and contracts | A | Lead, architect (G2, G6) |
| `platform.scheduling` | A ([DEC17] L-3) | Lead |
| `platform.mail` | A (with S2-F12 slice S4) | Lead |
| `platform.audit` columns and search | A | Lead, architect (G6 P1) |
| Feeds and scope checks | B and D implement; C publishes its ports | A reviews the shapes |
| Catalog operations | Lead + A ([DEC17] L-1) | PO (confirmed) |

**Transactions:**

- **Poll:** one transaction per batch of at most 200 events. Lock the source's position row, insert the notices with `ON CONFLICT DO NOTHING`, then advance the position. The producer read is a snapshot read.
- **Inbox, report and audit reads:** `@Transactional(readOnly = true)`.
- **Mark read and open:** one short transaction on the notice.
- **Delivery (wave 2):** claim with `FOR UPDATE SKIP LOCKED` and commit, send outside any transaction, then record the result in a new transaction. A crash between send and record can send one duplicate email, which the BSP allows: the notice stays one.
- **No 2.08 transaction takes another module's lock** (R-13).

## 6 How existing paths participate

| Existing path | Change | Proof |
| --- | --- | --- |
| `platform.audit.AuditEntry`, `AuditRecorder` | Optional `domain`, `actorRole`, `effectiveAt` and `correctsEventId`; existing callers unchanged | Existing audit tests stay green; a new `AuditSearchIT` |
| `platform.audit.AuditQuery` | New `search` method; `forTarget` unchanged | Sprint 1 history tests (US-S1-F03-009) stay green |
| `identity.contract.AccountDirectory`, `AccountStatusQuery` | Used, not changed | — |
| `identity.contract.Operation`, `OperationPermissions` | Five operations added in the lead's catalog change ([DEC17] L-1) | `OperationPermissionsTest` extended |
| Master changelog | One `includeAll` for `notification/`, last | `MigrationIT`, `SchemaValidationIT` |

## 7 Delivery slices

**Merge rule:** a slice merges only when every AC it claims is complete and tested, and every dependency it needs is real or a test-scope double. There are no production fakes and no stub endpoints.

| Slice | Wave | Contents | ACs | Entry criteria |
| --- | --- | --- | --- | --- |
| **W1-A** Notices | 1 | Module skeleton, contract interfaces, `platform.scheduling`, feed positions and notices (G6 N1), poller, student inbox | 001-01 to 001-06, 002-01 to 002-04, 010-01 (student part) | G2; G6 N1. Producer feeds as test-scope doubles until B, C and D deliver |
| **W1-B** Debt report and CSV | 1 | Report, fingerprint, CSV, export audit | 006-01 to 006-06, 007-01 to 007-04, 010-01 (finance part) | G2; C's `PostedBalanceQuery` v1 (a test double until delivered); catalog operations (OPEN-01) |
| **W1-C** Audit history | 1 | `audit_event` columns (G6 P1), `AuditQuery.search`, scope filtering, gaps | 008-01 to 008-03, 008-05, 008-06; 008-04 after OPEN-11 | G2; G6 P1; lead review of the platform change; B's and D's event-type lists ([DEC17] X-5) |
| **W2-A** Email and preference | 2 | `platform.mail` (G-1), deliveries and preference (G6 N2), templates | 003-01 to 003-03, 005-05 | OPEN-02 details; G6 N2; CVE review of the test mail server |
| **W2-B** Retries and failure queues | 2 | Delivery job, queues, staff retry | 005-01, 005-02, 005-04; 005-03 after OPEN-11 | W2-A |
| **W2-C** Reminders | 2 | Reminder job | 004-01 to 004-04 | C's reminder facts (X-3 (c), (d)); W2-A |
| **W2-D** Cleanup | 2 | Retention job | 009-01, 009-02 | W1-A |

## 8 Test plan

Every test method carries `@Tag("AC-S2-F17-…")`, and use-case methods carry `// TRACE:` markers. The scenario list is [quickstart.md](quickstart.md).

| Kind | What it proves | Tests |
| --- | --- | --- |
| Unit | Kind-to-team mapping, reminder dates across months and the Vietnam midnight boundary, fingerprint stability, CSV escaping, text templates | `NoticeContentTest`, `ReminderOccurrenceTest`, `DebtReportFingerprintTest`, `CsvWriterTest` |
| Integration | Inbox, report, export, audit search, cleanup on the real schema | `NoticeApiIT`, `DebtReportIT`, `DebtReportExportIT`, `AuditHistoryIT`, `NoticeCleanupIT` |
| **Concurrency** | Duplicate reads and two pollers; resume after a stop; two reminder runs; two staff retries | `NoticeConcurrencyIT`, `ReminderIT`, `DeliveryRetryIT` |
| Security | Every role against every endpoint; another owner's ids; out-of-scope ids; no secrets or files in audit | `NotificationAuthorizationIT`, `AuditHistoryScopeIT` |
| Architecture | Module boundary and naming rules; platform imports no module | `ArchitectureRulesTest`, `ResourceNamingRulesTest`, `ModuleLayersTest` |
| Contract (producers) | One event per committed outcome, none on rollback, gapless positions | B's, C's and D's own suites; reported NOT RUN until they exist |

## 9 Freeze and review before code

| Item | Who | Needed for | Status |
| --- | --- | --- | --- |
| G2 on this plan | Architect | Every slice | PASS for wave 1 and the direction of wave 2 ([DEC19] AR-2, AR-7) |
| G6 N1, P1 (wave 1); N2 (wave 2) | Architect | First changeset of each group | N1 and P1 PASS ([DEC19] AR-3, AR-4); N2 pending |
| Lead review of the platform additions (scheduling, mail, audit) | Lead | W1-A, W1-C, W2-A | Agreed: one PR each, reviewed before `notification` uses it ([DEC19] L-8); the change to `audit_event` agreed (AR-4) |
| Catalog operations | Lead + A | W1-B, W1-C, W2-B | Decided ([DEC17] L-1); not delivered |
| Producer deliveries: B (N-01, N-05), C (N-03, N-04), D (N-02, N-05) | B, C, D | Cross-owner proof of each slice | Agreed; C announced for 2026-12-07; B's and D's dates open |
| 2.04's scope rule (OPEN-11) | B | 005-03, 008-04 | Open |
| SMTP details (OPEN-02) | Lead, operations | Wave 2 | Open |
| `tasks.md` and analyze report (G5) | A | Code | `tasks.md` for wave 1 written (49 tasks); analyze report not yet |

## 10 Gaps found while planning

| ID | Gap | Owner |
| --- | --- | --- |
| G-1 | The S2-F12 slice S4 work in progress puts the mail transport in `identity.infrastructure.mail`, which 2.08 may not use. **Closed:** it moves to `platform.mail` in slice S4, before 2.08 wave 2 ([DEC19] L-7) | A (both features), lead |
| G-2 | Constitution §V lists every lock tier, but not the 2.08 rows. **Closed:** constitution 2.4.0 places them last ([DEC19] O-1) | Lead, repository owner |
| G-3 | `audit_event` lacks the domain, actor role, effective time and correction link that the audit review shows and filters on. **Closed:** four nullable columns, G6 P1 PASS, the lead agrees ([DEC19] AR-4) | Lead, architect (G6 P1) |
| G-4 | The "about 15,000 rows in 5 s" target depends on how fast C's `PostedBalanceQuery` is at a reference. **Closed:** C states it meets about 3 s ([DEC19] C-1) | C |

## Complexity Tracking

| Item | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| A result fingerprint for the CSV | AC 007-02: refuse an export whose permitted result changed | Storing each viewed report needs storage and retention for a derived view |
| An over-fetch loop in the accommodation audit search | Scope is decided per entry by B and D | Filtering by building in SQL would read 2.04's and 2.05's tables, which §IV forbids |
