# Identity and student modules

This page describes the code. It is repository guidance derived from the specification, not a BA source. The rules come from the [corrected Auth specification](../ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md), the [confirmed repository decisions](../ba/README.md) and feature S1-F02 ([`specs/002-identity-session`](../../../specs/002-identity-session/spec.md)): password sign-in, DMS sessions, student self-registration and profile approval, and the minimum administrator provisioning. Google sign-in is Sprint 2.

Two modules hold the work. The `student` module sees `identity` only through `identity.api` (research B6), and ArchUnit tests enforce that.

## `modules.identity`

| Package | Contents |
| --- | --- |
| `api` | What other modules may use: `CurrentAccount`, `IdentityQueries` (who is signed in), `Permissions` with `Operation` (operation checks), `AccountDirectory` (emails of accounts), `AccountLifecycle` (deactivation with the last-administrator guard), and `StudentAccessGate`, which the student module implements. |
| `domain` | Framework-free rules: `PasswordPolicy` (BQ-27a), `LockoutPolicy` (five failures, 15 minutes), `LoginEmail`, `AccountRules` (classification and role invariants), `OperationPermissions` (the role-to-operation map), `SessionRules` (30-minute idle timeout), `Classification`, `RoleCode`. |
| `application` | One class per use case (below), plus `IdentityAuditEvents`, the audit writer that drops secret-named values. |
| `infrastructure.persistence` | JPA entities and repositories, and `IdentityStatements`: the single-statement conditional updates for lockout, session touch and revocation, and refresh rotation. |
| `infrastructure.security` | `DmsJwtCodec` (HS256 access tokens), `AuthCookies`, `PasswordHasher` (Argon2id), `RefreshTokens`, `RegistrationRateLimiter`, and the filters `SessionAuthenticationFilter`, `ForcedPasswordChangeFilter`, `PreApprovalAllowlistFilter`. `IdentitySecurityConfig` adds them to the platform's one security chain. |
| `infrastructure.web` | `AuthController`, `MeController`, `AdminAccountController`, request and response DTOs, and `IdentityErrorCode` (the SD-06 codes). |
| `infrastructure.config` | Start-up runners: `BootstrapRunner` and, in `local` and `shared-dev` only, `StaffSeedRunner`. |

## `modules.student`

| Package | Contents |
| --- | --- |
| `domain` | `ProfileInput`, `ProfileFieldRules` (required fields, lengths, enumerations, "only the phone after approval"), `ProfileStatus`, `EnrollmentStatus`, `Gender`, `FullNameSearch`. |
| `application` | `SubmitProfile`, `OwnProfile`, `ReviewProfile`, `ListPendingProfiles`, and `StudentAccessGateImpl`, which tells identity's pre-approval gate the profile state. |
| `infrastructure.persistence` | `StudentStatements` (plain SQL, `FOR UPDATE`, `version` as the review token). |
| `infrastructure.web` | `StudentProfileController`, `ProfileReviewController` and their DTOs. |

## Processes and use cases

| Process or rule | Use case | Operation |
| --- | --- | --- |
| Student self-registration (BQ-26) | `RegisterStudent` | `POST /api/auth/register` |
| Password sign-in, lockout (BQ-25, BQ-27d) | `SignIn` | `POST /api/auth/login` |
| PR-AUTH-02, logout of the current session | `Logout` | `POST /api/auth/logout` |
| Refresh rotation (SD-03) | `RefreshCredential` | `POST /api/auth/refresh` |
| Session check on every request (SD-04) | `SessionGuard` | every authenticated request |
| Own account | `DescribeAccount` | `GET /api/me` |
| Password change (BQ-27b) | `ChangePassword` | `POST /api/me/password` |
| Administrator reset (BQ-27c) | `ResetPassword` | `POST /api/admin/accounts/{accountId}/password-reset` |
| PR-AUTH-07, initial administrator (BQ-33) | `BootstrapAdministrator` | start-up variables only |
| Demo staff seed (BQ-10) | `SeedStaffAccounts` | `local` and `shared-dev` start-up only |
| PR-AUTH-04 guard, last administrator | `AdministratorGuard` | `AccountLifecycle#deactivate`, for S1-F03 |
| Profile submission and review (BQ-29) | `SubmitProfile`, `ReviewProfile`, `ListPendingProfiles`, `OwnProfile` | `/api/me/student-profile`, `/api/student-profiles` |

The HTTP contract is [`contracts/identity-api.yaml`](../../../specs/002-identity-session/contracts/identity-api.yaml); `ContractConformanceIT` compares the generated OpenAPI with it.

## Not in this feature

- Google sign-in and account linking (Sprint 2, BQ-28, BQ-30).
- Staff provisioning, role assignment, deactivation and reactivation endpoints, email correction and Student import (S1-F03). S1-F03 calls `AccountLifecycle` to deactivate.
- Password reset by email (Sprint 2).

## Configuration

`DMS_JWT_SIGNING_KEY` is required by the web application; `DMS_JWT_PREVIOUS_SIGNING_KEY` is optional during a key rotation. The bootstrap reads `DMS_BOOTSTRAP_ADMIN_EMAIL`, `_PASSWORD` and `_FULL_NAME`; the seed reads `DMS_SEED_*`; registration reads `DMS_REGISTRATION_RATE_LIMIT`, `DMS_REGISTRATION_RATE_WINDOW` and `DMS_TRUSTED_PROXIES`. [`.env.example`](../../.env.example) lists them, with no values.
