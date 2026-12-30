# Finance audit catalog — AGREED

**Status:** AGREED (record 29; decisions AU-1 to AU-7 by A and the lead, relayed 2026-12-30). Proposed by A acting for C (record 27, PR #242). The event types, target types and payloads below are the registered Finance catalog; §8 lists the answers and §9 what each command emits.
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
| `METER_CREATED`, `METER_ASSIGNED`, `METER_REPLACED` (AU-2: in Sprint 2) | meter create / assignment / replacement commands | `METER` / meter id (replacement: the old meter) | create: none (effective when recorded); assignment: interval start; replacement: boundary | identity, register limit, assignment interval, replacement readings | replacement: required | — |
| `READING_CORRECTED`, `MONTH_RESULT_REOPENED` (AU-2: in Sprint 2) | internal correction command (`ManageReadingCorrectionHandler`, PR #250); reopen: not yet a command, see §9 | `READING` / reading id; `MONTH_RESULT` / result id | observation instant / service month | before/after revision and value, origin id | required | — |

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

## 8 Answers (record 29)

| # | Answer |
| --- | --- |
| AU-1 | Approved as written in §2: `READING_IMPORT_ACCEPTED`, `TARIFF_SCHEDULED`, `TARIFF_AMENDED`, `TARIFF_CANCELLED`, `INVOICE_ISSUED`, `MONTH_RESULT_NO_CHARGE`, `CHARGE_ADJUSTED`, with their target types and payloads. |
| AU-2 | Yes: `METER_CREATED`, `METER_ASSIGNED`, `METER_REPLACED`, `READING_CORRECTED` and `MONTH_RESULT_REOPENED` join Sprint 2. Emit them from the commands that exist; declare the rest and say where they will be emitted. |
| AU-3 | `actorRole` = `FINANCE_STAFF`, from the command's most recent authorization check. |
| AU-4 | A: a rejected or failed Finance command writes no audit entry. |
| AU-5 | Accepted: `AuditEntry` strips the reason's surrounding whitespace; Finance keeps it verbatim. |
| AU-6 | L-c: no `correctsEventId`; link through the target and the Finance origin id in `newValues`. |
| AU-7 | `INVOICE_ISSUED` and `CHARGE_ADJUSTED` are declared in `AuditDeclarations` in the emission PR. |

Rules kept: success is a committed business effect, written inside the same transaction (audit failure rolls the command back); a replay of an idempotent request returns the same result and writes no second entry; a full valid reason (1,000 code points, PR #165) is preserved.

## 9 What is wired (branch `feat/s2-f15-audit-emission`)

Constants and the entry builder: `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/application/audit/FinanceAudit.java`. Each command takes a `Consumer<AuditEntry>`; the Spring configurations pass `AuditRecorder::record`.

| Event type | Written by | In production today |
| --- | --- | --- |
| `METER_CREATED` | `ManageMeterHandler.create` | yes, through `FinanceMeterReadApiConfiguration` (`POST /api/finance/meters`, opt-in property) |
| `METER_ASSIGNED` | `ManageMeterAssignmentHandler.assign` / `assignVerified` | yes, through `FinanceMeterAssignmentApiConfiguration` (opt-in property) |
| `METER_REPLACED` | `ManageMeterReplacementHandler.replace` | yes, through `FinanceMeterReplacementApiConfiguration` (opt-in property) |
| `READING_IMPORT_ACCEPTED` | `ReadingImportProcessor.accept` (called by `ReadingImportCommands.accept` only for a new request) | yes, through `FinanceImportReadApiConfiguration` (opt-in property) |
| `TARIFF_SCHEDULED`, `TARIFF_AMENDED`, `TARIFF_CANCELLED` | `ManageTariffHandler.schedule` / `amendFuture` | yes, through `FinanceTariffReadApiConfiguration` (opt-in property) |
| `INVOICE_ISSUED`, `MONTH_RESULT_NO_CHARGE` | `ManageBillingIssueHandler.issue`, one entry per invoice and per no-charge result | internal command only; no Spring bean or HTTP route builds it yet, so its future caller passes `AuditRecorder::record` |
| `CHARGE_ADJUSTED` | `ManageAdjustmentHandler.apply`, one entry per posted adjustment (none for a zero delta) | internal command only, as above |
| `READING_CORRECTED` | `ManageReadingCorrectionHandler.correct` | internal command only, as above |
| `MONTH_RESULT_REOPENED` | declared, not written | no command reopens a result: `MonthResultWriteRepository.reopen` is called only by the caller-supplied financial effect of a reading correction (tests today). The command that wraps the reopen effect writes it, target `MONTH_RESULT` / result id, effective at the service month, reason required. |
