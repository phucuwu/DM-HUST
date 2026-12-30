# S2-F14 design gate

**Status:** the architect has given a verdict, relayed with no name: G2 GO on design review r7, the data model and the plan's contracts, and G6 GO on `cancellation_request` ([DEC5] AR-1). [DEC2] L-6 decided that Sprint 2 gate entries go to `backend/docs/reviews/sprint2/04-design-gate.md`. That file is on `main` and says "D copies its row here"; D copies the row below into it ([DEC6] Q-LD-7, D's default pending the lead), with the verdict as recorded in [DEC5]. Findings not covered by that verdict stay "addressed in text" until a human reviewer confirms them (constitution §II, condition C6).

**Basis:**

- [design-review.md](design-review.md) r8: findings DR-01 to DR-40, data-model points DM-1 to DM-11, each re-tested with a counterexample;
- [data-model.md](data-model.md);
- [plan.md](plan.md);
- [contracts/dependency-contracts.md](contracts/dependency-contracts.md).

## Row for the Sprint 2 gate register

| Feature | Verdict | Basis | May proceed |
| --- | --- | --- | --- |
| **S2-F14** Room allocation and residency ([spec](spec.md) revision 10, [plan](plan.md)) | **G2 GO** for the design. **G6 GO** for `cancellation_request`. Slice S1 is **OPEN**. Every other slice is **BLOCKED** by its producers ([design-review.md](design-review.md) section 5) | [DEC5] AR-1 "(1): Đã xem và Đồng ý", "(2): Đã xem và Đồng ý", relayed 2026-12-06 with no name. It closes DR-01, DR-07, DR-30 and DR-38, and decides DR-39 and DM-10. r8 then adds DM-11 (P2, fixed in the data model, re-checked with S3) and DR-40 (P3, at S6) | P0 (`TransactionKeyLock`, its own platform PR, [DEC6] Q-LD-3), then S1 once G5 is complete (`tasks.md` and the analyze report): its ACs are `ready` ([DEC5] PO-1), its API is frozen (L-14, clarified by [DEC6] Q-FE-1, Q-FE-2), and C-14 and C-17 are accepted (L-15). The S3 to S6 groups each need their G6 re-check and the PO's acceptance of their ACs |

## P0 and P1 register for S2-F14

| Finding | Severity | Subject | Area blocked | State | Closes when |
| --- | --- | --- | --- | --- | --- |
| DR-07 | P1 | Allocation and other capacity writes read room state without the room lock | — | **CLOSED** by the architect's acceptance of C-06 ([DEC5] AR-1, L-17); race tests specified (plan section 9) | — |
| DR-21 | P1 | Billing consistency when residency facts change around an invoice | Billing facts (007-02, C-09) | Mechanism decided: billing guard ([DEC5] C-1). C's guard port pending | C publishes the port with the no-row-lock term (R-10) |
| DR-31 | P1 | No finance change signal reaches D | Clearance recheck | Mechanism decided ([DEC4] C-6) and agreed by C ([DEC5] C-6); delivery pending, no date | C's feed delivered |
| DM-1 | P1 | `application_id` FK fails on a fresh database because of the include order | First S3 changeset | Decided ([DEC3] L-10); on `main` since PR #69 (2026-12-10, re-applying #61) | The master changelog includes `application/` before `accommodation/` |
| DR-19, DR-02, DR-03, DR-22 | P1 | Renewal transition, per-student race, same-day transfer, global lock order | S3, S4 | Design accepted at G2 ([DEC5] AR-1); lock order accepted ([DEC5] L-17); constitution §V text delivered on `main` (2.3.0, 2.4.0) | A human reviewer confirms the S3 and S4 race tests |

P2 findings that bear on S3 to S7: DM-11 (fixed in the data model; G6 re-check of S3), DR-39 (decided; A's locked read pending), DR-34 (contract with 2.08, OPEN-23). DR-24 is decided ([DEC5] C-2); DR-30 and DR-38 are closed.

## Schema re-check (G6) checklist per group

The architect runs it before the first changeset of each group in [data-model.md](data-model.md) section 7.

| Group | Re-check against | Status |
| --- | --- | --- |
| S1: `cancellation_request` | RES `### 5.2`; [DEC2]; ERD v1 §1 conventions; existing `profile_correction_request` precedent | **DONE**: GO ([DEC5] AR-1 (1)) |
| S3: `room_assignment` extension, `residency_stay`, `residency_event`, `allocation_skip`, the outcome tables, the exclusion constraint | RES `### 1.4`, `### 2.1` to `### 2.4`; [DEC2] AR-2, BA-1, BA-2; [DEC3] L-10, L-11; ERD v1 §7, §8, §11 (superseded parts listed in R-11 of the lead handoff); DM-11; the proposals DM-12 to DM-17 | **SUBMITTED** 2026-12-17: draft changesets and their PostgreSQL tests in [schema-draft/](schema-draft/README.md), as the lead chose ([DEC9] Q8-LD-2). On 2026-12-26 D moved them into the changelog on a draft branch, on its own default ([DEC12]). **GO** ([DEC15] Q10-AR-1 to 7), after the merge; also `accommodation-015` and `016` of S4 (Q14-AR-1, Q14-AR-2) |
| S5: `clearance`, `clearance_review_item`, `finance_feed_checkpoint` | RES `**Checkout and financial clearance**`; [DEC2] BA-4; [DEC3] BA-8, BA-9; [DEC4] C-6; C's handoff | **GO** ([33-approval-record-s2-f14.md](../../backend/docs/reviews/sprint2/33-approval-record-s2-f14.md), Q17-AR-1) |
| S6: the `REVERSED` status | [DEC3] BA-10; [DEC5] DM-10; DR-38; DM-11 | **GO** ([DEC15] Q15-AR-1), after the merge |

## Record of human decisions

| Date | Reviewer | Role | Decision |
| --- | --- | --- | --- |
| 2026-12-06 (relayed) | Not named | Architect (the sheet addressed AR-1 to the architect) | G2 GO on design review r7, `data-model.md` and the plan's contracts; G6 GO on `cancellation_request` ([DEC5] AR-1) |
| 2026-12-28 (relayed) | Not named | Architect | G6 GO on `accommodation-004` to `017` ([DEC15]) |

This table is filled only from a recorded human decision.

[DEC12]: ../../backend/docs/reviews/sprint2/23-approval-record-s2-f14.md
[DEC15]: ../../backend/docs/reviews/sprint2/26-approval-record-s2-f14.md
[DEC2]: ../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
[DEC3]: ../../backend/docs/reviews/sprint2/02-approval-record-s2-f14.md
[DEC4]: ../../backend/docs/reviews/sprint2/03-approval-record-s2-f14.md
[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
[DEC9]: ../../backend/docs/reviews/sprint2/18-approval-record-s2-f14.md
