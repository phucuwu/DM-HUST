# Decision record: S2-F14 consolidated question sheet, relayed answers and D's defaults, 2026-12-26

**Type:** relay of the consolidated sheet `S2-F14_tong-hop_cau-hoi_theo-vai-tro_2026-12-21.docx`, kept outside the repository and last changed on 2026-12-26. It repeats the open questions of rounds 9 to 11 ([DEC10]) and adds round 12 (Q12-*).

On 2026-12-26 the user, who is member D (WBS 2.05), wrote: "file tổng hợp câu hỏi vừa được cập nhật trong G:\Questions. Các câu chưa được trả lời tức là làm theo đề xuất của bạn luôn nhé." ("The consolidated question file was just updated. Questions without an answer mean: follow your recommendation.")

**Approver as stated:**

- Three questions carry an answer in the sheet: Q9-BA-1, Q12-BA-2 and Q12-BA-3. Their answer lines read "A", with no name and no date. They are addressed to the BA, the PO and the person authorized to lock sources. This record relays them; it does not know who wrote them.
- Every other answer line is blank. For those, the user's message is D's instruction to work on the recommendation. It is **not** an answer from the PO, lead, architect, frontend lead, A, B or C, and this record never counts it as one (constitution §IX).

**Scope of effect:**

- D implements slice S3 on these defaults, on the branch `feat/s2-f14-s3-allocation` and a **draft** pull request only.
- This changes one sentence of [DEC10], "Scope of effect": there, a schema waited for the addressee before it moved into `db/changelog/`. D now moves it on the draft branch, so that the slice can be reviewed as running code. The merge still waits. Nothing runs on a shared or deployed database before it.
- No gate (G4, G5, G6, DTO freeze) is passed by this record, and no AC becomes `ready`.

## Relayed answers

| Item | Answer in the sheet | Effect |
| --- | --- | --- |
| Q9-BA-1 | "A": the BA confirms BR-RM-05, BR-RM-53 and BR-RM-56 (recorded here); the owner of housing and room updates their status in the registry | The three BRs stay `draft` in `docs/traceability/registry.json` until their owner updates them. Until then AC-S2-F14-001-06 and 001-07 stay `blocked`. D implements and tests both, and links neither |
| Q12-BA-2 | "A": 003-04 is accepted together with the ACs of S4 | Recorded for the S4 tasks. The other S4 ACs were asked in Q12-BA-1, which has no answer, so S4 does not pass G4 |
| Q12-BA-3 | "A": the authorized person locks records 01, 02, 03, 05, 15, 16, 17, 18 and 20 in a separate pull request | T038 stays open for that person. D and the agent do not run `trace.py lock` |

## D's defaults, pending the addressee

Defaults already listed in [DEC10] keep their text there: Q9-LD-1 to 3, Q9-C-1 to 3, Q10-AR-1 to 7, Q10-A-1, Q11-FE-0 to 3, Q11-A-1, Q11-A-2, Q11-LD-1 and Q11-LD-2. The rows below are new, or say what S3 now does with an earlier default.

| Item | Addressee | Default | Used in S3 as | Still needed before the merge |
| --- | --- | --- | --- | --- |
| Q12-LD-1 | Lead | A: the S3 tasks pass G5 | The tasks of Phase 8 are carried out | The lead's G5 answer |
| Q12-LD-2 | Lead | A: the housing code of C-06 goes in the S3 pull request, in its own commit | One commit for `modules/housing` | The lead's review of that commit |
| Q10-AR-1 to 7 | Architect | A: G6 GO, with the drafts as they are | The 11 files are changesets `accommodation-004` to `014`, unchanged except for comments | The architect's G6 answer. A requested change is made before the merge |
| Q11-FE-0 to 3 | Frontend lead | A: T-1 and T-2 as proposed | Implemented as `http-api.md` describes; `x-status: PROPOSED`, not `FROZEN` | The frontend lead's review |
| Q11-LD-1 | Lead | A: D's Sprint 2 is S1 and S3 | S4 to S7 are not started | The lead's confirmation |
| Q12-A-1 | A | A: the `AuditContext` of a staff allocation is domain `RESIDENCY`, role `ACCOMMODATION_STAFF`, effective at the recording instant, `corrects_event_id` null | `AccommodationAudit` | A's confirmation, also of the event type `ROOM_ALLOCATED` and its targets (below) |
| Q12-BA-1 | PO | A: the S4 ACs are accepted as worded | Not used | — |
| Q12-LD-3 | Lead | A: operation `CLEARANCE_REVIEW_RESOLVE` for 006-08 | Not used | — |
| Q12-A-2, Q12-A-3, Q12-B-1, Q12-B-2, Q12-C-1 | A, B, C | A | Not used by the S3 code. B's `AllocationQueue` and `AllocationClaim` are still needed for T065 and the merge | Each addressee's answer |

**For A, with Q12-A-1.** A successful allocation is audited as `ROOM_ALLOCATED` on target `ROOM_ASSIGNMENT`. A refused one has no assignment yet, so its target is `ROOM`. 2.08's audit scope check does not resolve `RESIDENCY` entries on target `ROOM`, so it hides refused allocations from staff. That is safe, and incomplete until A or D extends the check.

## What replaces a default

As in [DEC10]: a new numbered record copies the addressee's answer verbatim. If it differs, D changes the affected artifacts, and this record stays as history.

[DEC10]: 20-approval-record-s2-f14.md
