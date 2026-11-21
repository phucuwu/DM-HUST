# Approval record S1-F04, 2026-11-21

**Type:** Verbatim copy of `ask-s1-f04.md` as answered and relayed by the user on 2026-11-21. It is the evidence behind every S1-F04 `approval_ref` that cites this file. Answers are kept exactly as written; the team did not fill in any answer.

**Approver as stated in the answers:** item 8 "Người duyệt: PO, ngày 21/11/2026". Items 1–7 carry no name; they were addressed to the PO/BA.

**Item numbering used by `approval_ref`:** "S4-<n>" refers to "Câu <n>" below.

---

# Câu hỏi cần PO/BA trả lời: S1-F04 (tòa nhà, loại phòng, phòng)

Ngày: 21/11/2026. Spec liên quan: `specs/004-housing/spec.md` (nhánh `docs/s1-f04-spec`).

Cách trả lời: ghi câu trả lời sau dấu `==>` của từng câu. Có thể chỉ ghi chữ cái phương án (A, B…) hoặc ghi ý khác. Ở các câu duyệt, vui lòng ghi kèm **tên người duyệt và ngày** (giống mục 13 của `05-approval-record.md`), vì AI không được tự duyệt.

---

## Câu 1. Duyệt nội dung các tiêu chí nghiệm thu (AC) của S1-F04

Spec có 52 AC:

- **40 AC đã công bố trước đây.** Giữ nguyên mã, chỉ viết rõ câu chữ hơn, không đổi ý nghĩa.
- **12 AC mới:**
  - Kiểm tra quyền riêng cho từng thao tác: sửa thông tin loại phòng, đổi sức chứa loại phòng, đổi trạng thái loại phòng, tạo phòng, sửa phòng. System Administrator và Accommodation Staff bị từ chối 403. Riêng tài khoản có cả System Administrator **và** Housing Manager thì được phép.
  - Bảng phòng không có cột sức chứa/giá thuê; sức chứa và giá của phòng luôn bằng giá trị của loại phòng.
  - Phòng vẫn ở trạng thái Available khi đã được đặt hết chỗ.
  - Gửi giá trị trạng thái không hợp lệ thì trả lỗi 400.
  - 4 tình huống Sprint 2 (để "hoãn", không làm ở Sprint 1):
    - tháng đã xuất hóa đơn có khoảng trống;
    - lịch đổi giá hoặc đổi loại phòng đang chờ thì không sửa được;
    - sức chứa ở ngày trong quá khứ dùng phiên bản cũ;
    - đổi loại phòng với hóa đơn có khoảng trống.

Có duyệt toàn bộ 52 AC theo nội dung trong spec không?

- A. Duyệt tất cả
- B. Duyệt, trừ các AC sau (ghi mã AC và lý do)

==> A

## Câu 2. Duyệt hai rủi ro thiết kế FND-28 và FND-29 (mức P1)

Hai vấn đề này mới chỉ được AI rà soát, **chưa có người duyệt**. Vì vậy hiện tại không được tạo bảng hay viết code cho phần tòa nhà, loại phòng và phòng.

- **FND-28.** Đổi sức chứa loại phòng chạy cùng lúc với tạo phòng mới có thể sinh ra một phòng dùng phiên bản sức chứa đã cũ. Cách xử lý: khóa dòng loại phòng rồi đọc lại phiên bản mới nhất (ERD v1 §11).
- **FND-29.** Xóa, ngừng hoạt động hoặc giảm số tầng của tòa nhà chạy cùng lúc với tạo phòng có thể sinh ra phòng nằm trong tòa đã xóa, tòa ngừng hoạt động, hoặc ở tầng vượt quá số tầng. Cách xử lý: khóa dòng tòa nhà trước khi kiểm tra (ERD v1 §11).

Có chấp thuận cách xử lý trong ERD v1 §11 cho FND-28 và FND-29 không?

- A. Chấp thuận cả hai
- B. Chưa, cần xem lại (ghi lý do)

==> A

## Câu 3. Kiểm thử bằng dữ liệu giả cho các tình huống của Sprint 2

Ở Sprint 1 chưa có chức năng phân phòng và chưa có chức năng đổi loại phòng. Một số quy tắc của Sprint 1 vẫn phải kiểm tra được dữ liệu đó, ví dụ: "không được chuyển phòng sang Inactive khi còn sinh viên đã đặt chỗ, kể cả đặt cho học kỳ sau".

Đề xuất: trong test, chèn trực tiếp dòng đặt chỗ (hoặc dòng đổi loại phòng đang chờ) vào cơ sở dữ liệu, rồi kiểm tra quy tắc của Sprint 1 có chặn đúng không. Cách này **chỉ chứng minh quy tắc chặn của Sprint 1**, không chứng minh chức năng phân phòng hay đổi loại phòng của Sprint 2.

- A. Đồng ý cách kiểm thử này
- B. Không đồng ý, để các AC đó sang Sprint 2

==> A

## Câu 4. Quản lý tòa nhà: làm API, không seed

Brief của S1-F04 cho phép seed sẵn dữ liệu tòa nhà cho buổi demo. Tuy nhiên BA đã chốt ở Q-08: "Làm luôn API phần này, không seed". Spec làm theo Q-08.

Xác nhận vẫn giữ quyết định Q-08?

- A. Giữ: có API tạo, sửa, ngừng hoạt động, kích hoạt lại, xóa mềm tòa nhà; không seed
- B. Đổi sang seed (ghi lý do)

==> A

## Câu 5. Sửa thông tin, đổi sức chứa, đổi trạng thái loại phòng làm ở Sprint 1

Brief xếp ba chức năng này vào nhóm "làm sau khi duyệt hợp đồng sprint" (PR-RT-03, PR-RT-04, PR-RT-05). Phạm vi Sprint 1 của BA (`01-ba-decisions.md` §7) đã ghi cả ba là **làm trong Sprint 1**. Spec làm theo phạm vi của BA.

- A. Đồng ý làm cả ba ở Sprint 1
- B. Dời sang Sprint 2 (ghi chức năng nào)

==> A

## Câu 6. Thao tác không đổi gì thì không ghi nhật ký (audit)

Ví dụ: chuyển một phòng đang Available sang Available, hoặc ngừng hoạt động một loại phòng đã ngừng. Hệ thống báo "không có gì thay đổi".

Đề xuất:

- Thao tác không đổi gì thì **không ghi** dòng audit.
- Thao tác bị từ chối chỉ ghi audit (với kết quả REJECTED) khi có quy tắc yêu cầu. Hiện chỉ có trường hợp ngừng hoạt động loại phòng bị từ chối vì đang có lịch đổi loại phòng nhắm tới nó (BR-RT-10).
- A. Đồng ý
- B. Muốn ghi audit cả thao tác không đổi gì
- C. Muốn ghi audit mọi thao tác bị từ chối

==> A

## Câu 7. Quy tắc chặn chuyển phòng sang Inactive chặt hơn đặc tả

BR-RM-06 nói: không được chuyển sang Inactive khi còn đặt chỗ "đang hiệu lực" (hiện tại hoặc tương lai).

Spec chặn khi còn **bất kỳ** đặt chỗ nào ở trạng thái Allocated hoặc CheckedIn, bất kể ngày. Hệ quả:

- Sinh viên được phân phòng nhưng không đến nhận phòng (đặt chỗ đã qua ngày) vẫn chặn.
- Sinh viên ở quá hạn mà chưa làm thủ tục trả phòng vẫn chặn.

Lý do: Sprint 2 mới quy định cách hủy đặt chỗ và xử lý trường hợp không đến. Chặn chặt hơn thì an toàn hơn cho tới lúc đó.

- A. Đồng ý chặn chặt hơn cho tới Sprint 2
- B. Chỉ chặn đúng như BR-RM-06 (chỉ đặt chỗ hiện tại hoặc tương lai)

==> B

## Câu 8. Duyệt để bắt đầu làm

Sau khi trả lời các câu trên, xin duyệt chính thức để chuyển các AC của Sprint 1 sang trạng thái `ready`. Đây là điều kiện bắt buộc trước khi viết code (gate G4).

Vui lòng ghi **tên người duyệt, vai trò (PO/BA) và mã hoặc ngày duyệt**:

==> Người duyệt: PO, ngày 21/11/2026
