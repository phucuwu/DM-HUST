# Student profiles: technical guide (S1-F03)

Implementation of [specs/003-student-accounts](../../../specs/003-student-accounts/). Contract: [student-api.yaml](../../../specs/003-student-accounts/contracts/student-api.yaml). Schema: ERD v1 revision 4.

The routes, permission checks and tests below describe the delivered Sprint 1 implementation. The [Sprint 2 reconciliation](../reviews/sprint2/00-source-reconciliation.md) requires Accommodation Staff profile review, scoped supporting-file access and mandatory account-action reasons. Update the agreed identity/student contracts, authorization, field/state visibility, handlers, audit role output and corresponding UI/tests together. New source registration does not change executable grants or establish those contracts.

## Routes and permission checks

Staff and administrator operations check the relevant `identity.contract.Operation` before looking up the target. An unauthorized caller gets the same 403 for every target. The account routes belong to identity's `AccountController`.

| Route | Operation id | Permission | Handler |
| --- | --- | --- | --- |
| `GET /api/students` | `searchStudents` | `STUDENT_SEARCH` (all staff roles) | `ReadStudentHandler#search` |
| `GET /api/students/{accountId}` | `getStudentProfile` | `STUDENT_PROFILE_READ` (all staff roles) | `ReadStudentHandler#read` |
| `PATCH /api/students/{accountId}` | `correctStudentProfile` | `STUDENT_PROFILE_CORRECT` (System Administrator) | `ManageStudentHandler#correct` |
| `POST /api/accounts/{accountId}/deactivate` | `deactivateAccount` | `ACCOUNT_DEACTIVATE` | `ManageAccountHandler#deactivate` |
| `POST /api/accounts/{accountId}/reactivate` | `reactivateAccount` | `ACCOUNT_REACTIVATE` | `ManageAccountHandler#reactivate` |
| `GET /api/correction-requests?status=OPEN` | `listCorrectionRequests` | `CORRECTION_REQUEST_LIST` | `ReadCorrectionRequestHandler#open` |
| `POST /api/correction-requests/{requestId}/approve`, `/reject` | `approveCorrectionRequest`, `rejectCorrectionRequest` | `CORRECTION_REQUEST_DECIDE` | `ManageCorrectionRequestHandler#approve`, `#reject` |
| `GET /api/me/home` | `getStudentHome` | Student classification; no query parameter | `ReadHomeHandler#home` |
| `GET /api/me/student-profile/history` | `getOwnProfileHistory` | Student; `page`, `size` only; allowed before approval | `ManageStudentProfileHandler#readOwnHistory` |
| `GET`, `POST /api/me/student-profile/correction-requests` | `listOwnCorrectionRequests`, `submitCorrectionRequest` | Student; submission needs an APPROVED profile | `ReadCorrectionRequestHandler#own`, `ManageCorrectionRequestHandler#submit` |

`student.domain.ProfileVisibility` defines the field matrix. `StudentProfileResponse` serializes the visible fields selected in `StudentProfileResult`. After the permission check, an unknown id, a Staff account and a profile outside the caller's visible states all return the same 404.

Student endpoints use `application.authorization.RequireOperation` and `RequireStudent`. `StudentAuthorizationInterceptor` checks them before MVC deserializes or validates request bodies. Authorized callers receive the platform `UNKNOWN_FIELD` detail for undeclared JSON fields. Handlers retain authorization checks for calls outside HTTP.

## Data

Read repositories and row records live in `application.port.read`. Write repositories live in `domain.repository.write`. The implementations in `infrastructure.persistence.adapter` use `NamedParameterJdbcTemplate` and, for some profile and correction-request reads, Spring Data interfaces in `infrastructure.persistence.jpa`. Multi-query directory, home and correction-list handlers use read-only transactions. Errors use `platform.error.DomainException`, mapped by `GlobalExceptionHandler`.

| Changeset | Content |
| --- | --- |
| `identity/004-account-directory-view.xml` | View `account_directory` (`account_id`, `login_email`, `classification`, `is_active`), published by identity (K-2) |
| `student/002-history-last-viewed.xml` | `student.history_last_viewed_at` |
| `student/003-profile-correction-request.xml` | `profile_correction_request`; partial unique index `ux_profile_correction_request_open` |
| `student/004-search-indexes.xml` | Indexes on `lower(student_id)` and `full_name_search` |

The student module's SQL names only `student`, `profile_correction_request`, `account_directory` and `audit_event` (`StudentSqlWhitelistTest`). Student profile corrections call `identity.contract.AccountAdministration#correctEmail` to change the login email. Identity handles account archive and reactivation directly.

Audit: every profile event targets `STUDENT_PROFILE` / account id, with field-level old and new values and `actorRole` (`ProfileAudit`). The history reads them back through `platform.audit.AuditQuery`, which never returns the actor's account id.

## Concurrency

Lock order (ERD v1 §11, data-model.md): `role` → `user_account` → `student` → `profile_correction_request`, at READ COMMITTED.

- **Correction.** `correctEmail` locks `user_account` FOR UPDATE; then `student` FOR UPDATE; then the state and the `version` are checked. The `lower(login_email)` unique index settles two corrections to the same email (`EMAIL_ALREADY_USED`).
- **Request submission.** `student` FOR SHARE; the partial unique index admits one OPEN request (`CORRECTION_REQUEST_ALREADY_OPEN`).
- **Request decision.** Approval first rejects a request already known to be closed. It applies the correction and then locks the request FOR UPDATE, all in one transaction; a request no longer OPEN rolls everything back (`CORRECTION_REQUEST_STATE_CONFLICT`).
- **Archive.** S1-F02's last-administrator guard; reactivation locks the account row.

## Verification

```sh
cd backend
./mvnw verify                                                            # unit, web, Testcontainers, ArchUnit
./mvnw verify -Ddms.it.excludedGroups= -Dit.test=StudentPerformanceIT    # SC p95 measurement (on demand)
```

Tests by story: `StudentCrossAccessIT`, `CorrectProfileIT`, `CorrectEmailIT`, `CorrectionConcurrencyIT` (US2); `StaffProfileReadIT` (US5); `StudentSearchIT` (US3); `AccountControllerIT`, `NoDeleteOperationIT` (US4); `StudentHomeIT` (US6); `CorrectionRequestIT`, `CorrectionRequestConcurrencyIT` (US8); `OwnHistoryIT` (US9); `AdminChangeNoticeIT` (US10); `StudentContractConformanceIT` (US7). Foundation: `AuditQueryIT`, `ProfileVisibilityTest`, `AccentFoldingTest`, `StudentModuleBoundaryTest`, `StudentSqlWhitelistTest`.
