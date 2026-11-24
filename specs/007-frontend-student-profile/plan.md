# Implementation Plan: S1-F07 Frontend student profile, review, corrections and history

**Spec**: [spec.md](./spec.md) | **Date**: 2026-11-24

## Technical context

Same stack and client as S1-F06 ([plan](../006-frontend-auth-shell/plan.md)): React 19, TS strict,
React Router 7, TanStack Query 5, MSW 2, Vitest. All calls go through `src/api/client.ts`.

## Constitution Check

| Item | Result |
| --- | --- |
| I, VI, X | PASS planned. Only `AGREED` operations; field rules from the approved matrix. |
| III | PASS. No credential handled; reviewers see roles only in history. |
| IX | Waits on OPEN-F07-1 (registry). G8 NOT TESTED (Principle X). |
| G4 | BLOCKED until the PO answers FE-09. |
| G5 | This plan and tasks.md; analyze after approval. |

## Design decisions

1. **Own profile page** `/ho-so` switches by `Me.profileStatus`: form (not submitted, PENDING,
   REJECTED) or read-only view with a phone field (APPROVED). After a submit, `reloadMe()` runs so
   the gate and menu update.
2. **Phone update** sends the whole `StudentProfileInput` from the loaded profile with the new
   phone; the backend accepts unchanged fields (`SubmitProfile`, "only the phone may change").
3. **Enums**: `EnrollmentStatus` and `Gender` labels in `shared/messages.ts`; selects only.
4. **Review queue** `/duyet-ho-so` (Housing Manager): list query
   `['student-profiles','pending',page]`; the opened item is taken from the list (it carries every
   field and `version`). Approve/reject invalidate the list and the home count.
5. **Correction queue** `/yeu-cau-sua-ho-so` (System Administrator), same pattern; the item shows
   `changes` as field → proposed value.
6. **History** `/ho-so/lich-su`: paginated with previous and next page buttons; on open it invalidates `['me','home']`.
7. **Dialogs**: one small `ConfirmDialog` with an optional required reason (1–500), used by both
   queues.
8. **Permissions**: new routes and menu entries in `permissions.ts` (Student: profile, history,
   requests; Housing Manager: review; System Administrator: corrections). The home count blocks
   now link to the queues.

## Structure

```
frontend/src/features/profile/      ProfilePage, ProfileForm, ProfileView, CorrectionRequestPage,
                                    HistoryPage, api.ts
frontend/src/features/review/       ReviewQueuePage, CorrectionQueuePage, api.ts
frontend/src/shared/ui/Dialog.tsx   ConfirmDialog with optional reason
```
