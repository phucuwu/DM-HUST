# Sprint 2 role responsibilities decision

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Status:** Role split adopted by the BA; implementation and source reconciliation pending

## Decision

The BA requested that Housing Manager handle physical facilities and accommodation handle accommodating students, then confirmed: **"Adopt the split, one accomodation"**.

Retain the existing **Accommodation Staff** role as the single accommodation role. Do not introduce an Accommodation Manager role.

| Role | Responsibility |
| --- | --- |
| Housing Manager | Buildings, rooms, room types, capacity versions, operational room status, room-type associations and effective-dated rent schedules under existing Room rules. |
| Accommodation Staff | Student profile approval; application windows, eligibility and priority policies; application review, offers, allocation, check-in, transfers and checkout; Accommodation Staff building assignments. |
| Finance Staff | Under the approved 2.06 to 2.08 walkthrough, all Active Finance Staff manage meter readings, utility tariffs, billing, payment confirmation/corrections, debt reports/CSV and financial audit history across the dormitory. Each workflow permits direct action by one Finance member. |
| System Administrator | DMS account creation/administration, role assignment, account status and administrator credential operations. This role alone grants no dormitory operational authority. |
| Maintenance Staff | Existing maintenance duties; this decision does not transfer maintenance processes to another role. |

Setting rent schedules remains with Housing Manager; calculating and collecting the resulting obligations remains with Finance Staff. Other roles may read operational information only through explicit grants and record scopes.

On 29/11/2026, the BA user approved the consolidated walkthrough with the message **"approve"**. The [Sprint 2 approval record](Sprint_2_Business_Process_Specifications.md#approval-record) and each BSP's decision table record the resulting Finance grants, including financial audit access for any Active Finance Staff member. Accommodation history follows its source-process scope.

## Superseded responsibility assignments

- Student profile approval moves from Housing Manager to Accommodation Staff.
- Assigning/removing Accommodation Staff building access moves from Housing Manager to Accommodation Staff, superseding the earlier decision in account-spec section 5.12. Mandatory reasons, audit history, immediate scope enforcement and keeping staff signed in remain unchanged.
- Application-window and eligibility/priority-policy ownership is Accommodation Staff. This resolves the basic ownership question, while reopening windows, changing policies after submission and overriding rankings still need explicit rules.

## Building-assignment authority and record scope

Account-role changes remain System Administrator actions and still invalidate affected sessions. Operational building assignments do not change account roles. An explicitly multi-role person acts under the relevant granted role; no role inherits another's permissions automatically.

The single accommodation role combines policy and case-processing duties. On 24/11/2026, the BA confirmed that Accommodation Staff may change only another staff member's building assignments. They may not add, remove or otherwise change their own building assignments. The BA also confirmed **"any building"**: Accommodation Staff may assign another Accommodation Staff member to any building, including buildings outside the actor's own assignments. This assignment authority does not itself grant access to student or residency records in those buildings; existing operational record-scope restrictions remain.

## Reconciliation required before implementation

The Sprint 2 drafts use this adopted split. Existing Auth v0.4, charter, permission matrix, Sprint 1 profile approvals, traceability/source locks, API contracts and executable authorization still reflect earlier responsibilities in places. Preserve the historical records and reconcile the affected current sources, permissions, tests and UI in a reviewed implementation change. This decision is not evidence that those changes have shipped.

In particular, replacing the profile-approval actor must preserve the existing profile states, student-service approval gate, review reasons and audit behavior. Moving building-assignment authority does not automatically broaden accommodation record access or grant the System Administrator-only staff directory.
