# S2-F17 HTTP API (proposal for G2 and the frontend handoff)

**Status:** PROPOSAL. Every endpoint follows the existing conventions:

- cookie session, refresh and XSRF unchanged;
- the shared response envelope and pagination names;
- error codes as APISPEC §5 maps them;
- existence hiding: a record the caller may not see is `404 NOT_FOUND`, the same as a missing one.

The OpenAPI schema is exported and linted as for every module. The frontend builds the screens after the Sprint 2 backend ([DEC17] L-5).

## 1 Student (wave 1, except the preference)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/me/notices?page&size` | Own notices, newest first | `items[]` (`id`, `kind`, `recordType`, `recordRef`, `createdAt`, `read`), `unreadCount`, page fields | 002-01 |
| `POST /api/me/notices/{id}/read` | Mark Read; idempotent | `204`; `404` for a notice not the caller's | 002-02, 002-03 |
| `POST /api/me/notices/{id}/open` | Mark Read and get the link target | `200` `{recordType, recordRef}`; `404` as above. The record is then read through its own producer endpoint, which rechecks access (research R-04) | 002-04 |
| `GET /api/me/notification-preference` | Own business-email preference (wave 2) | `{businessEmails: boolean}` | 003-03 |
| `PUT /api/me/notification-preference` | Change it (wave 2) | `200` with the new value | 003-02, 003-03 |

Only a signed-in Student, for their own data (role plus ownership, [DEC17] L-1).

**Wave 2 preference (its table passed G6 N2, record 19; data model §1.4):**

- there is no path parameter: the account is always the caller's own, so no other student's preference can be named (003-03);
- `GET` with no stored row answers `{"businessEmails": true}`, the default (003-01);
- `PUT` body `{"businessEmails": boolean}`; a missing or non-boolean value is `400 VALIDATION_FAILED`; repeating the same value is idempotent and answers `200`;
- any role other than Student is `403`; anonymous is `401` (010-01);
- 2.03 credential and recovery emails ignore this preference (003-03).

## 2 Finance Staff: debt report (wave 1)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/finance/debt-report?reference&studentId&billingMonth&status&page&size` | Report at `reference`, default now. `status` is one of `OUTSTANDING` (default), `SETTLED`, `CREDIT` and `ALL`, repeatable | `reference`, `coverage`, `filters`, `rows[]`, `studentTotals[]`, `totals` (`outstanding`, `overdue`, `credit`), `flags[]` (incomplete or unreconciled results), `resultFingerprint` | 006-01 to 006-06 |
| `GET /api/finance/debt-report.csv?reference&…&fingerprint` | The same rows as CSV | `200 text/csv` with the reference on every row; `409 REPORT_CHANGED` when the recomputed fingerprint differs; `409 REPORT_INCOMPLETE` when a result is flagged; `403` without the export operation | 007-01 to 007-04 |

- **Operations:** `FINANCE_DEBT_REPORT_READ` and `FINANCE_DEBT_REPORT_EXPORT` ([DEC17] L-1).
- **Row fields:** `invoiceRef`, `studentAccountId`, `studentId`, `studentName` (the Student ID and full name from `student.contract.StudentLabels`, record 34; both `null` for a student without a known label), `billingMonth`, `dueDate`, `originalCharges`, `netAdjustments`, `adjustedCharges`, `netConfirmedReceipts`, `outstanding`, `credit`.
- **Amounts:** whole VND as integers.

## 3 Audit history (wave 1)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/audit-history?domain&recordType&recordRef&eventType&actorId&from&to&cursor&size` | Search, newest first. `domain` is `FINANCE` or `ACCOMMODATION` | `items[]` (`id`, `domain`, `eventType`, `actorId`, `actorRole`, `recordedAt`, `effectiveAt`, `recordType`, `recordRef`, `changes` (`before`, `after`), `reason`, `correctsId`, `correctedBy[]`), `gaps[]` (`domain`, `outcomeKind`, `expectedEventTypes[]`, `recordType`, `recordRef`, `outcomeRecordedAt`), `size`, `hasMore`, `nextCursor` | 008-01 to 008-06 |

- **`FINANCE`:** needs `FINANCE_AUDIT_READ`, across the dormitory.
- **`ACCOMMODATION`:** needs `ACCOMMODATION_AUDIT_READ`; only entries the source's scope check accepts.
- **Both:** an entry out of scope is never returned, and its id answers `404`. Credentials, receipt files and profile files are never in `changes` (008-05).
- **Paging (cursor, not page number):** the scope check filters after reading, so there is no exact total. `cursor` is the opaque `nextCursor` of the previous page (absent for the first page). It names the last entry read, in scope or not, and the next page goes on with the entries after it in the newest-first order, so an entry recorded between two requests neither repeats nor hides one (it shows on a new first page). `size` is 1 to 100, default 20. A page reads at most five chunks of candidates; it may then hold fewer than `size` items, even none, while `nextCursor` is set. `nextCursor` is `null` and `hasMore` is `false` once every matching entry has been read. A malformed cursor or size answers `400 VALIDATION_FAILED`.
- **Links:** `correctsId` and `correctedBy[]` name only entries the caller may see; a link to an out-of-scope entry is left out (`correctsId` is `null`).
- **Gaps (008-06, P-08; T043):** filled only when the search names one record, with both `recordType` and `recordRef`; otherwise `[]`. One item per outcome kind that 2.08 holds a notice of for that record, when none of the kind's declared event types ([audit-event-catalog.md](audit-event-catalog.md) §3) has an entry of the record in the outcome's domain. `expectedEventTypes[]` is sorted; `outcomeRecordedAt` is the earliest outcome of that kind. The actor and time filters do not narrow the gaps; an `eventType` filter keeps only the gaps that type would document. `ACCOMMODATION` gaps are shown only for a record the source's scope check (`recordInScope`) accepts, so a gap reveals nothing out of scope. Gaps describe the record, so every page of one search holds the same `gaps[]`. A kind with no declared event type never makes a gap (catalog §4).
- **Not yet built:** there is no read-by-id route yet, so the `404` above applies once one is added.

## 4 Failure queues (wave 2; G6 N2 PASS, record 19)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/notice-failures?team&page&size` | Failed deliveries of the caller's team | `items[]` (`id`, `kind`, `recordType`, `recordRef`, `attempts`, `lastErrorClass`, `failedAt`) | 005-02, 005-03 |
| `POST /api/notice-failures/{id}/retry` | One more attempt of the same delivery | `200` with the new status; `404` when out of the caller's scope | 005-04 |

`team = FINANCE` needs `FINANCE_NOTICE_FAILURE_MANAGE`. `team = ACCOMMODATION` needs `ACCOMMODATION_NOTICE_FAILURE_MANAGE` and the scope check (P-06). The email address is never returned.

Proposed details (the entries are `FAILED` delivery rows, data model §1.5):

- `team` is required, one of `FINANCE` and `ACCOMMODATION`; another value is `400 VALIDATION_FAILED`; a team whose operation the caller lacks is `403`;
- the list is ordered by `failedAt` descending, then `id`, with the shared page fields;
- `{id}` is the delivery id. An id that does not exist, belongs to another team, or is out of the caller's scope answers `404 NOT_FOUND` (existence hiding);
- `POST …/retry` answers `200 {"id", "status"}`. Only a `FAILED` delivery is re-queued (`PENDING`, sent by the next delivery run); a delivery of the caller's team that is no longer `FAILED` is left unchanged and its current status is returned (tasks-wave2 T126). Two concurrent retries of one entry send at most one email (005-04);
- the operations already exist in the catalog (`FINANCE_NOTICE_FAILURE_MANAGE`, `ACCOMMODATION_NOTICE_FAILURE_MANAGE`, OPEN-01 delivered);
- AC 005-03: OPEN-11 was resolved by record 34 ("all" for 2.04 entries); `RealScopeAccessIT` proves both scope checks for real.

## 5 Error codes added

| Code | Status | When |
| --- | --- | --- |
| `REPORT_CHANGED` | 409 | The permitted result changed since it was viewed; refresh the report |
| `REPORT_INCOMPLETE` | 409 | A needed balance is incomplete or unreconciled; no CSV for it |
