# Approval record: S2-F14 round 8, the P00 continuation questions for slices S2 and S3, 2026-12-16

**Type:** the answers to `S2-F14_P00_S2-S3_cau-hoi_theo-vai-tro_2026-12-14.docx`, the question sheet raised by the read-only P00 continuation review of slices S2 and S3 (PR #112). The sheet is kept outside the repository. The user returned it on 2026-12-16 with the message "câu hỏi vòng 8 đã được trả lời hết rồi đó". Each answer is copied verbatim below. D filled in nothing except Q8-D-1, which the sheet addressed to D.

**Approver as stated:** the sheet addressed its questions by role: BA/PO, the lead, member A, member B, the frontend lead and D. Every answer is "A" or "a". Q8-A-3 adds "2 ngày nữa". No answer carries a name, role or date. The answers are recorded as relayed decisions, as rounds 1 to 7 were. The relay does not show which person gave each answer.

**Scope of effect:** no AC wording changes. Q8-BA-1 accepts the fourteen ACs of S2 and S3 as worded in spec revision 10. Code for S3 still waits for B's interfaces (Q8-B-1), the G6 review of the S3 schema (Q8-LD-2) and the DTO freeze (Q8-FE-1).

## Facts checked when recording

Checked on 2026-12-16 with `origin/main` at `bbd8141`:

- `vn.edu.hust.dmhust.modules.application.contract` holds only `package-info.java`. B's `AllocationQueue`, `AllocationClaim` and `AssignmentOverlapProbe` are not on `main`.
- `specs/013-s2-applications/contracts/allocation-queue.md` r2 is on `main` (PR #63). Its agreement row "r2 text | D + lead" still reads "Awaiting review of this revision". That file belongs to B, so D does not edit it. B fills the row from this record.
- Q8-B-2 "a" (option A) asks for a source. The answer gives none. D checked B's code: `Intake.edit` (`modules/application/domain/Intake.java`) calls `requireDraft()`, so a published intake cannot change `allocationClosesAt` (`// TRACE: US-S2-F13-001 AC-S2-F13-001-02 AC-S2-F13-001-03`). The answer matches the code. The source of the rule itself is B's to cite.
- `main` has no `AuditContext` class, and no open PR adds one.
- `docs/traceability/source-lock.json` locks no record of this folder except `00-source-reconciliation.md`. [DEC8] Q7-BA-1 asked for that lock, and it has not been done.

## Effect

| Item | Answer | Effect | Still needed |
| --- | --- | --- | --- |
| Q8-BA-1 | "A" | **PO acceptance (G4)** of 001-01 to 001-12, 009-01 and 009-02 as worded in spec revision 10. 001-08 to 001-11, 009-01 and 009-02 become `ready`. 001-01 to 001-05 and 001-12 are accepted but stay `blocked`. Option A says they "vẫn chờ hợp đồng của B trước khi code", and the interfaces of B's contract are not on `main` (Q8-B-1). They become `ready` with this record as their `approval_ref` once B's interface PR is merged, without another acceptance round. 001-06 and 001-07 are accepted but stay `blocked` as well: they rely on BR-RM-05, BR-RM-53 and BR-RM-56, which are `draft` in `docs/traceability/registry.json`, and `trace.py validate --strict` refuses a `ready` AC on a draft BR. They become `ready` once the BA confirms those rules | B's interface PR; the BA's confirmation of BR-RM-05, BR-RM-53 and BR-RM-56 |
| Q8-LD-1 | "A" | The lead approves the text of B's contract r2 (`allocation-queue.md`) as it stands, with the answer to Q8-B-2 | B records the agreement in its own file |
| Q8-LD-2 | "A" | G6 for the S3 schema is reviewed **before** any S3 code, in a PR that holds only the S3 data model and draft changesets, as S1 did | That PR, from D |
| Q8-LD-3 | "A" | The lead confirms that G5 of S1 (`tasks.md` and `analysis-report.md`) passed. S3 gets its G5 through its own tasks and analysis PR, as S1 did. T001 is complete | — |
| Q8-A-1 | "A" | `StudentEligibility` (A's C-01 r1.1) on `main` is final. A registers AC-S2-F12-009-02 and 009-03 in its next PR | A's registry PR |
| Q8-A-2 | "A" | A confirms how D uses `AccommodationScope`. A staff write calls `lockedOf(actor)` right after `StudentEligibility.readLocked` and before B's claim. A read calls `of(actor)` | — |
| Q8-A-3 | "A - 2 ngày nữa" | The new `AuditContext` PR (replacing closed PR #59) is expected in about two days, around 2026-12-18. T018 and T043 stay blocked until it is on `main` | The PR number. The answer does not give it |
| Q8-B-1 | "a" | B opens a PR with only the `application.contract` interfaces (`AllocationQueue`, `AllocationClaim`, `AssignmentOverlapProbe`), with no production fake, and it merges first. D then implements the probe (C-13), and B its implementation | B's interface PR |
| Q8-B-2 | "a" | `allocationClosesAt` cannot change once the intake is published. r2 stays as it is: the claim does not lock `intake`. D checked the code (facts above) | The source citation, from B |
| Q8-FE-1 | "a" | D sends the S3 version of `contracts/http-api.md` to the frontend lead for review now that r2 is approved (Q8-LD-1). The DTOs are frozen at that review | That review |
| Q8-D-1 | "A" | D agrees to the text of r2, on the condition that Q8-B-2 is answered. Q8-B-2 is answered, so D's agreement is unconditional | — |

## Answered sheet

### Q8-BA-1. PO có chấp nhận (G4) các AC của S2 và S3 để chuyển sang ready không: 009-01, 009-02 và 001-01 đến 001-12?

Options on the sheet:

- A. Chấp nhận cả 14 AC như câu chữ hiện tại. 001-01..05 và 001-12 vẫn chờ hợp đồng của B trước khi code.
- B. Chấp nhận 009-01, 009-02 và 001-06..11 ngay; 001-01..05 và 001-12 chấp nhận sau khi hợp đồng r2 của B được ký.
- C. Cần sửa câu chữ (ghi rõ AC nào).

> A

### Q8-LD-1. Lead có phê duyệt văn bản r2 của hợp đồng B ↔ D (allocation-queue.md) không?

Options on the sheet:

- A. Duyệt r2 như hiện tại, kèm câu trả lời Q8-B-2.
- B. Duyệt sau khi B sửa theo Q8-B-2.
- C. Cần sửa thêm (ghi rõ).

> A

### Q8-LD-2. G6 cho schema S3 (mở rộng room_assignment, residency_event, allocation_skip, bảng outcome) làm theo cách nào?

Options on the sheet:

- A. D gửi PR chỉ có data-model/changeset nháp của S3 (không code) để kiến trúc sư duyệt G6 trước.
- B. Duyệt G6 ngay trong PR code của S3.

> A

### Q8-LD-3. Lead ghi lại việc review G5 của S1 (tasks.md và analysis-report.md) và cho biết G5 của S3 sẽ làm thế nào?

Options on the sheet:

- A. Lead xác nhận G5 của S1 đã đạt (D ghi vào biên bản); S3 làm G5 qua PR tasks + analysis riêng như S1.
- B. Lead review lại G5 của S1 trước.

> A

### Q8-A-1. StudentEligibility (C-01) trên main đã là bản cuối chưa, và khi nào A đăng ký AC-S2-F12-009-02 và 009-03 vào registry?

Options on the sheet:

- A. Đã là bản cuối; A đăng ký 009-02/009-03 trong PR kế tiếp.
- B. Còn thay đổi (ghi rõ).

> A

### Q8-A-2. Xác nhận cách D dùng AccommodationScope: lệnh ghi gọi lockedOf(actor) ngay sau StudentEligibility.readLocked và trước claim của B; lệnh đọc gọi of(actor).

Options on the sheet:

- A. Đúng như trên.
- B. Khác (ghi rõ).

> A

### Q8-A-3. Số PR và ngày dự kiến của PR AuditContext mới (thay PR #59 đã đóng)?

Options on the sheet:

- A. Ghi số PR / ngày dự kiến.
- B. Chưa có kế hoạch; D báo lead.

> A - 2 ngày nữa

### Q8-B-1. B có tách một PR chỉ chứa các interface của application.contract (AllocationQueue, AllocationClaim, AssignmentOverlapProbe) để merge trước không?

Options on the sheet:

- A. Có: PR interface trước (chỉ khai báo, không có bản giả production); D cài probe; sau đó B làm phần cài đặt.
- B. Không: interface đi cùng phần cài đặt của B (ghi ngày dự kiến).

> a

### Q8-B-2. allocationClosesAt của intake có thể thay đổi sau khi đã công bố không? Nếu có, claim có khóa intake không?

Options on the sheet:

- A. Không đổi được sau khi công bố (ghi nguồn); r2 giữ nguyên.
- B. Đổi được; claim khóa intake FOR SHARE trước application (sửa r2).
- C. Đổi được nhưng chỉ bằng version intake mới; ghi rõ claim đọc version nào.

> a

### Q8-FE-1. Đóng băng (freeze) DTO cho các endpoint nhân viên của S3 (danh sách ứng viên, xếp phòng, lý do bỏ qua) khi nào?

Options on the sheet:

- A. D gửi bản S3 của http-api.md để review sau khi r2 được duyệt (Q8-LD-1).
- B. Review ngay bản BLOCKED hiện tại.

> a

### Q8-D-1. Với tư cách D, bạn có đồng ý văn bản r2 của hợp đồng B ↔ D không?

Options on the sheet:

- A. Đồng ý r2, với điều kiện Q8-B-2 được trả lời.
- B. Yêu cầu sửa (ghi rõ).

> A

## PO acceptance of the S2 and S3 acceptance criteria

By Q8-BA-1 "A", relayed 2026-12-16 with no name, the PO accepts these ACs as worded in `specs/014-s2-allocation-residency/spec.md` revision 10:

- `ready` now: AC-S2-F14-001-08, 001-09, 001-10, 001-11, AC-S2-F14-009-01 and 009-02.
- Accepted, still `blocked` until B's `application.contract` interfaces are on `main` (Q8-B-1): AC-S2-F14-001-01, 001-02, 001-03, 001-04, 001-05 and 001-12.
- Accepted, still `blocked` until the BA confirms BR-RM-05 and BR-RM-53 (001-06) and BR-RM-56 (001-07), which are `draft` in the registry: AC-S2-F14-001-06 and 001-07.

This section is the `approval_ref` of those ACs in `docs/traceability/registry.json`.
