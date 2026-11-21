# Approval record S1-F04 analysis follow-up, 2026-11-21

**Type:** Verbatim copy of `ask-s1-f04-analyze.md` as answered and relayed by the user on 2026-11-21. It is the evidence for the six ACs added by the `/speckit.analyze` remediation, the contract addendum "Edits and field lengths", and dependency DEP-1. Answers are kept exactly as written; the team did not fill in any answer.

**Approvers.** The answers carry no name or date, although the document asked for them. Each question was addressed to the roles in its summary table (1: PO / BA; 2: frontend and backend leads; 3: the S1-F02 implementer or the architect), and the user relayed the answers on 2026-11-21. A reviewer should confirm the roles before treating these as signed approvals.

**Item numbering used by `approval_ref`:** "A-<n>" refers to "Câu <n>" below.

---

# Câu hỏi cần duyệt sau bước phân tích S1-F04

Ngày: 21/11/2026. Tài liệu liên quan (nhánh `docs/s1-f04-spec`):
- `specs/004-housing/analysis.md`
- `specs/004-housing/spec.md`
- `specs/004-housing/contracts/housing-api.md`

Cách trả lời: ghi sau dấu `==>`. Có thể chỉ ghi chữ cái phương án (A, B…) hoặc ghi ý khác. Mỗi câu xin ghi kèm **người duyệt (vai trò) và ngày**, vì AI không được tự duyệt.

| Câu | Người duyệt | Đang chặn |
| --- | --- | --- |
| 1 | PO / BA | Các test và code cho độ dài trường, khoảng trắng, xung đột `version` |
| 2 | Trưởng nhóm frontend + backend | Cách API xử lý khi sửa dữ liệu (PATCH) |
| 3 | Người làm S1-F02 hoặc kiến trúc sư | Phân quyền Housing Manager khi chạy thật |

---

## Câu 1. Duyệt 6 tiêu chí nghiệm thu (AC) mới

Bước phân tích phát hiện các thiếu sót sau, và nhóm đã viết thêm AC cho chúng:

**a. Độ dài trường (lỗi nghiêm trọng).** Độ dài tối đa đã được BA chốt ở BQ-22e, nhưng chưa có AC nào kiểm tra. Nếu nhập mã tòa dài 21 ký tự, hệ thống hiện sẽ trả **lỗi 500** (lỗi hệ thống) thay vì 400 (dữ liệu không hợp lệ).
- **AC-S1-F04-001-07:** mã tòa tối đa 20 ký tự, địa chỉ tối đa 500; quá thì 400. Mã tòa được cắt khoảng trắng hai đầu, nên `" b1 "` bị coi là trùng với `"B1"`.
- **AC-S1-F04-002-05:** tên loại phòng tối đa 200 ký tự; quá thì 400. Tên được cắt khoảng trắng trước khi kiểm tra trùng.
- **AC-S1-F04-006-09:** số phòng và tầng tối đa 20 ký tự; quá thì 400. `" a101 "` bị coi là trùng với `"A101"` trong cùng tòa.

**b. Hai người cùng sửa một bản ghi.** Trường hợp này có test nhưng chưa có AC.
- **AC-S1-F04-001-08** (sửa tòa nhà), **AC-S1-F04-003-04** (sửa loại phòng), **AC-S1-F04-007-05** (sửa phòng):
  - Người sửa sau dùng dữ liệu đã cũ thì nhận 409 `VERSION_CONFLICT`, không ghi đè.
  - Trường không gửi lên thì giữ nguyên.
  - Gửi `null` cho trường bắt buộc thì 400.
  - Riêng `description` của loại phòng, gửi `null` thì xóa mô tả.

Có duyệt 6 AC trên không?

- A. Duyệt cả 6
- B. Duyệt, trừ các AC sau (ghi mã AC và lý do)

==> A. Duyệt cả 6

---

## Câu 2. Cách API xử lý khi sửa dữ liệu (dành cho frontend)

Đây là phần bổ sung cho contract API nhà ở đã chốt ở D-2:

- Khi sửa (PATCH), trường **không gửi** thì giữ nguyên.
- Gửi `null` cho trường bắt buộc (`code`, `address`, `floorCount`, `name`, `roomNumber`) thì nhận 400.
- Gửi `null` cho `description` (không bắt buộc) thì mô tả bị xóa.
- Độ dài tối đa sau khi cắt khoảng trắng: `code`, `roomNumber`, `floor` là 20; `name` là 200; `address` là 500. Quá thì nhận 400, kèm tên trường bị lỗi.

Frontend nên tự kiểm tra các độ dài này trên form để người dùng thấy lỗi sớm.

- A. Đồng ý
- B. Đồng ý, nhưng sửa các điểm sau (ghi rõ)

==> A. Đồng ý

---

## Câu 3. Yêu cầu đối với S1-F02 để phân quyền Housing Manager chạy được

Phần nhà ở (S1-F04) kiểm tra "người gọi có phải Housing Manager không" dựa vào thông tin đăng nhập do S1-F02 cung cấp. Để việc này chạy đúng, ở **mỗi request**, S1-F02 cần:

1. Đưa các vai trò của tài khoản (đọc từ cơ sở dữ liệu DMS) vào dưới dạng `ROLE_<mã vai trò>`, ví dụ `ROLE_HOUSING_MANAGER`.
2. Đặt **tên principal** là UUID của tài khoản, để phần nhà ở ghi đúng người thực hiện vào nhật ký audit.

Hiện các tài liệu plan và tasks của S1-F02 chưa ghi rõ hai điểm này. S1-F04 đã thêm task T071 để kiểm tra bằng luồng đăng nhập thật khi S1-F02 xong.

- A. Đồng ý, S1-F02 sẽ đáp ứng đúng hai điểm trên
- B. S1-F02 dự kiến làm khác (ghi rõ cách làm, để nhóm sửa phần nhà ở cho khớp)

==> A
