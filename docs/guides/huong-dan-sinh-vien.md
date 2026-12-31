# Hướng dẫn sử dụng cho sinh viên

Baseline: dd7bd030 (ảnh chụp ngày 30/12/2026 từ ứng dụng chạy thật, profile `local`, dữ liệu giả) · Tính năng: S3-F21 (WBS 3.03) · Trạng thái: bản nháp

## Giới thiệu

Tài liệu này dành cho sinh viên dùng Hệ thống quản lý Ký túc xá Bách khoa (giao diện web "KTX Bách khoa"). Hướng dẫn đi theo thứ tự thường gặp: tạo tài khoản, đăng nhập, nộp hồ sơ cá nhân, chờ Ban quản lý duyệt, rồi nộp hồ sơ đăng ký ở ký túc xá.

Cách đọc:

- Mỗi mục là một việc bạn làm trên màn hình, có mã riêng (SV-01, SV-02, …). Mỗi mục gồm: mục đích, ai dùng được, các bước, kết quả và các thông báo thường gặp.
- Chữ in đậm là tên nút, ô nhập hoặc mục menu đúng như trên màn hình (tiếng Việt). Chữ trong ngoặc kép là thông báo hệ thống hiển thị.
- Dữ liệu ví dụ đều là dữ liệu giả: email `sinhvien01@example.edu`, họ tên `Nguyễn Văn A`, mã sinh viên `20250001`. Không bao giờ ghi mật khẩu thật vào tài liệu hay gửi cho người khác; trong các bước dưới đây, "mật khẩu của bạn" là mật khẩu bạn tự đặt.
- Giao diện có hai ngôn ngữ, **Tiếng Việt** và **English**. Nút chuyển ngôn ngữ nằm ở trang đăng nhập, trang tạo tài khoản và trong menu người dùng (xem SV-11). Hướng dẫn này dùng tên nút tiếng Việt.
- Các chức năng hệ thống đã có ở máy chủ nhưng chưa có màn hình được liệt kê ở cuối tài liệu, mục "Chức năng chưa có trên giao diện".

Lưu ý quan trọng: cho đến khi hồ sơ cá nhân được Ban quản lý duyệt, bạn chỉ mở được trang **Hồ sơ của tôi**, trang lịch sử thay đổi hồ sơ và trang **Đổi mật khẩu**. Các trang khác (trang chủ, giấy tờ, đợt đăng ký, hồ sơ đăng ký) chỉ mở được sau khi hồ sơ được duyệt.

## SV-01 Đăng ký tài khoản

![SV-01: máy tính](images/SV-01-desktop.png)

**Mục đích.** Tạo tài khoản sinh viên để đăng nhập hệ thống.

**Ai dùng được.** Người chưa đăng nhập. Trang này chỉ tạo tài khoản sinh viên; tài khoản cán bộ không tạo ở đây.

**Các bước.**

1. Mở trang **Đăng nhập Ký túc xá Bách khoa**, ở dòng "Chưa có tài khoản?" chọn **Đăng ký**. Trang **Tạo tài khoản sinh viên** mở ra.
2. Nhập **Email**, ví dụ `sinhvien01@example.edu`.
3. Nhập **Mật khẩu** (gợi ý dưới ô: "Từ 8 đến 64 ký tự."). Có thể bấm biểu tượng **Hiện mật khẩu** / **Ẩn mật khẩu** để kiểm tra.
4. Nhập lại mật khẩu đó vào ô **Nhập lại mật khẩu**.
5. Bấm **Tạo tài khoản**. Trong lúc gửi, nút hiện "Đang tạo tài khoản…".

**Kết quả.** Hệ thống chuyển về trang đăng nhập, ô **Email** đã điền sẵn và hiện thông báo "Đã tạo tài khoản. Hãy đăng nhập." Bước tiếp theo: SV-02.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Hãy nhập email." / "Email không đúng định dạng." | Nhập lại email đầy đủ, dạng `ten@mien`. |
| "Hãy nhập mật khẩu." / "Mật khẩu phải có từ 8 đến 64 ký tự." | Đặt mật khẩu dài từ 8 đến 64 ký tự. |
| "Hai mật khẩu không giống nhau." | Gõ lại ô **Nhập lại mật khẩu** cho trùng với ô **Mật khẩu**. |
| "Mật khẩu này không dùng được (quá phổ biến hoặc sai độ dài). Hãy chọn mật khẩu khác." | Chọn mật khẩu khác, khó đoán hơn. |
| "Email này đã được dùng." | Email đã có tài khoản. Đăng nhập bằng email đó (SV-02) hoặc dùng email khác. |
| "Bạn thử quá nhiều lần. Hãy thử lại sau khoảng N phút." | Đợi đủ số phút ghi trong thông báo rồi thử lại. |
| "Không kết nối được tới hệ thống. Hãy thử lại." | Kiểm tra mạng rồi bấm lại **Tạo tài khoản**. |

## SV-02 Đăng nhập và đăng xuất

![SV-02: máy tính](images/SV-02-desktop.png)

**Mục đích.** Vào hệ thống bằng tài khoản của bạn và thoát ra khi dùng xong.

**Ai dùng được.** Mọi sinh viên đã có tài khoản.

**Các bước đăng nhập.**

1. Mở trang **Đăng nhập Ký túc xá Bách khoa**.
2. Nhập **Email** và **Mật khẩu** (mật khẩu của bạn).
3. Bấm **Đăng nhập** (nút hiện "Đang đăng nhập…" trong lúc chờ).

**Kết quả.** Hệ thống mở trang phù hợp với tình trạng tài khoản:

- Nếu bạn đang dùng mật khẩu tạm: trang **Đổi mật khẩu** (xem SV-03).
- Nếu hồ sơ cá nhân chưa được duyệt: trang **Hồ sơ của tôi** (xem SV-05).
- Nếu hồ sơ đã được duyệt: **Trang chủ** (xem SV-04), hoặc trang bạn định mở trước khi đăng nhập.

**Các bước đăng xuất.**

1. Bấm vào tên của bạn ở góc trên bên phải màn hình để mở menu người dùng.
2. Bấm **Đăng xuất** (nút hiện "Đang đăng xuất…").

**Kết quả.** Bạn được đưa về trang đăng nhập.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Email hoặc mật khẩu không đúng." | Kiểm tra lại email và mật khẩu rồi nhập lại. Ô mật khẩu được xóa sau mỗi lần sai. |
| "Tài khoản này không dùng được. Hãy liên hệ Ban quản lý ký túc xá." | Tài khoản đã bị lưu trữ hoặc không đủ điều kiện. Liên hệ Ban quản lý ký túc xá. |
| "Bạn thử quá nhiều lần. Hãy thử lại sau." | Đợi một lúc rồi thử lại. |
| "Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại." | Đăng nhập lại; hệ thống đưa bạn về trang đang mở dở nếu được phép. |
| "Quên mật khẩu? Liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm." | Dòng này luôn hiện dưới nút **Đăng nhập**. Nếu quên mật khẩu, liên hệ Ban quản lý để được cấp mật khẩu tạm, rồi làm theo SV-03. |
| "Chưa đăng xuất được. Hãy thử lại." | Bấm lại **Đăng xuất**. Bạn vẫn đang đăng nhập cho tới khi đăng xuất thành công. |

## SV-03 Đổi mật khẩu

![SV-03: máy tính](images/SV-03-desktop.png)

**Mục đích.** Đổi mật khẩu của bạn, kể cả khi hệ thống bắt buộc đổi vì bạn đang dùng mật khẩu tạm.

**Ai dùng được.** Mọi sinh viên đã đăng nhập.

**Các bước.**

1. Mở trang **Đổi mật khẩu**:
   - tự đổi: bấm vào tên của bạn ở góc trên bên phải, chọn **Đổi mật khẩu**;
   - bắt buộc đổi: sau khi đăng nhập bằng mật khẩu tạm, hệ thống tự mở trang này và hiện "Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi tiếp tục."
2. Nhập **Mật khẩu hiện tại** (khi bắt buộc đổi, đây là mật khẩu tạm Ban quản lý đưa cho bạn).
3. Nhập **Mật khẩu mới** (từ 8 đến 64 ký tự) và **Nhập lại mật khẩu mới**.
4. Bấm **Đổi mật khẩu** (nút hiện "Đang đổi mật khẩu…").

**Kết quả.**

- Tự đổi: hiện "Đã đổi mật khẩu. Các thiết bị khác đã bị đăng xuất."
- Bắt buộc đổi: hệ thống mở trang tiếp theo như sau khi đăng nhập (SV-02). Trong lúc chưa đổi, bạn không mở được trang nào khác, nhưng vẫn đăng xuất được.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Hãy nhập mật khẩu." | Điền đủ các ô. |
| "Mật khẩu hiện tại không đúng." | Nhập lại mật khẩu đang dùng (hoặc mật khẩu tạm). |
| "Mật khẩu phải có từ 8 đến 64 ký tự." | Chọn mật khẩu mới đúng độ dài. |
| "Hai mật khẩu không giống nhau." | Gõ lại ô **Nhập lại mật khẩu mới**. |
| "Mật khẩu này không dùng được (quá phổ biến hoặc sai độ dài). Hãy chọn mật khẩu khác." | Chọn mật khẩu khác. |

## SV-04 Trang chủ

![SV-04: máy tính](images/SV-04-desktop.png)

![SV-04: điện thoại](images/SV-04-phone.png)

**Mục đích.** Xem nhanh hồ sơ và tình trạng phòng ở của bạn.

**Ai dùng được.** Sinh viên có hồ sơ cá nhân đã được duyệt. Khi hồ sơ chưa được duyệt, hệ thống đưa bạn sang **Hồ sơ của tôi** thay vì trang chủ.

**Các bước.**

1. Chọn **Trang chủ** ở menu bên trái (trên điện thoại, bấm biểu tượng menu ở góc trên bên trái trước).
2. Xem lời chào "Xin chào, …", khối phòng ở và khối hồ sơ (họ tên, **Mã sinh viên**, trạng thái hồ sơ, **Email**).
3. Bấm **Xem hồ sơ đầy đủ** để mở **Hồ sơ của tôi**.
4. Nếu có dòng "Ban quản lý đã cập nhật hồ sơ của bạn ngày …", bấm **Xem lịch sử thay đổi** để xem thay đổi (SV-08).

**Kết quả.** Trang chủ hiện thông tin tóm tắt. Khối phòng ở hiện "Chưa được xếp phòng" kèm "Khi Ban quản lý xếp phòng cho bạn, thông tin phòng sẽ hiện ở đây." Thông tin xếp phòng chưa có trên giao diện (xem SV-90).

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không tải được trang chủ" — "Kiểm tra kết nối mạng rồi thử lại. Bạn vẫn đang đăng nhập." | Kiểm tra mạng rồi bấm **Thử lại**. |

## SV-05 Điền và nộp hồ sơ cá nhân

![SV-05: hồ sơ đã được duyệt](images/SV-05-approved-desktop.png)

![SV-05: hồ sơ đang chờ duyệt](images/SV-05-pending-desktop.png)

**Mục đích.** Khai hồ sơ cá nhân để Ban quản lý duyệt. Chỉ sau khi hồ sơ được duyệt bạn mới dùng được các chức năng khác. Sau khi được duyệt, bạn vẫn tự sửa được số điện thoại.

**Ai dùng được.** Mọi sinh viên đã đăng nhập.

**Các bước (hồ sơ chưa được duyệt).**

1. Chọn **Hồ sơ của tôi** ở menu. Cạnh tiêu đề có nhãn trạng thái: **Chưa nộp hồ sơ**, **Đang chờ duyệt**, **Bị từ chối** hoặc **Đã duyệt**.
2. Điền các ô (dấu `*` là bắt buộc):
   - **Mã sinh viên \*** (ví dụ `20250001`, tối đa 20 ký tự),
   - **Họ và tên \*** (ví dụ `Nguyễn Văn A`, tối đa 200 ký tự),
   - **Số điện thoại**, **Khoa / Viện**, **Ngành học**,
   - **Tình trạng học tập** (Đang học, Bảo lưu, Đã tốt nghiệp, Thôi học),
   - **Giới tính** (Nam, Nữ, Khác).
3. Bấm **Nộp hồ sơ** (lần đầu) hoặc **Nộp lại hồ sơ** (khi đã nộp trước đó). Nút hiện "Đang nộp…" trong lúc gửi.

**Kết quả.** Trạng thái chuyển sang **Đang chờ duyệt** và trang hiện "Hồ sơ của bạn đang chờ Ban quản lý duyệt. Khi được duyệt, bạn sẽ dùng được các chức năng khác." Trong lúc chờ, bạn vẫn sửa và nộp lại được. Nếu hồ sơ bị từ chối, trang hiện mục **Lý do từ chối**; hãy sửa theo lý do đó rồi bấm **Nộp lại hồ sơ**.

**Các bước (hồ sơ đã được duyệt).**

1. Mở **Hồ sơ của tôi**. Trang hiện "Hồ sơ đã được duyệt. Bạn tự sửa được số điện thoại; các thông tin khác hãy gửi yêu cầu sửa."
2. Sửa ô **Số điện thoại** rồi bấm **Lưu số điện thoại**.
3. Muốn sửa thông tin khác, bấm **Gửi yêu cầu sửa** (SV-07). Các nút **Giấy tờ ưu tiên** (SV-06) và **Xem lịch sử thay đổi** (SV-08) cũng ở đây.

**Kết quả.** Hiện "Đã lưu số điện thoại."

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Không được để trống." | Điền **Mã sinh viên** và **Họ và tên**. |
| "Tối đa N ký tự." | Rút ngắn nội dung ô đó. |
| "Mã sinh viên này đã được dùng." | Kiểm tra lại mã sinh viên. Nếu đúng là mã của bạn, liên hệ Ban quản lý ký túc xá. |
| "Giá trị không hợp lệ." | Kiểm tra lại ô được đánh dấu. |
| "Không tải được dữ liệu" | Kiểm tra mạng rồi bấm **Thử lại**. |

## SV-06 Giấy tờ ưu tiên

![SV-06: máy tính](images/SV-06-desktop.png)

**Mục đích.** Tải lên giấy tờ chứng minh diện ưu tiên (Khuyết tật, Hoàn cảnh khó khăn) mà bạn khai trong hồ sơ đăng ký.

**Ai dùng được.** Sinh viên có hồ sơ cá nhân đã được duyệt.

**Các bước.**

1. Mở **Hồ sơ của tôi**, bấm **Giấy tờ ưu tiên**. (Khi đang nộp hồ sơ đăng ký, liên kết **Xem và thêm giấy tờ ở hồ sơ cá nhân (mở tab mới)** cũng mở trang này.)
2. Đọc ghi chú đầu trang: chỉ nhận PDF, JPG hoặc PNG, tối đa 5 MB mỗi tệp.
3. Ở khối **Khuyết tật** hoặc **Hoàn cảnh khó khăn**, bấm **Thêm tệp** và chọn tệp trên máy.
4. Với một tệp đã có, bạn có thể:
   - bấm biểu tượng tải về để tải tệp xuống máy;
   - bấm **Thay** và chọn tệp mới để thay tệp đó;
   - bấm **Xóa**, rồi trong hộp thoại "Xóa giấy tờ này?" bấm **Xóa** để xác nhận (hoặc **Hủy**).

**Kết quả.** Tệp hiện trong khối tương ứng, ghi "Tệp …, bản …" và thời điểm tải lên. Hiện "Đã lưu giấy tờ." hoặc "Đã xóa giấy tờ." Lưu ý: "Nếu hồ sơ đã được duyệt mà đợt đăng ký còn mở, đổi giấy tờ sẽ đưa hồ sơ về chờ xét duyệt lại."

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Tệp này trống." | Chọn đúng tệp có nội dung. |
| "Tệp lớn hơn 5 MB." | Nén hoặc chụp lại tệp cho nhỏ hơn 5 MB. |
| "Chỉ nhận tệp PDF, JPG hoặc PNG." | Đổi tệp sang một trong ba định dạng này. |
| "Bạn đã tải lên quá nhiều giấy tờ nên không thêm được nữa. Hãy liên hệ ban quản lý ký túc xá." | Xóa tệp không cần nữa, hoặc liên hệ Ban quản lý. |

## SV-07 Gửi yêu cầu sửa hồ sơ

![SV-07: máy tính](images/SV-07-desktop.png)

**Mục đích.** Đề nghị Ban quản lý sửa thông tin trong hồ sơ đã được duyệt (trừ mã sinh viên và số điện thoại).

**Ai dùng được.** Sinh viên có hồ sơ cá nhân đã được duyệt.

**Các bước.**

1. Mở **Hồ sơ của tôi**, bấm **Gửi yêu cầu sửa**. Trang **Yêu cầu sửa hồ sơ** mở ra.
2. Ở mục **Thông tin cần sửa**, đánh dấu một hoặc nhiều ô: **Họ và tên**, **Email**, **Khoa / Viện**, **Ngành học**, **Tình trạng học tập**, **Giới tính**.
3. Với mỗi ô đã đánh dấu, nhập hoặc chọn giá trị mới.
4. Nhập **Lý do** (tối đa 500 ký tự).
5. Bấm **Gửi yêu cầu** (nút hiện "Đang gửi…").

**Kết quả.** Biểu mẫu được thay bằng thông báo "Bạn đang có một yêu cầu chờ xử lý. Mỗi lúc chỉ được có một yêu cầu." Yêu cầu hiện trong mục **Yêu cầu của tôi** với trạng thái **Đang chờ xử lý**. Khi được xử lý, trạng thái thành **Đã chấp nhận** hoặc **Bị từ chối**, kèm **Phản hồi của Ban quản lý** nếu có.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Hãy chọn ít nhất một thông tin cần sửa." | Đánh dấu ít nhất một ô. |
| "Không được để trống." | Nhập giá trị mới cho mọi ô đã đánh dấu. |
| "Email không đúng định dạng." | Nhập email mới đúng dạng. |
| "Hãy nhập lý do." / "Lý do tối đa 500 ký tự." | Ghi lý do ngắn gọn. |
| "Bạn đang có một yêu cầu chờ xử lý. Mỗi lúc chỉ được có một yêu cầu." | Chờ yêu cầu hiện tại được xử lý rồi gửi yêu cầu mới. |
| "Bạn chưa gửi yêu cầu nào." | Danh sách trống; không cần xử lý. |

## SV-08 Lịch sử thay đổi hồ sơ

![SV-08: máy tính](images/SV-08-desktop.png)

**Mục đích.** Xem các lần nộp, duyệt, từ chối và sửa hồ sơ cá nhân của bạn.

**Ai dùng được.** Mọi sinh viên đã nộp hồ sơ, kể cả khi hồ sơ chưa được duyệt.

**Các bước.**

1. Mở **Hồ sơ của tôi**, bấm **Xem lịch sử thay đổi** (hoặc liên kết cùng tên trên trang chủ).
2. Xem danh sách **Lịch sử thay đổi hồ sơ**, mới nhất ở trên. Mỗi dòng có tên sự kiện (ví dụ **Nộp hồ sơ**, **Hồ sơ được duyệt**, **Ban quản lý sửa hồ sơ**, **Gửi yêu cầu sửa**), thời điểm, "Thực hiện: …" (theo vai trò, không ghi tên cán bộ), các thay đổi dạng giá trị cũ → giá trị mới và **Lý do** nếu có.
3. Dùng **Trang trước** / **Trang sau** khi có nhiều trang.

**Kết quả.** Bạn thấy toàn bộ lịch sử. Mở trang này cũng làm mất dòng "Ban quản lý đã cập nhật hồ sơ của bạn ngày …" trên trang chủ.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Chưa có thay đổi nào." | Bạn chưa nộp hồ sơ; làm theo SV-05. |
| "Không tải được dữ liệu" | Kiểm tra mạng rồi bấm **Thử lại**. |

## SV-09 Xem đợt đăng ký và nộp hồ sơ đăng ký

![SV-09: máy tính](images/SV-09-desktop.png)

**Mục đích.** Xem các đợt đăng ký ở ký túc xá đã công bố và nộp hồ sơ vào đợt đang mở.

**Ai dùng được.** Sinh viên có hồ sơ cá nhân đã được duyệt.

**Các bước.**

1. Chọn **Đợt đăng ký** ở menu. Đầu trang luôn có ghi chú "Nộp hồ sơ không bảo đảm có chỗ ở."
2. Mỗi đợt có nhãn **Sắp mở**, **Đang mở** hoặc **Đã đóng**, kèm **Nhận hồ sơ**, **Thời gian ở**, **Hạn xét duyệt**, **Kết thúc xếp phòng**, **Điều kiện** và **Giấy tờ ưu tiên** (nếu có).
3. Ở đợt **Đang mở**, bấm **Nộp hồ sơ**. Trang **Nộp hồ sơ: <tên đợt>** mở ra.
4. Chọn **Ở từ ngày** và **Ở đến ngày** (nằm trong thời gian ở của đợt; mặc định là cả thời gian ở).
5. Nếu muốn, nhập **Nguyện vọng** ("Không bắt buộc, tối đa 500 ký tự. Chỉ để tham khảo khi xếp phòng.").
6. Ở mục **Diện ưu tiên (nếu có)**, đánh dấu **Tôi là người khuyết tật** và/hoặc **Tôi có hoàn cảnh khó khăn** nếu đúng. Khi đánh dấu, trang hiện "Giấy tờ cần có: …" và liên kết **Xem và thêm giấy tờ ở hồ sơ cá nhân (mở tab mới)**; hãy tải giấy tờ lên theo SV-06 trước khi nộp.
7. Đánh dấu **Tôi cam đoan thông tin trên là đúng.**
8. Bấm **Nộp hồ sơ** (nút hiện "Đang nộp…"). Muốn bỏ, bấm **Quay lại**.

**Kết quả.** Trang chi tiết hồ sơ đăng ký mở ra với thông báo "Đã nộp hồ sơ.", có **Mã hồ sơ** và trạng thái **Đã nộp** ("Hồ sơ đang chờ xét duyệt."). Ở trang **Đợt đăng ký**, đợt đó hiện "Bạn đã nộp hồ sơ." và liên kết **Xem hồ sơ** thay cho nút **Nộp hồ sơ**.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Chưa có đợt đăng ký nào." | Chưa có đợt nào được công bố; quay lại sau. |
| "Hãy xác nhận cam đoan trước khi nộp." | Đánh dấu ô cam đoan. |
| "Ngày kết thúc phải từ ngày bắt đầu trở đi." | Sửa **Ở đến ngày** cho không sớm hơn **Ở từ ngày**. |
| "Ngày ở phải nằm trong thời gian ở của đợt đăng ký." | Chọn ngày trong **Thời gian ở** của đợt. |
| "Đợt đăng ký không trong thời gian nhận hồ sơ." | Đợt đã đóng hoặc chưa mở; xem thời gian **Nhận hồ sơ**. |
| "Bạn chưa đủ điều kiện đăng ký. Tài khoản phải đang hoạt động và bạn phải đang học." | Kiểm tra **Tình trạng học tập** trong hồ sơ; nếu sai, gửi yêu cầu sửa (SV-07). |
| "Bạn đã có một hồ sơ trong đợt đăng ký này." | Mở hồ sơ đã có trong **Hồ sơ đăng ký của tôi** (SV-10). |
| "Ngày ở trùng với thời gian bạn đã được xếp phòng." | Chọn ngày ở không trùng với thời gian đã được xếp phòng. |
| "Bạn đang có khiếu nại chờ xử lý trong đợt đăng ký này." | Chờ khiếu nại được xử lý. |
| "Hồ sơ cá nhân chưa có giấy tờ cho diện ưu tiên bạn khai." | Tải giấy tờ lên (SV-06) rồi nộp lại, hoặc bỏ đánh dấu diện ưu tiên. |
| "Thông tin chưa hợp lệ. Hãy kiểm tra lại." | Kiểm tra lại các ô được đánh dấu lỗi. |

## SV-10 Hồ sơ đăng ký của tôi: xem, sửa, rút, khiếu nại

![SV-10: máy tính](images/SV-10-desktop.png)

![SV-10: trang chi tiết](images/SV-10-detail-desktop.png)

**Mục đích.** Theo dõi kết quả hồ sơ đăng ký ở ký túc xá; sửa hoặc rút hồ sơ khi còn được phép; khiếu nại quyết định từ chối.

**Ai dùng được.** Sinh viên có hồ sơ cá nhân đã được duyệt.

**Các bước xem.**

1. Chọn **Hồ sơ đăng ký của tôi** ở menu. Danh sách có **Mã hồ sơ**, trạng thái (**Đã nộp**, **Đang xét lại**, **Đã duyệt**, **Bị từ chối**, **Đã rút**), **Đợt đăng ký**, **Thời gian ở**, **Nộp lúc**.
2. Bấm vào **Mã hồ sơ** để mở chi tiết. Phần đầu là kết quả: dòng tóm tắt, **Vị trí trong hàng chờ** (nếu có, kèm "Vị trí có thể thay đổi."), **Lý do**, **Điểm ưu tiên**, **Quyết định lúc**, **Khiếu nại trước**. Bên dưới là **Nội dung hồ sơ** và khối **Khiếu nại** nếu bạn đã khiếu nại.

**Các bước sửa** (khi hồ sơ **Đã nộp**, **Đang xét lại** hoặc **Đã duyệt** và chưa được xếp phòng):

1. Ở trang chi tiết, bấm **Sửa hồ sơ**. Ghi chú: "Hồ sơ đã duyệt sẽ được xét lại sau khi sửa. Thời điểm tính thứ tự là lần sửa cuối."
2. Sửa **Ở từ ngày**, **Ở đến ngày**, **Nguyện vọng**, **Diện ưu tiên (nếu có)**.
3. Bấm **Lưu thay đổi** (hoặc **Hủy**).

**Các bước rút hồ sơ** (cùng điều kiện như sửa):

1. Bấm **Rút hồ sơ**. Hộp thoại "Rút hồ sơ này?" ghi: "Không khôi phục được hồ sơ đã rút. Bạn có thể nộp hồ sơ mới khi đợt đăng ký còn mở."
2. Nếu muốn, nhập **Lý do (không bắt buộc)**.
3. Bấm **Rút hồ sơ** để xác nhận (hoặc **Hủy**).

**Các bước khiếu nại** (khi hồ sơ **Bị từ chối**, chưa khiếu nại và còn trước thời hạn **Khiếu nại trước**):

1. Bấm **Khiếu nại**. Hộp thoại **Khiếu nại quyết định từ chối** ghi "Mỗi quyết định chỉ được khiếu nại một lần."
2. Nhập **Lý do khiếu nại** (bắt buộc, tối đa 2000 ký tự).
3. Nếu muốn, bấm **Thêm giấy tờ** để kèm tệp ("Tối đa 5 tệp PDF, JPG hoặc PNG, mỗi tệp tối đa 5 MB."). Bấm biểu tượng bỏ cạnh tên tệp để bỏ tệp đã chọn.
4. Bấm **Gửi khiếu nại** (hoặc **Hủy**).

**Kết quả.** Trang hiện "Đã lưu thay đổi.", "Đã rút hồ sơ." hoặc "Đã gửi khiếu nại." Khiếu nại có trạng thái **Đang chờ xử lý**, sau đó **Được chấp nhận** hoặc **Bị bác**, kèm **Trả lời** nếu có. Hồ sơ đã được xếp phòng hiện "Hồ sơ đã được xếp phòng." và không còn nút sửa, rút.

**Thông báo thường gặp và cách xử lý.**

| Thông báo | Cách xử lý |
| --- | --- |
| "Bạn chưa nộp hồ sơ nào." | Nộp hồ sơ theo SV-09. |
| "Hồ sơ vừa thay đổi. Trang đã được tải lại, hãy xem lại rồi làm lại." | Xem lại hồ sơ mới nhất rồi thao tác lại. |
| "Trạng thái hiện tại của hồ sơ không cho phép thao tác này." | Hồ sơ đã đổi trạng thái; xem kết quả hiện tại. |
| "Hồ sơ đã được xếp phòng nên không sửa hoặc rút được." | Không sửa, rút được nữa; liên hệ Ban quản lý nếu cần. |
| "Đợt đăng ký không trong thời gian nhận hồ sơ." | Đợt đã đóng nên không sửa được. |
| "Không được để trống." | Nhập **Lý do khiếu nại**. |
| "Chỉ được gửi tối đa 5 tệp." | Bỏ bớt tệp. |
| "Tệp này trống." / "Tệp lớn hơn 5 MB." / "Chỉ nhận tệp PDF, JPG hoặc PNG." | Chọn tệp khác hợp lệ. |
| "Đã hết hạn khiếu nại." | Đã quá thời hạn **Khiếu nại trước**; không khiếu nại được nữa. |
| "Quyết định này đã có khiếu nại." | Mỗi quyết định chỉ khiếu nại một lần; theo dõi khiếu nại đã gửi. |

## SV-11 Chuyển ngôn ngữ

> Ảnh màn hình: lựa chọn **Tiếng Việt / English** nằm ở trang đăng nhập, xem ảnh ở [SV-02](#sv-02-đăng-nhập-và-đăng-xuất).

**Mục đích.** Dùng giao diện bằng tiếng Việt hoặc tiếng Anh.

**Ai dùng được.** Mọi người, kể cả khi chưa đăng nhập.

**Các bước.**

1. Khi chưa đăng nhập: ở trang đăng nhập hoặc trang tạo tài khoản, bấm **Tiếng Việt** hoặc **English** ở góc trên bên phải.
2. Khi đã đăng nhập: bấm vào tên của bạn ở góc trên bên phải; ở dòng **Ngôn ngữ**, bấm **Tiếng Việt** hoặc **English**.

**Kết quả.** Mọi chữ trên giao diện đổi ngay sang ngôn ngữ đã chọn. Trình duyệt ghi nhớ lựa chọn cho lần sau.

**Thông báo thường gặp và cách xử lý.** Không có thông báo riêng. Nếu trình duyệt chặn lưu dữ liệu, lựa chọn chỉ giữ cho đến khi tải lại trang; hãy chọn lại.

## Chức năng chưa có trên giao diện

Các chức năng sau đã có ở máy chủ (hoặc đã được lên kế hoạch) nhưng chưa có màn hình cho sinh viên. Tài liệu này không hướng dẫn các bước cho chúng.

- **SV-90 Xem phòng được xếp và yêu cầu hủy chỗ trước khi đến ở:** máy chủ đã có chức năng này nhưng chưa có màn hình; trang chủ hiện chỉ báo "Chưa được xếp phòng".
- **SV-91 Thông báo và tùy chọn nhận email:** máy chủ đã có danh sách thông báo và tùy chọn nhận email nhưng chưa có màn hình.
- **SV-92 Liên kết tài khoản Google:** máy chủ đã có chức năng liên kết nhưng chưa có màn hình.
- **SV-93 Hóa đơn và thanh toán:** phần hóa đơn, thanh toán của sinh viên chưa được xây dựng và chưa có màn hình.
- **SV-94 Tự lấy lại mật khẩu và thay mật khẩu tạm qua email:** máy chủ đã có chức năng này nhưng chưa có màn hình; hiện tại hãy liên hệ Ban quản lý ký túc xá để được cấp mật khẩu tạm, rồi đổi theo SV-03.
