# Approval record: frontend questions FE-01 to FE-07, 2026-11-24

**Type:** Verbatim copy of the frontend question document as answered by the PO and relayed by the
user on 2026-11-24. It is the evidence behind every reference to this file. Answers are kept
exactly as written; the team did not fill in any answer.

**Approver as stated:** PO (no name or date written in the document).

**FE-08** was asked separately after the spec was revised for FE-01 to FE-07, and answered "A"
(relayed by the user on 2026-11-24; text below). It approves S1-F06 and its 30 ACs.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| FE-01 | "Tạm thời là A…" | The sign-in page shows the contact line. Self-service reset by email replaces it once its flow is documented (BR-AUTH-194). |
| FE-02 | "B" | No warning before the 30-minute idle expiry. On expiry the user goes to sign-in with a notice. |
| FE-03 | "Tạm thời là A" | Staff home blocks per role as proposed. |
| FE-04 | "A" | The backend adds list and detail reads for buildings, room types and rooms in Sprint 1, with the read grants of DEC §4.2. Backend work; not part of S1-F06. |
| FE-05 | "…Được thì B, không thì A" | **OPEN.** Backend and frontend check whether Vietnamese and English can both be supported; if yes B, otherwise A. Until then the interface is Vietnamese and every text lives in one message file. |
| FE-06 | "A" | No consent step in Sprint 1. Before any real deployment, registration gets a consent checkbox with wording from the PO. |
| FE-08 | "A" (relayed as "PO chọn A") | S1-F06 and its 30 ACs approved; AC-S1-F06-004-08 stays `blocked` by OPEN-F06-5. |
| FE-07 | "A" | Constitution 2.1.0 approved, including the Workflow change: contributors open pull requests; the owner reviews, approves and merges. |

---

PHẦN A. GIAO DIỆN VÀ NGHIỆP VỤ

FE-01. Sinh viên quên mật khẩu thì làm gì

Bối cảnh:
- Sprint 1 không có tự đặt lại mật khẩu qua email (BR-AUTH-194, để sau).
- Chỉ System Administrator đặt lại được mật khẩu: hệ thống tạo mật khẩu tạm và hiện một lần (BR-AUTH-192).
- Trang đăng nhập cần một dòng hướng dẫn cho người quên mật khẩu.

Câu hỏi: Dòng hướng dẫn ghi gì, và người dùng liên hệ ai, bằng cách nào?
A (đề xuất). "Quên mật khẩu? Liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm." Anh ghi thêm số điện thoại, email hoặc phòng làm việc nếu muốn hiện.
B. Nội dung khác (ghi rõ).

Trả lời: Tạm thời là A. Sau này sẽ đổi thành đặt lại mật khẩu qua email sau khi có docs cụ thể luồng nà

FE-02. Báo trước khi hết phiên đăng nhập

Bối cảnh:
- Phiên tự hết sau 30 phút không thao tác (BR-AUTH-16). BA spec không nói có cần báo trước hay không.
- Nếu không báo, người đang điền form dài (ví dụ nộp hồ sơ) có thể mất dữ liệu khi bị đăng xuất.

Câu hỏi:
A (đề xuất). Đến phút thứ 28, hiện hộp thoại "Phiên sắp hết. Tiếp tục làm việc?". Bấm "Tiếp tục" thì phiên được tính lại từ đầu.
B. Không báo; hết phiên thì chuyển về trang đăng nhập kèm thông báo.

Trả lời: B

FE-03. Nhân viên đăng nhập xong thấy gì đầu tiên

Bối cảnh: Mỗi vai trò có việc chính khác nhau. FE đề xuất trang đầu tiên như sau, chỉ dùng API đã có:
- Quản lý nhà ở: số hồ sơ sinh viên chờ duyệt, kèm nút mở hàng chờ duyệt.
- Nhân viên lưu trú: dashboard occupancy của các tòa được giao.
- Quản trị hệ thống: số yêu cầu sửa hồ sơ chờ xử lý, kèm ô tìm sinh viên.
- Nhân viên tài chính, bảo trì: lời chào và ô tìm sinh viên (Sprint 1 chưa có việc riêng cho hai vai trò này).
Người có nhiều vai trò thấy các khối của từng vai trò.

Câu hỏi:
A. Đồng ý.
B. Đổi (ghi vai trò nào cần thấy gì).

Trả lời: Tạm thời là A

FE-04. Màn hình quản lý tòa nhà, loại phòng, phòng đang thiếu API đọc

Bối cảnh:
- Backend đã có API tạo, sửa, đổi trạng thái tòa nhà, loại phòng, phòng.
- Chưa có API lấy danh sách hay chi tiết: phần "directory" đang hoãn (AC-S1-F05-002-01). Dashboard occupancy chỉ có dữ liệu giả lập và không trả mã (id).
- Vì vậy FE chưa hiện được danh sách để bấm sửa, và chưa chọn được loại phòng khi tạo phòng. WBS 1.08 lại cần các màn hình này.

Câu hỏi:
A (đề xuất). Backend làm thêm API đọc danh sách và chi tiết trong Sprint 1, với quyền đọc theo bảng DEC §4.2 (Quản lý nhà ở, Nhân viên lưu trú, Tài chính, Bảo trì).
B. Sprint 1 FE chỉ làm dashboard occupancy (chỉ xem); các màn hình quản lý chuyển sang Sprint 2.

Trả lời: A

FE-05. Ngôn ngữ giao diện

Bối cảnh:
- Charter và BA spec không nói giao diện dùng ngôn ngữ nào.
- Câu trả lời quyết định mọi chữ trên màn hình, các thông báo lỗi và hướng dẫn sử dụng (WBS 3.03).

Câu hỏi:
A (đề xuất). Chỉ tiếng Việt.
B. Tiếng Việt và tiếng Anh (có nút đổi ngôn ngữ), ví dụ cho sinh viên quốc tế.

Trả lời: Phần này sẽ động khá nhiều đến cả BE lẫn FE, cần 2 bên dev tìm hiểu xem implement thế nào, có handle được không. Được thì B, không thì A

FE-06. Thông báo về dữ liệu cá nhân khi đăng ký

Bối cảnh:
- Khi nộp hồ sơ, sinh viên khai mã sinh viên, họ tên, số điện thoại, khoa, giới tính.
- BA spec không nói sinh viên có cần đồng ý cho hệ thống xử lý dữ liệu cá nhân hay không. Nghị định 13/2023/NĐ-CP về bảo vệ dữ liệu cá nhân yêu cầu có sự đồng ý của chủ dữ liệu.

Câu hỏi:
A (đề xuất). Sprint 1 chỉ chạy localhost nên chưa cần. Trước khi triển khai thật, thêm ô "Tôi đồng ý cho ký túc xá xử lý dữ liệu cá nhân" ở bước đăng ký, kèm nội dung do anh cung cấp.
B. Thêm ngay trong Sprint 1. Khi đó backend phải lưu thời điểm sinh viên đồng ý.

Trả lời: A

PHẦN B. DUYỆT QUY TRÌNH (trả lời ngắn)

FE-07. Luật frontend trong constitution (bản 2.1.0)

Constitution hiện chỉ áp dụng cho backend. Bản 2.1.0 thêm luật cho frontend:
- FE chỉ gọi API đã chốt.
- Token chỉ để trong cookie HttpOnly.
- Mọi request ghi dữ liệu đều gửi CSRF.
- Mỗi AC của FE có test tự động.
Đồng thời sửa dòng "PR do owner mở" thành "PR do thành viên mở, owner review, duyệt và merge", cho đúng cách nhóm đang làm.

A. Duyệt
B. Cần sửa (ghi ý kiến)

Trả lời:A

FE-08. Tính năng FE đầu tiên S1-F06 (5 story, 30 AC)

Em đã sửa spec theo câu trả lời FE-01 đến FE-07: thêm dòng hướng dẫn quên mật khẩu ở trang đăng nhập, không báo trước khi hết phiên, và trang đầu tiên của nhân viên có khối riêng theo vai trò. Không có quy tắc nghiệp vụ mới; mỗi AC dẫn về AC backend đã duyệt. Chi tiết ở specs/006-frontend-auth-shell/spec.md trên nhánh docs/fe-s1-f06-approval.

A. Duyệt S1-F06 và cả 30 AC
B. Cần sửa (ghi mã AC và ý kiến)

Trả lời: A
