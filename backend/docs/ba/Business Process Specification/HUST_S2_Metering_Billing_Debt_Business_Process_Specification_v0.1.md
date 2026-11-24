# Business Process Specification: Meter Readings, Monthly Billing and Debt

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.1  
**Status:** BA Draft  
**Date:** 24/11/2026  
**Sprint task:** WBS 2.06

## 1 Overview

### 1.1 Purpose and scope

Use recorded room and residency history, room-type rent schedules and accepted meter readings to issue monthly charges. Keep issued amounts and their corrections traceable, and supply the same balance figures to payment, reporting and checkout. This task covers reading capture and import, charge preview, invoice issuance, adjustments and debt. Task 2.07 owns payment verification and corrections to payment postings.

### 1.2 Actors and access

| Actor | Responsibility |
| --- | --- |
| Finance Staff | Prepare, reconcile and issue monthly charges. Review adjustments and debt. The draft also proposes Finance Staff as the scoped reading operator and utility tariff owner for Sprint 2. |
| Housing Manager | Own room and room-type associations and rent schedules under Room v0.4. |
| Accommodation Staff | Supply recorded residency facts through 2.05. Receive a limited checkout clearance result if the proposal in RES-Q03 is adopted. |
| Student | View their own issued invoices, payment results and balances through 2.07. |

Apply each operation's authorized scope. The billing role uses the financial and residency inputs needed for a charge without acquiring unrestricted student profile or evidence access. [Role responsibilities](Sprint_2_Role_Responsibilities_Decision.md) · [Permission matrix](../access-control-matrix.md) · [Sprint 1 BA decisions, BQ-04](../../reviews/sprint1/01-ba-decisions.md)

### 1.3 Sources and decision status

Source rules require valid readings, reconciled proration, unique reruns and adjustments for issued charges. The charter and Room v0.4 establish the rent source, protection of generated obligations and confirmation basis. Meter ownership, formulas, grouping, timing and correction details in section 2 are draft proposals summarized in section 5.

- [Sprint plan, WBS 2.06](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter, section 6.3.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Room v0.4, effective rents and billing protections](HUST_Room_Management_Process_Specification_v0.4.md)
- [Occupancy specification, effective residency history](../../../../specs/005-occupancy-read-access/spec.md)

### 1.4 Definitions

- **Billing month:** calendar month. The draft uses Vietnam time for the billing calendar and due dates.
- **Meter reading:** a cumulative register value at a recorded instant. Consumption for a billing period is the difference between valid register values covering that period, with any replacement or rollover documented separately.
- **Billable night:** under the proposal, the student is CheckedIn immediately before the local midnight ending that calendar day. Count at most one night per student per day, assigned to the room occupied at that reference.
- **Obligation and invoice:** the draft groups original monthly charges into one student-month obligation and one corresponding invoice. Each rent or utility line records its room and source basis. Posted adjustments and confirmed payments are linked records.
- **Outstanding and credit:** outstanding is the positive balance still owed. Credit is any excess confirmed payment against the same adjusted obligation. The draft reports these separately.

## 2 Business processes

### 2.1 Capture, import and validate meter readings

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-01 |
| Primary actor | Finance Staff as designated reading operator under BIL-Q01. |
| Trigger | The billing period needs utility readings, or a previously accepted reading needs review. |
| Basis | WBS 2.06 meter import and validation. Utility types, register policy and role are proposed. |

The draft covers room-level electricity in kWh and water in cubic metres. Before accepting a reading, establish the room, meter identifier, utility, unit, effective meter assignment and previous accepted register value. Configure the utility tariff separately from room rent.

1. Enter a reading or import a file of readings. Capture the meter, observed time, cumulative value and unit for each row. Review the import with accepted, duplicate and exception rows identified separately.
2. Match each row to the meter serving the room at the relevant time. Check required fields, numeric value and unit, chronological order and coverage between the agreed opening and closing cutoffs. Use the preceding accepted closing reading as the next opening reading and retain the actual observation time. The first usable reading establishes a baseline. A missed cutoff requires resolution before calculating the affected month.
3. Calculate the difference for a continuous register. Flag reversed values, out-of-sequence readings, gaps and unusual consumption that needs review. Show both inputs and the resulting consumption.
4. Treat an identical reading for the same meter and observed time as a duplicate with no additional consumption. Hold a different value for the same meter and time as a conflict. Keep the accepted value until the correction is resolved.
5. For a documented replacement, use the old meter's final value and the new meter's opening value and sum valid segments. For rollover, require the documented register limit and observations needed to establish the delta. If that basis is missing, keep an exception.
6. Finance Staff accepts valid rows and preserves the actor, source, observation time, acceptance time and any exception resolution. The proposal allows valid unrelated rows to proceed while flagged rows remain unresolved.

Missing or unverified input leaves the affected charge incomplete. The draft does not estimate consumption or substitute zero. A corrected reading before invoice issuance requires a new preview. After issuance, preserve the old billing basis and use the adjustment process.

### 2.2 Prepare and reconcile monthly charges

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-02 |
| Primary actor | Finance Staff |
| Trigger | The billing month has ended and the supporting facts are available. |
| Basis | Charter section 6.3.4, Room v0.4 and WBS 2.06. Proration, utility sharing and rounding below are proposed. |

1. Select the month. Gather effective check-in, transfer and departure facts, room-type association and rent for the billed month, accepted meter readings and utility tariffs. Apply any valid scheduled room-type or rent change effective for that month, including when reviewing an earlier projection.
2. Attribute each billable night to the student's effective room at the reference in section 1.4. Keep a CheckedIn stay in the calculation while it continues. An Allocated period or no-show contributes zero nights. A transfer during the day gives that day's night to the room occupied at the reference. A stay that begins and ends before that reference contributes no night for that day.
3. For each applicable room/type segment, calculate monthly rent per student multiplied by billable nights, divided by the actual calendar days in the billed month. Round the student's summed rent to whole VND, with halves rounded up. Round each segment down, then distribute the remaining dong in descending order of fractional remainder, using the earliest segment first for ties. This keeps the displayed lines equal to the rounded rent total. Use only effective room-type rates.
4. For each room and utility, multiply accepted consumption by the tariff applicable to the billing month and round the room charge once to whole VND, with halves rounded up. The draft uses one effective tariff per utility and meter assignment for the month. An unhandled tariff change or missing tariff needs resolution before that charge can issue.
5. Share a room utility charge in proportion to each student's billable nights in that room. Compute shares using every billable resident in the room. For a rounded room charge, round each exact share down, then assign the remaining dong one at a time in descending order of fractional remainder. Break equal remainders by ascending student record ID. A vacant room's utility cost stays separate as dormitory cost under the proposal.
6. Reconcile student shares plus any vacant-room portion to the rounded room charge. Reconcile each student's total to their invoice lines. Show source periods, units, rates, nights, rounding and exceptions in the preview.
7. Block invoices that depend on missing data or unreconciled shares. Keep an unrelated reconciled student-month eligible for issuance under the draft. A staff scope filter must never change the denominator used to calculate an authorized charge.

**Review example.** In a 30-day month, 10 nights at a monthly rent of 1,200,000 VND and 20 nights at 1,500,000 VND give rent lines of 400,000 and 1,000,000 VND. A 100,000 VND room utility charge split across two residents with one and two billable nights gives 33,333 and 66,667 VND. These figures illustrate the draft formulas.

### 2.3 Issue monthly invoices and recover a run

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-03 |
| Primary actor | Finance Staff |
| Trigger | Staff approves a reconciled preview for issuance. |
| Basis | WBS 2.06 unique billing reruns and Room v0.4 protection of generated obligations. Invoice grouping and run handling are proposed. |

1. Review the billing month, recipients, itemized charges and exceptions before issuing. Under the proposal, Finance Staff provides the due date at issuance. It cannot precede the issue date. Payment remains on time through the end of the due date in Vietnam time.
2. Check whether the student-month already has an original issued invoice. Recheck the preview against current inputs. Require a refreshed preview if unissued calculations are stale.
3. Issue one invoice per eligible student and month with a stable reference, dates, original lines, total and display information for 2.07. Record a no-charge result for reconciled zero totals. The result creates no collectible invoice.
4. Preserve the applicable assignment history, room-type association, rent, readings, tariffs, rounding and amounts used, including the room/type/month attribution required by existing rent schedule protections.
5. Publish each issued invoice to its owner once and make its issuance outcome available to 2.08.
6. On a repeated or concurrent run, identify existing original invoices and completed no-charge results. Re-evaluate only unresolved student-months and use the correction path for changed completed results. In a partial run, show which records issued, which were already complete and which are held or failed. A retry cannot create another original invoice.

The draft proposes monthly issuance after close. A future-month estimate can use effective scheduled rates. New advance issuance needs separate BA confirmation, and all already-generated future obligations retain the existing Room v0.4 protections. A change to a rent schedule or room-type association cannot rewrite an issued invoice.

### 2.4 Adjust issued charges and calculate debt

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-04 |
| Primary actor | Finance Staff |
| Trigger | An issued charge needs correction, or a student balance is needed. |
| Basis | Charter section 6.3.4 and WBS 2.06 adjustments. Correction workflow, credit handling and posting basis are proposed. |

1. Locate the original charge, associated calculation basis and all linked adjustments and confirmed payment postings. For a corrected residency or reading fact, show the source, affected amounts and delta against the already-posted basis. Avoid charging the same difference twice.
2. Post an authorized positive or negative adjustment linked to the affected obligation, with amount, nonblank reason, actor, affected period and recorded time. Preserve original lines and prior adjustments. Under the proposal, adjusted charges cannot fall below zero and adjustments retain the original invoice due date. Apply the same evidence and audit requirements to corrections of past adjustments.
3. If a previously closed no-charge month becomes chargeable after an authorized correction, reopen the affected student's result for controlled first issuance under the same student-month key. Record the correction and preserve the prior no-charge result. A rerun alone does not do this.
4. For a given invoice, add posted debit adjustments and subtract posted credit adjustments from original charges. Subtract net confirmed receipts linked to that invoice, after any authorized reversals. Pending, rejected and withdrawn payment submissions have no financial effect.
5. Show positive balances as outstanding and any excess receipt as credit for that invoice. One invoice's credit does not reduce another invoice's debt in this draft. Refunds, credit reassignment and write-offs need a separate policy. Payment confirmation, reversal or corrected posting originate in 2.07.
6. Use one reference for the requested balance. The proposed report includes only issued invoices and financial events posted at or before that reference. A late correction retains its original service period and affects the posted balance from its posting time. The original month's billing history remains explainable.
7. For the proposed 2.05 clearance, provide the student's authorized total positive posted outstanding amount and a separate final-charge result. Treat final charges as complete once every applicable student-month for the stay has an issued reconciled invoice or a reconciled no-charge result, with known corrections resolved. If a final period still awaits regular billing, the proposed clearance stays pending.

If an input to the requested balance is missing, mark the affected result incomplete and preserve known amounts separately. A completed checkout, a receipt upload and an expected adjustment cannot reduce posted debt by themselves.

## 3 Business rules

| Basis | Rule |
| --- | --- |
| Source: BR-RM-39 and BR-RT-09, 14 | The effective room type's monthly rent applies to the room and applicable residents in the billed month. |
| Source: BR-RT-03, 15, 16, 17 and 32, and BR-RM-54, 55 | Preserve already-generated paid and unpaid obligations. Rent and room-type schedules follow the existing immutable future-effective rules, including the protection after the latest affected billed month. |
| Source: WBS 2.06 | Validate readings, reconcile prorated totals, prevent duplicate obligations on rerun and correct through adjustments. |
| Source: Charter section 6.3.4 | Only confirmed payments reduce outstanding amounts. Multiple payments may settle one obligation. |
| Proposal: BR-S2-BIL-01 | Record calculation inputs and distribute room-charge rounding remainders deterministically under section 2.2. |
| Proposal: BIL-Q04 and BIL-Q05 | Issue one original invoice per student-month, keep adjustments separate, and calculate positive debt and excess credit separately at the reported reference. |

## 4 Cross-process handoffs

| Counterpart | Information exchanged |
| --- | --- |
| [Room v0.4](HUST_Room_Management_Process_Specification_v0.4.md) | Effective room/type and rent facts. Retain attribution of generated obligations needed for future schedule protection. |
| [2.05 Allocation and residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Effective assignments, arrivals, linked transfers, cancellations, departures and corrections, with recorded times. Return a scoped finance result for the proposed administrative clearance. |
| [2.07 Payments](HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md) | Issued invoice reference, due date and adjusted balance. Payments supplies confirmed receipt postings, reversals and corrected postings. |
| [2.08 Notifications and debt reports](HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md) | Recorded issuance/adjustment outcomes and one balance basis for the report, including incomplete-source markers. |

## 5 Proposals for BA review

| ID | Draft recommendation for BA review |
| --- | --- |
| BIL-Q01 | Finance Staff imports and accepts room-level electricity and water readings. Hold missing or inconsistent readings until resolved, preserve replacements/rollover evidence and accept unrelated valid rows. Confirm utility coverage, operator scope and whether readings require a second reviewer. |
| BIL-Q02 | Charge recorded CheckedIn nights divided by actual calendar days in the month. Use one room per night on transfer. No rent for allocation alone or a no-show. Confirm the night boundary, absences and any fees outside this formula. |
| BIL-Q03 | Use recorded tariffs, share by billable nights, use whole-VND rounding and keep vacant-room costs separate. Confirm tariff ownership, effective periods, meters serving more than one room and the rounding rule. |
| BIL-Q04 | Issue monthly after close, one invoice per student/month, Finance-selected due date and retry by unresolved student-month. Preserve all existing future-bill protections. Confirm advance issuance, run approval and no-charge correction behavior. |
| BIL-Q05 | Post traceable adjustments, keep positive outstanding and excess receipt credit separate, report from posted events and retain the original due date. Confirm correction authority, refunds, write-offs, credit reassignment and expectations for final charges at checkout with RES-Q03 and PAY-Q03. |

## 6 Review scenarios

| Scenario | Expected result under this draft |
| --- | --- |
| A reading file contains an exact repeat and a conflicting value. | Count the exact repeat once, hold the conflicting value for review and preserve accepted unrelated readings. |
| A meter is replaced or has a missing opening reading. | Use documented replacement segments when complete. An unsupported gap blocks affected issuance instead of becoming zero consumption. |
| A student transfers during a 30-day month. | Bill each night once at the room/type rate that applies to that night. Utility shares reconcile across all residents of each room. |
| A vacant room consumes utility. | Keep its cost separate from student obligations and reconcile the full room charge. |
| Finance retries a partially completed billing run. | Existing student-month invoices keep their original amounts and identifiers. Resolve and issue eligible unissued results once. |
| A new rent schedule follows a previously issued future bill. | Observe the existing schedule guard and preserve the original bill. |
| A late departure changes an issued charge. | Preserve the original invoice and post a single explained correction. Earlier posted-balance reports reconstruct without that later posting. |
| An invoice has 600,000 VND due and a 200,000 VND Pending receipt claim. | Outstanding remains 600,000 VND until funds are confirmed. |
| A correction reduces adjusted charges below the confirmed receipts. | Display the resulting credit separately. Other invoices keep their own positive balances. |

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Expanded reading import, calculations, issuance, adjustments and debt proposals for BA review. |
