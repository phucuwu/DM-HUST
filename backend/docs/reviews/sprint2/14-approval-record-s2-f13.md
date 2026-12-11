# Approval record: S2-F13 architect's design gate, 2026-12-07

**Type:** the architect's answers to the S2-F13 question sheet "Câu hỏi cho kiến trúc sư: gate G2/G6 của S2-F13". The sheet was not committed. The user relayed the answers on 2026-12-07 with the message:

> Câu hỏi cho architect đêu là A

Each answer is therefore "A". The sheet is copied below with that answer under each question. Nobody filled in an answer for someone else.

**Answerer:** the architect role, as relayed by the user. No name is given.

**Numbering:** `14-` follows the highest number used on any branch on 2026-12-07 (`13-approval-record-s2-f17.md`).

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| AR-1 | "A" | **G2 OPEN** for slices S0 (schema), S1 (intake) and S2 (pure rules). Slices S3 to S6 are OPEN as design direction, on condition that each slice has its own analysis |
| AR-2 | "A" | **G6 OPEN** for the six tables of `specs/013-s2-applications/data-model.md`: `intake`, `accommodation_application` with `application_reference_seq`, `application_revision`, `application_review`, `application_appeal`, `queue_calculation` |
| AR-3 | "A" | `accommodation_application.student_account_id` keeps its foreign key to `student(account_id)`, as `room_assignment` does |
| AR-4 | "A" | An EXCLUDE constraint on `daterange(stay_start, stay_end, '[]')` of a student's active applications is added as a second guard. It needs the `btree_gist` changeset, which still has no G6 verdict of its own (`04-design-gate.md`, platform row) |
| AR-5 | "A" | The queue is derived on read; `queue_calculation` keeps the ranking history |
| AR-6 | "A" | The per-command lock table of `specs/013-s2-applications/plan.md` is accepted |
| AR-7 | "A" | DR-01, DR-03 and DR-04 are closed. DR-02 closes when C-02 is on `main` |
| AR-8 | "A" | No further diagram audit is needed for 2.04 |

The table group for appeal files (OPEN-07) is not in this G6. It needs its own G6 before its first changeset.

---

## Answered sheet

CÂU HỎI CHO KIẾN TRÚC SƯ — GATE G2/G6 CỦA S2-F13 (WBS 2.04, Developer B)
Ngày: 07/12/2026

Bối cảnh
Trong backend/docs/reviews/sprint2/04-design-gate.md trên main, dòng S2-F13 đang ghi G2 và G6 là NOT RECORDED. Chưa có kết luận thì B chưa được viết schema hay code.
Tài liệu nằm ở specs/013-s2-applications/:
- design-review.md: DR-01 đến DR-11
- data-model.md: các bảng mới
- plan.md: bảng khóa theo từng lệnh
- contracts/allocation-queue.md r2: hợp đồng với D

AR-1 · G2 cho thiết kế S2-F13
- Module mới application (L-10), bố cục theo architecture.md.
- Chỉ phụ thuộc contract của module khác:
  + application → student.contract: C-01, đã có trên main
  + application → identity.contract: quyền
  + accommodation → application.contract: D đọc hàng chờ và claim đơn
  + application không bao giờ phụ thuộc accommodation; hàm kiểm tra trùng lịch do B khai báo, D cài đặt (L-7)
- Mỗi lệnh chạy trong một TransactionTemplate, theo thứ tự khóa của constitution 2.3.0. Claim chạy trong transaction của D.
A. G2 OPEN cho đợt S0 (schema), S1 (intake) và S2 (quy tắc thuần). Các đợt S3 đến S6 OPEN về hướng thiết kế, mỗi đợt có analyze riêng.
B. OPEN WITH CONDITIONS (ghi rõ điều kiện).
C. BLOCKED (ghi lý do).
==> Trả lời: A

AR-2 · G6 cho các bảng của module application
- intake: đợt nhận đơn, khóa cứng sau khi publish
- accommodation_application: đơn, kèm sequence sinh mã APP-{yyyy}-{000000}; partial unique index (intake_id, student_account_id) trên các đơn còn hiệu lực
- application_revision: một dòng cho mỗi lần nộp hoặc sửa
- application_review: một dòng cho mỗi quyết định, kể cả qua kháng nghị; có appeal_open_until
- application_appeal: mỗi lần từ chối có tối đa một kháng nghị
- queue_calculation: lịch sử tính hàng chờ (jsonb) để tái lập kết quả
Changeset nằm trong db/changelog/application/, mỗi changeset một thay đổi, chỉ thêm không sửa. Thời điểm lưu kiểu timestamptz (UTC), ngày lưu kiểu date.
A. G6 OPEN cho cả 6 bảng.
B. G6 OPEN chỉ cho intake (đợt S1); các bảng còn lại xét lại trước đợt S3.
C. Cần sửa (ghi rõ):
==> Trả lời: A

AR-3 · Khóa ngoại sang bảng student của A
accommodation_application.student_account_id có khóa ngoại tới student(account_id). Bảng room_assignment ở Sprint 1 đã làm như vậy. Hiện chưa có luật nào nói khóa ngoại database giữa hai module có được phép không. Code của B vẫn chỉ đọc dữ liệu sinh viên qua C-01.
A. Giữ khóa ngoại, giống room_assignment.
B. Không đặt khóa ngoại, chỉ lưu uuid.
==> Trả lời: A

AR-4 · Ràng buộc chống trùng ngày giữa các đơn (lớp bảo vệ thứ hai)
Handler đã kiểm tra "một sinh viên không có hai đơn còn hiệu lực trùng ngày ở" dưới khóa theo sinh viên (C-14). btree_gist đã có sẵn (L-11).
A. Thêm EXCLUDE constraint trên daterange(stay_start, stay_end, '[]') cho các đơn còn hiệu lực, giống cách D làm cho chỗ giữ phòng.
B. Không thêm; khóa theo sinh viên là đủ.
==> Trả lời: A

AR-5 · Hàng chờ tính khi đọc
Hàng chờ không có bảng riêng: mỗi lần đọc chạy một truy vấn có sắp xếp. Bảng queue_calculation chỉ lưu đầu vào và thứ tự tại các thời điểm xếp hạng, để tái lập được kết quả.
A. Đồng ý.
B. Muốn bảng hàng chờ materialized (ghi lý do).
==> Trả lời: A

AR-6 · Bảng khóa theo từng lệnh
- Nộp đơn: readLocked (user_account, student) → khóa theo sinh viên
- Sửa đơn: readLocked → intake FOR SHARE → application FOR UPDATE → khóa theo sinh viên
- Duyệt đơn: readLocked → application FOR UPDATE
- Từ chối, rút đơn, nộp kháng nghị: application FOR UPDATE
- Quyết định kháng nghị: application → application_appeal
- Publish hoặc sửa intake: intake FOR UPDATE
- Claim (trong transaction của D): D gọi readLocked trước, rồi B khóa application
Mọi lệnh đi xuôi theo thứ tự khóa của constitution 2.3.0, không lệnh nào khóa building hay room. Khi gặp lock timeout thì dùng ContentionRetry (L-12).
A. Đồng ý.
B. Cần sửa (ghi rõ lệnh nào):
==> Trả lời: A

AR-7 · Đóng các finding P1
- DR-01 (thiếu hợp đồng eligibility): C-01 đã agreed và có code trên main (#47)
- DR-02 (thiếu file minh chứng): C-02 đã agreed; code đang ở nhánh feat/s2-f12-evidence
- DR-03 (kiểm tra trùng lịch với phòng): đã quyết, B khai báo, D cài đặt
- DR-04 (thiếu thứ tự khóa cho đơn): đã quyết qua constitution 2.3.0 và C-14
A. Đóng DR-01, DR-03, DR-04. DR-02 đóng khi C-02 lên main.
B. Khác (ghi rõ):
==> Trả lời: A

AR-8 · Kiểm tra sơ đồ của 2.04
Spec và data model không dựa vào sơ đồ nào ngoài BSP 2.04. Sơ đồ trạng thái của đơn do B tự vẽ trong data-model.md.
A. Không cần audit thêm sơ đồ nào.
B. Cần audit sơ đồ: ……
==> Trả lời: A
