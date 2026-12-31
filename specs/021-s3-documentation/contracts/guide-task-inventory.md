# Contract: guide task inventory (PROPOSED)

Baseline `origin/main` `dd1c2590`, 2026-12-30. Routes and roles from `frontend/src/features/auth/permissions.ts`; operations without a screen from the backend controllers. Every guide section maps to one row (AC-S3-F21-005-01, 006-01). Status: PROPOSED (D-01, D-09).

## Student (`docs/guides/huong-dan-sinh-vien.md`)

| Task | Route | Status |
| --- | --- | --- |
| SV-01 Register | `/dang-ky` | on-screen |
| SV-02 Sign in, sign out | `/dang-nhap` | on-screen |
| SV-03 Change password (incl. forced change) | `/doi-mat-khau` | on-screen |
| SV-04 Home | `/` | on-screen |
| SV-05 Fill and submit profile (pre-approval gate) | `/ho-so` | on-screen |
| SV-06 Profile documents | `/ho-so/giay-to` | on-screen |
| SV-07 Request a profile correction | `/ho-so/yeu-cau-sua` | on-screen |
| SV-08 Profile history | `/ho-so/lich-su` | on-screen |
| SV-09 Browse open intakes and apply | `/dot-dang-ky` | on-screen |
| SV-10 My applications: view, edit, withdraw, appeal | `/ho-so-dang-ky`, `/ho-so-dang-ky/{id}` | on-screen |
| SV-11 Switch language | sign-in page, user menu | on-screen |
| SV-90 Room assignment, cancellation request | none (`/api/me/room-assignments…`) | not-yet-available |
| SV-91 Notices and email preference | none (`/api/me/notices`, `/api/me/notification-preference`) | not-yet-available |
| SV-92 Link Google account | none (`/api/me/google-identity…`) | not-yet-available |
| SV-93 Invoices and payments | none (2.07 not built) | not-yet-available |
| SV-94 Forgot password, temporary-password replacement | none (`/api/auth/password-reset-requests`, `/api/auth/temporary-password/…`) | not-yet-available |

## Staff (`docs/guides/huong-dan-can-bo.md`)

Roles: SA System Administrator, HM Housing Manager, AS Accommodation Staff, FS Finance Staff, MS Maintenance Staff.

| Task | Route | Roles (screen) | Status |
| --- | --- | --- | --- |
| CB-01 Sign in, first sign-in with temporary password | `/dang-nhap`, `/doi-mat-khau` | all | on-screen |
| CB-02 Staff home | `/` | all | on-screen |
| CB-03 Search students, open a record | `/sinh-vien`, `/sinh-vien/{id}` | SA, HM, AS, FS, MS | on-screen |
| CB-04 Review student profiles | `/duyet-ho-so` | HM (see note 1) | on-screen |
| CB-05 Profile correction queue | `/yeu-cau-sua-ho-so` | SA (see note 1) | on-screen |
| CB-06 Buildings | `/toa-nha`, `/toa-nha/{id}` | HM write; AS, FS, MS read | on-screen |
| CB-07 Room types | `/loai-phong`, `/loai-phong/{id}` | HM write; AS, FS read | on-screen |
| CB-08 Rooms | `/phong`, `/phong/{id}` | HM write; AS, FS, MS read | on-screen |
| CB-09 Occupancy | `/tinh-hinh-cho-o` | HM, AS | on-screen |
| CB-10 Room rent and capacity history | `/lich-su-phong` | HM, AS | on-screen |
| CB-11 Intake administration | `/quan-ly-dot`, `/quan-ly-dot/{id}` | AS | on-screen |
| CB-12 Application review | `/xet-duyet`, `/xet-duyet/{id}` | AS | on-screen |
| CB-13 Appeals | `/khieu-nai` | AS | on-screen |
| CB-90 Staff accounts, roles, deactivate, reset password | none (`/api/staff-accounts`, `/api/accounts/…`) | SA | not-yet-available |
| CB-91 Staff building access | none (`/api/staff-building-access`) | AS | not-yet-available |
| CB-92 Allocation, check-in, transfer, checkout, cancellation, clearance | none (accommodation routes) | AS | not-yet-available |
| CB-93 Meters, readings, tariffs, billing, invoices, adjustments | none (`/api/finance/…`, opt-in) | FS | not-yet-available |
| CB-94 Debt report and CSV | none (`/api/finance/debt-report`, opt-in) | FS | not-yet-available |
| CB-95 Audit history, notice failures | none (`/api/audit-history`, `/api/notice-failures`) | FS, AS | not-yet-available |
| CB-96 Forgot password, temporary-password replacement | none (recovery routes) | all | not-yet-available |

**Note 1.** The screens give profile review to Housing Manager and the correction queue to System Administrator (`PROFILE_REVIEWER` in `permissions.ts`, marked OPEN-F07-3 / OPEN-F06-7). The Sprint 2 role decision moves profile approval to Accommodation Staff. The guide documents what the running system does at the baseline and flags the difference (question Q-17); it does not describe the target behavior.
