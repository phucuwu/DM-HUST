# Actual reading correction source validation

`ReadReadingCorrectionSourceHandler.read` assembles actual retained local Finance
facts and `ReadingCorrectionPolicy` for the existing AC-S2-F15-002-08/002-06.
This internal component is neither an HTTP route nor financial source admission.

The caller must already hold fresh Finance authorization and the complete earlier
billing/source/meter guards in a write transaction. The handler refuses absent or
read-only transactions before repository access. It does not acquire a role or
student lock after source locks, start another transaction or write data.

The actual current reading must match the requested ID, positive incrementable
revision, meter identity and unit. Stale sources fail before evidence access.
The current revision recording cannot be later than the injected fresh clock.
Replacement evidence must exist, have CORRECTION purpose and not postdate this
evaluation. Metadata alone is insufficient: the actual correction snapshot
producer separately verifies the retained content digest and source/rollover
context. Unverified evidence stays unavailable to the interval policy.

The policy receives the exact original observation, replacement and actual
snapshot excluding the canonical target and covering both original/replacement
locations. It validates both touched intervals and returns no partial consumption
when one fails. The output retains the original revision, replacement, evaluation
time and policy result. A ready interval result proves local source arithmetic
only; it does not certify the full-room roster, generated-result set, no-charge
scope, corrected money, adjustment fanout or clearance/receipt integration.

The caller must treat policy failure and typed retained-context failures as
refusals, recheck all required sources under its guards and compose the entire
source/result/adjustment transaction before publishing. No missing D producer,
unissued scope or corrected amount defaults to success. No new evidence format,
source lock tier, public DTO or production bean is introduced.

Behavioral unit tests exercise transaction rejection, missing/stale/foreign
sources, regressed clock, wrong-purpose/future evidence, missing content proof,
actual two-sided consumption and refusal without partial intervals. Actual
snapshot/retained-context PostgreSQL behavior belongs to the existing producer
tests, not mocked repository proof from this test class.

Local verification: six behavioral unit tests passed with zero failures/errors/
skips; all test sources compiled, SpotBugs reported zero bugs and strict trace
validation passed. Real PostgreSQL CI on the new commit remains required; no
local PostgreSQL execution is claimed for this wrapper.
