# Approval record: S2-F12 question sheet, 2026-12-06

**Type:** a verbatim copy of `ask-s2-f12.md`, the question sheet for S2-F12 at the repository root, which is not committed. The user answered it and relayed it on 2026-12-06 with the message "đã chốt". The copy is in the section "Answered sheet". This record is the evidence behind every S2-F12 `approval_ref` that cites it. The answers are kept exactly as written; nobody filled in an answer for someone else.

**Numbering:** the Sprint 2 records on branch `docs/s2-f05-spec` use `01-` to `03-` and `05-`, and `04-` is reserved for the Sprint 2 design-gate file. This record is therefore `06-`, so that the branches do not collide when they merge.

**Answerers as stated:**

- **PO-1:** every answer reads "Duyệt - PO - 2026 - 12 - 06", that is, the PO on 2026-12-06. No personal name is given.
- **L-5 and L-6:** answered "tôi - A", the owner of this feature.
- **L-7:** answered "hãy ghi cho tôi vào constitution như đề xuất". It is A's instruction to draft the amendment; the lead's or owner's approval of that amendment is recorded nowhere.
- **F-2:** answered "Frontend lead xác nhận bàn giao !!!".
- **Every other answer:** no answerer is shown. The sheet addressed each part to a role: the PO, the BA, the lead, the lead with the architect, the architect, the frontend lead, B, C and D. The answers are recorded as relayed decisions, as in the earlier Sprint 2 records.

**Scope of effect:**

- **PO-1** accepts the 51 ACs of spec revision 1, user story by user story. An AC becomes `ready` only if nothing else holds it back. See [PO-1 accepted acceptance criteria](#po-1-accepted-acceptance-criteria) for the ACs that stay `blocked`, and why.
- **The constitution amendment** drafted under L-7 needs the repository owner's approval in its PR (constitution, Governance). This record does not ratify it.

## Facts checked when recording

These checks were made on 2026-12-06.

- **L-6.**
  - The checker (`tools/traceability/traceability/trace.py`) accepts BR IDs only as `^BR-[A-Z]{2,10}-\d{2,3}$`. BR-S2-ACC-01 to 07 therefore cannot be registered until the lead's pattern change (L-3 of the Sprint 2 round 1) is delivered.
  - The unregistered Auth v0.4 rules match the pattern. They are registered in the same commit as this record, with status `draft`, because no recorded decision confirms them individually: BR-AUTH-177, 178, 179, 180, 187, 192, 193, 202 and 204.
- **L-2.** The answer names Supabase. DMS itself issues temporary passwords and links, so it needs an SMTP relay that the application can call. Supabase's built-in mailer serves Supabase Auth only. Whether Supabase's SMTP settings can be reused by DMS is still to be confirmed.

## Effect

| Item | Answer (verbatim) | Effect | Still needed |
| --- | --- | --- | --- |
| PO-1 | "Duyệt - PO - 2026 - 12 - 06" for each of US-001 to US-012 | The 51 ACs of revision 1 are accepted. 38 become `ready`; 13 stay `blocked` (see below) | — |
| PO-2 | "A" | The deferred Sprint 1 ACs keep `deferred`, with the note "realized by S2-F12". AC-S1-F02-013-05, 013-06, 013-07, 013-09 and 013-11 become `superseded` by AC-S2-F12-009-01. No Sprint 1 wording changes | Applied in the registry once S2 IDs are accepted (OPEN-10) |
| PO-3 (P-01) | "(phản đối nếu có)", unchanged | No objection: an expired temporary password is refused wherever it is presented | — |
| BA-1 | "A" | Removing the Accommodation Staff role ends the account's building assignments, which stay in history. A later re-grant starts with no building. New AC 008-07 | The PO accepts 008-07 |
| L-1 | "A" | The catalog names and grants are decided: `STAFF_ACCOUNT_CREATE`, `STAFF_ROLE_CHANGE`, `STAFF_DIRECTORY_READ` (System Administrator), `STAFF_BUILDING_ASSIGN` (Accommodation Staff), and `STUDENT_PROFILE_REVIEW` moved to Accommodation Staff. They join the lead's single catalog change | Delivery of the catalog change |
| L-2 | "A, sẽ cấu hình bằng supabase" | SMTP configured from the environment; a test mail server in tests; a CVE review of any new library | Confirm that the Supabase setup gives DMS a usable SMTP relay; the sender address |
| L-3 | "A" | Evidence files are stored in PostgreSQL as immutable versions: PDF, JPEG or PNG, at most 5 MB each. The question presented this as shared with B's appeal files | B confirms it for appeal files |
| L-4 | "A" | Building assignments and the scope contract C-03 live in the housing module, which checks roles through `identity.contract` | — |
| L-5 | "tôi - A - sẽ làm, nhưng hãy cho tôi chỉ dẫn cụ thể vào 1 file riêng" | A sets up the Google OAuth clients. A step-by-step guide is given as a separate file | A's setup per environment |
| L-6 | "tôi - A- làm luôn ngay bây giờ" | BR-AUTH-177 to 180, 187, 192, 193, 202 and 204 registered as `draft` (see above); the ACs that apply them now list them | BR-S2-ACC-01 to 07 after the checker change; confirmation of the draft BRs (OPEN-14) |
| L-7 | "hãy ghi cho tôi vào constitution như đề xuất" | Constitution draft amendment 2.3.0: the global lock order with the `student` tier, and a `staff_building_assignment` tier after it | The repository owner approves the amendment in the PR |
| K-1 (P-02) | "A" | A per-account denial on a public recovery endpoint returns the common acknowledgement. Only per-address denials return 429 with `Retry-After` | — |
| K-2 | "đồng ý (đồng ý, hoặc ghi giá trị khác)" | Confirmation links last one hour, and a newer link or a new temporary password ends older ones (P-03). Each recovery endpoint allows 20 requests per address per 15 minutes, configurable. Attempts fail closed when limit state is unavailable (P-04). Counters live in shared PostgreSQL | — |
| AR-1 | "trong hôm nay (ngày dự kiến review)" | The architect plans to review on 2026-12-06 | The G2/G6 verdict |
| P-05, P-06 | "(phản đối nếu có)", unchanged | No objection: reasons are at most 1000 code points; emails are sent after commit, and a failed send never rolls back | — |
| F-1 | "A" | Required body `{"reason"}` on the existing deactivate, reactivate and password-reset endpoints. A new contract revision ships, and the frontend updates in step; a missing reason gives 400 | — |
| F-2 | "Frontend lead xác nhận bàn giao !!!" | The frontend lead accepts the handoff of new `StudentHome.room` values | — |
| X-1 to X-4 | none; B, C and D did not answer | Consumer review of C-01 to C-04 is still open | B, C, D |
| A-1, A-2, A-5, G-2 | "Đồng ý" for each | A's answers to D's questions: C-01 with the locked read; C-03 with `scopeRevision`; the `CurrentRoomProvider` javadoc per RES §1.4; student labels (C-04) | D records them in its own record |

### PO-1 accepted acceptance criteria

The PO accepted every AC of spec revision 1 (commit `d86b4cb`), user story by user story. The `approval_ref` of each AC is `backend/docs/reviews/sprint2/06-approval-record-s2-f12.md#po-1-accepted-acceptance-criteria`.

**`ready` (38):**

- 001-02, 001-03;
- 002-02, 002-03;
- 003-01, 003-03, 003-04;
- 004-01 to 004-06;
- 005-01, 005-02, 005-04, 005-05;
- 006-04;
- 007-01, 007-02;
- 008-01 to 008-06;
- 009-02, 009-03, 009-04;
- 010-01 to 010-03 (L-3 settles storage);
- 011-01 to 011-06.

**`blocked` (13), with the PO's acceptance recorded:**

- **OPEN-14** (registered BRs that are still `draft`; the checker refuses a `ready` AC that cites one):
  - 001-01 (BR-AUTH-41, 45, 202, 204);
  - 001-04 (193);
  - 002-01 (31, 32, 33, 35, 48);
  - 002-04 (65, 66);
  - 002-05 (31);
  - 003-02 (192);
  - 005-03 (187);
  - 006-01 (177);
  - 006-02 (72, 178, 179);
  - 006-03 (76, 180);
  - 012-02 (35).
- **OPEN-01 and OPEN-14:**
  - 009-01: the catalog change is not delivered, and BR-AUTH-195 is `draft`;
  - 012-01: the catalog change is not delivered, and BR-AUTH-41 is `draft`.

AC 008-07, added after this decision, is not covered.

## Answered sheet

# Câu hỏi cho S2-F12 (quản trị tài khoản và rate limit dùng chung, WBS 2.03 + S2-PLAT-RL)

Ngày lập: 2026-12-06. Người lập: nhóm backend phần 2.03 (A).

**Phiếu này là gì.** Phiếu gom mọi điều S2-F12 cần người khác trả lời, duyệt hoặc xem lại. Spec nằm ở `specs/012-s2-account-administration/spec.md` trên nhánh `docs/s2-f12-spec`, bản 1, gồm 51 AC: 46 nháp, 5 bị chặn, chưa AC nào được duyệt. Bản tiếng Anh của từng câu, có nguồn trích dẫn, nằm ở các mục "Open items and blockers", "Proposals open to objection" và "Integration contracts" của spec.

**Cách trả lời.**

- Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**, ví dụ `==> A — Nguyễn Văn A (Lead), 2026-12-07`.
- Phương án ghi **(đề xuất)** chỉ là gợi ý của A, chưa phải quyết định.
- A chép nguyên văn câu trả lời vào một biên bản trong `backend/docs/reviews/sprint2/`. A không tự điền thay và không tự tạo mã duyệt.
- AC liên quan vẫn giữ trạng thái hiện tại cho đến khi đúng người có thẩm quyền trả lời.

**Hiện trạng code (để hiểu vì sao có các câu dưới).**

- Đã có từ Sprint 1: khóa tài khoản, mở lại, quản trị viên đặt lại mật khẩu, bắt đổi mật khẩu lần đầu. Cả ba thao tác quản trị đều chưa nhận lý do.
- Chưa có:
  - tạo tài khoản nhân viên, đổi vai trò, danh bạ nhân viên;
  - liên kết Google;
  - gửi email, link đặt lại mật khẩu;
  - rate limit dùng chung. Hiện chỉ có bộ giới hạn đăng ký chạy trong bộ nhớ.
- Duyệt hồ sơ sinh viên vẫn cấp cho Housing Manager.
- Phân công tòa nhà mới chỉ có trong bảng giả `occupancy_demo.staff_building`.

---

## Việc gấp nhất

B ghi trong plan của mình rằng **hợp đồng điều kiện hợp lệ của sinh viên (C-01) là đường găng** của 2.04. Nếu chưa có hợp đồng này thì B không làm được phần nộp đơn. D cũng cần nó để xếp phòng. Muốn A làm C-01 trước, cần 3 việc:


| Việc                                                                     | Ai   | Mục |
| ------------------------------------------------------------------------- | ---- | ---- |
| Duyệt AC 009-02 và 009-03                                               | PO   | PO-1 |
| Xác nhận dạng của C-01                                                | B, D | X-1  |
| Ghi bậc khóa`student` vào constitution (đã quyết ở vòng 4 của D) | Lead | L-7  |

Việc thứ hai làm được sớm là module rate limit (US-011). Việc này cần PO duyệt, lead và kiến trúc sư chốt tham số (K-2), và kiến trúc sư duyệt bảng (AR-1).

## Tóm tắt


| #                | Câu hỏi                                                              | Người trả lời      | Đang chặn                       | Mức          |
| ---------------- | ---------------------------------------------------------------------- | ---------------------- | --------------------------------- | ------------- |
| PO-1             | Duyệt các AC, theo từng user story                                  | PO                     | Mọi đợt code                   | **Cao**       |
| X-1              | Dạng hợp đồng điều kiện hợp lệ (C-01)                         | B, D                   | Đường găng của B             | **Cao**       |
| L-1              | Danh mục quyền mới và chuyển quyền duyệt hồ sơ                | Lead + A + PO          | 009-01, 012-01                    | **Cao, gấp** |
| L-2              | Hạ tầng gửi email                                                   | Lead, vận hành       | Mọi luồng có email             | **Cao**       |
| L-4              | Đặt dữ liệu phân tòa nhà ở module nào                         | Lead, kiến trúc sư  | US-008, hợp đồng phạm vi C-03 | **Cao**       |
| F-1              | Đổi hợp đồng HTTP đã chốt: thêm lý do                        | Frontend lead (+ lead) | 003-01, 009-01                    | **Cao**       |
| L-3              | Lưu file minh chứng ở đâu, giới hạn thế nào                   | Lead                   | 010-01 đến 010-03; B            | Vừa          |
| K-1              | Phản hồi khi bị giới hạn ở endpoint công khai                   | Lead, kiến trúc sư  | 004-01, 005-01                    | Vừa          |
| K-2              | Tham số kỹ thuật của rate limit và link xác nhận                | Lead, kiến trúc sư  | 004-05, 004-06, 011-05            | Vừa          |
| L-7              | Thứ tự khóa: bậc`student` và bậc phân công tòa nhà           | Lead                   | 009-03, 008-06                    | Vừa          |
| BA-1             | Phân công tòa nhà khi người đó bị gỡ vai Accommodation Staff | BA                     | Edge case US-008                  | Vừa          |
| PO-2             | Xử lý các AC Sprint 1 bị ảnh hưởng                              | PO                     | 009-01, registry                  | Vừa          |
| X-2, X-3, X-4    | File minh chứng, phạm vi tòa nhà, nhãn sinh viên                 | B, C, D                | Các hợp đồng tương ứng     | Vừa          |
| L-5              | Cấu hình Google OAuth                                                | Lead, vận hành       | US-006                            | Thấp         |
| L-6              | Đăng ký BR vào registry                                            | Lead                   | Áp registry                      | Thấp         |
| AR-1             | Lịch review gate G2/G6                                                | Kiến trúc sư        | Mọi thay đổi schema            | Vừa          |
| PO-3, P-05, P-06 | Ba đề xuất nhỏ, chỉ ghi nếu phản đối                          | PO, kiến trúc sư    | Không chặn                      | Thấp         |
| A-tự            | Câu D hỏi A: chính bạn (A) trả lời                               | A                      | Phiếu của D                     | Vừa          |

---

## Phần 1. PO

### PO-1. Duyệt AC theo từng user story

**Bối cảnh.** Một AC chỉ được `ready` khi PO duyệt riêng AC đó. Để đỡ phải ghi 51 dòng, PO có thể duyệt cả một user story, hoặc ghi rõ AC nào cần sửa. Những AC đang bị chặn vẫn duyệt được nội dung; chúng chỉ được code khi hết chặn.


| User story | Nội dung                                                                                                                                                                                                                                                                             | Số AC |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------ |
| US-001     | System Administrator tạo tài khoản nhân viên. Mật khẩu tạm được trả về một lần và gửi qua email, hết hạn sau đúng 1 giờ, bắt đổi khi đăng nhập                                                                                                            | 4      |
| US-002     | Đổi vai trò nhân viên kèm lý do. Đổi thật thì đăng xuất mọi phiên của người đó; luôn còn ít nhất một System Administrator đang hoạt động                                                                                                                | 5      |
| US-003     | Khóa, mở lại, đặt lại mật khẩu bắt buộc có lý do. Mật khẩu đặt lại được gửi email và hết hạn sau 1 giờ. Khóa tài khoản thì mọi link đang chờ mất hiệu lực, kể cả khi mở lại                                                                    | 4      |
| US-004     | Xin cấp lại mật khẩu tạm từ trang đăng nhập. DMS gửi link xác nhận hộp thư trước, chỉ cấp mật khẩu mới khi đã xác nhận. Tối thiểu 30 giây giữa hai lần, tối đa 5 lần trong 24 giờ trượt. Mọi trường hợp đều nhận cùng một câu trả lời | 6      |
| US-005     | Forgot password bằng link dùng một lần, hết hạn sau 1 giờ. Đặt xong thì đăng xuất mọi phiên. Hạn mức riêng, không dùng chung với US-004                                                                                                                          | 5      |
| US-006     | Liên kết Google từ phiên đang đăng nhập, rồi đăng nhập bằng Google với cùng điều kiện như đăng nhập mật khẩu. Không ghép theo email, không gỡ liên kết                                                                                                  | 4      |
| US-007     | Danh bạ nhân viên chỉ dành cho System Administrator. Lọc mọi cột trừ ID, không phân biệt hoa thường và dấu tiếng Việt                                                                                                                                               | 2      |
| US-008     | Accommodation Staff phân hoặc gỡ tòa nhà cho đồng nghiệp, không cho chính mình, kèm lý do. Có hiệu lực ngay ở request kế tiếp, không đăng xuất                                                                                                                 | 6      |
| US-009     | Chuyển việc duyệt hồ sơ sang Accommodation Staff; cung cấp điều kiện hợp lệ và nhãn sinh viên cho module khác                                                                                                                                                          | 4      |
| US-010     | Sinh viên lưu file minh chứng trên hồ sơ; 2.04 đọc đúng phiên bản tại một thời điểm (đang chờ L-3)                                                                                                                                                                 | 3      |
| US-011     | Module rate limit dùng chung ở platform: nguyên tử, đúng mốc 30 giây và 24 giờ, các chính sách tách biệt                                                                                                                                                               | 6      |
| US-012     | Mỗi thao tác chỉ cấp cho đúng vai trò; ghi audit mọi thao tác ghi, không lộ mật khẩu hay link                                                                                                                                                                            | 2      |

==> US-001: Duyệt - PO - 2026 - 12 - 06
==> US-002: Duyệt - PO - 2026 - 12 - 06
==> US-003: Duyệt - PO - 2026 - 12 - 06
==> US-004:Duyệt - PO - 2026 - 12 - 06
==> US-005:Duyệt - PO - 2026 - 12 - 06
==> US-006:Duyệt - PO - 2026 - 12 - 06
==> US-007:Duyệt - PO - 2026 - 12 - 06
==> US-008:Duyệt - PO - 2026 - 12 - 06
==> US-009:Duyệt - PO - 2026 - 12 - 06
==> US-010:Duyệt - PO - 2026 - 12 - 06
==> US-011:Duyệt - PO - 2026 - 12 - 06
==> US-012:Duyệt - PO - 2026 - 12 - 06

### PO-2. Xử lý các AC Sprint 1 bị ảnh hưởng

**Bối cảnh.** Một số AC Sprint 1 đang `deferred` và sẽ được S2-F12 thực hiện:

- tạo nhân viên và đổi vai trò: AC-S1-F02-007-01, 007-02, 007-05, 007-06;
- link đặt lại mật khẩu: AC-S1-F02-012-06;
- liên kết và đăng nhập Google: AC-S1-F02-006-06, các AC của US-S1-F02-002, AC-S1-F02-014-01 và 014-02.

Ngoài ra năm AC đã `implemented` ghi Housing Manager là người duyệt hồ sơ: AC-S1-F02-013-05, 013-06, 013-07, 013-09, 013-11.

- **A (đề xuất).**
  - Các AC `deferred` giữ nguyên trạng thái, kèm ghi chú "được thực hiện bởi S2-F12".
  - Năm AC về Housing Manager chuyển sang `superseded`, thay bằng AC-S2-F12-009-01.
  - Không sửa nội dung AC cũ. Đây cũng là cách đã làm với D.
- **B.** Chuyển tất cả, kể cả các AC `deferred`, sang `superseded`.
- **C.** Không liên kết gì.

==>A

### PO-3. Mật khẩu tạm đã hết hạn khi đổi mật khẩu (chỉ ghi nếu phản đối)

**Ví dụ.** X đăng nhập bằng mật khẩu tạm lúc 59 phút, rồi đến phút 61 mới bấm đổi mật khẩu. Mật khẩu tạm lúc này đã hết hạn.

**Đề xuất (P-01).** Từ chối mật khẩu tạm đã hết hạn ở mọi nơi, kể cả ô "mật khẩu hiện tại" khi đổi mật khẩu. X xin cấp lại theo US-004.

==> (phản đối nếu có)

---

## Phần 2. BA

### BA-1. Phân công tòa nhà khi người đó bị gỡ vai Accommodation Staff

**Bối cảnh.** BSP không nói gì về trường hợp này. System Administrator gỡ vai Accommodation Staff khỏi Y, trong khi Y đang được phân tòa A và B.

**Ví dụ.** Ba tháng sau Y được cấp lại vai đó. Lúc này Y có tự có lại quyền ở tòa A và B không?

- **A (đề xuất).** Khi gỡ vai, các phân công của Y kết thúc hiệu lực và được giữ lại trong lịch sử. Khi được cấp lại vai, Y bắt đầu không có tòa nào; Accommodation Staff phải phân lại, kèm lý do. Cách này an toàn hơn vì quyền cũ không tự quay lại.
- **B.** Giữ nguyên phân công. Chúng không có tác dụng khi Y không có vai, và tự có hiệu lực lại khi Y được cấp lại vai.

==>A

---

## Phần 3. Lead

### L-1. Danh mục quyền (gộp vào lần sửa L-4 đang làm hôm nay)

**Bối cảnh.** `identity.contract.Operation` chưa có quyền cho các thao tác mới, và quyền duyệt hồ sơ `STUDENT_PROFILE_REVIEW` vẫn cấp cho Housing Manager. Lead đã hẹn gộp danh mục quyền của B, C, D trong hôm nay, nên nên gộp luôn phần của A.

Tên gợi ý:


| Quyền                   | Cấp cho                                             |
| ------------------------ | ---------------------------------------------------- |
| `STAFF_ACCOUNT_CREATE`   | System Administrator                                 |
| `STAFF_ROLE_CHANGE`      | System Administrator                                 |
| `STAFF_DIRECTORY_READ`   | System Administrator                                 |
| `STAFF_BUILDING_ASSIGN`  | Accommodation Staff                                  |
| `STUDENT_PROFILE_REVIEW` | Chuyển từ Housing Manager sang Accommodation Staff |

Liên kết Google và các luồng khôi phục tài khoản là tự phục vụ hoặc công khai, nên không cần quyền.

- **A (đề xuất).** Gộp như bảng trên vào lần sửa L-4.
- **B.** Đổi tên hoặc cách cấp. Xin ghi rõ.

==>A

### L-2. Hạ tầng gửi email

**Bối cảnh.** Backend chưa có thư viện, cấu hình hay bảng nào để gửi email. 2.03 cần gửi mật khẩu tạm, link xác nhận và link đặt lại mật khẩu. Không được dùng bản giả trong production.

- **A (đề xuất).** Gửi qua SMTP, cấu hình host, cổng, tài khoản, mật khẩu và địa chỉ người gửi bằng biến môi trường. Test dùng một mail server chạy trong container. Thư viện mới cần review CVE. Vận hành chọn nhà cung cấp SMTP.
- **B.** Dùng API của một dịch vụ email. Cách này phải thêm SDK của dịch vụ đó.

Xin ghi thêm: nhà cung cấp, địa chỉ người gửi, ai giữ mật khẩu SMTP.

==>A, sẽ cấu hình bằng supabase

### L-3. Lưu file minh chứng hồ sơ (dùng chung với file kháng nghị của B)

**Bối cảnh.** 2.04 cần sinh viên lưu file minh chứng trên hồ sơ, giữ đủ các phiên bản. B cũng đang chờ quyết định lưu file cho kháng nghị (OPEN-07 của B).

- **A (đề xuất).**
  - Lưu file trong PostgreSQL, mỗi phiên bản là một dòng không bao giờ sửa. Cách này nằm chung giao dịch và chung bản sao lưu với dữ liệu khác.
  - Giới hạn: chỉ PDF, JPEG, PNG; tối đa 5 MB mỗi file.
- **B.** Object storage tương thích S3. Cách này cần thêm hạ tầng.
- **C.** Thư mục trên ổ đĩa của server. Không an toàn khi chạy nhiều instance.

Xin ghi thêm loại file và dung lượng tối đa nếu khác.

==>A

### L-4. Đặt dữ liệu phân tòa nhà ở module nào

**Bối cảnh.** Phân công tòa nhà gắn với tòa nhà (của housing) và với tài khoản nhân viên (của identity). Module identity không được phụ thuộc housing, vì housing đã phụ thuộc identity; làm vậy sẽ tạo vòng. Các module dùng phạm vi (accommodation, finance, occupancy) đều đã phụ thuộc `housing.contract`.

- **A (đề xuất).** Đặt trong module housing. Housing công bố hợp đồng phạm vi (C-03), và kiểm tra vai trò qua `identity.contract`.
- **B.** Tạo một module mới chỉ cho phân công tòa nhà.

==>A

### L-5. Cấu hình Google OAuth

Cần một OAuth client của Google cho từng môi trường, các redirect URI, và chỗ giữ client secret. Test dùng bộ kiểm token thay thế chỉ trong phạm vi test.

==> tôi - A - sẽ làm, nhưng hãy cho tôi chỉ dẫn cụ thể vào 1 file riêng

### L-6. Đăng ký BR vào registry

Sau khi `trace.py` nhận mã Sprint 2 (L-3 ở vòng 1, hẹn hôm nay), cần đăng ký:

- BR-S2-ACC-01 đến 07;
- các rule Auth v0.4 mà S2-F12 áp dụng nhưng chưa có trong registry: BR-AUTH-177 đến 180, 187, 192, 193, 202, 204.

Hiện spec chỉ trích các rule này theo vị trí trong tài liệu.

==>  tôi - A- làm luôn ngay bây giờ

### L-7. Thứ tự khóa

- **Bậc `student`** (đã quyết ở vòng 4 của D): cần ghi vào constitution §V để A làm bản đọc điều kiện hợp lệ có khóa.
- **Bậc phân công tòa nhà (đề xuất).** Lệnh đổi phân công khóa `user_account` của người được phân bằng FOR SHARE, rồi mới khóa các dòng phân công. Như vậy lệnh này và lệnh đổi vai trò (đang khóa `role` rồi `user_account` FOR UPDATE) phải chờ nhau.

==> hãy ghi cho tôi vào constitution như đề xuất

---

## Phần 4. Lead và kiến trúc sư

### K-1. Phản hồi khi bị giới hạn ở endpoint công khai

**Bối cảnh.** BA yêu cầu câu trả lời công khai không được tiết lộ tài khoản có tồn tại hay không. Nhưng nếu giới hạn theo tài khoản trả 429, kẻ xấu gửi 6 lần cho một email là biết email đó có tài khoản.

- **A (đề xuất, P-02).** Khi bị chặn theo tài khoản, vẫn trả đúng câu trả lời chung và không làm gì thêm. Chỉ giới hạn theo địa chỉ IP mới trả 429 kèm `Retry-After`.
- **B.** Đếm cả email không tồn tại, theo bản băm của email đã chuẩn hóa, rồi trả 429 cho mọi email như nhau. Cách này phải lưu số đếm cho cả email lạ.

==> A

### K-2. Tham số kỹ thuật


| Tham số                                                          | Đề xuất                                                                                                       |
| ----------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| Hạn của link xác nhận cấp lại mật khẩu tạm (P-03)        | 1 giờ. Link mới hoặc mật khẩu tạm mới làm các link xác nhận cũ của tài khoản đó mất hiệu lực |
| Giới hạn theo IP cho mỗi endpoint khôi phục                  | 20 request mỗi IP trong 15 phút, cấu hình được                                                            |
| Khi không đọc hoặc ghi được trạng thái giới hạn (P-04) | Từ chối, không có tác dụng phụ (fail closed)                                                              |
| Nhiều instance                                                   | Bộ đếm lưu trong PostgreSQL dùng chung, khóa theo khóa giới hạn, nên đúng khi chạy nhiều instance  |

==> đồng ý (đồng ý, hoặc ghi giá trị khác)

---

## Phần 5. Kiến trúc sư

### AR-1. Lịch review gate G2/G6

S2-F12 thêm hoặc đổi các bảng sau:

- hạn của mật khẩu tạm;
- link tài khoản: link đặt lại và link xác nhận;
- sự kiện rate limit;
- liên kết Google;
- phân công tòa nhà;
- phiên bản file minh chứng;
- lý do trong audit cho thao tác thành công;
- một lý do thu hồi phiên mới cho lệnh đổi vai trò.

A sẽ gửi `data-model.md` khi lập plan.

==> trong hôm nay (ngày dự kiến review)

### P-05 và P-06 (chỉ ghi nếu phản đối)

- **P-05.** Lý do không được trống và dài tối đa 1000 ký tự Unicode, giống B và D.
- **P-06.** Email chỉ được gửi sau khi giao dịch nghiệp vụ đã commit. Gửi lỗi thì ghi lại, không lộ bí mật, và không hoàn tác thao tác.

==> (phản đối nếu có)

---

## Phần 6. Frontend lead

### F-1. Đổi các hợp đồng HTTP đã chốt

**Bối cảnh.** Ba endpoint `POST /api/accounts/{id}/deactivate`, `/reactivate` và `/password-reset` đã được thống nhất (AGREED) và hiện không có body. BA bắt buộc có lý do cho cả ba. Endpoint duyệt hồ sơ giữ nguyên đường dẫn, nhưng chỉ Accommodation Staff được gọi.

- **A (đề xuất).** Thêm body bắt buộc `{"reason"}` vào chính ba endpoint đó, phát hành bản hợp đồng mới, và frontend cập nhật cùng lúc. Request không có lý do sẽ nhận lỗi 400.
- **B.** Làm endpoint mới song song, rồi bỏ endpoint cũ khi frontend đã chuyển. Trong thời gian song song, endpoint cũ vẫn cho thao tác không có lý do, tức là trái quyết định của BA.

==> A

### F-2. Giá trị mới cho `StudentHome.room`

Ở vòng 4 của D, A đã chọn mở rộng enum `[UNASSIGNED]`, ví dụ thêm `ASSIGNED` và `UPCOMING`, qua một thay đổi có review. Xin frontend lead xác nhận sẽ nhận bàn giao này.

==> Frontend lead xác nhận bàn giao !!!

---

## Phần 7. B, C, D xem lại hợp đồng (bên dùng)

### X-1. Điều kiện hợp lệ của sinh viên (C-01): B và D

**Dạng đề xuất.** Với một account id, module của bạn nhận được:

- trạng thái tài khoản: Active hoặc Inactive;
- hồ sơ đã được duyệt hay chưa;
- tình trạng học tập: STUDYING, ON_LEAVE, GRADUATED, WITHDRAWN hoặc trống.

Không có trường hồ sơ nào khác. Tài khoản không tồn tại hoặc là tài khoản nhân viên được báo là "không phải sinh viên". Có thêm một bản đọc có khóa trong giao dịch của bên gọi: khóa `user_account` rồi `student` bằng FOR SHARE (DR-39). Hợp đồng đặt trong `student.contract`.

==> B:
==> D:

### X-2. File minh chứng tại một thời điểm (C-02): B

**Dạng đề xuất.** Với một sinh viên và một thời điểm, trả về đúng các phiên bản file đang hiện hành tại thời điểm đó, kèm mã tham chiếu và thời điểm tải lên. Chỉ được gọi khi Accommodation Staff đang xét đơn trong phạm vi của mình.

==> B:

### X-3. Phạm vi tòa nhà (C-03): D, C

**Dạng đề xuất.** Với một nhân viên, trả về tập tòa nhà được phân và một `scopeRevision` thay đổi sau mỗi lần sửa. Bên dùng đọc lại ở mỗi request.

==> D:
==> C:

### X-4. Nhãn sinh viên (C-04): D, C

**Dạng đề xuất.** Với một tập account id, trả về mã sinh viên và họ tên của từng sinh viên; id nào không phải sinh viên thì được đánh dấu "không xác định". Không trả trường nào khác.

Riêng C: hợp đồng này đã đủ thay cho `BillingSubjectFactsPort` v1 chưa, hay C cần thêm trường mức độ bao phủ (Coverage)?

==> D:
==> C:

---

## Phần 8. Câu D đã hỏi A (bạn là A, tự trả lời)

Các câu này nằm trong phiếu `ask-s2-f14.md` của D và chưa được trả lời. Spec S2-F12 đã có phương án cho từng câu; nếu bạn đồng ý thì chỉ cần ghi "Đồng ý". Câu trả lời sẽ được chuyển cho D.


| Câu của D                                        | Phương án trong S2-F12                                                 |
| -------------------------------------------------- | ------------------------------------------------------------------------- |
| A-1`StudentEligibility`                            | C-01 như X-1, có bản đọc có khóa. Làm đầu tiên                 |
| A-2 Phạm vi tòa nhà kèm`scopeRevision`         | C-03 như X-3; nơi đặt chờ L-4                                        |
| A-5 Javadoc`CurrentRoomProvider`                   | Sửa theo RES §1.4: sinh viên ở quá hạn vẫn đang có phòng (C-10) |
| G-2 Mã SV và họ tên cho màn hình nhân viên | C-04 như X-4                                                             |

==> A-1: Đồng ý
==> A-2: Đồng ý
==> A-5: Đồng ý
==> G-2: Đồng ý
