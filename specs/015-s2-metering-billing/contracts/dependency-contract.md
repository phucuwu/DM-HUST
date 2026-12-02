# S2-F15 candidate dependency contract p03-draft-1

## P06 current handoff

The concrete selected dependency/guard/permission/failure protocol is [external-handoff.md](external-handoff.md), revision p06-concrete-1. The following P03/P05 text is historical context, not a second normative contract. C has supplied exact v1 offers and technical values in [engineering-resolutions.md](../engineering-resolutions.md); only E01–E04 actual external actions remain. Offered version is not claimed delivered/accepted.

## P05 selected architecture, residual real handoffs

The human user now confirms the proposed directions (see [refinement-decisions.md](../refinement-decisions.md)); use one finance module for F15/F16, consumer-owned input ports and the DAG below as the selected C-owned baseline. Local revision is **p05-refined-1**; `p03-draft-1` rows below are the historical input, not actual producer versions. No A/D/housing adapter version, delivery date, global lock participation or consumer sign-off has been supplied by this choice. R04–R08/R09/R10 remain external or underspecified; do not instantiate a production fake to satisfy them.

The minimum C-D projection and no-false-zero direction are confirmed. The refined Invoice unknown/known wire fields do not enlarge D's purpose-scoped projection. D remains sole owner of departure, capacity release and administrative clearance. Post-completed-clearance workflow remains a D/BA decision because the DOCX did not specify a concrete transition. B-D application/queue/capacity delivery is a context dependency owned by B/D, not permission for C to edit their internals.

All names/versions are PROPOSALS, no producer/consumer acceptance. Compile-time arrows below mean imports, not business information direction.

```mermaid
flowchart TD
    accommodation --> housing
    accommodation --> finance
    housing --> finance
    reports_notifications --> finance
    finance --> identity
    finance --> platform
    housing --> identity
    accommodation --> identity
```

Finance imports neither housing nor accommodation. Its contract defines narrowly scoped ResidencyFactsPort/EffectiveHousingFactsPort; D/housing infrastructure implements them. D calls finance.contract readiness and housing queries billed-attribution through finance.contract without reverse imports. Existing housing.contract.RoomReservationProbe demonstrates this inversion pattern. A reports/notifications must live outside identity/platform: identity -> finance would cycle; platform never imports business modules. Exact A module ownership needs lead confirmation.

| Producer -> consumer / candidate revision | Query/command/event inputs -> outputs | Transaction/lock, freshness and failure | Authorization, owner and cross-owner test |
| --- | --- | --- | --- |
| D -> C / p03-draft-1 | Period, student/room set -> stable assignment/student/room UUIDs, effective check-in/out, linked transfer/correction, recorded time, revision and coverage | Join caller transaction; fresh facts after shared guards. A revision check without exclusion cannot protect issue commit. Missing/conflicting source is incomplete, never successful empty stay. | Billing minimum facts, no profile/evidence dump. D+C+lead. Midnight/late correction and mutation during issue. |
| Housing -> C; C -> housing / p03-draft-1 | Period/rooms -> immutable association/rent identities/intervals; room/type -> latest protected billed month including gaps | Existing housing locks plus reviewed finance order. Fresh guard after locks; cannot rewrite prior obligation. C never queries foreign SQL. | Housing Manager owns schedules; lead assigns engineering owner. Historical rent and issue versus schedule/reassignment race. |
| C -> D / p03-draft-1 | Authorized student/stay context -> reference/revision, total positive debt, complete-source/final-charge flags and reasons | Candidate finance account guard participates in D finalization transaction; D rechecks before commit. Event delivery is not a lock. Completed-clearance correction/reopen remains D/BA decision. Outage is incomplete. | D checks own stay/building scope; sum includes all student dormitory invoices, no details outside purpose. C+D+lead. Debit/receipt vs clearance, not-yet-due debt, cross-building debt, outage. |
| C F15 <-> C F16 / p03-draft-1 | Invoice/owner/due/adjusted charges; verified receipt/claim/reversal -> net posting/balance/outcome | Same module/transaction manager; claim and posting atomic, active receipt-effect unique. Sorted both-invoice locks for correction, original receipt identity retained. | Finance writes, F16 student-own access/profile gates. C+lead. Duplicate across invoices, partial/excess, Pending withdrawal race and correction rollback. |
| C -> A event / p03-draft-1 | Stable event/source id+revision, invoice owner/type/posted time -> durable producer outcome | Source and outcome atomic, actual delivery post-commit; at-least-once transport with logical event+recipient dedup. Retry never alters posting time or balance. | Minimum recipient context, no raw evidence. C+A+lead. Rollback/no notice, duplicate delivery, email suppression independent of posting. |
| C -> A as-of / p03-draft-1 | Authorized reference/student/month/status filters -> invoice details, totals, coverage/completeness, snapshot identity | One snapshot/reference; A reauthorizes export and uses same result. Changed permitted set invalidates export; no reconciled CSV on incomplete inputs. Commit-visible posting reference semantics OPEN. | Finance-wide, no new building subtotals/aging bands. C+A+lead. Concurrent reversal/export, role loss, old service/new posting. |
| B -> D context only / actual version absent | Approved application/revision/queue/cutoff -> genuine D reservation | B/D own atomic queue/allocation, capacity locks and duplicate prevention; C consumes D facts only | B+D+lead. Real producer last-bed race; absent upstream is BLOCKED, fixture-only tests are not integration proof. |

Candidate C-D response field names: studentAccountId UUID, stayId UUID, reference instant, revision opaque string, sourceComplete boolean, finalChargesComplete boolean, positiveOutstandingVnd decimal string nullable when incomplete, knownPositiveOutstandingVnd optional separate partial amount, blockingReasons string array (enum not yet approved). Never interpret null/unknown as zero/true. No invoice list, banking data or evidence in D projection. Student/stay mismatch or unauthorized context returns safe denial before financial disclosure; exact error contract requires owner review. D-side building scope must not shrink the required cross-building debt aggregate.

Every row still requires real accepted revision, exact error encoding, global locks, common transaction participation, freshness guarantees and consumer sign-off. Retention dependencies follow NOT-Q04 across A/D cleanup. Never merge incomplete dependent behavior or provide a production fake/default-zero adapter.
