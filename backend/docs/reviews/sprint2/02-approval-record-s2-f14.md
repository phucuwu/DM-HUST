# Approval record: S2-F14 round-2 questions and L-1, 2026-12-05

**Type:** Verbatim copy of two answered documents. The user relayed both on 2026-12-05 with the message "đã chốt L1 và lead-handoff":

1. the round-2 question document for 2.05, which asks in Vietnamese the questions of `specs/014-s2-allocation-residency/lead-handoff.md` section 2;
2. section L-1 of the round-1 question document, as edited after the [round-1 record](01-approval-record-s2-f05.md) was written. That record shows the section before the edit.

Answers are kept exactly as written; the team did not fill in any answer. The working copies of both documents stay outside version control.

**Approver as stated:** none. Both documents asked each answer to carry the name, role and date of the person answering; no answer carries them. The questions were addressed to the BA, PO, lead, architect and the developers A, B and C, and all answers arrived in one relay.

**How the relay message is read.** "L1" is section L-1 of the round-1 document. "lead-handoff" is read as the round-2 questions, which the handoff asks in English and the round-2 document asks in Vietnamese. The handoff's own review table (section 6) is blank, and its reconciliation rows R-01 to R-17 have no answer of their own. This record therefore treats a reconciliation row as decided only where an answered question decides it.

**Scope of effect:** these answers settle questions; they approve no acceptance criterion. Every S2-F14 AC stays `draft` or `blocked` until the PO reviews spec revision 6 (PO-1 of the round-1 record).

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| L-1 | The assignment table in copy 2 | Sprint 2 assignment. A: 2.03 with S2-PLAT-RL (`specs/012-s2-account-administration`, S2-F12) and 2.08 (`specs/017-s2-notifications-reports`, S2-F17). B: 2.04 (`specs/013-s2-applications`, S2-F13). D: 2.05 (`specs/014-s2-allocation-residency`, S2-F14). C: 2.06 (`specs/015-s2-metering-billing`, S2-F15) and 2.07 (`specs/016-s2-invoice-payments`, S2-F16). The column is headed "Feature folder / ID đề xuất"; with the relay "đã chốt" this record treats the table as decided. 2.05 therefore moves from `specs/012-allocation-residency` and S2-F05 to folder 014 and S2-F14, and every US and AC keeps its suffix. 2.08 belongs to A. The answer names no owner for the housing, occupancy and platform changes listed in the original question; the line confirming 2.08 ends at "(xác nhận". | Lead: owners for the housing, occupancy and platform changes. B: update its references to S2-F05 and folder 012. |
| C-6 | not answered | How a finance change reaches D for the clearance recheck remains open. | C + D + lead |
| BA-8 | "A" | Clearance finalizes automatically when Finance reports a complete result with no debt; Accommodation Staff only read it. No finalize operation joins the catalog change ([round-1 record](01-approval-record-s2-f05.md) L-4). | — |
| L-10 | "A" | The master changelog includes `application/` before `accommodation/`; B's changesets never refer to accommodation tables. | Lead edits the master changelog |
| L-11 | "A" | The hosting database can create `btree_gist`; a `platform/` changeset creates it. | Lead coordinates the changeset; deployment check |
| BA-9 | "A" | Accommodation Staff see the clearance state, the blocking reason categories (debt, final charges not yet calculated, finance data incomplete) and the reference time; no amounts or invoice ids. | C confirms its readiness result carries the categories |
| L-9 | "B" | 2.08 serves one accommodation audit review. B and D each supply a check of whether an audit entry is in a staff member's scope. 2.05 serves no audit endpoint and needs no audit-read operation. | A declares the scope-check interface for 2.08 |
| BA-10 | "A" | A cancellation, transfer or continuation recorded by mistake can be reversed with a reason. The previous state is restored only if capacity and the student's other assignments allow it; otherwise the reversal is refused. The application stays allocated. | — |
| BA-12 | "A" | Skip reasons come from a closed list determined by the system; staff cannot skip a qualifying candidate. | — |
| BA-11 | "A" | A transfer may keep or shorten the expected end, which stays after the move instant; it cannot extend it. | — |
| L-12 | "A" | One lock-timeout and retry policy for all modules, written in `architecture.md`, with one error code for contention. | Lead writes it |
| P-02 to P-05, P-08 | placeholder unchanged ("(phản đối nếu có)") | The document asked for an entry only on objection, and none is written. The proposals stay D's working proposals for PO review; they are not approvals. P-08's conditional rows for a finalize operation and an audit-read operation fall away under BA-8 and L-9. | PO review |
| Round-1 items | unchanged, except L-1 | B-1, B-4, B-5; C-1 to C-5; A-1 to A-5; AR-1; PO-1 remain open. | B, C, A, architect, PO |

---

## Copy 1: round-2 question document, as answered

# Câu hỏi vòng 2 cho S2-F05 (xếp phòng và lưu trú, WBS 2.05)

Ngày lập: 2026-12-05. Người lập: nhóm backend phần 2.05 (D).

**Vì sao có vòng 2.** Vòng 1 đã chốt phần lớn nghiệp vụ. Khi rà lại toàn bộ nguồn, chúng tôi gặp thêm 10 chỗ chưa thể tự quyết:

- quyền xem đến từng trường dữ liệu;
- thứ tự migration;
- cách nhận tín hiệu khi tài chính thay đổi;
- phạm vi của thao tác hủy bỏ.

Mỗi câu xuất phát từ một ví dụ phản chứng, xem `specs/012-allocation-residency/design-review.md` mục 4b. Bản tiếng Anh, có nguồn trích dẫn và test đề xuất cho từng phương án, nằm ở `specs/012-allocation-residency/lead-handoff.md`.

**Cách trả lời.** Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**, ví dụ `==> A — Nguyễn Văn A (BA), 2026-12-06`. Phương án ghi **(đề xuất)** chỉ là gợi ý, chưa phải quyết định. Chúng tôi chép nguyên văn câu trả lời vào biên bản, không tự điền thay và không tự tạo mã duyệt. Các AC liên quan vẫn giữ trạng thái chặn cho đến khi đúng người có thẩm quyền trả lời.

## Tóm tắt


| #     | Câu hỏi                                                                                           | Người trả lời      | Đang chặn                              | Mức    |
| ----- | --------------------------------------------------------------------------------------------------- | ---------------------- | ---------------------------------------- | ------- |
| C-6   | D nhận tin "tài chính thay đổi" bằng cách nào để xét lại clearance                      | C + D + lead           | 006-04, 006-07                           | **Cao** |
| BA-8  | Ai chốt clearance: hệ thống tự chốt hay nhân viên chốt                                      | BA (PO duyệt AC)      | 006-03; danh mục quyền lead đang gộp | **Cao** |
| L-10  | Thứ tự chạy migration giữa`application/` (B) và `accommodation/` (D)                           | Lead + B               | Migration đầu tiên của D             | **Cao** |
| L-11  | Database production có tạo được`btree_gist` không                                             | Lead / vận hành      | Ràng buộc chống trùng lịch          | **Cao** |
| BA-9  | Nhân viên lưu trú được xem những thông tin clearance nào                                  | BA + PO, C góp ý     | 006-05                                   | Vừa    |
| L-9   | Ai làm chức năng xem lịch sử audit lưu trú                                                   | Lead + A + PO (+B)     | Chưa có AC                             | Vừa    |
| BA-10 | Có cho hủy bỏ một lần hủy chỗ, chuyển phòng hoặc nhận phòng nối tiếp ghi nhầm không | BA                     | Có thể thêm AC                        | Vừa    |
| BA-12 | Lý do bỏ qua ứng viên do hệ thống xác định hay nhân viên được ghi                     | BA                     | 001-02                                   | Thấp   |
| BA-11 | Khi chuyển phòng được đổi ngày kết thúc thế nào                                         | BA                     | 003-01                                   | Thấp   |
| L-12  | Một chính sách chung về thời gian chờ khóa và thử lại                                     | Lead + kiến trúc sư | Không chặn                             | Thấp   |

---

## C-6. D nhận tin "tài chính thay đổi" bằng cách nào? (C + D + lead)

**Bối cảnh.**

- RES yêu cầu xét lại clearance "khi Finance ghi nhận thay đổi".
- Hợp đồng của C chỉ cho D *hỏi* tình trạng tài chính. Hàng đợi sự kiện `FinancialOutcomeFeed` của C hiện chỉ dành cho A (2.08).
- C không thể gọi thẳng sang D: lúc đó C đang giữ khóa finance, rồi lại phải lấy khóa theo sinh viên của D, ngược với thứ tự khóa đã chốt (L-2).
- Backend hiện không có bộ lập lịch (scheduler) nào.

**Ví dụ.** X trả phòng, còn nợ, nên clearance đang chờ. Ngày 10/12 Finance ghi nhận X đã trả tiền. Không có gì báo cho D, nên clearance của X vẫn ở trạng thái chờ mãi.

- **A (đề xuất).** C mở hàng đợi sự kiện (dạng con trỏ, giống `FinancialOutcomeFeed`) cho cả D. Một job định kỳ của D đọc hàng đợi, lọc trùng theo mã sự kiện, rồi hỏi lại tình trạng tài chính. Cách này bền vững và giữ đúng thứ tự khóa. Cần một scheduler ở platform; 2.08 cũng cần cái này để đọc hàng đợi.
- **B.** Không có tín hiệu. D xét lại khi có người mở clearance, cộng một lượt quét định kỳ. C không phải sửa gì, nhưng lượt quét ngày càng lớn và vẫn cần scheduler.
- **C.** C phát sự kiện trong bộ nhớ sau khi commit, D xử lý. Không cần scheduler, nhưng mất sự kiện nếu server dừng giữa chừng, nên vẫn phải có lượt quét dự phòng.

==>

## BA-8. Ai chốt clearance?

**Bối cảnh.** RES §1.2 viết nhân viên lưu trú "kiểm tra kết quả clearance khi đóng kỳ ở". RES §2.4 bước 4 lại chỉ viết "chỉ chốt clearance khi…". AC hiện tại để hệ thống tự chốt. Lead đang gộp danh mục quyền (L-4); nếu nhân viên phải chốt thì cần thêm một quyền ngay bây giờ.

- **A (đề xuất).** Hệ thống tự chốt khi Finance báo đã đủ dữ liệu và không còn nợ. Nhân viên chỉ xem.
- **B.** Nhân viên bấm chốt sau khi kiểm tra. Hệ thống từ chối nếu còn nợ hoặc dữ liệu chưa đủ. Cách này cần thêm một quyền, một danh sách việc và một AC.

==>A

## L-10. Thứ tự chạy migration giữa `application/` và `accommodation/` (Lead + B)

**Bối cảnh.** `data-model.md` của B cho thư mục `application/` chạy *sau* `accommodation/`. Bảng `room_assignment` của D có cột `application_id` trỏ sang bảng đơn của B. Với thứ tự này, trên một database mới, migration của D sẽ lỗi vì bảng của B chưa có.

- **A (đề xuất).** Cho `application/` chạy trước `accommodation/`, vì bảng của B không trỏ sang bảng nào của D. Cách này phải sửa master changelog, là file dùng chung do lead quản lý.
- **B.** Giữ cột `application_id` nhưng không đặt khóa ngoại trong CSDL. Tính đúng đắn khi đó dựa vào code.

==>A

## L-11. Database production có tạo được `btree_gist` không? (Lead / vận hành)

**Bối cảnh.** AR-2 đã chọn thêm ràng buộc `EXCLUDE` để chống trùng lịch của một sinh viên; ràng buộc này cần extension `btree_gist`. Repo không ghi database production đặt ở đâu.

- **A (đề xuất).** Có. Thêm một changeset trong `platform/` để tạo extension này.
- **B.** Không. Khi đó chỉ dùng khóa theo sinh viên, và kiến trúc sư xem lại AR-2.

==>A

## BA-9. Nhân viên lưu trú được xem thông tin clearance nào?

**Bối cảnh.** RES chỉ nói "chỉ hiện thông tin cần cho clearance". Kết quả C trả về là tổng nợ của sinh viên trên **mọi** tòa nhà.

**Ví dụ.** Năm ngoái X ở tòa B, năm nay ở tòa A. Nhân viên phụ trách tòa A đóng kỳ ở của X. Nếu hiện số tiền thì nhân viên thấy cả khoản nợ của tòa B, là tòa ngoài phạm vi của họ.

- **A (đề xuất).** Chỉ hiện trạng thái (chờ, đã chốt, hủy), loại lý do (còn nợ, còn khoản cuối kỳ chưa tính, dữ liệu tài chính chưa đủ) và thời điểm tham chiếu. Không hiện số tiền hay mã hóa đơn; sinh viên hỏi Finance để biết số tiền.
- **B.** Như A, thêm tổng số tiền nợ.
- **C.** Hiện số tiền theo từng hóa đơn trong phạm vi. Cách này cần C sửa hợp đồng.

==>A

## L-9. Ai làm chức năng "xem lịch sử audit lưu trú"? (Lead + A + PO, có B)

**Bối cảnh.** Ma trận quyền cho Accommodation Staff "xem lịch sử audit lưu trú trong phạm vi". Theo NOT §2.5, lịch sử này gồm cả đơn và kháng nghị (của B) lẫn xếp phòng và lưu trú (của D). Hiện D chỉ *ghi* audit; chưa ai làm phần *xem*.

- **A.** Mỗi module tự làm màn xem audit của mình, như housing đã làm với `ROOM_AUDIT_READ`. B và D mỗi bên thêm một endpoint và một AC.
- **B (đề xuất).** 2.08 làm một chỗ xem chung. B và D mỗi bên cung cấp hàm kiểm tra "bản ghi này có thuộc phạm vi của nhân viên không".

==>B

## BA-10. Có cho hủy bỏ một lần hủy chỗ, chuyển phòng hoặc nhận phòng nối tiếp ghi nhầm không?

**Bối cảnh.** Ở vòng 1, BA-3 chỉ hỏi về nhận phòng và trả phòng.

**Ví dụ.** Nhân viên duyệt nhầm yêu cầu hủy của X (đúng ra là của Y). Chỗ của X bị hủy. Đơn của X không được quay lại hàng chờ (RES §2.4). X chỉ còn cách nộp đơn mới, có thể khi đợt đăng ký đã đóng.

- **A (đề xuất).** Cho hủy bỏ, kèm lý do. Hệ thống chỉ khôi phục trạng thái cũ nếu sức chứa và các chỗ khác của sinh viên vẫn cho phép; nếu không thì từ chối. Đơn vẫn ở trạng thái đã xếp.
- **B.** Không cho; giữ như hiện tại, chỉ hủy bỏ được nhận phòng và trả phòng.
- **C.** Chỉ cho hủy bỏ việc hủy chỗ.

==>A

## BA-12. Lý do bỏ qua ứng viên do hệ thống xác định hay nhân viên được ghi?

**Bối cảnh.** RES bắt buộc "ghi lý do" khi bỏ qua ứng viên xếp trên. Mọi điều kiện trong RES (STUDYING, sức chứa trong thời gian ở, trùng lịch, tài khoản) hệ thống đều tự kiểm tra được.

- **A (đề xuất).** Hệ thống tự ghi lý do từ một danh sách cố định. Nhân viên không được bỏ qua người đủ điều kiện.
- **B.** Như A, và nhân viên còn được ghi một lý do có chứng từ để bỏ qua người đủ điều kiện, ví dụ nhu cầu tiếp cận đặc biệt. Khi đó BA cần nói rõ lý do thế nào là hợp lệ.

==>A

## BA-11. Khi chuyển phòng, được đổi ngày kết thúc thế nào?

**Bối cảnh.** RES viết "giữ ngày kết thúc dự kiến, trừ khi nhân viên cho phép một ngày kết thúc mới hợp lệ". Chưa rõ thế nào là "hợp lệ".

**Ví dụ.** Đơn của X kết thúc 30/6. Ngày 1/5 nhân viên chuyển X sang phòng khác và đổi ngày kết thúc thành 31/8. X giữ chỗ thêm tháng 7 và 8 mà không qua hàng chờ.

- **A (đề xuất).** Chỉ được rút ngắn, tức ngày kết thúc mới bằng hoặc sớm hơn ngày cũ, và sau thời điểm chuyển.
- **B.** Được kéo dài, nhưng không quá khoảng thời gian ở của đợt đăng ký.
- **C.** Được đổi tùy ý, miễn còn sức chứa và không trùng lịch.

==>A

## L-12. Một chính sách chung về thời gian chờ khóa và thử lại? (Lead + kiến trúc sư)

**Bối cảnh.** Platform hiện đặt thời gian chờ mỗi câu lệnh là 30 giây và không đặt thời gian chờ khóa. C tự đặt chờ khóa 5 giây, chờ câu lệnh 25 giây và thử lại 2 lần. Hệ quả là cùng một tình huống tranh chấp, mỗi module trả về một lỗi khác nhau.

- **A (đề xuất).** Một chính sách chung, ghi trong `architecture.md`, dùng một mã lỗi chung.
- **B.** Mỗi module tự chọn.

==>A

---

## Đề xuất của D không cần trả lời (chỉ ghi nếu phản đối)


| #    | Đề xuất                                                                                                                                                                                                                                               | Người nên xem  |
| ---- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------- |
| P-02 | Thời điểm hiệu lực khi nhận phòng, chuyển phòng, trả phòng có thể bỏ trống; khi đó lấy giờ server. Nếu có ghi thì không được muộn hơn giờ server. Mục đích là tránh lỗi do đồng hồ máy người dùng chạy nhanh. | PO, frontend lead |
| P-03 | Duyệt hủy chỗ có hiệu lực ngay lúc duyệt. Nếu duyệt trước ngày bắt đầu ở thì hủy toàn bộ chỗ.                                                                                                                                      | PO                |
| P-04 | "Tạm giữ ghép" khi thiếu dữ liệu tư cách hoặc dữ liệu phòng nghĩa là từ chối xác nhận với một mã lỗi riêng. Không lưu gì và ứng viên giữ nguyên thứ hạng.                                                               | PO                |
| P-05 | Sinh viên thấy quyết định, thời điểm quyết định và lý do của nhân viên (nếu có), nhưng không thấy tên người duyệt, giống cách B hiển thị đơn.                                                                             | PO, frontend lead |
| P-08 | Bảng quyền theo từng thao tác (xem`lead-handoff.md` mục 1.2). Clearance thuộc tòa nhà của phòng cuối cùng trong kỳ ở.                                                                                                                      | Lead, A, PO       |

==> (phản đối nếu có)

## Còn chưa trả lời từ vòng 1

L-1 (lead); B-1, B-4, B-5 và xác nhận B-2, B-3, B-6 (B); C-1 đến C-5 (C); A-1 đến A-5 (A); AR-1 (kiến trúc sư); PO-1 (PO duyệt từng AC). Các câu trả lời vòng 1 chưa có tên, vai trò và ngày. Nếu bổ sung được thì rất tốt.

---

## Copy 2: section L-1 of the round-1 question document, as edited

### L-1. Chỉ định người phụ trách cho các phần chưa có chủ

Chia việc hiện tại chỉ có A, B, C, D. Các phần sau đang được D và C cùng cần, nhưng chưa có ai làm:

Tóm lại phân công là như sau:



| Người | WBS               | Feature folder / ID đề xuất                 | Điểm cũ            |
| ------- | ----------------- | ---------------------------------------------- | --------------------- |
| A       | 2.03 + S2-PLAT-RL | `specs/012-s2-account-administration`/`S2-F12` | 3 + RL chưa estimate |
| A       | 2.08              | `specs/017-s2-notifications-reports`/`S2-F17`  | 2                     |
| B       | 2.04              | `specs/013-s2-applications`/`S2-F13`           | 8                     |
| D       | 2.05              | `specs/014-s2-allocation-residency`/`S2-F14`   | 5                     |
| C       | 2.06              | `specs/015-s2-metering-billing`/`S2-F15`       | 5                     |
| C       | 2.07              | `specs/016-s2-invoice-payments`/`S2-F16`       | 3                     |


|  |  |                                         |                   |
| - | - | --------------------------------------- | ----------------- |
|  |  | Theo đề xuất của C, 2.08 giao cho A | ==> (xác nhận  |
