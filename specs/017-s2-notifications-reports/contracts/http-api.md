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

## 2 Finance Staff: debt report (wave 1)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/finance/debt-report?reference&studentId&billingMonth&status&page&size` | Report at `reference`, default now. `status` is one of `OUTSTANDING` (default), `SETTLED`, `CREDIT` and `ALL`, repeatable | `reference`, `coverage`, `filters`, `rows[]`, `studentTotals[]`, `totals` (`outstanding`, `overdue`, `credit`), `flags[]` (incomplete or unreconciled results), `resultFingerprint` | 006-01 to 006-06 |
| `GET /api/finance/debt-report.csv?reference&…&fingerprint` | The same rows as CSV | `200 text/csv` with the reference on every row; `409 REPORT_CHANGED` when the recomputed fingerprint differs; `409 REPORT_INCOMPLETE` when a result is flagged; `403` without the export operation | 007-01 to 007-04 |

- **Operations:** `FINANCE_DEBT_REPORT_READ` and `FINANCE_DEBT_REPORT_EXPORT` ([DEC17] L-1).
- **Row fields:** `invoiceRef`, `studentId`, `studentName`, `billingMonth`, `dueDate`, `originalCharges`, `netAdjustments`, `adjustedCharges`, `netConfirmedReceipts`, `outstanding`, `credit`.
- **Amounts:** whole VND as integers.

## 3 Audit history (wave 1)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/audit-history?domain&recordType&recordRef&eventType&actorId&from&to&page&size` | Search. `domain` is `FINANCE` or `ACCOMMODATION` | `items[]` (`id`, `domain`, `eventType`, `actorId`, `actorRole`, `recordedAt`, `effectiveAt`, `recordType`, `recordRef`, `changes`, `reason`, `correctsId`, `correctedBy[]`), `gaps[]`, page fields | 008-01 to 008-06 |

- **`FINANCE`:** needs `FINANCE_AUDIT_READ`, across the dormitory.
- **`ACCOMMODATION`:** needs `ACCOMMODATION_AUDIT_READ`; only entries the source's scope check accepts.
- **Both:** an entry out of scope is never returned, and its id answers `404`. Credentials, receipt files and profile files are never in `changes` (008-05).

## 4 Failure queues (wave 2)

| Method and path | Purpose | Result | AC |
| --- | --- | --- | --- |
| `GET /api/notice-failures?team&page&size` | Failed deliveries of the caller's team | `items[]` (`id`, `kind`, `recordType`, `recordRef`, `attempts`, `lastErrorClass`, `failedAt`) | 005-02, 005-03 |
| `POST /api/notice-failures/{id}/retry` | One more attempt of the same delivery | `200` with the new status; `404` when out of the caller's scope | 005-04 |

`team = FINANCE` needs `FINANCE_NOTICE_FAILURE_MANAGE`. `team = ACCOMMODATION` needs `ACCOMMODATION_NOTICE_FAILURE_MANAGE` and the scope check (P-06). The email address is never returned.

## 5 Error codes added

| Code | Status | When |
| --- | --- | --- |
| `REPORT_CHANGED` | 409 | The permitted result changed since it was viewed; refresh the report |
| `REPORT_INCOMPLETE` | 409 | A needed balance is incomplete or unreconciled; no CSV for it |
