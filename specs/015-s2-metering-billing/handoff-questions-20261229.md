# Câu hỏi bàn giao S2-F15 (2026-12-29) — hợp đồng C phải công bố

A làm thay C (biên bản 27, PR #242). Mỗi câu có mã trỏ về tài liệu đề xuất trong `specs/015-s2-metering-billing/contracts/`:
R = `financial-readiness-query-v1.md`, G = `generated-obligation-guard-v1.md`, P = `receipt-posting-handoff-v1.md`, AU = `finance-audit-catalog-proposal.md`, B = `billing-batch-read-prerequisites.md`.
Ghi câu trả lời sau `==>`. Câu nào chưa trả lời thì hợp đồng vẫn là PROPOSED.

## D (2.05, cư trú)

**R-1.** Phạm vi stay cho truy vấn sẵn sàng tài chính (C-10): (A) D truyền `stayId`, revision và khoảng thời gian tính phí; hay (B, đề xuất) C tự đọc `ResidencyFactsPort` (#233) với revision stay D mong đợi để xác minh revision và suy ra các tháng?
==>

**R-2.** Tháng chỉ "giữ chỗ" (segment `Allocated`, trước khi nhận phòng) có bắt buộc phải có kết quả ISSUED/NO_CHARGE không? Stay không có segment nào (no-show, hủy trước nhận phòng) thì coi là không có tháng nào (chỉ xét nợ) hay từ chối?
==>

**R-3.** D đồng ý quy tắc: có thay đổi tài chính của sinh viên sau mốc tham chiếu → `FINANCE_INCOMPLETE`; khi chốt FINAL, D lấy mốc tham chiếu **sau** khi giữ `FinanceBillingGuard` của sinh viên?
==>

**R-4.** Chấp nhận `hasPositivePostedDebt` kiểu `Optional<Boolean>` và hàm `readyFor(expectedStayRevision)`?
==>

**R-5.** Truy vấn không nhận tham số actor (D tự kiểm quyền trước khi gọi), khác dòng C-10 của D ghi "trusted actor" — đồng ý?
==>

**R-6.** D (hoặc giao diện nhân viên) có được thấy danh sách tháng chưa chốt, hay chỉ thấy nhóm chặn `UNRESOLVED_FINAL_CHARGES`?
==>

**G-4.** Chuyển phòng / sửa phân bổ của D dùng `FinanceBillingGuard` + luồng điều chỉnh, không gọi `GeneratedObligationGuard` — đồng ý?
==>

## Chủ sở hữu housing

**G-1.** Ai là bên gọi `GeneratedObligationGuard` (housing hay D theo FC-6 / Q9-LD-3), và những thay đổi housing nào phải gọi (giá thuê, loại phòng, sức chứa)?
==>

**G-2.** Chấp nhận chữ ký đề xuất (thêm `roomTypeIds`, phòng/loại trong xung đột, `financeRevision`)?
==>

**G-6.** Thời điểm hiệu lực tính theo instant hay ngày nghiệp vụ; ánh xạ sang tháng theo giờ Việt Nam?
==>

**G-7.** Housing có cần danh sách hóa đơn xung đột, hay chỉ cần `allowed` và các tháng bị chặn?
==>

## Lead / architect

**G-3.** Giao thức chống race giữa thay đổi housing và phát hành hóa đơn: (a)+(c) như đề xuất, hay (b) thêm hàng khóa phòng phía Finance (cần changeset, G6)?
==>

**G-5.** Tháng NO_CHARGE có thể thành dương sau thay đổi giá: chặn thay đổi, hay chỉ báo để tính lại?
==>

**R-7.** Một điều chỉnh nguồn đã chấp nhận nhưng chưa mở lại kết quả thì đánh dấu tháng "chưa chốt" bằng cách nào?
==>

**R-8 / G-8.** Đồng ý thêm chỉ mục (`finance_outcome(owner, stream)`, đường loại phòng/sinh viên của dòng hóa đơn) qua changeset được duyệt nếu đo thấy chậm?
==>

**B-1.** Lưu lô chuẩn bị (batch) trong cặp bảng bất biến riêng `finance_billing_batch` / `finance_billing_batch_case` — duyệt changeset theo G6?
==>

**B-2.** `batchId` giữ nguyên khi phát lại cùng request; một lần chuẩn bị mới cho cùng tháng là một batch mới — đồng ý?
==>

**B-5.** Sau khi phát hành hoặc mở lại, GET batch hiển thị theo lúc chuẩn bị (kèm cờ `stale`) hay theo kết quả hiện tại?
==>

**B-6.** Thời hạn lưu batch giống hồ sơ tài chính (tối thiểu 10 năm)?
==>

## A (2.08, audit) — kèm lead

**AU-1.** Duyệt tên sự kiện, `target_type` và payload ở §2 (`READING_IMPORT_ACCEPTED`, `TARIFF_SCHEDULED`, `TARIFF_AMENDED`, `TARIFF_CANCELLED`, `INVOICE_ISSUED`, `MONTH_RESULT_NO_CHARGE`, `CHARGE_ADJUSTED`)?
==>

**AU-2.** Có đưa sự kiện đồng hồ (`METER_CREATED/ASSIGNED/REPLACED`) và sửa chỉ số (`READING_CORRECTED`, `MONTH_RESULT_REOPENED`) vào Sprint 2?
==>

**AU-3.** `actorRole` = `FINANCE_STAFF` lấy từ lần kiểm quyền mới nhất?
==>

**AU-4.** Lệnh Finance bị từ chối/thất bại: không ghi audit (đề xuất), hay cần cơ chế ghi REJECTED dùng được trong giao dịch của bên gọi?
==>

**AU-5.** `AuditEntry` cắt khoảng trắng đầu/cuối của lý do; Finance lưu nguyên văn. Chấp nhận khác biệt này?
==>

**AU-6.** Liên kết UUID sự kiện audit gốc: L-a (recorder trả UUID, cần đổi platform + changeset), L-b (A cung cấp contract tra cứu), hay L-c (đề xuất: không dùng `correctsEventId`, liên kết qua target và origin id)?
==>

**AU-7.** Khai báo `INVOICE_ISSUED` / `CHARGE_ADJUSTED` trong `AuditDeclarations` đi cùng PR phát audit của C?
==>

**B-3.** Ai được đọc batch: mọi Finance Staff đang hoạt động (đề xuất) hay chỉ người chuẩn bị?
==>

## C-F16 (thanh toán)

**P-1.** Chấp nhận `ReceiptPosting.apply`, `source_id = actionId`, và các trường thêm của `PostingResult` (`postedAt`, `affectedStudentIds`)?
==>

**P-2.** Thứ tự khóa: C khóa guard + hóa đơn rồi gọi lại để F16 khóa receipt, hay F16 sắp xếp các tầng quanh hai lần gọi C?
==>

**P-3.** Cho phép đảo một phần (partial reversal) hay chỉ đảo toàn bộ một action?
==>

**P-4.** Có được ghi nhận thanh toán vào hóa đơn có kết quả đang mở lại (PREVIEW) hoặc hóa đơn của sinh viên khác không?
==>

**P-5 / AU-8.** Loại thông báo, record type/ref và khai báo audit cho các sự kiện thanh toán?
==>

**P-6.** Thêm kiểm tra hai chiều sổ cái `RECEIPT/REVERSAL` ↔ bản ghi action của F16 vào `PostedBalanceSql`?
==>

**P-7 / R-9.** Namespace replay và thời hạn lưu cho action thanh toán; mỗi action phát một sự kiện `FINANCIAL_READINESS_CHANGED` cho từng sinh viên bị ảnh hưởng — đồng ý?
==>

## Frontend lead (kèm lead)

**B-4.** Mở rộng DTO `Batch` với `billingMonth`, `preparedAt`, `stale` và `state` từng case?
==>
