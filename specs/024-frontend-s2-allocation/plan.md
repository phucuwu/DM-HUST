# Implementation Plan: S2-F24 Frontend room allocation and residency

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-31 | **Status**: Accepted by the frontend lead (G5), 2026-12-31

## Technical context

Same stack and shared client as S1-F06 to S2-F18: React, TypeScript strict, Vite, TanStack Query, MSW, Vitest. No new dependency. Reuses `Dialog.tsx`, `fields.tsx` (`SelectField`, `Pager`, `StatusBadge`), `form.tsx`, `EmptyState`, `ErrorState`, `LoadingState`, `Table` of S1-F09, `FilterTabs` of S2-F18, `format.ts` (Vietnam time) and the message catalogues of S1-F11.

## Constitution Check

| Item | Result |
| --- | --- |
| I, VI, X | S-1 to S-4 and the housing directory: PASS. T-1 to T-19: PASS, FROZEN and confirmed by the frontend lead, 2026-12-31 (OPEN-FE-1). Only routes listed in the spec are called. |
| II, IV, V | Not applicable: no schema, module or stored data on the client. Queue order, capacity and dates are decided by the backend; the client shows them. |
| III | PASS planned. Mutations go through the shared client (CSRF). Menus follow `Me.roles`; building scope is checked only by the backend. Out-of-scope and missing records look the same. |
| VII | PASS planned. One Vitest test per AC, named with the AC ID; loading, empty and error states on every page. |
| VIII | PASS planned. Only the routes of the spec. |
| IX | S2-F24, 11 stories and 41 ACs are in the registry since G4. They stay `ready`: `implemented` needs a JUnit test, as for the other frontend features. |
| G1, G3 | G1 as for S2-F14. G3: the traceability check passed when S2-F24 entered the registry. |
| G2, G6 | Not applicable to the frontend. |
| G4 | PASS: the frontend lead approved the spec, 2026-12-31 (spec.md Status). |
| G5 | PASS: the frontend lead accepted this plan, [tasks.md](./tasks.md) and [analysis.md](./analysis.md), 2026-12-31 ("Duyệt cả hai"). |
| G7 | `npm ci`, `npm run lint`, `npm run build`, `npm test` in `frontend/`, per PR. |
| G8 | NOT TESTED (Principle X). |
| G9 | Review by the frontend lead and the repository owner. |

## Design decisions

1. **Grants**: all staff pages use the existing `ACCOMMODATION_STAFF_ROLES`, the only role with these operations in `OperationPermissions`; the student page uses `STUDENT`.
2. **Routes**: `/phong-cua-toi` and `/phong-cua-toi/:id` (student); `/xep-phong`, `/luu-tru`, `/luu-tru/:id`, `/yeu-cau-huy-cho`, `/can-xu-ly`, `/hoan-tat-tra-phong` (staff).
3. **Actions by status**: `ALLOCATED` offers check-in and cancel; `CHECKED_IN` offers checkout and transfer; the others offer none. Cancel is replaced by a link to the request while one is Pending. A correction is offered on check-in, transfer, continuation and checkout events; a reversal also on a cancellation. The backend still decides.
4. **Effective time**: each dialog starts at "now" and then sends no `effectiveAt`. Choosing another time shows a `datetime-local` field in Vietnam time (`fromLocalInput`), precise to the minute.
5. **Reasons**: at most 1000 Unicode characters after trimming, counted as code points. `ConfirmDialog` stops at 500 today, so it gets an optional limit; its other users keep 500.
6. **After a command**: the assignment, candidate and work-list queries are invalidated together, so no page keeps an old state. A refusal with a state code reloads as well. Nothing is retried by itself, also after `CONCURRENT_RETRY` or a lost answer.
7. **Room picker**: building, then its Available rooms from `GET /api/rooms` in pages of 100 until all are read, sorted by floor and number on the client. It is shared by allocation and transfer. The choice is kept in the address, so a reload or the way back keeps it.
8. **Candidates**: the allocate button is only on the row of `firstQualifyingApplicationId`. When that row is not on the current page, a notice says so; the contract does not say which page has it.
9. **Layouts** (OPEN-FE-6, the frontend lead's message "A cả ba", 2026-12-31):
   - Allocation: the room choice on top, the whole queue in one table below; on a phone the table scrolls sideways inside its frame, as in the other lists.
   - Assignment: status and next actions first, then the facts, then the history, in one column.
   - My room: the current room first, earlier stays in a list below.
   - The other pages follow the list page of S2-F18 ("Xét duyệt hồ sơ").
10. **Which room comes first for a student**: the `CHECKED_IN` assignment, otherwise the `ALLOCATED` and upcoming one with the earliest start. Every other assignment is in the list, marked as upcoming where it is, and opens its own page with the same actions. Without either, the page says that there is no current room and lists the earlier ones.
11. **Continuation**: the check-in dialog asks for a `CHECKED_IN` assignment of the same student; a failed lookup does not block the check-in, and the dialog says that it could not be checked.
12. **Mocks**: one in-memory set of rooms, candidates, assignments, events, requests and clearances with the contract's error codes, linked to the mock applications of S2-F18, so an approval, an allocation and a checkout can be followed without the backend.

## Structure

```
frontend/src/features/residency/
  api.ts, helpers.ts
  MyRoomPage.tsx, MyAssignmentPage.tsx, CancellationRequests.tsx
  staff/RoomPicker.tsx, AllocationPage.tsx
  staff/AssignmentsPage.tsx, AssignmentPage.tsx, EventHistory.tsx
  staff/EffectiveTimeField.tsx, CheckInDialog.tsx, CheckoutDialog.tsx, CancelDialog.tsx, TransferDialog.tsx, CorrectionDialog.tsx
  staff/CancellationRequestsPage.tsx, WorkListsPage.tsx, ClearancesPage.tsx
frontend/src/mocks/residency.ts, residencyHandlers.ts
frontend/src/api/types.ts, errors.ts
frontend/src/features/auth/permissions.ts, frontend/src/app/routes.tsx
frontend/src/shared/ui/Dialog.tsx, frontend/src/shared/messages.vi.ts, messages.en.ts
```

## Risks

- **Home page** (OPEN-FE-3): it says "no room" for every student. The student pages are not merged before A's change or the lead's agreement on the wording.
- **Building scope** (OPEN-FE-2): without assigned buildings, staff see empty lists, also in a demo. The assignment must be made through the API until its page exists.
- **PR #298** (S3-F20, open) also changes shared dialogs and messages. Whichever merges second updates its branch and runs all frontend tests again.
- A mock passing does not prove the backend: each page is checked once against the backend on `main`.
