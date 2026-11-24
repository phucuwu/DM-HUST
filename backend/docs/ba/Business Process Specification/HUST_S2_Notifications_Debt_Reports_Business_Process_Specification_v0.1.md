# Business Process Specification: Application and Invoice Notifications with Debt Reports

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.1  
**Status:** BA Draft  
**Date:** 24/11/2026  
**Sprint task:** WBS 2.08

## 1 Overview

### 1.1 Purpose and scope

Show students in-app notices for recorded application and financial outcomes. Let authorized staff reconcile outstanding debt and export the same report to CSV. Keep sensitive business changes traceable using the originating records.

### 1.2 Actors and access

- **Student:** read notices addressed to them and open their own authorized records.
- **Accommodation Staff:** own application, appeal and residency outcomes. The draft proposes viewing related history in the same authorized scope as the source business process.
- **Finance Staff:** own invoice, payment and debt outcomes. The draft proposes a scoped finance-only debt report and CSV export for Sprint 2.
- **DMS:** create and track notices for recorded outcomes and calculate reports from the balance basis in 2.06.

Housing Manager and System Administrator need an explicit grant to see financial details or audit records. A role's operational access alone does not grant report or export access. [Role responsibilities](Sprint_2_Role_Responsibilities_Decision.md) · [Permission matrix](../access-control-matrix.md)

### 1.3 Sources and decision status

WBS 2.08 supplies in-app notices, debt CSV and audit coverage. The charter determines the confirmed payment basis. Producer BSPs own application, assignment, invoice and payment decisions. Event coverage, notice handling, report presentation and audit review below are draft recommendations.

- [Sprint plan, WBS 2.08](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter, sections 5.1 and 6.3.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Auth v0.4, own-record and staff access boundaries](Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md)

### 1.4 Definitions

- **Business event:** a recorded outcome from an owning process, such as application rejection, room allocation or invoice issuance.
- **Notice:** a recipient-specific message linked to that event. Its availability and read status are separate from the source workflow.
- **Report reference:** the as-of date and time shared by report details, totals and export. The proposal uses the 2.06 posted-balance basis.
- **Audit history:** source-linked records of sensitive actions, including actor, timestamps and resulting business changes.

## 2 Business processes

### 2.1 Select events, recipients and content

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-01 |
| Primary actor | The owning accommodation or finance process and DMS. |
| Trigger | An in-scope business outcome has been recorded. |
| Basis | WBS 2.08 in-app notices and correct-recipient requirement. The following coverage is proposed under NOT-Q01. |

The draft proposes the following student notices. Each recipient is the owner of the related record.

| Recorded outcome | Source | Proposed content and destination |
| --- | --- | --- |
| Application approved or rejected | 2.04 | Outcome and application reference. Open the student's own application for the details. |
| Appeal decided | 2.04 | Appeal outcome and application link. |
| Room allocated, transferred or cancelled, or cancellation request decided | 2.05 | Assignment or request reference and outcome. Open the corresponding own-assignment record. |
| Invoice issued or a posted adjustment changes the amount owed | 2.06 | Invoice reference and outcome. Link to the current itemized invoice and due information. |
| Payment claim confirmed or rejected, or a confirmed posting corrected | 2.07 | Claim or invoice reference and outcome. Link to the student's history for the current balance and permitted reason. |

Use each staff workflow's scoped work list for pending reviews. An approved cancellation request produces one student notice covering the decision and the cancelled assignment. The proposed Sprint 2 notice policy uses in-app notices for recorded outcomes. Extra channels, reminders and staff copies require a separate decision. Keep message text limited to the action, reference and next step. Present detailed reasons, financial amounts and supporting documents through the authorized source record.

### 2.2 Create, read and recover notices

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-02 |
| Primary actor | DMS for delivery. Student for reading. |
| Trigger | An outcome matches the event policy or a recipient opens their inbox. |
| Basis | WBS 2.08 notices. Deduplication, delivery handling and read behavior are proposed under NOT-Q02. |

1. Use the recorded event identity to resolve the student who owns the source record. Create one logical in-app notice per event and recipient. A retried event or repeated page load does not create another notice.
2. Make the notice available Unread with its time, source reference and short summary. Record Read when that student opens it or marks it as read.
3. On opening a notice or its link, recheck the recipient's account and current access to the underlying record. If the record is unavailable to the viewer, show a generic result without disclosing its details.
4. Record failures separately from the owning outcome. The draft proposes up to three creation attempts in total. After that, expose the exception to the authorized owning team for review. A retry targets the same logical notice.
5. A later correction is a new source event. Link its notice to the current record and retain the earlier notice as history, subject to the retention decision.

Publication, delivery attempt and read state leave the source outcome unchanged. In 2.04 the appeal period starts when the rejection is visible in DMS. Notice delivery or reading is independent of that date.

### 2.3 Generate, reconcile and export a debt report

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-03 |
| Primary actor | Finance Staff with a scoped report grant. |
| Trigger | Staff requests an outstanding balance view or matching CSV. |
| Basis | WBS 2.08 debt CSV and reconciliation, and 2.06 balance basis. Filters, presentation and access are proposed under NOT-Q03. |

1. Select the report reference, defaulting to now, and narrow the permitted results by student, billing month or balance status. The draft defaults to positive outstanding invoices and allows settled invoices and credits to be included for reconciliation. Apply the viewer's record scope before filtering and aggregating.
2. For each issued invoice in the reference and scope, read original charges, posted adjustments and net confirmed receipt postings through 2.06. Use events posted at or before the reference. Link billing periods to the invoice's original month, even when a receipt is posted later. Exclude Pending, rejected and withdrawn claims from posted amounts.
3. Show one detail row per invoice with an invoice reference, permitted student ID/name, billing month, due date, original charges, net adjustments, adjusted charges, net confirmed receipts, outstanding and separate credit. A student's total is the sum of that student's visible positive outstanding amounts. The report may show overdue outstanding separately using the 2.06 due-date boundary.
4. Sum the detail rows under the same scope, filters and reference. Reconcile to the 2.06 balances. Keep credits separate from positive outstanding. The draft leaves building subtotals outside the baseline because a transferred student can have lines from several buildings on one invoice.
5. Label the report with the reference, coverage and applied filters. If a needed balance is incomplete or fails reconciliation, flag the affected result and withhold a final reconciled total and CSV for that result. Return a zero total only when the available, complete set confirms zero.
6. For CSV, recheck finance export authority and scope. Export the same detail rows, columns and reference that the reviewer saw, including the report reference on each row. Ask for a refreshed report if the permitted result changed before export. Record the exporter, reference, permitted filters and counts for audit.

**Review example.** Original charges of 1,000,000 VND plus a 50,000 VND net adjustment less 400,000 VND in confirmed receipts leave 650,000 VND outstanding. A Pending claim for 200,000 VND has no effect. A 20,000 VND credit on another invoice stays separate from the 650,000 VND under the draft proposal.

### 2.4 Review the trail of sensitive changes

| Field | Value |
| --- | --- |
| Process ID | PR-S2-NOT-04 |
| Primary actor | Explicitly authorized staff within the source process scope. |
| Trigger | Staff investigates a business decision, discrepancy or correction. |
| Basis | WBS 2.08 audit log and the originating business rules. Viewer and export policy is proposed under NOT-Q04. |

1. Record sensitive changes where they occur. The proposal covers intake publication, application edits and withdrawals, reviews, appeals and ranking-input corrections, assignment lifecycle and cancellation decisions, billing issuance and adjustments, bank-instruction changes, payment decisions and reversals, and report exports.
2. Find events by authorized record reference, event type, actor and time range. Show the operation, actor and role, recorded time, effective time where applicable, source record, changed business values and any reason required by the originating process.
3. Preserve original and linked correcting entries. For a staff cancellation decision with an optional reason under 2.05, the reviewer and outcome are still recorded. For application ranking, audit authorized input corrections. Manual ranking overrides are prohibited in 2.04.
4. Restrict audit visibility and source links to current permissions. Keep credentials, copies of raw receipts and supporting profile files out of the audit view. Retrieve evidence separately through its authorized source record.
5. If an expected history entry is unavailable, identify the gap in the review. Retention and any separate audit export require BA review before delivery.

This process describes audit access within authorized workflows. A separate campus-wide audit viewer is a scope decision for the BA.

## 3 Business rules

| Basis | Rule |
| --- | --- |
| Source: WBS 2.08 | Use in-app notices for the correct recipients, reconcile debt CSV totals and audit sensitive changes. |
| Source: Charter section 6.3.4 | Confirmed receipts determine payment effects on balances. |
| Source: 2.04 BA decisions | The appeal clock depends on rejection visibility in DMS. Ranking corrections follow the reviewed-input policy. |
| Proposal: BR-S2-NOT-01 | Delivery and read status are independent of application, assignment, invoice and payment status. |
| Proposal: BR-S2-NOT-02 | Notice links, reports and exports enforce current operation and record permissions. |
| Proposal: NOT-Q03 | Details, totals and CSV use one report reference, one scope and the 2.06 balance basis. |

## 4 Cross-process handoffs

| Counterpart | Information exchanged |
| --- | --- |
| [2.04 Applications](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md) | Recorded review and appeal decision, student and application reference. Preserve the rejection's directly visible date. |
| [2.05 Allocation and residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Assignment and cancellation outcomes. The assignment event is immediate allocation. |
| [2.06 Billing and debt](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md) | Invoice and adjustment postings, positive outstanding, separate credit and balance coverage at the report reference. |
| [2.07 Payments](HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md) | Recorded payment outcomes for notices and net confirmed postings for the 2.06 report basis. |

## 5 Proposals for BA review

| ID | Draft recommendation for BA review |
| --- | --- |
| NOT-Q01 | In-app owner notices for the outcomes in section 2.1. Staff processes their scoped work lists. Confirm coverage, reminder needs and any staff notices or extra channels. |
| NOT-Q02 | One notice per event and recipient, with independent Unread and Read states and up to three creation attempts. Confirm whether failed notices need a staff queue, retry limit and whether any categories can be muted. |
| NOT-Q03 | Scoped finance-only CSV, posted balances as of a stated reference and one row per invoice. Confirm permitted finance scope, historical coverage, any aging bands and a building attribution rule if building reports are required. |
| NOT-Q04 | Show sensitive history within source-process permissions, without copying restricted evidence into notices or audit views. Confirm retention, any extra audit access and audit export scope. |

## 6 Review scenarios

| Scenario | Expected result under this draft |
| --- | --- |
| An application rejection creates a notice late or its delivery fails. | The rejection remains visible in the application. Appeal timing comes from the source record. |
| The same invoice-issued event is delivered twice. | The student has one logical notice. The invoice remains issued once. |
| A student opens another student's record through a notice link. | Recheck access and disclose no protected record. |
| A Pending upload is followed by a confirmed partial payment. | The upload alone leaves debt unchanged. The posted receipt reduces the affected positive balance once. |
| A debt report includes two invoices for a student, one outstanding and one in credit. | Positive outstanding and credit are reported separately. Detailed rows and CSV reconcile to the same reference. |
| Report inputs are incomplete. | Flag the affected balance and withhold a final reconciled CSV. |
| Staff loses report scope after opening a report. | The export must be reauthorized and generated from permitted rows. |
| A verified posting is later reversed. | The authorized reviewer can see the original and correction times. Reports at earlier references use only earlier postings. |

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Expanded recipient policy, notice handling, debt report and CSV reconciliation, and sensitive-change audit flows for BA review. |
