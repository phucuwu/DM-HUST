# Business Process Specification: Authentication and Authorization

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.3  
**Status:** Draft, pending BA review  
**Date:** 07/11/2026

## 1 Overview

### 1.1 Purpose

This document defines the business processes and rules governing user authentication, authorization, local account provisioning, session management, account status management, and role administration in the Dormitory Management System (DMS). It provides a common reference for Business Analysis, Software Architecture, implementation, and testing.

### 1.2 Scope

In scope

- Authentication through university Single Sign-On (SSO).
- Login and logout.
- Application session management.
- Manual staff account provisioning.
- Manual student account provisioning.
- Bulk student account import through CSV and XLSX files.
- Account deactivation and reactivation.
- Role assignment and revocation.
- Role and account classification restrictions.
- Initial System Administrator provisioning.
- Account and import auditing.
- Bulk import history and error management.
Out of scope

- University SSO account creation or password management.
- Local username/password authentication.
- Automatic DMS account provisioning after SSO login.
- Permanent account deletion through normal DMS operations.
- Student-to-Staff or Staff-to-Student account classification changes.
- Normal user-facing changes to SSO identity associations or Student IDs.
- Detailed Student Profile Management workflows.
- University student information system integration.
- Downloadable bulk import error reports.

### 1.3 Actors

| Actor | Description |
| --- | --- |
| Student | A student with a provisioned DMS account and Student role. |
| Staff | A user with a provisioned Staff account and one or more staff roles. |
| System Administrator | Staff authorized to manage DMS accounts, roles, and access. |
| University Identity Provider | External service responsible for authenticating university users. (IdP) |
| Technical Operator | Authorized person responsible for initial system setup and exceptional technical recovery. |

### 1.4 Account classifications

Each local DMS account belongs to exactly one classification.

Student

- Holds the Student role only.
- Must be provisioned by a System Administrator.
- Can access authorized student services.
- Cannot be assigned staff roles.
Staff

- Holds one or more authorized staff roles.
- Must be provisioned by a System Administrator, except for the initial System Administrator.
- May hold multiple staff roles simultaneously.
- Cannot hold the Student role.
Supported staff roles:

1.     Housing Manager
2.     Accommodation Staff
3.     Finance Staff
4.     Maintenance Staff
5.     System Administrator
Account classification is immutable through normal DMS operations.

### 1.5 Account states

| Status | Meaning |
| --- | --- |
| Active | Account may establish DMS sessions after successful SSO authentication, subject to valid roles and permissions. |
| Inactive | Account cannot establish DMS sessions. All previously active DMS sessions must be invalidated. Account deactivation does not remove the account, its roles, or its associated business records. |


### 1.6 General definitions

University SSO identity: A stable identifier issued by the trusted Identity Provider that uniquely identifies a university user. Local DMS account: An account record maintained by DMS containing the user's SSO identity association, classification, account status, and assigned roles. DMS session: An authenticated application session maintained by DMS independently of the university SSO session. Role: A named collection of permissions assigned to a DMS account. Bulk import: An administrator-initiated operation that processes multiple student account records from a CSV or XLSX file. Import summary: A retained record describing an import operation, including its status and processing results. Rejected record: An import record that fails validation or cannot be created because of a business constraint.

### 1.7 General assumptions

1.   HUST provides a compatible university SSO service.
2.   The university SSO service provides a stable identity identifier.
3.   Administrators have an authorized means of obtaining and verifying users' SSO identities before
provisioning accounts.

4.   DMS maintains local accounts independently of the Identity Provider.
5.   DMS does not store university passwords.
6.   All users require a pre-existing local account to access DMS.
7.   Normal account deletion and account-classification changes are not supported.
8.   The initial System Administrator is provisioned through a controlled deployment procedure.
These assumptions must be verified before implementation.


## 2 PR-AUTH-01: User Login

### 2.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-01 |
| Process name | User Login |
| Purpose | Allow registered DMS users to authenticate through university SSO and access authorized system functions. |
| Primary actor | Student / Staff |
| Supporting actor | University Identity Provider |
| Trigger | User selects Login. |

### 2.2 Preconditions

- DMS is accessible.
- The user has a university SSO identity.
- The university SSO service is available.
- A local DMS account has already been provisioned for the user.
### 2.3 Main flow

1.   User opens DMS.
2.   System displays the login page.
3.   User selects Login.
4.   System redirects the user to university SSO.
5.   User authenticates through the university SSO service.
6.   University SSO returns an authentication response to DMS.
7.   DMS validates the authentication result.
8.   DMS identifies the authenticated university SSO identity.
9.   DMS searches for a local account associated with that identity.
10. DMS verifies that the account exists and is Active.
11. DMS retrieves the account's assigned roles.
12. DMS establishes a new authenticated application session.
13. DMS redirects the user to an appropriate interface.
### 2.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| SSO authentication fails | Reject login; do not establish a DMS session. |
| User cancels SSO authentication | Return to the login page. |
| Authentication result is invalid or expired | Reject login. |


| Condition | System behavior |
| --- | --- |
| University SSO unavailable | Deny new login and display an appropriate error. |
| Local account does not exist | Deny access. Do not create an account automatically. |
| Local account is Inactive | Deny access. |
| Local account has no valid assigned role | Deny access. |
| SSO identity does not match any | Deny access. registered identity |
| DMS cannot establish a session | Report login failure without granting access. |

### 2.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-01 | Users must authenticate through university SSO to establish a DMS session. |
| BR-AUTH-02 | Successful university SSO authentication does not automatically grant DMS access. |
| BR-AUTH-03 | Only Active local accounts with valid assigned roles may access DMS. |
| BR-AUTH-04 | Access to protected DMS functions must comply with assigned roles and applicable business restrictions. |
| BR-AUTH-05 | Each local account must be associated with a unique, stable university SSO identity. |
| BR-AUTH-06 | Invalid or expired authentication results must be rejected. |
| BR-AUTH-87 | Every user must have an existing local DMS account before accessing DMS. |
| BR-AUTH-88 | Successful SSO authentication must not automatically create a local account. |
| BR-AUTH-89 | Users without registered local accounts must be denied access regardless of university affiliation or classification. Also applies: BR-AUTH-73 through BR-AUTH-82. |

### 2.6 Postconditions

Successful login

- An authenticated DMS session is established.
- The session is associated with an Active local account.
- The user's permissions are determined by their assigned roles.
Failed login

- No new authenticated DMS session is established.
- No local account is automatically created or reactivated.

## 3 PR-AUTH-02: User Logout and Session

Management

### 3.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-02 |
| Process name | User Logout |
| Purpose | Allow authenticated users to terminate their current DMS session. |
| Primary actor | Student / Staff |
| Trigger | User selects Logout. |

### 3.2 Preconditions

- The user has an authenticated DMS session.
### 3.3 Main flow

1.   User selects Logout.
2.   DMS identifies the current application session.
3.   DMS invalidates the current session.
4.   DMS prevents further access through the invalidated session.
5.   DMS redirects the user to the login page.
6.   The university SSO session remains unaffected.
### 3.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Session already expired | Treat the user as unauthenticated and display the login page. |
| Session already invalidated | Do not restore the session. |
| Session invalidation fails | Do not report successful logout; handle the failure securely. |
| User accesses protected functions after | Require a valid DMS session. logout |

### 3.5 Session management policy

Inactivity expiration

- Each DMS session expires after 30 consecutive minutes of inactivity.
- Meaningful authenticated user activity resets the inactivity timer.
- Automatic background requests must not indefinitely extend session validity.
- No absolute maximum session lifetime is currently required.

Concurrent sessions

- Multiple concurrent sessions are permitted for one account.
- Each session has an independent inactivity timer.
- User-initiated logout terminates only the current session.
- Expiration of one session does not automatically terminate other sessions.
Forced session invalidation All active sessions belonging to an account must be invalidated when:

- The account is deactivated.
- The account's assigned roles are changed.
University SSO account changes do not automatically terminate existing DMS sessions.

### 3.6 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-12 | Logout must terminate the current DMS session. |
| BR-AUTH-13 | DMS logout must not explicitly terminate the university SSO session. |
| BR-AUTH-14 | Terminated DMS sessions must not provide access to protected functions. |
| BR-AUTH-15 | Logout must not modify or delete the user's account, roles, or business records. |
| BR-AUTH-16 | DMS sessions expire after 30 consecutive minutes of inactivity. |
| BR-AUTH-17 | Meaningful authenticated activity resets the session inactivity timer. |
| BR-AUTH-18 | Expired sessions must not be accepted for protected operations. |
| BR-AUTH-19 | Users must establish a new DMS session after expiration. |
| BR-AUTH-20 | DMS session expiration must not explicitly terminate university SSO. |
| BR-AUTH-21 | A DMS account may have multiple concurrent sessions. |
| BR-AUTH-22 | Each session must maintain an independent inactivity timeout. |
| BR-AUTH-23 | User-initiated logout terminates only the current session. |
| BR-AUTH-24 | Expiration of one session must not invalidate other valid sessions. |

### 3.7 Postconditions

- The current DMS session is invalidated.
- Other valid sessions remain unaffected.
- The university SSO session may remain active.
- Account information and business records are unchanged.

## 4 PR-AUTH-03: Staff Account Provisioning

### 4.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-03 |
| Process name | Create Staff Account |
| Purpose | Register authorized staff members for DMS access. |
| Primary actor | System Administrator |
| Trigger | A staff member requires access to DMS. |

### 4.2 Preconditions

- System Administrator is authenticated and authorized.
- The intended staff member has a verified university SSO identity.
- No DMS account is associated with that SSO identity.
### 4.3 Required information

| Field | Requirement |
| --- | --- |
| University SSO identity | Required; unique and verified. |
| University email | Required; unique across DMS accounts. |
| Account classification | Staff. |
| Staff role(s) | At least one authorized staff role. |
| Initial account status | Active. |

### 4.4 Main flow

1.   System Administrator opens User Administration.
2.   Administrator selects Create Staff Account.
3.   System displays the account creation form.
4.   Administrator enters the staff member's verified university identity information.
5.   Administrator selects one or more staff roles.
6.   Administrator submits the form.
7.   DMS validates required information.
8.   DMS checks SSO identity and email uniqueness.
9.   DMS validates the selected roles.
10. DMS creates the Staff account with Active status.
11. DMS records the account creation in the audit log.
12. DMS confirms successful creation.

### 4.5 Alternative flows

| Condition | System behavior |
| --- | --- |
| Required information missing | Reject submission. |
| SSO identity cannot be verified | Reject account creation. |
| SSO identity already registered | Reject account creation. |
| University email already registered | Reject account creation. |
| No staff role selected | Reject submission. |
| Student role selected | Reject submission. |
| Unauthorized actor | Deny the operation. |

### 4.6 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-41 | Only authorized System Administrators may create staff accounts. |
| BR-AUTH-42 | Each staff account requires a unique, verified university SSO identity. |
| BR-AUTH-43 | At least one authorized staff role must be assigned at creation. |
| BR-AUTH-44 | Staff account creation must be rejected when the SSO identity already belongs to a local account. |
| BR-AUTH-45 | Newly created staff accounts must initially be Active. |
| BR-AUTH-46 | Staff members must authenticate through university SSO before accessing DMS. |
| BR-AUTH-47 | Staff account creation must be audited. |
| BR-AUTH-143 | University email addresses must be unique across all DMS accounts. |
| BR-AUTH-144 | Account creation must be rejected if the university email already belongs to another account, including an Inactive account. |
| BR-AUTH-146 | University email comparisons must be case-insensitive. |

### 4.7 Postconditions

- A new Active Staff account exists.
- The account is associated with a verified SSO identity.
- One or more authorized staff roles are assigned.
- The operation is audited.
- No application session is automatically established.

## 5 PR-AUTH-04: Account Deactivation

### 5.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-04 |
| Process name | Deactivate Account |
| Purpose | Revoke DMS access without deleting the account or historical records. |
| Primary actor | System Administrator |
| Trigger | An administrator decides to disable an account. |

### 5.2 Preconditions

- System Administrator is authenticated and authorized.
- The target account exists and is Active.
- The operation will not leave DMS without an Active System Administrator.
### 5.3 Main flow

1.   System Administrator opens User Administration.
2.   Administrator selects an Active account.
3.   Administrator selects Deactivate.
4.   DMS verifies authorization.
5.   DMS checks last-administrator protection.
6.   DMS changes the account status to Inactive.
7.   DMS invalidates all active sessions belonging to the account.
8.   DMS records the deactivation in the audit log.
9.   DMS confirms successful deactivation.
### 5.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Account does not exist | Reject the operation. |
| Account is already Inactive | Inform administrator; no change necessary. |
| Account is the last Active System | Reject deactivation. Administrator |
| Concurrent administrative changes would | Reject the conflicting operation. violate last-administrator protection |
| Unauthorized actor | Deny the operation. |


### 5.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-25 | Only authorized System Administrators may deactivate DMS accounts. |
| BR-AUTH-26 | Account deactivation must invalidate all associated DMS sessions. |
| BR-AUTH-27 | Inactive accounts must not establish new DMS sessions. |
| BR-AUTH-28 | Deactivation must preserve account identity, assigned roles, and historical business records. |
| BR-AUTH-29 | DMS deactivation must not affect the university SSO account. |
| BR-AUTH-63 | DMS must maintain at least one Active account holding the System Administrator role. |
| BR-AUTH-64 | Deactivation must be rejected if it would remove the last Active System Administrator. |
| BR-AUTH-67 | Last-administrator protection must remain effective during concurrent administrative operations. |

### 5.6 Postconditions

- Target account is Inactive.
- All associated DMS sessions are invalidated.
- New DMS sessions are denied.
- Account and historical records remain intact.
- Deactivation is audited.

## 6 PR-AUTH-05: Account Reactivation

### 6.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-05 |
| Process name | Reactivate Account |
| Purpose | Restore an Inactive account's eligibility to access DMS. |
| Primary actor | System Administrator |
| Trigger | An administrator authorizes restoration of access. |

### 6.2 Preconditions

- System Administrator is authenticated and authorized.
- Target account exists and is Inactive.
### 6.3 Main flow

1.   System Administrator opens User Administration.
2.   Administrator selects an Inactive account.
3.   Administrator selects Reactivate.
4.   DMS verifies authorization.
5.   DMS changes account status to Active.
6.   DMS preserves the existing SSO association, classification, roles, and historical records.
7.   DMS records the reactivation.
8.   DMS confirms successful reactivation.
### 6.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Account does not exist | Reject the operation. |
| Account already Active | Inform administrator; no change necessary. |
| Unauthorized actor | Deny the operation. |
| University SSO identity is no longer | Reactivation does not bypass SSO authentication requirements. usable |


### 6.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-36 | Only authorized System Administrators may reactivate accounts. |
| BR-AUTH-37 | Reactivation restores local eligibility but does not bypass SSO authentication or role requirements. |
| BR-AUTH-38 | Reactivation must preserve account classification, SSO association, roles, and historical records. |
| BR-AUTH-39 | Reactivation must not automatically establish a DMS session. |
| BR-AUTH-40 | Reactivation must be audited. |

### 6.6 Postconditions

- Account is Active.
- Existing account information and history remain intact.
- No DMS session is created automatically.
- User may authenticate again through university SSO.

## 7 PR-AUTH-06: Role Assignment and Revocation

### 7.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-06 |
| Process name | Manage User Roles |
| Purpose | Allow administrators to grant and revoke authorized staff permissions. |
| Primary actor | System Administrator |
| Trigger | A staff member's responsibilities change. |

### 7.2 Preconditions

- Administrator is authenticated and authorized.
- Target account exists.
- Requested changes comply with account-classification restrictions.
- Requested changes will not remove the last Active System Administrator.
### 7.3 Main flow

1.   System Administrator opens User Administration.
2.   Administrator selects an account.
3.   DMS displays the account classification and assigned roles.
4.   Administrator adds or removes one or more staff roles.
5.   Administrator submits the changes.
6.   DMS verifies authorization.
7.   DMS validates the new role combination against the account classification.
8.   DMS verifies that at least one valid role remains.
9.   DMS verifies last-administrator protection.
10. DMS saves the updated roles.
11. DMS invalidates all active sessions belonging to the affected account.
12. DMS records the previous and updated roles in the audit log.
13. DMS confirms successful modification.
### 7.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Account does not exist | Reject the operation. |
| Attempt to assign a staff role to a | Reject the operation. Student account |
| Attempt to assign Student role to a Staff | Reject the operation. account |


| Condition | System behavior |
| --- | --- |
| Duplicate role assignment | Reject or ignore without changing permissions. |
| Removal leaves no valid assigned role | Reject the operation. |
| Removal would eliminate the last Active | Reject the operation. System Administrator |
| Requested roles are unchanged | Inform administrator; do not invalidate sessions. |
| Unauthorized actor | Deny the operation. |

### 7.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-30 | Only authorized System Administrators may modify assigned roles. |
| BR-AUTH-31 | Every actual role change must invalidate all active sessions belonging to the affected account. |
| BR-AUTH-32 | After a role change, the user must establish a new DMS session. |
| BR-AUTH-33 | New sessions must use the updated permissions. |
| BR-AUTH-34 | Role changes must not affect university SSO sessions. |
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


### 7.6 Postconditions

- Assigned roles are updated.
- Account classification remains unchanged.
- The affected account retains at least one valid role.
- All affected sessions are invalidated if roles actually changed.
- At least one Active System Administrator remains.
- The operation is audited.

## 8 PR-AUTH-07: Initial System Administrator

Provisioning

### 8.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-07 |
| Process name | Provision Initial System Administrator |
| Purpose | Establish authorized administrative access during initial deployment. |
| Primary actor | Technical Operator |
| Trigger | Initial deployment of DMS. |

### 8.2 Preconditions

- DMS is being initialized through an authorized deployment procedure.
- The Technical Operator is authorized.
- The initial administrator's university SSO identity has been verified.
- Initial administrator provisioning has not already completed.
### 8.3 Main flow

1.   Technical Operator begins the controlled initialization procedure.
2.   Operator supplies the verified university SSO identity of the intended initial administrator.
3.   DMS verifies that initial administrator provisioning has not already completed.
4.   DMS creates a local account classified as Staff.
5.   DMS assigns the System Administrator role.
6.   DMS sets the account status to Active.
7.   DMS records the initialization operation.
8.   DMS marks initial provisioning as completed.
9.   The new administrator can authenticate through university SSO.
### 8.4 Alternative flows

| Condition | System behavior |
| --- | --- |
| Initialization already completed | Reject repeat initialization. |
| SSO identity cannot be verified | Reject provisioning. |
| SSO identity already registered | Reject conflicting account creation. |
| Technical Operator unauthorized | Deny initialization. |
| Initialization fails | Do not report success; preserve a consistent recoverable state. |


### 8.5 Business rules

| ID | Business rule |
| --- | --- |
| BR-AUTH-83 | The first System Administrator must be provisioned through an authorized deployment procedure. |
| BR-AUTH-84 | The initial account must have a verified SSO identity, Staff classification, Active status, and System Administrator role. |
| BR-AUTH-85 | Initial administrator provisioning must not remain available as an unrestricted normal user operation. |
| BR-AUTH-86 | Initial administrator provisioning and attempted repeat initialization must be recorded for audit and operational review. |

### 8.6 Postconditions

- At least one Active System Administrator account exists.
- The account is linked to a verified university SSO identity.
- Initial provisioning is marked complete.
- Subsequent account management can be performed through normal DMS administration.

## 9 PR-AUTH-08: Student Account Provisioning

### 9.1 Process definition

| Field | Description |
| --- | --- |
| Process ID | PR-AUTH-08 |
| Process name | Student Account Provisioning |
| Purpose | Allow authorized System Administrators to register Student accounts before their first DMS login. |
| Primary actor | System Administrator |
| Supported methods | Manual creation; bulk import through CSV or XLSX. |
| Trigger | Administrator needs to register one or more students. |

### 9.2 Preconditions

- System Administrator is authenticated and authorized.
- Student identity information is available.
- Every account to be created must be associated with a verified university SSO identity.
- Required student information is available.
### 9.3 Required student information

| Field | Required | Rules |
| --- | --- | --- |
| University SSO identity | Yes | Verified, unique, immutable after creation. |
| Student ID | Yes | Unique across Student accounts; immutable after creation. |
| Full name | Yes | Must not be empty. |
| University email | Yes | Valid format; unique across all DMS accounts. |
| Phone number | No | Optional contact information. |
| Faculty | No | Optional academic information. |
| Academic program | No | Optional academic information. |
| Enrollment status | No | Optional academic information. Automatically assigned values: |

- Account classification: Student
- Role: Student
- Initial account status: Active
The same validation rules apply to both manual creation and bulk import.


### 9.4 Method A: Manual Student Account Creation

Main flow

1.   System Administrator opens Student Account Management.
2.   Administrator selects Create Student Account.
3.   DMS displays the account creation form.
4.   Administrator enters the required student information and any optional information available.
5.   Administrator submits the form.
6.   DMS validates the required information.
7.   DMS checks SSO identity, Student ID, and university email uniqueness.
8.   DMS creates the local account.
9.   DMS assigns Student classification and Student role.
10. DMS sets account status to Active.
11. DMS records the account creation in the audit log.
12. DMS confirms successful creation.
Alternative flows

| Condition | System behavior |
| --- | --- |
| Required field missing | Reject submission. |
| SSO identity not verified | Reject submission. |
| SSO identity already exists | Reject submission. |
| Student ID already exists | Reject submission. |
| University email already exists | Reject submission. |
| University email format invalid | Reject submission. |
| Other field fails validation | Reject submission and identify the error. |
| Unauthorized actor | Deny the operation. Postconditions Success |

- One Active Student account exists.
- The account has a unique university SSO identity, Student ID, and university email.
- The Student role is assigned.
- Account creation is audited.
Failure

- No new account is created.
- Existing accounts remain unchanged.
### 9.5 Method B: Bulk Student Account Import

Supported file formats

- .csv

- .xlsx
The file must contain the required student information defined in Section 9.3.

Main flow

1.   System Administrator opens Student Account Management.
2.   Administrator selects Import Students.
3.   DMS displays the file upload interface.
4.   Administrator selects a CSV or XLSX file.
5.   Administrator uploads the file.
6.   DMS validates the file format and required columns.
7.   DMS automatically begins processing without additional confirmation.
8.   DMS processes student records in file order.
9.   For each record, DMS validates required fields and applicable business constraints.
10. DMS creates an Active Student account for each valid record that can be accepted.
11. DMS rejects invalid and duplicate records.
12. DMS records the outcome of each processed record.
13. DMS saves the import summary and rejected-record details.
14. DMS displays the import results, including a paginated error table when applicable.
Alternative flows

| Condition | System behavior |
| --- | --- |
| Unsupported file format | Reject the file. |
| Required columns missing | Reject the file and identify missing columns. |
| File cannot be read | Reject processing and report the error. |
| Record has missing required fields | Reject that record. |
| SSO identity already exists in DMS | Reject that record without modifying the existing account. |
| Student ID already exists | Reject that record. |
| University email already exists | Reject that record. |
| Identity appears multiple times in the | Accept the first valid occurrence and reject subsequent |
| same file | duplicates. |
| Earlier occurrence invalid | A later valid occurrence may still be accepted. |
| Record creation fails | Reject or record failure for the affected record; preserve other successful accounts. |
| Processing is interrupted | Preserve successfully created accounts and record the interrupted status and known results. |
| No valid records | Create no accounts and display the rejection summary. |
| Unauthorized actor | Deny import access. |


### 9.6 Bulk import behavior

Partial success

- Valid records are imported even if other records are invalid.
- Invalid records do not cause the entire import to fail.
- A failure affecting one record must not roll back accounts already created successfully.
Duplicate handling

- Existing accounts must never be overwritten by an import.
- Duplicate SSO identities, Student IDs, and university emails must be rejected.
- Duplicates within the uploaded file must be detected.
- For records sharing an SSO identity within the same file, the first valid occurrence is accepted if no
existing DMS account conflicts with it.

- Subsequent occurrences of that identity are rejected.
- Invalid earlier occurrences do not prevent a later valid occurrence from being accepted.
Automatic processing

- Import starts immediately after successful upload and file-level validation.
- No preview or confirmation is required before account creation.
- The final summary appears after processing finishes or an interruption is detected.
Interrupted imports

- Successfully created accounts remain in DMS.
- The administrator may upload the original file again.
- Previously created accounts are rejected as duplicates.
- Remaining valid records are processed normally.
- The interrupted operation remains visible in import history.
### 9.7 Import results and error reporting

DMS must display:

- Original filename.
- Importing administrator.
- Import timestamp.
- Processing status.
- Total records processed.
- Successfully created accounts.
- Rejected records.
- Rejection details.
Error table The error table must:

- Support pagination.
- Show the original file row number.
- Show the relevant student identifier where available.

- Show all validation errors associated with the rejected record.
- Be available only to authorized System Administrators.
Downloading or exporting error reports is not supported.

### 9.8 Import history and retention

DMS must preserve import history independently of the administrator's active session.

Import summary retention Import summaries are retained indefinitely, subject to applicable data-retention obligations. Summaries include:

- Import identifier.
- Importing administrator.
- Original filename.
- Import timestamp.
- Processing status.
- Number of processed records.
- Number of successfully created accounts.
- Number of rejected records.
Error detail retention

- Detailed rejected-record information is retained for 90 days after the import operation.
- After the retention period, detailed errors must be automatically removed.
- Import summaries remain accessible.
- Successfully created Student accounts remain unaffected.
- Import History must indicate when detailed error information is no longer available.
### 9.9 Business rules

Account creation

| ID | Business rule |
| --- | --- |
| BR-AUTH-90 | Only authorized System Administrators may provision Student accounts. |
| BR-AUTH-91 | Student accounts may be created manually or imported through CSV/XLSX files. |
| BR-AUTH-92 | Each Student account requires a unique, verified university SSO identity. |
| BR-AUTH-93 | Newly created Student accounts must be Active and assigned the Student role. |
| BR-AUTH-94 | Account creation must be rejected if the SSO identity already exists. |
| BR-AUTH-95 | Bulk imports must validate individual records before creation. |
| BR-AUTH-96 | Student account creation must be audited. |


Partial import

| ID | Business rule |
| --- | --- |
| BR-AUTH-97 | Bulk imports may complete with partial success. |
| BR-AUTH-98 | Only valid records may result in account creation. |
| BR-AUTH-99 | Invalid records must not prevent valid records from being imported. |
| BR-AUTH-100 | Rejected records must have identifiable row numbers and rejection reasons. |
| BR-AUTH-101 | Import summaries must display processed, successful, and rejected record counts. |
| BR-AUTH-102 | Failure of one record must not automatically roll back successfully created accounts. Duplicate handling |
| ID | Business rule |
| BR-AUTH-103 | An import record must be rejected if its SSO identity already belongs to a DMS account. |
| BR-AUTH-104 | Duplicate records must not modify existing accounts, including Inactive accounts. |
| BR-AUTH-105 | Duplicate identities within the same import file must be detected. |
| BR-AUTH-106 | Duplicate records must be included in the rejection count and error details. |
| BR-AUTH-107 | Only the first valid occurrence of a repeated SSO identity may be accepted, provided no existing account conflicts with it. |
| BR-AUTH-108 | Subsequent records with the same SSO identity must be rejected. |
| BR-AUTH-109 | An invalid earlier occurrence must not prevent a later valid occurrence from being accepted. |
| BR-AUTH-110 | Duplicate reports must identify the relevant record numbers. Automatic processing |
| ID | Business rule |
| BR-AUTH-111 | DMS must begin import validation and processing automatically after an authorized upload. |
| BR-AUTH-112 | No additional administrator confirmation is required before creating valid accounts. |
| BR-AUTH-113 | Each record must pass validation before account creation. |
| BR-AUTH-114 | Invalid records must be rejected without blocking unrelated valid records. |
| BR-AUTH-115 | DMS must display processing results after completion. |


Interrupted imports

| ID | Business rule |
| --- | --- |
| BR-AUTH-116 | Accounts successfully created before an interruption must be preserved. |
| BR-AUTH-117 | Interrupted imports must not automatically roll back successful account creation. |
| BR-AUTH-118 | Administrators may re-upload a file after interruption. |
| BR-AUTH-119 | Previously created accounts must be rejected as duplicates on re-upload. |
| BR-AUTH-120 | Records must be processed independently for account creation and failure handling. Error reporting |
| ID | Business rule |
| BR-AUTH-121 | Import errors must be displayed within DMS. |
| BR-AUTH-122 | Rejected-record details must be paginated. |
| BR-AUTH-123 | Each rejected record must show its original row number and rejection reason. |
| BR-AUTH-124 | All validation errors associated with a rejected record must be accessible. |
| BR-AUTH-125 | DMS must display successful and rejected record counts. |
| BR-AUTH-126 | Downloading or exporting import error reports is not supported. History and retention |
| ID | Business rule |
| BR-AUTH-127 | DMS must maintain bulk import history. |
| BR-AUTH-128 | Import history must record the administrator, timestamp, filename, processing status, and relevant counts. |
| BR-AUTH-129 | Detailed errors and original row numbers must be retained for the applicable retention period. |
| BR-AUTH-130 | Authorized System Administrators may review previous import results. |
| BR-AUTH-131 | Import results must remain accessible independently of the administrator's session. |
| BR-AUTH-132 | Interrupted imports must retain available results and be marked Interrupted. |
| BR-AUTH-133 | Import summaries must be retained indefinitely, subject to applicable retention requirements. |
| BR-AUTH-134 | Detailed rejected-record information must be retained for 90 days. |
| BR-AUTH-135 | Detailed rejected-record information must be automatically removed after the retention period. |
| BR-AUTH-136 | Error-detail removal must not delete summaries or successfully created accounts. |
| BR-AUTH-137 | Import History must indicate when detailed errors have expired. |


Required fields and uniqueness

| ID | Business rule |
| --- | --- |
| BR-AUTH-138 | Provisioning requires SSO identity, Student ID, full name, and university email. |
| BR-AUTH-139 | Manual creation and bulk import must follow the same field validation rules. |
| BR-AUTH-140 | Phone number, faculty, academic program, and enrollment status are optional during provisioning. |
| BR-AUTH-141 | Accounts must not be created when mandatory information is missing or invalid. |
| BR-AUTH-142 | Student IDs must be unique across Student accounts. |
| BR-AUTH-143 | University emails must be unique across all DMS accounts. |
| BR-AUTH-144 | Email uniqueness applies to Active and Inactive accounts. |
| BR-AUTH-145 | Email uniqueness must be enforced during both manual creation and bulk import. |
| BR-AUTH-146 | University email uniqueness comparisons must be case-insensitive. |

### 9.10 Postconditions

Manual creation success

- One Student account is created.
- All required uniqueness constraints are satisfied.
- The account is Active and has the Student role.
- Account creation is audited.
Bulk import completion

- All successfully created Student accounts are retained.
- Rejected records are not created.
- Import results are recorded.
- Authorized administrators can view the import summary and available errors.
Bulk import interruption

- Successfully created accounts remain intact.
- The import is recorded as Interrupted.
- Available processing results remain accessible.
- The administrator may retry through re-upload.

10 Cross-process business rules

### 10.1 Account retention

| ID | Business rule |
| --- | --- |
| BR-AUTH-68 | DMS must not provide permanent account deletion through normal system functions. |
| BR-AUTH-69 | Deactivation is the standard method of revoking local DMS access. |
| BR-AUTH-70 | Deactivated accounts retain their identity associations, roles, relevant profile information, and historical records. |
| BR-AUTH-71 | Authorized administrators may access Inactive accounts for permitted management and audit purposes. |
| BR-AUTH-72 | SSO identity uniqueness must be preserved for Inactive accounts. These rules do not prohibit separate legally required data-retention or privacy procedures. |

### 10.2 University SSO availability and account changes

| ID | Business rule |
| --- | --- |
| BR-AUTH-73 | Every new authenticated DMS session must be established through successful university SSO authentication. |
| BR-AUTH-74 | DMS does not automatically deactivate local accounts when their university SSO accounts are disabled. |
| BR-AUTH-75 | Existing DMS sessions follow DMS expiration and invalidation policies rather than automatic SSO-status synchronization. |
| BR-AUTH-76 | Failed SSO authentication must not establish a new DMS session. |
| BR-AUTH-77 | Periodic university SSO account-status synchronization is not required. |
| BR-AUTH-78 | University SSO is DMS's only supported normal authentication method. |
| BR-AUTH-79 | DMS must not provide local-password fallback during SSO outages. |
| BR-AUTH-80 | SSO outages must prevent new logins and result in an appropriate error message. |
| BR-AUTH-81 | An SSO outage must not automatically invalidate existing DMS sessions. |
| BR-AUTH-82 | Existing sessions remain subject to DMS logout, expiration, deactivation, and role-change policies during an SSO outage. |


### 10.3 Student account identity restrictions

| ID | Business rule |
| --- | --- |
| BR-AUTH-154 | An account's university SSO identity association must remain immutable after creation through normal DMS operations. |
| BR-AUTH-155 | Neither users nor System Administrators may modify an existing SSO identity association through normal DMS operations. |
| BR-AUTH-156 | Unusable or replaced SSO identities require exceptional administrative handling outside normal DMS workflows. |
| BR-AUTH-157 | Exceptional identity recovery must preserve account uniqueness and historical business records. |
| BR-AUTH-158 | A Student ID must remain unchanged after account creation. |
| BR-AUTH-159 | Neither students nor System Administrators may modify an existing Student ID through normal DMS operations. |
| BR-AUTH-160 | Incorrect Student IDs require exceptional administrative handling outside normal DMS workflows. |
| BR-AUTH-161 | Exceptional corrections must preserve account identity and historical records. |

### 10.4 Student information access policies

These rules are recorded here because they were established during account-provisioning analysis. Their operational workflows belong to the separate Student Profile Management specification.

Information                           Student                          System Administrator

| University SSO identity | View only | View only |
| --- | --- | --- |
| Student ID | View only | View only |
| Full name | View only | May correct |
| University email | View only | May correct |
| Phone number | May update own | May set during provisioning only |
| Faculty | View only | May update |
| Academic program | View only | May update |
| Enrollment status | View only | May update Additional viewing permissions: |

- Housing Managers may view student profiles for authorized accommodation operations.
- Accommodation Staff may view student profiles for authorized accommodation operations.
- System Administrators may view profiles for account administration.
- Finance and Maintenance roles do not automatically receive unrestricted access to complete student
profiles. Applicable existing rule IDs:

- BR-AUTH-147 through BR-AUTH-149
- BR-AUTH-151 through BR-AUTH-153

- BR-AUTH-162 through BR-AUTH-174
BR-AUTH-150 is superseded and must be retired, as detailed in Section 11. Detailed processes for modifying student profiles, searching for students, and displaying profile information will be defined separately.


11 Business rule reconciliation

### 11.1 Superseded and retired rules

The following rule identifiers are retired from the active rule set.

Rule ID             Reason                                         Replacement

| BR-AUTH-07 | Automatic student provisioning is no | BR-AUTH-87 through BR-AUTH-89; PR- |
| --- | --- | --- |
| longer supported. | AUTH-08 |  |
| BR-AUTH-11 | Automatic student-provisioning eligibility | BR-AUTH-90 through BR-AUTH-96 validation is no longer applicable. |
| BR-AUTH-50 | Duplicates administrator-only role | BR-AUTH-30 management. |
| BR-AUTH-52 | Duplicates session invalidation on role | BR-AUTH-31 changes. |
| BR-AUTH-57 | Previously permitted Student/Staff | BR-AUTH-58 through BR-AUTH-62 classification transitions. |
| BR-AUTH-150 | Previously allowed administrator | BR-AUTH-154 through BR-AUTH-161, |
| modification of Student ID and SSO | together with the permitted name/email |  |
| identity association. | correction rules Retired IDs must not be reassigned to unrelated rules. |  |

### 11.2 Consolidated decisions

The following policies are authoritative for Version 0.3.

1.   Every DMS user must have a pre-provisioned local account.
2.   University SSO authenticates users but never provisions DMS accounts automatically.
3.   Student accounts are provisioned manually or through CSV/XLSX import.
4.   Staff accounts are provisioned manually by authorized System Administrators.
5.   All accounts have immutable Student or Staff classification.
6.   Student and staff roles cannot coexist on one account.
7.   Staff accounts may hold multiple staff roles.
8.   Role changes invalidate all sessions associated with the affected account.
9.   Account deactivation invalidates all associated sessions.
10. Account reactivation requires an authorized System Administrator.
11. The last Active System Administrator must be protected.
12. Permanent account deletion is not available through normal DMS operations.
13. SSO identity associations and Student IDs are immutable.
14. Student provisioning imports allow partial success and immediate processing.
15. Import histories are retained, while detailed rejected-record information expires after 90 days.

### 11.3 Business rules shared between processes

Rules are defined once and may be referenced by several processes. Examples:

- Account identity uniqueness applies to login, account creation, and imports.
- Account classification restrictions apply to both account provisioning and role management.
- Session invalidation applies to logout, account deactivation, and role changes.
- Email uniqueness applies to Staff and Student account provisioning.
- Audit requirements apply to account and role administration.
Implementations must enforce the relevant rules regardless of which interface or process triggers the operation.


12 Outstanding gaps and assumptions

GAP-AUTH-01: University SSO capabilities The actual university Identity Provider, supported authentication protocol, and identity attributes have not been confirmed. Impact: Affects login integration and account identity verification. Use Google SSO for now as proof of concept Status: Open; SA investigation required.

GAP-AUTH-02: Pre-provisioning identity verification The mechanism through which administrators obtain and verify a user's stable SSO identity before their first login remains unspecified. Impact: Account creation depends on linking the correct university identity. Status: Open; BA and SA review required.

GAP-AUTH-03: Account-classification exceptions Student and Staff classifications are immutable through normal operations. A former student who becomes a staff member may require exceptional administrative handling because DMS prohibits duplicate accounts and classification transitions. Status: Explicitly outside normal scope; exceptional procedure not defined.

GAP-AUTH-04: Role-permission matrix The supported roles are defined, but a complete matrix of allowed business operations has not yet been approved. Impact: Authorization cannot be implemented comprehensively without this matrix. Status: Open; separate BA deliverable.

GAP-AUTH-05: Student import file schema Mandatory business fields are defined, but the following have not been finalized:

- Exact CSV/XLSX column names.
- Accepted file encoding and spreadsheet layout.
- Detailed field length and format constraints.
- Maximum supported file size or row count.
- Handling of repeated non-SSO identifiers within the same file when they conflict with other valid
records. Status: Open; requires import validation specification.


GAP-AUTH-06: Session security limitations The selected policy has:

- A 30-minute inactivity timeout.
- No absolute maximum session duration.
- No immediate synchronization of disabled university SSO accounts.
An existing, continuously active DMS session may remain usable after its corresponding university SSO account has been disabled. Status: Accepted provisional policy; security review required.

GAP-AUTH-07: Detailed account information updates Permissions for changing student information are established, but the full Student Profile Management processes are outside this document. Status: Deferred to Student Profile Management.

GAP-AUTH-08: Exceptional identity recovery SSO identity associations and Student IDs cannot be modified through normal DMS operations. The procedure for handling incorrect or replaced identities has not been defined. Status: Out of normal scope; operational recovery procedure needed before production use.

GAP-AUTH-09: Import failure and result consistency Import interruption behavior is defined, but the technical mechanism for preserving accurate record counts and import status after a failure remains open. Status: SA design responsibility.

GAP-AUTH-10: Data-retention compliance Import summaries are intended to remain indefinitely, and detailed errors for 90 days. These periods must be reviewed against applicable university policies and legal data-retention obligations. Status: Requires policy validation.

GAP-AUTH-11: Project Charter alignment The original Project Charter excludes integration with HUST's existing student information system. Version 0.3 requires integration with university SSO. The Project Charter must distinguish external identity-provider integration from student information system integration and explicitly permit the former. Status: Charter update required.


13 Technical decisions deferred to Software Architecture The following are deliberately excluded from business process definitions:

- Selection of SSO protocol and integration library.
- Session storage and token/cookie management.
- Role and permission database schema.
- Local account and student-profile data model.
- Implementation of immutable identifiers.
- Atomicity of administrative account changes.
- Enforcement of account uniqueness under concurrent requests.
- Prevention of concurrent last-administrator removal.
- Bulk import processing strategy.
- Import history storage and retention cleanup.
- Audit storage and access mechanisms.
- Recovery procedures for exceptional account identity problems.
- Deployment-time administrator provisioning mechanism.
The Software Architect must ensure that the selected design satisfies the business rules in this document.


14 Specification status

Item                                                                Status

University SSO authentication policy                                Decided

Local account requirement                                           Decided

| Student account provisioning | Decided |
| --- | --- |
| Staff account provisioning | Decided |
| User logout | Decided |
| Session expiration and concurrency | Decided |
| Account deactivation and reactivation | Decided |
| Role assignment and classification restrictions | Decided |
| Administrator lockout prevention | Decided |
| Initial System Administrator provisioning | Decided |
| Account deletion policy | Decided |
| Bulk import partial success and duplicate policy | Decided |
| Bulk import reporting and history | Decided |
| Student identity immutability | Decided |
| Student information access policy | Decided; detailed workflow deferred |
| Role-permission matrix | Pending |
| SSO integration assumptions | Pending verification |
| Detailed import file validation | Pending |
| Architecture and implementation design | Pending |
