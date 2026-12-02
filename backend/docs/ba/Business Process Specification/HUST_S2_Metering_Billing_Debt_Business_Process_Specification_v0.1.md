# Business Process Specification: Meter Readings, Monthly Billing and Debt

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.2\
**Status:** BA approved for implementation within the recorded scope\
**Date:** 29/11/2026\
**Sprint task:** WBS 2.06

## 1 Overview

### 1.1 Purpose and scope

Use recorded room and residency history, room-type rent schedules and accepted meter readings to issue monthly charges. Keep issued amounts and their corrections traceable, and supply the same balance figures to payment, reporting and checkout. This task covers reading capture and import, charge preview, invoice issuance, adjustments and debt. Task 2.07 owns payment verification and corrections to payment postings.

### 1.2 Actors and access

| Actor | Responsibility |
| --- | --- |
| Finance Staff | Enter/import and accept readings across all buildings, maintain utility tariffs, prepare and issue monthly charges, and post reasoned charge adjustments. One Active Finance Staff member may perform each workflow directly. |
| Housing Manager | Own room and room-type associations and rent schedules under Room v0.4. |
| Accommodation Staff | Supply recorded residency facts through 2.05. Receive a limited checkout clearance result under approved RES-Q03. |
| Student | View their own issued invoices, payment results and balances through 2.07. |

Apply each operation's authorized scope. The billing role uses the financial and residency inputs needed for a charge without acquiring unrestricted student profile or evidence access. [Role responsibilities](Sprint_2_Role_Responsibilities_Decision.md) · [Permission matrix](../access-control-matrix.md) · [Sprint 1 BA decisions, BQ-04](../../reviews/sprint1/01-ba-decisions.md)

### 1.3 Sources and decision status

Source rules require valid readings, reconciled proration, unique reruns and adjustments for issued charges. The charter and Room v0.4 establish the rent source, protection of generated obligations and confirmation basis. Section 5 records the approved meter ownership, formulas, grouping, timing, authority and correction policy, with the agreed deferrals and implementation refinement.

- [Sprint plan, WBS 2.06](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter, section 6.3.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Room v0.4, effective rents and billing protections](HUST_Room_Management_Process_Specification_v0.4.md)
- [Occupancy specification, effective residency history](../../../../specs/005-occupancy-read-access/spec.md)

### 1.4 Definitions

- **Billing month:** calendar month. Use Vietnam time for the billing calendar and due dates.
- **Meter reading:** a cumulative register value at a recorded instant. Consumption for a billing period is the difference between valid register values covering that period, with any replacement or rollover documented separately.
- **Billable night:** the student is CheckedIn immediately before the local midnight ending that calendar day. Count at most one night per student per day, assigned to the room occupied at that reference.
- **Obligation and invoice:** group original monthly charges into one student-month obligation and one corresponding invoice. Each rent or utility line records its room and source basis. Posted adjustments and confirmed payments are linked records.
- **Outstanding and credit:** outstanding is the positive balance still owed. Credit is any excess confirmed payment against the same adjusted obligation. Report these separately.

## 2 Business processes

### 2.1 Capture, import and validate meter readings

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-01 |
| Primary actor | Any Active Finance Staff member across all buildings under BIL-Q01. |
| Trigger | The billing period needs utility readings, or a previously accepted reading needs review. |
| Basis | WBS 2.06 meter import and validation. Utility types, register policy and role follow approved BIL-Q01. |

Sprint 2 covers room-level electricity in kWh and water in cubic metres. Each billed meter serves one room at a given time. Preserve historical meter assignments and replacements. Before accepting a reading, establish the room, meter identifier, utility, unit, effective meter assignment and previous accepted register value. Configure the utility tariff separately from room rent.

1. Enter a reading or import a file. Capture meter, observed time, cumulative value and unit for each row. Validate the whole file and identify valid, duplicate and exception rows. Accept the import only after every row passes validation. Finance corrects invalid rows and resubmits.
2. Match each row to the meter serving the room at the relevant time. Check required fields, numeric value and unit, chronological order and coverage between the agreed opening and closing cutoffs. Use the preceding accepted closing reading as the next opening reading and retain the actual observation time. The first usable reading establishes a baseline. A missed cutoff requires resolution before calculating the affected month.
3. Calculate the difference for a continuous register. Flag reversed values, out-of-sequence readings, gaps and unusual consumption that needs review. Show both inputs and the resulting consumption.
4. Treat an identical reading for the same meter and observed time as a duplicate with no additional consumption. Hold a different value for the same meter and time as a conflict. Keep the accepted value until the correction is resolved.
5. For a documented replacement, use the old meter's final value and the new meter's opening value and sum valid segments. For rollover, require the documented register limit and observations needed to establish the delta. If that basis is missing, keep an exception.
6. One Finance Staff member may accept the validated import directly. Preserve actor, source, observation time, acceptance time and exception resolution. A file containing an invalid or unresolved row remains unaccepted as a whole.

Missing or unverified input leaves the affected charge incomplete. Resolve affected inputs before issuance. A corrected reading before invoice issuance requires a new preview. After issuance, preserve the old billing basis and use the adjustment process.

### 2.2 Prepare and reconcile monthly charges

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-02 |
| Primary actor | Finance Staff |
| Trigger | The billing month has ended and the supporting facts are available. |
| Basis | Charter section 6.3.4, Room v0.4 and WBS 2.06. Proration and utility sharing follow BIL-Q02 and BIL-Q03. Detailed rounding remains technical refinement under section 5.2. |

1. Select the month. Gather effective check-in, transfer and departure facts, room-type association and rent for the billed month, accepted meter readings and utility tariffs. Apply any valid scheduled room-type or rent change effective for that month, including when reviewing an earlier projection.
2. Attribute each billable night to the student's effective room at the reference in section 1.4. Keep a CheckedIn stay in the calculation while it continues. An Allocated period or no-show contributes zero nights. A transfer during the day gives that day's night to the room occupied at the reference. A stay that begins and ends before that reference contributes no night for that day. Temporary absences remain billable while the student retains the place and CheckedIn stay. Sprint 2 bills rent, electricity and water.
3. For each applicable room/type segment, calculate monthly rent per student multiplied by billable nights, divided by the actual calendar days in the billed month. Resolve the display precision and rounding during technical refinement, keeping line amounts and invoice totals reconciled. Use only effective room-type rates.
4. Finance maintains electricity and water unit prices and their effective periods. Schedule ordinary tariff changes from the first day of a future month. For each room and utility, multiply accepted consumption by the tariff for the billing month. Use one effective tariff per utility and meter assignment for the month and preserve tariff history. Resolve missing or inconsistent tariffs before issuance. Whole-VND precision and half-up rounding remain the earlier proposal for technical refinement in section 5.2.
5. Share a room utility charge in proportion to each student's billable nights in that room. Compute shares using every billable resident in the room. Retain all residents in the sharing denominator and reconcile the allocated shares to the room charge. The case of a room with no billable residents for the whole month is deferred. If development makes a rule absolutely necessary, use the BA's conditional fallback of recording valid consumption as dormitory cost.
6. Reconcile student shares plus any vacant-room portion to the rounded room charge. Reconcile each student's total to their invoice lines. Show source periods, units, rates, nights, rounding and exceptions in the preview.
7. Hold the entire selected billing batch when any selected student-month depends on missing data or unreconciled shares. Validate every selected case before issuance under BIL-Q04. A staff scope filter must never change the denominator used to calculate an authorized charge.

**Review example.** In a 30-day month, 10 nights at a monthly rent of 1,200,000 VND and 20 nights at 1,500,000 VND give rent lines of 400,000 and 1,000,000 VND. A 100,000 VND room utility charge split across two residents with one and two billable nights gives 33,333 and 66,667 VND. These figures illustrate proration and proportional shares. Exact rounding mechanics remain technical refinement.

### 2.3 Issue monthly invoices and recover a run

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-03 |
| Primary actor | Finance Staff |
| Trigger | Finance reviews a fully ready selected batch for issuance. |
| Basis | WBS 2.06 unique billing reruns and Room v0.4 protection of generated obligations. Invoice grouping and batch readiness follow approved BIL-Q04. |

1. One Active Finance Staff member may prepare, review and issue a selected billing batch directly. Issue only after month-end and after every selected student-month is ready. Review recipients, itemized charges and resolved exceptions. Finance sets a due date on or after issuance. Payment remains on time through the end of that date in Vietnam time.
2. Check each selected student-month for an existing original invoice or completed no-charge result. Recheck all unissued previews against current inputs. Refresh stale calculations and hold issuance for the selected batch until every case passes.
3. Issue one invoice per eligible student and month with a stable reference, dates, original lines, total and display information for 2.07. Record a no-charge result for reconciled zero totals. The result creates no collectible invoice.
4. Preserve the applicable assignment history, room-type association, rent, readings, tariffs, rounding and amounts used, including the room/type/month attribution required by existing rent schedule protections.
5. Publish each issued invoice to its owner once and make its issuance outcome available to 2.08.
6. Record the batch selection, readiness and issuance outcome. Retry and concurrency handling identify existing original invoices and completed no-charge results. Use the correction path for changed completed results. Recovery after a technical interruption preserves issued outputs, revalidates pending work and prevents duplicate invoices. Incomplete selected cases block issuance of the selected batch.

Monthly issuance follows month-end with actual inputs. Advance issuance is outside this approved scope. A future-month estimate can use effective scheduled rates. Previously generated future obligations retain the existing Room v0.4 protections. A change to a rent schedule or room-type association cannot rewrite an issued invoice.

### 2.4 Adjust issued charges and calculate debt

| Field | Value |
| --- | --- |
| Process ID | PR-S2-BIL-04 |
| Primary actor | Finance Staff |
| Trigger | An issued charge needs correction, or a student balance is needed. |
| Basis | Charter section 6.3.4 and WBS 2.06 adjustments. Correction workflow, credit handling and posting basis follow approved BIL-Q05. |

1. Locate the original charge, associated calculation basis and all linked adjustments and confirmed payment postings. For a corrected residency or reading fact, show the source, affected amounts and delta against the already-posted basis. Avoid charging the same difference twice.
2. A Finance Staff member may directly post an authorized positive or negative adjustment linked to the affected obligation, with amount, nonblank reason, actor, affected period and recorded time. Preserve original lines and prior adjustments. Adjusted charges cannot fall below zero. Adjustments retain the original invoice due date, so an additional charge posted after that date is immediately overdue. Apply the same evidence and audit requirements to corrections of past adjustments.
3. If a previously closed no-charge month becomes chargeable after an authorized correction, reopen the affected student's result for controlled first issuance under the same student-month key. Record the correction and preserve the prior no-charge result. A rerun alone does not do this.
4. For a given invoice, add posted debit adjustments and subtract posted credit adjustments from original charges. Subtract net confirmed receipts linked to that invoice, after any authorized reversals. Pending, rejected and withdrawn payment submissions have no financial effect.
5. Show positive balances as outstanding and any excess receipt as credit for that invoice. Credit remains on its source invoice and other invoices retain their positive balances. Sprint 2 defers credit reassignment, refund processing and write-offs. Finance corrects erroneous charges through adjustments and genuine debt remains outstanding until settled. Payment confirmation, reversal or corrected posting originate in 2.07.
6. Use one reference for the requested balance. The report includes only issued invoices and financial events posted at or before that reference. A late correction retains its original service period and affects the posted balance from its posting time. The original month's billing history remains explainable.
7. For the approved 2.05 clearance, provide the student's authorized total positive posted outstanding amount and a separate final-charge result. Treat final charges as complete once every applicable student-month for the stay has an issued reconciled invoice or a reconciled no-charge result, with known corrections resolved. If a final period still awaits regular billing, clearance stays pending.

If an input to the requested balance is missing, mark the affected result incomplete and preserve known amounts separately. A completed checkout, a receipt upload and an expected adjustment cannot reduce posted debt by themselves.

## 3 Business rules

| Basis | Rule |
| --- | --- |
| Source: BR-RM-39 and BR-RT-09, 14 | The effective room type's monthly rent applies to the room and applicable residents in the billed month. |
| Source: BR-RT-03, 15, 16, 17 and 32, and BR-RM-54, 55 | Preserve already-generated paid and unpaid obligations. Rent and room-type schedules follow the existing immutable future-effective rules, including the protection after the latest affected billed month. |
| Source: WBS 2.06 | Validate readings, reconcile prorated totals, prevent duplicate obligations on rerun and correct through adjustments. |
| Source: Charter section 6.3.4 | Only confirmed payments reduce outstanding amounts. Multiple payments may settle one obligation. |
| Approved BIL-Q03 with technical refinement | Retain calculation inputs and reconcile allocated room shares and invoice lines. Resolve the earlier rounding proposal in section 5.2 during technical refinement. |
| BA decisions: BIL-Q04 and BIL-Q05 | Issue one original invoice per student-month, keep adjustments separate, and calculate positive debt and excess credit separately at the reported reference. |

## 4 Cross-process handoffs

| Counterpart | Information exchanged |
| --- | --- |
| [Room v0.4](HUST_Room_Management_Process_Specification_v0.4.md) | Effective room/type and rent facts. Retain attribution of generated obligations needed for future schedule protection. |
| [2.05 Allocation and residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Effective assignments, arrivals, linked transfers, cancellations, departures and corrections, with recorded times. Return a scoped finance result for administrative clearance. |
| [2.07 Payments](HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md) | Issued invoice reference, due date and adjusted balance. Payments supplies confirmed receipt postings, reversals and corrected postings. |
| [2.08 Notifications and debt reports](HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md) | Recorded issuance/adjustment outcomes and one balance basis for the report, including incomplete-source markers. |

## 5 BA decisions and approval

### 5.1 Approved walkthrough decisions

The BA user approved the consolidated walkthrough decisions on 29/11/2026 with the message **"approve"** in this conversation. This section records that human approval and the agreed scope and deferrals.

| ID | Approved decision and rationale |
| --- | --- |
| BIL-Q01 | Any Active Finance Staff member may enter/import and accept electricity and water readings across all buildings. A second approver is optional. Accept an import only when the entire file is valid, counting identical duplicates once and resolving conflicts before acceptance. Record meter replacement/rollover evidence. Missing or unverified inputs hold affected invoices. |
| BIL-Q02 | Bill CheckedIn nights immediately before the midnight ending each day in Vietnam time. Divide rent by actual calendar days in the month. Attribute each night to one room after transfers. Same-day arrival and departure contributes zero nights. Temporary absences retain rent while the place is held. Bill rent, electricity and water. Allocation alone and no-shows contribute zero nights, with no separate no-show fee. |
| BIL-Q03 | Finance owns utility tariffs and history. Ordinary changes start on the first day of a future month with one tariff per utility/meter assignment for that month. Use room-level meters. Share each room's utility charges by all residents' billable nights. The vacant-room case is deferred with conditional fallback A. Detailed rounding remains technical refinement. |
| BIL-Q04 | One Finance member may prepare, review and issue. Issue after month-end using actual inputs, with one original invoice per student-month and a Finance-selected due date on or after issuance. Every selected student-month must be ready before the selected batch issues. Preserve existing originals and prevent duplicates on retry. Final checkout clearance may wait for the final month's regular billing. |
| BIL-Q05 | Finance directly posts reasoned, linked corrections while retaining original invoices. Adjustments keep the original due date, including immediate overdue status for later added debt. Credit stays on its source invoice. Credit reassignment, refunds and write-offs are deferred. Financial clearance checks all positive posted balances and completed final charges. Historical reports use events posted by the selected reference time and preserve service-period references. |

### 5.2 Deferred case and technical refinement

The BA asked to skip utility consumption in a room with no billable residents for the month. If development makes a rule absolutely necessary, use A and record the cost as dormitory cost. This is a conditional fallback.

Detailed rounding was left to technical refinement in the walkthrough recap approved by the BA. Preserve reconciliation and resolve precision and remainder rules before implementing charge calculation. The earlier draft proposed whole-VND amounts, halves rounded up, and this allocation method, retained here as a technical proposal:

Round the student's summed rent to whole VND, with halves rounded up. Round each segment down, then distribute the remaining dong in descending order of fractional remainder, using the earliest segment first for ties. This keeps the displayed lines equal to the rounded rent total. For a rounded room charge, round each exact share down, then assign the remaining dong one at a time in descending order of fractional remainder. Break equal remainders by ascending student record ID.

Tariff storage, meter assignment contracts, batch recovery mechanics, no-charge correction contracts and derived acceptance criteria require implementation refinement.

## 6 Review scenarios

| Scenario | Expected result |
| --- | --- |
| A reading file contains an exact repeat and a conflicting value. | Count the exact repeat once during validation. Hold the entire import until the conflict is resolved, then accept the corrected valid file. |
| A meter is replaced or has a missing opening reading. | Use documented replacement segments when complete. An unsupported gap blocks affected issuance instead of becoming zero consumption. |
| A student transfers during a 30-day month. | Bill each night once at the room/type rate that applies to that night. Utility shares reconcile across all residents of each room. |
| A room with no billable residents consumes utility. | This case is deferred. If development requires a rule, apply the conditional fallback of dormitory cost and preserve reconciliation. |
| One student-month in the selected billing batch has unresolved charges. | Hold issuance for the whole selected batch until every case is ready. |
| Finance recovers a technically interrupted ready batch. | Preserve existing invoices and no-charge results, revalidate pending work and prevent duplicates. |
| A new rent schedule follows a previously issued future bill. | Observe the existing schedule guard and preserve the original bill. |
| A late departure changes an issued charge. | Preserve the original invoice and post a single explained correction. Earlier posted-balance reports reconstruct without that later posting. |
| An invoice has 600,000 VND due and a 200,000 VND Pending receipt claim. | Outstanding remains 600,000 VND until funds are confirmed. |
| A correction reduces adjusted charges below the confirmed receipts. | Display the resulting credit separately. Other invoices keep their own positive balances. |
| A student temporarily leaves while retaining their CheckedIn place. | Continue counting billable nights through effective checkout or transfer. |
| A debit adjustment is posted after the invoice due date. | Retain that due date and show the positive balance as overdue immediately. |

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Expanded reading import, calculations, issuance, adjustments and debt proposals for BA review. |
| 0.2 | 29/11/2026 | Consolidated BIL-Q01 to BIL-Q05 decisions, whole-import and whole-selected-batch validation, agreed deferrals and the BA user's explicit approval. |
