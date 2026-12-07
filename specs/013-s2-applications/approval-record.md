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

---

# Answers by B to S2-F12's X-1 and X-2, 2026-12-06

**Type:** a verbatim copy of B's answers as recorded in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` (on `main`, #46), questions X-1 and X-2. That record states that the user relayed the answered sheet and confirmed that each person had confirmed their answers. The text is copied exactly; the team did not fill in any answer.

| Item | Answer | Effect for S2-F13 |
| --- | --- | --- |
| X-1 | "Chọn r1 có chỉnh sửa" | B's submission, edit and approval call `readLocked` first, in the same transaction, before `intake` and `application`; no cached facts; `readAll` for reads only. Contract r2 §3 and §5 |
| X-2 (C-02) | "Đồng ý" | Reviews keep immutable evidence version references; after closure only pre-cutoff evidence counts in ordinary review |
| X-2 (appeal files) | "Đồng ý" | Appeal files reuse PostgreSQL storage and PDF/JPEG/PNG, at most 5 MB each; the appeal owns its file associations (OPEN-07) |

B's X-1 answer also says that B confirms the callers, the error contract and the round-1 changes in its own documents: contract r2 §3 and §5 and [contracts/http-api.md](contracts/http-api.md).

## Verbatim answers

==> B: (Developer B, WBS 2.04), 2026-12-06): Chọn r1 có chỉnh sửa. `readLocked` là bắt buộc khi nộp, sửa, duyệt đơn hoặc bất kỳ quyết định ghi nào dựa trên điều kiện hợp lệ; gọi trong cùng transaction với lệnh ghi, khóa account rồi student trước intake/application và không đọc lại từ cache. `eligibleForAccommodation()` chỉ true khi là Student, Active, profile đã Approved, enrollment STUDYING. Unknown/staff trả NOT_A_STUDENT và không tiết lộ các facts khác; thiếu hồ sơ hoặc enrollment null thì không eligible. `readAll` phục vụ đọc, không thay thế locked read. B cần xác nhận các caller, error contract và trường hợp sửa đã nêu ở vòng 1; không được coi đây là chữ ký của B.

==> B (dạng C-02): (Developer B), 2026-12-06: Đồng ý. Hợp đồng trả immutable version reference, thời điểm upload/effective và metadata tối thiểu để tái lập quyết định. Quy định thời điểm cutoff của intake, timezone và cách xử lý file thay thế/xóa theo lịch sử; không trả nội dung file hàng loạt. Trước closure, thay đổi evidence trước allocation kích hoạt re-review theo 2.04; sau closure chỉ dùng evidence trước cutoff trong review thông thường, evidence mới đi qua appeal. Kiểm tra quyền và scope ở use case/đường tải file; không tin accountId hoặc timestamp từ client làm bằng chứng quyền truy cập. Giữ được file/version đã được dùng làm căn cứ review.

==> B (dùng chung cách lưu file cho kháng nghị): (Developer B), 2026-12-06 : Đồng ý tái sử dụng cơ chế lưu PostgreSQL và validation PDF/JPEG/PNG, tối đa 5 MB/file theo vòng 1; kiểm tra MIME thực, kích thước và quyền truy cập, không overwrite phiên bản. Appeal sở hữu association và lifecycle của evidence kháng nghị; không trộn quyền truy cập, không cho phép sửa/xóa lịch sử profile hoặc appeal. Không truy cập trực tiếp bảng của module khác.
