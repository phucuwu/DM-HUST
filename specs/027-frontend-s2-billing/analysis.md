# Specification Analysis Report: S2-F27

**Date**: 2026-12-31, before code. **Status**: Draft, waiting for approval by the frontend lead. **Inputs**: spec.md (13 stories, 46 ACs), plan.md, tasks.md, `specs/015-s2-metering-billing/` (spec, http-api.md, openapi.proposed.json schemas, validation-limits.json), the finance controllers and parts of their handlers, `OperationPermissions`, the frontend on this branch.

## Coverage

| Story | ACs | Test task | Build task |
| --- | --- | --- | --- |
| US-001 | 001-01, 02 | T004 | T006 |
| US-002 | 002-01 to 05 | T007 | T009 |
| US-003 | 003-01 to 03 | T008 | T010 |
| US-004 | 004-01 to 07 | T011 | T013 |
| US-005 | 005-01, 02 | T012 | T014 |
| US-006 | 006-01 to 05 | T015 | T017 |
| US-007 | 007-01 to 04 | T016 | T018 |
| US-008 | 008-01 to 04 | T019 | T020 |
| US-009 | 009-01, 02 | T021 | T021 |
| US-010 | 010-01 to 03 | T022 | T022 |
| US-011 | 011-01, 02 | T023 | T023 |
| US-012 | 012-01 to 03 | T024 | T024 |
| US-013 | 013-01 to 04 | T025 | T026 |

46 of 46 ACs map to a test task.

## Contract against controllers

| Area | Result |
| --- | --- |
| Paths and methods | The 33 operations of the offered OpenAPI have a controller in the same area; fields compared through the records and parsers. |
| Differences | D-01 to D-08 in spec.md. D-01 (replacement body) is the only one that changes what a request must contain. |
| Query values | Invoice `sort` is `issuedAt,asc` or `issuedAt,desc`; `billingMonth` is a full date; `asOf` is an instant. Page size at most 100. |
| Replay | Every command carries `requestId`; scope is actor, operation, resource, id; another body gives `IDEMPOTENCY_CONFLICT`. |
| Revisions | assignment: meter revision; tariff create: assignment revision; amendment: tariff revision; replacement: assignment revision; accept: import revision; issue: batch revision; correction: reading revision; adjustment: invoice revision; reopen: result revision. |
| Permissions | All `FINANCE_*` operations and `STUDENT_SEARCH`, `STUDENT_PROFILE_READ`, room directory belong to `FINANCE_STAFF`. |

## Findings

| ID | Severity | Summary | Action |
| --- | --- | --- | --- |
| C1 | HIGH | Contract not marked AGREED (Principle X) | OPEN-FE-1 before code |
| U1 | HIGH | No way to reach a month result or a source correction from the screens | OPEN-FE-3 |
| D1 | HIGH | Calendar: tariff before month end, billing after it | OPEN-FE-5 |
| U2 | MEDIUM | No list of residents of a month | OPEN-FE-2 |
| U3 | LOW | No list of imports or batches | OPEN-FE-4 |

## Not checked

- No build, test or request against a running backend.
- Handlers were read only where an error code or revision is named; status codes and `VALIDATION_FAILED` field names are not all confirmed.
- The evidence kind accepted for a tariff amendment (`CORRECTION` proposed) and for a reading row's supporting file (`READING_SOURCE` proposed) is not confirmed in code.
- How a room without a meter or without consumption is calculated.
- `GET /api/finance/utility-tariffs/{tariffId}` and `GET /api/finance/evidence/{evidenceId}` have no screen of their own: the lists and upload answers give the same fields.
- `trace.py` was not run on the registry fragment.
