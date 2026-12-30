# Approval record: S2-F17 decisions on OPEN-11, the debt-report student labels and G-5, 2026-12-30

**Type:** decisions given by the user (A, owner of WBS 2.08) in chat on 2026-12-30, acting for B, the BA, the PO, the architect and D under the delegation in record 31. No question sheet was used.

The agent put each question to the user with a recommended option, and the user chose, verbatim:

| Question | Answer |
| --- | --- |
| OPEN-11 (AC-S2-F17-005-03, 008-04): which applications' audit and failure-queue entries may staff see? Record 22 B-2 says "by the application's building"; B's code on `main` (`ApplicationAuditScopeAdapter`) shows all of them, following F13-BA-01. | "Xem tất cả (Recommended)" |
| Architect: may the `notification` module depend on `student.contract` (`StudentLabels`) so the debt report shows the student code and name (AC-S2-F17-006-01)? | "Cho phép (Recommended)" |
| G-5 (AC-S2-F17-008-06): where does a ROOM_TRANSFERRED notice link, to match the audit record? | "Liên kết sự kiện chuyển (Recommended)" |

**Numbering:** `34-` follows `33-approval-record-s2-f14.md`, the highest number on any remote branch on 2026-12-30.

## Effect

| Item | Effect |
| --- | --- |
| OPEN-11 | Decided: staff see the audit and failure-queue entries of all applications, as B's code already does (F13-BA-01). This supersedes the building-scoped rule of record 22 B-2. No change to B's code. AC-S2-F17-005-03 and 008-04 are no longer blocked by OPEN-11. |
| Debt-report labels | The architect, through A, allows the one-way dependency `notification` → `student.contract` (`StudentLabels`). It goes through a contract package and creates no cycle. |
| G-5 | A ROOM_TRANSFERRED notice links to the transfer event, which matches the audit record D already writes. D's side does not change. |

No acceptance criterion changes status in this record. ACs move when their evidence is in place.
