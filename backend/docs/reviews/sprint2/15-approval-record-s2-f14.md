# Approval record: S2-F14 round 5, questions by role before slice S1, 2026-12-09

**Type:** the answers to `S2-F14_S1_cau-hoi_theo-vai-tro_2026-12-09.docx`, the role-sorted question sheet that the P00 continuation review of 2026-12-09 produced. The sheet is kept outside the repository. The user returned it on 2026-12-09 with the message "T đã trả lời hết câu hỏi quan trọng của m trong file docx đó. Câu nào không có câu trả lời thì làm theo suggest của m." The answers are copied verbatim under [Answered sheet](#answered-sheet). D filled in none of them.

**Approver as stated:**

- Q-B-1 is signed "B (2.04) / 09/12/2026". Q-FE-1 and Q-FE-2 are signed "Frontend lead / 09/12/2026". No personal name is given.
- Q-BA-1 to Q-BA-3, Q-LD-1 to Q-LD-3 carry an answer but no name, role or date. The sheet addressed Q-BA-* to the BA/PO and Q-LD-* to the lead. The relay does not show who wrote them. They are recorded as relayed decisions, as rounds 1 to 4 were.
- Q-LD-4 to Q-LD-8, Q-A-1 and Q-A-2 have **no answer**. The user told D to follow the agent's recommendation for them. That is D's working choice, **not** a decision of the person the question was addressed to. Each one is marked "D's default, pending" below, and its addressee may still overturn it.

**Scope of effect:** no AC changes status. No approval of a new AC is recorded. The six `ready` ACs of slice S1 keep [05](05-approval-record-s2-f14.md) PO-1 (1) as their `approval_ref`.

## Facts checked when recording

Checked on 2026-12-09 after `git fetch`. `origin/main` was at `9e68fde`.

- `docs/traceability/source-lock.json` on `origin/main` still has no entry for records 01, 02, 03, 05 or this one (Q-BA-2).
- PR #59 (`feat/platform-audit-search`, `AuditContext`) and PR #61 (`chore/s2-lead-deliveries`, `ContentionRetry`, operation catalog, master changelog order, `btree_gist`) are open, not merged (Q-LD-4, Q-FE-2).
- No branch holds `TransactionKeyLock` (Q-LD-3, Q-B-1).

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| Q-BA-1 | "A" | Students whose profile is not APPROVED keep being refused by the existing allowlist (`PreApprovalAllowlistFilter`) on S-1 to S-4 with `403 PROFILE_NOT_APPROVED`. The paths are not added to the allowlist | — |
| Q-BA-2 | "A" | The authorized person locks records 01, 02, 03, 05 and this record before S1 merges, so that the S1 PR applies the registry delta for its six ACs | The lock itself, committed by the authorized human. An agent never runs `trace.py lock` |
| Q-BA-3 | "A" | AC-S2-F14-009-03 stays `in_progress` after S1, until the last slice proves the remaining writes | — |
| Q-LD-1 | Option A, written out | The 38 Spec Kit scaffold files leave the branch (commit `42d2a83`). Each machine keeps them through `.git/info/exclude` | — |
| Q-LD-2 | "A" | `origin/main` is merged into the branch (`6207cce`). Stale text is fixed. `tasks.md` and the analysis report for S1 are added. One PR goes to `main` | The person who opens the PR: the sheet's recommendation was Thanh, or D with the lead's agreement. The answer does not name one |
| Q-LD-3 | Option A, written out | `TransactionKeyLock` (C-14) ships in its own small platform PR with its tests: two transactions on one key serialize, different keys do not, the lock is released at commit and at rollback. It merges first, so that B can use it. S1 builds on it | The lead's code review of that PR |
| Q-B-1 | Confirmed, written out | B writes no helper of its own and calls `TransactionKeyLock.lock("student-residency", studentAccountId)` inside B's transaction. Submit: C-01 `readLocked` (`user_account`, `student`) → key. Edit: `readLocked` → `intake FOR SHARE` → `application FOR UPDATE` → key. B takes no further lock after the key. D's `AssignmentOverlapProbe` runs while B holds the key | — |
| Q-FE-1 | "A", written out | `upcoming` is defined as `status = ALLOCATED` and `now` before 00:00 business time of the day after `expectedEndDate`; always true without `expectedEndDate`. This equals the former `reserved_until` wording for ALLOCATED rows. Type and JSON unchanged. The frontend does not use the field yet | — |
| Q-FE-2 | "A", written out | `403 PROFILE_NOT_APPROVED` (S-1 to S-4) and `409 CONCURRENT_RETRY` (S-3, S-4) are listed in the error table. The frontend lead states that adding an error code to an existing endpoint is a backward-compatible change under the contract's version section | — |
| Q-LD-4 | none: D's default, pending | S1 is written in parallel and rebased on PR #59 before it merges. Its audit entries carry `AuditContext` | The lead's confirmation; PR #59 merged |
| Q-LD-5 | none: D's default, pending | The two Q-FE changes are treated as clarifications, not a contract change: HTTP v1 keeps its number; the change log of `contracts/http-api.md` records them | The lead's confirmation |
| Q-LD-6 | none: D's default, pending | If the lock of Q-BA-2 is not in place when S1 is otherwise ready, S1 follows the S2-F12 precedent: registry unchanged, traceability NOT TESTED in the PR | The lead's confirmation |
| Q-LD-7 | none: D's default, pending | D copies the S2-F14 row into `04-design-gate.md`, citing [05](05-approval-record-s2-f14.md) AR-1 | The lead's confirmation |
| Q-LD-8 | none: D's default, pending | Making `RoomAssignmentEntity` writable moves from S1 to S3, where the first command writes `room_assignment` | The lead's confirmation |
| Q-A-1 | none: D's proposal, pending | S1 audit entries use `domain = RESIDENCY`, `actorRole = STUDENT`, `effectiveAt` = the recording instant, event types `CANCELLATION_REQUEST_SUBMITTED` and `CANCELLATION_REQUEST_WITHDRAWN`, and a REJECTED entry on refusal | **A's confirmation before S1 merges** |
| Q-A-2 | none: D's default, pending (S7) | D keeps its internal `outcome_type` names and maps them to A's kinds in an adapter. A's draft is the base for OPEN-23 | A's confirmation at the S7 contract review |

## Answered sheet

Questions and answers copied verbatim from the returned file. Context paragraphs and options are in the file and are not repeated here.

### Q-BA-1. Sinh viên chưa được duyệt hồ sơ có được xem phòng của mình và gửi đơn hủy không?

> A

### Q-BA-2. Người được ủy quyền có khóa source các bản ghi quyết định [DEC2]–[DEC5] trước khi S1 merge không?

> A

### Q-BA-3. AC-S2-F14-009-03 (audit mọi thao tác ghi) có giữ in_progress sau khi S1 xong không?

> A

### Q-LD-1. Bỏ 38 file khung Spec Kit đã commit ra khỏi PR spec?

> Bỏ 38 file khỏi PR spec (revert trên nhánh, hoặc rebase bỏ commit 8566cbb). Mỗi máy giữ bản Spec Kit cục bộ qua .git/info/exclude, như máy của bạn hiện nay.

### Q-LD-2. Ai mở PR spec 014, và có merge main vào nhánh spec trước không?

> A

### Q-LD-3. TransactionKeyLock (C-14) đi thành PR platform riêng hay nằm trong PR S1?

> Tách PR platform nhỏ, chỉ gồm TransactionKeyLock và test: hai transaction cùng khóa thì tuần tự, khác khóa thì không, nhả khóa khi commit hoặc rollback. Merge trước để B dùng ngay; S1 dựa lên PR này

### Q-LD-4. S1 có phải chờ PR #59 (AuditContext) merge trước không?

> (không có câu trả lời)

### Q-LD-5. Hai chỉnh sửa câu chữ trong contract S-1..S-4 có cần quy trình contract change theo constitution không?

> (không có câu trả lời)

### Q-LD-6. Nếu source chưa được khóa, S1 có merge theo tiền lệ F12 (registry nguyên trạng, NOT TESTED) không?

> (không có câu trả lời)

### Q-LD-7. Ai chép dòng S2-F14 vào sổ gate chung trên main (04-design-gate.md)?

> (không có câu trả lời)

### Q-LD-8. D hoãn việc làm RoomAssignmentEntity ghi được sang S3; lead có phản đối không?

> (không có câu trả lời)

### Q-A-1. Xác nhận giá trị AuditContext và tên event type cho audit của S1

> (không có câu trả lời)

### Q-A-2. Ánh xạ tên outcome của D sang kind trong AccommodationOutcomeFeed

> (không có câu trả lời)

### Q-B-1. Xác nhận dùng chung TransactionKeyLock do D viết

> Xác nhận. B không viết helper riêng; B chỉ gọi TransactionKeyLock.lock("student-residency", studentAccountId) của D, bên trong transaction của B. Chữ ký này đủ cho submit và edit của B (allocation-queue.md r2 §5, PR #63): submit = readLocked của C-01 (user_account, student) → key; edit = readLocked → intake FOR SHARE → application FOR UPDATE → key. Sau khi lấy key, B không khóa thêm bảng nào; AssignmentOverlapProbe của D chạy trong lúc B đang giữ key. Phần nộp và sửa đơn của B (S3) chờ helper này lên main, nên B đề nghị chọn A ở Q-LD-3 (PR platform riêng, merge sớm). / B (2.04) / 09/12/2026

### Q-FE-1. Đồng ý sửa câu chữ định nghĩa trường `upcoming`?

> A. Frontend chưa dùng trường upcoming của S-1/S-2 (chữ "upcoming" hiện có ở RoomHistoryPage là của lịch sử giá thuê, không liên quan), nên chỉ cần cập nhật câu chữ trong contract; kiểu boolean và JSON giữ nguyên. Khi làm màn hình phòng của sinh viên, frontend hiển thị theo giá trị server trả về, không tự tính lại. / Frontend lead / 09/12/2026

### Q-FE-2. Đồng ý bổ sung hai mã lỗi vào bảng lỗi của S-1..S-4?

> A. Frontend đã xử lý chung 403 PROFILE_NOT_APPROVED (api/client.ts phát sự kiện gate, tải lại Me và chuyển hướng), nên không phải sửa gì. 409 CONCURRENT_RETRY thì frontend chưa có; khi làm S-3, S-4, frontend thêm câu thông báo "vui lòng thử lại" cho mã này vào messages.vi/en. Thêm mã lỗi mới vào endpoint đã có là thay đổi tương thích ngược theo mục version của contract. / Frontend lead / 09/12/2026
