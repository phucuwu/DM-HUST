# Future utility tariff amendment HTTP candidate

Status: C-owned backend candidate; lead and consumer contract review remains open.
Source: Metering/Billing BSP section 2.2, `http-api.md` tariff amendment row, and `openapi.proposed.json` `TariffAmendmentCreate`.

`POST /api/finance/utility-tariffs/{tariffId}/amendments` consumes bounded UTF-8 JSON and returns `201` with the existing `FinanceTariff` envelope. It is exposed only with the existing `dms.finance.tariff-read-api.enabled` candidate flag. The path tariff UUID and body fields are checked after Finance preflight and a fresh locked `FINANCE_TARIFF_MANAGE` check. Session cookie and CSRF rules are unchanged. All active Finance Staff can submit; no second reviewer is required.

The body has exactly `requestId`, `expectedRevision` (positive decimal string), `sourceCorrectionId`, `action`, `unitPrice`, `reason`, and `evidenceReference`. `SUPERSEDE_FUTURE` requires a decimal price in the existing `NUMERIC(18,6)` lexical range. `CANCEL_FUTURE` requires explicit JSON null price. The evidence must be a retained `CORRECTION` item created no later than posting. The existing command checks the actual assignment/meter, locks the meter, rereads the schedule, and permits only an unused future month. It writes the linked source correction and immutable tariff revision with request replay in one transaction. Same request and body returns the original response; changed body conflicts. No current or historical price is overwritten.

Errors use the existing envelope: `400` malformed/unsupported input, `401` unauthenticated, `403` missing permission/CSRF or revoked role, `404` unknown tariff, `409` stale/protected schedule, evidence conflict or changed request, `500` failed/corrupt producer. Rollback includes request, correction origin and tariff history. `CORRECT_EFFECTIVE` remains outside this candidate: it requires the protected charge correction workflow and is rejected as unsupported input rather than silently applying a future amendment. The draft OpenAPI lists that third action, so consumer/lead review must freeze the split before production activation. No existing agreed Sprint 1 endpoint changes.

Actual runtime/OpenAPI and PostgreSQL HTTP proof is required at the candidate SHA. No frontend artifact is modified.
