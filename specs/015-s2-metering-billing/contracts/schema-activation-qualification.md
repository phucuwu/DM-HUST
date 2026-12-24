# Finance schema activation qualification (T242)

This C-owned package qualifies the existing proposed order in `../plan.md`,
`Proposed schema and upgrade`. The production master include and deployment
properties remain a coordinated lead/A change. No approval is recorded here.

## Proposed order and identity

`platform → identity → student → housing → application → accommodation → finance → notification`.

`backend/src/test/resources/finance-activation-candidate.xml` includes the real
module folders in that order. It uses their original classpath names rather than
copying changesets: already applied `(id, author, filename)` identities and
checksums must survive. Finance includes all existing numbered changesets, not
a second create-table migration or a new version of an applied changeset.

The candidate is a test resource, not a runtime replacement changelog. The
existing production master and all existing changesets are unchanged.

## Verification supplied by C

`FinanceActivationCandidateIT` runs two real PostgreSQL checks:

- Fresh database: apply the candidate, check Finance is applied before
  notification, then rerun without changing changelog rows/checksums/order.
- Existing production master: apply the candidate without losing or rewriting
  any prior changelog identity/checksum/order. Insert a valid synthetic Finance
  meter, rerun both candidate and production master and preserve its exact
  numeric value and revision.

These checks qualify the migration composition only. Existing `MeterSchemaIT`
and `FinancialReferenceSchemaIT` retain invalid legacy value and finite-time
upgrade checks; this package does not skip or relax them. Existing A consumer
tests `FinanceNoticeCreationIT`, `DebtReportPostedBalanceIT` and
`ReminderPostedBalanceIT` exercise the real C sources and remain in full CI.
The local environment has no Docker command; compilation is not PostgreSQL
execution. The PR must pass the unchanged runner before claiming runtime proof.

## Activation handoff

After reviewing migration and runtime evidence, the lead can append Finance's
include before notification in the shared production master and rerun full
fresh/populated upgrade and Hibernate startup verification. Rollout must first
complete migrations and verify Finance tables plus the publication fence.

A owns enabling these existing properties after the schema is present:

| Consumer | Existing property | Required readiness |
| --- | --- | --- |
| Finance notices | `dms.notification.polling.finance-enabled` | Finance outcome feed and durable consumer position available |
| Debt report | `dms.notification.debt-report.enabled` | Posted-balance/reference data and scoped report contract available |
| Due-date reminders | `dms.notification.reminders.enabled` | Real positive posted balances and publication source available |

Disabling those consumers is an operational control, not a database rollback.
Keep immutable Finance records, Liquibase history and durable consumer cursors.
Do not drop Finance tables or reset event positions when changing activation.

This package does not enable billing preparation/issuance without real D/housing
facts, invent F16 receipts, or close T027/T140–T142 production acceptance.
