# F15 implementation evidence

## Authorization and execution cut

Real user authorization: [implementation-authorization.md](implementation-authorization.md), `## Actual user decision`. This authorizes C work despite the earlier gate/checklist report; no lead/A/D signature is inferred. Domain policies run independently of missing adapters, while original integration-sized T001–T142 remain incomplete. AC statuses are not promoted to implemented from local tests.

## First completed code step: nights, rent and utility allocation

T144/T145/T146: actual RED run12tests (1failure,11errors from transient unimplemented APIs), then actual GREEN12tests/0failure/0error/0skip using JDK21 and Maven Surefire. XML was inspected and summarized in domain-red-evidence.json/domain-green-evidence.json; transient failure-only implementations are not committed. Source hashes identify the tested policies. Maven initially failed before running tests because a launcher dependency could not be written under sandbox; the elevated retry downloaded it and ran real JUnit. That environment failure is not counted as RED.

Implemented BillableNightPolicy (Vietnam day-ending left-limit, transfers, same-day/Allocated/no-show zero, held-place nights, overlap rejection), ExactMoney (exact rational apportionment), UtilitySharePolicy (all-resident denominator, half-up room total, unsigned account UUID tie, zero-night deferred amount). Immutable results and no binary floating point. Rent accepts supplied effective segments; it does not supply historical housing facts or check generated obligations.

Registered5 actual Java symbols and12 real method-level tagged tests. Existing registry entries/statuses preserved. Strict trace validation PASS and diff whitespace PASS. No new endpoint, migration, Spring bean, frontend artifact, external adapter or fake producer. Whole-feature PostgreSQL/HTTP/race/CI evidence still absent. Additional policies and broader checks follow in the next code step.
