# S2-F13 design review (proposal)

**Status:** Reviewed. The architect recorded G2 and G6 on 2026-12-07 (`backend/docs/reviews/sprint2/14-approval-record-s2-f13.md`); findings marked Closed or Resolved cite it. Other resolutions still need the owner named in each row.

Baseline: `main` at `add93b2`. Read-only preflight of the BSPs, ERD v1, `backend/docs/architecture.md`, `identity.contract`, `student.contract`, the `accommodation` module and the 2.05 draft spec on `docs/s2-f05-spec`.

## Findings

| ID | Severity | Finding | Counterexample | Proposed resolution | Owner | Affects |
| --- | --- | --- | --- | --- | --- | --- |
| DR-01 | P1 | `student.contract` publishes no eligibility read. Only `CurrentRoomProvider` exists; `StudentAccessGate` is an identity SPI. | 2.04 cannot check STUDYING without reading the `student` table, which ArchUnit forbids. | Delivered: `StudentEligibility` agreed (07 X-1) and on `main` (#47). Closure asked of the architect (AR-7). | **Closed** by the architect (14 AR-7). A | 002-01, 002-02, 005-02, 007-01, 007-02 |
| DR-02 | P1 | Profile evidence files do not exist: no table, storage or API. [APP] §1.2 calls it a scope addition. | A review cannot record which files supported a claim, and "files saved before closure" cannot be answered. | C-02 agreed (07 X-2); A's code on `feat/s2-f12-evidence`. Closes when it is on `main` (AR-7). | **Closes when C-02 is on `main`** (14 AR-7). A | 002-08, 005-01, 005-03 to 005-05, 008-05 |
| DR-03 | P1 | The overlap check against room assignments needs `room_assignment`, owned by accommodation (D). | Reading it directly breaks the module rule. | B declares `AssignmentOverlapProbe`, D implements it (L-7; contract r2 §6). | **Closed** by the architect (14 AR-7). D | 002-06 |
| DR-04 | P1 | ERD v1 §11 has no lock for applications; allocation locks `room` FOR UPDATE only. | Allocation locks room then application while another path locks application then room: deadlock. | Decided: global order L-2 ([contracts/allocation-queue.md](contracts/allocation-queue.md) r2 §5); per-student platform advisory key (B-3). 2.04 commands take no housing lock. Claim runs in D's transaction. Remaining: platform owner for the lock helper (L-1). | **Closed** by the architect (14 AR-7). Lead + D | 004-07, 007-01 to 007-04 |
| DR-05 | P2 | The permission catalog has only `ACCOMMODATION_APPLICATION_REVIEW`. `Operation.java` is shared by every member. | Two members adding enum values in parallel conflict. | Decided: one catalog change for B, C and D (L-4); not delivered. | Lead + A + PO | 009-01 |
| DR-06 | P2 | Module placement is not decided. | Putting 2.04 in `accommodation` mixes B's and D's ownership. | Resolved: module `application` (L-10). | — | — |
| DR-07 | P2 | ERD v2 (WBS 2.02) does not exist; ERD v1 §9 lists APPLICATION as "Sprint 2 or later, in ERD v2". | No schema can pass the design gate without an approved ERD. | Decided: feature-local [data-model.md](data-model.md), reviewed by the architect at G6 (L-5). | **Resolved:** G6 OPEN for the six tables (14 AR-2). Architect | — |
| DR-08 | P2 | Shared queue (F13-BA-03) meets per-intake rules in [APP] §2.4: initial ranking after review, expiry at allocation closing. | Intake X reviewed, intake Y not: are X's candidates allocatable? | Ask the BA (OPEN-08). | BA | 006-02, 006-06 |
| DR-09 | P3 | [APP] says "allocation closing date"; RES-Q05 refines it to an exact date and time. | — | Store an instant; resolved by RES-Q05. | — | 001-01, 007-02 |
| DR-10 | P3 | WBS 2.04 asks for logged manual overrides; APP-Q03 prohibits overrides. | — | Follow APP-Q03; recorded in source-scope exclusions. | — | 006-04 |
| DR-11 | P3 | `trace.py` ID patterns accept S1 only, and `BR-S2-APP-01` fails the BR pattern. | Applying the registry delta fails validation. | Decided (L-3); waits for the lead to deliver. | Lead | — |

## Proposed gate

- **GO** for planning the unblocked ACs: intake, submission rules not needing A or D, own reads, edit and withdrawal before allocation, review decisions without evidence, ordering, no override, reproducibility, appeal deadline and decisions, own-data access and audit.
- **BLOCKED** until resolved: DR-02 for the evidence ACs; DR-05 for role tests; DR-08 for initial ranking and expiry. DR-01, DR-03, DR-04 and DR-07 are closed or resolved (14 AR-2, AR-7).
- **Architect's verdict (2026-12-07):** G2 OPEN for slices S0 to S2 and OPEN as design direction for S3 to S6; G6 OPEN for the six tables (14 AR-1, AR-2).
