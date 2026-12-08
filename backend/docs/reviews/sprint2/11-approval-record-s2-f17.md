# Approval record: S2-F17 question sheet, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f17.md`, A's question sheet for S2-F17 (WBS 2.08) at the repository root, which is not committed. The user relayed the answers on 2026-12-06 with the message "đã chốt". The copy is in the section "Answered sheet".

**Reading the answers.** The sheet asked for a name, role and date on each answer; most answers carry none. An answer prefixed "Lead:", "PO:", "Kiến trúc sư:", "B:", "C:" or "D:" is recorded as that role's. An answer "A" is read, as in the earlier Sprint 2 records, as choosing the option marked "A (đề xuất)" in that question; it names no answerer. Nothing here is an AI agent's approval.

**Documents asked about:** branch `docs/s2-f17-spec` at commit `93a9d2d`, folder `specs/017-s2-notifications-reports/`.

**Numbering:** `11-`. First written as `09-`, it was renumbered because branch `feat/s2-f12-credentials` had created `09-approval-record-s2-f12.md` two minutes earlier (01 to 03 and 05 are 2.05, 04 is the gate register, 06 to 09 are 2.03, 11 to 13 are 2.08). The content is unchanged.

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| X-1 | "A" | B publishes review and appeal outcomes as a cursor feed with kinds `APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_DECIDED` and the minimum fields; 2.08 declares the interface, B implements it (N-01) | B's delivery date |
| X-2 | "A" | D publishes one event for an approved cancellation request. C-15 answers yes when at least one affected room is in the staff member's current building scope (N-02, N-05) | The date of D's drafts of C-11 and C-15 |
| X-3 | "C chấp thuận, vào ngày mai" | C accepts: `FinancialOutcomeFeed` v1 and `PostedBalanceQuery` v1, extended with the balance at a reference (b) and the invoices due on a date (d); 2.08 computes no balance (N-03, N-04). Delivery "tomorrow" | — |
| X-4 | "A" | B's scope check has the same shape as C-15: audit entry id and staff account in, yes or no out (N-05) | 2.04's scope rule (by building of the application, by intake, or all) |
| X-5 | B, C, D: "Đồng ý, ngày mai" | Each owner records its audit entries in `platform.audit` with the listed fields, and sends its list of event types "tomorrow" (N-08, P-08 basis) | — |
| L-1 | Lead: "Đồng ý"; PO: "Xác nhận và chấp thuận" | The five operations `FINANCE_DEBT_REPORT_READ`, `FINANCE_DEBT_REPORT_EXPORT`, `FINANCE_NOTICE_FAILURE_MANAGE`, `ACCOMMODATION_AUDIT_READ`, `ACCOMMODATION_NOTICE_FAILURE_MANAGE` are agreed by the lead and the grant is confirmed by the PO. Student notices and preference are checked by the Student role plus ownership, with no catalog operation | Whether they join the existing catalog change or a later one |
| L-2 | "A" | Business emails share the 2.03 email channel and sender | Provider name, sender address, secret holder, daily limit |
| L-3 | Lead and architect: "Đồng ý, ủy quyền cho A làm" | One scheduler in `platform`, each job run by one instance under a PostgreSQL advisory lock; A builds it, the lead reviews | — |
| L-4 | "A" | 2.08 is delivered in two waves: (1) in-app notices, debt report and CSV, audit review; (2) email, reminders, retries and failure queues. Each wave is re-estimated | The new estimate. Moving any wave out of Sprint 2 would still need the BA or PO |
| L-5 | "các phần liên quan front end sẽ do 1 dev frontend phụ trách khi hoàn thành phần backend của cả sprint 2" | One frontend developer builds the 2.08 screens after the whole Sprint 2 backend is complete | — |
| L-6 | "A" | After PR #45 merges, A registers BR-S2-NOT-01 and 02 as `draft`, and the BR owner confirms them | The BR owner's confirmation |
| AR-1 | not answered | — | The architect's answer on G2 and G6 |
| PO-1 | not answered | No AC becomes `ready` | The PO's acceptance of the 41 ACs |
| PO-2 | not answered (P-01 to P-08 empty) | The proposals stay proposals | The PO's answer per proposal |

## Answered sheet

# Câu hỏi cho S2-F17 (thông báo, báo cáo công nợ và audit, WBS 2.08)

Ngày lập: 2026-12-06. Người lập: A (phụ trách 2.08).

Tài liệu nằm trên nhánh `docs/s2-f17-spec`, thư mục `specs/017-s2-notifications-reports/`:

- `spec.md` bản 1: 10 user story, 41 AC, **tất cả đang `draft`**;
- nguồn chính: BSP 2.08 v0.2 (BA đã duyệt ngày 29/11, NOT-Q01 đến NOT-Q04).

**Phiếu này gom gì.** Các mục OPEN-01 đến OPEN-09 và các đề xuất P-01 đến P-08 của spec. OPEN-10 (lưu trữ dài hạn và hủy hồ sơ) nằm ngoài Sprint 2 theo BSP §2.5, nên chỉ ghi ở cuối để biết.

**Cách trả lời.**

- Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**, ví dụ `==> A — Nguyễn Văn A (Lead), 2026-12-07`.
- Phương án ghi **(đề xuất)** chỉ là gợi ý của A, chưa phải quyết định.
- A chép nguyên văn câu trả lời vào biên bản tiếp theo trong `backend/docs/reviews/sprint2/`. A không tự điền thay và không tự tạo mã duyệt.

---

## Việc gấp nhất

2.08 chỉ đọc kết quả mà 2.04 đến 2.07 ghi lại. Nếu B, C, D chưa công bố dữ liệu thì không có gì để thông báo, báo cáo hay xem audit. Ba câu dưới đây chặn nhiều nhất:


| Câu                                                   | Ai        | Chặn                         |
| ------------------------------------------------------ | --------- | ----------------------------- |
| X-1 đến X-5: dạng dữ liệu mỗi bên giao cho 2.08 | B, C, D   | US-001, 004, 006, 008         |
| L-1: thêm quyền vào danh mục                       | Lead + PO | Mọi API của 2.08            |
| PO-1: chấp nhận spec                                 | PO        | Không AC nào được`ready` |

## Tóm tắt


| #    | Câu hỏi                                                                 | Người trả lời      | Mục spec           | Mức    |
| ---- | ------------------------------------------------------------------------- | ---------------------- | ------------------- | ------- |
| X-1  | Kết quả duyệt đơn và phúc khảo (C-06 của B)                      | B                      | OPEN-03, N-01       | **Cao** |
| X-2  | Feed kết quả lưu trú (C-11) và hàm kiểm tra phạm vi (C-15) của D | D                      | OPEN-03, N-02, N-05 | **Cao** |
| X-3  | Feed kết quả tài chính và số dư đã ghi sổ của C                | C                      | OPEN-03, N-03, N-04 | **Cao** |
| X-4  | Hàm kiểm tra phạm vi cho audit của 2.04                               | B                      | OPEN-03, N-05       | Vừa    |
| X-5  | Các bản ghi audit mà mỗi bên tự ghi                                 | B, C, D                | OPEN-03, N-08       | Vừa    |
| L-1  | Quyền mới trong danh mục                                               | Lead + PO              | OPEN-01             | **Cao** |
| L-2  | Email nghiệp vụ dùng chung SMTP của 2.03                              | Lead, vận hành       | OPEN-02             | Vừa    |
| L-3  | Bộ lập lịch (nhắc nợ, gửi lại, dọn dẹp)                          | Lead + kiến trúc sư | OPEN-04             | Vừa    |
| L-4  | Ước lượng 2 điểm và thời điểm làm                              | Lead                   | OPEN-05             | **Cao** |
| L-5  | Ai làm giao diện                                                        | Lead + frontend lead   | OPEN-08             | Vừa    |
| L-6  | Đăng ký BR-S2-NOT-01, 02                                               | BR owner               | OPEN-07             | Thấp   |
| AR-1 | Cổng G2 và G6 cho các bảng của 2.08                                  | Kiến trúc sư        | OPEN-06             | Vừa    |
| PO-1 | Chấp nhận 41 AC                                                         | PO                     | OPEN-09             | **Cao** |
| PO-2 | Đề xuất P-01 đến P-08                                                | PO                     | Assumptions         | Vừa    |

---

## Phần 1. B, C, D: dữ liệu giao cho 2.08

**Đã chốt từ trước, không hỏi lại** (biên bản của D trên nhánh `docs/s2-f05-spec`):

- L-7: 2.08 là module riêng. Bên dùng (2.08) khai báo interface trong package `contract` của mình, bên cung cấp cài đặt.
- L-8: kết quả được phát qua một feed để bên dùng **kéo về**, có thứ tự theo cursor, mỗi sự kiện có mã riêng, ghi trong cùng transaction với lệnh nghiệp vụ; bên dùng tự lọc trùng.
- L-9: 2.08 làm màn xem audit lưu trú dùng chung; B và D mỗi bên cung cấp một hàm "bản ghi audit này có thuộc phạm vi của nhân viên không".
- A-4: D soạn bản nháp C-11 và C-15; A đặt vào package `contract` của 2.08 và review.

**Mỗi sự kiện 2.08 cần tối thiểu:** mã sự kiện, loại kết quả, tài khoản sinh viên chủ hồ sơ, mã tham chiếu của hồ sơ, thời điểm ghi nhận, và với bản sửa thì mã sự kiện gốc. 2.08 **không cần** lý do, số tiền hay chi tiết khác, vì nội dung thông báo chỉ gồm hành động, mã tham chiếu và bước tiếp theo (BSP §2.1).

### X-1. Kết quả duyệt đơn và phúc khảo (C-06): B

Spec của B đã có C-06 ("pull read contract", F13-D-03) và AC-S2-F13-009-04, đang `blocked` chờ OPEN-09 của B.

- **A (đề xuất).** B làm theo L-8: một feed có cursor, gồm các loại `APPLICATION_APPROVED`, `APPLICATION_REJECTED`, `APPEAL_DECIDED`, với các trường tối thiểu ở trên. 2.08 khai báo interface, B cài đặt.
- Câu hỏi: B đồng ý dạng này không, và ngày nào có bản cài đặt?

==>A

### X-2. Feed kết quả lưu trú (C-11) và hàm kiểm tra phạm vi (C-15): D

A-4 đã chốt D soạn nháp. 2.08 cần các loại: phân phòng, chuyển phòng, hủy chỗ, và quyết định yêu cầu hủy. Một yêu cầu hủy được duyệt chỉ tạo **một** thông báo, gộp cả quyết định và chỗ bị hủy (BSP §2.1). Vậy D có phát một sự kiện cho cả hai không, hay hai sự kiện có liên kết để 2.08 gộp?

- **A (đề xuất).** D phát một sự kiện duy nhất cho yêu cầu hủy được duyệt. C-15 trả lời "có" khi ít nhất một phòng liên quan nằm trong phạm vi tòa nhà hiện tại của nhân viên (đề xuất P-11 của D).
- Câu hỏi: ngày nào D gửi bản nháp C-11 và C-15? D có đồng ý cách gộp ở trên không?

==>A

### X-3. Feed kết quả tài chính và số dư đã ghi sổ: C

Q23 của C đã đề xuất `FinancialOutcomeFeed` v1 (C ghi `finance_outcome` bền vững, A kéo về, lọc trùng theo eventId + recipientId) và `PostedBalanceQuery` v1. Q24 trả về `AVAILABLE_COMPLETE`, `AVAILABLE_INCOMPLETE` hoặc `UNAVAILABLE`, kèm khoảng bao phủ.

2.08 cần thêm từ C:

- (a) feed có các loại: phát hành hóa đơn, điều chỉnh làm đổi số tiền phải trả, xác nhận hoặc từ chối yêu cầu thanh toán, sửa một khoản đã ghi sổ;
- (b) truy vấn số dư theo **mốc thời điểm** cho báo cáo: theo từng hóa đơn, gồm tiền gốc, điều chỉnh ròng, đã thu ròng, còn nợ, credit riêng, tháng tính tiền, ngày đến hạn, và độ đầy đủ theo Q24;
- (c) quy tắc "ngày đầu quá hạn" theo ranh giới ngày đến hạn của 2.06 (giờ Việt Nam);
- (d) danh sách hóa đơn còn nợ dương đến hạn trong một ngày cho trước, để chạy nhắc nợ.
- **A (đề xuất).** Dùng đúng hai port C đã đề xuất, bổ sung (b) và (d) vào `PostedBalanceQuery` v1. 2.08 không tự tính số dư.
- Câu hỏi: C đồng ý không? Ngày nào có bản cài đặt?

==>C chấp thuận, vào ngày mai

### X-4. Hàm kiểm tra phạm vi cho audit của 2.04: B

L-9 đã chốt B cũng cung cấp hàm này. Hàm trả lời "bản ghi audit này của 2.04 có thuộc phạm vi của nhân viên Accommodation không", và không tiết lộ gì khác. Hàng đợi gửi lỗi của 2.04 cũng dùng hàm này (đề xuất P-06).

- **A (đề xuất).** Cùng dạng với C-15 của D: đầu vào là mã bản ghi audit và tài khoản nhân viên, đầu ra là có hoặc không.
- Câu hỏi: B đồng ý không? Quy tắc phạm vi của 2.04 là gì (theo tòa của đơn, theo đợt đăng ký, hay toàn bộ)?

==>A

### X-5. Các bản ghi audit mà mỗi bên tự ghi: B, C, D

BSP §2.4 liệt kê những thay đổi phải có audit: mở đợt đăng ký, sửa và rút đơn, duyệt, phúc khảo, sửa dữ liệu xếp hạng, vòng đời chỗ ở và quyết định hủy, phát hành và điều chỉnh hóa đơn, đổi hướng dẫn chuyển khoản, quyết định và đảo thanh toán, export báo cáo. Bên sở hữu nghiệp vụ tự ghi audit; 2.08 chỉ đọc và hiển thị.

- **A (đề xuất).** Mỗi bên ghi vào `platform.audit` hiện có, kèm: loại sự kiện, hồ sơ nguồn, người làm và vai trò, thời điểm ghi, thời điểm hiệu lực nếu có, giá trị đổi, lý do nếu quy trình yêu cầu, và liên kết bản sửa với bản gốc. Mỗi bên gửi danh sách loại sự kiện của mình để 2.08 biết khi nào thiếu một bản ghi (đề xuất P-08).
- Câu hỏi: mỗi bên đồng ý không? Gửi danh sách loại sự kiện khi nào?

==> B: Đồng ý, ngày mai

==> C:Đồng ý, ngày mai

==> D:Đồng ý, ngày mai

---

## Phần 2. Lead

### L-1. Quyền mới trong danh mục (OPEN-01)

Bảng phân quyền đã cấp (dòng 37 đến 44 của `access-control-matrix.md`), nhưng danh mục trên nhánh `chore/s2-lead-deliveries` mới có `FINANCE_AUDIT_READ`. Còn thiếu:


| Quyền đề xuất                     | Vai trò                                       |
| ------------------------------------- | ---------------------------------------------- |
| `FINANCE_DEBT_REPORT_READ`            | Finance Staff                                  |
| `FINANCE_DEBT_REPORT_EXPORT`          | Finance Staff                                  |
| `FINANCE_NOTICE_FAILURE_MANAGE`       | Finance Staff                                  |
| `ACCOMMODATION_AUDIT_READ`            | Accommodation Staff (cộng kiểm tra phạm vi) |
| `ACCOMMODATION_NOTICE_FAILURE_MANAGE` | Accommodation Staff (cộng kiểm tra phạm vi) |

Thông báo và tùy chọn email của sinh viên: **A (đề xuất)** kiểm theo vai Student cộng điều kiện "chủ hồ sơ", giống hồ sơ sinh viên ở Sprint 1. Như vậy không cần thêm quyền vào danh mục.

- Câu hỏi: Lead đồng ý danh sách và tên trên không? Gộp vào thay đổi danh mục hiện có, hay làm một thay đổi riêng sau? PO xác nhận việc cấp quyền.

==> Lead: Đồng ý

==> PO: Xác nhận và chấp thuận 

### L-2. Email nghiệp vụ dùng chung SMTP của 2.03 (OPEN-02)

Vòng trước đã chốt dùng lại SMTP của nhà cung cấp đang dùng cho Supabase của nhóm. Còn thiếu: tên nhà cung cấp, địa chỉ gửi, người giữ secret, và giới hạn số email mỗi ngày.

- **A (đề xuất).** Email thông báo và nhắc nợ dùng chung kênh với email mật khẩu của 2.03, cùng địa chỉ gửi. Nếu nhà cung cấp có giới hạn số email mỗi ngày, cho biết con số đó để đặt cách gửi lại.
- Câu hỏi: đồng ý không? Ba thông tin còn thiếu là gì?

==>A

### L-3. Bộ lập lịch (OPEN-04), cùng kiến trúc sư

2.08 cần ba việc chạy định kỳ: nhắc nợ mỗi ngày, gửi lại email lỗi, và xóa thông báo quá 12 tháng. Các vòng trước đã ghi "bộ lập lịch đi cùng bên đầu tiên cần nó". Khi chạy nhiều instance, mỗi lần chạy chỉ được xảy ra một lần.

- **A (đề xuất).** Một bộ lập lịch trong `platform`, dùng khóa advisory của PostgreSQL để mỗi việc chỉ một instance chạy. Bên nào cần trước (D hoặc 2.08) thì làm, lead review.
- Câu hỏi: đồng ý không? Ai làm?

==> Lead: Đồng ý, ủy quyền cho A làm

==> Kiến trúc sư: Đồng ý, ủy quyền cho A làm

### L-4. Ước lượng 2 điểm và thời điểm làm (OPEN-05)

Sprint plan ghi 2.08 làm trong tuần 13, 2 điểm. Phạm vi BSP đã duyệt gồm thông báo, email, nhắc nợ, gửi lại, hàng đợi lỗi, báo cáo công nợ, CSV, xem audit và dọn dẹp. 2.08 chỉ xong được sau khi B, C, D công bố dữ liệu (Phần 1).

- **A (đề xuất).** Chia hai đợt: (1) thông báo trong app, báo cáo công nợ và CSV, xem audit, đúng tiêu chí của WBS; (2) email, nhắc nợ, gửi lại và hàng đợi lỗi. Ước lượng lại theo từng đợt.
- Câu hỏi: Lead đồng ý cách chia không? Ước lượng mới là bao nhiêu? Nếu vẫn 2 điểm thì phần nào được dời sang Sprint 3? Việc dời phạm vi đã được BA duyệt cần BA hoặc PO đồng ý.

==>A

### L-5. Ai làm giao diện (OPEN-08), cùng frontend lead

Sprint plan ghi 2.08 là Fullstack, nhưng phần A nhận chỉ có backend. Cần các màn: hộp thông báo, bật tắt email, báo cáo công nợ và tải CSV, tìm audit, và hàng đợi lỗi.

- Câu hỏi: ai làm các màn này, và khi nào?

==>các phần liên quan front end sẽ do 1 dev frontend phụ trách khi hoàn thành phần backend của cả sprint 2

### L-6. Đăng ký BR-S2-NOT-01 và 02 (OPEN-07): BR owner

BSP định nghĩa BR-S2-NOT-01 (giao và đọc thông báo không đổi trạng thái nghiệp vụ) và BR-S2-NOT-02 (link, báo cáo và export kiểm tra quyền hiện tại). PR #45 cho checker chấp nhận dạng mã này.

- **A (đề xuất).** Sau khi PR #45 merge, A đăng ký hai BR này vào registry ở trạng thái `draft`, rồi BR owner xác nhận.
- Câu hỏi: BR owner đồng ý không?

==>A

---

## Phần 3. Kiến trúc sư

### AR-1. Cổng G2 và G6 cho 2.08 (OPEN-06)

Các bảng mới dự kiến: thông báo, lượt gửi theo kênh, tùy chọn email, hàng đợi lỗi, vị trí đọc của mỗi feed, và lần nhắc nợ. Plan và data model sẽ có sau khi Phần 1 có câu trả lời.

- **A (đề xuất).** A gửi plan để duyệt G2 trước, rồi xin G6 cho từng nhóm bảng trước changeset đầu tiên, giống cách làm của S2-F12.
- Câu hỏi: đồng ý không? Có yêu cầu gì trước, ví dụ khóa và thứ tự khóa khi đọc feed, hay giới hạn kích thước bảng thông báo?

==>

---

## Phần 4. PO

### PO-1. Chấp nhận spec (OPEN-09)

41 AC của `spec.md` bản 1 đang `draft`. Theo constitution §IX, AC chỉ thành `ready` khi có quyết định ghi nhận của người có thẩm quyền.

- Câu hỏi: PO chấp nhận các AC nào? Ghi "tất cả", hoặc liệt kê các AC cần sửa kèm lý do.

==>

### PO-2. Các đề xuất P-01 đến P-08

Mỗi đề xuất là cách A tự chọn để điền chỗ BSP chưa nói rõ. Ghi "đồng ý", hoặc phương án khác.


| #    | Đề xuất của A                                                                                                                                                      | Lý do                                             |
| ---- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------- |
| P-01 | Thông báo xuất hiện trong vòng**1 phút** sau khi kết quả được ghi                                                                                           | Đủ nhanh cho sinh viên; đặt nhịp đọc feed  |
| P-02 | Tài khoản Inactive**không nhận email**, nhưng thông báo trong app vẫn được tạo và giữ                                                                    | Không gửi thư đến tài khoản đã khóa      |
| P-03 | Nếu số dư chưa đầy đủ, hoặc hệ thống ngừng vào ngày nhắc, thì thử lại**trong cùng ngày theo giờ Việt Nam**; qua ngày thì bỏ, không gửi trễ | Nhắc trễ một ngày dễ gây hiểu sai hạn      |
| P-04 | Ba lần gửi:**ngay lập tức, sau 5 phút, sau 30 phút**                                                                                                             | Đủ để vượt lỗi tạm thời của SMTP         |
| P-05 | Bật lại email chỉ áp dụng cho**thông báo sau đó**, không gửi bù                                                                                            | Tránh gửi dồn thư cũ                          |
| P-06 | Hàng đợi lỗi của Accommodation dùng**cùng hàm kiểm tra phạm vi** như audit lưu trú                                                                        | Một quy tắc phạm vi cho cả hai                 |
| P-07 | Bản audit của lần export chỉ ghi**số dòng và bộ lọc**, không ghi số tiền                                                                                   | Audit không chứa dữ liệu tài chính chi tiết |
| P-08 | Báo**thiếu lịch sử** khi một kết quả có tồn tại nhưng thiếu bản ghi audit mà bên sở hữu đã khai báo                                                | Cách phát hiện "thiếu" theo BSP §2.4 bước 5 |

==> P-01:

==> P-02:

==> P-03:

==> P-04:

==> P-05:

==> P-06:

==> P-07:

==> P-08:

---

## Để biết, không cần trả lời

- **OPEN-10.** Lưu trữ dài hạn và hủy chứng từ tài chính (ít nhất 10 năm) và audit lưu trú (5 năm) nằm ngoài Sprint 2; BSP §2.5 để lại cho bước tinh chỉnh kỹ thuật. Trong Sprint 2, 2.08 **không xóa** bản ghi tài chính hay audit nào; chỉ xóa thông báo sau 12 tháng.
- Các mục OPEN của S2-F12 (SMTP chung, ước lượng RL, G6 các nhóm bảng, khóa nguồn) vẫn ở phiếu riêng của S2-F12.
