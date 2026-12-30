# F16 backend dependency handoff

**Status on 2026-12-31.** The tables below describe the planning baseline. Since then `main` has received the producers they list as missing: F15's `ReceiptPosting` (#270), the C-10 `FinancialReadinessQuery` (#262) and F15's receipt and action tables (#287). F16 uses the real ones; see [the migration and lock contract](../plan-gate.md#migration-and-lock-contract).

**Baseline** `98cac25b`. Lead acceptance covers the behavior in the clarification record. The candidate payment API and integration cases below still require a revision-specific producer/consumer review. Rows describing B/D allocation are regression boundaries for the existing system. F16 introduces no B or D application-state mutations.

## Dependency direction

Arrows show compile-time dependencies on published Java contracts. Platform provides technical audit, time and transaction facilities and has no business-module dependency. C owns F15 and F16 inside the same Finance module.

```mermaid
flowchart LR
    accommodation --> application
    accommodation --> notification
    accommodation --> finance
    accommodation --> housing
    accommodation --> student
    accommodation --> identity
    application --> notification
    application --> student
    application --> identity
    notification --> finance
    notification --> identity
    finance --> housing
    finance --> identity
    finance -. proposed student eligibility read .-> student
    student --> identity
    housing --> identity
```

D implements C's `finance.contract.ResidencyFactsPort` and B's `application.contract.AssignmentOverlapProbe`. A's notification consumer reads C's feed through `finance.contract`. Those directions let C expose payment outcomes and receive residency facts without importing notification or accommodation. Verify ArchUnit on real wiring, including package isolation, platform isolation and cycle checks. A contract method never grants its caller HTTP permission.

## B and D upstream regression boundaries

All three contracts are the existing r2 in [B's allocation-queue contract](../../013-s2-applications/contracts/allocation-queue.md) and [D's dependency record §3](../../014-s2-allocation-residency/contracts/dependency-contracts.md). B owns applications. D owns the room assignment, reservation interval, capacity recheck and allocation command.

| Producer → consumer, kind | Input → output and scope | Freshness, failure and transaction | Joint acceptance check |
| --- | --- | --- | --- |
| B → D, C-01 query `AllocationQueue` | `rankedCandidates(at)` → ranked candidates with reference, application/revision, student/intake, dates, preferences, score, application time, rank, closing time and possible block reason. D checks allocation operation and room scope. | Lock-free snapshot. Sort by score descending, application time then reference ascending. Blocked candidates retain rank. Unavailable query holds allocation without writes. | Real B queue + D handler retain skipped candidates. Change eligibility between snapshot and claim and check fresh refusal. |
| B → D, C-02 command `AllocationClaim` | `claim(applicationId, expectedRevision)` → application ID, updated revision, student/intake, stay dates and claimed instant. Same D operation and scope. | MANDATORY in D's transaction. After role/account/student locks, lock application and read Clock again. Stale, closed, ineligible or already claimed fails with existing domain code. Roll back B's claim if room, audit or D assignment fails. | `RealQueueAllocationIT#aFailureAfterTheRealClaimPutsTheApplicationBackInItsPlace` and `AllocationRaceIT#oneOfTwoAllocationsTakesTheLastBed` cover rollback and last capacity separately. Race two approved applications for one bed and assert one committed assignment and the loser's original B revision. |
| D → B, C-13 query `AssignmentOverlapProbe` | `hasOverlappingAssignment(studentAccountId,start,endInclusive)` → boolean for B's authorized submission. Return no room or resident details. | Caller holds shared per-student key. D reads current overlapping allocated/checked-in reservation intervals without another lock. Failure aborts B's transaction. | Race submit versus allocate and change of room on the same key. Check cancelled rows and adjacent business dates at midnight. |

## C and D integration

Revision basis is [F15's p08-selected-1 offer](../../015-s2-metering-billing/contracts/integration-v1.md), D's §3.1 FC-1 through FC-6, and [record 26](../../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md) Q9-C-1 through Q9-C-3 and Q9-LD-2/3. Use the existing v1 signatures. C must publish and D must review any implementation-dependent extension.

| Producer → consumer, kind | Input → output and permission scope | Freshness, lock and failure | Cross-owner test and status |
| --- | --- | --- | --- |
| C → D, v1 `FinanceBillingGuard`, command | `lock(Set<UUID> studentAccountIds)` → void. Trusted D residency/clearance command authorizes actor and scope first. | Joins existing read/write transaction. Acquire student FK parent locks at the early student tier, then D per-student key and assignment/stay/clearance rows, then all C guards in sorted unsigned UUID order. Hold through commit. Missing tx or failed guard aborts write. | Race D checkout/transfer with C posting or bill issue. Fresh post-wait state governs. Force guard creation on a new student during concurrent profile update. Tracked adapter exists. |
| D → C, C-09 v1 query `ResidencyFactsPort` | `readFacts(studentIds,from,toExclusive,expectedRevisions)` → effective segments, coverage by student, revisions by stay. Trusted Finance billing scope, minimal residence/date facts. | Read through C-declared port. C holds guard during issuance and D takes no new row lock from callback. Stale/missing coverage blocks source-dependent charge. Held capacity is never billable; reversed segments excluded. | Distinct student/stay UUIDs, two stays for one student, effective midnight move and late correction. Tracked D producer exists; C's student-key comparison still conflicts with Q9-C-3. A formerly issued invoice can still be read. |
| C → D, C-10 v1 offer, query `FinancialReadinessQuery` | `evaluate(studentId,stayId,expectedStayRevision,reference)` → positive debt predicate, source/final-charge completeness, blocker categories, covered stay revision and Finance reference. D enforces clearance authority. Projection excludes amounts and bank information. | D takes per-student key, stay and clearance rows then C guard; capture fresh committed balance reference under guard. Exact revision and complete final charges required. Missing, failed or stale source leaves financial clearance Pending. D owns FINAL and administrative checks. | Race payment and finalization, late added charge and zero known debt with missing final charges. Java producer absent from baseline tracked tree. Block integrated clearance until real C producer passes with D. |
| C → D, C-6 v1 event query `FinanceReadinessChangeFeed` | `readAfter(position,limit=1..100)` → student, event ID/kind, recorded time, Finance revision, optional corrected event ID and last returned position. Trusted D worker only. | Poll committed ordered events outside D locks. Each D event uses one transaction with fresh C-10, dedup and checkpoint together; no early checkpoint lock followed by a D lock. Replay by event ID. On failure retain cursor and retry. A post-FINAL change creates a D review item. | Re-deliver correction after worker crash. Verify one review item, no automatic reopening, no new state on source failure. Tracked feed exists, C/D real receipt-to-readiness run outstanding. |

## Finance and supporting services

- **A → C.** Preserve existing identity session/permissions and student profile contract. The proposed `ActorAuthorizationGuard.require(actorAccountId,sessionId,operation,accountLockSet)` in the p08 offer is per transaction attempt. Agree its actual declaration/delivery with A. An account-status lookup alone cannot authorize. Exercise account deactivation and revocation while waiting, approved former residents and foreign/unknown IDs.
- **C F15 → C F16.** `ReceiptPosting.apply(command)` is a trusted MANDATORY seam offered in p08-selected-1. Supply action ID, canonical receipt ID, action, source/target invoice, positive whole VND, expected revision, corrected action and trusted actor. Return affected posting IDs and committed reference. The tracked baseline has no Java implementation. Confirm, reverse and move must participate in the single caller transaction. Review sorted affected sets, request reservation and publication ordering once for both workflows. Test rollback after reversal and changed-payload replay.
- **C → A.** `FinancialOutcomeFeed.readAfter(position,limit=1..200)` returns committed ordered events and last position. Use A's existing `PAYMENT_CLAIM_CONFIRMED`, `PAYMENT_CLAIM_REJECTED`, `PAYMENT_POSTING_CORRECTED`. Emit allowed recipient, record reference, event ID, correction linkage and posted time in C's transaction. For a cross-owner correction review per-recipient fan-out with A. Each recipient can resolve only their authorized record. C publishes even while A is offline. A deduplicates and advances its own cursor after success. Integration must exercise a real C command through A's reader including retries. A's fixture-level notice tests alone prove only consumer semantics.
- **C → A/F16.** Existing `PostedBalanceQuery` v1 supplies same-cut per-invoice totals and source completeness. Reuse `captureReadReference` and a trusted filter bound to caller scope. Keep credit on its source invoice. For two receipts around a report cutoff test both posted time and publication revision. Unavailable/incomplete coverage cannot attest a zero debt balance. See [posted balance](../../015-s2-metering-billing/contracts/posted-balance-v1.md).
- **A ↔ C audit.** C uses the platform recorder within its outer command. A owns authorized audit review. Distinguish the correcting Finance action, corrected notice ID and corrected platform audit UUID. Review linkage with A against [the audit handoff](../../015-s2-metering-billing/contracts/audit-emission-handoff.md). A failed durable audit append must roll back the command. Audit, email and notice payloads exclude raw bank proofs.

Publication gate: pin proposed document version and consumer-visible DTOs to one reviewed SHA. Record the actual reviewers, date, differences from the published contracts and jointly executed tests in the integration PR. Run full backend CI with the real producers before merging the affected workflow. Stubbed tests may exercise isolated error handling only. C never reads foreign repositories or writes clearance, account, application or notification tables.
