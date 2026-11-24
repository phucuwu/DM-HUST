# Sprint 2 business process specifications

**Project:** Dormitory Management for HUST  
**Version:** 0.1  
**Date:** 24/11/2026  
**Status:** Drafts for BA review

These six documents expand sprint tasks 2.03–2.08 into business processes using the structure of the existing Auth and Room specifications. They do not mark Sprint 2 work as delivered or approved. The original sprint CSV remains a planning source with stale status fields.

## Adopted role split

The BA adopted [facilities/accommodation separation with one Accommodation Staff role](Sprint_2_Role_Responsibilities_Decision.md). Housing Manager owns facilities; Accommodation Staff owns accommodation, including profile approval, windows/policies and building assignments. This supersedes earlier responsibility assignments; source/implementation reconciliation is pending.

## Reading order and ownership

| Task | Document | Main business owner | Boundary |
| --- | --- | --- | --- |
| 2.03 | [Account, Profile and User Administration](HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md) | System Administrator for DMS administration; Accommodation Staff for profile approval and building assignments | Administrative roles do not grant dormitory operational authority; preserves existing student workflows |
| 2.04 | [Accommodation Applications and Priority Ranking](HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md) | Accommodation Staff, including application-window and policy ownership | Produces reviewed/ranked applications, without reserving rooms |
| 2.05 | [Room Allocation and Residency](HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md) | Accommodation Staff | Produces assignments and effective residency events |
| 2.06 | [Meter Readings, Monthly Billing and Debt](HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md) | Finance Staff; metering authority to confirm | Produces charges, adjustments and debt basis |
| 2.07 | [Invoice Viewing, Bank Transfer and Payment Confirmation](HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md) | Finance Staff | Produces verified transactions, separately from submitted evidence |
| 2.08 | [Application and Invoice Notifications with Debt Reports](HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md) | Finance Staff for debt; other permissions to confirm | Consumes business events and reconciles financial records |

## Added platform task

The BA added [S2-PLAT-RL: shared platform rate limiting](Sprint_2_Platform_Rate_Limiting_Task.md) to Sprint 2 during review. Its first consumer is the temporary-password replacement-email flow in 2.03, including the confirmed 30-second cooldown. This task is an addendum to the original CSV plan; WBS numbering, estimate and assignee remain open. The BA selected five user-requested replacement emails per account in any rolling 24-hour window alongside the 30-second cooldown. Initial staff-account and administrator-reset emails do not consume this allowance. Accepted replacement requests count even if delivery fails; denied requests do not count.

## Review steps

**Additional confirmed 2.03 scope:** self-service Forgot password recovery using emailed reset links, with one-hour expiry, a 30-second cooldown and five accepted requests per account per rolling 24 hours. This expands Auth v0.4's deferred scope. Forgot password and temporary-password replacements have separate per-account allowances and cooldowns. Remaining recovery lifecycle details need refinement in ACC-Q06; the shared platform task covers both consumers.

1. Start with 2.03 and agree which already-delivered account/profile behavior only needs frontend completion and which administration functions are new.
2. Review the processes, rule references and review scenarios in each document in task order.
3. Answer each document's open decision table. Record the question ID, chosen policy, rationale, decision-maker and date before treating a proposal as settled.
4. Reconcile shared questions across documents, especially allocation, effective dates, checkout debt and financial corrections.
5. Revise the affected flows, states and examples together, then explicitly approve the resulting version. No approval is inferred from requesting these drafts.
6. Derive implementation specifications and acceptance criteria from that approved version. Register traceability and source-lock updates through the existing review process.

The new PR-S2 and BR-S2 identifiers are draft identifiers. Existing PR-AUTH, BR-AUTH, PR-RM and BR-RT definitions remain owned by their original documents. These drafts do not supersede approved Auth or Room rules, alter the traceability registry, or rewrite locked sources.

## Shared handoffs

| Producer | Consumer | Business information | Decisions still needed |
| --- | --- | --- | --- |
| 2.03 accounts/profiles | 2.04–2.08 | Account eligibility, profile approval and authorized roles | Operation-specific record scopes and outstanding frontend delivery |
| 2.04 applications | 2.05 allocation | Approved candidates, priority assessed from profile evidence, policy and ranked queue | 2.04 decisions consolidated and approved for implementation; 2.05 matching and residency refinement remains |
| 2.05 allocation | 2.06 billing, occupancy and own-room reads | Immediate reservation, effective arrival, transfer, cancellation and departure facts | No-show and timing policy, late corrections and financial clearance |
| Existing Room v0.4 | 2.05 and 2.06 | Historical/effective type capacity, rent schedules and room/type eligibility | Delivery scope for deferred scheduling; no changes to immutable-schedule rules |
| 2.06 billing | 2.07 payment and 2.08 reports | Issued obligations, due dates, balances and report reference basis | Proposed grouping, rounding, proration and adjustment policy |
| 2.07 payment | 2.06 debt, 2.05 financial clearance and 2.08 reports | Confirmed receipt postings and corrections | Proposed credit treatment and confirmation and reversal workflow |
| 2.04–2.07 | 2.08 notifications/audit | Recorded business outcomes and authorized recipients | Channels, retries, report scope and retention |

## Source conflicts and cautions

- WBS 2.03 overlaps delivered Sprint 1 functionality. Do not reintroduce administrator-created students, bulk import, or university SSO. Auth v0.4 owns the current identity policies.
- The charter records departure and handles outstanding obligations separately. WBS 2.05 says debt blocks checkout. RES-Q03 proposes recording verified departure and holding administrative clearance for outstanding balances or incomplete final charges.
- WBS 2.07 says “admin confirms Paid,” but the charter explicitly assigns payment confirmation to Finance Staff. These drafts use Finance Staff and do not grant System Administrator payment powers.
- The charter and the prior BA decision Q-06 / DEC-18 model one capacity unit per reservation. RES-Q04 treats literal numbered-bed tracking as a change to that decision.
- The BA confirmed immediate allocation without student acceptance or offer expiry. Reconcile WBS 2.05 expired-offer wording; cancellation and no-show rules remain in the 2.05 review.
- Partial payment is supported by the charter. A payment confirmation must not automatically mean that the entire invoice is Paid.

## Decision register

The question IDs in the six documents are the review checklist. Individual answers are recorded as the BA makes decisions; unanswered questions remain open. Overall document status remains Draft until explicitly approved. The additional platform task above is confirmed sprint scope.


## 2.04 review progress

The application specification consolidates the BA walkthrough and grilling decisions, including scoring, profile evidence, the ranked queue and formal appeals. The BA approved it for implementation at version 0.1. The linked walkthrough record preserves the earlier draft; its superseded proposals are historical. No implementation or locked-source updates are implied.

## 2.05 to 2.08 review progress

Each of these four BSPs is marked **BA Draft**. The drafts detail the workflows, handoffs and review scenarios. Their review tables collect proposed policies on checkout clearance, billing and corrections, transfer confirmation, and report and notification scope.
