# Approval record: wording of the new S1-F03 ACs (D-6), 2026-11-21

**Type:** Verbatim copy of `ask10.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every `approval_ref` that cites this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated:** "PO".

---

# Xin duyệt câu chữ 18 tiêu chí nghiệm thu mới của S1-F03 (D-6)

Ngày gửi: 2026-11-21. Người gửi: nhóm phát triển backend DMS.

**Cách trả lời.** Ghi câu trả lời ngay sau dấu `==>` dưới mỗi câu. Chọn một phương án (A, B, ...), ghi "Đồng ý" nếu theo đề xuất, hoặc ghi ý kiến khác.

**Bối cảnh.**

- Ở `ask9.md`, PO đã duyệt ba quy trình:
  - P-1: sinh viên gửi yêu cầu sửa thông tin;
  - P-2: sinh viên xem lịch sử thay đổi hồ sơ;
  - P-3: báo cho sinh viên khi Admin sửa hồ sơ.
- Cả ba làm trong Sprint 1, trừ thông báo trong ứng dụng và qua email (Sprint 2).
- Từ ba quy trình đó, nhóm đã viết **18 tiêu chí nghiệm thu** (cách kiểm tra cụ thể cho từng trường hợp).
- PO mới duyệt **quy trình**, chưa duyệt **câu chữ** của các tiêu chí. Nhóm không được tự duyệt, nên các tiêu chí này đang ở trạng thái nháp.

Đặc tả: `specs/003-student-accounts/spec.md`, mục US-S1-F03-008 đến 010, trên nhánh `docs/s1-f03-profile-processes`.

Phần lớn tiêu chí chỉ viết lại đúng quy trình đã duyệt. Có **5 điểm nhóm phải tự diễn giải** vì quy trình chưa nói rõ. Các điểm này được hỏi riêng ở phần 1. Phần 2 là danh sách đầy đủ để duyệt chung.

---

## Phần 1. Năm điểm nhóm tự diễn giải

### D-6a. Sinh viên chưa được duyệt hồ sơ có gửi yêu cầu sửa được không? (AC-S1-F03-008-04)

**Đề xuất.** Không. Hệ thống từ chối (403). Lý do: trước khi được duyệt, sinh viên tự sửa thẳng hồ sơ của mình, nên không cần gửi yêu cầu. BR-AUTH-195 cũng chỉ cho sinh viên chưa được duyệt xem, sửa, nộp hồ sơ, đổi mật khẩu và đăng xuất.

- **A (đề xuất).** Đồng ý.
- **B.** Ý kiến khác (ghi rõ).

==>A

### D-6b. Một yêu cầu sửa nhiều trường: áp dụng tất cả hay không áp dụng gì? (AC-S1-F03-008-07)

**Ví dụ.** Lan xin sửa cả họ tên và email. Admin chấp nhận, nhưng email mới đã có người khác dùng.

- **A (đề xuất).** **Không sửa trường nào**, kể cả họ tên. Yêu cầu vẫn ở trạng thái chờ, và Admin thấy lý do. Cách này tránh hồ sơ bị sửa một nửa.
- **B.** Sửa các trường hợp lệ (họ tên), bỏ qua trường lỗi (email), rồi đóng yêu cầu.

==>A

### D-6c. Ai được duyệt yêu cầu sửa? (AC-S1-F03-008-05, 008-09)

**Đề xuất.** Chỉ System Admin, theo P-1 đã duyệt. Housing Manager, Accommodation Staff, Finance và Maintenance gọi chức năng duyệt thì bị từ chối (403), và cũng không xem được danh sách yêu cầu.

- **A (đề xuất).** Đồng ý.
- **B.** Housing Manager được xem danh sách yêu cầu nhưng không duyệt.

==>A

### D-6d. Sinh viên chưa được duyệt có xem lịch sử được không? (AC-S1-F03-009-05)

**Đề xuất.** Có. Sinh viên ở mọi trạng thái hồ sơ đều xem được lịch sử của chính mình, vì đó là một phần của việc "xem hồ sơ của mình" mà BR-AUTH-195 cho phép. Ví dụ: sinh viên bị từ chối xem được lần nộp trước và lý do từ chối. Nếu chưa nộp hồ sơ lần nào thì lịch sử trống, không báo lỗi.

- **A (đề xuất).** Đồng ý.
- **B.** Chỉ sinh viên đã được duyệt mới xem được lịch sử.

==>A

### D-6e. Dòng báo trên trang chủ hiện trong trường hợp nào? (AC-S1-F03-010-01, 010-03)

**Đề xuất.**

- Dòng báo **hiện** khi System Admin sửa hồ sơ, sửa trực tiếp hoặc qua việc chấp nhận một yêu cầu sửa. Dòng báo ghi ngày của lần sửa gần nhất.
- Dòng báo **không hiện** khi sinh viên tự sửa (ví dụ số điện thoại), và khi Housing Manager duyệt hoặc từ chối hồ sơ. Việc duyệt hay từ chối sinh viên đã thấy ngay trên hồ sơ.
- Dòng báo biến mất khi sinh viên mở trang lịch sử, và hiện lại nếu Admin sửa thêm.
- **A (đề xuất).** Đồng ý.
- **B.** Hiện cả khi Housing Manager duyệt hoặc từ chối hồ sơ.

==>A

---

## Phần 2. Danh sách 18 tiêu chí

### US-S1-F03-008. Sinh viên gửi yêu cầu sửa thông tin


| Mã    | Nội dung tóm tắt                                                                                                                                                                                                                                                                                                                                            |
| ------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 008-01 | Sinh viên đã được duyệt, chưa có yêu cầu nào đang chờ, gửi yêu cầu sửa một hoặc nhiều trường trong số: họ tên, email, khoa, chương trình, tình trạng học tập, giới tính. Mỗi trường có giá trị mới, kèm lý do. Yêu cầu được lưu ở trạng thái "Đang chờ" và ghi nhật ký;**hồ sơ chưa thay đổi**. |
| 008-02 | Yêu cầu bị từ chối và không lưu gì nếu: có mã sinh viên hoặc số điện thoại; không chọn trường nào; thiếu lý do; hoặc giá trị mới sai quy định (quá dài, ngoài danh sách cho phép, email sai định dạng). Hệ thống chỉ ra từng lỗi.                                                                                  |
| 008-03 | Mỗi sinh viên chỉ có một yêu cầu đang chờ. Đang có yêu cầu chờ mà gửi thêm thì bị từ chối. Hai yêu cầu gửi**cùng lúc** thì chỉ một được lưu.                                                                                                                                                                                  |
| 008-04 | Sinh viên chưa được duyệt hồ sơ không gửi được yêu cầu (xem D-6a).                                                                                                                                                                                                                                                                              |
| 008-05 | System Admin xem danh sách yêu cầu đang chờ, cũ nhất lên trước, có phân trang. Vai trò khác bị từ chối (xem D-6c).                                                                                                                                                                                                                            |
| 008-06 | Admin chấp nhận: các giá trị mới được áp dụng theo đúng quy tắc sửa của Admin; yêu cầu chuyển sang "Đã chấp nhận"; cả quyết định và việc sửa hồ sơ đều ghi nhật ký; sinh viên thấy trạng thái mới.                                                                                                                    |
| 008-07 | Admin chấp nhận nhưng email mới đã có người dùng: không áp dụng gì, yêu cầu vẫn chờ, Admin thấy lý do (xem D-6b).                                                                                                                                                                                                                          |
| 008-08 | Admin từ chối mà không ghi lý do thì không được. Có lý do thì yêu cầu chuyển sang "Bị từ chối", sinh viên thấy lý do và có thể gửi yêu cầu mới.                                                                                                                                                                                   |
| 008-09 | Sinh viên chỉ thấy yêu cầu của mình, không có cách nào xem yêu cầu của người khác. Nhân viên không phải System Admin không duyệt được yêu cầu.                                                                                                                                                                                     |
| 008-10 | Hai Admin cùng xử lý một yêu cầu**cùng lúc**: chỉ một quyết định có hiệu lực, người kia bị báo xung đột.                                                                                                                                                                                                                                 |

### US-S1-F03-009. Sinh viên xem lịch sử thay đổi hồ sơ


| Mã    | Nội dung tóm tắt                                                                                                                                                                                                                                                                                                                      |
| ------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 009-01 | Sinh viên xem các thay đổi, mới nhất lên trước: nộp hồ sơ, duyệt hoặc từ chối (kèm lý do), Admin sửa, sinh viên sửa số điện thoại, yêu cầu sửa và quyết định cho yêu cầu đó. Mỗi dòng gồm thời gian, trường, giá trị cũ và mới, và vai trò của người sửa**tại thời điểm sửa**. |
| 009-02 | Không bao giờ hiện tên, email hay mã tài khoản của nhân viên; chỉ hiện vai trò (Sinh viên, Housing Manager, System Admin).                                                                                                                                                                                                 |
| 009-03 | Không hiện các sự kiện bảo mật: đăng nhập sai, bị khóa đăng nhập, đổi hoặc đặt lại mật khẩu, bị đăng xuất.                                                                                                                                                                                                    |
| 009-04 | Chỉ thấy lịch sử của mình, kể cả khi cố gắn mã của sinh viên khác vào yêu cầu.                                                                                                                                                                                                                                          |
| 009-05 | Chưa có thay đổi nào thì danh sách trống, không báo lỗi; sinh viên ở mọi trạng thái hồ sơ đều xem được (xem D-6d).                                                                                                                                                                                                |

### US-S1-F03-010. Dòng báo khi Admin sửa hồ sơ


| Mã    | Nội dung tóm tắt                                                                                                                                                                                              |
| ------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 010-01 | Sau khi Admin sửa hồ sơ (trực tiếp hoặc qua yêu cầu được chấp nhận), trang chủ sinh viên hiện "Hồ sơ của bạn đã được Admin chỉnh sửa ngày …", với ngày của lần sửa gần nhất. |
| 010-02 | Dòng báo biến mất khi sinh viên mở trang lịch sử, và hiện lại nếu Admin sửa thêm.                                                                                                                  |
| 010-03 | Sinh viên tự sửa, hoặc Housing Manager duyệt hay từ chối, thì không hiện dòng báo (xem D-6e).                                                                                                        |

Tiêu chí thứ 19 (010-04, thông báo trong ứng dụng và email) để Sprint 2, không cần duyệt bây giờ.

**Câu hỏi.** Đồng ý cho 18 tiêu chí trên chuyển sang sẵn sàng, theo các lựa chọn ở D-6a đến D-6e?

- **A (đề xuất).** Đồng ý.
- **B.** Cần sửa (ghi rõ mã tiêu chí và nội dung cần sửa).

==>A

Người duyệt (ghi tên hoặc vai trò, và mã xác nhận nếu có):

==>PO

---

## Lưu ý thêm (không cần trả lời)

Ba quy trình mới cần lưu thêm một số dữ liệu chưa có trong thiết kế cơ sở dữ liệu (ERD v1):

- danh sách các yêu cầu sửa;
- vai trò của người sửa, ghi tại thời điểm sửa;
- thời điểm sinh viên mở lịch sử lần gần nhất.

Nhóm sẽ đề xuất phần sửa ERD trong bản kế hoạch (`/speckit.plan`) và xin duyệt trước khi tạo bảng.
