# Specification Quality Checklist: S2-F05 Room allocation and residency lifecycle (backend)

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-12-02 · **Revalidated**: 2026-12-05 for spec revision 3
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
- **Open questions.** No inline [NEEDS CLARIFICATION] markers. Under constitution §I, gaps are recorded as OPEN-01 to OPEN-15 with owners and status. Design conflicts are DR-01 to DR-28 in `design-review.md`.
- **Approval.** No AC is `ready`. BA approval of the process (BSP v0.2) and the relayed answers of 2026-12-05 are recorded separately from approval of this specification, which does not exist yet (PO-1: per-AC review of revision 3).
- **Registry.** `registry-delta.json` is a proposal and is not applied. Applying it needs the lead's ID-pattern change in `trace.py` (OPEN-12, decided by L-3) and a human lock of the new decision record. The Sprint 2 business sources are already locked (PR #43).
