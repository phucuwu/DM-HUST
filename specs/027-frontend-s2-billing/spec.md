# Feature Specification: S2-F27 Frontend metering, billing and invoices for Finance

**Feature Branch**: `docs/fe-s2-f27-spec`

**Created**: 2026-12-31

**Status**: Approved by the frontend lead (G4 and G5), 2026-12-31, the user's message "Duyệt cả ba": the proposed defaults of the open items owned by the frontend lead apply. US-S2-F27-013 was left out of that delivery; its four criteria were accepted as worded later the same day ([record 36](../../backend/docs/reviews/sprint2/36-approval-record-s2-closing.md), D36-7). Items of other owners stay open until they answer; the frontend follows the code on `main` meanwhile.

**Input**: WBS 2.06 on the frontend (2.06 is "Fullstack"): Finance Staff keep meters and tariffs, record readings, prepare and issue the month, and read invoices.

**Governing documents**:

- Constitution, Principles I, VII, IX and X.
- Backend story source: `specs/015-s2-metering-billing/spec.md`.
- Running contract: the controllers in `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/`. `specs/015-s2-metering-billing/contracts/` is an offered design (`p08-selected-1`), not marked AGREED (OPEN-FE-1). Where the two differ, see "Contract and code differences".
- Student search: `GET /api/students`, `GET /api/students/{accountId}`; rooms: `GET /api/buildings`, `GET /api/rooms`, `GET /api/rooms/{id}`.

No new business rule. Each story names the backend story it shows.

## Scope

**In**: the Finance routes under `/api/finance/`: meters, assignments, replacements, meter imports, readings and corrections, evidence, tariffs, billing batches, billing results, invoices and adjustments, balance references.

**Out**: student invoice pages, QR, payment claims and receipts (WBS 2.07); debt reports, export, notices and audit history (WBS 2.08); any backend change.

## Access

All pages: role `FINANCE_STAFF` only, across all buildings. The backend enforces every permission.

## User Scenarios & Testing
### US-S2-F27-001 Open the Finance pages (P1)

Shows US-S2-F15-001. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 1.2 Actors and access`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q01 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-04 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-49 |`

#### AC-S2-F27-001-01 (positive)

**Given** an account with `FINANCE_STAFF`, **When** they sign in, **Then** the menu shows "Chốt tiền tháng", "Công tơ và đơn giá", "Chỉ số công tơ" and "Hóa đơn", and each entry opens its page.

#### AC-S2-F27-001-02 (negative)

**Given** a signed-in account without `FINANCE_STAFF`, `SYSTEM_ADMINISTRATOR` included, **When** they open a `/tai-chinh` address, **Then** the menu has none of these entries, the page shows the forbidden state and no `/api/finance/` request is sent. A `FORBIDDEN` answer from any finance route shows the same state.

### US-S2-F27-002 Keep meters and their rooms (P1)

Shows US-S2-F15-002. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q01 |`

#### AC-S2-F27-002-01 (positive)

**Given** a Finance user on "Công tơ và đơn giá", **When** the page opens or the utility filter changes, **Then** `GET /api/finance/meters` (`page`, `size`, `sort`, `utility`) lists identifier, utility, unit and register limit ("Chưa cấu hình" when null). A meter opens its page with `GET /api/finance/meters/{meterId}` and its assignments from `GET /api/finance/meters/{meterId}/assignments`, each with its room, start and end in Vietnam time.

#### AC-S2-F27-002-02 (positive)

**Given** the "Thêm công tơ" form with utility, identifier and an optional register limit, **When** it is saved, **Then** `POST /api/finance/meters` sends `requestId`, `utility`, `identifier`, `registerLimit` (string or null) and `unit` `kWh` for `ELECTRICITY` or `m3` for `WATER`; the page of the new meter opens.

#### AC-S2-F27-002-03 (negative)

**Given** an identifier that already exists, **When** the form is saved, **Then** `409 METER_IDENTITY_CONFLICT` shows that the meter already exists, the input stays, and no second request is sent by itself. `VALIDATION_FAILED` is shown on the named fields.

#### AC-S2-F27-002-04 (positive)

**Given** a meter, a chosen room, a start, an optional end and a chosen evidence file, **When** "Gán phòng" is confirmed, **Then** the file goes to `POST /api/finance/evidence?kind=REPLACEMENT`, then `POST /api/finance/meters/{meterId}/assignments` sends `requestId`, `roomId`, `effectiveFrom`, `effectiveTo` (null when empty), `evidenceReference` and `expectedRevision` equal to the meter's `revision`; the list is read again.

#### AC-S2-F27-002-05 (negative)

**Given** an overlapping assignment or a changed meter, **When** "Gán phòng" is confirmed, **Then** `409 METER_ASSIGNMENT_CONFLICT` shows that the room or meter already has an assignment in that time or has changed, the meter and its assignments are read again, and nothing is retried by itself.

### US-S2-F27-003 Keep utility tariffs (P1)

Shows US-S2-F15-003. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q03 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.2 Prepare and reconcile monthly charges`

#### AC-S2-F27-003-01 (positive)

**Given** a meter with an assignment, **When** its page is shown, **Then** `GET /api/finance/utility-tariffs?meterAssignmentId=` lists the tariffs of that assignment: effective month, unit price as the server sent it, and "Đã hủy" when `cancelled` is true (a null price shows a dash).

#### AC-S2-F27-003-02 (positive)

**Given** an assignment, an effective month and a unit price, **When** "Thêm đơn giá" is saved, **Then** `POST /api/finance/utility-tariffs` sends `requestId`, `meterAssignmentId`, `expectedRevision` equal to the assignment's `revision`, `utility`, `effectiveMonth` as `YYYY-MM-01` and `unitPrice` as the typed decimal string (up to 12 integer and 6 fraction digits, zero allowed).

#### AC-S2-F27-003-03 (negative)

**Given** a month the server does not accept, a month that already has a tariff, or a changed assignment, **When** the tariff is saved, **Then** `409 TARIFF_CONFLICT` shows that the month cannot take this tariff (past, protected or already set), `409 REVISION_CONFLICT` reloads the assignments, and `VALIDATION_FAILED` is shown on the form. The typed values stay.

### US-S2-F27-004 Import readings from a file (P1)

Shows US-S2-F15-002. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q01 |`

#### AC-S2-F27-004-01 (positive)

**Given** a UTF-8 CSV file of at most 5 MiB with the header `meterId,observedAt,registerValue,unit,evidenceReference`, **When** it is chosen on "Chỉ số công tơ" and sent, **Then** `POST /api/finance/evidence?kind=READING_SOURCE&requestId=` sends the file as `text/csv`, then `POST /api/finance/meter-imports` sends `requestId` and `sourceReference` without `rows`, and the import report opens at its own address.

#### AC-S2-F27-004-02 (positive)

**Given** an import report, **When** it is shown, **Then** `GET /api/finance/meter-imports/{importId}` gives the counts (total, valid, duplicate, exception) and `GET /api/finance/meter-imports/{importId}/rows` lists every row, paged, with its row number, status and reason in Vietnamese.

#### AC-S2-F27-004-03 (positive)

**Given** a report with no exception row and `accepted` false, **When** "Chấp nhận" is confirmed, **Then** `POST /api/finance/meter-imports/{importId}/accept` sends `requestId` and `expectedRevision` equal to the report's `revision`; the report shows accepted and the reading list is read again.

#### AC-S2-F27-004-04 (negative)

**Given** a report with at least one exception row, **When** it is shown, **Then** "Chấp nhận" is not offered. The user can send a corrected file, which calls `POST /api/finance/meter-imports/{importId}/resubmissions` with `requestId`, the new `sourceReference` and `parentImportId`, and opens the new report.

#### AC-S2-F27-004-05 (negative)

**Given** a file over 5 MiB, empty, or not CSV, or a refusal by the server, **When** it is chosen or sent, **Then** a too large or wrong file is refused before any request; `VALIDATION_FAILED` from upload or staging is shown with the file kept; `409 REVISION_CONFLICT` on accept reloads the report.

#### AC-S2-F27-004-06 (positive)

**Given** the supporting file for the readings (`text/csv`, `text/plain` or `application/json`), **When** it is uploaded with "Tải tệp chứng từ", **Then** `POST /api/finance/evidence?kind=READING_SOURCE` answers its `id`, which the page shows with a copy button for the `evidenceReference` column.

#### AC-S2-F27-004-07 (positive)

**Given** a file uploaded in this visit, **When** "Tải về" is pressed, **Then** `GET /api/finance/evidence/{evidenceId}/content` returns the bytes, which are saved as a file and never rendered in the page; `NOT_FOUND` shows that the file is not available.

### US-S2-F27-005 Enter readings by hand (P1)

Shows US-S2-F15-002. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q01 |`

#### AC-S2-F27-005-01 (positive)

**Given** rows of meter, observed time (Vietnam time), register value and one chosen supporting file, **When** "Gửi kiểm tra" is pressed, **Then** the supporting file is uploaded, then a JSON array of exactly `meterId`, `observedAt`, `registerValue`, `unit`, `evidenceReference` (all strings) is uploaded as `application/json` `READING_SOURCE`, then `POST /api/finance/meter-imports` sends the same array as `rows` with that `sourceReference`; the report of AC-S2-F27-004-02 opens. At most 500 rows.

#### AC-S2-F27-005-02 (negative)

**Given** a row with a missing value or a register value outside the decimal pattern, **When** "Gửi kiểm tra" is pressed, **Then** the row is marked and no request is sent. Server row reasons appear in the report and nothing is accepted by itself.

### US-S2-F27-006 Prepare the month and review it (P1)

Shows US-S2-F15-006. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.2 Prepare and reconcile monthly charges`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q02 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q04 |`

#### AC-S2-F27-006-01 (positive)

**Given** an ended month and students chosen from `GET /api/students` (1 to 250, searched by name or student number), **When** "Tính thử" is pressed, **Then** `POST /api/finance/billing-batches` sends `billingMonth` as `YYYY-MM-01`, `studentAccountIds` and `requestId`; the address keeps the batch id and the review table shows per student the state, lines, total and reasons exactly as the server sent them.

#### AC-S2-F27-006-02 (positive)

**Given** an address with a batch id, **When** the page is opened or reloaded, **Then** `GET /api/finance/billing-batches/{batchId}` shows the month, prepared time, `ready` and `stale`; the line of a student expands to its calculation (quantity, unit, unit price, nights, month days, rounding) without any recomputation.

#### AC-S2-F27-006-03 (negative)

**Given** a batch where a case is incomplete, or `ready` false, or `stale` true, **When** it is shown, **Then** the incomplete cases are listed first with their reasons in Vietnamese, "Phát hành" is disabled with the cause, and "Tính lại" prepares the same selection with a new `requestId`.

#### AC-S2-F27-006-04 (negative)

**Given** a month that has not ended, no student, or more than 250, **When** "Tính thử" is pressed, **Then** an empty or too large selection is refused before any request, and `VALIDATION_FAILED` on `billingMonth` shows that the month has not ended.

#### AC-S2-F27-006-05 (negative)

**Given** a preparation that meets a concurrent change, **When** the server answers `409 CONCURRENT_RETRY` or the request has no answer, **Then** the page offers "Thử lại", which sends the same body with the same `requestId`; `409 IDEMPOTENCY_CONFLICT` discards that id and asks the user to start again.

### US-S2-F27-007 Issue the invoices (P1)

Shows US-S2-F15-006. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.3 Issue monthly invoices and recover a run`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q04 |`

#### AC-S2-F27-007-01 (positive)

**Given** a ready, not stale batch and a due date of today or later, **When** "Phát hành" is confirmed in a dialog that states the month, the number of students and the due date, **Then** `POST /api/finance/billing-batches/{batchId}/issue` sends `expectedRevision` equal to the batch `revision`, `dueDate` and `requestId`; the page shows the issued invoices and no-charge results as links from `invoiceIds` and `noChargeResultIds`.

#### AC-S2-F27-007-02 (negative)

**Given** a batch whose sources changed, **When** issue is confirmed, **Then** `409 REVISION_CONFLICT` shows that the batch changed, reads it again and offers "Tính lại"; `409 BILLING_BATCH_NOT_READY` shows the incomplete cases; nothing is issued by the page on its own.

#### AC-S2-F27-007-03 (negative)

**Given** an issue request without an answer, or `409 CONCURRENT_RETRY`, **When** the user presses "Thử lại", **Then** the same body and `requestId` are sent, the button is disabled while a request runs, and the server's original outcome is shown.

#### AC-S2-F27-007-04 (negative)

**Given** a due date before today, **When** it is submitted, **Then** `VALIDATION_FAILED` on `dueDate` is shown in the dialog and the dialog stays open.

### US-S2-F27-008 Read issued invoices (P1)

Shows US-S2-F15-008. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.4 Adjust issued charges and calculate debt`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q05 |`

#### AC-S2-F27-008-01 (positive)

**Given** a Finance user on "Hóa đơn", **When** the list opens, is filtered by month or student, or is paged, **Then** `GET /api/finance/invoices` (`page`, `size`, `sort` default `issuedAt,desc`, `billingMonth` as `YYYY-MM-01`, `studentAccountId`) lists reference, student (from `GET /api/students/{accountId}`), month, due date, original total, outstanding and credit as sent, and the time of the figures (`financialReference.asOf`).

#### AC-S2-F27-008-02 (positive)

**Given** an invoice, **When** it is opened, **Then** `GET /api/finance/invoices/{invoiceId}` shows its lines with their calculation, the original total, net adjustments, net receipts, outstanding and credit, and its adjustments from `GET /api/finance/invoices/{invoiceId}/adjustments?referenceId=` with the reference of the invoice. No value is added, subtracted or rounded in the browser, and the original lines have no edit control.

#### AC-S2-F27-008-03 (negative)

**Given** an invoice or list row with `complete` false, **When** it is shown, **Then** the net values that are null show "Chưa đủ dữ liệu", never 0; `completenessReasons` are listed in Vietnamese; `knownAmounts` appear only under a "Một phần" label.

#### AC-S2-F27-008-04 (negative)

**Given** an invoice address that does not exist, **When** it is opened and the server answers `NOT_FOUND`, **Then** the page shows the "not found" state.

### US-S2-F27-009 Read balances at a past time (P2)

Shows US-S2-F15-008. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.4 Adjust issued charges and calculate debt`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q05 |`

#### AC-S2-F27-009-01 (positive)

**Given** the invoice list, **When** a past date and time is chosen under "Số liệu tại thời điểm", **Then** `POST /api/finance/balance-references` sends `requestId` and `asOf`; the returned `referenceId` is kept in the address, every list page and opened invoice sends it, and the page shows that time.

#### AC-S2-F27-009-02 (negative)

**Given** a refused time or an unknown reference, **When** the server answers `VALIDATION_FAILED` or `NOT_FOUND`, **Then** the refusal is shown and the list returns to current figures only when the user chooses "Số liệu hiện tại".

### US-S2-F27-010 Read and correct readings (P2)

Shows US-S2-F15-002. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.4 Adjust issued charges and calculate debt`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q05 |`

#### AC-S2-F27-010-01 (positive)

**Given** a Finance user on "Chỉ số công tơ", **When** the list is filtered by meter or time range, **Then** `GET /api/finance/readings` (`page`, `size`, `sort` default `observedAt,desc`, `meterId`, `from`, `to`) lists observed time, meter, register value and unit, and a row opens its history from `GET /api/finance/readings/{readingId}/history`, with revision, recorded time and reason.

#### AC-S2-F27-010-02 (positive)

**Given** a current reading, a new value, a reason of 1 to 1000 characters and a chosen evidence file, **When** "Đính chính" is confirmed, **Then** the file goes to `POST /api/finance/evidence?kind=CORRECTION`, then `POST /api/finance/readings/{readingId}/corrections` sends `requestId`, a new `sourceCorrectionId`, `expectedRevision` of the reading, `registerValue`, `observedAt`, `unit`, `evidenceReference`, `reason` and `rolloverEvidenceReference` (null unless a rollover file was chosen); history, readings, batches and invoices are read again. The dialog says beforehand that charges of affected months can change.

#### AC-S2-F27-010-03 (negative)

**Given** a reading changed by someone else, or a correction the server refuses, **When** it is confirmed, **Then** `409 REVISION_CONFLICT` reloads the history; `409 CORRECTION_CONFLICT` shows that the correction cannot be applied and that nothing changed; `409 CONCURRENT_RETRY` offers the same request again.

### US-S2-F27-011 Replace a meter (P2)

Shows US-S2-F15-002. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.1 Capture, import and validate meter readings`

#### AC-S2-F27-011-01 (positive)

**Given** an open assignment, a new meter, a boundary time, the final value of the old meter, the opening value of the new meter and a reason, **When** "Thay công tơ" is confirmed, **Then** a JSON file (`version` `v1`, `oldMeterId`, `newMeterId`, `effectiveBoundary`, two `observations` old then new, `reason`) is uploaded to `POST /api/finance/evidence?kind=REPLACEMENT`, then `POST /api/finance/meter-replacements` sends `requestId`, `assignmentId`, `expectedRevision` of that assignment, `newMeterId`, `boundary`, `evidenceReference` and `reason`; both meters are read again.

#### AC-S2-F27-011-02 (negative)

**Given** a replacement the server refuses, **When** it is confirmed, **Then** `409 METER_SOURCE_CONFLICT` or `METER_ASSIGNMENT_CONFLICT` reloads the assignments; `409 PROTECTED_CHARGE_BASIS` shows that issued charges are affected and a correction is needed; nothing is retried by itself.

### US-S2-F27-012 Change a future tariff (P2)

Shows US-S2-F15-003. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q03 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.2 Prepare and reconcile monthly charges`

#### AC-S2-F27-012-01 (positive)

**Given** a tariff, **When** "Lịch sử" is opened, **Then** `GET /api/finance/utility-tariffs/{tariffId}/history` lists its revisions, paged, with price, cancelled and revision.

#### AC-S2-F27-012-02 (positive)

**Given** a future tariff, an action of "Đổi giá" or "Hủy", a reason and a chosen evidence file, **When** it is confirmed, **Then** after the upload (`kind=CORRECTION`), `POST /api/finance/utility-tariffs/{tariffId}/amendments` sends `requestId`, `expectedRevision`, a new `sourceCorrectionId`, `action` `SUPERSEDE_FUTURE` or `CANCEL_FUTURE`, `unitPrice` (null for cancel), `reason` and `evidenceReference`; `CORRECT_EFFECTIVE` is not offered.

#### AC-S2-F27-012-03 (negative)

**Given** a tariff already used or changed, **When** the amendment is confirmed, **Then** `409 TARIFF_CONFLICT`, `REVISION_CONFLICT` or `EVIDENCE_CONFLICT` is shown, and the tariff is read again.

### US-S2-F27-013 Follow a month result and post a linked correction (P3)

Shows US-S2-F15-007. WBS 2.06.

Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.06,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.4 Adjust issued charges and calculate debt`
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `| BIL-Q05 |`

#### AC-S2-F27-013-01 (positive)

**Given** a result id, from a no-charge link of an issue, **When** its page is opened, **Then** `GET /api/finance/billing-results/{resultId}` shows month, student, state (`PREVIEW`, `NO_CHARGE`, `ISSUED`), completeness and invoice link, and `GET /api/finance/billing-results/{resultId}/history` lists its revisions.

#### AC-S2-F27-013-02 (positive)

**Given** an `ISSUED` or `NO_CHARGE` result, the id of a recorded source correction and a reason, **When** "Mở lại" is confirmed, **Then** `POST /api/finance/billing-results/{resultId}/reopen` sends `requestId`, `expectedRevision`, `sourceCorrectionReference` and `reason`; the result is read again.

#### AC-S2-F27-013-03 (positive)

**Given** an invoice, the id of a recorded source correction, a signed whole-VND amount that is not zero and a reason, **When** "Ghi điều chỉnh" is confirmed, **Then** `POST /api/finance/invoices/{invoiceId}/adjustments` sends `requestId`, `expectedRevision` of the invoice, `sourceCorrectionReference`, `serviceMonth` equal to the invoice month, `deltaVnd` as typed and `reason`; the invoice and its adjustments are read again.

#### AC-S2-F27-013-04 (negative)

**Given** an amount or origin the server does not accept, or a newer revision, **When** the command is confirmed, **Then** `409 CORRECTION_CONFLICT` shows that the amount or origin does not match and nothing was posted; `409 REVISION_CONFLICT` reloads; `VALIDATION_FAILED` marks the form.

## Rules for all pages

- **FR-001** Money, prices and quantities are shown from the server's strings. The browser never adds, subtracts, rounds or converts them to a number; it only groups digits for display.
- **FR-002** Every command sends a `requestId` (UUID). The same id is sent again only for the same body after a lost answer or `CONCURRENT_RETRY`; any change to the input makes a new id.
- **FR-003** `revision` values are sent back as received in `expectedRevision`.
- **FR-004** Every page has loading, empty and error states. Unsafe requests use the shared client (CSRF); files are sent as raw bodies with their media type.
- **FR-005** Times are entered and shown in Vietnam time.
- **FR-006** Issued invoices are never edited. Corrections are adjustments.

## Success Criteria

- **SC-001** A Finance user goes from a chosen month to issued invoices on one page.
- **SC-002** Every amount on screen equals the string returned by the server.
- **SC-003** No command is applied twice by a double click or a retry.

## Contract and code differences

The controllers are what runs. Each item below needs an answer from the owner of S2-F15 before it is relied on; until then neither side is silently used where they conflict.

| ID | Contract (`contracts/`) | Code | Frontend proposal |
| --- | --- | --- | --- |
| D-01 | `ReplacementCreate`: `oldAssignmentId`, `oldFinalReadingId`, `newOpeningReadingId` | `assignmentId`; no reading ids, the two values come from the `REPLACEMENT` evidence file | US-011 follows the code, not built before the answer |
| D-02 | `AssignmentCreate.effectiveTo` is a date-time | null is accepted (field must be present) | send null for an open end |
| D-03 | assignment evidence kind not stated | only kind `REPLACEMENT` is accepted | send `REPLACEMENT` |
| D-04 | `METER_ASSIGNMENT_OVERLAP` | `METER_ASSIGNMENT_CONFLICT` | handle the code's name only after confirmation |
| D-05 | `IMPORT_NOT_READY`, `NEGATIVE_ADJUSTED_CHARGE`, `CLOCK_REGRESSION` | no controller or handler found emitting them | no special text; the generic error covers them |
| D-06 | not listed | `METER_IDENTITY_CONFLICT`, `METER_SOURCE_CONFLICT`, `PROTECTED_CHARGE_BASIS`, `EVIDENCE_CONFLICT` | texts added for them |
| D-07 | `TariffAmendmentCreate.action` includes `CORRECT_EFFECTIVE` | always `409 TARIFF_CONFLICT` | not offered |
| D-08 | `Batch` has `id`, `revision`, `ready`, `cases` | also `billingMonth`, `preparedAt`, `stale` | shown (US-006) |

## Assumptions

- The Finance route properties are on, as `application.yml` sets them.
- The student list shows Finance only student number, name and email; no list of residents of a month exists, so the user chooses the students.
- Invoice lines and batch lines give `roomId`; the room number comes from `GET /api/rooms/{id}`.

## Open items

| ID | Question | Proposed default | Owner |
| --- | --- | --- | --- |
| OPEN-FE-1 | The Finance contract is not marked AGREED, and D-01 to D-08 differ. May the frontend call the routes as the controllers define them? | Yes, as the code on `main` defines them; the lead confirms in writing | Frontend lead, S2-F15 owner |
| OPEN-FE-2 | How are students picked for a batch? No route lists the residents of a month; the limit is 250. | Search and tick, with "Chọn cả trang" (pages of 100) | Frontend lead |
| OPEN-FE-3 | `resultId` is in no batch, invoice or list answer; only `noChargeResultIds` of an issue give it. A source correction id can be read only from reading history. Manual adjustment and reopen (US-013) have no usable entry point, and reading corrections already post their effects. | Build US-013 last. **Answered** by record 36, D36-7: it is built. The reading history shows the source correction id; a no-charge result is linked from the issue answer. An issued result still has no link, because no answer gives its id. | Frontend lead, S2-F15 owner |
| OPEN-FE-4 | No list of imports or batches exists. | Keep the id in the address; a lost address means preparing or uploading again | Frontend lead |
| OPEN-FE-5 | A tariff cannot be set for a past month and billing needs an ended month. A demo on the real backend needs a tariff recorded before the month ends, or seeded data. | Record assignment and tariff during the current month and prepare it on the 1st of the next; otherwise demo with mocks | Frontend lead |
| OPEN-FE-6 | Evidence accepts only CSV, plain text or JSON, so a photo or PDF of a meter cannot be attached. | Accept these three types only | S2-F15 owner |
