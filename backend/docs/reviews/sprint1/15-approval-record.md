# Approval record: frontend features S1-F07 and S1-F08 (FE-09, FE-10), 2026-11-24

**Type:** Verbatim copy of the question document sent to the PO, with the answers as relayed by
the user on 2026-11-24 ("PO duyệt cả hai, chọn A"). The team did not fill in any answer.

**Approver as stated:** PO.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| FE-09 | "A" | S1-F07 and its 21 ACs approved. |
| FE-10 | "A" | S1-F08 and its 16 ACs approved. |

---

XIN DUYỆT FRONTEND SPRINT 1: HỒ SƠ SINH VIÊN VÀ QUẢN LÝ SINH VIÊN

Anh trả lời ngay dưới mỗi câu (A/B hoặc ghi ý kiến). Em sẽ chép nguyên văn vào biên bản duyệt trong repo.


FE-09. Tính năng S1-F07: hồ sơ sinh viên (6 story, 21 AC)

- Sinh viên chưa được duyệt: điền, sửa, nộp lại hồ sơ. Bị từ chối thì thấy lý do.
- Sinh viên đã được duyệt: xem hồ sơ, chỉ sửa được số điện thoại.
- Sinh viên đã được duyệt: gửi yêu cầu sửa các trường khác (mỗi lúc chỉ một yêu cầu), xem lại các yêu cầu của mình.
- Sinh viên xem lịch sử thay đổi hồ sơ (chỉ hiện vai trò người sửa, không hiện tên).
- Quản lý nhà ở: hàng chờ duyệt hồ sơ, duyệt hoặc từ chối (từ chối phải có lý do).
- Quản trị hệ thống: hàng chờ yêu cầu sửa hồ sơ, duyệt hoặc từ chối (từ chối phải có lý do).

Không có quy tắc nghiệp vụ mới; mỗi AC dẫn về AC backend đã duyệt (S1-F02, S1-F03). Chi tiết: specs/007-frontend-student-profile/spec.md trên nhánh docs/fe-s1-f07-f08-specs.

A. Duyệt S1-F07 và cả 21 AC
B. Cần sửa (ghi mã AC và ý kiến)

Trả lời: A


FE-10. Tính năng S1-F08: quản lý sinh viên cho nhân viên, WBS 1.07 (5 story, 16 AC)

- Mọi nhân viên tìm sinh viên. Tài chính và Bảo trì chỉ tìm và chỉ thấy mã sinh viên, họ tên, email.
- Mặc định chỉ hiện tài khoản đang hoạt động; sinh viên đã lưu trữ chỉ hiện khi lọc theo trạng thái tài khoản.
- Xem hồ sơ một sinh viên: chỉ hiện các trường vai trò đó được xem (theo bảng quyền đã duyệt D-1a).
- Quản trị hệ thống: sửa hồ sơ đã duyệt (trừ mã sinh viên và số điện thoại), lưu trữ và kích hoạt lại tài khoản, đặt lại mật khẩu (mật khẩu tạm chỉ hiện một lần).

Chi tiết: specs/008-frontend-student-admin/spec.md.

A. Duyệt S1-F08 và cả 16 AC
B. Cần sửa (ghi mã AC và ý kiến)

Trả lời: A


THÔNG TIN (không cần trả lời)

- WBS 1.08 (tòa nhà, loại phòng, phòng, dashboard): FE đang chờ backend làm API đọc danh sách (FE-04, anh đã duyệt) và đánh dấu hợp đồng occupancy là AGREED. Có API là FE viết spec S1-F09 và gửi anh duyệt.
- Phần đăng nhập và khung app (S1-F06) đã code xong, 70 test tự động đều qua. Chưa chạy với backend thật vì máy FE chưa có Docker/PostgreSQL.


Người trả lời: PO (relayed by the user)
Ngày: 2026-11-24
