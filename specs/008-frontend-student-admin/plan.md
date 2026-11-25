# Implementation Plan: S1-F08 Frontend staff student management

**Spec**: [spec.md](./spec.md) | **Date**: 2026-11-24

## Technical context

Same stack and client as S1-F06. Builds after S1-F07 (shares `Dialog.tsx` and enum labels).

## Constitution Check

| Item | Result |
| --- | --- |
| I, VI, X | PASS planned. Only `AGREED` operations; fields follow the approved matrix. |
| III | PASS planned. The temporary password lives only in dialog state and is cleared on close. |
| IX | Waits on OPEN-F08-1. G8 NOT TESTED. |
| G4 | BLOCKED until the PO answers FE-10. |

## Design decisions

1. **Search page** `/sinh-vien`: filters in the URL query (`useSearchParams`); query key built
   from it. Filters shown depend on roles: Finance and Maintenance only get Student ID, name and
   email (any other filter would be 403).
2. **Columns** follow the same role split; values that are absent in the response are not shown.
3. **Profile page** `/sinh-vien/:accountId`: render each field only if the key is present
   (`'phone' in profile`); `null` shows "Chưa cập nhật".
4. **Correction form** (System Administrator, APPROVED only) sends a diff of changed fields plus
   `version`.
5. **Archive, reactivate, reset**: confirm dialogs. The reset dialog keeps the temporary password
   in local state only, offers copy, and drops it on close; the response is never cached
   (`useMutation`, no query).
6. **Permissions**: `/sinh-vien` for every staff role; edit, archive and reset only for System
   Administrator; reset hidden on the user's own account.

## Structure

```
frontend/src/features/students/   SearchPage, StudentPage, CorrectionForm, AccountActions, api.ts
```
