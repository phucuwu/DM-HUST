# Business Process Specification: Invoice Viewing, Bank Transfer and Payment Confirmation

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.1  
**Status:** BA Draft  
**Date:** 24/11/2026  
**Sprint task:** WBS 2.07

## 1 Overview

### 1.1 Purpose and scope

Students can inspect their own issued invoices, make bank transfers using DMS instructions and submit evidence. Finance Staff checks actual receipt and records the confirmed transaction. Bank transfers and access to bank records occur outside DMS.

### 1.2 Actors and access

- **Student:** view invoices and payment history and submit evidence for their own issued obligations. The usual Active account and approved profile gate applies. Own-invoice access remains available after a stay ends while the student still meets the account/profile gate.
- **Finance Staff:** verify and confirm receipts within their authorized financial scope. The draft proposes scoped Finance permissions for bank instructions, rejected-claim handling and payment corrections.
- **Bank:** holds the actual transfer and receipt record used by Finance Staff.

The charter gives payment confirmation to Finance Staff. Interpret WBS 2.07's generic admin role in that scope. [Role responsibilities](Sprint_2_Role_Responsibilities_Decision.md) · [Project charter](../HUST_Dormitory_Management_Project_Charter_v0.4.md)

### 1.3 Sources and decision status

Source rules cover ownership, Pending uploads, Finance confirmation, repeated-confirmation safety and multiple transactions per obligation. Instruction details, claim lifecycle and financial correction policies in this draft are proposals listed in section 5.

- [Sprint plan, WBS 2.07](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Auth v0.4, student-service access](Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md)
- [2.06 Billing and debt, invoice and balance basis](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md)

### 1.4 Payment and settlement states

| Record | Meaning |
| --- | --- |
| Pending evidence | A student reports a transfer that staff has yet to confirm. It changes no financial balance. |
| Confirmed evidence | Finance verified the receipt and posted a linked confirmed transaction. Later posting corrections remain visible separately. |
| Rejected or Withdrawn evidence | The claim was declined by Finance or withdrawn before decision by the student. Both remain in history and change no balance. |
| Confirmed receipt | The actual bank transaction, identified from trusted receipt data. Under the proposal, it has at most one active posting against a single invoice. |
| Invoice settlement | Derived from current adjusted charges and net confirmed receipts under 2.06. The proposed display is Unpaid, Partially Paid, Paid or Settled by adjustment. Overdue and credit are separate indicators. |

A positive charge is Unpaid when there is no net confirmed receipt, Partially Paid when some amount remains due after receipt, and Paid when confirmed funds cover it. An adjusted charge of zero is Settled by adjustment. Show any excess receipt separately as credit under 2.06. Overdue begins after the due date ends in Vietnam time if a positive outstanding amount remains.

## 2 Business processes

### 2.1 View invoice and obtain transfer instructions

| Field | Value |
| --- | --- |
| Process ID | PR-S2-PAY-01 |
| Primary actor | Student |
| Trigger | A student opens an issued invoice or its payment instructions. |
| Basis | WBS 2.07 own-invoice history and bank-transfer QR. Instruction management is proposed under PAY-Q02. |

1. List and open only invoices belonging to the authenticated student. Show issue/due dates, original charges, adjustments, confirmed transactions, claim statuses, outstanding and any credit.
2. For a positive balance, retrieve the authorized receiving bank, beneficiary, account and invoice transfer reference. The draft proposes Finance Staff maintains approved destination details and records changes with their effective times and reasons.
3. Display the human-readable transfer fields with the QR and the current outstanding amount as the suggested amount. Use the same invoice reference on all transfers for that invoice. The reference identifies the invoice. The bank's receipt identifier distinguishes separate installments.
4. The student checks the destination, amount and reference in their bank and makes the transfer there. The charter permits multiple confirmed transfers against the same invoice.
5. If QR rendering is unavailable, show the same approved transfer fields in text. If authorized destination details are unavailable, leave instructions unavailable and keep the invoice readable. For a settled invoice, hide new transfer instructions and retain history and the ability to report a transfer already sent under section 2.2.

Viewing an invoice or scanning its QR leaves claim and settlement states unchanged. Recheck ownership when opening any invoice or evidence reference from a link.

### 2.2 Submit or withdraw evidence of a transfer

| Field | Value |
| --- | --- |
| Process ID | PR-S2-PAY-02 |
| Primary actor | Student |
| Trigger | A student reports an external transfer or withdraws a Pending claim. |
| Basis | WBS 2.07 Pending evidence. Claim fields and withdrawal are proposed. |

1. Select an owned issued invoice. Provide the reported transfer date, amount, bank reference and readable supporting receipt. Check required information, ownership and permitted file rules.
2. Record a Pending claim with its own reference, invoice link, evidence reference and submission time. Show that Finance Staff review is pending. Make the item available in the scoped review queue.
3. An exact repeat of the same submission returns the existing claim under the proposal. Separate transfers can each have a pending claim against the same invoice. A reported reference alone does not prove a duplicate bank receipt.
4. A student may withdraw their own Pending claim before a finance decision under the draft proposal. Keep the claim and withdrawal in history and remove it from pending review. Receipt of funds at the bank is unaffected.
5. If Finance has already decided the claim, preserve that result. Correct rejected claim information through a new linked submission under section 2.4.

A claim may report a transfer already made when its invoice became settled in the interim. Finance still checks for a distinct actual receipt, and any excess follows the credit proposal. Invalid or unauthorized submissions create no claim. Evidence submission alone never marks an invoice Paid.

### 2.3 Verify receipt and confirm payment

| Field | Value |
| --- | --- |
| Process ID | PR-S2-PAY-03 |
| Primary actor | Finance Staff |
| Trigger | A Pending claim is ready for review. |
| Basis | Charter section 6.3.4 and WBS 2.07 duplicate-safe confirmation. Exact receipt and exception policy is proposed. |

1. Open the invoice and claim within scope. Compare the claim with the independently accessed bank receipt or statement for an authorized receiving account. A screenshot or claimed amount by itself is insufficient.
2. Verify the destination, actual received amount and currency, bank receipt identity, received date and the link to this obligation. A supported historical destination can be checked against the bank instructions effective at the time. When the transfer is ambiguous or covers several invoices, keep it unresolved under the draft rather than post it to an inferred invoice.
3. Check for the same bank receipt in existing postings and linked corrections. The proposed receipt identity is the bank's stable transaction identifier in its receiving account scope. A matching submitted reference alone is insufficient to merge or approve records.
4. If funds and the invoice link are verified, post the actual received amount against that invoice and record the confirmation actor, bank receipt identity and confirmation time. The receipt posting, claim decision and resulting balance must agree. The same receipt can affect at most one obligation at a time under the proposal.
5. Recalculate the invoice through 2.06 using net confirmed funds. A partial receipt leaves the remaining amount due. A distinct receipt exceeding what is due is recorded once and the excess is shown as a credit against that invoice. Publish the recorded decision for the student and 2.08.
6. A repeated or simultaneous confirmation of the same receipt cannot create a second posting. If another invoice already received credit for that receipt, leave the disputed claim unresolved for Finance review and protect the other invoice's details.
7. If funds cannot yet be verified, keep the claim Pending or reject it with a reason under the draft. An unmatched incoming receipt cannot affect an obligation until Finance establishes a valid link. In the baseline proposal, an unmatched receipt stays with Finance until it can be linked to a student claim and a valid obligation. Posting without a claim is a separate decision under PAY-Q04.

**Review example.** An adjusted invoice of 1,000,000 VND with a confirmed 400,000 VND transfer has 600,000 VND outstanding. A second, distinct confirmed transfer of 700,000 VND clears the outstanding and leaves 100,000 VND credit on that invoice.

### 2.4 Resolve a rejected claim or incorrect posting

| Field | Value |
| --- | --- |
| Process ID | PR-S2-PAY-04 |
| Primary actor | Student for resubmission. Authorized Finance Staff for investigation and posting correction. |
| Trigger | A claim is rejected, or a confirmed posting is disputed or found incorrect. |
| Basis | Charter section 6.3.4 requires transaction history. Resubmission and financial correction below are proposals. |

1. Display the claim, outcome and permitted reason separately from confirmed amounts. A student may submit a new claim with corrected information against the same invoice after rejection or withdrawal. Preserve old claim records and apply the same confirmation checks.
2. Finance Staff investigates the original evidence, bank receipt and posting. For a wrong posting, the draft proposes an authorized, linked reversal with a mandatory reason and time. Keep the original posting visible in the audit history.
3. If funds were verified but linked to the wrong invoice, correct the link through a recorded reversal and, once verified, a linked posting to the correct authorized obligation under the same bank receipt identity. When the correct obligation is known, record the linked correction and both balance changes together. If it is still unknown, keep the reversed receipt in the finance exception list until the link is verified. Retain the earlier decision and actor.
4. Recompute affected balances and disclose the permitted correction to the affected students. If a reversal invalidates a posting, do not treat it as a new bank transfer or delete its history. Funds returned to a payer require a separate refund policy.
5. Leave a contested, unidentified or split-invoice payment with Finance for resolution. Excess credit remains associated with its invoice pending any later approved refund or reallocation. No unilateral credit transfer or cross-invoice netting is included in the draft.

## 3 Business rules

| Basis | Rule |
| --- | --- |
| Source: Charter section 6.3.4 | Finance Staff confirms payment against a valid obligation. Multiple confirmed transactions can settle one obligation. |
| Source: WBS 2.07 | Students view their own invoices. Uploads remain Pending until confirmation. Duplicate confirmation is safe. |
| Proposal: BR-S2-PAY-01 | Use the verified bank receipt identity to prevent duplicate financial effect. Linked corrections preserve the bank receipt identity. |
| Proposal: BR-S2-PAY-02 | Bank instructions and student evidence have no effect on settlement. Settlement follows posted balances from 2.06. |
| Proposal: PAY-Q03 | Preserve posting corrections and separate excess credit from positive debt. |

## 4 Cross-process handoffs

| Counterpart | Information exchanged |
| --- | --- |
| [2.06 Billing and debt](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md) | Invoice reference, adjusted charges, due date and scope. Return confirmed receipt postings and linked reversals with recorded times. Use its outstanding and credit definitions. |
| [2.05 Allocation and residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Finance balance and clearance indicators supplied through 2.06. Receipt review and payment evidence remain in Finance scope. |
| [2.08 Notifications and debt reports](HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md) | Posted decisions, invoice references and allowed recipient context. Claims are excluded from confirmed balance totals until a receipt is posted. |

## 5 Proposals for BA review

| ID | Draft recommendation for BA review |
| --- | --- |
| PAY-Q01 | Keep claim and settlement states separate. Allow withdrawal while Pending, corrected submission after rejection or withdrawal, and owner history on settled invoices. Confirm display names and any claim expiry. |
| PAY-Q02 | Use Finance-controlled transfer details, stable invoice references and one active posting per bank receipt. Confirm permitted receiving accounts, bank reference/QR format, evidence limits and whether split-invoice transfer handling is needed. |
| PAY-Q03 | Post actual receipt and show excess as linked credit. Reverse or correct a wrong posting with a reason and audit history. Confirm correction authority and whether refunds, credit application or external disputes need their own process. |
| PAY-Q04 | Check independent bank receipt or statement data. Confirm proof accepted for manual review, whether a second approver is required and whether posting should be allowed without a student claim. The draft uses a student claim for posting. |

## 6 Review scenarios

| Scenario | Expected result under this draft |
| --- | --- |
| A student opens a different student's invoice or receipt link. | Deny access without exposing the record or its existence. |
| The QR cannot display while approved destination details are available. | Show the same transfer fields in readable text. |
| A student uploads a receipt or withdraws a Pending claim. | Maintain the claim history and leave posted debt unchanged. |
| Two staff members confirm the same bank receipt. | Post the receipt once and calculate the balance once. An attempt for another invoice needs resolution. |
| Finance verifies a smaller transfer than the total due. | Record the actual verified amount and retain the remaining balance. |
| A second transfer exceeds the remaining amount. | The balance is settled and excess is displayed as invoice credit, separate from other debt. |
| A posted receipt is reversed or moved to the correct invoice. | Preserve history, recompute balances from linked postings and keep at most one active posting. |
| An account holds only the System Administrator role. | It has no payment confirmation grant. |

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Expanded invoice access, transfer instructions, claims, confirmation, credit and correction for BA review. |
