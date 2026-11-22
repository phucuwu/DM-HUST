# Approval record: S1-F03 source relock and acceptance evidence, 2026-11-21

**Type:** Verbatim copy of `ask13.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind the source lock under review `211126` (L-1) and the rule for moving the S1-F03 ACs to `implemented` (L-2). Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated:** "PO".

---

# Xin PO xác nhận để khóa lại nguồn yêu cầu (S1-F03)

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>`. Chọn một phương án (A, B) hoặc ghi ý kiến khác.

**Bối cảnh.**

- Code S1-F03 đã xong trên nhánh `feat/s1-f03-student-profiles`; toàn bộ kiểm thử chạy đạt trên máy nhóm.
- Cổng kiểm tra nghiêm ngặt của CI (`trace.py --strict`) đang báo lỗi **"Source path set changed"**: các tài liệu nguồn đã thay đổi so với lần PO khóa gần nhất (mã khóa hiện tại: `211126`).
- Quy định dự án không cho phép nhóm hay AI tự khóa lại: việc khóa cần **mã xác nhận của người duyệt**.

**Các tài liệu đã thay đổi kể từ lần khóa trước** (đều là kết quả các lần PO đã chốt):


| Tài liệu                                        | Thay đổi | Nguồn                                           |
| ------------------------------------------------- | ---------- | ------------------------------------------------ |
| `07-approval-record.md`                           | Mới       | `ask8.md` (D-1 đến D-5)                        |
| `08-approval-record.md`                           | Mới       | `ask9.md` (quy trình hồ sơ)                   |
| `09-approval-record.md`                           | Mới       | `ask10.md` (D-6)                                 |
| `11-approval-record.md`                           | Mới       | `ask12.md` (R-1 đến R-3)                       |
| `backend/docs/design/erd-v1.md`                   | Sửa       | Bản sửa đổi 4 (`ask11.md`, K-1, K-2)         |
| `backend/docs/reviews/sprint1/01-ba-decisions.md` | Sửa       | §2.9–§2.13, §4.11 (các quyết định trên) |

---

## L-1. Khóa lại nguồn với nội dung hiện tại

- **A (đề xuất).** PO xác nhận đã duyệt đúng nội dung hiện tại của 6 tài liệu trên và cấp một **mã xác nhận** (ví dụ ngày duyệt `DDMMYY` như lần trước). Nhóm chạy lệnh khóa với đúng mã đó, rồi chạy CI.
- **B.** PO muốn xem lại tài liệu nào đó trước. Ghi tên tài liệu cần xem; nhóm chưa khóa.

==> A

Mã xác nhận (nếu chọn A):

==> 211126

---

## L-2. Ghi nhận "đã hoàn thành" cho các tiêu chí S1-F03

**Bối cảnh.** Theo quy định, một tiêu chí chỉ được chuyển sang "đã hoàn thành" (`implemented`) khi có **một lần chạy CI thật** đạt, kèm báo cáo kiểm thử. Việc này làm sau khi khóa lại nguồn (L-1) và sau khi nhánh được mở PR.

- **A (đề xuất).** Sau khi CI của PR S1-F03 đạt, nhóm chuyển 51 tiêu chí S1-F03 sang `implemented`, dẫn link lần chạy CI làm bằng chứng, như đã làm với S1-F02.
- **B.** PO muốn duyệt riêng từng nhóm tiêu chí trước khi chuyển.

==> A

---

Người duyệt (ghi tên hoặc vai trò, và mã xác nhận nếu có):

==> PO
