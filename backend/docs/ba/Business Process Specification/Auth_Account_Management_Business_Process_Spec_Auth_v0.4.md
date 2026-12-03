# Business Process Specification: Authentication and Authorization

> Source precedence, 2026-12-02: Later approved Sprint 2 decisions assign profile approval to Accommodation Staff and add administration reasons, emailed one-hour temporary passwords, inbox-confirmed replacements and self-service Forgot password. See the [Sprint 2 index](Sprint_2_Business_Process_Specifications.md) and [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md). The original rule wording below is preserved; conflicting actor/recovery statements yield to those later decisions. This notice does not claim implementation delivery.

**Project:** Dormitory Management for HUST

**Group:** 6

**Version:** 0.4

**Status:** Authorized for official use by the BA (delegation recorded in `backend/docs/reviews/sprint1/01-ba-decisions.md` §2.8)

**Date:** 21/11/2026

**Supersedes:** version 0.3 (`Auth_Account_Management_Business_Process_Spec_Auth_v0.3.md`), which is kept unchanged as history.

**Prepared by:** the backend team, under the BA's written delegation, from the decisions recorded in `backend/docs/reviews/sprint1/01-ba-decisions.md` rounds 5–9 (BQ-18–BQ-35, SD-03–SD-06) and `05-approval-record.md`.

## 0 What changed from version 0.3

| Area | Version 0.3 | Version 0.4 | Decision |
| --- | --- | --- | --- |
| Sign-in | University SSO only; no local password | Email and password; a personal Google account may be linked later and then used to sign in | BQ-20, BQ-25 (owner), BQ-28, BQ-30 |
| Student accounts | Created by a System Administrator, manually or by CSV/XLSX import | Created only by self-registration | BQ-26, BQ-29e, BQ-34 |
| Identity verification | Verified SSO identity at provisioning | A Housing Manager approves the student profile before the student gets further access | BQ-20, BQ-29 |
| Bulk import | PR-AUTH-08 Method B, history, 90-day error retention | Removed | BQ-34 |
| Passwords | Not applicable | Policy, change, administrator reset, lockout | BQ-27 |
| Initial administrator | Verified SSO identity | Operator-supplied email, full name and initial password, changed at first sign-in | BQ-33 |

Rule identifiers are stable:

- A rule whose meaning is unchanged keeps its ID. Where only the wording referred to university SSO, it is reworded and listed in §14.2.
- A rule that no longer applies is retired (§14.1); its ID is never reused.
- New rules start at BR-AUTH-175.

**Terminology used in retained rules.** "Linked Google identity" means a personal Google account (issuer and subject) linked to a DMS account under PR-AUTH-12. University SSO is no longer used.

## 1 Overview

### 1.1 Purpose

This document defines the business processes and rules for user authentication, authorization, account registration, student profile approval, session management, password management, account status management and role administration in the Dormitory Management System (DMS). It is the common reference for business analysis, software architecture, implementation and testing.

### 1.2 Scope

**In scope:**

- Sign-in with email and password.
- Linking a personal Google account and signing in with it (planned for Sprint 2).
- Student self-registration.
- Student profile submission and approval by a Housing Manager.
- Sign-out and application session management.
- Password change and administrator password reset.
- Initial System Administrator provisioning.
- Staff account provisioning by a System Administrator (planned for Sprint 2), and controlled staff seeding in non-production environments.
- Account deactivation and reactivation.
- Role assignment and revocation (planned for Sprint 2).
- Role and account-classification restrictions.
- Auditing of account, credential and profile operations.

**Out of scope:**

- University SSO.
- Creating a DMS account automatically from a Google sign-in.
- Bulk import of student accounts.
- Self-service password reset by email in the current release (planned).
- Verification of email ownership at registration in the current release (planned).
- Permanent account deletion through normal DMS operations.
- Student-to-Staff or Staff-to-Student classification changes.
- Normal user-facing changes to a linked Google identity or to an approved Student ID.
- University student information system integration.

### 1.3 Actors

| Actor | Description |
| --- | --- |
| Prospective student | A person who registers a Student account |
| Student | A user with a Student account |
| Staff | A user with a Staff account and one or more staff roles |
| Housing Manager | Staff who, among other duties, approves or rejects student profiles |
| System Administrator | Staff authorized to manage DMS accounts, roles and passwords |
| Technical Operator | Authorized person responsible for initial system setup and exceptional technical recovery |
| Google | External identity provider for linked personal Google accounts (planned) |

### 1.4 Account classifications

Each DMS account belongs to exactly one classification.

**Student**

- Created only by self-registration.
- Holds the Student role only.
- Has a student profile that must be approved before the student can use student services.
- Cannot be assigned staff roles.

**Staff**

- Created only by a System Administrator, by the initial provisioning procedure, or, in non-production environments only, by a controlled seed.
- Holds one or more authorized staff roles, and may hold several at once.
- Cannot hold the Student role.
- Is not subject to profile approval.

**Supported staff roles:**

1. Housing Manager
2. Accommodation Staff
3. Finance Staff
4. Maintenance Staff
5. System Administrator

Account classification is immutable through normal DMS operations.

### 1.5 Account and profile states

**Account status**

| Status | Meaning |
| --- | --- |
| Active | The account may sign in, subject to valid roles, its credential state and, for students, its profile state |
| Inactive | The account cannot sign in. All its sessions are invalidated. Deactivation does not remove the account, its roles or its records. |

**Student profile state**

| State | Meaning |
| --- | --- |
| Not submitted | The student has registered but not submitted a profile |
| Pending | Submitted and awaiting a Housing Manager's decision |
| Approved | Accepted; the student has full Student access |
| Rejected | Refused with a reason; the student may correct and resubmit |

### 1.6 General definitions

- **DMS account:** an account maintained by DMS, holding:
  - the login email;
  - the password credential;
  - the classification;
  - the status;
  - the assigned roles;
  - an optional linked Google identity.
- **Password credential:** the one-way hashed password, plus its lockout and temporary-password state.
- **Temporary password:** a system-generated password, set by an administrator reset or at initial provisioning, that must be changed at the next sign-in.
- **DMS session:** an authenticated application session maintained by DMS.
- **Linked Google identity:** a personal Google account (issuer and subject) linked by the account owner from a signed-in session.
- **Student profile:** the student's Student ID, full name and optional contact and academic details, with its approval state.
- **Role:** a named set of permissions assigned to a DMS account.

### 1.7 General assumptions

1. Students and staff have an email address they control. Ownership is not verified in the current release (BR-AUTH-206).
2. DMS stores passwords only in a one-way hashed form.
3. Every user needs a DMS account to use DMS.
4. Normal account deletion and account-classification changes are not supported.
5. The initial System Administrator is provisioned through a controlled deployment procedure.
6. Housing Managers can judge whether a submitted student profile is genuine.

## 2 PR-AUTH-01: User sign-in

### 2.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-01 |
| Process name | User sign-in |
| Purpose | Allow users with a DMS account to sign in and use the functions they are authorized for |
| Primary actor | Student / Staff |
| Trigger | The user selects Sign in |

### 2.2 Preconditions

- DMS is accessible.
- The user has a DMS account.

### 2.3 Main flow

1. The user opens DMS and selects Sign in.
2. The user enters their email and password. From Sprint 2, they may instead choose Sign in with Google, if a Google identity is linked.
3. DMS checks that password sign-in is not locked for the account.
4. DMS verifies the credentials.
5. DMS verifies that the account is Active and holds at least one valid role.
6. DMS establishes a new session.
7. If the password is temporary, DMS sends the user to change it.
8. If the user is a Student whose profile is not approved, DMS sends the user to the profile page.
9. Otherwise, DMS shows the user's home view for their roles.

### 2.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Unknown email, wrong password, or password sign-in locked | Deny sign-in with one generic message that does not reveal which condition applies |
| Fifth consecutive failure | Lock password sign-in for the account for 15 minutes |
| Account Inactive, or without a valid role (correct password) | Deny sign-in |
| Google sign-in with an identity that is not linked | Deny access; create nothing |
| Google unavailable | Deny Google sign-in only; password sign-in and existing sessions are unaffected |
| DMS cannot establish a session | Report the failure without granting access |

### 2.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-175 | Users establish a new DMS session by signing in with their registered email and password, or with a linked personal Google account once that method is available. |
| BR-AUTH-176 | Email and password is the primary sign-in method. A linked personal Google account is the only alternative method. |
| BR-AUTH-02 | Successful Google authentication does not by itself grant DMS access. |
| BR-AUTH-03 | Only Active local accounts with valid assigned roles may access DMS. |
| BR-AUTH-04 | Access to protected DMS functions must comply with assigned roles and applicable business restrictions. |
| BR-AUTH-06 | Invalid or expired authentication results must be rejected. |
| BR-AUTH-87 | Every user must have an existing local DMS account before accessing DMS. |
| BR-AUTH-88 | Successful Google authentication must not automatically create a local account. |
| BR-AUTH-89 | Users without a DMS account must be denied access. |
| BR-AUTH-189 | Five consecutive failed password sign-ins lock password sign-in for that account for 15 minutes. |
| BR-AUTH-190 | The response to a failed sign-in is the same whether the email is unknown, the password is wrong, or the account is locked. |
| BR-AUTH-193 | An account with a temporary password may only change its password or sign out until it changes the password. |
| BR-AUTH-195 | Until a Student's profile is approved, the student may only view, edit and submit their own profile, change their password and sign out. |

### 2.6 Postconditions

**Successful sign-in**

- A DMS session exists for an Active account with a valid role.
- The session's permissions come from the account's DMS roles and, for students, the profile state.

**Failed sign-in**

- No session is established.
- No account is created or reactivated.

## 3 PR-AUTH-02: Sign-out and session management

### 3.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-02 |
| Process name | User sign-out |
| Purpose | Allow users to end their current DMS session |
| Primary actor | Student / Staff |
| Trigger | The user selects Sign out |

### 3.2 Main flow

1. The user selects Sign out.
2. DMS identifies and invalidates the current session.
3. DMS refuses further access through that session.
4. DMS shows the sign-in page.
5. Any linked Google session is unaffected.

### 3.3 Alternative flows

| Condition | System behavior |
| --- | --- |
| Session already expired | Treat the user as signed out |
| Session already invalidated | Do not restore it |
| Invalidation fails | Do not report a successful sign-out |

### 3.4 Session management policy

**Inactivity expiration**

- Each session expires after 30 consecutive minutes without meaningful user activity.
- Meaningful authenticated activity resets the timer.
- Automatic background requests do not extend the session.
- No absolute maximum session lifetime applies.

**Concurrent sessions**

- One account may have several sessions, each with its own timer.
- Signing out ends only the current session.

**Forced invalidation.** All of an account's sessions are invalidated when:

- the account is deactivated;
- its roles actually change;
- an administrator resets its password.

A password change by the user invalidates all of the user's other sessions.

### 3.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-12 | Logout must terminate the current DMS session. |
| BR-AUTH-13 | DMS logout must not explicitly terminate a linked Google session. |
| BR-AUTH-14 | Terminated DMS sessions must not provide access to protected functions. |
| BR-AUTH-15 | Logout must not modify or delete the user's account, roles, or business records. |
| BR-AUTH-16 | DMS sessions expire after 30 consecutive minutes of inactivity. |
| BR-AUTH-17 | Meaningful authenticated activity resets the session inactivity timer. |
| BR-AUTH-18 | Expired sessions must not be accepted for protected operations. |
| BR-AUTH-19 | Users must establish a new DMS session after expiration. |
| BR-AUTH-20 | DMS session expiration must not explicitly terminate a linked Google session. |
| BR-AUTH-21 | A DMS account may have multiple concurrent sessions. |
| BR-AUTH-22 | Each session must maintain an independent inactivity timeout. |
| BR-AUTH-23 | User-initiated logout terminates only the current session. |
| BR-AUTH-24 | Expiration of one session must not invalidate other valid sessions. |
| BR-AUTH-75 | Existing DMS sessions follow DMS expiration and invalidation policies rather than any synchronization with the status of a linked Google account. |

## 4 PR-AUTH-03: Staff account provisioning (planned for Sprint 2)

### 4.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-03 |
| Process name | Create Staff Account |
| Purpose | Register staff members for DMS access |
| Primary actor | System Administrator |

### 4.2 Required information

| Field | Requirement |
| --- | --- |
| Email | Required; unique across all DMS accounts, ignoring letter case |
| Full name | Required; the person's full name, not a nickname |
| Staff role(s) | At least one authorized staff role |
| Initial password | A system-generated temporary password, shown once to the administrator |
| Initial status | Active |

### 4.3 Main flow

1. The System Administrator enters the email and full name and selects one or more staff roles.
2. DMS validates the information, the email uniqueness and the roles.
3. DMS creates the Staff account with Active status and a temporary password.
4. DMS shows the temporary password once and records the creation in the audit log.

### 4.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Required information missing | Reject |
| Email already used, including by an Inactive account | Reject |
| No staff role, or the Student role selected | Reject |
| Unauthorized actor | Deny |

### 4.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-41 | Only authorized System Administrators may create staff accounts. |
| BR-AUTH-43 | At least one authorized staff role must be assigned at creation. |
| BR-AUTH-45 | Newly created staff accounts must initially be Active. |
| BR-AUTH-47 | Staff account creation must be audited. |
| BR-AUTH-202 | Staff accounts are created only by a System Administrator, by the initial provisioning procedure (PR-AUTH-07), or, in non-production environments only, by a controlled seed. |
| BR-AUTH-204 | Staff accounts record the person's full name; nicknames are not used as display names. |
| BR-AUTH-143 | Email addresses must be unique across all DMS accounts. |
| BR-AUTH-144 | Account creation must be rejected if the email already belongs to another account, including an Inactive account. |
| BR-AUTH-146 | Email comparisons must be case-insensitive. |

## 5 PR-AUTH-04: Account deactivation

Unchanged from version 0.3, except BR-AUTH-29.

**Main flow:**

1. A System Administrator selects an Active account and chooses Deactivate.
2. DMS verifies authorization.
3. DMS checks last-administrator protection.
4. DMS sets the account Inactive.
5. DMS invalidates all its sessions.
6. DMS audits the deactivation.

| Condition | System behavior |
| --- | --- |
| Account does not exist | Reject |
| Already Inactive | Inform the administrator; no change |
| Last Active System Administrator | Reject |
| Concurrent changes would violate last-administrator protection | Reject the conflicting operation |
| Unauthorized actor | Deny |

| ID | Business rule |
| --- | --- |
| BR-AUTH-25 | Only authorized System Administrators may deactivate DMS accounts. |
| BR-AUTH-26 | Account deactivation must invalidate all associated DMS sessions. |
| BR-AUTH-27 | Inactive accounts must not establish new DMS sessions. |
| BR-AUTH-28 | Deactivation must preserve account identity, assigned roles, and historical business records. |
| BR-AUTH-29 | DMS deactivation must not affect any linked Google account. |
| BR-AUTH-63 | DMS must maintain at least one Active account holding the System Administrator role. |
| BR-AUTH-64 | Deactivation must be rejected if it would remove the last Active System Administrator. |
| BR-AUTH-67 | Last-administrator protection must remain effective during concurrent administrative operations. |

## 6 PR-AUTH-05: Account reactivation

Unchanged from version 0.3, except the wording of BR-AUTH-37 and BR-AUTH-38.

| ID | Business rule |
| --- | --- |
| BR-AUTH-36 | Only authorized System Administrators may reactivate accounts. |
| BR-AUTH-37 | Reactivation restores local eligibility but does not bypass authentication or role requirements. |
| BR-AUTH-38 | Reactivation must preserve account classification, any linked Google identity, roles, and historical records. |
| BR-AUTH-39 | Reactivation must not automatically establish a DMS session. |
| BR-AUTH-40 | Reactivation must be audited. |

## 7 PR-AUTH-06: Role assignment and revocation (planned for Sprint 2)

Unchanged from version 0.3, except the wording of BR-AUTH-34. Every actual role change invalidates all sessions of the affected account; an unchanged request invalidates nothing.

| ID | Business rule |
| --- | --- |
| BR-AUTH-30 | Only authorized System Administrators may modify assigned roles. |
| BR-AUTH-31 | Every actual role change must invalidate all active sessions belonging to the affected account. |
| BR-AUTH-32 | After a role change, the user must establish a new DMS session. |
| BR-AUTH-33 | New sessions must use the updated permissions. |
| BR-AUTH-34 | Role changes must not affect any linked Google session. |
| BR-AUTH-35 | Role changes must be audited, including actor, timestamp, previous roles, and new roles. |
| BR-AUTH-48 | An account may hold multiple roles subject to its classification. |
| BR-AUTH-49 | Effective permissions are the union of assigned role permissions, subject to applicable restrictions. |
| BR-AUTH-51 | Duplicate role assignments are prohibited. |
| BR-AUTH-53 | Student and staff roles must not coexist on the same account. |
| BR-AUTH-54 | Staff accounts may hold multiple staff roles. |
| BR-AUTH-55 | Invalid Student/staff role combinations must be rejected. |
| BR-AUTH-56 | Every Active account must have at least one assigned role. |
| BR-AUTH-58 | Every account must be classified as Student or Staff at creation. |
| BR-AUTH-59 | Account classification must remain unchanged through normal DMS operations. |
| BR-AUTH-60 | Administrators must not assign roles conflicting with account classification. |
| BR-AUTH-61 | Student accounts may hold only the Student role; Staff accounts may hold one or more staff roles. |
| BR-AUTH-62 | Exceptional classification conflicts must be handled outside normal DMS workflows without compromising identity uniqueness or historical records. |
| BR-AUTH-65 | Removing the last Active System Administrator's administrator role is prohibited. |
| BR-AUTH-66 | System Administrators may modify their own roles if all business constraints remain satisfied. |

## 8 PR-AUTH-07: Initial System Administrator provisioning

### 8.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-07 |
| Process name | Provision Initial System Administrator |
| Primary actor | Technical Operator |
| Trigger | Initial deployment of DMS |

### 8.2 Main flow

1. The Technical Operator supplies, through the controlled deployment configuration, the initial administrator's email, full name and initial password.
2. DMS verifies that initial provisioning has not already completed.
3. DMS validates the password against the password policy.
4. DMS creates an Active Staff account with the System Administrator role, marks its password as temporary, and records the operation.
5. DMS marks initial provisioning as completed.
6. The administrator signs in and must change the password first.

### 8.3 Alternative flows

| Condition | System behavior |
| --- | --- |
| Initialization already completed | Reject the repeat and audit the attempt |
| Email already used by an account | Reject; add no role to the existing account |
| Password missing or breaking the policy, or full name missing | Create no administrator |
| Initialization fails | Do not report success; keep a consistent, recoverable state |

### 8.4 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-83 | The first System Administrator must be provisioned through an authorized deployment procedure. |
| BR-AUTH-203 | The initial System Administrator account is created from an operator-supplied email, full name and initial password. It is Staff, Active and holds the System Administrator role, and its password must be changed at first sign-in. |
| BR-AUTH-85 | Initial administrator provisioning must not remain available as an unrestricted normal user operation. |
| BR-AUTH-86 | Initial administrator provisioning and attempted repeat initialization must be recorded for audit and operational review. |

## 9 PR-AUTH-09: Student self-registration

PR-AUTH-08 (administrator provisioning and bulk import of students) is retired. See §14.1.

### 9.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-09 |
| Process name | Student self-registration |
| Primary actor | Prospective student |
| Trigger | The person selects Register |

### 9.2 Main flow

1. The person enters an email address and a password.
2. DMS validates the email format, the password policy and email uniqueness.
3. DMS creates an Active Student account with the Student role and records the registration.
4. DMS tells the person to sign in. No session is opened.

### 9.3 Alternative flows

| Condition | System behavior |
| --- | --- |
| Email already used by any account, ignoring letter case and including Inactive accounts | Reject, stating that the email is already in use |
| Email malformed or missing | Reject |
| Password breaking the policy | Reject |
| Request attempting to set a classification, role, status or profile state | Reject |
| Too many registrations from one source address within the time window | Refuse until the window passes |

### 9.4 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-181 | Student accounts are created only by self-registration with an email address and a password. |
| BR-AUTH-182 | Any email address may be used to register; no domain restriction applies. |
| BR-AUTH-183 | A self-registered account is classified Student, holds only the Student role, and is Active. |
| BR-AUTH-93 | Newly created Student accounts must be Active and assigned the Student role. |
| BR-AUTH-184 | Registration does not establish a DMS session. |
| BR-AUTH-185 | Registration attempts from one source address are limited within a time window. |
| BR-AUTH-186 | Registration with an email already used by any account is rejected, and the person is told that the email is already in use. |
| BR-AUTH-141 | Accounts must not be created when mandatory information is missing or invalid. |
| BR-AUTH-143 | Email addresses must be unique across all DMS accounts. |
| BR-AUTH-144 | Account creation must be rejected if the email already belongs to another account, including an Inactive account. |
| BR-AUTH-145 | Email uniqueness must be enforced on every account-creation path: registration, initial provisioning, seeding and administrator creation. |
| BR-AUTH-146 | Email comparisons must be case-insensitive. |
| BR-AUTH-96 | Student account creation must be audited. |
| BR-AUTH-206 | Email ownership is not verified at registration in the current release. An email registered by someone else is recovered by the documented administrative procedure: profile rejection, email correction and deactivation by a System Administrator, then registration by the owner. Email verification is planned. |

## 10 PR-AUTH-10: Student profile submission and approval

### 10.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-10 |
| Process name | Student profile submission and approval |
| Purpose | Verify a student's identity before the student uses DMS services |
| Primary actors | Student; Housing Manager |
| Trigger | A registered student signs in for the first time, or edits a rejected profile |

### 10.2 Main flow

1. After signing in, a student without an approved profile is shown the profile form.
2. The student enters the Student ID and full name (required) and, optionally, phone number, faculty, academic program, enrollment status and gender, then submits.
3. DMS validates the fields and the Student-ID uniqueness, sets the profile to Pending and records the submission.
4. A Housing Manager reviews the pending profiles, oldest first.
5. The Housing Manager approves the profile, or rejects it with a reason.
6. On approval, the student's full Student access applies from the student's next action.
7. On rejection, the student sees the reason, may correct the profile and submit again.

### 10.3 Alternative flows

| Condition | System behavior |
| --- | --- |
| Student ID held by another Pending or Approved profile | Reject the submission |
| Required field missing, too long, or a value outside the allowed list | Reject and identify each invalid field |
| Rejection without a reason | Refuse the rejection |
| The profile changed after the reviewer opened it | Refuse the stale approval; the profile stays Pending |
| Reviewer is not a Housing Manager | Deny |

### 10.4 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-195 | Until a Student's profile is approved, the student may only view, edit and submit their own profile, change their password and sign out. |
| BR-AUTH-196 | A student profile requires Student ID and full name; phone number, faculty, academic program, enrollment status and gender are optional. |
| BR-AUTH-142 | Student IDs must be unique across Student accounts. A Student ID is held by Pending and Approved profiles only. |
| BR-AUTH-197 | Only Housing Managers may approve or reject student profiles. |
| BR-AUTH-198 | A rejection requires a reason; the student may correct and resubmit without limit. |
| BR-AUTH-199 | Profile approval replaces any separate identity check at check-in. |
| BR-AUTH-200 | An approval applies only to the profile version the reviewer saw. |
| BR-AUTH-201 | Staff accounts are not subject to profile approval. |
| BR-AUTH-158 | A Student ID must remain unchanged after the profile is approved. |
| BR-AUTH-159 | Neither students nor System Administrators may modify an approved Student ID through normal DMS operations. |
| BR-AUTH-160 | Incorrect Student IDs require exceptional administrative handling outside normal DMS workflows. |
| BR-AUTH-161 | Exceptional corrections must preserve account identity and historical records. |

### 10.5 Student information access after approval

| Information | Student | System Administrator |
| --- | --- | --- |
| Linked Google identity | View only | View only |
| Student ID | View only | View only |
| Full name | View only | May correct |
| Email | View only | May correct |
| Phone number | May update own | View only |
| Faculty | View only | May update |
| Academic program | View only | May update |
| Enrollment status | View only | May update |

Additional viewing permissions:

- Housing Managers and Accommodation Staff may view student profiles for authorized accommodation operations; Housing Managers also for profile approval.
- System Administrators may view profiles for account administration.
- Finance and Maintenance roles do not receive unrestricted access to complete student profiles.

BR-AUTH-147 to BR-AUTH-149, BR-AUTH-151 to BR-AUTH-153 and BR-AUTH-162 to BR-AUTH-174 were referenced in version 0.3 without text. Their texts are still pending from the BA. Until they arrive, the table above applies (`05-approval-record.md` item 12).

## 11 PR-AUTH-11: Password management

### 11.1 Main flows

**Change by the user**

1. A signed-in user enters the current password and a new password.
2. DMS verifies the current password and the policy.
3. DMS stores the new password and ends the temporary-password state.
4. DMS invalidates all the user's other sessions.
5. DMS records the change.

**Reset by an administrator**

1. A System Administrator chooses Reset password for another account.
2. DMS generates a temporary password and shows it once.
3. DMS invalidates all sessions of that account.
4. DMS records the reset without the password.

### 11.2 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-187 | Passwords must be 8 to 64 characters long. No character-composition rule applies. Commonly used passwords are rejected. |
| BR-AUTH-188 | Passwords are stored only in a salted, one-way, adaptive hashed form and are never displayed, logged or returned. |
| BR-AUTH-191 | A user may change their password by providing the current password. All the user's other sessions are invalidated; the current session remains. |
| BR-AUTH-192 | A System Administrator may reset another account's password to a system-generated temporary password, displayed once. All sessions of that account are invalidated. Administrators cannot reset their own password this way. |
| BR-AUTH-193 | An account with a temporary password may only change its password or sign out until it changes the password. |
| BR-AUTH-194 | Self-service password reset by email is not provided in the current release; it is planned. |

## 12 PR-AUTH-12: Linking a personal Google account (planned for Sprint 2)

### 12.1 Main flow

1. A signed-in user chooses Link Google account on their profile page.
2. The user authenticates with Google.
3. DMS validates the authentication result (issuer, audience, signature, expiry and request integrity).
4. DMS links the Google identity to the account, whatever the Google email is, and records the link.
5. From then on, the user may sign in with Google.

### 12.2 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-177 | A Google identity may be linked only by the signed-in owner of the account, from the account's own profile. DMS never links a Google identity by matching email. |
| BR-AUTH-178 | Each account may have at most one linked Google identity. Each Google identity (issuer and subject) may be linked to at most one account, including Inactive accounts. |
| BR-AUTH-179 | Users cannot remove a linked Google identity. |
| BR-AUTH-180 | A Google outage prevents only Google sign-in; password sign-in and existing DMS sessions are unaffected. |
| BR-AUTH-72 | Linked Google identity uniqueness must be preserved for Inactive accounts. |
| BR-AUTH-154 | A linked Google identity must remain unchanged through normal DMS operations. |
| BR-AUTH-155 | Neither users nor System Administrators may modify a linked Google identity through normal DMS operations. |
| BR-AUTH-156 | Unusable or replaced Google identities require exceptional administrative handling outside normal DMS workflows. |
| BR-AUTH-157 | Exceptional identity recovery must preserve account uniqueness and historical business records. |
| BR-AUTH-74 | DMS does not automatically deactivate accounts when a linked Google account is disabled. |
| BR-AUTH-76 | Failed Google authentication must not establish a new DMS session. |
| BR-AUTH-77 | Periodic synchronization with the status of linked Google accounts is not required. |
| BR-AUTH-81 | A Google outage must not automatically invalidate existing DMS sessions. |
| BR-AUTH-82 | Existing sessions remain subject to DMS logout, expiration, deactivation, and role-change policies during a Google outage. |

## 13 Cross-process rules

### 13.1 Account retention

Unchanged from version 0.3.

| ID | Business rule |
| --- | --- |
| BR-AUTH-68 | DMS must not provide permanent account deletion through normal system functions. |
| BR-AUTH-69 | Deactivation is the standard method of revoking local DMS access. |
| BR-AUTH-70 | Deactivated accounts retain their identity associations, roles, relevant profile information, and historical records. |
| BR-AUTH-71 | Authorized administrators may access Inactive accounts for permitted management and audit purposes. |

### 13.2 Audit

| ID | Business rule |
| --- | --- |
| BR-AUTH-205 | Account creation, sign-in lockouts, password changes and resets, profile submission and review, and Google linking must be audited without recording passwords or credentials. |

### 13.3 Rules shared between processes

- Email uniqueness applies to registration, staff creation, initial provisioning and seeding.
- Classification restrictions apply to every creation path and to role management.
- Session invalidation applies to sign-out, deactivation, role changes, password changes and resets.

Implementations must enforce the relevant rules regardless of which interface or process triggers the operation.

## 14 Rule reconciliation

### 14.1 Retired rules

The following identifiers are retired and must not be reassigned. Version 0.3's earlier retirements (BR-AUTH-07, 11, 50, 52, 57, 150) remain retired.

| Rule IDs | Reason | Replacement |
| --- | --- | --- |
| BR-AUTH-01, 46, 73 | Sign-in through university SSO only | BR-AUTH-175, 176 |
| BR-AUTH-05 | Every account tied to a university SSO identity | BR-AUTH-177, 178 (optional linked Google identity) |
| BR-AUTH-42, 44 | Staff accounts tied to a verified SSO identity | BR-AUTH-143–146, 202 |
| BR-AUTH-78, 79 | SSO as the only method; no password fallback | BR-AUTH-176, 187–194 |
| BR-AUTH-80 | SSO outage blocks all new sign-ins | BR-AUTH-180 |
| BR-AUTH-84 | Initial administrator with a verified SSO identity | BR-AUTH-203 |
| BR-AUTH-90, 91, 92, 94 | Administrator provisioning and import of students; SSO identity at creation | BR-AUTH-181–186 |
| BR-AUTH-95, 97–137 | Bulk CSV/XLSX import, import history and error retention (PR-AUTH-08 Method B) | None; the feature is removed (BQ-34) |
| BR-AUTH-138, 139, 140 | Provisioning fields, shared manual and import validation | BR-AUTH-141, 196 |
| PR-AUTH-08 | Student account provisioning by administrators | PR-AUTH-09, PR-AUTH-10 |

### 14.2 Reworded rules, same meaning

| Rule ID | Change |
| --- | --- |
| BR-AUTH-02, 88 | "university SSO authentication" becomes "Google authentication" |
| BR-AUTH-13, 20, 34 | "university SSO session" becomes "a linked Google session" |
| BR-AUTH-29, 74, 77 | "university SSO account" becomes "linked Google account" |
| BR-AUTH-37 | "SSO authentication" becomes "authentication" |
| BR-AUTH-38 | "SSO association" becomes "any linked Google identity" |
| BR-AUTH-72, 154, 155, 156 | "SSO identity" becomes "linked Google identity" |
| BR-AUTH-75 | "SSO-status synchronization" becomes "synchronization with the status of a linked Google account" |
| BR-AUTH-76, 81, 82 | "SSO" becomes "Google" |
| BR-AUTH-89 | "regardless of university affiliation or classification" removed (no longer meaningful) |
| BR-AUTH-142 | Adds that Pending and Approved profiles hold the Student ID |
| BR-AUTH-143, 144, 146 | "university email" becomes "email" |
| BR-AUTH-145 | "manual creation and bulk import" becomes "every account-creation path" |
| BR-AUTH-158, 159 | "after account creation" becomes "after the profile is approved", because the Student ID is now entered by the student |

### 14.3 Consolidated decisions for version 0.4

1. Every DMS user needs a DMS account. Students register themselves; staff are created by an administrator, by initial provisioning or by a non-production seed.
2. Email and password is the primary sign-in method; a linked personal Google account is the only alternative (Sprint 2).
3. Google authentication never creates or links an account by itself.
4. Students must have their profile approved by a Housing Manager before using student services.
5. All accounts have an immutable Student or Staff classification; student and staff roles never coexist.
6. Role changes, deactivation and administrator password resets invalidate all of the account's sessions; a user's own password change invalidates their other sessions.
7. The last Active System Administrator is protected.
8. Permanent account deletion is not available through normal DMS operations.
9. Linked Google identities and approved Student IDs are immutable through normal operations.
10. Bulk import is not provided.

## 15 Outstanding gaps and assumptions

| ID | Gap | Status |
| --- | --- | --- |
| GAP-AUTH-01 | University SSO capabilities | **Closed**: university SSO is not used (BQ-25) |
| GAP-AUTH-02 | Pre-provisioning identity verification | **Closed**: replaced by profile approval (PR-AUTH-10) |
| GAP-AUTH-03 | Account-classification exceptions | Unchanged: outside normal scope |
| GAP-AUTH-04 | Role-permission matrix | Partly covered by `access-control-matrix.md` and the Sprint 1 decisions; full matrix pending |
| GAP-AUTH-05 | Import file schema | **Closed**: import removed (BQ-34) |
| GAP-AUTH-06 | Session security limitations | Unchanged: 30-minute inactivity, no absolute lifetime; accepted provisional policy |
| GAP-AUTH-07 | Detailed account information updates | Partly covered by §10.5; detailed rules BR-AUTH-147–174 pending |
| GAP-AUTH-08 | Exceptional identity recovery | Applies to linked Google identities and Student IDs; procedure still to be written |
| GAP-AUTH-09 | Import failure consistency | **Closed**: import removed |
| GAP-AUTH-10 | Data-retention compliance | Applies to accounts, profiles and audit records; import retention no longer applies |
| GAP-AUTH-11 | Project Charter alignment | The Charter should now state email and password sign-in, with an optional personal Google account |
| GAP-AUTH-12 | Email ownership | Not verified in the current release; recovery procedure BR-AUTH-206; verification planned |
| GAP-AUTH-13 | Registration rate limit value | Set by configuration; Sprint 1 default 10 per source address per hour (approved with AC-S1-F02-010-11) |

## 16 Technical decisions

The technical decisions deferred to Software Architecture in version 0.3 §13 are taken as follows:

- **SD-03 to SD-06** in `backend/docs/reviews/sprint1/01-ba-decisions.md` §2.6: credential, session model, browser transport, API contract.
- The S1-F02 plan and research in `specs/002-identity-session/`.
- `backend/docs/design/erd-v1.md` revision 3.

They must keep satisfying the rules in this document.

## 17 Specification status

| Item | Status |
| --- | --- |
| Sign-in with email and password | Decided |
| Student self-registration | Decided |
| Student profile approval | Decided |
| Password management | Decided (self-service reset by email planned) |
| Sign-out, session expiration and concurrency | Decided |
| Staff provisioning | Decided; planned for Sprint 2 |
| Account deactivation and reactivation | Decided |
| Role assignment and classification restrictions | Decided; role management planned for Sprint 2 |
| Administrator lockout prevention | Decided |
| Initial System Administrator provisioning | Decided |
| Account deletion policy | Decided |
| Linking a personal Google account | Decided; planned for Sprint 2 |
| Student information access policy | Decided; detailed rules BR-AUTH-147–174 pending |
| Email ownership verification | Planned |
| Role-permission matrix | Pending |
