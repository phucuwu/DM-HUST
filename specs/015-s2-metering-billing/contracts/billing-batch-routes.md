# Billing batch routes — as built

**Scope:** T085–T097, T139 (route part), T214–T216; F15-remaining-tasks §2.2. Built on [billing-batch-read-prerequisites.md](billing-batch-read-prerequisites.md) (AGREED, B-1..B-6) under record 31 (G6 PASS for B-1 and R-8; routes switched on when their tests pass). Wire shapes follow [http-api.md](http-api.md) and `BatchCreate`, `Batch`, `IssueBatch`, `IssueResult` in [openapi.proposed.json](openapi.proposed.json), with the B-4 additions. No AC status changes; the ACs keep their registry status until reviewed.

## Schema

- `finance/020-finance-billing-batch.xml`: `finance_billing_batch` (one row per completed prepare request, FK to that `finance_request`, `selected_count` 1..250, preparer = request actor) and `finance_billing_batch_case` (PK batch + student, FK to the exact `finance_month_result_revision` (id, result, revision, state) the preparer left current; `preserved_completed` exactly when the state at preparation was not `PREVIEW`). Both have the Finance append-only trigger. Not financial records (B-6).
- `finance/021-finance-guard-read-indexes.xml` (R-8): `ix_finance_line_room_type_month`, partial `ix_finance_month_result_no_charge`, `ix_finance_outcome_owner_stream`. The generated-obligation read now finds issued lines in three branches (room, room type, student) so each uses an index. The room branch relies on `ix_finance_line_room_kind_month` from open PR #187, not repeated here; the student branch uses existing unique and owner indexes.

## Routes

Property `dms.finance.billing-batch-api.enabled` (on in `application.yml`). All routes: Finance permission checked before the body or path is parsed; unsafe calls need the existing CSRF double submit; errors use the shared envelope and never echo input or SQL.

| Route | Behaviour |
| --- | --- |
| `POST /api/finance/billing-batches` → 201 `Batch` | `FINANCE_BILLING_PREPARE`. Strict body: exactly `billingMonth` (first day), `studentAccountIds` (1..250, unique UUIDs), `requestId`. Locks the selected student accounts (shared, ascending; unknown or non-student → 404), then runs the production preparer with the production `MonthlyChargeAdmission`, which retains the batch and cases in the same transaction. Replay of the same request returns the same batch id (B-2); another payload → 409 `IDEMPOTENCY_CONFLICT`; a month not yet ended in Vietnam → 400 on `billingMonth`. |
| `GET /api/finance/billing-batches/{batchId}` → 200 `Batch` | `FINANCE_BILLING_READ`, any active Finance actor (B-3). One statement: batch, cases, current result and revision (B-5). Fields: `id`, `billingMonth`, `revision` (as prepared), `preparedAt`, `stale` (current selection revision ≠ prepared), `ready` (not stale and every case a complete `PREVIEW` or a completed `ISSUED`/`NO_CHARGE`), `cases[]` with `studentAccountId`, `state`, `complete`, `lines` (retained v1 explanation), `totalVnd` (null when incomplete), `reasons` (coverage reason codes). Unknown id → 404. |
| `POST /api/finance/billing-batches/{batchId}/issue` → 200 `IssueResult` | `FINANCE_BILLING_ISSUE`. Strict body: exactly `expectedRevision`, `dueDate`, `requestId`. `expectedRevision` must be the batch's revision, then the existing issuer recomputes every pending case, rechecks housing (G-3 a), issues all or nothing and publishes once. `revision` echoes the issued revision; `invoiceIds` and `noChargeResultIds` list the completed output of every selected case (new or found). |

Refusals: 409 `BILLING_BATCH_NOT_READY` (an incomplete or unreconciled case), 409 `REVISION_CONFLICT` (batch or source changed since preparation, or another revision), 409 `CONCURRENT_RETRY` (a concurrent command changed the selection, or lock contention after the platform retries), 400 on `dueDate` (before the issuance date) or a malformed body.

## Evidence (PostgreSQL)

`FinanceBillingBatchHttpIT` (real allocation/residency, housing rent, sessions, CSRF): ready batch → one original invoice per student-month with retained rent attribution, replay, B-3/B-5 reads, preserved rerun; month-end and due-date boundaries; one incomplete case blocks the batch with its reasons and null total; staleness from a newer preparation and from a late residency correction; complete NO_CHARGE without an invoice; prepare replay and idempotency conflict, an injected failure at the last outcome rolls everything back and the same request then recovers, two concurrent issues issue once; outcomes published once and not at all on refusal; authorization and CSRF. `BillingBatchSchemaIT`: constraints, immutability, fresh and upgrade migration. `FinanceRouteSecurityMatrixHttpIT` includes the three routes.

Utility is still always incomplete in production admission. Positive cases use rooms the test declares without metered utility (the same labelled fixture as `MonthlyChargeAdmissionIT`); every other room gets the production answer.

## Open

- FC-2: the early student FK parent lock is still D/lead work; the route takes the student account share locks through `AccountStatusQuery.lockAllForShare`.
- Utility producer (full-room roster) on another branch; until then a metered room's case is incomplete and blocks issue.
- `db_links` for the two changesets need DB registry ids, which were not allocated to this delivery.
