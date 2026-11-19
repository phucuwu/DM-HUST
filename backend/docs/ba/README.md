# BA source materials

This directory contains the consolidated BA documents. The former `current` and `original` folders were merged, keeping the corrected or updated copy when filenames overlapped. [manifest.json](manifest.json) records the retained files, their checksums, and their previous locations. Earlier copies remain available in Git history. Use the reading order and confirmed decisions below for current requirements.

## Confirmed decisions

Confirmed by the project owner on 2026-11-11:

- Housing Manager and Accommodation Staff are separate roles. Housing Manager owns room records, room types, capacity versions, status, and rent schedules. Accommodation Staff owns applications, allocations, check-in, and checkout. The workbook's combined role column must not grant both sets of permissions to either role by default. A person may hold both staff roles through explicit assignment.
- Room v0.4 owns room and pricing behavior. Rooms have no capacity or rent overrides; capacity revisions create immutable type versions when eligible; rent changes and room-type reassignments are immutable schedules. Preserve overlapping reservations, effective history, and already-generated bills.
- All users require administrator-provisioned local DMS accounts. Students may be provisioned individually or by CSV/XLSX import. Successful SSO authentication never creates an account.
- Google OpenID Connect is the identity provider/protocol choice. The backend issues DMS JWTs for protected APIs. Provider selection is settled.
- The corrected Auth source replaces the truncated archive version. It declares version 0.3 internally; the archived overview declared 0.3.2. The replacement is authoritative despite the lower version label.
- Decision-register retrieval is deferred. Keep the missing-register note below for reference.
- Envelope fields, token delivery/storage, revocation mechanisms, CORS, tracing, and endpoint contracts are deferred from this reconciliation. No additional choices about them are made here. Existing explicit Auth business policies, including logout and session invalidation, still apply.

## Reading order

1. [Project charter v0.4](HUST_Dormitory_Management_Project_Charter_v0.4.md), system scope and organizational responsibilities.
2. [Architecture overview](software-architecture-overview.md), approved principles and preliminary module list.
3. [API specification](../conventions/api-specification.md), API conventions and draft contract details.
4. [Room specification v0.4](Business%20Process%20Specification/HUST_Room_Management_Process_Specification_v0.4.md), room and room-type rules.
5. [Corrected Auth specification](Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md), complete account, session, provisioning, import, and audit processes. This supersedes the earlier truncated overview in Git history.
6. [Current working permission matrix](access-control-matrix.md), approved room/type configuration and accommodation responsibilities with separate roles.
7. [Supplied access-control workbook](HUST_DMS_Access_Control_Matrix.xlsx), historical proposals. For the reconciled operations, use the current matrix instead.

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

The source specifications remain drafts. Confirmed choices above resolve the listed discrepancies without implying approval of every source detail.
