# S2-F14 design gate (proposed entry)

**Status:** PROPOSAL by D. **No verdict has been given by a human.** [DEC2] L-6 decided that Sprint 2 gate entries go to `backend/docs/reviews/sprint2/04-design-gate.md`. The lead creates that file; D does not. Once it exists, the lead or architect copies the row below into it with their own verdict. Under constitution §II (condition C6), every finding here is "addressed in text" until a human reviewer confirms it.

**Basis:**

- [design-review.md](design-review.md) r7: findings DR-01 to DR-39, data-model points DM-1 to DM-10, each re-tested with a counterexample;
- [data-model.md](data-model.md);
- [plan.md](plan.md);
- [contracts/dependency-contracts.md](contracts/dependency-contracts.md).

## Proposed row for the Sprint 2 gate register

| Feature | Proposed verdict | Basis | May proceed |
| --- | --- | --- | --- |
| **S2-F14** Room allocation and residency ([spec](spec.md) revision 7, [plan](plan.md)) | **BLOCKED** for the schema and code of capacity-affecting commands, clearance, reversals and consumers. **OPEN WITH CONDITIONS** for slice S1: student cancellation requests and own reads | Open P1: DR-07 (room lock; owner D under [DEC4] L-13, design proposed as C-06). Open P2 on the allocation path: DR-38 (reversal order) and DR-39 (eligibility race). DR-30 awaits the architect. DM-10 is proposed. S1 touches no capacity, no housing lock and no other team's data. It needs only the `cancellation_request` table, the per-student key (C-14) and room labels (C-17) | S1, after PO acceptance of 004-01 to 004-03, 008-01, 008-02 and 009-03 (G4), a G6 entry for `cancellation_request`, the freeze of S-1 to S-4, and the lead's review of C-14 and C-17. Nothing else |

## P0 and P1 register for S2-F14

| Finding | Severity | Subject | Area blocked | State | Closes when |
| --- | --- | --- | --- | --- | --- |
| DR-07 | P1 | Allocation and other capacity writes read room state without the room lock | Allocation, arrival, moves, departure, cancellation, reversal | Owner decided ([DEC4] L-13); design proposed (C-06) | The architect accepts C-06 and the race tests are specified (C6) |
| DR-21 | P1 | Billing consistency when residency facts change around an invoice | Corrections, billing facts (007-02, C-09) | Open (C-1, OPEN-15) | C, D and the lead choose the guard or revisions |
| DR-31 | P1 | No finance change signal reaches D | Clearance recheck | Mechanism decided ([DEC4] C-6); C's delivery pending | C's feed delivered and its contract agreed |
| DM-1 | P1 | `application_id` FK fails on a fresh database because of the include order | First S3 changeset | Decided ([DEC3] L-10); lead delivery pending | The master changelog includes `application/` before `accommodation/` |
| DR-19, DR-02, DR-03, DR-22 | P1 | Renewal transition, per-student race, same-day transfer, global lock order | S3, S4 | Design decided ([DEC2]); constitution text pending (R-01) | Architect at G6; the lead amends §V |

P2 findings that bear on S3 to S6: DR-38, DR-39, DR-24 (stay identity, C-2), DR-30, DR-34 (contract with 2.08, OPEN-23).

## Schema re-check (G6) checklist per group

The architect runs it before the first changeset of each group in [data-model.md](data-model.md) section 7.

| Group | Re-check against | Status |
| --- | --- | --- |
| S1: `cancellation_request` | RES `### 5.2`; [DEC2]; ERD v1 §1 conventions; existing `profile_correction_request` precedent | NOT DONE |
| S3: `room_assignment` extension, `residency_stay`, `residency_event`, `allocation_skip`, the outcome tables, the exclusion constraint | RES `### 1.4`, `### 2.1` to `### 2.4`; [DEC2] AR-2, BA-1, BA-2; [DEC3] L-10, L-11; ERD v1 §7, §8, §11 (superseded parts listed in R-11 of the lead handoff) | NOT DONE |
| S4 and S5: `clearance`, `clearance_review_item`, `finance_feed_checkpoint` | RES `**Checkout and financial clearance**`; [DEC2] BA-4; [DEC3] BA-8, BA-9; [DEC4] C-6; C's handoff | NOT DONE |
| S6: the reversed state | [DEC3] BA-10; DR-38; DM-10 | NOT DONE |

## Record of human decisions

| Date | Reviewer | Role | Decision |
| --- | --- | --- | --- |
| — | — | — | — |

This table is filled only from a recorded human decision.
