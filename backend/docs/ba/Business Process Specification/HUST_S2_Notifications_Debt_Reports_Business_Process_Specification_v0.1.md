# Business Process Specification: Application and Invoice Notifications with Debt Reports

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.2\
**Status:** BA approved for implementation within the recorded scope\
**Date:** 29/11/2026\
**Sprint task:** WBS 2.08

## 1 Overview

### 1.1 Purpose and scope

Show students in-app notices for recorded application, residency and financial outcomes, and email those notices when the student's business-email preference enables delivery. Send the agreed payment reminders through the enabled channels. Let authorized staff reconcile outstanding debt and export the same report to CSV. Keep sensitive business changes traceable using the originating records.

### 1.2 Actors and access

- **Student:** read notices addressed to them and open their own authorized records.
- **Accommodation Staff:** own application, appeal and residency outcomes. Review related history in the same authorized scope as the source business process and handle its failed deliveries.
- **Finance Staff:** own invoice, payment and debt outcomes. Every Active Finance Staff member may view financial audit history, handle financial delivery failures and view/export debt reports across the dormitory.
- **DMS:** create and track notices for recorded outcomes and calculate reports from the balance basis in 2.06.

The Finance Staff grant in NOT-Q03 explicitly includes dormitory-wide debt-report viewing and CSV export. Accommodation audit access follows the source operational scope. Other staff roles need explicit grants for financial details and audit access. [Role responsibilities](Sprint_2_Role_Responsibilities_Decision.md) · [Permission matrix](../access-control-matrix.md)

### 1.3 Sources and decision status

WBS 2.08 supplies in-app notices, debt CSV and audit coverage. The charter determines the confirmed payment basis. Producer BSPs own application, assignment, invoice and payment decisions. Section 5 records the approved event coverage, channels, reminder policy, delivery handling, reports, audit access and retention.

- [Sprint plan, WBS 2.08](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter, sections 5.1 and 6.3.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Auth v0.4, own-record and staff access boundaries](Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md)

### 1.4 Definitions

- **Business event:** a recorded outcome from an owning process, such as application rejection, room allocation or invoice issuance.
- **Notice:** a recipient-specific message linked to that event. Its availability and read status are separate from the source workflow.
- **Report reference:** the as-of date and time shared by report details, totals and export. Use the approved 2.06 posted-balance basis.
- **Audit history:** source-linked records of sensitive actions, including actor, timestamps and resulting business changes.

## 2 Business processes

### 2.1 Select events, recipients and content

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-01 |
| Primary actor | The owning accommodation or finance process and DMS. |
| Trigger | An in-scope business outcome has been recorded. |
| Basis | WBS 2.08 in-app notices and correct-recipient requirement. Coverage follows approved NOT-Q01. |

Create the following student notices. Each recipient is the owner of the related record.

| Recorded outcome | Source | Content and destination |
| --- | --- | --- |
| Application approved or rejected | 2.04 | Outcome and application reference. Open the student's own application for the details. |
| Appeal decided | 2.04 | Appeal outcome and application link. |
| Room allocated, transferred or cancelled, or cancellation request decided | 2.05 | Assignment or request reference and outcome. Open the corresponding own-assignment record. |
| Invoice issued or a posted adjustment changes the amount owed | 2.06 | Invoice reference and outcome. Link to the current itemized invoice and due information. |
| Payment claim confirmed or rejected, or a confirmed posting corrected | 2.07 | Claim or invoice reference and outcome. Link to the student's history for the current balance and permitted reason. |

Use each staff workflow's scoped work list for pending reviews. An approved cancellation request produces one student notice covering the decision and cancelled assignment. Deliver student outcome notices in DMS and by email unless the student opts out of business emails. Business emails are enabled by default. Students may opt out of these emails while retaining all in-app notices. Credential and recovery emails follow the required 2.03 workflows. Keep message text limited to action, reference and next step, with details accessible through the authorized source record.

Send payment reminders three days before the invoice due date and on the first overdue day, using Vietnam calendar dates. Recheck for a positive posted outstanding balance. A Pending payment claim leaves that balance and reminder eligibility unchanged until Finance confirms receipt. Each reminder produces an in-app notice and, when enabled, an email. Staff finds new work through its authorized work lists.

### 2.2 Create, read and recover notices

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-02 |
| Primary actor | DMS for delivery. Student for reading and business-email preference. Authorized owning staff for failure recovery. |
| Trigger | An outcome matches the event policy or a recipient opens their inbox. |
| Basis | WBS 2.08 notices. Deduplication, delivery handling, preference and recovery follow approved NOT-Q02. |

1. Resolve the owner from the recorded source event. Create one logical notice per event and recipient. Identify each due-date reminder by its invoice and reminder occurrence. Retries and page loads reuse the logical notice.
2. Make the in-app notice available Unread with time, reference and summary. Record Read when the student opens or marks it read. Track email delivery separately, honoring the business-email preference. Apply the preference to outcome and reminder emails.
3. On opening a notice or its link, recheck the recipient's account and current access to the underlying record. If the record is unavailable to the viewer, show a generic result without disclosing its details.
4. Track failures separately from the owning outcome and retain completed channel deliveries. Use up to three total delivery attempts for a failed delivery. After retries are exhausted, put the failure in the authorized Accommodation or Finance team's queue for review and retry after the cause is resolved. A retry targets the same logical notice and failed delivery. An email suppressed by preference follows the selected preference.
5. A later correction is a new source event. Link its notice to the current record and retain the earlier notice as history, subject to the approved retention in section 2.5.

Publication, delivery attempt and read state leave the source outcome unchanged. In 2.04 the appeal period starts when the rejection is visible in DMS. Notice delivery or reading is independent of that date.

### 2.3 Generate, reconcile and export a debt report

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-03 |
| Primary actor | Any Active Finance Staff member with the approved dormitory-wide report and CSV grant. |
| Trigger | Staff requests an outstanding balance view or matching CSV. |
| Basis | WBS 2.08 debt CSV and reconciliation, and 2.06 balance basis. Filters, presentation and access follow approved NOT-Q03. |

1. Select the report reference, defaulting to now, and narrow the permitted results by student, billing month or balance status. Default to positive outstanding invoices and allow settled invoices and credits to be included for reconciliation. Apply the viewer's record scope before filtering and aggregating.
2. For each issued invoice in the reference and scope, read original charges, posted adjustments and net confirmed receipt postings through 2.06. Use events posted at or before the reference. Link billing periods to the invoice's original month, even when a receipt is posted later. Exclude Pending, rejected and withdrawn claims from posted amounts.
3. Show one detail row per invoice with an invoice reference, permitted student ID/name, billing month, due date, original charges, net adjustments, adjusted charges, net confirmed receipts, outstanding and separate credit. A student's total is the sum of that student's visible positive outstanding amounts. Show outstanding and overdue totals using the 2.06 due-date boundary.
4. Sum the detail rows under the same scope, filters and reference. Reconcile to the 2.06 balances. Keep credits separate from positive outstanding. Sprint 2 uses invoice detail and student totals. Building attribution and aging-band totals are outside the approved report scope. Cover retained posted history at the selected reference and label its actual coverage.
5. Label the report with the reference, coverage and applied filters. If a needed balance is incomplete or fails reconciliation, flag the affected result and withhold a final reconciled total and CSV for that result. Return a zero total only when the available, complete set confirms zero.
6. For CSV, recheck finance export authority and scope. Export the same detail rows, columns and reference that the reviewer saw, including the report reference on each row. Ask for a refreshed report if the permitted result changed before export. Record the exporter, reference, permitted filters and counts for audit.

**Review example.** Original charges of 1,000,000 VND plus a 50,000 VND net adjustment less 400,000 VND in confirmed receipts leave 650,000 VND outstanding. A Pending claim for 200,000 VND has no effect. A 20,000 VND credit on another invoice stays separate from the 650,000 VND under the approved credit policy.

### 2.4 Review the trail of sensitive changes

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-04 |
| Primary actor | Explicitly authorized staff within the source process scope. |
| Trigger | Staff investigates a business decision, discrepancy or correction. |
| Basis | WBS 2.08 audit log and the originating business rules. Access and retention follow approved NOT-Q04. |

1. Record sensitive changes where they occur. Audit coverage includes intake publication, application edits and withdrawals, reviews, appeals and ranking-input corrections, assignment lifecycle and cancellation decisions, billing issuance and adjustments, bank-instruction changes, payment decisions and reversals, and report exports.
2. Find events by authorized record reference, event type, actor and time range. Show the operation, actor and role, recorded time, effective time where applicable, source record, changed business values and any reason required by the originating process.
3. Preserve original and linked correcting entries. For a staff cancellation decision with an optional reason under 2.05, the reviewer and outcome are still recorded. For application ranking, audit authorized input corrections. Manual ranking overrides are prohibited in 2.04.
4. Restrict audit visibility and source links to current permissions. Keep credentials, copies of raw receipts and supporting profile files out of the audit view. Retrieve evidence separately through its authorized source record.
5. If an expected history entry is unavailable, identify the gap in review. Apply section 2.5 retention. Sprint 2 provides history review within DMS and the agreed debt-report CSV.

Every Active Finance Staff member may review financial audit history across the dormitory. Accommodation audit history follows its source-process permissions. A cross-domain audit viewer and separate audit-history export are outside this approved scope.

### 2.5 Retain notices, financial records and accommodation audit history

| Record class | Approved retention |
| --- | --- |
| In-app notices | Retain for 12 months after creation, then delete notice records. The source application, assignment, financial records and audit history follow their own policies. |
| Records supporting issued charges and confirmed receipts, including linked financial audit trails | Retain for at least 10 years from the end of the relevant accounting year. Extend retention while a linked balance or dispute remains unresolved and for applicable longer requirements. |
| Accommodation audit history for applications, appeals, allocations, cancellations and residency changes | Retain for five years after the related application or stay closes. Extend retention for open appeals or investigations. Entries required to explain retained financial records follow the longer financial rule. |

Preserve links and the basis needed to reproduce financial reports throughout the applicable retention period. Retention expiry requires the applicable archival/disposal process, including accounting-document disposal requirements. Define storage, archive retrieval, eligible cleanup and dependency checks during technical refinement.

The financial period is the approved DMS policy for the stated record class. It was informed by the Accounting Law's minimum for documents used directly in accounting books and financial statements, with ordinary periods counted from accounting year-end. Record classification and any longer applicable university or statutory schedule must be reflected in implementation. [Accounting Law, Article 41](https://congbao.chinhphu.vn/van-ban/van-ban-hop-nhat-so-41-vbhn-vpqh-469126/63459.htm) and [detailed rules, Articles 13 to 16](https://congbaocdn.chinhphu.vn/CongBaoCP/VanBan/2019/1/28196/25394-1-2019107-10802-vbhn-btc.pdf).

## 3 Business rules

| Basis | Rule |
| --- | --- |
| Source: WBS 2.08 | Use in-app notices for the correct recipients, reconcile debt CSV totals and audit sensitive changes. |
| Source: Charter section 6.3.4 | Confirmed receipts determine payment effects on balances. |
| Source: 2.04 BA decisions | The appeal clock depends on rejection visibility in DMS. Ranking corrections follow the reviewed-input policy. |
| BA decision: BR-S2-NOT-01 | Delivery and read status are independent of application, assignment, invoice and payment status. |
| BA decision: BR-S2-NOT-02 | Notice links, reports and exports enforce current operation and record permissions. |
| BA decision: NOT-Q03 | Details, totals and CSV use one report reference, one scope and the 2.06 balance basis. |

## 4 Cross-process handoffs

| Counterpart | Information exchanged |
| --- | --- |
| [2.04 Applications](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md) | Recorded review and appeal decision, student and application reference. Preserve the rejection's directly visible date. |
| [2.05 Allocation and residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Assignment and cancellation outcomes. The assignment event is immediate allocation. |
| [2.06 Billing and debt](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md) | Invoice and adjustment postings, positive outstanding, separate credit and balance coverage at the report reference. |
| [2.07 Payments](HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md) | Recorded payment outcomes for notices and net confirmed postings for the 2.06 report basis. |

## 5 BA decisions and approval

The BA user approved the consolidated walkthrough decisions on 29/11/2026 with the message **"approve"** in this conversation. This section records that human approval and the agreed scope and deferrals.

| ID | Approved decision and rationale |
| --- | --- |
| NOT-Q01 | Send listed student outcome notices in DMS and by email. Add reminders three days before the due date and on the first overdue day while positive posted debt remains. Pending claims do not reduce reminder eligibility. Staff processes pending work through authorized work lists. |
| NOT-Q02 | Preserve one logical notice per event/recipient and independent in-app read state. Students may opt out of business emails while retaining in-app notices. Credential/recovery email follows 2.03. After three delivery attempts, expose failures to the authorized owning team for review and retry. |
| NOT-Q03 | All Active Finance Staff may view and export dormitory-wide reports. Use retained financial events posted at or before the chosen reference. Show invoice rows, student totals, outstanding and overdue totals, and separate credits. Filter by student, billing month and balance status. CSV must match the report reference and rows. Building subtotals and aging bands are outside Sprint 2 scope. |
| NOT-Q04 | Any Active Finance Staff member may review financial audit history across the dormitory. Accommodation history follows source-process permissions. Provide audit review within DMS. The approved export is debt CSV. Retain in-app notices for 12 months from creation, financial records and linked audit trails for at least 10 years from accounting year-end, and accommodation audit history for five years after application/stay closure. Apply the dependency and unresolved-case extensions in section 2.5. |

Technical refinement covers email preferences, channel delivery tracking, retry scheduling, reminder dispatch timing, retained-history coverage, archive/disposal dependencies and derived acceptance criteria.

## 6 Review scenarios

| Scenario | Expected result |
| --- | --- |
| An application rejection creates a notice late or its delivery fails. | The rejection remains visible in the application. Appeal timing comes from the source record. |
| The same invoice-issued event is delivered twice. | The student has one logical notice. The invoice remains issued once. |
| A student opens another student's record through a notice link. | Recheck access and disclose no protected record. |
| A Pending upload is followed by a confirmed partial payment. | The upload alone leaves debt unchanged. The posted receipt reduces the affected positive balance once. |
| A debt report includes two invoices for a student, one outstanding and one in credit. | Positive outstanding and credit are reported separately. Detailed rows and CSV reconcile to the same reference. |
| Report inputs are incomplete. | Flag the affected balance and withhold a final reconciled CSV. |
| Staff loses report scope after opening a report. | The export must be reauthorized and generated from permitted rows. |
| A verified posting is later reversed. | The authorized reviewer can see the original and correction times. Reports at earlier references use only earlier postings. |
| A student opts out of business emails before an eligible reminder. | Retain the in-app reminder and honor the email preference. |
| A payment claim is still Pending on the first overdue day. | Send the reminder through enabled channels when the posted balance is positive. |
| An enabled channel exhausts three delivery attempts. | Expose the failure in the authorized owning team's queue and retry the failed delivery against the same logical notice. |
| An in-app notice reaches 12 months of age. | Remove the notice under the cleanup policy and preserve the source records under their applicable retention. |
| An accommodation audit entry supports a financial record with a longer retention period. | Apply the longer financial-retention period. |

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Expanded recipient policy, notice handling, debt report and CSV reconciliation, and sensitive-change audit flows for BA review. |
| 0.2 | 29/11/2026 | Consolidated NOT-Q01 to NOT-Q04 decisions, email preferences, reminders, failure queues, Finance reporting/audit grants, retention and the BA user's explicit approval. |
