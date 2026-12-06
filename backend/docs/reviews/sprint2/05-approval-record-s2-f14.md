# Approval record: S2-F14 round 4, the consolidated question sheet, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f14.md`, the consolidated question sheet for S2-F14 at the repository root, which is not committed. The user answered it and relayed it on 2026-12-06 with the message "đã chốt". The copy is in the section "Answered sheet". This record is the evidence behind every S2-F14 `approval_ref` that cites it. The answers are kept exactly as written; D filled in none of them.

**Numbering:** `04-` is reserved for the Sprint 2 design-gate file that the lead creates ([01](01-approval-record-s2-f05.md) L-6). This record is therefore `05-`.

**Approver as stated:**

- The sheet asked for a name, role and date with each answer. No answer carries them.
- The answer to N-1 is "PO (lead), 2026-12-05". It names the person who answered records 01 to 03 by role only: the lead, acting as PO. No personal name is given.
- The sheet addressed each part to a role: part 1 to the PO, part 2 to the BA, part 3 to the lead and the frontend lead, part 4 to the architect, parts 5 to 7 to A, B and C, part 8 to the earlier answerers, and part 9 to the person authorized to lock sources. The relay does not show who answered which part. Answers in the parts addressed to A, B and C are recorded as relayed decisions, as B-2, B-3 and B-6 were in record 01. Each producer's next contract revision must still state them.

**Scope of effect:**

- **PO-1 (1)** accepts six acceptance criteria of spec revision 8, one by one. They become `ready` with the `approval_ref` given under [PO-1 accepted acceptance criteria](#po-1-accepted-acceptance-criteria). The Sprint 1 precedent for a relayed per-AC acceptance without a name is `../sprint1/06-approval-record-s1-f04.md`, whose items 1 to 7 carry no name.
- **PO-1 (2)** defers the review of the other ten draft ACs to their delivery slices, so they stay `draft`.
- **AR-1** is the architect's G2/G6 verdict on the design. It is recorded under [AR-1 design gate verdict](#ar-1-design-gate-verdict). The lead copies it into `04-design-gate.md` once that file exists.
- No other answer accepts an AC.

## Facts checked when recording

These checks were made on 2026-12-06, after `git fetch`. At that time `origin/main` was at `46dca7e` (2026-12-04).

- **K-1.** The answer is "PO đã review và khóa nguồn". This record takes it as the PO's review of records 01, 02 and 03. However, `docs/traceability/source-lock.json` has no entry for any of the three records, either on branch `docs/s2-f05-spec` or on `origin/main`. The lock takes effect when the authorized human commits it to `source-lock.json`. An agent never runs `trace.py lock`. This record also needs that review and lock.
- **L-18.** The answer gives "trong hôm nay" (2026-12-06) for all seven deliveries. None of them is on `origin/main` yet:
  - `trace.py` still accepts only `US-S1`, `AC-S1` and `TC-S1` IDs;
  - `backend/docs/reviews/sprint2/` holds no `04-design-gate.md`.

## Effect

| Item | Answer (verbatim) | Effect | Still needed |
| --- | --- | --- | --- |
| PO-1 (1) | "Đồng ý" for each of 004-01, 004-02, 004-03, 008-01, 008-02 and 009-03 | The six ACs become `ready` (see below) | The registry entry waits for the checker patch (L-3) and the lock of records 01 to 03 and this one |
| PO-1 (2) | "A" | The other ten draft ACs (001-09, 001-10, 002-02, 002-03, 002-05, 003-03, 005-01, 005-03, 006-06, 009-05) are reviewed with their slices (S3, S4) and stay `draft` | PO review when S3 and S4 start |
| G-4 | "A" | A reversed assignment stays in the student's own list with a reversed status. New AC 008-04. The `status` of S-1 and S-2 gains `REVERSED` in a later revision of the frozen contract, when S6 ships | Frontend lead reviews that contract revision |
| P-10, P-11 | "không phản đối, đồng ý (phản đối nếu có)" | Both proposals are accepted as written | — |
| G-1 | "A" | Staff mark a clearance review item as reviewed, with an optional note. The item is resolved and kept. New AC 006-08. `clearance_review_item` already has `resolved_at`, `resolved_by` and `resolution_note` | The answer does not choose between a new operation and an existing one. The lead decides (OPEN-24), urgently, because the catalog change L-4 is due the same day |
| DR-39 | "A" | A's eligibility read takes `user_account FOR SHARE`, then `student FOR SHARE`, inside the caller's transaction. A's deactivation and enrollment writes take the same rows `FOR UPDATE`. The global lock order gains a `student` tier right after `user_account` | A offers the locked read with A-1 (unanswered); B's claim uses it; the lead writes the tier into constitution §V (R-01) |
| L-14 | "A" | Student endpoints S-1 to S-4 are frozen as drafted (HTTP v1) | The answer does not show whether the lead, the frontend lead or both gave it |
| L-15 | C-14 "Đồng ý"; C-17 "Đồng ý" | The designs of `TransactionKeyLock` (platform) and `RoomDirectoryQuery` (housing) are accepted | The lead reviews the code at merge |
| L-16 | "A" | S1 merges as soon as it is complete, without waiting for S3 | — |
| L-17 | C-06, C-16, G-5 and the lock order: each "Đồng ý" | The designs of `RoomCapacityLock` and the scheduler are accepted. D writes the housing inventory contract that the occupancy switch needs (C-18). The full global lock order is accepted, with the `student` tier and with `assignment_outcome_sequence` last | — |
| L-18 | "trong hôm nay" for L-3, L-4, R-01, L-6, L-10, L-11 and L-12 | Expected on 2026-12-06 | Delivery; none is on `origin/main` yet (see above) |
| AR-1 (1) | "Đã xem và Đồng ý" | G6 passes for `cancellation_request` | — |
| AR-1 (2) | "Đã xem và Đồng ý" | G2 passes for design review r7, the data model and the plan's contracts (see below) | — |
| DM-10 | "A" | A new status `REVERSED` marks an assignment whose creating event was reversed. It is excluded, as CANCELLED is, from capacity, the exclusion constraint, occupancy and the Inactive guard | — |
| G-3 | "A" | A skip record is a snapshot taken at allocation and is not kept fresh | — |
| A-1 | none; the placeholder is unchanged | Unanswered: OPEN-13 stays open | A |
| A-2 | none; the placeholder is unchanged | Unanswered: OPEN-02 stays open, so every staff endpoint stays blocked | A |
| A-3 | "A" | A adds the new `StudentHome.room` values through a reviewed change with a frontend handoff. D keeps the provider off until then | A's delivery (OPEN-11) |
| A-4 | "A" | D drafts both 2.08 interfaces: the outcome feed shape (C-11) and the audit scope check (C-15). A places them in 2.08's `contract` package and reviews them | D's draft; A's review (OPEN-23) |
| A-5 | none; the placeholder is unchanged | Unanswered | A |
| G-2 | none | Unanswered | A |
| B-1 | "A" | B declares `AssignmentOverlapProbe` in `application.contract` and D implements it | B's contract r2 |
| B-4, B-5 | "Xác nhận" for each | D's answers to CQ-5 and CQ-4 are confirmed | B's contract r2 |
| B-2, B-3, B-6 and r2 | none; the placeholder is unchanged | B's own confirmation and the r2 date are still missing | B |
| R-18 | none; the placeholder is unchanged | Unanswered | B |
| C-1 | "A" | Billing guard. Every residency write of D takes C's billing guard through C's port, after the per-student key and D's rows. That covers check-in, continuation, transfer, checkout, correction and reversal. C's issuance takes the same guard before reading D's facts, and must not lock D's rows. OPEN-15 is decided | C publishes the guard port in its handoff (R-10) |
| C-2 | "A" | `stayId` is the id of the `residency_stay` row (DM-5) | C's handoff |
| C-3 | "Đồng ý" | D implements `finance.contract.ResidencyFactsPort` and calls `FinancialReadinessQuery` | C's handoff |
| C-4 | "Đồng ý" | The feed opened to D also carries a readiness change that follows a FINAL clearance. D raises one review item, and no side reopens the clearance | C's handoff |
| C-6 | "Đồng ý"; no date given | C agrees to open the cursor feed to D, to state the BA-9 categories, and to keep events (or answer "cursor expired") before any cleanup | Delivery date |
| C-5 | none; the placeholder is unchanged | Unanswered | C |
| N-1 | "PO (lead), 2026-12-05" | The answerer of records 01 to 03 is named by role only | — |
| K-1 | "PO đã review và khóa nguồn" | The PO's review of records 01 to 03 is recorded. The lock is not in the repository | The authorized human commits the lock |
| Proposals not needing an answer | "(phản đối nếu có)", unchanged | No objection to R-03, R-06, R-10, R-14, R-11, P-01, P-06, P-07 or P-09 | — |

### PO-1 accepted acceptance criteria

The six ACs below are accepted. Each answer is "Đồng ý" under PO-1 (1) in the answered sheet, against the text of spec revision 8 at commit `62f1fe8`. Their `approval_ref` is `backend/docs/reviews/sprint2/05-approval-record-s2-f14.md#po-1-accepted-acceptance-criteria`.

| AC | Title in spec revision 8 |
| --- | --- |
| AC-S2-F14-004-01 | Accept one reasoned Pending request per assignment |
| AC-S2-F14-004-02 | Accept requests only against the student's own pre-arrival assignment |
| AC-S2-F14-004-03 | Let the student withdraw a Pending request |
| AC-S2-F14-008-01 | Return only the signed-in student's assignments and requests |
| AC-S2-F14-008-02 | Hide other students' assignments |
| AC-S2-F14-009-03 | Audit every write |

Changing the text of any of these ACs needs a new PO decision.

### AR-1 design gate verdict

The answers are "(1): Đã xem và Đồng ý" and "(2): Đã xem và Đồng ý". They cover:

1. **G6 for `cancellation_request`**, the schema of slice S1 (`specs/014-s2-allocation-residency/data-model.md`, sections 1 and 7).
2. **G2 for the design**: `design-review.md` r7, `data-model.md` and the contracts in `plan.md` (commit `62f1fe8`). The sheet named these points within it:
   - DR-07, the room lock (C-06);
   - DR-30, one outcome per approval (P-09);
   - DR-38, the reversal order (P-10);
   - DR-39, the eligibility lock;
   - P-01 and P-06;
   - R-11, the parts of ERD v1 that S2-F14 supersedes.

The verdict is relayed with no name. The S3 to S6 schema groups still get the G6 re-check that `design-gate.md` lists before their first changeset.

## Answered sheet

# Mọi câu hỏi còn mở của S2-F14 (xếp phòng và lưu trú, WBS 2.05)

Ngày lập: 2026-12-06. Người lập: nhóm backend phần 2.05 (D).

**Phiếu này là gì.** Phiếu gom vào một chỗ mọi việc S2-F14 còn chờ người khác trả lời, duyệt hoặc bàn giao. Nó thay cho các phần "chưa trả lời" của hai phiếu trước (`ask-s2-f05.md` và `ask-s2-f05-r2.md`). Câu nào đã được trả lời ở vòng 1 đến vòng 3 thì không hỏi lại. Bản tiếng Anh, kèm nguồn trích dẫn và test đề xuất, nằm trong `specs/014-s2-allocation-residency/`:

- `lead-handoff.md`;
- `plan.md` mục 10 và 11;
- `design-review.md` mục 4e và 8;
- thư mục `contracts/`.

**Hiện trạng.**

- Spec bản 8 có 56 AC: 16 nháp và 40 bị chặn. Chưa có AC nào được duyệt.
- Chưa có dòng code hay migration nào.
- PO đã ký biên bản 01 và 02 ngày 05/12. Chữ ký đó chỉ xác nhận các câu trả lời, không duyệt AC nào.

**Cách trả lời.**

- Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**, ví dụ `==> A — Nguyễn Văn A (BA), 2026-12-07`.
- Với việc đã quyết nhưng chưa làm, chỉ cần ghi ngày dự kiến bàn giao.
- Phương án ghi **(đề xuất)** chỉ là gợi ý của D, chưa phải quyết định.
- D chép nguyên văn câu trả lời vào biên bản tiếp theo trong `backend/docs/reviews/sprint2/`. D không tự điền thay và không tự tạo mã duyệt.
- AC liên quan vẫn bị chặn cho đến khi đúng người có thẩm quyền trả lời.

---

## Đường tới đợt code đầu tiên (S1)

Đợt S1 gồm: sinh viên gửi và rút yêu cầu hủy chỗ, xem chỗ ở của mình, và audit. Đây là phần duy nhất làm được mà không phải chờ B, C hay A. Muốn bắt đầu code S1 cần đủ 5 việc dưới đây; xin ưu tiên trả lời trước.


| Việc                                                      | Ai                   | Mục     |
| ---------------------------------------------------------- | -------------------- | -------- |
| Duyệt 6 AC của S1                                        | PO                   | PO-1     |
| Duyệt thiết kế bảng`cancellation_request`              | Kiến trúc sư      | AR-1 (1) |
| Chốt 4 endpoint cho sinh viên                            | Lead + frontend lead | L-14     |
| Review khóa theo sinh viên và hàm đọc nhãn phòng   | Lead                 | L-15     |
| Merge S1 khi xong, hay giữ lại đến khi có xếp phòng | Lead                 | L-16     |

## Tóm tắt


| #              | Câu hỏi                                                                  | Người trả lời        | Đang chặn                                                        | Mức          |
| -------------- | -------------------------------------------------------------------------- | ------------------------ | ------------------------------------------------------------------ | ------------- |
| PO-1           | Duyệt từng AC: 6 AC của S1 ngay, 10 AC nháp còn lại khi nào         | PO                       | Mọi đợt code                                                    | **Cao**       |
| AR-1           | Kết luận gate G2/G6: bảng của S1 trước, rồi toàn bộ thiết kế    | Kiến trúc sư          | Mọi thay đổi schema                                             | **Cao**       |
| L-14           | Chốt 4 endpoint cho sinh viên (S-1 đến S-4)                            | Lead + frontend lead     | S1                                                                 | **Cao**       |
| L-15           | Review`TransactionKeyLock` (platform) và `RoomDirectoryQuery` (housing)   | Lead                     | S1                                                                 | **Cao**       |
| L-18           | Ngày bàn giao 7 việc đã quyết nhưng chưa làm                      | Lead                     | Registry, mọi endpoint nhân viên, migration đầu tiên của S3 | **Cao**       |
| A-2            | Phạm vi tòa nhà của Accommodation Staff                                | A                        | Mọi endpoint nhân viên                                          | **Cao**       |
| A-1            | Hợp đồng điều kiện hợp lệ của sinh viên                          | A                        | Xếp phòng                                                        | **Cao**       |
| DR-39          | Tài khoản bị khóa đúng lúc đang xếp phòng                        | A + lead, hoặc BA       | Xếp phòng; claim của B                                          | **Cao**       |
| B-1            | Đảo chiều hàm kiểm tra trùng lịch                                   | B                        | Xếp phòng                                                        | **Cao**       |
| G-1            | Nhân viên đóng "mục cần xem lại" sau clearance thế nào            | BA, PO                   | 006-07; danh mục quyền đang gộp                                | Vừa,**gấp** |
| L-16           | Merge S1 khi xong hay giữ đến S3                                        | Lead                     | Thời điểm merge S1                                              | Vừa          |
| L-17           | Review thiết kế khóa phòng, scheduler và hợp đồng danh mục phòng | Lead + kiến trúc sư   | S3, S5, S7                                                         | Vừa          |
| DM-10          | Cách ghi một chỗ ở bị hủy bỏ do ghi nhầm                           | Kiến trúc sư          | S6                                                                 | Vừa          |
| C-1            | Chống lệch hóa đơn khi dữ liệu lưu trú bị sửa                   | C + D + lead             | 007-02                                                             | Vừa          |
| C-2            | Định danh`stayId`                                                        | C                        | Clearance, dữ liệu tính tiền                                   | Vừa          |
| C-3, C-4, C-6  | Xác nhận chiều hợp đồng và giao hàng đợi sự kiện cho D         | C                        | Clearance (S5)                                                     | Vừa          |
| A-4            | Hợp đồng giữa 2.08 và D                                               | A + D + lead             | 009-04, 009-06                                                     | Vừa          |
| A-3            | Đổi hợp đồng`StudentHome.room`                                        | A + frontend lead        | 008-03                                                             | Vừa          |
| G-4            | Sinh viên có thấy chỗ ở đã bị hủy bỏ do ghi nhầm không         | PO                       | S6                                                                 | Thấp         |
| G-3            | Lý do bỏ qua ứng viên có thể cũ                                     | Kiến trúc sư          | Không chặn                                                       | Thấp         |
| G-2            | Mã SV và họ tên trong màn hình nhân viên                           | A                        | Endpoint nhân viên                                               | Thấp         |
| A-5            | Sửa javadoc`CurrentRoomProvider`                                          | A                        | 008-03                                                             | Thấp         |
| B-4, B-5, R-18 | Xác nhận hai câu trả lời và sửa tham chiếu cũ                     | B                        | Không chặn                                                       | Thấp         |
| C-5            | Regex BR trong E01                                                         | C                        | Không chặn                                                       | Thấp         |
| P-10, P-11     | Hai đề xuất mới, chỉ ghi nếu phản đối                             | PO, A                    | Không chặn                                                       | Thấp         |
| N-1            | Tên người đã trả lời các vòng trước                             | Người đã trả lời   | Mã tham chiếu duyệt                                             | Thấp         |
| K-1            | Khóa biên bản 01, 02, 03                                                | Người có thẩm quyền | Áp registry                                                       | Vừa          |

---

## Phần 1. PO

### PO-1. Duyệt từng AC của spec bản 8

**Bối cảnh.** Theo constitution, một AC chỉ được đánh dấu `ready` khi PO duyệt riêng AC đó. Spec bản 8 có 16 AC nháp và 40 AC bị chặn. Các AC bị chặn chưa cần duyệt; khi nào gỡ chặn, nhóm sẽ gửi lại.

**(1) Sáu AC của đợt S1.** Xin duyệt trước để bắt đầu code.


| AC     | Nội dung tóm tắt                                                                                                                                                                                                                                               |
| ------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 004-01 | Sinh viên gửi yêu cầu hủy trên chỗ ở Allocated của mình, lý do bắt buộc. Mỗi chỗ ở chỉ có một yêu cầu đang chờ. Gửi yêu cầu không làm đổi chỗ ở và giữ chỗ.                                                                    |
| 004-02 | Với chỗ ở của người khác, hệ thống trả lời như thể chỗ đó không tồn tại. Chỗ ở đã nhận phòng, đã hủy hoặc đã trả phòng thì bị từ chối; người đang ở muốn rời đi thì làm thủ tục trả phòng.                      |
| 004-03 | Sinh viên rút được yêu cầu đang chờ. Yêu cầu chuyển sang Withdrawn và vẫn được giữ lại. Sau đó không ai quyết định được trên yêu cầu này nữa.                                                                                    |
| 008-01 | Sinh viên xem được mọi chỗ ở của mình, cả sắp tới và đã qua, cả khi phòng đã ngừng dùng. Mỗi chỗ có phòng, ngày ở và kết quả yêu cầu hủy. Chỗ sắp tới có đánh dấu "sắp tới". Không thấy dữ liệu của người khác. |
| 008-02 | Hỏi mã chỗ ở của người khác thì nhận câu trả lời như với mã không tồn tại.                                                                                                                                                                     |
| 009-03 | Mọi thao tác ghi có đúng một dòng audit trong cùng giao dịch. Thao tác bị từ chối không đổi dữ liệu và chỉ để lại một dòng audit REJECTED.                                                                                               |

==> 004-01: Đồng ý
==> 004-02: Đồng ý
==> 004-03: Đồng ý
==> 008-01: Đồng ý
==> 008-02: Đồng ý
==> 009-03: Đồng ý

**(2) Mười AC nháp còn lại.** Đây là quy tắc của các lệnh đang bị chặn (xếp phòng, nhận phòng, chuyển phòng…). Chúng chỉ được code cùng các lệnh đó.


| AC     | Nội dung tóm tắt                                                                               |
| ------ | ------------------------------------------------------------------------------------------------- |
| 001-09 | Một sinh viên không có hai chỗ ở trùng thời gian                                          |
| 001-10 | Xếp phòng thất bại thì không để lại gì, trừ dòng audit REJECTED                       |
| 002-02 | Nhận phòng lặp lại với cùng dữ liệu thì báo "đã xong" và không ghi gì              |
| 002-03 | Không cho nhận phòng khi có yêu cầu hủy đang chờ                                         |
| 002-05 | Không cho nhận phòng ngoài khoảng giữ chỗ                                                  |
| 003-03 | Chỉ chuyển phòng được khi đang ở (CheckedIn)                                              |
| 005-01 | Chỗ không ai đến nhận được giải phóng tại mốc cắt và đưa vào danh sách xem xét |
| 005-03 | Phòng ngừng dùng, phí hoặc ngày kết thúc đã qua không tự đóng kỳ ở                |
| 006-06 | Trả phòng không có nghĩa là đã thanh toán                                                |
| 009-05 | Chốt chặn Inactive của Sprint 1 vẫn đúng khi có dữ liệu chỗ ở thật                    |

- **A (đề xuất).** Duyệt cùng đợt của chúng (S3, S4), khi các lệnh liên quan được gỡ chặn.
- **B.** Duyệt ngay bây giờ.

==> A

### G-4. Sinh viên có thấy chỗ ở đã bị hủy bỏ do ghi nhầm không?

**Bối cảnh.** BA-10 cho phép hủy bỏ một lần chuyển phòng ghi nhầm. Khi đó chỗ ở mà lần chuyển đã tạo ra mất hiệu lực. D đề xuất đánh dấu nó bằng trạng thái mới `REVERSED` (xem DM-10).

**Ví dụ.** Nhân viên chuyển nhầm X từ phòng R1 sang R2, rồi hủy bỏ lần chuyển đó. Trong mục "chỗ ở của tôi", X có còn thấy dòng R2 không?

- **A (đề xuất).** Có, kèm trạng thái "đã hủy bỏ do ghi nhầm". Sinh viên có thể đã thấy dòng R2 trước đó; nếu nó biến mất thì dễ gây thắc mắc.
- **B.** Không. Dòng đó chưa bao giờ có hiệu lực thật; audit vẫn giữ lại.

==>A

### P-10 và P-11. Hai đề xuất mới (chỉ ghi nếu phản đối)

- **P-10 (PO, kiến trúc sư).** Chỉ hủy bỏ được một sự kiện khi không có sự kiện nào sau nó phụ thuộc vào nó; nhân viên phải hủy bỏ sự kiện sau trước. Ví dụ: X chuyển từ R1 sang R2 rồi trả phòng ở R2. Muốn hủy bỏ lần chuyển phòng thì trước hết phải hủy bỏ lần trả phòng. Một lần duyệt hủy chỗ bị hủy bỏ thì yêu cầu hủy vẫn giữ quyết định cũ và được nối với lần hủy bỏ.
- **P-11 (A, PO).** Khi 2.08 hỏi một dòng audit lưu trú có thuộc phạm vi của nhân viên không, D trả lời "có" nếu ít nhất một phòng liên quan nằm trong phạm vi tòa nhà của nhân viên đó. Ví dụ: lần chuyển phòng từ tòa A sang tòa B hiện trong lịch sử của cả nhân viên tòa A lẫn nhân viên tòa B.

==> không phản đối, đồng ý (phản đối nếu có)

---

## Phần 2. BA

### G-1. Nhân viên đóng "mục cần xem lại" sau clearance thế nào?

**Bối cảnh.** BA-4 (vòng 1) đã chốt: clearance đã xong thì giữ nguyên; nếu sau đó Finance ghi thêm khoản nợ hợp lệ, hệ thống tạo một mục cần xem lại trong danh sách việc của nhân viên. AC 006-07 chỉ nói mục đó xuất hiện, chưa nói nó được đóng thế nào. Nếu không đóng được, danh sách sẽ dài mãi.

**Lý do gấp.** Lead đang gộp danh mục quyền (L-4). Nếu chọn A thì cần thêm quyền ngay trong lần gộp này.

- **A (đề xuất).** Nhân viên đánh dấu "đã xem", có thể kèm ghi chú. Mục chuyển sang đã xử lý và vẫn được lưu lại. Phương án này cần thêm một AC và một quyền mới (hoặc lead cho dùng một quyền có sẵn).
- **B.** Mục tự đóng khi Finance báo sinh viên đã hết nợ (qua hàng đợi sự kiện ở C-6). Nhân viên chỉ xem. Không cần quyền mới.
- **C.** Mục không bao giờ đóng; danh sách chỉ lọc theo thời gian.

==> A

### DR-39. Tài khoản bị khóa đúng lúc đang xếp phòng (A + lead, hoặc BA)

**Bối cảnh.** BA-5 (vòng 1) đã chốt: không xếp phòng cho tài khoản Inactive (AC 001-12). Hiện điều kiện hợp lệ được đọc mà không khóa gì. Vì vậy lệnh xếp phòng và lệnh khóa tài khoản không chờ nhau.

**Ví dụ.** Nhân viên xếp phòng cho X. D đọc thấy tài khoản X đang Active. Cùng lúc quản trị viên khóa tài khoản X và lưu xong trước. Lệnh xếp phòng vẫn lưu thành công, nên X bị khóa mà vẫn có chỗ. Lệnh claim đơn của B gặp đúng lỗi này, và việc đổi tình trạng học tập cũng vậy.

- **A (đề xuất).** Hàm đọc điều kiện hợp lệ của A (A-1) khóa dòng trong giao dịch của bên gọi: `user_account` FOR SHARE, rồi `student` FOR SHARE. Lệnh khóa tài khoản và lệnh đổi tình trạng học tập của A khóa đúng hai dòng đó bằng FOR UPDATE. Lead thêm bậc `student` vào thứ tự khóa chung, ngay sau `user_account`.
- **B.** BA chấp nhận rủi ro này. Khi đó BA cần nói rõ trường hợp này hiện ở danh sách nào, vì danh sách hiện có chỉ liệt kê sinh viên không còn STUDYING, không liệt kê tài khoản Inactive. AC 001-12 cũng phải sửa từ "từ chối" thành "từ chối, hoặc đưa vào danh sách xem xét".

==>A

---

## Phần 3. Lead (và frontend lead)

### L-14. Chốt 4 endpoint cho sinh viên (lead + frontend lead)

**Bối cảnh.** `architecture.md` yêu cầu chốt DTO của từng endpoint với frontend lead trước khi ship. Bản nháp v1 nằm ở `contracts/http-api.md` mục 3 và `contracts/accommodation-api.yaml`.


| #   | Endpoint                                                                                | Kết quả                                                                                                                                                                                                          |
| --- | --------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| S-1 | `GET /api/me/room-assignments`                                                          | 200, danh sách chỗ ở của mình. Phân trang:`page` từ 0, `size` mặc định 20, tối đa 100. Sắp xếp theo `startDate` hoặc `createdAt`, mặc định `startDate,desc`; khi bằng nhau thì xếp theo `id`. |
| S-2 | `GET /api/me/room-assignments/{assignmentId}`                                           | 200 với một chỗ ở. Mã của người khác hoặc mã không tồn tại đều trả 404                                                                                                                            |
| S-3 | `POST /api/me/room-assignments/{assignmentId}/cancellation-requests`, body `{"reason"}` | 201. Lý do không được trống và dài tối đa 1000 ký tự                                                                                                                                                   |
| S-4 | `POST /api/me/cancellation-requests/{requestId}/withdraw`                               | 200, yêu cầu chuyển sang WITHDRAWN                                                                                                                                                                              |

Các quy tắc chung không đổi so với hiện tại:

- cookie `access_token` và `refresh_token`;
- CSRF qua `X-XSRF-TOKEN`;
- envelope `ApiResponse` và `ApiErrorResponse`;
- trường lạ trong body bị từ chối.

Thứ tự kiểm tra là 401, rồi 403, rồi 400, rồi 404, rồi 409. Mã lỗi mới:

- `CANCELLATION_REQUEST_PENDING`;
- `ASSIGNMENT_STATE_CONFLICT`;
- `CANCELLATION_REQUEST_STATE_CONFLICT`.

Các endpoint cũ, kể cả `GET /api/me/home`, không đổi.

- **A (đề xuất).** Chốt như bản nháp v1.
- **B.** Sửa. Xin ghi rõ chỗ cần sửa.

==>A

### L-15. Review hai hợp đồng D viết trong module dùng chung, cần cho S1

**Bối cảnh.** Theo L-13 (vòng 3), feature nào cần thay đổi trong module dùng chung thì tự làm, và lead review.

- **C-14 `TransactionKeyLock` (platform).** Khóa theo sinh viên: `pg_advisory_xact_lock` trên mã băm của namespace `student-residency` và UUID sinh viên. Hàm chỉ chạy được trong một giao dịch đang mở. B và D dùng chung khóa này. Ở S1, lệnh gửi và lệnh rút yêu cầu hủy lấy khóa này, để không chạy chồng với lệnh duyệt hủy hay nhận phòng của nhân viên.
- **C-17 `RoomDirectoryQuery` (housing).** Nhận một tập mã phòng và trả về nhãn tòa nhà và nhãn phòng, kể cả của phòng đã ngừng dùng. Không trả sức chứa hay giá. Lý do: accommodation không được truy vấn thẳng bảng của housing.

==> C-14: Đồng ý
==> C-17:Đồng ý

### L-16. Merge S1 khi xong, hay giữ lại đến khi có xếp phòng (S3)?

**Bối cảnh.** Trước S3 hệ thống chưa tạo chỗ ở nào, nên các endpoint của S1 chỉ trả danh sách rỗng.

- **A (đề xuất).** Merge khi xong. Frontend có API thật để ghép sớm, và đợt merge sau nhỏ hơn.
- **B.** Giữ lại, merge cùng S3.

==> A

### L-17. Review thiết kế cho các đợt sau (không gấp cho S1)

- **C-06 `RoomCapacityLock` (housing, cần từ S3).** Khóa `building` và `room_type` bằng FOR SHARE, rồi khóa `room` bằng FOR UPDATE, mỗi bậc theo id tăng dần. Sau khi khóa xong thì đọc lại dữ liệu phòng. Nhờ vậy lệnh xếp phòng và việc Housing Manager đóng phòng phải chờ nhau (DR-07). Kiến trúc sư cũng review ở G6.
- **C-16 scheduler (platform, cần cho S5).** `SchedulingConfig` chỉ bật khi `dms.scheduling.enabled=true`, và tắt trong test. Job của D đọc hàng đợi của C mỗi phút. Không thêm thư viện mới.
- **G-5 hợp đồng danh mục phòng (housing, cần cho S7).** Muốn chuyển occupancy sang dữ liệu thật thì cần thêm một hợp đồng housing về danh mục phòng; hợp đồng này chưa được thiết kế. Theo L-13 thì D viết nó. Xin lead xác nhận phần này nằm trong việc của D.
- **Thứ tự khóa chung đầy đủ (R-01).** `role` → `user_account` → (`student`, nếu DR-39 chọn A) → `finance_request` → `intake` → `application` → `building` → `room_type` → `room` → khóa theo sinh viên → các dòng của D → các bậc finance của C → publication fence → `assignment_outcome_sequence`. Bậc cuối là bộ đếm của hàng đợi kết quả, khóa sau cùng để kết quả được đọc đúng thứ tự commit.

==> C-06: Đồng ý
==> C-16: Đồng ý
==> G-5: Đồng ý
==> Thứ tự khóa: Đồng ý

### L-18. Ngày bàn giao các việc đã quyết nhưng chưa làm

Các việc dưới đây đã được chốt ở vòng 1 và vòng 2, nhưng chưa ai làm. Xin ghi ngày dự kiến cho từng việc.


| #    | Việc                                                                                                                    | Đang chặn                            |
| ---- | ------------------------------------------------------------------------------------------------------------------------ | -------------------------------------- |
| L-3  | Sửa`trace.py` để nhận mã Sprint 2                                                                                   | Áp registry cho mọi feature Sprint 2 |
| L-4  | Gộp danh mục quyền của B, C, D trong một lần sửa                                                                  | Mọi endpoint nhân viên              |
| R-01 | Sửa constitution §V theo thứ tự khóa chung (xem L-17)                                                               | Code của mọi lệnh                   |
| L-6  | Tạo`backend/docs/reviews/sprint2/04-design-gate.md` và chép dòng S2-F14 từ `design-gate.md` vào                    | Ghi kết quả gate                     |
| L-10 | Master changelog:`application/` chạy trước `accommodation/`                                                           | Migration đầu tiên của S3          |
| L-11 | Changeset`btree_gist` trong `platform/`                                                                                  | Ràng buộc chống trùng lịch (S3)   |
| L-12 | Một chính sách chung về thời gian chờ khóa và thử lại. Trong lúc chờ, D không tự đặt`lock_timeout` (G-6) | Mã lỗi khi tranh chấp               |

==> L-3:trong hôm nay
==> L-4:  trong hôm nay
==> R-01: trong hôm nay
==> L-6: trong hôm nay
==> L-10: trong hôm nay
==> L-11: trong hôm nay
==> L-12: trong hôm nay

---

## Phần 4. Kiến trúc sư

### AR-1. Kết luận gate G2/G6

**Bối cảnh.** Ở vòng 1, câu trả lời cho AR-1 là "trong ngày hôm nay" (05/12), nhưng chưa có kết luận nào được ghi lại. Một AI tự review không đóng được finding. Xin kết luận theo thứ tự:

1. **G6 cho bảng `cancellation_request`** (S1). Xem `data-model.md` mục 1 và 7. Bảng có chỉ mục unique một phần để mỗi chỗ ở chỉ có một yêu cầu PENDING, các ràng buộc CHECK cho trạng thái, và theo mẫu `profile_correction_request` có sẵn.
2. **G2 cho `design-review.md` r7, `data-model.md` và các hợp đồng trong `plan.md`**, đặc biệt là:
   - DR-07: khóa phòng (C-06);
   - DR-30: một lần duyệt hủy chỉ ghi một kết quả (P-09);
   - DR-38: thứ tự hủy bỏ (P-10);
   - DR-39 (Phần 2);
   - P-01: thời điểm lưu theo UTC với độ chính xác micro giây, khoảng thời gian dạng nửa mở;
   - P-06: lý do dài tối đa 1000 ký tự;
   - R-11: các phần của ERD v1 bị S2-F14 thay thế.

==> (1): Đã xem và Đồng ý
==> (2): Đã xem và Đồng ý

### DM-10. Cách ghi một chỗ ở bị hủy bỏ do ghi nhầm

**Bối cảnh.** BA-10 cho phép hủy bỏ một lần hủy chỗ, chuyển phòng hoặc nhận phòng nối tiếp bị ghi nhầm. Hủy bỏ một lần chuyển phòng phải làm mất hiệu lực chỗ ở mà lần chuyển đã tạo ra. Ràng buộc hiện tại không cho đổi chỗ ở đó sang CANCELLED, vì nó đã có `stay_id` và `checked_in_at`.

- **A (đề xuất).** Thêm trạng thái `REVERSED`, chỉ dùng cho chỗ ở mà sự kiện tạo ra nó đã bị hủy bỏ. Trạng thái này không được tính vào sức chứa, ràng buộc chống trùng, occupancy hay chốt chặn Inactive, giống như CANCELLED.
- **B.** Không thêm trạng thái. Nới ràng buộc để chỗ ở này được đổi sang CANCELLED với loại hủy là "hủy bỏ". Khi đó CANCELLED mang hai nghĩa, nên màn hình và báo cáo phải tự phân biệt.

==> A

### G-3. Lý do bỏ qua ứng viên có thể đã cũ

**Bối cảnh.** Khi xếp phòng, D ghi lý do bỏ qua từng ứng viên xếp trên. Lý do được đọc sau khi khóa phòng, nhưng không khóa theo từng ứng viên đó.

**Ví dụ.** Ứng viên hạng 1 là P, bị bỏ qua vì đang có một chỗ ở trùng thời gian. Cùng lúc đó chỗ ở trùng của P bị hủy. Dòng lý do ghi "trùng lịch", nhưng ngay sau đó điều này không còn đúng. Phòng vẫn không bao giờ bị xếp quá sức chứa.

- **A (đề xuất).** Chấp nhận. Dòng lý do là ảnh chụp tại thời điểm xếp phòng.
- **B.** Khóa theo sinh viên cho mọi ứng viên xếp trên. Cách này chậm hơn và phải giữ nhiều khóa cùng lúc.

==> A

---

## Phần 5. A (2.03 và 2.08)

### A-1. Hợp đồng điều kiện hợp lệ của sinh viên (`StudentEligibility`)

B và D đều cần biết ba điều: tài khoản Active, hồ sơ đã duyệt, và tình trạng học tập. Nếu DR-39 chọn A, hàm này phải đọc có khóa (xem Phần 2). Hiện chưa có đề xuất nào trên các nhánh.

==> (A xác nhận sẽ cung cấp, dạng hàm và ngày dự kiến)

### A-2. Phạm vi tòa nhà của Accommodation Staff, kèm `scopeRevision`

D cần đọc danh sách tòa nhà của nhân viên ở mỗi request. C cần `scopeRevision` cho clearance. Hiện chỉ có bảng giả `occupancy_demo.staff_building`. Chưa có hợp đồng này thì mọi endpoint nhân viên của D đều bị chặn, kể cả những endpoint phục vụ AC nháp. D không được dùng bản giả trong production.

==> (A xác nhận sẽ cung cấp và ngày dự kiến)

### A-3. Đổi hợp đồng `StudentHome.room`

**Bối cảnh.** Enum đã thống nhất hiện chỉ có `[UNASSIGNED]`. Nếu D bật provider phòng hiện tại, `ReadHomeHandler` sẽ trả `"ASSIGNED"` và vi phạm hợp đồng. D sẽ không bật provider cho đến khi A sửa hợp đồng.

- **A (đề xuất).** A thêm giá trị mới (ví dụ `ASSIGNED`, `UPCOMING`) qua một thay đổi có review và bàn giao cho frontend.
- **B.** Giữ `UNASSIGNED` đến hết Sprint 2; D không bật provider.

==>A

### A-4. Hợp đồng giữa 2.08 và D (OPEN-23)

L-9 (vòng 2) đã chốt: 2.08 làm màn xem audit lưu trú, còn D cung cấp hàm kiểm tra phạm vi. L-7 đã chốt: bên dùng khai báo interface trong package `contract` của mình. Còn thiếu:

- (a) dạng của hàng đợi kết quả của D mà 2.08 đọc để gửi thông báo (C-11);
- (b) interface kiểm tra phạm vi audit (C-15), theo quy tắc ở P-11.

Hai phương án:

- **A (đề xuất).** D soạn bản nháp cả hai interface. A đặt chúng vào package `contract` của 2.08 và review.
- **B.** A tự soạn, D review.

==>A

### A-5. Sửa javadoc của `CurrentRoomProvider`

Javadoc hiện dẫn ERD v1 §8 "covering today". Theo cách hiểu đó, sinh viên ở quá ngày kết thúc dự kiến bị coi là không có phòng. D đề xuất định nghĩa theo RES §1.4: sinh viên ở quá hạn vẫn đang có phòng.

==> (A xác nhận)

### G-2. Mã sinh viên và họ tên trong màn hình nhân viên

Danh sách xếp phòng, yêu cầu hủy và clearance của nhân viên cần hiện mã sinh viên và họ tên. D không được đọc bảng của A.

- **A (đề xuất).** A thêm vào hợp đồng đọc sinh viên (cùng đợt với A-1) một hàm nhận danh sách account id và trả mã sinh viên kèm họ tên.
- **B.** DTO của nhân viên chỉ có account id. Frontend tự gọi endpoint của A để lấy tên.

==>

---

## Phần 6. B (2.04)

### B-1. Đảo chiều `hasOverlappingAssignment` (hợp đồng r1 §6)

Hiện hàm này nằm trong `accommodation.contract` và do `application` gọi. Trong khi đó `accommodation` lại gọi `application.contract`, nên hai module phụ thuộc vòng vào nhau, trái quy tắc L-7.

- **A (đề xuất).** B khai báo `AssignmentOverlapProbe` trong `application.contract`, D cài đặt nó.
- **B.** Cách khác không tạo vòng. Xin ghi rõ.

==>A

### B-4 và B-5. Xác nhận hai câu trả lời của D

- **B-4 (CQ-5).** Trạng thái được tính là trùng là Allocated và CheckedIn, theo khoảng giữ chỗ của BA-1. Chỗ CheckedIn được tính đến hết ngày kết thúc dự kiến.
- **B-5 (CQ-4).** D coi `preferences` là văn bản tự do, chỉ để tham khảo. Nếu B muốn có cấu trúc thì D không phản đối.

==> B-4: Xác nhận
==> B-5: Xác nhận

### B-2, B-3, B-6 và hợp đồng r2

Vòng 1 đã có câu trả lời cho ba mục này:

- B-2: `claim` đọc `Clock` sau khi khóa;
- B-3: dùng chung khóa theo sinh viên của platform;
- B-6: từ chối tài khoản Inactive.

Nhưng đó là câu trả lời do người khác chuyển lại, không phải của chính B. Xin B xác nhận và phát hành hợp đồng `allocation-queue.md` bản r2 với các thay đổi này. Nếu DR-39 chọn A, `claim` của B cũng phải đọc điều kiện hợp lệ có khóa.

==> (B xác nhận và ngày phát hành r2)

### R-18. Sửa tham chiếu cũ trong tài liệu của B

- `allocation-queue.md` dòng 3, 6 và 104: đổi "D, S2-F05" thành "D, S2-F14"; đổi đường dẫn `specs/012-…` thành `specs/014-s2-allocation-residency/spec.md`; ghi "AC-S2-F14-004-05".
- `specs/013-s2-applications/spec.md`, OPEN-11: đã có câu trả lời ở L-1 (vòng 2).
- `data-model.md` của B: đổi "D's DR-01" thành "DR-02".

==> (B xác nhận)

---

## Phần 7. C (2.06)

### C-1. Chống lệch hóa đơn khi dữ liệu lưu trú bị sửa cùng lúc

**Ví dụ.** Finance phát hành hóa đơn tháng 11 cho X, đọc được 30 đêm ở. Cùng lúc đó nhân viên sửa ngày trả phòng của X thành 20/11 và lưu xong trước khi hóa đơn được lưu.

- **A.** Làm theo đề xuất của C: mọi lệnh ghi lưu trú của D đều lấy billing guard của C qua port, nên hai việc chạy lần lượt.
- **B.** Dựa trên revision: C lưu revision dữ liệu lưu trú đã dùng cho từng hóa đơn và tự biến bản sửa đến muộn thành điều chỉnh.

D nghiêng về A, vì thứ tự khóa chung đã được chốt và cách này dễ chứng minh là đúng.

==> A

### C-2. Định danh `stayId`

- **A (đề xuất, mới).** `stayId` là id của một dòng `residency_stay`. Dòng này giữ nguyên qua các lần chuyển phòng và nhận phòng nối tiếp, và giữ cả revision lẫn clearance của kỳ ở.
- **B (đề xuất cũ).** `stayId` là id của chỗ ở đầu tiên trong chuỗi.
- **C.** C đề xuất cách khác.

==> A

### C-3, C-4 và C-6. Xác nhận chiều hợp đồng và giao hàng đợi sự kiện cho D

- **C-3.** D cài đặt `finance.contract.ResidencyFactsPort` và gọi `FinancialReadinessQuery`. D bỏ hướng cũ (C-09 và C-10 trong spec bản 2).
- **C-4.** Hàng đợi sự kiện mở cho D (C-6, vòng 3) có cả sự kiện "readiness thay đổi" xảy ra sau khi clearance đã FINAL. Khi nhận sự kiện này, D tạo một mục cần xem lại; không bên nào tự mở lại clearance.
- **C-6, phần C phải làm.**
  - Mở hàng đợi theo con trỏ cho D.
  - Ghi trong handoff rằng kết quả readiness có đủ ba loại lý do của BA-9: còn nợ, còn khoản cuối kỳ chưa tính, dữ liệu tài chính chưa đủ.
  - Trước khi bật việc dọn dữ liệu (chưa làm trong Sprint 2), C phải giữ sự kiện cho đến khi mọi bên nhận đã đọc, hoặc trả lời "con trỏ đã hết hạn".

==> C-3: Đồng ý
==> C-4: Đồng ý
==> C-6 (ngày giao hàng đợi):Đồng ý

### C-5. Regex BR trong E01

Công thức `BR-S2-(PAY|NOT)` thiếu `APP` và `ACC`. L-3 đã chốt regex đầy đủ: `BR-S2-(ACC|APP|PAY|NOT)-\d{2,3}`. Xin C cập nhật E01 cho khớp.

==> (C xác nhận)

---

## Phần 8. Người đã trả lời các vòng trước

### N-1. Tên người trả lời

Các câu trả lời trong biên bản 01, 02 và 03 chỉ có vai trò và ngày, không có tên. Ví dụ vòng 3 ghi "PO (lead), 2026-12-05". Nếu bổ sung được tên thì mã tham chiếu duyệt sẽ đầy đủ hơn.

==> PO (lead), 2026-12-05

## Phần 9. Người có thẩm quyền khóa nguồn

### K-1. Review và khóa biên bản 01, 02, 03

Ba file sau phải được review và khóa trong `docs/traceability/source-lock.json` trước khi áp `registry-delta.json`:

- `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md`;
- `02-approval-record-s2-f14.md`;
- `03-approval-record-s2-f14.md`.

Agent không bao giờ chạy `trace.py lock`.

==> PO đã review và khóa nguồn

---

## Đề xuất của D không cần trả lời (chỉ ghi nếu phản đối)


| #                      | Đề xuất                                                                                                                                                                                                   | Người nên xem          |
| ---------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------- |
| R-03                   | `RoomCapacityLock` chỉ khóa building và room_type ở mức chia sẻ, nên xếp phòng vào các phòng khác nhau trong cùng tòa không phải chờ nhau                                                  | Lead, kiến trúc sư     |
| R-06                   | Hàng đợi kết quả dùng bộ đếm không có lỗ, khóa sau cùng trong giao dịch, để bên đọc không bao giờ bỏ sót một kết quả đã commit                                                  | Kiến trúc sư, A (2.08) |
| R-10                   | Lệnh của nhân viên không gửi`version`. Đúng/sai được kiểm tra theo trạng thái hiện tại sau khi khóa, nhờ đó nhận phòng lặp lại báo "đã xong" thay vì báo xung đột (AC 002-02) | Lead, frontend lead       |
| R-14                   | Lỗi của module khác được đổi sang mã lỗi của D, để API của D không đổi khi bên kia đổi tên mã. Bên cung cấp không phản hồi thì trả`409 ALLOCATION_HELD`                         | Lead, frontend lead       |
| R-11                   | Test dịch chuyển thời gian dùng`Clock.fixed` cho từng lớp test. Nếu cần một clock đổi được theo múi giờ thì thêm vào phần hỗ trợ test dùng chung, có lead review                     | Lead                      |
| P-01, P-06, P-07, P-09 | Đã gửi ở vòng 2 và chưa có ai phản đối; nhắc lại để kiến trúc sư xác nhận ở AR-1                                                                                                        | Kiến trúc sư           |

==> (phản đối nếu có)
