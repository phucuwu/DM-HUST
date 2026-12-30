# Implementation Plan: S2-F26 Frontend notices, debt report and audit history

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-31 | **Status**: Draft, waiting for approval by the frontend lead

## Technical context

React, TypeScript strict, Vite, TanStack Query, MSW, Vitest. No new dependency. Reuses `PageTitle`, `Table`, `Pager`, `SelectField`, `StatusBadge`, `ConfirmDialog`, `FilterTabs`, `EmptyState`, `ErrorState`, `LoadingState`, `request`, `requestFile`, `saveAs` (`features/applications/files.ts`) and `format.ts`.

## Constitution Check

| Item | Result |
| --- | --- |
| I, X | OPEN: the contract is PROPOSAL (OPEN-FE-1). No code before it is confirmed. Only routes of the spec are called. |
| II, IV, V | Not applicable: nothing stored on the client. |
| III | PASS planned: mutations through the shared client (CSRF); menus follow `Me.roles`; the backend decides scope. |
| VII | PASS planned: one Vitest test per AC, named with the AC ID. |
| VIII | PASS planned: only the routes of the spec. |
| IX | Registry entries are drafted as `draft`; they enter `docs/traceability/registry.json` after approval. |

## Routes, roles and layout

One layout per page. All follow the list page of S2-F18 (`ReviewListPage.tsx`): title, a bordered filter box when there are filters, then total, table and pager.

| Route | Page | Roles | Layout |
| --- | --- | --- | --- |
| `/thong-bao` | "Thông báo" | `STUDENT` (approved) | A card with the email switch on top; below it the unread number and a list, one row per notice: kind text (bold when unread), time, "Đánh dấu đã đọc". The row text is the open button. Pager. |
| `/thu-gui-loi` | "Thư gửi lỗi" | `ACCOMMODATION_STAFF`, `FINANCE_STAFF` | Team tabs only for both roles; a table with "Gửi lại" per row, which opens `ConfirmDialog`; the result shows above the table. Pager. |
| `/bao-cao-cong-no` | "Báo cáo công nợ" | `FINANCE_STAFF` | Filter box (report time, billing month, status, chosen student with a clear button) and "Xuất CSV"; flag warning; three totals; one table of rows that scrolls sideways; student totals in a second small table; pager. |
| `/lich-su-thay-doi` | "Lịch sử thay đổi" | `ACCOMMODATION_STAFF`, `FINANCE_STAFF` | Filter box with "Tìm"; gaps warning; table (time, event, record, actor, reason), each row opening its before and after values underneath; "Xem thêm". |

Filters and page are kept in the address, as in the other lists. The cursor is not.

## Files

New:

```
frontend/src/features/notices/api.ts, helpers.ts, NoticesPage.tsx, EmailPreference.tsx, useUnreadCount.ts, FailuresPage.tsx
frontend/src/features/reports/api.ts, DebtReportPage.tsx
frontend/src/features/audit/api.ts, AuditHistoryPage.tsx
frontend/src/mocks/notices.ts, noticeHandlers.ts
tests beside the pages: notices.test.tsx, failures.test.tsx, debtReport.test.tsx, audit.test.tsx
```

Changed (shared, also touched by S2-F24, F25, F27 work): `api/types.ts`, `api/errors.ts` (`REPORT_CHANGED`, `REPORT_INCOMPLETE`), `features/auth/permissions.ts`, `app/routes.tsx`, `shared/ui/NavList.tsx` (icons, unread number), `shared/ui/AppShell.tsx` (count), `shared/messages.ts`, `messages.vi.ts`, `messages.en.ts`, `mocks/handlers.ts`.

## Query keys and invalidation

| Key | Invalidated by |
| --- | --- |
| `['notices', 'list', page]`, `['notices', 'unread']` | open, mark read, also after `NOT_FOUND` |
| `['notices', 'preference']` | set from the `PUT` answer |
| `['notice-failures', team, page]` | retry, success or refusal |
| `['debt-report', filters, page]` | "load again" after `REPORT_CHANGED` drops all `['debt-report']` |
| `['audit-history', filters]` (infinite query on `nextCursor`) | a new search |

CSV is not a query: it is requested on click.

## Polling and session

Only `['notices', 'unread']` polls: `refetchInterval` 60 000 ms, `refetchIntervalInBackground` false, `background: true` on every fetch, also the first. It runs only when the user is a student and `gateFor(me)` is null. The list is not polled. A background request does not extend the session (AC-S1-F02-003-02; SD-04); once the session ends, the next poll leads to the normal sign-out.

## Notice targets

`POST .../open` returns `recordType` and `recordRef`. Values come from the producer feeds and reminders.

| Kind | `recordType` | Target |
| --- | --- | --- |
| `APPLICATION_APPROVED`, `APPLICATION_REJECTED` | `APPLICATION` | `/ho-so-dang-ky/:recordRef` (S2-F18, exists) |
| `APPEAL_DECIDED` | `APPEAL` | `/ho-so-dang-ky` (OPEN-FE-3) |
| `ROOM_ALLOCATED`, `ASSIGNMENT_CANCELLED` | `ROOM_ASSIGNMENT` | `/phong-cua-toi/:recordRef` (S2-F24, not built) |
| `CANCELLATION_REQUEST_DECIDED` | `CANCELLATION_REQUEST` | `/phong-cua-toi` (S2-F24, not built) |
| `ROOM_TRANSFERRED` | `RESIDENCY_EVENT` | `/phong-cua-toi` (S2-F24, not built) |
| `INVOICE_ISSUED`, `REMINDER_BEFORE_DUE`, `REMINDER_FIRST_OVERDUE` | `INVOICE` | no page yet (OPEN-FE-2) |
| `CHARGE_ADJUSTED` | `ADJUSTMENT` | no page yet |
| `PAYMENT_CLAIM_CONFIRMED`, `PAYMENT_POSTING_CORRECTED` | `PAYMENT_ACTION` | no page yet |
| `PAYMENT_CLAIM_REJECTED` | no producer on the branch | no page |

No notice targets a page of S2-F25. The draft of S2-F27 has Finance pages only and leaves student invoice and payment pages (WBS 2.07) out, so those notices have no target until a 2.07 spec adds one. The mapping is one function in `notices/helpers.ts`; a target whose route does not exist in the app behaves as "no page yet" (AC-S2-F26-002-03), so this feature does not wait for S2-F24. An unknown kind shows a general text.

## Mocks

One in-memory set: notices of every kind, a preference, failures of both teams, a report with a normal and a flagged variant and a fingerprint, audit entries with a cursor, a gap and a correction. Errors use the codes of the spec. The shell now requests the count for students, so the handler must exist for all existing tests.

## Texts (Vietnamese and English)

Menu and titles of the four pages; 14 notice kinds and a general one; record type names; "Đánh dấu đã đọc", unread number label, no page text, empty states; email switch label, explanation, saved; failure columns, "Gửi lại", dialog, one text per retry status; report columns, filters, status names, totals, flag scope and problem, "Xuất CSV", disabled reason, "Tải lại báo cáo"; audit columns, filters, "Xem thêm", gap sentence, correction marks; `REPORT_CHANGED`, `REPORT_INCOMPLETE`.

## Decisions

1. Email preference lives on "Thông báo", not on a page of its own.
2. The audit record type filter is a select of `APPLICATION`, `APPEAL`, `INTAKE`, `ROOM_ASSIGNMENT`, `CANCELLATION_REQUEST`, `RESIDENCY_EVENT`, `CLEARANCE`, `INVOICE`, `ADJUSTMENT`, `PAYMENT_ACTION` and "all"; event type, reference and actor id are text fields.
3. The CSV file name is built on the client from `reference` (`debt-report-<time>.csv`), because `requestFile` returns only the bytes.
4. Nothing is retried by itself.

## Risks

- S2-F24 work and the other two specs change the same shared files; whichever merges second updates its branch and runs all frontend tests.
- A passing mock does not prove the backend; each page is checked once against it, including the background header of the count.
