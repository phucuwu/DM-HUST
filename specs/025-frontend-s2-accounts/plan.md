# Implementation Plan: S2-F25 Frontend accounts, recovery and building access

**Spec**: [spec.md](./spec.md) | **Date**: 2026-12-31 | **Status**: Approved with the spec, 2026-12-31

## Technical context

Same stack and shared client as the other frontend features: React, TypeScript strict, Vite, TanStack Query, MSW, Vitest. No new library. Reuses `AuthCard`, `TextInput`, `PasswordInput`, `SubmitButton`, `Notice` (`shared/ui/form.tsx`), `Dialog`, `ConfirmDialog`, `Table`, `SelectField`, `Pager`, `StatusBadge`, `PageTitle`, `EmptyState`, `ErrorState`, `LoadingState`, `format.ts` and the message catalogues.

## Constitution Check

| Item | Result |
| --- | --- |
| I | Each story cites BA sources and the backend story; no new rule. |
| VII | One Vitest test per AC, named with its ID; loading, empty and error states on list pages. |
| IX | S2-F25, 10 stories and 31 ACs are prepared as `draft` registry entries; nothing is marked approved or implemented. |
| X | **Open**: the new routes are not marked AGREED (OPEN-FE-1); no code before that. No token or password is read from a cookie, stored or logged. Unsafe requests carry the CSRF header through the shared client. MSW follows the controllers. |
| II, IV, V, VI | Not applicable: no schema, module or stored data on the client. |
| G4, G5 | Passed 2026-12-31, the user's message "Duyệt cả ba". |
| G7 | `npm ci`, `npm run lint`, `npm run build`, `npm run test:ci` in `frontend/`, per PR. |
| G8 | NOT TESTED. |

## Routes and roles

| Path | Page | Guard |
| --- | --- | --- |
| `/quen-mat-khau` | "Quên mật khẩu" | none |
| `/yeu-cau-mat-khau-tam` | "Xin mật khẩu tạm mới" | none |
| `/reset-password` | "Đặt lại mật khẩu" | none |
| `/temporary-password/confirm` | "Xác nhận cấp mật khẩu tạm" | none |
| `/google/result` | "Đăng nhập Google" | none |
| `/tai-khoan-google` | "Liên kết Google" | signed in; hidden while a gate is open |
| `/tai-khoan-can-bo` | "Tài khoản cán bộ" | `SYSTEM_ADMINISTRATOR` |
| `/phan-cong-toa-nha` | "Phân công tòa nhà" | `ACCOMMODATION_STAFF` |

The pages without a guard sit outside `PublicOnly` and `RequireAuth`, so a signed-in browser can open an email link. The three fixed paths come from the backend and must not be translated.

## Pages and layout (one each)

- **"Đăng nhập" (changed)**: "Quên mật khẩu?" link under the password field; below the sign-in button a divider and a secondary button "Đăng nhập bằng Google"; a last text link "Xin mật khẩu tạm mới".
- **Two request pages**: an `AuthCard` with one email field and one button; after 202 the form is replaced by the fixed notice and a link to "Đăng nhập".
- **"Đặt lại mật khẩu"**: an `AuthCard` with new password, repeat, one button; success or unusable link replaces the form.
- **Confirmation**: an `AuthCard` with one sentence and the button "Xác nhận"; the result replaces them.
- **Google result**: an `AuthCard` with one message and one link.
- **"Liên kết Google"**: one card: status, link time, and the button "Liên kết" when allowed.
- **"Tài khoản cán bộ"**: the list page of `applications/staff/ReviewListPage.tsx`: title and "Tạo tài khoản", a filter box (name, email, role, status), the count, a table (name, email, roles, status), pager. A name opens a detail dialog with the buttons "Đổi vai trò", "Vô hiệu hóa" or "Kích hoạt lại", and "Đặt lại mật khẩu". Create and each action are dialogs; only one dialog is open at a time.
- **"Phân công tòa nhà"**: the same list page: filter box (name, email, status, building), table (name, email, status, building codes, "Sửa tòa nhà" except on the own row), pager. The edit dialog is a checkbox list of buildings and a reason.
- **Student page (changed)**: unchanged layout; its three confirm dialogs gain the reason field.

## Files

| New | Content |
| --- | --- |
| `features/recovery/{api.ts,useLinkToken.ts,ForgotPasswordPage.tsx,ReplacementRequestPage.tsx,ResetPasswordPage.tsx,ConfirmReplacementPage.tsx}` | US-001, 002. `useLinkToken` reads `token`, replaces the address and keeps it in state |
| `features/google/{api.ts,GoogleButton.tsx,GoogleResultPage.tsx,GoogleAccountPage.tsx,redirect.ts}` | US-003, 004. `redirect.ts` wraps `window.location.assign` for tests |
| `features/staffAccounts/{api.ts,StaffAccountsPage.tsx,CreateStaffDialog.tsx,StaffDetailDialog.tsx,RolesDialog.tsx,OneTimePasswordDialog.tsx}` | US-005 to 008 |
| `features/buildingAccess/{api.ts,BuildingAccessPage.tsx,EditBuildingsDialog.tsx}` | US-009, 010 |
| `mocks/{accountHandlers.ts,accounts.ts}` | mock data and handlers |

| Changed | Why |
| --- | --- |
| `features/auth/LoginPage.tsx`, `ChangePasswordPage.tsx`, `permissions.ts`; `app/routes.tsx` | links, expired password, routes and menu |
| `shared/ui/UserMenu.tsx` | "Liên kết Google" |
| `features/students/api.ts`, `StudentPage.tsx`; `mocks/profileHandlers.ts` | reason on deactivate, reactivate, reset; `expiresAt` |
| `api/types.ts`, `api/errors.ts`, `shared/messages.vi.ts`, `messages.en.ts`, `mocks/handlers.ts` | shared |

## Query keys and invalidation

| Key | Data | Invalidated by |
| --- | --- | --- |
| `['staff-accounts', filters, page]` | directory | create, role change, deactivate, reactivate, any refusal of these |
| `['staff-building-access', filters, page]` | access list | building change and its refusals |
| `['google-identity']` | link status | return from a link, link refusal |
| `['me']` | session | password reset (set to signed out), Google sign-in result |
| `['students', …]` | existing | as today |

One-time passwords and tokens are component state only, never query or mutation cache (call `request` directly, as `StudentPage` does). Public calls use `skipRefresh`. Buildings for the filter and dialog come from `GET /api/buildings` (`size=100`, all pages).

## Mock plan

Mock staff accounts with one-hour passwords, roles and building assignments; fixed tokens for a usable and an unusable link; an email that triggers 429 with `Retry-After`; Google status toggles (not available, linked); the callback is not mocked, tests open `/google/result` directly. Deactivate, reactivate and reset handlers must refuse a missing reason, as the backend does.

## Error texts needed (vi and en)

New codes in `errors.ts`: `LINK_UNUSABLE`, `GOOGLE_NOT_CONFIGURED`, `GOOGLE_ALREADY_LINKED`, `SELF_ASSIGNMENT`, `NOT_ACCOMMODATION_STAFF`.

Texts: the codes above; `RATE_LIMITED` with seconds; `LAST_ADMINISTRATOR` reworded to fit role change and deactivation ("Phải còn ít nhất một quản trị viên đang hoạt động."); field details `EXPIRED`, `COMMON`, `TOO_SHORT`, `TOO_LONG`, `REQUIRED`, `EMAIL`, `UNKNOWN_ROLE`, `STUDENT_ROLE`, `DUPLICATE_ROLE`, `NOT_STAFF`, `UNKNOWN_STATUS`, `CONFLICTING`, `REFERENCE_NOT_FOUND`; Google reasons `NOT_LINKED`, `NOT_ELIGIBLE`, `CANCELLED`, `GOOGLE_FAILED`, `REQUEST_INVALID`, `ALREADY_LINKED`, `IDENTITY_IN_USE` and a fallback; the fixed recovery acknowledgement.

## Decisions

1. No detail route for staff accounts (OPEN-FE-2); the dialog uses the list row and updates it from the command response, which has no name or email.
2. The confirmation link is sent only after a button press, so opening it (or a mail scanner) changes nothing.
3. A reload after the token left the address asks to open the email link again.
4. Building changes send only the difference between the shown and chosen buildings.
5. Reasons are at most 500 characters, as `ConfirmDialog` already does (OPEN-FE-3).

## Risks

- The student page today sends no reason, so archive, reactivate and reset fail against the current backend while the mock tests pass. Phase 1 fixes this first.
- Shared files are also edited by sibling features (S2-F24, 026, 027); the later PR updates its branch and runs all tests.
- A passing mock does not prove the backend; check each page against it once. Email and Google need configured settings.
