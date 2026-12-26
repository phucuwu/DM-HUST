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

## Dependencies still absent

- No production implementation of Finance `ResidencyFactsPort` or
  `EffectiveHousingFactsPort` was found. `MonthlyChargeAdmission` remains an
  interface without a production implementation. D S3 residency schema is still
  under `specs/014-s2-allocation-residency/schema-draft/s3/`, not a delivered
  residency producer. Full-room contributor discovery, stable revisions and
  early locks remain required for T063–T097/T214/T216.
- D FC-5 student/stay lock and held-place mapping and FC-6 ownership of effective
  rent/room-type history remain explicit handoffs. Room labels cannot replace
  these facts. The remote S7 feed-scope branch is planning, not runtime delivery.
- No D consumer of Finance readiness query/change feed was found in
  accommodation/housing. Clearance integration T120–T128/T138 remains open.
- No real F16 payment-claim/receipt writer or posting/reversal integration was
  established by this audit. Keep receipt, claim, reversal and adjustment races
  open; reminder fixtures cannot substitute for that producer.
- Production `db.changelog-master.xml` includes notification but not Finance.
  Finance polling and reminder activation stay distinct from consumer delivery.
  T027/T140–T142 still require coordinated migration/activation and final review.

## C work newly clarified

1. Wire reviewed Finance mutation audit events to the available platform audit
   context/recorder. Main has no `AuditRecorder`/`AuditContext` use in Finance.
2. Verify retained Finance notice/report/reminder contracts against the actual A
   consumers, including publication/reference consistency; reuse PR159's real
   adapter test rather than creating a fake producer.
3. Prepare the Finance schema activation dependency order and fresh/populated
   upgrade evidence with the lead; consumer existence alone cannot activate it.
4. Record precise D/housing/F16 handoffs and add real source/clearance/receipt
   composition tests when those producers exist.
5. Deliver the retained-line decoder and rollover correction to main. PR135 and
   PR136 were merged into stacked feature bases; `c91bc514` is not an ancestor
   of audited main. Their merged PR state did not place their code on main.

No original whole task or AC status is promoted by this audit. Historical task
notes describe their pinned commits; this dated audit supersedes only blanket
claims that A's consumers or audit infrastructure are still absent.
