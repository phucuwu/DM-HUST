# Retained rollover context for reading correction

Basis: AC-S2-F15-002-08/06, existing correction-snapshot.md and reading-correction-policy.md.
This supplies Finance source facts only, not a correction command, HTTP endpoint or recalculation.

Correction snapshots also inspect immutable current-revision evidence for the removed target,
its immediate surviving successor and the replacement point's immediate successor. These are
the actual potentially touched closing observations. The unrelated latest anchor is not treated
as a touched closing observation merely because the sparse snapshot includes it.

The existing v1 RolloverEvidenceDecoder verifies retained ROLLOVER documents after current
projection consistency, evidence identity, bytes, SHA, size and creation/recording chronology
checks. A proof must name the actual meter and closing observation/value. Known old proofs
remain present even if a proposed move makes them incompatible: the correction policy must
reject obsolete evidence rather than silently drop a full cycle. Increasing closing values
do not disprove rollover: opening10/closing20/modulus100 retains consumption110.

Missing/current-revision inconsistencies, unavailable/corrupt bytes, malformed rollover proof
or unsupported evidence purpose produce typed CorrectionContextUnavailableException with
generic text and a reason enum. Raw parser exceptions and document bytes are not attached.
Opaque current CORRECTION evidence cannot establish how an earlier rollover was retained;
it therefore refuses this capability until actual source semantics are available, rather than
inventing a new mandatory wire format or asserting ordinary consumption.

Only correction snapshot behavior changes. Ordinary import snapshots continue using their
submitted evidence scope. Existing caller write-transaction and meter-guard requirements remain.
Mocked JDBC tests cover retained neighbor/removed-target cycles, unrelated latest exclusion,
corruption, unknown purpose, malformed proof and missing context; a PostgreSQL regression
checks actual canonical/revision/evidence joins and110 consumption while ordinary import stays
unchanged. Runtime verification and exact-SHA CI must be recorded separately by the parent task.
