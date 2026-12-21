# Accommodation applications: business guide

Feature S2-F13 (WBS 2.04). Requirements and acceptance criteria: [spec.md](../../../specs/013-s2-applications/spec.md). Technical guide: [applications.technical.md](applications.technical.md).

## Actors

| Actor | Does |
| --- | --- |
| Accommodation Staff | Drafts, publishes and cancels intakes; reviews applications; decides appeals |
| Student (STUDYING, active account) | Applies to an open intake; reads, edits or withdraws their own application; appeals a rejection |
| DMS (system) | Rejects what is left unreviewed at the review deadline |
| 2.05 allocation | Reads the ranked queue and claims a candidate (slice S5, not yet delivered) |

## Intakes

- A draft needs only a name. Publishing needs every date, and they must be in order: opens, closes, review deadline, allocation closes. A missing review deadline becomes 00:00 Vietnam time of the eighth day after closing.
- A published intake never changes. It can be cancelled only before it opens.
- A new intake may open only after the previous one's allocation has closed.

## Applications

- One active application per student per intake, while the window is open. The requested stay lies inside the intake's stay and must not overlap a stay the student already holds.
- The student may edit or withdraw while the window is open and the application is not allocated. Editing an approved application returns it to review.
- Every change raises the application's revision. A command sent with an older revision is refused, so nobody acts on content they did not see.

## Review

- Staff approve or reject SUBMITTED and UNDER_REVIEW applications until the review deadline.
- Approval requires the student to be STUDYING at that moment. It records one point each for a claimed disability and a claimed financial hardship (score 0 to 2).
- A rejection needs a reason. At the review deadline, DMS rejects what is left with the reason "Quá hạn xét duyệt" and no reviewer.

## Appeals

- A student may appeal a rejection once, until 00:00 Vietnam time eight days after it. Staff decide the appeal once, and the decision is final.
- Upholding approves the application (the student must be STUDYING) and keeps the original rejection in the record. Dismissing needs a note.

## Outcomes for others

Approvals, rejections and appeal decisions are written to the audit log. 2.08 turns them into notifications ([notification-producer.md](../../../specs/013-s2-applications/contracts/notification-producer.md)).
