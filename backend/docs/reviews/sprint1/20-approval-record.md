# Approval record: frontend S1-F10 and the language switch (FE-12, FE-13), 2026-11-26

**Type:** Verbatim copy of the question document prepared for the PO, with the answers as relayed
by the user on 2026-11-26 ("PO chọn A cả hai"). The team did not fill in any answer.

**Approver as stated:** PO.

**Note on FE-12 wording:** the prepared text cited "AC-S1-F05-002-01 và AC-S1-F05-002-03" by
mistake; the user was asked to change it to AC-S1-F05-002-02 before sending. The spec cites
AC-S1-F05-002-02 and 002-03, which is the intended reference. The copy below keeps the corrected
wording.

**Note on FE-13:** FE-13 settles FE-05 (14-approval-record) as B. Its four bullets are the
approved behavior; S1-F11 restates them one to one as ACs, adding nothing.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| FE-12 | "A" | S1-F10 and its 5 ACs approved. |
| FE-13 | "A" | Vietnamese and English interface (FE-05 = B). Frontend only; becomes S1-F11 with the four approved bullets as ACs. Closes OPEN-F06-6. |

---

XIN DUYỆT FRONTEND SPRINT 1: LỊCH SỬ PHÒNG VÀ NÚT ĐỔI NGÔN NGỮ

Anh trả lời ngay dưới mỗi câu (A/B hoặc ghi ý kiến). Em sẽ chép nguyên văn vào biên bản duyệt trong repo.

FE-12. Tính năng S1-F10: lịch sử giá thuê và sức chứa theo phòng (1 story, 5 AC)

Đây là phần "quyền đọc" cuối cùng của Sprint 1 (DEC §4.2). BE đã có sẵn API, hợp đồng đã chốt (AGREED). FE đề xuất:

- Một trang "Lịch sử phòng" có hai tab: Giá thuê và Sức chứa. Mỗi dòng gồm tòa, tầng, phòng, loại phòng, ngày áp dụng và giá thuê (hoặc số giường). Thay đổi chưa tới ngày áp dụng có nhãn "Sắp áp dụng".
- Lọc theo tòa.
- Người xem: HOUSING_MANAGER (toàn campus) và ACCOMMODATION_STAFF (các tòa được giao). FINANCE_STAFF không xem được, đúng theo quyết định T014 ngày 22/11 trong 03-design-decisions.md.
- Dữ liệu hiện là dữ liệu mẫu và sẽ có nhãn "Dữ liệu mẫu".

Không có quy tắc nghiệp vụ mới; các AC dẫn về AC-S1-F05-002-02 và AC-S1-F05-002-03. Chi tiết: specs/010-frontend-room-history/spec.md trên nhánh docs/fe-s1-f10-room-history.

A. Duyệt S1-F10 và cả 5 AC
B. Cần sửa (ghi mã AC và ý kiến)

Trả lời: A

FE-13. Nút đổi ngôn ngữ Việt / Anh (chốt FE-05)

Ở FE-05 anh trả lời "Được thì B, không thì A". FE đã tìm hiểu: FE tự làm được, BE không phải sửa gì, vì FE không hiện câu chữ do server gửi về (mọi thông báo đều dịch từ mã lỗi) và mọi chữ trên giao diện đã nằm chung một file.

Đề xuất:
- Nút chọn "Tiếng Việt / English" ở trang đăng nhập và trong menu người dùng.
- Lựa chọn được nhớ trên trình duyệt; mặc định là tiếng Việt.
- Dịch toàn bộ chữ của giao diện, thông báo lỗi, ngày tháng và số tiền theo ngôn ngữ đã chọn.
- Dữ liệu người dùng nhập (họ tên, khoa, địa chỉ...) giữ nguyên, không dịch.

A. Duyệt: làm song ngữ Việt / Anh (chọn B của FE-05)
B. Chỉ tiếng Việt (chọn A của FE-05)

Trả lời: A

Người trả lời: PO (relayed by the user)
Ngày: 2026-11-26
