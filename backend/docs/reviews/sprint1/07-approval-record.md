# Approval record: S1-F03 specification, 2026-11-21

**Type:** Verbatim copy of `ask8.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every `approval_ref` that cites this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approvers as stated in the answers:** D-1f "PO duyệt"; D-2 "PO duyệt" (the question also named the frontend lead, who did not sign; answer A defers field names to the frontend lead when the OpenAPI file is sent with the plan). D-3, D-4 and D-5 carry no name; they were addressed to the roles in the summary table.

---

# Xin duyệt đặc tả S1-F03 (xem, sửa, tìm kiếm và lưu trữ hồ sơ sinh viên)

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>` dưới mỗi câu. Chọn một phương án (A, B, ...), ghi "Đồng ý" nếu theo đề xuất, hoặc ghi ý kiến khác. Cột "Ai quyết" cho biết nên hỏi ai.

**Bối cảnh.** Đặc tả S1-F03 ở `specs/003-student-accounts/spec.md` (nhánh `docs/s1-f03-spec`). Đặc tả viết theo Auth v0.4 §10.5. Chức năng **không** tạo tài khoản: sinh viên tự đăng ký và nộp hồ sơ, Housing Manager duyệt (đã có ở S1-F02). S1-F03 lo các việc còn lại:

- sinh viên xem hồ sơ của chính mình;
- nhân viên xem hồ sơ theo vai trò;
- Admin sửa các trường được phép sửa;
- tìm kiếm sinh viên;
- lưu trữ (vô hiệu hóa) và kích hoạt lại tài khoản;
- trang chủ sinh viên.

Nhóm không được tự duyệt đặc tả của mình. Chưa tiêu chí nào được đánh dấu sẵn sàng (`ready`).


| Mã | Nội dung                                                                 | Ai quyết                                | Đang chặn                                              |
| --- | ------------------------------------------------------------------------- | ---------------------------------------- | -------------------------------------------------------- |
| D-1 | Duyệt nội dung đặc tả và 4 đề xuất của nhóm                    | PO / BA                                  | 32 tiêu chí nghiệm thu                                |
| D-2 | Chốt danh sách API của S1-F03 với frontend (SD-07)                    | Chủ dự án và trưởng nhóm frontend | Toàn bộ API của S1-F03                                |
| D-3 | Xác nhận: Admin**không** tạo tài khoản sinh viên                   | Chủ dự án                             | Không chặn; chỉ xác nhận                            |
| D-4 | Nội dung BR-AUTH-147–174, hoặc quy trình quản lý hồ sơ sinh viên | BA                                       | Sinh viên xin sửa thông tin; xem lịch sử thay đổi |
| D-5 | Gộp một tiêu chí bị trùng giữa S1-F02 và S1-F03                   | PO / BA                                  | Một tiêu chí                                          |

---

## D-1. Duyệt nội dung đặc tả và 4 đề xuất của nhóm

### D-1a. Ai được xem trường nào

Bảng dưới tóm tắt quyền xem và sửa từng trường. Phần lớn lấy từ Auth v0.4 §10.5 và các quyết định đã có (BQ-04, BQ-09, §4.3). Những ô ghi **(đề xuất)** là do nhóm tự đặt, vì nguồn chưa nói tới.


| Trường                                          | Sinh viên (đã duyệt) | System Admin                 | Housing Manager | Accommodation Staff    | Finance / Maintenance  |
| ------------------------------------------------- | ------------------------ | ---------------------------- | --------------- | ---------------------- | ---------------------- |
| Mã sinh viên                                    | Xem                      | Xem,**không bao giờ sửa** | Xem             | Xem                    | Xem                    |
| Họ tên, email                                   | Xem                      | Xem,**sửa**                 | Xem             | Xem                    | Xem                    |
| Số điện thoại                                 | Xem,**tự sửa**         | Xem                          | Xem             | Xem                    | Không                 |
| Khoa, chương trình, tình trạng học tập     | Xem                      | Xem,**sửa**                 | Xem             | Xem                    | Không                 |
| Giới tính                                       | Xem                      | Xem,**sửa**                 | Xem             | Xem                    | Không                 |
| Trạng thái hồ sơ, lý do từ chối            | Xem                      | Xem                          | Xem             | Không**(đề xuất)** | Không                 |
| Người duyệt, thời gian duyệt                 | Không                   | Xem                          | Xem             | Không**(đề xuất)** | Không                 |
| Tài khoản đang hoạt động hay đã lưu trữ | Không                   | Xem                          | Xem             | Xem                    | Không**(đề xuất)** |

Trường nào không có trong bảng thì **mặc định không ai được xem**.

**Câu hỏi.** Bảng trên có đúng không?

- **A (đề xuất).** Đồng ý.
- **B.** Cần sửa (ghi rõ ô nào).

==> A

### D-1b. Admin chỉ sửa được hồ sơ **đã duyệt** (đề xuất, AC-S1-F03-002-08)

**Lý do.** Trước khi duyệt, chính sinh viên sửa hồ sơ của mình, còn Housing Manager quyết định duyệt hay từ chối. Nếu Admin sửa xen vào lúc đó, Housing Manager có thể duyệt một nội dung khác với nội dung sinh viên đã nộp.

- **A (đề xuất).** Admin chỉ sửa hồ sơ đã duyệt. Hồ sơ chưa nộp, đang chờ hoặc bị từ chối: Admin không sửa được.
- **B.** Admin sửa được mọi lúc.

==>A

### D-1c. Đổi email không đăng xuất sinh viên (đề xuất, AC-S1-F03-002-11)

**Bối cảnh.** Khi Admin sửa email của một tài khoản, sinh viên phải đăng nhập bằng email mới; email cũ không dùng được nữa. Mật khẩu giữ nguyên.

- **A (đề xuất).** Các phiên đang đăng nhập vẫn giữ nguyên.
- **B.** Đăng xuất mọi phiên của tài khoản đó.

**Lưu ý.** Trong quy trình xử lý "người lạ đăng ký bằng email của người khác" (BR-AUTH-206), Admin vừa sửa email vừa vô hiệu hóa tài khoản. Vô hiệu hóa đã đăng xuất mọi phiên, nên trường hợp đó không bị ảnh hưởng dù chọn A.

==>A

### D-1d. Hồ sơ đang chờ của tài khoản đã lưu trữ thì ẩn khỏi hàng chờ duyệt (đề xuất, AC-S1-F03-004-08)

**Ví dụ.** Sinh viên Lan đã nộp hồ sơ, đang chờ duyệt, thì Admin lưu trữ tài khoản của Lan.

- **A (đề xuất).** Hồ sơ của Lan biến khỏi hàng chờ của Housing Manager. Khi tài khoản được kích hoạt lại, hồ sơ quay lại hàng chờ, nội dung giữ nguyên.
- **B.** Vẫn hiện trong hàng chờ, và Housing Manager vẫn duyệt được.

==>A

### D-1e. Ai được xem hồ sơ **chưa duyệt** (đề xuất, AC-S1-F03-005-06)

- **A (đề xuất).** Chỉ Housing Manager (để duyệt) và System Admin (để quản trị). Accommodation Staff, Finance và Maintenance chỉ thấy hồ sơ đã duyệt; với họ, hồ sơ chưa duyệt coi như không tồn tại.
- **B.** Accommodation Staff cũng được xem hồ sơ chưa duyệt.

==>A

### D-1f. Duyệt toàn bộ đặc tả

Gồm 7 user story và 32 tiêu chí nghiệm thu ở trạng thái nháp. Các điểm chính:

- sinh viên không có cách nào xem dữ liệu của sinh viên khác, kể cả khi sửa đường dẫn hay tham số;
- Admin đổi email sang một email đã có người dùng thì bị từ chối, không phân biệt chữ hoa, chữ thường, kể cả email của tài khoản đã lưu trữ; hai Admin sửa cùng lúc thì chỉ một người thành công;
- tìm kiếm không có kết quả thì trả danh sách rỗng, không báo lỗi;
- Finance và Maintenance không được lọc theo trường họ không được xem (ví dụ số điện thoại), để không đoán ra giá trị bị ẩn;
- lưu trữ chỉ là vô hiệu hóa tài khoản, không xóa gì; email và mã sinh viên vẫn được giữ cho người đó;
- trang chủ sinh viên ở Sprint 1 luôn hiện "chưa được xếp phòng", vì chức năng xếp phòng làm ở Sprint 2.

**Câu hỏi.** Đồng ý cho các tiêu chí nghiệm thu ở trạng thái nháp chuyển sang sẵn sàng, theo các lựa chọn ở D-1a đến D-1e?

==> Đồng ý

Người duyệt (ghi tên hoặc vai trò, và mã xác nhận nếu có):

==> PO duyệt

---

## D-2. Danh sách API của S1-F03 (SD-07)

**Bối cảnh.** Danh sách API và mã lỗi của S1-F02 đã được chốt ở SD-06. S1-F03 cần chốt tương tự, cùng trưởng nhóm frontend. Dạng trả về và mã lỗi dùng chung như đã chốt cho S1-F02.

**Đề xuất:**


| Việc                                                 | Đường dẫn đề xuất                                           | Ai dùng     |
| ----------------------------------------------------- | ------------------------------------------------------------------ | ------------ |
| Xem hồ sơ của mình                                | `GET /api/me/student-profile` (đã có ở S1-F02)                 | Sinh viên   |
| Trang chủ: hồ sơ tóm tắt và trạng thái phòng | `GET /api/me/home`                                                 | Sinh viên   |
| Tìm kiếm sinh viên                                 | `GET /api/students?…`                                             | Nhân viên  |
| Xem hồ sơ một sinh viên                           | `GET /api/students/{accountId}`                                    | Nhân viên  |
| Admin sửa hồ sơ                                    | `PATCH /api/admin/students/{accountId}`                            | System Admin |
| Lưu trữ / kích hoạt lại tài khoản              | `POST /api/admin/accounts/{accountId}/deactivate`, `…/reactivate` | System Admin |

**Mã lỗi:**


| Tình huống                                                                                                                | Mã                           |
| --------------------------------------------------------------------------------------------------------------------------- | ----------------------------- |
| Không có quyền gọi API này (kiểm tra**trước** khi tìm hồ sơ, nên không lộ hồ sơ có tồn tại hay không)   | 403`FORBIDDEN`                |
| Không tìm thấy, là tài khoản nhân viên, hoặc người gọi không được xem hồ sơ đó (cùng một thông báo) | 404`NOT_FOUND`                |
| Email đã được dùng                                                                                                    | 409`EMAIL_ALREADY_USED`       |
| Hồ sơ không ở trạng thái cho phép sửa                                                                               | 409`PROFILE_STATE_CONFLICT`   |
| Hồ sơ vừa bị người khác sửa                                                                                         | 409`PROFILE_VERSION_CONFLICT` |
| Sửa trường không được phép (mã SV, số điện thoại do Admin sửa)                                                | 400`VALIDATION_FAILED`        |

**Câu hỏi.**

- **A (đề xuất).** Đồng ý. Trưởng nhóm frontend chốt tên các trường dữ liệu khi nhóm gửi file OpenAPI cùng bản kế hoạch.
- **B.** Ý kiến khác (ghi rõ).

==> A

Người duyệt (chủ dự án; trưởng nhóm frontend):

==> PO duyệt

---

## D-3. Xác nhận: Admin không tạo tài khoản sinh viên

**Bối cảnh.** Yêu cầu viết đặc tả S1-F03 nói "tạo sinh viên là việc của System Admin (PR-AUTH-08)". Nhưng chủ dự án và BA đã quyết định khác:

- BQ-25 và BQ-26: sinh viên tự đăng ký;
- BQ-29e: sinh viên tự nhập hồ sơ;
- BQ-34: bỏ nhập file CSV/XLSX.

Auth v0.4 cũng đã bỏ PR-AUTH-08. Nhóm viết đặc tả theo các quyết định này, không theo yêu cầu.

**Câu hỏi.**

- **A (đề xuất).** Giữ như hiện tại: chỉ có tự đăng ký.
- **B.** Thêm lại chức năng Admin tạo tài khoản sinh viên. Việc này cần quyết định mới của chủ dự án, kèm sửa Auth v0.4 và S1-F02.

==> A

---

## D-4. Quy trình quản lý hồ sơ sinh viên

**Bối cảnh.**

- Auth nhắc tới các quy tắc BR-AUTH-147–149, 151–153 và 162–174 nhưng chưa có nội dung. Ở BQ-21, BA trả lời "chưa có thông tin".
- Vì vậy chưa có quy trình cho các việc như:
  - sinh viên xin sửa họ tên hoặc email bị sai sau khi đã duyệt;
  - sinh viên xem lịch sử thay đổi hồ sơ của mình;
  - thông báo cho sinh viên khi Admin sửa hồ sơ.
- Nhóm **không** tự nghĩ ra các quy trình này. Hiện tại chúng chưa có trong hệ thống. Trong lúc chờ, sinh viên liên hệ Admin trực tiếp.

**Câu hỏi.**

- **A.** BA gửi nội dung các quy tắc trên, hoặc mô tả quy trình mong muốn.
- **B (đề xuất cho Sprint 1).** Sprint 1 không làm các việc này; chuyển sang Sprint 2 hoặc sau.

==> Hãy gợi ý cho chúng tôi quy trình cho các việc trên

---

## D-5. Gộp một tiêu chí bị trùng

**Bối cảnh.** Tiêu chí "sinh viên chỉ tự sửa số điện thoại sau khi được duyệt" có ở hai nơi:

- AC-S1-F03-002-02, bản nháp cũ;
- AC-S1-F02-013-08, đã được duyệt.

Hai tiêu chí giống hệt nhau; giữ cả hai thì có hai bộ kiểm thử cho cùng một việc.

**Câu hỏi.**

- **A (đề xuất).** Giữ AC-S1-F02-013-08 và đánh dấu AC-S1-F03-002-02 là "đã được thay thế".
- **B.** Giữ cả hai.

==> A
