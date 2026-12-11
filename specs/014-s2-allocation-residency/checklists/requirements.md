# Specification Quality Checklist: S2-F14 Room allocation and residency lifecycle (backend)

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-12-02 · **Revalidated**: 2026-12-05 for spec revision 8
**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] No implementation details (languages, frameworks, APIs)
- [x] Focused on user value and business needs
- [x] Written for non-technical stakeholders
- [x] All mandatory sections completed

## Requirement Completeness

- [x] No [NEEDS CLARIFICATION] markers remain
- [x] Requirements are testable and unambiguous
- [x] Success criteria are measurable
- [x] Success criteria are technology-agnostic (no implementation details)
- [x] All acceptance scenarios are defined
- [x] Edge cases are identified
- [x] Scope is clearly bounded
- [x] Dependencies and assumptions identified

## Feature Readiness

- [x] All functional requirements have clear acceptance criteria
- [x] User scenarios cover primary flows
- [x] Feature meets measurable outcomes defined in Success Criteria
- [x] No implementation details leak into specification

## Notes

- **Revision 9 (2026-12-06).** Applies [DEC5], `backend/docs/reviews/sprint2/05-approval-record-s2-f14.md`: the consolidated sheet, relayed on 2026-12-06 with no name.
  - The PO accepts six ACs one by one, so 004-01, 004-02, 004-03, 008-01, 008-02 and 009-03 are `ready` with an `approval_ref` to that record (PO-1 (1)). The other ten revision-8 drafts are reviewed with their slices (PO-1 (2)).
  - The architect passes G2 on the design and G6 on `cancellation_request` (AR-1). This closes DR-07 and DR-01, so 19 ACs lose their only blocker and become `draft`. 002-08 also becomes `draft` because the stay identity is decided (C-2).
  - New ACs: 006-08, staff resolve a clearance review item (G-1; `blocked` by OPEN-03 and the new OPEN-24), and 008-04, the student sees a reversed transfer as reversed (G-4; `draft`).
  - Counts: 58 ACs, 6 `ready`, 31 `draft`, 21 `blocked`. OPEN-05 resolved; OPEN-15 decided; OPEN-01, 03, 11, 13 and 23 updated; OPEN-24 added.
  - Design review r8 adds DM-11 (constraints must allow `REVERSED`; the data model is fixed) and DR-40 (HTTP v1.1 at S6).
- **Revision 8 (2026-12-05, plan time).** No AC wording or status changes. Contracts C-17 (room labels) and C-18 (occupancy counts) are added. DR-39 (eligibility race) joins the design findings of 001-05 and 001-12. G5 is in progress: plan, research, data model, contracts and quickstart are drafted. The proposed gate entry is in `design-gate.md`.
- **Revision 7 (2026-12-05).** Applies [DEC4], `backend/docs/reviews/sprint2/03-approval-record-s2-f14.md`: L-13 and C-6 answered by "PO (lead)", and the PO's sign-off of the round-1 and round-2 records (role and date, no name).
  - OPEN-14 resolved: shared-module changes are made by the feature that needs them under lead review. D writes `RoomCapacityLock`, switches occupancy and adds the scheduler.
  - OPEN-17 resolved: C opens a cursor feed to D, which a scheduled D job reads. 006-04 and 006-07 gain the deduplication outcome and wait only for OPEN-03.
  - 001-09 changes from `blocked` to `draft`, since OPEN-14 was its only blocker. Counts: 56 ACs, 16 `draft`, 40 `blocked`. No AC is `ready`; the sign-off of decision records accepts no AC.
  - Design review r6 (section 4d) and the data model (`finance_feed_checkpoint`, DM-8) follow.
- **Revision 6 (2026-12-05).** Applies the round-2 answers and L-1, relayed on 2026-12-05 and recorded verbatim in `backend/docs/reviews/sprint2/02-approval-record-s2-f14.md` (no approver name, role or date written).
  - Renumbered from S2-F05 in `specs/012-allocation-residency/` to S2-F14 in `specs/014-s2-allocation-residency/` (L-1). Every US and AC keeps its suffix; no S2-F05 ID was registered.
  - 56 ACs under 9 user stories: 15 `draft`, 41 `blocked`. Every AC has one parent US and every US has at least one AC.
  - New ACs: 007-05 to 007-07 (reversal of a cancellation, transfer or continuation, BA-10) and 009-06 (scope check for 2.08's audit review, L-9). All are `blocked`.
  - Reworded: 001-02 (system-determined skip reasons, BA-12), 003-01 (revised end only shortens, BA-11), 006-03 (automatic finalization, BA-8), 006-05 (field list, BA-9), 007-04 (latest event only, DR-38). Each stays `blocked` by an earlier item.
  - Resolved open items: OPEN-16, OPEN-18 to OPEN-22. Partly answered: OPEN-14 (2.08 owner confirmed; housing, occupancy and platform owners asked as L-13). Still open: OPEN-17 (C-6). New: OPEN-23 (2.08's contracts with D).
  - Design review r5 records each round-2 disposition against its counterexample and adds DR-38. The data-model draft settles DM-1, DM-2, DM-6, DM-9 and adds DM-10.
- **Revision 5 (2026-12-05).** Round-2 clarification; no AC ID or wording changes.
  - New open items OPEN-16 to OPEN-22 from design findings DR-29 to DR-37 (design review r4). Questions with options, evidence, consequences, tests and owners are in `lead-handoff.md`.
  - Affected ACs stay blocked until their owner answers: 001-02 (OPEN-19), 003-01 (OPEN-20), 006-03 (OPEN-16), 006-04 and 006-07 (OPEN-17), 006-05 (OPEN-18). 009-04 changes from `draft` to `blocked` by OPEN-14, because its consumers have no owner to agree the feed's shape. Counts: 52 ACs, 15 `draft`, 37 `blocked`.
  - Design review r4 re-tests DR-01 to DR-28 and DM-1 to DM-9 against a counterexample each; rejected candidates keep their reason. The data-model draft applies DR-30 (one outcome per approval, with the request reference).
  - Proposals to files owned by others (constitution, checker, catalog, master changelog, B's contract, A's contracts, C's handoff, ERD v1, registry, source lock) are listed in `lead-handoff.md` section 4; none was edited.
- **Revision 4 (2026-12-05).** Traceability pass against the derivation rules; no AC ID, status or count changes (52 ACs: 16 `draft`, 36 `blocked`).
  - Applicable BRs that revision 3 missed are now linked: 001-06 (BR-RM-53, BR-RT-22), 001-07 (BR-RT-11), 002-04 (BR-RM-09, BR-RT-22), 003-02 (BR-RT-11, BR-RT-22), 005-03 (BR-RM-09; basis changes from `DECISION` to `BR`), 008-01 (BR-RM-15). All are registered; BR-RM-53 is `draft`, like BR-RM-05 and BR-RM-56.
  - Wording follows the linked BRs: 001-06 adds that a scheduled reassignment to an Active type does not restore eligibility early (BR-RM-53); 008-01 keeps history readable after the room becomes Inactive (BR-RM-15); 009-04 adds that a failed notice or an unread feed never blocks a 2.05 command (BR-S2-NOT-01).
  - BR-S2-NOT-01 is cited by locator in 009-04 only. It is not registered and `trace.py` rejects `BR-S2-` IDs until OPEN-12 is delivered. The other Sprint 2 BR IDs were checked and state no 2.05 behavior (spec, Source status).
  - Every AC whose basis is not `BR` (28 `DECISION`, 1 `WBS`) has a **Basis note** naming the decision and why no BR applies, as `TRACEABILITY_CONTRACT.md` requires. 005-03 also has one for its clauses that rest on decisions. The registry delta carries the 30 notes as `notes`.
  - Checks: all citations resolve (0 problems); the regenerated delta differs from revision 3 only in the seven changed ACs and the 30 notes. Dry run with the delta merged and ID patterns widened: non-strict `validate` passes; strict reports only the decision record awaiting a human lock. The real registry still passes `validate --strict` and `check-lock`.
- **Revision 3 (2026-12-05).** Applies the answers relayed on 2026-12-05 and recorded in `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md` (no approver name, role or date written).
  - 52 ACs under 9 user stories: 16 `draft`, 36 `blocked`. Every AC has one parent US and every US has at least one AC.
  - New ACs: 001-12 (Inactive account, BA-5), 002-07 and 002-08 (continuation check-in that keeps one stay, BA-2), 006-07 (review item after a final clearance, BA-4), 007-04 (reversal of a mistaken event, BA-3).
  - Rewritten: 001-04 (cutoff checked after the locks), 001-09 (reservation interval), 001-11 (CheckedIn horizon, BA-1), 002-06 (scoped work list), 003-05 (global lock order, L-2), 007-02 (revision handoff), 007-03 (overstay effect, BA-6), 009-04 (cursor-based feed, L-8).
  - Consistency fix: 004-04, 005-02 and 007-01 change from `draft` to `blocked` by DR-07, because every capacity-affecting write takes the room lock (constitution §V) and housing publishes no lock contract yet. 009-04 changes from `blocked` to `draft` (L-8 decided the mechanism).
  - Resolved open items: OPEN-06, 07, 08 (mechanism), 09, 10. Decided but not delivered: OPEN-04, OPEN-12. New: OPEN-14 (owners), OPEN-15 (billing consistency).
  - Citation check: every `[KEY] locator` resolves to its file and occurs verbatim; the registry delta is generated from the spec, and the generator reproduces the revision 2 delta with zero differences.
  - Dry run on the rebased branch with widened ID patterns: non-strict `validate` passes; strict reports only the new decision record awaiting a human lock.
- **Revision 2.**
  - 47 ACs under 9 user stories: 18 `draft`, 29 `blocked`. Every AC has one parent US and every US has at least one AC.
  - New ACs: 001-11 (CheckedIn horizon), 008-03 (current-room provider), 009-05 (Sprint 1 Inactive guard regression).
  - The 44 IDs of revision 1 keep their subjects.
- **Citation checks.** Every US and AC cites a repository path (through the source-key table) and a literal locator. A generator check confirmed that each locator occurs verbatim in its file, including the citations outside the AC blocks.
- **Technical wording.** Some ACs name a transaction, a lock, a concurrent PostgreSQL test, CSRF, 401 or 403. Constitution §III, §V and §VII require these obligations, and the assignment is backend only. Named contracts appear only in the integration section, as proposals owned by other teams.
- **Open questions.** No inline [NEEDS CLARIFICATION] markers. Under constitution §I, gaps are recorded as OPEN-01 to OPEN-24 with owners and status. Design conflicts are DR-01 to DR-40 and DM-1 to DM-11 in `design-review.md` and `data-model.md`.
- **Approval.** Six ACs are `ready` by the PO's per-AC acceptance in [DEC5] PO-1 (1), relayed on 2026-12-06 with no name. BA approval of the process (BSP v0.2) and the relayed answers to questions are recorded separately and make no AC `ready`.
- **Registry.** `registry-delta.json` is a proposal and is not applied. Applying it needs the lead's ID-pattern change in `trace.py` (OPEN-12, decided by L-3) and a human lock of the new decision records. The Sprint 2 business sources are already locked (PR #43).
