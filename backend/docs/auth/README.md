# Identity and student modules

This page describes the code. It is repository guidance derived from the specification, not a BA source. The rules come from the [corrected Auth specification](../ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md), the [confirmed repository decisions](../ba/README.md), and feature S1-F02 ([`specs/002-identity-session`](../../../specs/002-identity-session/spec.md)): password sign-in, DMS sessions, student self-registration and profile approval, and the minimum administrator provisioning. Google sign-in is Sprint 2.

Two modules hold the work. The `student` module depends on `identity` only through `identity.contract` (research B6), enforced by ArchUnit tests.

## `modules.identity`

| Package | Responsibility |
| --- | --- |
| `api` | HTTP controllers (`AuthController`, `MeController`, `AccountController`) and single-record request/response DTOs. |
| `api.port` | HTTP-facing `AuthCookieDelivery` and `RegistrationThrottle` interfaces implemented by `infrastructure.security`. |
| `contract` | Published Java interfaces (`AccountAdministration`, `AccountDirectory`, `AccountLifecycle`, `IdentityQueries`, `Permissions`, `StudentAccessGate`) consumed by `student`, `housing`, and `occupancy`. |
| `application.account` | `ManageAccountHandler` (registration, password change, administrator reset, email correction, deactivation/reactivation with the last-administrator guard) and `ReadAccountHandler` (`describe`, `emailsOf`). |
| `application.session` | `ManageSessionHandler` (sign-in, logout, refresh rotation, activity-extending session authentication) and `ReadSessionHandler` (read-only background session authentication). |
| `application.startup` | `BootstrapAdministratorHandler` and `SeedStaffAccountsHandler`, invoked only by start-up runners. |
| `application.authorization` | `OperationPermissions` and `RolePermissions`. |
| `application.audit` | `IdentityAuditEvents`. |
| `application.auth` | `RefreshTokens`, `TemporaryPasswordGenerator`, and `application.auth.port.PasswordHashing`. |
| `application.error` | Application errors and validation details without HTTP dependencies. |
| `application.port.read` | Read-only repository ports (`AccountReadRepository`, `SessionReadRepository`) and read projections (`RefreshOwnerRow`). |
| `domain` | Account, role, password, lockout, and session policies, plus domain models (`UserAccount`, `AccountRole`, `SignInAccount`, `SessionAccount`). |
| `domain.repository.write` | Write repository contracts (`AccountWriteRepository`, `SessionWriteRepository`, `BootstrapWriteRepository`). |
| `infrastructure.persistence.entity` | JPA entity mappings for `user_account`, `account_role`, `dms_session`, `refresh_token`, and `system_bootstrap`. |
| `infrastructure.persistence.jpa` | Spring Data JPA repositories for those entities. |
| `infrastructure.persistence.adapter` | Repository adapters (`AccountWriteRepositoryAdapter`, `AccountReadRepositoryAdapter`, `SessionWriteRepositoryAdapter`, `SessionReadRepositoryAdapter`, `BootstrapWriteRepositoryAdapter`). |
| `infrastructure.security` | JWT/cookie delivery adapter, Argon2id `PasswordHasher`, rate-limiting `RegistrationRateLimiter`, and security filters. |
| `infrastructure.config` | `BootstrapRunner` and `StaffSeedRunner`. |

Application code depends on repository contracts and domain models. Infrastructure implements those contracts and holds JPA entities and Spring Data JPA interfaces. Command handlers orchestrate transactions explicitly with `TransactionTemplate` (and `AuditedOperations` where rejection audits require an independent transaction; `correctEmail` joins the caller transaction with `Propagation.MANDATORY`). Read handlers are annotated with `@Transactional(readOnly = true)` and inject only read repositories. SQL remains atomic for lockout, refresh rotation, session touch, and revocation. HTTP status mapping belongs to `platform.web.GlobalExceptionHandler`.

`BootstrapWriteRepository` is a startup-only write contract in `domain.repository.write` for the `system_bootstrap` marker row (`completed` and `complete`). Only `application.startup.BootstrapAdministratorHandler` injects it; `BootstrapWriteRepositoryAdapter` joins that handler's `AuditedOperations` transaction, keeping startup marker persistence separate from `AccountWriteRepository`.

The layout follows [backend architecture](../architecture.md). JPA mappings sit in `infrastructure.persistence.entity` while domain models stay framework-free, superseding the earlier allowance for JPA-backed domain entities. Handlers are injected directly and share the primary datasource. See the process table below for the current account routes.

Cookie delivery uses `api.port.AuthCookieDelivery`. Its infrastructure adapter signs access JWTs and builds credential cookie headers. `AuthController` writes those headers for login, refresh, and logout. Cookie names, servlet requests, and proxy-header policy stay in the HTTP layer.

## Following a request through the layers

For registration, `api.AuthController.register` accepts `api.request.RegisterRequest`, checks rate limits through `api.port.RegistrationThrottle`, and calls `application.account.ManageAccountHandler.register`. The handler validates `PasswordPolicy` and `AccountRules`, opens a transaction via `TransactionTemplate`, hashes the password via `PasswordHashing`, and writes the account and `STUDENT` role through `domain.repository.write.AccountWriteRepository`.

Spring injects `infrastructure.persistence.adapter.AccountWriteRepositoryAdapter` for `AccountWriteRepository`. It delegates entity inserts to `UserAccountJpaRepository` and `AccountRoleJpaRepository` in `infrastructure.persistence.jpa`, translating `ux_user_account_login_email` violations into `DuplicateAccountEmailException`, which the handler maps to `EMAIL_ALREADY_USED`. `platform.web.GlobalExceptionHandler` turns that into HTTP 409.

For sign-in and activity-extending checks, `ManageSessionHandler` uses the account and session read and write repositories. `ReadSessionHandler` uses the account and session read repositories for background checks.

## `modules.student`

| Package | Contents |
| --- | --- |
| `domain` | `ProfileInput`, `ProfileFieldRules` (required fields, lengths, enumerations, "only the phone after approval"), `ProfileStatus`, `EnrollmentStatus`, `Gender`, `AccentFolding`. |
| `application` | Command/query handlers per resource for profiles, review, correction, directory, and home workflows. |
| `application.port.read` / `domain.repository.write` | Per-resource persistence contracts sharing the primary datasource. |
| `infrastructure.persistence` | JPA entities, Spring Data JPA interfaces, and repository adapters (`FOR UPDATE`, `version` as the review token). |
| `api` | Student HTTP controllers and request/response DTOs. Error mapping uses `platform.web.GlobalExceptionHandler`. |

## Processes and use cases

| Process or rule | Handler method | Endpoint or entry point |
| --- | --- | --- |
| Student self-registration (BQ-26) | `ManageAccountHandler#register` | `POST /api/auth/register` |
| Password sign-in, lockout (BQ-25, BQ-27d) | `ManageSessionHandler#signIn` | `POST /api/auth/login` |
| PR-AUTH-02, logout of the current session | `ManageSessionHandler#logout` | `POST /api/auth/logout` |
| Refresh rotation (SD-03) | `ManageSessionHandler#refresh` | `POST /api/auth/refresh` |
| Activity-extending session check (SD-04) | `ManageSessionHandler#authenticate` | ordinary authenticated requests |
| Read-only session check (SD-04, BR-AUTH-17) | `ReadSessionHandler#authenticate` | background, refresh, login, register requests |
| Own account | `ReadAccountHandler#describe` | `GET /api/me` |
| Password change (BQ-27b) | `ManageAccountHandler#changePassword` | `POST /api/me/password` |
| Administrator reset (BQ-27c) | `ManageAccountHandler#resetPassword` | `POST /api/accounts/{accountId}/password-reset` |
| PR-AUTH-04 / PR-AUTH-05 archive/reactivate | `ManageAccountHandler#deactivate`, `#reactivate` | `POST /api/accounts/{accountId}/deactivate`, `/reactivate` |
| Email correction (S1-F03) | `ManageAccountHandler#correctEmail` | `AccountAdministration#correctEmail` |
| PR-AUTH-07, initial administrator (BQ-33) | `BootstrapAdministratorHandler#run` | `BootstrapRunner` at start-up |
| Demo staff seed (BQ-10) | `SeedStaffAccountsHandler#seed` | `StaffSeedRunner` under `local`, `shared-dev` |
| Profile submission and review (BQ-29) | `ManageStudentProfileHandler`, `ReadStudentProfileHandler` | `/api/me/student-profile`, `/api/student-profiles` |

The HTTP contract is [`contracts/identity-api.yaml`](../../../specs/002-identity-session/contracts/identity-api.yaml); `ContractConformanceIT` compares the generated OpenAPI with it.

## Related and future workflows

The [approved Sprint 2 account BSP](../ba/Business%20Process%20Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md) now governs administration and recovery scope. It moves profile approval to Accommodation Staff, requires audited reasons for account actions, emails initial/reset temporary passwords with one-hour expiry, verifies inbox access before replacements, and adds self-service Forgot password. Each recovery policy has an independent 30-second cooldown and five accepted requests per account per rolling 24 hours through S2-PLAT-RL. Reset-link lifecycle, session/link invalidation and delivery-failure counting follow that BSP. See the [reconciliation report](../reviews/sprint2/00-source-reconciliation.md) for pending contracts and technical refinement. The implemented routes above do not prove these additions have shipped.

- Google sign-in and account linking (Sprint 2, BQ-28, BQ-30).
- `identity` exposes `AccountController` for `/api/accounts/{accountId}/password-reset`, `/deactivate`, and `/reactivate`. `student` calls `AccountAdministration#correctEmail` during profile correction inside its own transaction.
- Administrator staff provisioning and role assignment remain future work. Startup bootstrap and development seeds remain implemented.
- Password reset by email (Sprint 2).

## Configuration

`DMS_JWT_SIGNING_KEY` is required by the web application; `DMS_JWT_PREVIOUS_SIGNING_KEY` is optional during a key rotation. Bootstrap reads `DMS_BOOTSTRAP_ADMIN_EMAIL`, `_PASSWORD`, and `_FULL_NAME`; seeding reads `DMS_SEED_*`; registration reads `DMS_REGISTRATION_RATE_LIMIT`, `DMS_REGISTRATION_RATE_WINDOW`, and `DMS_TRUSTED_PROXIES`. [`.env.example`](../../.env.example) lists them with no values.
