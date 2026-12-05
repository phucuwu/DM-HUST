# S2-F05 design review r3 and proposed design gate

**Feature** S2-F05, WBS 2.05 (owner D) · **Spec** [spec.md](spec.md) revision 3 (revision 4 only adds BR links and basis notes; no finding changes) · **Date** 2026-12-05 · **Status** PROPOSAL by an AI reviewer, independent re-review of r2 (DR-01 to DR-18) plus new findings DR-19 to DR-28. Decisions relayed on 2026-12-05 are recorded in [`01-approval-record-s2-f05.md`](../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md) ([DEC2]). A finding is closed only when a human reviewer confirms it (constitution §II, condition C6); until the architect's review (AR-1) every finding below is at most "decided" or "addressed in text".

## 1 Baseline

| Item | Value |
| --- | --- |
| Working tree at review time | Branch `docs/s2-f05-spec`, HEAD `22cf944`, 3 ahead / 8 behind `origin/main`; the three spec files were deleted but not committed. After [DEC2] D-1: files restored and the branch rebased onto `46dca7e`. |
| `origin/main` | `46dca7e` (PR #44, S2-F13 spec + B→D contract r1; PR #43, Sprint 2 source reconciliation and lock) |
| Other Sprint 2 work read | C: `origin/feat/s2-metering-billing` `6464f80` (S2-F15 p06, unmerged). No A (2.03) spec on any remote branch. |
| Trace checker on `main` snapshot | `validate --source-prefix backend/docs/ --strict` PASS; `check-lock` PASS |
| Trace checker on HEAD snapshot | `validate --strict` PASS; `check-lock` PASS (S2-F05 delta not applied) |
| Dry run (scratchpad copy only) | `main` + D's `registry-delta.json` + D's committed spec files + US/AC/TC patterns widened to `S[12]` in the copy: `validate --strict` PASS, `check-lock` PASS. Without `spec.md` (current working tree) every one of the 47 ACs fails with "file missing". |
| Maven / Testcontainers | NOT RUN (read-only review) |

**What already works (Sprint 1, CI evidence on main):** `room_assignment` table (changeset `accommodation-001-room-assignment`, read-only); `RoomReservationProbeAdapter` Inactive guard (AC-S1-F04-008-02/10/11) on fixture rows; `Operation.ROOM_ALLOCATE`, `CHECK_IN_RECORD`, `CHECK_OUT_RECORD` granted to Accommodation Staff but unused; `student.contract.CurrentRoomProvider` SPI without implementation; occupancy over the synthetic `occupancy_demo` schema; `audit_event`; ArchUnit module-cycle rule (AC-S1-F01-002-03).

**Proposed / not tested:** every 2.05 write, read and schema change; spec rev 2 (47 ACs: 18 draft, 29 blocked, verified by count); B's `AllocationQueue`/`AllocationClaim` r1 (PROPOSED, no agreement row); C's p06 v1 port offers (not accepted).

## 1a Decision status per finding (after [DEC2])

| Finding | Status | Evidence or remaining owner |
| --- | --- | --- |
| DR-01 | Confirmed; awaiting architect | AR-1 |
| DR-02 | Decided: shared per-student key plus `EXCLUDE` on the reservation interval | [DEC2] AR-2 (2), B-3 (relayed); platform owner OPEN-14; B's agreement |
| DR-03 | Decided: new effective-start instant column | [DEC2] AR-2 (1); G6 |
| DR-04 | Resolved: reading B (reservation through the expected end date) | [DEC2] BA-1 |
| DR-05, DR-06 | Open | A (A-3, A-5) |
| DR-07 | Open | Housing owner (OPEN-14) |
| DR-08 | Resolved: feature-local `data-model.md` | [DEC2] L-5 |
| DR-09 | Superseded by DR-22 | — |
| DR-10 | Open; schema proposed in `data-model.md` | Architect; C (OPEN-15) |
| DR-11 | Addressed in `data-model.md` | Architect |
| DR-12 | Decided: one catalog change | [DEC2] L-4; lead and A delivery |
| DR-13 | Open | A (A-2) |
| DR-14 | Decided: cursor-based outcome feed | [DEC2] L-8; consumers |
| DR-15 | Info | — |
| DR-16 | Decided: one checker patch for ACC, APP, PAY, NOT | [DEC2] L-3; lead delivery |
| DR-17 | Resolved by PR #43 | — |
| DR-18 | Open | BR owner |
| DR-19 | Decided: two intervals and a continuation check-in that keeps one stay | [DEC2] BA-1, BA-2; architect |
| DR-20 | Decided as a rule | [DEC2] L-7; B (B-1), C (C-3), A (A-4) apply it |
| DR-21 | Open | C (C-1), OPEN-15 |
| DR-22 | Decided: one global order | [DEC2] L-2; lead updates constitution §V |
| DR-23 | D side applied in AC-S2-F05-001-04 | [DEC2] B-2 (relayed); B's agreement |
| DR-24 | D side proposed (`stay_id`) | C (C-2) |
| DR-25 | Decided: reversals; review item after a final clearance | [DEC2] BA-3, BA-4 |
| DR-26 | Addressed in spec edge cases | — |
| DR-27 | Decided: refuse Inactive accounts | [DEC2] BA-5; A (A-1), B (B-6) |
| DR-28 | Decided: Sprint 2 gate file | [DEC2] L-6; lead delivery. D-1 done |

## 2 Sources and diagrams

Read: RES v0.2, Sprint 2 index v0.2, role decision, APP v0.1, BIL v0.2 (residency/clearance parts), NOT v0.2 (2.05 events, audit, retention), Room v0.4 (BR-RM-01/05/06/40/43/49/52/55/56, definitions, §2.7), `01-ba-decisions.md` (Q-06, Q-15, BQ-11, BQ-29g, S4-7, S4-9), `00-source-reconciliation.md`, access-control matrix (main), constitution §II/§IV/§V/§VII and gates, `architecture.md`, `software-architecture-overview.md` §7, ERD v1 (all sections used), WBS CSV (planning evidence only), changelog, accommodation/housing/identity/student/occupancy code, `ArchitectureRulesTest`, B's 013 contract/approval/design-review/data-model/plan, C's 015 handoff/resolutions/spec.

Not read directly (cited through other documents only): charter §6.3, ACC BSP §2.7/§5.14/§5.23–24, Auth v0.4. Not inspected: `ERD_account_management.png`, `system context diagram.png`, both `.xlsx` workbooks, the APP walkthrough record.

| Diagram | Method | Result |
| --- | --- | --- |
| `ERD/erd_dormitory_hust.png` | Visual only (no XML/draw.io source exists) | Chen m:n `assignment` (start_date, end_date, status) between ROOM and STUDENT: an m:n relationship keyed by (room, student) would forbid a second stay in the same room (renewal, DR-19). FLOOR entity, STUDENT.gender, ACCOUNT.sso_identity. Historical; superseded by ERD v1. |
| `ERD/ERD_room_management.png` | Visual only | ROOM.capacity and rent_price (forbidden by BR-RM-39); ROOM_ASSIGNMENT uses `assigned_at`/`ended_at` **datetime** and a string `student_id` FK, no status. Historical, but it corroborates instant-based residency (DR-03). |
| `Diagram/system architecture diagram.png` | Visual only | Separate "Reporting & Audit" and "Billing & Payment" modules, all arrows go to the database; no inter-module flow, no notification delivery, HUST SSO (superseded). Gives no lock or dependency direction. |
| `design/erd-v1.md` §3, §5 | Mermaid text parsed | Basis for DR-01 to DR-11. |
| `software-architecture-overview.md` | Mermaid text parsed | Only sequence is Google sign-in; no allocation, transfer or clearance sequence exists anywhere. |

## 3 Re-check of existing findings DR-01 to DR-18

Each was re-tested against `main` `46dca7e` and the newer B and C artifacts. "Disproof attempt" records what was tried.

| ID | Status now | Change and evidence |
| --- | --- | --- |
| DR-01 | CONFIRMED, P1 | ERD v1 §11.2 row "Allocation, check-in, checkout" still applies Available + Active type to all three. C's `review-findings.md` reached the same conclusion independently. Nuance: do not drop every capacity check at check-in; RES `### 2.3` says an overstay conflict must be resolved "before another allocation or arrival", so check-in verifies physical capacity at the arrival instant when an overstay exists (ties to OPEN-07). |
| DR-02 | CONFIRMED, P1, now cross-team | B r1 §5 needs the **same** per-student key (CQ-2); C needs a residency guard (DR-21). An exclusion constraint is viable only with the interval definition in DR-19. |
| DR-03 | CONFIRMED, P1 | Disproof attempt: derive the start instant from `checked_in_at` for transfer-created rows instead of a new column. That works, so a new column is one option, not the only fix. The contradiction with ERD v1 §1 ("assignment periods … are `date`") stands, and C's `ResidencyFactsPort` requires half-open UTC instants anyway. |
| DR-04 | OPEN (BA), P1 | Disproof attempt failed. RES `### 1.4` literally says CheckedIn reserves "until actual checkout or transfer" (reading A). Against it: RES `### 2.3` overstay paragraph, APP `### 2.2` "Current residents may apply for a non-overlapping future stay" and APP scenario 1 (reading B). Reading A makes a renewal impossible to allocate before the old stay is checked out (DR-19). Recommendation for the BA: reading B with the two-interval model in DR-19. |
| DR-05 | CONFIRMED, P2 | `CurrentRoomProvider` javadoc still cites ERD v1 §8 "covering today". |
| DR-06 | CONFIRMED, P2 | `ReadHomeHandler` returns `"ASSIGNED"` whenever a provider bean exists and returns a room; `student-api.yaml` `StudentHome.room.state` enum is `[UNASSIGNED]`; frontend type is the literal `'UNASSIGNED'` (read only). |
| DR-07 | CONFIRMED, P1, wider | `housing.contract` still has only `RoomReservationProbe`. C also needs `EffectiveHousingFactsPort` and `GeneratedObligationGuard` from housing. Two developers are blocked on a module with no owner. |
| DR-08 | RECLASSIFIED: OPEN (lead process) | B (DR-07 in 013) and C chose feature-local `data-model.md` proposals reviewed at plan time instead of waiting for ERD v2. D can do the same if the lead accepts that route. |
| DR-09 | SUPERSEDED by DR-22 | B r1 §5 adopted D's order, but C's Q25 order differs (DR-22). |
| DR-10 | UPGRADED to P1 | No longer "possible intentional abstraction": C's `ResidencyFactsPort` and `SourceCorrection` require a correction identity, recorded time and revision per fact. Audit JSON cannot serve as that source. |
| DR-11 | CONFIRMED, P3, extended | Add `UNIQUE (previous_assignment_id)` (one successor per transfer source) and a check that a 2.05-created row carries exactly one of `application_id` or `previous_assignment_id`. Legacy rows carry neither, so the constraint must exempt them. |
| DR-12 | PARTLY RESOLVED at source | Matrix on main now lists transfer, the limited clearance result, accommodation audit history, failed-notice queues and the student's own assignment and cancellation request. Still missing: the identifiers in `identity.contract.Operation`; cancellation decision, staff cancellation, correction and no-show list are granted by RES `### 1.2 Actors and access`, not by matrix rows. B needs intake/appeal operations and C a finance catalog in the same enum; one lead change (B's F13-OW-02). |
| DR-13 | CONFIRMED, P2 | No A 2.03 spec exists. C's `ClearanceContext` also needs a `scopeRevision`, which only A's scope contract can supply. |
| DR-14 | CONFIRMED, P2 | Recommend aligning D's outcome contract with C's `FinancialOutcomeFeed v1` (cursor, eventId, at-least-once, consumer dedup) so 2.08 consumes one pattern. |
| DR-15 | INFO | Extended in section 2. |
| DR-16 | CONFIRMED, P2 | `trace.py` lines 18–21 still accept only `S1`. Dry run in section 1 shows this is the **only** registry blocker. Cross-team defect: C's E01 recipe widens BR to `BR-S2-(PAY|NOT)` only, which rejects `BR-S2-APP-01` (B) and `BR-S2-ACC-01..07` (A). One lead patch must cover ACC, APP, PAY and NOT. |
| DR-17 | RESOLVED on main | PR #43 registered the ten Sprint 2 sources in `source_documents` and locked them; `check-lock` PASS. Spec rev 2 G1, DR-17 and Q9 are stale. |
| DR-18 | CONFIRMED, P3 | `BR-RM-05` and `BR-RM-56` are still `draft` in the main registry. |

## 4 New findings

### DR-19 · P1 · OPEN (BA) plus design gap · A continuing resident's next stay has no defined transition

- **Locator:** RES `### 1.4 Assignment states and dates`; RES `**Transfer**`; APP `### 2.2` "Current residents may apply for a non-overlapping future stay"; APP scenario 1; `01-ba-decisions.md` `| BQ-11 |`; ERD v1 §7 planned exclusion constraint.
- **Counterexample:** X is CheckedIn in R1, expected end 30 June. X's 2026–27 application (stay from 1 July, allowed by APP) is allocated in R1 or R2 before the allocation closes. On 1 July X has not physically moved. (a) Check out the old row at 09:00 and check in the new row at 09:00: during 00:00–09:00 X holds two capacity-reserving rows (BQ-11 violated, R1 counted twice if the same room). (b) Back-date both events to 00:00: records a departure and arrival that did not happen. (c) Transfer: creates a second new row overlapping X's own Allocated row; refused. With a stored-interval exclusion constraint, reading A refuses the allocation itself; reading B with `[start, checked_out_at)` refuses the 09:00 checkout of an overstaying resident.
- **Proposed fix:** two intervals. *Reservation interval* `[effective start, least(effective end, 00:00 after expected end))` drives capacity for new allocations, BQ-11 and any exclusion constraint. *Residence interval* `[actual arrival, actual departure)` drives occupancy, billing, current room and the Inactive guard. An overstay is residence beyond reservation and is flagged (RES `### 2.3`). Add a "continuation check-in": checking in an Allocated row while the same student holds a CheckedIn row ends the old row at the same instant (CheckedOut, reason continuation), like a transfer but into the existing Allocated row. The new event type needs BA confirmation.
- **Tests:** renewal in the same room and in another room; overstay plus next stay; late checkout after the next stay starts; concurrent continuation and allocation into the same room.
- **Affects:** 001-07, 001-09, 001-11, 002-01, 006-01, 007-03, 009-05; B AC-S2-F13-002-06 and CQ-5; C `ResidencyFactsPort`.

### DR-20 · P1 · CONFIRMED by an executable rule · Proposed contracts create module cycles

- **Locator:** `ArchitectureRulesTest.modulesAreFreeOfCycles` (`slices().matching(root + ".modules.(*)..")…beFreeOfCycles()`, AC-S1-F01-002-03).
- **(a)** B r1 `## 6 Request from B to D` puts `hasOverlappingAssignment` in `accommodation.contract`, called by `application`, while `accommodation` calls `application.contract` (`AllocationQueue`, `AllocationClaim`): cycle accommodation ↔ application.
- **(b)** D spec C-09 (`ResidencyHistory` in `accommodation.contract`, consumed by finance) plus C-10 (`ClearanceStatus` from finance, consumed by accommodation): cycle accommodation ↔ finance. C's p06 design avoids it by owning both ports in `finance.contract`.
- **(c)** If A places 2.08 notifications in `identity` or `student`, consuming D's outcome contract closes identity/student ↔ accommodation, because accommodation already calls identity and student contracts. C made the same observation for finance.
- **Disproof attempt:** none of these imports exists yet, so CI passes today; the cycle appears with the first implementation. Not a false positive.
- **Fix:** invert as housing already does with `RoomReservationProbe`. B declares an `AssignmentOverlapProbe` in `application.contract`, implemented in `accommodation.infrastructure`. D implements C's `finance.contract.ResidencyFactsPort`. 2.08 lives in its own module.
- **Tests:** the existing ArchUnit rule; a fixture test per inverted port.

### DR-21 · P1 · CONFIRMED contract mismatch (C ↔ D) · Billing consistency mechanism

- **Locator:** C `contracts/external-handoff.md` row `ResidencyFactsPort v1` ("acquireBillingGuards joins outer transaction; D changes use same guard order"); `engineering-resolutions.md` Q19, Q25, Q42. D spec AC-S2-F05-007-02 and AC-S2-F05-009-04 (outcome records only).
- **Counterexample:** Finance issues November for X, reading 30 nights at revision r. Concurrently staff corrects X's checkout to 20 November and commits before the issue commits. Under C's design that cannot happen, because the correction waits on the guard. Under D's spec it can, and is only safe if C stores revision r per invoice and turns the later outcome (revision r+1) into an adjustment. D's spec states neither. AC-007-02 also says "a month with issued charges", which D cannot know without reading C's data.
- **Fix:** C, D and the lead choose one mechanism: (1) every D residency write takes the residency guard that C's issuance acquires through the port, or (2) revision-based: C records the fact revision per invoice and D guarantees one outcome per committed revision. Reword AC-007-02 to "every correction produces one outcome with its revision; 2.06 decides charge impact".
- **Tests:** a latched race of issuance against correction, checkout and transfer.

### DR-22 · P2 · OPEN (lead) · No single global lock order

- **Locator:** constitution §V "global order `building` -> `room_type` -> `room` (and `role` -> `user_account`)"; ERD v1 §11; B r1 §5 (`intake` → `application` → housing → per-student key); C Q25 (identity → `finance_request` → housing → finance student → … → publication fence).
- **Gap:** neither proposal includes the other's tiers, and B/D's per-student key, C's finance student guard and D's assignment rows are three different per-student locks with no stated relative order. Deadlock example if not pinned: D's clearance finalization holds the residency key and then takes the finance student guard (C Q42), while an issuance implementation takes the finance student guard first and then calls `acquireBillingGuard` for the same student.
- **Proposed order:** `role` → `user_account` → `finance_request` claim → `intake` → `application` → `building` → `room_type` → `room` (ascending) → shared residency key per student (B and D) → finance student → … → publication fence. Ascending key within each tier; no earlier tier after a later one. The constitution text must be amended by the lead.
- **Tests:** one latched race per crossing pair (allocation × transfer, transfer × issuance, finalization × receipt posting).

### DR-23 · P3 · CONFIRMED in B r1 · Cutoff checked against a caller-supplied instant

- **Locator:** B r1 `AllocationClaim.claim(UUID applicationId, long expectedRevision, Instant now)`; RES `| RES-Q05 |` ("reject confirmation at or after that instant").
- **Counterexample:** D captures `now = T − 1 s`, then waits 3 s on an application lock held by a competing claim. The claim succeeds at real time T + 2 s.
- **Fix:** read the injected `Clock` after the application lock in the claim, and recheck the cutoff in D after the last room lock.
- **Test:** a latched thread holds the lock across T.

### DR-24 · P2 · DESIGN GAP · No stay identity across transfers

- **Locator:** RES `**Transfer**` ("A transfer is a continuation of residence for the clearance process"); C `FinancialReadinessQuery v1` and `ClearanceContext {actorId, studentAccountId, stayId, scopeRevision}`; BIL `### 2.4` ("every applicable student-month for the stay").
- **Counterexample:** X moves R1 → R2 → R3 and checks out. The clearance and final-charge window must cover all three rows, but D's model only has per-room assignment ids.
- **Fix:** `stay_id` on every assignment (the origin row's id, carried by transfer and continuation successors); clearance `UNIQUE (stay_id)`.
- **Affects:** 003-01, 006-02 to 006-05.

### DR-25 · P2 · OPEN (BA) · Corrections that change state, and change after clearance

- **Locator:** RES `**Check-in**` step 3 ("Refer a conflicting time or identity to correction"); RES `| RES-Q02 |`; C Q44 and R07 (post-clearance reopen is a D/BA decision).
- **Gap:** AC-007-01 corrects only effective times. Not covered: a check-in or checkout recorded for the wrong student, or for a student who never arrived. Reversing CheckedOut → CheckedIn can collide with a later allocation of the released unit. Also undefined: what happens to a finalized clearance when Finance later posts a legitimate correction that creates debt.
- **Ask the BA:** (1) are status reversals allowed, and with which capacity rule? (2) does a finalized clearance reopen, or is a new review created?

### DR-26 · P3 · DESIGN GAP · Open-ended reservations have no producer

- Every allocation comes from an application with an end date (B r1 `stayEnd`), and a transfer keeps the planned end. The open-ended branches of AC-002-05 and AC-005-01, and B's "assignment without an end date counts as open-ended", are reachable only through legacy or fixture rows.
- **Fix:** 2.05 commands always write `expected_end_date`; keep null handling for legacy rows and label those tests as fixture-based.

### DR-27 · P3 · OPEN (BA) · Inactive account at allocation

- RES `### 2.2` rechecks STUDYING, not account status; APP `### 2.2` requires an Active account only at submission; B r1's claim checks only STUDYING.
- **Counterexample:** an administrator deactivates the student after approval; the allocation still succeeds.
- **Fix:** include `accountActive` in A's `StudentEligibility` and refuse in the claim, if the BA agrees.

### DR-28 · P3 · PROCESS · Gate record and stale branch

- Constitution §II step 5 requires the verdict in `backend/docs/reviews/sprint1/04-design-gate.md`; there is no S2-F05 entry and no Sprint 2 gate file. The lead decides where Sprint 2 gate entries live.
- Spec rev 2 is stale against main: G1/DR-17/Q9 resolved; OPEN-01 now has B r1; DR-12 partly resolved; C-09/C-10 direction conflicts with C (DR-20b); the 2.08 owner is not "unassigned" in C's handoff (C routes 2.08 to A; unconfirmed).
- The uncommitted deletion of the three spec files would break the registry delta if committed (section 1).
- Nit in B's `data-model.md`: "decide together with D's DR-01" should be DR-02.

### Existing OPEN items answered by sources (disproofs)

| Item | Source that answers it | Effect |
| --- | --- | --- |
| OPEN-06 (how an enrollment change is surfaced) | NOT `### 2.1`: "Use each staff workflow's scoped work list for pending reviews" | A derived scoped work list (Allocated rows whose student is not STUDYING); no BA decision needed. Unblocks 002-06 except for C-03. |
| OPEN-07 (effect of an overstay flag) | RES `### 2.3`: "flag the affected room for resolution before another allocation or arrival" | Partly answered: the conflict must be resolved before another allocation or arrival in the conflicting interval. Ask the BA only to confirm that reading. |

### Candidates checked and rejected

| Candidate | Why it is not a finding |
| --- | --- |
| Queue-order write skew (an approval or appeal raises a candidate while staff allocates a lower one) | The order "allocate, then approve" is a valid serial order; the claim and D's recheck read fresh data under READ COMMITTED. |
| Two staff claiming the same top candidate for different rooms | The claim locks the application; the second gets `APPLICATION_ALREADY_ALLOCATED`. |
| B's edit making an application overlap a new assignment | Serialized if B and D use the same per-student key (DR-02/CQ-2); a real finding only if they do not. |
| Capacity revision during a stay | PR-RT-04 refuses while any room references the type; PR-RM-05 locks `room_type` then `room`, which serializes with allocation. |
| A year-long no-show holding capacity until the end | Intentional under RES-Q01 (review at the existing cutoff); staff may cancel a documented no-show earlier. INFO for the BA only. |

## 5 Proposed gate (S2-F05), after [DEC2]

The verdict is recorded in `backend/docs/reviews/sprint2/04-design-gate.md` once the lead creates it ([DEC2] L-6) and the architect decides (AR-1). Until then this table is a proposal.

| Area | Proposed verdict | Blocking items |
| --- | --- | --- |
| Spec revision 3, plan, research, `data-model.md`, contract comments, test design | **GO** (documents only; constitution §VII forbids code before G4 and G5) | — |
| Cancellation-request lifecycle without capacity change (004-01 to 004-03), own reads (008-01, 008-02), audit (009-03), outcome feed (009-04), no-show cutoff (005-01) | **GO for planning**; schema needs G6 | Not affected by any open P0/P1 finding |
| Capacity-affecting commands (allocation, check-in, continuation, transfer, cancellation approval, staff cancellation, checkout, corrections, reversals) | **BLOCKED** | DR-07 and OPEN-14 (housing and platform owners); G6 |
| Ranked allocation | **BLOCKED** | OPEN-01 (B-1, B-4, B-5), OPEN-13 |
| Residency facts for billing | **BLOCKED** | OPEN-15 (C-1), C-09 agreement |
| Clearance | **BLOCKED** | OPEN-03 (C-2 to C-4) |
| Scope and permissions | **BLOCKED** | OPEN-02, OPEN-04 delivery |
| Current-room provider | **BLOCKED** | OPEN-11 |
| Registry application | **BLOCKED** | OPEN-12 delivery; human lock of [DEC2] |

## 6 Cross-team contract dependency matrix

Letters: A account/profile and supporting services, B 2.04 application/queue, C billing/payment, D 2.05 assignment/residency. "Unassigned" means no developer has been named.

| # | Contract | Producer → consumer | Existing | Proposed | Approval required | D ACs blocked |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `AllocationQueue`, `AllocationClaim` | B → D | none | r1 PROPOSED 2026-12-03 (`specs/013-s2-applications/contracts/allocation-queue.md`) | B + D + lead; D's comments DR-20a, DR-23, CQ-2, CQ-5 | 001-01 to 001-05, 004-05 |
| 2 | Assignment overlap check | D implements → B consumes | none | B r1 §6 (wrong direction) → invert to `application.contract` probe | B + D + lead | B AC-002-06 |
| 3 | `StudentEligibility` (Active account, approved profile, enrollment) | A → B, D | none; no A proposal | needed by B DR-01 and D C-03 | A + lead | 001-05, 002-06 |
| 4 | Accommodation building scope + `scopeRevision` | A → D (and C via D's context) | synthetic `occupancy_demo.staff_building` only | none yet | A + lead | 003-04, 009-02, 006-05 |
| 5 | `identity.contract.Operation` additions | lead/A → all | 3 ops for 2.05 | D 7 ops, B intake/appeal, C finance catalog, in one change | lead + A + PO | 009-01, 006-05 |
| 6 | Room lock + room facts over an interval | housing → D | only `RoomReservationProbe` (inverse) | D's `RoomCapacityLock` (DR-07) | owner unassigned; lead assigns + architect | every capacity-affecting AC |
| 7 | `EffectiveHousingFactsPort`, `GeneratedObligationGuard` | housing ↔ C | none | C p06 v1 offer | owner unassigned + C + lead | context: shares housing locks with D |
| 8 | `RoomReservationProbe` (Inactive guard) | D implements → housing | implemented S1-F04 | unchanged; recheck after DR-04/DR-19 | housing owner | 009-05 |
| 9 | `ResidencyFactsPort` incl. billing guard | D implements → C (`finance.contract`) | none | C p06 v1 offer; spec revision 3 adopts it as C-09 (r2 had the opposite direction) | C + D + lead (DR-20b, DR-21) | 007-02, 009-04 |
| 10 | `FinancialReadinessQuery` + readiness-changed event | C → D (`finance.contract`) | none | C p06 v1 offer; D spec C-10 | C + D + lead; DR-24, DR-25 | 006-02 to 006-05 |
| 11 | Assignment outcomes for notices and audit | D → 2.08 (A, per C's handoff; unconfirmed) | none | D C-11; align with C's `FinancialOutcomeFeed` | A + lead | 009-04 |
| 12 | Residency history for occupancy | D → occupancy | none (synthetic source) | D C-09 | occupancy owner unassigned + lead | AC-S1-F05-001-01 (theirs) |
| 13 | `CurrentRoomProvider` | D implements → A (`student.contract`) | SPI, no implementation | RES §1.4 semantics | A + D | 008-03 |
| 14 | HTTP `StudentHome.room` | A → frontend | AGREED enum `[UNASSIGNED]` (`specs/003-student-accounts/contracts/student-api.yaml`) | A's reviewed change before #13 is enabled | A + frontend lead (handoff only) | 008-03 |
| 15 | Checker ID patterns, gate location, global lock order, constitution text | lead → all | S1 only; constitution order housing/identity only | DR-16, DR-22, DR-28 | lead (source lock by an authorized human) | registry; every locked path |
| 16 | Shared per-student lock (if advisory) | platform → B, C, D | none | DR-02/DR-22 | platform owner unassigned + lead | 001-09, 003-05 |

## 7 Implementation delta after the gates (D only)

- **Schema (new changesets only):** effective start instant or derivation rule (DR-03); `stay_id`, `application_id` (origin only), `previous_assignment_id` with `UNIQUE` and an origin/continuation check (DR-11, DR-24); reservation-interval column if an exclusion constraint is chosen (DR-19); tables for cancellation requests (partial unique Pending), skip records, residency events/corrections with revision (DR-10), clearance (`UNIQUE (stay_id)`), outcomes with cursor.
- **Code:** domain types for the two intervals and the state machine; handlers per resource; staff and student controllers; adapters for B's queue/claim, A's eligibility and scope, housing's lock, C's ports; `CurrentRoomProvider` only after #14.
- **Tests:** unit (interval arithmetic, states); Testcontainers PostgreSQL (constraints, queries); latched concurrency for every crossing in DR-22; HTTP security incl. CSRF and cross-scope existence hiding; ArchUnit cycle rule for every new port; `OpenApiContentIT`.

## 8 Remaining decisions (none can be made by an agent)

| Decision | Who |
| --- | --- |
| Owners for housing, occupancy and platform; confirm the 2.08 owner (L-1) | Lead |
| Deliver the decided checker patch, catalog change, constitution lock order, Sprint 2 gate file and `btree_gist` coordination | Lead (and A for the catalog) |
| G2 and G6 verdict on this review and `data-model.md` (AR-1) | Architect |
| B-1 (invert r1 §6), confirm B-4 and B-5, record agreement on B-2, B-3, B-6 in r1 | B (+ D, lead) |
| C-1 (guard or revisions), C-2 (`stayId`), confirm C-3 to C-5 | C (+ D, lead) |
| A-1 to A-5 (eligibility, scope with revision, `StudentHome`, 2.08 placement, provider javadoc) | A |
| Per-AC acceptance of spec revision 4 (PO-1) | PO |
| Names, roles and dates for the relayed answers in [DEC2], if they can be supplied | Whoever answered |
| Human review and lock of [DEC2] before the registry delta is applied | Authorized human |

[DEC2]: ../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
