# Approval record: S2-F17 round-4 questions and delegations, 2026-12-25

**Type:** a verbatim copy of `ask-s2-f17-r4.md`, A's question sheet for B, C, D, the lead and the person who may lock sources. The sheet sits at the repository root and is not committed. The user relayed the answers on 2026-12-25 with the message "đã chốt câu trả lời cho 2 file". The copy is in the section "Answered sheet".

**Reading the answers.** The answers carry no name or date. Each stands in the part of the sheet addressed to one role, and is recorded as that role's answer, relayed by the user:
- B-2 is B's;
- D-2 is D's;
- C-3 is C's and the lead's;
- X-6 is B's, C's and D's;
- K-2 is the answer for the person who may lock sources.

Three answers delegate work to A, the 2.08 owner. Nothing here is an AI agent's approval.

**Documents reviewed:** `main` at commit `c81aafdf`: `specs/017-s2-notifications-reports/`, `notification.contract`, `db.changelog-master.xml`, and PRs #160 and #162 (C).

**Numbering:** `22-` follows `21-approval-record-s2-f12.md`, recorded the same day.

## Effect

| Item | Answer | Effect |
| --- | --- | --- |
| B-2 (OPEN-11) | "A" | B accepts the proposed rule. A 2.04 audit entry or failure-queue entry is in an Accommodation Staff member's scope when the application's building is among the member's current buildings. The application's building is the building applied for, or the allocated one if any. The sheet's question on delivery dates has no answer. |
| D-2 | "D ủy quyền cho A cài đặt" | D delegates to A the implementation of `AccommodationOutcomeFeed` and of `AccommodationAuditScope` for domain `RESIDENCY`, over D's 2.05 records. |
| C-3 | "C ủy quyền cho A cài đặt dựa trên tình trạng hiện tại của code" | C delegates to A the inclusion of the `finance/` changesets in the production master changelog, based on the current code. This includes switching on `dms.notification.polling.finance-enabled`, `dms.notification.debt-report.enabled` and `dms.notification.reminders.enabled`. |
| X-6 | B: "ủy quyền cho A"; C: "ủy quyền cho A"; D: "ủy quyền cho A" | B, C and D delegate to A the list of audit event types, with each type's outcome and record type, for the gap marking of AC-S2-F17-008-06 (P-08, T043). A derives it from the code on `main`. |
| K-2 | "A review" | A reviews records 11 to 13 for the source lock. Running `trace.py lock` stays with the human who holds that authority; no agent runs it. |

## Answered sheet

# Câu hỏi vòng 4 cho S2-F17 (thông báo, báo cáo công nợ, audit, WBS 2.08)

Ngày lập: 2026-12-24. Người lập: A (phụ trách 2.08). Phiếu này thay cho `ask-s2-f17-r3.md`.

## Tình hình

**Đã xong và đã merge vào `main`** (CI xanh, Codex review sạch):

- Đợt 1 (#119, #125 đến #127, #132, #133).
- Toàn bộ đợt 2:
  - #137: mail port;
  - #149: dọn notice sau 12 tháng;
  - #150: email mặc định, có thể tắt;
  - #152: hàng đợi gửi lỗi và staff gửi lại;
  - #153: nhắc nợ;
  - #154: đóng đợt.

**Các câu của r3 đã được giải quyết, nên bỏ khỏi phiếu này:**

- AR-9: G6 N2 PASS, biên bản 19.
- L-9: các PR đã được merge lại.
- L-10: SMTP là Gmail (biên bản 19 Q-4).
- L-11: hết thời hạn, không còn cần.
- C-2: `finance.contract` đã giao, gồm (c) và (d) cho phần nhắc nợ.

**Còn chờ**, tức các câu dưới đây:

- AC 005-03 và 008-04 đang `blocked`.
- AC 008-06 (T043) chưa làm được.
- Các AC dùng feed của B và D vẫn chạy trên bản giả.

**Cách trả lời.** Ghi ngay sau `==>`, kèm **tên, vai trò và ngày**. A chép nguyên văn vào biên bản tiếp theo trong `backend/docs/reviews/sprint2/`. A không tự điền thay.

---

## Tóm tắt


| #   | Câu hỏi                                                                            | Người trả lời        | Đang chặn                                                                 | Mức    |
| --- | ------------------------------------------------------------------------------------ | ------------------------ | --------------------------------------------------------------------------- | ------- |
| B-2 | Quy tắc phạm vi của 2.04 (OPEN-11), ngày giao feed và hàm kiểm phạm vi       | B                        | AC 005-03, 008-04; thông báo đơn và phúc khảo chạy trên feed thật | **Cao** |
| D-2 | Phần cài đặt`AccommodationOutcomeFeed` và `AccommodationAuditScope` (RESIDENCY) | D                        | Thông báo xếp phòng trên feed thật; AC 008-04 với kiểm tra thật    | **Cao** |
| C-3 | Ngày đưa changeset`finance/` vào master changelog production                     | C, lead                  | Bật feed tài chính, báo cáo công nợ và nhắc nợ trên production   | Vừa    |
| X-6 | Danh sách loại sự kiện audit (hẹn từ X-5)                                      | B, C, D                  | AC 008-06 (T043)                                                            | Vừa    |
| K-2 | Khóa nguồn các biên bản 11 đến 13                                             | Người có thẩm quyền | `source_refs` của registry S2-F17                                          | Thấp   |

---

## B-2. Quy tắc phạm vi của 2.04 (OPEN-11), feed và hàm kiểm phạm vi

Biên bản 11 X-4 đã chốt dạng hàm kiểm phạm vi (`AccommodationAuditScope` cho miền `APPLICATION`), nhưng chưa chốt quy tắc. Phía 2.08 đã sẵn sàng:

- lịch sử audit lọc qua mọi bean `AccommodationAuditScope`;
- hàng đợi gửi lỗi của ACCOMMODATION gọi `recordInScope`;
- khi chưa có bean nào cho `APPLICATION`, không bản ghi nào được coi là trong phạm vi.
- **Đề xuất (A).** Một bản ghi audit, hoặc một dòng gửi lỗi, của 2.04 nằm trong phạm vi của một nhân viên Accommodation khi **tòa nhà của đơn** nằm trong các tòa nhà nhân viên đó đang phụ trách. Tòa nhà của đơn là tòa sinh viên đăng ký, hoặc tòa đã được xếp nếu có. Cách này giống phía D (P-11).
- **Câu hỏi:**

  1. B đồng ý quy tắc nào?
  2. Ngày nào B giao `ApplicationOutcomeFeed` và bean `AccommodationAuditScope` cho miền `APPLICATION`?

==>A

## D-2. Feed và hàm kiểm phạm vi của 2.05

Interface đã có trong `notification.contract` trên `main`: `AccommodationOutcomeFeed`, và `AccommodationAuditScope` với miền `RESIDENCY`. 2.08 đang test với bản giả của D.

- **Câu hỏi:** ngày nào D giao phần cài đặt thật của hai interface này? D có cần đổi gì ở interface không?

==> D ủy quyền cho A cài đặt

## C-3. Changeset `finance/` vào master changelog production

`db.changelog-master.xml` trên `main` chưa include `finance/`. Vì vậy, khi chạy trên production, 2.08 đang tắt ba phần sau bằng cờ:


| Phần               | Cờ                                        |
| ------------------- | ------------------------------------------ |
| Feed tài chính    | `dms.notification.polling.finance-enabled` |
| Báo cáo công nợ | `dms.notification.debt-report.enabled`     |
| Nhắc nợ           | `dms.notification.reminders.enabled`       |

- **Câu hỏi:** ngày nào C (cùng lead) đưa `finance/` vào master changelog? Khi đó A sẽ bật ba cờ trên trong một PR riêng.

==> C ủy quyền cho A cài đặt dựa trên tình trạng hiện tại của code

## X-6. Danh sách loại sự kiện audit

Biên bản 11 X-5 hẹn gửi danh sách này. 2.08 dùng nó để đánh dấu chỗ thiếu lịch sử (AC 008-06, đề xuất P-08, task T043).

Mỗi dòng cần ghi:

- loại sự kiện audit;
- loại kết quả mà sự kiện đó ghi lại;
- loại hồ sơ.

==> B: ủy quyền cho A

==> C:ủy quyền cho A

==> D:ủy quyền cho A

## K-2. Khóa nguồn các biên bản 11 đến 13

Registry của S2-F17 trỏ tới biên bản 12 trong `approval_ref`. Các biên bản `11-`, `12-` và `13-approval-record-s2-f17.md` chưa có trong `docs/traceability/source-lock.json`. Agent không chạy `trace.py lock`.

- **Câu hỏi:** ai sẽ review và khóa ba biên bản này, và khi nào?

==> A review

