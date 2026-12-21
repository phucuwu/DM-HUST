# Decision record: S2-F14 rounds 9, 10 and 11, D's answers and defaults, 2026-12-21

**Type:** D's response to three question sheets kept outside the repository:

- `S2-F14_vong-9_finance-contract_cau-hoi_theo-vai-tro_2026-12-16.docx` (Q9-*, C's finance contract on `main`);
- `S2-F14_vong-10_S3-schema-G6_cau-hoi_theo-vai-tro_2026-12-17.docx` (Q10-*, G6 of the S3 schema, PR #121);
- `S2-F14_vong-11_S3-http-api_cau-hoi_theo-vai-tro_2026-12-21.docx` (Q11-*, the S3 HTTP shapes in PR #146).

On 2026-12-21 the user, who is member D (WBS 2.05), wrote: "tất cả đều làm theo đề xuất của m luôn đi" ("follow your recommendation on all of them").

**Approver as stated:** D only. The message is D's answer to the questions addressed to D. For every other question it is D's instruction to apply the recommendation as D's working default. It is **not** an answer from the BA, PO, lead, architect, frontend lead, A or C, and this record never counts it as one (constitution §IX). Each default below is marked "pending" with the addressee, as [DEC6] did for the unanswered round-5 questions.

**Scope of effect:**
- No AC changes status. No gate (G4, G5, G6, DTO freeze) is passed by this record.
- D plans and drafts on the defaults. Work that a default would make final waits for the addressee's answer: an AC becoming `ready`, a schema moving into `db/changelog/`, a DTO freeze, or a merge.

## Facts checked when recording

Checked on 2026-12-21 with `origin/main` at `82cfd3d1`:

- `db.changelog-master.xml` has no `finance/` include (FC-1 still open).
- `modules/finance/contract` has `FinanceReadinessChangeFeed`, `ReadinessEvent` and `ReadinessPage`, but no `FinancialReadinessQuery` (C-10, FC-3 still open).
- BR-RM-05, BR-RM-53 and BR-RM-56 are still `draft` in `docs/traceability/registry.json`.
- `notification.contract.OutcomeEvent` still has `correctsEventId` (PR #119, merged 2026-12-17), so the condition of Q10-AR-5 option A holds.
- B's `application.contract` interfaces are on `main` (PR #123), and D's `AssignmentOverlapProbeAdapter` is too (PR #131). B's implementations of `AllocationQueue` and `AllocationClaim` are not.

## D's own answers

| Item | Answer | Effect |
| --- | --- | --- |
| Q9-D-1 | "A", D, 2026-12-21 | D agrees to the text of `FinanceReadinessChangeFeed` v1 on `main`: cursor, `eventId`, student, `financeRevision`, `recordedAt`, `correctsEventId`, no amounts, limit 1 to 100, `highestPosition` is the last position returned. It matches [DEC5] C-6 |

## D's defaults, pending the addressee

| Item | Addressee | Default (the sheet's recommendation) | Pending effect |
| --- | --- | --- | --- |
| Q9-BA-1 | BA | A: the BA confirms BR-RM-05, BR-RM-53 and BR-RM-56, and the owner of housing and room updates their registry status | 001-06 and 001-07 stay `blocked` until the BA's confirmation is recorded |
| Q9-LD-1 | Lead | A: the lead adds `finance/` to the master after `student/` before S4 merges; until then D may test S4 by applying the finance prefix in its integration tests (B) | S4 cannot merge |
| Q9-LD-2 | Lead | A: every D command that calls the guard takes `student` first through `StudentEligibility.readLocked`; no new port | Planned this way in the S4 tasks |
| Q9-LD-3 | Lead | A: the lead names the owner of `EffectiveHousingFactsPort`. D does not take it on without a decision | Unowned |
| Q9-C-1 | C | A: C accepts `StudentEligibility.readLocked` before the per-student key as meeting the guard's parent-lock rule | — |
| Q9-C-2 | C | A: C gives the PR number and date of C-10 | S5 stays blocked |
| Q9-C-3 | C | A: map keys by `stayId` for revisions and by `studentId` for coverage; C's status values, which D maps; no REVERSED segments; `heldPlace` is the ALLOCATED interval, never billed. C fixes its handler and `external-handoff.md` | D writes no C-09 adapter before C answers |
| Q10-AR-1 | Architect | A: GO for S3 once Q10-AR-2 to 7 are answered; the drafts move to `db/changelog/accommodation/` in the S3 implementation PR | G6 for S3 is **not** passed. `design-gate.md` keeps S3 at SUBMITTED |
| Q10-AR-2 | Architect | A: one CHECK per status column (DM-12) | As drafted in PR #121 |
| Q10-AR-3 | Architect | A: `linked_event_id` FK `DEFERRABLE INITIALLY DEFERRED` (DM-13) | As drafted |
| Q10-AR-4 | Architect | A: no `created_*` columns on the append-only tables (DM-14) | As drafted |
| Q10-AR-5 | Architect | A: keep `assignment_outcome.corrects_event_id`, since A keeps `correctsEventId` (DM-15) | As drafted |
| Q10-AR-6 | Architect | A: no seed row for `assignment_outcome_sequence`; use an upsert; the S1 gate stays unchanged (DM-16) | As drafted |
| Q10-AR-7 | Architect | A: no backfilled `residency_event` for legacy rows (DM-17) | As drafted |
| Q10-A-1 | A | A: keep `correctsEventId`; the 2.08 feed has four kinds; D maps them in its adapter | — |
| Q11-FE-0 | Frontend lead | A: freeze T-1 and T-2 as S3 v1 with the answers to Q11-FE-1 to 3 | **Not frozen.** `http-api.md` section 6 records the default, not a freeze |
| Q11-FE-1 | Frontend lead | A: T-1 shows labels only (`accountId`, `studentId`, `fullName`) through `StudentLabels` | As proposed |
| Q11-FE-2 | Frontend lead | A: `409 ROOM_NOT_ALLOCATABLE` for a room that cannot be allocated | As proposed |
| Q11-FE-3 | Frontend lead | A: paged with the common page, no `sort`, plus `firstQualifyingApplicationId` over the whole queue | As proposed |
| Q11-A-1 | A | A: `AuditContext` of S1 is domain `RESIDENCY`, actor role `STUDENT`, effective time = recording time, `corrects_event_id` null | T041 stays open |
| Q11-A-2 | A (owner of identity and student) | A: keep the S1 change to `ContractConformanceIT` and `StudentContractConformanceIT` | T049 stays open |
| Q11-LD-1 | Lead | A: D's Sprint 2 covers S1 and S3; S4 to S7 move to Sprint 3 in a record | D plans S3 next. S4 to S7 are not dropped from the spec; they stay as blocked slices |
| Q11-LD-2 | Lead | A: PR order: #146 (spec revision 12 and S3 shapes); #121 (G6) after Q10-AR-1; the S3 tasks and analysis for G5; the S3 implementation once B's implementations are on `main` | Followed by D |

## What replaces a default

When an addressee answers, a new numbered record copies the answer verbatim. If it differs from the default, D changes the affected artifacts in a new PR, and this record stays unchanged as history.

[DEC5]: 05-approval-record-s2-f14.md
[DEC6]: 15-approval-record-s2-f14.md
