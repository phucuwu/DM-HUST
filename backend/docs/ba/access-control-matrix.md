# Current working permission matrix

The project owner approved this reconciliation of Room v0.4 and the separate Housing Manager and Accommodation Staff roles. It supersedes conflicting room configuration, pricing, and accommodation responsibility entries in the [supplied workbook](HUST_DMS_Access_Control_Matrix.xlsx). It is a scoped working matrix, not a complete authorization contract for every DMS feature.

## Reconciled operation grants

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
| Review and process accommodation applications | - | Yes | - | - | - | - |
| Allocate a room to a student | - | Yes | - | - | - | - |
| Record student check-in | - | Yes | - | - | - | - |
| Record student checkout | - | Yes | - | - | - | - |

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

The full [Room v0.4 specification](Business%20Process%20Specification/HUST_Room_Management_Process_Specification_v0.4.md) owns the complete rules, including auditing and valid status transitions. The [corrected Auth specification](Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md) owns account classification and role-assignment constraints.

## Permissions still outside this reconciliation

Shared directory, room/type detail, price-history, and audit reads need operation-specific permissions and record filters. This matrix does not infer those grants from a staff title or copy them from the workbook's combined role column. Finance, maintenance, reporting, account administration, student self-service, and other permissions remain governed by their relevant specifications and require their own endpoint mapping when implemented.

HTTP routes, DTOs, permission identifiers, and the deferred API/security implementation choices are not selected by this matrix.
