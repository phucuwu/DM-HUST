# Approval record: S1-F03 analysis findings R-1 to R-3, 2026-11-21

**Type:** Verbatim copy of `ask12.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every reference to this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated:** "PO".

---

# Xin PO quyết 3 điểm phát hiện khi rà soát S1-F03

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>` dưới mỗi câu. Chọn một phương án (A, B, ...) hoặc ghi ý kiến khác.

**Bối cảnh.** Trước khi viết code S1-F03, nhóm rà soát chéo đặc tả, kế hoạch và danh sách công việc (`/speckit-analyze`). Không có lỗi nghiêm trọng, nhưng có 3 điểm đụng tới những gì PO đã duyệt, nên nhóm không tự sửa được.


| Mã | Nội dung                                                                                  | Mức        | Đang chặn                     |
| --- | ------------------------------------------------------------------------------------------ | ----------- | ------------------------------- |
| R-1 | Trang lịch sử và danh sách thao tác được phép trước khi duyệt hồ sơ (S1-F02) | Cao         | Trang lịch sử (US-S1-F03-009) |
| R-2 | Quy tắc "tài khoản Google không bị ảnh hưởng khi lưu trữ" ở Sprint 1            | Trung bình | Công nhận AC-S1-F03-004-01    |
| R-3 | Hai tiêu chí trùng nhau về "sinh viên gọi API của nhân viên"                      | Thấp       | Không chặn                    |

---

## R-1. Sinh viên chưa được duyệt có xem được lịch sử không: chỗ vướng với S1-F02

**Bối cảnh.**

- Ở `ask10.md` (D-6d), PO đã duyệt: sinh viên ở **mọi** trạng thái hồ sơ đều xem được lịch sử của mình.
- Nhưng tiêu chí AC-S1-F02-013-01 của S1-F02 (đã duyệt, đang được code) liệt kê **đóng** những gì sinh viên chưa được duyệt được làm:
  - xem thông tin tài khoản của mình;
  - lấy mã chống giả mạo;
  - xem, sửa, nộp hồ sơ của mình;
  - đổi mật khẩu;
  - đăng xuất.
- "Xem lịch sử" **không** có trong danh sách. Nếu S1-F03 cho xem lịch sử thì kiểm thử của S1-F02 sẽ báo sai. Nếu không cho thì trái với D-6d.

**Câu hỏi.**

- **A (đề xuất).** Coi "xem lịch sử hồ sơ của mình" là một phần của "xem hồ sơ của mình". Nhóm:

  - bổ sung câu chữ AC-S1-F02-013-01 thành "… xem hồ sơ của mình, **kể cả lịch sử thay đổi** …";
  - thêm một việc cho S1-F02 (T100) để mở thao tác này trong bộ lọc.

  Ý nghĩa của tiêu chí không đổi.
- **B.** Giữ nguyên S1-F02: chỉ sinh viên đã được duyệt mới xem được lịch sử. Khi đó D-6d được sửa lại; sinh viên bị từ chối vẫn thấy lý do từ chối ngay trên hồ sơ như hiện tại.

==> A

---

## R-2. "Tài khoản Google không bị ảnh hưởng khi lưu trữ" (BR-AUTH-29) ở Sprint 1

**Bối cảnh.**

- Tiêu chí AC-S1-F03-004-01 (lưu trữ tài khoản) có dẫn quy tắc BR-AUTH-29: "vô hiệu hóa tài khoản DMS không ảnh hưởng tài khoản Google đã liên kết".
- Liên kết Google làm ở **Sprint 2**, nên ở Sprint 1 chưa có gì để kiểm thử. Quy định của dự án không cho phép đánh dấu một quy tắc là "đã kiểm thử" khi kiểm thử không thực sự kiểm tra nó.

**Câu hỏi.**

- **A (đề xuất).** Ở Sprint 1 ghi BR-AUTH-29 là "chưa áp dụng" cho AC-S1-F03-004-01: bỏ khỏi danh sách quy tắc được kiểm thử của Sprint 1, và thêm lại ở Sprint 2 khi có liên kết Google. Nội dung tiêu chí giữ nguyên.
- **B.** Giữ BR-AUTH-29. Nhóm viết một kiểm thử tối thiểu: lưu trữ tài khoản không tạo hay sửa bất kỳ dữ liệu liên kết Google nào. Kiểm thử này gần như luôn đúng ở Sprint 1.

==> A

---

## R-3. Hai tiêu chí trùng nhau

**Bối cảnh.** AC-S1-F03-002-01 (nửa sau) và AC-S1-F03-005-04 cùng nói: "sinh viên gọi API xem hồ sơ của nhân viên thì bị từ chối (403) trước khi hệ thống tìm hồ sơ". Một kiểm thử đang phủ cả hai, nên không ảnh hưởng gì tới việc làm.

**Câu hỏi.**

- **A (đề xuất).** Giữ nguyên cả hai. Không cần làm gì thêm.
- **B.** Rút gọn AC-S1-F03-002-01 chỉ còn phần "sinh viên xem được hồ sơ của mình"; phần bị từ chối để AC-S1-F03-005-04 đảm nhận.

==>A

---

Người duyệt (ghi tên hoặc vai trò, và mã xác nhận nếu có):

==> PO
