# Approval record S1-F04 source lock, 2026-11-21

**Type:** Record of a decision relayed by the user in chat on 2026-11-21. It is the review reference for rewriting `docs/traceability/source-lock.json` after the S1-F04 specification, decisions and approvals. The AI agent asked for the reference; it did not choose to approve.

**Review reference used in the lock:** `09-approval-record-s1-f04-source-lock`.

## Decision (verbatim)

The agent proposed two options: give a review reference, or "dùng tin nhắn này làm bản duyệt" (use this message as the approval). The user answered:

> dùng tin nhắn này làm bản duyệt, tự mở pr, tôi đã cài gh rồi,

No approver name or role was given; the answer is recorded as the user's, acting as the project owner's relay, as for the earlier approval records.

## What the lock now covers

The previous lock (review `211126`) did not cover these five sources, which the S1-F04 entries of the registry cite:

| Source | Change since the previous lock | Where it was decided |
| --- | --- | --- |
| `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md` | Back in the lock set: S1-F04 ACs cite it again (CHARTER §6.3.3) | It left the set in commit `0ce5b1d` only because no remaining entry cited it |
| `backend/docs/design/erd-v1.md` | Revision 3.1: §8 "Blocks Inactive" follows BR-RM-06; overstay confirmed | DEC S4-7, S4-9 (`06-approval-record-s1-f04.md`) |
| `backend/docs/reviews/sprint1/01-ba-decisions.md` | §2.9 to §2.11 (rounds 11 to 13) | `06-`, `07-`, `08-approval-record-s1-f04*.md` |
| `backend/docs/reviews/sprint1/06-approval-record-s1-f04.md` | New: verbatim S1-F04 spec approval | User relay, 2026-11-21 |
| `backend/docs/reviews/sprint1/08-approval-record-s1-f04-analyze.md` | New: verbatim analysis follow-up approval | User relay, 2026-11-21 |

Every other locked source is unchanged.
