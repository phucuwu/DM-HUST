# Authorized Finance history reads

These internal handlers reuse the current Finance actor guard and published identity contracts. They expose no HTTP endpoint and are not student or Accommodation Staff access paths. Active Finance staff can query across buildings.

| Handler method | Required operation | Data |
| --- | --- | --- |
| ReadMeteringHandler.findImport/readImportRows | FINANCE_READING_READ | Retained import metadata and bounded row diagnostics, excluding retained file bytes |
| ReadMeteringHandler.findReading/readReadingHistory | FINANCE_READING_READ | Current reading and retained revisions |
| ReadTariffHandler.findTariff/readTariffHistory | FINANCE_TARIFF_READ | Current tariff and retained revisions |
| ReadBillingHandler.findMonthResult/readMonthResultHistory | FINANCE_BILLING_READ | Current monthly result and retained revisions |
| ReadBillingHandler.readInvoiceAdjustments | FINANCE_INVOICE_READ | Adjustments linked to the requested original invoice |

Authorization precedes argument validation and repository access, including missing-resource queries. History pages require nonnegative page and size 1..100. Repository ordering and total semantics are preserved. An absent resource remains absent rather than a fabricated zero result. Import diagnostics retain the original file report order and total even beyond the last page; no file content is returned by this diagnostic method.

Source basis: BIL sections 2.1–2.4; US-S2-F15-002/003/006/007 and their existing ACs; authorization follows US-S2-F15-001 and BR-AUTH-03/04/49. No new business rule or consumer approval is inferred.

`FinanceReadHandlersTest` checks denied access to all nine methods without any data access, exact operation selection, invalid pagination across all history paths, missing resources and original import-report pagination. Focused local Maven tests and SpotBugs passed. HTTP DTO/status/cookie/CSRF contracts, production Finance migration activation, actual source admission and consumer review remain separate. The uncommitted issuance/correction/receipt/readiness adapters are not included in this delivery.
