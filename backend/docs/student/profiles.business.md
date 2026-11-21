# Student profiles: viewing, corrections, search, archive (S1-F03)

Business view of feature S1-F03. The rules are in [spec.md](../../../specs/003-student-accounts/spec.md); the approvals are in `backend/docs/reviews/sprint1/07`–`11-approval-record.md`.

## Actors

| Actor | What they do here |
| --- | --- |
| Student | Reads their own profile, home and change history; asks for a correction after approval; updates their own phone. |
| System Administrator | Reads every student; corrects approved profiles; archives and reactivates accounts; decides correction requests. |
| Housing Manager | Reads every student in every state; reviews profiles (S1-F02). |
| Accommodation Staff | Reads approved students, with every profile field and the account status. |
| Finance Staff, Maintenance Staff | Read approved students: Student ID, full name and email only. |

## Rules

**Who sees what.** Each staff role sees the fields of the approved matrix (D-1a); a hidden field is absent, never masked. Accommodation, Finance and Maintenance staff see approved profiles only; a profile they may not see looks exactly like one that does not exist (D-1e).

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
