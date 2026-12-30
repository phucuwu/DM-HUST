# F16 planning gate

**STOP before implementation.** The requester relayed lead approval of six US, 19 AC and G1–G5 on 2026-12-29 in [the source record](design-review.md#lead-review-record). The requester also accepted the analysis remediation below. OpenAPI 0.2.0 remains a contract candidate for lead and owner freeze. The registered baseline contains 17 blocked and two draft ACs. T037 records readiness per approved scope before implementation.

| Scope | Evidence needed before coding the affected contract | Review participants |
| --- | --- | --- |
| G1, owner reads and commands | Freeze authenticated subject, operation grants, hidden-record errors and replay authorization. Reconcile session/profile revocation tests against actual producer. | A identity/profile, C, lead, HTTP consumer |
| G2, destination and QR | Finance supplies receiving-bank format, canonical destination fields and a bank-validated specimen. Decode and compare to readable snapshot. Freeze interval boundaries and rotation lock placement. | Finance, C, lead, HTTP consumer |
| G3, bank and student evidence | Confirm 1 student file ≤5 MiB JPEG/PNG/PDF and separate Finance-only bank extract through storage, integrity, access, audit linkage and retention tests. Freeze upload and download DTOs. | Finance, C, A audit, lead, HTTP consumer |
| G4, posting/reversal | Finance identifies exact transaction identifier field. Freeze account-scoped key, numeric bound, request replay and extra lock tiers. Require a real F15 posting port under the caller transaction and prove races on PostgreSQL. | Finance, C/F15, lead |
| G5, events and checkout | Agree versioned data contracts and rollback tests. Exercise actual producer and consumer, final-charge completeness and owner-filtered historical report. Record A/D review of the candidate revision. | C with A and D, lead |

**Excluded from implementation slices** until their respective prerequisites hold: bank-specific QR encoder, physical receipt identity constraint, evidence operations requiring unreviewed storage controls, write/readiness integrations with missing producers. Each affected slice must identify its real reviewed dependencies before starting. A candidate document or test double cannot satisfy a production handoff. B's queue and D's residency state remain in their owners' modules. Refunds, credit transfer, write-off, external-dispute subsystem and automatic bank integration remain deferred.

For freeze, record the actual human response, date, reviewed commit/contract revision and covered operations. Reconcile disagreements by a proposal against the owning spec; retain compatibility or obtain explicit consumer approval for a change. Update the affected registry entries only from real evidence. No runtime verification is claimed for this plan.

**Migration numbers in older entries.** Entries written before 2026-12-31 use F16's first numbers, 019 to 023. These files are now 024 to 028, in the same order.

## Analysis remediation record

On 2026-12-29 the requester authorized the proposed corrections with the reply “tôi duyệt các cách sửa đề xuất của bạn, hoàn thành bước phân tích này cho tôi thật tốt để chuẩn bị vào implement”. The analysis baseline is `50ebbff6`. This record authorizes the documentation corrections and registration of the draft/blocked baseline.

| Finding | Correction in this revision | Remaining implementation entry condition |
| --- | --- | --- |
| F16-A01 | Register six stories, 19 ACs and BR-S2-PAY-01 in the main registry under their original IDs using the existing reviewed source set. Add per-slice readiness task T037. | Lead and relevant owners confirm the applicable BRs and exact contract revision before promoting any AC to ready. |
| F16-A02 | T007 tests invoice access. T038 tests claim and attachment scope. T032 covers notice links. T016 proves withdrawal separately. T039 runs the real command race alongside T025. | For shared ACs, approve the relevant endpoint scope and keep incomplete behavioral evidence open. Do not label the full AC implemented until all required test methods pass. |
| F16-A03 | OpenAPI 0.2.0 and its HTTP handoff distinguish deliberate exception capture, verification of the same open exception, posting, and atomic closure. | C, Finance and the HTTP consumer review request fields and both failure paths. |
| F16-A04 | Model both receipt date and optional evidenced instant. The proposed date-only fallback requires one authorized instruction version throughout that business date. | Finance verifies historical receipt examples and supplies the QR format/specimen; C and lead freeze the ambiguity behavior. |
| F16-A05 | Give command replay, exact claim replay and canonical receipt acquisition separate semantics. Coordinate reservation and lock ownership between F15 and F16. | Finance supplies the canonical transaction field. C/F15 and lead freeze the lock schedule, including insertion when a receipt row is absent, before DDL. |
| F16-A06 | Distinguish the established Finance read/feed contracts from the missing write/readiness producers. Preserve the C-09 repair as a separate C-owned F15 handoff. | C supplies the real posting and C-10 readiness implementations. D reviews the C-09 consumer fix and clearance results. A proves event delivery and audit linking with a real command. Issued-invoice read review does not depend on producing new charges. |
| F16-A07 | Identify constrained fields, their owning DDL tasks and preservation rules in the data model. | Finance, C and A settle the bank extract profile and audit linkage. Compare existing meter evidence on fresh and upgraded PostgreSQL. |

## Implementation entry review

On 2026-12-29, T001 checked plan baseline `f8b3dbdd95a7bd9914c9513a7a151c485bd38b75` and implementation candidate `43f6fc99a99cda1e7bb6ec6200d74273604155b7` against main baseline `f9bf06ca3eb8443dc3ba461153c197871fd304c6`. The branch diff contained F16 documentation and the trace registry. The existing BA sources and source lock matched the baseline. The repository command `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` passed. It found the six registered stories and 19 ACs with their original sources. Of those ACs, 17 were blocked and two were draft. There were zero implementation approval references. PR #248 was open and draft at the candidate SHA, with zero GitHub reviews and zero comments when checked.

The requirements checklist had seven checked and 17 unchecked entries. The `speckit-implement` checklist gate requires a requester decision to proceed with unchecked items. Proceeding past that gate still requires the authority, source and approval evidence in T037. Docker was unavailable in the local session. No F16 runtime tests or CI evidence are recorded.

**Smallest contract review for T002.** Ask A, the HTTP consumer and the lead to review just the student invoice list/detail in OpenAPI 0.2.0. Confirm `STUDENT_PAYMENT_OWN_READ`, the active and approved owner after checkout, session-derived scope, identical foreign/missing-record 404, authoritative incomplete balance 503 and additive compatibility with the existing Finance staff endpoints. Use the tracked `StudentEligibility` and `PostedBalanceQuery` v1 producers. Record the exact projection of already-posted and claim history and its supported data before freezing detail. Keep claim write, attachment and notice scope in their later test slices. The remaining routes have separate reviews.

**C-owned preparation for T003.** Use the order and constraints already recorded in [the plan](plan.md#transaction-boundaries-and-failure) and [the migration matrix](data-model.md#migration-review). Apply no F16 DDL to the read-only slice. For the write slices, resolve the Finance rotation guard and absent receipt key race in the review of the F15 caller-transaction seam. C's tracked readiness change feed and posted-balance query support reads. The repository did not contain tracked implementations of the required `ReceiptPosting` or `FinancialReadinessQuery` at the candidate SHA. Those are separate producer deliverables. T002, T003 and T037 remain open.

### F16 implementation preparation

On 2026-12-29 the requester confirmed that implementation preparation should continue with unchecked checklist items and asked C to complete independently executable work. Checklist marks remain reviewer-owned. Approvals of operation grants, producer contracts and derived ACs remain separate from that confirmation.

| Review item | Current evidence | Exact decision still needed |
| --- | --- | --- |
| T002 first slice | OpenAPI 0.2.0 operations `listMyInvoices` and `readMyInvoice`. The tracked `ReadInvoiceHandler.read` is explicitly staff-gated. `StudentEligibility` and `PostedBalanceQuery` v1 are present. | A, lead and the HTTP consumer confirm the new owner-read grant, owner projection, missing/foreign 404, incomplete-source 503 and the scope of history that can be delivered on the real producer. |
| T003 replay order | Finance changeset 000 keys `finance_request` by actor, operation, resource key and request ID. `RequestWriteRepositoryAdapter.claim` locks the occupied replay row. F16 HTTP promises replay scoped to actor and operation, with a changed target returning 409. | Review an operation-wide constant resource key for F16 only, with the concrete target and request facts bound in the payload comparison. Reserve before Finance domain locks and pass the reservation to the posting seam. Require a two-target replay regression. Preserve existing F15 replay keys. |
| T003 claim and posting order | `FinanceBillingGuardAdapter.lock` orders both present and missing student guards. `InvoiceWriteRepositoryAdapter.lock` sorts and locks invoice rows. `PublicationWriteRepositoryAdapter.publish` takes the publication fence. | After authorization and request reservation, lock the sorted student guards, sorted invoice IDs, receipt identities or exceptions, then claims, followed by publication. Define the order of new receipt/exception/account resources with F15 before DDL. Submission deduplication holds its invoice lock. Confirmation and withdrawal both recheck Pending under the same claim lock. Recompute participants on retry without taking earlier locks late. |
| T003 migration order | The production master already includes `accommodation/`, then `finance/`, then `notification/` via `includeAll`. Existing evidence stores a byte count bounded at 5 MiB and a meter media allowlist. | Append ordered Finance changes only after checking the latest prefix on the target branch. Sequence instruction/account tables, evidence checks and claims, then receipts/exceptions and posting links. Keep current entries valid and use fresh master, S1 upgrade and pre-F16 upgrade as independent test paths. |
| T037 activation | Registry strict validation succeeds with 17 blocked and two draft ACs. | Record exact human approvals, confirm applicable BRs and update AC readiness for the chosen slice before writing its behavioral test and code. |

## Receiving account contract confirmation

On 2026-12-30 the requester relayed Finance and BA confirmation, following the earlier confirmation of both Finance routes. The approved administrative slice implements OpenAPI 0.2.0 GET and POST /api/finance/receiving-instructions with FINANCE_PAYMENT_INSTRUCTIONS, one append-only dormitory timeline, stable destination identity and expected-version conflicts. The backend compares the expected version with the newest scheduled version, including an approved future change. An existing start is inclusive and the next start is exclusive. The write checks current Finance, reserves replay, and then gets one dormitory rotation lock. The account number remains text and preserves leading zeros.

The QR policy confirmation covers generating from the same destination, posted amount and stable reference as the text, accepting partial transfers and keeping a textual fallback. Bank-specific delivery awaits the concrete bank format, reference constraints and a specimen that Finance verified.

## Static MB Bank QR confirmation

The requester confirmed a single shared cashier QR and MB Bank and supplied a reference photo. The 0.3.0 decision retains readable invoice fields and the student GET response shape, replacing invoice-specific QR generation with a validated static QR attached to one immutable instruction version. The requester relayed A, lead and consumer confirmation of the new Finance PUT and limits on 2026-12-30. See the [static QR contract](contracts/mb-static-qr-handoff.md). The operational artifact is supplied in Finance workflow. Tests use synthetic QR content.

### Static MB Bank QR test evidence

The [tests-first PostgreSQL job](https://github.com/phucuwu/DM-HUST/actions/runs/52725109772/job/163182714094) on `e34e7567792efd597d205b408c13952775a686a1` reported exactly three absent-route failures among 1,144 tests, with zero errors or skips. The [initial delivery job](https://github.com/phucuwu/DM-HUST/actions/runs/52725801294/job/163185029782) on `1e1ae12ff9ec91b075aab9626d1005e29a6e2ac4` passed all 1,144 PostgreSQL tests, OpenAPI lint, dependency scanning and strict trace. The JUnit output confirmed all three StaticTransferInstructionsIT methods. Follow-up coverage checks that the deployed QR is suppressed after the invoice settles.

## Finance claim reads contract confirmation

On 2026-12-29 the requester reported ??? ???c A, lead v? b?n d?ng API duy?t c? hai route, tri?n khai ti?p?. This confirms OpenAPI 0.2.0 for GET /api/finance/payment-claims and GET /api/finance/payment-claims/{id}/evidence with FINANCE_PAYMENT_REVIEW granted to active Finance Staff across all buildings. The requester relayed A, lead and consumer review.

The queue returns only Pending claims. It uses the retained student account, reported date, amount and reference with stable pagination. The second GET serves the private student attachment linked to a claim. These reads rely on the real student claim and single decision records in Finance migration 019 and use the existing live identity permission path. The two routes require no new migration, bank proof, binding, receipt posting or producer dependency. Confirm, reject and bank evidence routes retain G4 and G5.

### Finance claim reads test baseline

[Backend verify on the tests-first commit](https://github.com/phucuwu/DM-HUST/actions/runs/52566529413/job/162649782157) ran 1,138 PostgreSQL integration tests on `62c2e27c1f6a2c47d69476e2b28cf02ebc568ad7`. Exactly three tests failed, with zero errors or skips. `PaymentClaimIT` reached the HTTP assertions for the two absent routes and the assertion for the absent OpenAPI operations. All nine student claim cases passed. T041 and T042 also require passing deployment-branch CI evidence.

### Finance claim reads delivery evidence

[Backend verify for PR #271](https://github.com/phucuwu/DM-HUST/actions/runs/52716199642/job/163152942038) passed on `07b16adac75f06650c67e9c8f2b1a6f2aaad05a1`. It ran 1138 PostgreSQL integration tests with zero failures, errors or skips. The JUnit XML verdicts are PASS for TC-S2-F16-004-05 through TC-S2-F16-004-07. They cover a stable Pending page and two buildings, current Finance role and private evidence, unchanged balances, and live OpenAPI. Together with the passing student claim cases in this run, the queue test verifies the Finance queue step of AC-S2-F16-003-01. The recorded tests-first run before this implementation had exactly the three expected failures.

## Receiving account delivery evidence

The [tests-first PostgreSQL job](https://github.com/phucuwu/DM-HUST/actions/runs/52723920066/job/163178872181) on `d658801428c2fc53f304a1ca0197a3ade245a947` reported two expected absent-route failures among 1,140 cases with zero errors or skips. The [delivery job](https://github.com/phucuwu/DM-HUST/actions/runs/52723997403/job/163178524795) on `ae866fbe88b02fe26726d915d853991bd5e19c46` ran 1,141 integration tests with zero failures, errors or skips. JUnit recorded PASS for both ReceivingInstructionsIT methods, the targeted 020 upgrade and all FinanceMasterActivationIT regressions. T009 and the 020 account work are verified. T012 and T013 also cover student QR and fallback behavior.

## Finance claim rejection confirmation

On 2026-12-30 the requester relayed approval from A, lead and API consumer for POST /api/finance/payment-claims/{id}/reject and its notice contract: ??? duy?t route v? h?p ??ng th?ng b?o, tri?n khai?. Approved Finance scope is current active Finance Staff across all buildings with FINANCE_PAYMENT_REVIEW. Reject a Pending claim only with a reason, retain it in the terminal decision, remove it from the pending queue and publish a metadata-only PAYMENT_CLAIM_REJECTED notice to its owner through FinancialOutcomeFeed v1. No posting or bank evidence is needed. Outcome and audit contain no private reason or attachment. The notice preserves the scoped PAYMENT_CLAIM reference; the full student invoice/claim detail still follows T008.

The command acquires authorization and request reservation, then the same claim lock as withdrawal, then the ordinary publication fence. The decision, audit, notice and replay outcome share one transaction. The competing confirmation and clearance requirements retain their existing gates.

## Student invoice read contract confirmation

On 2026-12-29 the requester reported “đã chốt 2 endpoint, hãy làm tiếp cho tôi” in response to the request to confirm the two student read operations in OpenAPI 0.2.0 at `108805f1`. The recorded scope is `GET /api/me/invoices` and `GET /api/me/invoices/{id}`, including `STUDENT_PAYMENT_OWN_READ`, active approved owner access after checkout, the scoped 404 and the incomplete-source 503. The confirmation was relayed by the requester.

The list projection can use the retained invoice and its authoritative posted balance. For detail, the tracked ledger contains receipt and reversal amounts but has no payment claim records or ownership-safe links needed to distinguish a corrected posting and project its predecessor. The agreed detail requires those fields and claim history. Keep detail delivery blocked on the real F16 history producer. AC-S2-F16-001-03 records the independently deliverable list requirement from the approved read contract. AC-S2-F16-001-01/02 retain their broader history and reference coverage.

### Invoice collection delivery evidence

[Backend CI run 52546428790](https://github.com/phucuwu/DM-HUST/actions/runs/52546428790) passed on PR head `c01ce80eef781009a56b888ca9cda7a4b5e59424`. The [backend-verify job](https://github.com/phucuwu/DM-HUST/actions/runs/52546428790/job/162579355061) ran 1,125 integration tests with zero failures, errors or skips. Its JUnit XML verdict step reported PASS for TC-S2-F16-001-04 through TC-S2-F16-001-07, covering an approved owner after checkout, denied actors, incomplete balance isolation and live OpenAPI conformance. SpotBugs, exported OpenAPI lint, trace validation and the full backend workflow passed. This evidence covers T040 and AC-S2-F16-001-03.

## Pending claim contract confirmation

The requester relayed the approval of the relevant owners on 2026-12-29 with “các bên liên quan đó đã xác nhận cho tôi rồi nhé, làm tiếp cho tôi đi, đẩy nhanh tiến độ lên”, responding to the request for the student Pending claim slice. Scope is OpenAPI 0.2.0 submit, withdraw and own evidence download, with the student operation and row scope, exact retries, one private JPEG/PNG/PDF attachment up to 5 MiB and atomic claim/evidence persistence. Preserve the existing meter evidence policy. This approval covers the student routes and the migration required by those routes. Finance confirmation, the real confirm/withdraw race, Finance evidence access and the composite full-detail projection retain their respective gates.

### Student image decoding bound

On 2026-12-29 the requester confirmed ?Ch?t gi?i h?n 20 megapixel b?n c?nh 5 MiB?. JPEG and PNG evidence must satisfy both limits. The backend returns 400 INVALID_CONTENT when the image exceeds 20,000,000 decoded pixels and creates no claim. The 5,242,880-byte limit continues to apply to all three allowed media types.

### Student claim test and migration evidence

The [tests-first backend-verify job](https://github.com/phucuwu/DM-HUST/actions/runs/52560674361/job/162627206860) on `5508b1e3a60d6db1ad8a142b4be8bad83b120813` ran 1,133 integration tests against PostgreSQL. It reported eight expected failures with zero errors or skips. The seven behavioral cases reached the intended HTTP assertions and got 404 on the absent claim routes. The OpenAPI case reported the absent operations.

The [backend-verify job](https://github.com/phucuwu/DM-HUST/actions/runs/52561413291/job/162632380833) on `545e12e6270446774531e5bc247fb4000ec2b481` emitted PASS from Failsafe JUnit XML for the following task cases.

| Task | Passing method in `PaymentClaimIT` |
| --- | --- |
| T014 | `replaysOwnSubmissionAndValidatesEvidence`, `concurrentExactSubmissionsReturnTheSameClaim` |
| T015 | `keepsPendingAfterDueMidnight` |
| T016 | `withdrawsOnlyAnOwnedPendingClaim`, `concurrentWithdrawalsRecordOneDecision` |
| T017 | `linksNewClaimAndAcceptsAlreadySentTransfer` |
| T018 | `databaseEnforcesPrivateEvidenceAndImmutableClaimHistory` |
| T038 | `hidesForeignClaimAndAttachment` |

The job also emitted PASS for all three `FinanceMasterActivationIT` methods covering the fresh master and upgrades from pre-Finance and pre-F16 databases. The job had one failure out of 1,135 integration tests. `PaymentClaimIT#publishesAgreedClaimOperationsAndResponses` reached the new response assertion and found the success envelope missing its typed data schema. T019 and its AC delivery status require a successful backend workflow.

### Student claim delivery evidence

[Backend verify for PR #255](https://github.com/phucuwu/DM-HUST/actions/runs/52716033079/job/163151451217) passed on `1f52ed2c3036952829424d75dd41ec73ec100f10`. It ran 1135 PostgreSQL integration tests with zero failures, errors or skips. The JUnit XML verdicts are PASS for all nine PaymentClaimIT methods and all three FinanceMasterActivationIT methods. This includes the typed CSRF parameters, attached evidence, replay, Vietnam due date, withdrawal races, linked resubmission with an unchanged posted balance, three schema activation paths and the scopes recorded above. TC-S2-F16-003-17 also covers the approved decoded-pixel bound. T019 is verified for the student routes. The broader submit criterion retains its own Finance queue coverage.

### Static MB Bank QR delivery evidence

[Backend verify](https://github.com/phucuwu/DM-HUST/actions/runs/52729947483/job/163199026053) passed on PR #276 head e5c00068f8d12fcd13c18ca1cd7a8bdc7f06421c, with 1144 PostgreSQL integration tests and zero failures, errors or skips. All three StaticTransferInstructionsIT methods, both ReceivingInstructionsIT methods and four FinanceMasterActivationIT methods passed. Coverage includes shared QR, separate invoice amount and reference, zero remaining balance, account rotation boundary, rejected uploads, QR history foreign-key and immutability checks, and private scope. The environment used synthetic QR content; the official cashier artifact remains a Finance rollout check.


### F15 producer availability refresh

On 2026-12-30 the fetched main head was a20c3288. [F15 PR #270](https://github.com/phucuwu/DM-HUST/pull/270) merged ReceiptPosting v1 at 9ecbaef9. The accepted contract and the real Spring bean are in main. F16 supplies the verified receipt, the immutable action link and the ReceiptLock callback. F15 takes ordered billing and invoice locks before the callback and publishes under the caller transaction. Record 29 P-6 still needs the two-way same-module check between F16 actions and posted ledger rows, plus joint concurrency and rollback evidence.

[F15 PR #262](https://github.com/phucuwu/DM-HUST/pull/262) merged the C-10 FinancialReadinessQuery implementation at aa8253a5. The contract explicitly carries R-5 for lead review before the final D handoff. The waiting inputs for G4 are MB's exact stable receipt identifier field and approved bank evidence profile. The QR fixture identifies a receiving destination.

### Bank receipt field, proof and API confirmation

The requester confirmed the receiving-bank field with “chính là mã giao dịch”, and approved one Finance-only PDF extract per transaction with “có, 5MB”. The follow-up question specified 5,000,000 bytes and the requester confirmed “Đã duyệt cả bốn thao tác theo OpenAPI F16”. Record the issuing field as MB Bank's **Mã giao dịch** on the incoming transaction, combined with the immutable receiving account ID. Keep the exact original value, including case and leading zeros. An absent or unverified value stays an exception. The student upload remains subject to its own separate limits.

The approved operations are confirmReceipt, readBankExtract, listOpenExceptions and registerReceiptException. Finance checks a single-transaction bank PDF independently and remains responsible for the verified fields. File validation confirms media and readability. The extract is private financial evidence under NOT-Q04. Record 29 P-1 through P-7 applies to the F15 callback order and outcome contract. Corrections and final D clearance follow separate gates.

### Finance claim rejection delivery evidence

[Backend verify](https://github.com/phucuwu/DM-HUST/actions/runs/52728922934/job/163195109940) passed on PR #278 head 20781b700597c603ef762473d65524c6e29e42c3, with 1143 PostgreSQL integration tests and zero failures, errors or skips. All five tagged methods in PaymentClaimIT passed (TC-S2-F16-004-08 through TC-S2-F16-004-12). The real A consumer created one owner-scoped notice. A rejected publication rolled back claim decision, audit and replay. The tests-first PostgreSQL baseline https://github.com/phucuwu/DM-HUST/actions/runs/52728709195/job/163195235911 recorded five expected failures and no errors or skips.

### Receipt confirmation and exception delivery evidence

[Backend verify](https://github.com/phucuwu/DM-HUST/actions/runs/52761280076/job/163304152777) passed on PR #281 head 30f9c958c64fbfcc0dd852566b75e87fff7fef28, with 1246 PostgreSQL integration tests and zero failures, errors or skips. [Test-only CI](https://github.com/phucuwu/DM-HUST/actions/runs/52740085733/job/163233275165) at `946e66a6d580cc636034d2bdff2e0ce6f443a150` recorded six failing receipt cases before delivery. The passing Failsafe verdicts for ReceiptVerificationIT cover authorization during lock wait, independent bank evidence, unclaimed funds, exception resolution, concurrent duplicates after a destination rotation, withdrawal vs confirmation, actual VND balances, rollback and the four reviewed operations. FinanceMasterActivationIT verifies fresh and upgraded installations, protected history and invalid inserts. The command compares the F15 posting with the immutable F16 action before commit. P-6 read-side reconciliation remains a separate integration dependency for historical consumers and existing ledger fixtures.

### Posting correction route confirmation

On 2026-12-30 the requester relayed A, lead and API consumer review for the F16 posting correction route and owner-specific notices with ??? duy?t route v? th?ng b?o theo h?p ??ng F16, tri?n khai ti?p?. This covers OpenAPI 0.3.0 at 9dae45c9, POST /api/finance/postings/{id}/correct, explicit FINANCE_PAYMENT_CORRECT for active Finance Staff across buildings and the per-owner PAYMENT_POSTING_CORRECTED event. The scoped A catalog handoff adds that operation to the Finance Staff grant and its exact-role regression. Confirmation/rejection grants remain independently checked.

The producer is the real F15 ReceiptPosting v1 from #270, record 29. The caller reserves a Finance command after authorization and owner locks. F15 locks the sorted students and invoices before the F16 callback rechecks the active source under its receipt lock. One F15 MOVE publishes a REVERSAL and RECEIPT with different ledger IDs under one action and revision. The two result IDs name those legs. The source route accepts an active action ID or the positive receipt leg of a prior move. A REVERSE without an eligible destination retains its receipt in a REVERSED exception. Finance later uses the existing-proof confirmation path with a pending claim. Verification uses the retained bank destination and amount. The approval applies to the Finance producer. Consumer history, final clearance and cross-team fixtures still need their own evidence.


### Student invoice detail integration

PR #296 builds on the reviewed student read contract above and the retained Finance claim, receipt and correction records in PRs #281, #290 and #292. The detail reads the owner's issued invoice and its financial history at one database snapshot. A corrected posting linking different owners exposes only the current owner's posting. Student evidence and receiving-bank extracts remain outside this response.

T006 and T007 exercise the real issuance, claim, verification and correction paths before opening the invoice. The foreign/missing checks cover the invoice route. The broader AC-S2-F16-001-02 remains blocked for notice-link integration under T032. T008 and release status require successful backend CI for the delivery SHA.


### Student invoice detail delivery evidence

[Backend verify](https://github.com/phucuwu/DM-HUST/actions/runs/52773297950/job/163358711954) passed on PR #296 head 28e305fedcafd4417a4268a7cc2068dbbdf02cbb, with 1259 PostgreSQL integration tests and zero failures, errors or skips. The test-only baseline on c80f47be failed both new PaymentOwnerIT cases in job 163348124860. Both passed on the delivery SHA, including cross-owner corrections, historical adjustments, scope denials and checkout. Notice-target resolution remains separately tracked.

### Posting correction delivery evidence

[Backend verify](https://github.com/phucuwu/DM-HUST/actions/runs/52769504777/job/163332877986) passed on PR #292 head `52f08c22dcbd71815f9fac249a62727f3980215e`. It ran 1,257 PostgreSQL integration tests with zero failures, errors or skips. The JUnit verdicts passed for TC-S2-F16-005-01 through TC-S2-F16-005-05. The tests cover a required correction reason, preservation of the original posting and evidence, cross-owner correction and rollback, opposite-direction moves, replay, and a reversed receipt held until an eligible claim is available. The migration test verifies the 022 to 023 upgrade, preserved action records, and successor and reason constraints. OpenAPI comparison, SpotBugs and strict trace validation passed.

[Tests-first CI](https://github.com/phucuwu/DM-HUST/actions/runs/52765992214/job/163320618968) on `bb025a115c8900543642938cf726d8a9bbf5bc4c` recorded failing behavioral and OpenAPI methods before the correction route and migrations were introduced. The complete baseline ran 1,257 tests with six failures, one error and zero skips. This evidence closes T026 through T030. Downstream notice-link and clearance tasks have separate acceptance evidence.

### Payment action invoice link confirmation

The requester confirmed the proposed owner-filtered route on 2026-12-30. The notice keeps its PAYMENT_ACTION UUID. Finance resolves committed legs by the authenticated invoice owner. A move can return both REVERSED and CREDITED to one owner, or one effect to each of two owners. Unknown and foreign actions return the same scoped 404. Cookie authentication and read permissions match invoice detail. A successful response contains only invoiceId and effect for each leg.


### C-10 authorization and clearance integration evidence

Record 31 closes R-5 in [the C-10 contract](../015-s2-metering-billing/contracts/financial-readiness-query-v1.md). D authorizes the caller before the trusted Finance query. The D implementation is included from PR #260. On integration SHA `f7cf5437e2b0371e0d09a35f708c3166b4d2049b` the [PostgreSQL backend job](https://github.com/phucuwu/DM-HUST/actions/runs/52775510120/job/163353981487) recorded passing JUnit results for PaymentReconciliationIT.reconcilesPinnedCutsAndLiveClearance, clearanceWaitsForCommittedReceiptAndFinalizesOnThatReference and clearanceRemainsPendingWhenConcurrentReceiptRollsBack. The two transactions race on the real billing guard. The full T031 record still requires its failing behavioral baseline.

### Clearance, outcomes and retention evidence

This closes T031 to T034. The tests are split by subject instead of one PaymentIntegrationIT class: PaymentReconciliationIT (T031), ReceiptVerificationIT and PaymentOwnerIT (T032) and PaymentRetentionIT (T033).

**Failing baseline.** The behaviour existed before the tests were completed, so no tests-first commit can show them failing. On 2026-12-31 each behaviour was removed in a scratch copy of the tree at `9d89299a` and the tests were run against PostgreSQL 17. The copy was discarded.

| Task | Behaviour removed | Result |
| --- | --- | --- |
| T031 | Clearance no longer takes the billing guard. The balance cut ignores the pinned ledger revision. | All three PaymentReconciliationIT cases fail. |
| T032 | A posting announces its outcome to one affected owner only. | `publishesPrivateReplaySafeOutcomes` and `movesBothBalancesOrRollsBack` fail. |
| T033 | The bank extract is served without the Finance permission. | `retainsFinancialEvidenceAcrossHolds` and `requiresIndependentBankPdfAndProtectsItFromStudents` fail. |
| T034 | The balance no longer compares payment actions with ledger rows (P-6). | `orphanReceiptCannotReduceAuthoritativeDebt` and `retainedActionWithoutLedgerLegInvalidatesOnlyTheAffectedCut` fail in PostedBalanceQueryIT. |

With the behaviour in place all of these pass.

**Recorded human decisions used.** No approval is added here. The lead's approval of the 19 ACs and G1 to G5 is in [the lead review record](design-review.md#lead-review-record). The owners' separate agreements that G3 and G5 asked for are:

| Criterion | Agreement |
| --- | --- |
| AC-S2-F16-006-01 | C and D agree the readiness contract (record 29, C-R0). The lead closes its last point, R-5 (record 31). |
| AC-S2-F16-006-02 | Payment notice types and record references (record 29, P-5 and AU-8), one signal per affected student (P-7), and the [rejection](#finance-claim-rejection-confirmation), [correction](#posting-correction-route-confirmation) and [notice link](#payment-action-invoice-link-confirmation) confirmations above. |
| AC-S2-F16-006-03 | The [bank extract](#bank-receipt-field-proof-and-api-confirmation) and [student evidence](#pending-claim-contract-confirmation) confirmations above, and the audit declarations and linkage (record 29, AU-6 and P-5/AU-8). |

Nothing in the service deletes financial evidence, and database triggers refuse changes to it, so it outlives the ten-year floor. Any later clean-up job needs its own review.

### Upgrade regression evidence

T004. `InvoicePaymentMigrationIT` upgrades two databases that already hold data through the whole production master: one built from the Sprint 1 changelogs, and one that stops before the first F16 changelog (024), which is `main` before F16. The FinanceMasterActivationIT cases written with each slice stay as they are.

| Checked after the upgrade | Sprint 1 database | Pre-F16 database |
| --- | --- | --- |
| Every earlier row, in its earlier columns | accounts, profile, room, assignment, audit | the same, with stay, invoice, ledger, adjustment, meter evidence and an F15 receipt with its posting action |
| Every earlier changeset and checksum | unchanged | unchanged |
| Columns, constraints, indexes and triggers | equal to a fresh database | equal to a fresh database |
| Claim, bank receipt and active posting tables | empty | empty; the F15 action keeps no claim |
| The real service start | applies nothing more; Hibernate validates | the same; the invoice of 100, paid 100 and adjusted by 30, still shows a credit of 30 |

The slices were merged before this class existed, so it has no tests-first run.

### HTTP contract evidence

T005. `PaymentOpenApiIT` reads the operations from `contracts/openapi.proposed.json` and applies the shared rules to all 18 of them. The contract had 16 operations when T005 was written; the static QR upload and the payment action invoice lookup were confirmed later and are recorded above.

| Rule | Checked on |
| --- | --- |
| Operation IDs, response codes, parameters, JSON request fields, response fields and list row fields | all 18 |
| 401 without a session, 403 for the wrong role, both in the error envelope | all 18 |
| Unapproved student refused | the 7 student operations |
| Deactivated account refused | all 18 |
| `CSRF_INVALID` without the token | the 8 writes |
| Cross-origin calls answered for the allowed origin only | all 18 |
| Page, size and sort bounds; tied rows in one order | the 4 lists; ties on receipt exceptions |
| Access cookie expiry, refresh and sign-out | the invoice list |
| Request replay and conflict | exception registration; the other writes have their own replay tests |
| F15 staff endpoints | no shared path; meters and tariffs still answer staff only |

Its first run failed on `listMyInvoices` and `readMyPaymentActionInvoices`: their published 200 responses did not describe the fields the contract lists. The controller now documents them. The JSON the service returns did not change.

**G1.** The grants of the shared reference criterion AC-S2-F16-001-02 are confirmed per slice above: [invoice reads](#student-invoice-read-contract-confirmation), [claims and evidence](#pending-claim-contract-confirmation) and [notice links](#payment-action-invoice-link-confirmation).

### Migration and lock contract

T003. The [applied order](data-model.md#applied-order) and the [lock schedule](data-model.md#lock-schedule) describe the code on the branch that brings F16 onto `main` at `1ef65df6`.

| Check | Evidence |
| --- | --- |
| Fresh, Sprint 1 and pre-F16 databases end with the same schema | `InvoicePaymentMigrationIT` |
| Changelogs 024 to 028 apply in order and keep earlier rows | `FinanceMasterActivationIT` |
| F15 receipt posting, with partial reversals, still works on the extended table | `ReceiptPostingIT`, `PaymentActionPostingIT` |
| A posting never locks a second account at its end | `ReceiptVerificationIT#postsAColleaguesRetainedReceiptWithoutWaitingForTheirAccount`, which failed on the first version of this branch |
| Confirmation, correction, move and rollback on the shared tables | `ReceiptVerificationIT`, `PaymentReconciliationIT`, `PaymentOwnerIT` |

**Reviewed.** The requester relayed agreement to the columns in 027, the first student on `finance_payment_receipt` and the lock schedule: [confirmation](#confirmation-of-the-four-proposals).

### Contract review coverage

T002. All 18 operations of OpenAPI 0.3.0 have a confirmation in this file; the one for the four bank receipt operations has no date. The requester relayed or gave each one; the repository holds no message from the reviewers themselves.

| Operations | Confirmation | Reviewers named | Revision named |
| --- | --- | --- | --- |
| `listMyInvoices`, `readMyInvoice` | 2026-12-29, [invoice reads](#student-invoice-read-contract-confirmation) | not named | 0.2.0 at `108805f1` |
| `submitPaymentClaim`, `withdrawMyClaim`, `readMyClaimEvidence` | 2026-12-29, [claims](#pending-claim-contract-confirmation) | "relevant owners" | 0.2.0 |
| `listPendingClaims`, `readSubmittedEvidence` | 2026-12-29, [Finance reads](#finance-claim-reads-contract-confirmation) | A, lead, consumer | 0.2.0 |
| `listInstructionHistory`, `changeReceivingInstructions` | 2026-12-30, [receiving account](#receiving-account-contract-confirmation) | Finance, BA | 0.2.0 |
| `attachReceivingQr`, `readMyInstructions` | 2026-12-30, [static QR](#static-mb-bank-qr-confirmation) | A, lead, consumer | 0.3.0 |
| `confirmReceipt`, `readBankExtract`, `listOpenExceptions`, `registerReceiptException` | undated, [bank receipt](#bank-receipt-field-proof-and-api-confirmation) | not named | "OpenAPI F16" |
| `rejectClaim` | 2026-12-30, [rejection](#finance-claim-rejection-confirmation) | A, lead, consumer | not named |
| `correctPosting` | 2026-12-30, [correction](#posting-correction-route-confirmation) | A, lead, consumer | 0.3.0 at `9dae45c9` |
| `readMyPaymentActionInvoices` | 2026-12-30, [notice links](#payment-action-invoice-link-confirmation) | not named | not named |

Operation grants and denials are checked on all 18 by [the HTTP contract tests](#http-contract-evidence). The producers are on `main`: F15's PostedBalanceQuery for the invoice reads and transfer instructions, and its ReceiptPosting for confirmation and correction. The other operations use F16's own records.

**Reviewed.** The [confirmation](#confirmation-of-the-four-proposals) covers the 18 operations together, with a date and a commit.

### Registry reconciliation

T037. The registry holds 25 F16 criteria. All 25 are `implemented`, name a recorded decision in `approval_ref`, and have code and test links.

AC-S2-F16-003-04 was the last draft. The lead's approval of the original 19 criteria covers it, and its text has not changed since the reviewed `bcdbcdbc`. What was missing was a test that Finance can post a transfer reported after settlement. `ReceiptVerificationIT#verifiesACorrectedClaimAndATransferReportedAfterSettlement` (TC-S2-F16-003-20) now covers both halves of the criterion: a rejected claim corrected on the same invoice, and a later transfer that becomes credit on that invoice. The behaviour already existed, so the test has no failing first run.

T002 and T003 are done, so nothing blocks T037.

### Working decision on the review request

On 2026-12-31 the requester (member D, finishing F16 for its owner) answered the four proposals in [the review request](review-request.md) with “làm theo propose luôn đi nhé”. F16 therefore goes ahead with all four:

1. changelog 027 extends the shared action table;
2. a posting receipt keeps its first student, and ownership is read from the invoices;
3. the nine-step lock schedule;
4. the 18 operations of OpenAPI 0.3.0.

That was a decision about how to proceed. The reviewers' agreement came later the same day: [confirmation](#confirmation-of-the-four-proposals).

### Check of the finished feature

On 2026-12-31 the contract, the locks and the 25 criteria were read again against the code. This was a check by the implementer's tools, not a review by an owner.

| Finding | Change |
| --- | --- |
| A claim rejection locked the student's account last, while it held the publication fence. An administrator's change to that account could hold up all Finance publication. | The account is locked at step 2 of the [lock schedule](data-model.md#lock-schedule). `ReceiptVerificationIT#rejectionWaitsForTheStudentBeforeItHoldsTheClaimOrTheFence` fails without the change. |
| `confirmReceipt` declared a 503 that it never returned. `correctPosting` answered lock contention with 503. | Both answer 503 when posting data is unavailable and 409 `CONCURRENT_RETRY` on contention: `PostingAvailabilityRouteTest`. |
| `registerReceiptException` returned an undeclared 404 for an unknown claim. | Declared in OpenAPI and tested. |
| An overlong bank or account number did not fit the unique index. | Both are limited to 255 characters. |
| The linked tests of 15 criteria left out a clause, or another test proved it without a link. | Assertions, tags and links were added. No other defect came up. |

The text of five earlier confirmations was damaged by an encoding error and shows `?` in place of Vietnamese letters. Only the person who relayed them can supply the original wording.

### Confirmation of the four proposals

On 2026-12-31 the requester (member D, finishing F16 for its owner) relayed that everyone asked had agreed to the proposals in [the review request](review-request.md): “T002, T003, T037 đã được mọi người đồng ý theo propose và đồng ý làm theo rồi nhé”.

| # | Agreed | Asked |
| --- | --- | --- |
| 1 | Changelog 027 extends the shared action table | Architect (G6), C-F16 |
| 2 | A posting receipt keeps its first student; ownership is read from the invoices | C-F16, A |
| 3 | The nine-step lock schedule | Lead |
| 4 | The 18 operations of OpenAPI 0.3.0 | A, lead |

The message names no person and no commit. It is recorded against `8daf9ade`, the head of PR #324 when it arrived, which includes the corrections in [the check of the finished feature](#check-of-the-finished-feature). PR #316 holds no comment or review.

Toàn (GitHub `Ton1705`) recorded his own decision on the same day in commit `3d57e9e1`, for PR #316 at `dbefa4e0`:

> On 2026-12-31 Toàn (GitHub `Ton1705`), who took over the remaining work and states that he has the authority to decide for the project, answered all four questions of review-request.md with "agree hết. Tôi đc cấp quyền để tiếp quản mọi thứ. Tôi đc toàn quyền". It covers PR #316 at `dbefa4e0`: the three columns on `finance_payment_posting_action`, the first student on a posting receipt, the lock order of the data model, and the 18 operations of OpenAPI 0.3.0. The architect, C-F16, A and the lead did not reply themselves; this is one decision taken for all four roles.

The corrections made after `dbefa4e0` are listed in [the check of the finished feature](#check-of-the-finished-feature).

### Regression and final evidence

T035 and T036. `backend-verify` passed on `5b07ff67f7da80957b43490a6232c5c0b3c55ff3` in [run 52819182471](https://github.com/phucuwu/DM-HUST/actions/runs/52819182471/job/163502669688) on 2026-12-31 (Vietnam time). CI tests the merge of that commit into its base, `0efd79e7`. The commit contains `main` at `77791ec1`.

| Check | Result |
| --- | --- |
| Unit tests | 808 run, 0 failures, 0 errors, 0 skipped |
| Integration tests, production master changelog | 1395 run, 0 failures, 0 errors, 0 skipped |
| `AllocationRaceIT`, with `oneOfTwoAllocationsTakesTheLastBed` | 8 of 8 |
| `RealQueueAllocationIT`, with `aFailureAfterTheRealClaimPutsTheApplicationBackInItsPlace` | 16 of 16 |
| Step "Record F16 invoice and claim JUnit verdicts" | 57 test methods, all `pass` |
| Format, SpotBugs, strict trace validation and strict evidence | passed |
| `docker-unavailable`, `frontend-verify`, `image-smoke` | passed |

The two allocation methods are not printed by name; their classes ran completely with nothing skipped. All 25 F16 criteria are `implemented`, and strict evidence fails if one of them lacks a passing test.

`main` moved to `abf593cf` (PR #322) after that run. It was merged here, and only `registry.json` needed a merge by ID. PR #318 runs the full CI again on the combined code before it goes to `main`. PR #316 is not used for that, because its branch also carries the frontend work of PRs #325 to #327.
