# Residency correction after issuance

`POST /api/finance/billing-results/{resultId}/residency-corrections`, operation `FINANCE_CHARGE_ADJUST`, enabled with `dms.finance.result-reopen-api.enabled`. It serves AC-S2-F15-004-06 and AC-S2-F15-007-02 (BIL section 2.4). It records no approval.

## Request and response

The body has exactly `expectedRevision`, `sourceCorrectionId`, `evidenceReference` (a CORRECTION evidence), `reason` (1 to 1000 code points) and `requestId`. The response has the shape of the reopen response; `cases[0].totalVnd` is the recalculated total of the month.

| Status | When |
| --- | --- |
| 200 | Correction accepted, or the original answer of a repeated `requestId` |
| 400 | `VALIDATION_FAILED` |
| 401, 403 | Not signed in; no permission or CSRF |
| 404 | Unknown result |
| 409 `REVISION_CONFLICT` | The result has a newer revision |
| 409 `IDEMPOTENCY_CONFLICT` | `requestId` was used for other values |
| 409 `CORRECTION_CONFLICT` | The residency facts have not changed, the evidence is not usable, `sourceCorrectionId` is used, or the month cannot be recalculated completely |
| 409 `CONCURRENT_RETRY` | A source changed during the request |

## Behaviour

- The facts come from Accommodation through C-09. The client sends no nights or amounts. A check-in, transfer, checkout, corrected event or reversed event is seen by its effect on the month.
- The facts of a month are the student's segments and the billable nights each utility share rests on. Their digest is kept with a sequence number in `finance_source_correction` (`source_kind` `RESIDENCY`, `source_id` the month result). No schema change was needed.
- An issued month gets one linked adjustment: the recalculated total minus what is already posted. The invoice, its lines and its due date do not change. A later correction adds another linked adjustment.
- A preview is recalculated into a new revision. A no-charge month with a positive total is reopened as a preview and is billed by a normal issuance. Neither gets an adjustment.
- Equal facts are refused and keep nothing, so a repeat or a race posts once. If a reading or tariff correction already posted a residency change that was later withdrawn, equal facts are accepted while a difference is left to take back.
- A passed expected end is not a change: a CheckedIn stay is billed until its checkout.

## Open choices

- Finance staff start the correction; a residency change does not start it by itself.
- One request corrects one student's month. Co-residents whose utility share moved each need their own request, and the response does not list them.
