# S2-F13 as a producer for 2.08 (N-01, N-05, N-08)

**Revision:** r1, 2026-12-09, updated the same day for F13-BA-07 to 15 (`INTAKE_CANCELLED`, `INTAKE_RANKED`) · **Owner:** B, S2-F13 (WBS 2.04) · **Consumer:** A, S2-F17 (WBS 2.08)
**Status:** PUBLISHED by B. It answers 2.08's X-5 list for the `APPLICATION` domain ([DEC17] X-5, due 2026-12-07) and 2.08's OPEN-11. A still has to accept it. Nothing here is implemented.

The interfaces are A's, declared in `notification.contract` (`specs/017-s2-notifications-reports/contracts/producer-contracts.md` §2, branch `feat/s2-f17-wave1`, PR #60). This file only says what 2.04 puts in them.

## 1 Scope rule for `APPLICATION` entries (2.08 OPEN-11)

**Rule: all.** Every Active Accommodation Staff member sees every 2.04 audit entry and every 2.04 failure-queue entry, whatever their building assignment.

- **Basis:** F13-BA-01 "A" ([../approval-record.md](../approval-record.md)): before allocation, every Active Accommodation Staff member handles every application, appeal and intake, regardless of building. Building scope starts at allocation, which is 2.05's `RESIDENCY` domain.
- The rule holds after allocation too. A 2.04 entry about an application that was later allocated stays visible to all; the allocation itself is a 2.05 entry under D's scope.
- `AccommodationAuditScope` as 2.04 implements it:

| Method | Answer |
| --- | --- |
| `domain()` | `APPLICATION` |
| `inScope(staffAccountId, auditEventIds)` | Every id in `auditEventIds` that is an `audit_event` row with `domain = APPLICATION`. Other ids are left out. It does not check the caller's role; 2.08 does that before the search |
| `recordInScope(staffAccountId, recordType, recordRef)` | `true` for `recordType` `APPLICATION`, `APPEAL` or `INTAKE` when the record exists; otherwise `false` |

- If the BA later scopes intakes by building (OPEN-13), this rule changes in a new revision, and A is told before the code changes.

## 2 Audit event types (N-08)

Every row is written with `AuditRecorder` in the command's transaction, with `domain = APPLICATION`. `actor_role` is the role the actor used. A refused or rolled-back command writes no row.

| Event type | Written when | Target (`recordType`) | `actor_role` | Outcome kind it documents (P-08) | `effective_at` | `corrects_event_id` | ACs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `APPLICATION_SUBMITTED` | A student submits | `APPLICATION` | `STUDENT` | — | null | null | 002-01 |
| `APPLICATION_EDITED` | A student edits; an Approved application returns to UnderReview | `APPLICATION` | `STUDENT` | — | null | null | 004-01, 004-02 |
| `APPLICATION_WITHDRAWN` | A student withdraws | `APPLICATION` | `STUDENT` | — | null | null | 004-04 |
| `APPLICATION_RETURNED_TO_REVIEW` | A profile-file change sends an Approved application back to review | `APPLICATION` | `SYSTEM` | — | null | null | 005-04 (waits for OPEN-02) |
| `APPLICATION_APPROVED` | Staff approves | `APPLICATION` | `ACCOMMODATION_STAFF` | `APPLICATION_APPROVED` | null | null | 005-01 |
| `APPLICATION_REJECTED` | Staff rejects, or the review deadline passes with no review (reason "Quá hạn xét duyệt") | `APPLICATION` | `ACCOMMODATION_STAFF`, or `SYSTEM` for the automatic rejection | `APPLICATION_REJECTED` | null; for the automatic rejection, the review deadline | null | 005-01, 005-08 |
| `APPEAL_FILED` | A student files an appeal | `APPEAL` | `STUDENT` | — | null | null | 008-01 |
| `APPEAL_UPHELD` | Staff upholds an appeal | `APPEAL` | `ACCOMMODATION_STAFF` | `APPEAL_DECIDED` | null | the `APPLICATION_REJECTED` entry it overturns | 008-04, 008-05, 008-06 |
| `APPEAL_DISMISSED` | Staff dismisses an appeal | `APPEAL` | `ACCOMMODATION_STAFF` | `APPEAL_DECIDED` | null | null | 008-04 |
| `APPLICATION_CLAIMED` | 2.05 claims the application inside its allocating transaction | `APPLICATION` | the 2.05 actor's role | — (2.05's `ROOM_ALLOCATED` documents the allocation) | null | null | 007-01 (waits for OPEN-04) |
| `INTAKE_CREATED`, `INTAKE_UPDATED`, `INTAKE_PUBLISHED` | Staff creates, changes or publishes an application window | `INTAKE` | `ACCOMMODATION_STAFF` | — | null | null | 001-01, 001-02, 001-05, 001-06 |
| `INTAKE_CANCELLED` | Staff cancels a published window before it opens | `INTAKE` | `ACCOMMODATION_STAFF` | — | null | null | 001-07 |
| `INTAKE_RANKED` | The first ranking of a window runs | `INTAKE` | `SYSTEM` or `ACCOMMODATION_STAFF` (the last review that completes it) | — | null | null | 006-02 |

**Gap rule for 2.08 (P-08):** for each 2.04 outcome in the feed, the history of the same record must hold one entry of the matching type: `APPLICATION_APPROVED` → `APPLICATION_APPROVED`; `APPLICATION_REJECTED` → `APPLICATION_REJECTED`; `APPEAL_DECIDED` → `APPEAL_UPHELD` or `APPEAL_DISMISSED`. Other event types have no outcome and never make a gap.

**Notes:**

- The intake rows follow the BA's answers F13-BA-07 to 15 (2026-12-09). They are final once the PO accepts the revision 4 ACs (spec Q9).
- Event types are new rows in the audit table, not a schema change. `domain`, `actor_role`, `effective_at` and `corrects_event_id` come from 2.08's audit columns (G6 P1) through `AuditEntry`.

## 3 Outcome feed (N-01)

| Outcome kind | Written in | `recordType` / `recordRef` | `correctsEventId` |
| --- | --- | --- | --- |
| `APPLICATION_APPROVED` | the review transaction | `APPLICATION` / application reference | empty |
| `APPLICATION_REJECTED` | the review transaction, or the automatic-rejection job | `APPLICATION` / application reference | empty |
| `APPEAL_DECIDED` | the appeal-decision transaction | `APPEAL` / application reference | empty |

`recordRef` is the application id, or the appeal id for `APPEAL_DECIDED`: the same value as `target_id` of the audit entry that documents the outcome, so that the gap rule of §2 finds it. This settles G-2 and G-3 of 2.08's [audit-event-catalog.md](../../017-s2-notifications-reports/contracts/audit-event-catalog.md) §5; the words "application reference" in the table above mean this id, not the `APP-yyyy-nnnnnn` reference. **A confirms this reading (pending).**

Positions are gapless and taken last in the command's transaction (A's §2 rules). The feed needs the review and appeal tables, so it is built in slice S6 after OPEN-13.

## 4 Agreement

| Revision | Who | Answer | Date | Evidence |
| --- | --- | --- | --- | --- |
| r1 | B | Published | 2026-12-09 | this file |
| r1 | A (2.08) | Accepted | 2026-12-22 | [approval-record.md](../approval-record.md), S6-H2 |
| r1, reading of `recordRef` (§3) | A (2.08) | — | — | Awaiting confirmation |
