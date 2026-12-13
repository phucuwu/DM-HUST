# F15 dependency contract — p08-selected-1

Current internal integration signatures/selected decisions: [integration-v1.md](integration-v1.md), [implementation-resolutions.md](../implementation-resolutions.md). No new HTTP endpoint or shared permission grant is created by these documentation offers.

Normative current offer: [external-handoff.md](external-handoff.md). Provenance/state: [upstream-reconciliation.md](../upstream-reconciliation.md), exact heads [upstream-review.json](../upstream-review.json). This replaces P03/P05/P06 generic offers where upstream decisions are now concrete; offered code remains unimplemented until the appropriate actual review/admission.

| Producer→consumer / owner | Existing upstream vs F15 delivery | Current contract and transaction | Failure/scoping/test |
| --- | --- | --- | --- |
| A identity→C | AccountStatusQuery merged/main; role/session refresh capability not proven | reuse find/findAll/lock variants in their declared early tier, no new BillingSubjectFactsPort | classification/active only; no STUDYING gate on debt; fresh actor issue Q06 |
| A housing scope→D | PR53 AccommodationScope of/lockedOf code,not merged | D owns scope verification, lockedOf early staff scope tier if a write needs it | no C late scope lock/no campus-wide fallback; D/A C-04 revision alignment pending |
| D→C | D design C-09 accepted in substance; no adapter implementation in reviewed heads | ResidencyFactsPort pure snapshot; C publishes FinanceBillingGuard,D takes after its rows | stable residency_stay UUID; late correction vs issuance race; no D row lock by C |
| C→D | D decisions C-2/C-3/C-4/C-6 explicit, C offer revised here | minimal no-amount readiness + dedicated cursor feed; per-event D transaction, FINAL→one review item only | 3 BA-9 categories, no amounts/staff invoice data; outage pending, dedup/cursor expiry tests |
| Housing→C/C→housing | D assigned C-06/C-17; historical rent adapter still missing | offered snapshot historical facts + later-tier obligation guard; no lock-taking callback from C finance tier | preserve initial rent and billed gaps/future originals; need actual owner/revision |
| C-F16↔C-F15 | offered only,not actual payment delivery | one finance module; source/claim/posting/outcome same transaction | duplicates,wrong-invoice move/rollback,credit separation; no fake receipt |
| C→A | F17 contract on main references FinancialOutcomeFeed/PostedBalanceQuery; PR60 defers Finance integration | lock-free committed streams and report/balance/reminder queries; A owns own cursor rows and labels | no amount/reason in event; gapless page positions; no producer ack/fence in A transaction |
| Platform→C | checker/source baseline merged; PR61 ContentionRetry/catalog unmerged; PR59 audit unmerged | use platform shared retry/config once available, not C duplicate; emit audit context through platform | actor revalidation and global order tested, no shared CI/gate weakening |
| Platform scheduling→D/A | PR58 SingleRunJobs code unmerged; D C-16 older config differs | A jobs own last-tier locks, source reads snapshot; D must not wrap earlier D writes in that last-tier transaction | package/config/orchestration agreement Q04; no C scheduler copy |
| B→D | B allocation r2 remote design,not implementation | application before accommodation; shared student key supplied by D under lead assignment | real claim/last-bed tests owned by B/D; no direct C queue dependency |

Compile-time DAG: finance→identity/platform; accommodation→finance/housing/student/application/notification.contract; housing→finance.contract where needed; notification→finance.contract/identity/platform and its own label enrichment. No finance→accommodation/housing or producer internal imports; no platform→business. Pure snapshot ports do not become implicit commands by allocating IDs/checkpoints or acquiring locks.
