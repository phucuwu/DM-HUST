# Feature Specification: S2-F15 Metering, Monthly Billing and Debt

## Current implementation execution — 2026-12-08

Actual current-user authorization is recorded verbatim in [implementation-authorization.md](implementation-authorization.md), `## Actual user decision`, and linked as approval_ref for F15. Do not ask for the same permission again or attribute a lead/A/D role to the user. Pure-domain implementation has started: see [implementation-progress.md](implementation-progress.md), real code/test registry links and execution tasks T143–T149. Earlier P08 wait-for-authorization/zero-code statements are historical where superseded. Original whole-workflow ACs remain unimplemented; missing producers, shared catalog/actor guard, schema integration and real HTTP/PG/CI evidence remain actual dependencies. No source-lock or other-owner code is changed.


## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 current baseline — 2026-12-08

Current contract offer: **p07-upstream-1**. [upstream-reconciliation.md](upstream-reconciliation.md) records the reviewed main/pending-PR provenance, counterexamples and explicit refinement of two unaccepted blocked draft ACs. [questions-before-implementation.md](questions-before-implementation.md) is the current external-action list. The P06/P05 baseline paragraphs below are historical; their unsupported-S2/source-set/S3 blockers are superseded. All original IDs/statuses remain; the five user selections remain verbatim. No pending PR delivery, human approval or runtime implementation is inferred.

## Historical P06 concrete resolution baseline

The user explicitly delegates choosing/applying engineering solutions; [engineering-resolutions.md](engineering-resolutions.md) answers all63 remaining questions with concrete limits and protocols. Current contract revision **p06-concrete-1** supersedes P03/P05 draft details. Earlier R01–R10 issue tables and unresolved-value prose are historical input, not the current C-owned choices. Four real external actions E01–E04 remain: authorized source/checker/gate work, actual producers/global adoption, actual consumer/shared review, real storage provisioning. No fake approvals, owner delivery, ready status or implementation is inferred; existing AC IDs/statuses/GWT/source/BR links stay intact.


## Historical P05 refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**Feature directory**: `specs/015-s2-metering-billing`

**Feature ID / WBS**: `S2-F15` / `2.06`

**Feature branch**: `feat/s2-metering-billing` (created from the audited HEAD for the P01 commit at the user's request)

**Created**: 2026-12-02

**Status**: User-confirmed design directions; implementation admission remains blocked by concrete residuals and external gates. Historical draft/blocked AC statuses retained; no blanket implementation-spec approval inferred.

**2026-12-31, [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md):** the PO accepted the 33 remaining ACs and the BA confirmed BR-RT-04 and BR-S2-PAY-02 (both through A). 41 ACs are `implemented`, 8 `in_progress` and 010-03 is `deferred`.

**2026-12-30, [record 30](../../backend/docs/reviews/sprint2/30-approval-record-s2-f15.md):** the BA (through A) confirmed BR-RT-01, BR-S2-NOT-01 and BR-S2-NOT-02, so 003-03, 010-02 and 010-04 are `ready` too: 16 ACs `ready` in all.

**2026-12-31, evidence reconciliation:** the 16 ACs with an accepted wording (records 29 and 30) are `implemented`: their code and linked tests cover the whole scenario. 33 stay `blocked` until a human accepts their wording; 010-03 stays `deferred`.

**2026-12-30, [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md):** 13 ACs are `ready` (001-01, 001-02, 001-03, 001-05, 002-01 to 002-07, 003-01, 010-01), 010-03 is `deferred`, and 003-03, 010-02 and 010-04 wait only for the BA to confirm their draft BRs. The other ACs stay `blocked`. The record also agrees the readiness query (except R-5), obligation guard, receipt posting, batch and audit contracts, and decides Q-5 (no database cardinality constraint), Q-6 (B, no review note) and ROLL-1 (rollover correction in Sprint 2).

**Audited HEAD**: `add93b272a0335ba1fd634bdfb4722e650742929`

**Input**: Member C backend-only brief and P01 request after P00. Derive backend US/AC, review findings and proposed registry additions only. No Java, migration or frontend work.

BA approval recorded on 2026-11-29 in version 0.2 BSPs is business-process provenance. It does not approve these newly derived US/AC, API contracts, schema or module choices. Every draft needs human specification review; blocked criteria additionally need their named blocker resolved. No ready/implemented/PASS status or approval reference is fabricated.

## Clarifications

### Session 2026-12-02

Decision provenance: the current human user selected the proposals recorded below on 2026-12-02 (Asia/Saigon). No name or lead/BA role has been asserted. Answers are preserved verbatim; selecting a proposal for lead review is not implementation-spec or lead approval. Affected ACs retain their existing draft/blocked statuses.

- Q: Bạn chọn phương án làm tròn tiền nào để đưa vào đề xuất trình lead? → A: A — Đề xuất tiền cuối cùng là số nguyên VND; 0,5 đồng làm tròn lên. Tiền phòng: làm tròn tổng, lấy phần nguyên từng đoạn rồi chia đồng dư theo phần lẻ giảm dần, bằng nhau ưu tiên đoạn sớm hơn. Điện/nước: làm tròn tổng tiền phòng, chia theo số đêm, phân đồng dư theo phần lẻ giảm dần; bằng nhau ưu tiên UUID student.account_id tăng dần. Test: chia 100.000 cho ba người bằng số đêm, nhiều đoạn thuê, đổi mã sinh viên vẫn cho cùng kết quả. C + lead cần review.

- Q: Nếu đang phát hành một đợt hóa đơn mà có lỗi kỹ thuật, bạn muốn những hóa đơn mới trong đợt đó xuất hiện theo cách nào? → A: A — Cả đợt cùng hoàn tất hoặc không có kết quả mới nào được ghi nhận: lỗi giữa chừng thì rollback hóa đơn mới, kết quả không phát sinh phí và bản ghi sự kiện của đợt. Giữ nguyên kết quả đã có từ trước; chạy lại an toàn. Gửi thông báo thực tế có thể retry sau khi đợt đã commit. Nguồn: BIL §2.3, NOT §2.2. Test: lỗi ở sinh viên thứ hai không để lại hóa đơn mới của người thứ nhất; mất response rồi chạy lại không trùng. C + lead cần review.

- Q: Bạn muốn đề xuất chốt chỉ số điện/nước ở thời điểm nào để xác định đủ dữ liệu cho tháng tính tiền? → A: A — Đề xuất mốc mở là 00:00 ngày đầu tháng, mốc đóng là 00:00 ngày đầu tháng sau, theo giờ Việt Nam. Phải có bằng chứng chỉ số bao phủ đúng các mốc, kể cả các đoạn thay công tơ. Ghi nhận dữ liệu muộn vẫn giữ giờ quan sát thật; thiếu mốc thì chặn phần tính tiền liên quan, không tự nội suy hay coi là 0. Test: chốt đúng mốc, lệch mốc một phút, thiếu chỉ số mở và thay công tơ giữa kỳ. C + lead cần review.

- Q: Với mỗi phòng, bạn muốn đề xuất cho phép bao nhiêu công tơ cùng hoạt động cho cùng một loại tiện ích tại một thời điểm? → A: A — Tối đa một công tơ điện và một công tơ nước đang có hiệu lực cho mỗi phòng tại một thời điểm. Khi thay công tơ, các khoảng hiệu lực nối tiếp, không chồng lấn; vẫn cộng đủ các đoạn có bằng chứng trong tháng. Nguồn: BIL §2.1 về công tơ theo phòng và thay công tơ; giới hạn một công tơ mỗi loại là đề xuất bổ sung. Test: từ chối hai công tơ điện chồng thời gian; thay tại đúng ranh giới không trùng hoặc mất tiêu thụ. C + lead cần review.

- Q: Bạn muốn đề xuất D được nhận những thông tin tài chính nào để xét clearance khi sinh viên rời ký túc xá? → A: A — Đề xuất chỉ trả định danh sinh viên/lượt ở, tổng nợ dương được phép xem, trạng thái dữ liệu đầy đủ, trạng thái phí cuối kỳ hoàn tất, lý do đang chặn, thời điểm và revision của kết quả. Không trả danh sách hóa đơn, số tài khoản ngân hàng, ảnh/chứng từ hay khoản thu chi tiết. Nguồn lỗi/thiếu dữ liệu phải biểu thị chưa đầy đủ, không thay bằng nợ 0. Test: nợ chưa đến hạn vẫn chặn, credit hóa đơn khác không bù nợ, Finance thay đổi thì D phải kiểm tra lại; Accommodation Staff không xem chi tiết tài chính ngoài scope. C + D + lead cần review.

Q1 applies to F15-P00-03 and AC-S2-F15-005-02 (with dependent amount scenarios). Status: user-selected proposal, pending C/lead review; reading/tariff numeric scale and limits remain unresolved. The exact byte/text ordering of UUIDs and fallback ordering for indistinguishable rent-segment ties require deterministic contract wording before approval.

Q2 applies to F15-P00-04 and AC-S2-F15-006-02/03/04/05/06. Status: user-selected all-or-nothing visibility/recovery proposal, pending C/lead and A/D consumer review. A failed attempt rolls back newly created invoices, no-charge results and source outcome records together; committed pre-existing outputs are preserved. Actual delivery occurs after commit and is retriable without changing the posted result. Resource limits, lock/revalidation and transaction mechanism remain design work.

Q3 applies to F15-P00-08 and AC-S2-F15-002-05/06, with dependent readiness AC-S2-F15-005-03. Status: user-selected calendar-month cutoff proposal, pending C/lead review. Opening and closing coverage references are local midnight starting the month and the next month; delayed recording never changes the actual observation instant. Off-cutoff observations alone are insufficient; no silent interpolation, time relabeling or zero consumption. Evidence and exception-resolution format remain contract refinements.

Q4 applies to F15-P00-08 and AC-S2-F15-002-01/06. Status: user-selected additional room/utility cardinality constraint, pending C/lead review. At a reference, each room has at most one active electricity assignment and one active water assignment; each meter still serves at most one room. Sequential replacements may create multiple supported segments during a month. This reverse cardinality was not already approved by BIL-Q01; do not silently add a production uniqueness constraint before review.

Q5 applies to F15-P00-05/06/07 and AC-S2-F15-001-04, AC-S2-F15-009-01/02/03. Status: user-selected minimal clearance payload, pending C+D+lead review. Limit D's finance result to authorized student/stay identity, aggregate positive debt, source completeness, final-charge completeness, blocking reasons, reference and revision. Do not expose invoice-level or banking/evidence details. Missing-source known amounts are not a complete total and cannot prove debt-free readiness. Exact field names, reason codes, access checks and freshness/transaction protocol remain draft contract details in the handoff.

## User Scenarios & Testing *(mandatory)*

### Source inventory and authority

| Alias | Repository-relative source | Authority/use |
| --- | --- | --- |
| BIL | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` | Recorded BA decision/process; technical refinements remain open |
| RES | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` | Recorded BA decision/process; technical refinements remain open |
| PAY | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | Recorded BA decision/process; technical refinements remain open |
| NOT | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` | Recorded BA decision/process; technical refinements remain open |
| ROOM | `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` | Existing source; preserve original status and exact rule/section ownership |
| ROLE | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` | Recorded BA decision/process; technical refinements remain open |
| INDEX | `backend/docs/ba/Business Process Specification/Sprint_2_Business_Process_Specifications.md` | Recorded BA decision/process; technical refinements remain open |
| WBS | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` | Existing source; preserve original status and exact rule/section ownership |
| AUTH | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` | Existing source; preserve original status and exact rule/section ownership |
| CONST | `.specify/memory/constitution.md` | Existing source; preserve original status and exact rule/section ownership |
| ARCH | `backend/docs/architecture.md` | Existing source; preserve original status and exact rule/section ownership |

PR-S2-BIL-01..04 and BIL-Q01..05 are process/decision IDs, not BR IDs. WBS status fields are stale planning evidence. All US/AC below cite literal locators and original BRs where applicable; a new F15 link does not promote the status of an existing BR.

### US-S2-F15-001 — Authorize Finance without broadening other roles (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-07

**Persona/value**: Active Finance Staff. Finance can work across buildings while sensitive records retain their scope.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: An authenticated account requests an in-scope operation.

**Postconditions**: Only permitted operations and necessary records are accessible.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.2 Actors and access`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` — literal locator `## Decision`.

**Acceptance scenarios**:

#### AC-S2-F15-001-01 — Finance-wide operations

**Status**: `implemented`; **parent**: `US-S2-F15-001`; **kind**: security; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: `BR-AUTH-03`, `BR-AUTH-49`

Given an Active Finance Staff account and valid data in another building, When it captures/accepts readings, maintains utility tariffs, previews, issues or adjusts charges, Then authorize that finance operation across buildings without requiring an Accommodation building assignment.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` — literal locator `| BR-AUTH-03 |`.
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` — literal locator `| BR-AUTH-49 |`.

#### AC-S2-F15-001-02 — One actor and optional review

**Status**: `implemented`; **parent**: `US-S2-F15-001`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given one authorized Finance member, When that member prepares, reviews and issues a ready batch or accepts a valid import, Then no mandatory second approver is required; optional review never replaces validity checks.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.

#### AC-S2-F15-001-03 — Deny unrelated roles

**Status**: `implemented`; **parent**: `US-S2-F15-001`; **kind**: security; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: `BR-AUTH-04`, `BR-AUTH-49`

Given an account holding only Student, Housing Manager, Accommodation Staff, Maintenance Staff or System Administrator, When it requests a Finance mutation without a Finance grant, Then deny it without financial effect; explicit multiple roles grant only their actual permission union.

**Source references**:
- `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` — literal locator `## Decision`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.2 Actors and access`.
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` — literal locator `| BR-AUTH-04 |`.
- `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` — literal locator `| BR-AUTH-49 |`.

#### AC-S2-F15-001-04 — Purpose-limited disclosure

**Status**: `implemented`; **parent**: `US-S2-F15-001`; **kind**: security; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given Finance needs billing facts or Accommodation Staff needs clearance, When information is requested, Then provide only authorized information for that purpose; Finance receives no unrestricted profile/evidence access, and the D clearance projection exposes only state/blocking categories/reference time to staff, with no amounts, invoice identifiers or raw receipt evidence.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.2 Actors and access`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` — literal locator `## 4 Cross-process handoffs`.

#### AC-S2-F15-001-05 — Existing authentication and CSRF boundary

**Status**: `implemented`; **parent**: `US-S2-F15-001`; **kind**: security; **basis**: `TECHNICAL`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given no valid active DMS session, or an unsafe request missing a valid CSRF token, When a protected F15 operation is requested, Then existing authentication/CSRF denials apply and no mutation occurs; billing introduces no alternative credential transport or bypass of existing account gates.

**Source references**:
- `backend/docs/architecture.md` — literal locator `## HTTP and security`.

### US-S2-F15-002 — Accept trustworthy room utility readings (Priority: P1)

**Status**: `draft`. **Dependencies**: Human review of this draft wording is outstanding.

**Persona/value**: Active Finance Staff. Invalid or conflicting inputs cannot silently become charges.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: A reading or file is submitted.

**Postconditions**: Accepted inputs and exceptions retain source and chronology.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

**Acceptance scenarios**:

#### AC-S2-F15-002-01 — Effective meter assignment and history

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given room-level electricity in kWh or water in cubic metres, When a reading is accepted, Then establish room, meter identity, utility, unit, observed instant, cumulative value and effective assignment; each billed meter serves one room at that time and assignment/replacement history remains available.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

#### AC-S2-F15-002-02 — Whole-file validation and acceptance

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: negative; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given valid rows and one invalid/unresolved row, including the final row, When Finance attempts acceptance, Then accept no new row from that file; identify valid, duplicate and exception rows and permit corrected resubmission.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

#### AC-S2-F15-002-03 — Identical duplicate has one effect

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: concurrency; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given identical values for the same meter and observed instant within a file or against accepted data, When validation and acceptance repeat, Then identify the duplicate, count it once and add no duplicate consumption.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

#### AC-S2-F15-002-04 — Conflicting duplicate preserves accepted value

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: negative; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given different values for the same meter and observed instant, When acceptance is requested, Then preserve the accepted value and hold the entire file until the conflict is resolved.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

#### AC-S2-F15-002-05 — Baseline and supported chronological coverage

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given a first usable reading or reversed/out-of-sequence values, a missing cutoff or gap, When consumption is prepared, Then the first reading establishes only a baseline; use the preceding accepted closing as the next opening, retain actual observation times and hold unsupported input instead of inventing zero consumption.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.

#### AC-S2-F15-002-06 — Replacement and rollover evidence

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given replacement old-final/new-opening readings or a rollover with documented register limit and observations, When consumption is prepared, Then sum supported continuous segments; missing evidence remains an exception blocking affected issuance.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

#### AC-S2-F15-002-07 — Review anomalies and preserve acceptance trail

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given unusual consumption or another exception, When Finance resolves it and accepts a fully valid import, Then preserve inputs, resulting consumption, actor, source, observed/accepted times and exception resolution; unverified input cannot make an affected charge ready.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q01 |`.

#### AC-S2-F15-002-08 — Correction before and after issuance

**Status**: `implemented`; **parent**: `US-S2-F15-002`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given an accepted reading is corrected, When its charge is unissued, Then require a new preview; Given its charge has issued, When correction proceeds, Then preserve original billing inputs and use the linked adjustment process.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.

### US-S2-F15-003 — Maintain effective utility tariffs separately from rent (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-08

**Persona/value**: Active Finance Staff. Each billed period uses an explainable utility price.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: Finance maintains a utility price.

**Postconditions**: History remains available and unresolved tariffs hold affected issuance.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.

**Acceptance scenarios**:

#### AC-S2-F15-003-01 — Future-month tariff changes

**Status**: `implemented`; **parent**: `US-S2-F15-003`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given an ordinary tariff change requested during a month, When its effective period is scheduled, Then it starts on the first day of a future month; an ordinary mid-month or retrospective effective date is rejected.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.

#### AC-S2-F15-003-02 — Unique applicable monthly tariff

**Status**: `implemented`; **parent**: `US-S2-F15-003`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given accepted consumption and tariff history, When preparing a room utility charge, Then use one effective tariff per utility/meter assignment for the billing month, retain the historical rate and hold missing/inconsistent tariffs before issuance.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.

#### AC-S2-F15-003-03 — No room rent or capacity override

**Status**: `implemented`; **parent**: `US-S2-F15-003`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Ready by [record 30](../../backend/docs/reviews/sprint2/30-approval-record-s2-f15.md): the BA confirmed BR-RT-01 (wording approved by record 29).

**BR links**: `BR-RM-39`, `BR-RT-01`, `BR-RT-09`

Given a tariff operation or billing input, When a room-level rent/capacity override is offered, Then reject the override; rent and capacity remain derived from the effective type, and Housing Manager retains rent-schedule authority.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` — literal locator `Setting rent schedules remains with Housing Manager;`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RM-39 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-01 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-09 |`.

### US-S2-F15-004 — Calculate rent from effective billable nights (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-01, F15-P00-02, F15-P00-03

**Persona/value**: Active Finance Staff. Residents are charged for the correct rooms and calendar nights.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: Month ended and real residency/housing facts are available.

**Postconditions**: Preview itemizes source segments and nights or marks missing inputs.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q02 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.4 Definitions`.

**Acceptance scenarios**:

#### AC-S2-F15-004-01 — Day-ending midnight reference

**Status**: `implemented`; **parent**: `US-S2-F15-004`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given an effective CheckedIn stay, When each day is billed in Vietnam time, Then count one night only if CheckedIn immediately before the midnight ending that day; check-in exactly at that midnight adds no preceding night.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q02 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.4 Definitions`.

#### AC-S2-F15-004-02 — Transfer exactly at midnight

**Status**: `implemented`; **parent**: `US-S2-F15-004`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given a linked transfer A to B at local midnight, When billing the night ending at that instant, Then attribute it once to A, occupied immediately before midnight; subsequent nights use effective destination facts.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q02 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Record check-in or a transfer`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.4 Definitions`.

#### AC-S2-F15-004-03 — Same-day, allocation and temporary absence

**Status**: `implemented`; **parent**: `US-S2-F15-004`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given arrival/departure before the same day-ending midnight, an Allocated/no-show stay, or a temporarily absent CheckedIn student retaining the place, When nights are counted, Then the first two contribute zero nights with no separate no-show fee, while the retained CheckedIn place remains billable until actual effective checkout/transfer.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q02 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.

#### AC-S2-F15-004-04 — Actual month length and rent segment

**Status**: `implemented`; **parent**: `US-S2-F15-004`; **kind**: boundary; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: `BR-RT-04`, `BR-RT-09`, `BR-RT-14`

Given known nights and effective room/type monthly rents, When rent is prepared, Then exact segment rent is monthly rent multiplied by segment nights divided by actual days in the billed month, including leap/non-leap February and 30/31-day months.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q02 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-04 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-09 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-14 |`.

#### AC-S2-F15-004-05 — Historical prices and generated-obligation protection

**Status**: `in_progress`; **parent**: `US-S2-F15-004`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: `BR-RM-39`, `BR-RT-03`, `BR-RT-04`, `BR-RT-05`, `BR-RT-07`, `BR-RT-09`, `BR-RT-14`, `BR-RT-15`, `BR-RT-16`, `BR-RT-17`, `BR-RT-32`, `BR-RM-54`, `BR-RM-55`

Given a later price/type change and previously generated paid/unpaid obligations including later months beyond a gap, When billing selects source facts or supplies scheduling attribution, Then use billed-period type/rent history, preserve existing obligations and retain room/type/month attribution protecting the latest affected billed month.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `### 2.7 Effective-dated interpretation`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RM-39 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-03 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-04 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-05 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-07 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-09 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-14 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-15 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-16 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-17 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-32 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RM-54 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RM-55 |`.

#### AC-S2-F15-004-06 — Late residency correction and continuing overstay

**Status**: `in_progress`; **parent**: `US-S2-F15-004`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given late-recorded residency or a correction, When charges are prepared/revisited, Then use D-owned effective facts and retain recorded-time/source basis; expected end alone does not end CheckedIn residence, and issued differences use adjustments rather than overwritten originals.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Record check-in or a transfer`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.

### US-S2-F15-005 — Allocate room utilities and reconcile previews (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-01, F15-P00-03

**Persona/value**: Active Finance Staff. Every allocation and total has an explainable basis.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: Supported consumption, tariffs and resident nights exist.

**Postconditions**: Preview reconciles or remains incomplete.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 5.2 Deferred case and technical refinement`.

**Acceptance scenarios**:

#### AC-S2-F15-005-01 — All-resident proportional denominator

**Status**: `implemented`; **parent**: `US-S2-F15-005`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given room utility charges and billable resident nights, When a selected student/batch is calculated, Then share each charge by resident nights divided by all billable resident nights in that room; selection or scope filtering must not shrink that denominator.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.

#### AC-S2-F15-005-02 — Deterministic exact reconciliation

**Status**: `implemented`; **parent**: `US-S2-F15-005`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given approved precision and remainder/tie rules with complete inputs, When preparing rent segments and utility shares, Then exact/decimal arithmetic yields shares reconciling to room charges and lines reconciling to invoice totals; repeat calculation and ties produce identical outcomes under the approved rule.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 5.2 Deferred case and technical refinement`.
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.

#### AC-S2-F15-005-03 — Explain exceptions and hold selected batch

**Status**: `implemented`; **parent**: `US-S2-F15-005`; **kind**: negative; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given missing/unverified reading, residency or tariff data, unsupported segments or unreconciled shares, When Finance previews selected cases, Then expose authorized source periods, units, rates, nights, rounding and exceptions and hold affected invoices and the entire selected issuance batch.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.

#### AC-S2-F15-005-04 — Zero resident nights

**Status**: `implemented`; **parent**: `US-S2-F15-005`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given a resident has zero billable nights in a room with other billable residents, When utilities are allocated, Then that resident receives zero share there; a whole month with no billable residents is a deferred case, not silently charged as zero.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q02 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q03 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 5.2 Deferred case and technical refinement`.

### US-S2-F15-006 — Issue unique recoverable monthly results (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-04

**Persona/value**: Active Finance Staff. Ready batches become collectible once and retries preserve history.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: Month ended; Finance selects student-months and due date.

**Postconditions**: Each completed case has one original invoice or reconciled no-charge result.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.

**Acceptance scenarios**:

#### AC-S2-F15-006-01 — Month-end and due-date boundary

**Status**: `implemented`; **parent**: `US-S2-F15-006`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given selected month and Finance-selected due date, When issuing, Then reject advance issuance and due dates before issuance; after month-end allow a due date on/after issuance, with payment on time through the end of that Vietnam date.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.

#### AC-S2-F15-006-02 — Whole selected batch and stale previews

**Status**: `implemented`; **parent**: `US-S2-F15-006`; **kind**: concurrency; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given one selected case is incomplete or a preview changed due to newer facts, When issuing, Then create no new invoice for that unready selected batch; refresh unissued stale calculations and require every selected case to pass before issue.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.

#### AC-S2-F15-006-03 — One original invoice and preserved basis

**Status**: `implemented`; **parent**: `US-S2-F15-006`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: `BR-RT-03`, `BR-RM-55`

Given ready eligible student-months, When issuing, Then create at most one original invoice per student-month with stable reference, issuance/due dates, original lines and total; retain residency, room/type/rent, reading, tariff and rounding attribution.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-03 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RM-55 |`.

#### AC-S2-F15-006-04 — Completed no-charge result

**Status**: `implemented`; **parent**: `US-S2-F15-006`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given a fully reconciled zero total, When the case completes, Then retain a completed no-charge student-month result and basis without a collectible invoice; reruns find that completed result.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.

#### AC-S2-F15-006-05 — Concurrent rerun and interruption recovery

**Status**: `implemented`; **parent**: `US-S2-F15-006`; **kind**: concurrency; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given overlapping concurrent batches, repeated requests or technical interruption, When recovering, Then preserve completed invoices/no-charge results, revalidate pending work and prevent duplicate originals, lost issued outputs and newly issued unready cases; exact atomic/recovery boundaries await design review.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 5.2 Deferred case and technical refinement`.

#### AC-S2-F15-006-06 — Publish recorded issuance once

**Status**: `implemented`; **parent**: `US-S2-F15-006`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: `BR-S2-NOT-01`

Given issuance succeeds or rolls back, When outcomes reach the owner and 2.08, Then each issued invoice is published to its owner once, retries create no second logical issuance outcome and rolled-back issuance produces no success outcome.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Create, read and recover notices`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `| BA decision: BR-S2-NOT-01 |`.

### US-S2-F15-007 — Correct charges without rewriting originals (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-05

**Persona/value**: Active Finance Staff. Errors can be corrected with an explainable financial trail.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: Issued charges or completed no-charge results have correction evidence.

**Postconditions**: Reasoned linked corrections preserve earlier results.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.

**Acceptance scenarios**:

#### AC-S2-F15-007-01 — Reasoned positive and negative adjustments

**Status**: `implemented`; **parent**: `US-S2-F15-007`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: `BR-RT-03`

Given an issued obligation and authorized correction, When Finance posts an adjustment, Then retain amount, nonblank reason, actor, affected period, recorded time and source linkage with original lines and prior adjustments unchanged; missing reason or adjusted charges below zero is rejected without financial effect.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/HUST_Room_Management_Process_Specification_v0.4.md` — literal locator `| BR-RT-03 |`.

#### AC-S2-F15-007-02 — Correction delta applied once

**Status**: `in_progress`; **parent**: `US-S2-F15-007`; **kind**: concurrency; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given corrected residency/reading inputs and existing linked adjustments, When correction repeats or races, Then show and apply only the difference against the already-posted basis once; correction of a prior adjustment remains a linked audited entry.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.

#### AC-S2-F15-007-03 — Original due date and immediate overdue debit

**Status**: `in_progress`; **parent**: `US-S2-F15-007`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given the original due date ended in Vietnam time, When a debit adjustment creates positive outstanding, Then retain that due date and show the positive amount overdue immediately; no new payment period is granted.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` — literal locator `### 1.4 Payment and settlement states`.

#### AC-S2-F15-007-04 — Credit stays on source invoice

**Status**: `in_progress`; **parent**: `US-S2-F15-007`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given confirmed receipts exceed charges after a downward adjustment, When recalculating, Then report invoice credit separately without offsetting another invoice, transferring credit, refunding or writing off genuine debt.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.

#### AC-S2-F15-007-05 — Corrected no-charge first issuance

**Status**: `implemented`; **parent**: `US-S2-F15-007`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given a closed no-charge month becomes chargeable after authorized correction, When reopened for controlled first issuance, Then preserve the old no-charge result and correction trail with the same student-month key; rerun alone does not reopen it.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 5.2 Deferred case and technical refinement`.

### US-S2-F15-008 — Supply one authoritative current and as-of balance (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-05

**Persona/value**: Finance Staff and authorized consumers. Payment, reports and clearance reconcile to the same posted facts.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: Invoices/events are requested at one reference.

**Postconditions**: Positive debt, credit and incompleteness are separately explainable.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Generate, reconcile and export a debt report`.

**Acceptance scenarios**:

#### AC-S2-F15-008-01 — Net verified postings only

**Status**: `in_progress`; **parent**: `US-S2-F15-008`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: `BR-S2-PAY-02`

Given original charges, debit/credit adjustments and net confirmed receipt postings with authorized reversals, When calculating an invoice, Then adjusted charges are original charges plus net adjustments and balance is adjusted charges minus net confirmed receipts; Pending/rejected/withdrawn claims have no financial effect.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Verify receipt and confirm payment`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Resolve a rejected claim or incorrect posting`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` — literal locator `| BA decision: BR-S2-PAY-02 |`.

#### AC-S2-F15-008-02 — Positive balances aggregate before credits

**Status**: `implemented`; **parent**: `US-S2-F15-008`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given invoice A owes 600000 VND and B has 700000 VND credit, When returning student totals, Then positive outstanding is 600000 VND and credit is separate; netting the invoices must not produce a debt-free result.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Generate, reconcile and export a debt report`.

#### AC-S2-F15-008-03 — Posting time distinct from service month

**Status**: `implemented`; **parent**: `US-S2-F15-008`; **kind**: boundary; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given a correction posted later for an earlier service month, When querying before, at and after its posting reference, Then include only issued invoices/events posted at or before each reference and preserve service attribution without changing earlier posted balances.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Generate, reconcile and export a debt report`.

#### AC-S2-F15-008-04 — Incomplete input never becomes zero

**Status**: `implemented`; **parent**: `US-S2-F15-008`; **kind**: negative; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given an unavailable/incomplete financial input, When totals are requested, Then flag affected results incomplete and retain known amounts separately; only a complete set proving zero returns zero, and no final reconciled total is supplied for incomplete results.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Generate, reconcile and export a debt report`.

#### AC-S2-F15-008-05 — Payment and report consumers reconcile

**Status**: `in_progress`; **parent**: `US-S2-F15-008`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given the same authorized records and reference, When payment, report/export and clearance consumers obtain balances, Then original/adjusted charges, net receipts, outstanding, credit and due interpretation agree with the finance query; consumers do not invent an independent balance basis.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `## 4 Cross-process handoffs`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Generate, reconcile and export a debt report`.

### US-S2-F15-009 — Supply financial readiness for administrative clearance (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-01, F15-P00-05, F15-P00-06

**Persona/value**: Authorized Accommodation Staff through D. Departure frees capacity while unresolved financial obligations persist.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: D requests scoped finance readiness for a stay/student.

**Postconditions**: C returns readiness or explicit incomplete data; D owns clearance transitions.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q05 |`.

**Acceptance scenarios**:

#### AC-S2-F15-009-01 — All positive posted debt including not-yet-due

**Status**: `in_progress`; **parent**: `US-S2-F15-009`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md); evidence incomplete, see [current-delivery-gaps](contracts/current-delivery-gaps.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given positive dormitory invoice balances after departure, including amounts still within due date, When D requests clearance information, Then evaluate total positive posted outstanding across all student invoices using the authoritative finance basis and return a debt-present/completeness/reference projection to D without monetary amounts; Pending claims and other-invoice credits do not clear it.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `| RES-Q03 |`.

#### AC-S2-F15-009-02 — Resolve every final student-month

**Status**: `implemented`; **parent**: `US-S2-F15-009`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given all applicable student-months for a stay, When final-charge readiness is evaluated, Then complete only when each month has a reconciled issued invoice or no-charge result and known corrections are resolved; awaiting normal final month-end billing remains incomplete despite departure.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `| BIL-Q04 |`.

#### AC-S2-F15-009-03 — Reevaluation versus concurrent changes and failure

**Status**: `implemented`; **parent**: `US-S2-F15-009`; **kind**: concurrency; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given an earlier readiness result and later receipt/reversal/adjustment, When D reevaluates clearance, Then supply the authoritative result under the reviewed version/freshness contract; concurrent changes or producer failure must not silently reuse stale debt-free information or default to zero.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.
- `backend/docs/architecture.md` — literal locator `## Persistence and concurrency`.

#### AC-S2-F15-009-04 — Residency and clearance transitions stay D-owned

**Status**: `implemented`; **parent**: `US-S2-F15-009`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Accepted by [record 35](../../backend/docs/reviews/sprint2/35-approval-record-s2-f15.md).

**BR links**: None; use the recorded decision/process or engineering source below.

Given departure, transfer or finance-query failure, When finance supplies its result, Then finance neither modifies assignment records nor releases capacity nor transitions administrative clearance; departure alone changes no posted debt.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Record check-in or a transfer`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Cancel before check-in or record checkout`.

### US-S2-F15-010 — Retain evidence and publish authorized financial outcomes (Priority: P1)

**Status**: `blocked`. **Dependencies**: F15-P00-06, F15-P00-10

**Persona/value**: Finance Staff and source-owning consumers. Financial events remain traceable and retained without exposing evidence.

**Why this priority**: Incorrect charges, disclosure or missing evidence prevents reliable financial delivery.

**Preconditions**: An outcome occurs or financial history is requested.

**Postconditions**: Source-linked records remain independent of delivery/read state.

**Independent test**: Exercise the scenarios with complete controlled source facts and authorized/unauthorized actors; assert no false success on missing inputs or races. Test fixtures do not authorize production fake adapters.

**Story provenance**:
- `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` — literal locator `2,2.06,`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Review the trail of sensitive changes`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.5 Retain notices, financial records and accommodation audit history`.

**Acceptance scenarios**:

#### AC-S2-F15-010-01 — Source-linked financial audit

**Status**: `implemented`; **parent**: `US-S2-F15-010`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: None. Ready by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) Q-1 (2026-12-30).

**BR links**: None; use the recorded decision/process or engineering source below.

Given meter acceptance, tariff change, issuance or adjustment, When recorded, Then retain actor, source identity, recorded time, effective/service period where applicable, original/correcting values and required reason so authorized reviewers can explain the financial outcome.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Capture, import and validate meter readings`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Prepare and reconcile monthly charges`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Review the trail of sensitive changes`.

#### AC-S2-F15-010-02 — Consumer delivery failure leaves posting intact

**Status**: `implemented`; **parent**: `US-S2-F15-010`; **kind**: positive; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Ready by [record 30](../../backend/docs/reviews/sprint2/30-approval-record-s2-f15.md): the BA confirmed BR-S2-NOT-01 (wording approved by record 29).

**BR links**: `BR-S2-NOT-01`

Given an invoice issued or adjustment changing amount owed, When 2.08 delivery is delayed, duplicated or fails, Then retain the finance outcome and stable source identity for deduplication; delivery and read state do not alter invoice or balance state.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.3 Issue monthly invoices and recover a run`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Adjust issued charges and calculate debt`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.1 Select events, recipients and content`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.2 Create, read and recover notices`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `| BA decision: BR-S2-NOT-01 |`.

#### AC-S2-F15-010-03 — Retention and financial dependency extensions

**Status**: `deferred`; **parent**: `US-S2-F15-010`; **kind**: positive; **basis**: `DECISION`. Recorded process/decision or cited engineering policy supplies this behavior without inventing a BR.

**Blocker/review dependency**: Deferred by [record 29](../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md) RET-3: no retention clock in Sprint 2.

**BR links**: None; use the recorded decision/process or engineering source below.

Given records supporting issued charges/confirmed receipts and linked financial audit, When retention eligibility is evaluated, Then retain at least ten years from relevant accounting year-end, extend for unresolved balances/disputes and longer applicable requirements, and preserve links needed to reproduce balances; archive/disposal mechanics await refinement.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.5 Retain notices, financial records and accommodation audit history`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `| NOT-Q04 |`.

#### AC-S2-F15-010-04 — Protect history and evidence retrieval

**Status**: `implemented`; **parent**: `US-S2-F15-010`; **kind**: security; **basis**: `BR`. Existing source BRs constrain this scenario; BSP decisions refine Sprint 2 behavior.

**Blocker/review dependency**: None. Ready by [record 30](../../backend/docs/reviews/sprint2/30-approval-record-s2-f15.md): the BA confirmed BR-S2-NOT-02 (wording approved by record 29).

**BR links**: `BR-S2-NOT-02`

Given an audit query or consumer link, When access is evaluated, Then apply current source permissions, omit credentials/raw receipt copies/profile files from audit responses and retrieve evidence only through its authorized owner record; report unavailable expected history as a gap.

**Source references**:
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `### 2.4 Review the trail of sensitive changes`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — literal locator `### 1.2 Actors and access`.
- `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — literal locator `| BA decision: BR-S2-NOT-02 |`.

### Edge Cases

Acceptance scenarios cover an invalid final import row, exact/conflicting duplicates, replacement/rollover evidence, missing cutoffs, tariff boundaries, leap/month lengths, midnight transfer/check-in, same-day arrival/departure, no-show, temporary absence, zero nights, fractional remainder ties, stale previews, concurrent batches, recovery, no-charge correction, receipt/adjustment races and clearance after departure. Undefined file/numeric limits and exact fractional results remain blocked rather than guessed.

## Requirements *(mandatory)*

### Scope, exclusions and delivery ownership

C owns backend meter input/acceptance, utility tariff history, charge previews, student-month invoice/no-charge results, linked charge adjustments and authoritative posted balance/as-of/final-charge information. One Active Finance member can act directly across buildings; second review is optional. This specification assigns observable server behavior, not screens.

D owns residency facts, actual departure and administrative clearance transitions. Housing Manager owns rent/type schedules; lead must assign their engineering delivery. C preserves attribution and supplies finance results, without directly editing assignment records or another owner's internals. F16 owns student invoice access, receiving account/instructions/QR, claims and verified receipt posting/reversal. A owns notification/report/export consumers. F15 supplies their financial basis and originating outcomes.

Exclude frontend files, UI/React/TypeScript, MSW/Vitest, frontend workflows and frontend-only specs/registry links. Preserve all frontend IDs, states and links. Exclude automatic bank integration, advance invoice issuance, room rent/capacity overrides, refunds, credit reassignment and write-offs. Wholly vacant-month utility handling remains deferred; BIL section 5.2's dormitory-cost fallback applies only if necessary and recorded through review. It is not a general approval to implement the deferred flow or substitute zero consumption.

Sources: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — `### 1.1 Purpose and scope`, `### 5.2 Deferred case and technical refinement`; `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` — `## Decision`.

### Functional Requirements

| Requirement | Observable obligation | Acceptance group / provenance |
| --- | --- | --- |
| FR-001 | Authorize finance-wide actions and purpose-limited data without role inheritance or session bypass. | US-S2-F15-001 and its ACs; per-AC source references above. |
| FR-002 | Validate and accept readings as a whole, retaining meter chronology and exception evidence. | US-S2-F15-002 and its ACs; PR-S2-BIL-01 / BIL-Q01. |
| FR-003 | Preserve effective utility tariffs independently of Housing Manager rent schedules. | US-S2-F15-003 and its ACs; BIL-Q03 / cited Room BRs. |
| FR-004 | Use actual CheckedIn nights, effective room/type rent and actual month lengths. | US-S2-F15-004 and its ACs; PR-S2-BIL-02 / BIL-Q02 / cited Room BRs. |
| FR-005 | Allocate using all billable residents and reconcile sources, shares and invoice lines. | US-S2-F15-005 and its ACs; PR-S2-BIL-02 / BIL-Q03 / section 5.2. |
| FR-006 | Issue only ready post-month-end selected batches with unique recoverable invoice/no-charge results. | US-S2-F15-006 and its ACs; PR-S2-BIL-03 / BIL-Q04. |
| FR-007 | Correct by reasoned linked deltas, preserve originals/due dates and prohibit negative adjusted charges. | US-S2-F15-007 and its ACs; PR-S2-BIL-04 / BIL-Q05. |
| FR-008 | Supply one complete or explicitly incomplete current/as-of balance with positive debt separate from credit. | US-S2-F15-008 and its ACs; PR-S2-BIL-04 / BIL-Q05. |
| FR-009 | Return scoped debt and final-charge readiness to D without owning clearance transitions. | US-S2-F15-009 and its ACs; BIL section 2.4 / RES-Q03. |
| FR-010 | Preserve source-linked finance evidence and authorized outcomes, independently of consumer delivery state. | US-S2-F15-010 and its ACs; BIL sections 2.1–2.4 / NOT-Q01..04 where cited. |

All requirements are draft/blocked as their ACs specify, never automatically ready because a process is approved.

Selected refinement for FR-006 (Q2, pending owner review): a selected issuance attempt exposes no partial newly created financial results. Either all new invoice/no-charge results and their originating outcome records commit, or none do. Existing committed results are retained on retry. Notification delivery failures after commit do not roll back the financial result. This narrows the proposed observable recovery behavior; it does not approve schema or implementation details and does not unblock the existing ACs.

Selected refinement for FR-002 (Q3, pending C/lead review): utility coverage is from 00:00 on the month's first Vietnam business date to 00:00 on the following month's first date. Required endpoint evidence and valid replacement/rollover segments must cover those boundaries. A reading recorded later preserves its actual observed time; an unsupported boundary blocks affected charge readiness and therefore the selected batch containing it. No approximation/interpolation is authorized.

Selected refinement for FR-002 (Q4, pending C/lead review): no overlapping effective meter assignments for the same room and utility. A replacement boundary ends the old assignment and starts the next without simultaneous assignment; both evidenced consumption segments remain in the monthly basis. This is a proposed temporal constraint, not a schema change or proof that legacy data already satisfies it.

Selected refinement for FR-009 and FR-001 (Q5, pending C+D+lead review): D receives only authorized student/stay identity, aggregate positive posted outstanding, completeness of sources and final charges, blocking reasons, reference and revision. It receives no invoice list, receiving-bank details, receipt copies or individual payment history. A source failure marks the result incomplete instead of creating a zero-debt success. D must re-evaluate finance after financial changes; C never performs D's clearance transitions. See the candidate field/scope contract in [P02 handoff](clarification-handoff.md).

### Financial and temporal interpretation

For each issued invoice at reference R: adjusted charges = original charges + posted debit adjustments - posted credit adjustments, with adjusted charges >= 0. Net confirmed receipts include authorized reversals. Balance = adjusted charges - net confirmed receipts; outstanding = max(balance, 0), credit = max(-balance, 0). Sum positive outstanding per invoice before aggregating by student. These are observable interpretations of BIL section 2.4, not a decision to store mutable balances or settlement states.

Use Vietnam business dates and actual month lengths. A billable night inspects the state immediately before the midnight ending a day; occupancy at that exact midnight is a distinct reference. Financial as-of includes events posted at or before R, separately from their service periods. Do not reconstruct financial history only from service-month filtering or current assignment status.

Whole-VND half-up, largest remainder and tie-break rules in BIL section 5.2 remain proposals. In clarification Q1 the user selected this proposal for lead review: sum exact student rent then round half-up to whole VND, floor each segment and allocate remaining dong by descending remainder (ties: earlier segment); round each room utility charge half-up, floor resident shares and allocate remaining dong by descending remainder (ties: ascending stable student.account_id UUID, not mutable Student ID). This is a selected proposal, not an approved money/storage contract. No precise fractional outcome is normative until F15-P00-03 is resolved. P06 supplies explicit user-delegated technical numeric/file bounds; these are not claimed BA rule texts. No unsourced anomaly threshold, tolerance or BA throughput/latency target is invented.

Sources: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — `### 1.4 Definitions`, `### 2.4 Adjust issued charges and calculate debt`, `### 5.2 Deferred case and technical refinement`.

### Security and HTTP compatibility boundary

Reuse existing DMS cookie/session, CSRF/CORS, approved-profile and forced-password gates. Exact F15 methods, routes, request/response fields, errors, pagination, file limits and operation mapping require review before dependent code. Future handoff must document permission/row scope, examples, cookie/CSRF and compatibility with agreed Sprint 1 contracts. This spec does not approve invented endpoints or broaden current grants. Later verification uses real backend HTTP/security tests and OpenAPI; frontend tests are outside this assignment.

Sources: `backend/docs/architecture.md` — `## HTTP and security`; `.specify/memory/constitution.md` — `### III. Security, Data Ownership and Least Privilege`, `### VI. HTTP and Contracts`.

### Key Entities

These are conceptual relationships, not approved table names/schema or a decision to duplicate existing records.

| Concept | Business identity and relationship |
| --- | --- |
| Room utility meter assignment | A billed meter serves one room at a time, preserving utility/unit and assignment/replacement history. Q4 selects a proposed reverse limit of one active meter per room/utility, pending C/lead review. Sequential replacement segments remain distinct. |
| Reading / accepted import | Meter plus observed instant identifies duplicate/conflict checks. Whole-file acceptance retains source/actor, observation and acceptance times. |
| Utility tariff | Effective history, one applicable price per utility/meter assignment in the billed month. |
| Residency / effective housing facts | D/housing-owned historical inputs with existing stable room/student identity. C must not clone their lifecycle. |
| Student-month result | Completed result is an original invoice or reconciled no-charge outcome; correction retains previous no-charge history and controlled first issuance. |
| Invoice and original lines | One owner/month and multiple source-attributed lines; one student can have invoices for many months. |
| Adjustment | Multiple reasoned linked deltas may correct an invoice; original and prior adjustments remain intact. |
| Verified receipt effect | Owned by F16; distinct receipts can affect one invoice, with at most one active invoice effect per actual receipt identity. |
| Balance / final-charge readiness | Derived authoritative result with reference, positive outstanding, separate credit and completeness; no implied mutable summary table. |
| Originating outcome / audit | Stable source-linked financial history for authorized consumers and retention dependencies. |

### Integration contracts requiring review

| Producer -> consumer | Existing -> proposed information contract | Required owner agreement and failure semantics |
| --- | --- | --- |
| D -> C | Reservation guard exists; no billing history contract -> first residency contract revision proposed, unapproved | D+C+lead agree effective/recorded facts, linked transfer/correction, revision/freshness/completeness. Missing input holds billing; no production fake/default zero. |
| Housing owner, lead to assign -> C | Effective price/association persistence, no billing history contract -> billed-period rent/type query proposed | Owner+C+D+lead agree scheduling delivery, historical segments and protection of generated room/type/month obligations. |
| C -> housing owner | No financial attribution contract -> generated-obligation protection query proposed | Agree future months with gaps, transaction and lock behavior against scheduling; preserve acyclic imports. C does not directly implement another owner's scheduler. |
| C F15 <-> C F16 | No current finance contract -> invoice/ledger interaction proposed | C+lead agree authoritative balance, receipt/posting ownership, atomic corrections and common lock order; no billing/payment module cycle. |
| C -> D | No finance readiness contract -> versioned clearance query/event proposed | C+D+lead agree scoped total positive student debt, separate final-charge completeness, reference/revision, re-evaluation and unavailable/stale behavior. D owns state transitions. |
| C -> A | No producer event/as-of contract -> versioned financial outcomes/query proposed | C+A+lead agree stable event/recipient identity, dedup/retry, coverage and report/export consistency. A must use C's posted balance. |
| A -> C | Identity contracts exist; Finance operations absent -> coordinated mapping proposed | A+C+lead agree exact operation/field/record scope; do not grant administrator inheritance or unrestricted profile access. |
| B -> D -> C | B owns application/ranking; D owns resulting residency | No direct C dependency on B's internal queue/state; an application is not billable residence. |

Every handoff needs exact producer/consumer revision, inputs/outputs, permission scope, transaction participation, global lock order, freshness, failure semantics and cross-owner contract tests. No first revision is declared approved here. Information exchanged both ways does not authorize cyclic Java imports. Consumer-owned ports/adapters are only a design option for later review.

### Sprint 1 impact proposal — preserve existing IDs and records

| Existing IDs / artifacts | Proposed effect, owner and preservation |
| --- | --- |
| US-S1-F04-009 / AC-S1-F04-009-01..07 | All seven remain deferred in the canonical registry. Lead must assign scheduling delivery and review its handoff; F15 consuming rent history does not implement these criteria. |
| BR-RM-39/54/55; BR-RT-03/04/05/07/09/14/15/16/17/32 | Reuse original source rules and effective structures. In particular existing draft BR-RT-04 is not promoted by a proposed F15 link. |
| US-S1-F05-001; AC-S1-F05-001-01/05/06/09 | Preserve live-source, time and missing-source obligations. Synthetic occupancy and effective-time reconstruction do not establish financial posted-as-of history. D/F05 owner handles producer integration. |
| AC-S1-F05-001-03; AC-S1-F05-002-02 | Preserve existing Finance dashboard/history denials. Billing-purpose data is a separate reviewed contract, not implicit permission to read those endpoints. |
| US-S1-F02-005 / AC-S1-F02-005-01/03/04/05 | Preserve operation/resource authorization and role-union behavior. A coordinates Finance additions; no historical approval/status overwritten. |
| US-S1-F02-013; US-S1-F03-005 | A owns reviewed profile-approval actor and field-visibility reconciliation for Sprint 2. F15 neither implements it nor weakens the student service gate. |
| AC-S1-F01-002-01..05; AC-S1-F01-003-06/07 | Preserve module boundaries and only-agreed OpenAPI behavior. Coordinate shared backend route-inventory test changes with real implementation, without exclusions. |
| Specs 006..011 and frontend registry records | Preserve all wording, IDs, statuses and links. UI rendering/interactions belong to frontend owners outside C delivery. |

Evidence: `specs/004-housing/spec.md` — `### US-S1-F04-009`; `specs/005-occupancy-read-access/spec.md` — `### US-S1-F05-001`, `### US-S1-F05-002`; `specs/002-identity-session/spec.md` — `### US-S1-F02-005`, `### US-S1-F02-013`; `specs/003-student-accounts/spec.md` — `### US-S1-F03-005`; `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` — `## Reconciliation required before implementation`.

No supersession is performed. Any later incompatible change needs exact old/new AC impact and authorized decision before editing historical wording/status. Historical Room protections for previously generated future bills remain applicable although new advance issuance is outside F15 scope.

### UI and consumer handoff / gaps — not implementation tasks

| Expectation | Exact source and literal locator | Server responsibility and outside delivery |
| --- | --- | --- |
| Import errors and charge preview | `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` — `### 2.1 Capture, import and validate meter readings`, `### 2.2 Prepare and reconcile monthly charges` | F15 returns authorized validation and calculation facts. File picker, forms, tables and review interactions are UI-only. |
| Invoice display/history and payment QR | `backend/docs/ba/Business Process Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` — `### 2.1 View invoice and obtain transfer instructions` | F15 supplies invoice/balance to F16. F16 owns backend self-service/QR contracts separately; rendering and payment screens are UI-only. |
| Departure/clearance presentation | `backend/docs/ba/Business Process Specification/HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` — `### 2.4 Cancel before check-in or record checkout` | C returns finance readiness, D owns clearance and frontend owner displays results. |
| Notices/report tables/export interaction | `backend/docs/ba/Business Process Specification/HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` — `### 2.1 Select events, recipients and content`, `### 2.3 Generate, reconcile and export a debt report` | C supplies recorded outcomes and posted-as-of basis; A owns notifications/report/CSV backend, frontend owner handles interaction. |

Preserve source expectations and existing statuses; none of these handoffs claims UI completion or creates frontend tasks.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Every tested invalid/unresolved file causes zero newly accepted rows from that file; identical readings add zero duplicate consumption. US-S2-F15-002.
- **SC-002**: Every tested calendar day contributes at most one billable student night; accepted shares and invoice lines reconcile exactly under the approved money rule. US-S2-F15-004/005; exact money evaluation blocked by F15-P00-03.
- **SC-003**: Concurrent/repeated/recovered runs create at most one original per student-month and preserve no-charge outcomes; an unready selected batch creates zero new invoices. US-S2-F15-006; recovery boundary blocked by F15-P00-04.
- **SC-004**: Complete authorized payment/report/clearance queries at a common reference reconcile to the same positive debt and separate credit; zero Pending claims or other-invoice credits reduce debt. US-S2-F15-007/008/009.
- **SC-005**: Every correction preserves original history; every unavailable tested source stays incomplete rather than yielding false zero-debt readiness. US-S2-F15-002/007/008/009/010.
- **SC-006**: Every tested unauthorized Finance operation discloses no protected result and creates zero financial effects. US-S2-F15-001/010.

These are acceptance targets, not measured achievements. No unsourced performance/volume/usability target is invented.

## Assumptions

- Reuse approved identity/session and housing behavior at the audited HEAD; their existence is not proof F15 works.
- Vietnam calendar policy applies to business boundaries; never depend on execution-host time for the billing date.
- Business process approval is distinct from approval of this implementation specification and its API/schema refinements.
- Real D/housing/F16 producers require reviewed contracts. Controlled test fixtures later do not authorize production fake meter/residency/debt data.
- This step writes only the assigned feature directory, using the resolved template. No shared `.specify/feature.json` mutation or branch switch is necessary to select the explicitly assigned feature; subsequent sessions must select it explicitly.

## Review status and next phase

See [review findings and proposed design gate](review-findings.md), [proposed registry delta](registry.proposed-delta.json), and [quality checklist](checklists/requirements.md). G3 structural baseline passed at P00, but F15 is not registered/locked. F15 G2/G4/G5/G6/G9 approvals/evidence are absent. F15-P00-11 additionally blocks registration: unchanged checker regexes reject assigned S2 US/AC/original BR formats (63 format errors, zero other in-memory validation errors); keep assigned IDs and coordinate a reviewed tooling change with lead. Backend build/test evidence is NOT RUN for this draft.

P02 recorded five user-selected proposals on 2026-12-02; see [P02 review and lead handoff](clarification-handoff.md). Next is owner review of the selected proposals and unresolved contracts. Only accepted slices may enter planning; dependent implementation remains blocked. Do not generate Java/migrations or plan blocked choices as accepted. Do not invent approval references, update source-lock, supersede historical requirements, push/merge/deploy, or implement frontend work as part of this artifact. Documentation commits on the feature branch follow the user's explicit per-step commit instruction.

## P05 observable refinements (same original AC IDs)

- AC-S2-F15-005-03: preview lines expose `calculation` and authorized `sourceReferences` in the refined candidate OpenAPI. Explain service interval, quantity/unit/rate, resident and denominator nights, actual month days, exact rational amount and allocated rounding adjustment/rule version. No raw evidence/public URL or other residents' identities are exposed. Missing basis holds readiness; an opaque revision alone is not an explanation.
- AC-S2-F15-008-04: when `complete=false`, authoritative net adjustment/receipt/outstanding/credit totals are null. `knownAmounts` is a separate partial projection, never clearance or reconciled-report proof; `completenessReasons` explains missing coverage. A complete response has actual authoritative totals and no incompleteness reasons. Original issued charges remain immutable. Amount arithmetic/source completeness are application invariants, not proven just by JSON typing.
- AC-S2-F15-005-02: selected Q1 and the unsigned canonical 16-byte UUID comparator above are the deterministic direction. Exact input/storage bounds remain R01; do not infer a scale/maxima from “integer final VND”.
- AC-S2-F15-001-01/02: foundational authorization evidence is a partial proof until all relevant real routes/workflows have HTTP evidence. No FinanceAccess controller/table/repositories are introduced merely to satisfy these ACs. Full AC completion waits for the route matrix in T139.

These clarify existing observable requirements and repair candidate contracts/tasks, not supersede any historical US/AC or add a new BR. Contract field refinements still need the affected-consumer freeze required by R09.

## P06 concrete TECHNICAL choices under actual user delegation

Use [contracts/validation-limits.json](contracts/validation-limits.json), [engineering-resolutions.md](engineering-resolutions.md) Q01–Q63 and [contracts/external-handoff.md](contracts/external-handoff.md) as the current chosen limits/protocols. This is explicit engineering provenance from the user, not newly invented BR text. Reading/rate18,6; final money28,0; file5MiB/50000 CSV vs500 manual rows; batch250; identifiers128/reasons1000/revisions128; tariff meter-assignment-specific; intervals half-open; body/query requestId; no new503 ErrorKind. Original business requirements and all original GWT remain intact.

Correction cardinality: one origin sourceCorrectionId may affect several invoices, with at most one delta per invoice+sourceCorrectionId. This refines duplicate prevention, not a new charge. A globally unique adjustment origin would incorrectly prevent correcting all residents for one room reading.

FinancialReference pins both asOf and committed ledgerRevision; only committed visible events satisfying both cut/time participate. postedAt is accepted posting instant under transaction fence, not a falsely claimed physical DB commit timestamp. Repeating referenceId is immutable; two free time-only requests may capture different cuts. This is an explicit E03 temporal consumer review item. If consumers require exact physical-commit-at-wall-clock, block affected historical work instead of secretly promising it. No service-date backdating, no cross-invoice credit offset, no clearance from partial/unknown source.

Outside F15: D administrative transition after completed-clearance correction remains D/BA; C emits changed finance result and never reopens assignment/clearance state. Vacant-month utilities remain deferred unless separately activated; no new A report/CSV/notification or F16 QR/self-service implementation is assigned to C-F15.

## P07 source-driven reconciliation (not an invented approval)

Two unaccepted blocked draft ACs (001-04 and009-01) are explicitly refined in upstream-reconciliation.md for D's recorded BA-9 field restriction: C still computes authoritative aggregate positive debt across all student invoices, but D's transport is debt-present/categories/reference, not amounts. Finance/A monetary query remains authoritative. All original IDs,parents,statuses,BRs and source paths remain; no ready/implemented claim or approved historical AC is silently superseded. Historical user P02 Q5 remains verbatim; this later requested alignment narrows the offered D transport for the current reviewed source.

Merged constitution2.4.0 global order controls; C offers the later billing guard to D, not D row-lock callbacks to C. Residency stay UUID and FINAL→one review item/no auto reopen are decided in the pinned D record; no repeated question is required for those decisions. Actual D adapter/feed consumer and exact C/A/D signatures are still delivery/review dependencies.

Source format and base-source lock blockers are resolved by merged main and actual checker execution, not agent-edited tools/hashes. Canonical registry now registers F15 as draft/blocked only; review/G2/G6 remain separate. File storage uses finance-owned bounded BYTEA (independent adoption of PR55 pattern); no S3 credential requirement. Common audit viewer/report/CSV remain A-owned. PostedBalanceQuery's upstream15000-invoice/3s target is recorded but NOT measured, with a planned real PostgreSQL acceptance proof, not a new invented business rule.
