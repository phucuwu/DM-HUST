# S2-F12 — Account, profile and user administration, with shared rate limiting (backend)

**Feature branch** `docs/s2-f12-spec` · **Created** 2026-12-06 · **Revised** 2026-12-24 (revision 6: AC labels synced with `docs/traceability/registry.json`) · **Feature directory** `specs/012-s2-account-administration/` · **Status** per the registry on 2026-12-24: 49 ACs `implemented`, 1 `in_progress` (012-02), and 2 `ready` (009-02, 009-03, not yet in the registry)

**Input**: WBS 2.03, "Implement student accounts, profiles and admin user management", as refined by the Account, Profile and User Administration BSP v0.2; and S2-PLAT-RL, the shared platform rate-limiting task the BA added to Sprint 2. This assignment covers the backend only.

**Owner** A. The lead's Sprint 2 assignment gives A WBS 2.03 with S2-PLAT-RL as S2-F12 in this folder, and 2.08 as S2-F17. The record of that assignment is `backend/docs/reviews/sprint2/02-approval-record-s2-f14.md`, item L-1. It is on branch `docs/s2-f05-spec` and not yet on `main`, so it is cited here by path only.

Sprint 1 delivered student self-registration, sign-in, sessions, own password change, profile submission and review, and administrator deactivation, reactivation and password reset. This feature completes user administration around that baseline:

- staff accounts created by an administrator, with emailed temporary passwords that expire after one hour;
- staff role changes;
- mandatory reasons on administrator actions;
- owner-requested replacement of a temporary password, after the owner confirms their inbox;
- self-service Forgot password by emailed reset link;
- personal Google linking and Google sign-in;
- a staff directory for administrators;
- building-access management by Accommodation Staff.

It also moves profile review to Accommodation Staff, and publishes the student facts that 2.04, 2.05 and 2.06 consume. A shared platform rate limiter enforces the recovery limits.

## Approval status

Seven records are distinct, and all seven exist.

| Approval | Status | Evidence |
| --- | --- | --- |
| **BA approval of the business process** (account BSP v0.2, ACC-Q01 to ACC-Q06, sections 5.1 to 5.26) | CONFIRMED DECISION, 29/11/2026 | [ACC] `### 5.26 Approval and implementation refinement`; [S2] `## Approval record` |
| **Sprint 2 scope of S2-PLAT-RL** | CONFIRMED by the BA; technical design, estimate and assignment open | [RL] `## Decision record` |
| **Adopted role split** (Accommodation Staff owns profile approval and building assignments) | CONFIRMED DECISION | [ROLES] `## Decision` |
| **Answers to the S2-F12 question sheet** (PO-1 to PO-3, BA-1, L-1 to L-7, K-1, K-2, AR-1, F-1, F-2; A's answers to D) | RELAYED by the user on 2026-12-06 with the message "đã chốt". PO-1 is signed "PO - 2026 - 12 - 06"; L-5 and L-6 "tôi - A"; F-2 by the frontend lead; the others carry no answerer. X-1 to X-4 (B, C, D) are unanswered | [DEC12] `## Effect` |
| **Round-2 answers** (X-1 to X-4, L-1 to L-5, O-1, AR-1, BR-1, PO-1, K-1) | RELAYED by the user on 2026-12-06 and confirmed by the user as confirmed by each role ("Từng người đã thực sự xác nhận nội dung này"); answerers named by the lead's role letters | [DEC13] `## Effect` |
| **Architect's design gate** (AR-2 to AR-8) | RELAYED by the user on 2026-12-06 ("kiến trúc sư đã chốt"); no name. G2 OPEN for S1, S3 and the design direction of S4 to S10; G6 not applicable to S1, OPEN for `rate_limit_event`; no P0/P1 finding | [DEC14] `## Effect`; `backend/docs/reviews/sprint2/04-design-gate.md` |
| **Approval of this implementation specification** (US/AC wording, scope, contracts) | **Accepted by the PO** ([DEC12] PO-1 for revision 1; [DEC13] PO-1 for 008-07). The BR owner confirmed the cited draft BRs ([DEC13] BR-1). Revision 3 has 52 ACs: 50 `ready` and 2 `blocked` (009-01, 012-01: the catalog change, OPEN-01, is not delivered) | [DEC12] `### PO-1 accepted acceptance criteria`; [DEC13] `### PO-1 accepted AC 008-07` |

BA approval of the process does not make an AC `ready`. Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification; here that decision is [DEC12] PO-1.

## Assignment scope (backend only)

In scope: observable server behavior. That means commands, queries, authorization, persistence invariants, concurrency, time boundaries, credential and link lifecycles, emails sent by the server, audit, the contracts other modules consume, and the platform rate limiter. All of it is verified through backend tests and OpenAPI.

Out of scope:

- screens, frontend code, mocks, frontend tests and frontend ACs. [Handoff and gap list](#handoff-and-gap-list-outside-this-assignment) records the UI-dependent needs;
- 2.08 notifications and reports, a separate feature of A (S2-F17);
- student self-registration, profile submission, corrections, search and history, which keep their Sprint 1 specifications;
- administrator creation of Student accounts and bulk import, which the BSP excludes.

Existing agreed HTTP contracts stay compatible unless a reviewed revision changes them (OPEN-05).

**Personas:**

- System Administrator: staff accounts, roles, account status, administrator reset and the staff directory.
- Accommodation Staff: profile review and other staff members' building access.
- Account owner: recovery, Google linking and Google sign-in.
- Student: own supporting files.
- Denied callers: Housing Manager, Finance Staff and Maintenance Staff without the granting role.

[ACC] `### 1.3 Actors` · [ROLES] `## Decision`

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [ACC] Account, Profile and User Administration BSP v0.2 | AUTHORITATIVE for PR-S2-ACC-01 to 08; ACC-Q01 to Q06 and sections 5.1 to 5.26 are CONFIRMED DECISIONS | Primary source |
| [RL] S2-PLAT-RL task | CONFIRMED scope; its completion criteria are proposals for technical refinement | Rate-limiter behavior |
| [S2] Sprint 2 overview, [ROLES] role decision | CONFIRMED DECISION | Role split, handoffs, deferrals |
| [AUTH4] Auth v0.4 | AUTHORITATIVE identity source, overridden by later Sprint 2 decisions within their scope | PR-AUTH-03 to 06, 11, 12 and their BRs |
| [MATRIX] access-control matrix (Sprint 2 update, 2026-12-02) | CONFIRMED DECISION (owner) | Operation grants |
| [APP] Accommodation Applications BSP v0.1 | AUTHORITATIVE for 2.04; owned by B | The 2.03 to 2.04 handoff: eligibility and profile evidence |
| [RECON] Sprint 2 source reconciliation | CONFIRMED (lead, PR #43) | Downstream changes and open refinement |
| [F02], [F03] Sprint 1 identity and student specifications | Sprint 1 artifacts | Baseline and impact analysis only; never rewritten here |
| [APPS] B's 2.04 implementation specification | PROPOSAL (B) | B's requests C-01 and C-02 to A |
| [DEC12] S2-F12 decision record, 2026-12-06 | RELAYED DECISIONS; PO-1 by the PO; L-5, L-6 by A; F-2 by the frontend lead; others unnamed | PO-1 to PO-3, BA-1, L-1 to L-7, K-1, K-2, AR-1, F-1, F-2 |
| [DEC13] S2-F12 round-2 decision record, 2026-12-06 | RELAYED DECISIONS, confirmed by role (lead's role letters) | Consumer reviews X-1 to X-4; L-1 to L-5; O-1; AR-1 (G2 not passed); BR-1; PO-1; K-1 |
| [DEC14] S2-F12 architect's gate record, 2026-12-06 | RELAYED DECISIONS (architect), no name | AR-2 to AR-8 |

The account BSP defines local rules BR-S2-ACC-01 to 07. They are not registered, and the checker rejects `BR-S2-` IDs until the lead's pattern change is delivered (OPEN-10). ACs therefore cite them by literal locator, with basis `DECISION` and a basis note. The Auth v0.4 rules BR-AUTH-177 to 180, 187, 192, 193, 202 and 204 were missing from the registry; A registered them ([DEC12] L-6), and the ACs that apply them list them. The BR owner confirmed all 21 draft BRs these ACs cite ([DEC13] BR-1). Twelve are `confirmed` in the registry; the nine mapped only to S2-F12 ACs change to `confirmed` when the delta is applied, because the checker refuses a confirmed BR that no AC uses. No BR is invented.

## User Scenarios & Testing

Each AC lists its basis, BR IDs, kind, blockers and sources. A source is cited as `[KEY] literal locator`. The key resolves to a repository path in [Source keys](#source-keys), and the locator occurs verbatim in that file. Kinds follow the registry: `positive`, `negative`, `security`, `boundary`, `concurrency`.

### US-S2-F12-001 — Create a staff account with an emailed temporary password (P1)

A System Administrator gives a new staff member access. The staff member receives a temporary password by email and must change it at first sign-in, within one hour of issuance.

- **Persona:** System Administrator
- **Preconditions:** A signed-in System Administrator.
- **Postconditions:** An Active Staff account with the selected roles and a temporary password that expires one hour after issuance; an audit entry without the password.
- **Independent test:** Create an account with Finance Staff; the response shows the password once and an email reaches the address. Sign in with it after 59 minutes (only password change allowed), then try again after 60 minutes (refused).
- **Sources:** [ACC] `### 2.1 Create staff account` · [AUTH4] `## 4 PR-AUTH-03: Staff account provisioning (planned for Sprint 2)` · [MATRIX] `| Create/administer staff accounts and assign staff roles |` · [WBS] `2,2.03,`

#### AC-S2-F12-001-01 · Create an Active staff account · `implemented`

Given a System Administrator, a full name, an email that no account uses (compared ignoring letter case, Inactive accounts included) and one or more staff roles without the Student role, when the administrator creates the account, then an Active Staff account exists with exactly those roles and a system-generated temporary password. The password is returned once in the response and never again, and the creation is audited without the password.

- **Basis:** BR · **BR:** BR-AUTH-41, BR-AUTH-43, BR-AUTH-45, BR-AUTH-47, BR-AUTH-143, BR-AUTH-146, BR-AUTH-202, BR-AUTH-204 · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `### 2.1 Create staff account` · [AUTH4] `| BR-AUTH-202 |` · [AUTH4] `| BR-AUTH-204 |` · [MATRIX] `| Create/administer staff accounts and assign staff roles |`

#### AC-S2-F12-001-02 · Refuse an invalid or duplicate staff account · `implemented`

Given an email already used by any account, including an Inactive one or one that differs only in letter case, or a missing full name or email, or no staff role, or the Student role among the roles, when the administrator creates the account, then it is refused, no account is created and no email is sent.

- **Basis:** BR · **BR:** BR-AUTH-43, BR-AUTH-53, BR-AUTH-143, BR-AUTH-144, BR-AUTH-146 · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `Duplicate email, missing role or Student role: reject without creating an account.` · [AUTH4] `| BR-AUTH-144 |` · [ACC] `- Creating a Student through the staff-account flow is refused.`

#### AC-S2-F12-001-03 · Email the initial temporary password · `implemented`

Given a staff account whose creation has committed, then DMS sends its temporary password to the account's registered email address. A failed delivery does not undo the creation. It is recorded without the password, and the owner recovers through US-S2-F12-004.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision BR-S2-ACC-01 (account BSP §5.2). The BR-S2- ID is not registered (OPEN-10).
- **Sources:** [ACC] `BR-S2-ACC-01; §5.2` · [ACC] `### 5.2 Confirmed initial-password delivery` · [ACC] `If the temporary-password email fails or the password expires, the account owner requests a replacement email directly from DMS under §2.5.`

#### AC-S2-F12-001-04 · Expire a temporary password one hour after issuance · `implemented`

Given a temporary password issued at instant T by staff creation, administrator reset or replacement, when the owner signs in with it before T + 1 hour, then a session is created that may only change the password or sign out. At exactly T + 1 hour or later the sign-in is refused, no session is created and the account is unchanged. The time of email delivery never moves T.

- **Basis:** DECISION · **BR:** BR-AUTH-193 · **Kind:** boundary
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision BR-S2-ACC-03 (account BSP §5.4), not registered (OPEN-10), with Auth BR-AUTH-193.
- **Sources:** [ACC] `BR-S2-ACC-03; §5.4` · [ACC] `### 5.4 Confirmed temporary-password expiry` · [AUTH4] `| BR-AUTH-193 |`

---

### US-S2-F12-002 — Change a staff account's roles with a reason (P1)

A System Administrator changes a staff member's roles when duties change. Old sessions cannot keep removed permissions.

- **Persona:** System Administrator
- **Preconditions:** A signed-in System Administrator; a Staff account as target.
- **Postconditions:** The intended roles; every session of the target invalidated after an actual change; an audit entry with the old roles, the new roles and the reason.
- **Independent test:** Remove Finance Staff from an account with two open sessions; both are refused on their next request, and a new sign-in works with the new roles.
- **Sources:** [ACC] `### 2.2 Assign or revoke staff roles` · [AUTH4] `## 7 PR-AUTH-06: Role assignment and revocation (planned for Sprint 2)` · [MATRIX] `| Create/administer staff accounts and assign staff roles |`

#### AC-S2-F12-002-01 · Apply an actual role change and end the target's sessions · `implemented`

Given a Staff account, an intended set of one or more staff roles that differs from its current set, and a nonblank reason, when a System Administrator applies it, then the account holds exactly the intended roles. Every session of the account is invalidated in the same transaction, and each of those sessions is refused as unauthenticated on its next request. The audit records the previous roles, the new roles, the actor, the time and the reason.

- **Basis:** BR · **BR:** BR-AUTH-30, BR-AUTH-31, BR-AUTH-32, BR-AUTH-33, BR-AUTH-35, BR-AUTH-48, BR-AUTH-54 · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `### 2.2 Assign or revoke staff roles` · [AUTH4] `| BR-AUTH-31 |` · [AUTH4] `| BR-AUTH-35 |`

#### AC-S2-F12-002-02 · Refuse a role change without a reason · `implemented`

Given a missing or blank reason, when a System Administrator applies a role change, then it is refused before anything changes; roles and sessions stay as they were.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision BR-S2-ACC-05 (account BSP §5.6), not registered (OPEN-10).
- **Sources:** [ACC] `BR-S2-ACC-05; §5.6` · [ACC] `### 5.6 Confirmed mandatory administrator reasons`

#### AC-S2-F12-002-03 · Refuse an invalid role set · `implemented`

Given a Student account as target, an empty role set, a set that contains the Student role, a duplicated role or a role that does not exist, when a System Administrator applies it, then it is refused and the account is unchanged.

- **Basis:** BR · **BR:** BR-AUTH-51, BR-AUTH-53, BR-AUTH-55, BR-AUTH-56, BR-AUTH-59, BR-AUTH-60, BR-AUTH-61 · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [AUTH4] `| BR-AUTH-61 |` · [ACC] `Student/staff mixture or removing the last Active System Administrator: reject.`

#### AC-S2-F12-002-04 · Keep at least one Active System Administrator · `implemented`

Given the only Active System Administrator, when its System Administrator role is removed, also by itself, then the change is refused. Given two Active System Administrators, when both lose the role at the same moment, or one loses it while the other is deactivated, then at most one change commits and one Active System Administrator remains. Proven by a concurrent test. An administrator may change their own roles when these constraints hold.

- **Basis:** BR · **BR:** BR-AUTH-63, BR-AUTH-65, BR-AUTH-66, BR-AUTH-67 · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [AUTH4] `| BR-AUTH-65 |` · [AUTH4] `| BR-AUTH-67 |` · [ACC] `- Removing the only Active System Administrator's administrator role is refused.`

#### AC-S2-F12-002-05 · Change nothing for an unchanged role set · `implemented`

Given an intended role set equal to the current set, when a System Administrator applies it, then nothing changes, no session is invalidated and no role change is recorded.

- **Basis:** BR · **BR:** BR-AUTH-31 · **Kind:** boundary
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `Unchanged request: do not invalidate sessions.`

---

### US-S2-F12-003 — Deactivate, reactivate or reset another account's password, with a reason (P1)

The Sprint 1 administrator operations gain a mandatory reason. An administrator reset is emailed and expires. Deactivation also ends every outstanding account-action link.

- **Persona:** System Administrator
- **Preconditions:** A signed-in System Administrator; a Student or Staff account as target.
- **Postconditions:** The Sprint 1 outcome of each operation, its reason in the audit, an emailed reset password, and no usable link on a deactivated account.
- **Independent test:** Deactivate an account that holds a reset link and a replacement confirmation link; neither link works, also after reactivation.
- **Sources:** [ACC] `### 2.3 Deactivate, reactivate or reset credentials` · [MATRIX] `| Deactivate/reactivate accounts or reset another account's password |` · [ACC] `| ACC-Q01 |`

#### AC-S2-F12-003-01 · Require a reason for deactivation, reactivation and administrator reset · `implemented`

Given any Student or Staff account, when a System Administrator deactivates it, reactivates it or resets its password with a missing or blank reason, then the operation is refused before anything changes. With a nonblank reason, it proceeds under its Sprint 1 rules, and its audit entry records the reason.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision BR-S2-ACC-05 (account BSP §5.6) and ACC-Q01 ("required reasons on student account actions"). It adds a reason to operations whose other rules are registered under Sprint 1.
- **Sources:** [ACC] `BR-S2-ACC-05; §5.6` · [ACC] `### 2.3 Deactivate, reactivate or reset credentials` · [ACC] `| ACC-Q01 |`

#### AC-S2-F12-003-02 · Email an administrator-reset temporary password · `implemented`

Given an administrator reset of another account, when it commits, then:

- the temporary password is returned once;
- every session of the account is invalidated;
- the password must be changed at the next sign-in;
- it expires one hour after issuance (AC-S2-F12-001-04);
- DMS emails it to the account's registered address.

A failed delivery leaves the reset in place and is recorded without the password.

- **Basis:** DECISION · **BR:** BR-AUTH-192 · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions BR-S2-ACC-02 and BR-S2-ACC-03 (account BSP §5.3 and §5.4) on top of Auth BR-AUTH-192.
- **Sources:** [ACC] `BR-S2-ACC-02; §5.3` · [ACC] `### 5.3 Confirmed reset-password delivery` · [AUTH4] `| BR-AUTH-192 |`

#### AC-S2-F12-003-03 · End every outstanding account-action link on deactivation · `implemented`

Given an account with outstanding reset links and replacement confirmation links, when it is deactivated, then in the same transaction every one of those links stops working, and the record that each was issued is kept. After reactivation none of them works again, even before its original expiry.

- **Basis:** DECISION · **BR:** BR-AUTH-26 · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of account BSP §5.21, which extends BR-AUTH-26 (deactivation invalidates sessions) to account-action links. No BR ID covers links.
- **Sources:** [ACC] `### 5.21 Confirmed link invalidation on deactivation` · [ACC] `- Issue several account-action links, deactivate the account and verify that none can complete an action.`

#### AC-S2-F12-003-04 · Never complete a link action on a deactivated account · `implemented`

Given a valid reset link or confirmation link, when it is completed at the same moment as the account is deactivated, then one of two orders occurs:

- the completion commits first, and the deactivation then ends the account's sessions and links;
- the deactivation commits first, and the completion is refused with nothing changed.

Proven by a concurrent test.

- **Basis:** DECISION · **BR:** BR-AUTH-27 · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of account BSP §5.21; BR-AUTH-27 (Inactive accounts get no new session) holds throughout.
- **Sources:** [ACC] `Link completion must not bypass deactivation through a concurrent request; validate authorization at the point of applying the action.` · [ACC] `Verify reset-versus-deactivation concurrency cannot allow a link to bypass the Inactive restriction.`

---

### US-S2-F12-004 — Replace a temporary password through inbox confirmation (P2)

An owner whose temporary-password email failed, or whose temporary password expired, asks DMS for a new one from the sign-in page. DMS first confirms the inbox, so an email address alone can never invalidate someone's credential.

- **Persona:** Account owner (not signed in)
- **Preconditions:** None for the request; the confirmation link for the confirmation.
- **Postconditions:** After confirmation: a new temporary password emailed, the previous one invalid, a fresh one-hour validity, the forced change kept. Before confirmation: no credential change.
- **Independent test:** An expired temporary password; a request sends a confirmation link; the old password still has its old validity; confirmation emails a new password; the old one no longer works.
- **Sources:** [ACC] `### 2.5 Request a replacement temporary-password email` · [ACC] `| ACC-Q05 |` · [RL] `## First consumer's confirmed policy`

#### AC-S2-F12-004-01 · Answer every replacement request the same way · `implemented`

Given any submitted email, when a replacement is requested, then the response status and body are identical whether the email is unknown, belongs to an Inactive account, belongs to an account with no pending temporary-password flow, or is eligible.

- **Eligible** means an Active account whose initial or administrator-reset temporary password has not yet been replaced by a password the owner chose. An expired temporary password still counts.
- Only an eligible request that passes both limits (AC-S2-F12-004-03, 004-04) sends a confirmation link to the registered address.
- The current temporary password keeps its validity until confirmation.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision ACC-Q05 (account BSP §2.5 and §5.25). No BR ID exists.
- **Sources:** [ACC] `### 2.5 Request a replacement temporary-password email` · [ACC] `| ACC-Q05 |` · [ACC] `For unknown, Inactive or ineligible accounts, send no replacement-flow email and use the common acknowledgement.`

#### AC-S2-F12-004-02 · Issue the replacement only after inbox confirmation · `implemented`

Given a current, unexpired and unused confirmation link, when the owner confirms, then DMS first rechecks that the account is Active and the flow is still pending. It then consumes the link, issues a new temporary password, invalidates the previous one at that instant, emails the new one and starts its one-hour validity; the forced change remains. Two simultaneous confirmations of one link issue one password.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions BR-S2-ACC-04 (account BSP §5.5) and ACC-Q05. Not registered (OPEN-10).
- **Sources:** [ACC] `BR-S2-ACC-04; §5.5` · [ACC] `4. After confirmation, recheck account eligibility and the pending credential flow, then issue and email the replacement temporary password.`

#### AC-S2-F12-004-03 · Enforce the 30-second replacement cooldown · `implemented`

Given an initial staff email or administrator-reset email sent at T, or an accepted replacement request at T, when another replacement request for the same account arrives before T + 30 seconds, then it is denied with no email, no link and no credential change. At exactly T + 30 seconds it is accepted if otherwise eligible. Of two simultaneous requests, at most one is accepted.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision BR-S2-ACC-06 (account BSP §5.7), not registered.
- **Sources:** [ACC] `BR-S2-ACC-06; §5.7` · [ACC] `### 5.7 Confirmed request entry and rate limit`

#### AC-S2-F12-004-04 · Cap accepted replacement requests at five per rolling 24 hours · `implemented`

Given five accepted replacement requests for an account within the preceding 24 hours, when another arrives after the cooldown, then it is denied with no side effect. Once the oldest counted request is exactly 24 hours old, it no longer counts.

- Accepted requests count even when delivery fails.
- Denied requests, initial staff emails and administrator-reset emails do not count.
- Replacements of initial and of administrator-reset passwords share one allowance.
- Midnight resets nothing, and concurrent requests never exceed the cap.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions BR-S2-ACC-07 and account BSP §5.8 and §5.9, not registered.
- **Sources:** [ACC] `BR-S2-ACC-07; section 5.8` · [ACC] `### 5.9 Confirmed counting of failed deliveries`

#### AC-S2-F12-004-05 · Refuse a confirmation that would restore an ended flow · `implemented`

Given a confirmation link that has expired or was already used, or whose account was deactivated, or whose pending flow ended through a completed Forgot password or a password change, when it is confirmed, then it is refused and no credential changes.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.21 and §5.22 with ACC-Q05. The link lasts one hour, and a newer link or a new temporary password ends it ([DEC12] K-2, P-03).
- **Sources:** [ACC] `A completed Forgot password or deactivation prevents an outstanding confirmation from restoring a superseded temporary-password flow.` · [ACC] `### 5.22 Confirmed recovery with a pending temporary password`

#### AC-S2-F12-004-06 · Protect both stages per source address · `implemented`

Given requests or confirmations from one source address beyond the configured per-address threshold, when another arrives, then it is denied with HTTP 429 and a retry time, and no email, link or credential change happens, whatever the account.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision ACC-Q05 requires per-IP protection. Threshold: 20 requests per address per 15 minutes on each recovery endpoint, configurable ([DEC12] K-2).
- **Sources:** [ACC] `Apply per-IP protection and shared platform limits to the request and confirmation stages, including confirmation-email sends.`

---

### US-S2-F12-005 — Recover a forgotten password by emailed reset link (P1)

An owner who cannot sign in requests a reset link and chooses a new password. The link is single-use and expires after one hour; completion signs out every session.

- **Persona:** Account owner (not signed in)
- **Preconditions:** None for the request; a current link for the completion.
- **Postconditions:** A new password, a consumed link, any pending temporary password ended, and every session invalidated, with no automatic sign-in.
- **Independent test:** Request twice 31 seconds apart; only the second link works; completing it signs out two open sessions; the link fails on reuse.
- **Sources:** [ACC] `### 2.8 Recover a forgotten password by emailed reset link` · [ACC] `| ACC-Q06 |` · [AUTH4] `| BR-AUTH-194 |`

#### AC-S2-F12-005-01 · Send a reset link only to an eligible account, with one public answer · `implemented`

Given any submitted email, when Forgot password is requested, then the response status and body are the same for eligible, unknown and Inactive accounts. Only an Active account that passes both limits gets a link. The link is valid for one hour from issuance. Issuing it immediately invalidates every earlier reset link of the account, even if its delivery fails. Unknown and Inactive accounts get no email and no link.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.16, §5.18 and §5.20; they expand the scope deferred by BR-AUTH-194.
- **Sources:** [ACC] `### 5.20 Confirmed recovery eligibility and public response` · [ACC] `### 5.18 Confirmed reset-link lifecycle` · [ACC] `### 5.16 Confirmed self-service Forgot password scope`

#### AC-S2-F12-005-02 · Apply the reset-link cooldown and cap, independently of replacements · `implemented`

Given an accepted Forgot password request at T, when another arrives before T + 30 seconds, then it is denied. Five accepted requests within the preceding rolling 24 hours deny further ones until the oldest is exactly 24 hours old.

- Denied requests send nothing, consume nothing and leave the existing link valid.
- Accepted requests count even if delivery fails.
- These counters and cooldowns are separate from the replacement policy: exhausting one never denies or delays the other.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of account BSP §5.17. No BR ID exists.
- **Sources:** [ACC] `### 5.17 Confirmed separate recovery rate limits` · [ACC] `- Exhausting the five-request allowance or starting a cooldown for Forgot password does not consume or delay the temporary-password replacement policy, and vice versa.`

#### AC-S2-F12-005-03 · Complete a reset atomically · `implemented`

Given a current, unexpired and unused link and a new password that meets the password policy, when it is submitted, then in one transaction:

- the password is replaced and the link is consumed;
- any pending temporary password is invalidated and its forced change cleared;
- every session of the account is invalidated.

The owner is not signed in. Two simultaneous submissions of one link change the password once.

- **Basis:** DECISION · **BR:** BR-AUTH-187 · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.18, §5.19 and §5.22. The password policy is Auth BR-AUTH-187.
- **Sources:** [ACC] `5. DMS validates that the link is current, unexpired and unused before applying the new password.` · [ACC] `### 5.19 Confirmed sessions after successful self-service reset` · [AUTH4] `| BR-AUTH-187 |`

#### AC-S2-F12-005-04 · Refuse an unusable link without changing anything · `implemented`

Given a link that is expired, unknown, superseded, invalidated by deactivation or already used, or a new password that fails the policy, when it is submitted, then it is refused. The password, the temporary-password state, the sessions and every other link stay unchanged. Checking a link without submitting a password changes nothing.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.18 and §5.21.
- **Sources:** [ACC] `Expired, invalid, superseded, deactivation-invalidated or already-used link: refuse password change` · [ACC] `Merely opening the link does not consume it or change the password.`

#### AC-S2-F12-005-05 · Leave no forced change after a reset that superseded a temporary password · `implemented`

Given a reset completed while a temporary password was pending, when the owner signs in with the new password, then no password change is required, and the superseded temporary password no longer signs in.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of account BSP §5.22.
- **Sources:** [ACC] `Fresh sign-in with the chosen password must not require another change for the superseded temporary password.`

---

### US-S2-F12-006 — Link a personal Google identity and sign in with it (P3)

A signed-in owner links their own Google identity and can then sign in with Google under the same rules as password sign-in.

- **Persona:** Account owner (signed in to link; not signed in to use Google sign-in)
- **Preconditions:** A valid DMS session for linking; a linked identity for Google sign-in.
- **Postconditions:** At most one immutable Google identity per account; no account ever created by Google.
- **Independent test:** Link from a session; sign out; sign in with Google; deactivate the account; Google sign-in is refused and the identity cannot be linked elsewhere.
- **Sources:** [ACC] `### 2.4 Link personal Google identity` · [AUTH4] `## 12 PR-AUTH-12: Linking a personal Google account (planned for Sprint 2)`

#### AC-S2-F12-006-01 · Link a Google identity from the owner's session · `implemented`

Given a signed-in account with no linked identity, when the owner completes a Google authentication bound to that linking request, and DMS validates its issuer, audience, signature, expiry and request integrity, then the identity, by issuer and subject, is linked to the account. The Google email plays no part. The link is audited, and no account is created.

- **Basis:** BR · **BR:** BR-AUTH-154, BR-AUTH-155, BR-AUTH-177 · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `### 2.4 Link personal Google identity` · [AUTH4] `| BR-AUTH-177 |` · [AUTH4] `### 12.1 Main flow`

#### AC-S2-F12-006-02 · Refuse a conflicting link and offer no removal · `implemented`

Given an account that already has a linked identity, or a Google identity already linked to any account including an Inactive one, when linking is attempted, then it is refused, and both stay unchanged. No operation removes or replaces a link.

- **Basis:** BR · **BR:** BR-AUTH-72, BR-AUTH-154, BR-AUTH-155, BR-AUTH-178, BR-AUTH-179 · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [AUTH4] `| BR-AUTH-178 |` · [AUTH4] `| BR-AUTH-179 |` · [ACC] `- A Google identity linked to an Inactive account cannot be linked to another account.`

#### AC-S2-F12-006-03 · Leave the account unchanged when Google fails · `implemented`

Given a Google error, a cancelled authentication, or a result that fails validation or is not bound to the request, when linking or Google sign-in completes, then the account is unchanged and no session is created. Password sign-in and existing sessions are unaffected.

- **Basis:** BR · **BR:** BR-AUTH-76, BR-AUTH-180 · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `Google failure: leave the account unchanged.` · [AUTH4] `| BR-AUTH-180 |`

#### AC-S2-F12-006-04 · Sign in with a linked identity under the same eligibility · `implemented`

Given a valid Google result for a linked identity, when it is used to sign in, then a DMS session is created only if the account is Active and holds a role. The temporary-password and profile gates of password sign-in apply. An unlinked identity is refused: no account is matched by email and none is created.

- **Basis:** BR · **BR:** BR-AUTH-27, BR-AUTH-56 · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `5. Allow subsequent Google sign-in under the same account eligibility checks as password sign-in.` · [ACC] `Do not match accounts by email.`

---

### US-S2-F12-007 — Browse and filter the staff administration directory (P2)

A System Administrator finds a staff account by any displayed column before opening a separately authorized operation on it.

- **Persona:** System Administrator
- **Preconditions:** A signed-in System Administrator.
- **Postconditions:** Read only.
- **Independent test:** Filter "nguyen" and Active with Housing Manager or Finance Staff; "Nguyễn" accounts that are Active and hold either role are returned.
- **Sources:** [ACC] `### 2.6 Browse and filter the staff administration directory` · [MATRIX] `| Browse the staff administration directory |`

#### AC-S2-F12-007-01 · List staff accounts for administrators only · `implemented`

Given a System Administrator, when they open the staff directory, then it lists Staff accounts with full name, email, roles and account status, paginated in a stable order. Student accounts never appear. Any caller without the System Administrator role, including Accommodation Staff, is refused.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §2.6 and §5.10; the matrix grants the directory to System Administrator only. No BR ID exists.
- **Sources:** [ACC] `### 2.6 Browse and filter the staff administration directory` · [MATRIX] `| Browse the staff administration directory |`

#### AC-S2-F12-007-02 · Filter every displayed column except ID · `implemented`

Given filters on full name, email, roles and status:

- full name and email match partial text, ignoring letter case and Vietnamese accents;
- roles and status match selected values;
- values within one column combine with OR, and columns combine with AND.

When applied, only matching accounts are returned, and no match gives an empty page.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.10 and §5.11.
- **Sources:** [ACC] `### 5.11 Confirmed directory filter behavior` · [ACC] `- Filtering Active status together with Housing Manager or Finance Staff returns Active accounts holding either selected role.`

---

### US-S2-F12-008 — Assign or remove another Accommodation Staff member's building access (P1)

An Accommodation Staff member manages which buildings another Accommodation Staff member works in. The change applies on the target's very next request, without signing them out. Every scoped accommodation operation reads this scope.

- **Persona:** Accommodation Staff
- **Preconditions:** A signed-in Accommodation Staff member; another account holding the Accommodation Staff role.
- **Postconditions:** The target's new building set, its roles unchanged, its sessions kept, and an audit entry with the previous and new assignments and the reason.
- **Independent test:** Remove Building B from a colleague who has an open session; their next request about a Building B record is treated as outside scope.
- **Sources:** [ACC] `### 2.7 Assign or remove Accommodation Staff building access` · [ROLES] `## Building-assignment authority and record scope` · [MATRIX] `| Assign/remove another Accommodation Staff member's building access |`

#### AC-S2-F12-008-01 · Show the operational staff selector · `implemented`

Given an Accommodation Staff member, when they open building-access management, then it lists the accounts that hold the Accommodation Staff role. Each row shows name, email, account status and assigned buildings, each filterable except ID, and nothing from the administrator directory. A caller without the Accommodation Staff role, including a System Administrator, is refused.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §2.7, §5.15 and §5.23.
- **Sources:** [ACC] `### 5.15 Confirmed building-assignment screen` · [ACC] `### 5.23 Adopted facilities/accommodation split` · [MATRIX] `| Assign/remove another Accommodation Staff member's building access |`

#### AC-S2-F12-008-02 · Change another staff member's buildings with a reason · `implemented`

Given another account that holds the Accommodation Staff role, existing buildings to add or remove, and a nonblank reason, when an Accommodation Staff member applies the change, then the target's assignments change at once. The buildings may lie outside the actor's own buildings. The target's roles are unchanged and its sessions stay valid. The audit records the actor, the time, the previous and new assignments, and the reason.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.13, §5.14 and §5.24.
- **Sources:** [ACC] `### 5.24 Building assignments for other staff only` · [ACC] `Building assignments immediately reflect the Accommodation Staff's permitted changes and the audit includes the mandatory reason.`

#### AC-S2-F12-008-03 · Refuse self-changes and invalid requests · `implemented`

Given a change to the actor's own assignments, a missing or blank reason, a target that does not hold the Accommodation Staff role, or a building that does not exist, when it is applied, then it is refused and nothing changes.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decisions of account BSP §5.13 and §5.24.
- **Sources:** [ACC] `reject changes to the actor's own assignments` · [ACC] `Missing target role or invalid building: reject.` · [ACC] `### 5.13 Confirmed building-change reasons and immediate effect`

#### AC-S2-F12-008-04 · Enforce a scope change on the next request · `implemented`

Given a staff member with an open session whose Building B was removed, when they make their next request after the change commits, then the published building scope no longer contains B, so every scoped operation treats B's records as outside their scope. The session is not invalidated. The scope carries a revision that changes with every change.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of account BSP §5.14. The scope revision is requested by C and D (contract C-03).
- **Sources:** [ACC] `### 5.14 Confirmed session behavior for building-scope changes` · [ACC] `Removed building access must not remain usable through stale authorization data.`

#### AC-S2-F12-008-05 · Grant no record access through assignment authority · `implemented`

Given an actor assigned only to Building A, when they assign another staff member to Building B, then the actor's own scope is still Building A only.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision of account BSP §5.24 and the role decision.
- **Sources:** [ACC] `Assignment authority does not itself grant operational access to student or residency records outside the actor's assigned buildings.`

#### AC-S2-F12-008-06 · Lose no concurrent change to one staff member's buildings · `implemented`

Given two changes to the same target's buildings at the same time, when both are applied, then each applies to the state the other left, or one is refused as stale. No change is lost, and the previous assignments in each audit entry match the state it replaced.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** Lost-update protection under constitution §V for the audited previous and new assignments that account BSP §2.7 step 5 requires.
- **Sources:** [ACC] `### 2.7 Assign or remove Accommodation Staff building access`

#### AC-S2-F12-008-07 · End building assignments when the Accommodation Staff role is removed · `implemented`

Given an account with building assignments, when a System Administrator removes its Accommodation Staff role, then from that commit its assignments give no scope and stay in history as ended. When the role is granted again later, the account starts with no building until an Accommodation Staff member assigns one with a reason.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC13] `### PO-1 accepted AC 008-07`
- **Basis note:** BA answer [DEC12] BA-1, option A; accepted by the PO ([DEC13] PO-1): the effective assignments are revoked in the role-change transaction.
- **Sources:** [DEC12] `### BA-1. Phân công tòa nhà khi người đó bị gỡ vai Accommodation Staff` · [ACC] `### 2.7 Assign or remove Accommodation Staff building access`

---

### US-S2-F12-009 — Carry profile review forward and hand student facts to 2.04, 2.05 and 2.06 (P1)

Profile review moves to Accommodation Staff without changing its states or gate. Other modules get the student facts they need through published contracts, and never by reading student tables.

- **Persona:** Accommodation Staff (profile review); other modules (student facts)
- **Preconditions:** Sprint 1 profile review as delivered.
- **Postconditions:** The same review outcomes under the new actor; read-only facts for consumers.
- **Independent test:** A Housing Manager who holds no other role is refused profile approval, and an Accommodation Staff member approves. 2.04 reads an approved STUDYING student as eligible and an ON_LEAVE one as not.
- **Sources:** [ACC] `| ACC-Q01 |` · [ROLES] `## Superseded responsibility assignments` · [S2] `| 2.03 accounts/profiles |`

#### AC-S2-F12-009-01 · Review profiles as Accommodation Staff · `implemented`

Given a PENDING profile, when an Accommodation Staff member approves it, or rejects it with a reason, then the outcome equals Sprint 1 profile review: the same states, version check, reasons, audit and pre-approval gate. A caller without the Accommodation Staff role, including a Housing Manager with no other role, is refused.

- **Basis:** BR · **BR:** BR-AUTH-195 · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Unblocked:** OPEN-01 delivered: the operation catalog in #69 and the review grant in #84 (slice S8)
- **Sources:** [ROLES] `- Student profile approval moves from Housing Manager to Accommodation Staff.` · [MATRIX] `| Approve or reject a student profile |` · [ACC] `| ACC-Q01 |`

#### AC-S2-F12-009-02 · Publish student eligibility to other modules · `ready`

Given an account, when another module asks for its eligibility, then it receives:

- the account status, Active or Inactive;
- whether the profile is APPROVED;
- the enrollment status: STUDYING, ON_LEAVE, GRADUATED, WITHDRAWN or blank.

The facts are read in the caller's transaction, and nothing else of the profile is returned. An unknown account, or a Staff account, is reported as not a student.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** BA decision ACC-Q01: the approved 2.04 handoff for Active account status, approved profile and STUDYING enrollment. B (C-01) and D (C-03) request it.
- **Sources:** [ACC] `| ACC-Q01 |` · [APP] `- **2.03 to 2.04:** account status, approved profile, current enrollment status and scoped access to supporting files.`

#### AC-S2-F12-009-03 · Serialize eligibility reads with deactivation and enrollment changes · `ready`

Given an eligibility read that takes locks inside the caller's transaction, when the account is deactivated or the enrollment status changes concurrently, then one of the two waits for the other. The caller therefore never commits on facts that a committed deactivation or enrollment change had already overturned. Proven by a concurrent test.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** Requested by 2.05 (finding DR-39, decided in D's round-4 record on branch `docs/s2-f05-spec`). The `student` tier it needs is in the constitution's §V lock order since amendment 2.3.0 (OPEN-13, resolved by [DEC13] O-1).
- **Sources:** [ACC] `| ACC-Q01 |` · [S2] `| 2.03 accounts/profiles |`

#### AC-S2-F12-009-04 · Share minimal student labels with authorized consumers · `implemented`

Given a set of account ids, when an authorized module asks for student labels, then it receives the Student ID and full name of each known student account, an explicit "unknown" for every other id, and no other profile field.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** Contract C-04, requested by D (staff views, gap G-2) and by C (`BillingSubjectFactsPort` v1 on branch `feat/s2-metering-billing`). Minimum disclosure follows the matrix note that operational grants do not open unrestricted profiles.
- **Sources:** [S2] `| 2.03 accounts/profiles |` · [MATRIX] `Financial access does not grant unrestricted student profiles/evidence.`

---

### US-S2-F12-010 — Keep supporting files on the student profile for application review (P2)

Students keep evidence for priority claims on their profile. 2.04 reads the versions that were current when a decision was made.

- **Persona:** Student (own files); 2.04 through a contract (reads)
- **Preconditions:** A signed-in student; a storage decision (OPEN-03).
- **Postconditions:** Immutable file versions with upload instants; reproducible "as of" reads.
- **Independent test:** Upload a file, replace it, and read "as of" an instant between the two uploads; the first version is returned.
- **Sources:** [APP] `- **2.03 to 2.04:** account status, approved profile, current enrollment status and scoped access to supporting files.` · [RECON] `| Profile evidence and applications |`

#### AC-S2-F12-010-01 · Add, replace and remove own supporting files · `implemented`

Given a signed-in student, when they add, replace or remove a supporting file on their own profile, then every file version is kept with its upload instant and never altered, and a removed file stays in the history. No student can touch another student's files.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** 2.04 handoff in APP §2.2 and the reconciliation report. Files are kept in the database as immutable versions; PDF, JPEG or PNG, at most 5 MB each ([DEC12] L-3).
- **Sources:** [APP] `2. Student enters dates, preferences, declarations and priority claims. Supporting images/files are saved on the student profile.` · [RECON] `| Profile evidence and applications |`

#### AC-S2-F12-010-02 · Give 2.04 the files as of an instant · `implemented`

Given a student and an instant, when 2.04 asks for the supporting files as of that instant, then it receives exactly the versions current at that instant, with their references and upload instants. A later decision can therefore be reproduced.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** Requested by B (C-02); APP requires evidence used in decisions to be preserved.
- **Sources:** [APP] `6. After application closure, students may still change their profile evidence, but normal intake review uses evidence saved before closure.` · [APP] `| BR-S2-APP-01 |`

#### AC-S2-F12-010-03 · Restrict file reads to the owner and reviewing staff · `implemented`

Given a supporting file, when the owner reads it, or Accommodation Staff read it while reviewing an application within their scope, then it is returned. For any other caller the response is the same as for a file that does not exist.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** APP §2.2 and the matrix note on scoped profile-evidence reads.
- **Sources:** [APP] `Do not disclose other applicants' identities or evidence.` · [MATRIX] `reconcile pending-profile review and scoped profile-evidence reads through derived contracts rather than inferring unrestricted access`

---

### US-S2-F12-011 — Enforce shared rate limits through a platform module (P1)

A reusable platform module decides whether an attempt under a named policy is allowed. Business modules keep eligibility, credentials and email.

- **Persona:** Business modules (internal); account owners through the recovery flows
- **Preconditions:** A configured policy: a cooldown and a rolling-window cap.
- **Postconditions:** Allowed or denied with retry timing; counts only for accepted attempts.
- **Independent test:** 20 parallel attempts against a cap of five allow exactly five; at 30.000 seconds after the last counted event an attempt is allowed.
- **Sources:** [RL] `## Proposed completion criteria for technical refinement` · [S2] `## Added platform task`

#### AC-S2-F12-011-01 · Decide each attempt atomically per policy and key · `implemented`

Given a policy and a key, when several attempts for the same key arrive at once, then no more are allowed than the policy permits. Each caller gets "allowed", or "denied" with the time after which a retry can succeed. This holds for every application instance of the intended deployment.

- **Basis:** DECISION · **BR:** none · **Kind:** concurrency
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** S2-PLAT-RL completion criteria 3 and 4, which the BA confirmed as sprint scope.
- **Sources:** [RL] `3. Enforce the cooldown atomically so parallel requests and multiple browser tabs cannot bypass it.` · [RL] `4. Give callers an allowed/denied result and retry timing.`

#### AC-S2-F12-011-02 · Measure windows exactly with the injected clock · `implemented`

Given a fixed clock:

- an attempt at exactly 30 seconds after the last counted event is allowed;
- an event exactly 24 hours old no longer counts;
- crossing midnight changes nothing.

- **Basis:** DECISION · **BR:** none · **Kind:** boundary
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** S2-PLAT-RL criterion 2 and its confirmed policy.
- **Sources:** [RL] `2. Support policy-specific keys and configurable time limits, with an injectable time source for deterministic verification.` · [RL] `Events exactly 24 hours old no longer consume allowance; midnight does not reset the counter.`

#### AC-S2-F12-011-03 · Keep policies and keys isolated · `implemented`

Given attempts under one policy or key, when they are allowed or denied, then they never consume allowance or start a cooldown for another policy or key.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** S2-PLAT-RL criterion 7 and account BSP §5.17.
- **Sources:** [RL] `7. Verify policy isolation` · [ACC] `### 5.17 Confirmed separate recovery rate limits`

#### AC-S2-F12-011-04 · Count only what the consumer accepts · `implemented`

Given a consumer that records an accepted attempt in the same transaction as its own decision, when that transaction rolls back or the attempt is denied, then nothing is counted. A consumer can record an event that starts the cooldown without consuming allowance, as an initial staff email does.

- **Basis:** DECISION · **BR:** none · **Kind:** positive
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** S2-PLAT-RL criterion 5 and its confirmed policy.
- **Sources:** [RL] `5. Integrate initial-request timing and accepted replacements for the email flow.` · [RL] `Only replacements count: initial staff-account emails and initial administrator-reset emails are excluded from this allowance, but still start the 30-second cooldown.`

#### AC-S2-F12-011-05 · Fail closed when limit state is unavailable · `implemented`

Given limit state that cannot be read or written, when an attempt is decided, then it is denied with no business side effect, and the failure is logged without personal data.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** S2-PLAT-RL lists store failure behavior as a technical decision; fail closed was accepted ([DEC12] K-2, P-04).
- **Sources:** [RL] `- Failure behavior when the limiting store is unavailable.`

#### AC-S2-F12-011-06 · Keep the platform independent and the keys private · `implemented`

Given the platform module, then it depends on no business module. Its stored keys and logs contain no password, link secret or plain email address; keys derived from an email are one-way digests.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Basis note:** S2-PLAT-RL criteria 1 and 8; constitution §IV (platform never depends on modules).
- **Sources:** [RL] `1. Publish a reusable platform interface that business modules can consume without introducing platform-to-business dependencies.` · [RL] `8. Document configuration, store failure behavior and operational visibility without recording passwords or unnecessary personal information.`

---

### US-S2-F12-012 — Authorize and audit every administration operation (P1)

Each operation is granted only to its role. Every write is audited, and no secret leaves the one place where it is shown.

- **Persona:** All callers
- **Preconditions:** None.
- **Postconditions:** Grants as in the matrix; audit for every write.
- **Independent test:** Call each new staff operation as each role and as anonymous; check 401 and 403, and that no audit row or log contains a password or a link secret.
- **Sources:** [MATRIX] `## Reconciled operation grants` · [ROLES] `## Decision`

#### AC-S2-F12-012-01 · Grant each operation only to its role · `implemented`

Given each operation of this feature, when it is called, then only these callers may perform it:

- **System Administrator:** staff creation, role change, deactivation, reactivation, administrator reset and the directory;
- **Accommodation Staff:** building access and profile review;
- **the account owner:** Google linking;
- **anyone:** the public recovery requests.

Any other caller is refused: unauthenticated with 401, lacking the operation with 403. Holding System Administrator grants no accommodation operation.

- **Basis:** BR · **BR:** BR-AUTH-25, BR-AUTH-30, BR-AUTH-36, BR-AUTH-41, BR-AUTH-49 · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Unblocked:** OPEN-01 delivered: the operation catalog in #69 and the review grant in #84 (slice S8)
- **Sources:** [MATRIX] `| Create/administer staff accounts and assign staff roles |` · [ROLES] `This role alone grants no dormitory operational authority.`

#### AC-S2-F12-012-02 · Audit every write without secrets · `in_progress`

Given any successful write of this feature, when it commits, then one audit entry in the same transaction records the actor, the time, the target, the previous and new values and, where required, the reason. A refused write leaves only its REJECTED entry. No audit entry, log line or response contains a password, a temporary password or a link secret, except the one-time display of a temporary password to the administrator.

- **Basis:** BR · **BR:** BR-AUTH-35, BR-AUTH-47 · **Kind:** security
- **Approval:** [DEC12] `### PO-1 accepted acceptance criteria`
- **Sources:** [ACC] `5. Audit the operation and its reason without the password.` · [ACC] `7. Record recovery metadata without passwords or link secrets and confirm the result to the owner.`

### Edge Cases

- **Expired temporary password in a password change.** A session opened just before expiry tries to change the password after expiry. Decided (P-01, no objection in [DEC12]): the expired temporary password is refused as the current password too, and the owner requests a replacement.
- **Administrator reset while a replacement confirmation is outstanding.** The reset issues a new temporary password. Decided ([DEC12] K-2, P-03): it also ends the older confirmation links, so they cannot replace the new password.
- **Forgot password while a temporary password is pending.** Allowed; completion supersedes the temporary password (AC-S2-F12-005-03, 005-05).
- **Forgot password for a Student without an approved profile.** Allowed for an Active account; after reset the profile gate still applies.
- **Email letter case.** Recovery requests match the registered email ignoring letter case. Limits are keyed per account (or per digest of the normalized address for unknown accounts, P-02), never by raw text.
- **Accommodation Staff role removed.** The assignments end and stay in history; a re-granted role starts with no building (AC-S2-F12-008-07, [DEC12] BA-1).
- **Deactivated staff member with building assignments.** No session exists, so no scope is used; history is kept.
- **Google identity of a deactivated account.** It stays linked and cannot be linked elsewhere (BR-AUTH-72).
- **Staff directory columns added later.** A new displayed column other than ID gets a filter (account BSP §5.10).
- **Public rate-limit denials.** A per-account denial returns the common acknowledgement; only per-address denials return 429 ([DEC12] K-1, P-02).

## Requirements

### Functional Requirements

- **FR-001** A System Administrator can create Active Staff accounts with one or more staff roles and a temporary password that is returned once, emailed, and expires one hour after issuance (US-001).
- **FR-002** A System Administrator can replace a Staff account's role set with a reason. An actual change ends every session of the target in the same transaction, and at least one Active System Administrator always remains (US-002).
- **FR-003** Deactivation, reactivation and administrator reset require a nonblank reason. Reset passwords are emailed and expire, and deactivation ends every outstanding account-action link (US-003).
- **FR-004** Owners can replace a temporary password after confirming their inbox, under a 30-second cooldown and five accepted requests per rolling 24 hours (US-004).
- **FR-005** Owners can reset a forgotten password with a single-use, one-hour link under a separate cooldown and allowance; completion ends every session (US-005).
- **FR-006** Public recovery responses never reveal whether an account exists, is Inactive or is eligible (US-004, US-005).
- **FR-007** Signed-in owners can link one Google identity, which can then sign in under the same eligibility as password sign-in. No account is created or matched by email (US-006).
- **FR-008** System Administrators can find staff accounts by every displayed column except ID (US-007).
- **FR-009** Accommodation Staff can change another Accommodation Staff member's buildings with a reason. The change takes effect on the next request without ending sessions, and is published with a revision (US-008).
- **FR-010** Profile review is performed by Accommodation Staff with unchanged states, reasons, audit and gate (US-009).
- **FR-011** Other modules read student eligibility, student labels, building scope and evidence files only through published contracts (US-009, US-010, C-01 to C-04).
- **FR-012** A platform module enforces per-policy, per-key cooldowns and rolling caps atomically across instances, with an injected clock, and depends on no business module (US-011).
- **FR-013** Every write is audited with its reason where required, and no secret is logged, audited or returned except the one-time temporary-password display (US-012).
- **FR-014** Credential emails are sent by this feature, not by 2.08. A failed delivery never undoes the committed operation, and is recorded without secrets.
- **FR-015** Existing agreed Sprint 1 endpoints change only through a reviewed contract revision with a frontend handoff (OPEN-05).

### Key Entities

- **Staff account** (existing `user_account`, classification Staff): full name, email, roles, status. Sprint 1 owns the table; this feature adds creation and role changes.
- **Temporary credential**: the issuance instant and expiry of the current temporary password, and the forced-change state. It is replaced, superseded or ended by a chosen password.
- **Account-action link**: purpose (password reset or replacement confirmation), account, issuance instant, expiry, and when it was consumed or invalidated and why. Only a digest of its secret is stored.
- **Rate-limit event**: policy, key digest, instant, and whether it consumes allowance or only starts the cooldown.
- **Google identity link**: issuer, subject, account and link instant. It is immutable, and unique per account and per identity.
- **Staff building assignment**: Accommodation Staff account, building and assignment instant, with a scope revision per account.
- **Profile evidence file version**: student, file reference, upload instant, and the instant it was replaced or removed.
- **Audit entry** (existing `audit_event`): it gains a recorded reason for successful operations that require one.

## Integration contracts

Producer and consumer use the assignment's owner letters: A owns 2.03 with S2-PLAT-RL (this feature) and 2.08; B owns 2.04; C owns 2.06 and 2.07; D owns 2.05. Every contract below is a proposal until its consumers review it. Under the dependency rule the lead decided (L-7, recorded on D's branch), the consumer declares an interface in its own `contract` package only when the producer already depends on the consumer.

| ID | Contract | Producer → consumer | Existing | Proposed | Approval needed |
| --- | --- | --- | --- | --- | --- |
| C-01 | Student eligibility: account status, profile approved, enrollment status; a locked variant inside the caller's transaction | A → B, D | none | `student.contract` read port (AC-S2-F12-009-02, 009-03); B's C-01, D's C-03; A agreed to deliver it first ([DEC12] A-1) | Agreed by B and D with clarifications ([DEC13] X-1); `AccountStatusQuery` approved ([DEC13] L-1) |
| C-02 | Profile evidence files as of an instant, with scoped reads | A → B | none | `student.contract` read port (US-010); storage decided ([DEC12] L-3); B's C-02 | Agreed by B ([DEC13] X-2) |
| C-03 | Accommodation Staff building scope with a scope revision, read per request | A → D, C, B, occupancy | synthetic `occupancy_demo.staff_building` only | a scope read port in `housing.contract` (AC-S2-F12-008-04; placement [DEC12] L-4); D's C-04, C's `ClearanceContext` | Agreed by D and C ([DEC13] X-3); writes recheck scope under a lock |
| C-04 | Minimal student labels and identity facts | A → D, C | none | Student ID and full name per account id (AC-S2-F12-009-04); D's G-2; C's `BillingSubjectFactsPort` v1 | Agreed by D and C for labels ([DEC13] X-4) |
| C-05 | Operation grants | lead and A → all | `identity.contract.Operation`; no operation for staff creation, role change, directory or building access; profile review granted to Housing Manager | `STAFF_ACCOUNT_CREATE`, `STAFF_ROLE_CHANGE`, `STAFF_DIRECTORY_READ`, `STAFF_BUILDING_ASSIGN`, and `STUDENT_PROFILE_REVIEW` moved to Accommodation Staff, in the lead's single catalog change ([DEC12] L-1) | Decided; delivery pending (OPEN-01) |
| C-06 | Shared rate limiter | platform → identity (later others) | registration uses an in-memory per-IP limiter inside identity | a platform rate-limit port (US-011) | Accepted with conditions ([DEC13] L-5): decide and record atomic, keys hashed, thresholds and response contract approved per S3/S5 review |
| C-07 | Credential email delivery | A (identity) → mail transport | none: no mail dependency or setting | an identity port using SMTP configured from the environment ([DEC12] L-2) | Provider confirmation pending (OPEN-02) |
| C-08 | HTTP: reasons on deactivate, reactivate and administrator reset; profile review actor; new identity endpoints | A → frontend | AGREED Sprint 1 operations without request bodies (`specs/002-…/identity-api.yaml`, `specs/003-…/student-api.yaml`) | a required `{"reason"}` body on the same endpoints in a new contract revision; the frontend updates in step ([DEC12] F-1) | Decided |
| C-09 | HTTP `StudentHome.room` states beyond `UNASSIGNED` | A → frontend | AGREED enum `[UNASSIGNED]` | new values through a reviewed change (decided as A-3 in D's round-4 record) | Frontend lead accepted the handoff ([DEC12] F-2) |
| C-10 | `CurrentRoomProvider` meaning: an overstaying resident still has a room | A declares, D implements | javadoc cites ERD v1 §8 "covering today" | javadoc per RES §1.4 (A agreed, [DEC12] A-5) | A delivers |
| C-11 | Audit reason on successful operations | platform → all | `audit_event.reason` written only for REJECTED | record the reason for successful writes too | Accepted ([DEC13] L-5), with regression tests |

## Sprint 1 impact

No Sprint 1 wording is changed. The PO decided the dispositions below ([DEC12] PO-2); they are applied in the registry once S2 IDs are accepted (OPEN-10).

| Sprint 1 ID | Current status | Impact | Handling (decided, [DEC12] PO-2) |
| --- | --- | --- | --- |
| AC-S1-F02-007-01, 007-02, 007-05, 007-06 | deferred | Staff provisioning, role change, session invalidation on role change and the deactivation race are realized by US-001, US-002 and AC-S2-F12-002-04 | Keep `deferred`, with the note "realized by S2-F12" |
| AC-S1-F02-012-06 | deferred | The emailed reset link is realized by US-005 | Same |
| AC-S1-F02-006-06; US-S1-F02-002 Google sign-in ACs; AC-S1-F02-014-01, 014-02 | deferred | Google linking and sign-in are realized by US-006 | Same |
| AC-S1-F02-013-05, 013-06, 013-07, 013-09, 013-11 | implemented | They name Housing Manager as the profile reviewer; the role decision moves review to Accommodation Staff (AC-S2-F12-009-01) | Mark `superseded` by AC-S2-F12-009-01; the other 013 ACs stay |
| AC-S1-F02-012-04, 012-05; AC-S1-F03-004-01 to 004-08 | implemented | Administrator reset, deactivation and reactivation gain a mandatory reason; reset also gains email and expiry | Unchanged; the new ACs add behavior through a reviewed contract revision (OPEN-05) |
| AC-S1-F02-010-11 | implemented | The registration limiter stays as it is; migrating it to the platform module needs explicit scope | No change ([RL] `Other consumers and migration of existing limits require explicit implementation scope.`) |
| AC-S1-F02-010-10 | deferred | Email ownership proof at registration is not in the account BSP | Not realized here |
| AC-S1-F03-006-01 | implemented | The home room state changes only through C-09 | No change here |

## Success Criteria

### Measurable Outcomes

- **SC-001** Every review scenario in account BSP section 6 maps to at least one AC of this feature with a passing test.
- **SC-002** Under 20 parallel requests, no recovery policy ever accepts more than five requests per account in any rolling 24 hours, or two within 30 seconds.
- **SC-003** Public recovery responses for eligible, unknown and Inactive accounts are identical in status and body, in 100 % of tested cases.
- **SC-004** After a role change, every old session of the target is refused on its next request. After a building removal, the target's very next request no longer has the removed building.
- **SC-005** A scan of audit rows and captured logs from the whole test run finds no password, temporary password or link secret.
- **SC-006** An administrator finds a staff account from an unaccented, lower-case fragment of its accented name with one filter.
- **SC-007** The last-administrator invariant holds in 20 repetitions of concurrent role removals and deactivations.

## Assumptions

- **A-1 Email transport.** Credential emails go through SMTP configured from the environment, and tests use a local test mail server ([DEC12] L-2). The answer names Supabase as the provider; whether that setup gives DMS a usable SMTP relay is OPEN-02.
- **A-2 Student account actions.** The "required reasons on student account actions" of ACC-Q01 are the operations of BR-S2-ACC-05: deactivation, reactivation and administrator reset, which apply to Student and Staff accounts alike. Profile corrections keep their Sprint 1 rules.
- **A-3 Reasons.** Reasons are nonblank and at most 1000 Unicode code points (P-05, no objection in [DEC12]).
- **A-4 Existing limiter.** The Sprint 1 registration limiter is not migrated ([RL] `Other consumers and migration of existing limits require explicit implementation scope.`).
- **A-5 Google client.** A registers the Google OAuth clients per environment ([DEC12] L-5), and their identifiers and secrets come from the environment. Tests use a test-scope token verifier; production never fakes Google.
- **A-6 Time.** All instants come from the injected clock in UTC; only display uses the business time zone.

### Proposals (all accepted in [DEC12])

| ID | Proposal | Outcome |
| --- | --- | --- |
| P-01 | An expired temporary password is refused wherever it is presented, including as the current password in a password change | No objection (PO-3) |
| P-02 | A per-account limit denial on a public recovery endpoint answers with the common acknowledgement and does nothing. Only per-address denials return 429 with `Retry-After`. Responses therefore never show whether an account exists | Accepted (K-1) |
| P-03 | A confirmation link is valid for one hour from issuance. Issuing a newer confirmation link, or any new temporary password, ends the older confirmation links of the account | Accepted (K-2) |
| P-04 | When limit state is unavailable, attempts are denied with no side effect (fail closed) | Accepted (K-2) |
| P-05 | Reasons are nonblank and at most 1000 Unicode code points | No objection |
| P-06 | Credential emails are sent after the business transaction commits; a failed send is recorded without secrets and never rolls back the operation | No objection |
| P-07 | Sprint 1 dispositions as in [Sprint 1 impact](#sprint-1-impact) | Decided (PO-2) |

## Open items and blockers

| ID | Question | Owner | Status | Blocks (AC suffixes) |
| --- | --- | --- | --- | --- |
| OPEN-01 | Permission catalog: operations for staff creation, role change, staff directory and building access, and the profile-review grant moved to Accommodation Staff, in the lead's single catalog change | Lead + A + PO | DECIDED ([DEC12] L-1); delivery delegated by the lead to A ([DEC13] L-2). DELIVERED: the new operations in #69 (the lead's catalog, re-applied after #68) and the review grant in #84 (slice S8, merged 2026-12-12). 009-01 and 012-01 are `ready` | 009-01, 012-01 |
| OPEN-02 | Email transport: provider, sender address, secrets, and the test mail server dependency (CVE review) | Lead, operations | DECIDED: reuse the SMTP credentials of the provider configured for the team's Supabase ([DEC13] L-3); provider name, sender address and secret holder still to be stated | Delivery of 001-03, 003-02, US-004, US-005 |
| OPEN-03 | Profile evidence storage: where files live, allowed types and sizes, versioning, and access enforcement. B's appeal-file storage (B's OPEN-07) asks the same | Lead | RESOLVED: PostgreSQL, immutable versions, PDF/JPEG/PNG, at most 5 MB ([DEC12] L-3); B to confirm for appeal files | — |
| OPEN-04 | Module placement of building assignments and the scope contract. Identity cannot depend on housing, which already depends on identity | Lead, architect | RESOLVED: housing module ([DEC12] L-4) | — |
| OPEN-05 | Revision of the AGREED Sprint 1 HTTP contracts: reason bodies on deactivate, reactivate and administrator reset, the profile-review actor, and the new identity endpoints, with a frontend handoff | A + frontend lead | RESOLVED: required body on the same endpoints, new revision ([DEC12] F-1) | — |
| OPEN-06 | Public rate-limit responses must not reveal account existence (P-02) | Lead, architect | RESOLVED: P-02 ([DEC12] K-1) | — |
| OPEN-07 | Technical parameters: confirmation-link expiry (P-03), per-address thresholds, behavior when limit state is unavailable (P-04), multi-instance topology | Lead, architect | RESOLVED: P-03, 20 per address per 15 minutes, P-04, shared PostgreSQL counters ([DEC12] K-2) | — |
| OPEN-08 | Building assignments of an account that loses the Accommodation Staff role: kept and restored with the role, or removed (with audit) when the role is removed | BA | RESOLVED: option A ([DEC12] BA-1); AC 008-07 | — |
| OPEN-09 | Sprint 1 dispositions (P-07), including superseding the Housing-Manager review ACs | PO | RESOLVED: P-07 ([DEC12] PO-2) | — |
| OPEN-10 | Checker patterns for S2 IDs and `BR-S2-ACC-` IDs (decided as L-3, promised for 2026-12-06); registration of BR-S2-ACC-01 to 07 and of the unregistered Auth rules this feature applies | Lead; BR owner | Patterns DECIDED; delivery delegated by the lead to A ([DEC13] L-2). BR-S2-ACC-01 to 07 registered after that | Registry application |
| OPEN-11 | Google OAuth client registration, redirect URIs and secrets per environment | Lead, operations | A sets up the clients ([DEC12] L-5), following a separate guide | Delivery of US-006 |
| OPEN-12 | Design gate G2/G6 for the new and changed tables: credential expiry, account-action links, rate-limit events, Google identity links, building assignments, evidence file versions, the audit reason, and a session-revocation reason for role changes | Architect | RESOLVED for S1 (G2 OPEN, G6 not applicable) and S3 (G2, G6 OPEN); design direction of S4 to S10 accepted, G6 per group before its first changeset ([DEC14]) | — |
| OPEN-13 | Lock order: the `student` tier that C-01's locked read needs (decided in D's round 4), and the tier for building assignments | Lead (constitution §V) | RESOLVED: constitution amendment 2.3.0 approved by the repository owner ([DEC13] O-1) | — |
| OPEN-14 | Confirmation of the `draft` BRs these ACs apply: BR-AUTH-31, 32, 33, 35, 41, 45, 48, 65, 66, 72, 76, 177, 178, 179, 180, 187, 192, 193, 195, 202 and 204. The checker refuses a `ready` AC that cites a `draft` BR | BA or lead (BR owner) | RESOLVED: confirmed by the BR owner ([DEC13] BR-1); nine registry status changes ride with the delta | — |
| OPEN-15 | Consumer review of C-01 to C-04 (X-1 to X-4) | B, C, D | RESOLVED: B, C and D agreed ([DEC13] X-1 to X-4) | — |

## Approval checklist

An AI cannot approve these. Record approver, role and date for each.

- [x] **Q1** PO: accepted every AC ([DEC12] PO-1 to PO-3; [DEC13] PO-1 for 008-07).
- [ ] **Q2** Lead: delegated the catalog change, checker patterns and gate file to A ([DEC13] L-2); approved `AccountStatusQuery` (L-1), the `Race` move (L-4) and C-06, C-11 with conditions (L-5). Still to state: SMTP provider, sender and secret holder (OPEN-02).
- [x] **Q3** Lead and architect: K-1 and K-2 answered ([DEC12]).
- [x] **Q4** BA: BA-1 answered, option A ([DEC12]).
- [x] **Q5** Frontend lead: F-1 and F-2 answered ([DEC12]).
- [x] **Q6** B, C and D: agreed C-01 to C-04 ([DEC13] X-1 to X-4).
- [x] **Q7** Architect: G2 OPEN and G6 decided as in the gate register ([DEC14]); BR owner confirmed the draft BRs ([DEC13] BR-1).

## Source-scope exclusions

| Excluded | Reason |
| --- | --- |
| Administrator creation or bulk import of Student accounts | [ACC] `No administrator creation or bulk import of Student accounts.` |
| University SSO | [S2] `Do not reintroduce administrator-created students, bulk import, or university SSO.` |
| Removing or replacing a linked Google identity | [AUTH4] `| BR-AUTH-179 |` |
| Email ownership proof at registration | Not in the account BSP; AC-S1-F02-010-10 stays deferred |
| Automatic background email retries | [ACC] `Automatic background email retries have not been selected.` |
| Business notifications, reminders and failure queues | 2.08 (S2-F17) |

## Handoff and gap list (outside this assignment)

UI-only expectations. Their source requirements stay as written; nothing here is marked implemented and no task is created for them.

| Need | Source | Owner |
| --- | --- | --- |
| Staff creation form with one-time password display, and role editor with reason | [ACC] `### 2.1 Create staff account` | Frontend |
| Reason fields on deactivate, reactivate and administrator reset | [ACC] `### 5.6 Confirmed mandatory administrator reasons` | Frontend (OPEN-05) |
| Sign-in page actions: replacement request and Forgot password, with the common acknowledgement | [ACC] `### 5.20 Confirmed recovery eligibility and public response` | Frontend |
| Confirmation and reset-link landing pages | [ACC] `### 2.8 Recover a forgotten password by emailed reset link` | Frontend |
| Link Google on the profile page | [ACC] `1. Owner chooses Link Google from their profile.` | Frontend |
| Staff directory with filters | [ACC] `### 2.6 Browse and filter the staff administration directory` | Frontend |
| Building-access screen for Accommodation Staff | [ACC] `### 5.15 Confirmed building-assignment screen` | Frontend |
| Profile review moved into Accommodation Staff navigation | [ROLES] `## Superseded responsibility assignments` | Frontend |
| Supporting-file upload on the student profile | [APP] `### 2.2 Submit, view, edit or withdraw an application` | Frontend |

## Gate status

| Gate | Status |
| --- | --- |
| G1 Source inventory | PASS on `main`: every source cited here is registered and locked (PR #43) |
| G2 Design gate | OPEN ([DEC14] AR-2, AR-7, AR-8; `backend/docs/reviews/sprint2/04-design-gate.md`) |
| G3 Registry validates | NOT TESTED: no registry delta applied; S2 IDs wait for OPEN-10 |
| G4 Spec accepted | PASS for 50 ACs `ready`; 009-01 and 012-01 accepted but `blocked` by the undelivered catalog change (OPEN-01) |
| G5 Plan, checklist, tasks, analyze | MET for slice S1: [plan.md](plan.md), research, data model, contracts, quickstart, [checklists/requirements.md](checklists/requirements.md), [tasks.md](tasks.md) and [analysis-report.md](analysis-report.md) (2026-12-06). The analysis's CRITICAL, HIGH and MEDIUM findings are fixed in revision 5 and contract r1.1. Other slices: their tasks and analysis come with their own `tasks.md` revision |
| G6 Schema re-check | NOT APPLICABLE to S1 (verified in the code PR); OPEN for `rate_limit_event` (S3); pending per group for S4 to S10 ([DEC14] AR-3, AR-6) |
| G7 to G9 | NOT TESTED: no code |

## Source keys

| Key | Repository path |
| --- | --- |
| [ACC] | `backend/docs/ba/Business Process Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md` |
| [RL] | `backend/docs/ba/Business Process Specification/Sprint_2_Platform_Rate_Limiting_Task.md` |
| [S2] | `backend/docs/ba/Business Process Specification/Sprint_2_Business_Process_Specifications.md` |
| [ROLES] | `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md` |
| [AUTH4] | `backend/docs/ba/Business Process Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md` |
| [APP] | `backend/docs/ba/Business Process Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md` |
| [MATRIX] | `backend/docs/ba/access-control-matrix.md` |
| [RECON] | `backend/docs/reviews/sprint2/00-source-reconciliation.md` |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [F02] | `specs/002-identity-session/spec.md` |
| [F03] | `specs/003-student-accounts/spec.md` |
| [APPS] | `specs/013-s2-applications/spec.md` |
| [DEC12] | `backend/docs/reviews/sprint2/06-approval-record-s2-f12.md` |
| [DEC13] | `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` |
| [DEC14] | `backend/docs/reviews/sprint2/08-approval-record-s2-f12.md` |
| [CONST] | `.specify/memory/constitution.md` |

[ACC]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md
[RL]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Platform_Rate_Limiting_Task.md
[S2]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Business_Process_Specifications.md
[ROLES]: ../../backend/docs/ba/Business%20Process%20Specification/Sprint_2_Role_Responsibilities_Decision.md
[AUTH4]: ../../backend/docs/ba/Business%20Process%20Specification/Auth_Account_Management_Business_Process_Spec_Auth_v0.4.md
[APP]: ../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Accommodation_Applications_Business_Process_Specification_v0.1.md
[MATRIX]: ../../backend/docs/ba/access-control-matrix.md
[RECON]: ../../backend/docs/reviews/sprint2/00-source-reconciliation.md
[WBS]: ../../backend/docs/DMS_3_Sprint_Agile_Plan%28Agile%20Sprint%20Plan%29.csv
[F02]: ../002-identity-session/spec.md
[F03]: ../003-student-accounts/spec.md
[APPS]: ../013-s2-applications/spec.md
[DEC12]: ../../backend/docs/reviews/sprint2/06-approval-record-s2-f12.md
[DEC13]: ../../backend/docs/reviews/sprint2/07-approval-record-s2-f12.md
[DEC14]: ../../backend/docs/reviews/sprint2/08-approval-record-s2-f12.md
[CONST]: ../../.specify/memory/constitution.md
