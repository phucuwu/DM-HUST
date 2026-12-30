# Feature Specification: S2-F26 Frontend notices, debt report and audit history

**Feature Branch**: `docs/fe-s2-remaining-specs`

**Created**: 2026-12-31

**Status**: Approved by the frontend lead (G4 and G5), 2026-12-31, the user's message "Duyệt cả ba": the proposed defaults of the open items owned by the frontend lead apply. Items of other owners stay open until they answer; the frontend follows the code on `main` meanwhile.

**Input**: WBS 2.08 on the frontend: students read their notices and set their email preference; staff retry failed notice emails, Finance Staff read and export the debt report, and staff review the change history.

**Governing documents**:

- Constitution, Principles I, VII, IX and X.
- Contract consumed: `specs/017-s2-notifications-reports/contracts/http-api.md`. It is marked PROPOSAL, not AGREED (OPEN-FE-1).
- Backend: the controllers of `modules/notification/api`. Routes and fields below were compared with them; differences are in [analysis.md](./analysis.md).
- Depends on S1-F06 (client, session, shell), the shared pieces of S1-F07 to S1-F09 and S1-F11 (languages). Notice links go to pages of S2-F18 and S2-F24.

No new business rule. Each story names the backend story it shows. `[NOT]` is `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md`; `[WBS]` is `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`.

## Scope

**In**: own notices with unread count, open and mark read; own business-email preference; the failed-email queue and retry; the debt report and its CSV; the audit history.

**Out**: creating or deleting notices; reminders and delivery runs (backend jobs); student invoice and payment pages (WBS 2.07); reading an audit entry by id (no route); account audit.

## Access

| Page | Who | Operation |
| --- | --- | --- |
| "Thông báo" | `STUDENT` with an approved profile | own records |
| "Thư gửi lỗi" | `ACCOMMODATION_STAFF`, `FINANCE_STAFF` | `ACCOMMODATION_NOTICE_FAILURE_MANAGE`, `FINANCE_NOTICE_FAILURE_MANAGE` |
| "Báo cáo công nợ" | `FINANCE_STAFF` | `FINANCE_DEBT_REPORT_READ`, `FINANCE_DEBT_REPORT_EXPORT` |
| "Lịch sử thay đổi" | `ACCOMMODATION_STAFF`, `FINANCE_STAFF` | `ACCOMMODATION_AUDIT_READ`, `FINANCE_AUDIT_READ` |

Grants are those of `OperationPermissions`. The backend checks every call; hiding a menu entry is a convenience only.

## User Scenarios & Testing

### US-S2-F26-001 See my notices and how many are unread (P1)

Shows US-S2-F17-002. **Sources**: [WBS] `2,2.08,` · [NOT] `### 2.2 Create, read and recover notices` · [NOT] `| BA decision: BR-S2-NOT-02 |`

##### AC-S2-F26-001-01 (positive)

**Given** a student with an approved profile, **When** they open "Thông báo", **Then** `GET /api/me/notices?page&size` lists their notices, newest first, with paging: the text for the kind, the creation time and whether it is read. Without any notice, the page says that there is none.

##### AC-S2-F26-001-02 (positive)

**Given** such a student anywhere in the app, **When** the shell loads and then every 60 seconds while the tab is visible, **Then** `GET /api/me/notices?page=0&size=1` is sent with `X-Background-Request: true` and the "Thông báo" menu entry shows `unreadCount`. At zero no number shows.

##### AC-S2-F26-001-03 (negative)

**Given** a failed list request, **When** "Thông báo" is shown, **Then** an error with a retry button shows, not an empty list. A failed count request shows no number and no error.

##### AC-S2-F26-001-04 (negative)

**Given** a staff account, or a student whose profile is not approved, **When** they use the app, **Then** there is no "Thông báo" entry and `/api/me/notices` is not requested. A staff account that opens the address sees the forbidden page.

### US-S2-F26-002 Open a notice and mark it read (P1)

Shows US-S2-F17-002. **Sources**: [WBS] `2,2.08,` · [NOT] `### 2.2 Create, read and recover notices` · [NOT] `| BA decision: BR-S2-NOT-02 |`

##### AC-S2-F26-002-01 (positive)

**Given** a notice whose record has a page, **When** the student opens it, **Then** `POST /api/me/notices/{noticeId}/open` is sent and the app goes to the page for the returned `recordType` and `recordRef` (plan.md, notice targets). The count is read again.

##### AC-S2-F26-002-02 (positive)

**Given** an unread notice, **When** the student chooses "Đánh dấu đã đọc", **Then** `POST /api/me/notices/{noticeId}/read` is sent, and the notice and the count show it as read.

##### AC-S2-F26-002-03 (positive)

**Given** a notice whose `recordType` has no page, **When** the student opens it, **Then** it is marked read through the same open request, the student stays on the list and a text says that the record has no page yet, with its reference.

##### AC-S2-F26-002-04 (negative)

**Given** a notice that no longer exists or is not the caller's, **When** open or mark read answers `NOT_FOUND`, **Then** a "not found" message shows and the list and count are read again. No link is followed.

### US-S2-F26-003 Choose whether to get business emails (P2)

Shows US-S2-F17-003. **Sources**: [WBS] `2,2.08,` · [NOT] `| NOT-Q02 |` · [NOT] `| A student opts out of business emails before an eligible reminder. |`

##### AC-S2-F26-003-01 (positive)

**Given** a student on "Thông báo", **When** the page loads, **Then** `GET /api/me/notification-preference` sets the "Nhận email thông báo" switch from `businessEmails`. A text says that in-app notices are always kept and that account emails such as password recovery are not affected.

##### AC-S2-F26-003-02 (positive)

**Given** the loaded switch, **When** the student changes it, **Then** `PUT /api/me/notification-preference` is sent with a boolean `businessEmails` and the switch shows the returned value with a saved message.

##### AC-S2-F26-003-03 (negative)

**Given** a change, **When** it fails with `VALIDATION_FAILED`, `FORBIDDEN` or no network, **Then** the switch keeps the stored value and the error shows. While the preference is not loaded, the switch cannot be used.

### US-S2-F26-004 See my team's failed notice emails (P2)

Shows US-S2-F17-005. **Sources**: [WBS] `2,2.08,` · [NOT] `### 2.2 Create, read and recover notices` · [NOT] `| An enabled channel exhausts three delivery attempts. |`

##### AC-S2-F26-004-01 (positive)

**Given** Finance Staff or Accommodation Staff, **When** they open "Thư gửi lỗi", **Then** `GET /api/notice-failures?team&page&size` is sent with `team` `FINANCE` or `ACCOMMODATION` for their role and lists, in the returned order, the notice kind, record type and reference, attempts, last error class and failure time. No email address shows. An empty queue says so.

##### AC-S2-F26-004-02 (positive)

**Given** an account with both roles, **When** they switch team, **Then** the other `team` is requested from page 0.

##### AC-S2-F26-004-03 (negative)

**Given** an account with neither role, **When** it opens the address, **Then** the forbidden page shows and nothing is requested. A `FORBIDDEN` or `VALIDATION_FAILED` answer shows its message, not an empty queue.

### US-S2-F26-005 Retry a failed email (P2)

Shows US-S2-F17-005. **Sources**: [WBS] `2,2.08,` · [NOT] `| An enabled channel exhausts three delivery attempts. |` · [NOT] `### 1.2 Actors and access`

##### AC-S2-F26-005-01 (positive)

**Given** a listed failure, **When** staff confirm "Gửi lại", **Then** `POST /api/notice-failures/{deliveryId}/retry` is sent once, the answer `PENDING` says that the email waits for the next run, and the queue is read again.

##### AC-S2-F26-005-02 (positive)

**Given** a delivery that is no longer failed, **When** the retry answers `SENT`, `PENDING` or `SUPPRESSED` or `FAILED`, **Then** the message for that status shows and the queue is read again.

##### AC-S2-F26-005-03 (negative)

**Given** a retry, **When** it answers `NOT_FOUND` or `FORBIDDEN`, or the network fails, **Then** the message shows, the queue is read again and nothing is retried by itself. While a retry runs, the button cannot be pressed again.

### US-S2-F26-006 Read the debt report (P1)

Shows US-S2-F17-006. **Sources**: [WBS] `2,2.08,` · [NOT] `### 2.3 Generate, reconcile and export a debt report` · [NOT] `| NOT-Q03 |`

##### AC-S2-F26-006-01 (positive)

**Given** Finance Staff, **When** they open "Báo cáo công nợ", **Then** `GET /api/finance/debt-report` shows the report time (`reference`, Vietnam time), the totals `outstanding`, `overdue` and `credit`, and the rows with every field of the contract, amounts in VND. No rows gives an empty state.

##### AC-S2-F26-006-02 (positive)

**Given** a shown report, **When** staff set a report time, billing month, balance status or a row's student, **Then** the request carries `reference`, `billingMonth`, `status`, `studentId` (the row's `studentAccountId`) and page 0. A change of page keeps the same `reference` and filters.

##### AC-S2-F26-006-03 (positive)

**Given** a report with `flags`, **When** it is shown, **Then** a warning lists each flag (the invoice or the whole report, incomplete or unreconciled, with its reasons) and says that totals are not reliable and no CSV can be made. A student without a label shows the account id.

##### AC-S2-F26-006-04 (negative)

**Given** the report page, **When** the backend answers `VALIDATION_FAILED` (report time in the future), **Then** the error shows at the filters and no older result is presented as the answer. A role other than `FINANCE_STAFF` gets no menu entry and the forbidden page.

### US-S2-F26-007 Export the report as CSV (P1)

Shows US-S2-F17-007. **Sources**: [WBS] `2,2.08,` · [NOT] `### 2.3 Generate, reconcile and export a debt report` · [NOT] `| Staff loses report scope after opening a report. |`

##### AC-S2-F26-007-01 (positive)

**Given** a shown report without flags, **When** staff choose "Xuất CSV", **Then** `GET /api/finance/debt-report.csv` is sent with the shown `reference`, filters and `resultFingerprint` as `fingerprint`, and the file is saved, not opened in the page.

##### AC-S2-F26-007-02 (negative)

**Given** an export, **When** it answers `REPORT_CHANGED`, **Then** the message asks to load the report again, offers that action (same filters) and saves no file.

##### AC-S2-F26-007-03 (negative)

**Given** a report with flags, **When** it is shown, **Then** "Xuất CSV" is disabled with the reason. **When** an export answers `REPORT_INCOMPLETE`, `FORBIDDEN` or `VALIDATION_FAILED`, or fails on the network, **Then** its message shows and no file is saved.

### US-S2-F26-008 Review the history of sensitive changes (P2)

Shows US-S2-F17-008. **Sources**: [WBS] `2,2.08,` · [NOT] `### 2.4 Review the trail of sensitive changes` · [NOT] `| NOT-Q04 |`

##### AC-S2-F26-008-01 (positive)

**Given** Finance Staff or Accommodation Staff, **When** they open "Lịch sử thay đổi", **Then** `GET /api/audit-history` is sent with their `domain` (`FINANCE` or `ACCOMMODATION`; an account with both chooses) and lists, newest first: recorded and effective time, event type, record type and reference, actor role, reason, the values before and after, and whether it corrects or is corrected by another entry.

##### AC-S2-F26-008-02 (positive)

**Given** the filters, **When** staff apply `recordType`, `recordRef`, `eventType`, `actorId`, `from` or `to`, **Then** the request carries them and starts without `cursor`. While `nextCursor` is set, "Xem thêm" sends it and appends the entries, even when a page held none.

##### AC-S2-F26-008-03 (positive)

**Given** a search with `recordType` and `recordRef` that returns `gaps`, **When** it is shown, **Then** each gap says which outcome, at what time, has no audit entry. Gaps show once, not per page.

##### AC-S2-F26-008-04 (negative)

**Given** the page, **When** a search answers `VALIDATION_FAILED` or `FORBIDDEN`, or fails, **Then** the message shows and no earlier result is presented as the answer. An account with neither role gets no menu entry and the forbidden page.

## Requirements

- **FR-001** Only the routes named above are called, with the field names, enums and codes of the contract and controllers.
- **FR-002** Background requests carry `X-Background-Request: true`; no request the user did not start is sent without it (AC-S1-F06-005-05).
- **FR-003** Every text is in Vietnamese and English; no error shows as a bare code.
- **FR-004** Times show in Vietnam time, amounts in whole VND.
- **FR-005** Every page has loading, empty and error states.

## Success Criteria

- **SC-001** A student sees that something is new without opening any page, and reaches the related page in two actions.
- **SC-002** Finance Staff can go from the menu to a saved CSV in at most two actions when the report has no flags.
- **SC-003** Every refusal above gives a message that says what to do next.
- **SC-004** An open tab left alone does not keep the session alive.

## Open items

| ID | Item | Proposal | Owner |
| --- | --- | --- | --- |
| OPEN-FE-1 | The contract `http-api.md` of S2-F17 says PROPOSAL, and Principle X allows only AGREED operations. It also leaves fields of the code unnamed (analysis.md, D1 to D6). | The frontend lead confirms the shapes of the controllers in writing, and the contract is updated in its own change | Frontend lead, A |
| OPEN-FE-2 | No page for a notice of an invoice, adjustment or payment (WBS 2.07 pages have no spec). | Keep the notice on the list (AC-S2-F26-002-03); link later | Frontend lead |
| OPEN-FE-3 | No route reads an appeal or a cancellation request by id. | Appeal notices go to "Hồ sơ đăng ký", request notices to "Phòng của tôi" | B, D |
| OPEN-FE-4 | Audit entries give the actor only as an account id and a role; changes are raw keys and values; flag and coverage reasons are codes with no agreed texts. | Show role, id, keys and codes as returned, translate only the known notice kinds and record types | Frontend lead |
| OPEN-FE-5 | The report filter `studentId` is an account id, which staff do not know. | Filter by choosing a student on a row; no search field | Frontend lead |

## Assumptions

- The debt report routes exist only when `dms.notification.debt-report.enabled` is `true` (it is in `application.yml`).
- One balance status is chosen at a time (`OUTSTANDING` by default, `SETTLED`, `CREDIT`, `ALL`), although the route accepts several.
- The 60 second interval is a client choice; no source sets one.
- Notices older than 12 months are deleted by the backend; the page does not mention them.
