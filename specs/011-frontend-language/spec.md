# Feature Specification: S1-F11 Frontend Vietnamese and English interface

**Feature Branch**: `feat/fe-s1-f10-f11`

**Created**: 2026-11-26

**Status**: Approved 2026-11-26 (`backend/docs/reviews/sprint1/20-approval-record.md` FE-13). The
four ACs restate the four approved bullets of FE-13 one to one.

**Input**: FE-05 (14-approval-record) left the language open: "Được thì B, không thì A". FE-13
settled it as B: a Vietnamese and English interface, done in the frontend only.

**Governing documents**:

- Constitution 2.1.0, Principle X (no new operation; no credential in browser storage).
- S1-F06 FR-003: every visible text lives in `frontend/src/shared/messages.ts`.
- No backend change: the client never shows server `message` text; every message comes from an
  error code (S1-F06 FR-003).

No business rule.

## User Scenarios & Testing

### US-S1-F11-001 Switch the interface language (P2)

**Independent test**: on the sign-in page and in the user menu, switch to English; every label,
error, date and amount changes; reload keeps English; user-entered data is unchanged.

##### AC-S1-F11-001-01 (positive · DECISION)

**Given** the sign-in page or the user menu, **Then** a "Tiếng Việt / English" choice is shown, and
choosing a language changes the interface at once. (FE-13 bullet 1)

##### AC-S1-F11-001-02 (positive · DECISION)

**Given** a language was chosen, **When** the page is reloaded or opened again in the same browser,
**Then** that language is used; with no choice stored, the interface is Vietnamese. Only the
language code is stored, never a credential. (FE-13 bullet 2; Principle X)

##### AC-S1-F11-001-03 (positive · DECISION)

**Given** English is chosen, **Then** every interface text, every error message, dates and money
amounts are shown in English formats (for example "25 Nov 2026" style dates and "350,000 VND").
(FE-13 bullet 3)

##### AC-S1-F11-001-04 (negative · DECISION)

**Given** English is chosen, **Then** data entered by people (full names, faculties, addresses,
room type names, reasons) is shown exactly as stored, not translated. (FE-13 bullet 4)

## Requirements

- **FR-001**: Both languages come from one message module with the same keys; a missing English
  text is a build error (TypeScript), not a silent fallback.
- **FR-002**: The `<html lang>` attribute follows the chosen language.

## Success criteria

- **SC-001**: Every AC has a Vitest test named with its AC ID; `npm run test:ci` passes.

## Assumptions

- Storage key `dms.lang` in `localStorage` with value `vi` or `en`.
- English dates use `en-GB`; Vietnamese keep `vi-VN`; both in the business timezone.
