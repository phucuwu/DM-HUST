# Remaining C source-correction delivery sequence

Inspected baseline: main `c81aafdf`, 2026-12-24. This is a source inventory and
implementation sequence, not an implemented correction route or new policy.

## Available committed components

- `ReadingCorrectionPolicy.validate` validates touched neighbor intervals,
  assignment boundaries and actual rollover proof; it does not acquire guards,
  discover generated obligations or write anything.
- `ReadingSnapshotReadRepository.readForCorrection` supplies the two-location
  sparse source snapshot after the caller acquires meter guards.
- `ReadingWriteRepository.correct` and its adapter CAS the source revision and
  append immutable history. They require a retained origin, verified evidence
  and caller-owned source/protected-basis coordination.
- `SourceCorrectionWriteRepository` persists the retained correction identity.
- `UtilityCorrectionTargetReadRepository.issuedTargets` discovers issued invoice
  targets only. Its contract explicitly excludes unresolved/no-charge results.
- `ManageMeterReplacementHandler` and its offered HTTP route already exist.
  Replacing an unprotected meter is not a new missing endpoint. Historical
  protected-source correction remains a separate atomic workflow.

These symbols live under `backend/src/main/java/vn/edu/hust/dmhust/modules/finance`.
The untracked `ManageReadingCorrectionHandler` in the original dirty checkout is
not on this baseline and is not executable delivery evidence.

## Why an apparently unprotected HTTP subset is not yet safe

The offered `POST /api/finance/readings/{readingId}/corrections` cannot call
`ReadingWriteRepository.correct` directly. A changed reading can invalidate a
stored preview or a `NO_CHARGE` month result even when no invoice exists.
`issuedTargets(...).isEmpty()` therefore does not establish absence of protected
or generated basis. A source correction that ignores those results would leave
false completeness/readiness behind. It also cannot infer affected co-residents
from an issued invoice set when some residents have no issued invoice.

Do not add an endpoint that silently changes readings for an empty issued set,
accepts client-computed corrected charges, uses root's untracked draft handler,
or treats missing full-room data as zero. These do not satisfy the offered route.

## Independent C work that can be implemented first

1. **Complete Finance generated-result discovery.** Extend the discovery design
   beyond `UtilityCorrectionTargetReadRepository` with an explicit stable
   student/month scope and current result identity/state/revision, covering
   PREVIEW, ISSUED and NO_CHARGE. Recheck the complete bounded set under the
   existing billing/month/source guards. An empty room-scoped invoice query is
   not the required student scope. Tests must include original no-charge results,
   reopened previews retaining original invoices and mixed issued/unissued
   scopes. This is C persistence work; admission of the correct full-room scope
   still needs the real upstream producer.
2. **Assemble retained correction admission.** Build the missing command over
   existing request/actor/billing/meter guards, current reading identity,
   CORRECTION-purpose evidence, source-origin write, real correction snapshot
   and `ReadingCorrectionPolicy`. Request fingerprint includes all source and
   replacement identity fields; cached replay returns before rechecking changed
   sources. Test rollback of origin/request/history, revision races, moves across
   observation times and mismatched evidence. It must require the complete
   admitted result set, not assume an empty one.
3. **Compose a complete source-change transaction.** Use the actual affected
   result set to invalidate previews/reopen results or append exact reasoned
   adjustments while preserving original invoice totals/due dates and original
   history. `ManageAdjustmentHandler` accepts caller-admitted corrected targets;
   it is not a corrected-charge producer. Full recalculation still depends on
   stable D residency/housing/full-room facts and the retained-line decoder.
4. **Expose the offered HTTP only after command composition.** Reuse the existing
   Finance body boundary, preflight/fresh authorization, CSRF and strict DTO
   conventions. Real PostgreSQL tests must demonstrate source+origin+request+
   result/adjustment atomicity, idempotency, collisions, denied roles, evidence
   privacy and offered OpenAPI. Do not add a permissive request flag to bypass
   missing source admission.

The first two items can be developed as explicit internal components with real
Finance repositories and tests; neither alone closes the HTTP task. The third
and end-to-end fourth item remain dependent on the actual complete source
producer. No task or AC completion is claimed from this inventory.
