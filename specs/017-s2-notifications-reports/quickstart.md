# S2-F17 quickstart: how each wave is proven

Run from `backend/` with Docker running:

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test='Notice*IT,DebtReport*IT,AuditHistory*IT'
./mvnw verify
```

Test data is synthetic. A producer that has not delivered is replaced by a test-scope double only (never in a production profile), and its cross-owner check is reported NOT RUN. Endpoints are in [contracts/http-api.md](contracts/http-api.md); tables in [data-model.md](data-model.md).

## Wave 1

| # | Scenario | Expected | AC | Test |
| --- | --- | --- | --- | --- |
| 1 | Each producer double publishes one outcome of every kind of AC 001-01 | One notice per outcome for the owner; another student has none | 001-01 | `NoticeCreationIT` |
| 2 | The same outcome read three times, and by two pollers at once | One notice | 001-02 | `NoticeConcurrencyIT` |
| 3 | A producer command; 2.08 stopped; then a delivery failure | The command commits unchanged; the outcome's recorded time is kept | 001-03 | `NoticeCreationIT` |
| 4 | A correction event after an outcome | A second notice; the first is kept | 001-04 | `NoticeCreationIT` |
| 5 | Every notice and email template | Only kind, reference and next step; no amount or reason | 001-05 | `NoticeContentTest` |
| 6 | 50 outcomes committed while the poller is stopped, then restarted twice | 50 notices, in producer order, none twice | 001-06 | `NoticeConcurrencyIT` |
| 7 | Two students list, read and open notices | Each sees only their own; another's id answers 404; open returns only the link target | 002-01 to 002-04 | `NoticeApiIT` |
| 8 | The BSP review example at a reference | 650,000 VND outstanding; the Pending claim ignored; 20,000 VND credit separate | 006-01 to 006-03 | `DebtReportIT` |
| 9 | Filters, defaults and totals over a seeded month | Totals equal the row sums and the balance double's 2.06 balances | 006-04, 006-05 | `DebtReportIT` |
| 10 | An incomplete balance | Flagged; no final total; CSV refused with `REPORT_INCOMPLETE` | 006-06, 007-03 | `DebtReportIT` |
| 11 | View, then export; view, post a receipt, then export | Identical rows with the reference on each; then `REPORT_CHANGED` | 007-01, 007-02 | `DebtReportExportIT` |
| 12 | An export | One audit entry with counts and filters, no amounts | 007-04 | `DebtReportExportIT` |
| 13 | Finance Staff search a reversed posting by invoice | Original and correction, linked; no accommodation entry | 008-01 to 008-03 | `AuditHistoryIT` |
| 14 | Accommodation Staff of building A search allocations in A and B | Only A's entries; B's id answers 404 | 008-04 | `AuditHistoryScopeIT` |
| 15 | An entry with credential, receipt or file fields in its values | None of them shown | 008-05 | `AuditHistoryIT` |
| 16 | An outcome with no declared audit entry | A gap marker | 008-06 | `AuditHistoryIT` |
| 17 | Every endpoint called by each role | Only the granted role succeeds | 010-01 | `NotificationAuthorizationIT` |

## Wave 2

| # | Scenario | Expected | AC | Test |
| --- | --- | --- | --- | --- |
| 18 | Default preference, then opt-out, then opt-in | Email while enabled; none after opt-out; later notices only after opt-in; in-app always | 003-01 to 003-03 | `NoticeEmailIT` |
| 19 | Invoices due in 2, 3 and 4 days, due yesterday and the day before, paid, with a Pending claim; run the job twice; run at 23:30 and 00:30 Vietnam time | Reminders only for the 3-day and first-overdue occurrences with a positive posted balance, once each, on the right Vietnam date | 004-01 to 004-04 | `ReminderIT` |
| 20 | A mail server that refuses | Attempts at 0, 5 and 30 minutes (mutable clock); then one Finance queue entry | 005-01, 005-02 | `DeliveryRetryIT` |
| 21 | Accommodation staff in and out of scope list the queue; two concurrent retries | Scoped entries only; one email | 005-03, 005-04 | `DeliveryRetryIT` |
| 22 | An opted-out student | No attempt and no queue entry | 005-05 | `NoticeEmailIT` |
| 23 | Notices aged 12 months minus and plus one day | Only the older is deleted; source and audit rows untouched | 009-01, 009-02 | `NoticeCleanupIT` |

## Done for a wave

1. Every AC of the wave has a test method tagged with it, passing in a real CI run.
2. `./mvnw verify` passes from a clean checkout.
3. `trace.py validate --strict` and `evidence --strict` pass, once PR #45 is merged and the registry delta is applied.
4. Each producer's cross-owner check is run against its real implementation, or reported NOT RUN.
