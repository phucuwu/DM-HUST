# F16 backend validation guide

This is an acceptance rehearsal for future implementation. At the plan commit only documentation validation applies. See [the dependency contract](contracts/dependency-contract.md) for ownership and [the data model](data-model.md) for the migration matrix.

## Run from a clean checkout

Use Java 21, a working Docker engine for PostgreSQL Testcontainers and the checked-in Maven wrapper. From the repository root validate trace links. For a future implementation branch run the same full build as backend CI.

```powershell
python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
Set-Location backend
.\mvnw.cmd spotless:apply
.\mvnw.cmd verify
```

Verify generated test reports include executed, passing cases. Scope all records to a disposable database. Use synthetic students A/B with issued invoices, an Active Finance actor outside both students' buildings, an admin-only account and inactive/awaiting-approval principals. Seed accounts via supported fixtures. Use inert synthetic files with valid content and a fixed clock. For bank-format compatibility tests use an authorized, sanitized reference sample. Fakes may isolate unit tests. End-to-end claims need real producer/consumer adapters.

## Evidence to collect

| Case | Exercise and observable oracle |
| --- | --- |
| Existing behavior and upgrades | Run the three migration paths in the data model. Existing FinanceMasterActivationIT covers fresh master and pre-Finance activation. Extend with S1-to-F16 preservation. Verify current published finance read endpoints still have identical status/envelopes, cookie/CSRF and scoping on old invoices. |
| Last bed, upstream only | Existing D ManageRoomAssignmentHandler and housing RoomCapacityLock serialize contenders. Run AllocationRaceIT#oneOfTwoAllocationsTakesTheLastBed and ResidencyRaceIT#aMoveAndAnAllocationShareOneLastBed. Independent post-commit checks count one reserved overlapping place and an outcome for the successful contender. Repeat under real PostgreSQL. Assert F16 creates no assignment or additional reservation. |
| Owner and operation grants | Test A's list/detail/download after checkout, unauthenticated/inactive/unapproved denial, A asking for B's invoice/claim/file versus random IDs, admin-only finance denial. Attempt to supply owner, actual amount or claim state on a student operation. Check byte ranges/error bodies do not expose foreign proof. Test credentialed allowed origin, rejected origin and missing CSRF on mutations. |
| Destination and files | Rotate destination across an effective instant while reading QR/text. Decode and compare beneficiary, destination, stable reference and suggested amount. Check unavailable QR, unavailable account and already settled invoice separately. Take exact 5 MiB and 5 MiB + 1 fixtures, wrong content, unreadable encrypted PDF and second file. Failed submission leaves no claim or orphan evidence. |
| Claim races | Under independent database transactions and barriers, issue identical replay, changed-payload replay, two distinct transfers with the same reported reference, and owner withdrawal vs Finance confirmation. Expect at most one terminal event per claim, no monetary effect from Pending/Withdrawn and consistent response on retry. Past local due midnight retains Pending. A new linked submission preserves the previous rejected/withdrawn record. |
| Canonical receipt | Race different Finance actors with different command IDs and different invoices using the same receiving account and bank ID. Commit one receipt effect, keep competing claim unresolved, protect other owner data. Repeat after instruction rotation. Repeat with separate verified bank IDs sharing a submitted reference and expect both postings. Inject missing canonical field, only foreign amount, fractional VND or split/unclaimed receipt and verify zero posted effect. USD 10 with verified VND 249,000 and all prerequisites posts exactly VND 249,000. |
| Ledger oracle | On adjusted charge VND 1,000,000 post VND 400,000 then 700,000. Read from a separate committed reader after each stage and expect 600,000 due then 100,000 source credit. Test original due date, zero-charge adjustment, same service period with later posting time, and earlier pinned cut. A second invoice's debt stays positive. |
| Atomic rollback and retries | Inject failure after source reversal, before target posting, during audit write and before durable outcome publication. After each rollback inspect both balances, active receipt pointer, claim decisions, audit links, request replay and feed positions. No partial commit may survive. Retry successfully once. For a verified wrong-invoice error with an ineligible target, expect a committed reasoned reversal, zero active effects and an exception; post later only once correct claim/link exists. Also run opposite-direction moves with ordered locks and role revocation during waits. |
| D and A integration | Race checkout finalization with receipt/adjustment under the shared student guard and fresh readiness cut. Incomplete final charges block clearance. D owns any later review of FINAL. Delay A consumption until after Finance commits; confirm one permitted notice per outcome/recipient on replay, preserved historical posting time and a new correction outcome scoped per affected student. Email delivery failure has zero effect on posted balance. Verify no raw attachment or foreign invoice details in audit/notice/email. |

For concurrency cases use at least two connections, force the contested lock to be held before releasing the first transaction, then query the committed state with a third connection. Retain failing schedule, input IDs and assertions without bank evidence. Tag new tests with the existing AC and BR IDs and publish actual CI evidence before recording delivery.
