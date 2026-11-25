# Frontend dependency request: housing reads and occupancy contract (WBS 1.08), 2026-11-24

**Type:** Request from the frontend to the backend. Not an approval record and not a source; it
changes no spec, contract or registry entry. The backend owns the change through the S1-F04 or
S1-F05 spec and contract, with owner approval (Constitution Principle IX, X).

**Status:** Delivered for DEP-F09-1 to 4 on 2026-11-25 by PR #19 (commit `db593ef`), recorded in
`18-fe-housing-read-delivery.md`. The two "không gấp" items stay open.

**Why:** The frontend has delivered S1-F06, S1-F07 and S1-F08. WBS 1.08 (buildings, room types,
rooms, occupancy dashboard) needs reads that do not exist yet:

- `specs/004-housing/contracts/housing-api.md` has write operations only: "Reads. Lists, details and
  price history are S1-F05."
- S1-F05 deferred the directory: AC-S1-F05-002-01 is `deferred`.
- The PO approved adding the reads to Sprint 1: `14-approval-record.md`, FE-04, answer "A".
- The grants already exist in `OperationPermissions` (`BUILDING_ROOM_DIRECTORY_READ`,
  `ROOM_TYPE_DETAILS_READ`, `CURRENT_RENT_READ`) but no endpoint uses them.

Frontend side: `specs/009-frontend-housing/spec.md` (S1-F09, pending these items).

## Việc cần backend làm

Ghi vào contract với `x-status: AGREED`; trưởng nhóm FE xác nhận tên trường như D-2. Trường lấy
theo schema `Building`, `RoomType`, `Room` đã có trong `housing-api.md`. Mọi list dùng envelope
phân trang chung (`items`, `page`, `size`, `totalElements`, `totalPages`).

- [x] **DEP-F09-1** `GET /api/buildings` (lọc `status`) và `GET /api/buildings/{buildingId}`.
  Trả `id`, `code`, `address`, `floorCount`, `status`, `version`. Grant
  `BUILDING_ROOM_DIRECTORY_READ`.
- [x] **DEP-F09-2** `GET /api/room-types` (lọc `status`) và `GET /api/room-types/{roomTypeId}`.
  Trả `id`, `name`, `description`, `status`, `bedCapacity`, `monthlyRent`, `rentEffectiveFrom`,
  `capacityVersion`, `version`. Grant `ROOM_TYPE_DETAILS_READ`; `monthlyRent` chỉ trả cho role có
  `CURRENT_RENT_READ`.
- [x] **DEP-F09-3** `GET /api/rooms` (lọc `buildingId`, `floor`, `status`) và
  `GET /api/rooms/{roomId}`. Trả các trường của schema `Room`, có `id` và `version`. Grant
  `BUILDING_ROOM_DIRECTORY_READ`.
- [x] **DEP-F09-4** Thêm `x-status: AGREED` cho
  `specs/005-occupancy-read-access/contracts/occupancy-api.yaml`; chốt danh sách giá trị của
  `roomStatus`; cho biết có thêm `roomId` vào từng room của dashboard không. Đang chặn
  AC-S1-F06-004-08 (OPEN-F06-5).

## Không gấp

- [ ] Khi nào chuyển `STUDENT_PROFILE_REVIEW` từ `HOUSING_MANAGER` sang `ACCOMMODATION_STAFF`
  theo `backend/docs/ba/Business Process Specification/Sprint_2_Role_Responsibilities_Decision.md`?
  FE đang theo contract hiện tại; khi backend đổi, FE sửa `PROFILE_REVIEWER` và xin PO duyệt lại
  AC-S1-F07-005-01, AC-S1-F06-004-06 (OPEN-F07-3, OPEN-F06-7).
- [ ] Nhờ người có Docker chạy backend profile `local` (dev seed) để FE thử tích hợp thật
  (S1-F06 T032).

## Khi xong

Đã giao: PR #19, `db593ef`; contract ở `specs/004-housing/contracts/housing-api.md` mục
"Directory reads" và `occupancy-api.yaml` (`x-status: AGREED`, `roomId` nullable, luôn `null` với
`SYNTHETIC_DEV_ONLY`).


Backend ghi vào đây commit hoặc PR đã đưa từng mục lên `main`. Frontend sẽ viết US và AC cho
S1-F09, gửi PO duyệt rồi code.
