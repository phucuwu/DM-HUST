# Approval record: S2-F12 architect's design gate, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f12-architect.md`, the architect's question sheet for S2-F12 at the repository root, which is not committed. The user relayed the answers on 2026-12-06 with the message "kiến trúc sư đã chốt". The copy is in the section "Answered sheet". The answers carry no name or date; they are recorded as the architect's, relayed by the user.

**Documents reviewed:** branch `docs/s2-f12-spec` at commit `efcf0c5`, folder `specs/012-s2-account-administration/`, and the constitution 2.3.0.

**Numbering:** `08-` follows `07-approval-record-s2-f12.md`.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| AR-2 | "Có" | **G2 PASS** for slice S1, the C-01 contract with `AccountStatusQuery` |
| AR-3 | "Đồng ý" | **G6 NOT APPLICABLE** to S1. It is verified in the code PR: no file under `db/changelog/**` in the diff, and `ddl-auto: validate` still passes |
| AR-4 | "Đồng ý" | No new diagram needs auditing for S2-F12 |
| AR-5 (1) | "Đồng ý" | The per-command lock table of `data-model.md` section 3 is accepted |
| AR-5 (2) | "Đồng ý" | The rate-limit advisory lock is the last tier of the identity part: after `user_account` and identity's rows, before any tier of another module |
| AR-6 | "Có" | **G6 PASS** for `rate_limit_event`: HMAC-SHA-256 keys with a secret from the environment, index `(policy, key_digest, occurred_at)`, cleanup of the key's out-of-window rows inside the same lock, one change per changeset under `db/changelog/platform/` |
| AR-7 (1) | "Có" | The design direction of slices S4 to S10 is accepted (G2). Each of their table groups still gets its G6 before its first changeset |
| AR-7 (2) | "Có" | S7 counts only assignments made after the current Accommodation Staff role grant; identity never writes housing tables |
| AR-8 | "Không cần" | No separate design review is required. No P0/P1 finding is open for S2-F12 |

## Answered sheet

# Câu hỏi cho kiến trúc sư: gate G2/G6 của S2-F12 (WBS 2.03 + S2-PLAT-RL)

Ngày lập: 2026-12-06. Người lập: nhóm backend phần 2.03 (A).

**Bối cảnh.** Ở vòng 2 (biên bản `07-approval-record-s2-f12.md`, mục AR-1), kiến trúc sư kết luận:

- G2 đang **PENDING REVIEW/BLOCKED**, vì cần đọc bản hiện hành của các tài liệu;
- G6 **không áp dụng** cho đợt S1 nếu diff không đổi schema;
- G6 cho bảng `rate_limit_event` đang **PENDING**.

Phiếu này đưa đủ những gì kiến trúc sư đã yêu cầu, và hỏi từng điểm cần kết luận.

**Tài liệu cần đọc** (nhánh `docs/s2-f12-spec`, commit `efcf0c5`, thư mục `specs/012-s2-account-administration/`):


| File                                | Nội dung                                                                                                                   |
| ----------------------------------- | --------------------------------------------------------------------------------------------------------------------------- |
| `spec.md` bản 3                    | 52 AC: 50`ready`, 2 bị chặn chờ danh mục quyền                                                                         |
| `plan.md`                           | 10 đợt, Constitution Check, bảng freeze/review (mục 10)                                                                 |
| `research.md`                       | R-01 đến R-18, có thêm điều kiện của lead (R-07) và của D, C (R-13)                                               |
| `data-model.md`                     | Mục 0: S1 không đổi schema. Mục 1 đến 4: bảng của các đợt sau, quan hệ, các tầng khóa, kế hoạch migration |
| `contracts/student-eligibility.md`  | Hợp đồng C-01 đã được B, D đồng ý, gồm cả`AccountStatusQuery` đã được lead duyệt                         |
| `contracts/dependency-contracts.md` | Đồ thị phụ thuộc module, các handoff, bảng thỏa thuận                                                              |
| `contracts/http-api.md`             | Bản phác HTTP                                                                                                             |
| `.specify/memory/constitution.md`   | Bản 2.3.0: thứ tự khóa chung, owner đã duyệt (07 O-1)                                                                |

**Cách trả lời.**

- Ghi ngay sau `==>`: **PASS**, **PASS có điều kiện** (ghi rõ điều kiện) hoặc **BLOCKED** (ghi rõ lý do).
- Kèm vai trò và ngày.
- A chép nguyên văn vào biên bản tiếp theo. Kết quả gate được ghi vào `backend/docs/reviews/sprint2/04-design-gate.md`; file này A sẽ tạo theo ủy quyền của lead (07 L-2).

---

## Tóm tắt


| #    | Câu hỏi                                    | Đang chặn                       | Mức          |
| ---- | -------------------------------------------- | --------------------------------- | ------------- |
| AR-2 | G2 cho đợt S1 (hợp đồng C-01)           | Code đợt S1; B và D đang chờ | **Cao, gấp** |
| AR-3 | Xác nhận G6 không áp dụng cho đợt S1  | Code đợt S1                     | **Cao, gấp** |
| AR-4 | Kiểm tra sơ đồ (diagram audit) của 2.03 | G2                                | **Cao**       |
| AR-5 | Thứ tự khóa của các đợt sau           | G2 các đợt sau                 | Vừa          |
| AR-6 | G6 cho`rate_limit_event` (đợt S3)          | Đợt S3                          | Vừa          |
| AR-7 | G2 cho thiết kế các đợt S4 đến S10    | Các đợt sau                    | Vừa          |
| AR-8 | Finding P0/P1                                | G2                                | Vừa          |

---

## AR-2. G2 cho đợt S1 (hợp đồng C-01)

**Thiết kế** (`contracts/student-eligibility.md`, `research.md` R-02 đến R-06):

- **Interface `student.contract.StudentEligibility`** có ba hàm:
  - `read` và `readAll`: không khóa, tối đa 1000 id;
  - `readLocked`: propagation MANDATORY, khóa `user_account` FOR SHARE rồi `student` FOR SHARE, giữ tới khi bên gọi commit.
- **Kết quả** gồm 4 thông tin: có phải sinh viên không, tài khoản có Active không, hồ sơ đã duyệt chưa, tình trạng học tập. Tài khoản không tồn tại và tài khoản nhân viên trả về giống nhau.
- **Implementation:** `student.application.eligibility.ReadStudentEligibilityHandler`, dùng `StudentProfileWriteRepository.lockShared` có sẵn và thêm hàm `StudentProfileReadRepository.findAll`.
- **Contract mới trong identity:** `identity.contract.AccountStatusQuery` (`find`, `findAll`, `lockForShare`). Phía sau là record domain mới `identity.domain.AccountState`, vì domain không được phụ thuộc `contract`, và hàm `AccountWriteRepository.lockStatusShared` đọc `user_account` FOR SHARE.
- **Phụ thuộc mới:** `application → student.contract`, `accommodation → student.contract`, `student → identity.contract` (đã có). Không tạo vòng; `StudentModuleBoundaryTest` vẫn đúng.
- **Không deadlock:** mọi lệnh đang ghi vào hai bảng đều khóa `user_account` trước `student`. Đã kiểm trong code:
  - khóa tài khoản: `role` → `user_account FOR UPDATE`;
  - quản trị viên sửa hồ sơ: `correctEmail` → `profiles.lock`;
  - duyệt yêu cầu sửa: `manageStudent.apply` → khóa yêu cầu;
  - sinh viên nộp hồ sơ: `profiles.lock`.
- **Làm rõ đã thỏa thuận với B và D (mục 3.5):**
  - `readLocked` chạy trong cùng giao dịch với lệnh ghi và đứng trước mọi khóa khác;
  - không cache kết quả;
  - khi cần nhiều sinh viên thì khóa theo id tăng dần.
- **Test:**
  - test chạy đua 20 lần với lệnh khóa tài khoản và lệnh sửa tình trạng học tập, trên PostgreSQL thật, kiểm không xảy ra deadlock (40P01);
  - test các tổ hợp trạng thái;
  - test ArchUnit.

**Câu hỏi.** Thiết kế đợt S1 có qua G2 không?

==> Có

---

## AR-3. Xác nhận G6 không áp dụng cho đợt S1

Diff dự kiến của đợt S1 (mục 4 của `plan.md` và `tasks.md`) chỉ có:

- Java contract, handler và adapter;
- một hàm SQL đọc có khóa trên cột sẵn có;
- một hàm `findAll` đọc cột sẵn có;
- test.

Không có changeset, extension, index hay constraint mới, và không đổi mapping. Kiến trúc sư đã nêu điều kiện "nếu xác minh diff". A đề xuất xác minh ở PR code bằng hai cách: trong diff không có file `db/changelog/**`, và `ddl-auto: validate` vẫn pass.

**Câu hỏi.** Đồng ý G6 = NOT APPLICABLE cho đợt S1, với cách xác minh này?

==> Đồng ý

---

## AR-4. Kiểm tra sơ đồ (diagram audit) của 2.03

**Bối cảnh.** Constitution §II yêu cầu đối chiếu sơ đồ. Theo những gì A tra được, BSP 2.03 và tài liệu S2-PLAT-RL không có sơ đồ mới. Các sơ đồ liên quan identity và student là của Sprint 1 và đã được audit trong `backend/docs/reviews/sprint1/01-diagram-audit.md`. S2-F12 không dùng sơ đồ nào làm nguồn yêu cầu.

**Câu hỏi.** Đồng ý rằng không có sơ đồ mới nào cần audit cho S2-F12? Nếu có sơ đồ cần xem, xin ghi tên file.

==>Đồng ý

---

## AR-5. Thứ tự khóa của các đợt sau

Thứ tự chung đã được owner duyệt (constitution 2.3.0). Cách từng lệnh của S2-F12 đi theo thứ tự đó nằm ở `data-model.md` mục 3:


| Lệnh                                                  | Khóa theo thứ tự                                                                                   |
| ------------------------------------------------------ | ----------------------------------------------------------------------------------------------------- |
| C-01`readLocked`                                       | `user_account` (share) → `student` (share)                                                           |
| Đổi vai trò                                         | `role` → `user_account` (update) → các dòng `account_role` → thu hồi phiên                     |
| Khóa tài khoản (mở rộng)                          | `role` → `user_account` (update) → các link đang mở (vô hiệu) → phiên                        |
| Hoàn tất link đặt lại mật khẩu hoặc xác nhận | `user_account` (update) → link (update)                                                              |
| Đổi phân công tòa nhà                            | `user_account` của người được phân (share) → `staff_scope` (update) → các dòng phân công |
| Rate limit                                             | advisory lock theo (policy, key), lấy**sau** các khóa dòng của bên gọi, nhả khi commit        |

**Điều kiện của lead (07 L-5):** advisory lock của rate limiter phải được đưa vào danh sách khóa chung, và không đảo thứ tự với các khóa account hay finance. A đề xuất ghi nó là **tầng cuối của phần identity**: sau `user_account` và các dòng của identity, trước mọi tầng của module khác.

**Câu hỏi.**

1. Đồng ý bảng thứ tự khóa trên?
2. Đồng ý vị trí của advisory lock rate limit?

==> (1):Đồng ý
==> (2):Đồng ý

---

## AR-6. G6 cho `rate_limit_event` (đợt S3)

Trả lời lần lượt các điểm kiến trúc sư đã nêu ở 07 AR-1 (3):


| Điểm                     | Đề xuất của A                                                                                                                                                                                               |
| -------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Cột và kiểu             | `id` uuid PK, `policy` varchar(40), `key_digest` char(64), `occurred_at` timestamptz (UTC, từ `Clock`), `consumes_allowance` boolean                                                                           |
| Băm khóa                 | HMAC-SHA-256 của khóa đã chuẩn hóa (email viết thường; IP dạng chuẩn), secret lấy từ biến môi trường. Không lưu email, IP hay token gốc (điều kiện của lead)                            |
| Uniqueness và idempotency | Không có unique trên sự kiện: mỗi lần được chấp nhận là một dòng. Chống ghi hai lần bằng cách`decide` và `record` chạy nguyên tử trong cùng một khóa (điều kiện của lead)         |
| Index                      | `(policy, key_digest, occurred_at)`, đủ để đếm trong cửa sổ trượt và tìm sự kiện mới nhất cho cooldown                                                                                          |
| Dọn dữ liệu             | Khi`decide`, xóa các dòng của đúng khóa đó cũ hơn cửa sổ của policy (24 giờ), trong cùng khóa. Không xóa gì còn nằm trong cửa sổ, nên không làm sai hạn mức. Không cần scheduler |
| Khóa và thứ tự         | `pg_advisory_xact_lock(hash64(policy, key_digest))`, vị trí như AR-5 (2)                                                                                                                                     |
| Giao dịch chấp nhận     | Sự kiện chỉ tính khi giao dịch của bên gọi commit. Rollback thì không tính và không gửi email                                                                                                     |
| Migration                  | Một changeset tạo bảng, một changeset tạo index, trong`db/changelog/platform/`. Test từ database trống và từ head của Sprint 1                                                                        |
| Extension                  | Không cần extension nào                                                                                                                                                                                      |
| Test                       | Testcontainers PostgreSQL 17. Test mốc 30 giây và 24 giờ, nhiều instance (hai datasource), khởi động lại, 20 lần chạy đua                                                                           |

**Câu hỏi.** `rate_limit_event` có qua G6 không?

==> Có

---

## AR-7. G2 cho thiết kế các đợt S4 đến S10

Chưa cần code ngay; xin kết luận hướng thiết kế để các đợt sau không phải hỏi lại.


| Đợt | Quyết định chính                                                                                                                                                                                                                                                                                                        | Nguồn     |
| ----- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------- |
| S4    | Thêm cột`user_account.temporary_password_expires_at`, có CHECK: chỉ khác null khi `must_change_password`. Email gửi sau commit, qua SMTP                                                                                                                                                                              | R-08, R-09 |
| S5    | Bảng`account_action_link`, chỉ lưu băm của secret; tối đa một link đang mở cho mỗi tài khoản và mỗi mục đích (partial unique index). Khóa tài khoản thì vô hiệu mọi link trong cùng giao dịch                                                                                                    | R-10       |
| S6    | Thêm cột`full_name_search` (chuỗi bỏ dấu do ứng dụng tính). Thay CHECK của lý do thu hồi phiên để thêm `ROLE_CHANGED` (drop rồi add)                                                                                                                                                                        | R-12       |
| S7    | Bảng`staff_scope` (có revision) và `staff_building_assignment` đặt trong module **housing**. Phân công chỉ tính nếu được tạo sau lần cấp vai Accommodation Staff hiện tại, theo PO-1 vòng 2 và BA-1 vòng 1. Có thêm bản đọc phạm vi có khóa cho các lệnh ghi, theo điều kiện của D và C | R-13       |
| S9    | Bảng`profile_evidence_file`: nội dung `bytea`, chỉ PDF, JPEG, PNG, tối đa 5 MB, mỗi phiên bản không bao giờ sửa                                                                                                                                                                                                  | R-14       |
| S10   | Bảng`google_identity`, có `UNIQUE(issuer, subject)`, không bao giờ sửa hay xóa. Bảng `oauth_authorization_request` lưu băm của `state` và `nonce`                                                                                                                                                                | R-15       |
| Chung | Trường lý do tùy chọn trong`AuditEntry`, ghi vào cột `audit_event.reason` có sẵn                                                                                                                                                                                                                                   | R-16       |

**Câu hỏi.**

1. Hướng thiết kế từng đợt có chấp nhận được không? Xin ghi các điểm cần sửa trước khi làm G6 cho từng nhóm bảng.
2. Riêng S7: đồng ý cách "chỉ tính phân công tạo sau lần cấp vai hiện tại", thay vì để identity ghi sang bảng của housing (việc đó sẽ tạo vòng phụ thuộc)?

==> (1): Có
==> (2): Có

---

## AR-8. Finding P0/P1

A chưa có bản design review riêng cho S2-F12 (khác với D có `design-review.md`). Theo A, các rủi ro lớn đã được xử lý trong thiết kế:

- vòng phụ thuộc giữa identity và student (R-02);
- race khi khóa tài khoản (R-03);
- lộ tài khoản qua phản hồi 429 (R-11);
- vòng phụ thuộc identity → housing (R-13).

**Câu hỏi.** Kiến trúc sư có muốn A viết một `design-review.md` riêng (mỗi finding kèm ví dụ phản chứng, như D đã làm) trước khi kết luận G2 không? Hoặc xin ghi các finding P0/P1 mà kiến trúc sư thấy.

==> Không cần
