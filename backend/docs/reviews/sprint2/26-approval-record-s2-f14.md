# Decision record: S2-F14 consolidated question sheet of 2026-12-27 on D's defaults, 2026-12-28

**Type:** instruction of member D (WBS 2.05), who is the user of this repository's agent, about the sheet `S2-F14_tong-hop_cau-hoi_theo-vai-tro_2026-12-27.docx`, kept outside the repository. It answers no question addressed to anybody else.

On 2026-12-28 the user wrote: "file câu hỏi làm theo suggest của m luôn nhé" ("for the question file, just follow your suggestions").

**Approver as stated:** D only. Every answer line of the sheet is blank. The message is D's instruction to work on the sheet's recommendations. It is **not** an answer from the PO, BA, lead, architect, frontend lead, A, B or C, and this record never counts it as one (constitution §IX).

**Scope of effect:**

- No gate (G4, G5, G6, DTO freeze) is passed by this record. No AC changes status or gets an `approval_ref`.
- D keeps the defaults already recorded in [DEC10], [DEC12], [DEC13] and [DEC14]. Their text there still holds, except for Q11-LD-1 below.
- No code changes with this record: what D can do on the defaults is on `main` or in the open pull requests #175, #191 and #202.

## D's defaults not recorded before, pending the addressee

| Item | Addressee | Default (the sheet's recommendation) | State on 2026-12-28 | Still needed |
| --- | --- | --- | --- | --- |
| Q14-LD-2 | Lead | A: the S4 and S6 tasks pass G5 | On `main` through PRs #173 and #174 | The lead's G5 answer |
| Q13-LD-2 | Lead | A: Phase 9 (009-06 and 009-04) passes G5 | The 009-06 tests are in PR #175 | The lead's G5 answer |
| Q16-LD-1 | Lead | A: `RoomInventoryQuery` (housing) and `ResidencyOccupancyQuery` (accommodation) stay as they are | In PR #191 | The lead's review and merge |
| Q15-PO-1 | PO | A: the S6 ACs are accepted as worded | Implemented; the ACs stay `draft` or `blocked` | The PO's acceptance per AC |
| Q13-PO-1 | PO | A: 009-06 is accepted as worded: one affected room in the caller's scope is enough | Code on `main` (PR #168), tests in PR #175; the AC stays `blocked` | The PO's acceptance |
| Q13-PO-2 | PO | A: 009-04 is accepted as worded | D writes the outcomes; the feed that reads them is A's ([DEC11] D-2) and is not on `main` | The PO's acceptance and A's feed |
| Q13-A-1 | A | A: D keeps the audit-history consumer test in the accommodation module | In PR #175 | A's confirmation |
| Q13-A-2 | A | A: `ALLOCATED`, `TRANSFERRED`, `CANCELLED` and `CANCELLATION_DECIDED` map to the four RESIDENCY notice kinds; the other outcomes are not sent | For A's feed | A's confirmation |
| Q13-A-3 | A | A: the record is `ROOM_ASSIGNMENT` with the assignment id, or `CANCELLATION_REQUEST` with the request id for a cancellation decision | For A's feed | A's confirmation |
| Q16-FE-1 | Frontend lead | A: the occupancy API gains `source = LIVE`; the frontend adds the value to its types | In PR #191; D changes no frontend file | The frontend lead's agreement |

## A default that changed

| Item | Addressee | Earlier default | Default now |
| --- | --- | --- | --- |
| Q11-LD-1 | Lead | [DEC10]: S4 to S7 move to Sprint 3. [DEC13] replaced this as D's own reading of the scope | S1, S3, S4 and S6 are in Sprint 2. S5 and the rest of S7 move to Sprint 3 if C and A do not deliver in time. The lead decides; until then nothing is dropped from the spec |

## What no default can replace

- C's `FinancialReadinessQuery` (Q9-C-2): S5 cannot start without it.
- A's outcome feed and `StudentHome` change (009-04, 008-03; Q12-A-3).
- The merge of B's PRs #194 and #195 (Q12-B-1). Until then allocation on `main` answers `409 ALLOCATION_HELD`.
- The status of BR-RM-05, BR-RM-53 and BR-RM-56 in the registry, which their owner updates (Q9-BA-1).
- The source lock, which only the authorized person runs (Q12-BA-3).

## What replaces a default

As in [DEC12]: a new numbered record copies the addressee's answer verbatim. If it differs, D changes the affected artifacts, and this record stays as history.

[DEC10]: 20-approval-record-s2-f14.md
[DEC11]: 22-approval-record-s2-f17.md
[DEC12]: 23-approval-record-s2-f14.md
[DEC13]: 24-approval-record-s2-f14.md
[DEC14]: 25-approval-record-s2-f14.md
