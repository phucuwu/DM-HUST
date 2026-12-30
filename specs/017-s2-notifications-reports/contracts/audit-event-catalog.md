# S2-F17 audit event catalog (P-08, T043)

**Status:** DERIVED by A (2.08) under the X-6 delegation (`backend/docs/reviews/sprint2/22-approval-record-s2-f17.md`, X-6: B, C and D "ủy quyền cho A"). It replaces the X-5 lists that record 11 asked B, C and D to send.
**Derived from:** `main` at commit `c81aafdfbde4c17dc380e373bf14e0eae9269ff0`, on 2026-12-25. Every row cites a source line at that commit. Paths are under `backend/src/main/java/vn/edu/hust/dmhust/`.
**Used by:** `notification/application/audithistory/AuditDeclarations.java` (§3) and the `gaps[]` of `GET /api/audit-history` (http-api §3).

When an owner adds, renames or removes an event type, or starts writing a domain it does not write today, this file and `AuditDeclarations` change in the same PR.

## 1 How the list was built

- Searched every `AuditEntry` built in `modules/` and passed to `AuditRecorder.record` or `AuditedOperations`, including the constants in `AccommodationAudit`, `ProfileAudit` and `IdentityAuditEvents`.
- Kept the rows whose owner is 2.04 (`application`), 2.05 (`accommodation`) or 2.06/2.07 (`finance`), and every row written with an `AuditContext` domain (`APPLICATION`, `RESIDENCY`, `FINANCE`; `platform/audit/AuditContext.java:17`).
- The review reads only `SUCCESS` rows of the searched domains (`platform/audit/AuditQuery.java`, `search`). A refused command's `REJECTED` row is never part of the history, and a row without a domain is never part of it either.
- The outcome kinds come from `notification/domain/NoticeKind.java:20-33`, the kinds a producer feed can turn into a notice.

## 2 Event types by audit domain

### 2.1 APPLICATION (owner B, 2.04, module `application`)

**Update of 2026-12-30:** B's entries now carry domain `APPLICATION` (`modules/application/application/ApplicationAudit.java`, `withContext`), so G-1 is closed. The paragraph below describes `main` at `c81aafdf`.

No row on `main` is written with domain `APPLICATION`: every 2.04 entry uses `AuditEntry.byUser` or `AuditEntry.withoutAccount` without `withContext`, so its `domain` is null (§5, G-1). The rows below are the ones B's contract (`specs/013-s2-applications/contracts/notification-producer.md` §2) assigns to `APPLICATION`.

| Event type | Business outcome it records | Record type (`target_type`) | Outcome kind it documents | Source |
| --- | --- | --- | --- | --- |
| `APPLICATION_SUBMITTED` | A student submits an application | `APPLICATION` | — | `modules/application/application/application/ManageApplicationHandler.java:117` (target `:46`) |
| `APPLICATION_EDITED` | A student edits an application | `APPLICATION` | — | `modules/application/application/application/ManageApplicationHandler.java:148` |
| `APPLICATION_WITHDRAWN` | A student withdraws an application | `APPLICATION` | — | `modules/application/application/application/ManageApplicationHandler.java:169` |
| `APPLICATION_APPROVED` | Staff approve an application | `APPLICATION` | `APPLICATION_APPROVED` | `modules/application/application/review/ManageReviewHandler.java:85` (written at `:171`, target `:39`) |
| `APPLICATION_REJECTED` | Staff reject an application | `APPLICATION` | `APPLICATION_REJECTED` | `modules/application/application/review/ManageReviewHandler.java:102` (written at `:171`) |
| `APPLICATION_REJECTED` | The review deadline passes with no review (actor `SYSTEM`) | `APPLICATION` | `APPLICATION_REJECTED` | `modules/application/application/review/ManageReviewHandler.java:131` |
| `APPEAL_FILED` | A student files an appeal | `APPEAL` | — | `modules/application/application/appeal/ManageAppealHandler.java:99` (target `:37`) |
| `APPEAL_UPHELD` | Staff uphold an appeal; a new approval is recorded | `APPEAL` | `APPEAL_DECIDED` | `modules/application/application/appeal/ManageAppealHandler.java:140` |
| `APPEAL_DISMISSED` | Staff dismiss an appeal; the rejection stands | `APPEAL` | `APPEAL_DECIDED` | `modules/application/application/appeal/ManageAppealHandler.java:163` |
| `INTAKE_CREATED` | Staff create an application window | `INTAKE` | — | `modules/application/application/intake/ManageIntakeHandler.java:70` (target `:36`) |
| `INTAKE_UPDATED` | Staff change an application window | `INTAKE` | — | `modules/application/application/intake/ManageIntakeHandler.java:98` |
| `INTAKE_PUBLISHED` | Staff publish an application window | `INTAKE` | — | `modules/application/application/intake/ManageIntakeHandler.java:124` |
| `INTAKE_CANCELLED` | Staff cancel a published window | `INTAKE` | — | `modules/application/application/intake/ManageIntakeHandler.java:143` |

### 2.2 RESIDENCY (owner D, 2.05, module `accommodation`)

Every row is written with domain `RESIDENCY` (`modules/accommodation/application/AccommodationAudit.java:39`, `:48-50`).

| Event type | Business outcome it records | Record type (`target_type`) | Outcome kind it documents | Source |
| --- | --- | --- | --- | --- |
| `CANCELLATION_REQUEST_SUBMITTED` | A student submits a cancellation request | `CANCELLATION_REQUEST` (a refused submit: `ROOM_ASSIGNMENT`, `REJECTED` row) | — | `modules/accommodation/application/AccommodationAudit.java:32`, built at `:52-64`, written at `modules/accommodation/application/cancellationrequest/ManageCancellationRequestHandler.java:91` |
| `CANCELLATION_REQUEST_WITHDRAWN` | A student withdraws a pending cancellation request | `CANCELLATION_REQUEST` | — | `modules/accommodation/application/AccommodationAudit.java:33`, built at `:85-97`, written at `modules/accommodation/application/cancellationrequest/ManageCancellationRequestHandler.java:115` |

#### 2.2.1 Update of 2026-12-30 (D's S3, S4 and S6 commands, feed of record 22 D-2)

D's commands on `main` now write these `RESIDENCY` rows too (`modules/accommodation/application/AccommodationAudit.java`), and A's `AccommodationOutcomeFeedAdapter` delivers D's four notified outcomes (S2-F14 record 26 Q13-A-2, Q13-A-3):

| Event type | Business outcome it records | Record type (`target_type`) | Outcome kind it documents | Source |
| --- | --- | --- | --- | --- |
| `ROOM_ALLOCATED` | Staff allocate a room | `ROOM_ASSIGNMENT` (assignment id) | `ROOM_ALLOCATED` | `AccommodationAudit#allocated`, written by `ManageRoomAssignmentHandler` |
| `ASSIGNMENT_CANCELLED` | Staff cancel an assignment | `ROOM_ASSIGNMENT` | `ASSIGNMENT_CANCELLED` | `AccommodationAudit#assignmentChanged`, written by `ManageAssignmentCancellationHandler#cancel` |
| `CANCELLATION_REQUEST_APPROVED`, `CANCELLATION_REQUEST_REJECTED` | Staff decide a cancellation request | `CANCELLATION_REQUEST` (request id) | `CANCELLATION_REQUEST_DECIDED` | `AccommodationAudit#decided` |
| `ROOM_TRANSFERRED` | Staff record a move | `RESIDENCY_EVENT` (the move's event id) | none on the notice's record: the `ROOM_TRANSFERRED` notice links to the new `ROOM_ASSIGNMENT` (G-5) | `AccommodationAudit#moved` |
| `CHECK_IN_RECORDED`, `STAY_CONTINUED`, `CHECK_OUT_RECORDED`, `RESIDENCY_EVENT_CORRECTED`, `RESIDENCY_EVENT_REVERSED`, `CLEARANCE_*` | Residency events and clearance | `ROOM_ASSIGNMENT`, `RESIDENCY_EVENT`, `CLEARANCE` | — (not sent to 2.08, Q13-A-2) | `AccommodationAudit` |

### 2.3 FINANCE (owner C, 2.06 and 2.07, module `finance`; and 2.08)

C's catalog was agreed in record 29 (`specs/015-s2-metering-billing/contracts/finance-audit-catalog-proposal.md`, AU-1 to AU-7). Every C row is written with domain `FINANCE` and role `FINANCE_STAFF` (`modules/finance/application/audit/FinanceAudit.java`), inside the command's transaction; replays, no-ops and refusals write none.

| Event type | Business outcome it records | Record type (`target_type`) | Outcome kind it documents | Owner | Source |
| --- | --- | --- | --- | --- | --- |
| `DEBT_REPORT_EXPORTED` | Finance Staff export the debt report (AC-S2-F17-007-04) | `DEBT_REPORT` | — | A (2.08, `notification`) | `modules/notification/application/debtreport/ManageDebtReportExportHandler.java:34`, context `:56`, written at `:117-119` |
| `METER_CREATED` | Finance Staff create a meter | `METER` | — | C (2.06) | `modules/finance/application/meter/ManageMeterHandler.java`, `create` |
| `METER_ASSIGNED` | Finance Staff assign a meter to a room | `METER` | — | C (2.06) | `modules/finance/application/meter/ManageMeterAssignmentHandler.java`, `assign` |
| `METER_REPLACED` | Finance Staff replace a meter (reason required) | `METER` (old meter) | — | C (2.06) | `modules/finance/application/meter/ManageMeterReplacementHandler.java`, `replace` |
| `READING_IMPORT_ACCEPTED` | Finance Staff accept a staged reading source | `READING_IMPORT` | — | C (2.06) | `modules/finance/application/metering/ReadingImportProcessor.java`, `accept` |
| `READING_CORRECTED` | Finance Staff correct a reading (reason required) | `READING` | — | C (2.06) | `modules/finance/application/metering/ManageReadingCorrectionHandler.java`, `correct` (internal command) |
| `TARIFF_SCHEDULED` | Finance Staff schedule a future tariff | `TARIFF` | — | C (2.06) | `modules/finance/application/tariff/ManageTariffHandler.java`, `schedule` |
| `TARIFF_AMENDED` | Finance Staff change a future tariff's price (reason required) | `TARIFF` | — | C (2.06) | `ManageTariffHandler.java`, `amendFuture` |
| `TARIFF_CANCELLED` | Finance Staff cancel a future tariff (reason required) | `TARIFF` | — | C (2.06) | `ManageTariffHandler.java`, `amendFuture` |
| `INVOICE_ISSUED` | An original invoice is issued | `INVOICE` | `INVOICE_ISSUED` | C (2.06) | `modules/finance/application/billing/ManageBillingIssueHandler.java`, `issue` (internal command) |
| `MONTH_RESULT_NO_CHARGE` | A month result is completed with no charge | `MONTH_RESULT` | — | C (2.06) | `ManageBillingIssueHandler.java`, `issue` (internal command) |
| `MONTH_RESULT_REOPENED` | A completed month result is reopened by a correction | `MONTH_RESULT` | — | C (2.06) | declared, not yet written: no command reopens a result |
| `CHARGE_ADJUSTED` | A linked adjustment is posted (reason required) | `ADJUSTMENT` | `CHARGE_ADJUSTED` | C (2.06) | `modules/finance/application/billing/ManageAdjustmentHandler.java`, `apply` (internal command) |

### 2.4 Counts

| Domain | Event types written on `main` with that domain | Event types the owner assigns to it | Of them, documenting an outcome kind |
| --- | --- | --- | --- |
| `APPLICATION` | 0 | 12 (B's contract §2 lists 3 more that are not built: `APPLICATION_RETURNED_TO_REVIEW`, `APPLICATION_CLAIMED`, `INTAKE_RANKED`) | 4 (`APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_UPHELD`, `APPEAL_DISMISSED`) |
| `RESIDENCY` | 2 | 2 | 0 |
| `FINANCE` | 12 (2.08's and 11 of C's) | 12 from C (record 29) | 2 (`INVOICE_ISSUED`, `CHARGE_ADJUSTED`) |

Rows of identity, student and housing (for example `IdentityAuditEvents`, `ProfileAudit`, `ManageBuildingHandler`) carry no domain and are outside the audit-history review.

## 3 Declarations used for gap marking

A gap (P-08) is shown when the searched record has an outcome of a declared kind, and none of the declared event types has a `SUCCESS` entry of the same record (`target_type` = `recordType`, `target_id` = `recordRef`) in the outcome's domain.

| Outcome kind | Domain | Declared event types (any one documents it) | Basis |
| --- | --- | --- | --- |
| `APPLICATION_APPROVED` | `APPLICATION` | `APPLICATION_APPROVED` | §2.1; B's contract §2 gap rule |
| `APPLICATION_REJECTED` | `APPLICATION` | `APPLICATION_REJECTED` | §2.1; B's contract §2 gap rule |
| `APPEAL_DECIDED` | `APPLICATION` | `APPEAL_UPHELD`, `APPEAL_DISMISSED` | §2.1; B's contract §2 gap rule |
| `ROOM_ALLOCATED` | `RESIDENCY` | `ROOM_ALLOCATED` | §2.2.1 |
| `ASSIGNMENT_CANCELLED` | `RESIDENCY` | `ASSIGNMENT_CANCELLED` | §2.2.1 |
| `CANCELLATION_REQUEST_DECIDED` | `RESIDENCY` | `CANCELLATION_REQUEST_APPROVED`, `CANCELLATION_REQUEST_REJECTED` | §2.2.1 |
| `INVOICE_ISSUED` | `FINANCE` | `INVOICE_ISSUED` | §2.3; record 29 AU-7 (target `INVOICE` / invoice id = the outcome's record) |
| `CHARGE_ADJUSTED` | `FINANCE` | `CHARGE_ADJUSTED` | §2.3; record 29 AU-7 (target `ADJUSTMENT` / adjustment id = the outcome's record) |
| `PAYMENT_CLAIM_CONFIRMED` | `FINANCE` | `PAYMENT_POSTED` | record 29 P-5/AU-8; C's `ManageReceiptPostingHandler` (target `PAYMENT_ACTION` / F16 action id = the outcome's record); S2-F15 receipt-posting-handoff-v1 §7 |
| `PAYMENT_POSTING_CORRECTED` | `FINANCE` | `PAYMENT_POSTING_CORRECTED` | as above |

No other kind is declared, so no other kind makes a gap (§4).

## 4 Outcomes with no audit event type (the gaps P-08 cannot yet mark)

These outcome kinds exist in a producer contract, but no code on `main` writes an audit entry that documents them. Until their owner writes one, 2.08 has nothing to compare and marks no gap for them; their history can look complete when it is not.

| Outcome kind | Owner | Required by | Feed on `main` | Audit entry on `main` |
| --- | --- | --- | --- | --- |
| `ROOM_TRANSFERRED` | D (2.05) | AC-S2-F14-009-03 | built (`AccommodationOutcomeFeedAdapter`) | `ROOM_TRANSFERRED` on the move's `RESIDENCY_EVENT`, not on the `ROOM_ASSIGNMENT` the notice links to (G-5) |
| `PAYMENT_CLAIM_REJECTED` | C-F16 (2.07) | as above | not built: no producer on `main` | none |

Update of 2026-12-30: `ROOM_ALLOCATED`, `ASSIGNMENT_CANCELLED` and `CANCELLATION_REQUEST_DECIDED` left this table; they are declared in §3.

The two reminder kinds (`REMINDER_BEFORE_DUE`, `REMINDER_FIRST_OVERDUE`) are 2.08's own notices, not producer outcomes, and need no audit entry.

## 5 Differences between the code and the owners' contracts

| ID | Difference | Effect on gaps | Owner |
| --- | --- | --- | --- |
| G-1 | B's contract §2 says every 2.04 row is written with `domain = APPLICATION`; the code sets no `AuditContext` (§2.1). | Once B's feed delivers outcomes, every 2.04 record with a notice shows a gap, because its entries are not in the reviewed history. The gap is correct: the review cannot show those entries. | B |
| G-2 | B's contract §3 gives `APPEAL_DECIDED` the link target `APPEAL` / "application reference", while `APPEAL_UPHELD` and `APPEAL_DISMISSED` target the appeal id (`ManageAppealHandler.java:142`, `:165`). | If the feed names the application, the record type and reference do not match the entry, and the gap never closes. | B, with A |
| G-3 | B's contract §3 names the feed's `recordRef` "application reference"; the 2.04 entries' `target_id` is the application id (`ManageReviewHandler.java:176`). | As G-2, if the reference is not the id. | B, with A |
| — | **Update of 2026-12-30:** G-1 to G-3 are closed on `main`. B writes its entries with domain `APPLICATION`; B's feed (`ApplicationOutcomeFeedAdapter`) links `APPEAL_DECIDED` to `APPEAL` / appeal id and the two application kinds to `APPLICATION` / application id, the targets of the matching entries (CHECK `ck_application_outcome_kind`, `application-011`). `ApplicationNoticeIT` and `AccommodationOutcomeFeedIT` read the real feeds. | — | — |
| G-5 | A move's `ROOM_TRANSFERRED` entry targets the move's residency event; its notice links to the new assignment (Q13-A-3). | The new assignment's history cannot show the move's entry, and no gap is marked for it. Closing it needs either the entry on the assignment or a notice link to the event: a decision of D and A. | D, with A |
| G-4 | Notices are deleted after 12 months (US-S2-F17-009), and 2.08 learns of an outcome only from its notice. | An outcome older than 12 months is no longer known, so it makes no gap. | A |
