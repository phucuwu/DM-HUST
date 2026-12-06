# Approval record: S2-F12 question sheet round 2, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f12-r2.md`, the round-2 question sheet for S2-F12 at the repository root, which is not committed. The user relayed it on 2026-12-06 with the message "đã chốt, tôi đã gửi lại bản thu thập ý kiến của mọi người cần thiết". The copy is in the section "Answered sheet".

**How the user confirmed it:** the sheet first came back with a closing section headed "Ghi chú kiểm chứng và bàn giao (bản dự thảo)". That section said the answers were proposals not yet confirmed. Asked about it, the user stated:

> Từng người đã thực sự xác nhận nội dung này, bỏ ghi chú bản dự thảo đi, tên, vai trò thì giữ nguyên đại diện là các ký tự chữ cái, lead đã đánh ký tự chữ cái cho role từng người

The closing section was therefore removed before this copy was made. Every other word of the answers is kept exactly as written, including labels such as "DỰ THẢO" or "ĐỀ XUẤT XÁC NHẬN" inside individual answers. Following the user's statement, this record reads each answer as confirmed by the role it names.

**Answerers.** They are named by the role letters the lead assigned: "Developer B", "Developer C", "Developer D", "Lead", "Architect", "BR owner", "PO". L-1, L-3, L-4 and O-1 are answered by a letter only, under parts addressed to the lead and to the repository owner. L-2 is answered by A, under the lead's delegation it states.

**Numbering:** `07-` follows `06-approval-record-s2-f12.md`.

## Effect

| Item | Answer (summary; verbatim below) | Effect | Still needed |
| --- | --- | --- | --- |
| X-1 | B: "Chọn r1 có chỉnh sửa", with clarifications. D: "Đồng ý r1 với cùng chỉnh sửa trên" | C-01 r1 agreed by both consumers. The clarifications are added to the contract text: `readLocked` runs in the same transaction as the write that depends on it, before intake, application or room locks; no caching; several accounts are locked in ascending id order; `readAll` never replaces the locked read; C-01 is never used to cancel allocations or block check-in | B's note: callers, error contract and the round-1 changes are confirmed in B's own documents |
| X-2 | B: "Đồng ý", for C-02 and for shared storage | C-02 agreed. It returns version references and minimal metadata, not file content in bulk, and checks access in the use case. Appeal files reuse PostgreSQL storage and the PDF/JPEG/PNG, 5 MB validation; each feature owns its own associations | — |
| X-3 | D: "Đồng ý"; C: "Đồng ý" for Accommodation workflows | C-03 agreed. Unknown accounts, accounts without the role and Inactive accounts get an empty set. The revision changes when the role is revoked or re-granted. Writes that depend on scope recheck it in their transaction, under a lock that is synchronized with assignment and role updates. Finance Staff are not limited by it | Design of the locked scope read (S7) |
| X-4 | D: "Đồng ý"; C: "Đồng ý C-04 cho mục đích lấy nhãn" | C-04 agreed, for labels only | — |
| L-1 | "A" | `identity.contract.AccountStatusQuery` approved as proposed | — |
| L-2 | "Lead ủy quyển cho tôi (A), tôi sẽ làm ngay lúc này" | The lead delegated to A the work promised for 2026-12-06: the checker patterns, the catalog change, the Sprint 2 gate file, the master changelog order, the `btree_gist` changeset and the timeout policy | A delivers |
| L-3 | "A" | DMS reuses the SMTP credentials of the provider configured for the team's Supabase | Provider name, sender address, secret holder |
| L-4 | "A" | `Race` moves to `src/test/java/.../support/Race.java` | — |
| L-5 | Lead, with conditions | C-06 is accepted: `decide` and `record` are atomic under one transaction lock; keys are HMAC or hash; the lock is placed in the lock inventory; acceptance happens at commit. C-11 is accepted after the schema check, with regression tests. "Không coi đây là G2/G6 PASS" | Per-address thresholds, stage-to-counter mapping and the public response contract need explicit approval (see note 1) |
| O-1 | "A" | The repository owner approves constitution amendment 2.3.0, the global lock order | — |
| AR-1 | Architect: (1) G2 "PENDING REVIEW/BLOCKED"; (2) G6 "NOT APPLICABLE cho đợt S1 (C-01) nếu xác minh diff chỉ thêm Java contract/adapter/tests"; (3) G6 for `rate_limit_event` "PENDING REVIEW/BLOCKED" | G2 is not passed. S1 needs no G6 if its diff adds no schema. The S3 schema waits for G6 | Architect's G2 verdict on the current documents; G6 for S3 |
| BR-1 | BR owner: confirms the 21 BRs (option A), with wording notes for 187, 192, 195 and 177 to 180, 72, 76 | The 21 BRs are confirmed (see note 2) | — |
| PO-1 | PO: "Đồng ý AC 008-07 theo BA-1 vòng 1 nếu biên bản có quyết định tương ứng" | The condition holds: BA-1 is in `06-approval-record-s2-f12.md`. AC 008-07 is accepted. Removing the role revokes the effective assignments in the role-change transaction, keeps history, and leaves re-granted roles without buildings | — |
| K-1 | PO: agrees to review and lock after checking the records | Not yet done | Records 01 to 03, 05, 06, 07 reviewed and locked by the authorized person |

**Note 1.** Round 1 (`06-approval-record-s2-f12.md`, K-2) agreed "20 requests per address per 15 minutes". L-5 asks that thresholds and the response contract be approved and not self-set. The plan keeps the K-2 values as the approved ones. The lead confirms them when reviewing the S3 and S5 contracts.

**Note 2.** Twelve of the 21 BRs are already mapped to Sprint 1 ACs. They become `confirmed` in the registry in the same commit as this record: BR-AUTH-31, 32, 33, 35, 41, 45, 48, 65, 66, 72, 76 and 195. The other nine (BR-AUTH-177, 178, 179, 180, 187, 192, 193, 202, 204) map only to S2-F12 ACs, which are not registered yet. The checker refuses a `confirmed` BR that no AC uses. They therefore stay `draft` in the registry until the S2-F12 delta is applied, and the delta records their change to `confirmed`.

### PO-1 accepted AC 008-07

AC-S2-F12-008-07, "End building assignments when the Accommodation Staff role is removed", is accepted by the PO under PO-1 above. Its `approval_ref` is `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md#po-1-accepted-ac-008-07`.

## Answered sheet

# Câu hỏi vòng 2 cho S2-F12 (quản trị tài khoản và rate limit dùng chung, WBS 2.03 + S2-PLAT-RL)

Ngày lập: 2026-12-06. Người lập: nhóm backend phần 2.03 (A).

> **Bản điền đề xuất để team xác nhận (06/12/2026):** Chưa phải biên bản duyệt. Điền tên thật và xác nhận từng câu theo vai trò; không dùng văn bản này làm bằng chứng approval cho CI/source lock khi chưa có xác nhận.

**Vì sao có vòng 2.** Vòng 1 (`ask-s2-f12.md`, ghi ở biên bản `06-approval-record-s2-f12.md`) đã chốt phần lớn. Phiếu này gom các câu **còn chưa ai trả lời** và các việc **đã hẹn nhưng chưa giao**. Tính đến lúc lập phiếu, `main` vẫn chưa có bản sửa `trace.py`, chưa có danh mục quyền mới, chưa có file gate Sprint 2.

Mọi tài liệu nằm trên nhánh `docs/s2-f12-spec`, thư mục `specs/012-s2-account-administration/`:

- `spec.md` bản 2: 52 AC, gồm 38 `ready`, 13 bị chặn, 1 nháp;
- `plan.md`;
- `tasks.md` của đợt S1;
- `contracts/student-eligibility.md`, tức hợp đồng C-01.

**Cách trả lời.**

- Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**, ví dụ `==> A — Nguyễn Văn A (Lead), 2026-12-07`.
- Phương án ghi **(đề xuất)** chỉ là gợi ý của A, chưa phải quyết định.
- A chép nguyên văn câu trả lời vào biên bản tiếp theo trong `backend/docs/reviews/sprint2/`. A không tự điền thay và không tự tạo mã duyệt.

---

## Việc gấp nhất: mở khóa đợt S1 (hợp đồng C-01)

B và D đang chờ C-01 để code phần nộp đơn và xếp phòng. A chưa được bắt đầu code C-01 cho đến khi có đủ ba câu trả lời sau:


| Câu                                                    | Ai               | Mục |
| ------------------------------------------------------- | ---------------- | ---- |
| Duyệt dạng hợp đồng C-01                           | B, D             | X-1  |
| Duyệt contract mới`AccountStatusQuery` trong identity | Lead             | L-1  |
| Duyệt bản sửa constitution 2.3.0 (thứ tự khóa)    | Repository owner | O-1  |

## Tóm tắt


| #             | Câu hỏi                                                      | Người trả lời        | Đang chặn                                           | Mức          |
| ------------- | -------------------------------------------------------------- | ------------------------ | ----------------------------------------------------- | ------------- |
| X-1           | Dạng hợp đồng điều kiện hợp lệ C-01                   | B, D                     | Đợt S1; phần nộp đơn của B, xếp phòng của D | **Cao, gấp** |
| L-1           | Contract`AccountStatusQuery` trong identity                    | Lead                     | Đợt S1                                              | **Cao, gấp** |
| O-1           | Bản sửa constitution 2.3.0: thứ tự khóa chung             | Repository owner         | Đợt S1 và mọi lệnh ghi                           | **Cao, gấp** |
| L-2           | Ngày giao các việc đã hẹn "trong hôm nay"               | Lead                     | Registry, danh mục quyền, đợt S6 đến S8         | **Cao**       |
| L-3           | SMTP cho DMS: làm rõ câu trả lời "Supabase"               | Lead, vận hành         | Đợt S4, S5                                          | **Cao**       |
| AR-1          | Kết luận G2/G6 đã hẹn hôm nay                            | Kiến trúc sư          | Đợt S3 trở đi                                     | **Cao**       |
| BR-1          | Xác nhận 21 BR đang`draft`                                  | BA hoặc lead            | 13 AC đã được PO duyệt                          | **Cao**       |
| X-2, X-3, X-4 | File minh chứng, phạm vi tòa nhà, nhãn sinh viên         | B, C, D                  | Đợt S2, S7, S9                                      | Vừa          |
| L-4           | Chuyển helper test`Race` sang thư mục dùng chung           | Lead                     | Đợt S1 (có cách khác nếu chưa duyệt)          | Thấp         |
| L-5           | Review dạng rate limiter (C-06) và lý do trong audit (C-11) | Lead                     | Đợt S3, S4                                          | Vừa          |
| PO-1          | Duyệt AC 008-07                                               | PO                       | Đợt S7                                              | Thấp         |
| K-1           | Review và khóa biên bản 06                                 | Người có thẩm quyền | Áp registry                                          | Vừa          |

---

## Phần 1. B, C, D: duyệt dạng hợp đồng (bên dùng)

Đây là các câu X-1 đến X-4 của vòng 1, vẫn chưa có trả lời.

### X-1. Điều kiện hợp lệ của sinh viên (C-01): B và D

**Dạng đề xuất (r1).** Chi tiết ở `contracts/student-eligibility.md`. Contract là `student.contract.StudentEligibility`, có ba hàm:


| Hàm                    | Dùng khi                                                                           | Khóa                                                                                                                                                                   |
| ----------------------- | ----------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `read(accountId)`       | Đọc để hiển thị hoặc kiểm tra nhanh                                         | Không khóa; tham gia giao dịch của bên gọi                                                                                                                        |
| `readAll(accountIds)`   | Danh sách; tối đa 1000 id mỗi lần                                              | Không khóa                                                                                                                                                            |
| `readLocked(accountId)` | Quyết định phải đúng tới lúc commit (nộp đơn, duyệt đơn, xếp phòng) | Bắt buộc gọi trong giao dịch đang mở. Khóa`user_account` rồi `student` bằng FOR SHARE, giữ tới khi bên gọi commit. **Phải gọi trước mọi khóa khác** |

Kết quả `Facts` gồm 4 thông tin:

- có phải sinh viên không (`STUDENT` hoặc `NOT_A_STUDENT`). Tài khoản không tồn tại và tài khoản nhân viên trả về giống nhau;
- tài khoản có Active không;
- hồ sơ đã được duyệt chưa;
- tình trạng học tập: STUDYING, ON_LEAVE, GRADUATED, WITHDRAWN hoặc trống.

Có thêm hàm tiện ích `eligibleForAccommodation()`, trả về true khi đủ cả ba điều kiện của 2.04. Contract không trả trường hồ sơ nào khác.

**Cách dùng đề xuất:**

- **B:** gọi `readLocked` đầu tiên khi nộp, sửa và duyệt đơn, trước khi khóa intake hoặc đơn.
- **D:** gọi `readLocked` làm khóa đầu tiên khi xếp phòng, trước claim của B và khóa phòng; dùng `readAll` cho danh sách sinh viên không còn STUDYING.
- **A (đề xuất).** Chốt dạng r1 như trên.
- **B.** Sửa. Xin ghi rõ chỗ cần sửa.

==> B: (Developer B, WBS 2.04), 2026-12-06): Chọn r1 có chỉnh sửa. `readLocked` là bắt buộc khi nộp, sửa, duyệt đơn hoặc bất kỳ quyết định ghi nào dựa trên điều kiện hợp lệ; gọi trong cùng transaction với lệnh ghi, khóa account rồi student trước intake/application và không đọc lại từ cache. `eligibleForAccommodation()` chỉ true khi là Student, Active, profile đã Approved, enrollment STUDYING. Unknown/staff trả NOT_A_STUDENT và không tiết lộ các facts khác; thiếu hồ sơ hoặc enrollment null thì không eligible. `readAll` phục vụ đọc, không thay thế locked read. B cần xác nhận các caller, error contract và trường hợp sửa đã nêu ở vòng 1; không được coi đây là chữ ký của B.
==> D: (Developer D, WBS 2.05), 2026-12-06): Đồng ý r1 với cùng chỉnh sửa trên. Recheck eligibility trong transaction xác nhận allocation, trước claim application và khóa room; giữ khóa đến commit, nếu không hợp lệ thì không tạo reservation hoặc thay đổi queue. `readAll` tối đa 1000 ID/lần cho danh sách rà soát; không suy ra quyền ghi từ snapshot này. Không dùng C-01 để tự hủy allocation hoặc chặn check-in chỉ vì enrollment đổi sau allocation; tuân theo RES-Q02. Nếu cần khóa nhiều account/student trong một transaction, khóa theo tầng và thứ tự ID ổn định đã thống nhất, không lặp readLocked một cách làm đảo thứ tự khóa.

### X-2. File minh chứng tại một thời điểm (C-02): B

**Dạng đề xuất.** Với một sinh viên và một thời điểm, trả về đúng các phiên bản file đang hiện hành tại thời điểm đó, kèm mã tham chiếu và thời điểm tải lên. Chỉ được gọi khi Accommodation Staff đang xét đơn trong phạm vi của mình.

Vòng 1 đã chọn lưu file trong PostgreSQL, mỗi phiên bản không bao giờ sửa; chỉ nhận PDF, JPEG, PNG, tối đa 5 MB mỗi file (L-3). Câu hỏi khi đó ghi là dùng chung với file kháng nghị của B.

==> B (dạng C-02): (Developer B), 2026-12-06: Đồng ý. Hợp đồng trả immutable version reference, thời điểm upload/effective và metadata tối thiểu để tái lập quyết định. Quy định thời điểm cutoff của intake, timezone và cách xử lý file thay thế/xóa theo lịch sử; không trả nội dung file hàng loạt. Trước closure, thay đổi evidence trước allocation kích hoạt re-review theo 2.04; sau closure chỉ dùng evidence trước cutoff trong review thông thường, evidence mới đi qua appeal. Kiểm tra quyền và scope ở use case/đường tải file; không tin accountId hoặc timestamp từ client làm bằng chứng quyền truy cập. Giữ được file/version đã được dùng làm căn cứ review.
==> B (dùng chung cách lưu file cho kháng nghị): (Developer B), 2026-12-06 : Đồng ý tái sử dụng cơ chế lưu PostgreSQL và validation PDF/JPEG/PNG, tối đa 5 MB/file theo vòng 1; kiểm tra MIME thực, kích thước và quyền truy cập, không overwrite phiên bản. Appeal sở hữu association và lifecycle của evidence kháng nghị; không trộn quyền truy cập, không cho phép sửa/xóa lịch sử profile hoặc appeal. Không truy cập trực tiếp bảng của module khác.

### X-3. Phạm vi tòa nhà (C-03): D và C

**Dạng đề xuất.** `housing.contract.AccommodationScope.of(accountId)` trả về tập tòa nhà được phân và một `revision` tăng sau mỗi lần sửa. Bên dùng đọc lại ở mỗi request. Tài khoản không có vai Accommodation Staff nhận tập rỗng.

==> D: (Developer D), 2026-12-06: Đồng ý `AccommodationScope.of(accountId)` cho snapshot đọc; inactive/không có role/unknown trả tập rỗng. Revision đổi khi phạm vi hiệu lực thay đổi (kể cả thu hồi hoặc cấp lại vai nếu ảnh hưởng scope), không dùng cache qua request. Với allocation, transfer, checkout và các lệnh ghi phụ thuộc scope, cần recheck scope trong transaction, có lock/guard đồng bộ với đường cập nhật phân công và role; revision riêng lẻ không ngăn TOCTOU. Transfer kiểm tra cả hai tòa; vẫn cần operation permission. Không dùng scope phân công để giới hạn quyền Accommodation Staff được phân tòa cho người khác theo quyết định BA.
==> C: (Developer C), 2026-12-06: Đồng ý dùng C-03 nếu một workflow của Accommodation Staff cần scope theo tòa. Không áp tập tòa này cho quyền của Active Finance Staff khi thực hiện nghiệp vụ tài chính toàn ký túc xá theo BIL-Q01 và quyết định role ngày 29/11. Với financial clearance cấp cho D, kiểm tra quyền/scope của D và chỉ trả kết quả tối thiểu, không trao quyền xem hóa đơn hoặc số dư ngoài phạm vi.

### X-4. Nhãn sinh viên (C-04): D và C

**Dạng đề xuất.** Với một tập account id, trả về mã sinh viên và họ tên của từng sinh viên; id nào không phải sinh viên thì được đánh dấu "không xác định". Không trả trường nào khác.

Riêng C: hợp đồng này đã đủ thay cho `BillingSubjectFactsPort` v1 chưa, hay cần thêm trường mức độ bao phủ (Coverage)?

==> D: (Developer D), 2026-12-06 Đồng ý contract nhãn tối thiểu (student ID và họ tên) để hiển thị trong danh sách đã được lọc theo quyền/scope; không trả email, thông tin học tập, thông tin tài chính hay evidence. Missing/nonstudent được biểu diễn rõ, không làm lộ thêm dữ liệu.
==> C: (Developer C), 2026-12-06: Đồng ý C-04 cho mục đích lấy nhãn. 

## Phần 2. Lead

### L-1. Contract mới `AccountStatusQuery` trong identity

**Bối cảnh.** Module student không được đọc thẳng bảng `user_account`, nhưng bản đọc có khóa của C-01 cần khóa dòng đó. A đề xuất thêm một contract hẹp trong `identity.contract`:

- `find(accountId)` và `findAll(accountIds)`: trả về phân loại tài khoản (Student hoặc Staff) và trạng thái Active;
- `lockForShare(accountId)`: khóa `user_account` FOR SHARE trong giao dịch của bên gọi.

Contract không lộ mật khẩu hay vai trò. Module housing cũng sẽ dùng `lockForShare` khi đổi phân công tòa nhà.

- **A (đề xuất).** Duyệt như trên.
- **B.** Sửa. Xin ghi rõ.

==>  A

### L-2. Ngày giao các việc đã hẹn "trong hôm nay"

Ở vòng 1 (L-18 trong phiếu của D, và L-1 trong phiếu của A), các việc dưới đây được hẹn xong trong ngày 2026-12-06. Lúc lập phiếu này, chưa việc nào có trên `main`.


| Việc                                                                                                                                                                                                         | Đang chặn                                    |
| ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------- |
| Sửa`trace.py` nhận mã US/AC/TC Sprint 2 và mã `BR-S2-(ACC                                                                                                                                                | APP                                            |
| Gộp danh mục quyền: thêm`STAFF_ACCOUNT_CREATE`, `STAFF_ROLE_CHANGE`, `STAFF_DIRECTORY_READ`, `STAFF_BUILDING_ASSIGN`, chuyển `STUDENT_PROFILE_REVIEW` sang Accommodation Staff, cùng phần của B, C, D | Đợt S6 đến S8; AC 009-01, 012-01           |
| Tạo`backend/docs/reviews/sprint2/04-design-gate.md`                                                                                                                                                          | Ghi kết quả gate                             |
| Master changelog (`application/` trước `accommodation/`), changeset `btree_gist`, chính sách chờ khóa và thử lại                                                                                     | Việc của D; ghi lại để lead gom một lần |

==> Lead ủy quyển cho tôi (A), tôi sẽ làm ngay lúc này


### L-3. SMTP cho DMS: làm rõ câu trả lời "Supabase"

**Bối cảnh.** Vòng 1 chọn gửi email qua SMTP và ghi "sẽ cấu hình bằng supabase". DMS tự cấp mật khẩu tạm và link, nên cần một SMTP mà backend gọi được. Bộ gửi thư sẵn có của Supabase chỉ phục vụ Supabase Auth.

- **A (đề xuất).** Nếu Supabase của nhóm đang cấu hình SMTP riêng (ví dụ Resend, SendGrid, Brevo), DMS dùng chính thông tin SMTP đó (host, cổng, tài khoản, mật khẩu).
- **B.** Đăng ký một nhà cung cấp SMTP riêng cho DMS.

Xin ghi thêm: tên nhà cung cấp, địa chỉ người gửi, ai giữ mật khẩu SMTP.

==> A

### L-4. Chuyển helper test `Race` sang thư mục dùng chung

**Bối cảnh.** Test chạy đua của C-01 cần helper `Race`, hiện nằm trong `test/.../modules/housing/support/`.

- **A (đề xuất).** Chuyển sang `test/.../support/Race.java` để mọi module dùng chung, và sửa import của housing.
- **B.** Không chuyển; A chép một bản riêng vào thư mục test của student.

==>A

### L-5. Review dạng rate limiter (C-06) và lý do trong audit (C-11)

Chi tiết ở `research.md`, mục R-07 và R-16.

- **C-06.** Package `platform.ratelimit`:
  - hàm `decide(policy, key)` trả về "cho phép", hoặc "từ chối" kèm thời gian chờ;
  - hàm `record` ghi sự kiện trong cùng giao dịch với bên gọi;
  - bộ đếm lưu ở bảng `rate_limit_event`, khóa theo `pg_advisory_xact_lock` của cặp chính sách và khóa;
  - không đọc hoặc ghi được thì từ chối;
  - khóa lưu dưới dạng băm.
- **C-11.** `AuditEntry` thêm trường lý do tùy chọn, ghi vào cột `audit_event.reason` có sẵn, cho cả thao tác thành công. Không đổi schema.

==> Lead, 2026-12-06 

- C-06: Đồng ý `platform.ratelimit`, PostgreSQL và `pg_advisory_xact_lock`, nhưng `decide` + `record` phải là một thao tác nguyên tử dưới cùng transaction lock (có thể giữ API tách nếu contract bảo đảm không release lock trước record, không có caller được bỏ qua). Khóa theo policy + normalized key, hash/HMAC thích hợp để hạn chế PII, không lưu raw email/IP/token; dùng thứ tự khóa ổn định khi phải khóa nhiều policy/key. Bổ sung vị trí advisory locks vào lock inventory chung, không đảo thứ tự với account/finance locks.
- Acceptance là lúc transaction chấp nhận và ghi event được commit bền vững; không gửi email trước commit. Lượt đã chấp nhận vẫn được tính khi delivery fail, không xóa event/hoàn quota; request bị từ chối không tiêu hao allowance và không đổi credential. Nếu transaction acceptance rollback, không gửi email và không coi đã accept. Nếu cần cơ chế độc lập để ghi nhận một policy khác (ví dụ abuse attempts), phải review transaction/lock protocol riêng; không dùng REQUIRES_NEW tùy tiện khi caller giữ khóa.
- Hai policy recovery tách biệt, mỗi policy 30 giây + 5 accepted requests/rolling 24h; initial staff/reset email khởi động cooldown nhưng không tiêu quota replacement. Confirmation email và per-IP protection là bắt buộc, nhưng ngưỡng IP, stage/counter mapping và response contract cần được duyệt; không đếm hai lần một request hoặc dùng ngưỡng tự đặt. Từ chối an toàn khi limiter store lỗi, không tạo link/password/email; status/body public không làm lộ tồn tại/trạng thái tài khoản (đặc biệt 429/Retry-After theo contract được duyệt, dùng phản hồi công khai nhất quán). Clock injectable, boundary 30s và 24h, retry time, cleanup/retention, index, multi-instance, restart và concurrent tests bắt buộc.
- C-11: Đồng ý thêm optional reason vào `AuditEntry`, map cột `audit_event.reason` hiện có sau khi xác minh schema. Các thao tác BA bắt buộc lý do phải validate nonblank ở use case, ghi actor/time/old-new và reason trong giao dịch phù hợp; không ghi mật khẩu, token hay dữ liệu nhạy cảm. Không thay đổi schema nếu cột đã có; regression test kiểm chứng các caller cũ không bị ảnh hưởng.
- Không coi đây là G2/G6 PASS; cần review `research.md` R-07/R-16 và thiết kế bảng/constraints/index thực tế.

## Phần 3. Repository owner

### O-1. Bản sửa constitution 2.3.0: thứ tự khóa chung

**Bối cảnh.** Constitution §V hiện chỉ ghi `building` → `room_type` → `room` (và `role` → `user_account`). Bản nháp 2.3.0 trên nhánh `docs/s2-f12-spec` thay bằng thứ tự chung đã quyết ở các vòng hỏi của D và A:

`role` → `user_account` → `student` → `staff_building_assignment` → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` → khóa theo sinh viên → các dòng lưu trú → các bậc finance → publication fence → `assignment_outcome_sequence`

Theo Governance của constitution, AI chỉ được soạn bản sửa; repository owner duyệt trong PR.

- **A (đề xuất).** Duyệt như bản nháp.
- **B.** Sửa. Xin ghi rõ.

==> A

---

## Phần 4. Kiến trúc sư

### AR-1. Kết luận gate G2/G6

Vòng 1 hẹn review trong ngày 2026-12-06. Xin kết luận cho:

1. **G2** cho `plan.md`, `research.md`, `data-model.md` và các hợp đồng của S2-F12.
2. Xác nhận đợt S1 (C-01) **không cần G6**, vì không đổi bảng nào.
3. **G6** cho nhóm bảng đầu tiên, `rate_limit_event` (đợt S3).

==> (1): (Architect), 2026-12-06 — DỰ THẢO: G2 = PENDING REVIEW/BLOCKED cho phần bị ảnh hưởng. Đồng ý hướng thiết kế về nguyên tắc, nhưng chưa thể PASS vì cần đọc bản hiện hành `plan.md`, `research.md`, `data-model.md`, toàn bộ contracts, kết quả diagram audit, các quyết định X/L/O và lock inventory; đóng mọi P0/P1 liên quan, ghi verdict có bằng chứng vào design gate. Các task độc lập chỉ tiếp tục nếu được gate hiện tại cho phép.
==> (2): (Architect), 2026-12-06 — DỰ THẢO: G6 = NOT APPLICABLE cho đợt S1 (C-01) nếu xác minh diff chỉ thêm Java contract/adapter/tests, không có changeset, extension, schema/index/constraint mới hoặc thay đổi mapping cần migration. G2 và concurrency/ArchUnit tests vẫn bắt buộc; nếu phát sinh schema change phải mở lại G6.
==> (3):  (Architect), 2026-12-06 — DỰ THẢO: G6 = PENDING REVIEW/BLOCKED cho `rate_limit_event`. Cần review schema, kiểu timestamp, policy/key hash, uniqueness/idempotency nếu áp dụng, index rolling window, retention/cleanup không phá quota, lock key/order, transaction acceptance, migration upgrade, khả năng chạy extension (nếu cần) và Testcontainers PostgreSQL. Chưa duyệt chạy migration cho đến khi G6 có verdict của người có thẩm quyền.

## Phần 5. BA hoặc lead (người giữ BR)

### BR-1. Xác nhận các BR đang `draft`

**Bối cảnh.** Trình kiểm traceability không cho AC ở trạng thái `ready` trích một BR còn `draft`. Vì vậy 13 AC đã được PO duyệt vẫn bị chặn. Tất cả các BR dưới đây đều thuộc Auth v0.4, nguồn đã được BA duyệt:


| BR                                 | Nội dung ngắn                                                                                                      | AC bị chặn           |
| ---------------------------------- | -------------------------------------------------------------------------------------------------------------------- | ---------------------- |
| BR-AUTH-31, 32, 33, 35, 48         | Đổi vai trò thì hủy phiên, phiên mới dùng quyền mới, ghi audit; một tài khoản có nhiều vai           | 002-01, 002-05, 012-02 |
| BR-AUTH-41, 45, 202, 204           | Chỉ System Administrator tạo nhân viên; tài khoản mới là Active; nguồn tạo nhân viên; ghi họ tên thật | 001-01, 012-01         |
| BR-AUTH-65, 66                     | Không gỡ vai của System Administrator cuối cùng; được tự sửa vai mình nếu hợp lệ                       | 002-04                 |
| BR-AUTH-72, 177, 178, 179, 180, 76 | Liên kết Google: duy nhất, không gỡ, không ghép theo email; Google lỗi thì không tạo phiên               | 006-01, 006-02, 006-03 |
| BR-AUTH-187                        | Chính sách mật khẩu 8 đến 64 ký tự                                                                           | 005-03                 |
| BR-AUTH-192, 193                   | Quản trị viên đặt lại mật khẩu; mật khẩu tạm chỉ cho đổi mật khẩu hoặc đăng xuất                 | 003-02, 001-04         |
| BR-AUTH-195                        | Dịch vụ sinh viên cần hồ sơ đã duyệt                                                                        | 009-01                 |

- **A (đề xuất).** Xác nhận tất cả, theo đúng câu chữ trong Auth v0.4.
- **B.** Xác nhận, trừ các BR sau. Xin ghi mã và lý do.

==>(BR owner), 2026-12-06 — ĐỀ XUẤT XÁC NHẬN A: Xác nhận 21 BR có nội dung tương ứng trong Auth v0.4 của snapshot repo: 31, 32, 33, 35, 48, 41, 45, 202, 204, 65, 66, 72, 177, 178, 179, 180, 76, 187, 192, 193, 195. Dùng nguyên văn nguồn, không chỉ dùng tóm tắt trong bảng:

- 187 còn yêu cầu từ chối mật khẩu phổ biến, không có quy tắc tổ hợp ký tự.
- 192 chỉ reset mật khẩu của người khác, mật khẩu tạm system-generated được hiển thị một lần, vô hiệu hóa tất cả phiên; không tự reset mình theo luồng admin. Các thay đổi gửi email Sprint 2 phải đối chiếu quyết định ACC và record có thẩm quyền, không suy diễn từ câu tóm tắt.
- 195 cho phép sinh viên chưa duyệt hồ sơ xem, sửa, gửi hồ sơ của mình, đổi mật khẩu và sign out; không chặn các thao tác được phép.
- 177–180/72/76 là Google linking tùy chọn, chỉ owner đã đăng nhập được link, không ghép email; Google outage không làm mất password sign-in hay các phiên hiện tại.
  Sau khi BR owner xác nhận nguồn đúng revision và không có superseding decision liên quan, cập nhật trạng thái 21 BR trong registry có provenance; không đổi ID, không tự tạo mã duyệt. 13 AC chỉ chuyển ready sau khi mọi BR, approval và gate tương ứng đều hợp lệ; không bật ready hàng loạt chỉ để qua checker.

---

## Phần 6. PO

### PO-1. Duyệt AC 008-07

**Nội dung.** Khi System Administrator gỡ vai Accommodation Staff của một tài khoản, các phân công tòa nhà của tài khoản đó hết hiệu lực từ lúc commit và được giữ trong lịch sử. Khi được cấp lại vai, tài khoản bắt đầu không có tòa nào, cho đến khi một Accommodation Staff phân lại, kèm lý do. AC này được thêm theo câu trả lời BA-1 của vòng 1.

==> PO, 2026-12-06: Đồng ý AC 008-07 theo BA-1 vòng 1 nếu biên bản có quyết định tương ứng. Gỡ Accommodation Staff phải thu hồi tất cả building assignments hiệu lực trong cùng transaction đổi role, lưu lịch sử, không xóa vật lý, invalidate tất cả sessions theo Auth; nếu operation rollback thì cả role, scope, audit và session changes rollback. Cấp lại role không tự khôi phục tòa cũ; chỉ Accommodation Staff được phép phân lại cho người khác với lý do bắt buộc, không tự phân cho mình. Phân công tòa đơn thuần giữ phiên; kiểm tra quyền/scope mới ở request tiếp theo. Test: remove/regrant, multiple roles, concurrent allocation/scope update, rollback và audit. AC còn draft cho đến khi PO thực sự xác nhận và các dependency/gate hợp lệ.

---

## Phần 7. Người có thẩm quyền khóa nguồn

### K-1. Review và khóa biên bản 06

Cần review và khóa `backend/docs/reviews/sprint2/06-approval-record-s2-f12.md` trong `docs/traceability/source-lock.json` trước khi áp `registry-delta.json` của S2-F12. Các biên bản 01, 02, 03 và 05 của D cũng đang chờ khóa. Agent không bao giờ chạy `trace.py lock`.

==>PO, 2026-12-06: Đồng ý thực hiện review và khóa sau khi đối chiếu nguyên văn các approval của đúng người/role, revision/commit và các conflict chưa giải quyết. Hiện chưa thể xác nhận đã review/lock biên bản 06 hoặc 01/02/03/05 của D vì không có nội dung các biên bản/nhánh hiện hành. Người được ủy quyền trực tiếp chạy quy trình lock theo repo sau khi review; agent không chạy `trace.py lock`, không tự tạo approval ID, không cập nhật hash để che drift. Chỉ áp `registry-delta.json` sau khi source lock và approvals hợp lệ, validator hỗ trợ ID Sprint 2, kiểm tra merge không trùng ID và strict validation thành công. Lưu commit SHA và bằng chứng review, không đánh dấu hoàn thành trước khi có kết quả thực tế.
