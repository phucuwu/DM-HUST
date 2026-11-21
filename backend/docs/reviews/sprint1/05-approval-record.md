# Approval record, 2026-11-21

**Type:** Verbatim copy of `can-duyet.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every `approval_ref` that cites this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approvers as stated in the answers:** item 3 "PO review, ngày 21/11/2026"; item 13 "Người xác nhận PO, mã xác nhận 211126". The other items carry no name; they were addressed to the roles in the summary table.

---

# Danh sách những việc cần duyệt trước khi code Sprint 1

Ngày lập: 2026-11-21. Người lập: nhóm phát triển backend DMS.

**Vì sao cần.** Theo quy định dự án (Constitution), không được viết code cho một tiêu chí nghiệm thu (AC) nào khi AC đó chưa được người có thẩm quyền duyệt. Thiết kế có rủi ro cao cũng phải được **người** review; AI tự review không được tính. Tài liệu này gom **mọi việc đang chờ duyệt**, xếp theo người duyệt và theo mức độ ảnh hưởng.

**Cách trả lời.** Ghi ngay sau dấu `==>`: "Duyệt", "Không duyệt" kèm lý do, hoặc ý kiến khác. Mỗi lần duyệt, xin ghi **người duyệt và ngày**, ví dụ: `==> Duyệt — Nguyễn Văn A (PO), 2026-11-25`. Nhóm sẽ ghi các thông tin này vào `docs/traceability/registry.json` làm mã duyệt (`approval_ref`). Nhóm không tự điền mã duyệt.

## Tóm tắt


| #  | Việc                                                                         | Người duyệt                              | Đang chặn                                           | Gấp    |
| -- | ----------------------------------------------------------------------------- | ------------------------------------------- | ----------------------------------------------------- | ------- |
| 1  | Duyệt PR chứa Constitution 2.0.0 và 2.0.1                                  | Chủ dự án                                | Toàn bộ phần đăng nhập S1-F02 (về hình thức) | Vừa    |
| 2  | Xác nhận 5 điều chỉnh A1, A2, A5, A6, A7 trong Constitution              | Chủ dự án                                | Hiệu lực của Constitution                          | Thấp   |
| 3  | Review thiết kế rủi ro cao (C6): FND-28, 29, 37, 38 và ERD v1 bản 2.1–3 | Người review kỹ thuật (không phải AI) | Mọi bảng dữ liệu và code của S1-F02, S1-F04     | **Cao** |
| 4  | Duyệt luồng đăng nhập (điều kiện C4)                                  | Kiến trúc sư hoặc PO                    | Code đăng nhập S1-F02                              | Cao     |
| 5  | Duyệt các lựa chọn kỹ thuật S1-F01 (D-4), gồm mã 405 và 415          | Kiến trúc sư                             | Code S1-F01                                           | **Cao** |
| 6  | Review thay đổi công cụ`trace.py` (D-5)                                   | Kiến trúc sư                             | Cổng kiểm tra cuối (G8)                            | Vừa    |
| 7  | Duyệt các lựa chọn kỹ thuật S1-F02 (B1–B12)                            | Kiến trúc sư                             | Code S1-F02                                           | Cao     |
| 8  | Chốt`error.details` và tên trường phân trang                            | Trưởng nhóm FE + backend                 | Hai AC về envelope của S1-F01                       | Vừa    |
| 9  | Duyệt từng AC của S1-F01 (41 AC)                                           | PO/BA + kiến trúc sư                     | **Mọi code S1-F01**                                  | **Cao** |
| 10 | Duyệt từng AC của S1-F02 (73 AC), kèm 9 đề xuất của nhóm             | PO/BA                                       | **Mọi code S1-F02**                                  | **Cao** |
| 11 | BA sửa Auth v0.3 theo các quyết định mới                                | BA                                          | Không chặn Sprint 1; chặn tài liệu gốc          | Vừa    |
| 12 | BA gửi nội dung BR-AUTH-147–149, 151–153, 162–174                        | BA                                          | Quy tắc sửa hồ sơ sinh viên (S1-F03)             | Vừa    |
| 13 | Xác nhận bản chụp tài liệu nguồn đã review (`source-lock`)           | PO/BA hoặc người giữ tài liệu         | Cổng kiểm tra cuối (G8)                            | Thấp   |

**Thứ tự đề xuất:** 9 và 5 (để bắt đầu S1-F01 ngay), rồi 3, 4, 7, 10 (để mở S1-F02), sau đó các mục còn lại.

---

## A. Chủ dự án

### 1. Duyệt PR chứa Constitution 2.0.0 và 2.0.1

- **2.0.0** (chủ dự án đã chấp nhận ở `ask6.md`): đổi cách đăng nhập sang email và mật khẩu, sinh viên tự đăng ký, Housing Manager duyệt hồ sơ, Google liên kết sau.
- **2.0.1** gồm hai sửa câu chữ, phát hiện khi phân tích chéo tài liệu:
  - **D1.** Liệt kê thêm việc tạo quản trị viên đầu tiên là một cách tạo tài khoản nhân viên. Trước đó câu chữ ghi "chỉ do Admin hoặc seed tạo", mâu thuẫn với chính quy tắc tạo admin đầu tiên.
  - **D2.** Quy tắc "không để lộ một bản ghi có tồn tại hay không" có đúng hai ngoại lệ:

    - đăng ký báo "email đã được dùng" (rủi ro AR-7 mà BA đã chấp nhận);
    - báo trùng một giá trị người dùng vừa gửi, ví dụ mã sinh viên, nhưng không lộ ai đang giữ giá trị đó.

    Ngoại lệ thứ hai do nhóm đề xuất, cần chủ dự án đồng ý.
- **Xem:** `.specify/memory/constitution.md`; giải thích ở `backend/docs/reviews/sprint1/04-constitution-audit.md` §5 và §6.
- **Lưu ý:** chủ dự án đã nói sẽ duyệt PR khi code xong. Nhóm đề nghị duyệt riêng phần 2.0.1 sớm, vì nó quyết định cách viết thông báo lỗi.

==> Đồng ý

### 2. Xác nhận các điều chỉnh trong Constitution

AI đã tự điều chỉnh những điểm dưới đây khi soạn Constitution 1.0.0. Hai điều chỉnh A3 và A4 đã bị các quyết định sau này thay thế, nên không cần duyệt nữa.


| #  | Điều chỉnh                                                                                                                                                    | Đề xuất |
| -- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------- |
| A1 | Đánh số lại nguyên tắc truy vết thành IX (trong bản gốc có hai nguyên tắc cùng số VIII)                                                           | Duyệt     |
| A2 | Đường dẫn theo cách tổ chức thư mục B, mà người dùng đã chọn ngày 2026-11-21                                                                    | Duyệt     |
| A5 | Thứ tự ưu tiên khi các tài liệu nguồn mâu thuẫn: chủ dự án > quyết định BA > đặc tả BA > quy ước > thiết kế được ủy quyền > sơ đồ | Duyệt     |
| A6 | 9 cổng kiểm tra G1–G9 và thang đánh giá trong`04-design-gate.md`                                                                                          | Duyệt     |
| A7 | Ngoại lệ cho phép bảng`room_assignment` có từ Sprint 1, chỉ để đọc                                                                                    | Duyệt     |

==> Đồng ý

---

## B. Người review kỹ thuật (bắt buộc là người)

### 3. Review các phát hiện rủi ro cao và ERD v1 (điều kiện C6)

Các phát hiện dưới đây đã được AI xử lý trong văn bản thiết kế, nhưng quy định dự án yêu cầu **người** kiểm tra lại. Chừng nào chưa có review, không được tạo bảng dữ liệu hay viết code cho phần liên quan.


| Mã                         | Nội dung                                                                                                            | Ảnh hưởng           |
| --------------------------- | -------------------------------------------------------------------------------------------------------------------- | ---------------------- |
| FND-37 (P1)                 | Đăng nhập chạy cùng lúc với việc khóa tài khoản có thể để lại một phiên còn hoạt động          | S1-F02                 |
| FND-38 (P1)                 | Cột phiên bản trên bảng phiên và refresh token có thể làm mất việc thu hồi phiên                       | S1-F02                 |
| FND-28 (P1)                 | Sửa sức chứa loại phòng chạy cùng lúc với tạo phòng                                                       | S1-F04                 |
| FND-29 (P1)                 | Xóa hoặc khóa tòa nhà chạy cùng lúc với tạo phòng                                                         | S1-F04                 |
| FND-30–36, 39–45 (P2, P3) | Các phát hiện nhỏ hơn đã xử lý trong văn bản                                                              | S1-F02, S1-F04, S1-F05 |
| ERD v1 bản 2.1, 2.2, 3     | Chưa có ai review lại độc lập; bản 3 dựng lại toàn bộ phần tài khoản cho đăng nhập bằng mật khẩu | Mọi bảng dữ liệu   |

- **Xem:** `backend/docs/reviews/sprint1/01-diagram-audit.md` §6, §11; `backend/docs/design/erd-v1.md` §4, §7, §11, §12; `04-design-gate.md` §3, §3.1.
- **Trả lời mẫu:** "Đã review FND-37, FND-38 và ERD v1 bản 3 — đóng / còn vấn đề: …", kèm tên người review và ngày.

==>Đã review FND-37, FND-38 và ERD v1 bản 3, chấp thuận, PO review, ngày 21/11/2026

---

## C. Kiến trúc sư

### 4. Luồng đăng nhập (điều kiện C4)

Luồng 7 bước đề xuất ở `specs/002-identity-session/spec.md`, mục "Feature-level sign-in sequence": đăng ký, đăng nhập, kiểm tra tài khoản, tạo phiên, đổi mật khẩu tạm, chờ duyệt hồ sơ, rồi liên kết Google ở Sprint 2. Luồng này thay cho hai sơ đồ cũ D-11 và D-12.

==> Đồng ý

### 5. Lựa chọn kỹ thuật của S1-F01 (D-4)

Xem `specs/001-platform-foundation/research.md`, mục R1–R16. Các điểm chính:

- Maven, Java 21, Spotless; Liquibase là công cụ duy nhất được tạo và sửa bảng.
- Bảo mật mặc định là từ chối mọi yêu cầu; không có form login và không có user mặc định.
- Tài liệu API chỉ mở ở môi trường `local` và `shared-dev`.
- Audit: khi một thao tác bị từ chối và rollback, bản ghi REJECTED được ghi trong giao dịch riêng **sau** rollback.
- Quy tắc ArchUnit phải được chứng minh là bắt được lỗi trên một bộ class cố ý vi phạm.
- CI có 3 job; image Docker chạy bằng user không phải root.
- **Điểm lệch:** giữ mã HTTP 405 và 415 (không có trong `api-specification.md` §5). Phương án còn lại là đổi cả hai thành 400.

==> Đồng ý

### 6. Thay đổi công cụ truy vết `trace.py` (D-5)

Đã thêm tùy chọn `--source-prefix` để công cụ đọc được tài liệu nằm ở `backend/docs/`. Đây là công cụ dùng cho cổng kiểm tra cuối, nên cần người review mã. Xem `tools/traceability/traceability/trace.py` và commit `d79cfcd`.

==> Đồng ý

### 7. Lựa chọn kỹ thuật của S1-F02 (B1–B12)

Xem `specs/002-identity-session/research.md` phần B. Các điểm chính:

- Băm mật khẩu bằng Argon2id. Việc này thêm thư viện Bouncy Castle, cần kiểm tra giấy phép.
- Email không tồn tại vẫn chạy một lần băm giả, để thời gian phản hồi không lộ email nào có tài khoản.
- Bộ đếm khóa đăng nhập theo quy tắc mới ở B4.
- Giới hạn số lần đăng ký lưu trong bộ nhớ: chỉ đúng khi chạy một máy chủ, đủ cho Sprint 1.
- Module `student` và `identity` không phụ thuộc vòng, nhờ một interface do `identity` khai báo và `student` hiện thực.
- Mật khẩu tạm dài 16 ký tự, chỉ hiện một lần.

==> Đồng ý

### 8. Hai chi tiết envelope còn mở (cùng trưởng nhóm frontend)

Các trường chính đã chốt ở SD-06. Còn hai chi tiết:

**a) Hình dạng lỗi theo từng trường** (`error.details`). Đề xuất:

```json
[ { "field": "email", "code": "INVALID_FORMAT", "message": "..." } ]
```

==> Đồng ý đề xuất

**b) Tên các trường phân trang.** Đề xuất: `items`, `page`, `size`, `totalElements`, `totalPages`.

==> Đồng ý đề xuất

---

## D. PO/BA: duyệt từng tiêu chí nghiệm thu (AC)

Mỗi AC phải được duyệt thì mới được code. Để đỡ việc, nhóm đề xuất **duyệt theo user story**: ghi "Duyệt toàn bộ US-…" hoặc liệt kê AC không duyệt. AC đã `deferred` (để sau) hoặc `superseded` (đã bị thay thế) không cần duyệt.

### 9. S1-F01: nền tảng backend (41 AC) ==> Tất cả đều ok

File: `specs/001-platform-foundation/spec.md`.


| Story         | Nội dung                                           | Số AC | Trả lời |
| ------------- | --------------------------------------------------- | ------ | --------- |
| US-S1-F01-001 | Build và CI                                        | 6      | ==>      |
| US-S1-F01-007 | Tạo bảng bằng migration                          | 5      | ==>       |
| US-S1-F01-008 | Health và tài liệu API theo môi trường        | 6      | ==>       |
| US-S1-F01-009 | Cấu hình và bảo vệ bí mật                    | 4      | ==>       |
| US-S1-F01-002 | Ranh giới module                                   | 5      | ==>       |
| US-S1-F01-003 | Quy ước HTTP                                      | 7      | ==>       |
| US-S1-F01-004 | Xóa mềm                                           | 3      | ==>       |
| US-S1-F01-005 | Nhật ký audit                                     | 3      | ==>       |
| US-S1-F01-006 | Lịch nghiệp vụ (múi giờ)                       | 1      | ==>       |
| US-S1-F01-010 | Image Docker (AC-010-02 triển khai đã`deferred`) | 1      | ==>       |

### 10. S1-F02: đăng ký, đăng nhập, duyệt hồ sơ, phiên (73 AC) ==> Tất cả đều ok

File: `specs/002-identity-session/spec.md`. Ba AC đánh dấu (\*) chỉ chuyển sang `ready` được sau khi mục 3 xong.


| Story         | Nội dung                                               | Số AC                 | Trả lời |
| ------------- | ------------------------------------------------------- | ---------------------- | --------- |
| US-S1-F02-010 | Sinh viên tự đăng ký                               | 10                     | ==>       |
| US-S1-F02-011 | Đăng nhập bằng mật khẩu, khóa khi sai 5 lần     | 9 (\* 011-09)          | ==>       |
| US-S1-F02-012 | Đổi mật khẩu, Admin đặt lại mật khẩu           | 5                      | ==>       |
| US-S1-F02-013 | Nộp hồ sơ, Housing Manager duyệt                    | 11                     | ==>       |
| US-S1-F02-003 | Phiên 30 phút, đăng xuất                           | 12 (\* 003-05, 003-06) | ==>       |
| US-S1-F02-001 | Tạo quản trị viên đầu tiên                       | 6                      | ==>       |
| US-S1-F02-005 | Phân quyền theo vai trò                              | 7                      | ==>       |
| US-S1-F02-006 | Ràng buộc tài khoản                                 | 5                      | ==>       |
| US-S1-F02-008 | Luôn còn ít nhất một admin                         | 2                      | ==>       |
| US-S1-F02-009 | Nhật ký, không lộ bí mật                          | 2                      | ==>       |
| US-S1-F02-004 | Tài khoản nhân viên mẫu (chỉ môi trường dev)   | 3                      | ==>       |
| US-S1-F02-002 | AC-002-18 (token không do DMS cấp thì bị từ chối) | 1                      | ==>       |

**Chín đề xuất của nhóm nằm trong các AC trên.** BA chưa từng quyết những điểm này; xin xác nhận hoặc sửa từng điểm:


| AC     | Đề xuất                                                                                                             | Trả lời |
| ------ | ---------------------------------------------------------------------------------------------------------------------- | --------- |
| 010-09 | Đăng ký xong không tự đăng nhập; người dùng tự đăng nhập sau                                            | ==>       |
| 010-11 | Mỗi địa chỉ được đăng ký tối đa**10 lần/giờ** (cấu hình được)                                       | ==>       |
| 011-08 | Tài khoản đang bị khóa nhận cùng thông báo với "sai mật khẩu"                                              | ==>       |
| 012-04 | Admin đặt lại mật khẩu thì người dùng bị đăng xuất khỏi mọi phiên                                      | ==>       |
| 012-05 | Admin không được tự đặt lại mật khẩu của chính mình (phải dùng đổi mật khẩu thường)               | ==>       |
| 013-03 | Mã sinh viên chỉ bị "giữ chỗ" khi hồ sơ đang chờ duyệt hoặc đã duyệt; hồ sơ bị từ chối không giữ | ==>       |
| 013-05 | Duyệt xong có hiệu lực ngay ở thao tác kế tiếp, không cần đăng nhập lại                                  | ==>       |
| 013-09 | Nếu sinh viên sửa hồ sơ trong lúc Housing Manager đang xem, lần duyệt dựa trên bản cũ bị từ chối       | ==>       |
| 001-07 | Cần thêm biến`DMS_BOOTSTRAP_ADMIN_FULL_NAME` (họ và tên admin đầu tiên)                                       | ==>       |

**Chưa cần duyệt lúc này:** S1-F03, S1-F04 và S1-F05 chưa có đặc tả chính thức. Các AC của chúng trong registry mới là bản nháp ban đầu; sẽ gửi duyệt sau khi chạy `/speckit.specify` cho từng chức năng.

---

## E. BA

### 11. Sửa đặc tả Auth v0.3 theo các quyết định mới

Các quyết định ở vòng 5–7 (đăng nhập bằng mật khẩu, tự đăng ký, duyệt hồ sơ, bỏ nhập file CSV) làm **56 quy tắc** trong Auth v0.3 không còn đúng. Nhóm không được tự sửa tài liệu của BA, nên tạm đánh dấu các quy tắc này là "đang tranh chấp" (`disputed`):

- BR-AUTH-01, 05, 42, 46, 73, 78, 79, 80, 84: về đăng nhập SSO và danh tính SSO;
- BR-AUTH-90, 91, 92, 94, 138: về Admin tạo tài khoản sinh viên;
- BR-AUTH-95, 97–137: về nhập file CSV/XLSX.

Việc này **không chặn** Sprint 1, vì không AC nào của Sprint 1 dựa vào các quy tắc trên. Nhưng tài liệu gốc cần được cập nhật để khớp với thực tế. Xem `backend/docs/reviews/sprint1/01-ba-decisions.md` §2.3–§2.5 và §5.1.

==> Chấp nhận, hãy sửa lại đặc tả Auth v0.3

### 12. Nội dung các quy tắc BR-AUTH-147–149, 151–153, 162–174

Ở vòng 5 (BQ-21), BA trả lời "chưa có thông tin". Các quy tắc này chặn hai AC của S1-F03 về sửa hồ sơ sinh viên. Trong lúc chờ, có được làm theo bảng trong Auth v0.3 §10.4 không?

==> Đồng 

### 13. Xác nhận bản chụp tài liệu nguồn (`source-lock`)

Công cụ truy vết cần ghi lại "dấu vân tay" (hash) của bộ tài liệu nguồn **đã được người review**. Nhóm không được tự tạo mã review cho việc này. Xin cho biết ai xác nhận rằng bộ tài liệu dưới đây là bản dùng cho Sprint 1, và mã xác nhận là gì (ví dụ số PR hoặc biên bản họp):

- `backend/docs/ba/**`
- Sprint CSV
- `api-specification.md`
- `architecture.md`

==> Người xác nhận PO, mã xác nhận 211126
