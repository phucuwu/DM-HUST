# F15 — phương án cụ thể cho 11 mục P07 (P08)

Ngày ghi nhận: 2026-12-08, Asia/Saigon. Revision hợp đồng đề xuất: **p08-selected-1**. Baseline đã kiểm tra: `dc6d12d`, upstream pins trong [upstream-review.json](upstream-review.json). Không có fetch/review PR mới trong P08.

Ủy quyền thực tế của người dùng, giữ nguyên văn:

> Bây giờ nhé, còn tồn tại 11 vấn  đề này cần giải quyết, thì bạn cứ đề xuất luôn phương án tốt nhất cho mỗi câu hỏi luôn cho tôi, không cần chờ các thành viên kia nữa, rồi đến khi họ làm thì họ sẽ phải theo phương án của mình.
> Nhớ đề xuất phương án nào tốt nhất, khả thi nhất. Sau đó commit lên nhé, để ta hoàn thành xong mọi vấn đề trước khi vào bước implement

Đây là lựa chọn kỹ thuật của C theo ủy quyền trên, không phải chữ ký của lead/A/D hay thay đổi trách nhiệm đã duyệt. C cung cấp một đề xuất tích hợp duy nhất để triển khai và review; bên tiêu thụ nhận v1 hoặc đề nghị thay đổi phiên bản có migration rõ ràng. Không tự ghi `approval_ref`, đổi AC thành ready, sửa constitution, source-lock, permission catalog, migration master hoặc module của người khác. Các bằng chứng chưa có vẫn được ghi thiếu, không biến thành câu hỏi lựa chọn lại cho người dùng.

## Q01 — Chọn lát triển khai và cách nhận review

**Chọn:** contract PR trước, sau đó lần lượt: (S0) contract/guard/schema foundation; (S1) US001–003 meter/import/tariff; (S2) US004–005 facts/calculation; (S3) US006–008 issue/adjustment/balance; (S4) US009–010 readiness/feed/audit. Không dùng việc A/D chưa tích hợp để chặn việc soạn contract của C; không tuyên bố S1 hoàn thành toàn bộ AC001 nếu các route được bảo vệ chưa tồn tại.

Contract PR gồm tài liệu P08, OpenAPI draft, schema delta và bảng test đã có; chưa có migration áp dụng hay Java. Lead review G2/G4/G6/G9 theo từng lát, chỉ rõ AC và revision. Giữ nguyên 5 draft/45 blocked/0 ready cho đến khi có quyết định người thật xác minh được. G6 của support tables phải đi trước S0 changeset; G6 phần invoice có thể review riêng trước S3. Không lấy approval của F12/F17 thay cho F15.

**Cơ sở:** constitution Principle IX và gate G2/G4/G6/G9; tasks T001–T008/T038/T139. **Chứng minh:** review ghi rõ AC/slice/source revision; test theo từng lát và full-route checkpoint cuối. **Trạng thái:** trình tự đã chọn; approval thực chưa có.

## Q02 — Chọn baseline tích hợp và tái sử dụng platform

**Chọn:** tiếp tục làm tài liệu trên branch hiện tại; executable baseline là main đã được owner merge có các capability thực sự dùng. Không cherry-pick toàn bộ 11 PR vào F15. Trình tự tích hợp đề xuất: catalog/retry/master support (#61 hoặc commit tương đương đã review), account prerequisites theo thứ tự base của stack #50–56, scheduling #58, audit #59 đã reconcile AuditEntry với #50, consumers #60 sau dependency của nó. Đây là dependency order, không ép merge số PR theo thứ tự số học hoặc merge hai phiên bản trùng của cùng helper.

Ghi capability → actual merged SHA trong delivery ledger khi có; xác minh từng symbol/behavior, không kiểm tra chỉ bằng số PR. S1 cần catalog, identity guard Q06, retry và schema support; không cần chờ report/notification #60 hoặc Google/evidence profile chỉ để nhận meter. Integration có audit source phải dùng audit contract thật được chọn ở baseline, không mock production. Finance trước notification trong master; #61 platform003 và A audit004..009 không được C chiếm dụng. Không thêm dependency bằng cách sửa pom/shared config khi chưa được nhận.

**Cơ sở:** upstream-reconciliation UP03–05/10; manifest các PR. **Test:** compile/API compatibility, master fresh/S1 upgrade, rollback/retry, audit backward compatibility. **Trạng thái:** policy chọn xong; chưa có baseline mới hoặc merge pending PR.

## Q03 — Chọn C↔D contract v1 và thứ tự bàn giao

**Chọn:** C sở hữu namespace `finance.contract`, xuất bản guard và DTO trước; D triển khai outbound residency port của C trong module accommodation của D. Finance không import accommodation/housing. Các signature và envelope cụ thể ở [contracts/integration-v1.md](contracts/integration-v1.md).

`stayId` là UUID ổn định của residency_stay. D mutation lấy đầy đủ early locks/shared key/D rows, rồi C billing guard, mới đổi facts và giữ guard đến commit. C lấy guard rồi đọc D snapshot; không gọi D lock trong C transaction. D revision đã bảo vệ không được đổi giữa validation và issuance. Một transaction D chỉ đổi facts sau khi đã có guard, không công bố facts chưa đồng bộ với invalidation. C readiness nhận expectedStayRevision từ D để kiểm tra final-charge coverage, không callback vào D trong late-tier query. Unknown revision/port failure → incomplete, không suy nợ 0.

**Cơ sở:** pinned D record05 C-1..4/C-6; UP07–09. **Test:** checkout/transfer vs issue, late correction, same student multi-room month, rollback cả facts/invalidation, finalization vs receipt. **Trạng thái:** v1 offer chọn xong; C interfaces/guard và D adapter chưa được bàn giao.

## Q04 — Chọn scope locking và scheduler không đảo khóa

**Chọn:** D write dùng PR53 `AccommodationScope.lockedOf` tại staff_building_assignment tier, sau các account/student cần thiết và trước finance_request/building. Read-only dùng snapshot `of`. C Finance-wide operation không gọi scope lock của D.

D scheduled dispatcher không giữ job advisory lock/notification transaction trong lúc gọi D business write. Mỗi event chạy một D transaction theo global order; durable receipt UNIQUE(consumer,eventId) và checkpoint cùng transaction với kết quả D. Nhiều dispatcher có thể đọc cùng event: duplicate transaction không tạo kết quả lần hai. Trước xử lý, lấy các domain locks theo global order, sau đó dedup/checkpoint tại tier đã được D/lead review; không lấy checkpoint trước rồi đảo về D tiers. Re-read checkpoint sau lock; out-of-order event không nhảy cursor qua event chưa xử lý. Snapshot polling ở ngoài business transaction, không bọc bằng `SingleRunJobs.runOnce` đang giữ last-tier lock. Lỗi giữ cursor, lần sau retry; sau FINAL chỉ một review item do D quản lý.

**Cơ sở:** constitution V notification last; PR53 lockedOf; PR58 SingleRunJobs; UP15. **Test:** hai dispatcher, crash trước/sau commit, fail event2 không vượt cursor, finalize concurrency, scope revoke. **Trạng thái:** orchestration chọn xong; D/A vẫn sở hữu code và review thêm lock tier của checkpoint.

## Q05 — Chọn consumer mapping, feed và report của A

**Chọn:** giữ đúng event map ở external-handoff §8. A feed max200, D feed max100; hai counter transactional độc lập, cursor last-returned; INTERNAL không lọt NOTICE. A thêm Finance NoticeKind/check/wiring trong PR consumer riêng sau C producer contract; không sửa frontend của C để chứng minh tương thích.

Balance query trả UUID và số tiền BigInteger, A enrich StudentLabels theo lô tối đa1000. Unknown label giữ nguyên monetary row, label hiển thị UNKNOWN theo contract của A; không dùng null-name để loại sinh viên. HTTP Finance giữ money string hiện có; adapter server A chuyển BigInteger trực tiếp sang integer-valued JSON đúng contract A, không qua double/JS number. Test số tiền lớn hơn 2^53; nếu consumer hiện tại không biểu diễn chính xác phải ghi compatibility gap và review migration, không đổi format một phía.

Report dùng cùng immutable reference cho detail/totals/export. Fingerprint canonical gồm contract version, reference, filter/sort và các revision được chọn; cùng cut phải ổn định. A sở hữu HTTP/report fingerprint và REPORT_CHANGED/REPORT_INCOMPLETE; C cung cấp posted basis. Incomplete không xuất báo cáo được ghi hoàn chỉnh. Không producer ack hoặc identity lock khi đang giữ notification locks.

**Cơ sở:** F17 producer-contracts; PR60 deferred Finance wiring; UP06/09/14. **Test:** page limit không mất event, labels unknown/REJECTED, lớn hơn2^53, query/export reconcile, rollback/outage. **Trạng thái:** mapping chọn xong; A wiring chưa có, không tuyên bố delivered.

## Q06 — Chọn transactional actor authorization guard

**Chọn:** đề xuất A xuất bản `identity.contract.ActorAuthorizationGuard` v1, không mở quyền bằng AccountStatusQuery. Guard kiểm tra authenticated actor/session/operation ở mỗi outer retry attempt, sử dụng DB time facts/injected Clock và actual identity policy, trả receipt có scope của transaction, không tái dùng giữa attempts.

Caller cung cấp actorId/sessionId từ principal tin cậy và toàn bộ account IDs cần khóa trong transaction, không nhận actor từ request body. A lấy relevant role rows rồi toàn bộ user_account rows theo thứ tự DB tăng dần trong một early lock plan; tái đọc active/classification/roles/mustChangePassword/session validity sau chờ lock. Không khóa actor UUID trước rồi khóa target UUID nhỏ hơn. Các student/staff tiers và finance_request đến sau. Nếu tập account thay đổi khi recheck thì rollback và chuẩn bị lại, không lấy thêm early lock muộn.

Session validity có linearization point tại lần kiểm tra sau early locks của attempt; logout commit trước điểm đó bị từ chối, logout sau điểm đó không hủy hồi tố command đã được phép. Role/deactivation writer phải phối hợp bằng role/account lock tương ứng. Không thêm session lock tier tùy tiện; semantics mạnh hơn đến tận financial commit cần review global protocol riêng. Tránh hứa revoke giữa bất kỳ hai instruction đều hủy command. Failure giữ status401/403 hiện hành; exhausted contention409, zero effect. HTTP CSRF vẫn kiểm tra như hiện có.

**Cơ sở:** CurrentAccount/Permissions request-time, AccountStatusQuery không có roles; constitution early tiers; UP13. **Test:** revoke/deactivate trước guard, trong lock wait, trước retry; logout trước/sau linearization; target IDs đảo thứ tự; CSRF; rollback audit/ledger. **Trạng thái:** chọn proposed A port và semantics; A chưa nhận/triển khai. Đây vẫn là dependency bảo mật thật, không phải câu hỏi thiết kế chưa có phương án.

## Q07 — Chọn immutable logical financial reference

**Chọn:** `BalanceReference(asOf, ledgerRevision, contractVersion)` là committed logical cut, không cam kết physical commit-wall-clock reconstruction. Capture lấy committed publication snapshot, không lock/write; rows thỏa ledgerRevision<=cut và postedAt<=asOf, sort ổn định. Writer serialize fence và event allocation đến commit. Inflight writer không xuất hiện ở reference cũ kể cả postedAt bằng nhau. Ledger correction append-only; original due date và credits theo invoice giữ nguyên.

Reference có asOf UTC microsecond, contractVersion v1, ledgerRevision signed-positive long (0 hợp lệ). C HTTP persisted UUID reference riêng, scope-bound; nội bộ A/D giữ value, không chèn C reference trong consumer transaction. Caller không được tự dùng revision vượt committed current head; invalid reference là invalid input, không trả zero. Re-capture cùng bare asOf có thể có cut mới: API/CSV ghi reference cụ thể, không quảng bá bare time là khóa tái lập. Readiness finalize dùng reference mới sau guard và expectedStayRevision; historical report không quyết định live clearance. Nguồn thiếu không có authoritative total; partial known values tách biệt.

**Cơ sở:** BIL historical posted-event rule; P06 AN13/P07 UP16. **Test:** writer commit muộn, equal timestamps, future forged revision, lặp reference, late service correction, report/export/reference boundary. **Trạng thái:** semantic proposal chọn xong; consumer review còn bắt buộc. Nếu BA yêu cầu physical historical visibility thì không triển khai semantics thay thế âm thầm.

## Q08 — Chọn performance protocol có thể tái lập

**Chọn:** reference runner riêng Linux 4 dedicated vCPU/8GiB RAM/SSD, PostgreSQL17 container cùng host, không workload khác, JVM21 heap2GiB, pool10, PG shared_buffers1GiB. Ghi image digest, CPU/OS/JDK/PG/config, SHA và query plan. Đây là cấu hình test đề xuất, chưa tồn tại runner hay permission sửa CI.

Dataset synthetic:3000students×5months=15000issued invoices, mỗi invoice3lines; mỗi invoice2adjustments (một debit,một credit),2confirmed receipt events; chọn seed cố định và có settled/positive/credit cases. Final state và old-cut state có oracle tổng/detail độc lập. Không giả D/payment adapter production. Warm-up5 query;20 measured samples: nearest-rank p95 (sample19 sau sort) <=3000ms. Đo capture + C read/all15000 DTO mapping, không gồm A labels/network/CSV; bảo đảm xuất đủ hàng, totals/filter đúng. Đo riêng cold-start đầu tiên để báo cáo, không trộn warm SLA hoặc bỏ sample chậm.

T141 ghi failing correctness/budget; T142 tối ưu set-based SQL/index có measured plan, không N+1 và không authoritative cached balance. Nếu môi trường khác reference thì vẫn chạy correctness và báo timings, không coi là SLA PASS. Global CI giữ nguyên; publication evidence ghi cùng actual code SHA và runner, không tự thêm skip/exclusion. Test mới là future proof, không kết quả đã đạt.

**Cơ sở:** actual F17 record13 `### C-1. Tốc độ của PostedBalanceQuery (gap G-4)` (tên PostedBalanceQuery có inline-code trong nguồn); T141/T142. **Trạng thái:** protocol chọn xong; đo thật và consumer acceptance chưa có.

## Q09 — Chọn historical housing adapter và rent guard

**Chọn:** đề xuất D nhận adapter `finance.contract.EffectiveHousingFactsPort` v1 tại module housing do D đang nhận C-06/C-17/history; A review quyền Housing Manager, C không sửa housing internals. C sở hữu interface snapshot và `GeneratedObligationGuard` cùng finance lock implementation. No reverse finance→housing import.

Facts chứa room/type/rent effective segments [from,to), recordedAt/revision, coverage; không dùng current type/rate cho tháng cũ. Initial midmonth segments được giữ đúng source, không tự đổi sang future-month rent. Schedule command chuẩn bị đầy đủ affected-student IDs trước locks, lấy early account/student tiers nếu cần, housing building→type→room, rồi C guards và recheck toàn bộ affected set/revisions. Phát hiện student mới hoặc revision đổi thì rollback/replan, không lấy early locks bổ sung sau housing/finance. C issue chỉ đọc snapshot dưới cùng C guards.

Guard query kiểm tra mọi issued original/basis bị tác động, không chỉ max billed month; gaps và future originals vẫn được bảo vệ. Return typed conflicts (invoice/source revision tối thiểu cho Housing Manager được phép), chặn destructive schedule edit; sửa phí đã issued qua linked adjustment. Baseline lacks history → incomplete, không fake rate/copy tables. Không nhân bản room_assignment hoặc thêm room-level rent override.

**Cơ sở:** BIL effective rent/generated obligations; Room BR-RM/BR-RT links tại AC004-05/003-03; D history plan UP07. **Test:** initial midmonth, rent/type transfer, billed gap/future month, schedule-vs-issue race, changed candidate set. **Trạng thái:** owner/signature là C đề xuất; actual D assignment acceptance/history adapter chưa có.

## Q10 — Chọn receipt posting contract chung F15/F16

**Chọn:** một module finance, F15 sở hữu posted ledger/query và common locks; F16 sở hữu receipt/claim lifecycle. `ReceiptPosting` v1 chỉ gọi từ trusted server handler trong MANDATORY outer transaction. Chọn source identity UUID bất biến từ canonical receipt, không hash từ số tiền/nội dung ảnh. Unique receipt identity toàn hệ thống và unique posting action cho idempotency; same request same payload replay, changed payload409.

Confirm/reverse/move: xác định đầy đủ affected student/invoice/receipt IDs trước lock, sorted student→invoice→receipt/claim→publication; nếu cần early identity locks chuẩn bị từ đầu. Move giữ receipt identity, append reversal nguồn+positive đích+correction linkage cùng transaction, không sửa original posting. Pending/rejected/withdrawn claim không ledger credit. Invoice sai scope/status không tạo effect. Không trừ chéo credit invoice; quá trả giữ credit source invoice. Cùng transaction claim state+ledger+audit+NOTICE/READINESS, rollback hết nếu producer insert thất bại. Không HTTP loopback giữa F15/F16, không REQUIRES_NEW, không phụ thuộc notification consumption để commit.

**Cơ sở:** payment BSP/AC008-01..03, P07 external-handoff§6. **Test:** duplicate across invoices, parallel confirm, reversal retry, wrong-invoice move failure, finalization race, report asOf reconcile. **Trạng thái:** v1 offer chọn xong; real F16 lifecycle code/test chưa được giao. S1 không phụ thuộc phần này.

## Q11 — Chọn review/source evidence workflow

**Chọn:** giữ nguyên five-source lock đã merged. P08 là feature engineering proposal, dẫn đúng pinned source qua P07; không tự thêm remote records vào source-lock. Lead review một packet gồm AC diff, schema/lock/contract/security counterexamples, proposed ownership và evidence checklist; feedback khác v1 phải ghi revision/migration/affected consumer, không sửa im lặng.

Actual human review phải có người/role, ngày, exact artifact revision và affected AC/slice; chỉ sau đó cập nhật approved registry fields theo traceability contract. Nếu thêm nguồn authoritative ngoài tập lock thì authorized human quản source inventory/lock. C không tự tạo biên bản trong backend/docs hoặc mượn upstream approvals của feature khác. UI criteria tiếp tục handoff, source statuses không đổi. Chưa có acceptance hay producer thì ghi delivery ledger MISSING, không fake/default-zero, không merge incomplete behavior.

**Cơ sở:** constitution I/IX, traceability skill, AGENTS rule5. **Test/evidence:** strict validate+check_lock hiện có, diff old registry/source/frontend preserved; future actual human record and backend CI at same implementation SHA. **Trạng thái:** workflow chọn xong; human review không thể được thay bằng đề xuất AI.

## Delivery ledger và kết luận gate

| Artifact / owner | Revision selected by C | Delivery now | Before affected implementation |
| --- | --- | --- | --- |
| F15 spec/schema admission / lead | P08 packet | MISSING human decision | G2/G4/G6/G9; AC ready with actual approval |
| Shared catalog/retry/audit baseline / A+lead | pinned PR capabilities, actual merged SHA recorded later | MISSING new adopted base | no C duplicate/shared edits |
| ActorAuthorizationGuard / A | v1 offer | MISSING acceptance/code | all protected write attempts reauthorize |
| Finance guard/contracts / C | v1 offer | DOCS ONLY | admitted C contract/guard slice first |
| Residency facts / D | v1 offer | MISSING adapter/test | S2 onward, no fake facts |
| Historical housing / proposed D | v1 offer | MISSING assignment acceptance/adapter | S2 rent and schedule protection |
| D orchestration / D+A | v1 offer | MISSING delivery/extra lock-tier review | S4 automated convergence |
| Finance consumer wiring / A | v1 offer | MISSING acceptance/code | notices/report integration completion |
| Receipt lifecycle / C-F16 | v1 offer | MISSING real implementation | receipt/payment integration completion |
| Benchmark / C+A | reference protocol above | NOT RUN | measured T141/T142 before whole feature claim |

**Không còn mục nào trong 11 câu thiếu phương án đề xuất.** Tuy nhiên không thể tuyên bố mọi điều kiện triển khai đã hoàn tất: approval và producer delivery vẫn là các sự kiện thực phải xảy ra. GO cho packet/contract review; affected code remains BLOCKED. Không yêu cầu người dùng chọn lại các chính sách đã thống nhất.
