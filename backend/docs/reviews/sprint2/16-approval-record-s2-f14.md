# Approval record: S2-F14 round 6, the room label of HTTP v1, 2026-12-10

**Type:** the answer to `S2-F14_cau-hoi_vong-6_2026-12-09.docx`, the question sheet raised by finding H1 of [analysis-report.md](../../../../specs/014-s2-allocation-residency/analysis-report.md). The sheet is kept outside the repository. The user returned it on 2026-12-10 with the message "t cũng trả lời câu hỏi của m luôn r đó". The answer is copied verbatim below. D filled in nothing.

**Approver as stated:** the sheet addressed Q-R6-1 to the lead and the frontend lead together. The answer carries no name, role or date. It is recorded as a relayed decision, as rounds 1 to 5 were.

**Scope of effect:** no AC changes status. HTTP v1 of S-1 and S-2 is corrected before anything has shipped.

## Facts checked when recording

Checked on 2026-12-10, after `git fetch`, with `origin/main` at `9e68fde`:

- `building` has `code` and no name (`backend/src/main/resources/db/changelog/housing/001-building.xml`);
- `room.floor` is `varchar(20)`;
- `housing/api/response/RoomResponse` exposes `buildingCode` and a string `floor`;
- no S2-F14 endpoint is implemented on any branch.

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| Q-R6-1 | "A" | `OwnRoomAssignment.room` becomes `{roomId, buildingId, buildingCode, floor: string, roomNumber}` in `contracts/accommodation-api.yaml` and `contracts/http-api.md`. C-17 says "building code". v1 keeps its number: no client has used it, and the correction is recorded in http-api.md section 6. Tasks T030 to T032 are no longer gated | The relay does not show whether the lead, the frontend lead or both gave the answer. The S1 PR names the frontend lead as reviewer of the corrected v1 |

## Answered sheet

### Q-R6-1. Sửa trường RoomLabel trong contract đã FROZEN: buildingName và floor

Options on the sheet:

- A. Sửa v1 trước khi phát hành: room = {roomId, buildingId, buildingCode, floor: string, roomNumber}, khớp với API housing hiện có.
- B. Giữ tên buildingName nhưng trả giá trị building.code; floor vẫn đổi sang string.
- C. Giữ nguyên contract.

> A
