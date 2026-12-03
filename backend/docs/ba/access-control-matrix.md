# Current working permission matrix

The project owner approved this reconciliation of Room v0.4 and the separate Housing Manager and Accommodation Staff roles. It supersedes conflicting room configuration, pricing, and accommodation responsibility entries in the [supplied workbook](HUST_DMS_Access_Control_Matrix.xlsx). It is a scoped working matrix, not a complete authorization contract for every DMS feature.

## Reconciled operation grants

**Sprint 2 update, 2026-12-02.** The latest [role decision](Business%20Process%20Specification/Sprint_2_Role_Responsibilities_Decision.md) and [BA approval record](Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md#approval-record) extend this matrix. The grants below describe approved business responsibilities. Delivered Sprint 1 authorization and contracts still need the changes listed in the [reconciliation report](../reviews/sprint2/00-source-reconciliation.md).

Yes grants responsibility for the operation, subject to business prerequisites. A dash grants no permission through that role alone. Multiple staff roles may be explicitly assigned to the same account; permissions combine subject to the applicable restrictions. System Administrator does not automatically inherit housing or accommodation privileges.

| Operation | Housing Manager | Accommodation Staff | System Administrator | Finance Staff | Maintenance Staff | Student |
| --- | --- | --- | --- | --- | --- | --- |
| Create a room | Yes | - | - | - | - | - |
| Update room physical metadata | Yes | - | - | - | - | - |
| Change room operational status | Yes | - | - | - | - | - |
| Create a room type | Yes | - | - | - | - | - |
| Edit room-type name or description | Yes | - | - | - | - | - |
| Revise room-type capacity when eligible | Yes | - | - | - | - | - |
| Schedule a room-type rent change | Yes | - | - | - | - | - |
| Deactivate or reactivate a room type | Yes | - | - | - | - | - |
| Schedule a room's reassignment to another type | Yes | - | - | - | - | - |
| Approve or reject a student profile | - | Yes | - | - | - | - |
| Configure/publish application windows and eligibility/priority policy | - | Yes | - | - | - | - |
| Assign/remove another Accommodation Staff member's building access | - | Yes | - | - | - | - |
| Create/administer staff accounts and assign staff roles | - | - | Yes | - | - | - |
| Deactivate/reactivate accounts or reset another account's password | - | - | Yes | - | - | - |
| Browse the staff administration directory | - | - | Yes | - | - | - |
| Review and process accommodation applications | - | Yes | - | - | - | - |
| Allocate a room to a student | - | Yes | - | - | - | - |
| Record student check-in | - | Yes | - | - | - | - |
| Transfer a resident between authorized rooms | - | Yes | - | - | - | - |
| Record student checkout | - | Yes | - | - | - | - |
| Receive the limited financial-clearance result for an authorized stay | - | Yes | - | - | - | - |
| Capture/import/accept meter readings and manage utility tariffs | - | - | - | Yes | - | - |
| Prepare/review/issue monthly invoices and post charge adjustments | - | - | - | Yes | - | - |
| Manage receiving-bank instructions and confirm/correct receipt postings | - | - | - | Yes | - | - |
| View/export dormitory-wide debt reports as CSV | - | - | - | Yes | - | - |
| Review dormitory-wide financial audit history | - | - | - | Yes | - | - |
| Review accommodation audit history within source-process scope | - | Yes | - | - | - | - |
| Handle failed business-notice delivery for the owning team's records | - | Yes | - | Yes | - | - |
| Submit/view/edit/withdraw own application and submit an eligible appeal | - | - | - | - | - | Yes |
| View own assignment and request/withdraw pre-arrival cancellation | - | - | - | - | - | Yes |
| View own invoices and submit/withdraw own payment claims | - | - | - | - | - | Yes |
| Read own notices and manage own business-email preference | - | - | - | - | - | Yes |

These grants do not override account status, resource restrictions, workflow preconditions, or transaction/concurrency rules. Housing Manager supervision alone does not grant Accommodation Staff operations; assign both roles explicitly where needed. Application submission by students is a separate operation outside this table.

## Business constraints on granted operations

- Room capacity and rent are derived values. Room create/update payloads must not accept independent capacity or price overrides. A metadata update cannot silently change the room's type. BR-RM-39, BR-RM-42, BR-RM-47.
- A capacity revision creates a new immutable room-type version only if no room currently references that logical type and no pending incoming reassignment targets it. Historical versions remain unchanged. BR-RT-18, BR-RT-19, BR-RT-30.
- Changing an existing room's capacity or rate requires a suitable different type and an eligible future-effective room-type reassignment. Validate all overlapping Allocated and CheckedIn reservations against the target capacity. BR-RM-43, BR-RM-45, BR-RM-47.
- A type-level rent change applies to all associated rooms and residents, including existing residents, from its effective billing month. BR-RT-09, BR-RT-14.
- Each logical type permits at most one pending rent change. Each room permits at most one pending type reassignment. Pending schedules cannot be edited, replaced, or cancelled; reject conflicting submissions. BR-RT-17, BR-RM-54.
- Use the next eligible billing month after the latest already-generated affected billing month. Preserve both paid and unpaid obligations and all effective-dated history. BR-RT-03, BR-RT-15, BR-RT-16, BR-RT-32, BR-RM-55.
- Neither room nor room-type records may be permanently deleted through normal operations. Use the permitted status transitions and preserve history. BR-RM-13, BR-RT-27.
- Allocation and check-in must satisfy room/type eligibility and capacity requirements. Room status is distinct from occupancy; Available does not guarantee an unreserved bed. BR-RM-01, BR-RM-40, BR-RM-52.

The full [Room v0.4 specification](Business%20Process%20Specification/HUST_Room_Management_Process_Specification_v0.4.md) owns the complete room rules, including auditing and valid status transitions. [Auth v0.4](Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md) owns account classification and role-assignment constraints, subject to the later Sprint 2 decisions. Auth v0.3 remains historical.

## Sprint 2 scopes and safeguards

- Accommodation operations retain authorized record/building scope. Transfers require both room scopes. Assigning another staff member to any building does not grant the actor student or residency access there. No self-assignment is permitted, and building changes require a nonblank audited reason and immediate enforcement without session invalidation. Account-role changes remain administrator actions and invalidate sessions.
- Profile approval moves to Accommodation Staff while preserving states, review reasons, audit and the pre-approval student-service gate. Earlier directory visibility is a delivered Sprint 1 baseline; reconcile pending-profile review and scoped profile-evidence reads through derived contracts rather than inferring unrestricted access.
- The administrator staff directory remains administrator-only. The operational building-assignment selector provides only the staff information needed for that operation. Role changes, account deactivation/reactivation and administrator password resets require nonblank audited reasons. Preserve the last Active System Administrator guard and prohibit administrator self-reset through that operation.
- Every Active Finance Staff member has the approved dormitory-wide financial grants. A second approver is optional. Financial access does not grant unrestricted student profiles/evidence. Accommodation Staff receives only the clearance result needed for an authorized stay.
- Students operate only on their own records. Applications require an Active account, approved profile and STUDYING enrollment. Public recovery requests use common acknowledgements for eligible, unknown and Inactive accounts. Signed-in account owners may link their own Google identity under Auth and 2.03; these identity operations do not grant operational roles.
- Payment claims never change settlement by themselves. Verified departure releases capacity independently of financial clearance. Historical record access and notice links recheck current permissions; owning-team queues preserve the source process's scope.

## Permissions still outside this reconciliation

Shared student directory, room/type detail and price-history reads retain the existing Sprint 1 operation-specific permissions and field filters. Maintenance and other unlisted operations require their own explicit source grants. The Sprint 2 tables above settle the listed business grants; derived endpoint mapping, permission identifiers and any unresolved record-scope details still require implementation contracts. Do not infer additional rights from a staff title or the workbook's combined role column.

HTTP routes, DTOs, permission identifiers, and the deferred API/security implementation choices are not selected by this matrix.
