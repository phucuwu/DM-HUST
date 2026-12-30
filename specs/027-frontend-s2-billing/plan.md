# Implementation Plan: S2-F27 Frontend metering, billing and invoices for Finance

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-31 | **Status**: Draft, waiting for approval by the frontend lead

## Technical context

Same stack and shared client: React, TypeScript strict, Vite, TanStack Query, MSW, Vitest. No new dependency. Reuses `shared/ui` (`Table`, `Dialog`/`ConfirmDialog`, `fields.tsx`, `form.tsx`, state components), `FilterTabs`, `format.ts`, `FileButton` and `saveAs` of S2-F18, the student and room queries, and the message catalogues.

## Constitution Check

| Item | Result |
| --- | --- |
| I, X | Only routes of the controllers are used. PENDING: the contract is not marked AGREED and differs (OPEN-FE-1, D-01 to D-08). No code before that answer. |
| II, IV, V | Not applicable on the client. |
| III | PASS planned: shared client with CSRF, menus by `Me.roles`, no token handling, no evidence content opened in the page. |
| VII | PASS planned: one Vitest test per AC named with its ID; loading, empty and error states. |
| IX | S2-F27, 13 stories, 46 ACs enter the registry as `draft`. |
| G4, G5 | Not passed: waiting for the frontend lead. |
| G7 | `npm ci`, `npm run lint`, `npm run build`, `npm test` in `frontend/`. |
| G8 | NOT TESTED. |
| G9 | Review by the frontend lead and the repository owner. |

## Routes, pages and layout

All routes: `FINANCE_STAFF` (`FINANCE_ROLES` in `permissions.ts`, prefix `/tai-chinh`).

| Route | Page | Stories | Layout |
| --- | --- | --- | --- |
| `/tai-chinh/chot-thang[?batch=]` | "Chốt tiền tháng" | 006, 007 | One column, three blocks in order: month and student picker (search, table with checkboxes, count of chosen); review table with totals as sent, rows expanding to lines, incomplete cases first; issue bar with due date and "Phát hành" (`ConfirmDialog`). After issue the same place lists the result links. |
| `/tai-chinh/cong-to` | "Công tơ và đơn giá" | 002 | List page like `ReviewListPage`: `FilterTabs` for utility, table, `Pager`, "Thêm công tơ" dialog. |
| `/tai-chinh/cong-to/:id` | Meter | 002, 003, 011, 012 | Meter facts, then assignments table, then the tariffs of the chosen assignment; actions in dialogs; tariff history in a dialog. |
| `/tai-chinh/chi-so` | "Chỉ số công tơ" | 004, 005, 010 | List page with filters; "Nhập chỉ số" opens a block above the table with two tabs, "Từ tệp" and "Nhập tay". |
| `/tai-chinh/chi-so/nhap/:importId` | Import report | 004, 005 | Four counts, row table with pager, "Chấp nhận" or "Gửi tệp đã sửa". |
| `/tai-chinh/chi-so/:readingId` | Reading history | 010 | Detail page: current value and "Đính chính" first, history table below. |
| `/tai-chinh/hoa-don[?reference=]` | "Hóa đơn" | 008, 009 | List page: month and student filters, "Số liệu tại thời điểm" control, table. |
| `/tai-chinh/hoa-don/:id` | Invoice | 008, 013 | Summary amounts, lines table with expandable calculation, adjustments table below. |
| `/tai-chinh/ket-qua/:resultId` | Month result | 013 | Facts, then history table; "Mở lại" dialog. |

The month end needs no tariff page: tariffs sit under the meter assignment they belong to.

## Query keys and invalidation

Keys under `['finance', ...]`: `meters`, `meter(id)`, `assignments(meterId)`, `tariffs(assignmentId)`, `tariffHistory(id)`, `import(id)`, `importRows(id, page)`, `readings(filters)`, `readingHistory(id)`, `batch(id)`, `invoices(filters, reference)`, `invoice(id, reference)`, `adjustments(id, reference)`, `result(id)`, `resultHistory(id)`.

| After | Invalidate |
| --- | --- |
| meter create | `meters` |
| assignment, replacement | `meter`, `assignments`, `tariffs` |
| tariff create or amend | `tariffs`, `tariffHistory`, `batch` |
| import accept | `import`, `importRows`, `readings`, `batch` |
| reading correction | `readings`, `readingHistory`, `batch`, `invoices`, `invoice`, `adjustments`, `result` |
| prepare | set `batch(id)` from the answer |
| issue | `batch`, `invoices`, `result` |
| adjustment, reopen | `invoices`, `invoice`, `adjustments`, `result`, `resultHistory` |

A `REVISION_CONFLICT` or source conflict invalidates the same keys. Mutations are never retried by the library.

## Shared changes

- `api/client.ts`: a `Blob` body is sent as is with its own type (today only `FormData` and JSON). Evidence types are set from the file extension (`text/csv`, `text/plain`, `application/json`), without a charset other than UTF-8.
- Prepare and issue use a 30 s `timeoutMs`, the server's statement timeout.
- `shared/format.ts`: `formatVndText(value: string)`, grouping by `BigInt`, never `Number`.
- `requestId`: a small hook keeps one UUID per body and makes a new one when the body changes.

## Files

```
frontend/src/features/finance/
  api.ts, helpers.ts, useRequestId.ts, evidence.ts
  MonthClosePage.tsx, StudentPicker.tsx, BatchReview.tsx, CalculationDetails.tsx
  MetersPage.tsx, MeterPage.tsx, TariffSection.tsx, AssignDialog.tsx, ReplaceDialog.tsx
  ReadingsPage.tsx, ImportFile.tsx, ManualReadings.tsx, ImportPage.tsx, ReadingPage.tsx
  InvoicesPage.tsx, InvoicePage.tsx, ResultPage.tsx
  *.test.tsx
frontend/src/mocks/finance.ts, financeHandlers.ts
frontend/src/api/{client,types,errors}.ts, shared/format.ts
frontend/src/features/auth/permissions.ts, app/routes.tsx
frontend/src/shared/messages.vi.ts, messages.en.ts
```

## Mock plan

One in-memory set in `mocks/finance.ts`: meters, assignments, tariffs, evidence, imports, readings, batches, invoices, results, linked to the mock students and rooms. Handlers follow the controllers: statuses (201 for creates, 200 otherwise), error codes, `requestId` replay (same body gives the first answer, another body `IDEMPOTENCY_CONFLICT`), revision checks. Amounts in mock data are fixed strings, not calculated. A mock clock lets a test treat the month as ended.

## Texts (vi and en)

A `finance` section in both catalogues: page and menu names above; column and field names; actions "Thêm công tơ", "Gán phòng", "Thay công tơ", "Thêm đơn giá", "Lịch sử", "Đổi giá", "Hủy", "Nhập chỉ số", "Chấp nhận", "Gửi tệp đã sửa", "Đính chính", "Tính thử", "Tính lại", "Phát hành", "Thử lại", "Ghi điều chỉnh", "Mở lại"; "Chưa đủ dữ liệu", "Một phần", "Chưa cấu hình", "Đã hủy". Labels for enums: utility; row status `VALID`, `DUPLICATE`, `EXCEPTION`; result state `PREVIEW`, `NO_CHARGE`, `ISSUED`; line kind `RENT`, `ELECTRICITY`, `WATER`.

Error texts: `IDEMPOTENCY_CONFLICT`, `CONCURRENT_RETRY`, `REVISION_CONFLICT`, `METER_IDENTITY_CONFLICT`, `METER_ASSIGNMENT_CONFLICT`, `METER_SOURCE_CONFLICT`, `PROTECTED_CHARGE_BASIS`, `TARIFF_CONFLICT`, `EVIDENCE_CONFLICT`, `BILLING_BATCH_NOT_READY`, `CORRECTION_CONFLICT`.

Row reasons: `COLUMN_COUNT`, `CSV_SYNTAX`, `HEADER_INVALID`, `FILE_EMPTY`, `FILE_TOO_LARGE`, `ROW_LIMIT`, `DECIMAL_INVALID`, `TIMESTAMP_INVALID`, `TIMESTAMP_PRECISION`, `UNIT_INVALID`, `UUID_INVALID`, `ASSIGNMENT_MISSING`, `ASSIGNMENT_CONFLICT`, `EVIDENCE_UNVERIFIED`, `FUTURE_OBSERVATION`, `METER_UNKNOWN`, `METER_UNIT_MISMATCH`, `METER_SOURCE_MISMATCH`, `OUT_OF_SEQUENCE_REQUIRES_REVIEW`, `READING_CONFLICT`, `REGISTER_OUTSIDE_LIMIT`, `ROLLOVER_BASIS_REQUIRED`, `ROLLOVER_BASIS_MISMATCH`, `SOURCE_INCOMPLETE`.

Completeness reasons: `SOURCE_UNAVAILABLE`, `SOURCE_CONFLICT`, `MISSING_READING`, `MISSING_TARIFF`, `MISSING_RESIDENCY`, `UNISSUED_FINAL_MONTH`, `UNRESOLVED_CORRECTION`, `POSITIVE_DEBT`, `HISTORY_UNAVAILABLE`, `STALE_REFERENCE`. An unknown reason or code is shown as its name.

## Decisions (proposed)

1. One page for prepare and issue; the batch id lives in the address.
2. Tariffs are managed on the meter page.
3. Every evidence upload happens inside the action that needs it; the user only chooses a file. The structured replacement and manual-reading files are built by the browser from the form.
4. A rollover needs a chosen `ROLLOVER` file only in the correction dialog (optional field); in an import it is a supporting file referenced by the row.
5. Nothing is retried by itself.
6. US-013 is built last and only after OPEN-FE-3.

## Risks

- The contract is not agreed (OPEN-FE-1); the `lines` of a reopen answer are empty today.
- A full demo on the real backend depends on the calendar (OPEN-FE-5).
- 250 students per batch: more students need several batches.
- A passing mock does not prove the backend: each page is checked once against `main`.
