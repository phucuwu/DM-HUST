# Approval record: S1-F03 plan items K-1 to K-5, 2026-11-21

**Type:** Verbatim copy of `ask11.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every reference to this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approvers as stated:** K-3 "PO"; overall "PO". K-4 was addressed to the frontend lead; its answer "A" carries no name.

---

# Xin duyệt 5 mục của bản kế hoạch S1-F03 (hồ sơ sinh viên)

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>` dưới mỗi câu. Chọn một phương án (A, B, ...), ghi "Đồng ý" nếu theo đề xuất, hoặc ghi ý kiến khác. Cột "Ai quyết" cho biết nên hỏi ai.

**Bối cảnh.** Nhóm đã viết xong bản kế hoạch cho S1-F03 (`specs/003-student-accounts/plan.md`, nhánh `docs/s1-f03-profile-processes`). Trước khi viết code, còn 5 mục cần con người duyệt. Nhóm không được tự duyệt.


| Mã | Nội dung                                                                      | Ai quyết                      | Đang chặn                                                  |
| --- | ------------------------------------------------------------------------------ | ------------------------------ | ------------------------------------------------------------ |
| K-1 | Thêm bảng và cột mới vào thiết kế cơ sở dữ liệu (ERD v1 bản 4)    | PO                             | Yêu cầu sửa, lịch sử, dòng báo                        |
| K-2 | Cho phép module sinh viên đọc trực tiếp một "bảng xem" về tài khoản | PO / kiến trúc sư           | Tìm kiếm sinh viên                                        |
| K-3 | 4 API mới, 1 trường mới và 2 mã lỗi mới                                | PO và trưởng nhóm frontend | Yêu cầu sửa, lịch sử, dòng báo                        |
| K-4 | Tên các trường dữ liệu của 7 API đã chốt                             | Trưởng nhóm frontend        | Frontend tích hợp                                          |
| K-5 | Ba thay đổi kéo theo sang S1-F02                                            | PO                             | Lịch sử, hàng chờ duyệt, lưu trữ và kích hoạt lại |

---

## K-1. Thêm dữ liệu mới vào thiết kế cơ sở dữ liệu (ERD v1 bản 4)

**Bối cảnh.** Ba quy trình đã duyệt ở `ask9.md` và `ask10.md` cần lưu thêm dữ liệu. Theo quy định của dự án, mọi bảng mới phải được người duyệt trước khi tạo (cổng G6). Nhóm đã tự kiểm tra lại với Auth v0.4 và thiết kế hiện có, không thấy chỗ nào lệch.

**Đề xuất.**

1. **Bảng mới "yêu cầu sửa hồ sơ".** Mỗi dòng gồm:

   - sinh viên gửi yêu cầu;
   - trạng thái (Đang chờ, Đã chấp nhận, Bị từ chối);
   - các trường xin sửa và giá trị mới;
   - lý do;
   - thời điểm gửi;
   - người quyết định, thời điểm và lý do (bắt buộc khi từ chối).

   Ràng buộc:

   - cơ sở dữ liệu tự chặn để mỗi sinh viên chỉ có **một** yêu cầu đang chờ, kể cả khi gửi hai lần cùng lúc;
   - không bao giờ xóa dòng.
2. **Thêm một cột vào hồ sơ sinh viên:** thời điểm sinh viên mở trang lịch sử lần gần nhất. Cột này dùng để tắt dòng báo "Admin đã sửa hồ sơ".
3. **Không thêm bảng cho lịch sử.** Lịch sử đọc từ nhật ký hệ thống đang có. Mỗi lần sửa hồ sơ, nhật ký ghi thêm **vai trò** của người sửa tại thời điểm đó, không ghi tên.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý.
- **B.** Cần sửa (ghi rõ).

==>A

---

## K-2. Module sinh viên đọc "bảng xem" về tài khoản

**Bối cảnh.**

- Hệ thống chia thành các module. Theo quy tắc của dự án, một module chỉ được dùng dữ liệu của module khác qua các hàm mà module đó công bố, **không** được đọc thẳng bảng của module khác.
- Email và trạng thái tài khoản (đang hoạt động hay đã lưu trữ) nằm ở module tài khoản. Hồ sơ sinh viên nằm ở module sinh viên.
- Chức năng **tìm kiếm sinh viên** phải lọc theo email và trạng thái tài khoản **cùng lúc** với các trường hồ sơ, rồi chia trang. Nếu chỉ dùng hàm công bố thì không chia trang đúng được.

**Đề xuất.** Module tài khoản công bố một **"bảng xem" chỉ để đọc**, tên `account_directory`, gồm 4 cột: mã tài khoản, email, loại tài khoản, đang hoạt động hay không. Bảng xem này:

- **không** chứa mật khẩu, khóa đăng nhập hay phiên đăng nhập;
- được ghi rõ là một phần "công bố" của module tài khoản;
- là bảng duy nhất của module tài khoản mà module sinh viên được đọc. Có kiểm thử tự động để chặn việc đọc thêm bảng khác.

Đây là một **ngoại lệ** so với quy tắc module, nên cần được duyệt.

**Các cách khác nhóm đã cân nhắc và không chọn:**

- Chép email và trạng thái sang hồ sơ sinh viên: hai nơi cùng giữ một dữ liệu, dễ lệch nhau.
- Chuyển chức năng tìm kiếm sang module tài khoản: module tài khoản sẽ phải biết về hồ sơ sinh viên.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý ngoại lệ này.
- **B.** Không đồng ý; nhóm đề xuất cách khác.

==>A

---

## K-3. Bốn API mới, một trường mới và hai mã lỗi mới

**Bối cảnh.** Danh sách API đã duyệt ở `ask8.md` (SD-07) có từ trước khi ba quy trình mới được duyệt. Vì vậy cần duyệt thêm phần dưới đây, theo cùng cách đã làm với SD-07.

**API mới:**


| Việc                                                                 | Đường dẫn                                                          | Ai dùng     |
| --------------------------------------------------------------------- | ---------------------------------------------------------------------- | ------------ |
| Gửi yêu cầu sửa; xem các yêu cầu của mình                    | `POST`, `GET /api/me/student-profile/correction-requests`              | Sinh viên   |
| Xem lịch sử thay đổi hồ sơ (mở trang này sẽ tắt dòng báo) | `GET /api/me/student-profile/history`                                  | Sinh viên   |
| Danh sách yêu cầu đang chờ                                       | `GET /api/admin/correction-requests?status=OPEN`                       | System Admin |
| Chấp nhận / từ chối yêu cầu                                     | `POST /api/admin/correction-requests/{requestId}/approve`, `…/reject` | System Admin |

**Trường mới:** trang chủ sinh viên (`GET /api/me/home`) có thêm `adminChangeNotice`. Trường này mang ngày Admin sửa gần nhất, hoặc để trống nếu không có gì cần báo.

**Mã lỗi mới:**


| Tình huống                                 | Mã                                    |
| -------------------------------------------- | -------------------------------------- |
| Đã có một yêu cầu đang chờ           | 409`CORRECTION_REQUEST_ALREADY_OPEN`   |
| Yêu cầu đã được người khác xử lý | 409`CORRECTION_REQUEST_STATE_CONFLICT` |

**Lưu ý.** Mở trang lịch sử cũng ghi lại thời điểm xem để tắt dòng báo. Nhóm chọn cách này để frontend chỉ cần gọi một API. Cách khác là thêm một API riêng "đánh dấu đã xem".

**Câu hỏi.**

- **A (đề xuất).** Đồng ý.
- **B.** Dùng một API riêng để đánh dấu đã xem.
- **C.** Ý kiến khác (ghi rõ).

==>A

Người duyệt (PO; trưởng nhóm frontend):

==>PO

---

## K-4. Tên các trường dữ liệu của 7 API đã chốt

**Bối cảnh.** Ở `ask8.md` (D-2), PO đã duyệt danh sách đường dẫn và mã lỗi, và nói trưởng nhóm frontend sẽ chốt tên trường khi nhóm gửi file OpenAPI. File đó là `specs/003-student-accounts/contracts/student-api.yaml`.

**Các tên chính:**

- **Hồ sơ:** `accountId`, `studentId`, `fullName`, `email`, `phone`, `faculty`, `academicProgram`, `enrollmentStatus`, `gender`, `profileStatus`, `rejectionReason`, `reviewedAt`, `reviewedByRole`, `accountStatus`, `version`.
- **Tìm kiếm:** các tham số lọc `studentId`, `name`, `email`, `phone`, `faculty`, `program`, `enrollmentStatus`, `gender`, `accountStatus`, `profileStatus`, cùng `sort`, `page`, `size`.
- **Trang chủ:** `profile`, `room.state` (Sprint 1 luôn là `UNASSIGNED`).
- **Lưu trữ và kích hoạt lại:** kết quả trả về có `accountStatus` và `changed`. Nếu tài khoản đã ở trạng thái đó rồi thì `changed` là `false`.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý các tên trên.
- **B.** Cần đổi (ghi rõ tên cũ và tên mới).

Người duyệt (trưởng nhóm frontend):

==>A

---

## K-5. Ba thay đổi kéo theo sang S1-F02

**Bối cảnh.** S1-F02 (đăng ký, đăng nhập, duyệt hồ sơ) đã được duyệt và đang được làm. S1-F03 cần S1-F02 làm thêm ba việc nhỏ. Vì việc này làm thay đổi phần đã duyệt của S1-F02, nên cần PO đồng ý.

1. **Nhật ký hồ sơ:** khi nộp, duyệt, từ chối hồ sơ hoặc khi sinh viên sửa số điện thoại, nhật ký ghi rõ từng trường cũ và mới, kèm **vai trò** người thực hiện. Đây là nguồn dữ liệu của trang lịch sử.
2. **Hàng chờ duyệt của Housing Manager:** ẩn hồ sơ của tài khoản đã lưu trữ. Đây là điều đã duyệt ở D-1d (`ask8.md`).
3. **Module tài khoản thêm hai chức năng:**

   - kích hoạt lại tài khoản;
   - Admin sửa email.

   Chức năng vô hiệu hóa (lưu trữ) đã có sẵn trong S1-F02.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý. Nhóm cập nhật danh sách công việc của S1-F02 cho khớp.
- **B.** Không sửa S1-F02; S1-F03 tự làm phần còn thiếu khi tới lượt.

==>A

---

Người duyệt chung (ghi tên hoặc vai trò, và mã xác nhận nếu có):

==>PO
