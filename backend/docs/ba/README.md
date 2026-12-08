# BA source materials

This directory contains the consolidated BA documents. The former `current` and `original` folders were merged, keeping the corrected or updated copy when filenames overlapped. [manifest.json](manifest.json) records the retained files, their checksums, and their previous locations. Earlier copies remain available in Git history. Use the reading order and confirmed decisions below for current requirements.

## Confirmed decisions

### Update 2026-12-02: Sprint 2 source reconciliation

The [Sprint 2 index and existing BA approval record](Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md) govern WBS 2.03 to 2.08 and the added S2-PLAT-RL task. Five BSPs contain version 0.2 dated 29 November despite their stable `v0.1` filenames; applications remains approved version 0.1. The application walkthrough is historical. These latest recorded decisions supersede conflicting older statements within their scope.

- Accommodation Staff owns profile approval, application windows/policies, scoped application/residency work and other Accommodation Staff members' building assignments. Housing Manager retains facilities, room/type and rent-schedule responsibility. Building assignment may target any building, requires a reason and takes immediate effect without ending sessions; staff cannot change their own scope. It grants neither wider record access nor the administrator staff directory.
- All Active Finance Staff may handle metering, tariffs, billing, payment confirmation/corrections, debt reports/CSV and financial audit across the dormitory. System Administrator alone gains no operational authority.
- Sprint 2 includes self-service Forgot password and inbox-confirmed temporary-password replacement under the approved independent recovery limits. No administrator-created students or bulk student import returns.
- Applications use a fixed published policy and ranked queue with no manual overrides. Allocation is immediate, reserves one room-capacity unit and has no offer-acceptance step. Verified departure releases capacity; financial clearance waits for all positive posted balances and final charges.

Use the [updated permission matrix](access-control-matrix.md) and [reconciliation report](../reviews/sprint2/00-source-reconciliation.md) for exact sources, affected Sprint 1 contracts/screens and remaining refinement. Documentation registration and source locking do not establish delivery. Historical decisions below retain their dates and describe their original scope.

### Update 2026-11-21 (identity and sign-in)

These decisions supersede the 2026-11-11 items marked *(superseded)* below. The records are in [`../reviews/sprint1/01-ba-decisions.md`](../reviews/sprint1/01-ba-decisions.md) §2.3–§2.8 and [`05-approval-record.md`](../reviews/sprint1/05-approval-record.md).

**Sign-in and accounts**

- **Sign-in** is by email and password. A personal Google account may be linked later from a signed-in session and then used to sign in (planned for Sprint 2). The backend issues DMS JWTs for protected APIs. Owner decision BQ-25.
- **Student accounts** are created only by **self-registration**. BQ-29 originally assigned profile approval to Housing Manager; the later Sprint 2 role decision assigns it to Accommodation Staff. Profile approval still gates student services. Administrator creation of students and CSV/XLSX import are removed (BQ-26, BQ-29, BQ-34).
- **Staff accounts** are created by a System Administrator (planned for Sprint 2), by the initial provisioning procedure, or by a seed in non-production environments only (BQ-23).

**Security decisions** (owner-approved; the frontend lead also approved SD-06):

- SD-03: token model;
- SD-04: session check;
- SD-05: cookie delivery, CSRF and CORS;
- SD-06: API contract and error codes, including HTTP 429.

These replace the "deferred" note below for token delivery, revocation, CORS and the identity endpoint contracts.

**Source documents**

- The authoritative Auth source is now [Auth v0.4](Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md), written by the backend team under the BA's delegation and authorized by the BA for official use. Auth v0.3 is kept unchanged as history.
- Backend constitution 2.0.1 approved by the owner (`.specify/memory/constitution.md`).

### Confirmed by the project owner on 2026-11-11

- Housing Manager and Accommodation Staff are separate roles. Housing Manager owns room records, room types, capacity versions, status, and rent schedules. Accommodation Staff owns applications, allocations, check-in, and checkout. The workbook's combined role column must not grant both sets of permissions to either role by default. A person may hold both staff roles through explicit assignment.
- Room v0.4 owns room and pricing behavior. Rooms have no capacity or rent overrides; capacity revisions create immutable type versions when eligible; rent changes and room-type reassignments are immutable schedules. Preserve overlapping reservations, effective history, and already-generated bills.
- *(Superseded 2026-11-21: students self-register; import removed.)* All users require administrator-provisioned local DMS accounts. Students may be provisioned individually or by CSV/XLSX import. Successful SSO authentication never creates an account.
- *(Superseded 2026-11-21: email and password sign-in; Google only as a linked personal account.)* Google OpenID Connect is the identity provider/protocol choice. The backend issues DMS JWTs for protected APIs. Provider selection is settled.
- *(Superseded 2026-11-21 by Auth v0.4.)* The corrected Auth source replaces the truncated archive version. It declares version 0.3 internally; the archived overview declared 0.3.2. The replacement is authoritative despite the lower version label.
- Decision-register retrieval is deferred. Keep the missing-register note below for reference.
- *(Partly superseded 2026-11-21: envelope fields, token delivery and storage, revocation, CORS and the identity endpoint contracts are decided by SD-03–SD-06 and the approval record; tracing is still deferred.)* Envelope fields, token delivery/storage, revocation mechanisms, CORS, tracing, and endpoint contracts are deferred from this reconciliation. No additional choices about them are made here. Existing explicit Auth business policies, including logout and session invalidation, still apply.

## Reading order

1. [Project charter v0.4](HUST_Dormitory_Management_Project_Charter_v0.4.md), system scope and organizational responsibilities.
2. [Architecture overview](software-architecture-overview.md), approved principles and preliminary module list.
3. [API specification](../conventions/api-specification.md), API conventions and draft contract details.
4. [Room specification v0.4](Business%20Process%20Specification/HUST_Room_Management_Process_Specification_v0.4.md), room and room-type rules.
5. [Auth specification v0.4](Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md): sign-in, registration, profile approval, sessions, passwords, account administration and audit. It supersedes [v0.3](Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md), which remains for history.
6. [Current working permission matrix](access-control-matrix.md), approved room/type configuration and accommodation responsibilities with separate roles.
7. [Supplied access-control workbook](HUST_DMS_Access_Control_Matrix.xlsx), historical proposals. For the reconciled operations, use the current matrix instead.
8. [Sprint 2 business process specifications](Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md), latest approved applications, account administration, residency, financial and notification scope. Read its role decision and approval record before applying conflicting older actor or workflow wording.

`Diagram/` and `ERD/` contain supplied diagrams. `Resources.xlsx` contains supporting resource material. Use the [updated Word exemplar](Business%20Process%20Specification/BSP-examplar-template.md.docx) for the corrected provisioning example. Its original Markdown-in-Word format is preserved. The complete corrected Auth Markdown remains the requirements source.

## Room and pricing conflict

The workbook describes operations that change different business data from those in Room v0.4. This affects payloads, authorization, storage, and billing, not just endpoint names.

| Operation | Workbook proposal | Room v0.4 rule |
| --- | --- | --- |
| Change capacity | Edit a room's bed count, subject to current occupancy | Capacity comes from the associated room-type version. A type capacity revision creates a new immutable version only when no room currently references the type and no pending incoming reassignment targets it. To change an existing room's capacity, schedule a reassignment to a different eligible type and validate all overlapping reservations. BR-RM-42, BR-RM-43, BR-RM-47, BR-RT-18. |
| Change rent | Set rent on an individual room | Schedule rent on the logical room type. The effective rate applies to every associated room and its residents, including existing residents. Rooms have no price overrides. BR-RT-09, BR-RT-14. |
| Change a pending schedule | A new price submission overwrites the pending price | At most one pending rent change per type. Reject another submission while one is pending; editing, replacement, and cancellation are forbidden. Room-type reassignments have the same immutability policy. BR-RT-17, BR-RM-54. |
| Choose the effective month | Next billing month | Use the next eligible month after the latest already-generated affected billing month. Preserve paid and unpaid obligations and historical associations. BR-RT-15, BR-RT-16, BR-RT-32, BR-RM-55. |

### Approved reconciliation

The project owner approved the Room v0.4 approach and the role separation below. The [current working permission matrix](access-control-matrix.md) records the reconciled operations. Give Housing Manager the room/type mutation permissions; give Accommodation Staff allocation and residency permissions, without inheriting room configuration rights. Specify any shared read permissions separately.

Separate ordinary room metadata updates, room-type capacity revision, type-level rent scheduling, and room-type reassignment into distinct use cases. Request payloads must not accept room-level capacity or rent overrides. Reject attempts to replace a pending schedule. Keep the immutable history and billing protections from Room v0.4.

For example, if type T has a rent of 1,000,000 and a scheduled increase to 1,100,000, a second submission of 1,200,000 is rejected while the first is pending. Once effective, another future change may be scheduled. If only room A101 needs a different rate or capacity, assign it to a suitable different type from an eligible future month rather than changing A101's own rent or bed count.

This reconciliation is approved. The original workbook is preserved as received; the current matrix supersedes its conflicting operations within the scope documented there. Permissions outside that scope remain to be specified separately.

## Remaining source notes

- The workbook suggests `/api/v1`; the API specification explicitly selects `/api`. Follow `/api`.
- The room specification references a decision register and distinguishes confirmed from assistant-resolved choices. That register is absent. The architecture/API also cite TD-001 through TD-025 without the original register. Retrieval is deferred by the project owner and is not a prerequisite for this setup.

Source approval is document-specific. The original charter and Room draft labels do not negate later confirmed decisions. Auth v0.4 was authorized for official use, and the six Sprint 2 BSPs carry their recorded business approval. Neither approval implies delivery or settles their explicitly deferred technical details.
