# F15 implementation evidence

## Persisted posted-balance query candidate — 2026-12-10

Latest completed source2929609 passed all785 tests and all workflow gates in run48454836181; downloaded artifact16359291497 was inspected, including actual request replay/rollback/concurrency methods. import-commands-ci-evidence.json records exact SHA/methods. T174 is complete for the internal request-aware import slice. Earlier sections below are historical at their stated SHA, not the latest delivery state.

The new C-owned PostedBalanceQuery v1 reads authoritative immutable Finance invoice/line/adjustment/ledger facts. A page, full-filter totals, committed head and cursor validation share one SQL snapshot; reads take no locks or writes. Credits stay on their source invoice. Missing/inconsistent rows remain visible and suppress authoritative totals instead of becoming zero. Inclusive posting/revision cuts preserve late-correction history independently of the service month. Ordinary/report/reminder calls share the same basis and original due dates. Authorization remains the trusted consumer's entry responsibility; no permission grant, unavailable producer or HTTP adapter is fabricated.

Four actual unit RED cases preceded implementation. The first local full build passed units but SpotBugs correctly rejected an inlined large shared SQL string; the SQL now stays behind a method to avoid duplicated class constants, without suppression. The final local build passed382 unit/architecture cases and SpotBugs with zero findings; posted-balance-local-evidence.json records actual methods and hashes. Six real PostgreSQL scenarios still need CI evidence before T175 is checked. contracts/posted-balance-v1.md records exact semantics, limits, cursor preconditions and F15-IMP-BAL-01: mutable joined student-month identity could change historical invoice ownership; append-only Finance015 protects that identity and adds focused query indexes. Production master integration remains coordinated and unchanged.

This is a producer offer, not completed A/F16 consumer delivery, D final-charge clearance, HTTP/OpenAPI implementation or a claim that all independent C work is done. Still-owned work includes source correction/replacement, tariff amendments, issuance/adjustment commands, final-charge coverage and the corresponding command evidence. Whole original AC statuses and approval references stay unchanged.

## Replay-aware import commands — 2026-12-10

Manual sourceade307b now has actual776-test/all-gate CI proof in manual-ci-evidence.json (run48451640157, mergec430c1b40f1cddc46c9e2aa1e44761f19b7a9343, artifact16356757626). The500-row PostgreSQL scenario passed, together with the existing CSV, source-integrity, rollback, race and mandatory-transaction scenarios. T173 is complete for its internal slice; protected HTTP and full original import ACs remain incomplete.

ReadingImportCommands now composes real request persistence and source processing inside the caller's mandatory write transaction, with the request claim before meter guards. CSV/manual share a staging namespace while mode/source/parent/ordered row facts are bound in the canonical payload; acceptance binds the resource and expected revision. Exact decimal scale is normalized without floating point, and every length-prefixed UTF-8 field is SHA256-bound. Retries restore the original typed stage/acceptance snapshot and never run a second effect. Unknown/malformed snapshots fail rather than become success. Caller authorization is still required on every attempt; no A guard or HTTP status mapping is fabricated.

Four actual RED errors preceded implementation, then six unit methods passed. Final formatted source passed378 local unit/architecture cases and SpotBugs with zero findings. import-commands-local-evidence.json records source hashes and methods. Three added real PostgreSQL methods are compiled for lost-response/current-state replay plus payload/mode conflicts, failure after completed cache with rollback of all effects, and concurrent request retry. Runtime evidence awaits the next CI SHA; T174 stays unchecked. No schema/shared permission/config/frontend change is added. Exact private namespaces, codec and remaining entry review are in contracts/import-command-replay-v1.md.

Remaining owned work includes source correction/replacement, tariff amendments, issuance/adjustment commands, authoritative persisted balance/as-of/final-charge queries and their full command/HTTP handoff. Other Finance mutation request builders and A-protected entry integration remain separate; this import command slice is not whole-feature completion.

## Whole manual JSON source candidate — 2026-12-10

The CSV processor at5c8b4fd now has actual772-test/all-gate CI proof in csv-processor-ci-evidence.json (run48448596178, mergeed4d641a342d4721120b09f05dc8f4f5163661c0, artifact16356247042). All four actual PostgreSQL processor methods pass, including late rollback/rerun and concurrent imports. T172 is complete for the internal CSV orchestration slice; full public import ACs remain incomplete.

ManualReadingSourceValidation and stageManual now verify the whole retained JSON array against complete ordered typed input, reuse the CSV row/report rules and enforce1..500 rows. Duplicate fields, unknown/missing keys, non-string numeric coercion, inexact quantities/times, changed values/evidence, reordered observations and missing rows cannot produce an accepted subset. Source mode is explicit: CSV cannot be relabeled manual, and a JSON source cannot enter the CSV path without supplied rows. Acceptance reparses the entire retained JSON and uses the existing guarded transaction/canonical revision map.

Three actual RED errors preceded implementation. Final formatted source passed372 local unit/architecture cases and SpotBugs with zero findings. The strengthened three-method manual suite passed again with order/evidence counterexamples; manual-local-evidence.json records tested hashes and methods. The added real PostgreSQL case checks500 retained/submitted/accepted rows, one canonical reading, complete mapping and actual acceptor, plus rejected source-mode/subset attempts. It is compiled but runtime NOT TESTED until the next runner SHA; T173 stays unchecked. No frontend, shared config, source-lock, producer fake or new HTTP route is added. Exact unshipped evidence encoding and remaining consumer review are documented in contracts/manual-source-v1.md.

Root request/canonical payload orchestration, source correction/replacement, tariff amendments, issuance/adjustment commands and authoritative persisted balance/as-of/final-charge queries remain C work. Real A/D/F16 integration stays separate, rather than being substituted for that remaining owned implementation.

## CSV staging/acceptance orchestration — 2026-12-10

The request replay slice atc1aecdd now has actual766-test/all-gate CI proof in request-ci-evidence.json (run48443265428, tested merge341606bcb7a8962aa24a7bb8fa410251568669a7, artifact16354130375). All three RequestRepositoryIT rollback/concurrent replay/upgrade methods pass. T171 is complete for its persistence slice; entry-specific canonical hashing and protected HTTP remain separate.

ReadingImportProcessor now joins the caller's mandatory write transaction after real authorization and early request claim. It loads the complete actual CSV source, verifies metadata/bytes/digest, stages all diagnostics, acquires meter guards, validates fresh Finance facts and rereads the import after guard waits. Acceptance resolves every source row through canonical deduplication, records actual acceptor/time and stores an immutable complete acceptance map atomically. Finance014 pins exact canonical reading revisions so a later correction cannot redirect history, while Finance012's original staged reports stay unchanged. Legacy accepted sources are not backfilled with invented links.

Two actual behavioral RED cases preceded implementation, then the final formatted source passed369 unit/architecture cases and SpotBugs with zero findings. Initial static findings about retaining broad mutable write ports were addressed by retaining only the bound command capabilities used by this processor; no suppression or gate was changed. csv-processor-local-evidence.json records actual methods and tested hashes. Four real PostgreSQL scenarios are compiled for duplicate attribution, late rollback/rerun/conflict, concurrent different imports and missing/read-only caller transaction; their execution is pending the next CI SHA. T172 remains unchecked pending that proof. No HTTP/auth producer or production fake is added.

Remaining C work still includes manual JSON-source verification, command-specific request orchestration, source correction/replacement and tariff amendments, issuance/adjustment commands and persisted balance/as-of/final-charge queries. These are not relabeled as waiting for A/D/F16. Only the real producer/entry integration portions remain external dependencies.

## Completed snapshot CI and request replay slice — 2026-12-10

Run48441513845 at285a459 (merge37806872a61aec39cf4f61f0f8eb381c50d23683) passed all761 tests and every backend workflow gate. Downloaded artifact16352981055 includes all three real ReadingSnapshotRepositoryIT methods: verified rollover/digest mismatch, known absence vs failed producer/latest anchors, and waiting validator after concurrent commit. snapshot-ci-evidence.json records exact methods; T170 is complete for this internal slice. Full import workflow and protected authorization remain incomplete.

RequestWriteRepository now claims replay identity at the existing finance_request tier, returns the original object on identical payload and fails changed payload. Completion shares the effect transaction; append-only Finance013 prevents an unfinished claim from committing, protects completed output/metadata and retains replay rows. Two actual behavioral RED failures preceded implementation, followed by367 unit/architecture tests and zero-finding SpotBugs. request-local-evidence.json identifies tested source. RequestRepositoryIT adds real rollback/race/upgrade scenarios, pending the runner for this new SHA. No transient stub, fake issuer, receipt, authorization adapter or endpoint is committed. Command-specific canonical payload building and actual workflows remain C work, while A-protected HTTP integration remains separate.

## Current snapshot/proof work and verified CI — 2026-12-10

Run48348513257 at branch8f09762 (tested merge3416c6c8d9bbde7f62af4f47d30d92639338ee70) completed all gates successfully: backend-tests, image-smoke, docker-unavailable and backend-verify. Downloaded JUnit artifact16306083522 contains754 tests, zero failures/errors/skips. The actual ReadingBatchPolicyTest, MeterReadingPolicyTest and RoomUtilityChargeTest methods are recorded in semantic-ci-evidence.json. T168/T169 are complete for their owned policy slices. The earlier image-CVE failure below is historical at its stated SHA, not the current result.

Current C work adds an actual Finance-only snapshot reader and strict private v1 rollover proof decoding. The reader loads exact assignments with competing intervals, accepted neighbors/latest readings and retained evidence with verified size/digest; successful empty history differs from a failed producer. The caller must hold all relevant meter guards in its own command transaction. Evidence queries use a fetch-size-one transactional cursor managed by Spring JDBC. The reader reuses Finance002's existing indexes; a proposed duplicate index migration was removed before publication. No applied changeset or production master is edited.

Decoder tests first produced two real RED errors before implementation. The decoder rejects ambiguous JSON/CSV, duplicate keys, wrong purpose, missing or inexact actual observations, unknown modulus and unsupported cycle counts. Shared lexical parsing preserves existing reading error codes. New PostgreSQL tests cover real rollover inputs, digest mismatch, known empty history, query failure propagation and a validator waiting on another transaction's meter guard. Formatted source passed365 local unit/architecture cases and SpotBugs with zero findings; snapshot-local-evidence.json records source hashes and actual methods. Their PostgreSQL CI execution is still pending; T170 remains open until actual evidence exists. Full source acceptance/idempotency and protected HTTP are separate incomplete tasks.

Latest read-only upstream check: origin/main bbc8c84b1fb6b2c5c091ecd2b48c511e14789024, after PR68 reverted the Dec10 feature merges. The tree does not contain ActorAuthorizationGuard, ResidencyFacts/EffectiveHousing implementations or ReceiptPosting. New upstream deployment/schema edits are not silently merged into this C-owned change. No other-owner approval or producer delivery is inferred from historical merge commits.

## Semantic source checks and full rollover correction

Import runner48342242675 at e76a63e passed all746 JUnit methods. The inspected artifact16304204956 includes all three ImportRepositoryIT bodies, both import domain methods and complete-row diagnostics. The backend-tests job passed OpenAPI, SpotBugs and dependency scan. import-ci-evidence.json records branch/merge SHAs and actual methods. T166/T167's owned persistence slices are complete at this revision; the shared image CVE remains a separate failed gate.

ReadingBatchPolicy now validates the whole supplied source against explicit verified Finance facts before acceptance. It distinguishes known first baseline from incomplete history, supports the old meter's final observation exactly at a replacement boundary, checks meter/unit/precision/future/register/evidence/assignment facts, counts identical canonical/file duplicates and holds conflicts or ordinary backdated input for review. Any failing row withholds every new canonical reading and computed segment. Successful segments retain actual observations and exact quantity in stable meter/time order.

Rollover proof must match its retained reference, meter, both observations and configured limit. The consumption helper previously ignored proof when closing exceeded opening. A real regression test failed expected110/actual10 for opening10/closing20/limit100 with a verified full cycle. The helper now applies the documented cycle first; the ordinary no-rollover difference stays unchanged. RoomUtilityChargeTest also exercises this through the normal room calculation. Six new semantic cases and the existing reading/room tests total15 targeted passing methods. Full source loading/structured evidence decoding/coordinator and protected HTTP remain separate unfinished work.

The formatted semantic source snapshot ran361 unit/architecture cases with zero failures/errors/skips and passed SpotBugs. The initial isolated attempt stopped on a Javadoc format difference before tests; formatter was applied before the successful repeated run. Strict trace validation passes. The new policy/rollover revision still needs its own CI evidence before T168/T169 are checked.

## Full-source diagnostics and import persistence

Runner48340178467 at04b44d6 reached the three new ImportRepositoryIT methods but all failed in fixture creation: STAFF user_account requires full_name under the existing identity CHECK. The test actors now include a synthetic full name. No product identity rule or schema was changed. Artifact16304345893 records the actual failure; it does not prove the import bodies executed.

ReadingImportValidation now retains one metadata report for every parsed data row, including valid rows preceding an invalid last row. The parser preserves separate diagnostic rows/count while its accepted rows stay empty for invalid source. Duplicate/conflict validation still runs over diagnostic valid rows; ready=false always returns zero unique accepted readings. The source report test first failed because reports were unimplemented, then all13 targeted parser/validation/import-domain methods passed.

ReadingImport is an immutable source/report snapshot with a guarded acceptance transition. C-owned ImportReadRepository/ImportWriteRepository persist complete reports and compare the source digest to retained evidence. Resubmissions need a changed digest and retain parent identity. Finance012 records the actual acceptor and protects invalid/accepted reports. ReadingWriteRepository can link new canonical readings to their original import while preserving the legacy constructor and original attribution on duplicates.

ImportRepositoryIT compiles with three PostgreSQL cases for immutable rejected source/resubmission, canonical reading/history/acceptance rollback together, and upgrade of accepted legacy imports with unknown acceptor preserved. Runtime evidence for these new methods is pending. A complete semantic import coordinator and real HTTP/actor authorization remain open; this persistence slice does not mark those workflows complete.

The previous feed revision00af864 has actual backend evidence in feed-ci-evidence.json:740 tests with zero failures/errors/skips. Its backend-tests job completed through OpenAPI and dependency scan. The separate base-image CVE still fails the image job.

The import source snapshot passed353 unit/architecture cases with zero failures/errors/skips. Initial SpotBugs reported two EI_EXPOSE_REP2 findings for retained ObjectMapper references. The adapters now retain derived ObjectReader/ObjectWriter instances, and the repeated test/SpotBugs run passed without an exclusion or configuration change. Strict trace validation passes. The new ImportRepositoryIT methods still require CI PostgreSQL execution.

## Committed outcome feed producer

Actual JUnit artifact16298647865 from runner48330766537 at head a79185d contains736 tests with zero failures, errors or skips. InvoiceSchemaIT, all six then-current ChargeHistorySchemaIT methods, the sorted guard test and all three publication unit methods passed. The inspected method list is retained in publication-ci-evidence.json with both branch and tested merge SHAs. This completes the C-owned T153/T159–T164 slices at that revision. The new feed assertions and T165 still need their own runner evidence. The overall CI retains the separate base-image CVE failure.

FinancialOutcomeFeed and FinanceReadinessChangeFeed now have C-owned declarations, immutable event/page records and persistence adapters. The repository reads fence plus page in one READ COMMITTED SQL snapshot and takes no row/advisory locks or transaction callbacks. It keeps the last delivered cursor, separates NOTICE/READINESS, rejects future cursors and invalid limits, and fails on missing/inconsistent committed entries. A/D actual consumer integration remains separate.

OutcomeFeedReadRepositoryAdapterTest first ran1 case with1 assertion failure from the temporarily unimplemented query. After implementation the case passed. Two mapping tests were added and all3 methods pass in actual Surefire XML. The PostgreSQL tests add pagination, source-gap/read-only caller checks and reading the previous committed empty stream while a writer holds the fence. They are compiled; runtime evidence for the new feed methods is pending. No failing scaffold is retained.

The isolated feed source snapshot ran350 unit/architecture tests with zero failures, errors or skips and passed SpotBugs. Strict trace validation also passed. This covers the current C code and unit mappings. It does not substitute for the new feed PostgreSQL methods.

## Finance charge/publication continuation

Commit fabc95d adds the remaining prefix tables Finance008–010 and four ChargeHistorySchemaIT methods. Runner48329183259 is verifying this schema. The production master still requires coordinated wiring. Data-model refinements and the exact source/constraint counterexamples are recorded in schema-recheck.md. No whole workflow status is advanced from a schema test.

The next C-owned publication writer uses the existing singleton fence after the caller's earlier guards, assigns one logical revision and microsecond posting time, writes ledger entries and durable metadata-only outcomes, then advances the two independent stream counters in the same caller transaction. A clock moving backwards preserves the last posting time. Missing/read-only transactions fail before SQL. The caller still verifies actors, source identities and amount semantics, performs request idempotency and owns the complete command transaction.

Two added PostgreSQL methods assert rollback of ledger/outcomes/counters together, duplicate-source failure, distinct NOTICE/READINESS positions, and a real lock wait between concurrent publishers followed by positions1/2 without a gap. All new tests compile and strict trace validation passes. Runtime evidence remains pending until the runner artifact is inspected.

An isolated source snapshot passed344 existing unit/architecture tests and SpotBugs. Three additional PublicationWriteRepositoryAdapterTest methods then passed locally: signed receipt/reversal effects and money bounds, missing caller transaction, and read-only caller transaction. Actual Surefire XML records3 tests/0 failures/errors/skips. Finance011 adds the same sign invariant at the DB boundary without changing an earlier changeset. The strengthened PostgreSQL ledger test checks invalid original sign as well. This local evidence is separate from the pending PostgreSQL schema/publication tests.

## Current continuation at 82e3b47

Runner48326030887 artifact16297359272 ran726 cases, zero errors/skips and one failure. All four MeterAssignmentRepositoryIT methods and all three historical rent reader methods passed. The new NOWAIT guard test observed the expected PostgreSQL lock refusal SQLSTATE55P03, but Spring wrapped it in UncategorizedSQLException rather than the asserted CannotAcquireLockException. The test now checks the actual root SQLException/SQLSTATE55P03. This preserves the lock assertion. The same run's image scan also failed on base-image libc-bin CVE-2026-136270 (HIGH, installed2.43-2ubuntu2.7/fixed2.43-2ubuntu2.8), recorded in PR62 for lead coordination.

Committed and pushed the Finance snapshot declarations and historical rent reader in 90bc182. The reader checks complete coverage, expected revisions, foreign student/room results, unknown residency states, missing rent and overlapping effective prices. The midnight rate-change case uses the price immediately before the end-of-day boundary. Real D snapshot adapters and authenticated entry points remain integration dependencies.

Committed and pushed canonical reading persistence in 82e3b47. The caller supplies previously verified readings in one transaction. The repository locks the complete meter set in PostgreSQL UUID order, appends a canonical projection and immutable revision, reuses identical accepted observations and rejects conflicting observations. This repository does not itself validate assignment/evidence access, record an accepted import or authorize a Finance operation. The PostgreSQL test covers a valid earlier row followed by a conflicting row and verifies transaction rollback.

The added guard test requests high/low UUIDs in reverse order, waits on a held high UUID and uses NOWAIT on the low UUID to prove it was acquired first. Current runner 48326030887 executes these new PostgreSQL cases. Its result is pending.

The isolated local clone ran 344 unit tests with zero failures/errors/skips and passed SpotBugs. Isolation avoids competing IDE compilation into the working tree's target directory. Actual XML from prior successful runner 48216298198, artifact 16244330913, contains 721 tests with zero failures/errors/skips, including all three MeterAssignmentRepositoryIT methods then present. Its source head is a87ff08 and its tested PR merge SHA is ed0821d116ad7303d123c8524c9f027c878dda9d.

Independent work remains. T154 still needs complete staged import persistence/acceptance and source-correction commands. T017–T026 still need month-result, invoice/lines, adjustments, ledger/outcome/reference persistence and their schema/rollback/concurrency proof. C can build these owned internals before the real A/D/F16 integration. These omissions are implementation backlog and must not be relabeled as waiting for other owners. The existing draft PR62 remains the delivery PR while these tasks continue.

## Room utility calculation and prior CI verification

The F15 PostgreSQL runner at head `5f23cbf` completed successfully ([run 48213929376](https://github.com/phucuwu/DM-HUST/actions/runs/48213929376)). JUnit artifact 16241993013 records 715 tests with zero failures, errors or skips. It includes both guard transaction tests, both guard PostgreSQL tests, meter insert/read/rollback/uniqueness, and all three file-validation cases.

RoomUtilityCharge now calculates from supplied assignment revisions, accepted observations and monthly tariffs. The February replacement test first observed 0 VND instead of 1 VND when rounding two exact segment charges separately. All three RoomUtilityChargeTest methods then passed after accumulating exact charges through the month. PostgreSQL input selection, authorization and issuance require separate evidence.

## History schema and private evidence — continuation

CI run48104551191 at head93296d7 executed707 cases with three expected RED failures in MeteringHistorySchemaIT because the history tables did not exist;0 errors/skips. Actual XML is summarized in history-red-ci-evidence.json. Finance changesets002–005 now add assignment, import, reading and tariff tables, owner-scoped deferred current-revision foreign keys, immutable history triggers and an append-only normalized-identity widening. The committed prefix is being checked in runner run48107604061; no PostgreSQL GREEN is claimed until its JUnit is inspected. Production master is still coordinated separately.

Additional FinanceEvidence domain value and focused read/write repositories store bounded UTF-8 content with a server-computed SHA-256 and defensive copies. The write adapter requires caller's existing read-write transaction; repository tests use synthetic PostgreSQL actors and do not imply HTTP authorization or an implemented upload endpoint.335 local unit tests and SpotBugs pass. Actual CI for these additional repository tests is pending.

## Latest runner result and next history RED

At headf9ffd05 (merge d4f523d5), runner48102088833 artifact16184889230 contains699JUnit cases,0failures/0errors/0skips. Schema and guard tests passed against PostgreSQL; T152 is complete. The overall job failed later on one new EI_EXPOSE_REP2 warning for the guard's concrete JDBC dependency. Fixed by depending on NamedParameterJdbcOperations, matching existing identity code;333 local unit cases and SpotBugs now PASS with no exclusion/config change. Complete CI is still not claimed green until that revision runs.

Added Meter identity/temporal cardinality and UtilityTariff domain logic:5test cases actually RED then GREEN. New MeteringHistorySchemaIT is deliberately pushed before002..005 so the runner first proves missing-table RED for history ownership/deferred pointers, immutable history and initial tariff without a fake correction. T154 remains incomplete; no absent schema is counted as a working producer.

## Current independent work and runner PostgreSQL

The user selects PostgreSQL on the existing runner and directs all independent C work to continue. Draft PR62 (https://github.com/phucuwu/DM-HUST/pull/62) now triggers the unchanged backend workflow; no CI configuration or production master was edited. Local Docker availability is no longer the prerequisite for executing Finance PostgreSQL proof.

Schema RED is real: head3e972ce, PR merge4e9c4dcd, backend run48099355038/artifact16185833132.688 JUnit cases, only2 expected MeterSchemaIT assertions fail because Finance tables are absent;0errors/0skipped. Artifact XML was downloaded and inspected. See schema-red-ci-evidence.json and schema-recheck.md. The earlier baseline run was cancelled by the next push, not recorded as green.

Implemented next: new Finance-owned support/meter prefix migrations (43one-change changesets), FinanceBillingGuard v1 plus a real ordered PostgreSQL upsert adapter, and bounded UTF8/RFC4180 source parsing. The guard refuses missing/read-only caller transactions; it never creates its own transaction or calls D/source rows. Parser rejects the entire source on any invalid record, preserves observation/evidence and zero-based logical indices; it does not authorize evidence or accept readings into the DB. Corrected the pre-existing conflict-row policy from1-based to the contract's0-based index.

Local328 unit tests PASS with0failures/errors/skips, including7 parser tests and2 mandatory-transaction guard tests. Real schema GREEN and guard wait/rollback tests are sent to CI next; they are not yet claimed passed. T152/T153 remain unchecked until their runner evidence exists. Production-master wiring and protected HTTP still depend on the shared integration; no missing producer or authorization capability is replaced by a fake.

## Authorization and execution cut

Real user authorization: [implementation-authorization.md](implementation-authorization.md), `## Actual user decision`. This authorizes C work despite the earlier gate/checklist report; no lead/A/D signature is inferred. Domain policies run independently of missing adapters, while original integration-sized T001–T142 remain incomplete. AC statuses are not promoted to implemented from local tests.

## First completed code step: nights, rent and utility allocation

T144/T145/T146: actual RED run12tests (1failure,11errors from transient unimplemented APIs), then actual GREEN12tests/0failure/0error/0skip using JDK21 and Maven Surefire. XML was inspected and summarized in domain-red-evidence.json/domain-green-evidence.json; transient failure-only implementations are not committed. Source hashes identify the tested policies. Maven initially failed before running tests because a launcher dependency could not be written under sandbox; the elevated retry downloaded it and ran real JUnit. That environment failure is not counted as RED.

Implemented BillableNightPolicy (Vietnam day-ending left-limit, transfers, same-day/Allocated/no-show zero, held-place nights, overlap rejection), ExactMoney (exact rational apportionment), UtilitySharePolicy (all-resident denominator, half-up room total, unsigned account UUID tie, zero-night deferred amount). Immutable results and no binary floating point. Rent accepts supplied effective segments; it does not supply historical housing facts or check generated obligations.

Registered5 actual Java symbols and12 real method-level tagged tests. Existing registry entries/statuses preserved. Strict trace validation PASS and diff whitespace PASS. No new endpoint, migration, Spring bean, frontend artifact, external adapter or fake producer. Whole-feature PostgreSQL/HTTP/race/CI evidence still absent. Additional policies and broader checks follow in the next code step.


## Second completed code step: readings, calendar, balance and readiness

T147/T148:14 actual RED tests (4failures/10errors before implementation), then14 GREEN; four concrete policies now handle reading identity dedup/conflict/rollover evidence, injected issuance/due calendar, immutable event reconciliation and debt/credit/completeness. PostedBalancePolicy is a calculator over verified postings supplied by its caller, not an authoritative persisted query or receipt producer. FinancialReadinessPolicy only evaluates financial completeness; it cannot finalize D clearance or supply a current stay revision. MeterReadingPolicy validates supplied rows, not CSV parsing/storage or complete import acceptance. These limitations are why original integration ACs/tasks remain unimplemented.

Clean `mvnw.cmd -B clean verify`:319 unit tests PASS (including26 Finance methods and architecture/Sprint1 regressions);357 integration tests executed,0failures/352errors/0skipped. ApplicationContextIT XML root cause: `Could not find a valid Docker environment`. Five integration test cases did not error; this is not a PostgreSQL/HTTP PASS. Failsafe stopped verify before its later SpotBugs gate. Separate `mvnw.cmd -B spotbugs:check` PASS with0bugs/0errors/0warnings; this diagnostic does not turn full verify green. After correcting method BR tags/TRACE link granularity, all unit tests were re-run; actual final XML totals are in ledger-green-evidence.json. No exclusions, skipped gates, shared CI changes or fakes were used.

Current registry links point to real source symbols and method-level tags. The actual user approval_ref is recorded; no external approval is invented. Local build evidence does not promote an AC to implemented. source-lock and existing frontend content remain unchanged. No HTTP endpoint/OpenAPI consumer contract or database schema has been changed by these domain-only commits.

## Remaining executable dependencies (not another approval request)

- A real Docker/Testcontainers environment is needed for the existing PostgreSQL suites and any Finance migration/transaction/race proof. No passing DB test can be reported on this host today.
- The adopted main lacks the Finance Operation catalog/shared retry and the fresh ActorAuthorizationGuard required by P08. C must not directly alter A's shared permission/identity implementation or introduce a default grant/duplicate helper. No protected Finance HTTP slice can be called operational until those real capabilities are integrated.
- D residency/stay and historical housing adapters, with the agreed write guard protocol, are required for actual billed-period facts; current housing/residency design text is not delivery. C cannot replace them with invented values or query their private tables.
- Actual F16 posting lifecycle and A/D consumers remain needed for end-to-end payments/report/clearance; the policies above are not producer/consumer integration. Shared migration-master/schema integration still needs the coordinated owner change. None of those paths is marked complete.

Keep the branch reviewable and continue from these dependencies when real capabilities are present. Full S2-F15 is PARTIAL, not completed by26 passing policy tests. The canonical CI/JUnit evidence for an actual implementation SHA is still required.
