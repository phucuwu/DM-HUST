# Unissued utility correction scope refusal

Source: the existing utility-correction-target-discovery.md gap for NO_CHARGE/unresolved results,
Metering/Billing BSP section2.4 and AC-S2-F15-007-01/02, BR-RT-03. This is an internal C-owned
capability, not successful recalculation, an HTTP API, or admission of an unavailable D producer.

The persisted schema cannot prove a room/utility dependency set for PREVIEW or NO_CHARGE:
Finance006 only constrains basis_json and source_coverage_json to JSON objects. MonthlyChargeBasis
v1 produces typed charge lines but leaves sources as an arbitrary object. Missing utility lines,
zero totals, incomplete source coverage, or a JSON field called roomId do not prove that a room is
unrelated; an eventual correction may make a previously missing/zero contribution nonzero.
The capability therefore never interprets absent lines as an unaffected result or complete source.

UnissuedUtilityCorrectionTargetReadRepository.targets takes the same explicit room set, utility and
inclusive/exclusive first-of-month interval as issued target discovery. A caller write transaction
and valid scope are mandatory. Empty rooms return empty without a query. For nonempty rooms, one
SQL statement reads all current PREVIEW/NO_CHARGE result identities within the month interval,
including reopened PREVIEW rows that retain an original invoice. ISSUED rows are handled by the
separate existing issued-target capability. No D/housing tables, debt balance or receipt filters
are consulted. A missing or mismatched current revision fails instead of omitting a candidate.

If no candidates exist the result is empty. Any existing candidate rejects with the typed
ScopeUnavailableException and reason UNKNOWN_PERSISTED_SCOPE. Its immutable diagnostic sample
contains actual result/student/month/state/revision/current-revision identities, ordered by
student UUID, month and result UUID. The query reads at most251 rows; when a251st candidate exists,
reason TARGET_LIMIT_EXCEEDED explicitly means the sample is incomplete. Neither sample is an
accepted target set. Room and utility are deliberately not SQL filters while persisted dependency
scope is unknown: selecting just apparent JSON matches would silently lose affected zero/preview
results. Unknown scope may conservatively block an unrelated room; it never certifies unaffected.

This capability is not wired into a successful correction flow. Future orchestration must treat
the typed exception as a refusal, obtain actual typed/stable source admission, and recheck the
complete affected set under the established guards before correction/publication. It must not
catch this exception and continue with an empty set or client totals. No migrations, existing
issued-target adapter, cross-owner code, AC lifecycle or approval references change.

Tests distinguish mocked JDBC seam behavior from actual PostgreSQL identity/filter/order proof.
UnissuedUtilityCorrectionTargetReadRepositoryAdapterTest covers typed refusal, sample immutability,
the251-row bound, mandatory transaction/scope and empty room/query behavior. The dedicated
UnissuedUtilityCorrectionTargetRepositoryIT inserts clearly synthetic C result/revision rows and
checks both states, exact revision identities, interval exclusion, opaque-basis refusal and stable
overflow. Those fixtures are not evidence of successful billing, publication or real residency.
