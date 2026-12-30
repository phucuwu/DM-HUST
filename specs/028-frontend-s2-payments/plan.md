# Implementation Plan: S2-F28 Frontend invoices and payments

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-31 | **Status**: Draft, waiting for approval by the frontend lead

## Technical context

Same stack and shared client: React, TypeScript strict, Vite, TanStack Query, MSW, Vitest. No new dependency. Reuses `shared/ui` (`Table`, `Dialog`/`ConfirmDialog`, `fields.tsx`, `form.tsx`, state components), `Pager`, `format.ts`, `requestFile`, `FileButton` and `saveAs` of S2-F18, and the student query of S2-F08.

## Constitution Check

| Item | Result |
| --- | --- |
| I, X | Only routes of the controllers are used. The candidate contract needs the frontend lead's confirmation (OPEN-FE-1). |
| II, IV, V | Not applicable on the client. |
| III | PASS planned: shared client with CSRF, menus by `Me.roles`, no token handling, files never opened in the page. |
| VII | PASS planned: one Vitest test per AC named with its ID; loading, empty and error states. |
| IX | S2-F28, 12 stories, 38 ACs enter the registry as `draft`. |
| G4, G5 | Waiting. |
| G7 | `npm ci`, `npm run lint`, `npm run build`, `npm test` in `frontend/`. |
| G8 | NOT TESTED. |
| G9 | Review by the frontend lead and the repository owner. |

## Routes, pages and layout

| Route | Page (role) | Stories | Layout |
| --- | --- | --- | --- |
| `/hoa-don` | "Hóa đơn của tôi" (`STUDENT`) | 001 | List with `Pager`; reference, dates, settlement, amount due, overdue mark. |
| `/hoa-don/:id` | Invoice (`STUDENT`) | 002 to 005 | One column: amounts; "Chuyển khoản" block; claims with "Báo đã chuyển khoản" (dialog); postings; lines and adjustments. |
| `/tai-chinh/thanh-toan` | "Xác nhận thanh toán" (`FINANCE_STAFF`) | 006 to 008 | Queue table; row opens a side panel: claim and invoice facts, proof file, "Xác nhận" form, "Từ chối". |
| `/tai-chinh/giao-dich` | "Giao dịch cần xử lý" (`FINANCE_STAFF`) | 009, 010 | Exception table with "Ghi nhận giao dịch" dialog; block "Đính chính ghi nhận" below. |
| `/tai-chinh/tai-khoan-nhan` | "Tài khoản nhận tiền" (`FINANCE_STAFF`) | 011, 012 | History table; change dialog; "Tải QR" per row. |

The confirm result has a "Đính chính" link that opens `/tai-chinh/giao-dich` with the posting code in the router state, not in the address.

## Query keys and invalidation

Student keys under `['invoices', ...]`: `list(page)`, `detail(id)`, `instructions(id)` (no cache time). Finance keys under `['payments', ...]`: `claims(page)`, `invoice(id)`, `exceptions(page)`, `accounts(page)`.

| After | Invalidate |
| --- | --- |
| submit, withdraw | `detail`, `list` |
| reject | `claims` |
| confirm | `claims`, `exceptions`, `invoice` |
| register exception | `exceptions` |
| correction | `exceptions`, `claims`, `invoice` |
| account change, QR | `accounts` |

Every `409` invalidates the same keys. Mutations are never retried by the library.

## Shared changes

- `api/types.ts`, `api/errors.ts`: payment types; `PAYMENT_RESOURCE_NOT_FOUND`, `PAYMENT_BALANCE_UNAVAILABLE`, `PAYMENT_POSTING_UNAVAILABLE`, `PAYMENT_CLAIM_STATE_CONFLICT`, `RECEIPT_POSTING_CONFLICT`, `RECEIVING_INSTRUCTION_CONFLICT`, `RECEIVING_INSTRUCTION_NOT_FOUND`, `RECEIVING_QR_CONFLICT`, `INVALID_CONTENT`, `TOO_LARGE`, `UNSUPPORTED_MEDIA`, `IDEMPOTENCY_CONFLICT` (add only what is missing).
- Multipart is sent as `FormData`, which the client already supports. Uploads use a 30 s `timeoutMs`.
- From S2-F27 if not yet merged: `FINANCE_ROLES`, `formatVndText`, the `requestId` hook.

## Files

```
frontend/src/features/invoices/            student side
  api.ts, InvoiceListPage.tsx, InvoicePage.tsx, TransferBlock.tsx, ClaimList.tsx, ClaimForm.tsx, *.test.tsx
frontend/src/features/finance/payments/    Finance side
  api.ts, ClaimQueuePage.tsx, ClaimPanel.tsx, ConfirmForm.tsx, ExceptionsPage.tsx,
  ExceptionForm.tsx, CorrectionBlock.tsx, AccountsPage.tsx, *.test.tsx
frontend/src/mocks/payments.ts, paymentsStudentHandlers.ts, paymentsFinanceHandlers.ts
frontend/src/api/{types,errors}.ts, shared/messages.vi.ts, messages.en.ts
frontend/src/features/auth/permissions.ts, app/routes.tsx
```

## Mock plan

One in-memory store in `mocks/payments.ts` (invoices, claims, postings, receipts, exceptions, accounts), so that a claim sent by a student appears in the Finance queue. Handlers follow the controllers: statuses, codes, part names, replay by `requestId`, and the silent reversal of D-04. Test files and account numbers are synthetic.

## Texts (vi and en)

Block `invoices` (student) and block `payments` (Finance) in both catalogues. Settlement: "Chưa thanh toán", "Thanh toán một phần", "Đã thanh toán", "Đã tất toán do điều chỉnh". Claim: "Chờ xác nhận", "Đã xác nhận", "Bị từ chối", "Đã rút". Exception kinds: "Chưa có người nhận", "Chưa rõ", "Cho nhiều hóa đơn", "Chưa xác minh mã giao dịch", "Chưa xác minh số tiền", "Đã đảo".

## Decisions (proposed)

1. The claim form and the transfer instructions live on the invoice page.
2. No claim detail address for Finance, because there is no route to read one claim.
3. Confirm fields are typed by Finance from the bank record; the student's values are shown beside them, never copied.
4. The receiving account for the confirm form is chosen from the version list; its `accountId` is sent as `receivingAccountId`.

## Risks

- The Finance invoice read needs a complete balance; on failure the panel still allows rejection and shows the claim.
- An MB Bank QR is the only accepted image; a test with a real image needs Finance.
