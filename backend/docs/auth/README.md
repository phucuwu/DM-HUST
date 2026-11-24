# Identity and student modules

This page describes the code. It is repository guidance derived from the specification, not a BA source. The rules come from the [corrected Auth specification](../ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md), the [confirmed repository decisions](../ba/README.md) and feature S1-F02 ([`specs/002-identity-session`](../../../specs/002-identity-session/spec.md)): password sign-in, DMS sessions, student self-registration and profile approval, and the minimum administrator provisioning. Google sign-in is Sprint 2.

Two modules hold the work. The `student` module sees `identity` only through `identity.contract` (research B6), and ArchUnit tests enforce that.

## `modules.identity`

| Package | Responsibility |
| --- | --- |
| `api` | HTTP controllers, request/response DTOs, and error-to-status mapping. |
| `contract` | Published Java interfaces consumed by student and housing. |
| `application.auth.command` | Registration, sign-in, password change, logout and refresh handlers, injected directly. |
| `application.account.command` | Administrator reset, email correction and account lifecycle handlers. |
| `application.account.query` | Account descriptions and directory queries through read contracts. |
| `application.bootstrap.command` | Initial administrator and development seed handlers. |
| `application.error` | Application errors and validation details without HTTP dependencies. |
| `application.auth.port` | Password hashing interface implemented by the security adapter. |
| `domain` | Account, role, password, lockout and session policies. |
| `domain.entity` | JPA-backed account, role, session, refresh-token and bootstrap models. |
| `domain.repository.read` / `write` | Focused persistence contracts on the existing single datasource. |
| `infrastructure.persistence.write` | Concrete Spring Data JPA repositories, shared by read/write adapters on the primary datasource. |
| `infrastructure.persistence.IdentityStatements` | Atomic SQL implementation of the account-security and session repository contracts. |
| `infrastructure.persistence.adapter` | Implementations of account, role, lifecycle, email and bootstrap persistence contracts. |
| `infrastructure.security` | JWT/cookie handling, Argon2id implementation, throttling and security filters. |
| `infrastructure.config` | Startup runners. |

Application code depends on repository contracts and domain entities. Infrastructure implements those contracts. Application handlers own transaction orchestration; SQL remains atomic for lockout, refresh rotation and revocation. HTTP status mapping belongs to `api.IdentityHttpErrors` and `api.IdentityExceptionHandler`.

The owner approved this PLM-inspired identity rework on 2026-11-22: HTTP in `api`, published contracts in `contract`, JPA-backed domain entities, directly injected handlers, focused repository contracts, and one datasource. These decisions supersede conflicting previous identity layout rules. The owner extended this layout to all business modules on 2026-11-24; platform retains its technical packages. Endpoint paths, payloads, error codes, database schema and business policies are preserved.

## Following a request through the layers

For registration, start at `api.AuthController.register`. It accepts `api.request.RegisterRequest`, applies request throttling, and invokes `application.auth.command.RegisterStudentHandler` directly. The handler validates domain policies, coordinates the transaction and audit, and calls `domain.repository.write.AccountWriteRepository` and `RoleWriteRepository`.

Spring injects `infrastructure.persistence.adapter.AccountRepositoryAdapter` and `RoleRepositoryAdapter` for those interfaces. They use concrete repositories in `infrastructure.persistence.write` to persist the JPA-backed domain entities. The account adapter translates the email constraint violation into `DuplicateAccountEmailException`; the handler turns that into the application error `EMAIL_ALREADY_USED`. `api.IdentityExceptionHandler` chooses HTTP 409 and builds the existing error envelope.

Account/session concurrency operations follow the same dependency direction. `SignInHandler` depends on `AccountSecurityRepository` and `SessionWriteRepository`; `IdentityStatements` implements those interfaces with the existing atomic SQL. Application code cannot import that implementation. Query handlers inject read contracts. Write contracts may include reads needed inside a write transaction, and both use the same primary datasource.

The repository interfaces do not start separate transactions. Handler transaction boundaries, mandatory participation for email correction, explicit flush timing, and audit rollback behavior are preserved.

## `modules.student`

| Package | Contents |
| --- | --- |
| `domain` | `ProfileInput`, `ProfileFieldRules` (required fields, lengths, enumerations, "only the phone after approval"), `ProfileStatus`, `EnrollmentStatus`, `Gender`, `FullNameSearch`. |
| `application` | Direct command/query handlers for profiles, review, correction, directory, home and account archive workflows. |
| `domain.entity` | JPA-backed student records. |
| `domain.repository.read` / `write` | Focused persistence contracts, sharing the primary datasource. |
| `infrastructure.persistence` | `StudentStatements` (plain SQL, `FOR UPDATE`, `version` as the review token). |
| `api` | Student HTTP controllers, request/response DTOs and HTTP error mapping. |

## Processes and use cases

| Process or rule | Use case | Operation |
| --- | --- | --- |
| Student self-registration (BQ-26) | `RegisterStudentHandler` | `POST /api/auth/register` |
| Password sign-in, lockout (BQ-25, BQ-27d) | `SignInHandler` | `POST /api/auth/login` |
| PR-AUTH-02, logout of the current session | `LogoutHandler` | `POST /api/auth/logout` |
| Refresh rotation (SD-03) | `RefreshCredentialHandler` | `POST /api/auth/refresh` |
| Session check on every request (SD-04) | `SessionGuard` | every authenticated request |
| Own account | `DescribeAccount` | `GET /api/me` |
| Password change (BQ-27b) | `ChangePasswordHandler` | `POST /api/me/password` |
| Administrator reset (BQ-27c) | `ResetPasswordHandler` | `POST /api/admin/accounts/{accountId}/password-reset` |
| PR-AUTH-07, initial administrator (BQ-33) | `BootstrapAdministratorHandler` | start-up variables only |
| Demo staff seed (BQ-10) | `SeedStaffAccountsHandler` | `local` and `shared-dev` start-up only |
| PR-AUTH-04 guard, last administrator | `AdministratorGuardHandler` | `AccountLifecycle#deactivate`, for S1-F03 |
| Profile submission and review (BQ-29) | `SubmitProfile`, `ReviewProfile`, `ListPendingProfiles`, `OwnProfile` | `/api/me/student-profile`, `/api/student-profiles` |

The HTTP contract is [`contracts/identity-api.yaml`](../../../specs/002-identity-session/contracts/identity-api.yaml); `ContractConformanceIT` compares the generated OpenAPI with it.

## Related and future workflows

- Google sign-in and account linking (Sprint 2, BQ-28, BQ-30).
- Student owns the administrative deactivation/reactivation and correction endpoints. It calls identity's `AccountLifecycle` and `AccountAdministration` contracts; identity retains account writes and session revocation.
- Administrator staff provisioning and role assignment remain future work. Startup bootstrap and development seeds remain implemented.
- Password reset by email (Sprint 2).

## Configuration

`DMS_JWT_SIGNING_KEY` is required by the web application; `DMS_JWT_PREVIOUS_SIGNING_KEY` is optional during a key rotation. The bootstrap reads `DMS_BOOTSTRAP_ADMIN_EMAIL`, `_PASSWORD` and `_FULL_NAME`; the seed reads `DMS_SEED_*`; registration reads `DMS_REGISTRATION_RATE_LIMIT`, `DMS_REGISTRATION_RATE_WINDOW` and `DMS_TRUSTED_PROXIES`. [`.env.example`](../../.env.example) lists them, with no values.
