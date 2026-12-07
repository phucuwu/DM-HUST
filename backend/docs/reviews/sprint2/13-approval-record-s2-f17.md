# Approval record: S2-F17 design gate and platform questions, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f17-architect.md`, A's question sheet for the architect, the lead, the repository owner and C, at the repository root, which is not committed. The user relayed the answers on 2026-12-06 with the message "đã chốt". The copy is in the section "Answered sheet".

**Reading the answers.** The answers carry no name or date. Each stands in the part of the sheet addressed to one role, and AR-4 names its two answerers. They are recorded as that role's answers, relayed by the user: AR-2 to AR-8 the architect's (AR-4 also the lead's), L-7 and L-8 the lead's, O-1 the repository owner's, C-1 C's. "Có" answers a question that offered **PASS**, **PASS có điều kiện** or **BLOCKED**, and is read as PASS without conditions. Nothing here is an AI agent's approval.

**Documents reviewed:** branch `docs/s2-f17-spec` at commit `9e1dfef`, folder `specs/017-s2-notifications-reports/`.

**Numbering:** `13-` follows `12-approval-record-s2-f17.md` (records 11 and 12 were first written as 09 and 10).

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| AR-2 | "Có" | **G2 PASS** for wave 1: slices W1-A (notices), W1-B (debt report and CSV), W1-C (audit history) |
| AR-3 | "Có" | **G6 PASS** for group N1: `notification_feed_position` and `notice`, as in the data model §1.1, §1.2 and §6 |
| AR-4 | Architect: "Có"; lead: "Đồng ý, sử bảng dùng chung" | **G6 PASS** for group P1: four nullable columns on `audit_event`, their CHECK and index. The lead agrees to change the shared table |
| AR-5 | "Chấp nhận" | The transactions and locks of plan §5 and data model §5 are accepted |
| AR-6 | "Chấp nhận" | The `platform.scheduling` design is accepted: fixed delay, `pg_try_advisory_xact_lock` per job |
| AR-7 | "Chấp nhận" | The design direction of wave 2 passes G2. Group N2 still needs its G6 before its first changeset |
| AR-8 | "Không cần" | No separate diagram audit or design review. No P0/P1 finding is open for S2-F17 |
| L-7 | "Đồng ý" | The mail port moves to `platform.mail`, used by identity and 2.08. A moves it in S2-F12 slice S4, before 2.08 wave 2 |
| L-8 | "Đồng ý" | Each platform addition (scheduling, audit, mail) comes as its own PR, reviewed by the lead before `notification` uses it |
| O-1 | "Đồng ý" | Constitution 2.4.0: the `notification` rows are the last lock tier, and a 2.08 transaction takes no lock of another module. A drafts the amendment |
| C-1 | "Có, đáp ứng được" | C states that `PostedBalanceQuery` v1 answers about 15,000 invoices at a reference within about 3 s. Gap G-4 is closed |

## Answered sheet

# Câu hỏi cho kiến trúc sư và lead: gate G2/G6 của S2-F17 (WBS 2.08)

Ngày lập: 2026-12-06. Người lập: A (phụ trách 2.08).

**Bối cảnh.** Ở biên bản `10-approval-record-s2-f17.md` (AR-1), kiến trúc sư đã đồng ý cách làm: A gửi plan để duyệt **G2** trước, rồi xin **G6** cho từng nhóm bảng trước changeset đầu tiên. Plan đã xong. Phiếu này xin các kết luận đó, và hỏi lead ba điểm phát sinh khi lập plan.

**Tài liệu cần đọc** (nhánh `docs/s2-f17-spec`, commit `9e1dfef`, thư mục `specs/017-s2-notifications-reports/`):


| File                              | Nội dung                                                                                                                                          |
| --------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| `spec.md` bản 3                  | 41 AC: 39`ready`, 2 bị chặn chờ quy tắc phạm vi của 2.04 (OPEN-11)                                                                           |
| `plan.md`                         | Constitution Check, cấu trúc module, transaction và khóa (mục 5), 7 đợt nhỏ (mục 7), test (mục 8), freeze/review (mục 9), gap (mục 10) |
| `research.md`                     | R-01 đến R-15                                                                                                                                    |
| `data-model.md`                   | 4 bảng mới, 4 cột thêm vào`audit_event`, khóa (mục 5), 3 nhóm changeset (mục 6)                                                           |
| `contracts/http-api.md`           | Các endpoint đề xuất                                                                                                                           |
| `contracts/producer-contracts.md` | Interface B, C, D cung cấp cho 2.08 (N-01 đến N-08)                                                                                             |
| `quickstart.md`                   | 23 kịch bản kiểm tra, gắn với AC                                                                                                              |

**Cách trả lời.**

- Với kiến trúc sư: ghi ngay sau `==>` **PASS**, **PASS có điều kiện** (ghi rõ điều kiện) hoặc **BLOCKED** (ghi rõ lý do).
- Với lead và repository owner: **Đồng ý**, **Đồng ý có điều kiện** hoặc phương án khác.
- Kèm **tên, vai trò và ngày**. A chép nguyên văn vào biên bản tiếp theo (`11-…`). Kết quả gate được ghi vào `backend/docs/reviews/sprint2/04-design-gate.md`.

---

## Tóm tắt


| #    | Câu hỏi                                                                   | Người trả lời      | Đang chặn                 | Mức          |
| ---- | --------------------------------------------------------------------------- | ---------------------- | --------------------------- | ------------- |
| AR-2 | G2 cho đợt 1 (W1-A thông báo, W1-B báo cáo công nợ, W1-C xem audit) | Kiến trúc sư        | Mọi code của 2.08         | **Cao, gấp** |
| AR-3 | G6 nhóm N1:`notification_feed_position`, `notice`                          | Kiến trúc sư        | W1-A                        | **Cao**       |
| AR-4 | G6 nhóm P1: 4 cột mới của`audit_event`                                  | Kiến trúc sư + lead | W1-C                        | **Cao**       |
| AR-5 | Transaction và khóa của 2.08                                             | Kiến trúc sư        | G2                          | Vừa          |
| AR-6 | Bộ lập lịch trong`platform`                                              | Kiến trúc sư        | W1-A                        | Vừa          |
| AR-7 | G2 cho hướng thiết kế của đợt 2                                      | Kiến trúc sư        | Đợt 2                     | Vừa          |
| AR-8 | Kiểm tra sơ đồ và finding P0/P1                                        | Kiến trúc sư        | G2                          | Vừa          |
| L-7  | Chuyển phần gửi mail sang`platform.mail` (G-1)                           | Lead                   | Đợt 2                     | Vừa          |
| L-8  | Review ba phần thêm vào`platform`                                        | Lead                   | W1-A, W1-C                  | **Cao**       |
| O-1  | Bổ sung bảng của 2.08 vào thứ tự khóa của constitution (G-2)        | Repository owner       | G2                          | Vừa          |
| C-1  | Tốc độ của`PostedBalanceQuery` (G-4)                                    | C                      | Mục tiêu hiệu năng W1-B | Thấp         |

---

## Phần 1. Kiến trúc sư

### AR-2. G2 cho đợt 1

**Thiết kế** (`plan.md`, `research.md` R-01 đến R-07, R-13 đến R-15):

- **Module mới `modules.notification`** (đã chốt ở L-7 của D: 2.08 là module riêng). Module chỉ đọc kết quả mà 2.04 đến 2.07 ghi; không bao giờ ghi vào bảng của module khác.
- **Phụ thuộc:**
  - `application` và `accommodation` cài đặt các interface do 2.08 khai báo trong `notification.contract`;
  - `notification` dùng `finance.contract`, `identity.contract` (có sẵn: `AccountDirectory`, `AccountStatusQuery`) và `platform`.
  - Không tạo vòng. Sẽ thêm một rule ArchUnit cho module mới.
- **W1-A, thông báo:**
  - mỗi bên phát kết quả qua một feed để 2.08 kéo về, có vị trí liên tục không lỗ (L-8; R-06 của D);
  - cứ 30 giây, mỗi lô tối đa 200 sự kiện được xử lý trong một transaction: chèn thông báo (`ON CONFLICT DO NOTHING`), rồi tăng vị trí đã đọc;
  - khóa duy nhất `(source, source_event_id, recipient)` đảm bảo mỗi sự kiện chỉ một thông báo;
  - thông báo chỉ lưu mã loại và mã tham chiếu, không lưu văn bản;
  - mở thông báo chỉ trả về đích của link; hồ sơ được đọc qua endpoint của chính bên sở hữu, nơi đã kiểm quyền.
- **W1-B, báo cáo công nợ:**
  - không lưu báo cáo; mỗi lần xem tính lại từ `PostedBalanceQuery` của C tại mốc thời điểm;
  - kết quả có một "dấu vân tay" SHA-256; khi export CSV, server tính lại, nếu khác thì trả `409 REPORT_CHANGED`;
  - ô CSV bắt đầu bằng `=`, `+`, `-`, `@` được thêm `'` phía trước để chống chèn công thức.
- **W1-C, xem audit:** đọc qua `platform.audit` với một hàm tìm kiếm mới. Finance xem toàn bộ nhóm `FINANCE`; Accommodation xem nhóm `APPLICATION` và `RESIDENCY`, lọc qua hàm kiểm tra phạm vi của B và D.
- **Test:** chạy đua thật trên PostgreSQL cho trùng sự kiện, hai poller cùng lúc, dừng rồi chạy lại; test phân quyền theo từng vai; ArchUnit.

**Câu hỏi.** Thiết kế đợt 1 có qua G2 không?

==>Có 

### AR-3. G6 nhóm N1: `notification_feed_position` và `notice`

`data-model.md` mục 1.1, 1.2 và 6:

- `notification_feed_position`: một dòng cho mỗi nguồn (`APPLICATION`, `RESIDENCY`, `FINANCE`), lưu vị trí đã đọc;
- `notice`: người nhận, nguồn, mã sự kiện, loại, đích link, mã sự kiện được sửa (nếu có), đội phụ trách, thời điểm kết quả, thời điểm tạo, thời điểm đọc;
- `UNIQUE (source, source_event_id, recipient_account_id)`; index hộp thư `(recipient_account_id, created_at DESC, id)`; partial index cho thông báo chưa đọc; index `(created_at)` cho việc dọn dẹp;
- **không có khóa ngoại** sang `user_account`, vì đó là bảng của identity và chỉ được truy cập qua `identity.contract`;
- changeset nằm trong thư mục mới `db/changelog/notification/`, `includeAll` đặt **cuối** master changelog, sau mọi thư mục của các bên cung cấp.

**Câu hỏi.** Nhóm N1 có qua G6 không?

==>Có

### AR-4. G6 nhóm P1: 4 cột mới của `audit_event` (cùng lead)

`data-model.md` mục 2, `research.md` R-07. Màn xem audit cần lọc theo nhóm nghiệp vụ và hiển thị vai trò người làm, thời điểm hiệu lực, và liên kết bản sửa với bản gốc. Bảng hiện không có các trường này (gap G-3).

- Thêm 4 cột cho phép null: `domain` (`APPLICATION`, `RESIDENCY`, `FINANCE`, có CHECK), `actor_role`, `effective_at`, `corrects_event_id`;
- index `(domain, occurred_at DESC)`;
- mỗi thay đổi là một changeset riêng trong `db/changelog/platform/`; các dòng cũ giữ null, không ghi lại dòng nào;
- các bên tự điền khi ghi audit, qua `AuditEntry` (biên bản 09, X-5).

**Phương án đã loại:** để các trường trong JSON `new_values` (không index, không ràng buộc được); 2.08 tự lưu một bản sao audit (hai nơi lưu, dễ lệch thời hạn lưu trữ).

**Câu hỏi.** Nhóm P1 có qua G6 không? Lead có đồng ý sửa bảng dùng chung này không?

==> Kiến trúc sư: Có

==> Lead: Đồng ý, sử bảng dùng chung

### AR-5. Transaction và khóa của 2.08

`plan.md` mục 5, `data-model.md` mục 5, `research.md` R-13:

- **Transaction của 2.08 chỉ khóa dòng của 2.08**, không bao giờ lấy khóa của module khác. Việc đọc feed của bên cung cấp là đọc snapshot, không khóa;
- **mỗi lô feed:** khóa dòng vị trí của nguồn, chèn thông báo, tăng vị trí; hai poller cùng lúc sẽ nối đuôi nhau trên dòng vị trí đó;
- **gửi email (đợt 2):** nhận việc bằng `FOR UPDATE SKIP LOCKED` rồi commit, gửi ngoài transaction, ghi kết quả trong một transaction ngắn khác. Nếu sập giữa lúc gửi và lúc ghi, có thể gửi trùng một email, nhưng thông báo vẫn chỉ có một;
- bên cung cấp không bao giờ phải chờ 2.08.

**Câu hỏi.** Cách dùng transaction và khóa này có được chấp nhận không?

==> Chấp nhận

### AR-6. Bộ lập lịch trong `platform`

`research.md` R-08. Biên bản 09 L-3 đã chốt: một bộ lập lịch trong `platform`, A làm.

- chạy theo khoảng nghỉ cố định; mỗi lần chạy lấy `pg_try_advisory_xact_lock` theo khóa của việc, nên khi có nhiều instance thì mỗi việc chỉ một instance chạy;
- các việc: đọc feed mỗi 30 giây (P-01), gửi email mỗi phút, nhắc nợ mỗi giờ từ 08:00 đến 23:00 giờ Việt Nam (P-03), dọn thông báo mỗi ngày;
- không thêm thư viện mới.

**Câu hỏi.** Thiết kế này có được chấp nhận không? Bên khác (ví dụ job của D) sẽ dùng chung bộ này.

==> Chấp nhận

### AR-7. G2 cho hướng thiết kế của đợt 2

Đợt 2 gồm W2-A (email và tùy chọn), W2-B (gửi lại và hàng đợi lỗi), W2-C (nhắc nợ), W2-D (dọn dẹp). Bảng của đợt 2 (nhóm N2: `notice_delivery`, `business_email_preference`) sẽ xin G6 riêng trước changeset đầu tiên của nhóm.

**Câu hỏi.** Hướng thiết kế của đợt 2 có được chấp nhận ở mức G2 không?

==> Chấp nhận

### AR-8. Kiểm tra sơ đồ và finding P0/P1

2.08 không sửa sơ đồ nào trong `backend/docs/ba/Diagram/`. Bảng mới không có trong ERD v1, vì là phần Sprint 2.

**Câu hỏi.** Có cần kiểm tra sơ đồ riêng hay một buổi review thiết kế riêng không? Có finding P0 hoặc P1 nào cho 2.08 không?

==>  Không cần

---

## Phần 2. Lead

### L-7. Chuyển phần gửi mail sang `platform.mail` (gap G-1)

Phần đợt S4 của S2-F12 (đang làm trên nhánh `feat/s2-f12-credentials`) đặt phần gửi mail trong `identity.infrastructure.mail`. Theo §IV, module `notification` không được dùng `infrastructure` của module khác.

- **A (đề xuất).** Đặt port gửi mail trong `platform.mail`; identity (email mật khẩu) và 2.08 (email nghiệp vụ) cùng dùng. A làm cả hai phía, vì cả hai feature đều là của A. Việc chuyển này làm ngay trong đợt S4 của S2-F12, trước đợt 2 của 2.08.

**Câu hỏi.** Lead đồng ý không?

==> Đồng ý

### L-8. Review ba phần thêm vào `platform`

`plan.md` mục 4 và 5:

- `platform.scheduling`: bộ lập lịch có khóa advisory (AR-6);
- `platform.audit`: 4 cột mới, các trường tương ứng trong `AuditEntry` và `AuditEventEntity`, và hàm tìm kiếm mới trong `AuditQuery`. Hàm `forTarget` cũ giữ nguyên;
- `platform.mail`: port gửi mail (L-7, đợt 2).

`platform` vẫn không import module nghiệp vụ nào.

- **A (đề xuất).** A gửi PR riêng cho từng phần, lead review trước khi module `notification` dùng tới.

**Câu hỏi.** Lead đồng ý cách review này không?

==>Đồng ý

---

## Phần 3. Repository owner

### O-1. Thêm bảng của 2.08 vào thứ tự khóa của constitution (gap G-2)

Constitution §V (bản 2.3.0) liệt kê mọi tầng khóa, nhưng chưa có các dòng của 2.08: vị trí feed, thông báo, lượt gửi, tùy chọn email.

- **A (đề xuất).** Sửa constitution lên 2.4.0, thêm một câu: "Các dòng của 2.08 (notification) là tầng cuối cùng; một transaction của 2.08 không lấy khóa của module nào khác." Bản sửa do A soạn trên nhánh docs, repository owner duyệt.

**Câu hỏi.** Repository owner đồng ý không?

==>Đồng ý

---

## Phần 4. C

### C-1. Tốc độ của `PostedBalanceQuery` (gap G-4)

Plan đặt mục tiêu: báo cáo công nợ khoảng 15.000 dòng (3.000 sinh viên × 5 tháng) trả về dưới 5 giây. Thời gian chủ yếu nằm ở truy vấn số dư tại mốc thời điểm của C.

- **Câu hỏi.** `PostedBalanceQuery` v1 có đáp ứng được khoảng 15.000 hóa đơn tại một mốc thời điểm trong khoảng 3 giây không? Nếu không, C đề xuất giới hạn hoặc cách phân trang nào?

==> Có, đáp ứng được
