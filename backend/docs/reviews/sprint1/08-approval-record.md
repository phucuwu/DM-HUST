# Approval record: Student Profile Management processes, 2026-11-21

**Type:** Verbatim copy of `ask9.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every reference to this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated:** "PO xác nhận". The record approves the **processes** P-1 to P-3 and their sprint placement (P-4). The acceptance criteria derived from them in `specs/003-student-accounts/spec.md` were written afterwards and need their own approval.

---

# Đề xuất quy trình quản lý hồ sơ sinh viên (trả lời D-4)

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>` dưới mỗi câu. Chọn một phương án (A, B, ...), ghi "Đồng ý" nếu theo đề xuất, hoặc ghi ý kiến khác.

**Bối cảnh.** Ở D-4 (`ask8.md`), BA nhờ nhóm gợi ý quy trình cho ba việc:

- sinh viên xin sửa thông tin bị sai sau khi hồ sơ đã được duyệt;
- sinh viên xem lịch sử thay đổi hồ sơ của mình;
- thông báo cho sinh viên khi Admin sửa hồ sơ.

Dưới đây là đề xuất của nhóm. Nó **chưa có hiệu lực** cho tới khi BA hoặc PO duyệt. Bản kỹ thuật nằm ở `backend/docs/reviews/sprint1/01-ba-decisions.md` §4.11.


| Mã | Nội dung                                   | Ai quyết |
| --- | ------------------------------------------- | --------- |
| P-1 | Sinh viên gửi yêu cầu sửa thông tin   | BA / PO   |
| P-2 | Sinh viên xem lịch sử thay đổi hồ sơ | BA / PO   |
| P-3 | Báo cho sinh viên khi Admin sửa hồ sơ  | BA / PO   |
| P-4 | Làm trong Sprint nào                      | PO        |

---

## P-1. Sinh viên gửi yêu cầu sửa thông tin

**Quy trình đề xuất.**

1. Sinh viên đã được duyệt hồ sơ mở mục "Yêu cầu sửa thông tin".
2. Sinh viên chọn một hoặc nhiều trường mà chỉ Admin được sửa:
   - họ tên;
   - email;
   - khoa, chương trình học, tình trạng học tập;
   - giới tính.
3. Sinh viên nhập giá trị đúng cho từng trường, kèm **lý do (bắt buộc)**, rồi gửi.
4. Mỗi sinh viên chỉ có **một yêu cầu đang chờ** tại một thời điểm.
5. System Admin xem các yêu cầu đang chờ, cũ nhất lên trước, rồi **chấp nhận** hoặc **từ chối kèm lý do**.
6. Khi chấp nhận, hệ thống sửa hồ sơ theo đúng quy tắc sửa hiện có. Ví dụ: email mới đã có người dùng thì không sửa được; yêu cầu vẫn ở trạng thái chờ và Admin thấy lý do.
7. Sinh viên thấy trạng thái yêu cầu (Đang chờ, Đã chấp nhận, Bị từ chối) và lý do.
8. Mọi bước đều ghi nhật ký.

**Không nằm trong quy trình này:**

- **Mã sinh viên:** sửa mã sai là "xử lý ngoại lệ ngoài quy trình thông thường" (BR-AUTH-160). Sinh viên liên hệ phòng quản lý trực tiếp.
- **Số điện thoại:** sinh viên tự sửa được, không cần gửi yêu cầu.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý như trên.
- **B.** Người xử lý yêu cầu là Housing Manager thay vì System Admin.
- **C.** Ý kiến khác (ghi rõ).

==> A

---

## P-2. Sinh viên xem lịch sử thay đổi hồ sơ

**Đề xuất.**

- Sinh viên xem danh sách các thay đổi trên hồ sơ của mình, mới nhất lên trước. Mỗi dòng gồm:
  - thời gian;
  - trường bị thay đổi;
  - giá trị cũ và giá trị mới;
  - **vai trò** của người sửa: chính sinh viên, Housing Manager hoặc System Admin. **Không hiện tên nhân viên**, để bảo vệ thông tin cá nhân của nhân viên.
- Danh sách gồm: nộp hồ sơ, duyệt hoặc từ chối (kèm lý do), Admin sửa, sinh viên sửa số điện thoại, và các yêu cầu sửa ở P-1.
- **Không** hiện các sự kiện bảo mật như đăng nhập sai, đổi mật khẩu hay đặt lại mật khẩu.
- Dữ liệu lấy từ nhật ký hệ thống đang có, không cần thêm bảng mới.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý như trên.
- **B.** Hiện cả tên nhân viên đã sửa.
- **C.** Ý kiến khác (ghi rõ).

==> A

---

## P-3. Báo cho sinh viên khi Admin sửa hồ sơ

**Đề xuất.**

- **Sprint 1:** trên trang chủ sinh viên hiện dòng "Hồ sơ của bạn đã được Admin chỉnh sửa ngày …" cho tới khi sinh viên mở xem lịch sử thay đổi (P-2).
- **Sprint 2:** thông báo trong ứng dụng (WBS 2.08 "In-app notices"). Khi có dịch vụ gửi email thì gửi thêm email.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý như trên.
- **B.** Sprint 1 chưa làm gì; để hết sang Sprint 2.
- **C.** Ý kiến khác (ghi rõ).

==> A

---

## P-4. Làm trong Sprint nào

**Đề xuất.**

- **Sprint 1:** P-2 (xem lịch sử) và phần Sprint 1 của P-3 (dòng báo trên trang chủ). Hai việc này chỉ đọc dữ liệu có sẵn, không thêm bảng, ít rủi ro.
- **Sprint 2:** P-1 (yêu cầu sửa thông tin, cần thêm bảng và quy trình duyệt) và thông báo.

**Câu hỏi.**

- **A (đề xuất).** Đồng ý như trên.
- **B.** Làm cả P-1 trong Sprint 1.
- **C.** Để cả ba sang Sprint 2.

==> B

Người duyệt (ghi tên hoặc vai trò, và mã xác nhận nếu có):

==> PO xác nhận
