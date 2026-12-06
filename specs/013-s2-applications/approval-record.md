# Approval record: S2-F13 questions F13-BA-01 to F13-BA-03, 2026-12-02

**Type:** Verbatim copy of the BA question document as answered and relayed by the user on
2026-12-02. It is the evidence behind every reference to this file. Answers are kept exactly as
written; the team did not fill in any answer.

**Approver as stated:** BA section of the S2-F13 question document (no name written in the
document).

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| F13-BA-01 | "A" | Before allocation, every Active Accommodation Staff member may handle every application, appeal and intake, regardless of building. Building scope applies from allocation (2.05) onward. |
| F13-BA-02 | "A" | An application's stay dates must lie within the intake's stay dates and may be shorter. |
| F13-BA-03 | "B" | One shared queue for every intake whose allocation is open, ordered by the same rule (score, then application time, then reference). |

---

## Verbatim answers

F13-BA-01 · Phạm vi building khi xử lý đơn chưa xếp phòng
BSP 2.04 §2.3 ghi Accommodation Staff duyệt đơn "within permitted record scope", và §2.5 ghi "any scoped Accommodation Staff member". Scope hiện là theo building (2.03 §2.7), nhưng một đơn chưa có building cho tới khi được xếp phòng. RES-Q05 lại nói "intakes share eligible rooms within staff building scope".
Ví dụ: staff X chỉ được gán building B1. X có được duyệt đơn, duyệt kháng nghị, cấu hình hoặc publish intake, và xem minh chứng hồ sơ của một sinh viên chưa có phòng không?
A. Trước khi xếp phòng, mọi Accommodation Staff đang Active đều xử lý được mọi đơn, kháng nghị và intake, không phụ thuộc building. Scope building chỉ áp dụng từ bước xếp phòng (2.05).
B. Chỉ staff đang được gán ít nhất một building mới xử lý được đơn. Staff chưa được gán building nào thì không xử lý được.
C. Mỗi intake khai báo danh sách building áp dụng. Chỉ staff được gán ít nhất một building trong danh sách đó mới xử lý được đơn của intake.
Hệ quả: A đơn giản nhất. B và C cần thêm dữ liệu hoặc kiểm tra, riêng C thêm một trường cho intake.
Trả lời: A

F13-BA-02 · Ngày ở của đơn so với ngày ở của intake
§2.1 ghi intake có "requested stay dates". §2.2 ghi sinh viên tự nhập ngày ở và ngày phải "valid".
A. Ngày ở của đơn phải nằm trong khoảng ngày ở của intake (có thể ngắn hơn).
B. Ngày ở của đơn phải bằng đúng khoảng của intake; sinh viên không được chọn ngày.
C. Intake chỉ gợi ý; sinh viên nhập bất kỳ khoảng hợp lệ nào (bắt đầu ≤ kết thúc, không chồng với đơn hoặc phòng khác).
Hệ quả: quyết định cách kiểm tra khi nộp và sửa đơn, và ngày dùng để giữ chỗ khi xếp phòng.
Trả lời:A

F13-BA-03 · Hàng chờ khi nhiều intake dùng chung phòng
RES-Q05 cho phép các intake dùng chung phòng. §2.4 xếp hạng trong từng intake.
A. Mỗi intake có hàng chờ riêng. Staff chọn intake khi xếp phòng; giữa các intake không có thứ tự ưu tiên.
B. Một hàng chờ chung cho mọi intake đang mở allocation, xếp theo cùng quy tắc (điểm → thời gian đơn → reference).
C. Intake publish trước được ưu tiên hết, rồi mới tới intake sau.
Hệ quả: quyết định contract hàng chờ giao cho 2.05.
Trả lời:B

---

# Answers by B (contract owner) to S2-F14's requests B-1, B-4 and B-5, 2026-12-06

**Type:** Positions of the S2-F13 owner, relayed by the user on 2026-12-06 in answer to `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md` §5 (branch `docs/s2-f05-spec`). They are B's own design positions on its contract, not an approval of any AC.

| Item | Answer | Effect |
| --- | --- | --- |
| B-1 | "A" (relayed as "Đồng ý") | B declares `AssignmentOverlapProbe` in `application.contract`; D implements it in `accommodation.infrastructure` (L-7). Contract r2 §6. |
| B-4 | Confirmed | The probe counts Allocated and CheckedIn reservation intervals; Cancelled and CheckedOut do not count. Contract r2 §6. |
| B-5 | Confirmed | `preferences` is advisory free text. Contract r2 §2. |
