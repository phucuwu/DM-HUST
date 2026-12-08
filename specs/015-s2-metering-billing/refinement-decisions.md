# S2-F15 refinement decision record — 2026-12-02

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 current upstream reconciliation (2026-12-08)

Main at `065527cdd6cd53da16859b4d9567711ccc41b619` is now merged into F15 by `b5e1bcb6add551385821a44856497f6a36f64842`. Current design is **p07-upstream-1**; [upstream-reconciliation.md](upstream-reconciliation.md) and [upstream-review.json](upstream-review.json) distinguish merged source, pending PR code and remote D/B design. P06/P05 directions below are history where superseded. Original money/import policies stay selected. Current contracts remove obsolete format/source-lock blockers, use the merged global lock order, snapshot-only consumer reads, D stable stay/field policy and PostgreSQL finance-owned bounded evidence. Actual F15 review/G6 and missing producer/consumer delivery remain blocked; no pending PR is silently merged or accepted for another owner.


## P06 current concrete resolution baseline

The user explicitly delegates choosing/applying engineering solutions; [engineering-resolutions.md](engineering-resolutions.md) answers all63 remaining questions with concrete limits and protocols. Current contract revision **p06-concrete-1** supersedes P03/P05 draft details. Earlier R01–R10 issue tables and unresolved-value prose are historical input, not the current C-owned choices. Four real external actions E01–E04 remain: authorized source/checker/gate work, actual producers/global adoption, actual consumer/shared review, real storage provisioning. No fake approvals, owner delivery, ready status or implementation is inferred; existing AC IDs/statuses/GWT/source/BR links stay intact.


## Actual user instruction (verbatim)

> à thế thì như này nhé, bây giờ tất cả các vấn đề và câu hỏi đều đã có phương án đề xuất rồi (như trong file docx đó)
> hãy chốt phương án làm theo cái đề xuất đó nhé
> Còn về 5 câu hỏi tôi đã xác nhận thì cũng chốt làm theo các lựa chọn đó.
> Bây giờ bạn hãy refine lại 1 lần trước khi đến bước implement

Recorded date: 2026-12-02, Asia/Saigon, from the client session date; no invented hour, personal name or lead/BA role. This is an actual human user confirmation of the proposed directions and all five P02 choices, and authorization to refine feature-owned documentation before implementation. It is not an AI approval. No A/D/lead/consumer signature, delivered producer version, source review or source-lock authority is inferred.

## Evidence and meaning

Input: the locally delivered 32-question DOCX, SHA-256 `839ba50a6235eab2f635d55cf02e9ad7068a3b52c03c1b61cb54fb10a385072a`, and the five original verbatim answers in `spec.md` → `Clarifications` → `Session 2026-12-02`. The DOCX is deliberately NOT staged/committed, per the user's instruction. Its proposed directions are transcribed below so the tracked decision record remains self-contained without a broken DOCX link.

“Selected/confirmed” below is no longer just a suggestion to ask the same user again. It means use that direction in the C-owned design baseline. If a proposal explicitly says to obtain another owner's version, fill a numeric bound, choose between alternatives, or obtain globally coordinated locks/review, agreeing with that proposal does not supply the missing value or another person's acceptance. Such work remains a named residual dependency. No AC is promoted to ready while its material blockers/canonical admission remain; source-lock and shared tools/catalog/master are unchanged.

## Confirmed P02 choices

1. Q1 money: summed rent half-up to integer VND; floor segments then largest fractional remainder, earlier segment on ties. Round room utility total half-up, share by billable nights, floor then largest remainder; stable account UUID ascending on ties. DOCX Q09's unsigned canonical byte comparator is the selected comparator (RFC-style 16-byte lexicographic unsigned order; equivalently fixed lowercase canonical UUID text order). Do not use Java's signed UUID.compareTo implicitly. Exact rational intermediates; no float. Numeric storage bounds and a same-start segment fallback still need definition; identical/overlapping source segments must not be silently invented.
2. Q2 issuance: newly created invoice/no-charge/originating outcome records all commit or all roll back. Preserve previously committed outputs; safe rerun and duplicate prevention. Notification delivery is post-commit and retriable.
3. Q3 coverage: opening 00:00 first Vietnam date of month; closing 00:00 first date of next month. Evidence covers boundaries and replacement/rollover segments; late recording keeps real observedAt; gaps hold readiness, never interpolation or zero.
4. Q4 cardinality: no simultaneous same-room/same-utility assignments; at most one electricity and one water meter active per room; each meter serves one room at a reference. Sequential supported replacements retain consumption history.
5. Q5 clearance: only authorized student/stay, positive posted debt aggregate, source/final-charge completeness, blocking reasons, reference/revision; no invoice list, bank details or raw receipt/evidence. Unknown is incomplete, not zero; D owns transitions and re-evaluation.

## All 32 DOCX directions and residuals

### Q01 — Chấp nhận spec và chọn slice được triển khai

Original proposed direction (verbatim):

> Đề xuất US001–003 là slice đầu tiên sau khi chính các gate của slice này đạt; US004–010 chờ producer và hợp đồng liên quan. Không coi việc tạo plan/tasks là chấp nhận triển khai. Đây là đề xuất, chưa có sự đồng ý của lead.

Disposition: **Design direction selected**. US001–003 first is the selected delivery direction; exact ready ACs/canonical admission and authorized reviewer scope still need actual records.

### Q02 — Ai xử lý checker S2 và đăng ký registry?

Original proposed direction (verbatim):

> Giữ nguyên toàn bộ ID S1 và ID S2 được giao; mở rộng có kiểm soát, bổ sung self-tests, không tắt gate. Canonical registry chỉ nhận phần đã review; link implementation phải trỏ file/method có thật.

Disposition: **External dependency**. Keep assigned S2 IDs, reviewed checker/self-tests and gradual real registry links. Lead-coordinated tool change has not been performed.

### Q03 — Human source review, canonical gate và bằng chứng analyze

Original proposed direction (verbatim):

> Giữ nguyên nguồn BA, lock và lịch sử; source-lock chỉ do người được phép cập nhật. Ghi report analyze và disposition có người review vào vị trí được lead thống nhất. Không tạo approval_ref hoặc đánh dấu nguồn được duyệt bằng AI.

Disposition: **External dependency**. Human source review/lock and canonical gate remain external. This refinement adds a saved analysis report; no source-lock write or invented reviewer identity.

### Q04 — Module finance, người sở hữu adapter và DAG

Original proposed direction (verbatim):

> Phương án P03: finance không import housing/accommodation; consumer-owned ResidencyFactsPort/EffectiveHousingFactsPort do producer adapter thực thi. D/housing/A chỉ gọi finance.contract. Có thể chọn thiết kế khác nhưng phải chứng minh không cycle và không query repository/table ngoại module.

Disposition: **Design direction selected; owner handoff pending**. One finance module for F15/F16 and finance-owned input ports selected. Real D/housing/A adapter owners and accepted versions not supplied.

### Q05 — Danh mục quyền và scope thực thi

Original proposed direction (verbatim):

> Giữ Finance-wide và một Finance thực hiện trực tiếp theo BA; không hỏi lại quyền đã chốt. Admin/role khác không kế thừa; giữ session/forced-password/profile gates. Scope D theo stay/building chỉ kiểm soát quyền yêu cầu, không cắt aggregate debt toàn KTX.

Disposition: **Policy selected; shared catalog pending**. Finance-wide/direct-one-actor/least-privilege selected. A-owned exact Operation grants require coordination and real code later.

### Q06 — Freeze API đầy đủ và quy trình tương thích

Original proposed direction (verbatim):

> Dùng /api không version prefix, envelope/pagination và cookie JWT/refresh + CSRF/CORS/session hiện hữu; additive khi có thể. Không tạo FinanceAccessController/endpoint chỉ để chứng minh quyền. Chốt mapping SOURCE_UNAVAILABLE (503 đang đề xuất), concurrency/idempotency errors và boundary validation.

Disposition: **Compatibility policy selected; wire freeze pending**. Preserve current HTTP/security, no FinanceAccess endpoint. Missing history/upload/action DTOs and consumer acceptance still require freeze.

### Q07 — Preview phải giải thích phép tính bằng những field nào?

Original proposed direction (verbatim):

> Sửa Line/Batch proposal để Finance kiểm tra được phép tính, không chỉ nhận sourceRevision và amountVnd. Dùng stable IDs và minimum source facts; không đưa raw private evidence vào preview.

Disposition: **Addressed in refined candidate contract**. Add Line.calculation and sourceReferences for periods, units/rates/nights/exact rational basis/rounding; not shipped OpenAPI.

### Q08 — Encoding incomplete/unknown và partial known amounts

Original proposed direction (verbatim):

> Đề xuất total không authoritative khi incomplete; dùng nullable/availability có nghĩa rõ và known… riêng. Không trả final reconciled total, không biến unknown thành 0/true. Chốt cả JSON schema và intermodule DTO.

Disposition: **Addressed in refined candidate contract**. Unknown authoritative financial totals are null; known partial amounts and completeness reasons separate. complete=true requires real totals.

### Q09 — Thuật toán tiền, precision, bounds và comparator

Original proposed direction (verbatim):

> Giữ đề xuất whole-VND half-up tổng; floor đoạn/share rồi phân đồng dư theo phần lẻ, rent tie theo đoạn sớm; utility tie theo stable student.account_id. Đề xuất comparator UUID theo canonical byte order được mô tả rõ, không dùng mặc định signed Java nếu không đồng nhất. Không tự đặt scale/maxima.

Disposition: **P02-Q1 confirmed; limits still unspecified**. Whole-VND half-up/largest remainder selected; UUID compares unsigned canonical bytes. No numeric maxima/scale or identical-start rent fallback value was proposed in DOCX.

### Q10 — Mốc chốt utility và bằng chứng vận hành khả thi

Original proposed direction (verbatim):

> Giữ actual observedAt, UTC storage và injected Clock/business timezone; thiếu boundary thì hold phần liên quan và selected batch. Không nội suy, đổi timestamp hoặc tự coi 0. Nếu vận hành không thu được boundary, xin BA quyết định thay đổi trước code.

Disposition: **P02-Q3 confirmed; evidence encoding pending**. Calendar month midnight coverage in Vietnam, actual observedAt preserved, no interpolation/default-zero. Operational evidence format still needs exact contract.

### Q11 — Cardinality meter, replacement và rollover

Original proposed direction (verbatim):

> Đề xuất intervals nối tiếp không overlap, một meter phục vụ một phòng tại một lúc; replacement transaction giữ old-final/new-opening, không suy consumption từ khoảng không có chứng cứ. Temporal exclusion/guard lựa chọn sau review schema và locks.

Disposition: **P02-Q4 confirmed; physical constraint pending**. At most one electricity and one water meter per room at an instant, plus meter→single-room; replacement continuity selected. Exact temporal enforcement/update DTO not yet frozen.

### Q12 — File import, private storage và giới hạn tài nguyên

Original proposed direction (verbatim):

> Đề xuất file staging/parse khác acceptance; sourceReference opaque do server quản lý; whole-file validate và accept không ghi nhận partial. Manual/decoded rows cùng quy tắc. File I/O ngoài DB locks; chưa chọn storage provider hoặc limits thay lead.

Disposition: **Security/atomicity selected; limits/storage pending**. Staging distinct from whole-file acceptance, private server references, same validation for manual/decoded rows. DOCX did not choose MIME/encoding/bytes/rows/storage provider.

### Q13 — Conflict, anomaly và sửa reading đã accepted

Original proposed direction (verbatim):

> Đề xuất giữ accepted value/history; identical duplicate một effect; conflict hold toàn file. Pre-issue correction invalidate preview; post-issue đi linked adjustment. Không ghi đè source đã billed và không tự đặt threshold hoặc auto-accept anomaly.

Disposition: **Correction invariants selected; action contract pending**. Accepted history immutable; identical duplicates once; conflict holds file; pre-issue invalidate, post-issue adjustment. Thresholds/resolve DTO absent.

### Q14 — Tariff applicability, history và correction

Original proposed direction (verbatim):

> Giữ Finance sở hữu utility, ordinary change ngày 1 tháng tương lai; Housing Manager sở hữu rent schedules. Không có room-level rent/capacity override; chặn missing/inconsistent tariff trước issue. Mọi cơ chế correction chưa có nguồn phải review riêng.

Disposition: **Policy selected; applicability unresolved**. Finance utility, future-month ordinary changes; rent remains Housing Manager. Global versus assignment-specific tariff was a question, not an existing concrete proposal.

### Q15 — Vacant-room utility có nằm trong slice không?

Original proposed direction (verbatim):

> Mặc định giữ deferred như BSP, không biến thành task thu phí sinh viên. Nếu bắt buộc phải đi qua case này, xin ghi rõ việc kích hoạt fallback và thiết kế phần server cần thiết; zero-night resident trong room có resident khác vẫn zero share theo nguồn.

Disposition: **Deferred retained**. Vacant-room month stays deferred; fallback only if necessary and explicitly recorded. No implicit activation or new refund/offset/write-off scope.

### Q16 — ERD delta, immutable history và migration admission

Original proposed direction (verbatim):

> Dùng student.account_id và existing room/assignment/rent/audit identities; không clone source tables. One change per changeset, append-only; database constraints cho invariant được duyệt, lock+test cho cross-row còn lại. F16 receipt tables không tự tạo trong F15.

Disposition: **Schema discipline selected; G6 pending**. Reuse source identities/audit/assignment, append-only one change per changeset. Exact history storage/outcome table versus A port and DDL constraints remain unresolved.

### Q17 — D cung cấp residency facts phiên bản nào và khi nào?

Original proposed direction (verbatim):

> C tiêu thụ D contract thật, không current-count/assignment status thay historical facts. D giữ lifecycle/capacity/actual departure; B giữ application/queue. Pure-domain fixtures chỉ chứng minh arithmetic, không giả làm producer delivery.

Disposition: **Producer dependency**. Real D effective/recorded facts, completeness and version required; no production fake, no edits to D internals. No delivered revision/date can be inferred from user selection.

### Q18 — Ai giao historical rent/type và schedule protection?

Original proposed direction (verbatim):

> Reuse rent_price/association history có thật; Housing Manager vẫn sở hữu schedule. Housing gọi finance.contract để bảo vệ nghĩa vụ đã generated; C không query foreign SQL hoặc tự implement scheduler ngoài ownership.

Disposition: **Producer/owner dependency**. Reuse housing history and reviewed finance obligation guard. Housing engineering assignee and scheduling delivery revision still missing; original S1 deferred ACs unchanged.

### Q19 — Global lock order, absent-row guards và fresh checks

Original proposed direction (verbatim):

> P03 chỉ là candidate: identity guards → housing guards → finance student guards → meter/tariff → sorted student-month → sorted invoice → receipt/claim. Chỉ dùng sau khi owners chứng minh mọi callback/path tuân thủ; requery invariant sau locks, không dùng optimistic version cho absent/cross-row invariant.

Disposition: **Lock direction selected; global agreement pending**. Retain existing tier order and candidate extended order; callbacks cannot acquire earlier tier after later tier. Guard creation/modes/timeouts/retries and all-writer participation still need owner agreement.

### Q20 — Atomic issuance, stale preview và idempotent retry

Original proposed direction (verbatim):

> Giữ selected batch all ready; one original student-month; commit new invoice/no-charge/source outcome cùng nhau, rollback cùng nhau; giữ outputs trước đó. Notification delivery sau commit. POST prepare/issue không tự có safe retry nếu thiếu identity contract.

Disposition: **P02-Q2 confirmed; protocol details pending**. All newly created invoice/no-charge/outcome results atomic; existing results retained; delivery after commit. Batch limits/idempotency and stale-review exact response not supplied.

### Q21 — Student-month no-charge identity và controlled reopen

Original proposed direction (verbatim):

> UNIQUE student-month và tối đa một original invoice; reopen cùng identity, giữ no-charge history. Ordinary rerun không reopen. No-charge không thành collectible invoice, không giả final-charge complete nếu source thiếu.

Disposition: **Result invariants selected; lifecycle storage pending**. Unique student-month, preserve no-charge history, correction-controlled first issuance, ordinary rerun cannot reopen. Exact result states/history representation not supplied.

### Q22 — Adjustment reason, source correction identity và delta once

Original proposed direction (verbatim):

> Original invoice/lines/due date immutable; append linked adjustments, adjusted charges không âm dưới invoice guard. Credit giữ trên source invoice; không offset/refund/write-off. Late debit dùng original due date nên có thể overdue ngay.

Disposition: **Adjustment policy selected; identity details pending**. Original/due date immutable, append delta once, charges nonnegative, source-invoice credit. Source correction identity encoding and bounds still need freeze.

### Q23 — F16 receipt posting và atomic wrong-invoice correction

Original proposed direction (verbatim):

> One active invoice effect per bank receipt; nhiều receipts cho một invoice. Pending/rejected/withdrawn không giảm debt. Sorted invoice locks cho reverse/repost, rollback cả hai; claims/payment tables thuộc F16 admission, không fake producer trong production.

Disposition: **F16 dependency**. One active receipt effect, installments and atomic sorted-two-invoice correction selected. F16 actual trusted identity/version/transaction participation still not delivered.

### Q24 — Authoritative balance/as-of, posting time và commit visibility

Original proposed direction (verbatim):

> Một authoritative query cho original/adjusted charges, net confirmed receipts, per-invoice outstanding/credit và totals. Chỉ event posted theo reference, không service-month-only. Propose một SQL snapshot/statement hoặc strategy được review riêng, không nhiều READ COMMITTED selects ngầm coi nhất quán.

Disposition: **Authoritative basis selected; commit semantics unresolved**. One query/snapshot, posted reference distinct service period, no cross-invoice netting. DOCX offered statement/snapshot alternatives, not an exact commit-visible watermark/reference protocol.

### Q25 — Clearance DTO tối thiểu và authorization context

Original proposed direction (verbatim):

> Chỉ student/stay identity, positive posted outstanding aggregate toàn KTX, sourceComplete, finalChargesComplete, blocking reasons, reference/revision; known partial nếu cần tách riêng. Không invoice list, bank/receipt/evidence detail. Java contract không tự đòi thêm HTTP endpoint.

Disposition: **P02-Q5 confirmed; consumer contract pending**. Minimal student/stay aggregate/completeness/reasons/reference/revision selected; no invoice/bank/evidence detail. Trusted context/reason/error encoding and D sign-off absent.

### Q26 — Final-charge completeness và phạm vi mọi student-month của stay

Original proposed direction (verbatim):

> Final complete chỉ khi mọi applicable month có reconciled issued invoice hoặc no-charge và known corrections resolved. Departure thực tế thuộc D, không chờ finance để release capacity. Final regular billing chưa đến thì clearance pending, không advance bill ngoài scope.

Disposition: **Final-charge policy selected; coverage contract pending**. All applicable months reconciled, no-charge allowed, final month regular billing may hold clearance; D owns actual departure/release. D month coverage version absent.

### Q27 — Clearance race, re-evaluation và correction sau khi đã cleared

Original proposed direction (verbatim):

> Trước finalization phải fresh check dưới protocol hai owner cùng nhận; event chỉ kích hoạt re-evaluation, không thay lock. Producer failure/incomplete không default zero. Post-clearance transition phải D/BA chốt; C chỉ cung cấp charge/debt/revision, không sửa D tables/state.

Disposition: **Safety direction selected; D/BA decision pending**. Fresh finalization under common protocol, events trigger re-evaluation only, outage incomplete. Post-completed-clearance transition was not proposed concretely; C must not invent D reopen/state.

### Q28 — Originating outcomes, outbox/port và notification handoff

Original proposed direction (verbatim):

> Financial source + durable originating outcome atomic; delivery sau commit, at-least-once có logical event+recipient dedup. Fail email/in-app không rollback balance. Minimum content và authorized source link; A giữ preference/reminder/delivery API.

Disposition: **Atomic outcome policy selected; A contract pending**. Source+durable outcome atomic, delivery retry/dedup after commit. Outcome storage/port and A event version/recipient/error contract not accepted by A yet.

### Q29 — A report/export consumer và snapshot/permission handoff

Original proposed direction (verbatim):

> A sở hữu report/CSV endpoint; C cung cấp basis duy nhất, không implement report module của A. Reauthorize export, không export tổng đã đối soát khi input thiếu; không thêm aging/building subtotal không có nguồn approved.

Disposition: **Consumer ownership selected; A acceptance pending**. A owns report/export; C only authoritative basis. Same snapshot/reference, export reauthorization, no reconciled export of incomplete data. Actual consumer version still missing.

### Q30 — Retention, archive/retrieval và financial dependency preservation

Original proposed direction (verbatim):

> Giữ policy NOT-Q04 ít nhất 10 năm từ accounting year-end cùng extension cho unresolved/dependency; không hỏi lại thời hạn BA đã chốt. Chốt cơ chế vận hành và contract ngăn cleanup xóa nguồn cần cho explain/reproduce; không sao chép raw evidence vô hạn.

Disposition: **Retention policy selected; operations unresolved**. Keep NOT-Q04 policy/extensions and source dependencies. Exact accounting-year config/archive/provider/disposal interfaces and A/D preservation contract missing.

### Q31 — Sửa backlog: migration order, auth ordering và exact files

Original proposed direction (verbatim):

> Đề xuất phối hợp include trước GREEN đầu tiên hoặc test changelog riêng được ghi rõ rồi prove master; tách grant test với workflow test, đặt evidence workflow sau US002/006; bỏ scaffolding không cần thay vì bịa endpoint. Giữ ID lịch sử, không tự renumber TC đã reviewed.

Disposition: **Addressed in tasks; runtime NOT TESTED**. Select schema-only Liquibase prefix tests before T027 production boot/upgrade; split foundational grant evidence from complete workflow evidence; remove invented FinanceAccess persistence/controller.

### Q32 — Ma trận test thật, giao dependency và điều kiện go/no-go

Original proposed direction (verbatim):

> Test-first meaningful RED, unit pure domain + real PostgreSQL + real HTTP/OpenAPI + ArchUnit; method-level AC/BR tags và stable TC. S1 regression, clean verify và unchanged CI gates cuối cùng. C chỉ viết owned tests; B/D capacity/state tests do owner thực hiện hoặc handoff được review.

Disposition: **Evidence policy selected; delivery NOT TESTED**. Real backend TDD/PostgreSQL/HTTP/OpenAPI/concurrency/CI selected, no production fakes or frontend tasks. Actual producer/test delivery dates and results cannot be created by this decision.

## Residual implementation admission blockers (not another request to reselect Q1–Q5)

| ID | Concrete missing input/action | Owner / affected work |
| --- | --- | --- |
| R01 | Numeric precision/scale/min/max, same-start rent tie/source invalidity contract, validation resource bounds | C + lead; money/storage/import/tariff/calculation |
| R02 | File encoding/MIME/columns/bytes/rows, private durable storage/retrieval, evidence/rollover/exception resolution shape | C + lead + storage owner; US002/010 |
| R03 | Tariff global vs assignment applicability; first/history/correction schema and exact meter temporal write protocol | C + lead/Finance if meaning changes; US002/003 |
| R04 | Actual producer versions and assignees for D residency, historical housing/scheduling/obligation guard, F16 and A consumers | D/housing owner/C-F16/A + lead; US004–010 and shared handoff |
| R05 | Global all-writer guards/lock modes/order participation, absent-row guard creation, idempotency scope/batch limits/stale refresh contract | All transaction owners + lead; commands/issuance/payment/clearance |
| R06 | Commit-visible historical reference/watermark; report/export snapshot and consumer permission/failure contract | C + A/D/F16 + lead; US008/009 |
| R07 | D/BA post-completed-clearance correction transition and trusted D scope/reason/error contract | D + C + lead/BA; no C transition implementation |
| R08 | Exact approved DDL/history/outcome storage, retention/archive/disposal contract; G6 | C + A/D/housing/F16 + lead; migrations/history |
| R09 | Complete HTTP/action/upload/history surface, exact DTO limits/errors/permissions and affected-consumer freeze; shared catalog coordination | C + A/lead/consumers; API code |
| R10 | Lead-coordinated S2 checker compatibility/self-tests, canonical registry/source/gate review; source-lock by authorized human only | Lead/shared tooling/authorized source reviewer; all admission |

No new business rules, historical IDs or approvals are manufactured. The reviewer may authorize an unaffected slice only after its own exact blockers/gates are met. No Java/migration/frontend implementation is delivered in this refinement.
