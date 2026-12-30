# F15 dependency audit — 2026-12-24

Update 2026-12-27 at main `3d1d109a`: PR169 completed schema activation and
enabled the three Finance notification consumers, with fresh and upgrade
coverage in `FinanceMasterActivationIT`. PR170 closed F17 reminder acceptance
criteria. PR165 raised the audit reason limit to 1000 code points. The original
baseline below records the state before these changes.

Baseline: fetched `origin/main` at `c81aafdf`. This is a source and integration
audit, not a new test run, consumer approval or production activation.

## Delivered upstream

| Owner / capability | Evidence on main | Consequence for F15 |
| --- | --- | --- |
| A / Identity authorization and account facts | `identity/contract`; Finance already consumes the real guards | Existing C endpoints need no blanket A authorization blocker. |
| A / Finance outcome notices | `notification/application/notice/ManageNoticeHandler.java`, `FinanceNoticeCreationIT`; `5d87074d` | Consumer exists; retain producer compatibility and activation checks. |
| A / posted-debt report | `notification/application/debtreport/ReadDebtReportHandler.java`, `DebtReportPostedBalanceIT`; `60474c4a` | Report consumer exists; display-label decisions remain separate. |
| A / due-date reminders | `ManageReminderHandler`, `ReminderJobs`; `4638589c` | Reminder consumer exists. |
| A / reminder with C's actual balance adapter | `notification/application/reminder/ReminderPostedBalanceIT.java`; PR159, `99c84e6f`, merged by `9fa4fdd7` | Stop listing an absent A reminder consumer as a blocker. The test exercises real Finance ledger/publication sources, positive posted balance and repeat handling. It does not prove F16 pending-claim/receipt races. |
| A / audit infrastructure | `platform/audit/AuditContext.java`, `AuditRecorder.java`, notification `AuditHistoryController`; `982505ca` fixes Unicode reason length | C can now connect its own mutation audit emission; infrastructure availability does not mean Finance emits audit events. |
| D / room labels, S1 audit context, overlap probe | `housing/contract/RoomDirectoryQuery.java`; `a8c216e0`, `13875c1f` | Labels and F13 allocation overlap checks are delivered, but supply no full-room billing facts. |

Java paths above are relative to `backend/src/main/java/vn/edu/hust/dmhust/`;
test names resolve under `backend/src/test/java`.

## Dependencies absent on 2026-12-24, state on 2026-12-31

| Dependency | State on main at `147c4e87` |
| --- | --- |
| Residency facts and full-room roster (D, FC-5) | Delivered: PRs #233, #272 and #284 |
| Effective room, room-type and rent history (housing, FC-6) | Delivered: PR #269 |
| Production `MonthlyChargeAdmission` | Delivered: PRs #279 and #284 |
| D's clearance on Finance's readiness query and feed | Delivered: PRs #260, #262 and #288 (follow-up owned by D's session) |
| Receipt posting, reversal and move | Finance side and minimal F16 tables delivered: PRs #270 and #287 |
| F16's payment claims, bank receipts and payment views | Absent: F16's own open PRs |
| Finance audit emission | Delivered: PRs #264, #270 and #286 |
| Finance schema activation | Delivered: PR #169 |
| Retained-line decoder and rollover correction | Delivered: PR #161 |

What is still missing in F15 itself: [current-delivery-gaps.md](contracts/current-delivery-gaps.md).

No original whole task or AC status is promoted by this audit. Historical task
notes describe their pinned commits; this dated audit supersedes only blanket
claims that A's consumers or audit infrastructure are still absent.
