# Approval record: S2-F05 open questions BA-1 to D-1, 2026-12-05

**Type:** Verbatim copy of the S2-F05 question document as answered and relayed by the user on 2026-12-05 with the message "đã chốt". It is the evidence behind every reference to this file. Answers are kept exactly as written; the team did not fill in any answer. The working copy of the document stays outside version control.

**Approver as stated:** none. The document asked each answer to carry the name, role and date of the person answering; no answer carries them. The questions were addressed to the BA, PO, lead, architect and the developers A, B and C, and all answers arrived in one relay. Where an answer concerns another owner's contract (B-2, B-3, B-6), this record states the relayed position only. Agreement to a contract revision is recorded in that contract's own agreement table, not here.

**Scope of effect:** these answers settle questions; they approve no acceptance criterion. Every S2-F05 AC stays `draft` or `blocked` until the PO reviews revision 3 (PO-1).

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| BA-1 | "A" | For new allocations and the per-student overlap rule, a CheckedIn assignment reserves through its expected end date, that is, until 00:00 business time on the next day. After that the resident still counts as present for occupancy, billing, the current room and the Inactive guard. An overstay that conflicts with a later reservation flags the room (BA-6). Resolves OPEN-10 and DR-04. | — |
| BA-2 (1) | "A" | New continuation check-in. Checking in the student's Allocated next stay while they hold a CheckedIn stay ends the old assignment at the same instant (CheckedOut, reason continuation), in one transaction. Into another room it needs scope over both rooms, like a transfer. Resolves the business part of DR-19. | Architect (AR-1) |
| BA-2 (2) | "A" | A continuation keeps one stay for clearance. Clearance opens only on a real departure. | — |
| BA-3 | "A" | A check-in or checkout recorded by mistake can be reversed with a reason. The assignment returns to its previous state and the history keeps both records. A reversal is refused when the released unit has since been reserved again; staff then use a transfer or cancellation. Resolves DR-25 (1). | — |
| BA-4 | "A" | When Finance reports a change after a clearance is final, the clearance and its history stay final and the case appears in the scoped Accommodation Staff review list. No automatic reopen. Resolves DR-25 (2). | C's readiness-changed signal (C-4) |
| BA-5 | "A" | Allocation is refused while the student's account is Inactive. The application stays queued and can be allocated after reactivation, before the cutoff. Resolves DR-27. | A's eligibility contract (A-1); B's claim (B-6) |
| BA-6 | "A" | An overstay conflict flags the room, blocks new allocations into the conflicting interval and blocks the conflicting arrival until staff resolve it. The resident stays visible as present. Resolves OPEN-07. | — |
| BA-7 | "A" | No change; RES-Q01 stands. | — |
| PO-1 (A-1) | "A" | Assumption A-1 confirmed: arrival, move and departure times cannot be later than the recording time. | — |
| PO-1 (US/AC) | "OK" | The PO reviews each AC of revision 3. This record approves no AC. | PO review of revision 3 |
| PO-2 | "A" | AC-S1-F04-009-03, AC-S1-F05-003-01 to 003-03 and AC-S1-F05-002-04 stay `deferred` with a note "realized by S2-F05" and the new AC IDs. Their text is not changed. Resolves OPEN-09. | Applied with the registry delta |
| L-1 | not answered | Owners for housing, occupancy and platform, and confirmation of the 2.08 owner, remain open. | Lead |
| L-2 | "A" | Global lock order: `role` → `user_account` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (ascending id) → shared per-student residency key → finance student → remaining finance tiers → publication fence. Ascending key within a tier; never an earlier tier after a later one. Resolves DR-22. | Lead updates constitution §V; B and C adopt it |
| L-3 | "A" | One lead change widens the checker: US, AC and TC accept `S[12]`; BR also accepts `BR-S2-(ACC|APP|PAY|NOT)-\d{2,3}`; self-tests included. | Lead delivery |
| L-4 | "A" | One catalog change adds the operations of B, C and D, confirmed by the PO, with `OperationPermissionsTest` extended. | Lead and A delivery |
| L-5 | "A" | S2-F05 proposes its tables in a feature-local `data-model.md`, reviewed by the architect at G6; ERD v2 consolidates later. Resolves DR-08. | — |
| L-6 | "A" | Sprint 2 gate entries go to `backend/docs/reviews/sprint2/04-design-gate.md`, with matching constitution wording. | Lead delivery |
| L-7 | "A" | When the producer already depends on the consumer, the consumer declares the interface in its own `contract` and the producer implements it (the `RoomReservationProbe` pattern). 2.08 lives in its own module. Resolves DR-20 as a rule. | B (B-1), C (C-3) and A (A-4) apply it |
| L-8 | "A" | Outcomes are published through a pull, cursor-based feed with event ids and consumer-side deduplication, written in the command's transaction. No platform change. Resolves the mechanism of OPEN-08. | Consumers agree the shapes |
| AR-1 | "trong ngày hôm nay" | The architect plans to review D's `data-model.md` on 2026-12-05. | `data-model.md`; architect verdict |
| AR-2 (1) | "A" | A new effective-start instant column, added by a new changeset. Resolves the option of DR-03. | G6 |
| AR-2 (2) | "A" | Shared per-student key with B, plus an `EXCLUDE` constraint (`btree_gist`) on the reservation interval as a second guard. The extension goes through the master changelog with lead coordination. | Platform owner (L-1); lead |
| B-1 | not answered | Inverting `hasOverlappingAssignment` remains open. | B |
| B-2 | "A" | Relayed position: the claim reads the `Clock` after locking the application, and D rechecks the cutoff after its last room lock. | B's agreement in contract r1 |
| B-3 | "A" | Relayed position: the shared per-student key is a platform advisory transaction lock on a namespace and the student UUID, placed after `room` in the L-2 order. | Platform owner (L-1); B's agreement |
| B-4, B-5 | placeholder unchanged | B has not confirmed D's answers to CQ-5 and CQ-4. | B |
| B-6 | "Đồng ý" | Relayed position: the claim refuses an Inactive account (with BA-5), and B's data-model reference "DR-01" should read DR-02. | B applies it |
| C-1, C-2 | not answered | Billing-consistency mechanism (DR-21) and stay identity (DR-24) remain open. | C |
| C-3 to C-5 | placeholders unchanged | C has not confirmed. | C |
| A-1 to A-5 | not answered or placeholders unchanged | Eligibility, building scope, `StudentHome`, 2.08 ownership and the provider javadoc remain open. | A |
| D-1 | "A" | Restore the three spec files, rebase on `main`, write revision 3. Done on 2026-12-05: files restored, branch rebased onto `46dca7e`. | — |
| Resolved from sources | "Đồng ý" | OPEN-06 resolved by NOT §2.1 (scoped work list); DR-17 and Q9 resolved by PR #43; OPEN-01 has B's r1, pending agreement; DR-12 partly resolved by the permission matrix. | — |

---

# Câu hỏi cần trả lời trước khi làm S2-F05 (xếp phòng và lưu trú, WBS 2.05)

Ngày lập: 2026-12-05. Người lập: nhóm phát triển backend DMS, phần 2.05 (D).

**Vì sao cần.** Quy định dự án (Constitution) không cho viết code khi AC chưa được người có thẩm quyền duyệt, và không cho tạo bảng dữ liệu khi thiết kế còn lỗi mức P0/P1 chưa được **người** xác nhận. AI tự review không được tính. Tài liệu này gom **mọi câu hỏi còn mở** của S2-F05, xếp theo người trả lời.

**Nguồn.** Bản review thiết kế độc lập r3 (DR-01 đến DR-28), các mục OPEN trong `specs/012-allocation-residency/spec.md` bản 2, hợp đồng r1 của B (`specs/013-s2-applications/contracts/allocation-queue.md` trên `main`) và đề xuất p06 của C (nhánh `feat/s2-metering-billing`).

**Cách trả lời.** Ghi ngay sau dấu `==>`. Chọn một phương án (A, B, C…) hoặc ghi ý kiến khác. Phương án có ghi **(đề xuất)** là lựa chọn nhóm khuyên dùng, nhưng không có nghĩa là đã được chọn. Mỗi lần trả lời, xin ghi **người trả lời, vai trò và ngày**, ví dụ: `==> A — Nguyễn Văn A (BA), 2026-12-06`. Nhóm không tự điền câu trả lời và không tự tạo mã duyệt.

Viết tắt: A = phần tài khoản/hồ sơ và dịch vụ hỗ trợ (2.03, có thể cả 2.08), B = phần đơn và hàng chờ (2.04), C = phần hóa đơn và thanh toán (2.06–2.07), D = phần xếp phòng và lưu trú (2.05).

## Tóm tắt


| #          | Câu hỏi                                                                        | Người trả lời | Đang chặn                                               | Gấp    |
| ---------- | -------------------------------------------------------------------------------- | ----------------- | --------------------------------------------------------- | ------- |
| BA-1       | Ở quá ngày kết thúc dự kiến thì chỗ còn bị giữ cho kỳ sau không    | BA                | Xếp phòng, kiểm tra trùng lịch, thiết kế dữ liệu | **Cao** |
| BA-2       | Sinh viên ở tiếp kỳ sau thì ghi nhận chuyển kỳ thế nào                 | BA                | Nhận phòng, trả phòng, thiết kế dữ liệu           | **Cao** |
| BA-3       | Sửa một lần nhận hoặc trả phòng ghi nhầm                                 | BA                | Chức năng sửa sự kiện                                | Vừa    |
| BA-4       | Clearance đã xong thì phát sinh nợ mới                                     | BA                | Clearance tài chính                                     | Vừa    |
| BA-5       | Tài khoản bị khóa có được xếp phòng không                             | BA                | Xếp phòng                                               | Thấp   |
| BA-6       | Ở quá hạn chồng với người sắp đến thì chặn gì                       | BA                | Gắn cờ ở quá hạn                                     | Vừa    |
| BA-7       | Có cần danh sách chỗ đã quá ngày bắt đầu mà chưa nhận phòng       | BA                | Không chặn (tùy chọn)                                 | Thấp   |
| PO-1       | Chấp nhận giả định A-1 và bộ US/AC sau khi sửa                           | PO                | **Mọi code S2-F05**                                      | **Cao** |
| PO-2       | Xử lý các AC Sprint 1 đang hoãn mà S2-F05 sẽ làm                         | PO                | Không chặn code                                         | Thấp   |
| L-1        | Chỉ định người phụ trách housing, occupancy, platform; xác nhận 2.08    | Lead              | Khóa phòng, dữ liệu phòng, báo cáo                 | **Cao** |
| L-2        | Một thứ tự khóa chung cho cả nhóm, sửa Constitution                       | Lead              | Mọi lệnh có khóa                                      | **Cao** |
| L-3        | Sửa`trace.py` nhận mã Sprint 2                                                | Lead              | Đưa S2-F05 vào registry                                | **Cao** |
| L-4        | Thêm quyền mới vào`Operation` trong một lần sửa                           | Lead + A + PO     | Phân quyền                                              | Vừa    |
| L-5        | Thiết kế bảng theo từng feature thay cho ERD v2                              | Lead              | Mọi bảng mới                                           | Vừa    |
| L-6        | Ghi kết quả gate Sprint 2 ở đâu                                             | Lead              | Gate G2                                                   | Thấp   |
| L-7        | Quy tắc chiều phụ thuộc giữa module                                         | Lead              | Mọi hợp đồng giữa module                             | **Cao** |
| L-8        | Cách đưa kết quả nghiệp vụ cho 2.06, 2.08, occupancy                      | Lead + C + A      | Bàn giao kết quả                                       | Vừa    |
| AR-1       | Review gate G2/G6 cho bảng của D                                               | Kiến trúc sư   | Mọi migration của D                                     | **Cao** |
| AR-2       | Mốc thời gian dạng thời điểm; ràng buộc CSDL hay khóa                   | Kiến trúc sư   | Thiết kế dữ liệu                                      | **Cao** |
| B-1 … B-6 | Sửa hợp đồng r1 và trả lời CQ-2, CQ-4, CQ-5                               | B (+ D, lead)     | Xếp phòng theo hàng chờ                               | **Cao** |
| C-1 … C-5 | Cơ chế nhất quán hóa đơn,`stayId`, chiều hợp đồng, mở lại clearance | C (+ D, lead)     | Dữ liệu cho hóa đơn, clearance                       | **Cao** |
| A-1 … A-5 | Điều kiện hợp lệ của sinh viên, phạm vi tòa nhà,`StudentHome`, 2.08    | A                 | Xếp phòng, phân quyền, phòng hiện tại              | **Cao** |
| D-1        | Ba file spec đang bị xóa chưa commit                                         | D (chủ nhánh)   | Registry của S2-F05                                      | **Cao** |

**Thứ tự đề xuất:** D-1 trước (5 phút). Tiếp theo là BA-1, BA-2, L-2, L-7 vì chúng quyết định cấu trúc dữ liệu. Sau đó B-1…B-6, C-1…C-5, A-1…A-5, L-1, L-3. Cuối cùng PO-1 khi spec bản 3 đã ghi đủ các câu trả lời.

---

## Phần 1. BA (nghiệp vụ)

### BA-1. Sinh viên đã nhận phòng nhưng ở quá ngày kết thúc dự kiến: chỗ đó còn bị giữ cho các kỳ sau không?

**Bối cảnh.** Tài liệu 2.05 có hai câu kéo theo hai hướng khác nhau:

- §1.4 nói sinh viên đã nhận phòng (CheckedIn) giữ chỗ "cho đến khi trả phòng thực tế".
- §2.3 nói nếu ở quá hạn chồng với một chỗ đã xếp cho người sau thì "gắn cờ phòng để xử lý". Câu này ngụ ý được phép xếp người sau từ sau ngày kết thúc dự kiến.

Tài liệu 2.04 (§2.2 và tình huống 1) cho sinh viên đang ở nộp đơn cho kỳ bắt đầu 1/7 khi kỳ hiện tại kết thúc 30/6.

**Ví dụ.** Phòng R có 1 chỗ. X đang ở, ngày kết thúc dự kiến là 30/6. Ngày 1/5, nhân viên muốn xếp Y vào R từ 1/7.

- **A (đề xuất).** Khi xét xếp phòng mới, chỗ của X chỉ được giữ hết ngày 30/6. Nếu X ở lố, X vẫn được tính là đang ở (cho hóa đơn, báo cáo, phòng hiện tại) và phòng bị gắn cờ để xử lý (xem BA-6). Kết quả: Y được xếp. X cũng được xếp trước chỗ cho kỳ sau.
- **B.** Chỗ của X được giữ đến khi X trả phòng thật. Kết quả: Y bị từ chối cho đến khi X trả phòng. X cũng **không thể** được xếp trước chỗ kỳ sau, vì chỗ mới trùng với chỗ X đang giữ.

**Hệ quả.** Phương án B làm cho việc gia hạn ở kỳ sau không thể xếp trước ngày chuyển kỳ.

==> A

### BA-2. Sinh viên ở tiếp kỳ sau thì ghi nhận việc chuyển kỳ thế nào?

**Bối cảnh.** Quy trình 2.05 có nhận phòng, chuyển phòng và trả phòng, nhưng chưa có trường hợp sinh viên đang ở rồi ở tiếp kỳ mới. Mỗi kỳ là một đơn riêng, nên có một lần xếp phòng riêng.

**Ví dụ.** X ở R1 đến 30/6 và đã được xếp phòng (R1 hoặc R2) từ 1/7. Sáng 1/7 X vẫn đang ở. Cả ba cách ghi nhận hiện có đều sai:

- Trả phòng lúc 9h rồi nhận phòng lúc 9h: từ 0h đến 9h X giữ hai chỗ cùng lúc. Nếu cùng phòng R1 thì R1 bị đếm X hai lần.
- Ghi lùi cả hai về 0h: ghi lại một lần rời đi và một lần đến nơi không có thật.
- Dùng chuyển phòng: bị từ chối, vì chỗ mới trùng với chính chỗ đã xếp sẵn cho X.

**(1) Cách ghi nhận:**

- **A (đề xuất).** Thêm thao tác "nhận phòng nối tiếp". Khi nhân viên ghi nhận X nhận chỗ kỳ mới, hệ thống tự kết thúc kỳ cũ đúng tại thời điểm đó, trong cùng một lần lưu. Nếu khác phòng thì việc này giống chuyển phòng, nhưng dùng chỗ đã xếp sẵn.
- **B.** Ghi trả phòng kỳ cũ và nhận phòng kỳ mới như hai việc riêng, chấp nhận khoảng thời gian X giữ hai chỗ.
- **C.** Sinh viên ở tiếp phải trả phòng kỳ cũ trước rồi mới được xếp phòng kỳ sau.

==> (1) A

**(2) Clearance tài chính:** việc ở nối tiếp có được coi là "ở liên tục" như chuyển phòng không, tức là không mở clearance khi chuyển kỳ?

- **A (đề xuất).** Có. Clearance chỉ mở khi sinh viên rời ký túc xá thật.
- **B.** Không. Mỗi kỳ kết thúc đều mở clearance.

==> (2) A

### BA-3. Sửa một lần nhận phòng hoặc trả phòng bị ghi nhầm

**Bối cảnh.** §2.3 (RES-Q02) cho nhân viên sửa sự kiện kèm lý do, và nói "chuyển sai thời điểm hoặc sai người sang sửa". Spec hiện chỉ cho sửa **thời điểm**. Chưa rõ cách xử lý các trường hợp:

- ghi nhận phòng cho nhầm sinh viên, hoặc cho sinh viên thực ra không đến;
- ghi trả phòng nhầm.

**Ví dụ.** Nhân viên ghi trả phòng cho X nhầm (người trả phòng là Z). Chỗ của X đã được giải phóng, và một giờ sau một người khác được xếp vào chỗ đó.

- **A (đề xuất).** Cho phép hủy bỏ một lần ghi nhầm kèm lý do, đưa trạng thái về như trước. Lịch sử giữ cả bản ghi nhầm lẫn bản sửa. Nếu chỗ đã bị người khác lấy, hệ thống từ chối và nhân viên xử lý bằng các thao tác thường (chuyển phòng, hủy chỗ).
- **B.** Không cho đảo trạng thái. Chỉ cho ghi một sự kiện ngược lại kèm lý do, ví dụ ghi X nhận phòng lại.
- **C.** Chỉ cho sửa thời điểm. Ghi nhầm người thì báo quản trị xử lý ngoài hệ thống.

==> A

### BA-4. Clearance đã hoàn tất, sau đó Finance ghi thêm một khoản nợ hợp lệ

**Ví dụ.** X trả phòng tháng 7. Tháng 8 clearance hoàn tất vì không còn nợ. Tháng 9 Finance phát hiện tháng 7 tính thiếu tiền điện và ghi điều chỉnh, nên X lại có nợ.

- **A (đề xuất).** Clearance đã xong giữ nguyên lịch sử. Hệ thống đưa trường hợp vào danh sách việc cần xem xét của Accommodation Staff. Nợ vẫn được thu bình thường qua Finance.
- **B.** Tự động mở lại clearance về trạng thái chờ.
- **C.** Không làm gì. Clearance đã xong là xong; Finance tự thu nợ.

==> A

### BA-5. Tài khoản sinh viên bị khóa (Inactive) sau khi đơn đã được duyệt: có được xếp phòng không?

**Bối cảnh.** §2.2 của 2.05 chỉ yêu cầu kiểm tra lại STUDYING khi xếp phòng. 2.04 yêu cầu tài khoản Active khi nộp đơn.

- **A (đề xuất).** Không. Từ chối giống như khi không còn STUDYING. Đơn vẫn ở trong hàng chờ, và được xếp nếu tài khoản mở lại trước hạn đóng xếp phòng.
- **B.** Có. Chỉ kiểm tra STUDYING như tài liệu.

==> A

### BA-6. Ở quá hạn chồng với người sắp đến: hệ thống chặn những gì? (OPEN-07)

**Bối cảnh.** §2.3 ghi: "flag the affected room for resolution before another allocation or arrival". Nhóm hiểu là phải xử lý xung đột trước khi xếp thêm hoặc trước khi người sau nhận phòng.

**Ví dụ.** Phòng R có 1 chỗ. X ở lố sau 30/6. Y đã được xếp vào R từ 1/7.

- **A (đề xuất, theo cách hiểu trên).** Gắn cờ phòng R. Chặn việc xếp thêm người vào khoảng thời gian bị trùng. Chặn Y nhận phòng R cho đến khi nhân viên xử lý (ghi X trả phòng, chuyển Y sang phòng khác, hoặc hủy chỗ của Y). X vẫn hiện là đang ở.
- **B.** Chỉ gắn cờ và liệt kê, không chặn gì.

==> A

### BA-7 (tùy chọn). Có cần danh sách các chỗ đã quá ngày bắt đầu mà chưa nhận phòng không?

**Bối cảnh.** Theo RES-Q01 đã duyệt, chỗ không đến nhận chỉ vào danh sách xem xét **sau ngày kết thúc** kỳ ở. Một kỳ ở cả năm mà sinh viên không đến thì giữ chỗ cả năm, trừ khi nhân viên chủ động hủy.

- **A (đề xuất).** Giữ nguyên như đã duyệt.
- **B.** Thêm một danh sách tham khảo các chỗ đã quá ngày bắt đầu N ngày mà chưa nhận phòng. Không tự hủy và không đổi quy tắc giữ chỗ. Nếu chọn, xin ghi N.

==> A

---

## Phần 2. PO

### PO-1. Chấp nhận giả định A-1 và bộ US/AC của S2-F05

**Giả định A-1.** Thời điểm nhận phòng, chuyển phòng và trả phòng là việc **đã xảy ra**. Hệ thống từ chối thời điểm muộn hơn lúc ghi nhận. Ví dụ: không thể ghi "X trả phòng lúc 17h" khi bây giờ mới 9h.

- **A (đề xuất).** Chấp nhận A-1.
- **B.** Cho ghi trước sự kiện trong tương lai. Xin nêu giới hạn.

==> (A-1) A

**Bộ US/AC.** Spec bản 2 có 47 AC (18 nháp, 29 bị chặn). Nhóm sẽ gửi spec bản 3, đã ghi các câu trả lời trong tài liệu này, để PO duyệt từng AC. Hiện chưa có AC nào được duyệt, và nhóm không tự đánh dấu `ready`.

==> OK

### PO-2. Các AC Sprint 1 đang hoãn mà S2-F05 sẽ làm (OPEN-09)

Các AC này gồm AC-S1-F04-009-03; AC-S1-F05-003-01 đến 003-03; AC-S1-F05-002-04.

- **A (đề xuất).** Giữ trạng thái `deferred`, ghi chú "được thực hiện bởi S2-F05" kèm mã AC mới. Không sửa nội dung AC cũ.
- **B.** Chuyển các AC cũ sang S2-F05 và đánh dấu thay thế (`superseded`).
- **C.** Không liên kết gì.

==> A

## Phần 3. Lead

### L-1. Chỉ định người phụ trách cho các phần chưa có chủ

Chia việc hiện tại chỉ có A, B, C, D. Các phần sau đang được D và C cùng cần, nhưng chưa có ai làm:


| Phần                       | D cần                                                                                | C cần                                                                                                                                   | Người phụ trách |
| --------------------------- | ------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- | ------------------- |
| housing                     | Khóa phòng và đọc thông tin phòng theo khoảng thời gian (`RoomCapacityLock`) | `EffectiveHousingFactsPort`, `GeneratedObligationGuard`; lịch đổi giá và đổi loại phòng (AC-S1-F04-009-01 đến 07 đang hoãn) | ==>                 |
| occupancy                   | Chuyển báo cáo từ dữ liệu giả`occupancy_demo` sang dữ liệu lưu trú thật   | —                                                                                                                                       | ==>                 |
| platform                    | Khóa theo sinh viên dùng chung (nếu chọn cách này ở B-3)                      | Khóa dùng chung cho finance                                                                                                            | ==>                 |
| 2.08 thông báo, báo cáo | Nhận kết quả xếp phòng, chuyển phòng, hủy chỗ                                | Theo đề xuất của C, 2.08 giao cho A                                                                                                  | ==> (xác nhận A?) |

### L-2. Một thứ tự khóa chung cho cả nhóm (DR-22)

**Bối cảnh.** Hiện có ba phiên bản thứ tự khóa:

- Constitution §V: `building` → `room_type` → `room` (và `role` → `user_account`).
- Hợp đồng r1 của B: thêm `intake` → `application` ở đầu và khóa theo sinh viên ở cuối.
- Đề xuất Q25 của C: thêm `finance_request` trước housing và các bậc finance sau housing.

Không bản nào chứa đủ các bậc của bản kia. Cả ba loại khóa theo sinh viên (B/D, finance student của C, dòng assignment của D) đều chưa được xếp thứ tự với nhau.

**Ví dụ deadlock nếu không chốt.** Clearance của D giữ khóa sinh viên rồi lấy khóa finance student (theo Q42 của C). Cùng lúc, Finance phát hành hóa đơn lấy khóa finance student trước rồi mới gọi D lấy khóa sinh viên. Hai giao dịch chờ nhau.

- **A (đề xuất).** Dùng một thứ tự: `role` → `user_account` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` (id tăng dần) → khóa lưu trú theo sinh viên (B và D dùng chung) → finance student → các bậc finance còn lại → publication fence. Trong mỗi bậc, khóa theo khóa tăng dần. Không lấy bậc trước sau khi đã giữ bậc sau. Lead cập nhật Constitution §V.
- **B.** Lead đưa ra thứ tự khác. Xin ghi rõ.

==> A

### L-3. Sửa `trace.py` để nhận mã Sprint 2 (DR-16)

**Bối cảnh.** `trace.py` (dòng 18–21) chỉ nhận US/AC/TC dạng `S1`. Nhóm đã chạy thử trên **bản sao** (không sửa repo): `main` cộng delta của S2-F05 cộng regex mở rộng sang `S[12]`. Kết quả `validate --strict` và `check-lock` đều PASS. Như vậy đây là chỗ duy nhất đang chặn registry.

Công thức sửa mà C đề xuất (E01) chỉ thêm `BR-S2-(PAY|NOT)`. Nếu áp dụng nguyên văn, nó sẽ từ chối `BR-S2-APP-01` (của B) và `BR-S2-ACC-01` đến `07` (của A).

- **A (đề xuất).** Lead làm một PR duy nhất: US/AC/TC nhận `S[12]`; BR nhận thêm `BR-S2-(ACC|APP|PAY|NOT)-\d{2,3}`; kèm self-test cho mã đúng, mã sai và hồi quy S1.
- **B.** Cách khác. Xin ghi rõ.

==> A

### L-4. Thêm quyền mới vào `identity.contract.Operation` trong một lần sửa (DR-12, OPEN-04)

**Bối cảnh.** Hiện có 3 quyền cho 2.05: `ROOM_ALLOCATE`, `CHECK_IN_RECORD`, `CHECK_OUT_RECORD`. D cần thêm 7 quyền (tên gợi ý):

- `ROOM_TRANSFER`
- `ASSIGNMENT_CANCELLATION_DECIDE`
- `ASSIGNMENT_CANCEL`
- `RESIDENCY_CORRECT`
- `NO_SHOW_LIST_READ`
- `CLEARANCE_READ`
- `ASSIGNMENT_READ`

B cần quyền cho intake và kháng nghị; C cần danh mục quyền finance. Ma trận quyền trên `main` đã có dòng chuyển phòng và kết quả clearance. Quyền xét hủy chỗ, hủy chỗ bởi nhân viên và sửa sự kiện lấy từ RES §1.2.

- **A (đề xuất).** Lead (cùng A) gộp quyền của B, C, D vào một thay đổi duy nhất, có PO xác nhận, và mở rộng `OperationPermissionsTest`. Đã có tiền lệ là đề xuất F13-OW-02 của B.
- **B.** Mỗi feature tự thêm quyền của mình.

==> A

### L-5. Thiết kế bảng theo từng feature thay cho ERD v2 (DR-08)

**Bối cảnh.** ERD v2 (WBS 2.02) chưa có. B và C đều đã tự đề xuất bảng trong `data-model.md` của feature mình để review khi lập plan.

- **A (đề xuất).** Chấp nhận cách này cho D: `data-model.md` của S2-F05 được kiến trúc sư review ở G6. ERD v2 tổng hợp sau.
- **B.** Chờ ERD v2 trước khi có bất kỳ bảng mới nào.

==> A

### L-6. Ghi kết quả gate Sprint 2 ở đâu? (DR-28)

**Bối cảnh.** Constitution §II bước 5 chỉ định `backend/docs/reviews/sprint1/04-design-gate.md`. Chưa có mục cho S2-F05 và chưa có file gate của Sprint 2.

- **A (đề xuất).** Tạo file mới `backend/docs/reviews/sprint2/04-design-gate.md` và sửa câu chữ trong Constitution.
- **B.** Ghi tiếp vào file của Sprint 1.

==> A

### L-7. Quy tắc chiều phụ thuộc giữa module (DR-20)

**Bối cảnh.** Luật ArchUnit `modulesAreFreeOfCycles` (AC-S1-F01-002-03) cấm vòng phụ thuộc. Các đề xuất hiện tại sẽ làm luật này fail ngay khi bắt đầu code:

- **B r1 §6:** hàm `hasOverlappingAssignment` nằm trong `accommodation.contract` và do `application` gọi, trong khi `accommodation` lại gọi `application.contract`. Tạo vòng accommodation ↔ application.
- **D C-09/C-10:** finance đọc `accommodation.contract`, còn accommodation đọc `finance.contract`. Tạo vòng accommodation ↔ finance.
- **2.08:** nếu A đặt 2.08 trong module `identity` hoặc `student`, việc đọc kết quả của D sẽ tạo vòng, vì accommodation đã gọi hai module đó.
- **A (đề xuất).** Quy tắc chung: khi bên cung cấp đã phụ thuộc vào bên dùng, thì bên dùng khai báo interface trong `contract` của mình và bên cung cấp cài đặt nó. Đây là cách `RoomReservationProbe` đang làm. 2.08 nằm trong module riêng.
- **B.** Cách khác. Xin ghi rõ.

==>A

### L-8. Cách đưa kết quả nghiệp vụ của 2.05 cho 2.06, 2.08 và occupancy (OPEN-08, DR-14)

- **A (đề xuất).** Dùng hàng đợi đọc chủ động (pull) theo con trỏ, cùng dạng với `FinancialOutcomeFeed v1` của C: mỗi sự kiện có mã riêng, có thể giao nhiều lần, bên nhận tự lọc trùng. Kết quả được ghi trong cùng giao dịch với lệnh. Không cần sửa platform.
- **B.** Xây cơ chế outbox/sự kiện chung trong platform (cần chỉ định người phụ trách platform).

==>A

---

## Phần 4. Kiến trúc sư

### AR-1. Review gate G2/G6 cho bảng của D

**Đề nghị.** Sau khi có câu trả lời BA-1, BA-2, L-2, L-5 và AR-2, D sẽ gửi `data-model.md`. Nội dung gồm:

- mốc thời gian dạng thời điểm;
- `stay_id`, `application_id`, `previous_assignment_id`;
- các bảng yêu cầu hủy chỗ, lý do bỏ qua ứng viên, sự kiện và lần sửa có revision, clearance, kết quả nghiệp vụ.

Kiến trúc sư xác nhận DR-01, DR-02, DR-03, DR-10, DR-11, DR-19, DR-24 hoặc yêu cầu sửa. AI tự review không đóng được finding.

==> trong ngày hôm nay

### AR-2. Hai lựa chọn kỹ thuật cho dữ liệu lưu trú

**(1) Mốc bắt đầu chính xác đến từng thời điểm (DR-03).** Ví dụ: phòng R2 có 1 chỗ; X trả phòng R2 lúc 10h; Y chuyển vào R2 lúc 14h cùng ngày. Nếu chỉ lưu ngày, Y bị coi là ở từ 0h, trùng với X, và lệnh chuyển bị từ chối sai.

- **A (đề xuất).** Thêm cột thời điểm bắt đầu hiệu lực bằng changeset mới.
- **B.** Không thêm cột. Lấy `checked_in_at` làm mốc bắt đầu cho dòng tạo ra bởi chuyển phòng.

==> (1) A

**(2) Chống trùng lịch của một sinh viên (DR-02).**

- **A (đề xuất).** Dùng khóa theo sinh viên dùng chung với B (bắt buộc, vì kiểm tra của B đối chiếu đơn với assignment). Thêm ràng buộc `EXCLUDE` (`btree_gist`) trên khoảng giữ chỗ làm lớp bảo vệ thứ hai. Tạo extension qua master changelog cần lead phối hợp.
- **B.** Chỉ dùng khóa theo sinh viên, không có ràng buộc CSDL.

==> (2) A

---

## Phần 5. B (2.04): sửa hợp đồng r1 và câu D trả lời cho CQ của B

### B-1. Đảo chiều `hasOverlappingAssignment` (r1 §6)

- **A (đề xuất).** B khai báo `AssignmentOverlapProbe` trong `application.contract`, D cài đặt trong `accommodation.infrastructure` (xem L-7).
- **B.** Cách khác không tạo vòng.

==>

### B-2. Kiểm tra hạn đóng xếp phòng bằng giờ lấy **sau khi** đã có khóa (DR-23)

**Ví dụ.** D lấy giờ lúc T − 1 giây, rồi chờ 3 giây vì một lần claim khác đang giữ khóa đơn. Claim vẫn thành công dù thực tế đã là T + 2 giây, tức là sau hạn đóng.

- **A (đề xuất).** `claim` đọc `Clock` sau khi khóa đơn, thay vì nhận tham số `now`. D kiểm tra lại hạn đóng sau khóa phòng cuối cùng.
- **B.** Giữ tham số `now`. D cam kết lấy giờ sau mọi khóa.

==>A

### B-3. Khóa theo sinh viên dùng chung (CQ-2)

**Ràng buộc.** B và D phải khóa **cùng một** khóa. Khóa đó không được nằm trong `accommodation` hoặc `application`, vì sẽ tạo vòng phụ thuộc.

- **A (đề xuất).** Một khóa theo khóa của platform (`pg_advisory_xact_lock` theo namespace và UUID sinh viên), đặt sau `room` trong thứ tự L-2. Cần người phụ trách platform (L-1).
- **B.** A cung cấp hàm khóa dòng `student` qua `student.contract`. Các lệnh sửa hồ sơ sẽ phải chờ cùng khóa này.
- **C.** Một bảng khóa riêng do lead chỉ định chủ.

==>A

### B-4. Câu D trả lời cho CQ-5 (trạng thái nào được tính là trùng)

**D đề xuất.** Tính Allocated và CheckedIn, theo khoảng giữ chỗ của BA-1. Nếu BA chọn A thì CheckedIn được tính đến hết ngày kết thúc dự kiến. Mọi assignment do 2.05 tạo đều có ngày kết thúc. Trường hợp "không có ngày kết thúc" chỉ còn ở dữ liệu cũ (DR-26).

==> (B xác nhận)

### B-5. Câu D trả lời cho CQ-4 (dạng của `preferences`)

**D đề xuất.** D coi nguyện vọng là thông tin tham khảo dạng văn bản tự do. Logic của D không cần cấu trúc. Nếu B muốn cấu trúc thì D không phản đối.

==> (B xác nhận)

### B-6. Hai chỉnh nhỏ trong tài liệu của B

- Nếu BA-5 chọn A, `claim` từ chối thêm khi tài khoản Inactive (cần A-1 trả về trạng thái tài khoản).
- `data-model.md` của B ghi "decide together with D's DR-01". Đúng phải là DR-02.

==>Đồng ý

---

## Phần 6. C (2.06): khớp hợp đồng với D

### C-1. Cơ chế để hóa đơn không lệch với dữ liệu lưu trú bị sửa cùng lúc (DR-21)

**Ví dụ.** Finance phát hành hóa đơn tháng 11 cho X, đọc được 30 đêm. Cùng lúc nhân viên sửa ngày trả phòng của X thành 20/11 và lưu xong trước khi hóa đơn được lưu.

- **A.** Theo đề xuất của C: mọi lệnh ghi lưu trú của D đều lấy billing guard mà lệnh phát hành của C lấy qua port. Hai việc chạy lần lượt, không chồng nhau.
- **B.** Dựa trên revision: C lưu revision dữ liệu lưu trú đã dùng cho từng hóa đơn. D đảm bảo mỗi revision đã lưu sinh đúng một kết quả nghiệp vụ. C tự biến bản sửa muộn thành điều chỉnh.

**D nghiêng về A** nếu L-2 được chốt, vì A đơn giản hơn để chứng minh đúng. Dù chọn cách nào, AC-007-02 sẽ được sửa thành: "mỗi lần sửa sinh một kết quả kèm revision; 2.06 tự quyết định ảnh hưởng tới hóa đơn". Lý do: D không biết tháng nào đã có hóa đơn.

==>

### C-2. Định danh `stayId` cho cả chuỗi chuyển phòng (DR-24)

- **A (đề xuất).** `stayId` là id của assignment đầu tiên, được giữ nguyên qua các lần chuyển phòng (và nhận phòng nối tiếp nếu BA-2 (2) chọn A). Mỗi `stayId` có một clearance.
- **B.** C đề xuất cách khác.

==>

### C-3. D chấp nhận chiều hợp đồng của C

D bỏ C-09 và C-10 theo hướng cũ. D sẽ cài đặt `finance.contract.ResidencyFactsPort` và gọi `FinancialReadinessQuery`. Phiên bản và người duyệt sẽ được ghi khi thỏa thuận, gồm C, D và lead.

==> (C xác nhận)

### C-4. Sự kiện khi readiness thay đổi sau khi clearance đã xong

Việc này phụ thuộc BA-4. Nếu BA-4 chọn A: C phát `FINANCIAL_READINESS_CHANGED`, D tạo một mục cần xem xét. Cả hai bên không tự mở lại clearance.

==> (C xác nhận)

### C-5. Regex BR trong E01

Xem L-3: công thức `BR-S2-(PAY|NOT)` thiếu `APP` và `ACC`.

==> (C xác nhận)

---

## Phần 7. A (2.03, có thể cả 2.08)

### A-1. Hợp đồng điều kiện hợp lệ của sinh viên (`StudentEligibility`)

B (DR-01 của B) và D đều cần: tài khoản Active, hồ sơ đã duyệt, tình trạng học tập. Hiện chưa có đề xuất nào trên các nhánh.

==> (A xác nhận sẽ cung cấp và ngày dự kiến)

### A-2. Phạm vi tòa nhà của Accommodation Staff kèm `scopeRevision`

D cần đọc danh sách tòa nhà theo từng request (2.03 §5.14). C cần `scopeRevision` cho `ClearanceContext`. Hiện chỉ có bảng giả `occupancy_demo.staff_building`.

==> (A xác nhận sẽ cung cấp và ngày dự kiến)

### A-3. Đổi hợp đồng `StudentHome.room` trước khi D cung cấp phòng hiện tại (OPEN-11, DR-06)

**Bối cảnh.**

- Enum đã thống nhất chỉ có `[UNASSIGNED]` (`specs/003-student-accounts/contracts/student-api.yaml`).
- `ReadHomeHandler` sẽ trả `"ASSIGNED"` ngay khi D đăng ký provider, tức là vi phạm hợp đồng.
- Frontend đang dùng kiểu cố định `'UNASSIGNED'`.

**D sẽ không bật provider** cho đến khi A sửa hợp đồng và có bàn giao với frontend lead.

- **A (đề xuất).** A thêm giá trị mới (ví dụ `ASSIGNED`, `UPCOMING`) qua một thay đổi được review, kèm bàn giao frontend.
- **B.** Giữ `UNASSIGNED` hết Sprint 2. D không bật provider.

==>

### A-4. 2.08 thuộc A, và A đọc kết quả của D thế nào?

Xin xác nhận:

- 2.08 thuộc A (C đã giả định như vậy);
- 2.08 nằm trong module riêng (L-7);
- 2.08 đọc kết quả của D theo cách ở L-8.

==>

### A-5. Sửa javadoc của `CurrentRoomProvider` (DR-05)

**Bối cảnh.** Javadoc đang dẫn ERD v1 §8 "covering today". Theo cách hiểu đó, sinh viên ở lố sẽ bị coi là không có phòng. D đề xuất định nghĩa theo RES §1.4: sinh viên ở lố vẫn đang có phòng.

==> (A xác nhận)

---

## Phần 8. D (chủ nhánh)

### D-1. Ba file spec đang bị xóa nhưng chưa commit

Trong thư mục làm việc của nhánh `docs/s2-f05-spec`, ba file sau đang bị xóa nhưng chưa commit:

- `specs/012-allocation-residency/spec.md`
- `specs/012-allocation-residency/design-review.md`
- `specs/012-allocation-residency/checklists/requirements.md`

Nếu commit việc xóa này, cả 47 AC trong `registry-delta.json` sẽ fail với lỗi "file missing".

- **A (đề xuất).** Khôi phục ba file. Sau đó rebase nhánh lên `main` (đang đi sau 8 commit) rồi viết bản 3.
- **B.** Xóa là có chủ ý. Xin ghi lý do.

==>A

---

## Đã tự giải quyết từ tài liệu (chỉ cần phản đối nếu thấy sai)


| Mục                                                                            | Nguồn trả lời                                                            | Kết quả                                                                          |
| ------------------------------------------------------------------------------- | --------------------------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| OPEN-06: báo cho nhân viên khi sinh viên thôi STUDYING sau khi xếp phòng | NOT §2.1: "Use each staff workflow's scoped work list for pending reviews" | Dùng danh sách việc theo phạm vi tòa nhà; không cần BA quyết định thêm |
| DR-17 và mục duyệt Q9: khóa tài liệu nguồn Sprint 2                      | PR #43 trên`main`                                                          | Đã khóa 10 tài liệu;`check-lock` PASS                                         |
| OPEN-01: hợp đồng hàng chờ của 2.04                                       | Hợp đồng r1 của B trên`main`                                           | Đã có đề xuất; còn chờ thỏa thuận (B-1 đến B-6)                        |
| DR-12, một phần: quyền chuyển phòng, kết quả clearance                   | Ma trận quyền trên`main`                                                 | Nguồn đã có; còn thiếu định danh trong code (L-4)                          |

==>Đồng ý
