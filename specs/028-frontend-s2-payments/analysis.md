# Specification Analysis Report: S2-F28

**Date**: 2026-12-31, before code. **Status**: Draft, waiting for approval by the frontend lead. **Inputs**: spec.md (12 stories, 38 ACs), plan.md, tasks.md, `specs/016-s2-invoice-payments/` (spec headings, contracts), the payment controllers and handlers, the invoice payments BSP, the frontend on this branch.

## Coverage

| Story | ACs | Test task | Build task |
| --- | --- | --- | --- |
| US-001 | 001-01 to 03 | T005 | T007 |
| US-002 | 002-01, 02 | T006 | T007 |
| US-003 | 003-01 to 03 | T008 | T008 |
| US-004 | 004-01 to 04 | T009 | T011 |
| US-005 | 005-01 to 03 | T010 | T011 |
| US-006 | 006-01 to 03 | T012 | T014 |
| US-007 | 007-01, 02 | T013 | T014 |
| US-008 | 008-01 to 05 | T015 | T015 |
| US-009 | 009-01 to 04 | T016 | T016 |
| US-010 | 010-01 to 04 | T017 | T017 |
| US-011 | 011-01 to 03 | T018 | T020 |
| US-012 | 012-01, 02 | T019 | T020 |

38 of 38 ACs map to a test task.

## Contract against controllers

| Area | Result |
| --- | --- |
| Paths, methods, fields | `openapi.proposed.json` and the controllers agree on the routes used, request parts, sort values and kinds. |
| Handoff table | Omits `PUT .../receiving-instructions/{versionId}/qr` and `GET /api/me/payment-actions/{actionId}/invoices`. |
| QR | The handoff prose once described a QR per invoice; `mb-static-qr-handoff.md` and the code use one shared MB Bank QR without amount or content. |
| Exact-repeat submit | Same invoice, predecessor, date, amount, reference and file bytes returns the existing claim, whatever its status; the screen shows that status. |
| Posting code | The student `postings.id` and `activePostingId` are accepted by the correction route. |
| Confirm with `exceptionId` | JSON needs a retained receipt of kind `UNCLAIMED` or `REVERSED`; `SPLIT` cannot be confirmed; a new proof must agree with the facts already recorded. |
| Correction | A missing, same-invoice or no longer pending target gives a reversal only, with status 200. |
| Receiving version | `effectiveFrom` earlier than the server's now, or not after the newest version, gives `RECEIVING_INSTRUCTION_CONFLICT`. |
| Permissions | `FINANCE_PAYMENT_REVIEW`, `_CORRECT`, `_INSTRUCTIONS` belong to `FINANCE_STAFF`; `STUDENT_PAYMENT_OWN_*` to `STUDENT`. |

## Findings

| ID | Severity | Summary | Action |
| --- | --- | --- | --- |
| C1 | HIGH | Contract not marked AGREED (Principle X) | OPEN-FE-1 before code |
| U1 | MEDIUM | No way to list postings for Finance | OPEN-FE-2; a backend change would be asked of its owner |
| U2 | MEDIUM | QR presence cannot be read | OPEN-FE-3 |
| U3 | LOW | Decided claims cannot be read by Finance | D-05 |
| U4 | LOW | Exception rows carry few facts and have no close action | D-07 |
| U5 | LOW | Notice links to payment records have no page yet | S2-F26 follow-up |

## Not checked

- No build, test or request against a running backend; generated Springdoc was not compared.
- Error statuses mapped by the shared exception handler, and `VALIDATION_FAILED` field names, are not all confirmed.
- The content of invoice line labels.
- The Finance balance read for an invoice with an incomplete balance.
- `trace.py` was not run on the registry fragment.
- That the audit history (S2-F26) lists the posting code (`PAYMENT_ACTION` reference) for Finance, used by the default of OPEN-FE-2.
