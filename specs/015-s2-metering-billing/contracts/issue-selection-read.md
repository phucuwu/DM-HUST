# Internal Finance selected-month read v1

Source: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.3 Issue monthly invoices and recover a run` and `| BIL-Q04 |`. The filename is historical; the internal BSP version is v0.2.

`BillingIssueSelectionReadRepository.read(month, selectedStudentIds)` returns exactly one Finance state per selected student, ordered by UUID, from one SQL statement. `MISSING` means no month-result record exists and must not be interpreted as zero charge. `PREVIEW` exposes its current revision identity only; source coverage and line calculations must be freshly checked by the later admission coordinator. `ISSUED` returns the immutable original invoice identity, amount, due date and issue time. `NO_CHARGE` requires a committed zero-result publication. A missing current revision, missing original/zero publication or inconsistent invoice causes failure, not a default value.

This is an internal Finance query, not a public API or D clearance authority. It does not read other modules' tables, grant authorization, enumerate room residents, or substitute for D's historical residency producer. Caller transaction and fresh authorization/guards remain the coordinating command's responsibility. The selection query is C-owned; final A/D/F16 contracts stay independently gated.
