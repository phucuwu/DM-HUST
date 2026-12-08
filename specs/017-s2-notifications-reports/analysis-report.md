# S2-F17 analysis report, wave 1 (gate G5)

**Command:** `/speckit-analyze`, run 2026-12-07 by an AI agent for A, on branch `docs/s2-f17-spec` at `f6660aa`. **Inputs:** [spec.md](spec.md) revision 4, [plan.md](plan.md), [tasks.md](tasks.md), constitution 2.4.0, records 11 to 13 in `backend/docs/reviews/sprint2/`.

**Scope:** wave 1 (US-001, 002, 006, 007, 008, 010). The analysis was read-only. A asked in the same message to implement wave 1, and the fixes below were applied to `tasks.md` before any code.

**This report is evidence for G5, not an approval.**

## 1 Findings

| ID | Category | Severity | Location | Finding | Resolution |
| --- | --- | --- | --- | --- | --- |
| H1 | Conflict with a gate verdict | HIGH | T014; data model §1.2; record 13 AR-3 | G6 N1 passed the data model, which gives `notice.kind` a CHECK on the agreed list. T014 dropped that CHECK | **Fixed.** T014 writes the CHECK with B's and D's kinds; later kinds come as a drop-and-add pair of changesets |
| M1 | Untestable step | MEDIUM | T020 (d); AC 002-04 | Deactivation revokes every session, so an Inactive caller with a valid session cannot exist | **Fixed.** The test deactivates and expects 401; the handler keeps its Active check |
| M2 | Concurrent change | MEDIUM | T036 | Branch `feat/s2-f12-credentials` changes `AuditEntry` and `AuditEventEntity` too | **Fixed.** T036 says to build on whichever merges first and rebase |
| L1 | Unmeasured outcome | LOW | SC-003 | No task measures the one-minute notice target | Accepted: the 30-second poll is a configured delay (T018) |
| L2 | Possible duplicate | LOW | T005 | `FINANCE_AUDIT_READ` may be added twice if the lead's catalog branch merges later | Accepted: T005 already says to rebase onto it |
| L3 | Gate evidence | LOW | Spec G5 row | The analysis existed only in chat | **Fixed:** this file |

## 2 Coverage of wave 1

| Requirement | Tasks | Note |
| --- | --- | --- |
| FR-001, FR-002 (US-001) | T011–T019, T024 | Finance part waits for C |
| FR-003 (US-002) | T020–T023 | — |
| FR-007 (US-006) | T025–T029 | Waits for C |
| FR-008 (US-007) | T030–T034 | Waits for C, except T030 and T032 |
| FR-009 (US-008) | T035–T043 | 008-04 blocked (OPEN-11); 008-06 waits for the X-5 lists |
| FR-011 (US-010) | T044 | Wave 2 endpoints join later |

FR-004, 005, 006 and 010 belong to wave 2. No task is unmapped.

## 3 Metrics

| Metric | Value |
| --- | --- |
| Wave 1 functional requirements with at least one task | 7 of 7 |
| Tasks | 49 |
| Ambiguities, duplications | 0, 0 |
| CRITICAL / HIGH / MEDIUM / LOW | 0 / 1 / 2 / 3; HIGH and MEDIUM fixed |
