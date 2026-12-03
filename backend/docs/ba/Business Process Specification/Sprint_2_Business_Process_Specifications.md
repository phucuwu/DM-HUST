# Sprint 2 business process specifications

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Project:** Dormitory Management for HUST  
**Version:** 0.2\
**Date:** 29/11/2026\
**Status:** BA approved business scope with recorded deferrals and implementation refinement

These six documents expand sprint tasks 2.03 to 2.08 into business processes. The BA user approved the consolidated 2.03 and 2.05 to 2.08 walkthrough decisions on 29/11/2026. The five affected BSPs are version 0.2. Approved 2.04 remains version 0.1 and supplies the application/ranking input. Delivery and executable authorization require their implementation specifications, contracts and checks. The original sprint CSV remains a planning source with stale status fields.

## Adopted role split

The BA adopted [facilities/accommodation separation with one Accommodation Staff role](Sprint_2_Role_Responsibilities_Decision.md). Housing Manager owns facilities; Accommodation Staff owns accommodation, including profile approval, windows/policies and building assignments. This supersedes earlier responsibility assignments; source/implementation reconciliation is pending.

## Reading order and ownership

| Task | Document | Main business owner | Boundary |
| --- | --- | --- | --- |
| 2.03 | [Account, Profile and User Administration](HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md) | System Administrator for DMS administration; Accommodation Staff for profile approval and building assignments | Administrative roles do not grant dormitory operational authority; preserves existing student workflows |
| 2.04 | [Accommodation Applications and Priority Ranking](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md) | Accommodation Staff, including application-window and policy ownership | Produces reviewed/ranked applications, without reserving rooms |
| 2.05 | [Room Allocation and Residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Accommodation Staff | Produces assignments and effective residency events |
| 2.06 | [Meter Readings, Monthly Billing and Debt](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md) | Finance Staff across all buildings | Produces charges, adjustments and debt basis |
| 2.07 | [Invoice Viewing, Bank Transfer and Payment Confirmation](HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md) | Finance Staff | Produces verified transactions, separately from submitted evidence |
| 2.08 | [Application and Invoice Notifications with Debt Reports](HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md) | Finance Staff for debt and financial audit; Accommodation Staff for scoped accommodation history | Consumes business events and reconciles financial records |

## Added platform task

The BA added [S2-PLAT-RL: shared platform rate limiting](Sprint_2_Platform_Rate_Limiting_Task.md) to Sprint 2 during review. Its first consumer is the temporary-password replacement-email flow in 2.03, including the confirmed 30-second cooldown. This task is an addendum to the original CSV plan; WBS numbering, estimate and assignee remain open. The BA selected five user-requested replacement emails per account in any rolling 24-hour window alongside the 30-second cooldown. Initial staff-account and administrator-reset emails do not consume this allowance. Accepted replacement requests count even if delivery fails; denied requests do not count.

## Review steps

**Additional confirmed 2.03 scope:** self-service Forgot password recovery using emailed reset links, with one-hour expiry, a 30-second cooldown and five accepted requests per account per rolling 24 hours. This expands Auth v0.4's deferred scope. Forgot password and temporary-password replacements have separate per-account allowances and cooldowns. Reviewed Forgot password lifecycle decisions in ACC-Q06 are confirmed. ACC-Q05 adds inbox verification before temporary-password replacement. The shared platform task covers reset, replacement and confirmation-email controls, with per-IP limits and stage-counter coordination requiring technical refinement.

1. Start with 2.03 and agree which already-delivered account/profile behavior only needs frontend completion and which administration functions are new.
2. Review the processes, rule references and review scenarios in each document in task order.
3. Answer each document's open decision table. Record the question ID, chosen policy, rationale, decision-maker and date before treating a proposal as settled.
4. Reconcile shared questions across documents, especially allocation, effective dates, checkout debt and financial corrections.
5. Consolidate the recorded decisions into flows, states and scenarios. The BA user explicitly approved the walkthrough with the message **"approve"**. The approval record below states scope and deferrals.
6. Derive implementation specifications and acceptance criteria from that approved version. Register traceability and source-lock updates through the existing review process.

Local PR-S2 and BR-S2 identifiers describe the approved BSP scope. Existing PR-AUTH, BR-AUTH, PR-RM and BR-RT definitions retain their source ownership. Derive implementation acceptance criteria and registry links through the traceability process, using the recorded human decisions as provenance.

## Shared handoffs

| Producer | Consumer | Business information | Approved policy and remaining refinement |
| --- | --- | --- | --- |
| 2.03 accounts/profiles | 2.04–2.08 | Account eligibility, profile approval and authorized roles | Targeted Sprint 1 screen updates, profile-review actor/reasons and evidence handoff. Verify delivery during implementation. |
| 2.04 applications | 2.05 allocation | Approved candidates, priority assessed from profile evidence, policy and ranked queue | Follow the approved ranked queue with advisory preferences, shared scoped rooms and no gender restriction. Publish the exact allocation cutoff date/time under RES-Q05. |
| 2.05 allocation | 2.06 billing, occupancy and own-room reads | Immediate reservation, effective arrival, transfer, cancellation and departure facts | Direct reasoned residency changes and corrections. Verified departure releases capacity. Financial clearance waits for all posted debt and final charges. |
| Existing Room v0.4 | 2.05 and 2.06 | Historical/effective type capacity, rent schedules and room/type eligibility | Delivery scope for deferred scheduling; no changes to immutable-schedule rules |
| 2.06 billing | 2.07 payment and 2.08 reports | Issued obligations, due dates, balances and report reference basis | Night-based rent, monthly tariffs, proportional room utilities and one invoice per student-month. Validate the entire selected issuance batch. Detailed rounding requires technical refinement. |
| 2.07 payment | 2.06 debt, 2.05 financial clearance and 2.08 reports | Confirmed receipt postings and corrections | Claim-required single-invoice receipt postings. Finance directly confirms/corrects. Credit stays on its invoice. Refunds, credit reassignment and write-offs are deferred. |
| 2.04–2.07 | 2.08 notifications/audit | Recorded business outcomes and authorized recipients | In-app notices, optional business emails, two payment reminders and owning-team failure queues. Finance-wide posted-balance reports, debt CSV and financial audit. Apply approved retention. |

## Source conflicts and cautions

- WBS 2.03 overlaps delivered Sprint 1 functionality. Do not reintroduce administrator-created students, bulk import, or university SSO. Auth v0.4 owns the current identity policies.
- The charter records departure and handles outstanding obligations separately. WBS 2.05 says debt blocks checkout. Approved RES-Q03 records verified departure and holds administrative clearance for all positive posted student balances and unresolved final charges.
- WBS 2.07 says “admin confirms Paid,” but the charter explicitly assigns payment confirmation to Finance Staff. The approved payment workflow assigns confirmation to Finance Staff.
- The charter and the prior BA decision Q-06 / DEC-18 model one capacity unit per reservation. Approved RES-Q04 retains one room-capacity unit per reservation.
- The BA confirmed immediate allocation without student acceptance or offer expiry. Reconcile WBS 2.05 expired-offer wording; RES-Q01 retains the reservation cutoff and reasoned no-show review with no separate no-show fee.
- Partial payment is supported by the charter. A payment confirmation must not automatically mean that the entire invoice is Paid.

## Approval record

The BA user approved the consolidated walkthrough decisions on 29/11/2026 with the message **"approve"** in this conversation. This section records that human approval and the agreed scope and deferrals.

The approval covers version 0.2 of WBS 2.03, 2.05, 2.06, 2.07 and 2.08, consolidated from the per-question answers recorded in this chat. The final walkthrough recap stated the agreed deferrals and technical refinement before approval. Individual decision tables in each BSP retain their question IDs, selected policy and rationale. Earlier recorded BA decisions remain part of the baseline.

| Task | Approved scope |
| --- | --- |
| 2.03 | Complete affected Sprint 1 screens and the 2.04 profile handoff. Verify inbox access before replacing temporary passwords. Retain earlier account, role, building-scope and Forgot password decisions. |
| 2.05 | Ranked immediate room-capacity allocation, advisory preferences, shared scoped rooms, no gender restriction, exact published cutoff, direct residency corrections, and departure separate from financial clearance. |
| 2.06 | Finance-wide electricity/water metering, whole-file import validation, nightly rent, monthly tariffs, proportional room utilities, whole-selected-batch issuance, direct adjustments and posted-time historical balances. |
| 2.07 | One receiving account, one invoice per bank transfer, student withdrawal/resubmission with no claim expiry, required student claim, and dormitory-wide direct Finance confirmation/correction. |
| 2.08 | In-app notices plus optional business emails, reminders three days before due and on the first overdue day, owning-team failure queues, Finance-wide debt reports/CSV and financial audit review, and source-scoped accommodation history. |

### Deferrals and technical refinement

- Utility consumption in a room with no billable residents for the month is deferred. If development makes a rule absolutely necessary, use the dormitory-cost fallback selected conditionally by the BA.
- Detailed rounding remains technical refinement, with charge lines, allocated shares and totals required to reconcile.
- Credit remains on its source invoice. Refund processing, credit reassignment and debt write-offs are deferred.
- Technical refinement includes confirmation-link lifecycle, per-IP thresholds and rate-limit counter coordination, QR and evidence file constraints, delivery/retry scheduling, archive/disposal mechanics and derived API/acceptance contracts.
- Retain in-app notices for 12 months from creation. Retain financial records and linked audit trails for at least 10 years from accounting year-end, extended for unresolved balances/disputes and applicable longer requirements. Retain accommodation audit history for five years from application/stay closure, with longer financial dependencies and open-case extensions under NOT-Q04.

## 2.04 review progress

The application specification consolidates the BA walkthrough and grilling decisions, including scoring, profile evidence, the ranked queue and formal appeals. The BA approved it for implementation at version 0.1. The linked walkthrough record preserves the earlier draft; its superseded proposals are historical. No implementation or locked-source updates are implied.

## 2.03 and 2.05 to 2.08 review progress

The five BSPs record BA approval at version 0.2 on 29/11/2026. Their process flows, decision tables, handoffs and review scenarios reflect the approved walkthrough. Stable filenames preserve existing links. Implementation refinement and the deferrals above remain explicit delivery inputs.
