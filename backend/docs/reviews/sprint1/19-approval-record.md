# Approval record: frontend feature S1-F09 (FE-11), 2026-11-25

**Type:** Verbatim copy of the question document sent to the PO, with the answer as relayed by the
user on 2026-11-25 ("PO chọn A"). The team did not fill in any answer.

**Approver as stated:** PO.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| FE-11 | "A" | S1-F09 and its 20 ACs approved. |

---

XIN DUYỆT FRONTEND SPRINT 1: TÒA NHÀ, LOẠI PHÒNG, PHÒNG VÀ TÌNH HÌNH CHỖ Ở (WBS 1.08)

Anh trả lời ngay dưới câu hỏi (A/B hoặc ghi ý kiến). Em sẽ chép nguyên văn vào biên bản duyệt trong repo.


FE-11. Tính năng S1-F09: tòa nhà, loại phòng, phòng và tình hình chỗ ở (5 story, 20 AC)

BE đã làm xong các API đọc mà FE cần (PR #19, biên bản 18). FE đề xuất:

- Xem danh sách và chi tiết tòa nhà, loại phòng, phòng: cho HOUSING_MANAGER, ACCOMMODATION_STAFF, FINANCE_STAFF, MAINTENANCE_STAFF. MAINTENANCE_STAFF không xem loại phòng và không thấy giá thuê, đúng theo quyền BE đang có.
- HOUSING_MANAGER quản lý tòa nhà: tạo, sửa, ngừng hoạt động, kích hoạt lại, xóa (chỉ xóa được tòa chưa từng có phòng).
- HOUSING_MANAGER quản lý loại phòng: tạo, sửa tên và mô tả, đổi sức chứa (khi chưa phòng nào dùng), ngừng hoạt động, kích hoạt lại.
- HOUSING_MANAGER quản lý phòng: tạo (chọn tòa, tầng, số phòng, loại phòng), đổi số phòng, đổi trạng thái sang Đang bảo trì hoặc Ngừng sử dụng. Chuyển về Sẵn sàng vẫn bị chặn trong Sprint 1 như BQ-05. Không có chức năng xóa phòng.
- Trang Tình hình chỗ ở: HOUSING_MANAGER xem toàn campus, ACCOMMODATION_STAFF xem các tòa được giao. Dữ liệu hiện là dữ liệu mẫu và sẽ được gắn nhãn "Dữ liệu mẫu".

Không có quy tắc nghiệp vụ mới; mỗi AC dẫn về AC backend của S1-F04 và S1-F05. Chi tiết: specs/009-frontend-housing/spec.md trên nhánh docs/fe-s1-f09-housing-pending.

A. Duyệt S1-F09 và cả 20 AC
B. Cần sửa (ghi mã AC và ý kiến)

Trả lời: A


THÔNG TIN (không cần trả lời)

- Ô tình hình chỗ ở trên trang chủ của ACCOMMODATION_STAFF (AC-S1-F06-004-08, anh đã duyệt ở FE-08) trước đây bị chặn vì hợp đồng chưa chốt. BE đã chốt, FE đã làm xong.


Người trả lời: PO (relayed by the user)
Ngày: 2026-11-25
