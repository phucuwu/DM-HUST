# F15 upstream reconciliation — P07 / 2026-12-08

## Read-only refresh — 2026-12-10

Fetched origin/main at bbc8c84b1fb6b2c5c091ecd2b48c511e14789024 (PR68, revert of Dec10 feature merges). Compared the actual tree with previously integrated065527c and inspected contract symbol paths. Deployment/image and schema changes remain in the upstream tree, but the required ActorAuthorizationGuard, ResidencyFacts/EffectiveHousing producer implementations and ReceiptPosting are absent. Historical merge commits are not evidence that their reverted capabilities currently exist. No pending PR or new main change was merged into F15 during this refresh. The earlier P07 baseline inventory below retains its historical meaning.

## Instruction and baseline

The user requests a careful comparison with all newly seen GitHub changes, fixes on F15, commit/push, and every remaining implementation blocker as a question. This authorizes feature-owned draft reconciliation and registration; it does not sign another owner's review, merge pending PRs or edit original BA/source-lock to make a check pass.

Main `065527cdd6cd53da16859b4d9567711ccc41b619` merged into F15 as `b5e1bcb6add551385821a44856497f6a36f64842` and pushed separately. Upstream integration preserved tracked main contents as supplied,including its already-reviewed checker/source synchronization; C authored no BA/tool/constitution/frontend edits. Existing dirty frontend file SHA256 unchanged. Pending PR heads and related B/D branches are pinned in upstream-review.json; none is merged into F15. Review scope is all11 diffs/inventories and relevant code/contracts/decisions,not a claim of a complete security audit or CI execution of those PRs.

## All11 pending PRs and impact

| PR | State / base | Concrete relevance to F15 | Current action |
| --- | --- | --- | --- |
| [#50](https://github.com/phucuwu/DM-HUST/pull/50) `fe8072f9bb35` | DRAFT; `feat/s2-f12-rate-limit` | Temporary-password expiry,mandatory reasons,credential email; shared AuditEntry overlaps PR59. Finance actor gates must survive. | Compared; candidate dependency only,not merged |
| [#51](https://github.com/phucuwu/DM-HUST/pull/51) `5d6ed5ad9c1a` | DRAFT; `feat/s2-f12-credentials` | Recovery,shared rate limiter and required DMS_RATE_LIMIT_KEY in its stack; startup/operator requirements belong to adopted base,not Finance-specific placeholders. | Compared; candidate dependency only,not merged |
| [#52](https://github.com/phucuwu/DM-HUST/pull/52) `3b1a0235c9bc` | DRAFT; `feat/s2-f12-recovery` | Staff accounts/roles/session revocation; contention retry must not reuse stale actor authorization after role loss. | Compared; candidate dependency only,not merged |
| [#53](https://github.com/phucuwu/DM-HUST/pull/53) `1a6cf56e5b95` | DRAFT; `feat/s2-f12-staff` | AccommodationScope.of/lockedOf and role-removal coordination; D scope locks at early staff tier,not after C guard. | Compared; candidate dependency only,not merged |
| [#54](https://github.com/phucuwu/DM-HUST/pull/54) `691350a13333` | DRAFT; `feat/s2-f12-buildings` | Profile review actor changes to Accommodation Staff; C must not alter student-profile approval or gate billing on current STUDYING/profile status. | Compared; candidate dependency only,not merged |
| [#55](https://github.com/phucuwu/DM-HUST/pull/55) `1fc79b1ba6d3` | DRAFT; `feat/s2-f12-profile-review` | ProfileEvidence C-02/private BYTEA5MiB implementation; independently adapt bounded persistence for C Finance files,do not reuse its Student/B permission scope. | Compared; candidate dependency only,not merged |
| [#56](https://github.com/phucuwu/DM-HUST/pull/56) `9ed9e666673b` | DRAFT; `feat/s2-f12-evidence` | Google identity adds normal DMS session flow,not another Finance credential transport; no C frontend callback work. | Compared; candidate dependency only,not merged |
| [#58](https://github.com/phucuwu/DM-HUST/pull/58) `400c2d075045` | OPEN,not draft; `main` | Shared scheduling/SingleRunJobs; A source reads cannot lock producer; D stateful per-event work must not invert last-tier job lock. | Compared; candidate dependency only,not merged |
| [#59](https://github.com/phucuwu/DM-HUST/pull/59) `974ac5be1649` | OPEN,not draft; `main` | platform.audit context/search and four fields; C emits metadata,not duplicate viewer; preserve compatibility with PR50 AuditEntry. | Compared; candidate dependency only,not merged |
| [#60](https://github.com/phucuwu/DM-HUST/pull/60) `cd33abe59bb1` | OPEN,not draft; `main` | Notice/audit viewer,consumer-only own locks; Finance feed/report deliberately absent; C exact offer still needs A wiring/NoticeKind changes. | Compared; candidate dependency only,not merged |
| [#61](https://github.com/phucuwu/DM-HUST/pull/61) `41118bfe6eb7` | OPEN,not draft; `main` | Exact Finance catalog (FINANCE_CHARGE_ADJUST),ContentionRetry/default5000/30000,btree_gist/master/gate coordination; do not duplicate shared helpers. | Compared; candidate dependency only,not merged |

#50–#56 are stacked on their immediate base branches; do not treat their diffs as11 independent main-based patches. Main has source/checker/F17 design,not their runtime deliveries. Every pending diff's frontend/ inventory is empty at review; no C frontend edits. Source references below use full commit-pinned GitHub paths when the original file is not merged locally.

## Findings, reproducible counterexamples and corrections

| ID / classification | Actual source and competing P06 assumption | Counterexample | Applied correction / affected scope / proof |
| --- | --- | --- | --- |
| UP01 resolved availability | merged trace.py US_RE/AC_RE/BR_RE/TEST_RE vs old unsupported S2 IDs | old checker rejects63 IDs; current unchanged checker validates draft delta with0 errors | register F15 draft graph;32 checker self-tests and strict validation,source-lock unchanged; all IDs/status unchanged |
| UP02 resolved base-source synchronization | main source_documents/source-lock include BIL/RES/PAY/NOT/ROLE vs old new-five-source-set blocker | requiring another five-source lock repeats already merged work | actual check_lock(canonical+F15) empty; F15 G4/G6 and unmerged decision-record reviews still separate |
| UP03 confirmed draft conflict,corrected | constitution§V2.4.0 vs P06 request immediately after identity/own guard order | D holds student/scope then request while C locks request then student: reversed tier | exact global chain,shared D key and late C BillingGuard; all writer adoption/races still pending |
| UP04 confirmed draft conflict,corrected | PR61 Operation.java/GRANTS vs FINANCE_ADJUST | code cannot compile/authorize against real catalog | use FINANCE_CHARGE_ADJUST everywhere current; PR61 not merged,availability tracked |
| UP05 confirmed duplication,corrected | PR61 ContentionRetry and default30s/5s vs C own25s/2retry | modules use differing nested retry/timeout policy | reuse shared helper after actual merge,no C override; fresh actor reauthorization capability remains Q06 |
| UP06 confirmed lock inversion,corrected | main F17 contract readAfter snapshot/no locks; PR60 locks own notification position before feed | A holds last-tier notification lock→C shared publication fence contradicts global order | all C read ports pure snapshot,no fence/ID allocation/reference writes/ack callbacks; writers alone serialize publication |
| UP07 recorded D decision,aligned | D record05 C-1/C-2 and dependency C-09 vs C locking D facts/stay initial assignment | C after own guard invokes D row lock while D holds row waiting C | stable residency_stay UUID; C declares billing guard,D takes after own rows; C consumes snapshot-only D facts |
| UP08 recorded D decision,aligned | D record05 C-4/C-6 and D draft006-05/BA-9 | amount-bearing projection leaks staff debt; auto-reopen invents D state | no-amount D projection,3 categories,post-FINAL one review item; explicit blocked-draft AC refinement,not approved historical supersession |
| UP09 confirmed feed gap risk,corrected | A position/highestPosition and D cursor retention vs opaque revision/global-max page/ack | page limit2 returns1,2 but advances to5,losing3..5; audience filtering creates apparent gaps | separate transactional NOTICE/READINESS positions,highest last returned,consumer-owned cursors,no deletion/ack; rollback/order tests planned |
| UP10 confirmed duplicate ownership,corrected | PR59 audit/PR60 A /api/audit-history vs C /api/finance/audit-events | two viewers drift in grants/fields/source gaps | remove C generic viewer and unused schemas; C resource histories remain; emit Finance AuditContext/event-kind map to A |
| UP11 engineering adaptation,not inherited approval | PR55 own-files PostgreSQL implementation vs C S3-only dependency | C cannot deliver bounded evidence until unrelated S3 account exists | choose C-owned BYTEA5MiB/size-check/SHA under delegated engineering scope; do not import student ProfileEvidence or broaden grants; G6 still required |
| UP12 source-grounded target,new proof task | main F17 record13 C-1 (“Có, đáp ứng được”) vs no bounded C performance proof | correct query can still perform15k per-row RPCs and miss consumer budget | add T141/T142 real15k/3000/5month3s budget proof,never claim measured performance; environment Q08 |
| UP13 confirmed source gap/OPEN | AccountStatusQuery exists,Permissions uses request roles; no published fresh role/session transaction guard | role revoked while command waits/retries,CurrentAccount may remain stale | reuse AccountStatus only for its actual facts; do not assert it refreshes roles; ask A capability/contract,no foreign SQL |
| UP14 confirmed consumer gap/OPEN | PR60 Finance integration absent,StudentLabels only on account stack | declared C feed not consumed or unsupported NoticeKind dropped; unknown label erases report row | exact consumer wiring/kind/label handoff Q05; C debt basis never depends on display labels |
| UP15 D/platform compatibility OPEN | D C-16 older platform.config sketch vs PR58 platform.scheduling SingleRunJobs in one last-tier transaction | outer job lock→D earlier rows/per-student key in same transaction | D must align orchestration/package/config; no C scheduler copy; D/A review Q04 |
| UP16 temporal contract OPEN,not hidden | C logical cut/asOf vs strict physical commit-at-wall-clock expectation | same posting microsecond but later commit enters a new free-time cut | retain explicit immutable reference and snapshot semantics,require actual A/D v1 freeze Q07; no invented commit timestamp proof |

## Pinned evidence locators

- [constitution](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/.specify/memory/constitution.md)
- [checker](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/tools/traceability/traceability/trace.py)
- [lock](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/docs/traceability/source-lock.json)
- [account](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/backend/src/main/java/vn/edu/hust/dmhust/modules/identity/contract/AccountStatusQuery.java)
- [eligibility](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/backend/src/main/java/vn/edu/hust/dmhust/modules/student/contract/StudentEligibility.java)
- [a_contract](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/specs/017-s2-notifications-reports/contracts/producer-contracts.md)
- [perf](https://github.com/phucuwu/DM-HUST/blob/065527cdd6cd53da16859b4d9567711ccc41b619/backend/docs/reviews/sprint2/13-approval-record-s2-f17.md)
- [d_contract](https://github.com/phucuwu/DM-HUST/blob/317a70517217b37a6ba3726b5d9ea62c63bceaac/specs/014-s2-allocation-residency/contracts/dependency-contracts.md)
- [d_decision](https://github.com/phucuwu/DM-HUST/blob/317a70517217b37a6ba3726b5d9ea62c63bceaac/backend/docs/reviews/sprint2/05-approval-record-s2-f14.md) — C-1/C-2/C-3,C-4,C-6; agreement table not fully populated.
- [d_spec](https://github.com/phucuwu/DM-HUST/blob/317a70517217b37a6ba3726b5d9ea62c63bceaac/specs/014-s2-allocation-residency/spec.md)
- [b_contract](https://github.com/phucuwu/DM-HUST/blob/f012cb7489a8ded6a822ed5b6c4d0292d30c47a1/specs/013-s2-applications/contracts/allocation-queue.md)

The merged account status/eligibility implementations are real existing ports. D's housing C-06/C-17 design ownership is decided; historical billed-period rent adapter and D source/guard implementation still not delivered by a design table. A profile storage is not a generic Finance storage grant. Recorded replies at upstream commits are quoted/classified as recorded,not fabricated into a fresh C approval_ref. Main constitution references unmerged D records; no local source file or reviewed hash is invented to conceal that dependency.

## Explicit refinement of two unaccepted blocked draft ACs

The current user asks to reconcile with newer sources. Neither affected AC was ready/approved/implemented; IDs/parents/source paths/BRs/status remain unchanged. Old wording is preserved here and in Git; matching new wording is updated together in spec,RED tasks,feature delta/canonical draft registration. This is a reviewable draft refinement,not a claim that an approved historical acceptance contract was superseded without authorization.

### AC-S2-F15-001-04

Before (P06 draft):

> Given Finance needs billing facts or Accommodation Staff needs clearance, When information is requested, Then provide only authorized information for that purpose; Finance receives no unrestricted profile/evidence access and clearance exposes no raw receipt evidence.

After (P07 draft,still blocked):

> Given Finance needs billing facts or Accommodation Staff needs clearance, When information is requested, Then provide only authorized information for that purpose; Finance receives no unrestricted profile/evidence access, and the D clearance projection exposes only state/blocking categories/reference time to staff, with no amounts, invoice identifiers or raw receipt evidence.

Source: pinned D spec AC-S2-F14-006-05,record03 BA-9 via record05 C-2/C-3/C-4; exact C/D signature acceptance remains open.

### AC-S2-F15-009-01

Before (P06 draft):

> Given positive dormitory invoice balances after departure, including amounts still within due date, When D requests clearance information, Then return authorized total positive posted outstanding across all student invoices; Pending claims and other-invoice credits do not clear it.

After (P07 draft,still blocked):

> Given positive dormitory invoice balances after departure, including amounts still within due date, When D requests clearance information, Then evaluate total positive posted outstanding across all student invoices using the authoritative finance basis and return a debt-present/completeness/reference projection to D without monetary amounts; Pending claims and other-invoice credits do not clear it.

Source: pinned D spec AC-S2-F14-006-05,record03 BA-9 via record05 C-2/C-3/C-4; exact C/D signature acceptance remains open.

## Current readiness and what is not claimed

Source/checker availability and draft registration are now verified,not future tasks. F15 remains5draft/45blocked/0ready; G3 structural validation is not G4/G6/implementation. Pending PR code and remote design do not become delivered C/A/D production adapters. Runtime migration/HTTP/performance/backend CI are NOT RUN. Existing main-source/constitution/trace updates came only from merge b5e1bcb; C's authored reconciliation is feature-owned plus its draft canonical registry append,all prior registry records preserved. No source-lock write,shared tool/config/CI/A/D internals/frontend edit authored by C. See questions-before-implementation.md for remaining actionable questions.

## Severity, owner and affected requirement index

Severity is the consequence of implementing the rejected P06 assumption; corrected design is not runtime proof. `001-*` means all actual ACs in that US, not newly created IDs. Exact sources/counterexamples/fixes/tests are in each UP row above and dependency-contract.md.

| Finding | Severity / disposition | Corrective owner / affected F15 IDs |
| --- | --- | --- |
| UP01/02 | HIGH prior trace gate; resolved structural availability | C draft graph; lead source review for new decisions; all50AC |
| UP03/05 | CRITICAL concurrency; corrected offer, integration pending | lead+A+C+D; US001/002/004/006/007/009 |
| UP04 | HIGH permission mismatch; corrected offer, base pending | A catalog+C endpoints; AC001-01/03/05,007-01 |
| UP06 | CRITICAL lock inversion; corrected offer, consumer freeze pending | C query+A consumer; AC006-06,008-01..05,010-01 |
| UP07 | HIGH source freshness/identity; recorded design aligned, adapter pending | C guard+D facts; AC004-01..06,006-02/05,009-01..04 |
| UP08 | HIGH privacy/state ownership; two blocked drafts refined, signature pending | D state/field policy+C projection; AC001-04,009-01..04 |
| UP09 | HIGH lost-event risk; corrected offer, real contract tests pending | C feeds+A/D cursors; AC006-06,009-03,010-01/02 |
| UP10 | MEDIUM duplicate ownership; redundant draft route removed | A viewer+C audit/resource history; AC010-01..04 |
| UP11 | MEDIUM self-imposed dependency; engineering adaptation, own G6 pending | C Finance evidence+lead schema review; AC002-01/06/08,010-04 |
| UP12 | HIGH accepted consumer target missing proof; tasks added, NOT TESTED | C query+A measurement acceptance; AC008-05 |
| UP13 | HIGH authorization race; OPEN Q06 | A identity capability+C retry; AC001-01/03/05 and all writes |
| UP14 | HIGH integration delivery gap; OPEN Q05 | A notices/report+C real producer; AC006-06,008-05,010-01/02 |
| UP15 | HIGH lock inversion; OPEN Q04 | D scheduling+A platform+lead; AC009-03 |
| UP16 | HIGH historical interpretation; OPEN Q07 | C+A+D/lead; AC008-04/05,009-04 |

BR links remain on each actual AC/task; this index does not invent a BR or approve an interface. Intentional abstraction: C contracts expose snapshot facts, not D entity graphs. Rejected non-defects: inactive/profile-ineligible students still retain valid financial obligations; PR55 profile-only evidence does not imply shared storage permission; pending PR code is not missing C code to clone; a pure committed logical cut is not physical commit-time evidence. No new claim of historical PNG/XML readability beyond the recorded earlier review.
