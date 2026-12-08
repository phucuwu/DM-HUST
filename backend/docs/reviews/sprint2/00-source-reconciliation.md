# Sprint 2 source reconciliation

**Date:** 2026-12-02. Documentation audit against `add93b2`, which merged the BA-approved Sprint 2 documents in PR #42. This report records source precedence and implementation gaps. It grants no new requirement approval and claims no Sprint 2 delivery.

The user requested: "Apparently sprint 2's docs are not in source-lock, and other docs affected by them are not updated. Check and update. Ask me if there are conflicts you not sure how to resolve. Latest docs take priority".

## Current source baseline

Paths in this table are relative to `backend/docs/ba/Business Process Specification/`. Stable filenames ending in `v0.1` can contain version 0.2; use the document's header and decision record.

| Source | Current authority | Registry source ID |
| --- | --- | --- |
| `Sprint_2_Business_Process_Specifications.md` | Version 0.2, 29 November. Consolidated BA approval record, scope and deferrals. | SRC-S2-INDEX |
| `Sprint_2_Role_Responsibilities_Decision.md` | Adopted role split, other-staff-only building assignments and Finance-wide grants. | SRC-S2-ROLES |
| `Sprint_2_Platform_Rate_Limiting_Task.md` | BA-confirmed additional scope S2-PLAT-RL; technical design, WBS number, estimate and assignee remain open. | SRC-S2-PLATFORM |
| `HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md` | Version 0.2, 29 November; ACC-Q01 to ACC-Q06 and sections 5.1 to 5.26. | SRC-S2-ACC |
| `HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md` | Version 0.1, 24 November; approved header and revision history, corroborated by the later consolidated index. APP-Q01 to APP-Q04. | SRC-S2-APP |
| `HUST_S2_Accommodation_Applications_BA_Walkthrough_Record.md` | Historical draft and decision history. Superseded proposals do not override the consolidated application specification. | SRC-S2-APP-HISTORY |
| `HUST_S2_Allocation_Residency_Business_Process_Specification_v0.1.md` | Version 0.2, 29 November; RES-Q01 to RES-Q05. | SRC-S2-RES |
| `HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md` | Version 0.2, 29 November; BIL-Q01 to BIL-Q05. | SRC-S2-BIL |
| `HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md` | Version 0.2, 29 November; PAY-Q01 to PAY-Q04. | SRC-S2-PAY |
| `HUST_S2_Notifications_Debt_Reports_Business_Process_Specification_v0.1.md` | Version 0.2, 29 November; NOT-Q01 to NOT-Q04. | SRC-S2-NOT |

These ten documents are registered in `source_documents` so source drift is checked before Sprint 2 implementation ACs exist. Source approval does not make a derived AC ready or implemented. Local BR-S2 and PR-S2 IDs retain their source wording; no implementation coverage is inferred from this inventory.

## Resolved source conflicts

| Earlier statement | Latest controlling decision | Reconciliation |
| --- | --- | --- |
| Auth v0.4, BQ-29 and Sprint 1 profile screens assign profile approval to Housing Manager. | Role decision; ACC-Q01 and ACC-Q03. | Accommodation Staff owns approval. Preserve profile states, pre-approval service gate, review reasons and audit. Housing Manager retains facilities duties; operational access requires explicit roles. |
| Account BSP section 5.12 assigns building access through Housing Manager. | Later sections 5.23 and 5.24; ACC-Q03; role decision. | Accommodation Staff changes only another Accommodation Staff member's assignments, for any building, with a reason. Enforce scope immediately without ending sessions. Assignment authority does not expand the actor's operational record scope or grant the administrator directory. |
| Auth v0.4 defers self-service recovery; Sprint 1 frontend offers contact-management advice. | Account BSP sections 5.16 to 5.22; ACC-Q05 and ACC-Q06. | Sprint 2 includes Forgot password reset links and inbox-confirmed temporary-password replacement. Keep the delivered UI baseline visible until its replacement is implemented. |
| A replacement request immediately invalidates a temporary credential. | ACC-Q05 and account process 2.5. | Send inbox confirmation first. Generate the replacement and invalidate the old password only after successful confirmation. |
| CSV WBS 2.04 allows logged ranking overrides. | APP-Q03 and application process 2.4. | Prohibit manual ranking overrides. Correct reviewed inputs or decide an appeal and recalculate. Published policy cannot change; closed windows cannot reopen. |
| CSV WBS 2.05 describes expired offers and unique beds. | Application overview; RES-Q01, RES-Q04 and RES-Q05. | Immediate room allocation with one capacity unit per reservation, no acceptance or offer expiry. Enforce the published exact allocation cutoff and existing reservation/no-show boundaries. No separate Bed entity or no-show fee. |
| CSV WBS 2.05 blocks checkout for debt. | RES-Q03 and residency process 2.4. | Record verified departure and release capacity immediately. Hold financial clearance for all positive posted balances and incomplete final charges. Pending claims and another invoice's credit do not clear debt. |
| CSV WBS 2.07 says an admin marks an invoice Paid. | PAY-Q03 and PAY-Q04; charter payment basis. | Any Active Finance Staff member verifies actual bank receipt with a student claim and a single-invoice link. Partial payment leaves debt; receipt identity prevents duplicate posting. Corrections preserve linked reversals and history. |
| Finance scope, approval separation and financial audit access were unspecified. | BIL-Q01, BIL-Q04, PAY-Q04, NOT-Q03 and NOT-Q04. | All Active Finance Staff may act across the dormitory, including direct issuance, payment corrections, debt CSV and financial audit. These grants do not expose unrestricted student profiles or evidence. |
| Application BSP body still calls itself a draft awaiting confirmation. | Its approved header/revision history and the later index's 2.04 review progress. | Treat 2.04 version 0.1 as approved business scope. The separate walkthrough remains historical. |

The planning CSV, Auth BR wording and historical Sprint 1 approval records are preserved. Current source notices and the permission matrix identify the newer decisions instead of rewriting historical approvals.

## Downstream implementation impact

| Area | Affected documents and traceability | Required delivery work |
| --- | --- | --- |
| Identity and profile review | `specs/002-identity-session/`, `specs/003-student-accounts/`, `specs/006-frontend-auth-shell/`, `specs/007-frontend-student-profile/`, `specs/008-frontend-student-admin/`; US-S1-F02-007, 012, 013, 014; US-S1-F03-004, 005, 009; US-S1-F06-002, 004; US-S1-F07-005; US-S1-F08-004, 005. | Derive the actor/scope, evidence and reason-bearing contracts; update permissions, handlers, tests, directory/profile visibility, review routes, navigation and staff home. Existing AC text, test links and implementation status describe the Sprint 1 baseline. They do not prove the new role split. |
| Recovery and platform | `specs/001-platform-foundation/`, `specs/002-identity-session/`, `specs/006-frontend-auth-shell/`; S2-PLAT-RL. | Derive separate recovery contracts and atomic shared limits. Reset links expire after one hour; new accepted requests invalidate older reset links; successful use consumes the link and invalidates sessions. Deactivation invalidates outstanding account-action links. Each recovery policy has its own 30-second cooldown and five accepted requests per account per rolling 24 hours. Accepted requests count despite delivery failure; denied requests do not count. Initial staff/reset emails do not consume replacement allowance but start its cooldown. |
| Profile evidence and applications | `specs/003-student-accounts/`, `specs/007-frontend-student-profile/`, WBS 2.03 and 2.04. | Add scoped profile-file storage and retained decision evidence. STUDYING gates submission, review and allocation, not general profile completeness. Preserve the fixed 0-to-2 score, deterministic queue, editing/withdrawal rules and seven-calendar-day appeal period. |
| Housing, allocation and own-room reads | `specs/004-housing/`, `specs/005-occupancy-read-access/`, `specs/009-frontend-housing/`, `backend/docs/design/erd-v1.md`. | Preserve Room v0.4 immutable rent/type schedules and generated-obligation protection. Derive allocation/residency writes, scoped atomic transfers, effective and recorded times, cancellation and no-show handling, physical departure and separate clearance. Recheck the schema/design gate before migrations. Deferred Sprint 1 ACs are not automatically authorized or implemented. |
| Billing and payments | WBS 2.06 and 2.07; Room v0.4 and residency handoff. | Bill CheckedIn nights using Vietnam midnight and actual calendar-month length, not allocated capacity. Allocate room utilities by billable nights; issue one original invoice per student-month after month-end only when the entire selected batch is ready. Preserve original charges, due dates, adjustments and receipt postings; report positive debt and credit separately. |
| Notices, reports and audit | WBS 2.08; US-S1-F03-010; platform audit. | In-app notices plus default-enabled optional business emails; reminders three days before due and first overdue day. Three total delivery attempts, then owning-team failure queues. Finance-wide reports and matching CSV use posted events at the reference time. Credential emails follow 2.03 independently. |
| Retention | NOT-Q04; notification process 2.5; platform audit and future storage. | In-app notices: 12 months from creation. Financial records and linked audit: at least 10 years from accounting year-end, with required extensions. Accommodation audit: five years from closure, extended for open cases and financial dependencies. Source records follow their own retention. |

Implementation contracts remain the delivered Sprint 1 agreements. Added notices identify their pending Sprint 2 reconciliation; no new endpoint, field, error code, role or migration is selected here. Keep stable US/AC IDs, approval references and historical evidence. Derive replacement ACs where semantics change incompatibly, then obtain their normal review before implementation.

## Remaining refinement and deferrals

The reviewed sources resolve the conflicts listed above. No additional business choice is made in this audit. The following remain open exactly where the BA left them:

- Confirmation-link expiry/replay and concurrent-flow rules, per-IP thresholds, counter coordination, rate-limit storage/topology/failure behavior and derived contracts.
- Evidence/receipt file constraints, storage/versioning and access enforcement; QR encoding; detailed rounding that reconciles shares, lines and totals.
- Vacant-room utilities are deferred. Use the dormitory-cost fallback only if development makes a rule necessary under BIL-Q03, not as an unconditional delivered rule.
- Refunds, credit reassignment and write-offs remain deferred. A reasoned correction of a mistaken posting remains allowed.
- Retry scheduling, archive/disposal mechanics and dependencies, and any longer applicable retention schedule require technical refinement.
- Platform WBS number, estimate and assignee remain unassigned. The CSV is a planning snapshot with stale statuses, not delivery evidence.

## Lock provenance and validation

The previous lock's review reference, `Owner review of a1d08ee on 2026-11-28`, applies to its prior snapshot. Sprint 2 business approval comes from the existing consolidated approval record and 2.04's recorded approval, merged at `add93b2`. The 2 December user request authorizes this documentation/source-lock synchronization and latest-source precedence. It does not constitute an independent review of agent-authored implementation requirements.

Validate from the repository root with `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`, `matrix --source-prefix backend/docs/ --out docs/traceability --check`, and `python -m unittest discover -s tools/traceability/traceability/tests -p 'test_*.py'`. Source locking detects content changes; it proves neither implementation coverage nor executable acceptance.
