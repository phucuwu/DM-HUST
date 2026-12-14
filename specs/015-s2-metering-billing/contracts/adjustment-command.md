# Internal adjustment command

`ManageAdjustmentHandler.apply` requires an existing caller write transaction and fresh Finance authorization. Its targets are trusted, already recalculated corrected total charges; this is not an HTTP input adapter or authoritative source calculator. The caller must validate the correction's affected invoice set and source facts before invoking it.

The command claims request replay, validates the retained correction and timestamp, identifies invoices, takes student guards followed by invoice locks, reads one committed posted-balance reference, and computes each delta from adjusted charges rather than debt. Every page must be complete, have the same reference and totals, stay inside the guarded student scope, terminate without repeated cursors and reconcile its full invoice count. Nonzero deltas, immutable adjustments, ledger and notice/readiness outcomes share the caller transaction. Zero deltas are recorded in the response without financial posting. Existing due dates and original invoice data are not changed.

Basis: BIL section 2.4, US-S2-F15-007 / AC-S2-F15-007-01, AC-S2-F15-007-02 and AC-S2-F15-006-05; BR-RT-03. Technical replay/publication basis is the existing Finance request and publication contracts. Local `ManageAdjustmentHandlerTest` covers negative delta, replay, incomplete/mixed-reference/out-of-scope/missing-page/repeated-cursor refusal. The uncommitted workflow integration test exercises actual PostgreSQL issue, adjustment and balances, but contains other unfinished adapters and is not itself part of this delivery. Its success is supporting local evidence only. Full source correction orchestration, HTTP and F16 producer review remain outside this internal command slice; no whole AC completion is asserted.

## Independent PostgreSQL command proof (2026-12-13)

`BillingIssueWriteRepositoryIT#linkedAdjustmentCommandReplaysRollsBackAndPreservesHistoricalBalance` uses the committed issue writer to create an original 100 VND invoice, retained correction evidence and real correction origins. The real adjustment handler and all Finance adapters then post -20 VND, replay the original response, reject a changed replay payload, retain the historical 100 VND cut and expose the new 80 VND balance. A second correction injects caller failure after posting: adjustment and ledger changes roll back together, and retry posts exactly -10 VND. Original total and due date remain unchanged. PostgreSQL 17/Testcontainers invocation and JUnit XML passed one test with zero failures/errors/skips. No draft batch, receipt, clearance or producer adapter participates. Source recomputation and HTTP authorization remain separate requirements; this test does not establish real F16 integration or complete the whole AC.


## Fresh current-charge admission after guard waits (2026-12-14)

As-of time is sampled after all student/invoice guards, with clock-regression
refusal, and also supplied to publication. The request's original replay identity
is unchanged. A correction that committed during a guard wait must participate
in the next delta. Counterexample: second request starts at t10; first transaction,
already holding the guards, posts target80 at t20; second admits at t30 with target70.
The correct second delta is-10, not-30. Previously the t10 historical projection
omitted the t20 posting and the writer's existing expected-charge CAS rejected it.
The CAS remains unchanged. This is a valid-serialization repair, not removal of
an accounting integrity check. Unit and actual PG regression method links are in
the registry. Source recomputation/admitted target ownership and F16 receipts are
still separate integration requirements, not supplied by these synthetic fixtures.
