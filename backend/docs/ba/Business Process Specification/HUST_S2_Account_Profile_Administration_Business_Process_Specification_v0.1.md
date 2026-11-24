# Business Process Specification: Account, Profile and User Administration

**Project:** Dormitory Management for HUST  
**Group:** 6  
**Version:** 0.1  
**Status:** Draft for BA review; not approved for implementation  
**Date:** 24/11/2026  
**Sprint task:** WBS 2.03

**Adopted role update:** [Facilities/accommodation responsibilities](Sprint_2_Role_Responsibilities_Decision.md) supersede earlier actor assignments where they conflict. Accommodation Staff is one role, including profile approval, application policy and staff building assignments. Reconcile historical sources and implementation before delivery.

## 1 Overview

### 1.1 Purpose

Complete user administration while preserving the student self-registration and profile workflows already delivered in Sprint 1.

### 1.2 Scope

Staff provisioning, staff role changes, account status management, password administration, self-service Forgot password recovery by emailed reset link, and personal Google linking. Student registration, approval, profile corrections, search and history remain owned by their existing specifications. No administrator creation or bulk import of Student accounts.

### 1.3 Actors

System Administrator manages DMS accounts and staff roles through administrative functions. Accommodation Staff approves student profiles and assigns or removes Accommodation Staff building access. Housing Manager owns facilities and room/type configuration. System Administrator status alone grants no dormitory operational authority, including building-scope assignment. Students manage their permitted own data. Any signed-in account owner may link their own personal Google identity.

### 1.4 Sources and decision status

Primary references: Auth v0.4 §§4–7, 9–13; S1-F03 student specification and profiles.business.md; sprint plan WBS 2.03.

“Source” below means a requirement is present in an existing source, not a new approval of this draft. In a source conflict, use the confirmed decisions in the BA source guide and record the remaining conflict for BA resolution. New process IDs, state vocabulary and detailed workflow arrangements in this document are proposals unless explicitly attributed to an existing process. No technical contract, role grant or production readiness is implied.

- [Sprint plan](../../DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv)
- [Project charter v0.4](../HUST_Dormitory_Management_Project_Charter_v0.4.md)
- [Auth v0.4](Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md)
- [Room v0.4](HUST_Room_Management_Process_Specification_v0.4.md)
- [Current permission matrix](../access-control-matrix.md)
- [Student profile specification](../../../../specs/003-student-accounts/spec.md)
- [Student profile business guide](../../student/profiles.business.md)
- [Occupancy specification](../../../../specs/005-occupancy-read-access/spec.md)

### 1.5 Definitions and states

Account status is Active or Inactive. Student profile status is a separate approval state. Student and Staff classifications are immutable through normal operations. Staff may hold multiple staff roles; System Administrator does not automatically gain operational roles.

## 2 Business processes

### 2.1 Create staff account

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-01 |
| Primary actor | System Administrator |
| Trigger | A staff member needs access |
| Basis | Auth PR-AUTH-03, BR-AUTH-41, 43, 45, 47, 143, 144, 146, 202, 204. |

#### Preconditions

Administrator is authenticated and authorized.

#### Required information

Full name, unique email and one or more staff roles.

#### Main flow

1. Enter staff details and select roles.
2. Validate email against all accounts, including Inactive accounts; reject the Student role.
3. Create an Active Staff account with a system-generated temporary password.
4. Show the password once to the administrator and audit creation.
5. DMS emails the temporary password to the staff member's registered email address, as confirmed by the BA in §5.2.
6. The temporary password expires one hour after issuance. Require the staff member to change it at first sign-in; reject its use at or after expiry.

#### Alternative flows

Duplicate email, missing role or Student role: reject without creating an account. Unauthorized actor: deny.

If the temporary-password email fails or the password expires, the account owner requests a replacement email directly from DMS under §2.5. No manual administrator reissue is required. DMS generates and emails a new temporary password to the registered email address, immediately invalidates the previous one and starts a fresh one-hour validity period. The same recovery applies to administrator-reset temporary passwords.

#### Postconditions

An Active Staff account exists; credentials are not retained in audit entries.

### 2.2 Assign or revoke staff roles

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-02 |
| Primary actor | System Administrator |
| Trigger | Staff duties change |
| Basis | Auth PR-AUTH-06, BR-AUTH-30–35, 48–66. |

#### Preconditions

Target is a Staff account; administrator has role-management authority.

#### Required information

Target account, intended staff role set and mandatory reason for the change.

#### Main flow

1. Open the staff account and review current roles.
2. Select the intended roles and enter the required reason. Reject a missing or blank reason before changing roles.
3. Check account classification, valid role combinations and the last Active System Administrator safeguard.
4. Apply an actual change, invalidate the target account's sessions and audit old/new roles with the administrator's reason.
5. Require a fresh sign-in before using the changed permissions.

#### Alternative flows

Student/staff mixture or removing the last Active System Administrator: reject. Unchanged request: do not invalidate sessions.

#### Postconditions

Authorized role changes are recorded; old sessions cannot retain removed permissions.

### 2.3 Deactivate, reactivate or reset credentials

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-03 |
| Primary actor | System Administrator |
| Trigger | An account must be suspended, restored or recovered |
| Basis | Auth PR-AUTH-04, 05, 11; BR-AUTH-63, 64, 192. |

#### Preconditions

Administrator is authorized; selected operation is permitted for the target.

#### Required information

Target account, requested operation and mandatory reason for deactivation, reactivation or administrator password reset.

#### Main flow

1. Review the target account and relevant safeguards; enter the required reason. Reject a missing or blank reason before applying the operation.
2. For deactivation, preserve records and roles while invalidating all sessions, immediately invalidating every outstanding link issued for the account and blocking sign-in. This covers reset links and any other account-action links, without deleting historical issuance records. Reactivation does not restore invalidated links.
3. For reactivation, restore eligibility without creating a session or bypassing profile approval.
4. For password reset, generate a temporary password, show it once, invalidate target sessions and email it to the account owner's registered email address. It expires one hour after issuance. Require a password change at the next sign-in; reject the temporary password at or after expiry.
5. Audit the operation and its reason without the password.

#### Alternative flows

Last Active System Administrator deactivation: reject. Administrator resetting their own password through this operation: reject; use password change.

#### Postconditions

Account and credential state reflect the chosen operation; student and financial history remains.

### 2.4 Link personal Google identity

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-04 |
| Primary actor | Signed-in account owner |
| Trigger | Owner chooses an additional sign-in method |
| Basis | Auth PR-AUTH-12, BR-AUTH-177–180, 154–156. |

#### Preconditions

Owner has a valid DMS session and no conflicting existing link.

#### Required information

Google authentication result bound to the owner's linking request.

#### Main flow

1. Owner chooses Link Google from their profile.
2. Authenticate with Google and validate the returned identity and request integrity.
3. Check that neither the DMS account nor Google identity has a conflicting link.
4. Record the identity association and audit linking.
5. Allow subsequent Google sign-in under the same account eligibility checks as password sign-in.

#### Alternative flows

Google failure: leave the account unchanged. Identity already linked elsewhere, including to an Inactive account: reject. Do not match accounts by email.

#### Postconditions

At most one immutable Google identity is linked; no new DMS account is created.

### 2.5 Request a replacement temporary-password email

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-05 |
| Primary actor | Account owner |
| Trigger | The initial or administrator-reset temporary-password email failed, or the temporary password expired |
| Basis | BA correction recorded in §5.5 |

#### Preconditions

The request concerns an initial staff or administrator-reset temporary-password flow. The owner can request a replacement from the sign-in page without a signed-in session. At least 30 seconds must have elapsed since the initial temporary-password email request or the most recent accepted replacement request for that account. Other eligibility restrictions remain under ACC-Q05.

#### Required information

Registered email address entered on the sign-in page. The delivery destination remains that account's registered email address. Any additional request-verification controls remain under ACC-Q05.

#### Main flow

1. The account owner opens the replacement-email action on the sign-in page and enters their registered email address.
2. DMS checks eligibility and atomically enforces both the per-account 30-second interval and five-replacement-email rolling 24-hour cap on the server. Denial by either limit sends no email, issues no password and invalidates no existing password. Concurrent requests cannot bypass either limit. Only user-requested replacements count; initial staff-account and administrator-reset emails are excluded. Each accepted replacement request consumes one allowance unit even if delivery fails; denied requests do not consume allowance.
3. DMS generates a new temporary password and immediately invalidates the previous temporary password.
4. DMS emails the replacement to the registered email address. Its one-hour validity starts at issuance.
5. DMS counts the accepted request against the rolling allowance at acceptance time and starts a new 30-second cooldown even if email delivery fails. Failure does not refund allowance. The mandatory password-change requirement remains. No manual administrator action is required to reissue.

#### Alternative flows

If delivery fails again or the replacement expires, the owner may request another replacement under the same request controls. Recovery for an established permanent password uses the separate Forgot password process in section 2.8. The initial administrator reset remains administrator-controlled.

#### Postconditions

A replacement has been issued and emailed, the previous temporary password is invalid and the replacement has a fresh one-hour validity period. Request and delivery metadata can be audited without credentials; specific controls remain subject to ACC-Q05.

### 2.6 Browse and filter the staff administration directory

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-06 |
| Primary actor | System Administrator |
| Trigger | Administrator needs to find a staff account |
| Basis | Directory proposal reviewed by the BA; filtering refined in section 5.10 |

#### Preconditions

An authenticated System Administrator opens the staff administration directory.

#### Required information

Optional filters for every displayed column except ID. The proposed displayed business columns are full name, email, roles and account status. If ID is displayed, it has no filter. Adding any other displayed column requires a corresponding filter unless it is ID.

#### Main flow

1. Display the authorized staff directory with full name, email, roles and account status.
2. Let the administrator filter each displayed column except ID, including full name and email as well as roles and Active/Inactive status.
3. Match full name and email by partial text, ignoring case and Vietnamese accents. Roles and account status use selectable values. Combine filters across columns with AND and multiple selected values within a column with OR; display the matching staff accounts.
4. Let the administrator open a matching account for a separately authorized administration operation.

#### Alternative flows

No matches: display an empty result. A user without the System Administrator role cannot access this administration directory. Matching and combination semantics are confirmed in section 5.11.

#### Postconditions

Staff accounts can be found through any displayed non-ID column; browsing does not change account data or permissions.

### 2.7 Assign or remove Accommodation Staff building access

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-07 |
| Primary actor | Accommodation Staff |
| Trigger | An Accommodation Staff member's building responsibilities change |
| Basis | BA decision in section 5.12 |

#### Preconditions

The actor is an authenticated, authorized Accommodation Staff. The target account holds the Accommodation Staff role. Building assignment is an operational responsibility separate from assigning account roles.

#### Required information

Target Accommodation Staff account, buildings to assign or remove and a mandatory nonblank reason.

#### Main flow

1. Accommodation Staff opens the operational building-access management function. Show Accommodation Staff name, email, account status and assigned buildings, with filters on every displayed column except ID, then let the manager select an account.
2. Display the selected account's existing building assignments and eligible buildings.
3. Accommodation Staff selects building assignments to add or remove and enters the required reason. Reject a missing or blank reason before making changes.
4. Validate actor authority, target role and building references, then apply the assignments with immediate effect without changing the account's roles.
5. Audit the actor, time, previous/new assignments and reason. Keep staff signed in and enforce the updated scope on every subsequent request, including requests made through existing sessions. Removed building access must not remain usable through stale authorization data. Building-scope changes alone do not invalidate sessions.

#### Alternative flows

System Administrator without the Accommodation Staff role: deny the building-assignment operation. Missing target role or invalid building: reject. This process does not grant Accommodation Staffs access to the System Administrator-only staff administration directory; the operational function needs only the staff-selection information required for assignment.

#### Postconditions

Building assignments immediately reflect the Accommodation Staff's permitted changes and the audit includes the mandatory reason. Subsequent requests use the updated scope. Assignments constrain where Accommodation Staff may use granted operations, without granting account-administration privileges or changing historical records.

### 2.8 Recover a forgotten password by emailed reset link

#### Process definition

| Field | Value |
| --- | --- |
| Process ID | PR-S2-ACC-08 |
| Primary actor | Account owner unable to sign in |
| Trigger | Owner chooses Forgot password |
| Basis | BA scope decision in section 5.16 |

#### Preconditions

The owner need not be signed in or know the current password. Reset emails are sent only for eligible Active accounts. Unknown or Inactive accounts receive no reset email and the same public response as eligible accounts. Successful recovery supersedes any pending temporary password under section 5.22.

#### Required information

Registered email address for the request; emailed reset link and a new password meeting the existing password policy for completion.

#### Main flow

1. Owner chooses Forgot password on the sign-in page and enters their registered email address. The public acknowledgement for eligible, unknown and Inactive accounts is the same: "If this account is eligible, we've sent a password-reset link."
2. DMS checks request eligibility and uses the shared platform module to enforce a 30-second cooldown and a maximum of five accepted requests per account in a rolling 24-hour window. Its allowance and cooldown are separate from temporary-password replacements, as confirmed in section 5.17.
3. For an accepted eligible request, issue a reset link valid for one hour after issuance and immediately invalidate all earlier reset links for the same account, then email the new link. Count the accepted request even if delivery fails, applying the agreed accepted-request counting policy. Denied requests send no email, consume no allowance and do not invalidate an existing link.
4. Owner opens the link and chooses a new password satisfying the existing password policy.
5. DMS validates that the link is current, unexpired and unused before applying the new password. Consume the link atomically with the successful password change so it cannot be used twice, including through simultaneous submissions. Merely opening the link does not consume it or change the password.
6. On successful password reset, invalidate any pending temporary password and clear its mandatory password-change requirement, since the owner has chosen a new password. Invalidate all existing DMS sessions and require sign-in with the new password; do not automatically sign the owner in. Apply these credential-state changes together with link consumption and password update.
7. Record recovery metadata without passwords or link secrets and confirm the result to the owner.

#### Alternative flows

Expired, invalid, superseded, deactivation-invalidated or already-used link: refuse password change; owner may request another link subject to eligibility and both limits. Email failure: the accepted request remains counted and earlier links remain invalidated. Unknown or Inactive account: send no reset email, create no reset link and show the same acknowledgement as for an eligible account. Public response status/body must not distinguish those account cases. Rate-limit response details and other lifecycle controls still need technical refinement without disclosing account existence.

#### Postconditions

After successful completion, the owner has chosen a new password, the link has been consumed, any pending temporary password is invalidated, its forced-change requirement is cleared and all existing DMS sessions are invalidated. The owner must sign in with the new password, without another forced change arising from the superseded temporary password. Sending a reset link is distinct from administrator issuance of a temporary password and from authenticated password change. Requesting or opening a link alone does not change these credential or session states.

## 3 Business rules

Existing BR/PR identifiers retain their original owner and meaning. New BR-S2 identifiers below are local to this draft. Rows marked BA decision record the specific decisions in §5; other new rules remain proposals. The complete document is still under review, and these identifiers have not been added to the traceability registry.

| Status | Reference | Rule |
| --- | --- | --- |
| Source | BR-AUTH-183, 195; PR-AUTH-09, 10 | Student accounts originate only from self-registration; student services require profile approval. |
| Source | BR-AUTH-53–61 | Never combine Student and staff roles or change account classification through ordinary operations. |
| Source | S1-F03 business rules | Preserve approved profile correction, own-data access, archive and history behavior; do not reimplement these with conflicting rules. |
| BA decision, 24/11/2026 | BR-S2-ACC-01; §5.2 | DMS emails the initial temporary password to the newly created staff member's registered email address. First-sign-in password change remains required. |
| BA decision, 24/11/2026 | BR-S2-ACC-02; §5.3 | DMS emails administrator-reset temporary passwords to the account owner's registered email address. Session invalidation and required password change remain in effect. |
| BA decision, 24/11/2026 | BR-S2-ACC-03; §5.4 | Both initial staff and administrator-reset temporary passwords expire one hour after issuance and cannot be used at or after expiry. |
| BA decision, corrected in chat | BR-S2-ACC-04; §5.5 | After email failure or expiry in either case, the account owner requests a replacement email directly from DMS. DMS issues and emails a new temporary password without manual administrator reissue. The previous password becomes invalid immediately; the replacement expires one hour after issuance. |
| BA decision, confirmed in chat | BR-S2-ACC-05; §5.6 | A nonblank reason is mandatory for staff role changes, account deactivation, account reactivation and administrator password reset, and is recorded with the audited operation. |
| BA decision, confirmed in chat | BR-S2-ACC-06; §5.7 | Owners request replacement from the sign-in page using their registered email. Enforce at least 30 seconds between the initial email request and a replacement, and between successive accepted replacement requests for the same account. Reject early requests before changing credentials or sending email. |
| BA decision, confirmed in chat | BR-S2-ACC-07; section 5.8 | Limit temporary-password emails to five per account in any rolling 24-hour window alongside the 30-second cooldown; only user-requested replacements count, excluding initial staff-account and administrator-reset emails; each accepted replacement request counts even if delivery fails; denied requests do not count. |

## 4 Cross-process handoffs

**Confirmed Sprint 2 dependency:** [S2-PLAT-RL: shared platform rate limiting](Sprint_2_Platform_Rate_Limiting_Task.md). The BA requested a reusable platform rate-limiting module for this sprint. PR-S2-ACC-05 must use it to enforce the confirmed 30-second cooldown. The confirmed cap is five user-requested replacement emails per account in any rolling 24-hour window; enforce it alongside the cooldown.

Use the [Sprint 2 reading guide](Sprint_2_Business_Process_Specifications.md) for upstream and downstream ownership. All consumers must preserve the source record, its effective period and the viewer's permissions. Detailed timing, correction and failure policies remain subject to the decisions below.

## 5 BA decisions and remaining questions

### 5.1 Confirmed scope, 24/11/2026

The BA selected **"all 4"** in response to the proposed Sprint 2 scope: staff account creation, staff role changes, account administration screens for deactivation/reactivation/password reset, and personal Google account linking. All four are in scope for WBS 2.03. This confirms scope only; remaining process details and the full document are still under review.

### 5.2 Confirmed initial-password delivery, 24/11/2026

Asked how the administrator should hand the temporary password to the staff member, the BA answered **"Email them"**. DMS will email the initial temporary password to the staff member's registered email address. This adds email delivery to the existing Auth v0.4 creation flow; the existing one-time administrator display remains unchanged. This initial decision covers staff creation; reset delivery is confirmed in §5.3 and expiry in §5.4. User-requested replacement after email failure is confirmed in section 5.5.

### 5.3 Confirmed reset-password delivery, 24/11/2026

Asked whether temporary passwords generated by an administrator password reset should also be emailed to the account owner, the BA answered **"yes"**. DMS will email the reset temporary password to the account owner's registered email address. Existing session invalidation, one-time administrator display and required password change remain in effect. This is administrator-assisted recovery, not self-service password reset by email.

### 5.4 Confirmed temporary-password expiry, 24/11/2026

Asked how long temporary passwords should remain valid for staff creation and administrator reset, the BA answered **"1 hour, for both cases"**. Both expire one hour after issuance. At or after expiry, the temporary password cannot be used. The mandatory password change remains in effect. Issuance is the start of validity; email delivery does not start a new validity period. User-requested replacement is confirmed in section 5.5; automatic background email retries remain unspecified.

### 5.5 Confirmed reissue after email failure or expiry, 24/11/2026

The BA initially answered **"yes"** to replacement after email failure or expiry, then corrected the initiating actor: **"it should be the user asking for a new email, not the admin doing it manually"**. The account owner requests the replacement directly from DMS. DMS generates and emails a new temporary password, immediately invalidating the previous one and starting a fresh one-hour period. This applies to initial staff and administrator-reset temporary passwords. The mandatory password change remains. The initial administrator reset still requires administrator authorization; this decision concerns replacement of its temporary password. Automatic background email retries have not been selected.

### 5.6 Confirmed mandatory administrator reasons

The BA answered **"yes"** to requiring a reason for role changes, deactivation, reactivation and administrator password reset. Each operation requires a nonblank reason, retained in its audit record. This requirement does not impose an administrator reason on the account owner's replacement-email request.

### 5.7 Confirmed request entry and rate limit

The BA confirmed the sign-in-page action using the registered email address and added: **"rate limit this as well, and only allow to re-request at least 30 second after the initial request"**. The minimum interval is 30 seconds, beginning with the initial email request and applying again after each accepted replacement. Enforce it per account on the server so multiple tabs or simultaneous requests cannot bypass it. At exactly 30 seconds the cooldown condition is satisfied; other eligibility checks still apply. The daily cap is confirmed in section 5.8; additional network-based limits remain unspecified.

### 5.8 Confirmed rolling 24-hour email cap

The BA specified **"5 emails per account per day"** for temporary-password emails, replacing the earlier hourly proposal. Enforce the cap alongside the 30-second cooldown using the shared platform module. Denial by either limit must not send email, generate a password or invalidate the current temporary password. The BA subsequently selected **"rolling 24-hour"**. At request time, count events within the preceding 24 hours; events exactly 24 hours old no longer consume allowance. There is no midnight reset. The BA clarified **"replacements only"**: only user-requested replacement emails count toward this cap. The initial staff-account email and the email initially issued by an administrator password reset are excluded. These initial emails still start the 30-second cooldown. The BA confirmed that accepted replacement requests count even if email delivery fails; denied requests do not consume allowance.

### 5.9 Confirmed counting of failed deliveries

The BA answered **"yes"** to counting accepted replacement requests even if email delivery fails. Each accepted replacement request consumes one of the five per-account allowances at acceptance time and starts the 30-second cooldown. Delivery failure does not refund the allowance. Rejected requests consume no allowance and have no email or credential side effects. Initial staff-account and administrator-reset emails remain excluded. Both replacement flows share the same per-account allowance.

### 5.10 Staff directory filtering

In response to the proposed directory showing full name, email, roles and account status, with access restricted to System Administrators, the BA specified **"filter by every shown columns except Id"**. Provide a filter for every displayed non-ID column. This includes any additional columns subsequently added to the directory. ID, if displayed, is excluded from filtering. Matching and combined-filter semantics are confirmed in section 5.11.

### 5.11 Confirmed directory filter behavior

The BA answered **"agree"** to the proposed filter behavior: full name and email use partial matching that ignores case and Vietnamese accents; roles and status use selectable values; different column filters combine with AND, while multiple selected values within one column combine with OR. The rule that every displayed column except ID has a filter remains in effect.

### 5.12 Confirmed building-assignment authority

Asked who should assign or remove Accommodation Staff building access, the BA answered **"Housing manager. Administrator is strictly for administrative actions within the DMS"**. Housing Manager owns building-scope assignment and removal. System Administrator owns DMS administrative functions such as account and role management and receives no operational authority from that role alone. This preserves separately assigned roles: a person explicitly holding Housing Manager can act under that role, rather than under System Administrator privileges.

### 5.13 Confirmed building-change reasons and immediate effect

The BA answered **"yes"** to requiring a mandatory reason for building-access changes and applying them immediately so removed access cannot be used on subsequent requests. Both additions and removals require a nonblank reason retained in the audit. Existing sessions must use the updated scope on subsequent requests. The subsequent session decision is recorded in section 5.14.

### 5.14 Confirmed session behavior for building-scope changes

After clarification, the BA selected **"keep signed in"**. Building assignment additions and removals do not force sign-out or invalidate sessions. Updated building permissions apply to every subsequent request through existing sessions. This differs from actual account-role changes, which retain the existing Auth requirement to invalidate sessions.

### 5.15 Confirmed building-assignment screen

The BA answered **"yes"** to showing staff name, email, account status and assigned buildings on the Housing Manager's building-assignment screen, with filters on every displayed column except ID. This is the operational staff-selection screen, separate from the System Administrator-only account administration directory.

### 5.16 Confirmed self-service Forgot password scope

The BA answered **"yes"** to adding self-service Forgot password recovery to Sprint 2 using an emailed reset link with a one-hour expiry, a 30-second cooldown and five accepted requests per account in a rolling 24-hour window. This expands the release scope beyond the deferral in Auth v0.4, section 1.2 and BR-AUTH-194. The original source remains unchanged pending formal reconciliation; this specific scope decision is recorded here. Authenticated password change, administrator reset and temporary-password replacement remain distinct processes. Detailed recovery behavior remains under ACC-Q06.

### 5.17 Confirmed separate recovery rate limits

The BA selected **"separate"** when asked whether reset-link requests and temporary-password replacements should share an allowance or have separate limits. Maintain two independent per-account policies: Forgot password reset links, and user-requested temporary-password replacements. Each allows five accepted requests per rolling 24 hours and has its own 30-second cooldown. A request in one policy neither consumes allowance nor starts or extends the cooldown in the other. Initial staff-account and initial administrator-reset emails remain excluded from the replacement allowance but start that flow's cooldown. Initial and administrator-reset temporary-password replacements continue to share the replacement policy with each other. Accepted requests count even on delivery failure; denied requests do not count.

### 5.18 Confirmed reset-link lifecycle

The BA answered **"yes"** to single-use reset links and invalidating earlier reset links whenever a new link is issued. A successful password reset consumes its link. A newly issued link immediately supersedes all previous reset links for the same account, even if the new email fails delivery. A denied request issues no link and leaves existing link validity unchanged. Link consumption and password update must be atomic to prevent concurrent reuse. One-hour expiry remains in effect.

### 5.19 Confirmed sessions after successful self-service reset

The BA answered **"yes"** to invalidating all existing sessions after a successful Forgot password reset and requiring sign-in with the new password. DMS does not automatically sign the owner in after completion. This decision applies at successful password change, not merely when a reset email is requested or its link opened. It does not alter the separate decision to keep staff signed in after building-scope changes.

### 5.20 Confirmed recovery eligibility and public response

The BA answered **"yes"** to sending no reset email for unknown or Inactive accounts and showing the same message: **"If this account is eligible, we've sent a password-reset link."** Use this acknowledgement for eligible accounts as well, without exposing account existence or status through differing response status/body. These requests do not reactivate accounts or bypass other account restrictions. Handling rate-limit responses consistently with this privacy requirement remains a technical design concern.

### 5.21 Confirmed link invalidation on deactivation

The BA specified **"When an account becomes inactive, it should invalidate every link that has been issued"**. Transition to Inactive immediately invalidates every outstanding account-action link issued for that account, including all password-reset links. Preserve issuance and audit history; invalidation is not deletion. Previously issued links remain invalid after reactivation, even if their original expiry has not passed. Fresh links require a new eligible request. Link completion must not bypass deactivation through a concurrent request; validate authorization at the point of applying the action.

### 5.22 Confirmed recovery with a pending temporary password

The BA answered **"yes"** to invalidating the pending temporary password and clearing its forced-change requirement when the owner successfully completes Forgot password. The newly chosen password becomes the usable credential, all existing sessions are invalidated and fresh sign-in is required. Merely requesting or opening a reset link does not clear the requirement or invalidate the temporary password. Complete these changes atomically with password update and reset-link consumption; a concurrent replacement request must not restore a superseded temporary-password flow.

### 5.23 Adopted facilities/accommodation split

The BA selected **"Adopt the split, one accomodation"**. The [role responsibilities decision](Sprint_2_Role_Responsibilities_Decision.md) moves student profile approval and Accommodation Staff building assignment to the single Accommodation Staff role. Housing Manager owns facilities and room/type configuration. This supersedes the actor in sections 5.12 and 5.15 without changing the other confirmed building-access rules. No Accommodation Manager role is introduced. Earlier quoted decisions remain as history.

### 5.24 Building assignments for other staff only

On 24/11/2026, the BA answered **"only another staff"**. Accommodation Staff may change only another staff member's building assignments. Reject any attempt to add, remove or otherwise change their own building assignments. Mandatory reasons, audit history and immediate scope enforcement while keeping staff signed in remain unchanged. The BA then answered **"any building"**: Accommodation Staff may assign another Accommodation Staff member to any building, including buildings outside the actor's own assignments. Assignment authority does not itself grant operational access to student or residency records outside the actor's assigned buildings.

### 5.25 Remaining questions

These are questions, not selected defaults. A flow that depends on an unanswered question remains incomplete for implementation.

| ID | Decision needed | Affected area |
| --- | --- | --- |
| ACC-Q01 | Scope confirmed: all four areas are included. Remaining delivery reconciliation: identify which existing Sprint 1 account/profile screens are complete and which need completion under 2.03. | Sprint boundary and acceptance scope |
| ACC-Q02 | Resolved for the reviewed directory: full name, email, roles and account status; filter every displayed column except ID; partial text matching ignores case and Vietnamese accents; selectable role/status values; AND across columns and OR within a column. Mandatory administrator reasons are also confirmed. Any future displayed non-ID columns must have filters. | Administrative UI and operating procedure |
| ACC-Q03 | Superseding actor decision in section 5.23: Accommodation Staff assigns/removes Accommodation Staff building access, with a mandatory reason and immediate enforcement while keeping staff signed in. The operational screen shows staff name, email, account status and assigned buildings; every displayed column except ID has a filter. System Administrator gains no operational authority from that role alone. Section 5.24 confirms changes to other staff only; changes to own assignments are prohibited. The BA confirmed assignment of other staff to any building, including buildings outside the actor's own assignments; operational record access remains scoped. | Account roles versus operational record scope |
| ACC-Q04 | Resolved for user-requested replacement: email both kinds of password; expire after one hour; the owner requests a new email after failure or expiry; DMS invalidates the previous temporary password and starts a new hour without manual administrator reissue. See §§5.2–5.5. | Credential delivery and recovery |
| ACC-Q05 | Five user-requested replacement emails per account in a rolling 24-hour window and a 30-second cooldown are confirmed. Initial staff-account and administrator-reset emails are excluded from the five-email allowance. Accepted replacements count even on delivery failure; denied requests do not count. What additional verification, network limits and account-status restrictions apply? | Replacement-email request controls |
| ACC-Q06 | Resolved for the reviewed recovery behavior: separate rate limits; single-use links; earlier-link invalidation; all-session invalidation and fresh sign-in after success; common public acknowledgement with no email for unknown/Inactive accounts; permanent link invalidation on deactivation; successful recovery invalidates pending temporary passwords and clears their forced-change requirement. Remaining API and implementation details belong to technical refinement. | Self-service password recovery |

## 6 Review scenarios

These scenarios are review aids, not approved acceptance criteria. Cases that depend on an open policy need expected outcomes added after the decision.

- Creating a Student through the staff-account flow is refused.
- Removing the only Active System Administrator's administrator role is refused.
- A Google identity linked to an Inactive account cannot be linked to another account.
- Staff creation emails the initial temporary password to the staff member's registered email; first sign-in still requires a password change.
- Administrator reset emails the temporary password to the account owner, invalidates existing sessions and requires a password change at the next sign-in.
- For both issuance cases, a temporary password is rejected at exactly one hour after issuance and thereafter; email delivery does not extend its validity.
- The owner requests a replacement email after failure or expiry without manual administrator reissue; the old temporary password is rejected immediately and the replacement has a fresh one-hour validity period. This applies to both creation and reset.
- Role change, deactivation, reactivation and administrator reset with a missing or blank reason are refused. A permitted operation records the provided reason in its audit trail.
- A replacement request before 30 seconds is rejected without email or credential changes. At exactly 30 seconds it may proceed if otherwise eligible. An accepted replacement starts another 30-second cooldown; simultaneous requests cannot each issue a replacement.

- Once five counted replacement emails fall within the preceding 24 hours, further requests are denied without email or credential changes even after the cooldown. At exactly 24 hours after the oldest counted event, that event stops consuming allowance; the cooldown must still be satisfied. Midnight does not reset the count. Simultaneous requests cannot exceed the cap.

- An initial staff-account email or initial administrator-reset email consumes no replacement allowance, but starts the 30-second cooldown. Replacements for either flow share the same per-account rolling allowance.

- An accepted replacement whose email fails still consumes one allowance unit and starts the cooldown. Denied requests do not consume another unit; five accepted replacements exhaust the rolling allowance regardless of delivery outcome.

- Every displayed staff-directory column except ID has a usable filter. If an additional column is displayed later, it also has a filter unless it is ID.

- Filtering Active status together with Housing Manager or Finance Staff returns Active accounts holding either selected role. An unaccented name fragment matches the corresponding accented name regardless of case.

- Accommodation Staff may assign/remove another Accommodation Staff member's building access under the adopted role split. Reject changes to the actor's own assignments. An actor assigned only to Building A may assign another staff member to Building B; doing so does not give the actor operational access to Building B's student or residency records. System Administrator alone cannot do so. Building assignment changes do not change the target's account roles or grant the actor access to the administrative staff directory.

- Reject building-access changes with a missing or blank reason. After authorized Accommodation Staff removes a building, an Accommodation Staff request made through an existing session cannot use the removed scope. Preserve the previous/new assignments and reason in audit history.

- Building-access changes keep existing sessions valid while enforcing the new scope on subsequent requests. Actual account-role changes still invalidate sessions under Auth rules.

- The Accommodation Staff operational building-assignment screen shows staff name, email, account status and assigned buildings, with a filter for every displayed column except ID; it does not grant access to the administrative directory.

- Forgot password uses an emailed link rather than emailing a permanent password; the link expires after one hour. Verify the 30-second cooldown and five accepted requests per rolling 24 hours. Expired links cannot change passwords. Verify the lifecycle decisions recorded in sections 5.18 through 5.22.

- Exhausting the five-request allowance or starting a cooldown for Forgot password does not consume or delay the temporary-password replacement policy, and vice versa. Verify both are isolated per account and cannot bypass their own limits through concurrent requests.

- A consumed reset link cannot change the password again. Issuing a new reset link invalidates earlier ones, even on email delivery failure; a denied request leaves the existing link unchanged. Two concurrent submissions of one valid link cannot both change the password.

- Successful Forgot password completion invalidates every existing DMS session and requires sign-in with the new password. Merely requesting or opening a reset link does not sign out existing sessions.

- Eligible, unknown and Inactive accounts receive the same public Forgot password acknowledgement; unknown/Inactive accounts receive no email or reset link. Response status/body must not reveal which account case applies.

- Issue several account-action links, deactivate the account and verify that none can complete an action. Reactivating the account must not restore any old link. Verify reset-versus-deactivation concurrency cannot allow a link to bypass the Inactive restriction.

- Complete Forgot password while an initial or administrator-reset temporary password is pending: the temporary password stops working, its forced-change requirement is cleared and all sessions are invalidated. Fresh sign-in with the chosen password must not require another change for the superseded temporary password. A failed reset leaves those states unchanged. Verify concurrent replacement cannot restore the old flow after successful recovery.

## 7 Revision history

| Version | Date | Change |
| --- | --- | --- |
| 0.1 | 24/11/2026 | Initial WBS 2.03 business process draft, retaining existing source rules and listing unresolved decisions. |

