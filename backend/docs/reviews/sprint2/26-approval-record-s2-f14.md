# Approval record: S2-F14, the open questions after S3, S4 and S6, 2026-12-28

**Type:** the answers to `S2-F14_tong-hop_cau-hoi_theo-vai-tro_2026-12-27.docx`, the consolidated sheet of every question that was still open for S2-F14. The sheet is kept outside the repository. The user, member D, returned it on 2026-12-28. Each answer is copied verbatim below.

**Approver as stated:** the sheet addresses its questions by role: the architect, the lead, the PO, the BA, the frontend lead and members A, B and C. It asks for a name and a date with each answer, and none carries either. The agent asked the user on 2026-12-28 who had answered. The user chose the option "Từng người đã trả lời" ("each person answered"): the addressees agreed themselves and the user entered their answers. The answers are therefore recorded as relayed decisions, as in [DEC9]. The relay does not show which person gave each answer.

**Not answered:** Q14-BA-1, Q13-A-1 and section 9 of the sheet (the source lock). D's defaults on Q14-BA-1 and Q13-A-1 stay pending.

**Scope of effect:** these answers replace D's defaults of [DEC10], [DEC12], [DEC13] and [DEC14] on the same questions. Every answer is option A, which is what the code on `main` does, so no code or schema changes because of them.

## PO acceptance of the S4, S6 and 2.08 acceptance criteria

The PO accepts these criteria as worded in spec revision 19:

- Q12-BA-1 "A": 002-01 to 002-08, 003-01 to 003-05, 004-04, 004-05, 005-01 to 005-03, 006-01, 006-02, 006-06, 007-03 and 009-05.
- Q15-PO-1 "A": 007-01, 007-02, 007-04 to 007-07 and 008-04.
- Q13-PO-1 "A": 009-06.
- Q13-PO-2 "A": 009-04.

Acceptance is not the same as delivery. Four criteria cannot be closed on it alone:

- **003-02** relies on BR-RM-56, which is `draft` in `docs/traceability/registry.json`. The checker refuses a `ready` criterion on a draft rule.
- **006-02** needs the finance result of C-10, which does not exist yet (OPEN-03).
- **007-03** names "transferring the later student" as one way out. The BA keeps 003-03, which forbids that, and will reword 007-03 (Q14-BA-3).
- **009-04** has no reader yet. A implements the feed ([DEC11] D-2).

## Effect

| Items | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| Q10-AR-1 to Q10-AR-7, Q14-AR-1, Q14-AR-2, Q15-AR-1 | "A" | **G6 GO** for `accommodation-004` to `017`, as applied, including DM-12 to DM-17 | — |
| Q12-LD-1, Q14-LD-2, Q13-LD-2 | "A" | **G5 passed** for S3 (Phase 8), S4 and S6 (Phases 10 and 11) and the 2.08 handoffs (Phase 9) | — |
| Q12-LD-2, Q14-LD-1, Q16-LD-1 | "A" | The lead accepts `RoomCapacityLock` (C-06), `BuildingRoomsQuery`, and the two contracts of C-18 (PR #191) | — |
| Q11-LD-1 | "A" | S5 and the rest of S7 move to Sprint 3 if C and A do not deliver in time | The lead's call at the end of the sprint |
| Q12-LD-3 | "A" | OPEN-24: a new operation `CLEARANCE_REVIEW_RESOLVE` for Accommodation Staff | Its catalog change, with S5 |
| Q9-LD-2, Q9-C-1 | "A" | FC-2: every command of D locks `student` through `StudentEligibility.readLocked` before C's guard, as the code does | — |
| Q9-LD-3 | "A" | FC-6: the lead names who implements `EffectiveHousingFactsPort` | The name. The answer does not give it |
| Q12-BA-1, Q15-PO-1, Q13-PO-1, Q13-PO-2 | "A" | **PO acceptance (G4)**, see above | — |
| Q9-BA-1 | "A" | The BA's confirmation of BR-RM-05, BR-RM-53 and BR-RM-56 stands | The owner of housing and room sets their status in the registry. Option A also asks for a name and a date |
| Q14-BA-2 to Q14-BA-5, Q15-BA-1 to Q15-BA-5 | "A" | The rules of S4 and S6 are as implemented | The BA's new wording of 007-03 (Q14-BA-3) |
| Q11-FE-0 to 3, Q14-FE-1 to 3, Q15-FE-1 to 3 | "A" | T-1 to T-16 are **frozen** as in `accommodation-api.yaml`; HTTP v1.1 (`REVERSED`) is agreed | The frontend shows `REVERSED` |
| Q16-FE-1 | "A" | `source=LIVE` is agreed | `'LIVE'` in `frontend/src/api/types.ts`, by the frontend |
| Q13-A-2, Q13-A-3 | "A" | OPEN-23: ALLOCATED, TRANSFERRED, CANCELLED and CANCELLATION_DECIDED map to 2.08's four kinds, the others are not sent; references are `ROOM_ASSIGNMENT`, or `CANCELLATION_REQUEST` for a decision | A's feed (T085 to T088) |
| Q11-A-1, Q12-A-1, Q14-A-1, Q15-A-1 | "A" | A confirms the audit events, targets and `AuditContext` values of S1, S3, S4 and S6 | — |
| Q11-A-2 | "A" | A accepts the S1 change to A's two conformance tests | — |
| Q12-A-3 | "A" | OPEN-11: A changes `StudentHome` | The PR number and date. The answer does not give them |
| Q12-B-1, Q12-B-2 | "A" | B's queue and claim are on `main` (PRs #194 and #195). B updates the agreement row of `allocation-queue.md` | That row |
| Q9-C-2 | "A" | C delivers `FinancialReadinessQuery` (C-10) | The PR number and date. The answer does not give them |
| Q9-C-3 | "A" | FC-5: C-09 keys revisions by `stayId` and coverage by `studentId`, sends no REVERSED segment, and `heldPlace` is never billed | D's implementation. C's `ReadMonthlyRentHandler` still expects revisions keyed by student |
| Q12-C-1, Q15-C-1 | "A" | OPEN-15: `FinanceBillingGuard` v1 is the agreed version; C reads one `CORRECTED` or `REVERSED` outcome with the stay's new revision | C's reader |

## Answered sheet

### Kiến trúc sư (G6)

#### Q10-AR-1. Kết luận G6 cho schema S3 (accommodation-004 đến 014)

- Bối cảnh. Chi tiết ở specs/014-s2-allocation-residency/schema-draft/README.md, mục "Points for the architect".
- A (khuyến nghị). GO, giữ nguyên các changeset đã chạy.
- B. Cần sửa (ghi rõ).

> A

#### Q10-AR-2. DM-12: mỗi cột trạng thái một CHECK riêng

- Bối cảnh. Cùng tài liệu trên.
- A (khuyến nghị). Mỗi cột một CHECK, như đã làm.
- B. Viết gộp, phần còn lại do handler kiểm.

> A

#### Q10-AR-3. DM-13: FK linked_event_id kiểm tra lúc commit

- Bối cảnh. Hai sự kiện của một lần chuyển phòng trỏ vào nhau.
- A (khuyến nghị). DEFERRABLE INITIALLY DEFERRED, như đã làm.
- B. Chỉ sự kiện thứ hai trỏ về sự kiện thứ nhất.

> A

#### Q10-AR-4. DM-14: bảng chỉ ghi thêm không có cột created_*

- Bối cảnh. recorded_at và actor_account_id đóng vai trò này.
- A (khuyến nghị). Không thêm cột.
- B. Thêm created_at và created_by.

> A

#### Q10-AR-5. DM-15: cột corrects_event_id trong assignment_outcome

- Bối cảnh. OutcomeEvent trên main vẫn có correctsEventId; S6 đang dùng cột này.
- A (khuyến nghị). Giữ cột.
- B. Bỏ cột (phải sửa S6).

> A

#### Q10-AR-6. DM-16: không chèn sẵn dòng cho assignment_outcome_sequence

- Bối cảnh. Chèn sẵn dòng sẽ làm đỏ kiểm tra "không có dữ liệu mẫu" trong migration.
- A (khuyến nghị). Không chèn sẵn; dùng upsert.
- B. Chèn sẵn dòng và nới kiểm tra.

> A

#### Q10-AR-7. DM-17: không tạo bù residency_event cho các dòng cũ

- Bối cảnh. Tạo bù cần một tài khoản hệ thống đứng tên.
- A (khuyến nghị). Không tạo bù.
- B. Tạo bù.

> A

#### Q14-AR-1. accommodation-015: nới điều kiện nguồn gốc của room_assignment

- Bối cảnh. Một lượt ở tiếp vừa đến từ đơn, vừa có phân phòng trước đó (002-07); ràng buộc cũ cấm điều này.
- A (khuyến nghị). Cho phép có cả hai cột khi dòng là CHECKED_IN hoặc CHECKED_OUT.
- B. Cần sửa (ghi rõ).

> A

#### Q14-AR-2. accommodation-016: tạo bảng clearance từ S4

- Bối cảnh. Bảng này dự kiến ở S5, nhưng trả phòng phải mở clearance ngay (006-02).
- A (khuyến nghị). Tạo ở S4, kèm các cột tài chính mà S5 sẽ điền.
- B. Cần sửa (ghi rõ).

> A

#### Q15-AR-1. accommodation-017: trạng thái REVERSED và unique index một phần

- Bối cảnh. Lượt chuyển phòng bị đảo ngược vẫn giữ liên kết với phân phòng trước, nên ràng buộc unique cũ cấm chuyển sinh viên đó lần nữa.
- A (khuyến nghị). Dùng unique index chỉ tính các dòng không phải REVERSED.
- B. Cần sửa (ghi rõ).

> A

### Lead

#### Q12-LD-1. G5 của S3

- Bối cảnh. tasks.md Phase 8 và analysis-report.md mục 6. Code đã trên main qua PR #172.
- A (khuyến nghị). G5 đạt.
- B. Cần sửa (ghi rõ task).

> A

#### Q14-LD-2. G5 của S4 và S6

- Bối cảnh. tasks.md Phase 10 và Phase 11. Code đã trên main qua PR #173 và #174.
- A (khuyến nghị). G5 đạt cho cả hai.
- B. Cần sửa (ghi rõ task).

> A

#### Q13-LD-2. G5 của Phase 9 (009-06 và 009-04)

- Bối cảnh. Test của 009-06 ở PR #175. 009-04 do A làm.
- A (khuyến nghị). G5 đạt.
- B. Cần sửa (ghi rõ).

> A

#### Q12-LD-2. Review code housing RoomCapacityLock (C-06)

- Bối cảnh. Commit dd80c684, đã trên main.
- A (khuyến nghị). Đồng ý giữ nguyên.
- B. Cần sửa (ghi rõ).

> A

#### Q14-LD-1. Review contract housing mới BuildingRoomsQuery

- Bối cảnh. Commit 2cd2cc01, đã trên main. Danh sách phân phòng theo tòa cần biết các phòng của tòa đó.
- A (khuyến nghị). Đồng ý giữ nguyên.
- B. Cần sửa (ghi rõ).

> A

#### Q16-LD-1. Review hai contract mới của PR #191 (C-18)

- Bối cảnh. Dashboard occupancy đọc dữ liệu thật qua RoomInventoryQuery (housing) và ResidencyOccupancyQuery (accommodation). Contract thứ hai trả các lượt ở kèm thời gian theo từng phòng, thay vì hai con số đếm như bản phác thảo, để quy tắc đếm của S1-F05 chỉ nằm một chỗ; không trả thông tin sinh viên. Merge xong thì dashboard trên Heroku hiện số liệu thật.
- A (khuyến nghị). Đồng ý hai contract và merge #191.
- B. Cần sửa (ghi rõ).

> A

#### Q11-LD-1. Phạm vi Sprint 2 của D

- Bối cảnh. D đã làm S1, S3, S4, S6. S5 chờ C; phần còn lại của S7 chờ A và C.
- A (khuyến nghị). S5 và phần còn lại của S7 sang Sprint 3 nếu C và A chưa giao kịp.
- B. Phải xong trong Sprint 2; lead đôn đốc A và C.

> A

#### Q12-LD-3. OPEN-24: quyền xử lý mục cần xem lại của clearance (006-08, S5)

- Bối cảnh. Catalog có CLEARANCE_READ và CHECK_OUT_RECORD, chưa có quyền ghi riêng.
- A (khuyến nghị). Thêm operation CLEARANCE_REVIEW_RESOLVE cho Accommodation Staff.
- B. Dùng lại CHECK_OUT_RECORD.

> A

#### Q9-LD-2. FC-2: khóa student trước khi gọi billing guard

- Bối cảnh. Lần đầu ghi guard, PostgreSQL khóa dòng student vì có FK.
- A (khuyến nghị). Mọi lệnh của D khóa student trước qua StudentEligibility.readLocked.
- B. Cách khác (ghi rõ).

> A

#### Q9-LD-3. FC-6: ai làm EffectiveHousingFactsPort (lịch sử giá thuê theo phòng)?

- Bối cảnh. C đề xuất D làm, nhưng dữ liệu thuộc housing và plan của D không có việc này.
- A (khuyến nghị). Lead chỉ định người làm; nếu là D thì có task riêng.
- B. Hoãn sang sau Sprint 2.

> A

### PO

#### Q12-BA-1. Chấp nhận các AC của S4

- Bối cảnh. 002-01 đến 002-08, 003-01 đến 003-05, 004-04, 004-05, 005-01 đến 005-03, 006-01, 006-02, 006-06, 007-03, 009-05. Câu 003-04 đã được trả lời "A" ở file trước, với điều kiện các AC khác của S4 cũng được chấp nhận.
- A (khuyến nghị). Chấp nhận nguyên văn.
- B. Chấp nhận một phần (ghi rõ AC cần sửa).

> A

#### Q15-PO-1. Chấp nhận các AC của S6

- Bối cảnh. 007-01, 007-02, 007-04 đến 007-07, 008-04: sửa và đảo ngược sự kiện cư trú.
- A (khuyến nghị). Chấp nhận nguyên văn.
- B. Chấp nhận một phần (ghi rõ AC cần sửa).

> A

#### Q13-PO-1. Chấp nhận 009-06: phạm vi xem lịch sử audit

- Bối cảnh. Nhân viên xem được một bản ghi audit khi ít nhất một phòng liên quan thuộc tòa mình phụ trách. Bản ghi ngoài phạm vi được trả lời như không tồn tại. Đã có test (PR #175).
- A (khuyến nghị). Chấp nhận nguyên văn.
- B. Sửa quy tắc, ví dụ mọi phòng phải trong phạm vi.

> A

#### Q13-PO-2. Chấp nhận 009-04: công bố mỗi kết quả đúng một lần

- Bối cảnh. Mỗi lệnh thành công lưu đúng một kết quả để 2.06, 2.08 và occupancy đọc. Phần ghi đã có; phần đọc cho 2.08 do A làm.
- A (khuyến nghị). Chấp nhận nguyên văn.
- B. Cần sửa (ghi rõ).

> A

### BA

#### Q9-BA-1. Người xác nhận BR-RM-05, BR-RM-53, BR-RM-56

- Bối cảnh. File trước đã trả lời "A" nhưng không có tên và ngày. Ba BR vẫn là draft trong registry, nên 001-06 và 001-07 vẫn blocked.
- A (khuyến nghị). Ghi tên và ngày cho câu trả lời đó; người phụ trách housing/room cập nhật trạng thái BR trong registry.
- B. Đổi câu trả lời (ghi rõ).

> A

#### Q14-BA-1. Nhận phòng lần hai mà không ghi giờ

- Bối cảnh. 002-02.
- A (khuyến nghị). Coi là cùng một lần nhận phòng, không ghi gì thêm. Lần hai ghi giờ khác thì từ chối.
- B. Cần sửa (ghi rõ).

> (không trả lời)

#### Q14-BA-2. Sinh viên ở quá ngày kết thúc có chuyển phòng được không?

- Bối cảnh. 003-01 chỉ cho rút ngắn ngày kết thúc.
- A (khuyến nghị). Không; nhân viên làm thủ tục trả phòng.
- B. Có (ghi điều kiện).

> A

#### Q14-BA-3. 007-03: "chuyển sinh viên đến sau"

- Bối cảnh. AC nêu cách này, nhưng 003-03 chỉ cho chuyển người đã nhận phòng, còn sinh viên đến sau mới được phân phòng.
- A (khuyến nghị). Giữ 003-03; xử lý bằng cách cho người ở quá hạn trả phòng hoặc hủy lượt đến sau. BA sửa lại câu chữ của 007-03.
- B. Cho phép chuyển cả sinh viên chưa nhận phòng.

> A

#### Q14-BA-4. Nhân viên hủy phân phòng có hiệu lực từ lúc nào?

- Bối cảnh. 005-02.
- A (khuyến nghị). Không sớm hơn lúc phân phòng được ghi, và không ở tương lai.
- B. Cần sửa (ghi rõ).

> A

#### Q14-BA-5. Ghi chuyển phòng với giờ trong quá khứ

- Bối cảnh. Tính sức chứa phòng tại thời điểm đó.
- A (khuyến nghị). Tính cả người đã ở lúc đó, kể cả nay đã rời đi.
- B. Cần sửa (ghi rõ).

> A

#### Q15-BA-1. Sự kiện nào sửa được giờ?

- Bối cảnh. 007-01.
- A (khuyến nghị). Nhận phòng, chuyển phòng, ở tiếp và trả phòng. Phân phòng thì không; hủy thì chỉ đảo ngược.
- B. Cần sửa (ghi rõ).

> A

#### Q15-BA-2. Sửa giờ khi đã có sự kiện sau đó

- Bối cảnh. 007-01.
- A (khuyến nghị). Được, miễn là giờ mới nằm giữa sự kiện trước và sau.
- B. Không được.

> A

#### Q15-BA-3. Hoàn tác một lần sửa hoặc đảo ngược

- Bối cảnh. 007-04.
- A (khuyến nghị). Không đảo ngược được; sửa lại lần nữa hoặc ghi lại sự kiện.
- B. Cần sửa (ghi rõ).

> A

#### Q15-BA-4. Đảo ngược trả phòng khi giường đã giữ cho người khác

- Bối cảnh. Sinh viên đã quá ngày kết thúc dự kiến (007-04).
- A (khuyến nghị). Từ chối với ROOM_CAPACITY_EXCEEDED.
- B. Cần sửa (ghi rõ).

> A

#### Q15-BA-5. Đảo ngược trả phòng khi clearance đã FINAL

- Bối cảnh. Chỉ xảy ra từ S5 trở đi.
- A (khuyến nghị). Clearance thành VOID.
- B. Cần sửa (ghi rõ).

> A

### Frontend lead

#### Q11-FE-0. API T-1 và T-2 (danh sách ứng viên, phân phòng)

- Bối cảnh. http-api.md mục 4 và accommodation-api.yaml. Đã chạy trên main.
- A (khuyến nghị). Đóng băng như hiện tại.
- B. Cần sửa (ghi rõ).

> A

#### Q11-FE-1. T-1 hiện mã sinh viên và họ tên

- Bối cảnh. Hàng đợi dùng chung cho mọi tòa.
- A (khuyến nghị). Có, chỉ để hiển thị.
- B. Chỉ hiện mã hồ sơ và điểm.

> A

#### Q11-FE-2. T-1 với phòng không xếp được

- Bối cảnh. Phòng không Available hoặc loại phòng không Active.
- A (khuyến nghị). 409 ROOM_NOT_ALLOCATABLE.
- B. 200 kèm allocatable=false.

> A

#### Q11-FE-3. T-1 phân trang

- Bối cảnh. Ứng viên đủ điều kiện đầu tiên có thể ở trang sau.
- A (khuyến nghị). Có phân trang, kèm firstQualifyingApplicationId.
- B. Trả toàn bộ hàng đợi.

> A

#### Q14-FE-1. API T-3 đến T-14

- Bối cảnh. Nhận phòng, chuyển, trả, hủy và duyệt yêu cầu.
- A (khuyến nghị). Đóng băng như accommodation-api.yaml.
- B. Cần sửa (ghi rõ).

> A

#### Q14-FE-2. Hai mã lỗi mới của S4

- Bối cảnh. CHECKOUT_REASON_REQUIRED và EFFECTIVE_TIME_OUT_OF_ORDER, đều 409.
- A (khuyến nghị). Đồng ý.
- B. Cần sửa (ghi rõ).

> A

#### Q14-FE-3. Chuyển tới phòng ngoài phạm vi nhân viên

- Bối cảnh. 003-04.
- A (khuyến nghị). 404 NOT_FOUND, giống phòng không tồn tại.
- B. Cần sửa (ghi rõ).

> A

#### Q15-FE-1. API T-15 và T-16 (sửa, đảo ngược)

- Bối cảnh. Trả 201 kèm sự kiện mới, có giá trị trước và sau.
- A (khuyến nghị). Đóng băng như accommodation-api.yaml.
- B. Cần sửa (ghi rõ).

> A

#### Q15-FE-2. Hai mã lỗi mới của S6

- Bối cảnh. RESIDENCY_EVENT_NOT_CORRECTABLE và CORRECTION_UNCHANGED, đều 409.
- A (khuyến nghị). Đồng ý.
- B. Cần sửa (ghi rõ).

> A

#### Q15-FE-3. HTTP v1.1: trạng thái REVERSED cho sinh viên

- Bối cảnh. OwnRoomAssignment.status có thêm giá trị REVERSED và đã chạy trên main, nên frontend cần xử lý giá trị này.
- A (khuyến nghị). Đồng ý; frontend bổ sung hiển thị.
- B. Cần sửa (ghi rõ).

> A

#### Q16-FE-1. API occupancy có thêm giá trị source = LIVE (PR #191)

- Bối cảnh. Trường source trước đây chỉ có SYNTHETIC_DEV_ONLY và UNAVAILABLE. roomId giờ có giá trị nên link tới phòng sẽ bấm được. Các trang hiện tại không lỗi.
- A (khuyến nghị). Đồng ý; frontend thêm 'LIVE' vào hai chỗ khai báo source trong frontend/src/api/types.ts.
- B. Cần sửa (ghi rõ).

> A

### Thành viên A (identity, student, 2.08)

#### Q13-A-2. Ánh xạ kết quả của D sang thông báo của 2.08

- Bối cảnh. D có 9 loại kết quả, 2.08 có 4 loại thông báo RESIDENCY. Schema assignment_outcome đã trên main nên A bắt đầu viết feed (T085 đến T088) được rồi.
- A (khuyến nghị). ALLOCATED, TRANSFERRED, CANCELLED, CANCELLATION_DECIDED ứng với 4 loại; các loại khác không gửi. Sửa javadoc "gapless" thành "ascending in commit order".
- B. Gửi cả 9 loại, 2.08 tự bỏ qua.

> A

#### Q13-A-3. recordType và recordRef của các event RESIDENCY

- Bối cảnh. Dùng để mở bản ghi từ thông báo.
- A (khuyến nghị). ROOM_ASSIGNMENT với id phân phòng; CANCELLATION_REQUEST với id yêu cầu cho loại quyết định hủy.
- B. Cần sửa (ghi rõ).

> A

#### Q13-A-1. Ai giữ test gọi API lịch sử audit (T080)?

- Bối cảnh. D đã viết ResidencyAuditHistoryIT (PR #175), không sửa file của A.
- A (khuyến nghị). D giữ trong module accommodation.
- B. A giữ trong module notification.

> (không trả lời)

#### Q11-A-1. AuditContext của S1

- Bối cảnh. Domain RESIDENCY; vai trò STUDENT; effective_at là lúc ghi nhận; corrects_event_id null.
- A (khuyến nghị). Đồng ý.
- B. Cần sửa (ghi rõ).

> A

#### Q11-A-2. Hai test của A đã được S1 sửa

- Bối cảnh. ContractConformanceIT và StudentContractConformanceIT bỏ qua các đường dẫn của D.
- A (khuyến nghị). Đồng ý giữ.
- B. Không đồng ý (ghi lý do).

> A

#### Q12-A-1. AuditContext và sự kiện ROOM_ALLOCATED của S3

- Bối cảnh. Vai trò ACCOMMODATION_STAFF. Phân phòng thành công có target ROOM_ASSIGNMENT; lần bị từ chối có target ROOM vì chưa có phân phòng. Lịch sử audit của 2.08 chỉ đọc các dòng SUCCESS (audit-event-catalog.md của S2-F17), nên các lần bị từ chối được lưu nhưng không hiển thị.
- A (khuyến nghị). Đồng ý, giữ nguyên như hiện tại.
- B. Cần sửa (ghi rõ).

> A

#### Q14-A-1. Target audit của một lần chuyển phòng

- Bối cảnh. Một lần chuyển liên quan hai phòng. D đã mở rộng ReadAuditScopeHandler của A.
- A (khuyến nghị). RESIDENCY_EVENT; nhân viên của tòa nào cũng thấy.
- B. Cần sửa (ghi rõ).

> A

#### Q15-A-1. Audit của sửa và đảo ngược

- Bối cảnh. RESIDENCY_EVENT_CORRECTED và RESIDENCY_EVENT_REVERSED; corrects_event_id để null, thay bằng targetEventId trong dữ liệu.
- A (khuyến nghị). Đồng ý.
- B. Cần sửa (ghi rõ).

> A

#### Q12-A-3. OPEN-11: thay đổi StudentHome cho /api/me/home

- Bối cảnh. D cần nó để làm 008-03.
- A (khuyến nghị). A ghi số PR và ngày dự kiến.
- B. Hoãn sang Sprint 3.

> A

### Thành viên B (2.04)

#### Q12-B-1. Merge code thật của AllocationQueue và AllocationClaim

- Bối cảnh. AllocationQueue ở PR #194, AllocationClaim ở PR #195 (nằm trên #194). Cả hai chưa merge, CI đã xanh; D đã đọc và thấy khớp hợp đồng r2. D đã viết xong test T065 và T100 trên code của hai PR này và các test đều qua. Khi hai PR chưa lên main thì xếp phòng trên main vẫn trả 409 ALLOCATION_HELD.
- A (khuyến nghị). B nhờ lead merge #194 trước rồi #195, và ghi ngày merge ở đây. Sau đó D mở PR cho T065 và T100.
- B. Cách khác (ghi rõ).

> A

#### Q12-B-2. Dòng "r2 text | D + lead" trong allocation-queue.md

- Bối cảnh. Dòng này còn ghi "Awaiting review" dù lead và D đã đồng ý (record 18).
- A (khuyến nghị). B cập nhật, dẫn record 18.
- B. Khác.

> A

### Thành viên C (2.06, 2.07)

#### Q9-C-2. FC-3: ngày có FinancialReadinessQuery (C-10)

- Bối cảnh. Chưa có trên main. S5 không bắt đầu được nếu thiếu.
- A (khuyến nghị). C ghi số PR và ngày.
- B. Cách khác (ghi rõ).

> A

#### Q9-C-3. FC-5: key và giá trị của ResidencyFactsPort (C-09)

- Bối cảnh. D sẽ implement port này.
- A (khuyến nghị). Revision theo stayId, coverage theo studentId; không gửi đoạn REVERSED; heldPlace không tính tiền.
- B. Giữ key theo studentId (ghi cách gộp).

> A

#### Q12-C-1. OPEN-15: chốt FinanceBillingGuard v1

- Bối cảnh. S4 và S6 đang gọi guard này trên main.
- A (khuyến nghị). v1 là bản thống nhất.
- B. Sẽ còn đổi (ghi rõ).

> A

#### Q9-C-1. FC-2: khóa student trước khi gọi guard

- Bối cảnh. D khóa student FOR SHARE trước.
- A (khuyến nghị). Đáp ứng yêu cầu của guard.
- B. C đổi guard.

> A

#### Q15-C-1. Tính tiền biết về sửa và đảo ngược bằng cách nào? (007-02)

- Bối cảnh. D ghi một kết quả CORRECTED hoặc REVERSED, kèm revision mới của lượt ở và sự kiện liên quan.
- A (khuyến nghị). Đồng ý; C đọc theo cách này.
- B. Cách khác (ghi rõ).

> A

[DEC9]: 18-approval-record-s2-f14.md
[DEC10]: 20-approval-record-s2-f14.md
[DEC11]: 22-approval-record-s2-f17.md
[DEC12]: 23-approval-record-s2-f14.md
[DEC13]: 24-approval-record-s2-f14.md
[DEC14]: 25-approval-record-s2-f14.md
