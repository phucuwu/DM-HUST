# Legacy defect register: S3-F20

Cut-off: `main` at `dd1c2590`, 2026-12-30. Definition: [spec.md](./spec.md) "Definition of a legacy bug". Format: [contracts/defect-register-format.md](./contracts/defect-register-format.md).

Re-check on 2026-12-30 (T005): `main` moved to `6c656931` (#291, Sprint 3 kickoff: records and checker only). No product code changed, so every item below still reproduces on `main`.

Fixes are on branch `feat/s3-f20-defects` (no PR yet). A defect is `fixed` only after its PR is merged and its tests pass in CI (AC-S3-F20-001-03). Until then, a committed fix is `in_progress` with the commit as evidence.

## Summary (updated 2026-12-30 at `feat/s3-f20-defects`)

| In scope | Fixed | Tracked | In progress | Open | Blocked | Won't fix | Closure |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 13 | 0 | 2 | 9 | 1 | 1 | 0 | 0 / 13 = 0% (nothing merged yet) |

In scope = classes `defect`, `test_defect`, `doc_defect`, `contract_defect` among the cut-off items. Not counted: DEF-08 and DEF-09 (`not_a_defect`), DEF-14 (`candidate`, waiting for A), DEF-17 (evidence gap).

## Defects at the cut-off

| ID | Found | Area | Class | Severity | Defect | Source | Owner | Status | Fix PR / commit | Evidence | Decision |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| DEF-01 | 2026-12-30 | Backend test | test_defect | high | `DeliveryRetryIT` read due times on a test clock while Spring beans stamped them with the real clock | `DeliveryRetryIT.java:60` | S3-F20 | in_progress | `196bd675` | `DeliveryRetryIT#aDeliveryStampedAfterASlowSetupIsStillDueOnTheTestClock` (`@Tag AC-S3-F20-002-01`) fails without the fix (`status=PENDING`, expected `SENT`) and passes with it; class 5/5 locally. 20 repeated runs: NOT TESTED (shared Docker) | |
| DEF-02 | 2026-12-30 | Backend test | test_defect | high | `AccountStatusQueryIT` lock-waiter wait of 2 s is exceeded under a loaded full check | `specs/014-…/tasks.md` 416–418 | S3-F20, identity owner reviews | in_progress | `196bd675` | `LockWaits.MAX_WAIT` 30 s; class 4/4 locally. 5 consecutive full checks (AC-S3-F20-002-02): NOT TESTED, a full `verify` was not allowed on the shared machine. Identity owner review: pending | |
| DEF-03 | 2026-12-30 | Spec | doc_defect | low | S2-F14 tasks.md still calls T018 disabled | `specs/014-…/tasks.md` 203, 289, 305, 307 | D | open | | Not yet asked (T010) | |
| DEF-04 | 2026-12-30 | Frontend client | defect | high | No time limits; failed CSRF fetch poisons later calls; refresh lock can deadlock; refresh 5xx signs the user out | PR #188 | S3-F20 (adopts #188) | in_progress | `c16076b0` | Vitest `AC-S3-F20-003-01` to `003-04` | Adopt #188: record S3-02 Q-2 |
| DEF-05 | 2026-12-30 | Frontend i18n | defect | medium | Produced localized text kept in an unbounded map across sign-out | PR #183 | S3-F20 (adopts #183) | in_progress | `c16076b0` | Vitest `AC-S3-F20-003-05` | Adopt #183: record S3-02 Q-2 |
| DEF-06 | 2026-12-30 | Backend jobs | defect | medium | Email delivery holds a DB connection and the scheduler across SMTP I/O; outage storms | PR #189 | notification owner | tracked | #189 (open) | | Track only: S3-02 Q-2 |
| DEF-07 | 2026-12-30 | Backend jobs | defect | high | A refused readiness question blocks the clearance feed | PR #288 | S2-F14 owner | tracked | #288 (open, conflicting with `main` on 2026-12-30) | | Track only: S3-02 Q-2 |
| DEF-08 | 2026-12-30 | Backend domain | not_a_defect | — | `TODO(maintenance)` in `RoomStatus.java:40` | code | — | not_a_defect | | | A, S3-02 Q-4: Sprint 3 maintenance feature |
| DEF-09 | 2026-12-30 | Occupancy | not_a_defect | — | AC-S1-F05-001-06 blocked | `specs/005-…/spec.md` | — | not_a_defect | | | A, S3-02 Q-9: stays a blocked AC of S1-F05 |
| DEF-10 | 2026-12-30 | Housing UI | defect | medium | Capacity hint did not mention billed months | `RoomTypePage.tsx:47` | S3-F20 | in_progress | `85f5e730` | Vitest `AC-S3-F20-004-01` | |
| DEF-11 | 2026-12-30 | Housing contract | contract_defect | medium | `ROOM_TYPE_INVALID` thrown but absent from `housing-api.md` | `ManageRoomTypeHandler.java:179`, `ManageRoomHandler.java:113` | housing contract owner | blocked | | AC-S3-F20-004-04 `blocked` on OPEN-F20-1 | A, S3-02 Q-5: owner adds it to the contract first |
| DEF-12 | 2026-12-30 | Frontend errors | defect | low | `NOT_FOUND` showed the generic error | `housing/helpers.ts`, `applications/helpers.ts` | S3-F20 | in_progress | `85f5e730` | Vitest `AC-S3-F20-004-02`, `004-05` | |
| DEF-13 | 2026-12-30 | Frontend errors | defect | low | Field detail codes showed one generic text | form helpers | S3-F20 | in_progress | `85f5e730` | Vitest `AC-S3-F20-004-03` | |
| DEF-14 | 2026-12-30 | Profile UI | candidate | low | Own-profile save does not map `PROFILE_*_CONFLICT` | `ProfileForm.tsx` | — | candidate | | T027: the `PUT /api/me/student-profile` contract (`identity-api.yaml`) lists only `STUDENT_ID_TAKEN` for 409, so the codes cannot come from that route. Proposed `not_a_defect`; texts were added to the catalogue anyway | Waiting for A (FR-002) |
| DEF-15 | 2026-12-30 | Frontend errors | defect | low | `LAST_ADMINISTRATOR` showed the generic error | `StudentPage.tsx:164` | S3-F20 | in_progress | `85f5e730` | T027: `student-api.yaml` deactivate route lists 409 `LAST_ADMINISTRATOR`; Vitest `AC-S3-F20-004-05` | |
| DEF-16 | 2026-12-30 | Accessibility | defect | low | Phone menu name hard-coded "Menu" | `MobileNav.tsx:32` | S3-F20 | in_progress | `414101da` | Vitest `AC-S3-F20-005-01` | |
| DEF-17 | 2026-12-30 | Evidence | evidence gap | medium | No automated a11y or responsive check | repository | S3-F20 | in_progress | `414101da` | jsdom axe layer on 29 route/role pairs (`AC-S3-F20-005-02`); browser runs pending (ui-test-log.md) | |

## Found after the cut-off

| ID | Found | Area | Class | Severity | Defect | Source | Owner | Status | Fix PR / commit | Evidence | Decision |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| DEF-18 | 2026-12-30 | Accessibility | defect | medium | `<dt>`/`<dd>` wrapped twice inside `<dl>` (axe `definition-list`, `dlitem`, serious) on the intakes page, own application detail, intake admin detail and appeals | new axe test | S3-F20 | in_progress | `414101da` | Vitest `AC-S3-F20-005-02` P09, P10, P19, P21 | |
| DEF-19 | 2026-12-30 | Accessibility | defect | medium | Dialogs and the phone menu did not keep Tab inside or return focus to the opener | AC-S3-F20-005-03 | S3-F20 | in_progress | `414101da` | Vitest `AC-S3-F20-005-03` | |
| DEF-20 | 2026-12-30 | Touch | defect | low | Shared controls (pager, menu button, nav items, retry, dialog buttons) were 36–40 px high on phones | AC-S3-F20-005-04 | S3-F20 | in_progress | `414101da` | Vitest `AC-S3-F20-005-04`; overlap check pending (C8 rows) | |

## Not defects

DEF-08 and DEF-09 above (decisions recorded in their rows).
