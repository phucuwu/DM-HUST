# Approval record: S2-F12 round 3, the blockers of slices S4 to S10, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f12-r3.md`, the round-3 question sheet at the repository root, which is not committed. The user filled the answers in the sheet and relayed them on 2026-12-06 with the message "Ok mở cho S2 và S3, đồng thời code tiếp phần còn lại của S2-F12". Each answer stands under the section addressed to one role (Lead, Architect, PO, C and D, Frontend lead). The answers carry no name or date; they are recorded as that role's, relayed by the user. The copy is in the section "Answered sheet".

**Numbering:** `09-` follows `08-approval-record-s2-f12.md`.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| L-1 | "ủy quyền cho agent lựa chọn phương án tốt nhất" | The lead delegates the mail transport choice. A chose (S4 tasks): Spring Boot Mail (`spring-boot-starter-mail`) behind a `CredentialMail` port, settings `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM` from the environment, sent only after commit. Tests use a recording test double, so no test mail server dependency is added. The provider, sender address and secret holder are operations settings, not code |
| L-2 | "2" | S2-PLAT-RL is estimated at 2 points |
| L-3 | "Đồng ý" | From S5, `DMS_RATE_LIMIT_KEY` is required at startup (`RequiredSettingsCheck`), CI's smoke test gets a test key, and the deployment notes list it. The deployment notes are a locked source: an authorized person re-reviews and re-locks them |
| L-4 | "Đồng ý" | S5 policies approved: 20 requests per address per 15 minutes; Forgot password and temporary-password replacement as separate policies, each 30 s apart and at most 5 per 24 h; one identical public response that reveals no account (P-02) |
| L-5 | "A" | The architect gives G6 for `btree_gist` (AR-2), then `chore/s2-lead-deliveries` merges as a whole |
| L-6 | "Đồng ý" | Merge order: #45, #46, #47, the S2 PR, the S3 PR; `chore/s2-lead-deliveries` after #46 |
| AR-1 | "Đồng ý" for G6-S4, G6-S5, G6-S6, G6-S7, G6-S9 and G6-S10 | **G6 OPEN** for each table group of `data-model.md` section 1, as listed in the sheet |
| AR-2 | "Đồng ý" | **G6 OPEN** for `platform/003-btree-gist-extension.xml` |
| PO-1 | "PO xác nhận và chấp thuận khóa nguồn" | The PO approves locking records 06 to 08. The lock itself is run by an authorized person; an agent never runs `trace.py lock`. Until it is run, the registry delta stays unapplied (T020) |
| X-5 | C: "Đồng ý"; D: "Đồng ý" | The C-04 known-label rule (PENDING or APPROVED profile) is agreed |
| F-1 | "Một thành viên sẽ làm frontend sau khi kết thúc toàn bộ phần BE của sprint 2" | The frontend work of 2.03 is done by a team member after the Sprint 2 backend. A keeps a handoff list of UI-facing changes |
| A-1 | (blank) | The Google OAuth clients are not set up yet. S10 code reads its settings from the environment and is tested without Google |

## Answered sheet

# S2-F12 (2.03 + S2-PLAT-RL), vòng 3: những gì còn chặn các đợt S4 đến S10

**Người hỏi:** A · **Ngày:** 2026-12-06 · **Cách trả lời:** ghi ngay sau `==>`, kèm vai trò và ngày, ví dụ `==> Lead, 2026-12-07: Đồng ý phương án A`.

## Tình hình hiện tại


| Đợt | Nội dung                                                               | Trạng thái               | Nhánh / PR                                     |
| ----- | ----------------------------------------------------------------------- | -------------------------- | ----------------------------------------------- |
| S1    | C-01 điều kiện hợp lệ (`StudentEligibility`, `AccountStatusQuery`) | Đã code, chờ merge      | #45 → #46 → #47                               |
| S2    | C-04 nhãn sinh viên (`StudentLabels`), javadoc C-10                   | Đã code, đã push       | `feat/s2-f12-labels` (xếp chồng trên #47)    |
| S3    | Bộ giới hạn tần suất dùng chung (`platform.ratelimit`)            | Đã code, đã push       | `feat/s2-f12-rate-limit` (xếp chồng trên S2) |
| S4    | Email, hạn mật khẩu tạm thời, lý do trên thao tác Sprint 1      | **Bị chặn**              | Câu L-1, L-2, AR-1                             |
| S5    | Khôi phục mật khẩu, liên kết xác nhận                           | **Bị chặn** (sau S3, S4) | Câu L-1, L-3, L-4, AR-1                        |
| S6    | Tài khoản nhân viên, vai trò, danh bạ                             | **Bị chặn**              | Câu L-5, AR-1                                  |
| S7    | Phân công tòa nhà (module housing)                                  | **Bị chặn**              | Câu L-5, AR-1                                  |
| S8    | Chuyển quyền duyệt hồ sơ sang Accommodation Staff                  | **Bị chặn**              | Câu L-5, F-1                                   |
| S9    | File minh chứng hồ sơ                                                | **Bị chặn**              | Câu AR-1                                       |
| S10   | Đăng nhập bằng Google                                               | **Bị chặn**              | Câu A-1, AR-1                                  |

Constitution không cho viết changeset khi nhóm bảng chưa có G6, và agent không được tự coi là đã duyệt. Vì vậy các đợt trên đứng chờ những câu trả lời dưới đây.

## Phần 1. Lead

### L-1. SMTP cho DMS (OPEN-02, chặn S4 và S5)

Đã chốt dùng lại SMTP của nhà cung cấp mà Supabase của nhóm đang dùng (07 L-3). Còn thiếu:

- tên nhà cung cấp, host và port;
- địa chỉ người gửi (From);
- ai giữ secret, và đặt tên biến môi trường. Đề xuất: `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM`;
- test dùng máy chủ mail giả nào. Đề xuất GreenMail, chỉ ở scope test; đây là dependency mới nên cần review CVE.

==> ủy quyền cho agent lựa chọn phương án tốt nhất

### L-2. Ước lượng cho S2-PLAT-RL

Sprint plan ghi "3 + RL chưa estimate". S3 (bộ giới hạn) đã code xong. Phần còn lại của RL là gắn các policy vào S5.

==> 2

### L-3. Bắt buộc `DMS_RATE_LIMIT_KEY` khi khởi động (từ S5)

Ở S3, thiếu secret thì bộ giới hạn từ chối mọi lượt (fail closed), app vẫn khởi động. Khi S5 có bên dùng đầu tiên, đề xuất:

- thêm `DMS_RATE_LIMIT_KEY` vào `RequiredSettingsCheck`;
- thêm một khóa test vào bước smoke test của CI (`.github/workflows/backend-ci.yml`);
- thêm biến này vào `backend/docs/deployment.technical.md`. File này đang bị khóa nguồn, nên người có thẩm quyền phải review và khóa lại.

==> Đồng ý

### L-4. Ngưỡng và phản hồi công khai của các policy S5 (07 L-5, ghi chú 1)

L-5 yêu cầu duyệt rõ, không tự đặt:

- ngưỡng theo địa chỉ: 20 lượt / địa chỉ / 15 phút (06 K-2);
- cách ánh xạ từng bước vào bộ đếm: "quên mật khẩu" và "cấp lại mật khẩu tạm thời" là hai policy riêng; mỗi email cách nhau 30 giây, tối đa 5 lượt / 24 giờ;
- phản hồi công khai giống hệt nhau, không lộ việc tài khoản có tồn tại hay không (P-02).

==> Đồng ý

### L-5. Nhánh `chore/s2-lead-deliveries` (danh mục quyền, chặn S6, S7, S8 và AC 012-01)

Nhánh này mang danh mục quyền Sprint 2, nhưng có changeset `platform/003-btree-gist-extension.xml` chưa có G6.

- A. Kiến trúc sư cho G6 cho `btree_gist` (câu AR-2), rồi merge cả nhánh.
- B. Chuyển changeset `btree_gist` sang nhánh của D; merge phần còn lại (danh mục quyền, chính sách khóa và thử lại) ngay.

==> A

### L-6. Merge các PR

Thứ tự đề xuất: #45 → #46 → #47 → PR của S2 → PR của S3. `chore/s2-lead-deliveries` merge sau #46.

==> Đồng ý

## Phần 2. Kiến trúc sư

### AR-1. G6 cho từng nhóm bảng (OPEN-12)

Thiết kế ở `specs/012-s2-account-administration/data-model.md` mục 1 và 3. Mỗi nhóm cần kết luận riêng trước changeset đầu tiên của nó.


| Nhóm  | Bảng / thay đổi                                                                                                                                                                               | Đợt |
| ------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ----- |
| G6-S4  | `user_account.temporary_password_expires_at` và CHECK `temporary_password_expires_at IS NULL OR must_change_password`                                                                           | S4    |
| G6-S5  | `account_action_link` (mục đích, `secret_digest` UNIQUE, hạn, đã dùng / vô hiệu, lý do) và partial unique index "mỗi tài khoản và mục đích chỉ có một liên kết đang mở" | S5    |
| G6-S6  | `user_account.full_name_search` (backfill cho Staff) và index; thay CHECK lý do thu hồi session để thêm `ROLE_CHANGED` (drop rồi add, hai changeset)                                      | S6    |
| G6-S7  | `staff_scope` (revision) và `staff_building_assignment` (partial unique `(account_id, building_id)` khi `ended_at IS NULL`), trong module housing                                               | S7    |
| G6-S9  | `profile_evidence_file` (bytea, phiên bản bất biến, PDF/JPEG/PNG, tối đa 5 MB, sha256)                                                                                                     | S9    |
| G6-S10 | `google_identity` (PK `account_id`, UNIQUE `(issuer, subject)`) và `oauth_authorization_request`                                                                                                | S10   |

==> G6-S4: Đồng ý
==> G6-S5:Đồng ý
==> G6-S6:Đồng ý
==> G6-S7:Đồng ý
==> G6-S9:Đồng ý
==> G6-S10:Đồng ý

### AR-2. G6 cho `btree_gist` (nếu L-5 chọn A)

==> Đồng ý

## Phần 3. PO

### PO-1. Khóa nguồn (07 K-1)

Cần người có thẩm quyền review và khóa các biên bản 06, 07 và 08 trong `docs/traceability/source-lock.json`. Có khóa rồi mới cập nhật registry cho S1 (task T020). Agent không chạy `trace.py lock`.

==> PO xác nhận và chấp thuận khóa nguồn

## Phần 4. C và D

### X-5. Quy tắc nhãn "known" của C-04

Mã sinh viên chỉ là duy nhất khi hồ sơ ở trạng thái PENDING hoặc APPROVED. Hồ sơ REJECTED có thể mang mã của người khác. Vì vậy `StudentLabels` chỉ trả `Known` cho sinh viên có hồ sơ PENDING hoặc APPROVED; mọi id còn lại là `Unknown`. Tài khoản đã bị vô hiệu hóa vẫn có nhãn, vì C cần tính tiền cho cựu sinh viên.

==> C: Đồng ý
==> D: Đồng ý

## Phần 5. Frontend lead

### F-1. Bàn giao giao diện cho 2.03 (sprint plan ghi Fullstack)

A chỉ làm backend. Cần người làm các phần giao diện sau:

- màn hình quản trị tài khoản nhân viên;
- nhập lý do khi vô hiệu hóa, kích hoạt lại hoặc đặt lại mật khẩu;
- trang quên mật khẩu và cấp lại mật khẩu tạm thời;
- nút Google;
- đổi điều hướng duyệt hồ sơ sang Accommodation Staff (S8).

==> Một thành viên sẽ làm frontend sau khi kết thúc toàn bộ phần BE của sprint 2

## Phần 6. A (chính mình)

### A-1. Google OAuth client (OPEN-11, chặn S10)

Tạo client theo `huong-dan-google-oauth-s2-f12.md`. Chỉ ghi lại **tên** biến môi trường đã đặt và môi trường nào đã có; **không** ghi secret vào đây.

==>
