# Approval record: S2-F14 round 7, the P07 convergence questions for slice S1, 2026-12-13

**Type:** the answers to `S2-F14_P07_cau-hoi_theo-vai-tro_2026-12-13.docx`, the question sheet raised by the P07 convergence of slice S1 (`specs/014-s2-allocation-residency/tasks.md`, Phase 7). The sheet is kept outside the repository. The user returned it on 2026-12-13 with the message "t đã trả lời xong các câu hỏi của m". Each answer is copied verbatim below. D filled in nothing.

**Approver as stated:** the sheet addressed its questions by role: BA/PO, the lead, member A and the frontend lead. Every answer is "A". No answer carries a name, role or date. The answers are recorded as relayed decisions, as rounds 1 to 6 were. The relay does not show which person gave each answer.

**Scope of effect:** no AC wording changes. The six S1 ACs keep the approval of [DEC5] PO-1 (1) (`05-approval-record-s2-f14.md`). These answers settle how the S1 work that remains after PR #79 is finished.

## Facts checked when recording

Checked on 2026-12-13, after `git fetch`, with `origin/main` at `0997f03`:

- PR #67, #77 and #79 were merged on 2026-12-11. PR #59 (`AuditContext`) was closed unmerged on 2026-12-11. `main` has no `AuditContext` class, and no open PR adds one.
- `docs/traceability/registry.json` has no S2-F14 entry. It has S2-F12 and S2-F13 entries whose `approval_ref` points to records under this folder.
- `docs/traceability/source-lock.json` locks no record of this folder except `00-source-reconciliation.md`.
- Since commit `34a1c89` ("ci: stop publishing workflow artifacts"), `backend-ci.yml` checks test evidence inside the run (step "Check passing test evidence strictly") and keeps no JUnit XML.

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| Q7-BA-1 | "A" | The authorized person locks the S2-F14 decision records now. This record joins records 01, 02, 03, 05, 15 and 16 in that lock. D opens the registry PR without waiting (Q7-LD-2) | The lock itself, committed by the authorized human. An agent never runs `trace.py lock` |
| Q7-BA-2 | "A" | In AC-S2-F14-009-03, a "refused write" is a business-rule refusal (409) of a valid request on the caller's own existing record. 400, 401, 403 and 404 write no audit row. The S1 code already does this. The AC wording is not changed (option C was not chosen) | — |
| Q7-LD-1 | "A" | Merging PR #79 before its draft conditions is accepted. The remaining S1 work is done in follow-up PRs from `main` | — |
| Q7-LD-2 | "A" | D registers the S1 ACs now, as S2-F12 and S2-F13 did, with the [DEC5] PO-1 `approval_ref`. An AC becomes `implemented` only on the evidence of Q7-LD-3 | — |
| Q7-LD-3 | "A" | The evidence for `implemented` (constitution §IX) is the successful CI run of the PR that sets the status. The PR states the run id and SHA | — |
| Q7-LD-4 | "A" | The four places where the S1 code differs from the task text are accepted: T005 `JdbcOperations`, T016 `StudentSelfService` in `application.authorization`, T024 `create` instead of `insert`, and T031 operation id `readOwnRoomAssignment` | — |
| Q7-LD-5 | "A" | Wording fixes to HTTP v1 that do not change its shape are made in a follow-up PR, with one row in `contracts/http-api.md` section 6 and no version change | — |
| Q7-LD-6 | "A" | The S1 change to `modules/identity/infrastructure/web/ContractConformanceIT` and `modules/student/infrastructure/web/StudentContractConformanceIT` stays as it is | The relay does not show whether the owners of the two tests answered as well as the lead |
| Q7-A-1 | "A" | `AuditContext` returns in a new PR with the API of PR #59 (`AuditContext`, `withContext`). When that PR is on `main`, D attaches the context and enables T018 (task T043) | The PR number and its date. The sheet asked for them, and the answer does not give them |
| Q7-A-2 | "A" | A's answer to Q-A-1 of record 15. The S1 audit event types `CANCELLATION_REQUEST_SUBMITTED` and `CANCELLATION_REQUEST_WITHDRAWN` and their targets are confirmed. A success targets `CANCELLATION_REQUEST`. A refused submit targets `ROOM_ASSIGNMENT`, and a refused withdraw targets `CANCELLATION_REQUEST`. Record 15 is left unchanged as the history of the question | — |
| Q7-FE-1 | "A" | The frontend lead has reviewed the corrected HTTP v1 (`room = {roomId, buildingId, buildingCode, floor: string, roomNumber}`) and agrees with it | — |

## Answered sheet

### Q7-BA-1. Q-BA-2 đã trả lời "A" (khóa source trước khi S1 merge), nhưng S1 đã merge ngày 11/12 khi chưa khóa. Bây giờ khóa luôn không?

Options on the sheet:

- A. Khóa ngay các bản ghi [DEC2]–[DEC7]; D mở PR bổ sung registry cho 6 AC.
- B. Chưa khóa; S1 giữ "traceability NOT TESTED" cho tới khi khóa (tiền lệ S2-F12).
- C. Không cần khóa: đăng ký như A và B đã làm (xem Q7-LD-2).

> A

### Q7-BA-2. Trong AC-S2-F14-009-03, "một thao tác ghi bị từ chối" gồm những trường hợp nào?

Options on the sheet:

- A. Chỉ lỗi nghiệp vụ (409) của yêu cầu hợp lệ trên bản ghi của chính sinh viên mới ghi REJECTED (giữ code hiện tại).
- B. Mọi yêu cầu ghi bị từ chối, kể cả 400 và 404, đều ghi REJECTED.
- C. Sửa câu chữ AC cho rõ (PO duyệt câu mới, giữ ID).

> A

### Q7-LD-1. PR #79 được merge khi chưa đủ điều kiện rời draft. Lead có chấp nhận việc này và cho làm phần còn lại bằng PR bổ sung không?

Options on the sheet:

- A. Chấp nhận; phần còn lại (registry, T018, câu hỏi cho A) làm bằng PR bổ sung từ main.
- B. Revert #79 rồi merge lại khi đủ điều kiện.

> A

### Q7-LD-2. D có được đăng ký 6 AC của S1 vào registry ngay bây giờ, với approval_ref trỏ tới bản ghi chưa khóa, như S2-F12 và S2-F13 đã làm không?

Options on the sheet:

- A. Có: đăng ký ngay, AC giữ ready cho tới khi có evidence CI (xem Q7-LD-3).
- B. Không: chờ khóa (Q7-BA-1), trong lúc đó giữ NOT TESTED.

> A

### Q7-LD-3. CI không còn lưu artifact (commit 34a1c89). Bằng chứng CI cho trạng thái implemented (constitution §IX) lấy từ đâu?

Options on the sheet:

- A. Lần chạy CI thành công của PR (id run và SHA ghi trong PR) là đủ.
- B. Cần lưu JUnit XML (bật lại upload với thời hạn giữ ngắn).

> A

### Q7-LD-4. Lead có chấp nhận 4 chỗ code S1 khác chữ trong tasks.md không?

Options on the sheet:

- A. Chấp nhận cả 4; D ghi nhận trong PR P07.
- B. Không chấp nhận chỗ nào (nêu rõ), D sửa code.

> A

### Q7-LD-5. Cập nhật chữ trong contract HTTP v1 của S2-F14 (không đổi shape) có cần quy trình đổi contract không?

Options on the sheet:

- A. Sửa chữ trong PR bổ sung, ghi một dòng ở mục 6 (freeze record), không tăng version.
- B. Coi là sửa v1, cần lead frontend review.

> A

### Q7-LD-6. Lead và chủ test có đồng ý với việc #79 sửa hai test conformance của module khác không?

Options on the sheet:

- A. Đồng ý giữ như hiện tại.
- B. Chuyển danh sách prefix vào một chỗ dùng chung (ví dụ OpenApiContractSupport), do chủ test làm.

> A

### Q7-A-1. PR #59 (AuditContext) đã đóng mà không merge. AuditContext sẽ quay lại trong PR nào, và có giữ API cũ không?

Options on the sheet:

- A. Có PR mới với cùng API (AuditContext, withContext); D gắn vào và bật T018 khi PR đó merge.
- B. API thay đổi: A gửi API mới, D làm theo.
- C. Bỏ AuditContext: cần cách khác để lưu effective time (đổi spec, PO duyệt).

> A

### Q7-A-2. Xác nhận tên event type và target của audit S1 (Q-A-1 vẫn chưa có câu trả lời).

Options on the sheet:

- A. Xác nhận như trên.
- B. Đổi tên hoặc target (ghi rõ), D sửa AccommodationAudit trong PR bổ sung.

> A

### Q7-FE-1. Lead frontend đã review bản HTTP v1 đã sửa (room = {roomId, buildingId, buildingCode, floor: string, roomNumber}) chưa?

Options on the sheet:

- A. Đã xem, đồng ý.
- B. Cần đổi (ghi rõ); đổi sẽ đi theo quy trình v1.1.

> A
