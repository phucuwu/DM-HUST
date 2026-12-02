# Specification Quality Checklist: S2-F05 Room allocation and residency lifecycle (backend)

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-12-02 · **Revalidated**: 2026-12-02 for spec revision 2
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

- **Revision 2.**
  - 47 ACs under 9 user stories: 18 `draft`, 29 `blocked`. Every AC has one parent US and every US has at least one AC.
  - New ACs: 001-11 (CheckedIn horizon), 008-03 (current-room provider), 009-05 (Sprint 1 Inactive guard regression).
  - The 44 IDs of revision 1 keep their subjects.
- **Citation checks.** Every US and AC cites a repository path (through the source-key table) and a literal locator. A generator check confirmed that each locator occurs verbatim in its file, including the citations outside the AC blocks.
- **Technical wording.** Some ACs name a transaction, a lock, a concurrent PostgreSQL test, CSRF, 401 or 403. Constitution §III, §V and §VII require these obligations, and the assignment is backend only. Named contracts appear only in the integration section, as proposals owned by other teams.
- **Open questions.** No inline [NEEDS CLARIFICATION] markers. Under constitution §I, gaps are recorded as OPEN-01 to OPEN-13 with owners. Design conflicts are DR-01 to DR-18 in `design-review.md`.
- **Approval.** No AC is `ready`. BA approval of the process (BSP v0.2) is recorded separately from approval of this specification, which does not exist yet.
- **Registry.** `registry-delta.json` is a proposal and is not applied. Applying it needs the lead's ID-pattern change in `trace.py` (OPEN-12) and a human source lock (Q9).
  - A dry run with the ID patterns widened in memory passed `validate --strict` on the merged registry.
  - The lock check fails, as expected, because the source set changed.
