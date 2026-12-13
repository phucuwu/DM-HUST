# Month-result preview persistence (C-owned internal slice)

`MonthResultWriteRepository.savePreview` stores a current `PREVIEW` revision for a student and billing month inside the caller's write transaction. The caller must already hold the student billing guard and supply an admitted calculation basis and source coverage; this repository does not calculate or verify those values. A completed `ISSUED` or `NO_CHARGE` result is preserved, never overwritten by preparation.

Each newly stored revision publishes one zero-amount `RESULT_STATE_CHANGED` ledger event keyed by its revision ID and a readiness outbox outcome in the same transaction. A failed publication rolls back the revision and current-result change. Result events do not create collectible debt. This follows `data-model.md` §Published result history and append-only enforcement and BIL §2.3/BIL-Q04; it does not assert the upstream calculation, HTTP contract, or D clearance consumer is ready.

The PostgreSQL test `BillingIssueWriteRepositoryIT#everySavedPreviewRevisionPublishesAnAtomicZeroAmountStateEvent` checks two consecutive revisions, two matching internal events, zero signed amount and immutable revision count. `#failedPreviewPublicationRollsBackResultAndRevision` checks rollback when publication fails. Upstream source admission and the full AC remain separate gates.
