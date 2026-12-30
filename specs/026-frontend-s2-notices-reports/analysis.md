# Specification Analysis Report: S2-F26

**Date**: 2026-12-31, before code. **Status**: Draft, waiting for approval by the frontend lead. **Inputs**: spec.md, plan.md, tasks.md; `specs/017-s2-notifications-reports/spec.md` and `contracts/`; the controllers, response records and handlers of `modules/notification`; the frontend of this branch.

## Coverage

| ACs | Test task | Code tasks |
| --- | --- | --- |
| 001-01 to 001-04 | T006 | T007 to T009 |
| 002-01 to 002-04 | T006 | T007, T009 |
| 003-01 to 003-03 | T006 | T009 |
| 004-01 to 004-03 | T010 | T011 |
| 005-01 to 005-03 | T010 | T011 |
| 006-01 to 006-04 | T012 | T013 |
| 007-01 to 007-03 | T012 | T013 |
| 008-01 to 008-04 | T014 | T015 |

28 of 28 ACs have a test task.

## Contract against controllers

Same in both: the paths and methods of all nine operations; query parameters; the notice, inbox, open, preference, failure, retry, debt row and audit item fields; `REPORT_CHANGED` and `REPORT_INCOMPLETE` (409); `NOT_FOUND` for another's notice or delivery.

| ID | Difference | Handling |
| --- | --- | --- |
| D1 | The contract is marked PROPOSAL | OPEN-FE-1 |
| D2 | The debt report answer also has `page`, `size`, `totalElements`, `totalPages`; the contract does not list them | OPEN-FE-1; the pager needs them |
| D3 | The contract does not name the fields of `coverage`, `filters`, `flags[]` or `studentTotals[]`. Code: `complete, reasons, sourceRevision, invoiceCount`; `studentId, billingMonth, status`; `scope, invoiceRef, problem, reasons`; `studentAccountId, outstanding, credit` | OPEN-FE-1 |
| D4 | The CSV route answers `400 VALIDATION_FAILED` without `reference` or `fingerprint`; a future `reference` or unknown `status` is also 400. The contract names none of these | OPEN-FE-1; the client always sends both |
| D5 | The contract does not list the notice `kind` values or the `recordType` values | Taken from `NoticeKind` and the feeds; OPEN-FE-1 |
| D6 | Open answers `NOT_FOUND` also for an account that is not Active; the contract names only another's notice | No effect on the page |

Other code facts: `domain` and `team` are required (`VALIDATION_FAILED` otherwise); `size` is at most 100; non-students get `FORBIDDEN` on `/api/me/notices` and the preference; a student without an approved profile gets `PROFILE_NOT_APPROVED` (not on the pre-approval allowlist).

## Remaining questions

OPEN-FE-1 to OPEN-FE-5 in spec.md. OPEN-FE-1 blocks code; the others have a default and do not.

## Not checked

No build, test or running backend. Not read line by line: the security filter for background requests, the finance outcome feed (record types taken from its constants), the accommodation scope adapters, the CSV writer.
