# Approval record: A's answers to the five Sprint 3 question sheets, 2026-12-30

**Type:** answers relayed by the user (A, owner of WBS 3.01 to 3.05 under [record S3-01](01-approval-record-s3.md)) in chat on 2026-12-30, after the agents' speckit loops wrote five question sheets (`ask-s3-f19.md` to `ask-s3-f23.md`, untracked at the repository root). The user's message, verbatim:

> "Trả lời: tôi đồng ý tất cả phương án đề xuất trong các file md này"

("Answer: I agree to every recommended option in these md files").

**Who answers.** The sheets address A in A's own role and as the delegate of the lead, PO, BA and architect for Sprint 3 (S3-01). Nothing here is an AI agent's approval: the options were written by agents, and the decision is A's.

**Questions without a recommended option.** Four questions offered no single recommendation (S3-F20 Q-10, S3-F21 PO-1, S3-F22 Q-13, S3-F23 Q-14). The agent asked them again in chat; the user's answers, verbatim:

| Question | Answer |
| --- | --- |
| As PO/lead, which Sprint 3 ACs become `ready` (G4)? 114 ACs: F19 20, F20 27, F21 25, F22 23, F23 19, as amended by the recommended options. AC-S3-F20-004-04 stays `blocked` on OPEN-F20-1. | "Tất cả AC (Recommended)" |
| Is the design gate G2 not applicable to S3-F19 to S3-F23 (no BA diagram input, no business change; any index changeset still gets G6 in its PR)? | "Không áp dụng (Recommended)" |

## Effect

- **Specs:** every clarification recorded as "pending A's confirmation" in `specs/019`–`023` is confirmed as written.
- **G4 PASS** for S3-F19 to S3-F23. Every AC in the five proposed registry deltas becomes `ready` with this record as its `approval_ref`, except AC-S3-F20-004-04, which stays `blocked` on OPEN-F20-1.
- **G2:** not applicable to the five features. A Liquibase changeset in any of them still needs its own G6 verdict.
- **Staging (S3-F23):** the recommended options apply.
  - Render (paid instance) plus Neon Launch, about USD 27 a month, for 24/7 availability (Q-01).
  - The existing Heroku deployment stays during Sprint 3, as a separate environment (Q-02). Dropping it is decided after staging has run for 7 days.
  - A creates the accounts and sets the secrets.
- **Early technical tasks** marked "may start early" may proceed.
- **AC-S1-F01-010-02:** marked `superseded` only where the S3-F23 sheet recommends it.
- **Review and merge:** A reviews each Sprint 3 PR (G9); agents never approve their own work.

## The five sheets, as answered

Each sheet is copied unchanged below, with A's answer after each `==>`. Each original heading is moved down two levels.

### Sheet S3-F19 (3.01 Code review and refactoring)

### Câu hỏi cho S3-F19 (3.01 Code Review & Refactoring)

Ngày lập: 2026-12-30. Người lập: agent, cho A (chủ 3.01 theo biên bản S3-01, PR #291).
Ghi câu trả lời sau `==>`. Mỗi câu một dòng: phương án (A/B/…), "đồng ý", hoặc "không" kèm lý do.

#### Tình hình

- Bộ spec ở nhánh `docs/s3-f19-code-review-refactor`, thư mục `specs/019-s3-code-review-refactor/`: 5 US, 20 AC (tất cả `draft`), 32 task. Chưa có code.
- Review thật trên `main` `dd1c2590`: SpotBugs 0 lỗi (nhưng có 50 mục loại trừ), ESLint 0/0, trace validate PASS. Phát hiện chính:
  - CI backend không chạy trên `main` (chỉ chạy trên PR), mà `main` thì tự deploy.
  - Frontend có 3 critical + 2 high CVE trong dev dependency (`vitest` 3, `jsdom` 26); CI frontend không quét CVE.
  - Code SHA-256 lặp ở 16 class Finance; hàm parse UUID lặp ở 11 controller Finance; múi giờ `Asia/Ho_Chi_Minh` viết cứng ở 18 class.
  - 35 PR `t3/` (10WH, #177–#241) chưa ai review.
- Mọi câu trả lời dưới đây đang được ghi tạm trong spec là "draft, pending A's confirmation" (C-1 đến C-12). Phần chỉ viết tài liệu (review log) được làm trước theo S3-01.

---

#### 1. A với vai trò lead / PO

**C-1.** "Zero code defects" nghĩa là gì? (A) Đạt cả 6 cổng: `./mvnw verify` xanh + SpotBugs 0; lint 0 lỗi 0 cảnh báo; không còn CVE HIGH/CRITICAL có bản sửa; trace strict PASS; không nới cổng nào; review log không còn lỗi High/Critical mở (Medium/Low được để lại nếu có lý do và người chịu trách nhiệm). (B) Chỉ cần CI xanh. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-2.** Xử lý 35 PR `t3/` thế nào? (A) 3.01 review hết; chỉ merge PR không đổi hành vi, không đổi schema (25 PR, trong đó #238 auth và #178 CSV có điều kiện); PR đổi giao diện/hành vi (#177, #188, #189, #228) sang 3.02; PR thêm index/changeset (#184–#187, #234) sang 3.04 kèm G6; #235 (Caddy) sang 3.05. (B) Gộp hết vào 3.01. (C) Đóng hết. **Đề xuất: A.** Chi tiết từng PR: `research.md` mục R-04.
==> Đồng ý phương án đề xuất.

**C-4.** Phạm vi refactor (3.01 chỉ có 2 điểm)? (A) Chỉ các mục AC-003-02 đến 003-07: gom SHA-256, gom parse UUID, múi giờ một nguồn + luật ArchUnit, xoá dead code, xử lý TODO, giảm ≥ 8 mục loại trừ SpotBugs; không tách class lớn. (B) Thêm tách các class > 400 dòng. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-9.** "Dễ vận hành" có thêm việc gì cho 3.01 không? (A) Không; runbook thuộc 3.03, health check/deploy thuộc 3.05. "Release candidate" = commit `main` mà 3.05 deploy lên staging. (B) Có, nêu việc cụ thể. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-10.** Ai review PR của 3.01 (agent có thể soạn)? (A) A review từng PR (G9), chủ repo merge; agent không tự duyệt. (B) Người khác (ghi tên). **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

#### 2. A với vai trò architect / BA

**C-3.** Đặt "Architecture update log" ở đâu? (A) `specs/019-s3-code-review-refactor/architecture-update-log.md` (vì `backend/docs/` bị khoá nguồn). (B) Một mục trong `backend/README.md`. (C) File mới trong `backend/docs/` (cần lead cập nhật source-lock). **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-6.** `ReadBillingHandler` và `ReadTariffHandler` (F15) chỉ được test gọi, không có route. (A) Giữ lại, ghi "accepted", chủ là S2-F15; chỉ xoá `SystemBootstrapJpaRepository` (không ai dùng) và JPA repo chỉ test dùng. (B) Xoá cả hai cùng TRACE/registry. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-8.** Thêm test "chốt kích thước class" (không class mới > 400 dòng; 11 class lớn hiện tại không được to thêm)? (A) Có. (B) Không, chỉ ghi vào log. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-11.** 15/20 AC được chứng minh bằng kết quả CI hoặc bản ghi review, không có test JUnit nên checker không bao giờ cho `implemented`. (A) Vẫn đăng ký cả 20; 15 AC đó đóng bằng việc A chấp nhận bằng chứng (CI/review log), nối qua test case `TC-S3` của 3.04 nếu checker hỗ trợ; trước đó để `in_progress`. (B) Chỉ đăng ký 5 AC có test JUnit, 15 cái còn lại là tiêu chí kiểm tra trong spec. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-12.** Cổng G2 (design gate) có áp dụng cho 3.01 không? (A) Không, vì 3.01 không đổi hành vi, không lấy gì từ sơ đồ; ghi rõ trong biên bản Sprint 3. (B) Có, cần mục trong `04-design-gate.md`. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

#### 3. A với vai trò lead (CI và dependency dùng chung)

**C-5.** 3.01 có sửa CI không? (A) Không tự sửa; soạn đề xuất + PR riêng: (a) chạy `backend-ci` cả khi push lên `main`, (b) thêm `npm audit --omit=dev --audit-level=high` vào CI frontend; lead đồng ý thì mới merge. (B) 3.01 sửa luôn. (C) Bỏ qua. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

**C-7.** Nâng dev dependency frontend có CVE (`vitest` 3 → 5, `jsdom` 26 → 29, đổi major) trong 3.01? (A) Có, một PR riêng, không sửa assertion test nào, CI phải xanh. (B) Không; chuyển thành finding cho 3.02. **Đề xuất: A.**
==> Đồng ý phương án đề xuất.

### Sheet S3-F20 (3.02 Defects and UI polish)

### Câu hỏi cho S3-F20 (WBS 3.02: sửa lỗi tồn đọng và hoàn thiện giao diện)

Ngày lập: 2026-12-30. Người lập: agent, cho A (A phụ trách 3.02 theo phân công của lead, biên bản S3-01).
Ghi câu trả lời sau `==>`. Mỗi câu chỉ cần một dòng: phương án (A/B/…), "đồng ý", "không đồng ý" kèm lý do, hoặc tên người sẽ trả lời.

#### Tình hình

**Bản nháp spec đã đẩy lên** nhánh `docs/s3-f20-defects-ui-polish`, thư mục `specs/020-s3-defects-ui-polish/` (spec, plan, tasks, analysis, 2 mẫu tài liệu, `registry.proposed-delta.json`). Chưa mở PR.

- Có 6 user story, 27 AC (1 AC `blocked`) và 39 task. **Chưa AC nào `ready`.**
- Danh sách lỗi tồn đọng tại mốc `main` `dd1c2590` có **17 mục**:
  - 11 lỗi đã xác nhận;
  - 1 lỗi hợp đồng chờ chủ hợp đồng housing;
  - 4 mục chờ A phân loại;
  - 1 thiếu sót về bằng chứng (chưa có kiểm thử a11y hay responsive).
- GitHub hiện có 0 issue mở, nên lỗi được lấy từ PR, ghi chú trong spec, test chập chờn, TODO và một lượt rà frontend.
- Mọi lựa chọn trong spec đang là **bản nháp chờ A xác nhận**. Bản nháp theo phương án khuyến nghị của từng câu dưới đây.

---

#### 1. A

**Q-1.** "Lỗi tồn đọng" được định nghĩa thế nào?
- **A (khuyến nghị).** Lỗi phải thấy được trên `main` `dd1c2590` (30/12) và đã được ghi lại ở một nguồn trước ngày đó. Nó phải trái với một AC, hợp đồng, `DESIGN.md` hoặc hiến chương đã duyệt. Lỗi phát hiện sau mốc (kể cả từ lượt test UI đầu tiên) được ghi riêng và không tính vào con số "100%".
- **B.** Tính cả lỗi phát hiện trong Sprint 3.

Máy dùng để chạy lặp full check là máy A.
==> Đồng ý phương án đề xuất.

**Q-2.** Xử lý thế nào với các PR đã sửa sẵn lỗi?
- **A (khuyến nghị).** Review #183 (rò chuỗi giữa hai phiên) và #188 (treo request, kẹt Web Lock, bị đăng xuất khi gặp 5xx) theo AC của S3-F20, bổ sung test, rồi merge làm bản sửa. #189 và #288 do chủ của chúng lo, S3-F20 chỉ theo dõi đến khi merge.
- **B.** S3-F20 tự viết lại các bản sửa đó.
==> Đồng ý phương án đề xuất.

**Q-4.** `TODO(maintenance)` trong `RoomStatus.java:40` (phòng không tự về Available sau khi bảo trì xong, BR-RM-50/51) có phải lỗi tồn đọng không?
- **A (khuyến nghị).** Không. Đây là phần chưa làm của tính năng bảo trì Sprint 3.
- **B.** Có, sửa trong 3.02.
==> Đồng ý phương án đề xuất.

**Q-6.** Lượt test UI dùng trình duyệt và thiết bị nào?
- **A (khuyến nghị).**
  - Máy tính: Chrome ở 5 kích thước màn hình (360, 390, 768, 1280, 1920); Edge và Firefox ở 360 và 1280.
  - Điện thoại: một máy Android thật, chạy các trang của sinh viên.
  - Safari iOS chỉ chạy nếu có iPhone, nếu không ghi NOT TESTED.
- **B.** Chỉ Chrome.
==> Đồng ý phương án đề xuất.

**Q-7.** Kiểm tra khả năng truy cập (a11y) bằng cách nào?
- **A (khuyến nghị).** Thêm dev dependency `axe-core`, quét từng route trong Vitest mỗi PR. Thêm quét bằng extension axe trên trình duyệt ở 360 và 1280 trong lượt test UI. Mục tiêu WCAG 2.1 AA, 0 lỗi serious hay critical.
- **B.** Chỉ kiểm tra tay.
==> Đồng ý phương án đề xuất.

**Q-8.** Lưu bằng chứng test UI ở đâu?
- **A (khuyến nghị).** Log Markdown trong thư mục spec. Chỉ chụp màn hình cho dòng FAIL, file PNG tối đa 300 KB, để trong `evidence/`.
- **B.** Chụp mọi dòng.
- **C.** Để ảnh ngoài repo, đính kèm vào PR.
==> Đồng ý phương án đề xuất.

**Q-9.** AC-S1-F05-001-06 (sức chứa theo phiên bản lịch sử khi đổi loại phòng) đang `blocked`. Có tính là lỗi tồn đọng không?
- **A (khuyến nghị).** Không, vẫn để `blocked` thuộc S1-F05.
- **B.** Có.
==> Đồng ý phương án đề xuất.

#### 2. Lead

**Q-3.** Các tính năng Sprint 2 chưa có màn hình (quản trị tài khoản S2-F12, S2-F14, S2-F15, S2-F16, S2-F17) có thuộc 3.02 không?
- **A (khuyến nghị).** Không. Đó là tính năng còn thiếu, không phải lỗi. Lượt test UI chỉ phủ các màn hình đang có. Lead quyết định chúng thuộc WBS nào.
- **B.** Có, làm trong 3.02.
==> Đồng ý phương án đề xuất.

**Q-5.** Backend trả `ROOM_TYPE_INVALID` (409) nhưng mã này không có trong hợp đồng housing, nên frontend chỉ hiện thông báo chung.
- **A (khuyến nghị).** Chủ hợp đồng housing bổ sung mã vào hợp đồng, sau đó frontend map. Trong lúc chờ, AC-S3-F20-004-04 để `blocked`.
- **B.** Backend đổi sang một mã đã có trong hợp đồng.
==> Đồng ý phương án đề xuất.

**Q-10.** Biên bản S3-01 (A phụ trách 3.02) chưa có trong `backend/docs/reviews/`. Ai ghi biên bản này? Ai duyệt G4 cho các AC S3-F20 (A hay lead)? Bao giờ checker nhận ID S3 để chuyển `registry.proposed-delta.json` vào registry? Code chưa được bắt đầu khi registry chưa có các mục này.
==> S3-01 đã ghi và merge (#291); G4 do A duyệt (chat 2026-12-30: "Tất cả AC"); checker đã nhận ID S3 (#291).

### Sheet S3-F21 (3.03 Documentation)

### Câu hỏi cho S3-F21 (WBS 3.03: tài liệu kỹ thuật, nghiệp vụ, hướng dẫn sử dụng)

Ngày lập: 2026-12-30. Người lập: agent, cho A (A phụ trách 3.01 đến 3.05 theo biên bản S3-01, branch `chore/s3-kickoff`).
Trạng thái: **DRAFT, chờ A trả lời.** Spec đang ở revision 1, mọi AC ở `draft`, chưa task nào được bắt đầu.
Ghi câu trả lời sau `==>`. Mỗi câu một dòng: phương án (A/B/…), "đồng ý", "không đồng ý" kèm lý do, hoặc tên người sẽ trả lời.

#### Tình hình

Spec, plan, tasks, analyze đã có trong `specs/021-s3-documentation/` trên branch `docs/s3-f21-documentation`. 7 user story, 25 AC, 58 task. Agent đã lấy phương án đề xuất của từng câu dưới đây làm giả định nháp (D-01 đến D-15), **chưa có giá trị quyết định**.

Số liệu đo trên `main` (`dd1c2590`):

- Backend có **153 operation** (154 handler; POST appeals có 2 handler JSON và multipart). **32 operation tắt mặc định** (30 route Finance `dms.finance.*.enabled` và 2 route debt report).
- File OpenAPI mà CI xuất ra (`backend/target/openapi.json`) chỉ có **123 operation**: **thiếu 30 route Finance**.
- Quét tĩnh test: 146/153 operation tìm thấy test HTTP, 123/153 tìm thấy assert 401/403 trong cùng test. Đây chỉ là **cận dưới** (quét tĩnh không thấy path dựng trong helper, không phân biệt test pass/skip). Grep thủ công thấy 7 path còn lại cũng có trong test HTTP. Chưa có cách đo thật "100% API được test".
- Liquibase có **69 bảng**; ERD v1 chỉ nói tới 16; **53 bảng Sprint 2 chưa có trong ERD nào**.
- Frontend chưa có màn hình cho: quản trị tài khoản staff (System Administrator), phân phòng/lưu trú, điện nước/hoá đơn, thông báo, quên mật khẩu. Nghĩa là hướng dẫn "Admin" theo nghĩa hẹp gần như không có gì trên giao diện.
- Biên bản S3-01 và việc `trace.py` chấp nhận ID `US-S3-…`/`AC-S3-…` mới nằm trên branch `chore/s3-kickoff`, **chưa merge vào `main`**. Registry delta chỉ áp dụng được sau khi branch đó merge.

---

#### 1. Phạm vi hướng dẫn sử dụng

**Q-1.** "User Guide (Admin & Student)": "Admin" gồm ai?
(A, đề xuất) Mọi staff: một hướng dẫn cán bộ, mỗi vai trò một mục (System Administrator, Housing Manager, Accommodation Staff, Finance Staff, Maintenance Staff).
(B) Chỉ System Administrator.
(C) Mỗi vai trò một hướng dẫn riêng.
==> Đồng ý phương án đề xuất.

**Q-10.** Các chức năng backend đã có nhưng chưa có màn hình (phân phòng, hoá đơn, thông báo, quản trị tài khoản…) thì hướng dẫn xử lý thế nào?
(A, đề xuất) Liệt kê trong mục "Chức năng chưa có trên giao diện", không viết các bước.
(B) Viết hướng dẫn gọi API cho staff.
(C) Chờ frontend làm xong rồi mới viết.
==> Đồng ý phương án đề xuất.

**Q-17.** Màn hình hiện giao duyệt hồ sơ cho Housing Manager và hàng đợi sửa hồ sơ cho System Administrator, trong khi quyết định vai trò Sprint 2 chuyển duyệt hồ sơ sang Accommodation Staff (OPEN-F07-3). Hướng dẫn viết theo cái nào?
(A, đề xuất) Viết theo hệ thống đang chạy ở baseline, ghi chú chỗ khác biệt và chuyển lỗi sang 3.02.
(B) Viết theo quyết định mới, chờ code sửa xong.
==> Đồng ý phương án đề xuất.

**Q-12.** Ảnh chụp màn hình lấy từ đâu?
(A, đề xuất) Chạy local với dữ liệu demo hư cấu; khi 3.05 (S3-F23) có dữ liệu demo trên staging thì chụp lại từ staging.
(B) Chỉ chụp từ staging, chờ 3.05.
==> Đồng ý phương án đề xuất.

**Q-14.** Ai kiểm tra hướng dẫn bằng cách làm theo từng bước (walkthrough)?
(A, đề xuất) Một thành viên không viết hướng dẫn đó; biên bản là file Markdown trong thư mục spec.
(B) Chính người viết tự kiểm.
(C) Nhờ người ngoài nhóm (ghi tên).
==> Đồng ý phương án đề xuất.

#### 2. Ngôn ngữ, định dạng, vị trí

**Q-2.** Hiến pháp nói thư mục `docs/` ở gốc repo **chỉ chứa traceability** (TRC-LAYOUT option B), còn `backend/docs/` bị khoá nguồn. Tài liệu mới để ở đâu?
(A, đề xuất) Thư mục con mới trong `docs/` (`docs/api/`, `docs/design/`, `docs/srs/`, `docs/guides/`, `docs/technical/`); agent soạn bản sửa PATCH hiến pháp để owner duyệt.
(B) Thư mục mới `documentation/` ở gốc, không đụng hiến pháp.
(C) Để trong `specs/021-s3-documentation/`.
Cần owner trả lời.
==> Đồng ý phương án đề xuất.

**Q-3.** Ngôn ngữ tài liệu?
(A, đề xuất) Hướng dẫn sử dụng bằng tiếng Việt; API, ERD, SRS và tài liệu kỹ thuật bằng tiếng Anh như các file khác trong repo.
(B) Hướng dẫn song ngữ Việt và Anh (gấp đôi công viết và walkthrough).
(C) Tất cả tiếng Anh.
==> Đồng ý phương án đề xuất.

**Q-4.** Định dạng nộp?
(A, đề xuất) Markdown trong repo là bản gốc; xuất PDF hướng dẫn để nộp, không commit PDF.
(B) Markdown và PDF đều commit.
(C) Word.
==> Đồng ý phương án đề xuất.

**Q-13.** Tài liệu viết theo mốc code nào, khi Sprint 2 chưa đóng (F14, F15, F17 còn đổi)?
(A, đề xuất) Theo `main` lúc bắt đầu làm, mỗi tài liệu ghi commit gốc; tạo lại toàn bộ ở bản release candidate.
(B) Chờ Sprint 2 đóng hẳn mới viết.
==> Đồng ý phương án đề xuất.

#### 3. API docs và "100% APIs tested"

**Q-5.** "100% APIs tested" đo bằng gì?
(A, đề xuất) Mỗi operation có ít nhất: 1 test pass trả 2xx/3xx; nếu cần đăng nhập thì 1 test 401, nếu có vai trò bị cấm thì 1 test 403; nếu nhận input thì 1 test 400. Chỉ tính test đã chạy và pass trong CI.
(B) Chỉ cần mỗi operation có 1 test HTTP bất kỳ.
(C) Như A và thêm mọi mã lỗi đã khai báo.
==> Đồng ý phương án đề xuất.

**Q-6.** Ai viết các test còn thiếu mà báo cáo tìm ra?
(A, đề xuất) 3.03 viết; nếu test lộ ra lỗi hành vi thì chuyển cho chủ feature và 3.02, không sửa yếu test.
(B) Chuyển hết cho 3.04 (S3-F22).
==> Đồng ý phương án đề xuất.

**Q-7.** 30 route Finance tắt mặc định có đưa vào tài liệu API công bố không?
(A, đề xuất) Có, ghi rõ "tắt mặc định, bật bằng property …"; xuất OpenAPI với mọi property bật.
(B) Không, chỉ đưa vào khi đã bật ở môi trường thật.
==> Đồng ý phương án đề xuất.

**Q-8.** Swagger UI (`dms.docs.public=true`) bật ở đâu?
(A, đề xuất) Bật trên staging, tắt trên production.
(B) Tắt ở mọi môi trường, chỉ nộp file OpenAPI và bản HTML tĩnh.
(C) Bật cả production.
==> Đồng ý phương án đề xuất.

#### 4. ERD và SRS

**Q-9.** ERD v3 vẽ bằng gì?
(A, đề xuất) Mermaid trong Markdown, mỗi module một sơ đồ, có test so với schema thật sau migrate.
(B) draw.io/PNG như ERD cũ (không kiểm tự động được).
(C) Công cụ sinh HTML (SchemaSpy, dbdocs).
==> Đồng ý phương án đề xuất.

**Q-11.** SRS v3 làm thế nào?
(A, đề xuất) Sinh từ registry và spec (mọi US/AC kèm trạng thái), thêm phần giới thiệu, tác nhân, yêu cầu chất lượng viết tay; không chép lời BR.
(B) Viết tay theo mẫu IEEE 830.
(C) Coi các spec hiện có là SRS, không làm tài liệu riêng.
==> Đồng ý phương án đề xuất.

#### 5. Kiểm chứng và traceability

**Q-15.** Các kiểm tra tài liệu chạy ở đâu?
(A, đề xuất) Thành test JUnit của backend để `trace.py` thấy kết quả. AC chỉ chứng minh bằng walkthrough (005-02, 006-04) và AC 003-03 (dựa vào source-lock) nằm ngoài G8, ghi rõ NOT TESTED.
(B) Bước shell trong CI (traceability không thấy).
==> Đồng ý phương án đề xuất.

**Q-16.** Tài liệu mới có đưa vào `source-lock.json` không?
(A, đề xuất) Không; đây không phải nguồn BA.
(B) Có, khoá như nguồn.
==> Đồng ý phương án đề xuất.

#### 6. Câu hỏi từ plan (cần lead)

**P-01.** Các script sinh báo cáo coverage, khung ERD và SRS để ở đâu?
(A, đề xuất) `tools/docs/` (Python, có self-test), lead review vì là tooling dùng chung.
(B) Trong test sources của backend (Java).
(C) Trong `specs/021-s3-documentation/scripts/`.
==> Đồng ý phương án đề xuất.

**P-02.** 3.03 có được thêm code chỉ phục vụ tài liệu vào `src/main` không (annotation `@Operation`/`@ApiResponse` trên controller của mọi module, một `OpenApiOptInCustomizer` ghi chú route tắt mặc định)? Không đổi hành vi.
(A, đề xuất) Có.
(B) Không; chỉ ghi chú trong tài liệu ngoài code.
==> Đồng ý phương án đề xuất.

**P-03.** Có được thêm bước báo cáo coverage vào `.github/workflows/backend-ci.yml` (lúc đầu chỉ báo cáo, khi đạt 100% thì chặn build) và lint `docs/api/openapi.json` không? Không nới gate nào.
(A, đề xuất) Có, lead review.
(B) Không đụng CI; chạy tay.
==> Đồng ý phương án đề xuất.

**P-04.** ERD v3 có thay ERD v1 không?
(A, đề xuất) Không: ERD v1 giữ làm hồ sơ Sprint 1 (không sửa), ERD v3 là mô hình hiện tại và dẫn link về ERD v1.
(B) Đánh dấu ERD v1 là RETIRED (cần owner cho phép sửa nguồn khoá).
==> Đồng ý phương án đề xuất.

#### 7. Duyệt spec

**PO-1.** Sau khi trả lời các câu trên, chấp nhận 25 AC nào của S3-F21 (để chuyển `ready`)?
==> Chấp nhận tất cả 25 AC (chat 2026-12-30: "Tất cả AC (Recommended)").

### Sheet S3-F22 (3.04 System and acceptance test)

### Câu hỏi cho S3-F22 (WBS 3.04: kiểm thử hệ thống, kiểm thử tải, UAT)

Ngày lập: 2026-12-30. Người lập: agent, làm cho A theo biên bản S3-01 (nhánh `chore/s3-kickoff`).
Ghi câu trả lời sau `==>`. Mỗi câu chỉ cần một dòng: phương án (A/B/…), "đồng ý", "không đồng ý" kèm lý do, hoặc tên người sẽ trả lời.

#### Tình hình

Đã viết spec, plan, tasks, analyze cho S3-F22 trong `specs/022-s3-system-acceptance-test/` (nhánh `docs/s3-f22-system-acceptance-test`). Toàn bộ 23 AC đều là `draft`, chưa AC nào được duyệt. Chưa viết test, chưa chạy gì. Theo S3-01, phần làm thật chỉ bắt đầu sau khi A trả lời phiếu này.

Năm câu đầu (Q-1, Q-2, Q-3, Q-5, Q-6) đang được ghi tạm trong spec theo phương án đề xuất, ghi rõ là "chờ A xác nhận". Agent không tự quyết thay ai.

Những điều agent kiểm tra được trên `main` (`dd1c2590`):

- Chưa có route thanh toán (khai báo chuyển khoản, xác nhận biên nhận) của S2-F16; code còn nằm ở các nhánh `feat/s2-f16-*`.
- Chưa có route chạy kỳ tính tiền cuối tháng (prepare/issue) của S2-F15; Javadoc của `FinanceBillingAdmissionConfiguration` ghi các route batch chưa có trên nhánh này.
- Frontend chưa có màn hình xếp phòng, hoá đơn, thanh toán hay thông báo.
- Đăng ký tài khoản bị giới hạn 10 lần/giờ cho mỗi IP, nên không thể tạo 3.000 sinh viên qua API.
- `main` đang deploy lên Heroku, còn S3-01 chọn Render + Neon cho staging.
- `trace.py` trên `main` chỉ chấp nhận ID S1/S2; ID S3 chỉ được chấp nhận trên `chore/s3-kickoff`.

---

#### 1. A: môi trường và ngưỡng kiểm thử tải

**Q-1.** Kết quả kiểm thử tải chính thức chạy ở đâu? Render Free + Neon Free không chịu được 3.000 người dùng đồng thời.
(A) Máy A, giống tiền lệ Q-11 ở biên bản 29: app và PostgreSQL chạy trong container, tổng cộng giới hạn 4 CPU / 8 GiB (app 2,5 CPU / 3 GiB, DB 1,5 CPU / 5 GiB), k6 chạy trên máy host. Staging chỉ chạy smoke ≤ 50 VU và báo cáo riêng. **(đề xuất)**
(B) Thuê một VM cloud trả phí để chạy (tốn tiền, cần chủ repo đồng ý).
(C) Chỉ chạy trên staging và chấp nhận là không đạt 3.000.
==> Đồng ý phương án đề xuất.

**Q-2.** Thế nào là "minor latency"? Đề xuất:
- giữ 1.000 VU: đọc p95 ≤ 500 ms, p99 ≤ 1.000 ms; ghi p95 ≤ 1.000 ms;
- giữ 3.000 VU: đọc p95 ≤ 1.500 ms, p99 ≤ 3.000 ms; ghi p95 ≤ 2.000 ms;
- đăng nhập p95 ≤ 3.000 ms ở cả hai mức (Argon2id tốn CPU và được xếp hàng theo số nhân);
- tỉ lệ lỗi < 1% (lỗi = lỗi kết nối, timeout 30 s hoặc mã trạng thái không mong đợi).
(A) Đồng ý **(đề xuất)**; (B) Sửa số (ghi số mới).
==> Đồng ý phương án đề xuất.

**Q-4.** Kịch bản tải: tăng từ 0 lên 1.000 VU trong 5 phút, giữ 10 phút, tăng lên 3.000 trong 10 phút, giữ 15 phút, giảm trong 2 phút (tổng 42 phút). Thời gian nghỉ ngẫu nhiên 3–10 s giữa hai request (khoảng 460 request/s ở 3.000 VU). Mỗi VU đăng nhập một lần. Tỉ lệ thao tác: trang chủ 25%, danh sách thông báo 20%, phòng của tôi 10%, hoá đơn của tôi 15% + chi tiết 10%, đơn của tôi 10%, hồ sơ 5%, đánh dấu đã đọc 5%. Thêm 20 VU nhân viên (báo cáo nợ, danh sách đơn). Chạy riêng một đợt "mở đợt đăng ký": 1.000 sinh viên nộp đơn trong 5 phút.
(A) Đồng ý **(đề xuất)**; (B) Sửa (ghi rõ).
==> Đồng ý phương án đề xuất.

**Q-8.** Dữ liệu cho kiểm thử tải (3.000 sinh viên, 750 phòng, 15.000 hoá đơn trong 5 tháng): sinh bằng script Python có seed cố định, ghi thẳng vào một DB tên `*_load` dùng xong bỏ, giống cách `IdentityFixtures` chèn dữ liệu trong test. Đây không phải đường tạo tài khoản của sản phẩm và không chạy ở profile deploy nào (hiến pháp §III). Mật khẩu lấy từ biến môi trường.
(A) Đồng ý cách hiểu này **(đề xuất)**; (B) Không: phải tạo qua API (cần nới giới hạn đăng ký trong môi trường test tải, tức là làm yếu một biện pháp bảo vệ); (C) Ý khác.
==> Đồng ý phương án đề xuất.

#### 2. A / PO: tỉ lệ đạt và UAT

**Q-3.** "Pass rate exceeds 95%" tính trên tập nào?
(A) Hai phần: (a) 15 case kiểm thử hệ thống của hành trình J1/J2 và (b) mỗi AC trong phạm vi release một case (mặc định là các AC S1/S2 đang `ready`, `in_progress` hoặc `implemented` lúc đóng băng). Case BLOCKED, SKIPPED, NOT RUN đều tính là không đạt. Phải > 95% **và** mọi case quan trọng (các bước J1/J2 và các AC loại `security`) đều PASS. CI xanh là điều kiện riêng. Để tham khảo, theo trạng thái registry hôm nay (chưa phải kết quả chạy) có 404/562 AC là `implemented`, khoảng 72%. **(đề xuất)**
(B) Chỉ 15 case hệ thống (khi đó trượt 1 case là dưới 95%).
(C) Toàn bộ test method JUnit/Vitest (khoảng 1.700; không lộ ra tính năng còn thiếu).
==> Đồng ý phương án đề xuất.

**Q-5.** Ai ký "Passed UAT", và ai tham gia?
(A) PO ký. Mỗi vai trò (Sinh viên, Accommodation Staff, Housing Manager, Finance Staff, System Admin) có ít nhất một thành viên nhóm thực hiện. Agent không điền kết quả hay chữ ký. **(đề xuất)**
(B) Giảng viên ký; (C) Khác (ghi tên/vai trò).
==> Đồng ý phương án đề xuất.

**Q-11.** Các luồng chưa có màn hình (xếp phòng, hoá đơn, thanh toán, thông báo) xử lý thế nào trong UAT?
(A) Ghi BLOCKED, nêu màn hình còn thiếu; không thay bằng gọi API **(đề xuất)**.
(B) Cho phép người tham gia dùng Swagger UI cho các luồng đó và ghi riêng là "API-level".
(C) Đợi màn hình có rồi mới UAT.
==> Đồng ý phương án đề xuất.

**Q-12.** UAT chạy trên môi trường nào?
(A) Staging Render + Neon của S3-F23 **(đề xuất)**; (B) App Heroku hiện tại (`dm-hust`); (C) Máy A.
==> Đồng ý phương án đề xuất.

**Q-14.** WBS 4.1 (tuần 16, "UAT, defect fixing, final demonstration") có dùng lại kịch bản và biểu mẫu UAT này không?
(A) Có, 4.1 chạy lại trên bản cuối **(đề xuất)**; (B) Không, 4.1 làm riêng.
==> Đồng ý phương án đề xuất.

#### 3. Lead + A: phạm vi và phụ thuộc

**Q-6.** S3-F22 liên quan thế nào đến WBS 2.09 (Sprint 2, chưa bắt đầu, "Registration-to-payment passes")?
(A) S3-F22 nhận phần test của 2.09: hành trình đăng ký → thanh toán, test race, test đối soát hoá đơn. Phần review Sprint 2 và demo v0.2 vẫn thuộc lead. 2.09 giữ hàng riêng, S3-F22 không đóng nó. **(đề xuất)**
(B) S3-F22 nhận toàn bộ 2.09; (C) Tách hẳn, 2.09 làm riêng.
==> Đồng ý phương án đề xuất.

**Q-7.** Bước hành trình thiếu route (hiện tại là thanh toán S2-F16, xem cả Q-15) báo thế nào trong JUnit?
(A) Test bị bỏ qua (SKIPPED), kèm step log ghi BLOCKED; CI vẫn xanh; báo cáo tính là không đạt **(đề xuất)**.
(B) Cho test fail, CI đỏ cho đến khi route được merge.
==> Đồng ý phương án đề xuất.

**Q-15.** Bước tính tiền cuối tháng chưa có route HTTP. Xử lý thế nào?
(A) BLOCKED cho đến khi C merge route batch; không gọi thẳng handler nội bộ **(đề xuất)**.
(B) Cho phép gọi handler nội bộ trong test và ghi rõ là "internal".
==> Đồng ý phương án đề xuất.

**Q-9.** Script k6, script sinh dữ liệu, compose tải và công cụ tính tỉ lệ đạt đặt ở thư mục mới `qa/` ở gốc repo?
(A) Đồng ý **(đề xuất)**; (B) Đặt ở `tools/qa/` (cần lead); (C) Khác.
==> Đồng ý phương án đề xuất.

**Q-10.** Hình thức kiểm thử hệ thống: integration test backend (Testcontainers + MockMvc, đi qua toàn bộ security), chạy trong `./mvnw verify` của CI; kiểm thử tải chạy tay.
(A) Đồng ý **(đề xuất)**; (B) Dùng cổng thật (`RANDOM_PORT`) + HTTP client; (C) Thêm Playwright trên trình duyệt (dependency mới, cần review CVE, CI job mới).
==> Đồng ý phương án đề xuất.

**Q-13.** Hai việc cho lead: (1) merge `chore/s3-kickoff` (biên bản S3-01 và việc `trace.py` chấp nhận ID S3), vì trước đó delta registry của S3-F22 không validate được; (2) xác nhận G2 (design gate) không áp dụng cho S3-F22, vì không đụng schema hay sơ đồ.
==> (1) Đã merge (#291). (2) G2 không áp dụng (chat 2026-12-30: "Không áp dụng (Recommended)").

**Q-16.** Các AC của US-002 đến US-004 được chứng minh bằng test Python, kết quả k6 và biểu mẫu do người ký, không phải JUnit. Ghi vào registry thế nào?
(A) Dùng `delivery_links` trỏ tới file báo cáo, trạng thái tối đa `in_progress` cho đến khi người duyệt **(đề xuất)**.
(B) Viết JUnit bọc lại để `trace.py` đọc được.
(C) Ghi NOT TESTED giống AC frontend.
==> Đồng ý phương án đề xuất.

### Sheet S3-F23 (3.05 Staging deploy)

### Câu hỏi cho S3-F23 (WBS 3.05, deploy lên môi trường staging: Render + Neon)

Ngày lập: 2026-12-30. Người lập: agent, cho A (3.05 giao cho A theo biên bản S3-01, branch `chore/s3-kickoff`).
Ghi câu trả lời sau `==>`. Mỗi câu chỉ cần một dòng: phương án (A/B/…), "đồng ý", "không đồng ý" kèm lý do, hoặc tên người sẽ trả lời.

#### Tình hình

- Spec, plan, tasks, analyze đã xong trên branch `docs/s3-f23-staging-deploy`, thư mục `specs/023-s3-staging-deploy/`. **6 US, 19 AC, tất cả `draft`; 35 task.** Chưa triển khai gì.
- Câu Q-01 đến Q-05 đã được ghi vào spec dưới dạng **giả định DRAFT, chờ A xác nhận**; Q-06 đến Q-13 nằm trong `research.md`. Không có gì được coi là đã duyệt.
- Phát hiện quan trọng khi đọc repo và trang của nhà cung cấp (đọc ngày 2026-12-30, cần kiểm lại khi tạo tài khoản):
  1. **Heroku đang chạy rồi**: `heroku-deploy.yml` deploy mọi commit trên `main` lên app `dm-hust` (profile `shared-dev`). `deployment.technical.md` (file khoá) mô tả Heroku, không phải Render.
  2. **Ứng dụng có 9 job định kỳ query DB mỗi 30–60 giây** khi đang chạy. Vì vậy app thức thì DB Neon cũng thức. Neon Free chỉ có 100 CU-giờ/tháng (khoảng 400 giờ ở 0.25 CU), hết là DB bị treo tới tháng sau → chạy 24/7 trên Neon Free sẽ chết khoảng ngày 16–17.
  3. **Render Free**: ngủ sau 15 phút không có request, đánh thức mất khoảng 1 phút, chỉ 0.1 CPU, **chặn cổng 25/465/587** → Gmail SMTP không gửi được.
  4. Chuỗi kết nối của Neon có `?sslmode=require&channel_binding=require`; parser `DATABASE_URL` của app từ chối query parameter → staging phải dùng `DB_URL` / `DB_USERNAME` / `DB_PASSWORD`, để trống `DATABASE_URL`.
  5. Caddy không tin proxy của nền tảng → backend thấy mọi người dùng cùng một địa chỉ → giới hạn đăng ký 10 lần/giờ dùng chung cho cả staging (chặn cả việc seed 30 sinh viên).
  6. Image chạy với `-XX:MaxRAMPercentage=70` trên máy 512 MB: cần đo trước, có thể thiếu RAM.

---

#### 1. Hạ tầng và chi phí (A)

**Q-01.** Dùng gói nào cho staging, và "Server online 24/7" nghĩa là gì?
(A) Render Free + Neon Free: 0 USD/tháng; app ngủ khi không ai dùng, lần mở đầu chờ 1–2 phút; không gửi được email; tiêu chí 24/7 ghi là **không đạt** (độ lệch được A chấp nhận).
(B) **Đề xuất**: Render instance trả phí 0.5 CPU / 512 MB (khoảng 7 USD/tháng) + Neon Launch trả theo dùng (khoảng 20 USD/tháng cho 0.25 CU chạy cả tháng) → khoảng **27 USD/tháng**; luôn thức, gửi được email, đạt 24/7.
(C) Free + ping giữ thức: không khả thi (Neon hết quota giữa tháng, vẫn không có email).
(D) Như B nhưng Render 2 GB (khoảng 25 USD + 20 USD) nếu đo thấy 512 MB không đủ hoặc 3.04 chạy load test trên staging.
Ai trả tiền / thẻ của ai?
==> Đồng ý phương án đề xuất.

**Q-02.** Deploy Heroku hiện có xử lý thế nào?
(A) **Đề xuất**: giữ nguyên trong Sprint 3 (staging Render là môi trường riêng, workflow riêng); quyết định bỏ Heroku sau khi staging chạy ổn 7 ngày.
(B) Tắt Heroku ngay khi staging chạy (agent sẽ xoá `heroku-deploy.yml`, `heroku.yml`; người có quyền cập nhật `deployment.technical.md`).
(C) Dùng luôn Heroku làm staging, bỏ Render (trái với quyết định S3-01).
==> Đồng ý phương án đề xuất.

**Q-03.** Nạp dữ liệu demo bằng cách nào?
(A) **Đề xuất**: script Python gọi API công khai như người dùng thật (admin, staff seed, sinh viên tự đăng ký), chạy tay từ workflow `staging-seed.yml`, chạy lại không nhân đôi, từ chối mọi đích không phải staging.
(B) Changeset Liquibase `context="sample"` (rủi ro: Liquibase chạy mọi changeset khi không đặt context → một lỗi cấu hình là seed cả production; bỏ qua audit và rule nghiệp vụ).
(C) File SQL chạy bằng `psql` (bỏ qua rule và audit, vỡ khi schema đổi).
==> Đồng ý phương án đề xuất.

**Q-04.** Mục tiêu sẵn sàng: đề xuất **≥ 99% lần kiểm (mỗi 5–10 phút) trả `UP` trong 7 ngày, không tính lúc deploy; trang đăng nhập dùng được trong 10 giây** sau một giờ không ai dùng (nếu chọn Q-01 A thì 120 giây). Đồng ý?
==> Đồng ý phương án đề xuất.

**Q-05.** Cấu hình tính năng trên staging: đề xuất **giống `application.yml` của `main`** (clearance và notification bật; 3 route sửa của Finance tắt). Email và Google bật khi A đã đặt cấu hình. A có thể bật một route Finance cho buổi demo bằng biến môi trường, không cần sửa code. Đồng ý? Có cần bật sẵn route Finance nào không (hỏi C nếu cần)?
==> Đồng ý phương án đề xuất.

#### 2. Chi tiết vận hành (A)

**Q-06.** Địa chỉ staging: đề xuất `https://dm-hust-staging.onrender.com`, chưa dùng tên miền riêng (BQ-03 vẫn hoãn cùng production). Đồng ý?
==> Đồng ý phương án đề xuất.

**Q-07.** Giới hạn theo địa chỉ sau proxy: đề xuất tạm đặt `DMS_TRUSTED_PROXIES=127.0.0.1` và `DMS_REGISTRATION_RATE_LIMIT=100` (chỉ trên staging); sửa Caddy để tin proxy của Render là một task riêng (file Caddyfile dùng chung với Heroku). Đồng ý?
==> Đồng ý phương án đề xuất.

**Q-08.** Image trên GitHub Container Registry để public (repo đã public, image không chứa bí mật; Render kéo về không cần token) hay private (A phải tạo token `read:packages` và cấp cho Render)? Đề xuất: public.
==> Đồng ý phương án đề xuất.

**Q-09.** Theo dõi uptime: đề xuất một dịch vụ monitor miễn phí bên ngoài (UptimeRobot hoặc Better Stack, A chọn), kiểm `/actuator/health/readiness` mỗi 5 phút, báo lỗi qua email A; báo cáo 7 ngày là bằng chứng. Đồng ý? Dùng dịch vụ nào?
==> Đồng ý phương án đề xuất.

**Q-10.** Tài khoản demo Finance Staff và Maintenance Staff: staff seed hiện chỉ tạo Housing Manager và Accommodation Staff; tài khoản do admin tạo nhận mật khẩu tạm qua email.
(A) **Đề xuất**: admin tạo qua API bằng địa chỉ plus (`nhom+finance@…`) của một hộp thư nhóm; A đặt mật khẩu demo một lần bằng tay. Không sửa code.
(B) Mở rộng staff seed thêm Finance và Maintenance (sửa code identity, mở rộng AR-3, cần duyệt).
==> Đồng ý phương án đề xuất.

**Q-11.** Region: đề xuất Singapore cho cả Render và Neon (gần Việt Nam, hai dịch vụ cùng vùng). Đồng ý?
==> Đồng ý phương án đề xuất.

#### 3. Lead / PO (A)

**Q-12.** Các AC chỉ chứng minh được bằng deploy thật (001-01, 001-03, 004-*, 005-*, 006-01) không có test JUnit, nên checker hiện tại không cho lên `implemented`. Đề xuất: gắn link run CI/CD vào `delivery_links` (`evidence_url`), AC giữ `in_progress` cho tới khi lead sửa `tools/traceability` để đọc bằng chứng CD. Đồng ý? Hay chấp nhận cách khác?
==> Đồng ý phương án đề xuất.

**Q-13.** `AC-S1-F01-010-02` (deferred, smoke trên Render Free + Neon Free) trùng nội dung với AC-S3-F23-001-02. Đề xuất: chuyển AC cũ sang `superseded`, thay bằng AC mới (đã ghi trong `registry.proposed-delta.json`, chưa áp dụng). PO/BA xác nhận?
==> Đồng ý phương án đề xuất.

**Q-14.** Duyệt spec S3-F23: AC nào chuyển sang `ready` (tất cả 19, hay liệt kê)? Có cho phép làm trước các task kỹ thuật đánh dấu "may start early" (T003, T004, T008–T011, T018, T020: `version.json` trong image, smoke script, đo RAM, file dữ liệu demo, test của script seed) trước khi trả lời hết không?
==> Tất cả 19 AC chuyển ready (chat 2026-12-30: "Tất cả AC (Recommended)"); cho phép làm trước các task "may start early".

---

#### Việc A phải làm tay trong dashboard (chỉ tên, không ghi giá trị ở đâu cả)

Không dán bất kỳ giá trị bí mật nào vào chat, issue, PR, commit hay file này. Lưu vào password manager của nhóm.

**Neon**

1. [ ] Tạo tài khoản Neon; chọn gói theo Q-01 (Launch cần thẻ thanh toán).
2. [ ] Tạo project `dm-hust-staging`, region theo Q-11 (Singapore), **PostgreSQL 17**.
3. [ ] Tạo database `dms` và một role cho ứng dụng; ghi lại host của endpoint **direct (không pooled)**, tên role, mật khẩu role.
4. [ ] (Launch) Đặt compute cố định 0.25 CU, không autoscale.

**GitHub** (Settings → Environments)

5. [ ] Tạo environment `staging`; thêm **variable** `STAGING_URL` (địa chỉ staging, Q-06).
6. [ ] Thêm **secrets** cho seed trong environment `staging`: `STAGING_ADMIN_EMAIL`, `STAGING_ADMIN_INITIAL_PASSWORD`, `STAGING_ADMIN_PASSWORD`, `STAGING_HM_EMAIL`, `STAGING_HM_PASSWORD`, `STAGING_AS_EMAIL`, `STAGING_AS_PASSWORD`, `STAGING_DEMO_STUDENT_PASSWORD`, `STAGING_DEMO_MAILBOX` (tuỳ chọn).
7. [ ] Sau lần chạy `staging-deploy.yml` đầu tiên (sẽ dừng ở bước deploy hook): đặt visibility của package `dm-hust` trên GHCR theo Q-08.

**Render**

8. [ ] Tạo tài khoản Render (workspace Hobby); thêm thẻ nếu Q-01 = B hoặc D.
9. [ ] New → Blueprint từ repo, file `render.yaml`: service `dm-hust-staging`, region theo Q-11, plan theo Q-01, image tag `sha-<commit>` của lần chạy đầu.
10. [ ] Điền các biến môi trường (Render hỏi các biến `sync: false`):
    `SPRING_PROFILES_ACTIVE`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DMS_DB_POOL_MAX_SIZE`,
    `DMS_JWT_SIGNING_KEY`, `DMS_RATE_LIMIT_KEY` (mỗi cái tạo bằng `openssl rand -base64 32`, hai giá trị khác nhau),
    `DMS_CORS_ALLOWED_ORIGINS`, `DMS_FRONTEND_BASE_URL`, `DMS_TRUSTED_PROXIES`, `DMS_REGISTRATION_RATE_LIMIT`,
    `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_FULL_NAME`, `DMS_BOOTSTRAP_ADMIN_PASSWORD`,
    `DMS_SEED_HOUSING_MANAGER_EMAIL`, `DMS_SEED_HOUSING_MANAGER_FULL_NAME`, `DMS_SEED_HOUSING_MANAGER_PASSWORD`,
    `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `DMS_SEED_ACCOMMODATION_STAFF_FULL_NAME`, `DMS_SEED_ACCOMMODATION_STAFF_PASSWORD`,
    `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM`,
    `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET`, `DMS_GOOGLE_REDIRECT_URI`.
    **Không** đặt `DATABASE_URL`. Email admin/staff trùng với các secret ở bước 6.
11. [ ] Kiểm tra: health check path `/actuator/health/readiness`, 1 instance, auto-deploy tắt.
12. [ ] Copy **Deploy Hook URL** của service vào GitHub secret `RENDER_DEPLOY_HOOK_URL` (environment `staging`), rồi chạy lại `staging-deploy.yml`.

**Google và Gmail**

13. [ ] Trong Google Cloud Console, thêm redirect URI `<địa chỉ staging>/api/auth/google/callback` và JavaScript origin `<địa chỉ staging>` vào OAuth client (hướng dẫn: `huong-dan-google-oauth-s2-f12.md`).
14. [ ] Tạo (hoặc dùng lại) app password của tài khoản Gmail gửi mail cho `DMS_MAIL_PASSWORD`.

**Theo dõi và dữ liệu demo**

15. [ ] Tạo monitor (Q-09) cho `<địa chỉ staging>/actuator/health/readiness`, từ khoá `UP`, mỗi 5 phút, cảnh báo email A.
16. [ ] Tạo tài khoản demo Finance Staff và Maintenance Staff theo Q-10 và đặt mật khẩu.
17. [ ] Chạy workflow `staging-seed.yml` với `dry_run=true`, đọc kết quả, rồi chạy `dry_run=false`.
18. [ ] Gửi thông tin đăng nhập demo cho nhóm qua kênh riêng (không qua repo/issue).
19. [ ] Sau 7 ngày: xuất báo cáo uptime; bấm giờ một lần dựng lại staging (mục tiêu ≤ 30 phút).
