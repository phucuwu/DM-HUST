# 11 mục P07 — đã có phương án C đề xuất ở P08

## Disposition P08

Đây là phương án được C chọn theo yêu cầu người dùng; không phải biên bản lead/A/D đã ký. Chi tiết lý do, input/output, test và delivery ledger: [implementation-resolutions.md](implementation-resolutions.md).

| Mục | Phương án đã chọn |
| --- | --- |
| Q01 | Contract → S0 foundation → S1 US001–003 → S2 facts/calculation → S3 issue/balance → S4 clearance/consumers; review theo slice, không tự promote AC. |
| Q02 | Capability-based merged baseline; reuse shared code, không merge/cherry-pick mọi PR hoặc tạo helper trùng; audit stack phải reconcile. |
| Q03 | C xuất bản finance.contract v1 và guard trước; D làm snapshot adapter, stable stay và expected revision; không callback/lock D từ C. |
| Q04 | D lockedOf ở early staff tier; dispatcher không giữ last-tier job tx khi write; per-event transaction+durable dedup/checkpoint, không nhảy cursor. |
| Q05 | A nhận typed event map và same-cut report query; giữ debt row khi thiếu label, exact BigInteger, no producer ack; consumer wiring PR riêng. |
| Q06 | A ActorAuthorizationGuard v1 mỗi attempt; sorted early role/account lock plan, fresh DB permission/session check, explicit authorization linearization point. |
| Q07 | Immutable committed logical cut (asOf,ledgerRevision,v1), pure capture; không hứa physical commit history; fresh guard/reference cho finalize. |
| Q08 | Dedicated4vCPU/8GiB/PG17 reference runner;5warmups+20samples, nearest-rank p95<=3s cho15k C DTO rows; cold riêng, no CI bypass. |
| Q09 | Đề xuất D historical housing adapter, C interface+obligation guard; check mọi protected basis/gap/future original, replan changed affected set. |
| Q10 | Một finance module; MANDATORY ReceiptPosting v1, immutable receipt/action identity; reversal/move atomic append-only với ledger/audit/outcomes. |
| Q11 | Một review packet theo revision/slice; real human acceptance và source inventory nếu cần, không tự viết source-lock/approval_ref. |

**Thiếu thực tế:** actual admission G2/G4/G6/G9, merged shared capabilities, identity guard, D/housing adapters, A wiring, F16 lifecycle và measured benchmark. Các phần này không thể được thay bằng tài liệu đề xuất; không cần hỏi lại người dùng để chọn phương án.

## Câu hỏi gốc P07 — lịch sử, không phải danh sách chưa có lời giải

Đã giải quyết,không hỏi lại: ID S2/checker và năm nguồn BSP đã có trên main; F15 được đăng ký draft;5 lựa chọn P02 và các bounds đã chọn; stayId là residency_stay; sau FINAL chỉ1 review item,không auto reopen; không cần cấp S3 cho thiết kế BYTEA hiện tại. Phải phân biệt thiết kế đã chốt với code/handoff chưa bàn giao. Snapshot/nguồn cụ thể: upstream-reconciliation.md và upstream-review.json.

## Q01 — Lead/PO/architect: F15 được nhận slice và AC nào, G2/G6 nào đã duyệt?

Xin review bản p07-upstream-1 và ghi đúng AC được ready/approval_ref thực (đề xuất US001–003 trước). Schema Finance BYTEA/guards/history/ledger/feed cần G6 trước migration; gate của F12/F14/F17 không thay gate F15. Cần kết luận cho từng area,không chữ approve chung hoặc suy từ baseline strict PASS. Hiện5draft/45blocked/0ready.

## Q02 — Lead/A: PR61 và các PR platform/notification sẽ vào baseline nào trước khi F15 dùng?

PR61 có Operation FINANCE_CHARGE_ADJUST,ContentionRetry,DB default5000/30000,master order; PR58/59/60 có scheduling/audit/notification. Xin actual merged SHA/merge order hoặc reviewed integration baseline. F15 chỉ merge main065527c,không tự merge PR mở; AuditEntry trong #50/#59 cần owner xử lý khi tích hợp. C không viết bản sao helper hay thay shared catalog/CI.

## Q03 — C+D: D nhận revision nào của FinanceBillingGuard/ResidencyFactsPort/FinancialReadinessQuery và readiness feed để triển khai adapter/test thật?

Thiết kế D C-1/C-2/C-3/C-4/C-6 đã trả lời trong record05; không hỏi lại stayId/reopen. Xin xác nhận signature v1 được giao,actual adapter revision và cross-owner test owner/time. C có thể xuất bản contract/guard slice đã được nhận trước để D làm,không chờ vòng lặp. Cụ thể D lấy C guard sau D rows; C đọc D snapshot không khóa; projection không tiền,3 BA-9 categories; feed có post-FINAL và cursor retention/expired semantics.

## Q04 — D+A/lead: Chốt integration C-04 và C-16 theo code scope/scheduler mới thế nào?

D C-04 cũ nói snapshot trước lock nhưng PR53 có AccommodationScope.lockedOf ở staff scope tier; D write cần dùng gì và ở đâu trước finance_request/building? PR58 SingleRunJobs giữ job lock+transaction; D không thể bọc per-event writes lấy earlier D/student tiers bên trong last-tier job transaction. Xin D/A thống nhất package/config/orchestration không đảo khóa và cung cấp test thật; C không sửa workflow/scheduler của D.

## Q05 — A+C: A nhận FinancialOutcomeFeed/PostedBalanceQuery v1 và bổ sung Finance NoticeKind/report wiring ở PR nào?

PR60 hiện chỉ B/D notices/audit,Finance source/report/CSV còn deferred. Xin review exact event-kind/record-target map,limit200/last-returned cursor,lock-free source reads,no C ack; report/reminder query/fingerprint cùng cut. StudentLabels chỉ có trên stack chưa ở main,Unknown label xử lý sao mà không bỏ dòng nợ; ai enrich labels<=1000/lần? A integer-valued JSON report và C money-string HTTP phải map BigInteger chính xác,không frontend edit bởi C.

## Q06 — A/lead: Capability nào revalidate roles/session của actor sau chờ khóa hoặc retry?

AccountStatusQuery chỉ trả classification/active và lock account,không fresh roles/session; Permissions/CurrentAccount nói roles read on request. Với shared ContentionRetry yêu cầu reauthorize mỗi attempt,port hiện có nào đủ để không dùng principal cũ sau revoke/deactivate? Nếu cần mở published guard,đề nghị A nhận interface và race test; C không query identity tables hoặc coi accountActive=true là đủ Finance permission.

## Q07 — A+D+C/lead: Nhận exact reference semantics/API v1 nào cho report/export/clearance?

P07 chọn snapshot committed cut/asOf,internal capture không lock/write; HTTP persistent reference riêng trong C command. Cần chốt Java records/signatures,nullable incompleteness/boolean D projection và việc lặp reference cũ; bare wall-clock một mình không được quảng bá là physical commit timestamp. Nếu bắt buộc physical commit-time reconstruction,xin quyết định infrastructure/contract đúng trước code,không dùng timestamp trước commit rồi tuyên bố tương đương.

## Q08 — A+C/lead: Môi trường và cách đo cam kết3s/15000 invoices là gì?

Record13 F17 C-1 đã ghi “Có, đáp ứng được”,nên không hỏi lại có nhận target không. Xin thống nhất máy/PostgreSQL17,dữ liệu adjustments/receipts/credit,cold/warm,số lần đo,p95 hay từng run,phạm vi query/mapping và nơi lưu same-SHA evidence. T141/T142 có proof task,hiện chưa đo; không tự giảm target,skip test hoặc đổi global CI để xanh.

## Q09 — Lead+D/housing owner: Ai bàn giao historical rent/type adapter và generated-obligation guard theo revision/ngày nào?

D đã được giao housing C-06 RoomCapacityLock/C-17 RoomDirectoryQuery và có G5 history query trong plan; hai contract đó chưa trả billed-period rent. Xin nhận cụ thể EffectiveHousingFactsPort lịch sử,initial-midmonth/rate/type segments,latest protected billed month có gaps/future originals và schedule-vs-issue tests. Không hỏi lại owner của C-06/C-17 đã chốt; cần owner/actual delivery cho phần lịch sử bổ sung.

## Q10 — C-F15/C-F16+lead: Freeze invoice/receipt posting contract nào trước tích hợp payment thật?

Chốt actual revision/owner/SHA cho trusted receipt identity,confirmed post/reversal/move,claim+ledger+outcome một transaction và guards shared. Domain/posted-ledger query có thể được kiểm tra bằng synthetic finance fixtures; không coi đó là F16 delivery,không đặt default receipt producer. Phần này không chặn independent meter/import/tariff slice nếu gate riêng đã đạt.

## Q11 — Lead/source reviewer: Review nào còn phải bổ sung cho các record/contract chưa merge và F15 canonical gate?

Base BIL/RES/PAY/NOT/ROLE source-lock và checker đã có,không yêu cầu khóa lại những thứ đó vô cớ. Nhưng D records01/02/03/05 đang ở branch riêng và ký nhận C/A/D v1 còn thiếu; khi đưa chúng thành approved implementation source cần actual reviewed revision/source inventory/gate record. Agent không tạo approval_ref hay chạy trace.py lock. Xin chỉ rõ review còn thiếu cho slice sắp làm và người thực hiện.

Đây là danh sách việc cần review/bàn giao thực tế; không có yêu cầu chọn lại làm tròn,mốc chốt,cardinality hay atomic issuance đã được người dùng chốt. Không có frontend implementation/test là deliverable của C.
