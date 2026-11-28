# Implementation Plan: S1-F11 Frontend Vietnamese and English interface

**Spec**: [spec.md](./spec.md) | **Date**: 2026-11-26

## Constitution Check

| Item | Result |
| --- | --- |
| X | PASS planned. No new operation; only `dms.lang` (`vi` or `en`) is stored in `localStorage`. |
| IX | S1-F11 in the registry (approval_ref FE-13). G8 NOT TESTED. |
| G4 | PASS (20-approval-record FE-13). |
| G5 | This plan, tasks.md, analysis.md before code. |

## Design

1. `shared/messages.ts` keeps today's Vietnamese objects as the `vi` dictionary. A new
   `shared/messages.en.ts` exports the same shape typed against it, so a missing key fails `tsc`.
2. The exported names (`text`, `pages`, `housing`, label maps, `errorText`…) become live views of
   the current language, so the existing components keep their imports.
3. `shared/language.ts` holds the current language, reads and writes `dms.lang`, sets
   `<html lang>`, and notifies subscribers.
4. The app re-renders under a `key` equal to the language, below the query client, so cached data
   stays and no request repeats.
5. `formatDate` and money use `vi-VN` / `en-GB` and "đ" / "VND" by language.
6. A `LanguageSwitch` (two buttons) on the sign-in and registration card and in the user menu.
