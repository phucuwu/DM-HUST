# S2-F05 design review r4 and proposed design gate

**Feature** S2-F05, WBS 2.05 (owner D) · **Spec** [spec.md](spec.md) revision 5 · **Data model** [data-model.md](data-model.md) (draft) · **Handoff** [lead-handoff.md](lead-handoff.md) · **Date** 2026-12-05 · **Status** PROPOSAL by an AI reviewer.

r4 re-tests every finding DR-01 to DR-28 and the data-model open points DM-1 to DM-9 against a concrete counterexample (section 3), and adds DR-29 to DR-37 from the round-2 clarification (section 4b). A finding is closed only when a human reviewer confirms it (constitution §II, condition C6). **No human has approved any finding.** The only human input on record is:

- the answers relayed on 2026-12-05 in [`01-approval-record-s2-f05.md`](../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md) ([DEC2]), which carry no approver name, role or date and are cited per item only where one applies;
- the Sprint 2 source lock of PR #43.

Status words: **CONFIRMED** (the counterexample holds), **REJECTED** (the counterexample fails; the reason is recorded), **SUPERSEDED**, **RESOLVED** (a source or a relayed decision answers it; still awaiting human closure under C6), **UNRESOLVED** (cannot be decided from the repository).

## 1 Baseline

| Item | Value |
| --- | --- |
| Branch | `docs/s2-f05-spec`, spec revision 4 at `2c4b481` plus this change; in sync with origin |
| `origin/main` | `46dca7e`, unchanged since r3 |
| Other Sprint 2 work read | B: `specs/013-s2-applications/` on main (contract r1, `http-api.md`, `data-model.md`). C: `origin/feat/s2-metering-billing` `6464f80` (p06 `contracts/external-handoff.md`, `contracts/validation-limits.json`, `data-model.md`). A: no 2.03 spec on any remote branch. |
| Code facts | `identity.contract.Operation` has three 2.05 operations, B's `ACCOMMODATION_APPLICATION_REVIEW`, and the module-served audit reads `ROOM_AUDIT_READ`, `ACCOUNT_AUDIT_READ`. `backend/src/main` has no `@Scheduled` or `@EnableScheduling`. `application.yml` sets `statement_timeout=30000` and no `lock_timeout`. `platform/audit` writes `audit_event`. |
| Trace checker | Real registry: `validate --strict` PASS, `check-lock` PASS. Dry run with the delta merged and ID patterns widened: non-strict PASS; strict fails only on the unlocked [DEC2] path. |
| Maven / Testcontainers | NOT RUN (documents only) |

## 2 Sources and diagrams

Read: RES v0.2, Sprint 2 index v0.2, role decision, APP v0.1, BIL v0.2 (residency/clearance parts), NOT v0.2 (2.05 events, audit, retention), Room v0.4 (BR-RM-01/05/06/40/43/49/52/55/56, definitions, §2.7), `01-ba-decisions.md` (Q-06, Q-15, BQ-11, BQ-29g, S4-7, S4-9), `00-source-reconciliation.md`, access-control matrix (main), constitution §II/§IV/§V/§VII and gates, `architecture.md`, `software-architecture-overview.md` §7, ERD v1 (all sections used), WBS CSV (planning evidence only), changelog, accommodation/housing/identity/student/occupancy code, `ArchitectureRulesTest`, B's 013 contract/approval/design-review/data-model/plan, C's 015 handoff/resolutions/spec.

Round 2 (r4) also read: RES v0.2 in full again; access-control matrix rows 29 to 42 and its notes; NOT `### 2.1`, `### 2.4`, `### 2.5` and `| NOT-Q04 |`; C p06 `external-handoff.md` (ResidencyFactsPort, FinancialReadinessQuery, FinancialOutcomeFeed, lock order), `validation-limits.json` and `data-model.md`; B `http-api.md` conventions.

Not read directly (cited through other documents only): charter §6.3, ACC BSP §2.7/§5.14/§5.23–24, Auth v0.4. Not inspected: `ERD_account_management.png`, `system context diagram.png`, both `.xlsx` workbooks, the APP walkthrough record.

| Diagram | Method | Result |
| --- | --- | --- |
| `ERD/erd_dormitory_hust.png` | Visual only (no XML/draw.io source exists) | Chen m:n `assignment` (start_date, end_date, status) between ROOM and STUDENT: an m:n relationship keyed by (room, student) would forbid a second stay in the same room (renewal, DR-19). FLOOR entity, STUDENT.gender, ACCOUNT.sso_identity. Historical; superseded by ERD v1. |
| `ERD/ERD_room_management.png` | Visual only | ROOM.capacity and rent_price (forbidden by BR-RM-39); ROOM_ASSIGNMENT uses `assigned_at`/`ended_at` **datetime** and a string `student_id` FK, no status. Historical, but it corroborates instant-based residency (DR-03). |
| `Diagram/system architecture diagram.png` | Visual only | Separate "Reporting & Audit" and "Billing & Payment" modules, all arrows go to the database; no inter-module flow, no notification delivery, HUST SSO (superseded). Gives no lock or dependency direction. |
| `design/erd-v1.md` §3, §5 | Mermaid text parsed | Basis for DR-01 to DR-11. |
| `software-architecture-overview.md` | Mermaid text parsed | Only sequence is Google sign-in; no allocation, transfer or clearance sequence exists anywhere. |

## 3 Re-evaluation of every finding

Each row states the counterexample used in r4, the verdict, the disposition with its remaining owner, the affected IDs (AC suffixes of S2-F05 unless prefixed) and the human decision on record. Full texts: DR-01 to DR-18 in r2 (commit `2e6c23b`), DR-19 to DR-28 in section 4, DR-29 to DR-37 in section 4b, DM-1 to DM-9 in [data-model.md](data-model.md) section 6.

| ID | Counterexample | Verdict | Disposition, remaining owner | Affected | Human decision on record |
| --- | --- | --- | --- | --- | --- |
| DR-01 | Type T is deactivated after X's allocation and X arrives: ERD v1 §11.2 refuses check-in, RES `**Check-in**` step 1 requires it. A room turns UnderMaintenance while Y is CheckedIn and Y leaves: §11.2 refuses checkout, so capacity is never released. | CONFIRMED, P1 | Spec follows RES; ERD v1 §11.2 superseded for 2.05; ERD owner corrects it. Architect | 002-04, 006-01 | none |
| DR-02 | S moves R1 → R2 (locks R1, R2) while S's overlapping next allocation goes to R3 (locks R3); no shared lock, both commit. | CONFIRMED, P1 | Decided: shared per-student key plus `EXCLUDE`. Remaining: platform owner (OPEN-14), B's r2, `btree_gist` on production (L-11) | 001-09, 002-07, 003-02, 003-05 | [DEC2] AR-2 (2); B-3 is a relayed D position |
| DR-03 | R2 has capacity 1; X leaves at 10:00 on day D, Y transfers in at 14:00. A date start counts Y from 00:00, overlaps X, and refuses the transfer. | CONFIRMED, P1 | Decided: `effective_start_at`. Architect at G6 | 001-07, 001-09, 003-01, 006-01 | [DEC2] AR-2 (1) |
| DR-04 | X is CheckedIn to 30 June; Y is allocated from 1 July into the one-bed room. "Until actual checkout" refuses Y and X's own renewal. | RESOLVED | Reading B in 001-11 and 007-03 | 001-11, 007-03, 009-05 | [DEC2] BA-1 |
| DR-05 | X overstays on 2 July; a provider following ERD v1 §8 returns no room while the Inactive guard treats X as present. | CONFIRMED, P2 | A corrects the javadoc (A-5) | 008-03 | none |
| DR-06 | D registers `CurrentRoomProvider`; `ReadHomeHandler` returns `ASSIGNED`, outside the agreed enum `[UNASSIGNED]`. | CONFIRMED, P2 | Provider stays off until A's reviewed change (A-3, OPEN-11) | 008-03; AC-S1-F03-006-01 | none |
| DR-07 | D reads room status unlocked while a Housing Manager sets UnderMaintenance (PR-RM-03 locks building then room); the allocation commits into a closed room. | CONFIRMED, P1 | Housing's `RoomCapacityLock`; housing has no owner (OPEN-14) | every capacity-affecting AC | none |
| DR-08 | G6 has no reviewed model for the new tables while ERD v2 is missing. | RESOLVED (process) | Feature-local `data-model.md`, reviewed at G6 | all schema | [DEC2] L-5 |
| DR-09 | — | SUPERSEDED by DR-22 | — | — | — |
| DR-10 | Staff corrects X's checkout from 30 to 20 November after the November invoice. With only the current `checked_out_at` and audit JSON, C cannot tell which fact revision it billed or reproduce the original. | CONFIRMED, P1 | `residency_event` with stay revision proposed; architect; C-1 decides how C uses it | 002-01, 007-01, 007-02, 009-03 | none |
| DR-11 | A transfer row copies `application_id`; `UNIQUE (application_id)` rejects the transfer. | CONFIRMED, P3 | Addressed in data-model §2; architect | 001-05, 003-01 | none |
| DR-12 | A transfer endpoint has no `Operation`: it is unguarded or reuses `ROOM_ALLOCATE`, granting transfer to whoever may allocate. | CONFIRMED, P2 | One catalog change decided; delivery pending. Round 2 may add a finalize operation (BA-8) and an audit read (L-9) | 009-01, 006-05 | [DEC2] L-4 |
| DR-13 | Staff assigned to building A request a building-B assignment; only the synthetic `occupancy_demo.staff_building` exists. | CONFIRMED, P2 | A supplies scope with `scopeRevision` (A-2, OPEN-02) | 003-04, 006-05, 009-02 | none |
| DR-14 | An allocation commits and nothing tells 2.08, so no notice is created. | RESOLVED (mechanism) | Cursor feed decided; consumer shape waits for owners (OPEN-14) and DR-30 | 009-04 | [DEC2] L-8 |
| DR-15 | Searched for a historical PNG contradiction not yet recorded; none found (FND-01 to 03, 15 to 17 cover them). | REJECTED (INFO) | No action | — | — |
| DR-16 | Applying the delta today: `validate` fails "Invalid AC ID format" for every S2 ID. | CONFIRMED, P2 | One checker patch decided; lead delivery | registry; BR link of 009-04 | [DEC2] L-3 |
| DR-17 | Registering a Sprint 2 source fails `check-lock`; on main after PR #43 it passes. | RESOLVED | The same rule now applies to [DEC2], which an authorized human must lock | registry | PR #43 (human source lock) |
| DR-18 | Marking 001-06 `ready` fails the checker because BR-RM-05 and BR-RM-53 are `draft`. | CONFIRMED, P3 (extended to BR-RM-53 in spec revision 4) | BR owner confirms the draft BRs | 001-06, 001-07, 003-02 | none |
| DR-19 | Renewal on 1 July (section 4). | CONFIRMED; design decided | Two intervals and continuation check-in; architect at G6 | 001-07, 001-09, 001-11, 002-07, 002-08, 007-03 | [DEC2] BA-1, BA-2 |
| DR-20 | Cycles (a) to (c) in section 4. | CONFIRMED (executable rule) | Rule decided; applied when B-1, C-3, A-4 are answered | C-09, C-11, C-13 | [DEC2] L-7 |
| DR-21 | November invoice against a checkout correction (section 4). | CONFIRMED, P1 | C-1 unanswered (OPEN-15) | 007-02 | none |
| DR-22 | Clearance against issuance deadlock (section 4). | CONFIRMED; order decided | Lead amends constitution §V, including the DM-3 tier | every command | [DEC2] L-2 |
| DR-23 | Claim at T − 1 s granted at T + 2 s (section 4). | CONFIRMED, P3 | D side applied in 001-04; B records it in r2 | 001-04 | [DEC2] B-2 is a relayed D position |
| DR-24 | R1 → R2 → R3 then checkout: the clearance window spans three rows (section 4). | CONFIRMED, P2 | `residency_stay` proposed (DM-5); C-2 unanswered | 002-08, 003-01, 006-02 to 006-05 | [DEC2] BA-2 (2) for one stay |
| DR-25 | Wrong-student checkout; debt after a final clearance (section 4). | RESOLVED for check-in and checkout | 007-04 and 006-07 written; remaining scope moved to DR-33 | 006-07, 007-04 | [DEC2] BA-3, BA-4 |
| DR-26 | A test of an open-ended Allocated row through a 2.05 command cannot be written: every command writes an end date. | CONFIRMED, P3 | Edge cases state it; open-ended tests are fixture-based | 002-05, 005-01 | none |
| DR-27 | The student is deactivated after approval and the allocation succeeds (section 4). | RESOLVED | A-1 returns account status; B records B-6 | 001-12 | [DEC2] BA-5 |
| DR-28 | No Sprint 2 gate file (section 4). | Partly RESOLVED | Branch restored; lead creates the gate file | gate record | [DEC2] L-6, D-1 |
| DM-1 | Fresh database: Liquibase runs `accommodation/` before `application/`; the FK from `room_assignment.application_id` to B's table fails and the migration stops. | CONFIRMED, P1 | Lead and B (L-10) | 001-01 | none |
| DM-2 | The hosting database rejects `CREATE EXTENSION btree_gist`; deployment stops at the D changeset. | UNRESOLVED | Lead or operations verify (L-11); fallback is the per-student key alone | 001-09 | [DEC2] AR-2 (2) chose the constraint |
| DM-3 | Looked for a transaction that takes a lock after the outcome sequence: none exists, it is always last. | REJECTED as a defect | The lead writes the tier into §V with L-2 | every command | none |
| DM-4 | `DMS_BUSINESS_TIMEZONE` differs from a hard-coded backfill zone: `reserved_until` shifts by the offset. Deployed databases hold no rows. | CONFIRMED, P3 | Liquibase parameter; architect | 001-07 | none |
| DM-5 | C-2 asked for "the first assignment's id"; D proposes a `residency_stay` id. A consumer that assumes the first form breaks. | CONFIRMED (wording), P3 | C confirms the form (C-2) | 006-02 to 006-05 | none |
| DM-6 | See DR-32. | — | — | — | — |
| DM-7 | A stored overstay flag would save a query, but it goes stale when a late checkout is recorded with an earlier effective time. | REJECTED as a defect | Derived under the room lock | 007-03 | none |
| DM-8 | See DR-31. | — | — | — | — |
| DM-9 | See DR-29. | — | — | — | — |

## 4 Findings added in r3 (DR-19 to DR-28)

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

## 4b New findings in r4

### DR-29 · P3 · CONFIRMED inconsistency (spec ↔ data model) · Skip reason recorded by staff or determined by the system

- **Locator:** RES `### 2.1 Match a ranked applicant to a room` step 4 ("record the reason and leave their rank unchanged"); RES `| RES-Q05 |`; AC-S2-F05-001-02 ("with a recorded reason … Without a recorded skip reason … refused"); data-model `allocation_skip.reason_code` ("computed by the server, not typed by staff").
- **Counterexample:** staff allocate R to B, skipping A, and type "not suitable". If the server decides qualification, the typed text changes nothing, and the AC's branch "without a recorded reason → refused" cannot occur. If staff decide, the AC's branch "A qualifies → refused" still needs the server to decide. The two documents describe different behavior.
- **Disproof attempt:** every criterion in RES §2.1 (STUDYING, ownership, Available room, Active type, capacity over the stay, the student's own overlap) is computable; preferences are advisory and gender is excluded. That supports system-determined reasons, but does not rule out a documented criterion outside DMS data (for example an accessibility need) that the BA may intend.
- **Fix:** BA-12. **Tests:** A qualifies → refused; A lacks capacity for her own stay → a skip row with its code; if BA allows it, the documented staff-reason path.
- **Affects:** 001-02; DM-9.

### DR-30 · P2 · CONFIRMED in D's own draft, fix applied to the draft · Approval wrote two outcomes and no request reference

- **Locator:** NOT `### 2.1 Select events, recipients and content` ("An approved cancellation request produces one student notice covering the decision and cancelled assignment"; row `| Room allocated, transferred or cancelled, or cancellation request decided |`: "Assignment or request reference and outcome"); data-model outcome types before r4.
- **Counterexample:** staff approve X's request. The earlier draft wrote `CANCELLATION_DECIDED` and `CANCELLED`, so 2.08 would create two notices, and neither carried the request id that the notice must reference.
- **Fix (in data-model, awaiting the architect):** an approval writes one `CANCELLATION_DECIDED` outcome with `decision` and `cancellation_request_id`; `CANCELLED` is written only for a staff cancellation.
- **Tests:** approval → exactly one outcome with the request id; rejection → one outcome; staff cancellation → one `CANCELLED`.
- **Affects:** 004-04, 009-04.

### DR-31 · P1 · CONFIRMED gap (C ↔ D, platform) · No finance change signal reaches D, and nothing could run it

- **Locator:** RES `**Checkout and financial clearance**` step 4 ("Recheck when Finance records a change"); AC-S2-F05-006-04, 006-07; C `contracts/external-handoff.md` rows `FinancialReadinessQuery v1 / C→D` (a query) and `FinancialOutcomeFeed v1 / C→A` (A is its only consumer); C's lock order ("no earlier-tier acquisition in callbacks"); no `@Scheduled` or `@EnableScheduling` in `backend/src/main`.
- **Counterexample:** X's clearance is PENDING on debt. Finance posts X's payment; nothing tells D, so clearance stays PENDING until someone happens to reopen it. A synchronous callback from C's posting into D would run under C's finance student guard and then take D's per-student key, an earlier tier, which [DEC2] L-2 forbids. After a final clearance (BA-4) the review item is never raised.
- **Fix:** C-6 (C + D + lead; a platform owner if a scheduler is added).
- **Tests:** payment after a pending clearance → FINAL after one poll; a finance change after FINAL → one review item; duplicate delivery → one item; C unavailable → clearance stays PENDING and checkout is unaffected.
- **Affects:** 006-04, 006-07; DM-8.

### DR-32 · P2 · OPEN (BA) · Who finalizes clearance

- **Locator:** RES `### 1.2 Actors and access` (Accommodation Staff "Check a limited finance clearance result when closing a stay under section 2.4"); RES `**Checkout and financial clearance**` step 4 ("Finalize administrative clearance only when …"); matrix `| Receive the limited financial-clearance result for an authorized stay |`; AC-S2-F05-006-03 (automatic).
- **Counterexample:** X's debt is paid at 02:00 and the spec makes clearance FINAL with no staff action. If the BA meant staff to complete clearance after checking, nobody did, and the catalog change the lead is merging (L-4) has no operation for it.
- **Fix:** BA-8. **Affects:** 006-03, 006-05; L-4.

### DR-33 · P2 · OPEN (BA) · Reversal covers only check-in and checkout

- **Locator:** [DEC2] `### BA-3.` (asked and answered for check-in or checkout); RES `| RES-Q02 |` ("reasoned event corrections"); RES `**Student cancellation before check-in**` step 5 ("Cancellation does not return the old application to the queue"); AC-S2-F05-004-05, 007-04.
- **Counterexample:** staff approve X's cancellation request when they meant Y's. X's assignment is Cancelled and the unit released; X's application cannot return to the queue (004-05) and 007-04 offers no reversal. X's only path is a new application, possibly after the intake closed.
- **Fix:** BA-10. **Affects:** possible new ACs under US-S2-F05-007; 002-07, 003-01, 004-04, 005-02.

### DR-34 · P2 · OPEN (lead, A, PO) · Nobody serves the accommodation audit-history review

- **Locator:** matrix `| Review accommodation audit history within source-process scope |` (Accommodation Staff); NOT `### 2.4 Review the trail of sensitive changes` (find by record, type, actor and time; show effective time, values and reason; "Accommodation audit history follows its source-process permissions"); NOT `| NOT-Q04 |`; `Operation` precedents `ROOM_AUDIT_READ` and `ACCOUNT_AUDIT_READ`, each served by its own module; AC-S2-F05-009-03 writes audit only.
- **Counterexample:** staff of building A want to see who cancelled assignment Z. D writes the audit entry, but no endpoint returns it; 2.08 could serve a generic audit read but cannot decide building scope without D.
- **Fix:** L-9. **Affects:** 009-03; a new AC if accommodation serves it; L-4; NOT `### 2.5` retention (five years; cleanup deferred).

### DR-35 · P2 · OPEN (BA, PO, with C) · Clearance fields for Accommodation Staff are undefined

- **Locator:** RES `**Checkout and financial clearance**` step 3 ("Show authorized Accommodation Staff only the information needed to complete clearance"); matrix note "Accommodation Staff receives only the clearance result needed for an authorized stay"; C `FinancialReadinessQuery v1` ("minimal positive debt, completeness, reasons"; "cross-building aggregate never truncated"); AC-S2-F05-006-05.
- **Counterexample:** X stayed in building B last year and in A now. Staff scoped to A close the A stay; C reports X's total positive debt, which includes building-B invoices. Showing the amount reveals financial data from outside the staff member's scope; hiding it may leave staff unable to tell the student what blocks clearance.
- **Fix:** BA-9. **Affects:** 006-05.

### DR-36 · P3 · OPEN (BA) · Revised end on transfer

- **Locator:** RES `**Transfer**` step 2 ("Preserve the planned end unless staff explicitly authorizes a valid revised end as part of the move"); AC-S2-F05-003-01; APP `### 2.4 Rank and maintain the allocation queue`.
- **Counterexample:** X's application ends 30 June. On 1 May staff move X with a revised end of 31 August. X now holds July and August without an application, ahead of the next intake's ranked applicants, and billing counts the extra nights. "Valid" is not defined.
- **Fix:** BA-11. **Affects:** 003-01.

### DR-37 · P3 · OPEN (lead) · No shared lock-timeout and retry policy

- **Locator:** `backend/src/main/resources/application.yml` (`statement_timeout=30000`, no `lock_timeout`); C `contracts/validation-limits.json` (`lockTimeoutMs` 5000, `statementTimeoutMs` 25000, two retries); [DEC2] L-2 (one lock order across modules).
- **Counterexample:** a D transfer holds R1, R2 and the student key, then waits on C's finance student guard (if C-1 chooses the guard). C's issuance gives up after 5 s and retries; D waits up to 30 s. The modules report different errors for the same contention.
- **Fix:** L-12. **Tests:** contention beyond the timeout gives the agreed error and no partial write. **Affects:** error behavior of every write; not a blocker.

### Candidates checked and rejected in r4

| Candidate | Why it is not a defect |
| --- | --- |
| The outcome-sequence row as a deadlock or bottleneck | It is always the last lock, so no cycle can pass through it; writes are staff-driven and few. |
| A cancellation request racing a check-in | Both take the per-student key first; the partial unique index keeps one Pending request. |
| Money rounding inside 2.05 | D stores and computes no amount. Clearance compares C's whole-VND posted balance with zero (RES-Q03 "all … positive posted dormitory balances"; C money is `NUMERIC(28,0)`). |
| A same-room continuation changes the bill | Rent is attributed per night and room (BIL-Q02); the continuation instant changes which assignment holds the night, not the amount. |
| Reversing a checkout after a FINAL clearance | 007-04 voids the clearance and keeps it; BA-4 concerns finance changes, not a reversed departure. |
| An effective time a few seconds in the future through client clock skew | Avoided by proposal P-02 in [lead-handoff.md](lead-handoff.md) (effective time optional, server clock by default); rule A-1 itself is sound. |

## 5 Proposed gate (S2-F05), r4

The verdict is recorded in `backend/docs/reviews/sprint2/04-design-gate.md` once the lead creates it ([DEC2] L-6) and the architect decides (AR-1). Until then this table is a proposal.

| Area | Proposed verdict | Blocking items |
| --- | --- | --- |
| Spec revision 5, data-model draft, this review, the lead handoff | **GO** (documents only; constitution §VII forbids code before G4 and G5) | — |
| Draft ACs: 001-10, 002-02, 002-03, 002-05, 003-03, 004-01 to 004-03, 005-01, 005-03, 006-06, 008-01, 008-02, 009-03, 009-05 | **GO for planning**; schema needs G6; PO-1 per AC | No open P0/P1 finding |
| Outcome feed (009-04) | **BLOCKED** | OPEN-14 (no consumer owner), DR-30 review |
| Capacity-affecting commands (allocation, check-in, continuation, transfer, cancellation approval, staff cancellation, checkout, corrections, reversals) | **BLOCKED** | DR-07 and OPEN-14; G6; DM-1, DM-2 |
| Ranked allocation | **BLOCKED** | OPEN-01, OPEN-13, OPEN-19 |
| Transfer revised end | **BLOCKED** | OPEN-20 |
| Residency facts for billing | **BLOCKED** | OPEN-15, C-09 agreement |
| Clearance | **BLOCKED** | OPEN-03, OPEN-16, OPEN-17, OPEN-18 |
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
| 17 | Finance change signal for the clearance recheck | C → D | none; C's feed serves A only | C-6 options | C + D + lead | 006-04, 006-07 |
| 18 | Accommodation audit-history review | accommodation or 2.08 → staff | `audit_event` writes only | L-9 options | lead + A + PO | 009-03 (and a new AC) |
| 19 | Scheduler for polling consumers | platform → D, and 2.08 for its feeds | none | needed by C-6 option A and by any feed consumer | platform owner (OPEN-14) + lead | 006-04, 006-07 |

## 7 Implementation delta after the gates (D only)

- **Schema (new changesets only):** effective start instant or derivation rule (DR-03); `stay_id`, `application_id` (origin only), `previous_assignment_id` with `UNIQUE` and an origin/continuation check (DR-11, DR-24); reservation-interval column if an exclusion constraint is chosen (DR-19); tables for cancellation requests (partial unique Pending), skip records, residency events/corrections with revision (DR-10), clearance (`UNIQUE (stay_id)`), outcomes with cursor.
- **Code:** domain types for the two intervals and the state machine; handlers per resource; staff and student controllers; adapters for B's queue/claim, A's eligibility and scope, housing's lock, C's ports; `CurrentRoomProvider` only after #14.
- **Tests:** unit (interval arithmetic, states); Testcontainers PostgreSQL (constraints, queries); latched concurrency for every crossing in DR-22; HTTP security incl. CSRF and cross-scope existence hiding; ArchUnit cycle rule for every new port; `OpenApiContentIT`.
- **r4 additions:** outcome columns `cancellation_request_id` and `decision` (DR-30); a scheduled consumer of C's change signal if C-6 chooses polling (DM-8); a staff skip-reason column only if BA-12 allows it (DM-9).

## 8 Remaining decisions (none can be made by an agent)

The questions with options, evidence, consequences, tests and owners, and the reconciliation proposals for files owned by others, are in [lead-handoff.md](lead-handoff.md).

| Decision | Who |
| --- | --- |
| Owners for housing, occupancy and platform; confirm the 2.08 owner (L-1) | Lead |
| Deliver the decided checker patch, catalog change, constitution lock order (with the DM-3 tier) and Sprint 2 gate file | Lead (and A for the catalog) |
| Round 2: L-9 audit-history owner, L-10 changelog order, L-11 `btree_gist` on production, L-12 timeout policy | Lead (with A, B, PO as listed) |
| Round 2: BA-8 to BA-12 | BA (BA-9 with PO and C) |
| Round 2: C-6 finance change signal | C + D + lead |
| G2 and G6 verdict on this review and `data-model.md` (AR-1) | Architect |
| Round 1 still open: B-1, B-4, B-5 (B); C-1 to C-5 (C); A-1 to A-5 (A) | B, C, A |
| Per-AC acceptance of spec revision 5 (PO-1) | PO |
| Names, roles and dates for the relayed answers in [DEC2] | Whoever answered |
| Human review and lock of [DEC2] before the registry delta is applied | Authorized human |

[DEC2]: ../../backend/docs/reviews/sprint2/01-approval-record-s2-f05.md
