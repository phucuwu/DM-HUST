# Format: mobile and desktop UI test log

**Status**: PROPOSAL (agent, 2026-12-30), pending A (Q-6, Q-7, Q-8). Not an HTTP contract; the document format of the WBS 3.02 deliverable.

File: `specs/020-s3-defects-ui-polish/ui-test-log.md`. Screenshots: `specs/020-s3-defects-ui-polish/evidence/RUN-NN-NNN.png` (FAIL rows only, at most 300 KB).

## Matrix

**Viewports**: V1 360×800, V2 390×844, V3 768×1024, V4 1280×800, V5 1920×1080.

**Browsers**: B1 Chrome (desktop sizes; device emulation for V1 to V3), B2 Edge, B3 Firefox, B4 Chrome on a real Android phone, B5 Safari on iOS (only with a device; otherwise NOT TESTED).

**Coverage per run**: every route × V1 to V5 in B1; every route × V1 and V4 in B2 and B3; student routes × V1 or V2 in B4; student routes in B5 if available.

**Routes and roles** (from `frontend/src/app/routes.tsx` and `features/auth/permissions.ts` at `dd1c2590`):

| # | Route | Page | Role used | 403 check with |
| --- | --- | --- | --- | --- |
| P01 | `/dang-nhap` | Sign in | signed out | — |
| P02 | `/dang-ky` | Register | signed out | — |
| P03 | `/doi-mat-khau` | Change password (incl. temporary-password gate) | STUDENT, staff | — |
| P04 | `/` | Student home / staff home | STUDENT; HOUSING_MANAGER | — |
| P05 | `/ho-so` | Own profile (edit, status) | STUDENT | HOUSING_MANAGER |
| P06 | `/ho-so/yeu-cau-sua` | Correction request | STUDENT | — |
| P07 | `/ho-so/lich-su` | Profile history | STUDENT | — |
| P08 | `/ho-so/giay-to` | Priority documents | STUDENT | — |
| P09 | `/dot-dang-ky` | Open intakes and form | STUDENT | — |
| P10 | `/ho-so-dang-ky`, `/ho-so-dang-ky/:id` | My applications | STUDENT | — |
| P11 | `/duyet-ho-so` | Profile review queue | HOUSING_MANAGER | STUDENT |
| P12 | `/yeu-cau-sua-ho-so` | Correction queue | SYSTEM_ADMINISTRATOR | HOUSING_MANAGER |
| P13 | `/sinh-vien`, `/sinh-vien/:accountId` | Student search and detail | HOUSING_MANAGER | STUDENT |
| P14 | `/toa-nha`, `/toa-nha/:id` | Buildings | HOUSING_MANAGER | SYSTEM_ADMINISTRATOR |
| P15 | `/phong`, `/phong/:id` | Rooms | HOUSING_MANAGER | — |
| P16 | `/loai-phong`, `/loai-phong/:id` | Room types and capacity form | HOUSING_MANAGER | MAINTENANCE_STAFF |
| P17 | `/tinh-hinh-cho-o` | Occupancy | ACCOMMODATION_STAFF | FINANCE_STAFF |
| P18 | `/lich-su-phong` | Room history | HOUSING_MANAGER | FINANCE_STAFF |
| P19 | `/quan-ly-dot`, `/quan-ly-dot/:id` | Intake management | ACCOMMODATION_STAFF | HOUSING_MANAGER |
| P20 | `/xet-duyet`, `/xet-duyet/:id` | Application review | ACCOMMODATION_STAFF | — |
| P21 | `/khieu-nai` | Appeals | ACCOMMODATION_STAFF | — |
| P22 | any unknown path | Not found | any | — |

## Checklist (one result per item per row)

| Code | Item | PASS means |
| --- | --- | --- |
| C1 | Layout | No horizontal page scroll outside a table wrapper; content within 1024 px; padding 16 px on phones, 24 px from `sm` |
| C2 | Shell | Sidebar from 768 px; ☰ panel on phones opens, closes on overlay tap, Escape and link tap |
| C3 | States | Loading skeleton, empty state (`EmptyState`) and error card with "Thử lại" each seen (error forced by stopping the backend or a mock) |
| C4 | Forms | Labels above inputs, 44 px fields, errors under the field, one primary button, server refusal shows a specific message |
| C5 | Lists and tables | Search row, filters, count, pager; table headers do not wrap; table scrolls inside its card on phones |
| C6 | Language | Every visible string and accessible name switches between Vietnamese and English |
| C7 | Keyboard | All actions reachable by Tab in order; visible focus; dialogs and menu trap focus, close on Escape, return focus |
| C8 | Touch | Primary controls at least 44 px high on phones; nothing overlaps or is cut off |
| C9 | Accessibility scan | Browser axe scan (V1 and V4 only): 0 serious, 0 critical |
| C10 | Access | A role without access sees the 403 page (rows with a 403 check) |

## Layout of the log

```markdown
## RUN-01 · <date> · commit <sha>

Tester: <member>. Backend: real (docker compose, local profile) unless the row says mocks.
Browsers: Chrome <ver>, Edge <ver>, Firefox <ver>; phone <model>, Chrome <ver>; Safari: <ver or NOT TESTED, reason>.

| Row | Route | Role | VP | Br | C1 | C2 | C3 | C4 | C5 | C6 | C7 | C8 | C9 | C10 | Defects | Shot | Note |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| RUN-01-001 | P01 | signed out | V1 | B1 | PASS | — | PASS | PASS | — | PASS | PASS | PASS | 0/0 | — | | | |
```

`—` means the item does not apply to that page, with the reason in the note the first time. Results are only PASS, FAIL, BLOCKED or NOT TESTED (Principle VIII).
