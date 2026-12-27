# Approval record: S2-F12 audit wording (AC-S2-F12-012-02), 2026-12-25

**Type:** a verbatim copy of `ask-s2-f12-audit.md`, A's question sheet for the PO (who approved the AC) and the lead. The sheet sits at the repository root and is not committed. The user relayed the answers on 2026-12-25 with the message "đã chốt câu trả lời cho 2 file". The copy is in the section "Answered sheet".

**Reading the answers.** The answers carry no name or date. Each question is addressed to the PO and the lead. Each answer is recorded as their answer, relayed by the user. Nothing here is an AI agent's approval.

**Documents reviewed:** `main` at commit `c81aafdf`: AC-S2-F12-012-02 in `specs/012-s2-account-administration/spec.md`, and the audit review behind PR #155.

**Numbering:** `21-` follows `20-approval-record-s2-f14.md`, the highest number on any remote branch on 2026-12-25. Record `22-` holds the S2-F17 sheet answered the same day.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| AU-1 | "A" | REJECTED entries are only for declared business rejections, such as `LAST_ADMINISTRATOR`. Validation, 401, 403, 404 and conflict refusals write no audit entry. "A refused write leaves only its REJECTED entry" means that a declared rejection leaves no SUCCESS entry beside it. The code on `main` already does this. |
| AU-2 | "A" | Opening a session is not "a write of this feature". Password and Google sign-in stay unaudited, as in Sprint 1. |
| AU-3 | "A" | A role change that ends building assignments may write two entries, `ACCOUNT_ROLES_CHANGED` and `STAFF_BUILDINGS_ENDED`, one per changed record. "One audit entry" is read per state change. |

With these readings, AC-S2-F12-012-02 is met by the code and tests on `main` (PR #155). Its status may move to `implemented`.

## Answered sheet

# Câu hỏi về audit cho S2-F12 (AC-S2-F12-012-02)

Ngày lập: 2026-12-23. Người lập: A (phụ trách 2.03 và S2-PLAT-RL).

**Tình hình.**

- Cả 10 slice của S2-F12 đã lên `main`, và 49/50 AC đã `implemented`.
- AC còn lại là **AC-S2-F12-012-02**:

  > Given any successful write of this feature, when it commits, then one audit entry in the same transaction records the actor, the time, the target, the previous and new values and, where required, the reason. A refused write leaves only its REJECTED entry. No audit entry, log line or response contains a password, a temporary password or a link secret, except the one-time display of a temporary password to the administrator.
  >
- A đã rà mọi thao tác ghi trên `main`. Hai điểm đã đạt:

  - audit ghi trong cùng transaction với thao tác;
  - không có secret trong audit, log hay response, ngoài lần hiển thị mật khẩu tạm một lần cho quản trị viên.
- A đang sửa các lỗi rõ ràng và thêm test trên nhánh `fix/s2-f12-audit-evidence`:

  - C-11: lý do từ chối hồ sơ chưa nằm trong cột `reason`;
  - thiếu test cho các event recovery;
  - thiếu test quét secret.
- Ba câu dưới đây là cách hiểu câu chữ của AC. A không tự quyết được. AC giữ `in_progress` cho đến khi có câu trả lời.

**Cách trả lời.** Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**. A chép nguyên văn vào biên bản tiếp theo trong `backend/docs/reviews/sprint2/`. A không tự điền thay.

---

## Tóm tắt


| #    | Câu hỏi                                                                                                  | Người trả lời            | Đang chặn      | Mức    |
| ---- | ---------------------------------------------------------------------------------------------------------- | ---------------------------- | ---------------- | ------- |
| AU-1 | "A refused write leaves only its REJECTED entry": mọi lần bị từ chối, hay chỉ từ chối nghiệp vụ? | PO (người duyệt AC), lead | Đóng AC 012-02 | **Cao** |
| AU-2 | Đăng nhập thành công có phải ghi audit không?                                                      | PO, lead                     | Đóng AC 012-02 | Vừa    |
| AU-3 | Một lần đổi role ghi hai entry: có được không?                                                    | PO, lead                     | Đóng AC 012-02 | Thấp   |

---

## AU-1. Từ chối nào phải để lại entry REJECTED?

**Hiện trạng trên `main`.** Chỉ có một lỗi được ghi `REJECTED`: `LAST_ADMINISTRATOR`, khi vô hiệu hóa hoặc bỏ role của quản trị viên cuối cùng. Khi đó transaction rollback nên không có dòng SUCCESS.

Mọi lần từ chối khác đều **không ghi gì**:

- thiếu lý do, dữ liệu sai (400);
- không đủ quyền (403), tự đặt lại mật khẩu cho chính mình;
- không tìm thấy (404);
- xung đột phiên bản;
- email đã dùng;
- Google đã liên kết hoặc liên kết thất bại;
- link hết hạn;
- tệp vượt hạn mức.

Một số test hiện có còn khẳng định là **không** có dòng audit nào trong các trường hợp đó, ví dụ `AdminPasswordResetIT` (403) và `StaffAccountsIT#invalidOrUnchangedRoleChangesChangeNothing`.

**Lựa chọn.**

- **A (khuyến nghị):** REJECTED chỉ dành cho các từ chối nghiệp vụ đã khai báo, như `LAST_ADMINISTRATOR`.
  - Lỗi validation, 401, 403, 404 và xung đột không ghi audit.
  - Câu "leaves only its REJECTED entry" được hiểu là: khi một từ chối đã khai báo xảy ra, không có dòng SUCCESS đi kèm.
  - Giữ nguyên code; A chỉ thêm test cho ý "không có SUCCESS".
- **B:** mọi lần bị từ chối của mọi thao tác ghi trong S2-F12 đều ghi một entry REJECTED, kèm mã lỗi, actor và target.
  - Phải sửa khoảng 12 handler và đổi các test đang khẳng định "không có dòng nào".
  - Cần cân nhắc: request ẩn danh và brute-force có thể làm phình bảng audit.
- **C:** chỉ ghi REJECTED cho từ chối vì quyền (403) và từ chối nghiệp vụ; không ghi cho lỗi validation hay 404.

==>A

## AU-2. Đăng nhập thành công có phải ghi audit không?

**Hiện trạng.**

- Đăng nhập bằng mật khẩu và đăng nhập bằng Google đều mở phiên mà **không** ghi audit.
- Chỉ sự kiện bị khóa đăng nhập (`LOGIN_LOCKED`) được ghi.
- Đăng nhập bị từ chối vì mật khẩu tạm đã hết hạn hoặc tài khoản không đủ điều kiện cũng không ghi.
- Cách làm này có từ Sprint 1 (S1-F01, S1-F02).

**Lựa chọn.**

- **A (khuyến nghị):** mở phiên không phải là "write of this feature". Giữ như Sprint 1, vì đăng nhập đã có log riêng và rate-limit.
- **B:** S2-F12 phải ghi audit cho đăng nhập Google thành công, vì đây là luồng mới của slice S10. Đăng nhập bằng mật khẩu giữ như Sprint 1.
- **C:** ghi audit cho mọi lần đăng nhập thành công. Như vậy sẽ đổi cả hành vi của Sprint 1.

==>A

## AU-3. Một lần đổi role ghi hai entry

**Hiện trạng.** Khi bỏ role Accommodation Staff của một tài khoản, một transaction ghi hai entry:

- `ACCOUNT_ROLES_CHANGED`: role cũ và mới, kèm lý do;
- `STAFF_BUILDINGS_ENDED`: các tòa nhà được giao bị kết thúc, cùng lý do.

**Lựa chọn.**

- **A (khuyến nghị):** chấp nhận. "One audit entry" được hiểu là mỗi thay đổi trạng thái có một entry; hai bản ghi khác nhau thay đổi thì có hai entry.
- **B:** gộp phần tòa nhà vào `new_values` của `ACCOUNT_ROLES_CHANGED` và bỏ `STAFF_BUILDINGS_ENDED`.

==>A

