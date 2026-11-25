# Design

Notes on how the UI looks, so new screens stay consistent.

## Product

- Dormitory management for HUST. Students register, submit their profile and check it, mostly on
  phones. Staff (Housing Manager, Accommodation, Finance, Maintenance, System Administrator) work
  mostly on desktop.
- Roles and what each may see: `backend/docs/ba/access-control-matrix.md`.

## Look

- Flat: light grey page (`--background`), white cards and bars (`--surface`), thin borders, no
  shadows except popovers and the mobile menu.
- One accent color: HUST red `#b91c1c` (`--primary` in `src/index.css`). Used for the selected
  nav item, primary buttons and focus. Don't add other accent colors.
- Font: Inter (one font, weights 400/500/600). Defined once as `--app-font`.
- Radius: 12px (`rounded-xl`) for items 40px and taller, 8px (`rounded-lg`) below that.
- Danger actions (sign out, deactivate) use the light red style: `bg-danger-bg text-danger`.
- Notices: errors light red (`bg-danger-bg`), warnings like an expired session light amber
  (`bg-warning-bg`).
- Status badges: small pill with a dot. Green (`bg-success-bg`) for active/ok states like
  "Đang ở", amber for pending ones like "Chưa nhận phòng". These are status colors, not accents.
- Empty fields show "Chưa cập nhật" in muted text.
- No dark mode for now.

## App shell

- Desktop (≥768px): sidebar on the left, 240px wide, with the logo and nav. Header on top of the
  content with the user menu on the right.
- Phone: header with ☰, logo and user menu. ☰ opens the same nav as a panel sliding in from the
  left (overlay `bg-black/15`, closes on overlay tap, Escape or link tap).
- Content max width 1024px (`max-w-5xl`), padding 16px on phones, 24px from `sm`.

## Shared states

- Loading: skeleton blocks shaped like the content, spinner only for full-page checks.
- Error: card with icon, short reason and a "Thử lại" button. The user stays signed in.
- 403 / 404: centered icon, title, one sentence and "Về trang chủ".

## Screens

- Sign-in and registration: one centered card with logo, title, notices and the form. The
  forgotten-password line sits under the button.
- Change password: one card inside the shell; the temporary-password note on top.
- Profile status: one card with a status badge and a sentence.
- Student home: one column, room state first, then the profile summary.
- Staff home: greeting, role names, then one card per role with an icon and a number.
- Forms: labels above inputs, 44px fields, errors under the field in red, one primary button.

## Logo

Placeholder "K" mark until the team has a logo.
