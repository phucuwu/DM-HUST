# Mobile and desktop UI test log: S3-F20

Format, matrix, routes and checklist: [contracts/ui-test-log-format.md](./contracts/ui-test-log-format.md). Results are only PASS, FAIL, BLOCKED or NOT TESTED (constitution VIII). A row is filled only by the person who ran it; nothing here is copied from an automated run unless the run says so.

## RUN-00 · 2026-12-30 · automated, jsdom (not a browser run)

Commit: `414101da` on `feat/s3-f20-defects`. Runner: Vitest + axe-core 4.14.1 in jsdom, MSW mocks (`src/test/a11y.test.tsx`). Covers C9 for structure only: names, roles, labels, landmarks, ARIA, lists. **Contrast, target size, layout and real viewports are NOT TESTED by this run** (jsdom has no layout).

| Route | Role | Result C9 (jsdom layer) | Note |
| --- | --- | --- | --- |
| P01 | signed out | PASS |  |
| P02 | signed out | PASS |  |
| P03 | STUDENT | PASS |  |
| P04 | STUDENT | PASS |  |
| P04 | HOUSING_MANAGER | PASS |  |
| P05 | STUDENT | PASS |  |
| P06 | STUDENT | PASS |  |
| P07 | STUDENT | PASS |  |
| P08 | STUDENT | PASS |  |
| P09 | STUDENT | PASS | FAIL before `414101da` (DEF-18), PASS after |
| P10 | STUDENT (list) | PASS |  |
| P10 | STUDENT (detail) | PASS | FAIL before `414101da` (DEF-18), PASS after |
| P11 | HOUSING_MANAGER | PASS |  |
| P12 | SYSTEM_ADMINISTRATOR | PASS |  |
| P13 | HOUSING_MANAGER (list) | PASS |  |
| P14 | HOUSING_MANAGER (list) | PASS |  |
| P14 | HOUSING_MANAGER (detail) | PASS |  |
| P15 | HOUSING_MANAGER (list) | PASS |  |
| P15 | HOUSING_MANAGER (detail) | PASS |  |
| P16 | HOUSING_MANAGER (list) | PASS |  |
| P16 | HOUSING_MANAGER (detail) | PASS |  |
| P17 | ACCOMMODATION_STAFF | PASS |  |
| P18 | HOUSING_MANAGER | PASS |  |
| P19 | ACCOMMODATION_STAFF (list) | PASS | FAIL before `414101da` (DEF-18), PASS after |
| P19 | ACCOMMODATION_STAFF (detail) | PASS | FAIL before `414101da` (DEF-18), PASS after |
| P20 | ACCOMMODATION_STAFF (list) | PASS |  |
| P20 | ACCOMMODATION_STAFF (detail) | PASS |  |
| P21 | ACCOMMODATION_STAFF | PASS | FAIL before `414101da` (DEF-18), PASS after |
| P22 | STUDENT | PASS |  |

`/sinh-vien/:accountId` (P13 detail) is not in RUN-00; it is covered only by the browser runs.

## RUN-01 · pending · browser and device run on the cut-off code

**Status: NOT TESTED, pending a human tester.** An agent cannot open a real phone or a desktop browser at the agreed sizes, so no row below has a result. The tester fills the header, then the rows, following [quickstart.md](./quickstart.md) §3.

Tester: _pending_. Commit: _pending_ (the cut-off is `dd1c2590`; use it, or the commit under test, and say which). Backend: real (docker compose, local profile) unless a row says mocks.
Browsers: Chrome _ver_, Edge _ver_, Firefox _ver_; phone _model_, Chrome _ver_; Safari: _ver or NOT TESTED, reason_.

### Coverage to fill (one cell = one row of the detailed table)

V1 360×800, V2 390×844, V3 768×1024, V4 1280×800, V5 1920×1080. B1 Chrome, B2 Edge, B3 Firefox, B4 Android phone (Chrome), B5 Safari iOS. `—` = not in the matrix for this route.

| Route | Path | Role | B1 V1 | B1 V2 | B1 V3 | B1 V4 | B1 V5 | B2 V1 | B2 V4 | B3 V1 | B3 V4 | B4 | B5 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| P01 | `/dang-nhap` | signed out | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P02 | `/dang-ky` | signed out | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P03 | `/doi-mat-khau` | STUDENT, staff | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P04 | `/` | STUDENT; HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P05 | `/ho-so` | STUDENT | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P06 | `/ho-so/yeu-cau-sua` | STUDENT | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P07 | `/ho-so/lich-su` | STUDENT | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P08 | `/ho-so/giay-to` | STUDENT | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P09 | `/dot-dang-ky` | STUDENT | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P10 | `/ho-so-dang-ky, /ho-so-dang-ky/:id` | STUDENT | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |
| P11 | `/duyet-ho-so` | HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P12 | `/yeu-cau-sua-ho-so` | SYSTEM_ADMINISTRATOR | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P13 | `/sinh-vien, /sinh-vien/:accountId` | HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P14 | `/toa-nha, /toa-nha/:id` | HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P15 | `/phong, /phong/:id` | HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P16 | `/loai-phong, /loai-phong/:id` | HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P17 | `/tinh-hinh-cho-o` | ACCOMMODATION_STAFF | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P18 | `/lich-su-phong` | HOUSING_MANAGER | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P19 | `/quan-ly-dot, /quan-ly-dot/:id` | ACCOMMODATION_STAFF | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P20 | `/xet-duyet, /xet-duyet/:id` | ACCOMMODATION_STAFF | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P21 | `/khieu-nai` | ACCOMMODATION_STAFF | pending | pending | pending | pending | pending | pending | pending | pending | pending | — | — |
| P22 | `unknown path` | any | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending | pending if device |

### Detailed rows

| Row | Route | Role | VP | Br | C1 | C2 | C3 | C4 | C5 | C6 | C7 | C8 | C9 | C10 | Defects | Shot | Note |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| RUN-01-001 | | | | | | | | | | | | | | | | | |

## RUN-02 · pending · closing run on the release-candidate commit

Re-runs every RUN-01 FAIL row and the C9 browser scans at V1 and V4 (AC-S3-F20-006-05). Not started.
