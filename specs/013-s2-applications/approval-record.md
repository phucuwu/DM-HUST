# Approval record: S2-F13 questions F13-BA-01 to F13-BA-03, 2026-12-02

**Type:** Verbatim copy of the BA question document as answered and relayed by the user on
2026-12-02. It is the evidence behind every reference to this file. Answers are kept exactly as
written; the team did not fill in any answer.

**Approver as stated:** BA section of the S2-F13 question document (no name written in the
document).

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| F13-BA-01 | "A" | Before allocation, every Active Accommodation Staff member may handle every application, appeal and intake, regardless of building. Building scope applies from allocation (2.05) onward. |
| F13-BA-02 | "A" | An application's stay dates must lie within the intake's stay dates and may be shorter. |
| F13-BA-03 | "B" | One shared queue for every intake whose allocation is open, ordered by the same rule (score, then application time, then reference). |

---

## Verbatim answers

F13-BA-01 · Phạm vi building khi xử lý đơn chưa xếp phòng
BSP 2.04 §2.3 ghi Accommodation Staff duyệt đơn "within permitted record scope", và §2.5 ghi "any scoped Accommodation Staff member". Scope hiện là theo building (2.03 §2.7), nhưng một đơn chưa có building cho tới khi được xếp phòng. RES-Q05 lại nói "intakes share eligible rooms within staff building scope".
Ví dụ: staff X chỉ được gán building B1. X có được duyệt đơn, duyệt kháng nghị, cấu hình hoặc publish intake, và xem minh chứng hồ sơ của một sinh viên chưa có phòng không?
A. Trước khi xếp phòng, mọi Accommodation Staff đang Active đều xử lý được mọi đơn, kháng nghị và intake, không phụ thuộc building. Scope building chỉ áp dụng từ bước xếp phòng (2.05).
B. Chỉ staff đang được gán ít nhất một building mới xử lý được đơn. Staff chưa được gán building nào thì không xử lý được.
C. Mỗi intake khai báo danh sách building áp dụng. Chỉ staff được gán ít nhất một building trong danh sách đó mới xử lý được đơn của intake.
Hệ quả: A đơn giản nhất. B và C cần thêm dữ liệu hoặc kiểm tra, riêng C thêm một trường cho intake.
Trả lời: A

F13-BA-02 · Ngày ở của đơn so với ngày ở của intake
§2.1 ghi intake có "requested stay dates". §2.2 ghi sinh viên tự nhập ngày ở và ngày phải "valid".
A. Ngày ở của đơn phải nằm trong khoảng ngày ở của intake (có thể ngắn hơn).
B. Ngày ở của đơn phải bằng đúng khoảng của intake; sinh viên không được chọn ngày.
C. Intake chỉ gợi ý; sinh viên nhập bất kỳ khoảng hợp lệ nào (bắt đầu ≤ kết thúc, không chồng với đơn hoặc phòng khác).
Hệ quả: quyết định cách kiểm tra khi nộp và sửa đơn, và ngày dùng để giữ chỗ khi xếp phòng.
Trả lời:A

F13-BA-03 · Hàng chờ khi nhiều intake dùng chung phòng
RES-Q05 cho phép các intake dùng chung phòng. §2.4 xếp hạng trong từng intake.
A. Mỗi intake có hàng chờ riêng. Staff chọn intake khi xếp phòng; giữa các intake không có thứ tự ưu tiên.
B. Một hàng chờ chung cho mọi intake đang mở allocation, xếp theo cùng quy tắc (điểm → thời gian đơn → reference).
C. Intake publish trước được ưu tiên hết, rồi mới tới intake sau.
Hệ quả: quyết định contract hàng chờ giao cho 2.05.
Trả lời:B

---

# Answers by B (contract owner) to S2-F14's requests B-1, B-4 and B-5, 2026-12-06

**Type:** Positions of the S2-F13 owner, relayed by the user on 2026-12-06 in answer to `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md` §5 (branch `docs/s2-f05-spec`). They are B's own design positions on its contract, not an approval of any AC.

| Item | Answer | Effect |
| --- | --- | --- |
| B-1 | "A" (relayed as "Đồng ý") | B declares `AssignmentOverlapProbe` in `application.contract`; D implements it in `accommodation.infrastructure` (L-7). Contract r2 §6. |
| B-4 | Confirmed | The probe counts Allocated and CheckedIn reservation intervals; Cancelled and CheckedOut do not count. Contract r2 §6. |
| B-5 | Confirmed | `preferences` is advisory free text. Contract r2 §2. |

---

# Answers by B to S2-F12's X-1 and X-2, 2026-12-06

**Type:** a verbatim copy of B's answers as recorded in `backend/docs/reviews/sprint2/07-approval-record-s2-f12.md` (on `main`, #46), questions X-1 and X-2. That record states that the user relayed the answered sheet and confirmed that each person had confirmed their answers. The text is copied exactly; the team did not fill in any answer.

| Item | Answer | Effect for S2-F13 |
| --- | --- | --- |
| X-1 | "Chọn r1 có chỉnh sửa" | B's submission, edit and approval call `readLocked` first, in the same transaction, before `intake` and `application`; no cached facts; `readAll` for reads only. Contract r2 §3 and §5 |
| X-2 (C-02) | "Đồng ý" | Reviews keep immutable evidence version references; after closure only pre-cutoff evidence counts in ordinary review |
| X-2 (appeal files) | "Đồng ý" | Appeal files reuse PostgreSQL storage and PDF/JPEG/PNG, at most 5 MB each; the appeal owns its file associations (OPEN-07) |

B's X-1 answer also says that B confirms the callers, the error contract and the round-1 changes in its own documents: contract r2 §3 and §5 and [contracts/http-api.md](contracts/http-api.md).

## Verbatim answers

==> B: (Developer B, WBS 2.04), 2026-12-06): Chọn r1 có chỉnh sửa. `readLocked` là bắt buộc khi nộp, sửa, duyệt đơn hoặc bất kỳ quyết định ghi nào dựa trên điều kiện hợp lệ; gọi trong cùng transaction với lệnh ghi, khóa account rồi student trước intake/application và không đọc lại từ cache. `eligibleForAccommodation()` chỉ true khi là Student, Active, profile đã Approved, enrollment STUDYING. Unknown/staff trả NOT_A_STUDENT và không tiết lộ các facts khác; thiếu hồ sơ hoặc enrollment null thì không eligible. `readAll` phục vụ đọc, không thay thế locked read. B cần xác nhận các caller, error contract và trường hợp sửa đã nêu ở vòng 1; không được coi đây là chữ ký của B.

==> B (dạng C-02): (Developer B), 2026-12-06: Đồng ý. Hợp đồng trả immutable version reference, thời điểm upload/effective và metadata tối thiểu để tái lập quyết định. Quy định thời điểm cutoff của intake, timezone và cách xử lý file thay thế/xóa theo lịch sử; không trả nội dung file hàng loạt. Trước closure, thay đổi evidence trước allocation kích hoạt re-review theo 2.04; sau closure chỉ dùng evidence trước cutoff trong review thông thường, evidence mới đi qua appeal. Kiểm tra quyền và scope ở use case/đường tải file; không tin accountId hoặc timestamp từ client làm bằng chứng quyền truy cập. Giữ được file/version đã được dùng làm căn cứ review.

==> B (dùng chung cách lưu file cho kháng nghị): (Developer B), 2026-12-06 : Đồng ý tái sử dụng cơ chế lưu PostgreSQL và validation PDF/JPEG/PNG, tối đa 5 MB/file theo vòng 1; kiểm tra MIME thực, kích thước và quyền truy cập, không overwrite phiên bản. Appeal sở hữu association và lifecycle của evidence kháng nghị; không trộn quyền truy cập, không cho phép sửa/xóa lịch sử profile hoặc appeal. Không truy cập trực tiếp bảng của module khác.

---

# Approval record: Q1 (PO-F13-01 to PO-F13-05) and F13-BA-04 to F13-BA-06, 2026-12-08

**Type:** Verbatim copy of the question sheet as answered and relayed by the user (B) on
2026-12-08. Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated:** PO for PO-F13-01 to PO-F13-05; BA for F13-BA-04 to F13-BA-06 (no names
written in the sheet).

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| PO-F13-01 | "A" | The PO accepts all 50 ACs of revision 1 as written. This is the `approval_ref` for each AC. ACs that wait for another member stay `blocked` until that part is done. |
| PO-F13-02 | "A" | A-1 confirmed: opening before closing, stay start not after stay end. |
| PO-F13-03 | "A" | A-2 confirmed: only student edits change the application time. |
| PO-F13-04 | "A" | A-3 confirmed: the application records its allocation through the claim, in 2.05's transaction. |
| PO-F13-05 | "A" | Opening an application does not change its status. UnderReview is entered only when an Approved application is edited or its evidence changes. |
| F13-BA-04 | Free text | Only one intake runs at a time. After the intake closes, staff review until a review deadline (default one week after closing, set by staff, must be after closing). Applications not reviewed by the deadline are rejected automatically. The BA will refine the documents this week and asks that the intake is **not coded yet**. |
| F13-BA-05 | "còn" (under the F13-BA-04 model) | No longer a separate question while only one intake runs at a time. Waits for the BA's refined documents. |
| F13-BA-06 | "A, bác kháng nghị" | An upheld appeal also requires STUDYING. If the student is no longer STUDYING, staff rejects the appeal. |

---

## Verbatim answers

F13-BA-04 · Hàng chờ chung: khi nào ứng viên của một intake được vào hàng chờ
Ở F13-BA-03, BA đã chọn một hàng chờ chung cho mọi intake đang mở xếp phòng. BSP §2.4 lại ghi phải đợi duyệt hết đơn nộp đúng hạn rồi mới xếp hạng lần đầu, và quy tắc này áp dụng theo từng intake.
Ví dụ: intake X đã duyệt xong hết đơn, intake Y còn 5 đơn chưa duyệt. Ứng viên của X có được vào hàng chờ chung và được xếp phòng chưa?
A. Có. Mỗi intake vào hàng chờ ngay khi chính intake đó duyệt xong. Intake Y không làm chậm intake X.
B. Không. Phải đợi mọi intake đang mở duyệt xong thì mới xếp hạng lần đầu cho tất cả.
==> Trả lời:t đang hiểu ý agent ở đây intake là 1 đợt mở xét duyệt thuê ktx phải ko ? Nói lại là tại 1 thời điểm chỉ có 1 intake thôi, ko có 2 intake đồng thời diễn ra. Khi thời gian intake kết thúc thì ko nhận thêm hồ sơ nữa. Staff sẽ duyệt hồ sơ cho tới hạn xét duyệt (mặc định là 1 tuần sau khi intake kết thúc, khi tạo intake staff có thể tự chọn ngày làm hạn xét duyệt, nhưng bắt buộc phải sau intake kết thúc). Những hồ sơ staff chưa duyệt + quá hạn rồi thì tự động từ chối. Khi code cố gắng hướng cho agent đừng code cái intake này vội, trong tuần này t sẽ define thêm/refine lại doc cụ thể hơn, hướng đi sẽ hòm hòm như trên 

F13-BA-05 · Hết hạn trong hàng chờ chung
Mỗi intake có thời điểm đóng xếp phòng riêng (RES-Q05).
Ví dụ: intake X đóng xếp phòng ngày 10/12, intake Y đóng ngày 20/12. Đến ngày 11/12, ứng viên của X còn nằm trong hàng chờ chung không?
A. Không. Mỗi ứng viên rời hàng chờ đúng thời điểm đóng xếp phòng của intake mình. Từ 10/12, ứng viên X không xếp phòng được nữa.
B. Khác (ghi rõ):
==> Trả lời: theo logic bên trên thì là còn 

F13-BA-06 · Kháng nghị được chấp nhận có cần kiểm tra STUDYING không
Khi duyệt đơn, sinh viên phải đang có tình trạng học tập STUDYING (BSP §2.3, AC 005-02). Khi một kháng nghị được chấp nhận, đơn cũng chuyển sang Approved, nhưng BSP §2.5 không nói có kiểm tra STUDYING lại hay không.
Ví dụ: đơn của sinh viên X bị từ chối ngày 01/12. Ngày 03/12 X chuyển sang bảo lưu (ON_LEAVE). Ngày 05/12 staff chấp nhận kháng nghị của X.
A. Có kiểm tra. Nếu X không còn STUDYING thì không được chấp nhận kháng nghị theo hướng duyệt đơn. Staff chỉ có thể bác kháng nghị, hoặc chấp nhận nhưng chỉ sửa hồ sơ.
B. Không kiểm tra lúc xử lý kháng nghị. Đơn vẫn Approved, và chỉ bị chặn ở bước xếp phòng (2.05 đã kiểm tra STUDYING).
==> Trả lời: A, bác kháng nghị

Bối cảnh
Spec có 9 user story và 50 acceptance criteria (AC). Mọi AC đều trích nguồn từ BSP 2.04 và các quyết định đã chốt (APP-Q01 đến APP-Q04, F13-BA-01 đến 03, RES-Q05). Theo quy trình, chưa được PO duyệt thì B chưa được viết code cho AC nào.
Việc PO duyệt nội dung AC khác với việc AC có làm được ngay không: một số AC còn chờ phần của A (file minh chứng), của D (xếp phòng) hoặc lead (catalog quyền). Các AC đó vẫn được duyệt nội dung bây giờ, và sẽ code khi phần kia xong.

9 user story
- US-001 Cấu hình và publish đợt nhận đơn (4 AC)
- US-002 Nộp đơn (9 AC)
- US-003 Sinh viên xem đơn của mình (2 AC)
- US-004 Sửa, rút và nộp lại đơn (7 AC)
- US-005 Duyệt đơn (7 AC)
- US-006 Hàng chờ xếp hạng chung, tái lập được (7 AC)
- US-007 Giao ứng viên cho bước xếp phòng (4 AC)
- US-008 Kháng nghị (6 AC)
- US-009 Phân quyền và audit (4 AC)

PO-F13-01 · Duyệt bộ AC
A. Duyệt cả 50 AC như trong spec.
B. Chỉ duyệt các AC không phụ thuộc thành viên khác trước. Các AC còn lại duyệt sau khi phần phụ thuộc xong.
C. Cần sửa: ghi rõ mã AC và nội dung cần sửa.
==> Trả lời:A

PO-F13-02 · Ngày hợp lệ của intake (giả định A-1)
BSP chỉ ghi ngày phải "valid". B hiểu là: thời điểm mở đơn phải trước thời điểm đóng đơn, và ngày bắt đầu ở không được sau ngày kết thúc ở. Intake sai điều này thì không publish được.
A. Đồng ý.
B. Khác (ghi rõ):
==> Trả lời:A

PO-F13-03 · Thời điểm đơn dùng để xếp hạng (giả định A-2)
Chỉ khi sinh viên sửa đơn thì thời điểm đơn mới đổi. Quyết định của nhân viên (duyệt, từ chối, xử lý kháng nghị) không làm đổi. Thời điểm nộp lần đầu luôn được giữ lại.
Ví dụ: nộp ngày 01/12, staff duyệt ngày 03/12 → thời điểm đơn vẫn là 01/12. Sinh viên sửa ngày 04/12 → thời điểm đơn thành 04/12 và đơn phải duyệt lại.
A. Đồng ý.
B. Khác (ghi rõ):
==> Trả lời:A

PO-F13-04 · Đánh dấu "đã xếp phòng" (giả định A-3)
Đơn tự ghi nhận đã được xếp phòng tại đúng thời điểm bước xếp phòng (2.05) nhận đơn đó, trong cùng giao dịch. Module đơn không đọc bảng phòng của 2.05. Nếu việc xếp phòng thất bại thì đơn trở lại nguyên trạng.
A. Đồng ý.
B. Khác (ghi rõ):
==> Trả lời: A

PO-F13-05 · Ý nghĩa trạng thái UnderReview
BSP có trạng thái UnderReview. B hiểu: nhân viên mở đơn ra xem thì trạng thái không đổi, đơn Submitted vẫn duyệt được trực tiếp. Đơn chỉ chuyển sang UnderReview khi một đơn đã Approved bị sinh viên sửa, hoặc minh chứng của đơn đó thay đổi. Khi đó đơn rời hàng chờ cho đến khi được duyệt lại.
A. Đồng ý.
B. Đơn chuyển sang UnderReview ngay khi nhân viên bắt đầu xem.
C. Khác (ghi rõ):
==> Trả lời:A

---

# Approval record: F13-BA-07 to F13-BA-15 (application window), 2026-12-09

**Type:** Verbatim copy of the question sheet "Câu hỏi cho BA về application window (đợt nhận đơn), S2-F13" as answered and relayed by the user (B) on 2026-12-09. Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated:** BA (no name written in the sheet).

**Term:** "application window" in the sheet is the `intake` of this specification and its code.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| F13-BA-07 | "A" | Opening < closing < review deadline < allocation closing. A window out of this order cannot be published. |
| F13-BA-08 | "B" | A new window may open only after the previous window's allocation closing instant. Two windows never allocate at the same time, so the shared queue across intakes (F13-BA-03) and the overlap check between applications of two intakes are no longer needed. |
| F13-BA-09 | Free text | Staff sets the review deadline as a date and time; a date without a time means the end of that day. Read for the default "one week after closing" (F13-BA-04): the end of the seventh day after the closing date (00:00 on the eighth day), the same as the appeal deadline. This reading is B's and is put to the BA for confirmation. |
| F13-BA-10 | "A" | The review deadline is fixed at publication like the other dates (APP-Q03). |
| F13-BA-11 | "A" | At the review deadline, every Submitted and UnderReview application of the window is rejected automatically. |
| F13-BA-12 | "A" | An automatic rejection can be appealed like any rejection. Reason "Quá hạn xét duyệt". The 7-day appeal period counts from the day of the review deadline (BSP §2.5). |
| F13-BA-13 | "A" | The first ranking runs when every timely application has a result, or at the review deadline, whichever comes first. |
| F13-BA-14 | "A" | Candidates leave the queue at the allocation closing instant, as BSP §2.4.9 says. "Còn" in F13-BA-05 means only while the allocation is open. |
| F13-BA-15 | "B" | A published window can be cancelled before its opening instant, when it has no application yet; the cancellation is audited and a new window is created instead. |

## Verbatim answers

Câu hỏi cho BA về application window (đợt nhận đơn), S2-F13

Application window là gì
Application window là một đợt mở cho sinh viên nộp đơn thuê ký túc xá. Mỗi window có:
- thời điểm mở nhận đơn và thời điểm đóng nhận đơn (gọi chung là "thời gian nhận đơn");
- hạn xét duyệt;
- thời điểm đóng xếp phòng (RES-Q05);
- ngày ở mà sinh viên được đăng ký;
- danh sách giấy tờ cho từng diện ưu tiên và chính sách xếp hạng.
Ở câu F13-BA-04, BA đã chốt: mỗi lúc chỉ một window; hết thời gian nhận đơn thì không nhận thêm; staff duyệt đến hạn xét duyệt (mặc định 1 tuần sau khi đóng nhận đơn, staff tự chọn được nhưng phải sau thời điểm đóng); đơn chưa duyệt khi quá hạn thì tự động bị từ chối. Các câu dưới đây làm rõ những chỗ còn chưa nói, hoặc khác với BSP.

F13-BA-07 · Thứ tự các mốc thời gian của một window
Ví dụ: mở nhận đơn 1/7, đóng nhận đơn 15/7, hạn xét duyệt 22/7, đóng xếp phòng 15/8.
A. Bắt buộc: mở < đóng < hạn xét duyệt < đóng xếp phòng. Window sai thứ tự thì không publish được.
B. Chỉ bắt buộc mở < đóng < hạn xét duyệt. Đóng xếp phòng chỉ cần sau đóng nhận đơn (có thể trước hạn xét duyệt).
C. Khác (ghi rõ):
==> Trả lời: A

F13-BA-08 · "Mỗi lúc chỉ một window" tính theo mốc nào
Ví dụ: window HK1 đóng nhận đơn 15/7, hạn xét duyệt 22/7, đóng xếp phòng 15/8. Staff muốn publish window HK2 mở nhận đơn ngày 1/8.
A. Chỉ cấm hai thời gian nhận đơn chồng nhau. HK2 mở 1/8 được, dù HK1 còn đang xếp phòng tới 15/8.
B. Window mới chỉ được mở nhận đơn sau khi window trước đóng xếp phòng. HK2 mở 1/8 bị từ chối; sớm nhất là sau 15/8.
C. Mỗi lúc chỉ có một window chưa kết thúc, kể cả bản nháp chưa publish.
Hệ quả: với A, có lúc hai window cùng xếp phòng, nên vẫn cần hàng chờ chung (F13-BA-03) và kiểm tra trùng ngày ở giữa đơn của hai window. Với B hoặc C thì hai việc này bỏ được.
==> Trả lời: B

F13-BA-09 · Hạn xét duyệt mặc định là thời điểm nào
"Mặc định 1 tuần sau khi đóng nhận đơn". Ví dụ: đóng nhận đơn 15/7 lúc 17:00 (giờ Việt Nam).
A. Đúng 7 ngày sau thời điểm đóng: 22/7 lúc 17:00.
B. Hết ngày thứ 7, giống cách tính hạn kháng nghị: tới 00:00 ngày 23/7.
Khi staff tự chọn hạn: chọn cả ngày và giờ, hay chỉ chọn ngày (tính tới hết ngày đó)?
==> Trả lời: cho chọn cả ngày và giờ, không chọn giờ thì mặc định là tính tới hết ngày

F13-BA-10 · Có được sửa hạn xét duyệt sau khi publish không
APP-Q03: chính sách và các mốc của window cố định từ lúc publish.
Ví dụ: hạn xét duyệt 22/7, tới 20/7 còn 200 đơn chưa duyệt.
A. Không. Hạn xét duyệt cố định như các mốc khác.
B. Được lùi hạn (không được rút ngắn), và chỉ trước khi hạn cũ tới. Mỗi lần sửa được ghi lại.
C. Khác (ghi rõ):
==> Trả lời:A

F13-BA-11 · Đơn nào bị tự động từ chối khi tới hạn xét duyệt
Lúc tới hạn, đơn chưa có kết quả có thể ở trạng thái Submitted (chưa duyệt lần nào) hoặc UnderReview (đã được duyệt, rồi sinh viên sửa đơn hoặc đổi minh chứng trước khi đóng nhận đơn).
Ví dụ: đơn của X được duyệt 10/7, X sửa đơn 14/7 nên đơn về UnderReview, tới 22/7 staff vẫn chưa duyệt lại.
A. Cả Submitted và UnderReview đều bị tự động từ chối.
B. Chỉ Submitted bị tự động từ chối. UnderReview vẫn chờ staff duyệt, không có hạn.
C. Khác (ghi rõ):
==> Trả lời:A

F13-BA-12 · Đơn bị tự động từ chối có được kháng nghị không
A. Có, như từ chối thường. Lý do ghi là "Quá hạn xét duyệt". Hạn kháng nghị 7 ngày tính từ ngày tới hạn xét duyệt (BSP §2.5).
B. Không được kháng nghị. Sinh viên chỉ chờ window sau.
==> Trả lời: A

F13-BA-13 · Khi nào xếp hạng lần đầu và bắt đầu xếp phòng
BSP §2.4.1: sau khi đóng nhận đơn, phải duyệt hết đơn nộp đúng hạn rồi mới xếp hạng lần đầu.
Ví dụ: đóng nhận đơn 15/7, hạn xét duyệt 22/7. Staff duyệt xong mọi đơn ngày 19/7.
A. Xếp hạng lần đầu ngay khi mọi đơn đã có kết quả: staff duyệt xong (19/7) hoặc tới hạn xét duyệt, tùy mốc nào tới trước.
B. Luôn đợi tới hạn xét duyệt (22/7), kể cả khi staff đã duyệt xong sớm.
==> Trả lời:A

F13-BA-14 · Hàng chờ sau thời điểm đóng xếp phòng
BSP §2.4.9 ghi: tới thời điểm đóng xếp phòng thì hàng chờ hết hạn. Ở F13-BA-05, BA trả lời là ứng viên "còn" trong hàng chờ.
Ví dụ: window HK1 đóng xếp phòng 15/8. Sinh viên Y đã được duyệt nhưng chưa có phòng. Ngày 16/8 thì sao?
A. Y rời hàng chờ từ 15/8, đúng như BSP. Muốn ở thì nộp đơn ở window sau. "Còn" ở F13-BA-05 chỉ có nghĩa là còn trong lúc window chưa đóng xếp phòng.
B. Y vẫn trong hàng chờ và được xếp phòng tiếp sau 15/8. Thời điểm đóng xếp phòng không chặn nữa.
C. Y được chuyển sang hàng chờ của window sau.
==> Trả lời: A

F13-BA-15 · Hủy window đã publish
Ví dụ: staff publish window ngày 20/6, mở nhận đơn 1/7, rồi phát hiện nhập sai ngày ở. APP-Q03 không cho sửa sau khi publish.
A. Không hủy được. Window vẫn chạy như đã publish.
B. Được hủy trước thời điểm mở nhận đơn (lúc đó chưa có đơn nào), rồi tạo window mới. Việc hủy được ghi lại.
C. Khác (ghi rõ):
==> Trả lời:B

---

# Go-ahead to start the intake work, 2026-12-09

**Type:** the user's (B's) message after the F13-BA-07 to 15 answers were recorded, copied exactly: "Bắt đầu được rồi, còn câu hỏi gì cần tôi hỏi lại thì soạn text ra đi". The message names no role.

**Effect:** read as lifting the F13-BA-04 hold, so slice S0 (schema and module skeleton) starts on branch `feat/s2-applications-s0`. It does not accept the revision 4 ACs (Q9, PO) or the two new `intake` columns (G6 re-check, architect): S0 writes the tables as approved at G6 (14 AR-2), and the revision 4 columns come later in their own changeset. Q10 asks the BA to confirm the go-ahead in writing.

---

# Answer to F13-BA-17 (default review deadline), 2026-12-09

**Type:** the user's (B's) message, copied exactly: "Cách 1". It answers F13-BA-17 as explained to the user the same day: "Cách 1" is the end of the seventh day after the closing date (closing 15 July 17:00 → deadline 23 July 00:00); "Cách 2" was exactly seven days after the closing instant (22 July 17:00). The message names no role; the question was addressed to the BA.

| Item | Answer | Effect |
| --- | --- | --- |
| F13-BA-17 | "Cách 1" | Assumption A-6 is confirmed as relayed: the default review deadline is 00:00 Vietnam time of the eighth day after the closing date. AC-S2-F13-001-05 keeps its text and still waits for the PO (Q9). |

---

# BA lifts the hold on the intake, 2026-12-09

**Type:** the user's (B's) message, copied exactly: "BA bảo bỏ cái hoãn đi". It relays the BA's answer to Q10 / F13-BA-16.

| Item | Answer | Effect |
| --- | --- | --- |
| F13-BA-16 | "bỏ cái hoãn đi" (BA, relayed) | The F13-BA-04 hold on coding the intake is lifted. ACs whose only blocker was the hold and whose text the PO accepted (PO-F13-01) become `ready`: 001-03, 002-03, 002-04, 006-06. The revision 4 ACs stay `draft` until the PO accepts them (Q9). |

---

# Approval record: PO-F13-06 to 08 and AR-F13-09, 10, 2026-12-09

**Type:** the user's (B's) message, copied exactly: "1. Duyệt\n2. Duyệt". It answers the numbered list B's agent sent the same day, whose items read:

1. "**PO duyệt 12 AC** (câu PO-F13-06, 07, 08 tôi đã soạn). Chưa duyệt thì phần lớn S1 và việc tự động từ chối chưa được code."
2. "**Kiến trúc sư duyệt 2 cột mới** (AR-F13-09, 10). Chặn phần hạn xét duyệt và hủy window."

**Approver as stated in the items:** item 1 the PO, item 2 the architect. The message names no person.

The questions, as drafted and sent to the user on 2026-12-09 (option A was the proposal in each):

- **PO-F13-06:** accept the 11 revision 4 ACs 001-01, 001-02, 001-04, 001-05, 001-06, 001-07, 002-05, 002-07, 005-06, 005-08, 006-02. A. Accept all 11. B. Changes needed.
- **PO-F13-07:** appeal period after an automatic rejection (A-7): a deadline of 23 July 00:00 rejects on 23 July, so the appeal is open to the end of 30 July. A. Agree. B. Count from 22 July.
- **PO-F13-08:** accept AC-S2-F13-008-07 (an upheld appeal requires STUDYING, F13-BA-06). A. Accept. B. Changes needed.
- **AR-F13-09:** add `intake.review_deadline` (required to publish, between `closes_at` and `allocation_closes_at`) and `intake.cancelled_at`, `cancelled_by` (set only before `opens_at`), each in its own changeset. A. Agree. B. Other.
- **AR-F13-10:** drop the EXCLUDE constraint of 14 AR-4 and the cross-intake overlap check, since two intakes never allocate together (F13-BA-08 "B"); the per-intake partial unique index stays. A. Drop. B. Keep 14 AR-4.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| PO-F13-06 | "Duyệt" (A) | The 11 revision 4 ACs are accepted; each carries this `approval_ref`. |
| PO-F13-07 | "Duyệt" (A) | A-7 confirmed. |
| PO-F13-08 | "Duyệt" (A) | AC-S2-F13-008-07 accepted (Q8). |
| AR-F13-09 | "Duyệt" (A) | **G6 OPEN** for `application-007` (`review_deadline`) and `application-008` (`cancelled_at`, `cancelled_by`). |
| AR-F13-10 | "Duyệt" (A) | 14 AR-4 is superseded: no EXCLUDE constraint on applications and no cross-intake overlap check. `uq_application_active_per_intake` remains the guard. |

---

# B confirms B-2, B-3 and B-6, and cites the source for Q8-B-2, 2026-12-17

**Type:** the user's (B's) message, copied exactly: "Đồng ý cả ba". It answers B's agent, which asked whether B agrees with the three positions relayed in `backend/docs/reviews/sprint2/01-approval-record-s2-f05.md` (B-2, B-3, B-6). The round 8 answers (Q8-B-1, Q8-B-2, Q8-LD-1, Q8-D-1) are recorded by D in `backend/docs/reviews/sprint2/18-approval-record-s2-f14.md` (branch `docs/s2-f14-round8-record`, not yet on `main`).

**Approver as stated:** B (Developer B, owner of `allocation-queue.md`).

| Item | Answer | Effect |
| --- | --- | --- |
| B-2 | "Đồng ý" | B's own position: the claim reads the `Clock` after locking the application, so `claim` takes no `Instant now`. D rechecks the cutoff after its last room lock. Contract r2 §3 already says this. |
| B-3 | "Đồng ý" | B's own position: the per-student key is the platform advisory transaction lock on a namespace and the student UUID, after `room` in the L-2 order. Contract r2 §5. |
| B-6 | "Đồng ý" | B's own position: the claim refuses an Inactive account (`ACCOUNT_INACTIVE`, with BA-5). B's references to D's data-model finding use DR-02. |
| Q8-B-2 source | — | `allocationClosesAt` cannot change after publish: spec.md US-S2-F13-001 Postconditions; AC-S2-F13-001-02; `contracts/http-api.md` `409 INTAKE_PUBLISHED`; `Intake.edit` calls `requireDraft()` (`modules/application/domain/Intake.java`). Intake cancellation is allowed only before `opens_at`, when no claim can run. |

---

# Frontend lead freezes the S3 student DTOs, 2026-12-19

**Type:** the user's message, copied exactly: "Duyệt, ghi đóng băng". It answers B's agent, which proposed the shapes in [contracts/http-api.md](contracts/http-api.md) "Student DTOs (S3)" (commit `951687e1`) and asked for approval, naming two choices: `allocated` is a boolean without `allocatedAt`, and only the total `score` is returned, not the points per category.

**Approver as stated:** the frontend lead (the user also acts as Developer B).

| Item | Answer | Effect |
| --- | --- | --- |
| S3 student DTOs | "Duyệt" | `SubmitApplicationRequest`, `EditApplicationRequest`, `WithdrawApplicationRequest`, `OwnApplication` and `OwnApplicationPage` are frozen as written (constitution §VI). A field change after this needs the frontend lead again. Satisfies the DTO item of tasks T027 and closes analysis S3-L1. |

---

# G5 for slice S3 accepted, 2026-12-19

**Type:** the user's message, copied exactly: "Duyệt G5 cho S3, làm tiếp đi". It answers B's agent, which asked whether the reviewer accepts G5 for S3: [tasks.md](tasks.md) T027 to T051 and the S3 part of [analysis-report.md](analysis-report.md) (PR #124). The lead and the BA had asked B to review and merge B's own PRs.

**Approver as stated:** the user, as reviewer of PR #124 (Q8-LD-3).

| Item | Answer | Effect |
| --- | --- | --- |
| G5, slice S3 | "Duyệt" | G5 PASS for S3. The G5 item of T027 is met. S3-M2 (002-08) is still open for the lead. |

---

# G5 for slice S4 accepted and S4 staff DTOs frozen, 2026-12-20

**Type:** the user's message, copied exactly: "Duyệt cả hai". It answers B's agent, which asked whether the user accepts G5 for S4 ([tasks.md](tasks.md) T052 to T074 and the S4 part of [analysis-report.md](analysis-report.md), PR #141) and freezes the staff DTOs and `REVIEW_CLOSED` of [contracts/http-api.md](contracts/http-api.md) "Staff DTOs (S4)".

**Approver as stated:** the user, as reviewer (Q8-LD-3) and frontend lead.

| Item | Answer | Effect |
| --- | --- | --- |
| G5, slice S4 | "Duyệt" | G5 PASS for S4. The G5 item of T052 is met. S4-H1 (lead), S4-H2 (A) and S4-H3 (architect) stay open. |
| S4 staff DTOs | "Duyệt" | `ApplicationSummary`, `StaffApplication`, `Appeal`, their pages and the request bodies `ApproveRequest`, `RejectRequest`, `FileAppealRequest`, `UpholdRequest`, `DismissRequest` are frozen as written (constitution §VI), with `REVIEW_CLOSED` (409). Closes S4-M1 and S4-M2. |

---

# G5 for slices S5 and S6 accepted and queue DTOs frozen, 2026-12-20

**Type:** the user's message, copied exactly: "2. Duyệt". It answers B's agent, which listed as item 2: G5 for S5 and S6 ([tasks.md](tasks.md) T075 to T104 and the S5 and S6 parts of [analysis-report.md](analysis-report.md), PR #143) and the freeze of `QueueEntry`.

**Approver as stated:** the user, as reviewer (Q8-LD-3) and frontend lead.

| Item | Answer | Effect |
| --- | --- | --- |
| G5, slices S5 and S6 | "Duyệt" | G5 PASS for S5 and S6. The G5 items of T075 and T096 are met. |
| Queue DTOs | "Duyệt" | `QueueEntry` and `QueueEntryPage` of [contracts/http-api.md](contracts/http-api.md) "Queue DTOs (S5)" are frozen as written (constitution §VI). Closes S5-M1. |

Still open: S5-H1 and S6-H1 (architect), OPEN-04 / S5-H2 (lead), S6-H2 (A). T075 and T096 stay open until they are answered.

---

# Architect, lead and A answers relayed for S5 and S6, 2026-12-22

**Type:** the user's message, copied exactly: "Architect đã duyệt / Lead đã duyệt / A cũng đã duyệt". It answers B's agent, which had drafted three requests for the user to send: to the architect (S5-H1, S6-H1), to the lead (OPEN-FE-1, OPEN-04) and to A (notification-producer r1). The user relays the answers; the original messages are not in the repository. The reviewer of this PR may ask each approver to confirm on the PR.

**Approvers as relayed:** the architect, the lead, and A (2.08).

| Item | Approver | Answer as relayed | Effect |
| --- | --- | --- | --- |
| S5-H1 | Architect | "đã duyệt" | `queue_calculation.intake_id` (uuid, nullable, FK `intake`) and the unique partial index on `(intake_id) WHERE trigger = 'INITIAL_RANKING'` in a new changeset are accepted (G6). |
| S6-H1 | Architect | "đã duyệt" | Tables `application_outcome` and the one-row `application_outcome_sequence` are accepted (G6); the counter row is taken FOR UPDATE as the last lock of every 2.04 decision transaction. |
| OPEN-FE-1 | Lead | "đã duyệt" | The S1 to S4 routes of [contracts/http-api.md](contracts/http-api.md) are `AGREED`. |
| OPEN-04 (S5-H2) | Lead | "đã duyệt" | OPEN-04 is closed; 004-03, 004-05, 004-07, 006-07 and 007-01 to 007-04 may leave `blocked` when S5 ships their code and tests. |
| r1 (S6-H2, OPEN-09) | A | "đã duyệt" | [contracts/notification-producer.md](contracts/notification-producer.md) r1 is accepted as written; OPEN-09 is closed. |

With G5 (2026-12-20), every entry criterion of T075 and T096 is now met.

---

# G5 for slice S7 accepted, lead and A answers relayed, 2026-12-27

**Type:** two messages of the user, copied exactly. "Duyệt hết", after B's agent reported that S7 waits for G5 and for S7-H1 to S7-H3. Then "Cả hai đã đồng ý", in answer to whether the lead and A agree to S7-H1 to S7-H3. The user relays the answers of the lead and A; the original messages are not in the repository. The reviewer of this PR may ask each approver to confirm on the PR.

**Approvers as stated:** the user, as reviewer (Q8-LD-3) and frontend lead; as relayed, the lead and A.

| Item | Approver | Effect |
| --- | --- | --- |
| G5, slice S7 | User, as reviewer | G5 PASS for S7: [tasks.md](tasks.md) T106 to T115 and the S7 part of [analysis-report.md](analysis-report.md). |
| S7-H1 | Lead and A (relayed) | A file supports disability when its slot starts with `disability`, hardship when it starts with `hardship`. The profile page uses these prefixes. No schema or DTO change. |
| S7-H2 | Lead (relayed) | A point of 1 needs at least one accepted reference of that category; a point of 0 needs none. |
| S7-H3 | Lead (relayed) and the user as frontend lead | The two staff evidence routes are agreed, as written in [contracts/http-api.md](contracts/http-api.md) "Evidence routes (S7)". |

**Not met yet:** T106 also asks that the S5 and S6 PRs are merged. T106 stays open and no S7 code starts before that, or before the reviewer changes that criterion.

---

# T106 entry criterion of S7 changed, 2026-12-28

**Type:** the user's message, copied exactly: "Code S7 luôn". It answers B's agent, which asked whether S7 may be coded on the stacked branches without waiting for the merge of the S5 and S6 PRs.

**Approver as stated:** the user, as reviewer (Q8-LD-3).

**Effect:** the last criterion of T106 is now "the S5 and S6 PRs are open with green CI, and S7 is stacked on them". The S7 PRs merge after them. With the approvals of 2026-12-27, T106 passes.

---

# S4-H2 (C-02 change notice), G6 of the appeal files and slice S8, 2026-12-28

**Type:** one message of the user, copied exactly: "Thanh bảo tôi làm luôn / Architect cũng duyệt luôn rồi. Làm nốt đi" (two lines). It answers two drafts of B's agent, one for A (Thanh) and one for the architect. The user relays both answers; the original messages are not in the repository. The reviewer of the PR may ask each approver to confirm on it.

| Item | Approver | Effect |
| --- | --- | --- |
| S4-H2, change notice in the student module | A (relayed) | B builds it, as proposed: an interface in `student.contract`, called by `ManageProfileEvidenceHandler` for an upload and a removal, in the same transaction, after the student row is locked. `student` does not depend on `application`. |
| Upload page for priority documents on the profile | A (relayed) | B builds it, in S2-F18. |
| G6, `application_appeal_file` | Architect (relayed) | The table as proposed, in [data-model.md](data-model.md). At most 5 files per appeal. |
| Slice S8 | User, as reviewer | "Làm nốt đi": code S8 now. The user had seen the proposal above, not yet the task list T116 to T125, which was written after the message and before the code. **The reviewer confirms G5 on the PR.** |
