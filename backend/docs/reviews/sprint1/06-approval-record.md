# Approval record, 2026-11-21 (after S1-F01 implementation)

**Type:** Verbatim copy of `ask7.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every `approval_ref` that cites this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approvers as stated in the answers:** Q4a gives the review reference "211126" for the Project Charter, the BA README, `01-ba-decisions.md` and Auth v0.4; Q9 states "Đã được review và xác nhận chính xác do PO". The other answers carry no name; they were addressed to the roles in the summary table.

**Not part of the source lock.** This file is cited from `approval_ref` text only, not from `source_refs`, so recording it does not change the locked source set.

---

# Các mục cần quyết định sau khi làm xong S1-F01 (nền tảng backend)

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>` dưới mỗi câu. Chọn một phương án (A, B, ...), ghi "Đồng ý" nếu theo đề xuất, hoặc ghi ý kiến khác. Cột "Ai quyết" cho biết nên hỏi ai.

**Bối cảnh.** Phần nền tảng backend (S1-F01) đã viết xong và chạy thử đạt trên máy: 102 test đều qua, các bước hướng dẫn cài đặt đều chạy được. Còn lại các điểm dưới đây cần con người quyết định. Nhóm không được tự duyệt các điểm này. Chi tiết kỹ thuật nằm ở `specs/001-platform-foundation/tasks.md` (các mục "Implementation notes").


| Mã | Nội dung                                                                             | Ai quyết                           | Đang chặn                                  |
| --- | ------------------------------------------------------------------------------------- | ----------------------------------- | -------------------------------------------- |
| Q1  | Tên đăng nhập database có phải bí mật không                                  | Chủ dự án                        | Một AC bảo mật                            |
| Q2  | Sửa câu chữ AC-S1-F01-003-05 (401 hay 403)                                         | BA                                  | Đánh dấu AC hoàn thành                  |
| Q3  | Độ dài 3 cột của bảng nhật ký`audit_event`                                    | BA hoặc kiến trúc sư            | Không chặn, nhưng sửa sau thì tốn hơn |
| Q4  | Mã review cho các tài liệu đã sửa, và cho phép sửa 2 tài liệu đang khóa | Chủ dự án                        | Khóa lại danh sách tài liệu nguồn      |
| Q5  | Bằng chứng nào đủ để công nhận 2 AC về CI                                   | Chủ dự án                        | AC-S1-F01-001-04, 001-05                     |
| Q6  | Cách công nhận 21 AC được thực hiện bằng cấu hình                          | Chủ dự án                        | 21 AC của S1-F01                            |
| Q7  | Thời gian chờ khi database mất kết nối, ở môi trường thật                   | Chủ dự án                        | Không chặn (triển khai còn hoãn)        |
| Q8  | Bảy quy tắc kỹ thuật nhỏ cần xác nhận                                         | Trưởng nhóm kỹ thuật, frontend | Không chặn                                 |
| Q9  | Review FND-28 và FND-29                                                              | Chủ dự án                        | S1-F04 (quản lý phòng)                    |

---

## Q1. Tên đăng nhập database có phải là bí mật không?

**Hiện trạng.** Tài liệu cấu hình xếp cả **tên đăng nhập** lẫn **mật khẩu** database vào loại bí mật, nghĩa là không được xuất hiện trong log. Khi chạy thử, nhóm thấy:

- Mật khẩu **không bao giờ** xuất hiện trong log. Điều này đúng ở mọi trường hợp đã thử.
- Khi bật log chi tiết (DEBUG), hai thư viện có in tên đăng nhập. Nhóm đã chặn việc này.
- Khi khởi động **thất bại vì sai mật khẩu**, chính PostgreSQL trả về câu "đăng nhập thất bại cho user "…"", và câu này được ghi vào log. Nhóm không thể sửa thông báo do database gửi về.

**Phương án A (đề xuất).** Coi tên đăng nhập là thông tin **không bí mật**, chỉ mật khẩu là bí mật. Đây là cách làm phổ biến. Nhóm sẽ sửa tài liệu cấu hình và các test cho khớp.

**Phương án B.** Giữ tên đăng nhập là bí mật, và chấp nhận rằng nó lộ ra log **chỉ khi khởi động thất bại**. Ghi rõ ngoại lệ này trong tài liệu.

==> A

---

## Q2. Câu chữ của AC-S1-F01-003-05

**Hiện trạng.** AC này viết: "người chưa đăng nhập gọi bất kỳ API nào, bằng bất kỳ phương thức nào, đều nhận **401**".

Thực tế với các yêu cầu **thay đổi dữ liệu** (POST, PUT, PATCH, DELETE) mà thiếu mã chống giả mạo (CSRF), hệ thống trả **403 `CSRF_INVALID`** trước khi xét đến chuyện đăng nhập. Đây là hành vi đúng:

- AC-S1-F01-008-06 cho phép như vậy.
- S1-F02 **bắt buộc** như vậy cho cả đăng nhập và đăng ký (SD-05, chủ dự án đã duyệt).

Nếu yêu cầu có mã CSRF hợp lệ mà chưa đăng nhập thì vẫn nhận 401 như AC viết.

**Đề xuất.** Sửa câu thành: "… nhận **401**, hoặc **403 `CSRF_INVALID`** với yêu cầu thay đổi dữ liệu không có mã chống giả mạo".

==> Đồng ý

---

## Q3. Độ dài các cột của bảng nhật ký `audit_event`

**Hiện trạng.** Sơ đồ ERD v1 không ghi độ dài của ba cột dưới đây. Nhóm đã tạm dùng các giá trị sau và đánh dấu là "chờ xác nhận":


| Cột          | Ý nghĩa           | Độ dài đang dùng | Ví dụ dài nhất dự kiến                    |
| ------------- | ------------------- | --------------------- | ----------------------------------------------- |
| `event_type`  | Loại sự kiện     | 100 ký tự           | `ROOM_TYPE_CAPACITY_REVISED` (26 ký tự)       |
| `target_type` | Loại đối tượng | 50 ký tự            | `ROOM_ASSIGNMENT` (15 ký tự)                  |
| `target_id`   | Mã đối tượng   | 100 ký tự           | một UUID (36 ký tự) hoặc mã số sinh viên |

Bảng đã được tạo trong lần migration đầu tiên. Nếu cần đổi sau này thì phải viết thêm một migration mới, vì không được sửa migration cũ.

**Đề xuất.** Đồng ý các giá trị trên.

==> Đồng ý

---

## Q4. Mã review cho các tài liệu đã sửa, và cho phép sửa 2 tài liệu đang khóa

**Hiện trạng.** Hệ thống truy vết khóa nội dung các tài liệu nguồn đã được review (mã review hiện tại: 211126). Có ba tài liệu đã được sửa sau lần khóa, theo yêu cầu của anh/chị, nên đang báo "lệch khóa":

- `backend/docs/ba/HUST_Dormitory_Management_Project_Charter_v0.4.md`
- `backend/docs/ba/README.md`
- `backend/docs/reviews/sprint1/01-ba-decisions.md`

Auth v0.4 cũng đang chờ mã review. Trước khi có mã đó, danh sách truy vết vẫn trỏ tới Auth v0.3.

Ngoài ra, hai tài liệu đang khóa có câu **đã lỗi thời** so với code hiện tại. Nhóm **chưa sửa**, vì chúng là tài liệu nguồn:

- `backend/docs/architecture.md`:
  - ghi rằng lỗi 401/403 chưa có định dạng chung (nay đã có);
  - ghi rằng CSRF và CORS chưa được quyết định (nay đã làm theo SD-05);
  - ghi rằng đã có "Render Free Blueprint" (chưa có, vì triển khai còn hoãn).
- `backend/docs/conventions/development.md`:
  - ghi rằng múi giờ tính tiền chưa được quyết định (nay là `Asia/Ho_Chi_Minh` theo Q-17);
  - nhắc tới file hook `.githooks/pre-commit` và mẫu PR, nhưng cả hai đều chưa tồn tại.

**Câu hỏi 4a.** Xin **mã review** (ví dụ số PR hoặc mã biên bản) cho Charter, BA README, `01-ba-decisions.md` và Auth v0.4, để nhóm khóa lại và chuyển danh sách truy vết sang Auth v0.4.

==> 211126

**Câu hỏi 4b.** Có cho phép sửa các câu lỗi thời trong `architecture.md` và `development.md` không? Nếu có, nhóm sẽ sửa rồi xin mã review cho hai file này.

- A. Cho phép sửa (đề xuất).
- B. Không sửa; ghi chú lại là chúng đã lỗi thời.

==> A

---

## Q5. Bằng chứng để công nhận 2 AC về CI (mục C3)

**Hiện trạng.** Hai AC dưới đây nói về hành vi của CI trên GitHub. Một test chạy trên máy không thể chứng minh được chúng:

- AC-S1-F01-001-04: có một test hỏng thì CI phải báo hỏng.
- AC-S1-F01-001-05: không có Docker thì việc build phải thất bại.

**Đề xuất.** Coi hai AC này là hoàn thành khi có **đủ cả hai** điều sau:

1. Test `CiWorkflowTest` qua. Test này kiểm tra file cấu hình CI được viết đúng.
2. Có đường dẫn tới **một lần CI chạy thật** cho thấy đúng sự thất bại đó:
   - với 001-04: một PR thử nghiệm có test cố tình hỏng (không bao giờ merge);
   - với 001-05: job `docker-unavailable`.

==> Đồng ý

---

## Q6. Cách công nhận các AC được thực hiện bằng cấu hình

**Hiện trạng.** Theo quy định truy vết, một AC chỉ được đánh dấu "hoàn thành" khi có **cả code lẫn test**. Có 21 AC của S1-F01 đã có test và test đều qua, nhưng phần thực hiện của chúng **không phải là code Java** mà là:

- file cấu hình (ví dụ: chỉ mở tài liệu API ở môi trường phát triển);
- file CI;
- migration database;
- các luật kiến trúc nằm trong test.

Ví dụ: các AC 001-02 đến 001-06, 002-01 đến 002-05, 007-01 đến 007-05.

**Phương án A (đề xuất).** Với các AC này, chấp nhận liên kết tới file cấu hình, CI hoặc migration (`delivery_links`, `db_links`) thay cho liên kết code. Cần sửa quy định truy vết và công cụ kiểm tra cho khớp.

**Phương án B.** Giữ quy định như cũ. Nhóm sẽ thêm marker truy vết vào trong các file cấu hình để công cụ coi chúng là "code".

==> A

---

## Q7. Thời gian chờ khi database mất kết nối, ở môi trường thật

**Hiện trạng.** Khi database bị dừng, trang kiểm tra "sẵn sàng" (readiness) phải mất **khoảng 31 giây** mới trả "DOWN", vì thời gian chờ mặc định của thư viện kết nối là 30 giây. Trên máy phát triển thì không sao. Ở môi trường thật, hệ thống điều phối có thể coi dịch vụ là "treo" trước khi nhận được câu trả lời.

Việc triển khai đang hoãn (BQ-14), nên chưa cần quyết định giá trị cụ thể.

**Đề xuất.** Ghi nhận điểm này vào danh sách việc cần làm khi triển khai: đặt thời gian chờ ngắn hơn (ví dụ 2–5 giây) cùng lúc với việc chọn nơi triển khai.

==> Đồng ý

---

## Q8. Xác nhận nhanh bảy quy tắc kỹ thuật

Đây là các lựa chọn nhóm đã làm vì tài liệu không nói rõ. Nếu đồng ý tất cả, chỉ cần ghi "Đồng ý cả 7". Nếu không, ghi số mục cần đổi.

1. **Mã lỗi ngoài bảng quy ước.** Khi hệ thống trả một mã HTTP không có trong bảng quy ước (ví dụ 406), trường `error.code` dùng tên chuẩn của mã đó (ví dụ `NOT_ACCEPTABLE`). *Cần frontend xác nhận nếu frontend dựa vào các mã này.*
2. **Yêu cầu từ trang web lạ (CORS).** Hệ thống trả 403 với nội dung văn bản thuần của Spring ("Invalid CORS request"), **không** theo định dạng lỗi chung. Trình duyệt chặn những yêu cầu này nên frontend không đọc được nội dung. Đề xuất: giữ như vậy.
3. **Sắp xếp danh sách.** Tham số `sort` phải ghi cả chiều, ví dụ `name,asc`. Viết `name` một mình sẽ bị trả lỗi 400. Đây đúng là điều tài liệu API ghi.
4. **Múi giờ để trống.** Nếu biến `DMS_BUSINESS_TIMEZONE` có mặt nhưng để trống, dịch vụ **không khởi động** và báo lỗi rõ ràng. Muốn dùng mặc định `Asia/Ho_Chi_Minh` thì bỏ hẳn biến đó.
5. **Đọc dữ liệu đã xóa mềm.** Thao tác đọc dữ liệu đã xóa luôn chạy trong một giao dịch riêng, đúng như thiết kế §4.8. Nếu gọi nó từ bên trong một giao dịch khác, nó sẽ tạm dùng thêm một kết nối database.
6. **Cấm lấy ngày trực tiếp.** Đề xuất thêm một luật tự động cấm code nghiệp vụ gọi `LocalDate.now()`; code phải dùng lịch nghiệp vụ chung. Luật sẽ được thêm khi có module nghiệp vụ đầu tiên.
7. **Ghi nhận muộn.** Bước đối chiếu bảng `audit_event` với ERD v1 (gate G6) lẽ ra phải làm **trước** khi tạo bảng, nhưng nhóm đã ghi lại **sau**. Kết quả đối chiếu: không có sai lệch. Xin chấp nhận việc ghi muộn này.

==> Đồng ý

---

## Q9. Review FND-28 và FND-29 (cho S1-F04, quản lý phòng)

**Hiện trạng.** Đây là hai rủi ro xung đột khi nhiều người thao tác cùng lúc. Thiết kế đã xử lý trong ERD v1 §11, nhưng **chưa có người review**:

- FND-28: sửa sức chứa loại phòng trong lúc có người đang tạo phòng.
- FND-29: xóa hoặc ngừng dùng tòa nhà, hoặc đổi số tầng, trong lúc có người đang tạo phòng.

Lần review ngày 2026-11-21 (mục 3 trong biên bản duyệt) chỉ gồm FND-37, FND-38 và ERD v1 bản sửa 3. S1-F04 chưa thể bắt đầu cho đến khi hai mục này được review.

**Câu hỏi.** Ai sẽ review, và khi nào?

==> Đã được review và xác nhận chính xác do PO

---

## Việc cần anh/chị làm (không phải câu hỏi)

- **Mở một PR** từ nhánh `feat/s1-f01-platform-foundation` vào `main`. Bản mô tả PR đã soạn sẵn. Khi PR được mở, CI sẽ chạy lần đầu, và đây là bằng chứng còn thiếu cho các AC về CI và về image (T018, AC-S1-F01-010-01).
- **Mở thêm một PR thử nghiệm** có một test cố tình hỏng, để chứng minh CI báo hỏng (T018). PR này **không bao giờ merge**; xem xong thì xóa nhánh. Nhóm có thể chuẩn bị sẵn nhánh này nếu anh/chị muốn. ==> Hãy mở nhánh cho chúng tôi
