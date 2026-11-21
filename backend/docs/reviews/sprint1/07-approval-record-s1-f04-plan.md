# Approval record S1-F04 plan, 2026-11-21

**Type:** Verbatim copy of `ask-s1-f04-plan.md` as answered and relayed by the user on 2026-11-21. It is the evidence for decisions D-2, D-3 and D-4 of `specs/004-housing/plan.md`. Answers are kept exactly as written; the team did not fill in any answer.

**Approvers.** The answers carry no name or date, although the document asked for them. Each question was addressed to the roles in its summary table (D-2: frontend and backend leads; D-3, D-4: architect), and the user relayed the answers on 2026-11-21. A reviewer should confirm the roles before treating these as signed approvals.

---

# Câu hỏi cần duyệt: plan S1-F04 (D-2, D-3, D-4)

Ngày: 21/11/2026. Tài liệu liên quan (nhánh `docs/s1-f04-spec`):

- `specs/004-housing/plan.md`
- `specs/004-housing/research.md`
- `specs/004-housing/contracts/housing-api.md`

Cách trả lời: ghi sau dấu `==>`. Có thể chỉ ghi chữ cái phương án (A, B…) hoặc ghi ý khác. Mỗi câu xin ghi kèm **người duyệt (vai trò) và ngày**, vì AI không được tự duyệt.


| Câu | Người duyệt                                   | Đang chặn                                                                                                |
| ---- | ------------------------------------------------ | ---------------------------------------------------------------------------------------------------------- |
| D-2  | Trưởng nhóm frontend + trưởng nhóm backend | Viết controller và DTO của S1-F04                                                                       |
| D-3  | Kiến trúc sư                                  | AC-S1-F04-006-04 (từ chối sức chứa/giá thuê gửi kèm khi tạo phòng); có ảnh hưởng tới S1-F02 |
| D-4  | Kiến trúc sư                                  | Toàn bộ code S1-F04                                                                                      |

---

## D-2. Chốt route, tên trường và mã lỗi của API nhà ở (cho frontend)

Mọi route dưới đây là thao tác **thay đổi dữ liệu**, chỉ Housing Manager được gọi; vai trò khác nhận 403. Các API **xem** (danh sách, chi tiết, lịch sử giá) thuộc S1-F05, không nằm ở đây.

**Tòa nhà**


| Route                                         | Gửi lên                              | Kết quả               |
| --------------------------------------------- | -------------------------------------- | ----------------------- |
| `POST /api/buildings`                         | `code`, `address`, `floorCount`        | 201, trả về tòa nhà |
| `PATCH /api/buildings/{buildingId}`           | `version` và các trường muốn sửa | 200                     |
| `POST /api/buildings/{buildingId}/deactivate` | —                                     | 200                     |
| `POST /api/buildings/{buildingId}/reactivate` | —                                     | 200                     |
| `DELETE /api/buildings/{buildingId}`          | —                                     | 204 (xóa mềm)         |

**Loại phòng**


| Route                                                 | Gửi lên                                                                   | Kết quả                                                      |
| ----------------------------------------------------- | --------------------------------------------------------------------------- | -------------------------------------------------------------- |
| `POST /api/room-types`                                | `name`, `description` (không bắt buộc), `bedCapacity`, `monthlyRent`     | 201                                                            |
| `PATCH /api/room-types/{roomTypeId}`                  | `version`, `name`, `description` (không cho sửa sức chứa/giá ở đây) | 200                                                            |
| `POST /api/room-types/{roomTypeId}/capacity-versions` | `bedCapacity`                                                               | 201 (tạo phiên bản mới) hoặc 200 (giá trị không đổi) |
| `POST /api/room-types/{roomTypeId}/deactivate`        | —                                                                          | 200                                                            |
| `POST /api/room-types/{roomTypeId}/reactivate`        | —                                                                          | 200                                                            |

**Phòng**


| Route                             | Gửi lên                                                               | Kết quả |
| --------------------------------- | ----------------------------------------------------------------------- | --------- |
| `POST /api/rooms`                 | `buildingId`, `floor` (chuỗi, ví dụ "3"), `roomNumber`, `roomTypeId` | 201       |
| `PATCH /api/rooms/{roomId}`       | `version`, `roomNumber` (chỉ được sửa số phòng)                  | 200       |
| `POST /api/rooms/{roomId}/status` | `status`: `AVAILABLE`, `UNDER_MAINTENANCE` hoặc `INACTIVE`             | 200       |

**Dữ liệu trả về**

- **Tòa nhà:** `id`, `code`, `address`, `floorCount`, `status`, `version`.
- **Loại phòng:** `id`, `name`, `description`, `status`, `capacityVersion`, `bedCapacity`, `monthlyRent`, `rentEffectiveFrom`, `version`.
- **Phòng:** `id`, `buildingId`, `buildingCode`, `floor`, `roomNumber`, `status`, `roomTypeId`, `roomTypeName`, `capacityVersion`, `bedCapacity`, `monthlyRent`, `version`. Hai trường `bedCapacity` và `monthlyRent` là giá trị **tính ra** từ loại phòng, chỉ để đọc.

**Quy ước chung**

- **Không thay đổi gì.** Gửi yêu cầu không làm thay đổi gì (ví dụ đặt trạng thái giống hiện tại) thì nhận 200, kèm `"message": "No change"`.
- **Trường `version`.** Mọi yêu cầu sửa phải gửi `version` lấy từ lần đọc trước. Nếu trong lúc đó người khác đã sửa, nhận 409 `VERSION_CONFLICT`; frontend nên tải lại dữ liệu và cho người dùng sửa lại.
- **Mã lỗi 409:** `BUILDING_CODE_TAKEN`, `FLOOR_COUNT_BELOW_USED_FLOOR`, `BUILDING_HAS_ACTIVE_ROOMS`, `BUILDING_HAS_ROOMS`, `BUILDING_INACTIVE`, `ROOM_TYPE_NAME_TAKEN`, `ROOM_TYPE_IN_USE`, `ROOM_TYPE_HAS_PENDING_REASSIGNMENT`, `ROOM_TYPE_INACTIVE`, `ROOM_NUMBER_TAKEN`, `ROOM_HAS_RESERVATIONS`, `MAINTENANCE_COMPLETION_REQUIRED`, `VERSION_CONFLICT`.
- **Lỗi 400 `VALIDATION_FAILED`**, với các mã chi tiết trong `error.details`:
  - `FIELD_NOT_EDITABLE`: gửi trường không được phép;
  - `FLOOR_OUT_OF_RANGE`: tầng vượt quá số tầng của tòa;
  - `REFERENCE_NOT_FOUND`: tòa nhà hoặc loại phòng gửi lên không tồn tại.

Chi tiết đầy đủ ở `specs/004-housing/contracts/housing-api.md`.

Có đồng ý bộ route, tên trường và mã lỗi trên không?

- A. Đồng ý toàn bộ
- B. Đồng ý, nhưng sửa các điểm sau (ghi rõ route, trường hoặc mã lỗi cần đổi)
- C. Muốn bỏ trường `version` khi sửa: chấp nhận rủi ro hai người sửa cùng lúc thì người sau ghi đè người trước

==>A

---

## D-3. Bật từ chối trường lạ trong JSON cho toàn hệ thống

**Vấn đề.** Hiện tại backend (theo mặc định của Spring Boot) **lặng lẽ bỏ qua** mọi trường JSON mà nó không biết. Ví dụ khi tạo phòng, người gọi gửi thêm `"bedCapacity": 9`: hệ thống vẫn tạo phòng thành công và bỏ qua con số 9. Như vậy AC-S1-F04-006-04 ("gửi kèm sức chứa hoặc giá thuê thì phải bị từ chối 400") **không đạt**. S1-F02 cũng có yêu cầu tương tự: đăng ký mà gửi kèm vai trò thì phải bị từ chối (AC-S1-F02-010-04).

**Đề xuất gồm hai lớp:**

1. Ở các API nhà ở, khai báo rõ các trường bị cấm (`bedCapacity`, `monthlyRent`, `buildingId`, `floor`…). Gửi lên thì bị 400, kèm thông báo chỉ sang đúng thao tác cần dùng.
2. Bật cấu hình `fail-on-unknown-properties` cho **toàn hệ thống**: mọi trường không khai báo đều bị 400. Lớp này bắt được cả trường hợp gõ sai tên, ví dụ `bed_capacity`.

Lớp 2 là thay đổi ở `platform`, nên áp dụng cho **mọi module**, kể cả S1-F02.

- A. Đồng ý cả hai lớp (khuyến nghị)
- B. Chỉ làm lớp 1 (chấp nhận rằng trường gõ sai tên sẽ bị bỏ qua)
- C. Ý khác

==>A

---

## D-4. Duyệt các lựa chọn kỹ thuật R1–R12 và cách chia module

Tóm tắt các điểm chính (chi tiết ở `specs/004-housing/research.md`):

- **R1. Chia hai module.**

  - `housing` quản lý tòa nhà, loại phòng và phòng.
  - `accommodation` giữ bảng đặt chỗ `room_assignment`. Ở Sprint 1 bảng này chỉ để đọc.
  - Housing hỏi "phòng còn đặt chỗ chặn không" qua một giao diện (SPI) mà accommodation cài đặt, nên housing không phụ thuộc trực tiếp vào accommodation. Cách này giống S1-F02 và tránh vòng phụ thuộc khi Sprint 2 làm phân phòng.
- **R2. Kiểm tra quyền Housing Manager trong từng use case**, không dùng annotation trên controller (không phải bật method security cho toàn hệ thống). Điều kiện từ S1-F02: mỗi request phải mang vai trò của tài khoản dưới dạng `ROLE_<mã vai trò>` và mang mã tài khoản (UUID).
- **R4. Khóa dòng trong cơ sở dữ liệu** theo thứ tự tòa nhà → loại phòng → phòng, như ERD v1 §11 mà PO đã duyệt ở FND-28/29. Có test chạy song song cho từng cặp thao tác dễ tranh chấp, lặp 20 lần.
- **R5. Điều kiện chặn chuyển phòng sang Inactive:** còn CheckedIn, hoặc còn Allocated chưa hết hạn, theo quyết định S4-7 và S4-9.
- **R6. Lỗi trùng dữ liệu** (trùng mã tòa, trùng số phòng…) trả **409** kèm mã lỗi rõ ràng. Hiện tại, nếu hai người tạo trùng cùng lúc, platform trả **500**.
- **R7. Audit:** ghi mọi thao tác thành công; không ghi khi không có gì thay đổi; ghi REJECTED khi ngừng hoạt động loại phòng bị từ chối (BR-RT-10).
- **R10. Trường `version`** chống ghi đè khi hai người cùng sửa (xem thêm D-2).
- **R12. Phụ thuộc S1-F02.** Các bảng nhà ở có khóa ngoại tới bảng tài khoản và bảng sinh viên của S1-F02. Vì vậy chỉ tạo được bảng nhà ở sau khi schema của S1-F02 đã nằm trên nhánh nền. Trong lúc chờ vẫn làm được phần domain và test web.
- **Tách changeset:** 4 file, gồm `housing/001-building`, `002-room-type`, `003-room` và `accommodation/001-room-assignment`.
- A. Duyệt toàn bộ R1–R12 và cách chia module
- B. Duyệt, trừ các mục sau (ghi số R và lý do)
- C. Muốn bỏ khóa ngoại tới bảng tài khoản/sinh viên để làm S1-F04 trước S1-F02 (giảm tính toàn vẹn dữ liệu, cần cân nhắc)

==>A
