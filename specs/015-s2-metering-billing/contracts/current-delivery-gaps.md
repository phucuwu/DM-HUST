# Current delivery gaps — reconciliation 2026-12-13

This inventory distinguishes unfinished C work from missing producer delivery. It does not approve contracts or change AC lifecycle statuses.

| Work | Current evidence | Next action / owner |
| --- | --- | --- |
| Authoritative source admission before original issuance | Committed ManageBillingIssueHandler and ManageBillingPrepareHandler accept identities only and require guarded server calculation; their PostgreSQL preparation-to-issue path is tested. The old untracked ManageBillingBatchHandler accepting client totals/complete is excluded. `ReadMonthlyRentHandler` calls `ResidencyFactsPort` and `EffectiveHousingFactsPort`; no production implementation of either port exists in the current tree. | C must build admitted calculation and fresh revision checks under the agreed guards. D and the housing contract owner must deliver reviewed real snapshots before runtime integration; do not accept client totals as authoritative or wire default adapters. |
| Whole-room utility calculation and resident allocation | Pure policies exist; the draft issuance command does not derive its lines from verified monthly readings, tariff segments and complete occupancy. | C owns calculation orchestration and source checks; actual occupancy snapshot delivery depends on D. This is unfinished C work as well as an integration dependency. |
| Replacement command | Retained evidence decoder is committed; compound command and tests remain worktree drafts. | C must prove protected-result effects, lock ordering, current revisions, boundary-reading conflicts, rollback and concurrent commands before committing the full workflow. |
| Linked corrections and adjustments | Draft application handlers remain untracked. Focused persistence and policies already exist. | C must connect actual source correction to affected charges and preserve original invoices, due dates and historical cuts. F16 receipt integration remains a separate dependency. |
| HTTP delivery | A disabled-by-default meter directory/detail HTTP candidate now has actual cookie/session/role, CORS, CSRF and OpenAPI tests. Other proposed Finance routes remain unfinished. Identity permission contracts exist, but actual cookie/CSRF, row scope and error mapping have not been proven for Finance routes. | C owns controllers and HTTP tests for reviewed contracts; consumer review remains required before exposing unreviewed contracts. |
| PostgreSQL and global CI evidence | GitHub backend runs49070262886 at752aebcc and49071269879 at8a43b7ec passed all global gates; 581 integration cases, zero failures/errors and one unchanged upstream skip. Each SHA passed all four GitHub checks. | Billing-capacity blocker is resolved for these runs. Later commits need their own CI; no automatic whole-AC promotion. |
| Production Finance schema activation | `backend/src/main/resources/db/changelog/db.changelog-master.xml` currently includes platform, identity, student, housing, application and accommodation; it does not include Finance. Finance integration fixtures apply the owned prefix explicitly. | Lead coordinates the shared master include order and migration review. C supplies Finance changesets and fresh/upgrade proof; do not expose a route that assumes nonexistent production tables or change the shared master without coordination. |

The replay fingerprint draft now includes invoice reference and complete line content, with local regression checks for changed reference and changed exact basis at unchanged total. This improves replay correctness but does not resolve source admission and is not a shipped issuance endpoint.

## Subsequent independent deliveries

`9acaa85d` supplies an internal adjustment command over caller-admitted corrected targets; source recomputation is still pending. `a661e636` protects reopen chronology with an independent PostgreSQL regression. `85b9e7d6` / `3436b4d2` compose exact monthly room utility and night shares; full-room discovery remains a producer gap documented in monthly-room-utility.md. `214427ea` supplies the default UUID-ordered internal meter page and actual PostgreSQL tests, not the full proposed HTTP directory. Docker local is now operational. Full backend execution completed 583 integration tests without failures/errors, with one unchanged upstream accommodation skip, then failed a draft SpotBugs condition subsequently fixed and verified by focused Maven BUILD SUCCESS. These facts supersede earlier statements that no local PostgreSQL execution was possible; they do not close HTTP/source-delivery/CI lifecycle gates.


## Current independent read delivery

Commits3547528b/aa2798aa/32ad4f4b provide current assignment pages and guarded detail/history reads. Commitd9bdd2bc adds guarded reading/import/tariff/month-result/adjustment history queries; focused local tests and SpotBugs pass, exact CI is running. The internal adjustment PostgreSQL scenario is now isolated from all draft batch/receipt/readiness adapters and passes locally. These supersede earlier statements that all application readers or all adjustment command tests remain untracked. Source correction orchestration, protected replacement, admitted original issuance and HTTP delivery are still unfinished C work; they must not be relabeled as A/D/F16-only blockers.


## Persisted room-source calculation candidate

RoomUtilitySourceReadRepositoryAdapter and ReadRoomUtilityHandler now read actual C-owned assignment/reading/tariff/evidence sources in one statement and calculate the room total with retained revision IDs. Seven local PostgreSQL cases, two new application unit cases and existing architecture checks pass; SpotBugs0. This closes the absent persisted room-charge reader portion once its own committed-SHA CI is verified. Full-room residency discovery and allocation, aggregate student source admission, protected correction/replacement effects and original issuance remain separate. The reader is a current source snapshot, not a historical financial as-of query or a write-freshness guarantee.


## Guarded issuer candidate after the persisted source reader

ManageBillingIssueHandler now accepts request identities only and requires MonthlyChargeAdmission rather than accepting totals/lines/complete flags from a request. Exact source/charge fingerprints, source recheck after whole-scope admission, atomic issuer replay and source outcomes are independently tested. The adapter publishes invoice and readiness metadata at the same ledger cut. The old untracked ManageBillingBatchHandler remains excluded; it is not the new production input contract. MonthlyChargeAdmission has no real implementation or successful default: a complete stable room roster, full contributor guard protocol and actual housing/residency facts remain required. Committed server preparation now generates matching server fingerprints; both preparation and issuance still require the missing real guarded source calculator. Public HTTP and lead-coordinated migration activation are still pending. Fetched origin/main94599121 introduces student supporting-evidence changes, not the missing residency/housing adapters; no other-owner sources or source-lock were edited/merged by this slice.


## Current independent preparation and meter-read candidates

PR87 at8c5cc9ec and PR88 atcdad1ee5 each passed all4 actual GitHub checks. T214/T215/T216 close their explicitly bounded internal C component scopes, not whole workflow ACs. The meter-read HTTP candidate supplies GET list/detail behind an off-by-default feature property; its source/report hashes and runtime activation limits are in meter-read-http-local-evidence.json and meter-read-http-candidate.md. It consumes real Identity producers and real Finance PostgreSQL tables in tests, with no fake debt or residency. This is not completion of all C work: other HTTP writes/reads, protected source-change orchestration and correction-to-recalculated-charge integration remain unfinished. Runtime calculation additionally requires D full-room roster/stability/residency and housing facts; A downstream delivery, F16 receipt integration and shared production migration activation remain their own handoffs.


## Meter catalog create candidate

The previously read-only opt-in catalog now also has POST meter creation using real authorization, the existing canonical request protocol and one actual database transaction. Nine actual HTTP methods pass for GET+POST, including duplicate races and PostgreSQL-trigger failure/rollback/retry. The concrete duplicate-identity409 and legacy feature-switch activation scope are described in meter-create-http-candidate.md. All production activation/consumer gates remain. This closes another independent C implementation slice, not the remaining meter assignment/import/tariff/billing HTTP or source-recalculation workflows.


## Offered assignment read candidate

The catalog candidate adds only the already-offered GET meter/{id}/assignments path, with all three exact offered sorts, permission-before-transport-validation and one-statement current revision/count consistency. Thirteen actual HTTP methods plus nine assignment PostgreSQL regressions passed; the final seven assignment/OpenAPI methods and SpotBugs passed after removing printf-style SQL formatting. All3 catalog/preparation parent slices throughbf845a65 have actual4/4 CI proof. The unrelated remainingForReplacement draft stays excluded from the staged query files; see projection hashes and clean-CI caveat in meter-assignment-http-local-evidence.json. No D residency/assignment state is changed, and other C source/HTTP workflows are still unfinished.


## Private evidence HTTP candidate and baseline synchronization

POST evidence plus metadata/content GET now use real C storage and real Identity, bounded UTF-8/private bytes, fresh final authorization, exact replay, actual concurrent duplicates and storage rollback/retry. Metadata/download verify retained integrity; file claims remain unaccepted until the separate metering/import workflow. This is independent of A ProfileEvidence and D/F16 facts. Feature switch remains off until reviewed activation. Eight actual HTTP methods and supporting authorization/IO regressions pass locally; new-SHA CI remains pending. PR62 main conflict was only registry: merge b2a535a3 preserves all reviewed main records and C deltas. Normal parent merges propagate to87/fa38dbc0,88/81862937,89/5c2ea5f4,90/e1edc5fe,91/a3818517, with strict validation at each step.62 and88 passed4/4; failed jobs on other synchronized SHAs were traced to Maven download setup/image dependency failures and rerun unchanged. No shared gate/source-lock/BA/frontend change was made.


## Stored import diagnostic HTTP candidate

The offered summary/rows GET now reads actual C persisted outcomes with real Identity scope, full-report counters despite the100-row preview, and bounded stable ordinal pages. New HTTP4, real producer8 and default OpenAPI4 pass along with36 unit/architecture and SpotBugs0. These GETs do not accept imports or substitute for whole-file validation. Evidence PR92/f7d8cdcb has actual4/4 CI proof; this next candidate still needs its own SHA checks and reviewed activation. Other C read/write/source orchestration work remains open; no frontend or unavailable producer is implemented here.


## Whole-source staging HTTP candidate and actual parent CI

PR93/83246835 passed all4 actual GitHub checks and is Ready for Review. Parent assignment65203044 and private evidence81db3531 also passed4/4; the positive-limit fixcf5db765 and HTTP441d996a passed4/4, superseding their earlier pending statements. No original AC status/approval changes follow from these component results.

The next C candidate connects POST source staging and linked resubmission to the existing actual processor, retained file integrity, request identity and real Finance role/account guards. It covers whole-file CSV and exact manual-source matching, preserves immutable parents and never inserts accepted readings. Its PostgreSQL/HTTP race/rollback/OpenAPI evidence is recorded separately in import-stage-http-local-evidence.json. Acceptance, protected source replacement/correction effects, other Finance HTTP routes and admitted charge-source orchestration remain unfinished C work. Missing real D roster/residency/housing and A/F16 consumer integration remain separate producer/consumer handoffs, not excuses for the remaining C code.


## Tariff read HTTP candidate

The offered directory/detail/history GET set now has actual cookie/Finance scope, one-statement filtered page/count/current integrity, all offered sorts and real immutable history. Local36 unit/architecture and17 PostgreSQL methods passed, SpotBugs0; new-SHA CI remains pending. F15-TR-01 records the unshipped draft representation gap for cancellation versus zero and paged empty history, with explicit proposed schema/migration and pending lead/consumer activation review. No source rule or approval is invented. Tariff writes, protected source-change orchestration and the other unfinished C routes remain open; missing source producers and A/D/F16 consumer delivery remain separate dependencies.


## JSON transport hardening and refreshed upstream, 2026-12-14

PR94 at03776867 passed all4 checks, but its material review4904007343 prevents readiness until fixed. Its own generated-stream regression plus sibling catalog regression require denial before any body read and max+1 byte consumption for actual chunked input, with no effects. Existing preflight and fresh mutation guards now bracket bounded5MiB UTF-8 IO outside the write transaction. Local39 unit/architecture methods and SpotBugs0 passed; local Docker was absent so actual new-SHA HTTP/PostgreSQL remains CI-only pending, not skipped or inferred. The same catalog defect was found in merged PR90 and addressed in this candidate. PR96/9cd7432d contains the independently verified tariff reads; the body fix must propagate there.

Fetched actual origin/main5ad6701a includes merged earlier Finance slices and S2-F14/Google work. No new accommodation/housing published producer contract changed in that diff; existing Finance source ports remain offers, not real D roster/residency or housing adapter delivery. No other-owner files or source-lock were edited. This refresh does not close the outstanding producer admission, consumer review or C protected source-change workflows.


## Verified security and tariff components; new reading pair pending

Actual #94/0e094aa7 and #96/e0fce6db passed all4 checks with no conflict and moved Ready for Review after source/log verification. finance-http-ci-evidence-20261214.json records suite counts, exact-source manifests and raw-XML retrieval limits. FinanceActorGuard(T202), private evidence(T220), staging(T224), tariff reads(T225) and bounded JSON(T226) now have bounded component proof, not whole original AC approval. One unchanged accommodation skip is reported for lead awareness; no Finance skip or bypass.

The offered reading collection/history pair now has a complete retained-origin projection, exact value/time/version and reason/previous-source metadata.38 local unit/architecture methods and SpotBugs0 passed; five actual PostgreSQL HTTP tests require new-SHA CI. Default disabled and consumer/schema activation remain gated. Source correction writes/protected replacement, admitted full-room charge calculation and other unfinished C routes remain open. Actual Identity producer is available and consumed; it is not a blanket A blocker. Real D full-room/residency/housing source stability and A/F16 downstream integration remain their own dependencies, not inferred delivery.


## Main integration topology repair, 2026-12-14

Closed/merged feature-parent PRs had not established main delivery: main5ad6701a has no Finance API tree and does not contain the known assignment/evidence/import-read heads. #94 is now the main-targeted integration root, with #96/#97 kept as focused children. Current main merged normally; only registry needed conflict resolution, preserving upstream records plus owned C deltas. Against main, product changes remain exclusively owned Finance/feature015/registry files; no frontend/source-lock delta. See pr-integration-topology.md for exact observations, closed component review map and future retarget protocol. Prior green heads and Ready states are historical; all changed integration heads need fresh CI before readiness. No source approval or missing producer is inferred.


## Main-integrated CI proof, 2026-12-14

#94/ce87799d, #96/07251155 and #97/d24d74a6 passed all4 checks with no conflict and are Ready for Review on the repaired main-targeted topology. New reading PostgreSQL HTTP5 and reader2 passed in actual job151383551696; reading-read-ci-evidence-20261214.json records the exact-source manifests, totals and raw-XML availability limit. One unchanged accommodation skip is reported, no Finance skip. The first reading job failed Maven download before tests; same-SHA retry succeeded without changing workflow.

Initial utility-tariff creation HTTP is the next independent C candidate, using existing real assignment/request/meter guards and injected Vietnam clock. Future/historical amendment orchestration, protected replacement/corrections, complete guarded source calculation and other C endpoints remain separate unfinished work; none is marked complete from this new POST. git grep on current main confirms ResidencyFactsPort/EffectiveHousingFactsPort only occur in Finance interfaces/consumer, with no actual housing/accommodation implementation. Identity is already available and verified, not a blanket A dependency. Production/consumer/schema activation and original AC lifecycles remain unchanged.


## Initial tariff creation candidate

The offered initial tariff POST now wraps the existing actual schedule command with bounded preflight/IO/fresh write authorization, strict exact DTO fields, declared409 classifications, actual assignment revision and existing calendar protection.35 local unit/architecture tests and SpotBugs0 passed; six real PostgreSQL HTTP cases compile and require new-SHA CI, including opposite Finance actors/natural uniqueness, atomic storage rollback/retry and a deterministic Vietnam month boundary. The earlier read TC ID is retained with its actual combined GET+POST OpenAPI assertion. No amendment/historical correction route or unavailable source success is published. Global audit/notice/report delivery and protected source orchestration are still separate work/dependencies, not inferred from append-only tariff actor/history data.


## Existing-task reference foundation and result-read CI - 2026-12-14

PR101/038b2973 passed all4 actual checks with no conflict/finding and moved Ready for Review. This is only the offered persisted result detail/history pair from T139, not a real admitted source calculator or runtime issue endpoint. Exact backend suite log retrieval remains in progress; no downloaded per-method XML claim.

The existing planned T026 financial-reference relation and T139 POST are now implemented as a default-off candidate using actual C publication cut, immutable scope/time row and atomic request replay. Six real PostgreSQL HTTP methods and three schema/upgrade methods compile;34 unit/architecture tests and final SpotBugs0 pass. Context binding/shared-lock reconciliation remain explicit activation proposals, not fabricated consumer acceptance. Actual new-SHA CI is still required. Reference creation performs no financial posting or other-owner write and no consumer-side reference insertion. Retention/disposal and shared migration master activation remain separately reviewed; no new complete AC is claimed.

This removes a concrete C-owned schema/API prerequisite for later invoice/adjustment reads, but those routes, protected replacement/correction and admitted full-room computation remain unfinished C work. Missing D/housing real stable facts and A/F16 consumer integration remain separate genuine dependencies, not a reason to stop the remaining independent C implementation.

F15-REF-03 corrects the prior schema inventory: Finance010 already owns the reference table/PK/check/trigger. Initial018 duplicated it and failed CI before applying. Current018 only strengthens finite-time validation, with existing-row preservation and invalid-legacy failure tests; actual new-SHA CI remains pending.


## Same-cut adjustment history candidate - 2026-12-14

The offered invoice adjustment-history GET now reuses the canonical posted-balance CTE basis, current/fixed retained reference, exact safe DTO and all offered sorts/page bounds. This is independent C delivery from T098-T108/T139, not source correction/recomputation or a fake invoice endpoint.37 local unit/architecture cases and SpotBugs0/format/trace pass; five PostgreSQL HTTP methods require exact-head CI, including an actual held publication versus reference capture and corrupt-source/head failure. Existing source query contracts remain compatible; implicit GET reference metadata/standalone boundary is an explicit activation proposal. Invoice detail/list with complete typed calculation/source provenance remains C work, not an A/D/F16-only excuse. Parent schema duplicate defect F15-REF-03 is repaired in1010a7a9; its actual new-SHA CI is tracked separately.

Actual result-read #101/038b2973 all4 PASS now has downloaded HTTP4/unit4 suite/source proof in result-read-ci-evidence-20261214.json. This supersedes the earlier pending-log statement, not source-consumer approval or full T139 completion.

F15-REF-04: corrected1010a7a9 CI proves all schema3 cases pass, but four HTTP cases exposed misuse of mutation-only authorization for the existing reference READ grant. Explicit Finance-owned metadata preflight/capture now reuses fresh read/status/role and locked account checks, leaves all mutation/read allowlists and shared permission catalog unchanged, and uses requireRead for resolution. Two actual guard regressions first fail, then40 local unit/architecture methods and SpotBugs pass. Missing-source HTTP now proves same-request recovery after source restoration. Current corrected-SHA CI and activation review remain separate; no fake zero cut/permission or original AC promotion.


## 2026-12-14 replacement component

F15-REP-01 (OPEN, C/lead/API consumers): ReplacementCreate requires accepted opening
reading before a brand-new meter can have an effective assignment. See
`meter-replacement-command.md` for counterexample and proposed request migration.
The internal atomic command is independent C work; public HTTP remains unpublished.
Protected charges are held for linked correction, never silently rewritten.
