# Approval record: S2-F12 round 4, reviews of slices S7 to S10, 2026-12-07

**Type:** a verbatim copy of `ask-s2-f12-r4.md`, the round-4 question sheet at the repository root, which is not committed. The user filled the answers in the sheet and relayed them on 2026-12-07 with the message "đã chốt". Each answer stands under the section addressed to one role (Architect, Lead, PO, B, C and D, Frontend). The answers carry no name or date; they are recorded as that role's, relayed by the user. The copy is in the section "Answered sheet".

**Numbering:** `10-` follows `09-approval-record-s2-f12.md`.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| AR-1 | "A" | **G6-S8 OPEN** for `student-005` (add `student.reviewed_by_role`), `student-006` (backfill `HOUSING_MANAGER`) and `student-007` (its CHECK) |
| AR-2 | "A" | The S7 design is accepted: a role change that removes Accommodation Staff ends the building assignments in its own transaction through `identity.contract.RoleRemovalParticipant`, which housing implements. It replaces the R-13 grant-time filter |
| AR-3 | "A" | `oauth_authorization_request.binding_digest` is accepted (G6-S10 covers it) |
| L-1 | "A" | The Google starts are CSRF-protected POST endpoints that return the authorization URL, instead of the outline's GET redirect |
| L-2 | "A" | No PKCE: the confidential client exchanges the code with its secret |
| L-3 | "A" | Evidence removal is `POST /api/me/profile/evidence-files/{slot}/remove` (BR-AUTH-68: no DELETE under `/api/me`) |
| L-4 | "A" | The lead accepts `RoleHolders`, `RoleRemovalParticipant`, `AccountStatusQuery`, C-11 `AuditEntry.reason` and `LinkedIdentitySignIn` |
| L-5 | "B" | A opens the PR of `chore/s2-lead-deliveries` |
| L-6 | (blank) | Open: an authorized person still adds `DMS_RATE_LIMIT_KEY`, `DMS_MAIL_*`, `DMS_FRONTEND_BASE_URL` and `DMS_GOOGLE_*` to the locked `backend/docs/deployment.technical.md` and re-locks it |
| PO-1 | "Ủy quyền cho agent của A chạy" | **Not applied.** The repository rules (`AGENTS.md` rule 5; constitution, traceability) forbid an agent to run `trace.py lock` under any delegation. The lock stays with an authorized person; the registry delta (T020) waits for it |
| PO-2 | "A" | Evidence files stay for APPROVED profiles only; a PENDING student gets 403 `PROFILE_NOT_APPROVED` |
| X-1 | "Đồng ý" | B and D agree C-01 as built |
| X-2 | "Đồng ý" | B agrees C-02 `ProfileEvidence` as built |
| X-3 | "Đồng ý" | C and D agree C-03 `AccommodationScope` as built, with `lockedOf` |
| X-4 | "Đồng ý" | C and D confirm the C-04 known-label rule (PENDING or APPROVED profile) |
| F-1 | "Đồng ý" | The frontend accepts the S8 revision of `actorRole` and `reviewedByRole` in `student-api.yaml` |
| F-2 | "Đồng ý" | The frontend accepts the handoff table S4 to S10 (`contracts/http-api.md` section 4) |

## Answered sheet

# S2-F12 (2.03 + S2-PLAT-RL), vòng 4: những gì cần người khác duyệt

**Người hỏi:** A · **Ngày:** 2026-12-07 · **Cách trả lời:** ghi ngay sau `==>`, kèm vai trò và ngày. Ví dụ: `==> Kiến trúc sư, 2026-12-08: Đồng ý mở G6-S8`.

Code S1 đến S10 đã xong. 12 PR #45 đến #56 đều xanh CI; từ #50 trở đi vẫn là draft. Mỗi PR dựa trên PR trước, nên phải merge theo thứ tự #45 → #56.

Agent không tự duyệt và không tự merge. Các câu dưới đây là những chỗ cần người có thẩm quyền quyết.

**Câu chặn merge: AR-1** (#54, kéo theo #55 và #56).

## Phần 1. Kiến trúc sư (AR)

### AR-1. Mở G6-S8 — chặn merge #54, và do đó #55, #56

S8 chuyển quyền duyệt hồ sơ từ Housing Manager sang Accommodation Staff. Theo quyết định ghi đúng vai người duyệt của A (research R-19), S8 thêm một cột:

- `student-005`: thêm `student.reviewed_by_role` (varchar 30);
- `student-006`: điền `HOUSING_MANAGER` cho mọi hồ sơ đã duyệt ở Sprint 1. Giá trị này đúng sự thật, vì Sprint 1 chỉ Housing Manager có quyền duyệt;
- `student-007`: CHECK — có `reviewed_by` thì phải có vai; vai chỉ là `HOUSING_MANAGER` hoặc `ACCOMMODATION_STAFF`.

Biên bản 09 AR-1 chỉ mở G6 cho S4, S5, S6, S7, S9, S10, vì S8 ban đầu không đổi schema.

- A. Mở G6-S8 với ba changeset trên.
- B. Không mở; đề xuất cách khác (ghi rõ).

==> A

### AR-2. S7: kết thúc phân công tòa nhà khi gỡ vai (thay thiết kế R-13)

Thiết kế cũ (R-13) tính phân công là hợp lệ khi `assigned_at` không sớm hơn lần cấp vai Accommodation Staff hiện tại. Bản đã code làm khác:

- identity khai báo `identity.contract.RoleRemovalParticipant`, housing cài đặt (cùng kiểu với `RoomReservationProbe`);
- khi đổi vai mà gỡ Accommodation Staff, identity gọi housing **trong cùng giao dịch**, sau khi đã khóa `user_account`;
- housing khóa `staff_scope` rồi kết thúc mọi phân công (`end_reason = ROLE_REMOVED`) và tăng revision.

Thứ tự khóa: `role` → `user_account` → `staff_scope` → các hàng phân công. Identity vẫn không phụ thuộc housing.

Lý do đổi: với cách cũ, revision không đổi khi gỡ vai, và mỗi lần đọc phạm vi phải gọi sang identity. Cách mới đúng với cơ sở của AC 008-07 mà PO đã nhận ("revoked in the role-change transaction").

- A. Đồng ý thiết kế mới.
- B. Quay lại thiết kế R-13.

==>A

### AR-3. S10: thêm cột `binding_digest` vào `oauth_authorization_request`

Callback từ Google là chuyển hướng chéo trang, nên không dựa được vào cookie phiên DMS. Vì vậy mỗi lần bắt đầu luồng, DMS đặt một cookie ràng buộc trình duyệt (`google_binding`) và lưu SHA-256 của nó vào `binding_digest`. Callback chỉ chấp nhận khi cookie khớp, để chống CSRF đăng nhập.

Cột này không có trong bản nháp `data-model.md`.

- A. Đồng ý.
- B. Không đồng ý (ghi lý do).

==>A

## Phần 2. Lead

### L-1. S10: bắt đầu luồng Google bằng POST thay cho GET

Bản phác thảo hợp đồng ghi `GET /api/auth/google/start?purpose=…` trả 302 sang Google. Bản đã code dùng các endpoint sau, có CSRF:

- `POST /api/auth/google/sign-in-requests`, công khai, giới hạn theo địa chỉ như khôi phục mật khẩu;
- `POST /api/me/google-identity/link-requests`.

Cả hai trả về `{authorizationUrl}`. Nhờ vậy một trang web lạ không tự khởi động được luồng.

- A. Đồng ý.
- B. Quay lại GET (ghi lý do).

==>A

### L-2. S10: không dùng PKCE

Client là loại confidential: server đổi `code` lấy token bằng client secret, và đã có `state`, `nonce`, cookie ràng buộc. Tài liệu hướng dẫn Google OAuth còn để ngỏ PKCE.

- A. Không cần PKCE.
- B. Thêm PKCE trước khi bật trên production.

==>A

### L-3. S9: gỡ file bằng `POST …/{slot}/remove`, không dùng DELETE

BR-AUTH-68 cấm mọi route DELETE dưới `/api/me`, và `NoDeleteOperationIT` kiểm điều này. Thao tác gỡ chỉ đánh dấu `removed_at`; phiên bản file vẫn được giữ.

- A. Đồng ý.
- B. Khác (ghi rõ).

==>A

### L-4. Duyệt các hợp đồng nội bộ mới


| Hợp đồng                     | Gói                  | Nội dung                                                                                                                                        |
| ------------------------------- | --------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| `RoleHolders` (`holds`, `find`) | `identity.contract`   | Housing dùng để kiểm vai của người được phân công và để hiện danh sách Accommodation Staff. Chỉ trả tên, email, trạng thái |
| `RoleRemovalParticipant`        | `identity.contract`   | Xem AR-2                                                                                                                                         |
| `AccountStatusQuery`            | `identity.contract`   | Trạng thái và phân loại tài khoản, có khóa`FOR SHARE`                                                                                   |
| C-11`AuditEntry.reason`         | `platform.audit`      | Lý do của người thao tác, ghi cả cho lượt thành công                                                                                   |
| `LinkedIdentitySignIn`          | `identity` (nội bộ) | Đăng nhập Google dùng cùng điều kiện như đăng nhập mật khẩu                                                                        |

- A. Đồng ý cả năm.
- B. Có góp ý (ghi theo từng dòng).

==>A

### L-5. PR cho nhánh `chore/s2-lead-deliveries`

Nhánh này có bản sửa kỳ vọng của `PrometheusManagementIT` (thêm `-c lock_timeout=5000`). Nó đã được merge vào chuỗi S4, nhưng chưa có PR riêng lên `main`.

- A. Lead tự mở PR.
- B. Để A mở PR.

==>B

### L-6. Cập nhật ghi chú triển khai đang bị khóa

`backend/docs/deployment.technical.md` là nguồn bị khóa; agent không được sửa. Cần người có thẩm quyền thêm các biến sau rồi khóa lại:

- `DMS_RATE_LIMIT_KEY`
- `DMS_MAIL_*`
- `DMS_FRONTEND_BASE_URL`
- `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET`, `DMS_GOOGLE_REDIRECT_URI`

==>

## Phần 3. PO

### PO-1. Chạy khóa nguồn (đã đồng ý ở 09 PO-1)

Cần một người có thẩm quyền chạy. Agent không bao giờ chạy `trace.py lock`. Sau đó A cập nhật registry:

- T020: đánh dấu các AC S2-F12 là `implemented`;
- AC-S1-F02-013-05 đến 013-11: `superseded` bởi 009-01;
- 009-01 và 012-01: ra khỏi trạng thái `blocked`.

Ai chạy, và khi nào?

==> Ủy quyền cho agent của A chạy

### PO-2. S9: sinh viên chưa được duyệt hồ sơ có được tải file minh chứng lên không?

Hiện tại các route file minh chứng không nằm trong allowlist trước duyệt. Sinh viên có hồ sơ PENDING nhận 403 `PROFILE_NOT_APPROVED`, giống khi nộp đơn.

- A. Giữ như hiện tại: chỉ hồ sơ đã duyệt mới tải được.
- B. Cho phép cả hồ sơ PENDING.

==> A

## Phần 4. Thành viên dùng hợp đồng (B, C, D)

### X-1. B và D: C-01 `StudentEligibility`

Đã có code: `read`, `readAll`, `readLocked`, `readAllLocked`.

==> Đồng ý

### X-2. B: C-02 `ProfileEvidence`

- `asOf(accountId, instant)` trả về các phiên bản đang hiệu lực tại thời điểm đó.
- `content(accountId, fileId)` trả về nội dung file.
- B tự kiểm phạm vi duyệt đơn trước khi gọi.

==>Đồng ý

### X-3. C và D: C-03 `AccommodationScope`

- `of(accountId)` đọc một lần cho mỗi request.
- `lockedOf(accountId)` khóa `staff_scope FOR SHARE`, dùng cho thao tác ghi cần kiểm lại phạm vi.
- Revision tăng khi đổi tòa nhà và khi gỡ vai.

==>Đồng ý

### X-4. C và D: quy tắc nhãn C-04

Nhãn `Known` chỉ cho sinh viên có hồ sơ PENDING hoặc APPROVED. Đây là cách A đọc câu trả lời X-4 ở biên bản 07.

==>Đồng ý

## Phần 5. Frontend

### F-1. S8 đổi hợp đồng Sprint 1 đã chốt

- `student-api.yaml`: enum `actorRole` và `reviewedByRole` thêm `ACCOMMODATION_STAFF`.
- Cần cập nhật `frontend/src/api/types.ts` và `actorRoleLabel`.
- Hàng chờ duyệt hồ sơ chuyển sang menu Accommodation Staff; Housing Manager nay nhận 403.

==>Đồng ý

### F-2. Xác nhận bảng handoff S4 đến S10

Bảng nằm ở `specs/012-s2-account-administration/contracts/http-api.md` §4. Riêng S10 cần:

- route `/google/result`, đọc các tham số `outcome` và `reason`;
- Vite proxy cho `/api/auth/google/callback`.

==>Đồng ý
