# Student profiles: viewing, corrections, search, archive (S1-F03)

Business view of feature S1-F03. The rules are in [spec.md](../../../specs/003-student-accounts/spec.md); the approvals are in `backend/docs/reviews/sprint1/07`–`11-approval-record.md`.

## Sprint 2 changes

The [latest role decision](../ba/Business%20Process%20Specification/Sprint_2_Role_Responsibilities_Decision.md) assigns profile approval to Accommodation Staff. The delivered Sprint 1 reviewer and directory visibility still need backend, contract and UI reconciliation. Preserve profile states, the pre-approval service gate, review reasons and audit. Existing System Administrator corrections remain in place; that role gains no accommodation authority.

Approved 2.03 requires audited nonblank reasons for account deactivation, reactivation and administrator password reset. Approved 2.04 adds scoped profile supporting files and retained review evidence. STUDYING gates application submission, review and allocation; it remains optional for profiles generally. These additions need derived contracts and delivery evidence. The [reconciliation report](../reviews/sprint2/00-source-reconciliation.md) records the affected ACs and remaining refinement.

## Actors

| Actor | What they do here |
| --- | --- |
| Student | Reads their own profile, home and change history; asks for a correction after approval; updates their own phone. |
| System Administrator | Reads every student; corrects approved profiles; archives and reactivates accounts; decides correction requests. |
| Housing Manager | Retains the delivered Sprint 1 directory reads; profile approval moves to Accommodation Staff under the latest BA decision. |
| Accommodation Staff | Owns profile approval under the Sprint 2 role split. Delivered directory reads currently expose approved students; pending-profile review and evidence access require scope/contract reconciliation. |
| Finance Staff, Maintenance Staff | Read approved students: Student ID, full name and email only. |

## Rules

**Delivered visibility.** Each staff role sees the fields of the Sprint 1 matrix (D-1a); a hidden field is absent, never masked. Accommodation, Finance and Maintenance staff currently see approved profiles only; a profile they may not see looks exactly like one that does not exist (D-1e). This describes the delivered baseline. It does not satisfy the new Accommodation Staff review/evidence scope by itself.

**No student reaches another student.** No student operation takes another student's identifier. The staff operations refuse a student before looking anything up.

**Corrections.** Only an approved profile is corrected, and only by a System Administrator: full name, email, faculty, academic program, enrollment status and gender. The Student ID and the phone are never corrected; asking for either refuses the whole correction. An email already used by any account, active or archived, in any letter case, is refused. After an email correction the student signs in with the new email; the password and open sessions stay (D-1c).

**Correction requests.** An approved student asks for a correction of those same fields, with a reason; one request may be open at a time. The System Administrator approves it, which applies every value or none, or rejects it with a reason the student sees. Approval fails as a whole if, for example, the email is taken by then; the request stays open.

**Search.** Staff combine filters (AND between fields, OR within one field). Names match without accents or case. Archived students appear only when asked for. Finance and Maintenance staff cannot filter by fields they cannot see.

**Archive.** Archiving is deactivation: the account's sessions end at once and it cannot sign in, but nothing is deleted. Its email and Student ID stay reserved, and a pending profile leaves the review queue until the account is reactivated. Reactivation restores the account as it was, without signing it in.

**History and notice.** A student sees every change to their profile, with the role that made it and never the person; sign-in and password events are not part of it. Any student, in any profile state, may read it. After an administrator change, the home shows a notice with its date until the student opens the history.

**Room.** In Sprint 1 the home always shows "no room assigned": accommodation arrives in Sprint 2.

## Outcomes

- Each staff role sees exactly what it needs and nothing more.
- Student data is corrected only through audited, all-or-nothing operations.
- Leaving students are archived without losing history or freeing their identifiers.
- Students can see and question what was changed in their profile.
