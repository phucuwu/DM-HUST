# Billing batch read prerequisites — AGREED

**Status:** AGREED on 2026-12-30 by the lead/architect (B-1, B-2, B-5, B-6), A (B-3) and the frontend lead (B-4), with C (A acting for C): [record 29](../../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md). Proposed by A acting for C (record 27, PR #242, merged). Design note only; no code, schema or route on this branch.
**Scope:** F15-remaining-tasks §1.3 item 5; T085–T097, T139; offered routes `POST /api/finance/billing-batches`, `GET /api/finance/billing-batches/{batchId}`, `POST …/{batchId}/issue` ([http-api.md](http-api.md)); schemas `BatchCreate`, `Batch`, `IssueBatch`, `IssueResult` in [openapi.proposed.json](openapi.proposed.json).
**Builds on:** [server-preparation-v1.md](server-preparation-v1.md), [issue-selection-read.md](issue-selection-read.md), [issue-persistence.md](issue-persistence.md), [admitted-issue-v1.md](admitted-issue-v1.md).

## 1 What exists on `main`

| Piece | Holds | Gap for the GET |
| --- | --- | --- |
| `ManageBillingPrepareHandler.prepare(actor, requestId, month, students)` → `Outcome(month, batchRevision, results[])` | Per student: result id, revision, state, current revision id, `preservedCompleted` | **No batch id.** The outcome lives only as `finance_request.response_json` under PK `(actor, BILLING_PREPARE_ADMITTED_V1, month, requestId)` — not addressable by an opaque id, and only by the same actor |
| `finance_month_result` + immutable `finance_month_result_revision` (`basis_json`, `source_coverage_json`, `recorded_at`, `actor_id`) | The preview lines/total (`MonthlyChargeBasis` preview JSON) and the coverage `{complete, reasons[]}` per student — i.e. the exception details | Retained per result revision; reachable once the batch says which revision |
| `ManageBillingIssueHandler.batchRevision(selections)` | Digest over sorted `student:month:state:result:revision:…` | Recomputable from the current selection; tells whether the batch is still current |
| `BillingIssueSelectionReadRepository.read(month, students)` | Current state per selected student (`MISSING/PREVIEW/ISSUED/NO_CHARGE`) in one statement | — |
| `MonthlyChargeAdmission` | **No production implementation** (needs D/housing sources, §2.1–2.2 of the task list) | Blocks a real prepare, hence a real batch |

## 2 Storage of a prepared batch (B-1)

A dedicated immutable Finance table pair (**needs a reviewed changeset, G6 — not added here**):

```
finance_billing_batch(id uuid PK,            -- opaque batchId, server-generated in prepare
  billing_month date, batch_revision varchar(128), prepared_by uuid, prepared_at timestamptz(6),
  request_actor uuid, request_operation, request_resource, request_id   -- FK to the finance_request row that created it
  selected_count int 1..250)                  -- immutable trigger as other Finance history
finance_billing_batch_case(batch_id, student_account_id,   PK(batch_id, student_account_id)
  result_id uuid, result_revision bigint, result_revision_id uuid,   -- FK to finance_month_result_revision(id,result_id,revision,state)
  state_at_prepare varchar(16), preserved_completed boolean)
```

- `prepare` inserts both inside its existing transaction, before `publish`, and returns `batchId` in `Outcome` (the request replay returns the same id).
- Exception details are **not copied**. The case keeps the result revision it was prepared from, for history and for the `stale` check; the GET shows the current revision of the same result (§3, B-5). Nothing is recomputed on read.
- Batch rows are not financial records: they do not take the ten-year financial retention (B-6). They point to results that do; no disposal job is designed here.

Alternative without a table: derive `batchId = UUIDv5(actor, requestId, month)` and look it up in `finance_request` by operation and JSON — rejected: no index without a changeset anyway, actor-bound, and a cache row is not a business record.

## 3 GET `/billing-batches/{batchId}` read model

One statement: batch row → cases → **current** result and its current revision. B-5: after an issue or reopen, the GET follows the current results; the revision stored at preparation is used only for `stale`.

| `Batch` field | Source |
| --- | --- |
| `id` | `finance_billing_batch.id` |
| `revision` | stored `batch_revision` (as prepared) |
| `stale` | current `batchRevision(read(month, students))` ≠ stored `batch_revision` |
| `ready` | not `stale`, and every case is either a `PREVIEW` with `complete=true` in its current revision or an already completed `ISSUED`/`NO_CHARGE` result (preserved by `prepare` and accepted by issue as `BillingIssuePolicy.Completed`, [admitted-issue-v1.md](admitted-issue-v1.md)) |
| `cases[].studentAccountId` | case row |
| `cases[].state` | current `finance_month_result.state` (`PREVIEW/ISSUED/NO_CHARGE`) |
| `cases[].complete` | `source_coverage_json.complete` of the result's **current** revision |
| `cases[].lines`, `totalVnd` | basis JSON of the **current** revision: the preview for `PREVIEW`, the issued basis for `ISSUED`, zero for `NO_CHARGE` (`totalVnd` null when incomplete — `MonthlyChargeBasis` already forbids a total on incomplete basis) |
| `cases[].reasons` | `source_coverage_json.reasons` of the current revision (codes only, no evidence bytes, no other residents' identities) |

Agreed additions to the DTO (B-4): `billingMonth`, `preparedAt`, `stale` and per case `state`, so a later issue or reopen is visible with the current amounts.

Authorization: `FINANCE_BILLING_READ` via `FinanceActorGuard.requireRead` before parsing the path id; unknown id → 404; any active Finance actor may read any batch (one Finance actor role, cross-building; B-3 = A).

## 4 What C can build now vs what waits

| Now (C only) | Waits for the real prepare flow |
| --- | --- |
| Pure `Batch` projection from retained revisions (lines/total/reasons decoding with the existing strict JSON readers) + unit tests | Any batch row in a real database: prepare needs a production `MonthlyChargeAdmission` (D residency + housing rent facts, §2.1) |
| Validation: path id, 250-case bound, staleness rule, `ready` rule, incomplete → null total | GET end-to-end acceptance (T085–T090) — must return an actual retained batch |
| Read repository + adapter against fixture rows **after** the changeset is reviewed (G6) | POST issue bound to `batchId` + `expectedRevision` (`IssueBatch`) |
| HTTP controller behind an off-by-default property, with Identity/CSRF tests on fixture batches | Activation (T139) and consumer review |

Existing `GET /billing-results/{id}` and its history already cover a single result independently of batches.

## 5 Decisions needed

Answered on 2026-12-30, relayed by the user: [record 29](../../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md). §§2–3 already follow these answers.

| # | Question | Owner | Answer |
| --- | --- | --- | --- |
| B-1 | Store prepared batches in a dedicated immutable table pair (proposed) — approve the changeset under G6 | Lead + architect (G6) | Agreed; the changeset still needs G6. |
| B-2 | Is a batch id the same across replays of the same prepare request (proposed yes), and is a new prepare for the same month a new batch? | C + lead | Agreed. |
| B-3 | Who may read a batch: any active Finance actor (proposed) or only the preparer? | Lead + A (Identity permissions) | A: any active Finance actor. |
| B-4 | Extend the `Batch` DTO with `billingMonth`, `preparedAt`, `stale`, per-case `state` | Frontend lead + lead (agreed HTTP contract) | Yes. |
| B-5 | After issue or reopen, does GET show the batch as prepared (with `stale`) or follow current results? | C + PO | Current results. |
| B-6 | Retention of batch rows (same ten-year financial retention as the results they reference?) | Lead + A (retention) | No. |
