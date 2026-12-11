# Approval record: S2-F14 L-13, C-6 and the PO's sign-off of records 01 and 02, 2026-12-05

**Type:** Verbatim copy of the user's relay of 2026-12-05 (section "Relayed message"). It does two things:

- it answers the two questions put to the lead in `specs/014-s2-allocation-residency/lead-handoff.md` revision 2 (commit `5b7b187`), section 2;
- it reports that the PO approved and signed the round-1 and round-2 records.

The two questions are copied below exactly as they stood in that revision. The chat message sent to the lead is not in the repository.

**Approver as stated:**

- L-13 and C-6: "PO (lead)", 2026-12-05.
- Records [01](01-approval-record-s2-f05.md) and [02](02-approval-record-s2-f14.md): the PO, signed on 05-12-2026.

No name is given. The signed copy is not in the repository.

**Scope of effect:** these answers settle questions and confirm two records. They approve no acceptance criterion. Records 01 and 02 each state that they approve none, and they stay unchanged. Under constitution §IX an AC becomes `ready` only with a recorded decision on the specification itself: the PO's per-AC acceptance (PO-1 in record 01) of spec revision 7.

## Relayed message

> L-13 => Phương án A; C-6 => Phương án A - PO (lead), 2026-12-05, các biên bản đã gửi PO, PO duyệt, ký tên vào 05-12-2026

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| L-13 | "Phương án A" | A change needed in a shared module is made by the feature that needs it, and the lead reviews it. D adds `RoomCapacityLock` and room facts over an interval in housing, and switches occupancy from `occupancy_demo` to D's feed and reads. The first of B or D to need the shared per-student key adds it in `platform/`. The scheduler comes with its first consumer, which under C-6 is D. D's scope grows accordingly. | D: estimate and design of the added work; lead review of each shared-module change; architect at G6 for `RoomCapacityLock` |
| C-6 | "Phương án A" | C opens a cursor feed of readiness-affecting events to D, either its `FinancialOutcomeFeed` or a dedicated feed. A scheduled D job reads it after commit, ignores events it has already handled (by C's event id), and asks for readiness again under D's locks. | C agrees and delivers the feed to D in its handoff; D adds the job and the scheduler |
| Records 01 and 02 | "các biên bản đã gửi PO, PO duyệt, ký tên vào 05-12-2026" | The answers recorded in `01-approval-record-s2-f05.md` and `02-approval-record-s2-f14.md` are approved by the PO, signed on 2026-12-05. Both records stay unchanged. | An authorized human reviews and locks records 01, 02 and 03 |

## Questions as asked (copy of `lead-handoff.md` revision 2, section 2)

### C-6 · OPEN (no answer in [DEC3]) · P1 · C + D + lead (platform owner for a scheduler) · blocks 006-04, 006-07 · DR-31

**Question.** How does a finance change reach D so that clearance is checked again? C's handoff offers D only a query. A synchronous callback from C would take D's per-student key after C's finance student guard, which the lock order forbids. The backend has no scheduler.

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** C also offers its cursor feed to D: readiness-affecting events, or a dedicated feed. A scheduled job in D polls after commit, deduplicates on C's event id, and checks readiness again under D's locks. | C `FinancialOutcomeFeed v1` (cursor, at-least-once, consumer dedup); [DEC2] L-8 uses the same pattern; `clearance_review_item.finance_event_id` is unique | Durable, and the lock order is kept. Needs a platform scheduler, which 2.08's feed consumer also needs. The recheck lags by one poll interval. | Payment after a pending clearance → FINAL after one poll. A change after FINAL → one review item. Duplicate delivery → one item. C unavailable → stays PENDING. |
| B. No signal. D checks again when a clearance or the pending list is read, and a periodic sweep covers the rest. | `FinancialReadinessQuery v1` alone | No change for C. The sweep of FINAL clearances (BA-4) grows over five years of retention. It still needs a scheduler, or review items appear only when someone looks. | As A, plus: no read and no sweep → no change; sweep cost on a large fixture |
| C. An in-process after-commit event from C, handled by D in a new transaction | Spring `AFTER_COMMIT` listener; the event type lives in `finance.contract` | No scheduler is needed, but the event is not durable: a crash after C's commit loses it, so B's sweep is still needed as a fallback. | Crash between C's commit and D's handler; duplicate event |

### L-13 · OPEN · P1 · lead · blocks every capacity-affecting AC (DR-07), 001-09, 002-07, 003-02, 003-05 and the occupancy part of 009-04 · OPEN-14

**Question.** [DEC3] L-1 assigns the Sprint 2 features but names no owner for three changes outside them, which round-1 L-1 listed: housing's `RoomCapacityLock` and room facts over an interval (C-06; C also needs housing ports), the switch of occupancy from `occupancy_demo` to D's feed and reads (R-14), and the platform pieces (the shared per-student key C-14 and a scheduler, R-15). Who makes them?

| Option | Source evidence | Consequences | Suggested tests |
| --- | --- | --- | --- |
| **A (proposed).** The feature that needs a change makes it in the shared module, and the lead reviews it. D adds `RoomCapacityLock` in housing and switches occupancy. The first of B or D to need the per-student key adds it in `platform/`. The scheduler comes with its first consumer (D for C-6, or A for 2.08). | [DEC3] L-1 lists feature owners only; in Sprint 1, housing and occupancy were built inside features (`specs/004-housing/`, `specs/005-occupancy-read-access/`) | No new owner; each change rides on a planned feature. D's scope grows by the housing lock and the occupancy switch, which needs the lead's agreement and an estimate. | Housing lock: a Housing Manager closes a room during an allocation (DR-07). Occupancy: the report equals an independent residency tally (SC-005). |
| B. The lead names one owner per module: housing, occupancy, platform. | Round-1 L-1 as asked | Clear ownership; one more person's plan to coordinate. | As A |
