# Implementation Plan: S2-F18 Frontend accommodation applications, review and appeals

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-20 | **Status**: Draft, with the spec

## Technical context

Same stack and shared client as S1-F06 to S1-F11: React, TypeScript strict, Vite, TanStack Query, MSW, Vitest. Reuses `Dialog.tsx` (confirm with an optional reason), `fields.tsx` (`SelectField`, `Pager`, `StatusBadge`), `form.tsx`, `EmptyState`, `ErrorState`, `LoadingState`, the list-page pattern of S1-F08 and S1-F09, and the message catalogues of S1-F11.

## Constitution Check

| Item | Result |
| --- | --- |
| I, VI, X | PASS: the S1 to S4 routes are `AGREED` (OPEN-FE-1, 2026-12-22) and their DTOs are frozen. Only routes listed in the spec are called. |
| II, IV, V | Not applicable: no schema, module or stored data on the client. Rules on dates and revisions stay in the backend; the client only shows them (decisions 3 and 6). |
| III | PASS planned. Mutations through the shared client (CSRF). Menus follow `Me.roles`; the backend decides. Students see only their own records (the DTO has no other data). |
| VII | PASS planned. One Vitest test per AC, named with the AC ID; loading, empty and error states on every page. No code before G4 and G5. |
| VIII | PASS planned. Only the S2-F13 routes listed in the spec; the queue (S5) waits for OPEN-FE-2. |
| IX | S2-F18 goes into the registry after G4. G8 NOT TESTED (Principle X). |
| G1, G3 | G1 as for S2-F13. G3 is run when S2-F18 enters the registry. |
| G2, G6 | Not applicable to the frontend. |
| G4 | PASS: the frontend lead approved the spec, 2026-12-20 (spec.md Status). |
| G5 | PASS: the frontend lead accepted this plan, [tasks.md](./tasks.md) and [analysis.md](./analysis.md), 2026-12-27 ("Duyệt G5 FE"). |
| G7 | `npm ci`, `npm run lint`, `npm run build`, `npm test` in `frontend/`, per PR. |
| G8 | NOT TESTED (Principle X). |
| G9 | Review by the frontend lead and the repository owner. |

## Design decisions

1. **Grants**: `permissions.ts` gets `ACCOMMODATION_STAFF_ROLES = ['ACCOMMODATION_STAFF']`, copied from `OperationPermissions` (the only role with the three operations), and uses `STUDENT` for the student pages.
2. **Routes**: `/dot-dang-ky` (student intakes and the form), `/ho-so-dang-ky` and `/ho-so-dang-ky/:id` (own applications), `/quan-ly-dot` and `/quan-ly-dot/:id` (intakes), `/xet-duyet` and `/xet-duyet/:id` (review), `/khieu-nai` (appeals). Paths follow the existing `paths` object; the final names follow the existing style.
3. **Revisions**: every command sends the `revision` or `version` the page shows. `APPLICATION_REVISION_CHANGED` and `INTAKE_VERSION_CHANGED` invalidate the detail query and say that the record changed.
4. **Actions by state**: edit and withdraw only for SUBMITTED, UNDER_REVIEW or APPROVED and not `allocated`; appeal only for REJECTED with no appeal and before `appealOpenUntil`; approve and reject only for SUBMITTED and UNDER_REVIEW; uphold and dismiss only for PENDING. The backend still decides.
5. **Points**: the approve and uphold dialog shows a 0/1 choice only for a claimed category; an unclaimed one is fixed at 0. Above the choice it lists the files of that category (by `slot`, evidence routes S7); ticking a file chooses 1 point, 1 point needs at least one ticked file, and only files behind a point are sent.
6. **Times**: instants are shown in Vietnam time with the existing formatter; stay dates as dates.
7. **Notices**: "Nộp hồ sơ không bảo đảm có chỗ ở" on the form; "Vị trí có thể thay đổi" next to a position (hidden while `queuePosition` is null).
8. **Evidence and counts**: approve and uphold send `evidenceRefs` since 2026-12-28 (U4 closed by S2-F13 S7). A file is downloaded through the shared client, so an expired session is refreshed, and is never opened in the page. The review list shows status tabs without counts and the total of the current tab; an approval refused with `STUDENT_NOT_STUDYING` shows that message (U5).
9. **Mocks**: in-memory intakes, applications, reviews and appeals with the contract's error codes, so every form is testable without the backend.
10. **Wireframes** (OPEN-FE-3, 2026-12-20, the frontend lead's message "A và B"): staff review is option A, a list page then a detail page; the student's application is option B, the result first. A record of the choice, not of a review.

## Structure

```
frontend/src/features/applications/
  api.ts                     queries and mutations (student and staff)
  IntakesPage.tsx            student: published intakes and the apply form
  MyApplicationsPage.tsx, MyApplicationPage.tsx
  forms/ApplicationForm.tsx, WithdrawDialog.tsx, AppealDialog.tsx
  staff/IntakeAdminPage.tsx, IntakeAdminDetail.tsx, IntakeForm.tsx
  staff/ReviewListPage.tsx, ReviewDetailPage.tsx, DecisionDialog.tsx
  staff/AppealsPage.tsx, AppealDecisionDialog.tsx
frontend/src/mocks/applications.ts, applicationHandlers.ts
frontend/src/api/types.ts, errors.ts      new types and codes
frontend/src/shared/messages.vi.ts, messages.en.ts
```

## Risks

- The S1 to S4 routes are `AGREED` (OPEN-FE-1, 2026-12-22).
- A mock passing does not prove the backend: each page is checked once against the backend on `main` (S1 to S4 merged).
