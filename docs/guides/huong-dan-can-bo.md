# Hướng dẫn sử dụng cho cán bộ

Baseline: dd7bd030 (ảnh chụp ngày 30/12/2026 từ ứng dụng chạy thật, profile `local`, dữ liệu giả) · Tính năng: S3-F21 (WBS 3.03) · Trạng thái: bản nháp

## Giới thiệu

Tài liệu này dành cho cán bộ dùng Hệ thống quản lý Ký túc xá Bách khoa (giao diện web "KTX Bách khoa"), gồm năm vai trò: **Quản trị hệ thống**, **Quản lý nhà ở**, **Nhân viên lưu trú**, **Nhân viên tài chính** và **Nhân viên bảo trì**. Một tài khoản có thể có nhiều vai trò; khi đó bạn thấy mọi màn hình của các vai trò đó.

Cách đọc:

- Bắt đầu bằng bảng "Vai trò và công việc" để biết vai trò của bạn làm được việc nào, rồi đọc "Đăng nhập lần đầu".
- Mỗi việc trên màn hình có mã riêng (CB-01, CB-02, …) và nằm dưới vai trò chính của nó. Việc dùng chung cho nhiều vai trò nằm ở "Phần chung cho mọi vai trò". Mục của từng vai trò nhắc lại các việc vai trò đó làm được.
- Mỗi việc gồm: mục đích, ai dùng được, các bước, kết quả và các thông báo thường gặp. Chữ in đậm là tên nút, ô nhập hoặc mục menu đúng như trên màn hình (tiếng Việt); chữ trong ngoặc kép là thông báo hệ thống hiển thị.
- Dữ liệu ví dụ đều là dữ liệu giả (ví dụ sinh viên `Nguyễn Văn A`, mã sinh viên `20250001`, email `sinhvien01@example.edu`). Không ghi mật khẩu thật vào tài liệu; "mật khẩu của bạn" là mật khẩu bạn tự đặt.
- Giao diện có hai ngôn ngữ, **Tiếng Việt** và **English**: chuyển ở góc trên bên phải trang đăng nhập, hoặc trong menu người dùng (bấm vào tên của bạn ở góc trên bên phải, dòng **Ngôn ngữ**).
- Nếu mở một trang không dành cho vai trò của bạn, hệ thống hiện "Bạn không có quyền xem trang này" và "Trang này dành cho vai trò khác trong hệ thống. Nếu bạn cần truy cập, hãy liên hệ Ban quản lý ký túc xá." Bấm **Về trang chủ**.
- Các chức năng đã có ở máy chủ nhưng chưa có màn hình được liệt kê ở cuối tài liệu, mục "Chức năng chưa có trên giao diện".

## Vai trò và công việc

"Có": mở được màn hình và dùng mọi thao tác màn hình đó có cho vai trò. "Chỉ xem": mở được màn hình nhưng không thay đổi dữ liệu. "Không": không thấy mục menu và không mở được màn hình.

| Việc | Quản trị hệ thống | Quản lý nhà ở | Nhân viên lưu trú | Nhân viên tài chính | Nhân viên bảo trì |
| --- | --- | --- | --- | --- | --- |
| CB-01 Đăng nhập, đăng nhập lần đầu bằng mật khẩu tạm | Có | Có | Có | Có | Có |
| CB-02 Trang chủ cán bộ | Có | Có | Có | Có | Có |
| CB-03 Tìm sinh viên, mở hồ sơ sinh viên | Có | Chỉ xem | Chỉ xem | Chỉ xem | Chỉ xem |
| CB-04 Duyệt hồ sơ sinh viên | Không | Có | Không | Không | Không |
| CB-05 Yêu cầu sửa hồ sơ | Có | Không | Không | Không | Không |
| CB-06 Tòa nhà | Không | Có | Chỉ xem | Chỉ xem | Chỉ xem |
| CB-07 Loại phòng | Không | Có | Chỉ xem | Chỉ xem | Không |
| CB-08 Phòng | Không | Có | Chỉ xem | Chỉ xem | Chỉ xem |
| CB-09 Tình hình chỗ ở | Không | Có | Có | Không | Không |
| CB-10 Lịch sử phòng (giá thuê, sức chứa) | Không | Có | Có | Không | Không |
| CB-11 Quản lý đợt đăng ký | Không | Không | Có | Không | Không |
| CB-12 Xét duyệt hồ sơ đăng ký | Không | Không | Có | Không | Không |
| CB-13 Khiếu nại | Không | Không | Có | Không | Không |

Ghi chú:

- CB-03: Nhân viên tài chính và Nhân viên bảo trì chỉ tìm được theo mã sinh viên, họ tên hoặc email, không có bộ lọc. Các trường hiện trong hồ sơ sinh viên do máy chủ quyết định theo vai trò.
- CB-04 và CB-05: xem ghi chú về quyết định vai trò Sprint 2 ở hai mục đó.
- CB-09: màn hình này chỉ để xem số liệu; máy chủ chỉ trả các tòa mà tài khoản được phép xem.

## Đăng nhập lần đầu

**Tài khoản cán bộ mới hoặc vừa được đặt lại mật khẩu.** Bạn nhận một mật khẩu tạm từ Quản trị hệ thống. Đăng nhập bằng email và mật khẩu tạm đó (CB-01). Hệ thống tự mở trang **Đổi mật khẩu** với thông báo "Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi tiếp tục." Cho đến khi đổi xong, bạn không mở được trang nào khác (vẫn đăng xuất được). Nhập mật khẩu tạm vào **Mật khẩu hiện tại**, đặt **Mật khẩu mới** (từ 8 đến 64 ký tự), nhập lại vào **Nhập lại mật khẩu mới**, rồi bấm **Đổi mật khẩu**.

**Quên mật khẩu.** Trang đăng nhập ghi: "Quên mật khẩu? Liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm." Chức năng tự lấy lại mật khẩu chưa có màn hình (xem CB-96).

**Quản trị hệ thống đầu tiên (dành cho người vận hành).** Tài khoản Quản trị hệ thống đầu tiên không tạo trên giao diện. Người vận hành đặt ba biến môi trường trước lần khởi động đầu tiên trên cơ sở dữ liệu trống: `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_FULL_NAME` và `DMS_BOOTSTRAP_ADMIN_PASSWORD`. Hệ thống tạo tài khoản này một lần. Mật khẩu ban đầu phải đổi ở lần đăng nhập đầu tiên, theo đúng các bước ở trên. Không ghi giá trị của các biến này vào tài liệu, tin nhắn hay kho mã. Ý nghĩa từng biến xem ở [tài liệu cấu hình](../technical/configuration.md).

## Phần chung cho mọi vai trò

### CB-01 Đăng nhập, đăng xuất và đổi mật khẩu

> Ảnh màn hình: trang **Đổi mật khẩu** giống trang của sinh viên ([ảnh SV-03](images/SV-03-desktop.png)). Ảnh trạng thái "mật khẩu tạm" chưa chụp được vì mật khẩu tạm chỉ gửi qua email.

**Mục đích.** Vào hệ thống, đổi mật khẩu (kể cả lần đầu bằng mật khẩu tạm) và thoát ra.

**Ai dùng được.** Mọi vai trò.

**Các bước.**

1. Mở trang **Đăng nhập Ký túc xá Bách khoa**, nhập **Email** và **Mật khẩu**, bấm **Đăng nhập** (nút hiện "Đang đăng nhập…").
2. Nếu đang dùng mật khẩu tạm, làm theo "Đăng nhập lần đầu" ở trên.
3. Muốn đổi mật khẩu lúc khác: bấm vào tên của bạn ở góc trên bên phải, chọn **Đổi mật khẩu**, nhập **Mật khẩu hiện tại**, **Mật khẩu mới**, **Nhập lại mật khẩu mới**, bấm **Đổi mật khẩu**.
4. Đăng xuất: bấm vào tên của bạn ở góc trên bên phải, chọn **Đăng xuất**.

**Kết quả.** Sau khi đăng nhập, **Trang chủ** mở ra (CB-02), hoặc trang bạn định mở trước đó. Sau khi tự đổi mật khẩu, hiện "Đã đổi mật khẩu. Các thiết bị khác đã bị đăng xuất." Sau khi đăng xuất, bạn về trang đăng nhập.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Email hoặc mật khẩu không đúng." | Kiểm tra lại email và mật khẩu. |
| "Tài khoản này không dùng được. Hãy liên hệ Ban quản lý ký túc xá." | Tài khoản không dùng được; liên hệ Quản trị hệ thống. |
| "Bạn thử quá nhiều lần. Hãy thử lại sau." | Đợi một lúc rồi thử lại. |
| "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại." | Đăng nhập lại. |
| "Mật khẩu hiện tại không đúng." | Nhập đúng mật khẩu đang dùng hoặc mật khẩu tạm. |
| "Mật khẩu phải có từ 8 đến 64 ký tự." / "Hai mật khẩu không giống nhau." | Sửa mật khẩu mới cho đúng độ dài và trùng ở hai ô. |
| "Mật khẩu này không dùng được (quá phổ biến hoặc sai độ dài). Hãy chọn mật khẩu khác." | Chọn mật khẩu khác. |
| "Chưa đăng xuất được. Hãy thử lại." | Bấm lại **Đăng xuất**. |

### CB-02 Trang chủ cán bộ

![CB-02: máy tính](images/CB-02-desktop.png)

**Mục đích.** Xem vai trò của bạn và số việc đang chờ.

**Ai dùng được.** Mọi vai trò.

**Các bước.**

1. Chọn **Trang chủ** ở menu bên trái (trên điện thoại, bấm biểu tượng menu ở góc trên bên trái trước).
2. Xem lời chào "Xin chào, …" và dòng **Vai trò**.
3. Bấm vào khối của vai trò bạn để mở việc tương ứng:
   - Quản lý nhà ở: khối **Hồ sơ sinh viên chờ duyệt** (số hồ sơ), mở CB-04;
   - Quản trị hệ thống: khối **Yêu cầu sửa hồ sơ chờ xử lý** (số yêu cầu), mở CB-05;
   - Nhân viên lưu trú: khối **Tình hình chỗ ở các tòa được giao** với bảng **Tòa**, **Tổng chỗ**, **Đã đặt**, **Đang ở**, **Còn trống**; bấm **Xem chi tiết** để mở CB-09.

**Kết quả.** Trang chủ hiện các khối theo vai trò. Nhân viên tài chính và Nhân viên bảo trì chỉ thấy lời chào và vai trò; dùng menu bên trái để mở màn hình.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không tải được số liệu." | Bấm **Thử lại** trong khối đó. |
| "Bạn chưa được giao tòa nào." | Nhân viên lưu trú chưa được giao tòa; liên hệ người phân công. |
| "Chưa có dữ liệu chỗ ở." | Chưa có số liệu chỗ ở; xem lại sau. |
| Nhãn "Dữ liệu mẫu" | Số liệu là dữ liệu mẫu của môi trường phát triển, không phải số liệu thật. |

### CB-03 Tìm sinh viên và mở hồ sơ sinh viên

![CB-03: máy tính](images/CB-03-desktop.png)

![CB-03: điện thoại](images/CB-03-phone.png)

**Mục đích.** Tìm một sinh viên và xem hồ sơ. Quản trị hệ thống còn sửa được hồ sơ đã duyệt, lưu trữ hoặc kích hoạt lại tài khoản và đặt lại mật khẩu của sinh viên.

**Ai dùng được.** Mọi vai trò cán bộ. Chỉ Quản trị hệ thống có các nút thay đổi.

**Các bước tìm.**

1. Chọn **Sinh viên** ở menu.
2. Ở ô **Tìm theo**, chọn **Họ tên**, **Mã sinh viên** hoặc **Email**; nhập từ khóa vào ô "Nhập tên, MSSV hoặc email" (ví dụ `20250001`); bấm **Tìm**.
3. Quản trị hệ thống, Quản lý nhà ở và Nhân viên lưu trú có thêm bộ lọc **Tình trạng học tập**, **Giới tính**, **Trạng thái tài khoản**; Quản trị hệ thống và Quản lý nhà ở có thêm **Trạng thái hồ sơ**. Bấm **Xóa bộ lọc** để bỏ mọi điều kiện.
4. Chọn cách **Sắp xếp** nếu cần (ví dụ **Mã sinh viên tăng dần**, **Họ tên A–Z**, **Nộp gần đây nhất**). Dùng **Trang trước** / **Trang sau** khi có nhiều trang.
5. Bấm vào **Mã sinh viên** trong bảng để mở hồ sơ.

**Kết quả.** Trang hồ sơ hiện các trường máy chủ cho phép vai trò của bạn xem (ví dụ **Mã sinh viên**, **Họ và tên**, **Email**, **Trạng thái hồ sơ**, **Trạng thái tài khoản**). Trường trống hiện "Chưa cập nhật". Bấm **Quay lại danh sách** để trở lại kết quả tìm kiếm.

**Các bước dành cho Quản trị hệ thống** (trên trang hồ sơ sinh viên):

1. **Sửa hồ sơ** (chỉ hiện khi hồ sơ đã được duyệt): sửa **Họ và tên \***, **Email \***, **Khoa / Viện**, **Ngành học**, **Tình trạng học tập**, **Giới tính** (mã sinh viên và số điện thoại không sửa được), rồi bấm **Lưu thay đổi**, hoặc **Hủy**. Kết quả: "Đã lưu thay đổi."
2. **Lưu trữ**: hộp thoại "Lưu trữ tài khoản này?" ghi "Sinh viên sẽ bị đăng xuất và không đăng nhập được. Hồ sơ và lịch sử vẫn được giữ." Bấm **Lưu trữ**. Kết quả: "Đã lưu trữ tài khoản." (hoặc "Tài khoản đã được lưu trữ từ trước.").
3. **Kích hoạt lại** (khi tài khoản đã lưu trữ): hộp thoại "Kích hoạt lại tài khoản này?" ghi "Sinh viên đăng nhập lại được với mật khẩu cũ." Bấm **Kích hoạt lại**. Kết quả: "Đã kích hoạt lại tài khoản." (hoặc "Tài khoản đang hoạt động từ trước.").
4. **Đặt lại mật khẩu**: hộp thoại "Đặt lại mật khẩu?" ghi "Hệ thống tạo một mật khẩu tạm và đăng xuất sinh viên khỏi mọi thiết bị." Bấm **Đặt lại mật khẩu**. Hộp thoại **Mật khẩu tạm** hiện mật khẩu tạm và ghi "Mật khẩu này chỉ hiện một lần. Hãy đưa cho sinh viên; sinh viên phải đổi mật khẩu ở lần đăng nhập tới." Bấm **Sao chép** nếu cần, đưa mật khẩu tạm cho sinh viên qua kênh riêng, rồi bấm **Đóng**. Không chụp màn hình hay lưu mật khẩu tạm này.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không tìm thấy sinh viên nào." | Đổi từ khóa hoặc bấm **Xóa bộ lọc**. |
| "Không tìm thấy sinh viên" — "Sinh viên không tồn tại hoặc bạn không được xem hồ sơ này." | Kiểm tra lại đường dẫn hoặc tìm lại từ danh sách. |
| "Chưa có thay đổi nào." | Bạn chưa sửa trường nào; sửa rồi mới lưu. |
| "Email này đang được tài khoản khác dùng." | Dùng email khác. |
| "Hồ sơ vừa được người khác thay đổi. Trang đã được tải lại, hãy sửa lại." | Xem dữ liệu mới rồi sửa lại. |
| "Hồ sơ chưa được duyệt nên chưa sửa được." | Chỉ sửa được hồ sơ đã duyệt. |
| "Quản trị viên không tự đặt lại mật khẩu của mình. Hãy dùng chức năng đổi mật khẩu." | Đổi mật khẩu của chính bạn theo CB-01. |
| "Bạn không có quyền làm việc này." | Thao tác không thuộc vai trò của bạn. |

## Quản trị hệ thống

Quản trị hệ thống dùng CB-01, CB-02, CB-03 (gồm sửa hồ sơ, lưu trữ, kích hoạt lại tài khoản và đặt lại mật khẩu sinh viên) và CB-05 dưới đây. Vai trò này không tự có quyền về nhà ở hay lưu trú; quản lý tài khoản cán bộ chưa có màn hình (xem CB-90).

### CB-05 Xử lý yêu cầu sửa hồ sơ

![CB-05: máy tính](images/CB-05-desktop.png)

**Mục đích.** Chấp nhận hoặc từ chối yêu cầu sửa hồ sơ do sinh viên gửi.

**Ai dùng được.** Trên giao diện hiện tại: Quản trị hệ thống.

Ghi chú (câu hỏi Q-17): trên màn hình, việc duyệt hồ sơ sinh viên (CB-04) thuộc Quản lý nhà ở và hàng chờ yêu cầu sửa hồ sơ (CB-05) thuộc Quản trị hệ thống. Quyết định vai trò Sprint 2 chuyển việc duyệt hồ sơ sinh viên sang Nhân viên lưu trú. Tài liệu này mô tả hệ thống đang chạy (phương án A của Q-17) và sẽ được cập nhật khi giao diện thay đổi.

**Các bước.**

1. Chọn **Yêu cầu sửa hồ sơ** ở menu (hoặc khối **Yêu cầu sửa hồ sơ chờ xử lý** trên trang chủ).
2. Mỗi yêu cầu hiện họ tên, mã sinh viên, ngày gửi, các trường đề nghị sửa với giá trị mới và **Lý do**.
3. Để chấp nhận: bấm **Chấp nhận**; hộp thoại "Chấp nhận yêu cầu này?" ghi "Các giá trị đề nghị sẽ được ghi vào hồ sơ sinh viên." Bấm **Chấp nhận**.
4. Để từ chối: bấm **Từ chối**; trong hộp thoại **Từ chối yêu cầu**, nhập **Lý do** (bắt buộc, tối đa 500 ký tự), bấm **Từ chối**.

**Kết quả.** Hiện "Đã chấp nhận và cập nhật hồ sơ." hoặc "Đã từ chối yêu cầu." Yêu cầu rời khỏi danh sách; sinh viên thấy kết quả và lý do ở trang yêu cầu sửa của mình.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không có yêu cầu nào chờ xử lý." | Không có việc chờ. |
| "Hãy nhập lý do." / "Lý do tối đa 500 ký tự." | Nhập lý do từ chối ngắn gọn. |
| "Email đề nghị đang được tài khoản khác dùng. Yêu cầu vẫn chờ xử lý." | Không chấp nhận được; từ chối kèm lý do để sinh viên gửi email khác. |
| "Yêu cầu này đã được xử lý. Danh sách đã được tải lại." | Người khác đã xử lý; không cần làm lại. |

## Quản lý nhà ở

Quản lý nhà ở dùng CB-01, CB-02, CB-03 (chỉ xem) và các việc dưới đây. Đây là vai trò duy nhất thêm, sửa tòa nhà, loại phòng và phòng trên giao diện.

### CB-04 Duyệt hồ sơ sinh viên

> **Lỗi đã biết (chụp ngày 30/12/2026 trên ứng dụng chạy thật, commit `dd7bd030`).** Trang **Duyệt hồ sơ** của Quản lý nhà ở hiện báo **"Không tải được dữ liệu"**, vì máy chủ đã chuyển quyền duyệt hồ sơ sinh viên sang Nhân viên lưu trú (trả lỗi `FORBIDDEN` cho Quản lý nhà ở), còn Nhân viên lưu trú chưa có trang này. Lỗi đã được chuyển cho hạng mục 3.02 (S3-F20). Các bước dưới đây mô tả trang khi lỗi được sửa.

![CB-04: trang Duyệt hồ sơ báo lỗi tải dữ liệu](images/CB-04-desktop.png)

**Mục đích.** Duyệt hoặc từ chối hồ sơ cá nhân sinh viên nộp. Sinh viên chỉ dùng được các chức năng ở ký túc xá sau khi hồ sơ được duyệt.

**Ai dùng được.** Trên giao diện hiện tại: Quản lý nhà ở.

Ghi chú (câu hỏi Q-17): trên màn hình, việc duyệt hồ sơ sinh viên thuộc Quản lý nhà ở và hàng chờ yêu cầu sửa hồ sơ (CB-05) thuộc Quản trị hệ thống. Quyết định vai trò Sprint 2 chuyển việc duyệt hồ sơ sinh viên sang Nhân viên lưu trú. Tài liệu này mô tả hệ thống đang chạy (phương án A của Q-17) và sẽ được cập nhật khi giao diện thay đổi.

**Các bước.**

1. Chọn **Duyệt hồ sơ** ở menu (hoặc khối **Hồ sơ sinh viên chờ duyệt** trên trang chủ).
2. Bấm vào một hồ sơ (họ tên, mã sinh viên, "Nộp lúc …") để mở chi tiết: **Mã sinh viên**, **Họ và tên**, **Email**, **Số điện thoại**, **Khoa / Viện**, **Ngành học**, **Tình trạng học tập**, **Giới tính**.
3. Để duyệt: bấm **Duyệt**; hộp thoại "Duyệt hồ sơ này?" ghi "Sinh viên dùng được các chức năng ở ký túc xá ngay sau khi được duyệt." Bấm **Duyệt**.
4. Để từ chối: bấm **Từ chối**; trong hộp thoại **Từ chối hồ sơ**, nhập **Lý do** (bắt buộc, tối đa 500 ký tự), bấm **Từ chối**.

**Kết quả.** Hiện "Đã duyệt hồ sơ." hoặc "Đã từ chối hồ sơ." Hồ sơ rời khỏi danh sách. Sinh viên bị từ chối thấy lý do và nộp lại được.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không có hồ sơ nào chờ duyệt." | Không có việc chờ. |
| "Hãy nhập lý do." / "Lý do tối đa 500 ký tự." | Nhập lý do từ chối. |
| "Hồ sơ vừa được thay đổi hoặc đã được xử lý. Danh sách đã được tải lại." | Sinh viên vừa nộp lại hoặc người khác đã xử lý; mở lại hồ sơ và xem bản mới. |

### CB-06 Tòa nhà

![CB-06: máy tính](images/CB-06-desktop.png)

![CB-06: trang chi tiết](images/CB-06-detail-desktop.png)

**Mục đích.** Xem danh sách tòa nhà; Quản lý nhà ở thêm, sửa, ngừng hoạt động, kích hoạt lại hoặc xóa tòa.

**Ai dùng được.** Quản lý nhà ở (đầy đủ); Nhân viên lưu trú, Nhân viên tài chính, Nhân viên bảo trì (chỉ xem).

**Các bước.**

1. Chọn **Tòa nhà** ở menu. Bảng có **Mã tòa**, **Địa chỉ**, **Số tầng**, **Trạng thái**; lọc theo **Trạng thái** (**Đang hoạt động**, **Ngừng hoạt động**).
2. Thêm tòa (Quản lý nhà ở): bấm **Thêm tòa nhà**, nhập **Mã tòa** (tối đa 20 ký tự), **Địa chỉ** (tối đa 500 ký tự), **Số tầng**, bấm **Lưu**.
3. Bấm vào **Mã tòa** để mở chi tiết. Bấm **Xem phòng của tòa** để mở danh sách phòng của tòa đó (CB-08).
4. Trên trang chi tiết (Quản lý nhà ở):
   - **Sửa**: đổi **Mã tòa**, **Địa chỉ**, **Số tầng**, bấm **Lưu**;
   - **Ngừng hoạt động** / **Kích hoạt lại**: xác nhận trong hộp thoại "Ngừng hoạt động?" / "Kích hoạt lại?";
   - **Xóa**: hộp thoại "Xóa tòa nhà này?" ghi "Không thể hoàn tác. Chỉ xóa được tòa chưa từng có phòng." Bấm **Xóa**.

**Kết quả.** Hiện "Đã tạo.", "Đã lưu.", "Đã ngừng hoạt động.", "Đã kích hoạt lại." hoặc "Đã xóa tòa nhà." (sau khi xóa, bạn về danh sách).

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không được để trống." / "Tối đa N ký tự." | Điền đủ, rút ngắn nội dung. |
| "Hãy nhập số nguyên lớn hơn 0." | Nhập **Số tầng** là số nguyên dương. |
| "Chưa có thay đổi nào." | Chưa sửa trường nào. |
| "Mã tòa này đã được dùng." | Chọn mã tòa khác. |
| "Đang có phòng ở tầng cao hơn số tầng mới." | Giữ số tầng không thấp hơn tầng cao nhất đang có phòng. |
| "Hãy chuyển mọi phòng của tòa sang Ngừng sử dụng trước." | Đổi trạng thái các phòng (CB-08) trước khi ngừng hoạt động tòa. |
| "Tòa đã từng có phòng nên không xóa được. Hãy ngừng hoạt động tòa." | Dùng **Ngừng hoạt động** thay cho **Xóa**. |
| "Dữ liệu vừa được người khác thay đổi. Trang đã được tải lại, hãy làm lại." | Xem dữ liệu mới rồi làm lại. |
| "Không có dữ liệu." | Không có tòa nào khớp bộ lọc. |

### CB-07 Loại phòng

![CB-07: máy tính](images/CB-07-desktop.png)

**Mục đích.** Xem loại phòng; Quản lý nhà ở thêm loại phòng, sửa tên và mô tả, đổi sức chứa, ngừng hoạt động hoặc kích hoạt lại. Giao diện hiện chưa có thao tác đổi giá thuê.

**Ai dùng được.** Quản lý nhà ở (đầy đủ); Nhân viên lưu trú, Nhân viên tài chính (chỉ xem).

**Các bước.**

1. Chọn **Loại phòng** ở menu. Bảng có **Tên loại phòng**, **Sức chứa (người)**, **Giá thuê / tháng (đồng)** (khi máy chủ trả giá cho vai trò của bạn) và **Trạng thái**.
2. Thêm loại phòng (Quản lý nhà ở): bấm **Thêm loại phòng**, nhập **Tên loại phòng**, **Mô tả**, **Sức chứa (người)**, **Giá thuê / tháng (đồng)**, bấm **Lưu**.
3. Bấm vào tên loại phòng để mở chi tiết (**Mô tả**, **Sức chứa (người)**, **Phiên bản sức chứa**, giá thuê và **Giá áp dụng từ** nếu có).
4. Trên trang chi tiết (Quản lý nhà ở):
   - **Sửa**: chỉ đổi **Tên loại phòng** và **Mô tả** ("Sức chứa và giá thuê không sửa ở đây."), bấm **Lưu**;
   - **Đổi sức chứa**: nhập **Sức chứa mới** ("Chỉ đổi được khi chưa phòng nào dùng loại này."), bấm **Đổi sức chứa**;
   - **Ngừng hoạt động** / **Kích hoạt lại**: xác nhận trong hộp thoại.

**Kết quả.** Hiện "Đã tạo.", "Đã lưu.", "Đã đổi sức chứa.", "Đã ngừng hoạt động." hoặc "Đã kích hoạt lại."

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Hãy nhập số nguyên lớn hơn 0." | Nhập sức chứa, giá thuê là số nguyên dương. |
| "Tên loại phòng này đã được dùng." | Chọn tên khác. |
| "Loại phòng đang được phòng dùng nên không đổi được sức chứa." | Không đổi được; tạo loại phòng mới nếu cần sức chứa khác. |
| "Có phòng sắp chuyển sang loại này nên chưa ngừng được." | Đợi việc chuyển loại phòng hoàn tất. |
| "Đã phát sinh nghĩa vụ thanh toán cho tháng … Thay đổi chỉ có thể áp dụng từ sau tháng …" | Thay đổi chỉ áp dụng được từ sau tháng đã tính tiền. |
| "Dữ liệu vừa được người khác thay đổi. Trang đã được tải lại, hãy làm lại." | Xem dữ liệu mới rồi làm lại. |

### CB-08 Phòng

![CB-08: máy tính](images/CB-08-desktop.png)

**Mục đích.** Xem phòng; Quản lý nhà ở thêm phòng, đổi số phòng và đổi trạng thái phòng. Giao diện không có thao tác xóa phòng.

**Ai dùng được.** Quản lý nhà ở (đầy đủ); Nhân viên lưu trú, Nhân viên tài chính, Nhân viên bảo trì (chỉ xem).

**Các bước.**

1. Chọn **Phòng** ở menu. Lọc theo **Tòa**, **Tầng** (chọn tòa trước) và **Trạng thái** (**Sẵn sàng**, **Đang bảo trì**, **Ngừng sử dụng**).
2. Thêm phòng (Quản lý nhà ở): bấm **Thêm phòng**, chọn **Tòa**, **Tầng**, nhập **Số phòng**, chọn **Loại phòng**, bấm **Lưu**.
3. Bấm vào số phòng để mở chi tiết (**Tòa**, **Tầng**, **Loại phòng**, **Sức chứa (người)**, giá thuê nếu có).
4. Trên trang chi tiết (Quản lý nhà ở):
   - **Đổi số phòng**: nhập **Số phòng** mới, bấm **Lưu**;
   - **Đổi trạng thái**: chọn **Trạng thái mới** (**Đang bảo trì** hoặc **Ngừng sử dụng**), bấm **Đổi trạng thái**. Ghi chú: "Sprint 1 chưa cho chuyển về Sẵn sàng vì chưa có bước hoàn tất bảo trì."

**Kết quả.** Hiện "Đã tạo.", "Đã lưu." hoặc "Đã đổi trạng thái."

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Số phòng này đã có trong tòa." | Chọn số phòng khác. |
| "Tầng không có trong tòa." | Chọn tầng trong số tầng của tòa. |
| "Tòa đang ngừng hoạt động." / "Loại phòng đang ngừng hoạt động." | Kích hoạt lại tòa hoặc loại phòng (CB-06, CB-07), hoặc chọn cái khác. |
| "Phòng đang hoặc sắp có người ở nên chưa ngừng sử dụng được." | Đợi phòng trống rồi đổi trạng thái. |
| "Sprint 1 chưa cho chuyển phòng về Sẵn sàng." | Chưa có thao tác này. |
| "Tòa hoặc loại phòng không còn tồn tại." | Tải lại trang và chọn lại. |
| "Dữ liệu vừa được người khác thay đổi. Trang đã được tải lại, hãy làm lại." | Xem dữ liệu mới rồi làm lại. |

### CB-09 Tình hình chỗ ở

![CB-09: máy tính](images/CB-09-desktop.png)

**Mục đích.** Xem số chỗ theo tòa và theo phòng.

**Ai dùng được.** Quản lý nhà ở, Nhân viên lưu trú.

**Các bước.**

1. Chọn **Tình hình chỗ ở** ở menu (Nhân viên lưu trú cũng mở được từ **Xem chi tiết** trên trang chủ).
2. Lọc theo **Tòa** và **Trạng thái phòng** nếu cần.
3. Xem bảng **Theo tòa** (**Tổng chỗ**, **Đã đặt**, **Đang ở**, **Còn trống**) và bảng **Theo phòng** (thêm **Tầng**, **Số phòng**, **Trạng thái**, **Loại phòng**, **Nhận thêm người**: **Có** / **Không**).
4. Bấm vào số phòng để mở chi tiết phòng (CB-08).

**Kết quả.** Bạn thấy số liệu của các tòa máy chủ cho phép. Nhãn "Dữ liệu mẫu" nghĩa là số liệu mẫu của môi trường phát triển.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không có dữ liệu." | Không có tòa hoặc phòng nào khớp bộ lọc. |
| "Số liệu tại …" | Thời điểm máy chủ tính số liệu. Khi có thêm "Đang cập nhật…", bảng đang hiện số liệu cũ và sẽ tự đổi sang số liệu mới. |
| "Không tải được dữ liệu" | Bấm **Thử lại**. |

### CB-10 Lịch sử phòng

![CB-10: máy tính](images/CB-10-desktop.png)

**Mục đích.** Xem lịch sử giá thuê và sức chứa của các phòng, kể cả thay đổi sắp áp dụng.

**Ai dùng được.** Quản lý nhà ở, Nhân viên lưu trú.

**Các bước.**

1. Chọn **Lịch sử phòng** ở menu.
2. Chọn thẻ **Giá thuê** hoặc **Sức chứa**.
3. Lọc theo **Tòa** nếu cần.
4. Xem bảng **Tòa**, **Tầng**, **Số phòng**, **Loại phòng**, **Áp dụng từ** và **Giá thuê / tháng (đồng)** hoặc **Số giường**. Dòng có nhãn **Sắp áp dụng** là thay đổi chưa đến ngày hiệu lực.

**Kết quả.** Bạn thấy lịch sử theo thứ tự máy chủ trả về.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Chưa có dữ liệu chỗ ở." | Chưa có dữ liệu lịch sử; xem lại sau. |
| "Không có dữ liệu." | Không có dòng nào khớp bộ lọc. |

## Nhân viên lưu trú

Nhân viên lưu trú dùng CB-01, CB-02, CB-03 (chỉ xem), CB-06, CB-07, CB-08 (chỉ xem), CB-09, CB-10 và các việc dưới đây.

### CB-11 Quản lý đợt đăng ký

![CB-11: máy tính](images/CB-11-desktop.png)

![CB-11: trang chi tiết](images/CB-11-detail-desktop.png)

**Mục đích.** Tạo, sửa và công bố đợt đăng ký ở ký túc xá; hủy đợt đã công bố khi chưa đến lúc mở.

**Ai dùng được.** Nhân viên lưu trú.

**Các bước.**

1. Chọn **Quản lý đợt đăng ký** ở menu. Bảng có **Tên đợt**, **Trạng thái** (**Bản nháp**, **Đã công bố**, **Đã hủy**), **Mở nhận hồ sơ**, **Đóng nhận hồ sơ**, **Kết thúc xếp phòng**.
2. Tạo đợt: bấm **Tạo đợt đăng ký**. Ghi chú: "Bản nháp chỉ cần tên. Các mục còn lại cần có trước khi công bố. Giờ nhập theo giờ Việt Nam." Điền:
   - **Tên đợt đăng ký**;
   - **Mở nhận hồ sơ**, **Đóng nhận hồ sơ** (ngày giờ);
   - **Ở từ ngày**, **Ở đến ngày**;
   - **Hạn xét duyệt** ("Bỏ trống thì hệ thống tự đặt khi công bố.");
   - **Kết thúc xếp phòng**;
   - **Điều kiện** (tối đa 2000 ký tự);
   - **Giấy tờ: Khuyết tật** và **Giấy tờ: Hoàn cảnh khó khăn** ("Mỗi dòng một loại giấy tờ, tối đa 20 dòng.").
3. Bấm **Lưu bản nháp** (hoặc **Hủy** để bỏ). Trang chi tiết đợt mới mở ra.
4. Trên trang chi tiết của một **Bản nháp**: bấm **Sửa bản nháp** để sửa rồi **Lưu bản nháp**; hoặc bấm **Công bố**, hộp thoại "Công bố đợt đăng ký này?" ghi "Sau khi công bố, sinh viên sẽ thấy đợt này và không sửa được nữa." Bấm **Công bố**.
5. Với đợt **Đã công bố** chưa đến lúc mở nhận hồ sơ: bấm **Hủy đợt đăng ký**, hộp thoại "Hủy đợt đăng ký này?" ghi "Đợt đã hủy không mở lại được." Bấm **Hủy đợt đăng ký**.

**Kết quả.** Hiện "Đã lưu bản nháp.", "Đã công bố đợt đăng ký." hoặc "Đã hủy đợt đăng ký." Đợt đã công bố hiện cho sinh viên ở trang **Đợt đăng ký**.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Phải sau lúc mở nhận hồ sơ." / "Phải sau lúc đóng nhận hồ sơ." / "Phải sau hạn xét duyệt." | Sắp các mốc theo thứ tự: mở, đóng, hạn xét duyệt, kết thúc xếp phòng. |
| "Ngày kết thúc phải từ ngày bắt đầu trở đi." | Sửa **Ở đến ngày**. |
| "Tối đa 20 loại giấy tờ, mỗi loại tối đa 200 ký tự." | Rút gọn danh sách giấy tờ. |
| "Đợt đăng ký còn thiếu thông tin bắt buộc nên chưa công bố được." | Sửa bản nháp, điền đủ các mục rồi công bố lại. |
| "Thời gian trùng với một đợt đăng ký khác đã công bố." | Đổi thời gian nhận hồ sơ. |
| "Đợt đăng ký đã công bố nên không sửa được." | Không sửa được đợt đã công bố. |
| "Đợt đăng ký đã mở nên không hủy được." | Đã quá lúc mở nhận hồ sơ. |
| "Đợt đăng ký vừa được người khác thay đổi. Trang đã được tải lại, hãy làm lại." | Xem bản mới rồi làm lại. |
| "Thông tin chưa hợp lệ. Hãy kiểm tra lại." | Kiểm tra các ô được đánh dấu lỗi. |

### CB-12 Xét duyệt hồ sơ đăng ký

![CB-12: máy tính](images/CB-12-desktop.png)

![CB-12: trang chi tiết](images/CB-12-detail-desktop.png)

**Mục đích.** Duyệt (kèm điểm ưu tiên) hoặc từ chối hồ sơ đăng ký ở ký túc xá của sinh viên.

**Ai dùng được.** Nhân viên lưu trú.

**Các bước.**

1. Chọn **Xét duyệt hồ sơ** ở menu. Mặc định danh sách hiện hồ sơ **Đã nộp**; chọn trạng thái khác hoặc **Tất cả**, và chọn **Đợt đăng ký** (hoặc **Mọi đợt đăng ký**).
2. Bảng có **Mã hồ sơ**, **Sinh viên**, **Đợt đăng ký**, **Diện ưu tiên**, **Nộp lúc**, **Trạng thái**. Bấm **Mã hồ sơ** để mở chi tiết.
3. Trang chi tiết có **Nội dung hồ sơ**, khối **Khiếu nại** (nếu có), **Các quyết định** và **Các phiên bản hồ sơ**.
4. Với hồ sơ **Đã nộp** hoặc **Đang xét lại**:
   - Duyệt: bấm **Duyệt**. Trong hộp thoại "Duyệt hồ sơ này?", với mỗi diện ưu tiên sinh viên khai, xem giấy tờ (có thể tải về), đánh dấu giấy tờ làm căn cứ ("Đánh dấu giấy tờ làm căn cứ cho điểm.") và chọn **1 điểm (đủ giấy tờ)** hoặc **0 điểm**. Bấm **Duyệt**.
   - Từ chối: bấm **Từ chối**. Hộp thoại "Từ chối hồ sơ này?" ghi "Sinh viên sẽ thấy lý do và có thể khiếu nại." Nhập **Lý do từ chối** (bắt buộc, tối đa 1000 ký tự), bấm **Từ chối**.

**Kết quả.** Hiện "Đã duyệt hồ sơ." hoặc "Đã từ chối hồ sơ." Quyết định mới hiện trong **Các quyết định**.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không có hồ sơ nào." | Không có hồ sơ khớp bộ lọc. |
| "Hồ sơ không khai diện ưu tiên nên được 0 điểm." | Chỉ cần xác nhận duyệt. |
| "Sinh viên chưa có giấy tờ cho diện này nên chỉ được 0 điểm." | Chọn **0 điểm** cho diện đó. |
| "Hãy chọn điểm." / "Hãy chọn ít nhất một giấy tờ." | Chọn điểm; với 1 điểm, đánh dấu ít nhất một giấy tờ. |
| "Giấy tờ của sinh viên vừa thay đổi. Danh sách đã được tải lại, hãy chọn lại." | Chọn lại giấy tờ và điểm. |
| "Không được để trống." | Nhập lý do từ chối. |
| "Hồ sơ vừa thay đổi. Trang đã được tải lại, hãy xem lại rồi làm lại." | Sinh viên vừa sửa hồ sơ; xem bản mới rồi quyết định lại. |
| "Trạng thái hiện tại của hồ sơ không cho phép thao tác này." | Hồ sơ đã được xử lý hoặc đã rút. |
| "Sinh viên không còn đang học nên không duyệt được." | Không duyệt được; từ chối kèm lý do. |
| "Đã hết hạn xét duyệt của đợt đăng ký." | Đã quá **Hạn xét duyệt**; không quyết định được nữa. |

### CB-13 Khiếu nại

![CB-13: máy tính](images/CB-13-desktop.png)

**Mục đích.** Chấp nhận hoặc bác khiếu nại của sinh viên về quyết định từ chối hồ sơ đăng ký.

**Ai dùng được.** Nhân viên lưu trú.

**Các bước.**

1. Chọn **Khiếu nại** ở menu. Mặc định hiện khiếu nại **Đang chờ xử lý**; có thể chọn **Được chấp nhận**, **Bị bác** hoặc **Tất cả**.
2. Mỗi khiếu nại có **Mã hồ sơ** (bấm để mở hồ sơ ở CB-12), **Sinh viên**, **Gửi lúc**, **Lý do khiếu nại**. Bấm **Xem giấy tờ kèm theo** để xem và tải giấy tờ sinh viên gửi.
3. Chấp nhận: bấm **Chấp nhận**. Hộp thoại "Chấp nhận khiếu nại này?" ghi "Hồ sơ sẽ được duyệt. Quyết định này là cuối cùng." Chọn điểm và giấy tờ cho từng diện ưu tiên như khi duyệt (CB-12), nhập **Trả lời (không bắt buộc)**, bấm **Chấp nhận**.
4. Bác: bấm **Bác**. Hộp thoại "Bác khiếu nại này?" ghi "Hồ sơ vẫn bị từ chối. Quyết định này là cuối cùng." Nhập **Trả lời cho sinh viên** (bắt buộc, tối đa 1000 ký tự), bấm **Bác**.

**Kết quả.** Hiện "Đã chấp nhận khiếu nại." hoặc "Đã bác khiếu nại." Sinh viên thấy kết quả và câu trả lời ở trang hồ sơ đăng ký của mình.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không có khiếu nại nào." | Không có khiếu nại khớp bộ lọc. |
| "Sinh viên không gửi giấy tờ kèm theo." | Quyết định dựa trên lý do và hồ sơ. |
| "Không được để trống." | Nhập câu trả lời khi bác. |
| "Hãy chọn điểm." / "Hãy chọn ít nhất một giấy tờ." | Chọn điểm và giấy tờ như ở CB-12. |
| "Khiếu nại này đã được xử lý." | Người khác đã xử lý; không cần làm lại. |

## Nhân viên tài chính

Nhân viên tài chính dùng CB-01, CB-02, CB-03 (chỉ tìm theo mã sinh viên, họ tên hoặc email; chỉ xem), CB-06 Tòa nhà, CB-07 Loại phòng và CB-08 Phòng (chỉ xem). Các bước xem giống như mô tả ở các mục đó, không có nút thêm, sửa. Các việc tài chính (chỉ số đồng hồ, biểu giá, hóa đơn, công nợ) chưa có màn hình (xem CB-93, CB-94, CB-95).

## Nhân viên bảo trì

Nhân viên bảo trì dùng CB-01, CB-02, CB-03 (chỉ tìm theo mã sinh viên, họ tên hoặc email; chỉ xem), CB-06 Tòa nhà và CB-08 Phòng (chỉ xem). Các bước xem giống như mô tả ở các mục đó, không có nút thêm, sửa. Vai trò này không mở được **Loại phòng**.

## Chức năng chưa có trên giao diện

Các chức năng sau đã có ở máy chủ nhưng chưa có màn hình. Tài liệu này không hướng dẫn các bước cho chúng.

- **CB-90 Tài khoản cán bộ, gán vai trò, ngừng hoạt động và đặt lại mật khẩu cán bộ (Quản trị hệ thống):** máy chủ đã có nhưng chưa có màn hình; việc với tài khoản sinh viên thì làm ở CB-03.
- **CB-91 Giao tòa cho Nhân viên lưu trú (Nhân viên lưu trú):** máy chủ đã có nhưng chưa có màn hình.
- **CB-92 Xếp phòng, nhận phòng, chuyển phòng, trả phòng, hủy chỗ và kết quả thanh toán khi trả phòng (Nhân viên lưu trú):** máy chủ đã có nhưng chưa có màn hình.
- **CB-93 Đồng hồ, chỉ số, biểu giá, lập và phát hành hóa đơn, điều chỉnh khoản thu (Nhân viên tài chính):** máy chủ đã có (phần tài chính phải được bật riêng) nhưng chưa có màn hình.
- **CB-94 Báo cáo công nợ và xuất CSV (Nhân viên tài chính):** máy chủ đã có (phần tài chính phải được bật riêng) nhưng chưa có màn hình.
- **CB-95 Lịch sử kiểm tra (audit) và thông báo gửi không thành công (Nhân viên tài chính, Nhân viên lưu trú):** máy chủ đã có nhưng chưa có màn hình.
- **CB-96 Tự lấy lại mật khẩu và thay mật khẩu tạm qua email (mọi vai trò):** máy chủ đã có nhưng chưa có màn hình; hiện tại liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm, rồi đổi theo "Đăng nhập lần đầu".
