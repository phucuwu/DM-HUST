# Feature Specification: S2-F28 Frontend invoices and payments

**Feature Branch**: `docs/fe-s2-f28-spec`

**Created**: 2026-12-31

**Status**: Approved by the frontend lead (G4 and G5), 2026-12-31, the user's message "Duyệt cả hai": the proposed defaults of OPEN-FE-1 to OPEN-FE-3 apply.

**Input**: WBS 2.07 on the frontend (2.07 is "Fullstack"): students read their invoices and report transfers; Finance Staff verify them, keep the exception list, correct postings and keep the receiving account.

**Governing documents**:

- Constitution, Principles I, VII, IX and X.
- Backend story source: `specs/016-s2-invoice-payments/spec.md`.
- Running contract: the controllers in `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api/`. `specs/016-s2-invoice-payments/contracts/` is a candidate offered for freeze (OPEN-FE-1). Where the two differ, see "Contract and code differences" and analysis.md.

No new business rule. Each story names the backend story it shows.

## Scope

**In**: student invoice list and detail, transfer instructions, payment claims (submit, withdraw, proof file); Finance claim queue, confirm and reject, receipt exceptions and bank extracts, posting correction, receiving account and QR.

**Out**: billing and Finance invoice pages (S2-F27); notices, reports and audit history (S2-F26), including `GET /api/me/payment-actions/{actionId}/invoices` for notice links; any backend change.

## Access

Student pages: role `STUDENT` with an active account and approved profile. Finance pages: role `FINANCE_STAFF` only, across all buildings. The backend enforces every permission and ownership.

## User Scenarios & Testing

### US-S2-F28-001 See my invoices (P1)

Shows US-S2-F16-001. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 1.2 Actors and access`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.1 View invoice and obtain transfer instructions`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 1.4 Payment and settlement states`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-04 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-195 |`

#### AC-S2-F28-001-01 (positive)

**Given** a student with an approved profile, **When** they open "Hóa đơn của tôi" (`/hoa-don`), **Then** `GET /api/me/invoices` (`page`, `size`, `sort=issuedAt,desc`) lists reference, issue date, due date, settlement in Vietnamese, amount due (`outstandingVnd`), credit when it is not "0", and "Quá hạn" when `overdue` is true; a row opens the invoice.

#### AC-S2-F28-001-02 (negative)

**Given** an account without the student role, or a `FORBIDDEN` answer, **When** it opens `/hoa-don`, **Then** the menu entry is absent for a non-student, the page shows the forbidden state and no amount is shown.

#### AC-S2-F28-001-03 (negative)

**Given** a `503 PAYMENT_BALANCE_UNAVAILABLE` answer, **When** the list is loaded, **Then** the page says that balances cannot be shown now and offers "Thử lại"; it shows no row and does not say that there is no invoice.

### US-S2-F28-002 Read one invoice and its payment history (P1)

Shows US-S2-F16-001. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.1 View invoice and obtain transfer instructions`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 1.4 Payment and settlement states`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.4 Resolve a rejected claim or incorrect posting`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-04 |`

#### AC-S2-F28-002-01 (positive)

**Given** an own invoice, **When** `/hoa-don/:id` is opened, **Then** `GET /api/me/invoices/{id}` shows the amounts (`originalVnd`, `adjustedVnd`, `netConfirmedVnd`, `outstandingVnd`, `creditVnd`), the lines and adjustments, the postings (`CONFIRM` "Đã ghi nhận", `REVERSAL` "Đã đảo", `CORRECTED_POSTING` "Ghi nhận lại", each with `deltaVnd` as sent) and the claims with status, reported values and, when present, the reason; "Chờ xác nhận" is shown apart from confirmed money.

#### AC-S2-F28-002-02 (negative)

**Given** an unknown or another student's id, **When** the address is opened, **Then** `404 PAYMENT_RESOURCE_NOT_FOUND` shows the not-found state.

### US-S2-F28-003 See how to transfer (P1)

Shows US-S2-F16-002. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.1 View invoice and obtain transfer instructions`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q02 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 1.4 Payment and settlement states`

#### AC-S2-F28-003-01 (positive)

**Given** an invoice whose instructions are `AVAILABLE`, **When** the block "Chuyển khoản" is shown, **Then** `GET /api/me/invoices/{id}/transfer-instructions` gives bank, beneficiary, account number, transfer content (`invoiceReference`) and suggested amount (`suggestedVnd`) with copy buttons, the QR image from `qrPngBase64`, and the notes that the QR holds no amount or content and that one transfer covers one invoice.

#### AC-S2-F28-003-02 (positive)

**Given** the state `TEXT_ONLY`, **When** the block is shown, **Then** the same text fields are shown without an image.

#### AC-S2-F28-003-03 (negative)

**Given** the state `DESTINATION_UNAVAILABLE` or `SETTLED`, **When** the block is shown, **Then** no account and no QR are shown; the page says that the instructions are not available yet, or that nothing is due, and the history and "Báo đã chuyển khoản" stay.

### US-S2-F28-004 Report a transfer (P1)

Shows US-S2-F16-003. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.2 Submit or withdraw evidence of a transfer`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.4 Resolve a rejected claim or incorrect posting`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q01 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-195 |`

#### AC-S2-F28-004-01 (positive)

**Given** the form "Báo đã chuyển khoản" with date, amount, bank reference and one JPEG, PNG or PDF file of at most 5 242 880 bytes, **When** it is sent, **Then** `POST /api/me/invoices/{id}/payment-claims` sends multipart with exactly `requestId`, `reportedDate`, `reportedAmountVnd`, `reportedReference` and `evidence`; the invoice is read again and shows the claim "Chờ xác nhận". No amount of the invoice changes on the client.

#### AC-S2-F28-004-02 (negative)

**Given** a missing field, an amount that is not a whole number above zero, or a file of another type or over the limit, **When** the form is sent, **Then** the field is marked and no request is sent. `INVALID_CONTENT` (400), `TOO_LARGE` (413), `UNSUPPORTED_MEDIA` (415) and `VALIDATION_FAILED` keep the typed values.

#### AC-S2-F28-004-03 (positive)

**Given** a claim that is `REJECTED` or `WITHDRAWN`, **When** "Gửi lại" is chosen and the form sent, **Then** the request also carries `priorClaimId`; `409 PAYMENT_CLAIM_STATE_CONFLICT` reloads the invoice.

#### AC-S2-F28-004-04 (negative)

**Given** a send whose answer was lost, **When** the same values and file are sent again, **Then** the same `requestId` is used; a changed value or file gets a new one.

### US-S2-F28-005 Withdraw a claim and get my file back (P2)

Shows US-S2-F16-003. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.2 Submit or withdraw evidence of a transfer`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q01 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-04 |`

#### AC-S2-F28-005-01 (positive)

**Given** a `PENDING` claim, **When** "Rút báo cáo" is confirmed, **Then** `POST /api/me/payment-claims/{id}/withdraw` sends `requestId` and the invoice is read again; the dialog says that money already sent is not affected.

#### AC-S2-F28-005-02 (negative)

**Given** a claim decided in the meantime, **When** the withdrawal is confirmed, **Then** `409 PAYMENT_CLAIM_STATE_CONFLICT` says that the claim is no longer pending and reloads the invoice; claims that are not `PENDING` have no withdraw button.

#### AC-S2-F28-005-03 (positive)

**Given** any of my claims, **When** "Tải chứng từ" is pressed, **Then** `GET /api/me/payment-claims/{id}/evidence` is saved as a file and never rendered in the page.

### US-S2-F28-006 Review the claim queue (P1)

Shows US-S2-F16-004. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 1.2 Actors and access`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.3 Verify receipt and confirm payment`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q03 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-04 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-49 |`

#### AC-S2-F28-006-01 (positive)

**Given** a Finance user on "Xác nhận thanh toán" (`/tai-chinh/thanh-toan`), **When** the page loads, **Then** `GET /api/finance/payment-claims` (`page`, `size`, `sort=submittedAt,asc`) lists pending claims; a row opens a panel with the reported values and, from `GET /api/finance/invoices/{invoiceId}` and `GET /api/students/{studentAccountId}`, the invoice reference, outstanding amount and student.

#### AC-S2-F28-006-02 (positive)

**Given** the panel of a claim, **When** "Tải chứng từ" is pressed, **Then** `GET /api/finance/payment-claims/{id}/evidence` is saved as a file and never rendered in the page.

#### AC-S2-F28-006-03 (negative)

**Given** an account without `FINANCE_STAFF`, `SYSTEM_ADMINISTRATOR` included, **When** it opens a payment page under `/tai-chinh`, **Then** the menu has no payment entry, the forbidden state is shown and no `/api/finance/` request is sent.

### US-S2-F28-007 Reject a claim (P1)

Shows US-S2-F16-004. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.3 Verify receipt and confirm payment`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.4 Resolve a rejected claim or incorrect posting`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q04 |`

#### AC-S2-F28-007-01 (positive)

**Given** a pending claim and a typed reason, **When** "Từ chối" is confirmed, **Then** `POST /api/finance/payment-claims/{id}/reject` sends `requestId` and `reason`; the row leaves the queue after it is read again.

#### AC-S2-F28-007-02 (negative)

**Given** an empty reason, or a claim no longer pending, **When** the rejection is sent, **Then** an empty reason is refused before any request; `409 PAYMENT_CLAIM_STATE_CONFLICT` says that the claim was already decided or withdrawn and reloads the queue.

### US-S2-F28-008 Confirm a claim against the bank receipt (P1)

Shows US-S2-F16-004. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.3 Verify receipt and confirm payment`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q02 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q04 |`
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md`, literal `| BR-AUTH-49 |`

#### AC-S2-F28-008-01 (positive)

**Given** the confirm form with receiving account, bank transaction code, received date, optional time, actual amount and the bank extract PDF of at most 5 000 000 bytes, **When** it is confirmed, **Then** `POST /api/finance/payment-claims/{id}/confirm` sends multipart with `requestId`, `receivingAccountId`, `canonicalBankId`, `receivedDate`, `receivedAt` only when filled, `creditedCurrency=VND`, `creditedAmountVnd` and `bankExtract`; the panel shows "Đã ghi nhận" with `receiptId` and the posting code `activePostingId`, and the queue is read again. Nothing is prefilled from the student's values.

#### AC-S2-F28-008-02 (positive)

**Given** an open exception with a `receiptId` and kind `UNCLAIMED` or `REVERSED`, **When** it is chosen for the claim and confirmed, **Then** the same route sends JSON with only `requestId` and `exceptionId`.

#### AC-S2-F28-008-03 (positive)

**Given** an open exception of another kind except `SPLIT`, **When** it is chosen and the form is confirmed with an extract, **Then** the multipart request also carries `exceptionId`.

#### AC-S2-F28-008-04 (negative)

**Given** a receipt that cannot be posted, **When** the claim is confirmed, **Then** `409 RECEIPT_POSTING_CONFLICT` says that the receipt or claim cannot be confirmed and that nothing was posted; input stays and the queue is read again. No other invoice is named.

#### AC-S2-F28-008-05 (negative)

**Given** a wrong amount or date, or a wrong file, **When** the form is sent, **Then** the field is marked before any request; `VALIDATION_FAILED`, `INVALID_CONTENT`, `TOO_LARGE` and `UNSUPPORTED_MEDIA` keep the input.

### US-S2-F28-009 Keep the exception list of bank receipts (P2)

Shows US-S2-F16-004. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.3 Verify receipt and confirm payment`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.4 Resolve a rejected claim or incorrect posting`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q04 |`

#### AC-S2-F28-009-01 (positive)

**Given** "Giao dịch cần xử lý" (`/tai-chinh/giao-dich`), **When** the page loads, **Then** `GET /api/finance/receipt-exceptions` (`page`, `size`, `sort=openedAt,desc`) lists time, kind in Vietnamese, reason, and the claim and receipt codes when present.

#### AC-S2-F28-009-02 (positive)

**Given** a kind (`UNCLAIMED`, `AMBIGUOUS`, `SPLIT`, `UNVERIFIED_ID`, `UNVERIFIED_AMOUNT`), a reason, the extract PDF and any known facts, **When** "Ghi nhận giao dịch" is saved, **Then** `POST /api/finance/receipt-exceptions` sends multipart with `requestId`, `kind`, `reason`, `bankExtract` and only the filled fields (`claimId`, `receivingAccountId`, `receivedDate`, `receivedAt`, `canonicalBankId`, `creditedCurrency`, `creditedAmount`); the list is read again and the page says that no invoice changed.

#### AC-S2-F28-009-03 (positive)

**Given** a row with a `receiptId`, **When** "Tải sao kê" is pressed, **Then** `GET /api/finance/receipts/{id}/bank-evidence` is saved as a file.

#### AC-S2-F28-009-04 (negative)

**Given** a receipt already recorded, or a refused file, **When** the form is saved, **Then** `409 RECEIPT_POSTING_CONFLICT`, `INVALID_CONTENT`, `TOO_LARGE`, `UNSUPPORTED_MEDIA` or `VALIDATION_FAILED` is shown and the input stays.

### US-S2-F28-010 Correct a wrong posting (P2)

Shows US-S2-F16-005. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.4 Resolve a rejected claim or incorrect posting`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q03 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q04 |`

#### AC-S2-F28-010-01 (positive)

**Given** a posting code (from the confirm result or typed from the audit history) and a reason, without a target, **When** "Đính chính" is confirmed, **Then** `POST /api/finance/postings/{id}/correct` sends `requestId` and `reason`; the result says that the posting was reversed and that the receipt is on the exception list, which is read again.

#### AC-S2-F28-010-02 (positive)

**Given** a target chosen among pending claims of another invoice, **When** the correction is confirmed, **Then** the body also carries `targetClaimId`; when `correctedPostingId` is present the result says that the money was moved.

#### AC-S2-F28-010-03 (negative)

**Given** a target that was chosen but an answer without `correctedPostingId`, **When** the result is shown, **Then** it says clearly that the posting was only reversed and the money was not moved.

#### AC-S2-F28-010-04 (negative)

**Given** an unknown code, a posting already corrected, or a service failure, **When** the correction is sent, **Then** `404 PAYMENT_RESOURCE_NOT_FOUND`, `409 RECEIPT_POSTING_CONFLICT` or `503 PAYMENT_POSTING_UNAVAILABLE` is shown; nothing is retried by itself.

### US-S2-F28-011 Manage the receiving account (P1)

Shows US-S2-F16-002. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.1 View invoice and obtain transfer instructions`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 1.2 Actors and access`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q02 |`

#### AC-S2-F28-011-01 (positive)

**Given** "Tài khoản nhận tiền" (`/tai-chinh/tai-khoan-nhan`), **When** the page loads, **Then** `GET /api/finance/receiving-instructions` (`sort=effectiveFrom,desc`) lists bank, beneficiary, account number, effective from and until in Vietnam time, and reason.

#### AC-S2-F28-011-02 (positive)

**Given** bank, beneficiary, account number, a future effective time and a reason, **When** the change is confirmed, **Then** `POST /api/finance/receiving-instructions` sends those fields, `requestId` and `expectedCurrentVersionId` (the `id` of the newest version, `null` when there is none); the list is read again.

#### AC-S2-F28-011-03 (negative)

**Given** a list that changed, or a time that is past or not after the newest version, **When** the change is sent, **Then** `409 RECEIVING_INSTRUCTION_CONFLICT` is shown, the list is read again and the typed values stay.

### US-S2-F28-012 Attach the QR image (P2)

Shows US-S2-F16-002. WBS 2.07. Sources:

- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, literal `2,2.07,`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `### 2.1 View invoice and obtain transfer instructions`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| PAY-Q02 |`
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md`, literal `| BA decision: BR-S2-PAY-02 |`

#### AC-S2-F28-012-01 (positive)

**Given** a version and a PNG or JPEG of the bank's own MB Bank QR of at most 5 242 880 bytes, **When** "Tải QR" is confirmed, **Then** `PUT /api/finance/receiving-instructions/{versionId}/qr` sends multipart with exactly `requestId` and `qr`; the page says that the QR is attached.

#### AC-S2-F28-012-02 (negative)

**Given** a version that already has a QR, or an image that does not match the account, **When** it is sent, **Then** `409 RECEIVING_QR_CONFLICT` says that this version already has a QR and that a new one needs a new version; `INVALID_CONTENT`, `TOO_LARGE` and `UNSUPPORTED_MEDIA` say why the image is refused.

## Rules for all pages

- Money strings are shown as sent: `formatVndText` only groups digits. The client never adds, subtracts, compares or converts them.
- Every command carries a `requestId`; it is kept for the same values and files and renewed when they change. Nothing is retried by itself; buttons are disabled while sending.
- Multipart bodies carry only the listed parts, once each.
- Files are saved, never rendered; no file, reference or account number is logged or put in an address.
- Loading, empty and error states on every page; texts in Vietnamese and English.
- A form sends times as instants and shows Vietnam time.

## Success Criteria

- A student can go from the invoice list to a submitted claim without leaving the invoice page.
- A Finance user can confirm that claim, and the student then sees the posting.
- All ACs have a passing test named with its ID.

## Contract and code differences

The paths, methods and request fields of the candidate match the controllers. What the screens must know is listed here; details are in analysis.md.

| ID | Difference or limit | Effect |
| --- | --- | --- |
| D-01 | The handoff table lacks the QR upload and payment-action routes; the OpenAPI file has both. | The OpenAPI file and the code are followed. |
| D-02 | The Finance invoice read gives no postings, and no route searches them. | Posting code comes from the confirm result or is typed (OPEN-FE-2). |
| D-03 | A receiving version does not say whether it has a QR, and Finance has no route to read it. | OPEN-FE-3. |
| D-04 | A correction whose target is missing or no longer pending still reverses, without an error. | AC-S2-F28-010-03. |
| D-05 | Finance can read only pending claims, and only from the queue. | The decision is shown from the command answer; no claim detail address. |
| D-06 | A new receiving version must start at or after the server's time and after the newest one. | No "effective now"; the form proposes a time a few minutes ahead. |
| D-07 | An exception row has no amount, date or bank code, and closes only by confirming a claim. | The list shows only the fields it has; no "close" action. |

## Assumptions

- `FINANCE_ROLES`, `formatVndText` and the `requestId` hook come from S2-F27; if its first phase is not merged, Phase 1 here adds them.
- The student invoice has no billing month; it is identified by its reference and dates.
- The backend sends a charge line's kind (`RENT`, `ELECTRICITY`, `WATER`) as its label; the page shows the kind's name in the chosen language. Any other label, and adjustment reasons, are shown as sent.
- A lost session, CSRF and forced password change are handled by the existing shell.

## Open items

| ID | Question | Proposed default | Owner |
| --- | --- | --- | --- |
| OPEN-FE-1 | The payment contract is not marked AGREED (Principle X). | Build on the code of this branch; recheck after it merges. | Frontend lead |
| OPEN-FE-2 | How does Finance find the posting to correct later (D-02)? | Button on the confirm result, and a field for the code shown by the audit history (S2-F26). | Frontend lead |
| OPEN-FE-3 | The screen cannot know whether a version has a QR (D-03). | Offer "Tải QR" on versions that have not ended and show the conflict message. | Frontend lead |
