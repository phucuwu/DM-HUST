# Finance audit catalog — PROPOSED

**Status:** PROPOSED by A acting for C (record 27, PR #242, pending merge). Event names below are **proposals for review**, not registered values; no `AuditEntry` is emitted by this branch and `AuditDeclarations` is unchanged.
**Scope:** F15-remaining-tasks §1.3 item 4; T129, T133, T137, T241; AC-S2-F15-010-01.
**Builds on:** [audit-emission-handoff.md](audit-emission-handoff.md) (PR #160's command-to-audit map and constraints), record 11 X-5, **record 22 X-6** (B, C and D delegated to A the list of audit event types with outcome and record type for gap marking, AC-S2-F17-008-06), `specs/017-s2-notifications-reports/contracts/audit-event-catalog.md` §2.3 (FINANCE today: only A's `DEBT_REPORT_EXPORTED`; C writes no row), `notification/application/audithistory/AuditDeclarations.java` (declares no FINANCE kind), PR #165 (`AuditEntry.MAX_REASON = 1000` code points).

## 1 Platform facts this proposal is pinned to

- `AuditEntry(actorType, actorAccountId, eventType ≤100, targetType ≤50, targetId ≤100, oldValues, newValues, reason ≤1000 code points, context)`; `reason` is **stripped** of surrounding whitespace and blank → null.
- `AuditContext(domain ∈ {APPLICATION, RESIDENCY, FINANCE}, actorRole ≤40, effectiveAt, correctsEventId)`; `correctsEventId` is an **audit-event UUID**.
- `AuditRecorder.record(entry)` joins the caller's transaction (rolls back with it) and **returns void** — the producer never learns the new audit-event UUID.
- `AuditedOperations` writes `REJECTED` after rollback and refuses an existing transaction; A's review reads only `SUCCESS` rows.
- Gap marking (P-08): an outcome of a declared `NoticeKind` with `(recordType, recordRef)` is a gap unless a declared event type has a `SUCCESS` row with `target_type = recordType`, `target_id = recordRef`, domain of the outcome. Finance outcomes on `main`: `INVOICE_ISSUED` → (`INVOICE`, invoice id) from `BillingIssueWriteRepositoryAdapter`; `CHARGE_ADJUSTED` → (`ADJUSTMENT`, adjustment id) from `ManageAdjustmentHandler`.

## 2 Proposed event types (domain `FINANCE`, actor role `FINANCE_STAFF` from fresh authorization)

| Event type (proposed) | Command (existing) | target_type / target_id | effectiveAt | old → new values (metadata only) | reason | Documents NoticeKind |
| --- | --- | --- | --- | --- | --- | --- |
| `READING_IMPORT_ACCEPTED` | `ReadingImportCommands.accept` | `READING_IMPORT` / import id | observation period start | `{}` → `{sourceEvidenceId, readingCount, readingRevisions[], periodFrom, periodTo}` | — | — |
| `TARIFF_SCHEDULED` | `ManageTariffHandler.schedule` | `TARIFF` / tariff id | effective month start | `{}` → `{assignmentId, utility, effectiveMonth, unitPrice, revision}` | — | — |
| `TARIFF_AMENDED` | `ManageTariffHandler.amendFuture` (price change) | `TARIFF` / tariff id | effective month start | `{unitPrice, revision}` → `{unitPrice, revision, correctionOriginId, evidenceId}` | required | — |
| `TARIFF_CANCELLED` | `amendFuture` (cancellation) | `TARIFF` / tariff id | effective month start | `{unitPrice, revision}` → `{cancelled:true, revision, correctionOriginId, evidenceId}` | required | — |
| `INVOICE_ISSUED` | `ManageBillingIssueHandler.issue` (positive) | `INVOICE` / invoice id | service month start | `{}` → `{resultId, studentAccountId, billingMonth, originalTotal, dueDate, basisRevision, ledgerRevision}` | — | `INVOICE_ISSUED` |
| `MONTH_RESULT_NO_CHARGE` | same, zero result | `MONTH_RESULT` / result id | service month start | `{}` → `{studentAccountId, billingMonth, revision}` | — | — (no notice by design) |
| `CHARGE_ADJUSTED` | `ManageAdjustmentHandler` | `ADJUSTMENT` / adjustment id | service month start | `{invoiceId, adjustedBefore}` → `{delta, adjustedAfter, sourceCorrectionId, ledgerRevision}` | required | `CHARGE_ADJUSTED` |
| *optional:* `METER_CREATED`, `METER_ASSIGNED`, `METER_REPLACED` | meter create / assignment / replacement commands | `METER` / meter id | install/replace instant | identity, register limit, assignment interval, replacement readings | replacement: required | — |
| *optional:* `READING_CORRECTED`, `MONTH_RESULT_REOPENED` | correction workflow (not yet public) | `READING` / reading id; `MONTH_RESULT` / result id | observation instant / service month | before/after revision and value, origin id | required | — |

Payload rules (from #160, unchanged): ids, exact amounts as decimal strings, revisions; never file bytes, receipt copies, credentials, session tokens or profile data. Evidence is referenced by id and fetched under owner access.

## 3 Outcome mapping

| Case | Audit |
| --- | --- |
| **Success** | exactly one row per committed business effect, written with `AuditRecorder.record` **inside** the command's transaction, after the domain write and before/with `publish`; audit failure rolls back the business change, request row and publication (no swallow, no after-commit write). Multi-invoice adjustment: one row per adjustment id. Batch issue: one row per invoice / no-charge result. |
| **Replay** (same request, cached result) | no new row; the original row stands (same result). |
| **No-op** (zero-delta correction, already-completed result preserved) | no row (no business effect). |
| **Failure / refusal** | proposed: **no FINANCE row**. Finance commands run inside caller transactions, so `AuditedOperations` (rejected rows) cannot wrap them; A's review ignores `REJECTED` anyway. Decision AU-4. |

## 4 Gap-marking declarations A would add (record 22 X-6)

| NoticeKind | Domain | Declared event types | Basis |
| --- | --- | --- | --- |
| `INVOICE_ISSUED` | FINANCE | `INVOICE_ISSUED` | target `INVOICE`/invoice id = outcome record |
| `CHARGE_ADJUSTED` | FINANCE | `CHARGE_ADJUSTED` | target `ADJUSTMENT`/adjustment id = outcome record |
| `PAYMENT_*` | FINANCE | C-F16's catalog | — |

A adds them to `AuditDeclarations` and the catalog in the same PR that ships C's emission; declaring before emission would mark every Finance outcome as a gap.

## 5 Reason handling (PR #165)

Finance validates reasons as non-blank ≤ 1000 code points **without stripping** (e.g. `ManageTariffHandler.amendFuture`); `AuditEntry` strips, then checks ≤ 1000. A valid Finance reason therefore always fits; the audit copy may lose surrounding whitespace. Test at exactly 1000 code points with supplementary characters. Decision AU-5 if exact equality is required.

## 6 Original audit-event UUID linkage (question for A / lead)

A correcting event (`TARIFF_AMENDED`, `CHARGE_ADJUSTED`, `READING_CORRECTED`) should set `AuditContext.correctsEventId` to the **audit** UUID of the event it corrects. The recorder returns void and Finance stores only its own origin ids. Options:

| Option | Mechanism | Cost |
| --- | --- | --- |
| L-a | `AuditRecorder.record` returns the new event UUID; Finance stores it on its own immutable row (needs Finance columns → changeset) | platform API change (A/lead) + G6 |
| L-b | Finance looks up the original by `(domain FINANCE, target_type, target_id, event_type)` through an A-owned audit lookup contract at correction time | new A contract; ambiguous if several rows |
| L-c | No `correctsEventId`; the viewer links by shared target (tariff id / invoice id) and the Finance origin id in `newValues` | no platform change; weaker link |

C recommends **L-c for Sprint 2** (no schema or platform change, source linkage stays in the Finance record as #160 requires), L-a later if the viewer needs a hard link.

## 7 Decisions needed

| # | Question | Owner |
| --- | --- | --- |
| AU-1 | Approve the event-type names, target types and payload fields in §2 | A (catalog owner, X-6) + lead |
| AU-2 | Include meter and correction events (§2 optional rows) in Sprint 2? | A + C |
| AU-3 | Actor role value: `FINANCE_STAFF` from the fresh authorization receipt | A |
| AU-4 | Refused/failed Finance commands: no audit row (proposed) or a rejected-row mechanism usable inside caller transactions | A + lead |
| AU-5 | Is stripped-reason equality acceptable, or must audit keep the exact Finance reason? | A |
| AU-6 | Original audit UUID linkage: L-a, L-b or L-c (recommended) | A + lead (architect for L-a) |
| AU-7 | Declarations for `INVOICE_ISSUED`/`CHARGE_ADJUSTED` land with C's emission PR | A |
| AU-8 | C-F16's receipt events and their declarations | C-F16 + A |
