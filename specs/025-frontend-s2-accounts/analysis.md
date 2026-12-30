# Specification Analysis Report: S2-F25

**Date**: 2026-12-31, **before code** (G5 not passed). **Inputs**: spec.md, plan.md, tasks.md, `specs/012-s2-account-administration/` (spec, contracts), `identity-api.yaml`, the controllers, DTO records and handlers of `identity` and `housing`, the frontend on this branch.

## Coverage

| ACs | Task |
| --- | --- |
| 001-01 to 001-04 | T008 |
| 002-01 to 002-04 | T009 |
| 003-01 to 003-04 | T021 |
| 004-01 to 004-04 | T022 |
| 005-01 to 005-03 | T012 |
| 006-01, 006-02 | T013 |
| 007-01 to 007-03 | T015 |
| 008-01, 008-03 | T016 |
| 008-02 | T006 |
| 009-01, 009-02 | T018 |
| 010-01, 010-02 | T019 |

31 of 31 ACs have a test task.

## Contract against controllers

Matching: methods and paths of N-1 to N-11, deactivate, reactivate and password reset; request records `{fullName, email, roles}`, `{roles, reason}`, `{email}`, `{token}`, `{token, newPassword}`, `{reason}`, `{add, remove, reason}`; `Me`, `GoogleIdentity {linked, linkedAt, available}`, `GoogleAuthorization {authorizationUrl}`; callback outcomes and the seven reasons; grants.

| # | Difference or gap | Handling |
| --- | --- | --- |
| D1 | `http-api.md` says OUTLINE, "Nothing here is implemented", but the routes are built | OPEN-FE-1 |
| D2 | `identity-api.yaml` marks Google routes PROPOSED and the others as slice revisions, none AGREED | OPEN-FE-1 |
| D3 | Reason limit: 1000 in the common rules, 500 in section 4, the YAML and the code | OPEN-FE-3 |
| D4 | Role change answer has no `fullName` or `email` (null fields left out) | Plan decision 1 |
| D5 | Building change answer carries `fullName`, `email`, `status` as null | Client keeps the row |
| D6 | No route reads one staff account | OPEN-FE-2 |
| D7 | No unlink route; BR-AUTH-179 forbids it, although unlink was asked for in the feature outline | Not specified |
| D8 | Building access is granted to Accommodation Staff (code, access matrix, BA 5.23), not to Housing Manager as BA 5.15 and the feature outline say | Accommodation Staff; 5.23 supersedes |
| D9 | The frontend sends no `reason` on deactivate, reactivate and reset; the backend requires it (400) | T005 to T007 |

## Findings

| ID | Severity | Summary | Action |
| --- | --- | --- | --- |
| C1 | HIGH | Routes not AGREED (Principle X) | T002 before code |
| D9 | HIGH | Existing student actions are broken against the backend | Phase 1 first |
| U1 | MEDIUM | Google availability unknown before sign-in | OPEN-FE-4 |
| U2 | MEDIUM | Place of the link card | OPEN-FE-5 |
| R1 | MEDIUM | Email links need `DMS_FRONTEND_BASE_URL` and a host that serves the app for deep paths | Check at T025 |
| R2 | LOW | AC-S1-F08-004 and 005 behaviour changes (reason added) | The backend contract section 1 requires it; the frontend lead reviews it with the spec |
| U3 | LOW | Whether an inactive building may be assigned is not stated | Offer all, mark inactive; the backend decides |

## Not checked

No build, test or application run. `trace.py` not run; the registry is unchanged. Response examples of the YAML were not compared field by field. Sort parameters and the web host configuration for deep links were not checked. The behaviour of the pre-approval filter for Google routes was read only by search.
